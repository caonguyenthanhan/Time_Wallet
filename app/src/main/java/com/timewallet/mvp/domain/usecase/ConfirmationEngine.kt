package com.timewallet.mvp.domain.usecase

import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.ActiveTimerSession
import com.timewallet.mvp.domain.model.ConfirmationState
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.OverlapResolution
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TimeLayer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.max

data class DeleteConfirmationCopy(
    val titleVi: String,
    val messageVi: String,
    val confirmLabelVi: String = "Xóa",
    val cancelLabelVi: String = "Hủy"
)

data class LinkedTaskDisplay(
    val labelVi: String,
    val detailVi: String?,
    val isMissingTask: Boolean
)

sealed class ConfirmationActionResult {
    data class Applied(
        val updatedRecords: List<LedgerRecord>,
        val messageVi: String
    ) : ConfirmationActionResult()

    data class Overlap(
        val candidate: LedgerRecord,
        val conflicts: List<LedgerRecord>
    ) : ConfirmationActionResult()

    data class Invalid(val messageVi: String) : ConfirmationActionResult()
}

/**
 * Máy trạng thái xác nhận nghiệp vụ:
 * PLANNED / DOING / PENDING_CONFIRMATION -> COMPLETED / ADJUSTED / INTERRUPTED / DOING (tiếp tục) / CANCELLED.
 * Không tự động chuyển PLANNED hoặc DOING thành COMPLETED khi đồng hồ đi qua giờ kết thúc.
 */
object ConfirmationEngine {

    private fun hasExplicitPlan(r: LedgerRecord): Boolean =
        r.plannedDurationSeconds != null ||
            r.plannedStartedAt != null ||
            r.layer == TimeLayer.PLANNED ||
            r.layer == TimeLayer.ACTIVE ||
            r.status.equals("PLANNED", ignoreCase = true) ||
            r.status.equals("ACTIVE", ignoreCase = true)

    private fun preservedPlanStart(r: LedgerRecord): Long? =
        if (hasExplicitPlan(r)) r.plannedStartedAt ?: r.startedAt else null

    private fun preservedPlanEnd(r: LedgerRecord): Long? =
        if (hasExplicitPlan(r)) r.plannedEndedAt ?: r.endedAt else null

    private fun preservedPlanDuration(r: LedgerRecord): Long? =
        if (hasExplicitPlan(r)) r.plannedDurationSeconds ?: r.durationSeconds else null

    /** Bắt đầu thực hiện một kế hoạch (PLANNED -> DOING) khi đã tới hoặc gần giờ bắt đầu. */
    fun startDoingNow(
        record: LedgerRecord,
        existingRecords: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        nowEpochMs: Long,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (record.isCancelled) {
            return ConfirmationActionResult.Invalid(locale.tr("Hoạt động đã bị hủy.", "This activity was cancelled."))
        }
        val startMs = record.startedAt ?: nowEpochMs
        val endMs = record.endedAt ?: (nowEpochMs + record.durationSeconds * 1000L)
        if (endMs <= nowEpochMs) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Giờ kết thúc dự kiến đã qua; hãy xác nhận hoàn thành, điều chỉnh hoặc tiếp tục kéo dài.",
                    "Planned end time has already passed; confirm completion, adjust, or extend it."
                )
            )
        }
        val effectiveStart = if (startMs > nowEpochMs) nowEpochMs else startMs
        val effectiveEnd = max(effectiveStart + 60_000L, endMs)
        val durSecs = ((effectiveEnd - effectiveStart) / 1000L).coerceIn(60L, 86_400L)
        val todayLocal = Instant.ofEpochMilli(effectiveStart).atZone(zoneId).toLocalDate().toString()
        val candidate = record.copy(
            layer = TimeLayer.ACTIVE,
            status = "ACTIVE",
            date = todayLocal,
            startedAt = effectiveStart,
            endedAt = effectiveEnd,
            durationSeconds = durSecs,
            userConfirmedAt = nowEpochMs,
            confirmationStateRaw = ConfirmationState.DOING.name,
            plannedStartedAt = preservedPlanStart(record),
            plannedEndedAt = preservedPlanEnd(record),
            plannedDurationSeconds = preservedPlanDuration(record),
            overlapResolutionRaw = null,
            overlapWithTitle = null
        )
        val conflicts = ActivityBreakEngine.findAllOverlaps(
            startMs = effectiveStart,
            endMs = effectiveEnd,
            existingRecords = existingRecords,
            activeTimer = activeTimer,
            nowEpochMs = nowEpochMs,
            excludeRecordIds = setOf(record.id),
            ignoreParallelGroupId = record.relationGroupId
        )
        return if (conflicts.isNotEmpty()) {
            ConfirmationActionResult.Overlap(candidate, conflicts)
        } else {
            ConfirmationActionResult.Applied(
                listOf(candidate),
                locale.tr(
                    "Đã chuyển \"${record.title}\" sang Đang diễn ra.",
                    "Moved \"${record.title}\" to In Progress."
                )
            )
        }
    }

    /** Xác nhận hoàn thành thực tế (COMPLETED). */
    fun confirmCompleted(
        record: LedgerRecord,
        existingRecords: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        nowEpochMs: Long,
        zoneId: ZoneId,
        overrideTagId: String? = record.tagId,
        overrideCategoryKey: String? = null,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (record.isCancelled) {
            return ConfirmationActionResult.Invalid(locale.tr("Hoạt động đã bị hủy.", "This activity was cancelled."))
        }
        val resolvedCategory = overrideCategoryKey?.let { com.timewallet.mvp.domain.model.TimeCategory.fromKeyOrDefault(it) } ?: record.category
        val todayLocal = Instant.ofEpochMilli(nowEpochMs).atZone(zoneId).toLocalDate()
        val parsedDate = runCatching { LocalDate.parse(record.date) }.getOrDefault(todayLocal)
        if (parsedDate.isAfter(todayLocal)) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Hoạt động thuộc ngày tương lai (${record.date}), chưa thể xác nhận hoàn thành.",
                    "This activity is scheduled for a future date (${record.date}) and cannot be completed yet."
                )
            )
        }
        if (record.startedAt != null && record.endedAt != null) {
            if (record.startedAt > nowEpochMs) {
                return ConfirmationActionResult.Invalid(
                    locale.tr(
                        "Chưa tới giờ bắt đầu, chưa thể xác nhận hoàn thành.",
                        "Start time hasn't arrived yet; cannot confirm completion."
                    )
                )
            }
            val effectiveEnd = minOf(record.endedAt, nowEpochMs)
            if (effectiveEnd - record.startedAt < 60_000L) {
                return ConfirmationActionResult.Invalid(
                    locale.tr(
                        "Thời gian thực tế đã diễn ra chưa đủ 1 phút.",
                        "Actual elapsed time must be at least 1 minute."
                    )
                )
            }
            val actualSeconds = ((effectiveEnd - record.startedAt) / 1000L).coerceAtLeast(60L)
            val candidate = record.copy(
                layer = if (record.source == "timer") TimeLayer.MEASURED else TimeLayer.REPORTED_TIMED,
                category = resolvedCategory,
                tagId = overrideTagId,
                durationSeconds = actualSeconds,
                endedAt = effectiveEnd,
                userConfirmedAt = nowEpochMs,
                status = "CONFIRMED",
                confirmationStateRaw = ConfirmationState.COMPLETED.name,
                plannedStartedAt = preservedPlanStart(record),
                plannedEndedAt = preservedPlanEnd(record),
                plannedDurationSeconds = preservedPlanDuration(record),
                overlapResolutionRaw = if (record.isNeedsReconciliation) null else record.overlapResolutionRaw,
                overlapWithTitle = if (record.isNeedsReconciliation) null else record.overlapWithTitle
            )
            val conflicts = ActivityBreakEngine.findAllOverlaps(
                startMs = record.startedAt,
                endMs = effectiveEnd,
                existingRecords = existingRecords,
                activeTimer = if (record.source == "timer") null else activeTimer,
                nowEpochMs = nowEpochMs,
                excludeRecordIds = setOf(record.id),
                ignoreParallelGroupId = if (candidate.overlapResolution.name == "PARALLEL_CONFIRMED") candidate.relationGroupId else null
            )
            return if (conflicts.isNotEmpty()) {
                ConfirmationActionResult.Overlap(candidate, conflicts)
            } else {
                ConfirmationActionResult.Applied(
                    listOf(candidate),
                    locale.tr(
                        "Đã xác nhận hoàn thành \"${record.title}\".",
                        "Confirmed completion of \"${record.title}\"."
                    )
                )
            }
        } else {
            val updated = record.copy(
                layer = TimeLayer.REPORTED_UNTIMED,
                category = resolvedCategory,
                tagId = overrideTagId,
                userConfirmedAt = nowEpochMs,
                status = "CONFIRMED",
                confirmationStateRaw = ConfirmationState.COMPLETED.name,
                overlapResolutionRaw = if (record.isNeedsReconciliation) null else record.overlapResolutionRaw,
                overlapWithTitle = if (record.isNeedsReconciliation) null else record.overlapWithTitle
            )
            return ConfirmationActionResult.Applied(
                listOf(updated),
                locale.tr(
                    "Đã xác nhận hoàn thành \"${record.title}\".",
                    "Confirmed completion of \"${record.title}\"."
                )
            )
        }
    }

    /**
     * Điều chỉnh thời gian / thông tin thực tế (ADJUSTED).
     * Bảo toàn kế hoạch gốc (planned*) và không làm mất trạng thái hoàn thành thực tế.
     */
    fun adjustRecord(
        existing: LedgerRecord,
        newTitle: String,
        newCategoryKey: String,
        newDateLocal: String,
        newDurationMinutes: Int?,
        newStartHm: String,
        newEndHm: String,
        allowFutureAsPlanned: Boolean,
        existingRecords: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        nowEpochMs: Long,
        zoneId: ZoneId,
        newMarkedWaste: Boolean = existing.isMarkedWaste,
        newTagId: String? = existing.tagId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        val st = newStartHm.trim()
        val en = newEndHm.trim()
        if ((st.isNotEmpty() && en.isEmpty()) || (st.isEmpty() && en.isNotEmpty())) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Hãy nhập cả giờ bắt đầu và giờ kết thúc, hoặc bỏ trống cả hai.",
                    "Enter both start and end time, or leave both empty."
                )
            )
        }
        var startMs: Long? = null
        var endMs: Long? = null
        if (st.isNotEmpty() && en.isNotEmpty()) {
            val range = LedgerValidator.parseTimeRangeToEpochMillis(newDateLocal, st, en, zoneId)
                ?: return ConfirmationActionResult.Invalid(
                    locale.tr(
                        "Giờ bắt đầu/kết thúc không hợp lệ (định dạng HH:mm).",
                        "Invalid start/end time (expected HH:mm format)."
                    )
                )
            startMs = range.first
            endMs = range.second
        }
        val effectiveSource = if (existing.source == "timer" && startMs != null &&
            startMs == existing.startedAt && endMs == existing.endedAt
        ) {
            "timer"
        } else {
            "manual"
        }
        val origPlanStart = preservedPlanStart(existing)
        val origPlanEnd = preservedPlanEnd(existing)
        val origPlanDur = preservedPlanDuration(existing)

        // Dựng bản ghi trước mà chưa chặn overlap nếu cần mở hộp thoại BREAK/PARALLEL
        val validatedNoOverlap = LedgerValidator.validateAndBuildRecord(
            id = existing.id,
            source = effectiveSource,
            rawTitle = newTitle,
            rawCategory = newCategoryKey,
            dateLocal = newDateLocal,
            inputDurationMinutes = if (startMs != null && endMs != null) null else newDurationMinutes,
            startedAt = startMs,
            endedAt = endMs,
            existingRecords = emptyList(),
            activeTimer = null,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId,
            idempotencyKey = existing.idempotencyKey,
            excludeRecordId = existing.id,
            convertFutureToPlanned = allowFutureAsPlanned,
            tagId = newTagId,
            plannedStartedAt = origPlanStart,
            plannedEndedAt = origPlanEnd,
            plannedDurationSeconds = origPlanDur,
            isMarkedWaste = newMarkedWaste,
            taskId = existing.taskId,
            habitId = existing.habitId,
            locale = locale
        )
        val built = when (validatedNoOverlap) {
            is ValidationResult.Invalid -> return ConfirmationActionResult.Invalid(validatedNoOverlap.message)
            is ValidationResult.Valid -> validatedNoOverlap.record
        }
        if (!allowFutureAsPlanned && existing.layer != TimeLayer.PLANNED && built.layer == TimeLayer.PLANNED) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Không thể dời hoạt động thực tế sang khung giờ tương lai (tránh tự chuyển thành Dự kiến). Hãy tạo mới ở mục Dự kiến.",
                    "Cannot move an actual activity to a future window. Create a new Planned item instead."
                )
            )
        }
        val hadPlan = hasExplicitPlan(existing)
        val confState = when (built.layer) {
            TimeLayer.PLANNED -> ConfirmationState.PLANNED.name
            TimeLayer.ACTIVE -> ConfirmationState.DOING.name
            else -> if (hadPlan) ConfirmationState.ADJUSTED.name else ConfirmationState.COMPLETED.name
        }
        val candidate = built.copy(
            createdAt = existing.createdAt,
            confirmationStateRaw = confState,
            overlapResolutionRaw = if (existing.isNeedsReconciliation) null else existing.overlapResolutionRaw,
            relationGroupId = if (existing.isNeedsReconciliation) null else existing.relationGroupId,
            overlapWithTitle = null
        )
        if (candidate.layer != TimeLayer.PLANNED && startMs != null && endMs != null) {
            val conflicts = ActivityBreakEngine.findAllOverlaps(
                startMs = startMs,
                endMs = endMs,
                existingRecords = existingRecords,
                activeTimer = if (effectiveSource == "timer") null else activeTimer,
                nowEpochMs = nowEpochMs,
                excludeRecordIds = setOf(existing.id),
                ignoreParallelGroupId = candidate.relationGroupId
            )
            if (conflicts.isNotEmpty()) {
                return ConfirmationActionResult.Overlap(candidate, conflicts)
            }
        }
        return ConfirmationActionResult.Applied(
            listOf(candidate),
            locale.tr(
                "Đã lưu điều chỉnh \"${candidate.title}\".",
                "Saved changes to \"${candidate.title}\"."
            )
        )
    }

    /** Kết thúc sớm / gián đoạn (INTERRUPTED): giữ phần thực tế từ startedAt tới actualEndedAtMs. */
    fun interruptRecord(
        existing: LedgerRecord,
        actualEndedAtMs: Long,
        existingRecords: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        nowEpochMs: Long,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (existing.isCancelled) {
            return ConfirmationActionResult.Invalid(locale.tr("Hoạt động đã bị hủy.", "This activity was cancelled."))
        }
        val start = existing.startedAt
            ?: return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Chỉ hoạt động có mốc giờ mới ghi nhận điểm gián đoạn theo giờ.",
                    "Only timed activities support marking a stop time."
                )
            )
        if (start > nowEpochMs) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Hoạt động chưa bắt đầu; hãy dùng Hủy nếu không diễn ra.",
                    "Activity hasn't started yet; choose Cancel if it won't happen."
                )
            )
        }
        val cappedEnd = minOf(actualEndedAtMs, nowEpochMs)
        if (cappedEnd - start < 60_000L) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Thời gian đã diễn ra dưới 1 phút; hãy dùng Hủy kế hoạch nếu không thực hiện.",
                    "Elapsed time is under 1 minute; cancel the plan if it didn't happen."
                )
            )
        }
        val actualSeconds = ((cappedEnd - start) / 1000L).coerceAtMost(86_400L)
        val effectiveDate = Instant.ofEpochMilli(start).atZone(zoneId).toLocalDate().toString()
        val candidate = existing.copy(
            layer = TimeLayer.REPORTED_TIMED,
            status = "CONFIRMED",
            date = effectiveDate,
            endedAt = cappedEnd,
            durationSeconds = actualSeconds,
            userConfirmedAt = nowEpochMs,
            confirmationStateRaw = ConfirmationState.INTERRUPTED.name,
            plannedStartedAt = preservedPlanStart(existing),
            plannedEndedAt = preservedPlanEnd(existing),
            plannedDurationSeconds = preservedPlanDuration(existing),
            overlapResolutionRaw = if (existing.isNeedsReconciliation) null else existing.overlapResolutionRaw,
            overlapWithTitle = null
        )
        val conflicts = ActivityBreakEngine.findAllOverlaps(
            startMs = start,
            endMs = cappedEnd,
            existingRecords = existingRecords,
            activeTimer = activeTimer,
            nowEpochMs = nowEpochMs,
            excludeRecordIds = setOf(existing.id),
            ignoreParallelGroupId = candidate.relationGroupId
        )
        return if (conflicts.isNotEmpty()) {
            ConfirmationActionResult.Overlap(candidate, conflicts)
        } else {
            ConfirmationActionResult.Applied(
                listOf(candidate),
                locale.tr(
                    "Đã ghi nhận gián đoạn / kết thúc sớm \"${candidate.title}\".",
                    "Recorded early stop for \"${candidate.title}\"."
                )
            )
        }
    }

    /** Tiếp tục hoạt động (kéo dài giờ kết thúc mới > nowEpochMs -> DOING / ACTIVE). */
    fun continueRecord(
        existing: LedgerRecord,
        newEndedAtMs: Long,
        existingRecords: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        nowEpochMs: Long,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (existing.isCancelled) {
            return ConfirmationActionResult.Invalid(locale.tr("Hoạt động đã bị hủy.", "This activity was cancelled."))
        }
        val start = existing.startedAt ?: nowEpochMs
        if (newEndedAtMs <= nowEpochMs) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Giờ kết thúc mới phải lớn hơn thời điểm hiện tại.",
                    "New end time must be later than now."
                )
            )
        }
        val totalSecs = ((newEndedAtMs - start) / 1000L)
        if (totalSecs < 60L || totalSecs > 86_400L) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Tổng thời lượng sau khi tiếp tục phải từ 1 phút đến 24 giờ.",
                    "Total duration after extending must be between 1 minute and 24 hours."
                )
            )
        }
        val effectiveDate = Instant.ofEpochMilli(start).atZone(zoneId).toLocalDate().toString()
        val candidate = existing.copy(
            layer = TimeLayer.ACTIVE,
            status = "ACTIVE",
            date = effectiveDate,
            startedAt = start,
            endedAt = newEndedAtMs,
            durationSeconds = totalSecs,
            userConfirmedAt = nowEpochMs,
            confirmationStateRaw = ConfirmationState.DOING.name,
            plannedStartedAt = preservedPlanStart(existing),
            plannedEndedAt = preservedPlanEnd(existing),
            plannedDurationSeconds = preservedPlanDuration(existing),
            overlapResolutionRaw = if (existing.isNeedsReconciliation) null else existing.overlapResolutionRaw,
            overlapWithTitle = null
        )
        val conflicts = ActivityBreakEngine.findAllOverlaps(
            startMs = start,
            endMs = newEndedAtMs,
            existingRecords = existingRecords,
            activeTimer = activeTimer,
            nowEpochMs = nowEpochMs,
            excludeRecordIds = setOf(existing.id),
            ignoreParallelGroupId = candidate.relationGroupId
        )
        return if (conflicts.isNotEmpty()) {
            ConfirmationActionResult.Overlap(candidate, conflicts)
        } else {
            ConfirmationActionResult.Applied(
                listOf(candidate),
                locale.tr(
                    "Tiếp tục \"${candidate.title}\"; sẽ nhắc xác nhận lại khi tới giờ kết thúc mới.",
                    "Extended \"${candidate.title}\"; we'll remind you to confirm at the new end time."
                )
            )
        }
    }

    /**
     * Điều chỉnh nhanh thời lượng cho bản ghi Dự kiến ([TimeLayer.PLANNED]) bằng tay cầm ± phút.
     * Tuyệt đối KHÔNG sửa bản ghi đã ghi nhận (MEASURED / REPORTED / ACTIVE) hay bản ghi Đã hủy.
     */
    fun resizePlannedRecord(
        existing: LedgerRecord,
        deltaMinutes: Int,
        nowEpochMs: Long,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (existing.isCancelled || existing.resolveLayerAt(nowEpochMs) != TimeLayer.PLANNED) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Chỉ điều chỉnh nhanh thời lượng cho hoạt động Dự kiến.",
                    "Quick duration resize is only available for Planned activities."
                )
            )
        }
        val currentMinutes = ((existing.durationSeconds + 30L) / 60L).toInt().coerceAtLeast(1)
        val newMinutes = currentMinutes + deltaMinutes
        if (newMinutes < 5) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Hoạt động dự kiến cần tối thiểu 5 phút.",
                    "A planned activity must be at least 5 minutes."
                )
            )
        }
        if (newMinutes > 1440) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Hoạt động dự kiến tối đa 24 giờ trong một thẻ.",
                    "A planned activity cannot exceed 24 hours."
                )
            )
        }
        val hasTimedRange = existing.startedAt != null && existing.endedAt != null
        val newStart = existing.startedAt
        val newEnd = newStart?.plus(newMinutes * 60_000L)
        val built = LedgerValidator.validateAndBuildRecord(
            id = existing.id,
            source = existing.source,
            rawTitle = existing.title,
            rawCategory = existing.category.key,
            dateLocal = existing.date,
            inputDurationMinutes = if (hasTimedRange) null else newMinutes,
            startedAt = newStart,
            endedAt = newEnd,
            existingRecords = emptyList(),
            activeTimer = null,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId,
            idempotencyKey = existing.idempotencyKey,
            excludeRecordId = existing.id,
            convertFutureToPlanned = true,
            tagId = existing.tagId,
            plannedStartedAt = newStart,
            plannedEndedAt = newEnd,
            plannedDurationSeconds = newMinutes * 60L,
            taskId = existing.taskId,
            habitId = existing.habitId,
            locale = locale
        )
        return when (built) {
            is ValidationResult.Invalid -> ConfirmationActionResult.Invalid(built.message)
            is ValidationResult.Valid -> {
                val updated = built.record.copy(
                    createdAt = existing.createdAt,
                    confirmationStateRaw = ConfirmationState.PLANNED.name,
                    plannedStartedAt = newStart,
                    plannedEndedAt = newEnd,
                    plannedDurationSeconds = newMinutes * 60L,
                    taskId = existing.taskId,
                    habitId = existing.habitId
                )
                val durStr = LedgerAnalyticsCalculator.formatCompactDurationSeconds(updated.durationSeconds, locale)
                ConfirmationActionResult.Applied(
                    updatedRecords = listOf(updated),
                    messageVi = locale.tr(
                        "Đã điều chỉnh dự kiến \"${updated.title}\" thành $durStr.",
                        "Updated planned duration for \"${updated.title}\" to $durStr."
                    )
                )
            }
        }
    }

    /**
     * Dịch khung giờ cho bản ghi Dự kiến ([TimeLayer.PLANNED]) theo bước ± phút mà vẫn giữ nguyên thời lượng.
     * Tuyệt đối KHÔNG sửa bản ghi thực tế đã ghi nhận hay bản ghi Đã hủy.
     */
    fun shiftPlannedRecord(
        existing: LedgerRecord,
        deltaMinutes: Int,
        nowEpochMs: Long,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (deltaMinutes == 0) {
            return ConfirmationActionResult.Applied(
                listOf(existing),
                locale.tr("Khung giờ không đổi.", "Time window unchanged.")
            )
        }
        val isPlannedRecord = (existing.layer == TimeLayer.PLANNED ||
            existing.status.equals("PLANNED", ignoreCase = true)) && !existing.isCancelled
        if (!isPlannedRecord) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Chỉ dùng nút dịch khung giờ cho hoạt động Dự kiến.",
                    "Time shifting is only available for Planned activities."
                )
            )
        }
        val oldStart = existing.startedAt
        val oldEnd = existing.endedAt
        if (oldStart == null || oldEnd == null || oldEnd <= oldStart) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Mục này chưa có mốc giờ cố định để dịch; hãy bấm Điều chỉnh.",
                    "This item has no fixed time range to shift; tap Edit instead."
                )
            )
        }
        val deltaMs = deltaMinutes.toLong() * 60_000L
        val newStart = oldStart + deltaMs
        val newEnd = oldEnd + deltaMs
        val newDateLocal = Instant.ofEpochMilli(newStart).atZone(zoneId).toLocalDate().toString()
        val durSecs = ((newEnd - newStart) / 1000L).coerceIn(60L, 86_400L)
        val built = LedgerValidator.validateAndBuildRecord(
            id = existing.id,
            source = existing.source,
            rawTitle = existing.title,
            rawCategory = existing.category.key,
            dateLocal = newDateLocal,
            inputDurationMinutes = null,
            startedAt = newStart,
            endedAt = newEnd,
            existingRecords = emptyList(),
            activeTimer = null,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId,
            idempotencyKey = existing.idempotencyKey,
            excludeRecordId = existing.id,
            convertFutureToPlanned = true,
            tagId = existing.tagId,
            plannedStartedAt = newStart,
            plannedEndedAt = newEnd,
            plannedDurationSeconds = durSecs,
            taskId = existing.taskId,
            habitId = existing.habitId,
            locale = locale
        )
        return when (built) {
            is ValidationResult.Invalid -> ConfirmationActionResult.Invalid(built.message)
            is ValidationResult.Valid -> {
                val updated = built.record.copy(
                    layer = TimeLayer.PLANNED,
                    status = "PLANNED",
                    createdAt = existing.createdAt,
                    confirmationStateRaw = ConfirmationState.PLANNED.name,
                    plannedStartedAt = newStart,
                    plannedEndedAt = newEnd,
                    plannedDurationSeconds = durSecs,
                    taskId = existing.taskId,
                    habitId = existing.habitId
                )
                val formatter = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
                val startHm = formatter.format(Instant.ofEpochMilli(newStart).atZone(zoneId))
                val endHm = formatter.format(Instant.ofEpochMilli(newEnd).atZone(zoneId))
                val durStr = LedgerAnalyticsCalculator.formatCompactDurationSeconds(durSecs, locale)
                ConfirmationActionResult.Applied(
                    updatedRecords = listOf(updated),
                    messageVi = locale.tr(
                        "Đã dịch khung giờ \"${updated.title}\" sang ${startHm}–${endHm} (giữ nguyên $durStr).",
                        "Shifted \"${updated.title}\" to ${startHm}–${endHm} (kept $durStr)."
                    )
                )
            }
        }
    }

    /** Hủy hoạt động (CANCELLED): 0s thực tế, không chiếm overlap, giữ bản ghi cho AI Coach phân tích. */
    fun cancelRecord(
        existing: LedgerRecord,
        nowEpochMs: Long,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        val cancelled = existing.copy(
            layer = TimeLayer.PLANNED,
            status = "CANCELLED",
            userConfirmedAt = nowEpochMs,
            confirmationStateRaw = ConfirmationState.CANCELLED.name,
            plannedStartedAt = preservedPlanStart(existing),
            plannedEndedAt = preservedPlanEnd(existing),
            plannedDurationSeconds = preservedPlanDuration(existing),
            overlapResolutionRaw = OverlapResolution.NONE.name,
            overlapWithTitle = null
        )
        return ConfirmationActionResult.Applied(
            listOf(cancelled),
            locale.tr(
                "Đã đánh dấu hủy \"${existing.title}\" (không tính vào thực tế).",
                "Cancelled \"${existing.title}\" (excluded from actuals)."
            )
        )
    }

    /**
     * Di chuyển giờ hoặc kéo cạnh chỉnh thời lượng trực tiếp trên lịch.
     * Tuân thủ bất biến tách bạch Dự kiến vs Thực tế:
     * - Bản ghi Dự kiến (PLANNED) chỉ cập nhật khung giờ dự kiến mà KHÔNG đụng hay tạo bản ghi lịch sử thực tế.
     * - Bản ghi Thực tế / Đang diễn ra đi qua [adjustRecord] + kiểm tra chồng lấn [ActivityBreakEngine].
     */
    fun moveOrResizeScheduleBlock(
        existing: LedgerRecord,
        newDateLocal: String,
        newStartHm: String,
        newEndHm: String,
        existingRecords: List<LedgerRecord>,
        activeTimer: ActiveTimerSession? = null,
        nowEpochMs: Long,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): ConfirmationActionResult {
        if (existing.isCancelled) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Hoạt động đã bị hủy, không thể kéo đổi giờ.",
                    "Cancelled activities cannot be moved or resized."
                )
            )
        }
        val parsed = LedgerValidator.parseTimeRangeToEpochMillis(newDateLocal, newStartHm, newEndHm, zoneId)
            ?: return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Khung giờ mới không hợp lệ ($newStartHm – $newEndHm).",
                    "Invalid time range ($newStartHm – $newEndHm)."
                )
            )
        val durSecs = (parsed.second - parsed.first) / 1000L
        if (durSecs < 5 * 60L) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Thời lượng tối thiểu khi kéo trên lịch là 5 phút.",
                    "Minimum duration when dragging on the schedule is 5 minutes."
                )
            )
        }
        if (durSecs > 86_400L) {
            return ConfirmationActionResult.Invalid(
                locale.tr(
                    "Một hoạt động trên lịch không vượt quá 24 giờ.",
                    "A scheduled activity cannot exceed 24 hours."
                )
            )
        }

        val isPlanOnly = existing.layer == TimeLayer.PLANNED || existing.status.equals("PLANNED", ignoreCase = true)
        if (isPlanOnly) {
            val built = LedgerValidator.validateAndBuildRecord(
                id = existing.id,
                source = existing.source,
                rawTitle = existing.title,
                rawCategory = existing.category.key,
                dateLocal = newDateLocal,
                inputDurationMinutes = null,
                startedAt = parsed.first,
                endedAt = parsed.second,
                existingRecords = emptyList(),
                activeTimer = null,
                nowEpochMs = nowEpochMs,
                zoneId = zoneId,
                idempotencyKey = existing.idempotencyKey,
                excludeRecordId = existing.id,
                convertFutureToPlanned = true,
                tagId = existing.tagId,
                plannedStartedAt = parsed.first,
                plannedEndedAt = parsed.second,
                plannedDurationSeconds = durSecs,
                taskId = existing.taskId,
                habitId = existing.habitId,
                locale = locale
            )
            return when (built) {
                is ValidationResult.Invalid -> ConfirmationActionResult.Invalid(built.message)
                is ValidationResult.Valid -> {
                    val updated = built.record.copy(
                        layer = TimeLayer.PLANNED,
                        status = "PLANNED",
                        createdAt = existing.createdAt,
                        confirmationStateRaw = ConfirmationState.PLANNED.name,
                        plannedStartedAt = parsed.first,
                        plannedEndedAt = parsed.second,
                        plannedDurationSeconds = durSecs,
                        taskId = existing.taskId,
                        habitId = existing.habitId
                    )
                    ConfirmationActionResult.Applied(
                        updatedRecords = listOf(updated),
                        messageVi = locale.tr(
                            "Đã cập nhật lịch dự kiến \"${updated.title}\" (${newStartHm}–${newEndHm}).",
                            "Updated planned block \"${updated.title}\" (${newStartHm}–${newEndHm})."
                        )
                    )
                }
            }
        }

        return adjustRecord(
            existing = existing,
            newTitle = existing.title,
            newCategoryKey = existing.category.key,
            newDateLocal = newDateLocal,
            newDurationMinutes = null,
            newStartHm = newStartHm,
            newEndHm = newEndHm,
            allowFutureAsPlanned = false,
            existingRecords = existingRecords,
            activeTimer = activeTimer,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId,
            locale = locale
        )
    }

    /** Tạo nội dung xác nhận xóa công việc, luôn nêu rõ tên việc và tác động tới các bước con. */
    fun buildTaskDeleteCopy(task: TaskItem, locale: AppLocale = AppLocale.VI): DeleteConfirmationCopy {
        val subtaskNotice = if (task.subtasks.isNotEmpty()) {
            locale.tr(
                "Toàn bộ ${task.subtasks.size} bước con của công việc này cũng sẽ bị xóa vĩnh viễn.",
                "All ${task.subtasks.size} subtasks of this task will also be permanently deleted."
            )
        } else {
            locale.tr(
                "Mọi bước con (nếu có) của công việc này cũng sẽ bị xóa vĩnh viễn.",
                "Any subtasks of this task will also be permanently deleted."
            )
        }
        return DeleteConfirmationCopy(
            titleVi = locale.tr("Xóa công việc?", "Delete task?"),
            messageVi = locale.tr(
                "Bạn có chắc chắn muốn xóa công việc \"${task.title}\"? $subtaskNotice Các phiên thực tế đã đo hoặc đã ghi trên Lịch vẫn được giữ nguyên.",
                "Delete \"${task.title}\"? $subtaskNotice Existing measured sessions and logged schedule records will be kept."
            ),
            confirmLabelVi = locale.tr("Xóa", "Delete"),
            cancelLabelVi = locale.tr("Hủy", "Cancel")
        )
    }

    /** Tạo nội dung xác nhận xóa bản ghi Sổ cái, phân biệt rõ Lịch dự kiến vs Bản ghi thực tế và tác động tới tổng giờ đã ghi. */
    fun buildRecordDeleteCopy(
        record: LedgerRecord,
        nowEpochMs: Long,
        todayDateLocal: String,
        zoneId: ZoneId,
        locale: AppLocale = AppLocale.VI
    ): DeleteConfirmationCopy {
        val resolvedLayer = record.resolveLayerAt(nowEpochMs, todayDateLocal)
        val recZone = runCatching { ZoneId.of(record.timezone) }.getOrDefault(zoneId)
        val hmFmt = DateTimeFormatter.ofPattern("HH:mm")
        val windowSuffix = if (record.startedAt != null && record.endedAt != null) {
            val s = Instant.ofEpochMilli(record.startedAt).atZone(recZone).format(hmFmt)
            val e = Instant.ofEpochMilli(record.endedAt).atZone(recZone).format(hmFmt)
            " ($s–$e)"
        } else {
            ""
        }
        val durText = LedgerAnalyticsCalculator.formatCompactDurationSeconds(record.durationSeconds, locale)
        val actualSecs = record.actualElapsedSecondsAt(nowEpochMs, todayDateLocal)
        val actualText = LedgerAnalyticsCalculator.formatCompactDurationSeconds(actualSecs, locale)
        val confirmLbl = locale.tr("Xóa", "Delete")
        val cancelLbl = locale.tr("Hủy", "Cancel")

        return when {
            resolvedLayer == TimeLayer.PLANNED || record.isCancelled -> DeleteConfirmationCopy(
                titleVi = locale.tr("Xóa lịch dự kiến?", "Delete planned activity?"),
                messageVi = locale.tr(
                    "Bạn có chắc chắn muốn xóa lịch dự kiến \"${record.title}\"$windowSuffix ($durText)? Mục này chưa tính vào giờ thực tế, nên tổng giờ đã ghi (kể cả các phiên đã đo) vẫn được giữ nguyên.",
                    "Delete planned item \"${record.title}\"$windowSuffix ($durText)? It isn't counted in actual time, so your logged totals stay intact."
                ),
                confirmLabelVi = confirmLbl,
                cancelLabelVi = cancelLbl
            )
            resolvedLayer == TimeLayer.ACTIVE -> DeleteConfirmationCopy(
                titleVi = locale.tr("Xóa hoạt động đang diễn ra?", "Delete active activity?"),
                messageVi = if (actualSecs > 0L) {
                    locale.tr(
                        "Bạn có chắc chắn muốn xóa hoạt động đang diễn ra \"${record.title}\"$windowSuffix? Phần đã tính thực tế ($actualText) sẽ bị trừ khỏi tổng giờ đã ghi của ngày ${record.date}.",
                        "Delete active entry \"${record.title}\"$windowSuffix? Its recorded portion ($actualText) will be removed from ${record.date}'s total."
                    )
                } else {
                    locale.tr(
                        "Bạn có chắc chắn muốn xóa hoạt động \"${record.title}\"$windowSuffix? Mục này chưa cộng vào tổng giờ đã ghi nên tổng giờ thực tế không đổi.",
                        "Delete \"${record.title}\"$windowSuffix? Nothing has been added to actual totals yet."
                    )
                },
                confirmLabelVi = confirmLbl,
                cancelLabelVi = cancelLbl
            )
            record.isNeedsReconciliation -> DeleteConfirmationCopy(
                titleVi = locale.tr("Xóa bản ghi chờ đối soát?", "Delete record pending review?"),
                messageVi = locale.tr(
                    "Bạn có chắc chắn muốn xóa bản ghi \"${record.title}\"$windowSuffix ($durText)? Mục này đang chờ đối soát (chưa tính vào tổng giờ đã ghi) nên tổng giờ đã ghi không đổi.",
                    "Delete \"${record.title}\"$windowSuffix ($durText)? It is awaiting overlap review and hasn't been counted in actual totals."
                ),
                confirmLabelVi = confirmLbl,
                cancelLabelVi = cancelLbl
            )
            else -> {
                val kindLbl = when (resolvedLayer) {
                    TimeLayer.MEASURED -> locale.tr("đã đo", "measured")
                    TimeLayer.REPORTED_TIMED -> locale.tr("đã ghi có giờ", "logged timed")
                    else -> locale.tr("chưa gắn giờ", "untimed")
                }
                val impactMsg = if (resolvedLayer == TimeLayer.REPORTED_UNTIMED) {
                    locale.tr(
                        "Thời lượng $durText này sẽ bị trừ khỏi tổng giờ đã ghi của ngày ${record.date}.",
                        "$durText will be subtracted from ${record.date}'s total."
                    )
                } else {
                    locale.tr(
                        "Phần thực tế $actualText này sẽ bị trừ khỏi tổng giờ đã ghi của ngày ${record.date}.",
                        "$actualText of recorded time will be subtracted from ${record.date}'s total."
                    )
                }
                DeleteConfirmationCopy(
                    titleVi = locale.tr("Xóa bản ghi thực tế?", "Delete actual record?"),
                    messageVi = locale.tr(
                        "Bạn có chắc chắn muốn xóa bản ghi thực tế ($kindLbl) \"${record.title}\"$windowSuffix ($durText)? $impactMsg",
                        "Delete $kindLbl record \"${record.title}\"$windowSuffix ($durText)? $impactMsg"
                    ),
                    confirmLabelVi = confirmLbl,
                    cancelLabelVi = cancelLbl
                )
            }
        }
    }

    /** Dựng thông tin hiển thị việc gốc khi mở lại lịch hoặc bản ghi có gắn taskId. */
    fun buildLinkedTaskDisplay(
        record: LedgerRecord,
        linkedTask: TaskItem?,
        locale: AppLocale = AppLocale.VI
    ): LinkedTaskDisplay? {
        if (record.taskId.isNullOrBlank()) return null
        if (linkedTask == null) {
            return LinkedTaskDisplay(
                labelVi = locale.tr("Thuộc công việc: (việc gốc đã bị xóa)", "Linked task: (original task deleted)"),
                detailVi = null,
                isMissingTask = true
            )
        }
        val detailParts = buildList {
            linkedTask.dueDateLocal?.takeIf { it.isNotBlank() }?.let { d ->
                val shortDate = if (d.length >= 10) d.substring(5) else d
                val duePrefix = locale.tr("Hạn", "Due")
                add(if (!linkedTask.dueTimeLocal.isNullOrBlank()) "$duePrefix $shortDate ${linkedTask.dueTimeLocal}" else "$duePrefix $shortDate")
            }
            if (linkedTask.isDone) add(locale.tr("Đã hoàn thành", "Completed"))
        }.joinToString(" · ").takeIf { it.isNotBlank() }
        return LinkedTaskDisplay(
            labelVi = locale.tr("Thuộc công việc: ${linkedTask.title}", "Linked task: ${linkedTask.title}"),
            detailVi = detailParts,
            isMissingTask = false
        )
    }
}
