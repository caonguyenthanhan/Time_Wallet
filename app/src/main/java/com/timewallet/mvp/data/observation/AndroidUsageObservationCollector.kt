package com.timewallet.mvp.data.observation

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Process
import android.provider.Settings
import com.timewallet.mvp.data.local.AppCategoryRuleEntity
import com.timewallet.mvp.data.local.ObservationSyncWindowEntity
import com.timewallet.mvp.data.local.ObservedAppSessionEntity
import com.timewallet.mvp.data.local.ObservedScreenSessionEntity
import com.timewallet.mvp.data.local.TimeWalletDatabase
import com.timewallet.mvp.data.local.TimerAndSettingsStore
import com.timewallet.mvp.domain.observation.AppCategoryClassifier
import com.timewallet.mvp.domain.observation.ObservationSyncStatus
import com.timewallet.mvp.domain.observation.ObservationSyncWindow
import com.timewallet.mvp.domain.observation.RawUsageEvent
import com.timewallet.mvp.domain.observation.RawUsageEventType
import com.timewallet.mvp.domain.observation.UsageEventsReconstructor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.max

data class ObservationSyncResult(
    val status: ObservationSyncStatus,
    val eventCount: Int = 0,
    val appSessionsWritten: Int = 0,
    val screenSessionsWritten: Int = 0,
    val hasRetentionGap: Boolean = false
)

/**
 * Bộ thu thập dữ liệu quan sát thụ động trên Android (`UsageStatsManager.queryEvents`).
 *
 * Nguyên tắc:
 * - Local-first, không đọc nội dung màn hình / tin nhắn / URL.
 * - Chỉ đồng bộ tăng dần (incremental cursor + overlap buffer 10 phút) để tiết kiệm pin & RAM.
 * - Không bao giờ ghi đè quy tắc `USER_CONFIRMED` hay bản ghi trong `ledger_records`.
 * - Ghi nhận minh bạch mọi khoảng mất quyền hoặc thiếu dữ liệu OS (`observation_sync_windows`).
 */
object AndroidUsageObservationCollector {

    private const val INITIAL_LOOKBACK_DAYS = 7L
    private const val MAX_LOOKBACK_DAYS = 14L
    private const val OVERLAP_BUFFER_MS = 10L * 60_000L
    private const val RETENTION_DB_DAYS = 60L

    private val syncMutex = Mutex()

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun buildUsageAccessSettingsIntent(context: Context): Intent {
        val withPkg = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return if (withPkg.resolveActivity(context.packageManager) != null) {
            withPkg
        } else {
            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
    }

    suspend fun syncNow(
        context: Context,
        nowMs: Long = System.currentTimeMillis()
    ): ObservationSyncResult = syncMutex.withLock {
        withContext(Dispatchers.IO) {
            val appContext = context.applicationContext
            val store = TimerAndSettingsStore(appContext)
            val dao = TimeWalletDatabase.getInstance(appContext).observationDao()

            if (!store.isAutoObservationEnabled()) {
                val latest = dao.getLatestSyncWindow()
                if (latest == null || latest.status != ObservationSyncStatus.DISABLED.storageKey) {
                    dao.insertSyncWindow(
                        ObservationSyncWindowEntity.fromDomain(
                            ObservationSyncWindow(
                                id = "sync_disabled_$nowMs",
                                windowStartMs = latest?.windowEndMs ?: nowMs,
                                windowEndMs = nowMs,
                                status = ObservationSyncStatus.DISABLED,
                                eventCount = 0,
                                syncedAtMs = nowMs,
                                note = "Auto observation disabled by user"
                            )
                        )
                    )
                }
                return@withContext ObservationSyncResult(ObservationSyncStatus.DISABLED)
            }

            if (!hasUsageStatsPermission(appContext)) {
                val lastOk = dao.getLastOkSyncWindow()
                val latest = dao.getLatestSyncWindow()
                // Chỉ ghi nhận gap mất quyền nếu đã từng có sync OK trước đó hoặc chưa ghi trạng thái mất quyền gần đây
                if (lastOk != null && (latest == null || latest.status != ObservationSyncStatus.PERMISSION_MISSING.storageKey)) {
                    dao.insertSyncWindow(
                        ObservationSyncWindowEntity.fromDomain(
                            ObservationSyncWindow(
                                id = "sync_noperm_$nowMs",
                                windowStartMs = lastOk.windowEndMs,
                                windowEndMs = nowMs,
                                status = ObservationSyncStatus.PERMISSION_MISSING,
                                eventCount = 0,
                                syncedAtMs = nowMs,
                                note = "PACKAGE_USAGE_STATS not granted"
                            )
                        )
                    )
                }
                return@withContext ObservationSyncResult(ObservationSyncStatus.PERMISSION_MISSING)
            }

            val usageStatsManager = appContext.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
                ?: return@withContext ObservationSyncResult(ObservationSyncStatus.PERMISSION_MISSING)

            val lastOk = dao.getLastOkSyncWindow()
            val maxLookbackStart = nowMs - MAX_LOOKBACK_DAYS * 86_400_000L
            val clearedFloorMs = store.getObservationClearedFloorMs().coerceAtLeast(0L)
            val lowerBoundMs = max(maxLookbackStart, clearedFloorMs)
            val baseWindowStartMs = if (lastOk != null) {
                max(lastOk.windowEndMs - OVERLAP_BUFFER_MS, lowerBoundMs)
            } else {
                max(nowMs - INITIAL_LOOKBACK_DAYS * 86_400_000L, lowerBoundMs)
            }
            // Nếu có phiên app/màn hình đang vắt ngang mốc baseWindowStartMs, lùi cửa sổ về đầu phiên đó
            // để dựng lại trọn vẹn và thay thế sạch sẽ, tránh đếm trùng khi đồng bộ nối tiếp.
            val minCrossingApp = dao.getMinCrossingAppStartMs(baseWindowStartMs)
            val minCrossingScreen = dao.getMinCrossingScreenStartMs(baseWindowStartMs)
            val windowStartMs = max(
                minOf(
                    baseWindowStartMs,
                    minCrossingApp ?: baseWindowStartMs,
                    minCrossingScreen ?: baseWindowStartMs
                ),
                lowerBoundMs
            )

            if (nowMs <= windowStartMs) {
                return@withContext ObservationSyncResult(ObservationSyncStatus.OK)
            }

            val rawEvents = queryRawEvents(usageStatsManager, windowStartMs, nowMs)
            val pm = appContext.packageManager
            val labelCache = HashMap<String, String>()
            val categoryCache = HashMap<String, Int>()

            fun resolveLabel(pkg: String): String = labelCache.getOrPut(pkg) {
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(info)?.toString()?.trim().orEmpty()
                }.getOrDefault("").ifBlank { UsageEventsReconstructor.fallbackAppLabel(pkg) }
            }

            fun resolveAndroidCategory(pkg: String): Int = categoryCache.getOrPut(pkg) {
                runCatching {
                    val info = pm.getApplicationInfo(pkg, 0)
                    info.category
                }.getOrDefault(AppCategoryClassifier.ANDROID_CATEGORY_UNDEFINED)
            }

            val zoneId = ZoneId.systemDefault()
            val recon = UsageEventsReconstructor.reconstruct(
                rawEvents = rawEvents,
                windowStartMs = windowStartMs,
                windowEndMs = nowMs,
                zoneId = zoneId,
                labelResolver = ::resolveLabel
            )

            // Cập nhật quy tắc phân loại cho các app mới thấy (tuyệt đối KHÔNG ghi đè USER_CONFIRMED)
            val existingRules = dao.getAllRulesSnapshot().associate { it.packageName to it.toDomain() }
            val observedPackages = recon.appSessions.map { it.packageName }.toSet()
            val rulesToUpsert = observedPackages.mapNotNull { pkg ->
                val cur = existingRules[pkg]
                val resolved = AppCategoryClassifier.resolve(
                    packageName = pkg,
                    appLabel = resolveLabel(pkg),
                    androidCategory = resolveAndroidCategory(pkg),
                    existingRule = cur,
                    nowMs = nowMs
                )
                if (cur == null || cur.appLabel != resolved.appLabel || cur.androidCategory != resolved.androidCategory) {
                    AppCategoryRuleEntity.fromDomain(resolved)
                } else {
                    null
                }
            }
            if (rulesToUpsert.isNotEmpty()) {
                dao.upsertRules(rulesToUpsert)
            }

            dao.replaceWindowSlices(
                startMs = windowStartMs,
                endMs = nowMs,
                appSessions = recon.appSessions.map(ObservedAppSessionEntity::fromDomain),
                screenSessions = recon.screenSessions.map(ObservedScreenSessionEntity::fromDomain)
            )

            recon.retentionGap?.let { gap ->
                dao.insertSyncWindow(
                    ObservationSyncWindowEntity.fromDomain(
                        ObservationSyncWindow(
                            id = "sync_gap_${gap.startMs}_${gap.endMs}",
                            windowStartMs = gap.startMs,
                            windowEndMs = gap.endMs,
                            status = ObservationSyncStatus.OS_RETENTION_GAP,
                            eventCount = 0,
                            syncedAtMs = nowMs,
                            note = gap.reasonEn
                        )
                    )
                )
            }

            dao.insertSyncWindow(
                ObservationSyncWindowEntity.fromDomain(
                    ObservationSyncWindow(
                        id = "sync_ok_$nowMs",
                        windowStartMs = windowStartMs,
                        windowEndMs = nowMs,
                        status = ObservationSyncStatus.OK,
                        eventCount = rawEvents.size,
                        syncedAtMs = nowMs,
                        note = "sessions=${recon.appSessions.size},screens=${recon.screenSessions.size}"
                    )
                )
            )

            // Dọn dữ liệu quan sát cũ hơn 60 ngày để giữ gọn bộ nhớ máy
            val cutoffDate = Instant.ofEpochMilli(nowMs).atZone(zoneId).toLocalDate().minusDays(RETENTION_DB_DAYS).toString()
            val cutoffEpoch = Instant.ofEpochMilli(nowMs).minusSeconds(RETENTION_DB_DAYS * 86_400L).toEpochMilli()
            dao.pruneAppSessionsBefore(cutoffDate)
            dao.pruneScreenSessionsBefore(cutoffDate)
            dao.pruneSyncWindowsBefore(cutoffEpoch)

            ObservationSyncResult(
                status = ObservationSyncStatus.OK,
                eventCount = rawEvents.size,
                appSessionsWritten = recon.appSessions.size,
                screenSessionsWritten = recon.screenSessions.size,
                hasRetentionGap = recon.retentionGap != null
            )
        }
    }

    private fun queryRawEvents(
        usageStatsManager: UsageStatsManager,
        startMs: Long,
        endMs: Long
    ): List<RawUsageEvent> {
        val events = usageStatsManager.queryEvents(startMs, endMs) ?: return emptyList()
        val out = ArrayList<RawUsageEvent>(256)
        val event = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val mapped = mapEventType(event.eventType) ?: continue
            out += RawUsageEvent(
                timestampMs = event.timeStamp,
                type = mapped,
                packageName = event.packageName.orEmpty(),
                className = event.className.orEmpty()
            )
        }
        return out
    }

    @Suppress("DEPRECATION")
    private fun mapEventType(androidEventType: Int): RawUsageEventType? = when (androidEventType) {
        UsageEvents.Event.ACTIVITY_RESUMED,
        UsageEvents.Event.MOVE_TO_FOREGROUND -> RawUsageEventType.ACTIVITY_RESUMED

        UsageEvents.Event.ACTIVITY_PAUSED,
        UsageEvents.Event.MOVE_TO_BACKGROUND -> RawUsageEventType.ACTIVITY_PAUSED

        UsageEvents.Event.ACTIVITY_STOPPED -> RawUsageEventType.ACTIVITY_STOPPED
        UsageEvents.Event.SCREEN_INTERACTIVE -> RawUsageEventType.SCREEN_INTERACTIVE
        UsageEvents.Event.SCREEN_NON_INTERACTIVE -> RawUsageEventType.SCREEN_NON_INTERACTIVE
        UsageEvents.Event.KEYGUARD_HIDDEN -> RawUsageEventType.KEYGUARD_HIDDEN
        UsageEvents.Event.DEVICE_SHUTDOWN -> RawUsageEventType.DEVICE_SHUTDOWN
        UsageEvents.Event.DEVICE_STARTUP -> RawUsageEventType.DEVICE_STARTUP
        else -> null
    }
}
