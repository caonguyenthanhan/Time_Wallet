package com.timewallet.mvp.domain.model

import com.timewallet.mvp.domain.i18n.AppLocale

/**
 * Dự án cá nhân tùy chọn giúp nhóm các Task liên quan (ví dụ: "Wally 2.0", "Sức khỏe", "Ôn thi").
 */
data class Project(
    val id: String,
    val name: String,
    val colorHex: Long = TimeCategory.WORK.colorHex,
    val archivedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isArchived: Boolean get() = archivedAt != null
}

enum class TaskPriority(
    val labelVi: String,
    val badgeText: String,
    val sortWeight: Int,
    val labelEn: String = labelVi
) {
    P1("Ưu tiên cao", "P1", 0, "High priority"),
    P2("Trung bình", "P2", 1, "Medium"),
    P3("Thấp", "P3", 2, "Low");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    companion object {
        fun fromStorage(raw: String?): TaskPriority =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: P2
    }
}

enum class TaskStatus(val labelVi: String, val labelEn: String = labelVi) {
    INBOX("Inbox", "Inbox"),
    TODO("Cần làm", "To do"),
    DOING("Đang làm", "Doing"),
    DONE("Đã xong", "Done"),
    ARCHIVED("Lưu trữ", "Archived");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    companion object {
        fun fromStorage(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: INBOX
    }
}

enum class EisenhowerQuad(
    val labelVi: String,
    val shortHint: String,
    val labelEn: String = labelVi,
    val shortHintEn: String = shortHint
) {
    Q1("Gấp & Quan trọng", "Làm ngay", "Urgent & Important", "Do now"),
    Q2("Quan trọng · Không gấp", "Lên lịch", "Important · Not Urgent", "Schedule"),
    Q3("Gấp · Ít quan trọng", "Thu gọn", "Urgent · Less Important", "Minimize"),
    Q4("Không gấp · Khác", "Cân nhắc bỏ", "Not Urgent · Other", "Consider drop");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    fun localizedShortHint(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) shortHintEn else shortHint

    companion object {
        fun fromStorageOrNull(raw: String?): EisenhowerQuad? =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() }
    }
}

data class SubtaskItem(
    val id: String,
    val taskId: String,
    val title: String,
    val isDone: Boolean = false,
    val sortOrder: Int = 0
)

data class TaskItem(
    val id: String,
    val title: String,
    val notes: String = "",
    val projectId: String? = null,
    val tagId: String? = null,
    val category: TimeCategory = TimeCategory.WORK,
    val priority: TaskPriority = TaskPriority.P2,
    val estimatedMinutes: Int? = null,
    val dueDateLocal: String? = null,
    val dueTimeLocal: String? = null,
    val status: TaskStatus = TaskStatus.INBOX,
    val eisenhowerQuad: EisenhowerQuad? = null,
    val goalId: String? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val completedAt: Long? = null,
    val subtasks: List<SubtaskItem> = emptyList(),
    val postponedCount: Int = 0
) {
    val isDone: Boolean get() = status == TaskStatus.DONE
    val effectiveQuadrant: EisenhowerQuad
        get() = eisenhowerQuad ?: when (priority) {
            TaskPriority.P1 -> if (dueDateLocal != null) EisenhowerQuad.Q1 else EisenhowerQuad.Q2
            TaskPriority.P2 -> EisenhowerQuad.Q2
            TaskPriority.P3 -> EisenhowerQuad.Q4
        }
}

enum class HabitFrequency(val labelVi: String, val labelEn: String = labelVi) {
    DAILY("Hàng ngày", "Daily"),
    WEEKDAYS("T2–T6", "Mon–Fri"),
    CUSTOM_DAYS("Theo thứ", "Custom days"),
    TIMES_PER_WEEK("Theo số lần/tuần", "Times per week");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    companion object {
        fun fromStorage(raw: String?): HabitFrequency =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: DAILY
    }
}

data class Habit(
    val id: String,
    val title: String,
    val tagId: String? = null,
    val category: TimeCategory = TimeCategory.HEALTH,
    val frequency: HabitFrequency = HabitFrequency.DAILY,
    /** Bitmask ISO dayOfWeek (bit 0 = T2 .. bit 6 = CN). Mặc định 127 (cả tuần). */
    val daysMask: Int = 0b1111111,
    val targetPerPeriod: Int = 1,
    val minSessionMinutes: Int = 15,
    val goalId: String? = null,
    val archivedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val isArchived: Boolean get() = archivedAt != null
}

data class HabitLog(
    val id: String,
    val habitId: String,
    val dateLocal: String,
    val completed: Boolean,
    val linkedLedgerId: String? = null,
    val updatedAt: Long = 0L
)

enum class ThemeModePreference(val labelVi: String, val labelEn: String = labelVi) {
    SYSTEM("Theo máy", "System"),
    LIGHT("Sáng", "Light"),
    DARK("Tối", "Dark");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    companion object {
        fun fromStorage(raw: String?): ThemeModePreference =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: LIGHT
    }
}

enum class FontScalePreference(
    val labelVi: String,
    val multiplier: Float,
    val labelEn: String = labelVi
) {
    SMALL("Nhỏ", 0.86f, "Small"),
    MEDIUM("Vừa", 0.93f, "Medium"),
    LARGE("To", 1.00f, "Large");

    fun localizedLabel(locale: AppLocale = AppLocale.VI): String =
        if (locale == AppLocale.EN) labelEn else labelVi

    companion object {
        fun fromStorage(raw: String?): FontScalePreference =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: LARGE
    }
}

/**
 * Cấu hình bật/tắt module (Customization-first).
 * Tắt một module chỉ ẩn giao diện, KHÔNG xóa dữ liệu đã lưu trong Room.
 */
data class CustomizationSettings(
    val enableKanban: Boolean = false,
    val enableEisenhower: Boolean = false,
    val enableHabits: Boolean = true,
    val enablePomodoro: Boolean = true,
    val enableDice: Boolean = true,
    val enableAiAssistant: Boolean = true,
    val defaultPomodoroMinutes: Int = 25,
    val defaultBreakMinutes: Int = 5,
    val themeMode: ThemeModePreference = ThemeModePreference.LIGHT,
    val fontScale: FontScalePreference = FontScalePreference.LARGE
)

/**
 * Quy tắc tự động phân loại cục bộ 100% offline theo từ khóa người dùng cài đặt.
 */
data class LocalCategoryRule(
    val id: String,
    val keyword: String,
    val category: TimeCategory,
    val tagId: String? = null,
    val markWasteByDefault: Boolean = false,
    val enabled: Boolean = true
)

/**
 * Ma trận quyền đọc chi tiết của Wally AI (Zero-leak: nhóm nào tắt sẽ không được đưa vào prompt).
 */
data class AiReadPermissions(
    val readLedger: Boolean = true,
    val readTasks: Boolean = true,
    val readHabits: Boolean = true,
    val readGoals: Boolean = true
) {
    fun enabledLabels(locale: AppLocale = AppLocale.VI): List<String> = buildList {
        if (readLedger) add(locale.tr("Sổ cái 24h", "24h Ledger"))
        if (readTasks) add(locale.tr("Công việc", "Tasks"))
        if (readHabits) add(locale.tr("Thói quen", "Habits"))
        if (readGoals) add(locale.tr("Mục tiêu", "Goals"))
    }
}
