package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.ConfirmationState
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.usecase.ActivityBreakEngine
import com.timewallet.mvp.domain.usecase.BreakDecision
import com.timewallet.mvp.domain.usecase.LedgerValidator
import com.timewallet.mvp.ui.PendingOverlapConflict
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletClarificationBg
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletMint
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke
import com.timewallet.mvp.ui.theme.WalletWarningBorder
import com.timewallet.mvp.ui.theme.WalletWarningText
import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Hộp thoại xác nhận kết quả thực tế khi tới giờ kết thúc dự kiến hoặc khi chạm vào bản ghi PLANNED / DOING / PENDING_CONFIRMATION.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityConfirmationDialog(
    record: LedgerRecord,
    nowEpochMs: Long = System.currentTimeMillis(),
    onDismiss: () -> Unit,
    onStartDoing: () -> Unit,
    onConfirmCompleted: () -> Unit,
    onAdjust: (title: String, startHm: String, endHm: String) -> Unit,
    onInterrupt: (actualEndHm: String) -> Unit,
    onContinue: (newEndHm: String) -> Unit,
    onCancelActivity: () -> Unit,
    tags: List<com.timewallet.mvp.domain.model.Tag> = emptyList(),
    tagSuggestions: List<com.timewallet.mvp.domain.model.Tag> = emptyList(),
    onConfirmCompletedWithTag: ((tagId: String?) -> Unit)? = null,
    onAdjustWithTag: ((title: String, startHm: String, endHm: String, tagId: String?) -> Unit)? = null
) {
    val appLocale = LocalAppLocale.current
    val zone = remember(record.timezone) { runCatching { ZoneId.of(record.timezone) }.getOrDefault(ZoneId.systemDefault()) }
    val hmFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val confState = remember(record, nowEpochMs) { record.resolveConfirmationStateAt(nowEpochMs) }
    val initStart = remember(record.startedAt) {
        record.startedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFmt) } ?: ""
    }
    val initEnd = remember(record.endedAt) {
        record.endedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFmt) } ?: ""
    }
    val nowHm = Instant.ofEpochMilli(nowEpochMs).atZone(zone).format(hmFmt)

    var subMode by remember(record.id) { mutableStateOf("MAIN") } // MAIN | ADJUST | INTERRUPT | CONTINUE
    var editTitle by remember(record.id) { mutableStateOf(record.title) }
    var selectedTagId by remember(record.id) { mutableStateOf(record.tagId) }
    var tagQuery by remember(record.id) { mutableStateOf("") }
    var editStartHm by remember(record.id) { mutableStateOf(initStart) }
    var editEndHm by remember(record.id) { mutableStateOf(initEnd) }
    var earlyEndHm by remember(record.id) { mutableStateOf(nowHm) }
    var continueEndHm by remember(record.id) {
        val next = Instant.ofEpochMilli(maxOf(nowEpochMs, record.endedAt ?: nowEpochMs) + 30 * 60_000L).atZone(zone).format(hmFmt)
        mutableStateOf(next)
    }

    val rangeText = if (initStart.isNotBlank() && initEnd.isNotBlank()) "$initStart–$initEnd (${record.date})" else record.date
    val hasStarted = record.startedAt == null || record.startedAt <= nowEpochMs
    val actualElapsed = record.actualElapsedSecondsAt(nowEpochMs)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Text(
                text = when (confState) {
                    ConfirmationState.PENDING_CONFIRMATION -> tr("Đã tới giờ xác nhận", "Ready to confirm")
                    ConfirmationState.DOING -> tr("Hoạt động đang diễn ra", "In progress")
                    ConfirmationState.PLANNED -> tr("Hoạt động dự kiến", "Planned activity")
                    else -> tr("Xác nhận hoạt động", "Confirm activity")
                },
                fontSize = 17.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WalletSoftNeutral)
                        .border(1.dp, WalletStroke, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val selectedTag = selectedTagId?.let { id -> (tags + tagSuggestions).firstOrNull { it.id == id } }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryBadge(category = selectedTag?.category ?: record.category, size = 28.dp)
                        Text(record.title, fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                    }
                    Text(
                        tr("Khung giờ: $rangeText · ${confState.localizedLabel(appLocale)}", "Window: $rangeText · ${confState.localizedLabel(appLocale)}"),
                        fontSize = 12.sp,
                        color = WalletMuted
                    )
                    if (selectedTag != null) {
                        Text(
                            tr("Tag đang chọn: 🏷 ${selectedTag.name}", "Selected tag: 🏷 ${selectedTag.name}"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletMintAccent
                        )
                    }
                    val elapsedFmt = AppTimeFormat.compactDuration(actualElapsed, appLocale)
                    Text(
                        tr("Đã tính thực tế hiện tại: $elapsedFmt", "Actual time logged so far: $elapsedFmt"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletMintAccent
                    )
                }

                val tagPool = tags.filter { !it.isArchived }.ifEmpty { tagSuggestions.filter { !it.isArchived } }
                if ((subMode == "MAIN" || subMode == "ADJUST") && (tagPool.isNotEmpty() || selectedTagId != null)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(tr("Tag cá nhân", "Personal tags"), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WalletMuted)
                        if (selectedTagId != null) {
                            TextButton(
                                onClick = { selectedTagId = null },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text(tr("Bỏ Tag", "Clear tag"), fontSize = 11.5.sp, color = WalletDangerText, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    TagPicker(
                        suggestions = tagSuggestions.filter { !it.isArchived }.ifEmpty { tagPool.take(8) },
                        allActiveTags = tagPool,
                        selectedTagId = selectedTagId,
                        query = tagQuery,
                        onQueryChange = { tagQuery = it },
                        onSelect = { picked -> selectedTagId = if (selectedTagId == picked) null else picked },
                        onCreateClick = null
                    )
                }

                when (subMode) {
                    "MAIN" -> {
                        if (confState == ConfirmationState.PLANNED && hasStarted) {
                            Button(
                                onClick = onStartDoing,
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF185FA5), contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(tr("Bắt đầu thực hiện (Đang diễn ra)", "Start now (In progress)"), fontWeight = FontWeight.Bold) }
                        }
                        if (hasStarted) {
                            Button(
                                onClick = {
                                    if (onConfirmCompletedWithTag != null) {
                                        onConfirmCompletedWithTag(selectedTagId)
                                    } else {
                                        onConfirmCompleted()
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(tr("Xác nhận hoàn thành", "Confirm completed"), fontWeight = FontWeight.Bold) }
                        }
                        OutlinedButton(
                            onClick = { subMode = "ADJUST" },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text(tr("Điều chỉnh giờ / kết quả thực tế", "Adjust time / actual outcome")) }
                        if (hasStarted && record.startedAt != null) {
                            OutlinedButton(
                                onClick = { subMode = "INTERRUPT" },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(tr("Gián đoạn / Kết thúc sớm", "Interrupted / Ended early")) }
                        }
                        if (record.startedAt != null) {
                            OutlinedButton(
                                onClick = { subMode = "CONTINUE" },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) { Text(tr("Tiếp tục thêm thời gian", "Extend end time")) }
                        }
                        OutlinedButton(
                            onClick = onCancelActivity,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) { Text(tr("Hủy (không diễn ra)", "Cancel (did not happen)"), color = WalletDangerText) }
                    }

                    "ADJUST" -> {
                        Text(
                            tr(
                                "Điều chỉnh thời gian hoặc tên hoạt động (giữ lịch sử kế hoạch ban đầu):",
                                "Adjust the time or activity title (keeps original planned details):"
                            ),
                            fontSize = 12.sp,
                            color = WalletMuted
                        )
                        OutlinedTextField(
                            value = editTitle,
                            onValueChange = { editTitle = it.take(110) },
                            label = { Text(tr("Tên hoạt động", "Activity title")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (record.startedAt != null || initStart.isNotBlank()) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = editStartHm,
                                    onValueChange = { editStartHm = it.trim() },
                                    label = { Text(tr("Bắt đầu (HH:mm)", "Start (HH:mm)")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedTextField(
                                    value = editEndHm,
                                    onValueChange = { editEndHm = it.trim() },
                                    label = { Text(tr("Kết thúc (HH:mm)", "End (HH:mm)")) },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { subMode = "MAIN" }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Quay lại", "Back")) }
                            Button(
                                onClick = {
                                    if (onAdjustWithTag != null) {
                                        onAdjustWithTag(editTitle, editStartHm, editEndHm, selectedTagId)
                                    } else {
                                        onAdjust(editTitle, editStartHm, editEndHm)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(tr("Lưu điều chỉnh", "Save adjustment"), fontWeight = FontWeight.Bold) }
                        }
                    }

                    "INTERRUPT" -> {
                        Text(
                            tr(
                                "Chọn mốc giờ đã dừng thực tế (giữ phần đã làm tới giờ dừng):",
                                "Set the actual stop time (keeps time worked up to that point):"
                            ),
                            fontSize = 12.sp,
                            color = WalletMuted
                        )
                        OutlinedTextField(
                            value = earlyEndHm,
                            onValueChange = { earlyEndHm = it.trim() },
                            label = { Text(tr("Giờ dừng thực tế (HH:mm)", "Actual stop time (HH:mm)")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { subMode = "MAIN" }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Quay lại", "Back")) }
                            Button(
                                onClick = { onInterrupt(earlyEndHm) },
                                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(tr("Chốt gián đoạn", "Confirm stop"), fontWeight = FontWeight.Bold) }
                        }
                    }

                    "CONTINUE" -> {
                        Text(
                            tr(
                                "Đặt giờ kết thúc dự kiến mới (hoạt động tiếp tục ở trạng thái Đang diễn ra):",
                                "Set a new planned end time (keeps activity In progress):"
                            ),
                            fontSize = 12.sp,
                            color = WalletMuted
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(30, 60, 120).forEach { addMins ->
                                val nextHm = Instant.ofEpochMilli(maxOf(nowEpochMs, record.endedAt ?: nowEpochMs) + addMins * 60_000L)
                                    .atZone(zone).format(hmFmt)
                                ChoiceChip(
                                    tr("+$addMins phút ($nextHm)", "+${addMins}m ($nextHm)"),
                                    continueEndHm == nextHm,
                                    tr("Thêm $addMins phút", "Add $addMins minutes")
                                ) {
                                    continueEndHm = nextHm
                                }
                            }
                        }
                        OutlinedTextField(
                            value = continueEndHm,
                            onValueChange = { continueEndHm = it.trim() },
                            label = { Text(tr("Giờ kết thúc mới (HH:mm)", "New end time (HH:mm)")) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(onClick = { subMode = "MAIN" }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Quay lại", "Back")) }
                            Button(
                                onClick = { onContinue(continueEndHm) },
                                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) { Text(tr("Tiếp tục", "Continue"), fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Để sau", "Later"), color = WalletMuted) }
        }
    )
}

/**
 * Hộp thoại xử lý chồng lấn / Activity Break khi phát hiện hai hoạt động giao nhau:
 * BREAK_CONFIRMED, PARALLEL_CONFIRMED, TIME_ADJUSTED, BREAK_REJECTED, PENDING.
 */
@Composable
fun OverlapResolutionDialog(
    conflict: PendingOverlapConflict,
    onDismissDiscard: () -> Unit,
    onResolve: (decision: BreakDecision, adjustedStartHm: String?, adjustedEndHm: String?) -> Unit
) {
    val appLocale = LocalAppLocale.current
    val incoming = conflict.incoming
    val zone = remember(incoming.timezone) { runCatching { ZoneId.of(incoming.timezone) }.getOrDefault(ZoneId.systemDefault()) }
    val hmFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val inStartStr = remember(incoming.startedAt) {
        incoming.startedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFmt) } ?: ""
    }
    val inEndStr = remember(incoming.endedAt) {
        incoming.endedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFmt) } ?: ""
    }
    var adjustingTime by remember(conflict) { mutableStateOf(false) }
    var adjStart by remember(conflict) { mutableStateOf(inStartStr) }
    var adjEnd by remember(conflict) { mutableStateOf(inEndStr) }

    val hasActiveTimerConflict = conflict.conflicts.any { it.id == ActivityBreakEngine.ACTIVE_TIMER_CONFLICT_ID }
    val breakPreview = remember(conflict, appLocale) {
        ActivityBreakEngine.previewBreakSummaryVi(incoming, conflict.conflicts, appLocale)
    }

    AlertDialog(
        onDismissRequest = onDismissDiscard,
        containerColor = WalletCardBg,
        title = {
            Text(tr("Phát hiện chồng lấn thời gian", "Time overlap detected"), fontSize = 16.5.sp, fontWeight = FontWeight.ExtraBold, color = WalletInk)
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(WalletClarificationBg)
                        .border(1.dp, WalletWarningBorder, RoundedCornerShape(12.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        tr("Hoạt động mới: ${incoming.title} ($inStartStr–$inEndStr)", "New activity: ${incoming.title} ($inStartStr–$inEndStr)"),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk
                    )
                    conflict.conflicts.take(3).forEach { c ->
                        val cs = c.startedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFmt) } ?: "?"
                        val ce = c.endedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFmt) } ?: "?"
                        Text(tr("Trùng với: ${c.title} ($cs–$ce)", "Overlaps with: ${c.title} ($cs–$ce)"), fontSize = 12.sp, color = WalletWarningText)
                    }
                    if (conflict.remainingChatDraftIds.isNotEmpty()) {
                        val rem = conflict.remainingChatDraftIds.size
                        Text(
                            tr(
                                "Còn $rem đề xuất kế tiếp trong lượt chat đang chờ xử lý sau bước này.",
                                "$rem more proposal(s) from this chat turn are queued after this step."
                            ),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium,
                            color = WalletMuted
                        )
                    }
                }

                if (!adjustingTime) {
                    if (!hasActiveTimerConflict) {
                        Button(
                            onClick = { onResolve(BreakDecision.BREAK_CONFIRMED, null, null) },
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Text(tr("Đây là khoảng nghỉ xen giữa", "This was an inserted break"), fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(breakPreview, fontSize = 11.sp, color = Color.White.copy(alpha = 0.9f))
                            }
                        }
                        OutlinedButton(
                            onClick = { onResolve(BreakDecision.PARALLEL_CONFIRMED, null, null) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                        ) {
                            Text(
                                tr(
                                    "Diễn ra song song (giữ đủ giờ mỗi việc, không cộng trùng quỹ ngày)",
                                    "Parallel activities (keep both durations, don't double-count daily clock)"
                                ),
                                fontSize = 12.sp
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { adjustingTime = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(tr("Chỉnh lại khoảng giờ", "Adjust time window")) }
                    OutlinedButton(
                        onClick = { onResolve(BreakDecision.BREAK_REJECTED, null, null) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(tr("Không phải khoảng nghỉ (cần làm rõ sau)", "Not a break (review later)"), fontSize = 12.sp) }
                    OutlinedButton(
                        onClick = { onResolve(BreakDecision.PENDING, null, null) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) { Text(tr("Để sau (giữ ở trạng thái chờ đối soát)", "Decide later (keep pending review)"), fontSize = 12.sp) }
                } else {
                    Text(
                        tr("Chỉnh lại giờ bắt đầu / kết thúc cho \"${incoming.title}\":", "Adjust start / end time for \"${incoming.title}\":"),
                        fontSize = 12.sp,
                        color = WalletMuted
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = adjStart,
                            onValueChange = { adjStart = it.trim() },
                            label = { Text(tr("Bắt đầu (HH:mm)", "Start (HH:mm)")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = adjEnd,
                            onValueChange = { adjEnd = it.trim() },
                            label = { Text(tr("Kết thúc (HH:mm)", "End (HH:mm)")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(onClick = { adjustingTime = false }, modifier = Modifier.weight(1f).heightIn(min = 48.dp)) { Text(tr("Quay lại", "Back")) }
                        Button(
                            onClick = { onResolve(BreakDecision.TIME_ADJUSTED, adjStart, adjEnd) },
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) { Text(tr("Áp dụng giờ mới", "Apply new time"), fontWeight = FontWeight.Bold) }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismissDiscard) { Text(tr("Hủy bỏ (không lưu)", "Discard (do not save)"), color = WalletMuted) }
        }
    )
}
