package com.timewallet.mvp.domain.observation

import com.timewallet.mvp.domain.i18n.AppLocale

/**
 * 4 loại dữ liệu cốt lõi của Wally Zero Input (bắt buộc tách bạch):
 * - PLANNED: Hoạt động dự kiến.
 * - OBSERVED: Hoạt động hệ thống quan sát trực tiếp từ Android.
 * - CONFIRMED: Hoạt động hoặc quy tắc phân loại do người dùng xác nhận (ưu tiên cao nhất, không bao giờ bị ghi đè bởi suy luận).
 * - INFERRED: Nhóm phân loại hoặc mẫu hành vi hệ thống suy luận (luôn minh bạch, cho phép hiệu chỉnh 1 chạm).
 */
enum class ObservationDataType(
    val labelVi: String,
    val labelEn: String
) {
    PLANNED("Dự kiến", "Planned"),
    OBSERVED("Quan sát", "Observed"),
    CONFIRMED("Đã xác nhận", "Confirmed"),
    INFERRED("Suy luận", "Inferred");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi
}

/**
 * 7 nhóm hoạt động dành riêng cho tầng Quan sát điện thoại (tách biệt với sổ cái 24h để không đồng nhất
 * thời gian dùng điện thoại với tổng thời gian sống/làm việc của con người).
 */
enum class ObservedGroup(
    val storageKey: String,
    val labelVi: String,
    val labelEn: String,
    val colorHex: Long
) {
    WORK_PRODUCTIVITY("WORK_PRODUCTIVITY", "Công việc & Năng suất", "Work & Productivity", 0xFF2563EB),
    LEARNING_READING("LEARNING_READING", "Học tập & Đọc", "Learning & Reading", 0xFF7C3AED),
    COMMUNICATION("COMMUNICATION", "Liên lạc & Nhắn tin", "Communication", 0xFF0D9488),
    ENTERTAINMENT_VIDEO("ENTERTAINMENT_VIDEO", "Giải trí & Video", "Entertainment & Video", 0xFFD97706),
    SOCIAL("SOCIAL", "Mạng xã hội", "Social Media", 0xFFDB2777),
    UTILITY("UTILITY", "Tiện ích & Hệ thống", "Utility & Tools", 0xFF475569),
    OTHER("OTHER", "Chưa phân loại", "Uncategorized", 0xFF64748B);

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    companion object {
        fun fromStorageKey(raw: String?): ObservedGroup =
            entries.firstOrNull { it.storageKey.equals(raw?.trim(), ignoreCase = true) } ?: OTHER
    }
}

enum class ClassificationSource(val storageKey: String) {
    USER_CONFIRMED("USER_CONFIRMED"),
    SYSTEM_INFERRED("SYSTEM_INFERRED");

    fun toDataType(): ObservationDataType = when (this) {
        USER_CONFIRMED -> ObservationDataType.CONFIRMED
        SYSTEM_INFERRED -> ObservationDataType.INFERRED
    }

    companion object {
        fun fromStorageKey(raw: String?): ClassificationSource =
            entries.firstOrNull { it.storageKey.equals(raw?.trim(), ignoreCase = true) } ?: SYSTEM_INFERRED
    }
}

enum class RawUsageEventType {
    ACTIVITY_RESUMED,
    ACTIVITY_PAUSED,
    ACTIVITY_STOPPED,
    SCREEN_INTERACTIVE,
    SCREEN_NON_INTERACTIVE,
    KEYGUARD_HIDDEN,
    DEVICE_SHUTDOWN,
    DEVICE_STARTUP
}

data class RawUsageEvent(
    val timestampMs: Long,
    val type: RawUsageEventType,
    val packageName: String = "",
    val className: String = ""
)

data class ObservedAppSession(
    val id: String,
    val packageName: String,
    val appLabel: String,
    val dateLocal: String, // YYYY-MM-DD in device local timezone at session slice
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val screenSessionId: String? = null
)

data class ObservedScreenSession(
    val id: String,
    val dateLocal: String, // YYYY-MM-DD
    val startedAtMs: Long,
    val endedAtMs: Long,
    val durationSeconds: Long,
    val unlocked: Boolean
)

data class AppCategoryRule(
    val packageName: String,
    val appLabel: String,
    val group: ObservedGroup,
    val source: ClassificationSource,
    val androidCategory: Int = -1,
    val updatedAtMs: Long = 0L
)

enum class ObservationSyncStatus(val storageKey: String) {
    OK("OK"),
    PERMISSION_MISSING("PERMISSION_MISSING"),
    OS_RETENTION_GAP("OS_RETENTION_GAP"),
    DISABLED("DISABLED");

    companion object {
        fun fromStorageKey(raw: String?): ObservationSyncStatus =
            entries.firstOrNull { it.storageKey.equals(raw?.trim(), ignoreCase = true) } ?: OK
    }
}

data class ObservationSyncWindow(
    val id: String,
    val windowStartMs: Long,
    val windowEndMs: Long,
    val status: ObservationSyncStatus,
    val eventCount: Int,
    val syncedAtMs: Long,
    val note: String = ""
)

data class ObservationGap(
    val startMs: Long,
    val endMs: Long,
    val status: ObservationSyncStatus,
    val reasonVi: String,
    val reasonEn: String
) {
    fun localizedReason(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) reasonEn else reasonVi
}
