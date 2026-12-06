package com.timewallet.mvp.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.timewallet.mvp.data.ai.GeminiProposalClient
import com.timewallet.mvp.data.ai.GuardHealth
import com.timewallet.mvp.data.local.ActivityReviewNoteEntity
import com.timewallet.mvp.data.local.AiPreferences
import com.timewallet.mvp.data.local.AiProviderPreset
import com.timewallet.mvp.data.local.WallyModelPreset
import com.timewallet.mvp.data.local.BackupParseResult
import com.timewallet.mvp.data.local.BackupRestoreMode
import com.timewallet.mvp.data.local.BatchOverlapStep
import com.timewallet.mvp.data.local.BatchProposalPlanner
import com.timewallet.mvp.data.local.CategoryBudgetEntity
import com.timewallet.mvp.data.local.DailyReviewEntity
import com.timewallet.mvp.data.local.DbCommitOutcome
import com.timewallet.mvp.data.local.LedgerBackupRestorer
import com.timewallet.mvp.data.local.LedgerJsonBackupParser
import com.timewallet.mvp.data.local.LedgerJsonExporter
import com.timewallet.mvp.data.local.ParsedBackupPayload
import com.timewallet.mvp.data.local.LedgerRecordEntity
import com.timewallet.mvp.data.local.ManualEntryDraft
import com.timewallet.mvp.data.local.SavedProposalDraft
import com.timewallet.mvp.data.local.GoalEntity
import com.timewallet.mvp.data.local.TagEntity
import com.timewallet.mvp.data.local.AppCategoryRuleEntity
import com.timewallet.mvp.data.local.TimeWalletDatabase
import com.timewallet.mvp.data.observation.AndroidUsageObservationCollector
import com.timewallet.mvp.data.observation.ObservationSyncScheduler
import com.timewallet.mvp.domain.observation.AppCategoryClassifier
import com.timewallet.mvp.domain.observation.AppCategoryRule
import com.timewallet.mvp.domain.observation.ObservationSyncWindow
import com.timewallet.mvp.domain.observation.ObservedAppSession
import com.timewallet.mvp.domain.observation.ObservedGroup
import com.timewallet.mvp.domain.observation.ObservedScreenSession
import com.timewallet.mvp.domain.observation.ZeroInputPulseEngine
import com.timewallet.mvp.domain.observation.ZeroInputPulseReport
import com.timewallet.mvp.data.local.TimerAndSettingsStore
import com.timewallet.mvp.data.local.TimerInputDraft
import com.timewallet.mvp.data.local.WallyActionController
import com.timewallet.mvp.domain.i18n.AppLanguage
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.PausedTimerContinuation
import com.timewallet.mvp.domain.usecase.AiTodoAnalysisReport
import com.timewallet.mvp.domain.usecase.AiTodoEngine
import com.timewallet.mvp.domain.usecase.AiTodoProposal
import com.timewallet.mvp.domain.usecase.AiTodoProposalKind
import com.timewallet.mvp.domain.usecase.AppUpdateUiState
import com.timewallet.mvp.domain.usecase.TodoRiskAlert
import com.timewallet.mvp.domain.usecase.fingerprint
import com.timewallet.mvp.overlay.WallyFloatingService
import com.timewallet.mvp.domain.model.ConfirmationState
import com.timewallet.mvp.domain.model.Goal
import com.timewallet.mvp.domain.model.GoalGroupState
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.GoalVersionStatus
import com.timewallet.mvp.domain.model.OverlapResolution
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.usecase.ActivityBreakEngine
import com.timewallet.mvp.domain.usecase.BreakDecision
import com.timewallet.mvp.domain.usecase.CoachActionItem
import com.timewallet.mvp.domain.usecase.CoachActionKind
import com.timewallet.mvp.domain.usecase.CoachBrief
import com.timewallet.mvp.domain.usecase.CoachCheck
import com.timewallet.mvp.domain.usecase.CoachDigestBuilder
import com.timewallet.mvp.domain.usecase.CoachGuard
import com.timewallet.mvp.domain.usecase.CoachStructuredCheck
import com.timewallet.mvp.domain.usecase.CoachSuggestion
import com.timewallet.mvp.domain.usecase.DailySchedulePlannerEngine
import com.timewallet.mvp.domain.usecase.DayPlanProposal
import com.timewallet.mvp.domain.usecase.ConfirmationActionResult
import com.timewallet.mvp.domain.usecase.ConfirmationEngine
import com.timewallet.mvp.domain.usecase.GoalRules
import com.timewallet.mvp.domain.usecase.TagRules
import com.timewallet.mvp.domain.usecase.TimeRange
import com.timewallet.mvp.domain.usecase.TimerSegments
import com.timewallet.mvp.data.local.TimerCommit
import com.timewallet.mvp.data.local.TimerCommitResult
import com.timewallet.mvp.notifications.AndroidCompletionReminderScheduler
import com.timewallet.mvp.notifications.CompletionNotificationHelper
import com.timewallet.mvp.notifications.ReminderScheduler
import com.timewallet.mvp.domain.usecase.FocusPinPolicy
import com.timewallet.mvp.domain.usecase.FocusPinState
import com.timewallet.mvp.domain.model.ActiveTimerSession
import com.timewallet.mvp.domain.model.ActivityProposal
import com.timewallet.mvp.domain.model.ActivityReviewNote
import com.timewallet.mvp.domain.model.BudgetPeriod
import com.timewallet.mvp.domain.model.CategoryTimeBudget
import com.timewallet.mvp.domain.model.DailyReviewRecord
import com.timewallet.mvp.domain.model.DailyReviewSnapshot
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.TimeBudgetProgress
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.usecase.ApiKeyHygiene
import com.timewallet.mvp.domain.usecase.BatchRecordInput
import com.timewallet.mvp.domain.usecase.BatchValidationResult
import com.timewallet.mvp.domain.usecase.CognitiveState
import com.timewallet.mvp.domain.usecase.DailyReviewAssistant
import com.timewallet.mvp.domain.usecase.DayLedgerStats
import com.timewallet.mvp.domain.usecase.DiceActionKind
import com.timewallet.mvp.domain.usecase.DiceRollResult
import com.timewallet.mvp.domain.usecase.DopamineTimeDiceEngine
import com.timewallet.mvp.domain.usecase.FaceProbabilityItem
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.domain.usecase.ChatAnalysisFeedback
import com.timewallet.mvp.domain.usecase.AiFault
import com.timewallet.mvp.domain.usecase.ChatEvent
import com.timewallet.mvp.domain.usecase.ChatPhase
import com.timewallet.mvp.domain.usecase.ChatPhaseMachine
import com.timewallet.mvp.domain.usecase.OutcomeSource
import com.timewallet.mvp.domain.usecase.BudgetPolicy
import com.timewallet.mvp.domain.usecase.DashboardSummary
import com.timewallet.mvp.domain.usecase.DerivedStatsCalculator
import com.timewallet.mvp.domain.usecase.CancelArming
import com.timewallet.mvp.domain.usecase.CancelCommandParser
import com.timewallet.mvp.domain.usecase.CancelOutcome
import com.timewallet.mvp.domain.usecase.DraftRef
import com.timewallet.mvp.domain.usecase.ProposalLifecycle
import com.timewallet.mvp.domain.usecase.ChatAnswer
import com.timewallet.mvp.domain.usecase.ChatHistoryEntry
import com.timewallet.mvp.domain.usecase.LedgerQueryEngine
import com.timewallet.mvp.domain.usecase.WallyAnswerBuilder
import com.timewallet.mvp.domain.usecase.QueryAnswer
import com.timewallet.mvp.domain.usecase.QueryContext
import com.timewallet.mvp.domain.usecase.ChatAnalysisGuard
import com.timewallet.mvp.domain.usecase.ConfirmFeedback
import com.timewallet.mvp.domain.usecase.LedgerValidator
import com.timewallet.mvp.domain.usecase.ManualEntry
import com.timewallet.mvp.domain.usecase.ManualEntryValidation
import com.timewallet.mvp.domain.usecase.ScheduleViewMode
import com.timewallet.mvp.domain.usecase.SelectedSlotGroup
import com.timewallet.mvp.domain.usecase.ValidationResult
import com.timewallet.mvp.domain.model.TagAssignmentProposal
import com.timewallet.mvp.domain.model.TagAssignmentUndoToken
import com.timewallet.mvp.domain.usecase.PersistedChatConversation
import com.timewallet.mvp.domain.usecase.WallyStoryAction
import com.timewallet.mvp.domain.usecase.WallyTagAssignmentEngine
import com.timewallet.mvp.domain.usecase.WeeklyEfficiencySummary
import com.timewallet.mvp.domain.usecase.WeeklyInsightsSummary
import androidx.room.withTransaction
import com.timewallet.mvp.data.diagnostics.AiDiagnostics
import com.timewallet.mvp.data.local.BatchConfirm
import com.timewallet.mvp.data.local.ConfirmResult
import com.timewallet.mvp.data.diagnostics.CrashRecorder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import com.timewallet.mvp.data.local.HabitEntity
import com.timewallet.mvp.data.local.HabitLogEntity
import com.timewallet.mvp.data.local.ProjectEntity
import com.timewallet.mvp.data.local.SubtaskEntity
import com.timewallet.mvp.data.local.TaskEntity
import com.timewallet.mvp.domain.model.AiReadPermissions
import com.timewallet.mvp.domain.model.CustomizationSettings
import com.timewallet.mvp.domain.model.EisenhowerQuad
import com.timewallet.mvp.domain.model.Habit
import com.timewallet.mvp.domain.model.HabitFrequency
import com.timewallet.mvp.domain.model.HabitLog
import com.timewallet.mvp.domain.model.LocalCategoryRule
import com.timewallet.mvp.domain.model.Project
import com.timewallet.mvp.domain.model.SubtaskItem
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TaskPriority
import com.timewallet.mvp.domain.model.TaskStatus
import com.timewallet.mvp.domain.model.ThemeModePreference
import com.timewallet.mvp.domain.usecase.CaptureIntentKind
import com.timewallet.mvp.domain.usecase.PeakFocusWindow
import com.timewallet.mvp.domain.usecase.PlanAccuracySummary
import com.timewallet.mvp.domain.usecase.ScheduleGridEngine
import com.timewallet.mvp.domain.usecase.TaskHabitEngine
import com.timewallet.mvp.domain.usecase.TaskSmartFilter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID

enum class AppTab(val routeKey: String, val label: String, val iconSymbol: String) {
    SCHEDULE("schedule", "Lịch trình", "▦"),
    TASKS("tasks", "Công việc", "☑"),
    FOCUS("focus", "Tập trung", "◴"),
    MORE("more", "Mở rộng", "▤");

    fun localizedLabel(locale: AppLocale): String = when (this) {
        SCHEDULE -> locale.tr("Lịch trình", "Schedule")
        TASKS -> locale.tr("Công việc", "Tasks")
        FOCUS -> locale.tr("Tập trung", "Focus")
        MORE -> locale.tr("Mở rộng", "More")
    }
}

enum class HistoryFilter(val label: String) {
    ALL("Tất cả"),
    ACTUAL_TIMED("Thực tế có giờ"),
    UNTIMED("Chưa gắn giờ"),
    ACTIVE_OR_PLANNED("Đang diễn ra / Dự kiến");

    fun localizedLabel(locale: AppLocale): String = when (this) {
        ALL -> locale.tr("Tất cả", "All")
        ACTUAL_TIMED -> locale.tr("Thực tế có giờ", "Timed actuals")
        UNTIMED -> locale.tr("Chưa gắn giờ", "Untimed")
        ACTIVE_OR_PLANNED -> locale.tr("Đang diễn ra / Dự kiến", "Active / Planned")
    }
}

data class EditableProposalDraft(
    val id: String,
    val rawInput: String,
    val title: String,
    val categoryKey: String,
    val durationMinutesText: String,
    val dateLocal: String,
    val startLocal: String,
    val endLocal: String,
    val hasInitialTimeEvidence: Boolean,
    val isFuturePlanned: Boolean,
    val idempotencyKey: String = UUID.randomUUID().toString(),
    /** v1.1.0: Tag của người dùng khớp TIÊU ĐỀ đề xuất (khớp xác định, không dùng AI). null = không gắn. */
    val tagId: String? = null,
    val isMarkedWaste: Boolean = false,
    val taskId: String? = null
) {
    /** Gắn Tag khớp tiêu đề hoặc giữ Tag đã xác định từ đề xuất/công việc gốc; Category theo Tag nếu chưa gỡ. */
    fun withTagMatch(tags: List<Tag>, explicitClear: Boolean = false): EditableProposalDraft {
        if (explicitClear) return copy(tagId = null)
        val active = tags.filter { !it.isArchived }
        tagId?.let { id ->
            val resolved = active.firstOrNull { it.id == id }
            if (resolved != null) return copy(categoryKey = resolved.category.key)
        }
        val t = TagRules.matchTitle(title, active) ?: return this
        return copy(tagId = t.id, categoryKey = t.category.key)
    }

    val durationMinutes: Int
        get() = durationMinutesText.trim().toIntOrNull()?.coerceIn(1, 1440) ?: 1

    companion object {
        fun fromProposal(p: ActivityProposal): EditableProposalDraft {
            return EditableProposalDraft(
                id = p.id,
                rawInput = p.rawInput,
                title = p.title,
                categoryKey = p.category,
                durationMinutesText = p.durationMinutes.toString(),
                dateLocal = p.dateLocal,
                startLocal = p.startLocal ?: "",
                endLocal = p.endLocal ?: "",
                hasInitialTimeEvidence = p.timeEvidence == "explicit_range",
                isFuturePlanned = p.isFuturePlanned,
                tagId = p.tagId,
                isMarkedWaste = false,
                taskId = p.taskId
            )
        }
    }
}

/**
 * WALLY P1: trạng thái form nhập giờ thủ công. `sessionId` sinh MỘT lần khi mở form và dùng làm id + idempotencyKey,
 * nên bấm Lưu nhiều lần chỉ ghi một bản ghi; mở form lần khác là bản ghi mới (hai hoạt động giống nhau vẫn ghi riêng).
 */
data class ManualEntryState(
    val sessionId: String = UUID.randomUUID().toString(),
    val categoryKey: String? = null,
    val hoursText: String = "",
    val minutesText: String = "",
    val dateLocal: String = LocalDate.now().toString(),
    val note: String = "",
    val saving: Boolean = false,
    val error: String? = null,
    // v1.1.0 (A): hai cách nhập — Khoảng giờ (tự tính phút, có "Bây giờ") và Thời lượng; Tag cá nhân; tìm/tạo Tag ngay trong form.
    val mode: ManualMode = ManualMode.DURATION,
    val tagId: String? = null,
    val tagQuery: String = "",
    val startText: String = "",
    val endText: String = "",
    val endIsNow: Boolean = false,
    val creatingTag: Boolean = false,
    val newTagName: String = "",
    val saveAsPlanned: Boolean = false,
    val isMarkedWaste: Boolean = false,
    val batchSlots: List<SelectedSlotGroup> = emptyList(),
    val taskId: String? = null,
    val fromWallySuggestion: Boolean = false
) {
    fun hasUserData(todayLocal: String = LocalDate.now().toString()): Boolean =
        categoryKey != null ||
            tagId != null ||
            tagQuery.isNotBlank() ||
            hoursText.isNotBlank() ||
            minutesText.isNotBlank() ||
            startText.isNotBlank() ||
            endText.isNotBlank() ||
            endIsNow ||
            saveAsPlanned ||
            isMarkedWaste ||
            taskId != null ||
            note.isNotBlank() ||
            dateLocal != todayLocal

    fun isPersistable(todayLocal: String = LocalDate.now().toString()): Boolean =
        hasUserData(todayLocal) || mode != ManualMode.DURATION

    fun toDraft(nowMs: Long = System.currentTimeMillis()): ManualEntryDraft = ManualEntryDraft(
        sessionId = sessionId,
        categoryKey = categoryKey,
        hoursText = hoursText,
        minutesText = minutesText,
        dateLocal = dateLocal,
        note = note,
        modeName = mode.name,
        tagId = tagId,
        tagQuery = tagQuery,
        startText = startText,
        endText = endText,
        endIsNow = endIsNow,
        saveAsPlanned = saveAsPlanned,
        updatedAtEpochMs = nowMs,
        isMarkedWaste = isMarkedWaste,
        taskId = taskId
    )
}

enum class ManualMode { RANGE, DURATION }

data class PendingOverlapConflict(
    val incoming: LedgerRecord,
    val conflicts: List<LedgerRecord>,
    val clearedDraftIds: List<String> = emptyList(),
    val remainingChatDraftIds: List<String> = emptyList(),
    val priorSavedCount: Int = 0,
    val priorSkippedDuplicates: Int = 0,
    val closeManualOnResolve: Boolean = false,
    val closeEditOnResolve: Boolean = false,
    val finishTimerOnResolve: Boolean = false
)

/** v1.1.0 (D): trạng thái thẻ AI Time Coach. `facts` do ỨNG DỤNG viết (luôn có); `story` chỉ có khi AI trả lời và qua [CoachGuard]. */
data class CoachUiState(
    val loading: Boolean = false,
    val rangeDays: Int = 1,
    val facts: List<String> = emptyList(),
    val story: String? = null,
    val brief: CoachBrief? = null,
    val suggestions: List<CoachSuggestion> = emptyList(),
    val note: String? = null,
    val requested: Boolean = false
)

/** v1.1.0 (B): màn Quản lý Tag. */
data class TagManagerState(
    val newName: String = "",
    val newCategoryKey: String? = null,
    val renamingId: String? = null,
    val renameText: String = "",
    val recategorizingId: String? = null,
    val showArchived: Boolean = false,
    val error: String? = null
)

/** v1.1.0 (C): trình soạn mục tiêu. `editingGroupId` = null khi tạo mới. */
data class GoalEditorState(
    val editingGroupId: String? = null,
    val targetType: GoalTargetType = GoalTargetType.TAG,
    val targetKey: String? = null,
    val kind: GoalKind = GoalKind.MIN,
    val period: GoalPeriod = GoalPeriod.DAY,
    val hoursText: String = "",
    val minutesText: String = "30",
    val error: String? = null
)

data class ImportBackupUiState(
    val rawJson: String = "",
    val parsedPayload: ParsedBackupPayload? = null,
    val errorMessage: String? = null,
    val isRestoring: Boolean = false
)

data class TaskCompletionPrompt(
    val task: TaskItem,
    val suggestedMinutes: Int
)

/** Trạng thái nhịp 1 giây tách khỏi [TimeWalletUiState] để tránh recompose cả ứng dụng khi bấm giờ chạy. */
data class TimerTickState(
    val elapsedSeconds: Long = 0L,
    val clockSkewDetected: Boolean = false,
    val breakNudgeVisible: Boolean = false
)

data class TimeWalletUiState(
    val currentTab: AppTab = AppTab.SCHEDULE,
    val todayDateLocal: String = LocalDate.now().toString(),
    val records: List<LedgerRecord> = emptyList(),
    val todayStats: DayLedgerStats = LedgerAnalyticsCalculator.computeDayStats(
        LocalDate.now().toString(),
        emptyList()
    ),
    val weeklyInsights: WeeklyInsightsSummary = LedgerAnalyticsCalculator.computeWeeklyInsights(
        LocalDate.now().toString(),
        emptyList()
    ),
    val weeklyEfficiency: WeeklyEfficiencySummary = LedgerAnalyticsCalculator.computeWeeklyEfficiency(
        LocalDate.now().toString(),
        emptyList()
    ),
    val activeTimer: ActiveTimerSession? = null,
    val timerElapsedSeconds: Long = 0L,
    val timerClockSkewDetected: Boolean = false,
    val timerInputTitle: String = "Làm việc tập trung",
    val timerInputCategoryKey: String = TimeCategory.WORK.key,
    /** v1.1.0: Tag đang chọn cho phiên đo sắp bắt đầu (null = không gắn). */
    val timerInputTagId: String? = null,
    val diceCognitiveState: CognitiveState = CognitiveState.HIGH_ENERGY_BUILDUP,
    val diceFaceProbabilities: List<FaceProbabilityItem> = DopamineTimeDiceEngine
        .computeProbabilities(
            DopamineTimeDiceEngine.deriveContextFromRecords(
                todayDateLocal = LocalDate.now().toString(),
                records = emptyList()
            )
        ).second,
    val isRollingDice: Boolean = false,
    val rollingPreviewFaceNumber: Int = 1,
    val lastDiceRoll: DiceRollResult? = null,
    val consecutiveBreakRolls: Int = 0,
    val chatInputText: String = "",
    val isAnalyzingChat: Boolean = false,
    val chatPhase: ChatPhase = ChatPhase.IDLE,
    val chatFault: AiFault? = null,
    val lastAnalysisSource: OutcomeSource? = null,
    val lastRequestId: String? = null,
    val chatAnswer: ChatAnswer? = null,
    val lastQueryContext: QueryContext? = null,
    val proposals: List<EditableProposalDraft> = emptyList(),
    val pendingTagAssignments: List<TagAssignmentProposal> = emptyList(),
    val chatHistory: List<ChatHistoryEntry> = emptyList(),
    val expandedProposalId: String? = null,
    val historyFilter: HistoryFilter = HistoryFilter.ALL,
    val aiPreferences: AiPreferences = AiPreferences(),
    val budgets: List<CategoryTimeBudget> = emptyList(),
    val budgetProgressList: List<TimeBudgetProgress> = emptyList(),
    val dashboardPriorityBudgets: List<TimeBudgetProgress> = emptyList(),
    val isShowingDailyReview: Boolean = false,
    val selectedReviewDateLocal: String = LocalDate.now().toString(),
    val dailyReviews: List<DailyReviewRecord> = emptyList(),
    val activityNotes: List<ActivityReviewNote> = emptyList(),
    val currentDailyReviewSnapshot: DailyReviewSnapshot = DailyReviewAssistant.buildSnapshotForDate(
        dateLocal = LocalDate.now().toString(),
        records = emptyList(),
        budgets = emptyList(),
        savedReview = null,
        activityNotes = emptyList()
    ),
    val showBudgetDialog: Boolean = false,
    val editingBudgetCategory: TimeCategory? = null,
    val editingRecord: LedgerRecord? = null,
    val exportedJsonContent: String? = null,
    val importBackup: ImportBackupUiState? = null,
    val showProductInfoDialog: Boolean = false,
    val showAiSettingsDialog: Boolean = false,
    val showProfileSettings: Boolean = false,
    val showAppIntro: Boolean = false,
    val manualEntry: ManualEntryState? = null,
    val pendingManualDraft: ManualEntryDraft? = null,
    val showScheduleWorkspace: Boolean = false,
    val scheduleFocusDateLocal: String? = null,
    val scheduleViewMode: ScheduleViewMode = ScheduleViewMode.DAY,
    // v1.1.0: Tag cá nhân, Mục tiêu (mọi phiên bản), Quản lý Tag, Mục tiêu, AI Coach.
    val tags: List<Tag> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val tagManager: TagManagerState? = null,
    val showGoals: Boolean = false,
    val goalEditor: GoalEditorState? = null,
    val coach: CoachUiState = CoachUiState(),
    val confirmingRecord: LedgerRecord? = null,
    val pendingOverlapConflict: PendingOverlapConflict? = null,
    val requestNotificationPermissionNonce: Int = 0,
    val focusPinEnabled: Boolean = false,
    val focusPinPreview: FocusPinState = FocusPinPolicy.resolve(emptyList(), null, System.currentTimeMillis()),
    val lastCrashReport: String? = null,
    val aiConnectionTestMessage: String? = null,
    val aiConnectionTesting: Boolean = false,
    val aiAvailableModels: List<String> = emptyList(),
    val aiModelsLoading: Boolean = false,
    val aiDiagnosticsText: String = "",
    val toastMessage: String? = null,
    // Wally 2.0 state
    val projects: List<Project> = emptyList(),
    val tasks: List<TaskItem> = emptyList(),
    val taskFilter: TaskSmartFilter = TaskSmartFilter.TODAY,
    val habits: List<Habit> = emptyList(),
    val habitLogs: List<HabitLog> = emptyList(),
    val unifiedGoals: List<GoalRules.Summary> = emptyList(),
    val customization: CustomizationSettings = CustomizationSettings(),
    val aiReadPermissions: AiReadPermissions = AiReadPermissions(),
    val localRules: List<LocalCategoryRule> = emptyList(),
    val pomodoroMode: Boolean = false,
    val pomodoroTargetMinutes: Int = 25,
    val focusBreakNudgeVisible: Boolean = false,
    val peakFocusWindow: PeakFocusWindow? = null,
    val planAccuracySummary: PlanAccuracySummary = PlanAccuracySummary(0, 0, null, "Chưa có dữ liệu so sánh Dự kiến và Thực tế."),
    val showWallyOverlay: Boolean = false,
    val wallyOverlayHint: String? = null,
    val pendingTaskLogPrompt: TaskCompletionPrompt? = null,
    val showQuickCaptureDialog: Boolean = false,
    val exportedMarkdownContent: String? = null,
    val selectedMoreSection: Int = 0,
    val appUpdate: AppUpdateUiState = AppUpdateUiState(),
    val pendingApkInstallPath: String? = null,
    val pausedTimer: PausedTimerContinuation? = null,
    val todoRiskAlerts: List<TodoRiskAlert> = emptyList(),
    val todoAiReport: AiTodoAnalysisReport? = null,
    val todoAiAnalyzing: Boolean = false,
    val lastTodoApprovalReceipt: String? = null,
    val floatingAssistantEnabled: Boolean = false,
    val dayPlanProposal: DayPlanProposal? = null,
    val dayPlanConfirming: Boolean = false,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val resolvedLocale: AppLocale = AppLocale.VI,
    val showTodayPulse: Boolean = true,
    val autoObservationEnabled: Boolean = true,
    val hasUsageStatsPermission: Boolean = false,
    val isObservationSyncing: Boolean = false,
    val observationPulseReport: ZeroInputPulseReport? = null,
    val observationExperimentDays: Int = 0,
    val observationVoluntaryOpens: Int = 0,
    val observationRecategorizeCount: Int = 0
)

class TimeWalletViewModel(application: Application) : AndroidViewModel(application) {

    private val database = TimeWalletDatabase.getInstance(application)
    private val ledgerDao = database.ledgerDao()
    private val budgetDao = database.budgetDao()
    private val dailyReviewDao = database.dailyReviewDao()
    private val tagDao = database.tagDao()
    private val goalDao = database.goalDao()
    private val projectDao = database.projectDao()
    private val taskDao = database.taskDao()
    private val habitDao = database.habitDao()
    private val observationDao = database.observationDao()
    private val settingsStore = TimerAndSettingsStore(application)

    private var observedAppSessions: List<ObservedAppSession> = emptyList()
    private var observedScreenSessions: List<ObservedScreenSession> = emptyList()
    private var observedCategoryRules: Map<String, AppCategoryRule> = emptyMap()
    private var observedSyncWindows: List<ObservationSyncWindow> = emptyList()
    private val reminderScheduler: ReminderScheduler = AndroidCompletionReminderScheduler(application)

    private val confirmGuard = ChatAnalysisGuard()
    private val manualSaveGuard = ChatAnalysisGuard()
    private val timerStopGuard = ChatAnalysisGuard()

    private val _uiState = MutableStateFlow(TimeWalletUiState())
    val uiState: StateFlow<TimeWalletUiState> = _uiState.asStateFlow()

    private val _timerTickState = MutableStateFlow(TimerTickState())
    val timerTickState: StateFlow<TimerTickState> = _timerTickState.asStateFlow()

    private val wallyIntelligence = WallyIntelligenceCoordinator()

    private var toastJob: Job? = null

    // WALLY F6: ngoại lệ chưa bắt trong coroutine (Room/SQLite...) không được giết tiến trình âm thầm:
    // ghi báo cáo đã che nội dung, báo người dùng, KHÔNG nuốt im lặng. Hủy coroutine không phải lỗi.
    private val safeHandler = CoroutineExceptionHandler { _, error ->
        if (error is CancellationException) return@CoroutineExceptionHandler
        CrashRecorder.record(error)
        _uiState.update { it.copy(lastCrashReport = CrashRecorder.readLast()) }
        showToast(
            _uiState.value.resolvedLocale.tr(
                "Có lỗi không mong muốn. Dữ liệu đã lưu không bị ảnh hưởng; xem \"Nhật ký lỗi\" trong mục Thông tin.",
                "An unexpected error occurred. Saved data is intact; check \"Error Logs\" in About."
            )
        )
    }

    // v1.0.6 (F-V105-04): lượt phân tích chat theo vé sở hữu; tính số liệu ngoài luồng chính.
    private val chatRunner = WallyChatRunner(
        scope = viewModelScope,
        state = _uiState,
        computeAnswers = { basis, intents ->
            val snap = _uiState.value
            val currentTags = snap.tags
            val currentLocale = snap.resolvedLocale
            intents.map {
                LedgerQueryEngine.execute(
                    intent = it,
                    records = basis.records,
                    zoneId = ZoneId.systemDefault(),
                    nowEpochMs = System.currentTimeMillis(),
                    activeTimer = basis.timer,
                    budgets = basis.budgets,
                    tags = currentTags,
                    goals = basis.goals,
                    locale = currentLocale
                )
            }
        },
        toast = { showToast(it) },
        onUnexpected = { e ->
            CrashRecorder.record(e)
            _uiState.update { it.copy(lastCrashReport = CrashRecorder.readLast()) }
            showToast(
                _uiState.value.resolvedLocale.tr(
                    "Có lỗi không mong muốn. Dữ liệu đã lưu không bị ảnh hưởng; xem \"Nhật ký lỗi\" trong mục Thông tin.",
                    "An unexpected error occurred. Saved data is intact; check \"Error Logs\" in About."
                )
            )
        },
        launchContext = safeHandler,
        // v1.0.13 (F4): nút Hủy chỉ có hiệu lực sau CancelArming.DEFAULT_ARM_MS kể từ lúc gửi (bấm đúp Gửi không tự hủy).
        cancelArming = CancelArming(),
        onChatInputConsumed = { settingsStore.saveChatInputDraft("") },
        onChatTurnApplied = { question, appliedState ->
            recordChatTurnInHistory(question, appliedState)
            persistSharedConversationSnapshot(appliedState)
        }
    )

    private val appUpdater = AppUpdateCoordinator(
        appContext = application.applicationContext,
        settingsStore = settingsStore,
        state = _uiState,
        scope = viewModelScope,
        launchContext = safeHandler,
        toast = { showToast(it) }
    )

    // v1.0.9: khởi tạo guard NGOÀI luồng chính ngay khi mở app (không bao giờ ném); lần gửi đầu không phải biên dịch regex trên Main.
    init {
        viewModelScope.launch(safeHandler) { kotlinx.coroutines.withContext(Dispatchers.Default) { GuardHealth.check() } }
    }

    init {
        val restoredTimer = try {
            settingsStore.loadActiveTimer()
        } catch (e: Exception) {
            CrashRecorder.record(e)
            null
        }
        val aiPrefs = try {
            settingsStore.loadAiPreferences()
        } catch (e: Exception) {
            CrashRecorder.record(e)
            AiPreferences(keyUnavailable = true)
        }
        val restoredManualDraft = runCatching { settingsStore.loadManualEntryDraft() }.getOrNull()
        val restoredChatDraft = runCatching { settingsStore.loadChatInputDraft() }.getOrDefault("")
        val restoredChatHistory = runCatching { settingsStore.loadChatHistory() }.getOrDefault(emptyList())
        val restoredProposals = runCatching { settingsStore.loadChatProposalsDraft() }.getOrDefault(emptyList())
            .map { d -> d.toEditableDraft() }
        val restoredTagAssignments = runCatching { settingsStore.loadPendingTagAssignments() }.getOrDefault(emptyList())
        val restoredConv = runCatching { settingsStore.loadChatConversationSnapshot() }.getOrNull()
        val restoredPerms = runCatching { settingsStore.loadAiReadPermissions() }.getOrDefault(AiReadPermissions())
        wallyIntelligence.restorePersistedSnapshot(restoredConv, emptyList(), restoredPerms)
        val restoredLang = runCatching { settingsStore.loadAppLanguage() }.getOrDefault(AppLanguage.SYSTEM)
        val initialResolvedLocale = runCatching { TimerAndSettingsStore.resolveAppLocale(application) }.getOrDefault(AppLocale.EN)
        val restoredClarifyAnswer = buildClarificationChatAnswer(
            conv = restoredConv,
            proposalsCount = restoredProposals.size,
            locale = initialResolvedLocale
        )
        val restoredTimerDraft = runCatching { settingsStore.loadTimerInputDraft() }.getOrDefault(TimerInputDraft())
        _uiState.update { state ->
            state.copy(
                appLanguage = restoredLang,
                resolvedLocale = initialResolvedLocale,
                lastCrashReport = CrashRecorder.readLast(),
                activeTimer = restoredTimer,
                timerInputTitle = restoredTimer?.title ?: restoredTimerDraft.title,
                timerInputCategoryKey = restoredTimer?.categoryKey ?: restoredTimerDraft.categoryKey,
                timerInputTagId = if (restoredTimer == null) restoredTimerDraft.tagId else restoredTimer.tagId,
                chatInputText = restoredChatDraft,
                chatHistory = restoredChatHistory,
                proposals = restoredProposals,
                pendingTagAssignments = restoredTagAssignments,
                chatAnswer = restoredClarifyAnswer,
                lastQueryContext = restoredConv?.lastQuery,
                pendingManualDraft = restoredManualDraft,
                aiPreferences = aiPrefs,
                showAppIntro = !settingsStore.hasSeenAppIntro(),
                focusPinEnabled = runCatching { settingsStore.isFocusPinEnabled() }.getOrDefault(false),
                customization = runCatching { settingsStore.loadCustomizationSettings() }.getOrDefault(CustomizationSettings()),
                aiReadPermissions = restoredPerms,
                localRules = runCatching { settingsStore.loadLocalRules() }.getOrDefault(emptyList()),
                appUpdate = appUpdater.initialUiState(),
                pausedTimer = runCatching { settingsStore.loadPausedTimer() }.getOrNull(),
                floatingAssistantEnabled = runCatching { settingsStore.loadFloatingAssistantPrefs().enabled }.getOrDefault(false),
                todoAiReport = runCatching { AiTodoEngine.deserializeReport(settingsStore.loadTodoAiAnalysisJson()) }.getOrNull(),
                autoObservationEnabled = runCatching { settingsStore.isAutoObservationEnabled() }.getOrDefault(true),
                hasUsageStatsPermission = runCatching { AndroidUsageObservationCollector.hasUsageStatsPermission(application) }.getOrDefault(false),
                observationVoluntaryOpens = runCatching { settingsStore.getVoluntaryAppOpenCount() }.getOrDefault(0),
                observationRecategorizeCount = runCatching { settingsStore.getObservationRecategorizeCount() }.getOrDefault(0)
            )
        }
        recomputeObservationPulse()
        observePassiveObservationData()
        syncObservationNow()
        appUpdater.checkOnStartupIfDue()

        // v1.0.6 (R01): app có thể bị tắt SAU khi phiên đo đã được ghi nhưng TRƯỚC khi phiên bị xóa. Khi mở lại, nếu sổ cái đã có
        // phiên này (cùng khóa chống ghi trùng) thì chỉ dọn phiên, không bắt người dùng lưu lần nữa và không ghi trùng.
        restoredTimer?.let { t ->
            viewModelScope.launch(safeHandler) {
                if (TimerCommit.isCommitted(ledgerDao, t.startedAtEpochMs)) {
                    finishTimerAfterCommit()
                    showToast(_uiState.value.resolvedLocale.tr("Phiên đo trước đã được ghi vào sổ cái từ lần mở trước.", "Previous timer session was already saved on last launch."))
                }
            }
        }

        // v1.2.0: tự động đồng bộ mọi thay đổi của chatInputText (gõ tay, áp gợi ý, lệnh hủy hoặc AI tiêu thụ) xuống SharedPreferences.
        viewModelScope.launch(safeHandler) {
            _uiState.map { it.chatInputText }.distinctUntilChanged().drop(1).collect { text ->
                settingsStore.saveChatInputDraft(text)
            }
        }
        viewModelScope.launch(safeHandler) {
            _uiState.map { it.proposals }.distinctUntilChanged().drop(1).collect { drafts ->
                settingsStore.saveChatProposalsDraft(drafts.map { it.toSavedDraft() })
            }
        }
        viewModelScope.launch(safeHandler) {
            _uiState.map { it.pendingTagAssignments }.distinctUntilChanged().drop(1).collect { list ->
                settingsStore.savePendingTagAssignments(list)
            }
        }

        // Quan sát toàn bộ sổ cái từ Room (bảo toàn dữ liệu cũ)
        viewModelScope.launch(safeHandler) {
            ledgerDao.observeAllRecords().collect { entities ->
                val domainRecords = entities.map { it.toDomain() }
                reminderScheduler.syncReminders(domainRecords, System.currentTimeMillis())
                recomputeStats(records = domainRecords)
                recomputeObservationPulse(recordsOverride = domainRecords)
            }
        }

        // Quan sát toàn bộ ngân sách danh mục từ Room (không tự tạo mục tiêu mặc định)
        viewModelScope.launch(safeHandler) {
            budgetDao.observeAllBudgets().collect { budgetEntities ->
                val domainBudgets = budgetEntities.map { it.toDomain() }
                recomputeStats(records = _uiState.value.records, budgets = domainBudgets)
            }
        }

        // Quan sát toàn bộ Daily Review từ Room
        viewModelScope.launch(safeHandler) {
            dailyReviewDao.observeAllDailyReviews().collect { reviewEntities ->
                val domainReviews = reviewEntities.map { it.toDomain() }
                recomputeStats(
                    records = _uiState.value.records,
                    budgets = _uiState.value.budgets,
                    dailyReviews = domainReviews
                )
            }
        }

        // Quan sát toàn bộ ghi chú kết quả & giải thích Feynman theo hoạt động từ Room
        viewModelScope.launch(safeHandler) {
            dailyReviewDao.observeAllActivityNotes().collect { noteEntities ->
                val domainNotes = noteEntities.map { it.toDomain() }
                recomputeStats(
                    records = _uiState.value.records,
                    budgets = _uiState.value.budgets,
                    activityNotes = domainNotes
                )
            }
        }

        // v1.1.0: Tag cá nhân và mục tiêu (mọi phiên bản) từ Room.
        viewModelScope.launch(safeHandler) {
            tagDao.observeAll().collect { entities ->
                val domainTags = entities.map(TagEntity::toDomain)
                recomputeStats(records = _uiState.value.records, tags = domainTags)
            }
        }
        viewModelScope.launch(safeHandler) {
            goalDao.observeAll().collect { entities ->
                val domainGoals = entities.map(GoalEntity::toDomain)
                recomputeStats(records = _uiState.value.records, goals = domainGoals)
            }
        }
        viewModelScope.launch(safeHandler) {
            projectDao.observeAll().collect { entities ->
                val domainProjects = entities.map(ProjectEntity::toDomain)
                _uiState.update { it.copy(projects = domainProjects) }
            }
        }
        viewModelScope.launch(safeHandler) {
            combine(taskDao.observeAllTasks(), taskDao.observeAllSubtasks()) { taskEntities, subtaskEntities ->
                Wally20Coordinator.assembleTasks(taskEntities, subtaskEntities)
            }.collect { assembledTasks ->
                recomputeStats(records = _uiState.value.records, tasks = assembledTasks)
            }
        }
        viewModelScope.launch(safeHandler) {
            combine(habitDao.observeAllHabits(), habitDao.observeAllLogs()) { habitEntities, logEntities ->
                habitEntities.map(HabitEntity::toDomain) to logEntities.map(HabitLogEntity::toDomain)
            }.collect { (domainHabits, domainLogs) ->
                _uiState.update { it.copy(habits = domainHabits, habitLogs = domainLogs) }
            }
        }
        viewModelScope.launch(safeHandler) {
            WallyActionController.hubStateVersion
                .drop(1)
                .collect { syncExternalHubState() }
        }

        // v1.0.6: vòng cập nhật đồng hồ KHÔNG chạy ngầm; chỉ chạy khi màn hình đang hiện (onAppResumed ... onAppPaused).
    }

    private var tickerJob: Job? = null

    private fun isRetrySaveLabel(label: String?): Boolean =
        label == "Thử lại lưu" || label == "Retry save"

    private fun isTagPendingLabel(label: String?): Boolean =
        label == "Chờ duyệt gắn Tag" || label == "Tag pending review"

    private fun buildClarificationChatAnswer(
        conv: PersistedChatConversation?,
        proposalsCount: Int,
        locale: AppLocale = _uiState.value.resolvedLocale
    ): ChatAnswer? {
        val q = conv?.clarificationQuestion?.takeIf { conv.pendingProposal != null && proposalsCount == 0 } ?: return null
        return ChatAnswer(
            question = q,
            headline = q,
            lines = listOfNotNull(
                conv.pendingProposal?.let { p ->
                    buildString {
                        append(locale.tr("Đang chuẩn bị: ", "Drafting: ")).append(p.title).append(" · ").append(p.dateLocal)
                        if (!p.tagName.isNullOrBlank()) append(" · Tag: ${p.tagName}")
                    }
                }
            ),
            isClarification = true,
            suggestions = conv.clarificationSuggestions,
            label = locale.tr("Cần làm rõ lịch", "Clarify schedule")
        )
    }

    private fun persistSharedConversationSnapshot(state: TimeWalletUiState = _uiState.value) {
        val snap = wallyIntelligence.exportPersistedSnapshot(
            perms = state.aiReadPermissions,
            clarificationQuestion = state.chatAnswer?.takeIf { it.isClarification }?.headline,
            clarificationSuggestions = state.chatAnswer?.takeIf { it.isClarification }?.suggestions.orEmpty()
        )
        settingsStore.saveChatConversationSnapshot(snap, immediate = true)
    }

    private fun syncExternalHubState() {
        val persistedTimer = settingsStore.loadActiveTimer()
        val persistedPaused = runCatching { settingsStore.loadPausedTimer() }.getOrNull()
        val persistedFloating = runCatching { settingsStore.loadFloatingAssistantPrefs().enabled }.getOrDefault(false)
        val persistedFocusPin = runCatching { settingsStore.isFocusPinEnabled() }.getOrDefault(false)
        val persistedTodoReport = runCatching {
            AiTodoEngine.deserializeReport(settingsStore.loadTodoAiAnalysisJson())
        }.getOrNull()
        val persistedProposals = runCatching { settingsStore.loadChatProposalsDraft() }.getOrDefault(emptyList())
            .map { d -> d.toEditableDraft() }
        val persistedTagAssigns = runCatching { settingsStore.loadPendingTagAssignments() }.getOrDefault(emptyList())
        val persistedHistory = runCatching { settingsStore.loadChatHistory() }.getOrDefault(emptyList())
        val persistedConv = runCatching { settingsStore.loadChatConversationSnapshot() }.getOrNull()
        val curSnap = _uiState.value
        if (!curSnap.isAnalyzingChat) {
            wallyIntelligence.restorePersistedSnapshot(persistedConv, curSnap.tags, curSnap.aiReadPermissions)
        }
        _uiState.update { cur ->
            val syncChat = !cur.isAnalyzingChat
            val nextProposals = if (syncChat) persistedProposals else cur.proposals
            val nextAssigns = if (syncChat) persistedTagAssigns else cur.pendingTagAssignments
            val nextHistory = if (syncChat) persistedHistory else cur.chatHistory
            val clarifyAnswer = if (syncChat) {
                val curAns = cur.chatAnswer
                when {
                    isRetrySaveLabel(curAns?.label) && nextProposals.isEmpty() -> null
                    isTagPendingLabel(curAns?.label) && nextAssigns.isEmpty() -> null
                    curAns == null -> buildClarificationChatAnswer(persistedConv, nextProposals.size, curSnap.resolvedLocale)
                    else -> curAns
                }
            } else {
                cur.chatAnswer
            }
            cur.copy(
                activeTimer = persistedTimer,
                pausedTimer = persistedPaused,
                floatingAssistantEnabled = persistedFloating && android.provider.Settings.canDrawOverlays(getApplication()),
                focusPinEnabled = persistedFocusPin,
                todoAiReport = persistedTodoReport ?: cur.todoAiReport,
                proposals = nextProposals,
                pendingTagAssignments = nextAssigns,
                chatHistory = nextHistory,
                chatAnswer = clarifyAnswer,
                lastQueryContext = persistedConv?.lastQuery ?: cur.lastQueryContext
            )
        }
        refreshTimerTick()
        if (persistedTimer != null) startTicker()
    }

    private fun startTicker() {
        if (tickerJob?.isActive == true) return
        tickerJob = viewModelScope.launch(safeHandler) {
            var tickCounter = 0
            while (isActive) {
                refreshTimerTick()
                tickCounter++
                if (_uiState.value.activeTimer != null && tickCounter % 15 == 0) {
                    recomputeStats(_uiState.value.records)
                }
                delay(1000L)
            }
        }
    }

    /** Ngừng vòng cập nhật khi ứng dụng không còn hiển thị và đồng bộ ngay các bản nháp đang nhập xuống bộ nhớ bền vững. */
    fun onAppPaused() {
        tickerJob?.cancel()
        tickerJob = null
        val s = _uiState.value
        s.manualEntry?.let { syncManualDraftPersistence(it, immediate = true) }
        settingsStore.saveChatInputDraft(s.chatInputText, immediate = true)
        settingsStore.saveChatHistory(s.chatHistory, immediate = true)
        settingsStore.saveChatProposalsDraft(s.proposals.map { it.toSavedDraft() }, immediate = true)
        if (s.activeTimer == null) {
            settingsStore.saveTimerInputDraft(
                TimerInputDraft(s.timerInputTitle, s.timerInputCategoryKey, s.timerInputTagId),
                immediate = true
            )
        }
    }

    private fun recordChatTurnInHistory(question: String, stateAfter: TimeWalletUiState) {
        val cleanQuestion = question.trim()
        if (cleanQuestion.isEmpty()) return
        val nowHm = LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        var updatedHistory: List<ChatHistoryEntry> = emptyList()
        _uiState.update { state ->
            val list = state.chatHistory.toMutableList()
            val lastUserMatches = list.lastOrNull()?.let { it.isUser && it.headline == cleanQuestion } == true
            if (!lastUserMatches) {
                list += ChatHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    isUser = true,
                    headline = cleanQuestion,
                    timeText = nowHm,
                    label = stateAfter.resolvedLocale.tr("Wally đã xem ✓✓", "Seen by Wally ✓✓")
                )
            }
            val ans = stateAfter.chatAnswer
            if (ans != null && !ans.isTransactionStatus) {
                val lastBotMatches = list.lastOrNull()?.let { !it.isUser && it.headline == ans.headline && it.lines == ans.lines } == true
                if (!lastBotMatches) {
                    list += ChatHistoryEntry(
                        id = UUID.randomUUID().toString(),
                        isUser = false,
                        headline = ans.headline,
                        lines = ans.lines,
                        notes = ans.notes,
                        timeText = nowHm,
                        isClarification = ans.isClarification
                    )
                }
            }
            updatedHistory = list.takeLast(60)
            state.copy(chatHistory = updatedHistory)
        }
        settingsStore.saveChatHistory(updatedHistory)
    }

    fun clearChatHistory() {
        wallyIntelligence.onChatCleared()
        settingsStore.saveChatHistory(emptyList(), immediate = true)
        settingsStore.saveChatConversationSnapshot(null, immediate = true)
        settingsStore.savePendingTagAssignments(emptyList(), immediate = true)
        _uiState.update { it.copy(chatHistory = emptyList(), pendingTagAssignments = emptyList()) }
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(_uiState.value.resolvedLocale.tr("Đã xóa lịch sử trò chuyện với Wally.", "Cleared chat history with Wally."))
    }

    private fun EditableProposalDraft.toSavedDraft(): SavedProposalDraft = SavedProposalDraft(
        id = id,
        rawInput = rawInput,
        title = title,
        categoryKey = categoryKey,
        durationMinutesText = durationMinutesText,
        dateLocal = dateLocal,
        startLocal = startLocal,
        endLocal = endLocal,
        hasInitialTimeEvidence = hasInitialTimeEvidence,
        isFuturePlanned = isFuturePlanned,
        idempotencyKey = idempotencyKey,
        tagId = tagId,
        isMarkedWaste = isMarkedWaste,
        taskId = taskId
    )

    private fun SavedProposalDraft.toEditableDraft(): EditableProposalDraft = EditableProposalDraft(
        id = id,
        rawInput = rawInput,
        title = title,
        categoryKey = categoryKey,
        durationMinutesText = durationMinutesText,
        dateLocal = dateLocal,
        startLocal = startLocal,
        endLocal = endLocal,
        hasInitialTimeEvidence = hasInitialTimeEvidence,
        isFuturePlanned = isFuturePlanned,
        idempotencyKey = idempotencyKey,
        tagId = tagId,
        isMarkedWaste = isMarkedWaste,
        taskId = taskId
    )

    private var recomputeJob: Job? = null
    private val recomputeSeq = java.util.concurrent.atomic.AtomicLong(0L)

    /**
     * v1.0.6 (nhóm C): đầu vào (sổ cái, ngân sách, nhật ký, ghi chú) được công bố NGAY; phần số liệu dẫn xuất (ngày, tuần, Nhật ký
     * ngày, xúc xắc) tính ngoài luồng chính trên ảnh chụp bất biến, lượt mới nhất thắng (lượt cũ bị bỏ khi về muộn).
     */
    private fun recomputeStats(
        records: List<LedgerRecord>,
        budgets: List<CategoryTimeBudget> = _uiState.value.budgets,
        dailyReviews: List<DailyReviewRecord> = _uiState.value.dailyReviews,
        activityNotes: List<ActivityReviewNote> = _uiState.value.activityNotes,
        tags: List<Tag> = _uiState.value.tags,
        goals: List<Goal> = _uiState.value.goals,
        projects: List<Project> = _uiState.value.projects,
        tasks: List<TaskItem> = _uiState.value.tasks,
        habits: List<Habit> = _uiState.value.habits,
        habitLogs: List<HabitLog> = _uiState.value.habitLogs,
        reviewDateOverride: String? = null
    ) {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val todayLocal = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val todayStr = todayLocal.toString()
        val current = _uiState.value
        val targetReviewDate = reviewDateOverride ?: current.selectedReviewDateLocal.ifBlank { todayStr }
        _uiState.update {
            it.copy(
                todayDateLocal = todayStr,
                records = records,
                budgets = budgets,
                dailyReviews = dailyReviews,
                activityNotes = activityNotes,
                tags = tags,
                goals = goals,
                projects = projects,
                tasks = tasks,
                habits = habits,
                habitLogs = habitLogs,
                selectedReviewDateLocal = targetReviewDate
            )
        }
        val seq = recomputeSeq.incrementAndGet()
        val activeTimer = _uiState.value.activeTimer
        val preferredCat = TimeCategory.fromKeyOrDefault(current.timerInputCategoryKey)
        val breakRolls = current.consecutiveBreakRolls
        val appLocale = current.resolvedLocale
        recomputeJob?.cancel()
        recomputeJob = viewModelScope.launch(safeHandler) {
            val d = withContext(Dispatchers.Default) {
                DerivedStatsCalculator.compute(
                    records = records, budgets = budgets, dailyReviews = dailyReviews, activityNotes = activityNotes,
                    reviewDateOverride = targetReviewDate, selectedReviewDate = targetReviewDate,
                    activeTimer = activeTimer, preferredFocusCategory = preferredCat, consecutiveBreakRolls = breakRolls,
                    zone = zone, nowMs = nowMs, goals = goals, tags = tags, locale = appLocale
                )
            }
            if (seq != recomputeSeq.get()) return@launch
            val pinEnabled = _uiState.value.focusPinEnabled
            val resolvedPin = withContext(Dispatchers.Default) {
                FocusPinPolicy.resolve(records, activeTimer, nowMs, zone, appLocale)
            }
            val (unifiedGoalsList, extrasPair) = withContext(Dispatchers.Default) {
                val tagMap = tags.associate { it.id to it.name }
                val unified = Wally20Coordinator.buildUnifiedGoalSummaries(
                    goals = goals,
                    budgets = budgets,
                    records = records,
                    tagNameOf = { id -> tagMap[id] },
                    today = todayLocal,
                    nowEpochMs = nowMs,
                    zone = zone,
                    activeTimer = activeTimer,
                    locale = appLocale
                )
                val extras = Wally20Coordinator.computeAnalyticsExtras(records, todayStr, zone, locale = appLocale)
                unified to extras
            }
            if (seq != recomputeSeq.get()) return@launch
            reminderScheduler.syncFocusPin(pinEnabled, records, activeTimer, nowMs)
            val currentPerms = _uiState.value.aiReadPermissions
            val (todoRisks, revalidatedTodoReport) = withContext(Dispatchers.Default) {
                val risks = AiTodoEngine.analyzeWorkloadAndRisks(
                    tasks = tasks,
                    records = records,
                    activeTimer = activeTimer,
                    todayLocal = todayStr,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    locale = appLocale
                )
                val existingReport = _uiState.value.todoAiReport
                val updatedReport = existingReport?.let { rep ->
                    rep.copy(
                        proposals = AiTodoEngine.revalidateTodoProposals(
                            proposals = rep.proposals,
                            tasks = tasks,
                            records = records,
                            activeTimer = activeTimer,
                            todayLocal = todayStr,
                            nowEpochMs = nowMs,
                            zoneId = zone,
                            locale = appLocale
                        ),
                        risks = risks
                    )
                }
                risks to updatedReport
            }
            if (seq != recomputeSeq.get()) return@launch
            if (revalidatedTodoReport != null && currentPerms.readTasks) {
                settingsStore.saveTodoAiAnalysisJson(AiTodoEngine.serializeReport(revalidatedTodoReport))
            }
            WallyActionController.notifyAllWidgets(getApplication())
            _uiState.update { state ->
                state.copy(
                    todayDateLocal = d.todayDateLocal,
                    budgetProgressList = d.budgetProgress,
                    dashboardPriorityBudgets = d.priorityBudgets,
                    currentDailyReviewSnapshot = d.reviewSnapshot,
                    todayStats = d.dayStats,
                    weeklyInsights = d.weekly,
                    weeklyEfficiency = d.weeklyEfficiency,
                    diceCognitiveState = d.cognitiveState,
                    diceFaceProbabilities = d.faceProbabilities,
                    focusPinPreview = resolvedPin,
                    unifiedGoals = unifiedGoalsList,
                    peakFocusWindow = extrasPair.first,
                    planAccuracySummary = extrasPair.second,
                    todoRiskAlerts = todoRisks,
                    todoAiReport = revalidatedTodoReport
                )
            }
        }
    }

    fun openProfileSettings() {
        _uiState.update { it.copy(showProfileSettings = true) }
    }

    fun closeProfileSettings() {
        _uiState.update { it.copy(showProfileSettings = false) }
    }

    fun openAppIntro() {
        _uiState.update { it.copy(showAppIntro = true) }
    }

    fun dismissAppIntro() {
        settingsStore.setAppIntroSeen(true)
        _uiState.update { it.copy(showAppIntro = false) }
    }

    fun editAndResubmitChatPrompt(editedPrompt: String) {
        val clean = editedPrompt.trim()
        if (clean.isEmpty()) return
        _uiState.update {
            it.copy(
                chatInputText = clean,
                chatAnswer = null,
                chatFault = null
            )
        }
        analyzeChatInput()
    }

    /**
     * Đồng bộ ngay lập tức khi ứng dụng quay lại từ khóa màn hình / chạy nền.
     */
    fun onAppResumed() {
        settingsStore.recordVoluntaryAppOpen()
        syncExternalHubState()
        val lang = runCatching { settingsStore.loadAppLanguage() }.getOrDefault(_uiState.value.appLanguage)
        val resolved = runCatching { TimerAndSettingsStore.resolveAppLocale(getApplication()) }.getOrDefault(_uiState.value.resolvedLocale)
        if (lang != _uiState.value.appLanguage || resolved != _uiState.value.resolvedLocale) {
            _uiState.update { it.copy(appLanguage = lang, resolvedLocale = resolved) }
        }
        val persistedTimer = settingsStore.loadActiveTimer()
        val persistedFocusPin = runCatching { settingsStore.isFocusPinEnabled() }.getOrDefault(false)
        val nowMs = System.currentTimeMillis()
        reminderScheduler.syncReminders(_uiState.value.records, nowMs)
        reminderScheduler.syncFocusPin(persistedFocusPin, _uiState.value.records, persistedTimer, nowMs)
        recomputeStats(_uiState.value.records)
        WallyActionController.notifyAllWidgets(getApplication())
        val hasPerm = runCatching { AndroidUsageObservationCollector.hasUsageStatsPermission(getApplication()) }.getOrDefault(false)
        _uiState.update {
            it.copy(
                hasUsageStatsPermission = hasPerm,
                autoObservationEnabled = runCatching { settingsStore.isAutoObservationEnabled() }.getOrDefault(true),
                observationVoluntaryOpens = runCatching { settingsStore.getVoluntaryAppOpenCount() }.getOrDefault(0),
                observationRecategorizeCount = runCatching { settingsStore.getObservationRecategorizeCount() }.getOrDefault(0)
            )
        }
        recomputeObservationPulse()
        syncObservationNow()
    }

    private fun observePassiveObservationData() {
        val minDate = LocalDate.now().minusDays(15).toString()
        viewModelScope.launch(safeHandler) {
            observationDao.observeAppSessionsSince(minDate).collect { list ->
                observedAppSessions = list.map { it.toDomain() }
                val days = runCatching { observationDao.countDistinctObservedDays() }.getOrDefault(0)
                _uiState.update { it.copy(observationExperimentDays = days) }
                recomputeObservationPulse()
            }
        }
        viewModelScope.launch(safeHandler) {
            observationDao.observeScreenSessionsSince(minDate).collect { list ->
                observedScreenSessions = list.map { it.toDomain() }
                recomputeObservationPulse()
            }
        }
        viewModelScope.launch(safeHandler) {
            observationDao.observeAllRules().collect { list ->
                observedCategoryRules = list.associate { it.packageName to it.toDomain() }
                recomputeObservationPulse()
            }
        }
        viewModelScope.launch(safeHandler) {
            observationDao.observeRecentSyncWindows().collect { list ->
                observedSyncWindows = list.map { it.toDomain() }
                recomputeObservationPulse()
            }
        }
    }

    private fun recomputeObservationPulse(
        recordsOverride: List<LedgerRecord>? = null,
        localeOverride: AppLocale? = null
    ) {
        val st = _uiState.value
        val nowMs = System.currentTimeMillis()
        val zoneId = ZoneId.systemDefault()
        val todayStr = LocalDate.now(zoneId).toString()
        val report = ZeroInputPulseEngine.buildReport(
            appSessions = observedAppSessions,
            screenSessions = observedScreenSessions,
            rules = observedCategoryRules,
            syncWindows = observedSyncWindows,
            ledgerRecords = recordsOverride ?: st.records,
            todayDateLocal = todayStr,
            nowEpochMs = nowMs,
            zoneId = zoneId,
            hasUsagePermission = st.hasUsageStatsPermission,
            observationEnabled = st.autoObservationEnabled,
            locale = localeOverride ?: st.resolvedLocale
        )
        _uiState.update { it.copy(observationPulseReport = report) }
    }

    fun setShowTodayPulse(show: Boolean) {
        _uiState.update { it.copy(showTodayPulse = show) }
    }

    fun syncObservationNow() {
        if (_uiState.value.isObservationSyncing) return
        viewModelScope.launch(safeHandler) {
            _uiState.update { it.copy(isObservationSyncing = true) }
            try {
                AndroidUsageObservationCollector.syncNow(getApplication())
            } finally {
                val hasPerm = runCatching { AndroidUsageObservationCollector.hasUsageStatsPermission(getApplication()) }.getOrDefault(false)
                val days = runCatching { observationDao.countDistinctObservedDays() }.getOrDefault(0)
                _uiState.update {
                    it.copy(
                        isObservationSyncing = false,
                        hasUsageStatsPermission = hasPerm,
                        observationExperimentDays = days
                    )
                }
                recomputeObservationPulse()
            }
        }
    }

    fun setAutoObservationEnabled(enabled: Boolean) {
        val loc = _uiState.value.resolvedLocale
        settingsStore.setAutoObservationEnabled(enabled, immediate = true)
        ObservationSyncScheduler.syncSchedule(getApplication())
        _uiState.update { it.copy(autoObservationEnabled = enabled) }
        recomputeObservationPulse()
        if (enabled) {
            syncObservationNow()
            showToast(loc.tr("Đã bật quan sát tự động (local-first).", "Automatic observation enabled (local-first)."))
        } else {
            showToast(loc.tr("Đã tắt quan sát tự động.", "Automatic observation turned off."))
        }
    }

    fun recategorizeObservedApp(packageName: String, appLabel: String, newGroup: ObservedGroup) {
        val loc = _uiState.value.resolvedLocale
        viewModelScope.launch(safeHandler) {
            val existing = observedCategoryRules[packageName]
            val confirmed = AppCategoryClassifier.applyUserOverride(
                packageName = packageName,
                appLabel = appLabel,
                newGroup = newGroup,
                androidCategory = existing?.androidCategory ?: AppCategoryClassifier.ANDROID_CATEGORY_UNDEFINED,
                nowMs = System.currentTimeMillis()
            )
            observationDao.upsertRule(AppCategoryRuleEntity.fromDomain(confirmed))
            settingsStore.recordObservationRecategorize()
            _uiState.update { it.copy(observationRecategorizeCount = settingsStore.getObservationRecategorizeCount()) }
            showToast(
                loc.tr(
                    "Đã lưu \"$appLabel\" → ${newGroup.localizedLabel(loc)} (Đã xác nhận).",
                    "Saved \"$appLabel\" → ${newGroup.localizedLabel(loc)} (Confirmed)."
                )
            )
        }
    }

    fun clearAllObservedData() {
        val loc = _uiState.value.resolvedLocale
        viewModelScope.launch(safeHandler) {
            settingsStore.setObservationClearedFloorMs(System.currentTimeMillis(), immediate = true)
            observationDao.clearAllObservedHistory()
            _uiState.update { it.copy(observationExperimentDays = 0) }
            showToast(
                loc.tr(
                    "Đã xóa toàn bộ lịch sử quan sát (Sổ cái 24h & dữ liệu cũ vẫn nguyên vẹn).",
                    "Cleared all observed history (your 24h ledger & existing data remain intact)."
                )
            )
        }
    }

    fun toggleFocusPin(enabled: Boolean) {
        val loc = _uiState.value.resolvedLocale
        val nowMs = System.currentTimeMillis()
        settingsStore.setFocusPinEnabled(enabled, immediate = true)
        val preview = FocusPinPolicy.resolve(_uiState.value.records, _uiState.value.activeTimer, nowMs, ZoneId.systemDefault(), loc)
        _uiState.update { it.copy(focusPinEnabled = enabled, focusPinPreview = preview) }
        reminderScheduler.syncFocusPin(enabled, _uiState.value.records, _uiState.value.activeTimer, nowMs)
        if (enabled) {
            if (!CompletionNotificationHelper.hasNotificationPermission(getApplication())) {
                _uiState.update { it.copy(requestNotificationPermissionNonce = it.requestNotificationPermissionNonce + 1) }
                showToast(loc.tr("Hãy bật quyền Thông báo để ghim hoạt động tập trung.", "Enable notification permission to pin your focus session."))
            } else {
                showToast(loc.tr("Đã ghim thông báo: ${preview.headline}", "Pinned notification: ${preview.headline}"))
            }
        } else {
            showToast(loc.tr("Đã tắt ghim thông báo tập trung.", "Unpinned focus notification."))
        }
    }

    fun onNotificationPermissionGranted() {
        val state = _uiState.value
        if (state.focusPinEnabled) {
            reminderScheduler.syncFocusPin(true, state.records, state.activeTimer, System.currentTimeMillis())
        }
    }

    fun openFocusFromNotification(title: String?, categoryKey: String?, tagId: String?) {
        val cleanTitle = title?.trim().orEmpty()
        _uiState.update { cur ->
            val canPrefill = cur.activeTimer == null && cleanTitle.isNotEmpty()
            cur.copy(
                currentTab = AppTab.FOCUS,
                showScheduleWorkspace = false,
                showProfileSettings = false,
                showWallyOverlay = false,
                timerInputTitle = if (canPrefill) cleanTitle else cur.timerInputTitle,
                timerInputCategoryKey = if (canPrefill) TimeCategory.fromKeyOrDefault(categoryKey).key else cur.timerInputCategoryKey,
                timerInputTagId = if (canPrefill) tagId else cur.timerInputTagId
            )
        }
        val after = _uiState.value
        if (after.activeTimer == null && cleanTitle.isNotEmpty()) {
            settingsStore.saveTimerInputDraft(
                TimerInputDraft(
                    title = after.timerInputTitle,
                    categoryKey = after.timerInputCategoryKey,
                    tagId = after.timerInputTagId
                )
            )
        }
    }

    private fun refreshTimerTick() {
        val session = _uiState.value.activeTimer
        if (session == null) {
            if (_timerTickState.value != TimerTickState()) {
                _timerTickState.value = TimerTickState()
            }
            return
        }
        val nowMs = System.currentTimeMillis()
        val currentBootCount = TimerAndSettingsStore.readDeviceBootCount(getApplication())
        val snapshot = session.computeElapsedSeconds(
            nowEpochMs = nowMs,
            nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            currentBootCount = currentBootCount
        )
        _timerTickState.value = TimerTickState(
            elapsedSeconds = snapshot.elapsedSeconds,
            clockSkewDetected = snapshot.clockSkewDetected,
            breakNudgeVisible = snapshot.elapsedSeconds >= 90L * 60L
        )
        val zone = ZoneId.systemDefault()
        val effectiveNowMs = snapshot.effectiveEndEpochMs
        val todayStr = Instant.ofEpochMilli(effectiveNowMs).atZone(zone).toLocalDate().toString()
        val state = _uiState.value
        val fastDayStats = LedgerAnalyticsCalculator.computeDayStats(
            dateLocal = todayStr,
            records = state.records,
            zoneId = zone,
            nowEpochMs = effectiveNowMs,
            activeTimer = session
        )
        val prevRecordedMin = (DashboardSummary.from(state.todayStats).recordedSeconds + 30L) / 60L
        val nextRecordedMin = (DashboardSummary.from(fastDayStats).recordedSeconds + 30L) / 60L
        if (state.todayDateLocal != todayStr || prevRecordedMin != nextRecordedMin) {
            _uiState.update { cur ->
                if (cur.activeTimer == session) {
                    cur.copy(todayDateLocal = todayStr, todayStats = fastDayStats)
                } else {
                    cur
                }
            }
            WallyActionController.notifyAllWidgets(getApplication())
        }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update {
            it.copy(
                currentTab = tab,
                isShowingDailyReview = false
            )
        }
        recomputeStats(_uiState.value.records)
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch(safeHandler) {
            delay(3600L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    fun dismissToast() {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = null) }
    }

    // ------------------- LUỒNG A: TIMER & XÚC XẮC -------------------

    fun onTimerTitleChange(newTitle: String) {
        if (_uiState.value.activeTimer != null) return
        val capped = newTitle.take(110)
        _uiState.update { it.copy(timerInputTitle = capped) }
        persistPreTimerDraft()
    }

    fun onTimerCategoryChange(categoryKey: String) {
        if (_uiState.value.activeTimer != null) return
        _uiState.update { state ->
            val preferredCat = TimeCategory.fromKeyOrDefault(categoryKey)
            val diceCtx = DopamineTimeDiceEngine.deriveContextFromRecords(
                todayDateLocal = state.todayDateLocal,
                records = state.records,
                nowEpochMs = System.currentTimeMillis(),
                consecutiveBreakRolls = state.consecutiveBreakRolls,
                preferredFocusCategory = preferredCat
            )
            val (cogState, probItems) = DopamineTimeDiceEngine.computeProbabilities(diceCtx, state.resolvedLocale)
            state.copy(
                timerInputCategoryKey = categoryKey,
                diceCognitiveState = cogState,
                diceFaceProbabilities = probItems
            )
        }
        persistPreTimerDraft()
    }

    fun cleanTimerDraft() {
        if (_uiState.value.activeTimer != null) return
        _uiState.update { it.copy(timerInputTitle = "", timerInputCategoryKey = "work", timerInputTagId = null) }
        settingsStore.saveTimerInputDraft(null, immediate = true)
    }

    private fun persistPreTimerDraft(immediate: Boolean = false) {
        val s = _uiState.value
        if (s.activeTimer != null) return
        settingsStore.saveTimerInputDraft(
            TimerInputDraft(s.timerInputTitle, s.timerInputCategoryKey, s.timerInputTagId),
            immediate = immediate
        )
    }

    fun rollTimeDice() {
        val current = _uiState.value
        if (current.isRollingDice) return

        viewModelScope.launch(safeHandler) {
            _uiState.update { it.copy(isRollingDice = true) }
            for (step in 1..6) {
                _uiState.update { it.copy(rollingPreviewFaceNumber = (step % 6) + 1) }
                delay(70L)
            }

            val stateSnap = _uiState.value
            val preferredCat = TimeCategory.fromKeyOrDefault(stateSnap.timerInputCategoryKey)
            val diceCtx = DopamineTimeDiceEngine.deriveContextFromRecords(
                todayDateLocal = stateSnap.todayDateLocal,
                records = stateSnap.records,
                nowEpochMs = System.currentTimeMillis(),
                consecutiveBreakRolls = stateSnap.consecutiveBreakRolls,
                preferredFocusCategory = preferredCat
            )

            val rollLoc = stateSnap.resolvedLocale
            val result = DopamineTimeDiceEngine.roll(diceCtx, locale = rollLoc)
            val newConsecutiveBreaks = if (result.selectedFace.actionKind == DiceActionKind.WORK_FOCUS) {
                0
            } else {
                stateSnap.consecutiveBreakRolls + 1
            }

            val nextCtx = diceCtx.copy(consecutiveBreakRolls = newConsecutiveBreaks)
            val (nextCogState, nextProbs) = DopamineTimeDiceEngine.computeProbabilities(nextCtx, rollLoc)

            _uiState.update { state ->
                state.copy(
                    isRollingDice = false,
                    rollingPreviewFaceNumber = result.selectedFace.faceNumber,
                    lastDiceRoll = result,
                    consecutiveBreakRolls = newConsecutiveBreaks,
                    diceCognitiveState = nextCogState,
                    diceFaceProbabilities = nextProbs,
                    timerInputTitle = if (state.activeTimer == null) result.selectedFace.activityTitle else state.timerInputTitle,
                    timerInputCategoryKey = if (state.activeTimer == null) result.selectedFace.category.key else state.timerInputCategoryKey
                )
            }

            showToast("🎲 ${result.selectedFace.headline}")
        }
    }

    fun applyDiceRollAndStartTimer() {
        val current = _uiState.value
        val loc = current.resolvedLocale
        if (current.activeTimer != null) {
            showToast(loc.tr("Đang có bộ đếm chạy. Hãy kết thúc phiên hiện tại trước.", "A timer is already running. Finish the current session first."))
            return
        }
        val roll = current.lastDiceRoll
        if (roll == null) {
            rollTimeDice()
            return
        }

        val face = roll.selectedFace
        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val currentBootCount = TimerAndSettingsStore.readDeviceBootCount(getApplication())
        val session = ActiveTimerSession(
            title = face.activityTitle,
            categoryKey = face.category.key,
            startedAtEpochMs = nowEpoch,
            startedElapsedRealtimeMs = nowElapsed,
            timezone = ZoneId.systemDefault().id,
            targetDurationSeconds = face.durationSeconds,
            startedBootCount = currentBootCount
        )
        settingsStore.savePausedTimer(null, immediate = true)
        settingsStore.saveActiveTimer(session)
        settingsStore.saveTimerInputDraft(null, immediate = true)
        _timerTickState.value = TimerTickState()
        _uiState.update {
            it.copy(
                activeTimer = session,
                pausedTimer = null,
                timerInputTitle = face.activityTitle,
                timerInputCategoryKey = face.category.key,
                currentTab = AppTab.FOCUS
            )
        }
        refreshTimerTick()
        startTicker()
        recomputeStats(_uiState.value.records)
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(loc.tr("▶ Đã bắt đầu: ${face.activityTitle} (${face.durationMinutes}p).", "▶ Started: ${face.activityTitle} (${face.durationMinutes}m)."))
    }

    fun startTimer() {
        val current = _uiState.value
        if (current.activeTimer != null) return
        val loc = current.resolvedLocale
        val title = current.timerInputTitle.trim()
        if (title.isEmpty()) {
            showToast(loc.tr("Hãy nhập tên hoạt động trước khi bấm Bắt đầu.", "Enter an activity title before starting."))
            return
        }
        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val currentBootCount = TimerAndSettingsStore.readDeviceBootCount(getApplication())
        val targetSecs = if (current.pomodoroMode) current.pomodoroTargetMinutes.coerceIn(5, 120) * 60L else null
        val session = ActiveTimerSession(
            title = title,
            categoryKey = current.timerInputCategoryKey,
            startedAtEpochMs = nowEpoch,
            startedElapsedRealtimeMs = nowElapsed,
            timezone = ZoneId.systemDefault().id,
            targetDurationSeconds = targetSecs,
            startedBootCount = currentBootCount,
            tagId = current.timerInputTagId
        )
        settingsStore.savePausedTimer(null, immediate = true)
        settingsStore.saveActiveTimer(session)
        settingsStore.saveTimerInputDraft(null, immediate = true)
        _timerTickState.value = TimerTickState()
        _uiState.update {
            it.copy(
                activeTimer = session,
                pausedTimer = null
            )
        }
        refreshTimerTick()
        startTicker()
        recomputeStats(_uiState.value.records)
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(loc.tr("Đồng hồ đã bắt đầu đo.", "Timer started."))
    }

    fun pauseRunningTimer() {
        if (_uiState.value.activeTimer == null) return
        viewModelScope.launch(safeHandler) {
            when (val res = WallyActionController.pauseActiveTimer(getApplication())) {
                is WallyActionController.ActionOutcome.Ok -> {
                    _timerTickState.value = TimerTickState()
                    _uiState.update {
                        it.copy(
                            activeTimer = null,
                            pausedTimer = settingsStore.loadPausedTimer()
                        )
                    }
                    recomputeStats(_uiState.value.records)
                    showToast(res.messageVi)
                }
                is WallyActionController.ActionOutcome.Blocked -> showToast(res.messageVi)
            }
        }
    }

    fun resumePausedTimer() {
        if (_uiState.value.pausedTimer == null || _uiState.value.activeTimer != null) return
        viewModelScope.launch(safeHandler) {
            when (val res = WallyActionController.resumePausedTimer(getApplication())) {
                is WallyActionController.ActionOutcome.Ok -> {
                    val resumed = settingsStore.loadActiveTimer()
                    _timerTickState.value = TimerTickState()
                    _uiState.update {
                        it.copy(
                            activeTimer = resumed,
                            pausedTimer = null
                        )
                    }
                    refreshTimerTick()
                    startTicker()
                    recomputeStats(_uiState.value.records)
                    showToast(res.messageVi)
                }
                is WallyActionController.ActionOutcome.Blocked -> showToast(res.messageVi)
            }
        }
    }

    fun discardPausedTimer() {
        settingsStore.savePausedTimer(null, immediate = true)
        _uiState.update { it.copy(pausedTimer = null) }
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(_uiState.value.resolvedLocale.tr("Đã đóng bộ đếm đang tạm dừng (phần đã đo trước đó vẫn giữ trong Sổ cái).", "Dismissed paused timer (previously logged time remains in your Ledger)."))
    }

    fun stopAndSaveTimer() {
        val session = _uiState.value.activeTimer ?: return
        val currentBootCount = TimerAndSettingsStore.readDeviceBootCount(getApplication())
        val snapshot = session.computeElapsedSeconds(
            nowEpochMs = System.currentTimeMillis(),
            nowElapsedRealtimeMs = SystemClock.elapsedRealtime(),
            currentBootCount = currentBootCount
        )
        if (snapshot.elapsedSeconds < 1L) {
            showToast(_uiState.value.resolvedLocale.tr("Đồng hồ cần chạy ít nhất 1 giây.", "Timer needs to run for at least 1 second."))
            return
        }

        // v1.0.6 (R01): phiên > 24h được cắt thành các đoạn <= 24h và ghi MỘT giao dịch; không còn "không lưu được, chỉ còn Hủy".
        val zone = runCatching { ZoneId.of(session.timezone) }.getOrDefault(ZoneId.systemDefault())
        if (!timerStopGuard.tryAcquire()) return // bấm đúp: chỉ một lượt ghi tại một thời điểm
        viewModelScope.launch(safeHandler) {
            try {
                handleTimerCommit(session, snapshot.effectiveEndEpochMs, zone)
            } finally {
                timerStopGuard.release()
            }
        }
    }

    private suspend fun handleTimerCommit(session: ActiveTimerSession, endEpochMs: Long, zone: ZoneId) {
        val loc = _uiState.value.resolvedLocale
        run {
            when (val result = TimerCommit.run(
                dao = ledgerDao,
                title = session.title,
                categoryKey = session.categoryKey,
                startedAtEpochMs = session.startedAtEpochMs,
                endEpochMs = endEpochMs,
                zone = zone,
                tagId = session.tagId,
                taskId = session.taskId,
                habitId = session.habitId,
                locale = loc
            )) {
                is TimerCommitResult.Overlap -> {
                    val durationMs = endEpochMs - session.startedAtEpochMs
                    if (durationMs in 1L..86_400_000L) {
                        val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
                        val dateLocal = Instant.ofEpochMilli(session.startedAtEpochMs).atZone(zone).toLocalDate().toString()
                        val conflicts = ActivityBreakEngine.findAllOverlaps(
                            startMs = session.startedAtEpochMs,
                            endMs = endEpochMs,
                            existingRecords = currentRecords,
                            activeTimer = null,
                            nowEpochMs = endEpochMs,
                            locale = loc
                        )
                        val built = LedgerValidator.validateAndBuildRecord(
                            source = "timer",
                            rawTitle = session.title,
                            rawCategory = session.categoryKey,
                            dateLocal = dateLocal,
                            inputDurationMinutes = null,
                            startedAt = session.startedAtEpochMs,
                            endedAt = endEpochMs,
                            existingRecords = emptyList(),
                            activeTimer = null,
                            nowEpochMs = endEpochMs,
                            zoneId = zone,
                            idempotencyKey = TimerSegments.idempotencyKey(session.startedAtEpochMs, 0),
                            tagId = session.tagId,
                            taskId = session.taskId,
                            habitId = session.habitId,
                            locale = loc
                        )
                        if (conflicts.isNotEmpty() && built is ValidationResult.Valid) {
                            _uiState.update {
                                it.copy(
                                    pendingOverlapConflict = PendingOverlapConflict(
                                        incoming = built.record,
                                        conflicts = conflicts,
                                        finishTimerOnResolve = true
                                    )
                                )
                            }
                            return
                        }
                    }
                    showToast(
                        result.message + loc.tr(
                            " Phiên đo vẫn được giữ: hãy sửa hoặc xóa bản ghi trùng rồi bấm Dừng & Lưu lại.",
                            " Timer session preserved: edit or delete the overlapping entry, then tap Stop & Save again."
                        )
                    )
                }
                is TimerCommitResult.Invalid -> showToast(result.message)
                is TimerCommitResult.Saved -> {
                    finishTimerAfterCommit()
                    showToast(
                        if (result.segments > 1) {
                            loc.tr(
                                "Đã ghi phiên đo dài vào sổ cái thành ${result.segments} đoạn liên tiếp (mỗi đoạn tối đa 24 giờ).",
                                "Saved long timer session across ${result.segments} consecutive segments (up to 24h each)."
                            )
                        } else {
                            loc.tr("Đã ghi phiên đo vào sổ cái thời gian.", "Saved timer session to your ledger.")
                        }
                    )
                }
                TimerCommitResult.AlreadyCommitted -> {
                    finishTimerAfterCommit()
                    showToast(loc.tr("Phiên đo này đã được ghi từ trước nên không ghi lại.", "This timer session was already saved; duplicate skipped."))
                }
            }
        }
    }

    private fun finishTimerAfterCommit() {
        settingsStore.saveActiveTimer(null)
        settingsStore.savePausedTimer(null, immediate = true)
        _timerTickState.value = TimerTickState()
        _uiState.update {
            it.copy(
                activeTimer = null,
                pausedTimer = null,
                currentTab = AppTab.SCHEDULE
            )
        }
        // Phiên đã rời khỏi trạng thái "đang chạy": số liệu dẫn xuất không được còn tính cả phiên đang chạy lẫn bản ghi vừa ghi.
        recomputeStats(_uiState.value.records)
    }

    fun cancelRunningTimer() {
        if (_uiState.value.activeTimer == null) return
        settingsStore.saveActiveTimer(null)
        _timerTickState.value = TimerTickState()
        _uiState.update {
            it.copy(
                activeTimer = null
            )
        }
        recomputeStats(_uiState.value.records)
        showToast(_uiState.value.resolvedLocale.tr("Đã hủy phiên đo hiện tại.", "Cancelled current timer session."))
    }

    // ------------------- LUỒNG B: AI CHAT — COMPACT BATCH CARD -------------------

    fun onChatInputChange(text: String) {
        _uiState.update { it.copy(chatInputText = text) }
        settingsStore.saveChatInputDraft(text)
    }

    fun applyChatExample(example: String) {
        _uiState.update { it.copy(chatInputText = example) }
        settingsStore.saveChatInputDraft(example)
    }

    fun cleanChatInput() {
        _uiState.update { it.copy(chatInputText = "") }
        settingsStore.saveChatInputDraft("", immediate = true)
    }

    fun analyzeChatInput() {
        val text = _uiState.value.chatInputText.trim()
        if (text.isEmpty()) {
            showToast(_uiState.value.resolvedLocale.tr("Hãy nhập hoạt động và thời lượng.", "Enter an activity and duration."))
            return
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val nowTime = LocalTime.now(zone)

        // v1.0.9 (P0 F6): guard không khả dụng ⇒ giữ input, báo lỗi rõ ràng, KHÔNG gọi AI, KHÔNG tạo/xác nhận đề xuất.
        // Không có đường nào bỏ qua guard để vẫn ghi dữ liệu.
        val guardStatus = GuardHealth.check()
        if (!guardStatus.ok) {
            guardStatus.cause?.let { if (GuardHealth.shouldReportOnce()) CrashRecorder.record(it) }
            _uiState.update {
                it.copy(
                    chatFault = AiFault.GUARD_UNAVAILABLE,
                    chatPhase = ChatPhaseMachine.next(ChatPhase.SENDING, ChatEvent.Result(0, AiFault.GUARD_UNAVAILABLE)),
                    lastCrashReport = CrashRecorder.readLast()
                )
            }
            return
        }

        // AI-01 CLOSURE cancel branch begin
        // Lệnh hủy chỉ tác động draft chưa lưu trong RAM (không Ledger/DB) và hủy cả kết quả phân tích đang chạy khi cần.
        // v1.0.13 (C1): "xóa X <thời lượng>" với X ngoài ứng dụng chỉ là lệnh khi X khớp một đề xuất đang chờ; còn lại đi lên cloud như mô tả hoạt động.
        val toDraftRef = { p: EditableProposalDraft -> DraftRef(p.id, p.title, p.rawInput, p.durationMinutes) }
        val cancelCommand = CancelCommandParser.parse(text) ?: CancelCommandParser.parseDraftReference(text, _uiState.value.proposals.map(toDraftRef))
        if (cancelCommand != null) {
            var outcome: CancelOutcome? = null
            _uiState.update { state ->
                val (o, remaining) = ProposalLifecycle.applyCancel(
                    drafts = state.proposals,
                    toRef = toDraftRef,
                    command = cancelCommand,
                    analysisInFlight = state.isAnalyzingChat,
                    epoch = chatRunner.epoch,
                    locale = state.resolvedLocale
                )
                outcome = o
                state.copy(
                    proposals = remaining,
                    expandedProposalId = if (remaining.any { it.id == state.expandedProposalId }) state.expandedProposalId else null,
                    chatInputText = if (o.askBack) state.chatInputText else "",
                    chatAnswer = if (o.askBack) ChatAnswer.clarification(text, o.message, emptyList()) else null,
                    isAnalyzingChat = state.isAnalyzingChat && !o.invalidateInFlight,
                    chatPhase = ChatPhaseMachine.next(
                        state.chatPhase,
                        if (o.invalidateInFlight) ChatEvent.Cancelled else ChatEvent.DraftsChanged(remaining.size)
                    )
                )
            }
            val done = outcome
            if (done != null && done.invalidateInFlight) chatRunner.cancelStaleJob()
            if (done != null && !done.askBack) showToast(done.message)
            return
        }
        // AI-01 CLOSURE cancel branch end

        // WALLY API-FIRST begin
        // Mọi câu ngôn ngữ tự nhiên đi qua Cloud AI (kể cả "Học 45p"). Không định tuyến cục bộ, không chatbot cục bộ.
        // Chưa có khóa / chưa bật AI: hướng dẫn cấu hình, giữ input, KHÔNG gọi mạng và KHÔNG tự phân tích cục bộ.
        val aiPrefs = _uiState.value.aiPreferences
        if (!aiPrefs.optInEnabled || aiPrefs.apiKey.isBlank()) {
            _uiState.update {
                it.copy(
                    chatFault = AiFault.NOT_CONFIGURED,
                    lastAnalysisSource = OutcomeSource.NOT_CONFIGURED,
                    chatPhase = ChatPhaseMachine.next(
                        ChatPhase.SENDING, ChatEvent.Result(0, AiFault.NOT_CONFIGURED)
                    )
                )
            }
            return
        }
        // WALLY API-FIRST end

        // v1.0.6 (F-V105-04): chống bấm đúp bằng quyền sở hữu theo vé; sau "Hủy" lượt mới chạy ngay, lượt cũ không ghi gì.
        val snap = _uiState.value
        val openDrafts = snap.proposals.map { it.toOpenSnapshot() }
        chatRunner.submit(text) {
            val plan = wallyIntelligence.prepareChatTurn(
                userText = text,
                today = today,
                nowTime = nowTime,
                zone = zone,
                perms = snap.aiReadPermissions,
                lastQueryContext = snap.lastQueryContext,
                records = snap.records,
                tags = snap.tags,
                goals = snap.goals,
                tasks = snap.tasks,
                habits = snap.habits,
                habitLogs = snap.habitLogs,
                activeTimer = snap.activeTimer,
                openDrafts = openDrafts
            )
            val pendingDraft = wallyIntelligence.currentConversationSnapshot(snap.aiReadPermissions)?.pendingProposal
            val visibleCloudTags = if (
                snap.aiReadPermissions.readLedger ||
                snap.aiReadPermissions.readGoals ||
                snap.aiReadPermissions.readTasks
            ) snap.tags else emptyList()
            val rawOutcome = GeminiProposalClient.analyzeInput(
                userText = text,
                today = today,
                nowTime = nowTime,
                timezoneId = zone.id,
                optInEnabled = aiPrefs.optInEnabled,
                baseUrl = aiPrefs.baseUrl,
                apiKey = aiPrefs.apiKey,
                modelName = aiPrefs.modelName,
                trustedHost = aiPrefs.trustedHost,
                lastQuery = plan.effectiveLastQuery,
                adaptiveContext = plan.adaptiveContext,
                activeTags = visibleCloudTags,
                pendingDraft = pendingDraft,
                locale = snap.resolvedLocale
            )
            wallyIntelligence.finalizeChatTurn(
                userText = text,
                plan = plan,
                outcome = rawOutcome,
                perms = snap.aiReadPermissions,
                records = snap.records,
                activeTimer = snap.activeTimer,
                zone = zone,
                tags = snap.tags,
                tasks = snap.tasks,
                openDrafts = openDrafts
            )
        }
    }

    private fun EditableProposalDraft.toOpenSnapshot(): com.timewallet.mvp.domain.usecase.OpenChatDraftSnapshot =
        com.timewallet.mvp.domain.usecase.OpenChatDraftSnapshot(
            id = id,
            title = title,
            categoryKey = categoryKey,
            tagId = tagId,
            dateLocal = dateLocal,
            startLocal = startLocal.ifBlank { null },
            endLocal = endLocal.ifBlank { null },
            durationMinutes = durationMinutesText.trim().toIntOrNull(),
            isFuturePlanned = isFuturePlanned,
            taskId = taskId
        )

    /** Nút "Hủy": ngắt yêu cầu đang chạy, bỏ kết quả muộn, giữ nguyên nội dung đã nhập. */
    fun cancelAnalysis() {
        if (!chatRunner.cancel()) return
        showToast(_uiState.value.resolvedLocale.tr("Đã hủy phân tích. Nội dung bạn nhập được giữ lại.", "Cancelled analysis. Your input is preserved."))
    }

    fun dismissChatAnswer() {
        _uiState.update {
            it.copy(chatAnswer = null, chatPhase = ChatPhaseMachine.next(it.chatPhase, ChatEvent.Dismissed))
        }
    }

    fun dismissChatError() {
        _uiState.update {
            it.copy(chatFault = null, chatPhase = ChatPhaseMachine.next(it.chatPhase, ChatEvent.Dismissed))
        }
    }

    fun toggleExpandProposal(proposalId: String) {
        _uiState.update { state ->
            val nextId = if (state.expandedProposalId == proposalId) null else proposalId
            state.copy(expandedProposalId = nextId)
        }
    }

    fun updateProposalDraft(
        proposalId: String,
        transform: (EditableProposalDraft) -> EditableProposalDraft
    ) {
        _uiState.update { state ->
            state.copy(
                proposals = state.proposals.map { if (it.id == proposalId) transform(it) else it }
            )
        }
        val cur = _uiState.value
        wallyIntelligence.syncOpenDrafts(cur.proposals.map { it.toOpenSnapshot() }, cur.aiReadPermissions, cur.tags)
        settingsStore.saveChatProposalsDraft(cur.proposals.map { it.toSavedDraft() }, immediate = true)
        persistSharedConversationSnapshot(cur)
        WallyActionController.notifyAllWidgets(getApplication())
    }

    fun discardProposal(proposalId: String) {
        _uiState.update { state ->
            state.copy(
                proposals = state.proposals.filterNot { it.id == proposalId },
                expandedProposalId = if (state.expandedProposalId == proposalId) null else state.expandedProposalId,
                chatAnswer = state.chatAnswer?.takeUnless { it.isTransactionStatus || isRetrySaveLabel(it.label) }
            )
        }
        val cur = _uiState.value
        wallyIntelligence.syncOpenDrafts(cur.proposals.map { it.toOpenSnapshot() }, cur.aiReadPermissions, cur.tags)
        settingsStore.saveChatProposalsDraft(cur.proposals.map { it.toSavedDraft() }, immediate = true)
        persistSharedConversationSnapshot(cur)
        WallyActionController.notifyAllWidgets(getApplication())
    }

    fun clearAllProposals() {
        _uiState.update {
            it.copy(
                proposals = emptyList(),
                expandedProposalId = null,
                chatAnswer = it.chatAnswer?.takeUnless { a -> a.isTransactionStatus || isRetrySaveLabel(a.label) }
            )
        }
        val cur = _uiState.value
        wallyIntelligence.syncOpenDrafts(emptyList(), cur.aiReadPermissions, cur.tags)
        settingsStore.saveChatProposalsDraft(emptyList(), immediate = true)
        persistSharedConversationSnapshot(cur)
        WallyActionController.notifyAllWidgets(getApplication())
    }

    fun confirmSingleProposal(proposalId: String) {
        val draft = _uiState.value.proposals.firstOrNull { it.id == proposalId } ?: return
        confirmProposalsList(listOf(draft))
    }

    /**
     * Xác nhận toàn bộ danh sách đề xuất trong Compact Batch Card (hỗ trợ 5+ hoạt động cùng lúc).
     */
    fun confirmAllProposals() {
        val drafts = _uiState.value.proposals
        if (drafts.isEmpty()) return
        confirmProposalsList(drafts)
    }

    private fun handleProposalSaveFailure(message: String) {
        _uiState.update { state ->
            val loc = state.resolvedLocale
            state.copy(
                chatAnswer = ChatAnswer(
                    question = loc.tr("Lưu đề xuất", "Save proposals"),
                    headline = loc.tr("Lưu chưa thành công", "Save failed"),
                    lines = listOf(
                        message,
                        loc.tr(
                            "Đề xuất của bạn vẫn được giữ nguyên (tên, ngày, giờ, Tag). Hãy kiểm tra rồi bấm ✓ Xác nhận để thử lại.",
                            "Your proposals are intact (title, date, time, tag). Review them and tap ✓ Confirm to retry."
                        )
                    ),
                    isClarification = true,
                    label = loc.tr("Thử lại lưu", "Retry save")
                )
            )
        }
        showToast(message)
    }

    private fun confirmProposalsList(
        drafts: List<EditableProposalDraft>,
        priorSavedCount: Int = 0,
        priorSkippedDuplicates: Int = 0
    ) {
        val zone = ZoneId.systemDefault()
        val loc = _uiState.value.resolvedLocale

        // WALLY A08: một lượt xác nhận tại một thời điểm; bấm lặp không tạo lượt ghi thứ hai.
        if (!confirmGuard.tryAcquire()) {
            showToast(loc.tr("Đang lưu, vui lòng chờ giây lát.", "Saving, please wait a moment."))
            return
        }
        val job = viewModelScope.launch(safeHandler) {
            val nowMs = System.currentTimeMillis()
            val existing = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            when (
                val step = BatchProposalPlanner.plan(
                    inputs = drafts.map { it.toBatchInput() },
                    existingRecords = existing,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zone = zone,
                    locale = loc
                )
            ) {
                is BatchOverlapStep.Invalid -> {
                    val prefix = if (priorSavedCount > 0) {
                        loc.tr("Đã lưu $priorSavedCount bản ghi trước đó; mục kế tiếp không hợp lệ: ", "Saved $priorSavedCount prior entries; next item is invalid: ")
                    } else {
                        loc.tr("Đã hủy lưu lô để bảo toàn dữ liệu: ", "Batch save cancelled to protect data: ")
                    }
                    handleProposalSaveFailure(prefix + step.message)
                }

                is BatchOverlapStep.ReadyAll -> {
                    val result = if (step.inputs.isEmpty()) {
                        ConfirmResult.Committed(0, step.skippedDuplicates)
                    } else {
                        try {
                            BatchConfirm.run(
                                dao = ledgerDao,
                                inputs = step.inputs,
                                activeTimer = _uiState.value.activeTimer,
                                readActiveTimer = { settingsStore.loadActiveTimer() },
                                nowEpochMs = nowMs,
                                zone = zone,
                                locale = loc
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            CrashRecorder.record(t)
                            ConfirmResult.Aborted(loc.tr("Lỗi lưu cục bộ — vui lòng thử lại.", "Local save error — please try again."))
                        }
                    }
                    when (result) {
                        is ConfirmResult.Invalid -> handleProposalSaveFailure(loc.tr("Đã hủy lưu lô để bảo toàn dữ liệu: ${result.message}", "Batch save cancelled to protect data: ${result.message}"))
                        is ConfirmResult.Aborted -> handleProposalSaveFailure(loc.tr("Đã hủy lưu lô: ${result.message}", "Batch save aborted: ${result.message}"))
                        is ConfirmResult.Committed -> {
                            val totalSaved = priorSavedCount + result.savedCount
                            val totalSkipped = priorSkippedDuplicates + result.skippedDuplicates +
                                (if (step.inputs.isEmpty()) 0 else step.skippedDuplicates)
                            val curLoc = _uiState.value.resolvedLocale
                            clearConfirmedDraftsAndNotify(drafts, result.savedCount > 0, zone, nowMs)
                            showToast(ConfirmFeedback.message(totalSaved, totalSkipped, curLoc))
                        }
                    }
                }

                is BatchOverlapStep.ConflictAt -> {
                    var runningSaved = priorSavedCount
                    var runningSkipped = priorSkippedDuplicates + step.skippedDuplicates
                    if (step.safePrefix.isNotEmpty()) {
                        val prefixRes = try {
                            BatchConfirm.run(
                                dao = ledgerDao,
                                inputs = step.safePrefix,
                                activeTimer = _uiState.value.activeTimer,
                                readActiveTimer = { settingsStore.loadActiveTimer() },
                                nowEpochMs = nowMs,
                                zone = zone,
                                locale = loc
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            CrashRecorder.record(t)
                            ConfirmResult.Aborted(loc.tr("Lỗi lưu cục bộ — vui lòng thử lại.", "Local save error — please try again."))
                        }
                        when (prefixRes) {
                            is ConfirmResult.Invalid -> {
                                handleProposalSaveFailure(loc.tr("Đã hủy lưu lô để bảo toàn dữ liệu: ${prefixRes.message}", "Batch save cancelled to protect data: ${prefixRes.message}"))
                                return@launch
                            }
                            is ConfirmResult.Aborted -> {
                                handleProposalSaveFailure(loc.tr("Đã hủy lưu lô: ${prefixRes.message}", "Batch save aborted: ${prefixRes.message}"))
                                return@launch
                            }
                            is ConfirmResult.Committed -> {
                                runningSaved += prefixRes.savedCount
                                runningSkipped += prefixRes.skippedDuplicates
                                val safeIds = step.safePrefix.mapNotNull { it.id }.toSet()
                                val safeDrafts = drafts.filter { it.id in safeIds }
                                clearConfirmedDraftsAndNotify(safeDrafts, prefixRes.savedCount > 0, zone, nowMs)
                            }
                        }
                    }
                    val latestRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
                    val candidate = step.conflictCandidate
                    val freshConflicts = if (candidate.startedAt != null && candidate.endedAt != null) {
                        ActivityBreakEngine.findAllOverlaps(
                            startMs = candidate.startedAt,
                            endMs = candidate.endedAt,
                            existingRecords = latestRecords,
                            activeTimer = _uiState.value.activeTimer,
                            nowEpochMs = nowMs,
                            locale = loc
                        )
                    } else emptyList()
                    _uiState.update { state ->
                        state.copy(
                            pendingOverlapConflict = PendingOverlapConflict(
                                incoming = candidate,
                                conflicts = freshConflicts.ifEmpty { step.conflicts },
                                clearedDraftIds = listOf(step.conflictInputId),
                                remainingChatDraftIds = step.remainingInputIds,
                                priorSavedCount = runningSaved,
                                priorSkippedDuplicates = runningSkipped
                            )
                        )
                    }
                }
            }
        }
        job.invokeOnCompletion { confirmGuard.release() }
    }

    private fun clearConfirmedDraftsAndNotify(
        confirmedDrafts: List<EditableProposalDraft>,
        didSaveNewRows: Boolean,
        zone: ZoneId,
        nowMs: Long
    ) {
        if (confirmedDrafts.isEmpty()) return
        val confirmedIds = confirmedDrafts.map { it.id }.toSet()
        val needsReminderPermission = didSaveNewRows && confirmedDrafts.any { d ->
            if (d.isFuturePlanned) return@any true
            val r = if (d.startLocal.isNotBlank() && d.endLocal.isNotBlank()) {
                LedgerValidator.parseTimeRangeToEpochMillis(d.dateLocal, d.startLocal, d.endLocal, zone)
            } else null
            r != null && r.second > nowMs
        }
        var updatedHistorySnapshot: List<ChatHistoryEntry>? = null
        val confirmHm = LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
        _uiState.update { state ->
            val remaining = state.proposals.filterNot { confirmedIds.contains(it.id) }
            val loc = state.resolvedLocale
            val nextHistory = if (didSaveNewRows) {
                val lines = confirmedDrafts.take(6).map { d ->
                    val durText = if (d.startLocal.isNotBlank() && d.endLocal.isNotBlank()) {
                        "${d.startLocal}–${d.endLocal}"
                    } else {
                        LedgerAnalyticsCalculator.formatCompactDurationSeconds(d.durationMinutes * 60L, loc)
                    }
                    "• ${d.title} ($durText)"
                } + if (confirmedDrafts.size > 6) {
                    listOf(loc.tr("… và ${confirmedDrafts.size - 6} hoạt động khác", "… and ${confirmedDrafts.size - 6} more"))
                } else {
                    emptyList()
                }
                val entry = ChatHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    headline = loc.tr(
                        "✓ Đã lưu ${confirmedDrafts.size} hoạt động vào sổ cái",
                        "✓ Saved ${confirmedDrafts.size} activities to ledger"
                    ),
                    lines = lines,
                    timeText = confirmHm
                )
                (state.chatHistory + entry).takeLast(60).also { updatedHistorySnapshot = it }
            } else {
                state.chatHistory
            }
            state.copy(
                proposals = remaining,
                chatHistory = nextHistory,
                expandedProposalId = state.expandedProposalId?.takeIf { id -> remaining.any { it.id == id } },
                // Thẻ trạng thái ("còn N đề xuất đang chờ") sẽ cũ ngay sau khi commit: xóa; chỉ toast do ứng dụng báo "Đã lưu" sau commit.
                chatAnswer = state.chatAnswer?.takeUnless { it.isTransactionStatus }?.takeUnless { isRetrySaveLabel(it.label) },
                requestNotificationPermissionNonce = if (needsReminderPermission) {
                    state.requestNotificationPermissionNonce + 1
                } else {
                    state.requestNotificationPermissionNonce
                }
            )
        }
        updatedHistorySnapshot?.let { settingsStore.saveChatHistory(it, immediate = true) }
        val afterCommit = _uiState.value
        settingsStore.saveChatProposalsDraft(afterCommit.proposals.map { it.toSavedDraft() }, immediate = true)
        wallyIntelligence.syncOpenDrafts(
            drafts = afterCommit.proposals.map { it.toOpenSnapshot() },
            perms = afterCommit.aiReadPermissions,
            tags = afterCommit.tags
        )
        persistSharedConversationSnapshot(afterCommit)
        WallyActionController.notifyAllWidgets(getApplication())
    }

    fun dismissTagAssignment(assignmentId: String) {
        _uiState.update { state ->
            val remaining = state.pendingTagAssignments.filterNot { it.id == assignmentId }
            state.copy(
                pendingTagAssignments = remaining,
                chatAnswer = if (remaining.isEmpty()) state.chatAnswer?.takeUnless { isTagPendingLabel(it.label) } else state.chatAnswer
            )
        }
        settingsStore.savePendingTagAssignments(_uiState.value.pendingTagAssignments, immediate = true)
        WallyActionController.notifyAllWidgets(getApplication())
    }

    fun approveTagAssignment(assignmentId: String) {
        val proposal = _uiState.value.pendingTagAssignments.firstOrNull { it.id == assignmentId } ?: return
        val zone = ZoneId.systemDefault()
        viewModelScope.launch(safeHandler) {
            val outcome = ledgerDao.updateRecordTagTransactionally(
                recordId = proposal.recordId,
                newTagId = proposal.newTagId,
                newCategoryKey = proposal.newCategoryKey
            )
            if (outcome != DbCommitOutcome.Saved) {
                val msg = (outcome as? DbCommitOutcome.InvalidEntityRejected)?.reason
                    ?: _uiState.value.resolvedLocale.tr("Không thể cập nhật Tag cho phiên này.", "Unable to update Tag for this session.")
                showToast(msg)
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            val updatedRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val snap = _uiState.value
            val token = TagAssignmentUndoToken(
                actionId = "undo_${proposal.id}",
                recordId = proposal.recordId,
                recordTitle = proposal.recordTitle,
                previousTagId = proposal.previousTagId,
                previousTagName = proposal.previousTagName,
                previousCategoryKey = proposal.previousCategoryKey,
                appliedTagId = proposal.newTagId,
                appliedTagName = proposal.newTagName,
                appliedCategoryKey = proposal.newCategoryKey,
                affectedPeriodStart = proposal.affectedPeriodStart,
                affectedPeriodEnd = proposal.affectedPeriodEnd,
                affectedPeriodLabel = proposal.affectedPeriodLabel
            )
            val answer = WallyTagAssignmentEngine.buildRecalculatedChatAnswer(
                token = token,
                updatedRecords = updatedRecords,
                tags = snap.tags,
                budgets = snap.budgets,
                goals = snap.goals,
                activeTimer = snap.activeTimer,
                zone = zone,
                nowEpochMs = nowMs,
                wasUndone = false,
                locale = snap.resolvedLocale
            )
            val confirmHm = LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            var updatedHistory: List<ChatHistoryEntry> = emptyList()
            _uiState.update { s ->
                val remainingAssigns = s.pendingTagAssignments.filterNot { it.id == assignmentId }
                val entry = ChatHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    headline = answer.headline,
                    lines = answer.lines,
                    notes = answer.notes,
                    timeText = confirmHm,
                    label = answer.label
                )
                updatedHistory = (s.chatHistory + entry).takeLast(60)
                s.copy(
                    pendingTagAssignments = remainingAssigns,
                    chatAnswer = answer,
                    chatHistory = updatedHistory
                )
            }
            settingsStore.savePendingTagAssignments(_uiState.value.pendingTagAssignments, immediate = true)
            settingsStore.saveChatHistory(updatedHistory, immediate = true)
            WallyActionController.notifyAllWidgets(getApplication())
            showToast(answer.headline)
        }
    }

    fun undoTagAssignment(token: TagAssignmentUndoToken) {
        if (token.undone) return
        val zone = ZoneId.systemDefault()
        viewModelScope.launch(safeHandler) {
            val outcome = ledgerDao.updateRecordTagTransactionally(
                recordId = token.recordId,
                newTagId = token.previousTagId,
                newCategoryKey = token.previousCategoryKey
            )
            if (outcome != DbCommitOutcome.Saved) {
                val msg = (outcome as? DbCommitOutcome.InvalidEntityRejected)?.reason
                    ?: _uiState.value.resolvedLocale.tr(
                        "Không thể hoàn tác cập nhật Tag.",
                        "Unable to undo tag update."
                    )
                showToast(msg)
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            val updatedRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val snap = _uiState.value
            val answer = WallyTagAssignmentEngine.buildRecalculatedChatAnswer(
                token = token,
                updatedRecords = updatedRecords,
                tags = snap.tags,
                budgets = snap.budgets,
                goals = snap.goals,
                activeTimer = snap.activeTimer,
                zone = zone,
                nowEpochMs = nowMs,
                wasUndone = true,
                locale = snap.resolvedLocale
            )
            val undoHm = LocalTime.now().format(java.time.format.DateTimeFormatter.ofPattern("HH:mm"))
            var updatedHistory: List<ChatHistoryEntry> = emptyList()
            _uiState.update { s ->
                val entry = ChatHistoryEntry(
                    id = UUID.randomUUID().toString(),
                    isUser = false,
                    headline = answer.headline,
                    lines = answer.lines,
                    notes = answer.notes,
                    timeText = undoHm,
                    label = answer.label
                )
                updatedHistory = (s.chatHistory + entry).takeLast(60)
                s.copy(
                    chatAnswer = answer,
                    chatHistory = updatedHistory
                )
            }
            settingsStore.saveChatHistory(updatedHistory, immediate = true)
            WallyActionController.notifyAllWidgets(getApplication())
            showToast(answer.headline)
        }
    }

    // ------------------- LUỒNG C: HISTORY, CHUYỂN DỰ KIẾN -> THỰC TẾ, SỬA & XÓA -------------------

    fun setHistoryFilter(filter: HistoryFilter) {
        _uiState.update { it.copy(historyFilter = filter) }
    }

    fun openEditRecord(record: LedgerRecord) {
        _uiState.update { it.copy(editingRecord = record) }
    }

    fun closeEditRecord() {
        _uiState.update { it.copy(editingRecord = null) }
    }

    /**
     * Mở hộp thoại xác nhận trạng thái thực tế cho bản ghi PLANNED / DOING / PENDING_CONFIRMATION,
     * hoặc mở hộp thoại đối soát chồng lấn nếu bản ghi đang ở trạng thái PENDING / BREAK_REJECTED.
     */
    fun confirmPlannedOrActiveRecord(record: LedgerRecord) {
        if (record.isNeedsReconciliation) {
            openReconciliationDialog(record)
        } else {
            openConfirmationDialog(record)
        }
    }

    fun openConfirmationDialog(record: LedgerRecord) {
        _uiState.update { it.copy(confirmingRecord = record) }
    }

    fun closeConfirmationDialog() {
        _uiState.update { it.copy(confirmingRecord = null) }
    }

    fun openActivityConfirmationFromNotification(recordId: String) {
        viewModelScope.launch(safeHandler) {
            val target = _uiState.value.records.firstOrNull { it.id == recordId }
                ?: ledgerDao.getAllRecordsSnapshot().firstOrNull { it.id == recordId }?.toDomain()
            val loc = _uiState.value.resolvedLocale
            if (target == null) {
                showToast(loc.tr("Hoạt động này không còn tồn tại trong sổ cái.", "This activity is no longer in the ledger."))
                return@launch
            }
            if (target.isCancelled) {
                showToast(loc.tr("Hoạt động \"${target.title}\" đã được đánh dấu hủy trước đó.", "\"${target.title}\" was already marked cancelled."))
                return@launch
            }
            _uiState.update { it.copy(isShowingDailyReview = false) }
            if (target.isNeedsReconciliation) {
                openReconciliationDialog(target)
            } else {
                _uiState.update { it.copy(confirmingRecord = target) }
            }
        }
    }

    fun openReconciliationDialog(record: LedgerRecord) {
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val start = record.startedAt
            val end = record.endedAt
            val conflicts = if (start != null && end != null) {
                ActivityBreakEngine.findAllOverlaps(
                    startMs = start,
                    endMs = end,
                    existingRecords = currentRecords,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    excludeRecordIds = setOf(record.id),
                    locale = _uiState.value.resolvedLocale
                )
            } else emptyList()
            if (conflicts.isNotEmpty()) {
                _uiState.update {
                    it.copy(pendingOverlapConflict = PendingOverlapConflict(incoming = record, conflicts = conflicts))
                }
            } else {
                _uiState.update { it.copy(confirmingRecord = record) }
            }
        }
    }

    private suspend fun applyConfirmationAction(
        result: ConfirmationActionResult,
        closeConfirmOnSuccess: Boolean = false,
        closeEditOnSuccess: Boolean = false
    ) {
        when (result) {
            is ConfirmationActionResult.Invalid -> showToast(result.messageVi)
            is ConfirmationActionResult.Overlap -> {
                _uiState.update {
                    it.copy(
                        confirmingRecord = null,
                        pendingOverlapConflict = PendingOverlapConflict(
                            incoming = result.candidate,
                            conflicts = result.conflicts,
                            closeEditOnResolve = closeEditOnSuccess
                        )
                    )
                }
            }
            is ConfirmationActionResult.Applied -> {
                val entities = result.updatedRecords.map { LedgerRecordEntity.fromDomain(it) }
                val loc = _uiState.value.resolvedLocale
                when (val commit = ledgerDao.applyOverlapResolutionTransactionally(entities)) {
                    is DbCommitOutcome.OverlapRejected ->
                        showToast(loc.tr("Bị trùng mốc giờ thực tế với \"${commit.conflictingTitle}\".", "Overlaps timed entry \"${commit.conflictingTitle}\"."))
                    is DbCommitOutcome.InvalidEntityRejected ->
                        showToast(commit.reason)
                    DbCommitOutcome.Saved, DbCommitOutcome.DuplicateIgnored -> {
                        val needsReminder = result.updatedRecords.any {
                            it.layer == TimeLayer.PLANNED || it.layer == TimeLayer.ACTIVE
                        }
                        result.updatedRecords.forEach {
                            if (it.isCancelled || (it.layer != TimeLayer.PLANNED && it.layer != TimeLayer.ACTIVE)) {
                                reminderScheduler.cancelReminder(it.id)
                            }
                        }
                        _uiState.update { s ->
                            s.copy(
                                confirmingRecord = if (closeConfirmOnSuccess) null else s.confirmingRecord,
                                editingRecord = if (closeEditOnSuccess) null else s.editingRecord,
                                requestNotificationPermissionNonce = if (needsReminder) {
                                    s.requestNotificationPermissionNonce + 1
                                } else {
                                    s.requestNotificationPermissionNonce
                                }
                            )
                        }
                        showToast(result.messageVi)
                    }
                }
            }
        }
    }

    fun confirmStartDoing() {
        val record = _uiState.value.confirmingRecord ?: return
        val loc = _uiState.value.resolvedLocale
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            applyConfirmationAction(
                result = ConfirmationEngine.startDoingNow(record, currentRecords, _uiState.value.activeTimer, nowMs, zone, locale = loc),
                closeConfirmOnSuccess = true
            )
        }
    }

    fun confirmCompleted(
        overrideTagId: String? = null,
        overrideTagSet: Boolean = false
    ) {
        val record = _uiState.value.confirmingRecord ?: return
        val loc = _uiState.value.resolvedLocale
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val effectiveTagId = if (overrideTagSet) overrideTagId else record.tagId
        val activeTag = effectiveTagId?.let { id -> _uiState.value.tags.firstOrNull { !it.isArchived && it.id == id } }
        val effectiveCategoryKey = activeTag?.category?.key ?: record.category.key
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            applyConfirmationAction(
                result = ConfirmationEngine.confirmCompleted(
                    record = record,
                    existingRecords = currentRecords,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    overrideTagId = effectiveTagId,
                    overrideCategoryKey = effectiveCategoryKey,
                    locale = loc
                ),
                closeConfirmOnSuccess = true
            )
        }
    }

    fun confirmAdjusted(
        title: String,
        startHm: String,
        endHm: String,
        newTagId: String? = null,
        tagOverrideSet: Boolean = false
    ) {
        val record = _uiState.value.confirmingRecord ?: return
        val loc = _uiState.value.resolvedLocale
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val mins = (record.durationSeconds / 60L).toInt().coerceIn(1, 1440)
        val effectiveTagId = if (tagOverrideSet) newTagId else record.tagId
        val activeTag = effectiveTagId?.let { id -> _uiState.value.tags.firstOrNull { !it.isArchived && it.id == id } }
        val effectiveCategoryKey = activeTag?.category?.key ?: record.category.key
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            applyConfirmationAction(
                result = ConfirmationEngine.adjustRecord(
                    existing = record,
                    newTitle = title,
                    newCategoryKey = effectiveCategoryKey,
                    newDateLocal = record.date,
                    newDurationMinutes = mins,
                    newStartHm = startHm,
                    newEndHm = endHm,
                    allowFutureAsPlanned = false,
                    existingRecords = currentRecords,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    newTagId = effectiveTagId,
                    locale = loc
                ),
                closeConfirmOnSuccess = true
            )
        }
    }

    fun confirmInterrupted(actualEndHm: String) {
        val record = _uiState.value.confirmingRecord ?: return
        val loc = _uiState.value.resolvedLocale
        val startMs = record.startedAt
        if (startMs == null) {
            showToast(loc.tr("Chỉ hoạt động có mốc giờ mới ghi nhận điểm gián đoạn theo giờ.", "Only timed activities can record an interruption time."))
            return
        }
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val hmFmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        val startZoned = Instant.ofEpochMilli(startMs).atZone(zone)
        val parsed = LedgerValidator.parseTimeRangeToEpochMillis(
            dateLocal = startZoned.toLocalDate().toString(),
            startHm = startZoned.format(hmFmt),
            endHm = actualEndHm.trim(),
            zoneId = zone
        )
        if (parsed == null) {
            showToast(loc.tr("Giờ kết thúc gián đoạn không hợp lệ (HH:mm) hoặc trùng giờ bắt đầu.", "Invalid stop time (HH:mm) or same as start time."))
            return
        }
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            applyConfirmationAction(
                result = ConfirmationEngine.interruptRecord(
                    existing = record,
                    actualEndedAtMs = parsed.second,
                    existingRecords = currentRecords,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    locale = loc
                ),
                closeConfirmOnSuccess = true
            )
        }
    }

    fun confirmContinued(newEndHm: String) {
        val record = _uiState.value.confirmingRecord ?: return
        val loc = _uiState.value.resolvedLocale
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val startMs = record.startedAt ?: nowMs
        val hmFmt = java.time.format.DateTimeFormatter.ofPattern("HH:mm")
        val startZoned = Instant.ofEpochMilli(startMs).atZone(zone)
        val parsed = LedgerValidator.parseTimeRangeToEpochMillis(
            dateLocal = startZoned.toLocalDate().toString(),
            startHm = startZoned.format(hmFmt),
            endHm = newEndHm.trim(),
            zoneId = zone
        )
        if (parsed == null) {
            showToast(loc.tr("Giờ kết thúc mới không hợp lệ (HH:mm).", "Invalid new end time (HH:mm)."))
            return
        }
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            applyConfirmationAction(
                result = ConfirmationEngine.continueRecord(
                    existing = record,
                    newEndedAtMs = parsed.second,
                    existingRecords = currentRecords,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    locale = loc
                ),
                closeConfirmOnSuccess = true
            )
        }
    }

    fun confirmCancelled() {
        val record = _uiState.value.confirmingRecord ?: return
        val loc = _uiState.value.resolvedLocale
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            applyConfirmationAction(
                result = ConfirmationEngine.cancelRecord(existing = record, nowEpochMs = nowMs, locale = loc),
                closeConfirmOnSuccess = true
            )
        }
    }

    fun dismissOverlapConflict() {
        _uiState.update { it.copy(pendingOverlapConflict = null) }
    }

    fun resolveOverlapConflict(
        decision: BreakDecision,
        adjustedStartHm: String? = null,
        adjustedEndHm: String? = null
    ) {
        val conflict = _uiState.value.pendingOverlapConflict ?: return
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            if (decision == BreakDecision.TIME_ADJUSTED) {
                val range = LedgerValidator.parseTimeRangeToEpochMillis(
                    dateLocal = conflict.incoming.date,
                    startHm = adjustedStartHm.orEmpty(),
                    endHm = adjustedEndHm.orEmpty(),
                    zoneId = zone
                )
                val loc = _uiState.value.resolvedLocale
                if (range == null) {
                    showToast(loc.tr("Giờ bắt đầu/kết thúc mới không hợp lệ (định dạng HH:mm).", "Invalid start/end time (expected HH:mm)."))
                    return@launch
                }
                val alreadyExists = currentRecords.any { it.id == conflict.incoming.id }
                val activeTimerForCheck = if (conflict.finishTimerOnResolve) null else _uiState.value.activeTimer
                val newConflicts = ActivityBreakEngine.findAllOverlaps(
                    startMs = range.first,
                    endMs = range.second,
                    existingRecords = currentRecords,
                    activeTimer = activeTimerForCheck,
                    nowEpochMs = nowMs,
                    excludeRecordIds = setOf(conflict.incoming.id),
                    locale = loc
                )
                val hadPlan = conflict.incoming.plannedDurationSeconds != null ||
                    conflict.incoming.plannedStartedAt != null ||
                    conflict.incoming.layer == TimeLayer.PLANNED ||
                    conflict.incoming.layer == TimeLayer.ACTIVE
                val built = LedgerValidator.validateAndBuildRecord(
                    id = conflict.incoming.id,
                    source = conflict.incoming.source,
                    rawTitle = conflict.incoming.title,
                    rawCategory = conflict.incoming.category.key,
                    dateLocal = conflict.incoming.date,
                    inputDurationMinutes = null,
                    startedAt = range.first,
                    endedAt = range.second,
                    existingRecords = currentRecords.filterNot { c -> newConflicts.any { it.id == c.id } },
                    activeTimer = null,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    idempotencyKey = conflict.incoming.idempotencyKey,
                    excludeRecordId = conflict.incoming.id,
                    convertFutureToPlanned = false,
                    tagId = conflict.incoming.tagId,
                    confirmationStateOverride = if (alreadyExists && hadPlan && range.second <= nowMs) {
                        ConfirmationState.ADJUSTED.name
                    } else null,
                    plannedStartedAt = if (hadPlan) (conflict.incoming.plannedStartedAt ?: conflict.incoming.startedAt) else null,
                    plannedEndedAt = if (hadPlan) (conflict.incoming.plannedEndedAt ?: conflict.incoming.endedAt) else null,
                    plannedDurationSeconds = if (hadPlan) (conflict.incoming.plannedDurationSeconds ?: conflict.incoming.durationSeconds) else null,
                    locale = loc
                )
                when (built) {
                    is ValidationResult.Invalid -> showToast(built.message)
                    is ValidationResult.Valid -> {
                        val candidate = built.record.copy(createdAt = conflict.incoming.createdAt)
                        if (newConflicts.isNotEmpty()) {
                            _uiState.update {
                                it.copy(
                                    pendingOverlapConflict = conflict.copy(
                                        incoming = candidate,
                                        conflicts = newConflicts
                                    )
                                )
                            }
                            showToast(loc.tr("Khoảng giờ vừa chỉnh vẫn trùng với hoạt động khác.", "Adjusted time still overlaps another entry."))
                        } else {
                            when (val commit = ledgerDao.applyOverlapResolutionTransactionally(
                                updatedEntities = listOf(LedgerRecordEntity.fromDomain(candidate))
                            )) {
                                is DbCommitOutcome.OverlapRejected -> showToast(loc.tr("Vẫn trùng mốc giờ với \"${commit.conflictingTitle}\".", "Still overlaps \"${commit.conflictingTitle}\"."))
                                is DbCommitOutcome.InvalidEntityRejected -> showToast(commit.reason)
                                DbCommitOutcome.Saved, DbCommitOutcome.DuplicateIgnored -> {
                                    finalizeOverlapResolved(conflict, listOf(candidate), loc.tr("Đã điều chỉnh giờ cho \"${candidate.title}\".", "Adjusted time for \"${candidate.title}\"."))
                                }
                            }
                        }
                    }
                }
                return@launch
            }

            val loc = _uiState.value.resolvedLocale
            val plan = ActivityBreakEngine.resolveBreak(
                incoming = conflict.incoming,
                conflicts = conflict.conflicts,
                decision = decision,
                nowEpochMs = nowMs,
                zoneId = zone,
                locale = loc
            ).getOrElse { err ->
                showToast(err.message ?: loc.tr("Không thể xử lý chồng lấn thời gian.", "Unable to resolve time overlap."))
                return@launch
            }

            val commit = ledgerDao.applyOverlapResolutionTransactionally(
                updatedEntities = plan.updatedRecords.map { LedgerRecordEntity.fromDomain(it) },
                deletedIds = plan.deletedIds
            )
            when (commit) {
                is DbCommitOutcome.OverlapRejected ->
                    showToast(loc.tr("Bị trùng mốc giờ thực tế với \"${commit.conflictingTitle}\".", "Overlaps timed entry \"${commit.conflictingTitle}\"."))
                is DbCommitOutcome.InvalidEntityRejected ->
                    showToast(commit.reason)
                DbCommitOutcome.Saved, DbCommitOutcome.DuplicateIgnored -> {
                    finalizeOverlapResolved(conflict, plan.updatedRecords, plan.summaryVi)
                }
            }
        }
    }

    private fun finalizeOverlapResolved(
        conflict: PendingOverlapConflict,
        savedRecords: List<LedgerRecord>,
        messageVi: String
    ) {
        if (conflict.finishTimerOnResolve) {
            finishTimerAfterCommit()
        }
        if (conflict.closeManualOnResolve) {
            ManualEntryDraftCoordinator.clearOnCommitSuccess(settingsStore)
        }
        val cleared = conflict.clearedDraftIds.toSet()
        val needsReminder = savedRecords.any { it.layer == TimeLayer.PLANNED || it.layer == TimeLayer.ACTIVE }
        val nextQueuedDrafts = if (conflict.remainingChatDraftIds.isEmpty()) {
            emptyList()
        } else {
            val byId = _uiState.value.proposals.filterNot { it.id in cleared }.associateBy { it.id }
            conflict.remainingChatDraftIds.mapNotNull { byId[it] }
        }
        _uiState.update { state ->
            val remainingProposals = if (cleared.isEmpty()) state.proposals else state.proposals.filterNot { it.id in cleared }
            state.copy(
                pendingOverlapConflict = null,
                manualEntry = if (conflict.closeManualOnResolve) null else state.manualEntry,
                pendingManualDraft = if (conflict.closeManualOnResolve) null else state.pendingManualDraft,
                editingRecord = if (conflict.closeEditOnResolve) null else state.editingRecord,
                proposals = remainingProposals,
                expandedProposalId = state.expandedProposalId?.takeIf { id -> remainingProposals.any { it.id == id } },
                chatAnswer = if (cleared.isNotEmpty() && nextQueuedDrafts.isEmpty()) state.chatAnswer?.takeUnless { it.isTransactionStatus } else state.chatAnswer,
                requestNotificationPermissionNonce = if (needsReminder) {
                    state.requestNotificationPermissionNonce + 1
                } else {
                    state.requestNotificationPermissionNonce
                }
            )
        }
        showToast(messageVi)
        if (nextQueuedDrafts.isNotEmpty()) {
            confirmProposalsList(
                drafts = nextQueuedDrafts,
                priorSavedCount = conflict.priorSavedCount + 1,
                priorSkippedDuplicates = conflict.priorSkippedDuplicates
            )
        }
    }

    fun saveEditedRecord(
        existing: LedgerRecord,
        newTitle: String,
        newCategoryKey: String,
        newDateLocal: String,
        newDurationMinutesText: String,
        newStartHm: String,
        newEndHm: String,
        allowFutureAsPlanned: Boolean,
        newMarkedWaste: Boolean = existing.isMarkedWaste,
        newTagId: String? = existing.tagId,
        tagOverrideSet: Boolean = false
    ) {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val hasRange = newStartHm.trim().isNotEmpty() || newEndHm.trim().isNotEmpty()
        val mins = if (hasRange) null else newDurationMinutesText.trim().toIntOrNull()
        val effectiveTagId = if (tagOverrideSet) newTagId else existing.tagId
        val activeTag = effectiveTagId?.let { id -> _uiState.value.tags.firstOrNull { !it.isArchived && it.id == id } }
        val effectiveCategoryKey = activeTag?.category?.key ?: newCategoryKey

        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val result = ConfirmationEngine.adjustRecord(
                existing = existing,
                newTitle = newTitle,
                newCategoryKey = effectiveCategoryKey,
                newDateLocal = newDateLocal,
                newDurationMinutes = mins,
                newStartHm = newStartHm,
                newEndHm = newEndHm,
                allowFutureAsPlanned = allowFutureAsPlanned,
                existingRecords = currentRecords,
                activeTimer = _uiState.value.activeTimer,
                nowEpochMs = nowMs,
                zoneId = zone,
                newMarkedWaste = newMarkedWaste,
                newTagId = effectiveTagId,
                locale = _uiState.value.resolvedLocale
            )
            applyConfirmationAction(result = result, closeEditOnSuccess = true)
        }
    }

    fun deleteRecord(recordId: String) {
        viewModelScope.launch(safeHandler) {
            val zone = ZoneId.systemDefault()
            val nowMs = System.currentTimeMillis()
            val todayStr = LocalDate.now(zone).toString()
            val existing = ledgerDao.getAllRecordsSnapshot()
                .firstOrNull { it.id == recordId }
                ?.toDomain()
            val isPlanOrCancelled = existing != null &&
                (existing.isCancelled || existing.resolveLayerAt(nowMs, todayStr) == TimeLayer.PLANNED)
            reminderScheduler.cancelReminder(recordId)
            // WALLY: bản ghi và ghi chú liên quan cùng bị xóa hoặc cùng hoàn tác (một giao dịch Room).
            database.withTransaction {
                ledgerDao.deleteById(recordId)
                dailyReviewDao.deleteActivityNoteByRecordId(recordId)
            }
            val loc = _uiState.value.resolvedLocale
            showToast(
                if (isPlanOrCancelled) loc.tr("Đã xóa lịch dự kiến.", "Deleted planned block.")
                else loc.tr("Đã xóa bản ghi thực tế.", "Deleted recorded entry.")
            )
        }
    }

    fun resizePlannedRecord(recordId: String, deltaMinutes: Int) {
        if (deltaMinutes == 0) return
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val existing = ledgerDao.getAllRecordsSnapshot()
                .firstOrNull { it.id == recordId }
                ?.toDomain()
                ?: return@launch
            val result = ConfirmationEngine.resizePlannedRecord(
                existing = existing,
                deltaMinutes = deltaMinutes,
                nowEpochMs = nowMs,
                zoneId = zone,
                locale = _uiState.value.resolvedLocale
            )
            applyConfirmationAction(result = result, closeEditOnSuccess = false)
        }
    }

    fun shiftPlannedRecord(recordId: String, deltaMinutes: Int) {
        if (deltaMinutes == 0) return
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val existing = ledgerDao.getAllRecordsSnapshot()
                .firstOrNull { it.id == recordId }
                ?.toDomain()
                ?: return@launch
            val result = ConfirmationEngine.shiftPlannedRecord(
                existing = existing,
                deltaMinutes = deltaMinutes,
                nowEpochMs = nowMs,
                zoneId = zone,
                locale = _uiState.value.resolvedLocale
            )
            applyConfirmationAction(result = result, closeEditOnSuccess = false)
        }
    }

    fun clearAllData() {
        val loc = _uiState.value.resolvedLocale
        if (_uiState.value.activeTimer != null) {
            showToast(loc.tr("Hãy kết thúc đồng hồ đang chạy trước khi xóa toàn bộ dữ liệu.", "Stop the running timer before clearing all data."))
            return
        }
        viewModelScope.launch(safeHandler) {
            _uiState.value.records.forEach { reminderScheduler.cancelReminder(it.id) }
            database.withTransaction {
                ledgerDao.deleteAll()
                dailyReviewDao.deleteAllDailyReviews()
                dailyReviewDao.deleteAllActivityNotes()
            }
            showToast(loc.tr("Đã xóa toàn bộ bản ghi trong ví thời gian.", "Cleared all ledger entries."))
        }
    }

    fun loadSampleData() {
        viewModelScope.launch(safeHandler) {
            val zone = ZoneId.systemDefault()
            val nowMs = System.currentTimeMillis()
            val today = LocalDate.now(zone)
            val todayStartMs = today.atStartOfDay(zone).toInstant().toEpochMilli()

            val targetDate = if (nowMs - todayStartMs < 4 * 3_600_000L) {
                today.minusDays(1)
            } else {
                today
            }
            val baseDayStartMs = targetDate.atStartOfDay(zone).toInstant().toEpochMilli()

            data class DemoSpec(val hourOffset: Int, val durationMins: Int, val title: String, val cat: String)

            val loc = _uiState.value.resolvedLocale
            val workSample = loc.tr("Làm việc dự án", "Project deep work")
            val learnSample = loc.tr("Học kỹ thuật Feynman", "Feynman study session")
            val healthSample = loc.tr("Đi bộ thư giãn", "Relaxing walk")
            val specs = if (targetDate == today && nowMs - baseDayStartMs < 13 * 3_600_000L) {
                val startHour = (((nowMs - baseDayStartMs) / 3_600_000L).toInt() - 3).coerceAtLeast(0)
                listOf(
                    DemoSpec(startHour, 60, workSample, "work"),
                    DemoSpec(startHour + 1, 45, learnSample, "learn"),
                    DemoSpec(startHour + 2, 30, healthSample, "health")
                )
            } else {
                listOf(
                    DemoSpec(8, 60, workSample, "work"),
                    DemoSpec(10, 45, learnSample, "learn"),
                    DemoSpec(12, 30, healthSample, "health")
                )
            }

            val existing = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }.toMutableList()
            var addedCount = 0

            for ((idx, spec) in specs.withIndex()) {
                val startMs = baseDayStartMs + spec.hourOffset * 3_600_000L
                val endMs = startMs + spec.durationMins * 60_000L
                if (endMs > nowMs) continue

                val validation = LedgerValidator.validateAndBuildRecord(
                    id = "demo_${nowMs}_$idx",
                    source = "demo",
                    rawTitle = spec.title,
                    rawCategory = spec.cat,
                    dateLocal = targetDate.toString(),
                    inputDurationMinutes = spec.durationMins,
                    startedAt = startMs,
                    endedAt = endMs,
                    existingRecords = existing,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zoneId = zone,
                    idempotencyKey = "demo_${targetDate}_${spec.title}",
                    locale = loc
                )
                if (validation is ValidationResult.Valid) {
                    val outcome = ledgerDao.commitRecordTransactionally(
                        LedgerRecordEntity.fromDomain(validation.record)
                    )
                    if (outcome is DbCommitOutcome.Saved) {
                        existing.add(validation.record)
                        addedCount++
                    }
                }
            }

            showToast(loc.tr("Đã thêm $addedCount hoạt động mẫu vào sổ cái.", "Added $addedCount sample activities to ledger."))
        }
    }

    // ------------------- LUỒNG D: QUẢN LÝ NGÂN SÁCH THỜI GIAN (TIME BUDGET) -------------------

    fun openBudgetEditor(initialCategory: TimeCategory? = null) {
        _uiState.update {
            it.copy(
                showBudgetDialog = true,
                editingBudgetCategory = initialCategory
            )
        }
    }

    fun closeBudgetEditor() {
        _uiState.update {
            it.copy(
                showBudgetDialog = false,
                editingBudgetCategory = null
            )
        }
    }

    fun saveCategoryBudget(
        categoryKey: String,
        period: BudgetPeriod,
        targetHoursText: String,
        targetMinutesText: String,
        isPriority: Boolean
    ) {
        val loc = _uiState.value.resolvedLocale
        val category = TimeCategory.fromKeyOrNull(categoryKey)
        if (category == null) {
            showToast(loc.tr("Danh mục ngân sách không hợp lệ.", "Invalid budget category."))
            return
        }

        val hours = targetHoursText.trim().ifEmpty { "0" }.toIntOrNull()
        val mins = targetMinutesText.trim().ifEmpty { "0" }.toIntOrNull()
        if (hours == null || mins == null || hours < 0 || mins < 0 || mins >= 60) {
            showToast(loc.tr("Hãy nhập số giờ (>= 0) và số phút (0..59) hợp lệ.", "Enter valid hours (>= 0) and minutes (0..59)."))
            return
        }

        val totalMinutes = hours * 60 + mins
        if (totalMinutes < 1 || totalMinutes > period.maxTargetMinutes) {
            val maxHours = period.maxTargetMinutes / 60
            showToast(
                loc.tr(
                    "Mục tiêu ${period.labelVi.lowercase()} phải từ 1 phút đến $maxHours giờ.",
                    "${period.localizedLabel(loc)} target must be between 1 minute and $maxHours hours."
                )
            )
            return
        }

        val nowMs = System.currentTimeMillis()
        val existingBudgets = _uiState.value.budgets
        BudgetPolicy.priorityViolation(existingBudgets, category, isPriority, loc)?.let {
            showToast(it)
            return
        }
        val existingOrder = existingBudgets.firstOrNull { it.category == category }?.priorityOrder
            ?: existingBudgets.size

        val budget = CategoryTimeBudget(
            category = category,
            period = period,
            targetSeconds = totalMinutes * 60L,
            isPriority = isPriority,
            priorityOrder = existingOrder,
            updatedAt = nowMs
        )

        viewModelScope.launch(safeHandler) {
            budgetDao.upsertBudget(CategoryBudgetEntity.fromDomain(budget))
            _uiState.update {
                it.copy(
                    showBudgetDialog = false,
                    editingBudgetCategory = null
                )
            }
            showToast(
                loc.tr(
                    "Đã lưu ngân sách ${category.displayName}: ${
                        LedgerAnalyticsCalculator.formatCompactDurationSeconds(budget.targetSeconds, loc)
                    }${period.localizedShortSuffix(loc)}.",
                    "Saved ${category.localizedName(loc)} budget: ${
                        LedgerAnalyticsCalculator.formatCompactDurationSeconds(budget.targetSeconds, loc)
                    }${period.localizedShortSuffix(loc)}."
                )
            )
        }
    }

    fun deleteCategoryBudget(categoryKey: String) {
        val category = TimeCategory.fromKeyOrDefault(categoryKey)
        viewModelScope.launch(safeHandler) {
            budgetDao.deleteBudgetByCategory(categoryKey)
            _uiState.update {
                it.copy(
                    showBudgetDialog = false,
                    editingBudgetCategory = null
                )
            }
            val loc = _uiState.value.resolvedLocale
            showToast(loc.tr("Đã xóa ngân sách danh mục ${category.displayName}.", "Deleted ${category.localizedName(loc)} budget."))
        }
    }

    fun reorderBudgetPriority(fromCategoryKey: String, toCategoryKey: String) {
        val updated = BudgetPolicy.reorderBudgetsPreservingGroup(
            existing = _uiState.value.budgets,
            fromCategoryKey = fromCategoryKey,
            toCategoryKey = toCategoryKey,
            nowMs = System.currentTimeMillis()
        )
        if (updated.isEmpty()) return
        viewModelScope.launch(safeHandler) {
            budgetDao.upsertBudgetsTransactionally(updated.map { CategoryBudgetEntity.fromDomain(it) })
        }
    }

    // ------------------- LUỒNG E: DAILY REVIEW & PHẢN TƯ FEYNMAN -------------------

    fun openDailyReview(dateLocal: String? = null) {
        val targetDate = dateLocal ?: _uiState.value.todayDateLocal
        _uiState.update {
            it.copy(
                currentTab = AppTab.SCHEDULE,
                isShowingDailyReview = true,
                selectedReviewDateLocal = targetDate
            )
        }
        recomputeStats(
            records = _uiState.value.records,
            reviewDateOverride = targetDate
        )
    }

    fun closeDailyReview() {
        _uiState.update { it.copy(isShowingDailyReview = false) }
    }

    fun selectPreviousReviewDay() {
        val currentStr = _uiState.value.selectedReviewDateLocal.ifBlank { _uiState.value.todayDateLocal }
        val prevStr = try {
            LocalDate.parse(currentStr).minusDays(1).toString()
        } catch (_: Exception) {
            _uiState.value.todayDateLocal
        }
        _uiState.update { it.copy(selectedReviewDateLocal = prevStr) }
        recomputeStats(
            records = _uiState.value.records,
            reviewDateOverride = prevStr
        )
    }

    fun selectNextReviewDay() {
        val currentStr = _uiState.value.selectedReviewDateLocal.ifBlank { _uiState.value.todayDateLocal }
        val nextStr = try {
            LocalDate.parse(currentStr).plusDays(1).toString()
        } catch (_: Exception) {
            _uiState.value.todayDateLocal
        }
        _uiState.update { it.copy(selectedReviewDateLocal = nextStr) }
        recomputeStats(
            records = _uiState.value.records,
            reviewDateOverride = nextStr
        )
    }

    fun selectTodayReviewDay() {
        val todayStr = _uiState.value.todayDateLocal
        _uiState.update { it.copy(selectedReviewDateLocal = todayStr) }
        recomputeStats(
            records = _uiState.value.records,
            reviewDateOverride = todayStr
        )
    }

    fun saveActivityReviewNote(
        recordId: String,
        dateLocal: String,
        outcomeNote: String,
        feynmanExplanation: String
    ) {
        val note = ActivityReviewNote(
            recordId = recordId,
            dateLocal = dateLocal,
            outcomeNote = outcomeNote.trim(),
            feynmanExplanation = feynmanExplanation.trim(),
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(safeHandler) {
            dailyReviewDao.upsertActivityNote(ActivityReviewNoteEntity.fromDomain(note))
            showToast(_uiState.value.resolvedLocale.tr("Đã lưu ghi chú kết quả hoạt động.", "Saved activity reflection note."))
        }
    }

    fun saveFullDailyReview(
        dateLocal: String,
        summaryText: String,
        question1: String,
        question2: String,
        answer1: String,
        answer2: String,
        generalNote: String,
        pendingActivityNotes: List<ActivityReviewNote>
    ) {
        val nowMs = System.currentTimeMillis()
        val review = DailyReviewRecord(
            dateLocal = dateLocal,
            summaryText = summaryText.trim(),
            question1 = question1.trim(),
            question2 = question2.trim(),
            answer1 = answer1.trim(),
            answer2 = answer2.trim(),
            generalNote = generalNote.trim(),
            updatedAt = nowMs
        )
        viewModelScope.launch(safeHandler) {
            if (pendingActivityNotes.isNotEmpty()) {
                dailyReviewDao.upsertActivityNotes(
                    pendingActivityNotes.map { ActivityReviewNoteEntity.fromDomain(it.copy(updatedAt = nowMs)) }
                )
            }
            dailyReviewDao.upsertDailyReview(DailyReviewEntity.fromDomain(review))
            showToast(_uiState.value.resolvedLocale.tr("Đã lưu bản phản tư Daily Review ($dateLocal) vào bộ nhớ cục bộ.", "Saved Daily Review ($dateLocal) locally."))
        }
    }

    fun prepareExportJson() {
        val state = _uiState.value
        val json = LedgerJsonExporter.exportToJsonString(
            records = state.records,
            activeTimer = state.activeTimer,
            budgets = state.budgets,
            dailyReviews = state.dailyReviews,
            activityNotes = state.activityNotes,
            tags = state.tags,
            goals = state.goals,
            projects = state.projects,
            tasks = state.tasks,
            habits = state.habits,
            habitLogs = state.habitLogs
        )
        _uiState.update { it.copy(exportedJsonContent = json) }
    }

    fun closeExportJsonDialog() {
        _uiState.update { it.copy(exportedJsonContent = null) }
    }

    fun openImportJsonDialog() {
        _uiState.update { it.copy(importBackup = ImportBackupUiState()) }
    }

    fun updateImportJsonText(rawJson: String) {
        if (rawJson.isBlank()) {
            _uiState.update {
                it.copy(
                    importBackup = (it.importBackup ?: ImportBackupUiState()).copy(
                        rawJson = rawJson,
                        parsedPayload = null,
                        errorMessage = null
                    )
                )
            }
            return
        }
        when (val result = LedgerJsonBackupParser.parse(rawJson)) {
            is BackupParseResult.Valid -> {
                _uiState.update {
                    it.copy(
                        importBackup = (it.importBackup ?: ImportBackupUiState()).copy(
                            rawJson = rawJson,
                            parsedPayload = result.payload,
                            errorMessage = null
                        )
                    )
                }
            }
            is BackupParseResult.Invalid -> {
                _uiState.update {
                    it.copy(
                        importBackup = (it.importBackup ?: ImportBackupUiState()).copy(
                            rawJson = rawJson,
                            parsedPayload = null,
                            errorMessage = result.reasonVi
                        )
                    )
                }
            }
        }
    }

    fun closeImportJsonDialog() {
        _uiState.update { it.copy(importBackup = null) }
    }

    fun confirmImportJson(mode: BackupRestoreMode) {
        val currentImport = _uiState.value.importBackup ?: return
        if (currentImport.isRestoring) return
        val parseResult = LedgerJsonBackupParser.parse(currentImport.rawJson)
        if (parseResult is BackupParseResult.Invalid) {
            _uiState.update {
                it.copy(
                    importBackup = currentImport.copy(
                        parsedPayload = null,
                        errorMessage = parseResult.reasonVi
                    )
                )
            }
            return
        }
        val payload = (parseResult as BackupParseResult.Valid).payload
        val previousRecordIds = _uiState.value.records.map { it.id }
        _uiState.update {
            it.copy(importBackup = currentImport.copy(parsedPayload = payload, errorMessage = null, isRestoring = true))
        }
        viewModelScope.launch(safeHandler) {
            val outcome = runCatching {
                LedgerBackupRestorer.restore(
                    database = database,
                    payload = payload,
                    mode = mode
                )
            }
            outcome.onSuccess { summary ->
                val nowMs = System.currentTimeMillis()
                if (mode == BackupRestoreMode.REPLACE_ALL) {
                    previousRecordIds.forEach { reminderScheduler.cancelReminder(it) }
                }
                val restoredDomain = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
                reminderScheduler.syncReminders(restoredDomain, nowMs)
                _uiState.update { it.copy(importBackup = null) }
                val loc = _uiState.value.resolvedLocale
                showToast(summary.toUserMessage(loc))
            }.onFailure { err ->
                val loc = _uiState.value.resolvedLocale
                _uiState.update { state ->
                    state.copy(
                        importBackup = state.importBackup?.copy(
                            isRestoring = false,
                            errorMessage = err.message ?: loc.tr("Khôi phục thất bại. Dữ liệu hiện tại được giữ nguyên.", "Restore failed. Existing data was preserved.")
                        )
                    )
                }
            }
        }
    }

    // ------------------- WALLY: NHẬP GIỜ THỦ CÔNG -------------------

    private fun syncManualDraftPersistence(form: ManualEntryState, immediate: Boolean = false) {
        if (form.batchSlots.isNotEmpty()) return
        val draft = ManualEntryDraftCoordinator.syncDraft(
            store = settingsStore,
            form = form,
            todayLocal = LocalDate.now().toString(),
            nowEpochMs = System.currentTimeMillis(),
            immediate = immediate
        )
        _uiState.update { it.copy(pendingManualDraft = draft) }
    }

    fun openScheduleWorkspace(initialDateLocal: String? = null) {
        _uiState.update {
            it.copy(
                showScheduleWorkspace = true,
                scheduleFocusDateLocal = initialDateLocal ?: it.scheduleFocusDateLocal ?: it.todayDateLocal
            )
        }
    }

    fun closeScheduleWorkspace() {
        _uiState.update { it.copy(showScheduleWorkspace = false) }
    }

    fun selectScheduleFocusDate(dateLocal: String) {
        _uiState.update { it.copy(scheduleFocusDateLocal = dateLocal) }
    }

    fun selectScheduleViewMode(mode: ScheduleViewMode) {
        _uiState.update { it.copy(scheduleViewMode = mode) }
    }

    fun openManualFormForSlot(
        dateLocal: String,
        startHm: String? = null,
        endHm: String? = null,
        saveAsPlanned: Boolean = false
    ) {
        if (_uiState.value.manualEntry != null) return
        val todayStr = LocalDate.now().toString()
        val hasSlotBounds = !startHm.isNullOrBlank() && !endHm.isNullOrBlank()
        if (!hasSlotBounds) {
            val draft = _uiState.value.pendingManualDraft
                ?: runCatching { settingsStore.loadManualEntryDraft() }.getOrNull()
            val (restored, activeDraft) = ManualEntryDraftCoordinator.openOrRestore(
                storedDraft = draft,
                requestedCategoryKey = null,
                tags = _uiState.value.tags,
                todayLocal = todayStr
            )
            val form = if (activeDraft == null) {
                restored.copy(
                    dateLocal = dateLocal,
                    saveAsPlanned = saveAsPlanned || dateLocal > todayStr
                )
            } else {
                restored
            }
            _uiState.update { it.copy(manualEntry = form, pendingManualDraft = activeDraft) }
            return
        }
        val startDigits = startHm!!.filter(Char::isDigit).take(4).padStart(4, '0')
        val endDigits = endHm!!.filter(Char::isDigit).take(4).padStart(4, '0')
        val form = ManualEntryState(
            categoryKey = null,
            dateLocal = dateLocal,
            mode = ManualMode.RANGE,
            startText = startDigits,
            endText = endDigits,
            saveAsPlanned = saveAsPlanned || dateLocal > todayStr
        )
        _uiState.update { it.copy(manualEntry = form) }
    }

    /**
     * Mở form ghi mới từ danh sách khối giờ trống đã chọn trên Lịch trình:
     * - 1 khoảng liền kề -> mở form Range chuẩn để tạo 1 sự kiện.
     * - >= 2 khoảng rời rạc -> mở form tạo hàng loạt nhiều bản ghi độc lập cùng tên/tag.
     */
    fun openManualFormForSlots(groups: List<SelectedSlotGroup>) {
        if (groups.isEmpty() || _uiState.value.manualEntry != null) return
        val todayStr = LocalDate.now().toString()
        val nowZoned = java.time.ZonedDateTime.now()
        val nowMin = nowZoned.hour * 60 + nowZoned.minute
        if (groups.size == 1) {
            val g = groups.single()
            openManualFormForSlot(
                dateLocal = g.dateLocal,
                startHm = g.startHm,
                endHm = g.endHm,
                saveAsPlanned = ScheduleGridEngine.shouldDefaultEmptySlotAsPlanned(
                    dateLocal = g.dateLocal,
                    startMinute = g.startMinute,
                    todayLocal = todayStr,
                    nowMinute = nowMin
                )
            )
            return
        }
        val form = ManualEntryState(
            categoryKey = null,
            dateLocal = groups.first().dateLocal,
            mode = ManualMode.RANGE,
            saveAsPlanned = groups.all {
                ScheduleGridEngine.shouldDefaultEmptySlotAsPlanned(
                    dateLocal = it.dateLocal,
                    startMinute = it.startMinute,
                    todayLocal = todayStr,
                    nowMinute = nowMin
                )
            },
            batchSlots = groups
        )
        _uiState.update { it.copy(manualEntry = form) }
    }

    fun moveOrResizeScheduleRecord(
        recordId: String,
        newDateLocal: String,
        newStartHm: String,
        newEndHm: String
    ) {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val existing = currentRecords.firstOrNull { it.id == recordId } ?: return@launch
            val result = ConfirmationEngine.moveOrResizeScheduleBlock(
                existing = existing,
                newDateLocal = newDateLocal,
                newStartHm = newStartHm,
                newEndHm = newEndHm,
                existingRecords = currentRecords,
                activeTimer = _uiState.value.activeTimer,
                nowEpochMs = nowMs,
                zoneId = zone,
                locale = _uiState.value.resolvedLocale
            )
            applyConfirmationAction(result = result, closeConfirmOnSuccess = false, closeEditOnSuccess = false)
        }
    }

    /** Đặt một bản ghi chỉ-thời-lượng (`REPORTED_UNTIMED`) vào khoảng giờ xác định trên lịch; kiểm tra trùng giờ trước khi ghi. */
    fun placeUntimedRecordOnSlot(
        recordId: String,
        dateLocal: String,
        startHm: String,
        endHm: String
    ) {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        viewModelScope.launch(safeHandler) {
            val currentRecords = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val existing = currentRecords.firstOrNull { it.id == recordId } ?: return@launch
            val result = ConfirmationEngine.adjustRecord(
                existing = existing,
                newTitle = existing.title,
                newCategoryKey = existing.category.key,
                newDateLocal = dateLocal,
                newDurationMinutes = null,
                newStartHm = startHm,
                newEndHm = endHm,
                allowFutureAsPlanned = false,
                existingRecords = currentRecords,
                activeTimer = _uiState.value.activeTimer,
                nowEpochMs = nowMs,
                zoneId = zone,
                locale = _uiState.value.resolvedLocale
            )
            applyConfirmationAction(result = result, closeConfirmOnSuccess = false, closeEditOnSuccess = false)
        }
    }

    fun openManualEntry(categoryKey: String? = null) {
        if (_uiState.value.manualEntry != null) return
        val todayLocal = LocalDate.now().toString()
        val draft = _uiState.value.pendingManualDraft
            ?: runCatching { settingsStore.loadManualEntryDraft() }.getOrNull()
        val hasActiveDraft = draft != null && draft.isPersistable(todayLocal)
        if (categoryKey == null && !hasActiveDraft) {
            openScheduleWorkspace(initialDateLocal = _uiState.value.todayDateLocal)
            return
        }
        val (restored, activeDraft) = ManualEntryDraftCoordinator.openOrRestore(
            storedDraft = draft,
            requestedCategoryKey = categoryKey,
            tags = _uiState.value.tags,
            todayLocal = todayLocal
        )
        _uiState.update {
            it.copy(
                manualEntry = restored,
                pendingManualDraft = activeDraft
            )
        }
    }

    /** v1.1.0: chọn Tag trong form — Category đi theo Tag (người dùng vẫn đổi được), tên Tag là tiêu đề mặc định. Chọn lại Tag đang chọn = bỏ chọn. */
    fun selectManualTag(tagId: String?) {
        updateManualEntry { f ->
            if (tagId == null || f.tagId == tagId) f.copy(tagId = null)
            else {
                val tag = _uiState.value.tags.firstOrNull { it.id == tagId && !it.isArchived } ?: return@updateManualEntry f
                f.copy(tagId = tag.id, categoryKey = tag.category.key)
            }
        }
    }

    /** Tạo Tag ngay trong form ghi nhận (Category = nhóm đang chọn) rồi chọn luôn Tag đó. */
    fun createTagFromManualEntry() {
        val form = _uiState.value.manualEntry ?: return
        val category = TimeCategory.fromKeyOrNull(form.categoryKey)
        if (category == null) {
            _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(error = it.resolvedLocale.tr("Hãy chọn nhóm cho Tag mới trước.", "Select a category for the new Tag first."))) }
            return
        }
        viewModelScope.launch(safeHandler) {
            when (val r = createTagInternal(form.newTagName, category)) {
                is TagActionResult.Created -> {
                    var updatedForm: ManualEntryState? = null
                    _uiState.update {
                        val next = it.manualEntry?.copy(
                            tagId = r.tag.id,
                            categoryKey = r.tag.category.key,
                            creatingTag = false,
                            newTagName = "",
                            error = null
                        )
                        updatedForm = next
                        it.copy(manualEntry = next)
                    }
                    updatedForm?.let { syncManualDraftPersistence(it) }
                }
                is TagActionResult.Failed -> _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(error = r.message)) }
            }
        }
    }

    fun updateManualEntry(transform: (ManualEntryState) -> ManualEntryState) {
        var nextSnapshot: ManualEntryState? = null
        _uiState.update { state ->
            val current = state.manualEntry ?: return@update state
            if (current.saving) return@update state
            val next = transform(current).copy(error = null)
            nextSnapshot = next
            state.copy(manualEntry = next)
        }
        nextSnapshot?.let { syncManualDraftPersistence(it) }
    }

    /** Thoát khỏi form KHÔNG xóa bản nháp; giữ nguyên để khôi phục khi quay lại hoặc mở lại ứng dụng. */
    fun closeManualEntry() {
        _uiState.value.manualEntry?.let { syncManualDraftPersistence(it, immediate = true) }
        _uiState.update { it.copy(manualEntry = null) }
    }

    /** Chủ động làm sạch biểu mẫu đang mở (nút Clean) và cấp sessionId mới cho lần nhập sạch. */
    fun cleanManualEntry() {
        _uiState.update { state ->
            val resetForm = ManualEntryDraftCoordinator.cleanAndReset(
                store = settingsStore,
                keepSheetOpen = state.manualEntry != null,
                todayLocal = LocalDate.now().toString()
            )
            state.copy(
                manualEntry = resetForm,
                pendingManualDraft = null
            )
        }
    }

    fun discardPendingManualDraft() {
        ManualEntryDraftCoordinator.clearOnCommitSuccess(settingsStore)
        _uiState.update { it.copy(pendingManualDraft = null) }
    }

    fun saveManualEntry() {
        val form = _uiState.value.manualEntry ?: return
        if (form.saving) return
        val zone = ZoneId.systemDefault()
        val loc = _uiState.value.resolvedLocale
        val tagName = form.tagId?.let { id -> _uiState.value.tags.firstOrNull { it.id == id }?.name }

        if (form.batchSlots.isNotEmpty()) {
            val today = LocalDate.now(zone)
            val batchVal = ManualEntry.validateMultiSlot(
                slots = form.batchSlots,
                categoryKey = form.categoryKey,
                tagId = form.tagId,
                tagName = tagName,
                note = form.note,
                today = today,
                saveAsPlanned = form.saveAsPlanned,
                isMarkedWaste = form.isMarkedWaste,
                locale = loc
            ).getOrElse { err ->
                _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(error = err.message ?: it.resolvedLocale.tr("Khung giờ không hợp lệ.", "Invalid time slot."))) }
                return
            }
            if (!manualSaveGuard.tryAcquire()) return
            _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = true, error = null)) }
            val job = viewModelScope.launch(safeHandler) {
                val nowMs = System.currentTimeMillis()
                val batchInputs = ManualEntry.toMultiSlotBatchInputs(batchVal, form.sessionId)
                val existing = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
                when (val plan = BatchProposalPlanner.plan(
                    inputs = batchInputs,
                    existingRecords = existing,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    zone = zone,
                    locale = loc
                )) {
                    is BatchOverlapStep.Invalid -> {
                        _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = false, error = plan.message)) }
                        return@launch
                    }
                    is BatchOverlapStep.ConflictAt -> {
                        _uiState.update {
                            it.copy(
                                manualEntry = it.manualEntry?.copy(
                                    saving = false,
                                    error = loc.tr(
                                        "Khung giờ của \"${plan.conflictCandidate.title}\" bị trùng với hoạt động đã có. Hãy bỏ chọn khung bị trùng.",
                                        "Time slot for \"${plan.conflictCandidate.title}\" overlaps an existing entry. Uncheck the conflicting slot."
                                    )
                                )
                            )
                        }
                        return@launch
                    }
                    is BatchOverlapStep.ReadyAll -> {
                        when (val result = BatchConfirm.run(
                            dao = ledgerDao,
                            inputs = plan.inputs,
                            activeTimer = _uiState.value.activeTimer,
                            readActiveTimer = { settingsStore.loadActiveTimer() },
                            nowEpochMs = nowMs,
                            zone = zone,
                            locale = loc
                        )) {
                            is ConfirmResult.Invalid ->
                                _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = false, error = result.message)) }
                            is ConfirmResult.Aborted ->
                                _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = false, error = result.message)) }
                            is ConfirmResult.Committed -> {
                                val needsReminder = batchVal.any { v ->
                                    val r = v.startHm?.let { s ->
                                        v.endHm?.let { e -> LedgerValidator.parseTimeRangeToEpochMillis(v.dateLocal, s, e, zone) }
                                    }
                                    v.saveAsPlanned || (r != null && r.second > nowMs)
                                }
                                _uiState.update {
                                    it.copy(
                                        manualEntry = null,
                                        requestNotificationPermissionNonce = if (needsReminder && result.savedCount > 0) {
                                            it.requestNotificationPermissionNonce + 1
                                        } else {
                                            it.requestNotificationPermissionNonce
                                        }
                                    )
                                }
                                val locNow = _uiState.value.resolvedLocale
                                val totalMin = batchVal.sumOf { it.durationMinutes }
                                showToast(
                                    if (result.savedCount > 0) {
                                        val durTxt = LedgerAnalyticsCalculator.formatCompactDurationSeconds(totalMin * 60L, locNow)
                                        locNow.tr(
                                            "Đã ghi ${result.savedCount} khoảng giờ ($durTxt).",
                                            "Saved ${result.savedCount} time blocks ($durTxt)."
                                        )
                                    } else {
                                        ConfirmFeedback.message(0, result.skippedDuplicates, locNow)
                                    }
                                )
                            }
                        }
                    }
                }
            }
            job.invokeOnCompletion {
                manualSaveGuard.release()
                if (it != null) _uiState.update { s -> s.copy(manualEntry = s.manualEntry?.copy(saving = false)) }
            }
            return
        }

        val validation = if (form.mode == ManualMode.RANGE) {
            ManualEntry.validateRange(
                categoryKey = form.categoryKey,
                tagId = form.tagId,
                tagName = tagName,
                startText = form.startText,
                endText = form.endText,
                endIsNow = form.endIsNow,
                dateLocal = form.dateLocal,
                note = form.note,
                today = LocalDate.now(zone),
                nowHm = TimeRange.formatHm(LocalTime.now(zone).hour * 60 + LocalTime.now(zone).minute),
                saveAsPlanned = form.saveAsPlanned,
                isMarkedWaste = form.isMarkedWaste,
                locale = loc
            )
        } else {
            ManualEntry.validate(
                categoryKey = form.categoryKey,
                hoursText = form.hoursText,
                minutesText = form.minutesText,
                dateLocal = form.dateLocal,
                note = form.note,
                today = LocalDate.now(zone),
                tagId = form.tagId,
                tagName = tagName,
                saveAsPlanned = form.saveAsPlanned,
                isMarkedWaste = form.isMarkedWaste,
                locale = loc
            )
        }
        if (validation is ManualEntryValidation.Invalid) {
            _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(error = validation.message)) }
            return
        }
        validation as ManualEntryValidation.Valid
        if (!manualSaveGuard.tryAcquire()) return
        _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = true, error = null)) }

        val job = viewModelScope.launch(safeHandler) {
            val nowMs = System.currentTimeMillis()
            val batchInput = ManualEntry.toBatchInput(validation, form.sessionId).copy(taskId = form.taskId)
            val range = if (!batchInput.startHm.isNullOrBlank() && !batchInput.endHm.isNullOrBlank()) {
                LedgerValidator.parseTimeRangeToEpochMillis(batchInput.dateLocal, batchInput.startHm, batchInput.endHm, zone)
            } else null

            if (range != null) {
                val existing = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
                if (form.fromWallySuggestion && validation.saveAsPlanned) {
                    val targetDay = runCatching { LocalDate.parse(batchInput.dateLocal) }.getOrNull()
                    if (targetDay != null) {
                        val sMin = ((range.first - targetDay.atStartOfDay(zone).toInstant().toEpochMilli()) / 60_000L).toInt()
                        val eMin = ((range.second - targetDay.atStartOfDay(zone).toInstant().toEpochMilli()) / 60_000L).toInt()
                        val dayModel = ScheduleGridEngine.buildDayScheduleModel(
                            date = targetDay,
                            records = existing,
                            activeTimer = _uiState.value.activeTimer,
                            nowEpochMs = nowMs,
                            zone = zone
                        )
                        val gridConflict = ScheduleGridEngine.findConflictingBlocks(
                            candidateStartMin = sMin,
                            candidateEndMin = eMin,
                            excludeRecordId = null,
                            isPlannedCandidate = true,
                            dayBlocks = dayModel.timedBlocks
                        )
                        val hit = gridConflict.planConflicts.firstOrNull() ?: gridConflict.actualOverlapNotes.firstOrNull()
                        if (hit != null) {
                            _uiState.update {
                                it.copy(
                                    manualEntry = it.manualEntry?.copy(
                                        saving = false,
                                        error = loc.tr(
                                            "Khung ${batchInput.startHm}–${batchInput.endHm} vừa phát sinh xung đột với \"${hit.title}\" (${TimeRange.formatHm(hit.startMinute)}–${ScheduleGridEngine.formatHmEnd(hit.endMinute)}). Hãy đổi khung giờ khác trước khi lưu.",
                                            "Slot ${batchInput.startHm}–${batchInput.endHm} conflicts with \"${hit.title}\" (${TimeRange.formatHm(hit.startMinute)}–${ScheduleGridEngine.formatHmEnd(hit.endMinute)}). Choose another time before saving."
                                        )
                                    )
                                )
                            }
                            return@launch
                        }
                    }
                }
                val conflicts = ActivityBreakEngine.findAllOverlaps(
                    startMs = range.first,
                    endMs = range.second,
                    existingRecords = existing,
                    activeTimer = _uiState.value.activeTimer,
                    nowEpochMs = nowMs,
                    locale = loc
                )
                if (conflicts.isNotEmpty()) {
                    val built = LedgerValidator.validateAndBuildRecord(
                        id = batchInput.id!!,
                        source = batchInput.source,
                        rawTitle = batchInput.rawTitle,
                        rawCategory = batchInput.rawCategory,
                        dateLocal = batchInput.dateLocal,
                        inputDurationMinutes = batchInput.durationMinutes,
                        startedAt = range.first,
                        endedAt = range.second,
                        existingRecords = existing.filterNot { c -> conflicts.any { it.id == c.id } },
                        activeTimer = null,
                        nowEpochMs = nowMs,
                        zoneId = zone,
                        idempotencyKey = batchInput.idempotencyKey!!,
                        convertFutureToPlanned = batchInput.convertFutureToPlanned,
                        tagId = batchInput.tagId,
                        isMarkedWaste = batchInput.isMarkedWaste,
                        taskId = batchInput.taskId,
                        locale = loc
                    )
                    if (built is ValidationResult.Valid) {
                        _uiState.update {
                            it.copy(
                                manualEntry = it.manualEntry?.copy(saving = false),
                                pendingOverlapConflict = PendingOverlapConflict(
                                    incoming = built.record,
                                    conflicts = conflicts,
                                    closeManualOnResolve = true
                                )
                            )
                        }
                        return@launch
                    }
                }
            }

            val result = BatchConfirm.run(
                dao = ledgerDao,
                inputs = listOf(batchInput),
                activeTimer = _uiState.value.activeTimer,
                readActiveTimer = { settingsStore.loadActiveTimer() },
                nowEpochMs = nowMs,
                zone = zone,
                locale = loc
            )
            when (result) {
                is ConfirmResult.Invalid ->
                    _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = false, error = result.message)) }
                is ConfirmResult.Aborted ->
                    _uiState.update { it.copy(manualEntry = it.manualEntry?.copy(saving = false, error = result.message)) }
                is ConfirmResult.Committed -> {
                    ManualEntryDraftCoordinator.clearOnCommitSuccess(settingsStore)
                    val needsReminderPermission = validation.saveAsPlanned || (range != null && range.second > nowMs)
                    _uiState.update {
                        it.copy(
                            manualEntry = null,
                            pendingManualDraft = null,
                            requestNotificationPermissionNonce = if (needsReminderPermission && result.savedCount > 0) {
                                it.requestNotificationPermissionNonce + 1
                            } else {
                                it.requestNotificationPermissionNonce
                            }
                        )
                    }
                    val locNow = _uiState.value.resolvedLocale
                    showToast(
                        if (result.savedCount > 0) {
                            val label = if (validation.saveAsPlanned) {
                                locNow.tr("Dự kiến", "Planned")
                            } else {
                                validation.category.localizedName(locNow)
                            }
                            val durTxt = LedgerAnalyticsCalculator.formatCompactDurationSeconds(validation.durationMinutes * 60L, locNow)
                            locNow.tr(
                                "Đã ghi $durTxt $label vào ${validation.dateLocal}.",
                                "Logged $durTxt $label on ${validation.dateLocal}."
                            )
                        } else {
                            ConfirmFeedback.message(0, result.skippedDuplicates, locNow)
                        }
                    )
                }
            }
        }
        job.invokeOnCompletion {
            manualSaveGuard.release()
            // Nếu coroutine chết vì lỗi, mở lại form để người dùng thử lại (không mất dữ liệu đã nhập).
            if (it != null) _uiState.update { s -> s.copy(manualEntry = s.manualEntry?.copy(saving = false)) }
        }
    }

    // ------------------- v1.1.0: TAG CÁ NHÂN -------------------

    sealed class TagActionResult {
        data class Created(val tag: Tag) : TagActionResult()
        data class Failed(val message: String) : TagActionResult()
    }

    /** Tạo (hoặc khôi phục nếu đã lưu trữ cùng tên) một Tag. Không bao giờ tạo trùng tên; không đụng bản ghi nào. */
    private suspend fun createTagInternal(rawName: String, category: TimeCategory): TagActionResult {
        val now = System.currentTimeMillis()
        val loc = _uiState.value.resolvedLocale
        val existing = tagDao.getAllSnapshot().map { it.toDomain() }
        return when (val check = TagRules.checkName(rawName, existing, locale = loc)) {
            is TagRules.NameCheck.Invalid -> TagActionResult.Failed(check.message)
            is TagRules.NameCheck.Duplicate -> {
                if (check.existing.isArchived) {
                    val restored = TagRules.restore(check.existing, now)
                    tagDao.update(TagEntity.fromDomain(restored))
                    showToast(loc.tr("Đã khôi phục Tag \"${restored.name}\" (đã có từ trước).", "Restored existing Tag \"${restored.name}\"."))
                    TagActionResult.Created(restored)
                } else TagActionResult.Failed(loc.tr("Đã có Tag \"${check.existing.name}\".", "Tag \"${check.existing.name}\" already exists."))
            }
            is TagRules.NameCheck.Ok -> {
                val tag = TagRules.newTag(check.cleanName, check.nameKey, category, now)
                try {
                    tagDao.insert(TagEntity.fromDomain(tag))
                    TagActionResult.Created(tag)
                } catch (e: android.database.sqlite.SQLiteConstraintException) {
                    TagActionResult.Failed(loc.tr("Đã có Tag trùng tên.", "A Tag with that name already exists."))
                }
            }
        }
    }

    fun openTagManager() { _uiState.update { it.copy(tagManager = TagManagerState()) } }
    fun closeTagManager() { _uiState.update { it.copy(tagManager = null) } }
    fun updateTagManager(transform: (TagManagerState) -> TagManagerState) {
        _uiState.update { s -> s.tagManager?.let { s.copy(tagManager = transform(it).copy(error = null)) } ?: s }
    }

    fun createTagFromManager() {
        val m = _uiState.value.tagManager ?: return
        val loc = _uiState.value.resolvedLocale
        val category = TimeCategory.fromKeyOrNull(m.newCategoryKey)
        if (category == null) {
            _uiState.update { it.copy(tagManager = it.tagManager?.copy(error = loc.tr("Chọn nhóm cho Tag trước khi tạo.", "Select a category for the Tag first."))) }
            return
        }
        viewModelScope.launch(safeHandler) {
            when (val r = createTagInternal(m.newName, category)) {
                is TagActionResult.Created -> {
                    _uiState.update { it.copy(tagManager = it.tagManager?.copy(newName = "", error = null)) }
                    showToast(loc.tr("Đã tạo Tag \"${r.tag.name}\".", "Created Tag \"${r.tag.name}\"."))
                }
                is TagActionResult.Failed -> _uiState.update { it.copy(tagManager = it.tagManager?.copy(error = r.message)) }
            }
        }
    }

    fun renameTag(tagId: String) {
        val m = _uiState.value.tagManager ?: return
        val loc = _uiState.value.resolvedLocale
        viewModelScope.launch(safeHandler) {
            val all = tagDao.getAllSnapshot().map { it.toDomain() }
            val tag = all.firstOrNull { it.id == tagId } ?: return@launch
            when (val check = TagRules.checkName(m.renameText, all, excludeId = tagId, locale = loc)) {
                is TagRules.NameCheck.Invalid -> _uiState.update { it.copy(tagManager = it.tagManager?.copy(error = check.message)) }
                is TagRules.NameCheck.Duplicate -> _uiState.update { it.copy(tagManager = it.tagManager?.copy(error = loc.tr("Đã có Tag \"${check.existing.name}\".", "Tag \"${check.existing.name}\" already exists."))) }
                is TagRules.NameCheck.Ok -> {
                    tagDao.update(TagEntity.fromDomain(TagRules.rename(tag, check.cleanName, check.nameKey, System.currentTimeMillis())))
                    _uiState.update { it.copy(tagManager = it.tagManager?.copy(renamingId = null, renameText = "", error = null)) }
                    showToast(loc.tr("Đã đổi tên Tag. Lịch sử không thay đổi.", "Renamed Tag. Historical entries unchanged."))
                }
            }
        }
    }

    fun setTagCategory(tagId: String, categoryKey: String) {
        val category = TimeCategory.fromKeyOrNull(categoryKey) ?: return
        val loc = _uiState.value.resolvedLocale
        viewModelScope.launch(safeHandler) {
            val tag = tagDao.getAllSnapshot().map { it.toDomain() }.firstOrNull { it.id == tagId } ?: return@launch
            tagDao.update(TagEntity.fromDomain(TagRules.recategorize(tag, category, System.currentTimeMillis())))
            _uiState.update { it.copy(tagManager = it.tagManager?.copy(recategorizingId = null)) }
            showToast(loc.tr("Đã đổi nhóm của Tag. Bản ghi cũ giữ nhóm đã ghi nhận.", "Updated Tag category. Past records keep their logged category."))
        }
    }

    fun archiveTag(tagId: String) {
        val loc = _uiState.value.resolvedLocale
        viewModelScope.launch(safeHandler) {
            val tag = tagDao.getAllSnapshot().map { it.toDomain() }.firstOrNull { it.id == tagId } ?: return@launch
            tagDao.update(TagEntity.fromDomain(TagRules.archive(tag, System.currentTimeMillis())))
            showToast(loc.tr("Đã lưu trữ Tag \"${tag.name}\". Lịch sử và tiến độ được giữ nguyên.", "Archived Tag \"${tag.name}\". History and progress preserved."))
        }
    }

    fun restoreTag(tagId: String) {
        val loc = _uiState.value.resolvedLocale
        viewModelScope.launch(safeHandler) {
            val tag = tagDao.getAllSnapshot().map { it.toDomain() }.firstOrNull { it.id == tagId } ?: return@launch
            tagDao.update(TagEntity.fromDomain(TagRules.restore(tag, System.currentTimeMillis())))
            showToast(loc.tr("Đã khôi phục Tag \"${tag.name}\".", "Restored Tag \"${tag.name}\"."))
        }
    }

    /** Chọn Tag cho phiên đồng hồ sắp bắt đầu: Category và tên hoạt động đi theo Tag (sửa lại được). Chọn lại Tag đang chọn = bỏ chọn. */
    fun selectTimerTag(tagId: String?) {
        _uiState.update { s ->
            if (s.activeTimer != null) return@update s
            if (tagId == null || s.timerInputTagId == tagId) s.copy(timerInputTagId = null)
            else {
                val tag = s.tags.firstOrNull { it.id == tagId && !it.isArchived } ?: return@update s
                s.copy(timerInputTagId = tag.id, timerInputCategoryKey = tag.category.key, timerInputTitle = tag.name)
            }
        }
        persistPreTimerDraft()
    }

    // ------------------- v1.1.0: MỤC TIÊU -------------------

    fun openGoals() { _uiState.update { it.copy(showGoals = true) } }
    fun closeGoals() { _uiState.update { it.copy(showGoals = false, goalEditor = null) } }

    fun openGoalEditor(groupId: String? = null) {
        val s = _uiState.value
        val editing = groupId?.let { g -> GoalRules.latest(s.goals.filter { it.groupId == g }) }
        _uiState.update {
            it.copy(
                goalEditor = if (editing == null) GoalEditorState()
                else {
                    val m = (editing.targetSeconds / 60L).toInt()
                    GoalEditorState(editing.groupId, editing.targetType, editing.targetKey, editing.kind, editing.period,
                        if (m >= 60) (m / 60).toString() else "", (m % 60).toString())
                }
            )
        }
    }

    fun updateGoalEditor(transform: (GoalEditorState) -> GoalEditorState) {
        _uiState.update { s -> s.goalEditor?.let { s.copy(goalEditor = transform(it).copy(error = null)) } ?: s }
    }

    fun closeGoalEditor() { _uiState.update { it.copy(goalEditor = null) } }

    private fun persistGoalRows(rows: List<Goal>) {
        viewModelScope.launch(safeHandler) {
            database.withTransaction { rows.forEach { goalDao.upsert(GoalEntity.fromDomain(it)) } }
        }
    }

    fun saveGoalEditor() {
        val s = _uiState.value
        val loc = s.resolvedLocale
        val ed = s.goalEditor ?: return
        val h = ed.hoursText.trim().ifEmpty { "0" }.toIntOrNull()
        val m = ed.minutesText.trim().ifEmpty { "0" }.toIntOrNull()
        if (h == null || m == null || h < 0 || m !in 0..59) {
            _uiState.update { it.copy(goalEditor = it.goalEditor?.copy(error = loc.tr("Hãy nhập giờ và phút hợp lệ.", "Enter valid hours and minutes."))) }
            return
        }
        val seconds = (h * 60L + m) * 60L
        (GoalRules.checkTarget(ed.period, seconds, loc) as? GoalRules.Check.Invalid)?.let { bad ->
            _uiState.update { it.copy(goalEditor = it.goalEditor?.copy(error = bad.message)) }
            return
        }
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        if (ed.editingGroupId != null) {
            val open = GoalRules.latest(s.goals.filter { it.groupId == ed.editingGroupId })
            if (open == null || open.validTo != null) {
                _uiState.update { it.copy(goalEditor = it.goalEditor?.copy(error = loc.tr("Mục tiêu này đã kết thúc.", "This goal has already ended."))) }
                return
            }
            persistGoalRows(GoalRules.change(open, today, now, newTargetSeconds = seconds, newKind = ed.kind, newPeriod = ed.period))
            _uiState.update { it.copy(goalEditor = null) }
            showToast(loc.tr("Đã cập nhật mục tiêu từ hôm nay. Dữ liệu quá khứ không đổi.", "Updated goal effective today. Past records unchanged."))
            return
        }
        val key = ed.targetKey
        if (key == null) {
            _uiState.update { it.copy(goalEditor = it.goalEditor?.copy(error = loc.tr("Hãy chọn hoạt động (Tag) hoặc nhóm cho mục tiêu.", "Select a Tag or category for the goal."))) }
            return
        }
        val dup = s.goals.groupBy { it.groupId }.values.any { vs ->
            val last = GoalRules.latest(vs)
            last != null && last.validTo == null && last.targetType == ed.targetType && last.targetKey == key && last.kind == ed.kind && last.period == ed.period
        }
        if (dup) {
            _uiState.update { it.copy(goalEditor = it.goalEditor?.copy(error = loc.tr("Đã có mục tiêu giống vậy.", "A matching goal already exists."))) }
            return
        }
        persistGoalRows(listOf(GoalRules.create(ed.targetType, key, ed.kind, ed.period, seconds, today, now)))
        _uiState.update { it.copy(goalEditor = null) }
        showToast(loc.tr("Đã tạo mục tiêu.", "Created goal."))
    }

    private fun openVersionOf(groupId: String): Goal? = GoalRules.latest(_uiState.value.goals.filter { it.groupId == groupId })?.takeIf { it.validTo == null }

    fun pauseGoal(groupId: String) {
        val open = openVersionOf(groupId) ?: return
        if (open.status == GoalVersionStatus.PAUSED) return
        persistGoalRows(GoalRules.change(open, LocalDate.now(), System.currentTimeMillis(), newStatus = GoalVersionStatus.PAUSED))
        showToast(_uiState.value.resolvedLocale.tr("Đã tạm dừng mục tiêu. Tiến độ trước đây được giữ.", "Paused goal. Prior progress preserved."))
    }

    fun resumeGoal(groupId: String) {
        val open = openVersionOf(groupId) ?: return
        if (open.status == GoalVersionStatus.ACTIVE) return
        persistGoalRows(GoalRules.change(open, LocalDate.now(), System.currentTimeMillis(), newStatus = GoalVersionStatus.ACTIVE))
        showToast(_uiState.value.resolvedLocale.tr("Đã tiếp tục mục tiêu từ hôm nay.", "Resumed goal effective today."))
    }

    fun endGoal(groupId: String) {
        val open = openVersionOf(groupId) ?: return
        persistGoalRows(listOf(GoalRules.end(open, LocalDate.now(), System.currentTimeMillis())))
        showToast(_uiState.value.resolvedLocale.tr("Đã kết thúc mục tiêu. Lịch sử được giữ nguyên.", "Ended goal. History preserved."))
    }

    // ------------------- v1.1.0: AI TIME COACH -------------------

    private var coachJob: Job? = null

    /** Số liệu do ứng dụng tính hiện ngay; AI chỉ kể chuyện (nếu đã bật). Câu chuyện chỉ hiện khi qua [CoachGuard]. */
    fun requestCoach(days: Int) {
        val s = _uiState.value
        if (s.coach.loading && s.coach.rangeDays == days) return
        val zone = ZoneId.systemDefault()
        val now = System.currentTimeMillis()
        val loc = s.resolvedLocale
        val perms = s.aiReadPermissions
        if (!perms.readLedger && !perms.readTasks && !perms.readHabits && !perms.readGoals) {
            coachJob?.cancel()
            _uiState.update {
                it.copy(
                    coach = CoachUiState(
                        rangeDays = days,
                        requested = true,
                        note = loc.tr(
                            "Bạn đang tắt toàn bộ quyền đọc dữ liệu AI trong Mở rộng › Tùy chỉnh. Bật ít nhất 1 mục để Wally phân tích.",
                            "All AI read permissions are turned off in Settings. Enable at least 1 category for Wally to analyze."
                        )
                    )
                )
            }
            return
        }
        val digest = wallyIntelligence.buildCoachDigest(
            perms = perms,
            records = s.records,
            tags = s.tags,
            goals = s.goals,
            tasks = s.tasks,
            habits = s.habits,
            habitLogs = s.habitLogs,
            days = days,
            nowMs = now,
            zone = zone,
            locale = loc
        )
        val prefs = s.aiPreferences
        if (!digest.hasAnyData && !digest.hasPlanOrStateHistory) {
            coachJob?.cancel()
            _uiState.update {
                it.copy(
                    coach = CoachUiState(
                        rangeDays = days,
                        facts = digest.facts,
                        requested = true,
                        note = loc.tr(
                            "Chưa có dữ liệu trong kỳ này nên Wally chưa có gì để kể. Hãy ghi nhận vài hoạt động trước.",
                            "No records logged in this period yet. Log a few activities first for Wally to analyze."
                        )
                    )
                )
            }
            return
        }
        if (!prefs.optInEnabled || prefs.apiKey.isBlank()) {
            coachJob?.cancel()
            _uiState.update {
                it.copy(
                    coach = CoachUiState(
                        rangeDays = days,
                        facts = digest.facts,
                        requested = true,
                        note = loc.tr(
                            "Bật AI trong Cấu hình AI để Wally kể câu chuyện từ số liệu. Số liệu bên trên do ứng dụng tính, không cần AI.",
                            "Enable AI in AI Settings for Wally's narrative summary. Verified app facts above are computed locally without AI."
                        )
                    )
                )
            }
            return
        }
        _uiState.update { it.copy(coach = CoachUiState(loading = true, rangeDays = days, facts = digest.facts, requested = true)) }
        coachJob?.cancel()
        coachJob = viewModelScope.launch(safeHandler) {
            val raw = GeminiProposalClient.requestCoach(
                digestText = digest.text, optInEnabled = prefs.optInEnabled, baseUrl = prefs.baseUrl,
                apiKey = prefs.apiKey, modelName = prefs.modelName, trustedHost = prefs.trustedHost,
                locale = loc
            )
            val fresh = _uiState.value
            val curLoc = fresh.resolvedLocale
            val coach = when {
                raw.fault != null -> CoachUiState(
                    rangeDays = days,
                    facts = digest.facts,
                    requested = true,
                    note = raw.fault.localizedMessage(curLoc) + curLoc.tr(
                        " Số liệu bên trên vẫn do ứng dụng tính.",
                        " App-verified figures above remain available."
                    )
                )
                else -> when (CoachGuard.check(raw.story, digest)) {
                    CoachCheck.Ok -> when (
                        val structured = CoachGuard.checkStructured(
                            rawStory = raw.story,
                            rawHeadline = raw.headline,
                            rawHighlights = raw.highlights,
                            rawWatchout = raw.watchout,
                            rawActions = raw.actionItems,
                            digest = digest,
                            tags = fresh.tags
                        )
                    ) {
                        is CoachStructuredCheck.Ok -> {
                            wallyIntelligence.recordVerifiedCoachSummary(structured.story, perms)
                            CoachUiState(
                                rangeDays = days,
                                facts = digest.facts,
                                requested = true,
                                story = structured.story,
                                brief = structured.brief,
                                suggestions = CoachGuard.validSuggestions(raw.suggestions, fresh.tags, fresh.goals)
                            )
                        }
                        is CoachStructuredCheck.Rejected -> CoachUiState(
                            rangeDays = days,
                            facts = digest.facts,
                            requested = true,
                            note = curLoc.tr(
                                "Wally chưa kể được câu chuyện đủ chắc chắn từ dữ liệu này, nên chỉ hiện số liệu do ứng dụng tính.",
                                "Wally withheld its narrative to stay strictly grounded; showing verified app figures only."
                            )
                        )
                    }
                    is CoachCheck.Rejected -> CoachUiState(
                        rangeDays = days,
                        facts = digest.facts,
                        requested = true,
                        note = curLoc.tr(
                            "Wally chưa kể được câu chuyện đủ chắc chắn từ dữ liệu này, nên chỉ hiện số liệu do ứng dụng tính.",
                            "Wally withheld its narrative to stay strictly grounded; showing verified app figures only."
                        )
                    )
                }
            }
            _uiState.update { it.copy(coach = coach) }
        }
    }

    fun dismissCoach() { coachJob?.cancel(); _uiState.update { it.copy(coach = CoachUiState()) } }

    /**
     * Thực thi tối đa 1 hành động từ thẻ "Wally kể từ dữ liệu":
     * - Đặt lịch gợi ý: kiểm tra lại xung đột trực tiếp với DB tại thời điểm bấm, không gợi ý 22:00–06:00,
     *   và luôn mở hộp xác nhận Dự kiến (chỉ lưu khi người dùng xác nhận).
     */
    fun executeWallyStoryAction(action: WallyStoryAction) {
        val loc = _uiState.value.resolvedLocale
        when (action) {
            is WallyStoryAction.OpenTagAssign -> {
                val cat = TimeCategory.fromKeyOrDefault(action.categoryKey)
                _uiState.update {
                    it.copy(
                        currentTab = AppTab.SCHEDULE,
                        historyFilter = HistoryFilter.ALL
                    )
                }
                showToast(
                    loc.tr(
                        "Mở Lịch trình: chạm vào phiên ${cat.displayName} để sửa và gắn Tag.",
                        "Schedule opened: tap a ${cat.localizedName(loc)} session to assign its Tag."
                    )
                )
            }
            is WallyStoryAction.OpenConfirmPending -> {
                _uiState.update {
                    it.copy(
                        currentTab = AppTab.SCHEDULE,
                        scheduleFocusDateLocal = action.targetDateLocal
                    )
                }
                showToast(loc.tr(
                    "Kiểm tra và xác nhận các phiên chờ trên lịch.",
                    "Review and confirm pending sessions on your schedule."
                ))
            }
            is WallyStoryAction.OpenDayPlanner -> {
                requestDayPlanPreview(action.targetDateLocal)
            }
            is WallyStoryAction.ScheduleSlot -> {
                val slot = action.slot
                if (_uiState.value.manualEntry != null) return
                val zone = ZoneId.systemDefault()
                viewModelScope.launch(safeHandler) {
                    val nowMs = System.currentTimeMillis()
                    val existing = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
                    val startHm = TimeRange.formatHm(slot.startMinute.coerceIn(0, 1439))
                    val endHm = ScheduleGridEngine.formatHmEnd(slot.endMinute.coerceIn(1, 1440))
                    val range = LedgerValidator.parseTimeRangeToEpochMillis(slot.dateLocal, startHm, endHm, zone)
                    if (slot.startMinute < 300 || slot.endMinute > 1380 || range == null || range.first <= nowMs) {
                        recomputeStats(existing)
                        showToast(
                            _uiState.value.resolvedLocale.tr(
                                "Khung giờ gợi ý $startHm–$endHm đã qua hoặc không còn phù hợp; đã làm mới gợi ý.",
                                "Suggested window $startHm–$endHm is past or no longer valid; refreshed insights."
                            )
                        )
                        return@launch
                    }
                    val targetDate = runCatching { LocalDate.parse(slot.dateLocal) }.getOrNull() ?: return@launch
                    val dayModel = ScheduleGridEngine.buildDayScheduleModel(
                        date = targetDate,
                        records = existing,
                        activeTimer = _uiState.value.activeTimer,
                        nowEpochMs = nowMs,
                        zone = zone
                    )
                    val conflictCheck = ScheduleGridEngine.findConflictingBlocks(
                        candidateStartMin = slot.startMinute,
                        candidateEndMin = slot.endMinute,
                        excludeRecordId = null,
                        isPlannedCandidate = true,
                        dayBlocks = dayModel.timedBlocks
                    )
                    val hit = conflictCheck.planConflicts.firstOrNull() ?: conflictCheck.actualOverlapNotes.firstOrNull()
                    if (hit != null) {
                        recomputeStats(existing)
                    }
                    val startDigits = startHm.filter(Char::isDigit).take(4).padStart(4, '0')
                    val endDigits = endHm.filter(Char::isDigit).take(4).padStart(4, '0')
                    val curLoc = _uiState.value.resolvedLocale
                    val conflictWarning = hit?.let {
                        curLoc.tr(
                            "Khung $startHm–$endHm ngày ${slot.dateLocal} vừa phát sinh xung đột với \"${it.title}\" (${TimeRange.formatHm(it.startMinute)}–${ScheduleGridEngine.formatHmEnd(it.endMinute)}). Hãy đổi khung giờ khác trước khi lưu.",
                            "Slot $startHm–$endHm on ${slot.dateLocal} conflicts with \"${it.title}\" (${TimeRange.formatHm(it.startMinute)}–${ScheduleGridEngine.formatHmEnd(it.endMinute)}). Adjust the time before saving."
                        )
                    }
                    val form = ManualEntryState(
                        categoryKey = slot.categoryKey,
                        tagId = slot.tagId,
                        dateLocal = slot.dateLocal,
                        mode = ManualMode.RANGE,
                        startText = startDigits,
                        endText = endDigits,
                        note = slot.title,
                        saveAsPlanned = true,
                        error = conflictWarning,
                        fromWallySuggestion = true
                    )
                    _uiState.update { it.copy(manualEntry = form) }
                }
            }
        }
    }

    /** Đề xuất của Coach chỉ thành mục tiêu khi người dùng bấm Xác nhận. */
    fun confirmCoachSuggestion(index: Int) {
        val s = _uiState.value
        val sug = s.coach.suggestions.getOrNull(index) ?: return
        val dup = s.goals.groupBy { it.groupId }.values.any { vs ->
            val last = GoalRules.latest(vs)
            last != null && last.validTo == null && last.targetType == sug.targetType && last.targetKey == sug.targetKey && last.kind == sug.kind && last.period == sug.period
        }
        if (!dup) persistGoalRows(listOf(GoalRules.create(sug.targetType, sug.targetKey, sug.kind, sug.period, sug.targetSeconds, LocalDate.now(), System.currentTimeMillis())))
        _uiState.update { it.copy(coach = it.coach.copy(suggestions = it.coach.suggestions.filterIndexed { i, _ -> i != index })) }
        val loc = s.resolvedLocale
        showToast(
            if (dup) loc.tr("Mục tiêu này đã có.", "This goal already exists.")
            else loc.tr("Đã tạo mục tiêu từ gợi ý của Wally.", "Created goal from Wally's suggestion.")
        )
    }

    fun dismissCoachSuggestion(index: Int) {
        _uiState.update { it.copy(coach = it.coach.copy(suggestions = it.coach.suggestions.filterIndexed { i, _ -> i != index })) }
    }

    /** Action Item của Coach chỉ mở biểu mẫu/màn hình tương ứng (hoặc điền sẵn bản nháp mới), không tự ghi vào sổ cái. */
    fun triggerCoachAction(action: CoachActionItem) {
        val current = _uiState.value
        val loc = current.resolvedLocale
        when (action.kind) {
            CoachActionKind.PLAN -> {
                if (current.pendingManualDraft != null) {
                    openManualEntry(action.targetCategoryKey)
                    showToast(loc.tr("Đang có bản nháp nhập dở; hoàn tất hoặc Clean trước khi lên lịch mới.", "An unfinished draft exists; finish or Clear it before scheduling a new one."))
                    return
                }
                val mins = action.durationMinutes ?: 30
                val draftForm = ManualEntryState(
                    categoryKey = action.targetCategoryKey,
                    hoursText = (mins / 60).takeIf { it > 0 }?.toString().orEmpty(),
                    minutesText = (mins % 60).takeIf { it > 0 || mins < 60 }?.toString().orEmpty(),
                    dateLocal = current.todayDateLocal,
                    note = action.targetLabel ?: action.title,
                    mode = ManualMode.DURATION,
                    tagId = action.targetTagId,
                    saveAsPlanned = true
                )
                _uiState.update { it.copy(manualEntry = draftForm) }
            }
            CoachActionKind.REVIEW_SCHEDULE -> {
                _uiState.update {
                    it.copy(
                        currentTab = AppTab.SCHEDULE,
                        scheduleFocusDateLocal = current.todayDateLocal
                    )
                }
                showToast(loc.tr("Mở Lịch trình để rà soát kế hoạch dự kiến.", "Schedule opened to review planned blocks."))
            }
            CoachActionKind.TIMER -> {
                if (current.activeTimer != null) {
                    _uiState.update { it.copy(currentTab = AppTab.FOCUS) }
                    showToast(loc.tr("Đồng hồ đang đo phiên hiện tại.", "Timer is tracking the active session."))
                    return
                }
                _uiState.update {
                    it.copy(
                        currentTab = AppTab.FOCUS,
                        timerInputTitle = action.targetLabel ?: action.title,
                        timerInputCategoryKey = action.targetCategoryKey ?: it.timerInputCategoryKey,
                        timerInputTagId = action.targetTagId ?: it.timerInputTagId
                    )
                }
            }
            CoachActionKind.TAG -> {
                val catKey = action.targetCategoryKey
                val hasUntaggedInCat = current.records.any { r ->
                    !r.isCancelled && r.tagId == null && (catKey == null || r.category.key == catKey)
                }
                if (hasUntaggedInCat && catKey != null) {
                    val cat = TimeCategory.fromKeyOrDefault(catKey)
                    _uiState.update {
                        it.copy(
                            currentTab = AppTab.SCHEDULE,
                            historyFilter = HistoryFilter.ALL
                        )
                    }
                    showToast(loc.tr("Mở Lịch trình: chạm vào phiên ${cat.displayName} để gắn Tag.", "Schedule opened: tap a ${cat.localizedName(loc)} session to assign its Tag."))
                } else {
                    openTagManager()
                }
            }
            CoachActionKind.REFLECT -> openDailyReview(current.todayDateLocal)
        }
    }

    fun clearCrashReport() {
        CrashRecorder.clear()
        _uiState.update { it.copy(lastCrashReport = null) }
    }

    fun toggleProductInfoDialog(show: Boolean) {
        _uiState.update { it.copy(showProductInfoDialog = show) }
    }

    // v1.0.13 (U2): kết quả của một lần kiểm tra thuộc về đúng phiên hộp thoại/khóa/URL đã bấm; đóng hộp thoại thì hủy lượt đang chạy để kết quả muộn không hiện vào phiên sau.
    private var aiTestJob: Job? = null

    fun toggleAiSettingsDialog(show: Boolean) {
        aiTestJob?.cancel()
        _uiState.update {
            it.copy(
                showAiSettingsDialog = show,
                aiConnectionTestMessage = null,
                aiConnectionTesting = false,
                aiAvailableModels = emptyList(),
                aiModelsLoading = false,
                aiDiagnosticsText = if (show) aiDiagnosticsReport() else ""
            )
        }
    }

    /** Tổng hợp số liệu + các yêu cầu gần nhất. Không chứa khóa, prompt, câu chat hay dữ liệu sổ cái. */
    private fun aiDiagnosticsReport(): String =
        AiDiagnostics.summaryText(GeminiProposalClient.PROMPT_VERSION, GeminiProposalClient.staticPromptHash) +
            "\n\n" + AiDiagnostics.asText()

    /** Kiểm tra kết nối bằng payload tổng hợp; hiển thị lỗi cụ thể, không lưu gì. */
    fun testAiConnection(baseUrl: String, apiKey: String, modelName: String) {
        if (_uiState.value.aiConnectionTesting) return
        _uiState.update { it.copy(aiConnectionTesting = true, aiConnectionTestMessage = null) }
        val loc = _uiState.value.resolvedLocale
        aiTestJob = viewModelScope.launch(safeHandler) {
            val result = try {
                GeminiProposalClient.testConnection(baseUrl = baseUrl, apiKey = apiKey, modelName = modelName, locale = loc)
            } finally {
                _uiState.update { it.copy(aiConnectionTesting = false) }
            }
            _uiState.update {
                it.copy(
                    aiConnectionTestMessage = (if (result.ok) "✓ " else "✗ ") + result.detailVi +
                        (result.httpStatus?.let { s -> " (HTTP $s)" } ?: "") + loc.tr(" · mã ${result.requestId}", " · id ${result.requestId}"),
                    aiDiagnosticsText = aiDiagnosticsReport()
                )
            }
        }
    }

    /** Tải danh sách model từ `/models` của endpoint đang cấu hình (HTTPS + khóa hợp lệ). */
    fun fetchAvailableAiModels(baseUrl: String, apiKey: String) {
        if (_uiState.value.aiModelsLoading) return
        _uiState.update { it.copy(aiModelsLoading = true, aiConnectionTestMessage = null) }
        val loc = _uiState.value.resolvedLocale
        aiTestJob?.cancel()
        aiTestJob = viewModelScope.launch(safeHandler) {
            val result = try {
                GeminiProposalClient.fetchAvailableModels(baseUrl = baseUrl, apiKey = apiKey, locale = loc)
            } finally {
                _uiState.update { it.copy(aiModelsLoading = false) }
            }
            _uiState.update {
                it.copy(
                    aiAvailableModels = if (result.ok) result.models else it.aiAvailableModels,
                    aiConnectionTestMessage = (if (result.ok) "✓ " else "✗ ") + result.detailVi +
                        (result.httpStatus?.let { s -> " (HTTP $s)" } ?: "") + loc.tr(" · mã ${result.requestId}", " · id ${result.requestId}")
                )
            }
        }
    }

    fun saveAiPreferences(optInEnabled: Boolean, baseUrl: String, apiKey: String, modelName: String) {
        val cleanUrl = baseUrl.trim().ifEmpty { AiPreferences.DEFAULT_AI_BASE_URL }
        val validatedHost = AiPreferences.extractValidatedHttpsHost(cleanUrl)
        val loc = _uiState.value.resolvedLocale
        if (validatedHost == null) {
            showToast(loc.tr("Base URL bắt buộc phải dùng giao thức https:// hợp lệ.", "Base URL must use a valid https:// endpoint."))
            return
        }

        val currentPrefs = _uiState.value.aiPreferences
        val isHostChanged = currentPrefs.trustedHost.isNotBlank() &&
            !validatedHost.equals(currentPrefs.trustedHost, ignoreCase = true)

        // v1.0.12 (P1-AI): chuẩn hóa khóa dán vào và báo rõ nếu còn ký tự ngoài ASCII in được (quy tắc sản phẩm: khóa nhà cung cấp là ASCII; không lưu khóa hỏng).
        val cleanKey = ApiKeyHygiene.normalize(apiKey)
        ApiKeyHygiene.check(cleanKey)?.let { p ->
            showToast(
                loc.tr(
                    "Khóa API có ký tự không hợp lệ ở vị trí ${p.position} (${p.localizedKind(loc)}). Hãy dán lại khóa.",
                    "API key has an invalid character at position ${p.position} (${p.localizedKind(loc)}). Please paste again."
                )
            )
            return
        }
        if (isHostChanged && cleanKey.isNotEmpty() && cleanKey == currentPrefs.apiKey) {
            showToast(
                loc.tr(
                    "Bạn vừa đổi sang host mới ($validatedHost). Hãy nhập lại khóa API dành cho host này.",
                    "You switched to a new host ($validatedHost). Enter the API key for this host."
                )
            )
            return
        }

        val candidate = AiPreferences(
            optInEnabled = optInEnabled,
            baseUrl = cleanUrl,
            apiKey = cleanKey,
            modelName = modelName.trim().ifEmpty { AiPreferences.DEFAULT_AI_MODEL },
            trustedHost = validatedHost
        )
        if (!settingsStore.saveAiPreferences(candidate, hostChangeConfirmed = true, keepStoredKeyIfBlank = currentPrefs.keyUnavailable)) {
            showToast(
                loc.tr(
                    "Không lưu được khóa API an toàn trên thiết bị này. Hãy thử lại; sổ cái và nhập thủ công không bị ảnh hưởng.",
                    "Couldn't securely save the API key on this device. Please try again; ledger and manual entry are unaffected."
                )
            )
            return
        }
        val reloaded = settingsStore.loadAiPreferences()
        _uiState.update {
            it.copy(
                aiPreferences = reloaded,
                showAiSettingsDialog = false
            )
        }
        showToast(
            if (reloaded.optInEnabled && reloaded.apiKey.isNotEmpty()) {
                loc.tr(
                    "Đã bật AI qua host ${reloaded.trustedHost} (${reloaded.modelName}). Mọi đề xuất luôn cần bạn xác nhận.",
                    "AI enabled via ${reloaded.trustedHost} (${reloaded.modelName}). Every proposal requires your confirmation."
                )
            } else {
                loc.tr(
                    "Wally chưa có AI: hãy nhập khóa API và bật AI. Ghi thủ công và các tab khác vẫn dùng bình thường.",
                    "Wally AI isn't configured yet: add an API key and enable AI. Manual entry and other tabs continue working."
                )
            }
        )
    }

    fun selectWallyPreset(preset: WallyModelPreset) {
        val loc = _uiState.value.resolvedLocale
        val current = _uiState.value.aiPreferences
        val provider = AiProviderPreset.detectFromBaseUrl(current.baseUrl)
        if (provider != AiProviderPreset.FOZA) {
            toggleAiSettingsDialog(true)
            showToast(
                loc.tr(
                    "Đang dùng ${provider.localizedLabel(loc)}; hãy đổi model trong Cấu hình AI.",
                    "Using ${provider.localizedLabel(loc)}; switch models inside AI Settings."
                )
            )
            return
        }
        if (current.modelName.trim().equals(preset.modelId, ignoreCase = true)) return
        if (!settingsStore.saveAiModelName(preset.modelId)) {
            showToast(loc.tr("Không lưu được chế độ Wally. Hãy thử lại.", "Couldn't save Wally mode. Please try again."))
            return
        }
        val reloaded = settingsStore.loadAiPreferences()
        _uiState.update { it.copy(aiPreferences = reloaded) }
        showToast(loc.tr("Đã chọn ${preset.displayTitle} (${preset.actualModelName}).", "Selected ${preset.displayTitle} (${preset.actualModelName})."))
    }

    // ------------------- WALLY 2.0: HUB NĂNG SUẤT & TÙY CHỈNH -------------------

    fun openWallyOverlay(hint: String? = null) {
        syncExternalHubState()
        _uiState.update { it.copy(showWallyOverlay = true, wallyOverlayHint = hint) }
    }

    fun closeWallyOverlay() {
        _uiState.update { it.copy(showWallyOverlay = false, wallyOverlayHint = null) }
    }

    fun openQuickCaptureDialog() {
        _uiState.update { it.copy(showQuickCaptureDialog = true) }
    }

    fun closeQuickCaptureDialog() {
        _uiState.update { it.copy(showQuickCaptureDialog = false) }
    }

    // ------------------- GỢI Ý LỊCH CẢ NGÀY (DETERMINISTIC BACKEND PLANNER) -------------------

    fun requestDayPlanPreview(preferredDateLocal: String? = null, protectHabitualBreaks: Boolean? = null) {
        val state = _uiState.value
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val protectBreaks = protectHabitualBreaks ?: state.dayPlanProposal?.protectHabitualBreaks ?: true
        val targetDate = preferredDateLocal
            ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: DailySchedulePlannerEngine.recommendedTargetDate(
                nowEpochMs = nowMs,
                records = state.records,
                activeTimer = state.activeTimer,
                zone = zone
            )
        val proposal = DailySchedulePlannerEngine.generateDayPlan(
            targetDate = targetDate,
            records = state.records,
            activeTimer = state.activeTimer,
            tasks = state.tasks,
            habits = state.habits,
            habitLogs = state.habitLogs,
            goals = state.goals,
            budgets = state.budgets,
            tags = state.tags,
            nowEpochMs = nowMs,
            zone = zone,
            locale = state.resolvedLocale,
            protectHabitualBreaks = protectBreaks
        )
        _uiState.update { it.copy(dayPlanProposal = proposal, dayPlanConfirming = false) }
    }

    fun toggleDayPlanBreaks(protectHabitualBreaks: Boolean) {
        val current = _uiState.value.dayPlanProposal ?: return
        requestDayPlanPreview(
            preferredDateLocal = current.targetDateLocal,
            protectHabitualBreaks = protectHabitualBreaks
        )
    }

    fun toggleDayPlanItem(itemId: String) {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val current = state.dayPlanProposal ?: return@update state
            val updatedItems = current.items.map { item ->
                if (item.id == itemId) item.copy(selected = !item.selected) else item
            }
            val synced = DailySchedulePlannerEngine.refreshProposalState(
                proposal = current.copy(items = updatedItems),
                records = state.records,
                activeTimer = state.activeTimer,
                zone = zone,
                locale = state.resolvedLocale,
                nowEpochMs = nowMs
            )
            state.copy(dayPlanProposal = synced)
        }
    }

    fun adjustDayPlanItem(itemId: String, deltaStartMin: Int, deltaDurationMin: Int) {
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        _uiState.update { state ->
            val current = state.dayPlanProposal ?: return@update state
            val updatedItems = current.items.map { item ->
                if (item.id != itemId) return@map item
                val newDur = (item.durationMinutes + deltaDurationMin).coerceIn(5, 240)
                val newStart = (item.startMinute + deltaStartMin).coerceIn(0, (24 * 60 - newDur - 5).coerceAtLeast(0))
                val newEnd = (newStart + newDur).coerceAtMost(23 * 60 + 55)
                if (newEnd - newStart < 5) item else item.copy(startMinute = newStart, endMinute = newEnd)
            }
            val synced = DailySchedulePlannerEngine.refreshProposalState(
                proposal = current.copy(items = updatedItems),
                records = state.records,
                activeTimer = state.activeTimer,
                zone = zone,
                locale = state.resolvedLocale,
                nowEpochMs = nowMs
            )
            state.copy(dayPlanProposal = synced)
        }
    }

    fun dismissDayPlanPreview() {
        _uiState.update { it.copy(dayPlanProposal = null, dayPlanConfirming = false) }
    }

    fun setAppLanguage(language: AppLanguage) {
        settingsStore.saveAppLanguage(language, immediate = true)
        val resolved = runCatching { TimerAndSettingsStore.resolveAppLocale(getApplication()) }
            .getOrDefault(language.resolve())
        _uiState.update { it.copy(appLanguage = language, resolvedLocale = resolved) }
        val snap = _uiState.value
        recomputeStats(snap.records)
        syncExternalHubState()
        val nowMs = System.currentTimeMillis()
        if (snap.coach.requested && !snap.coach.loading) {
            val zone = ZoneId.systemDefault()
            val perms = snap.aiReadPermissions
            if (perms.readLedger || perms.readTasks || perms.readHabits || perms.readGoals) {
                val refreshedDigest = wallyIntelligence.buildCoachDigest(
                    perms = perms,
                    records = snap.records,
                    tags = snap.tags,
                    goals = snap.goals,
                    tasks = snap.tasks,
                    habits = snap.habits,
                    habitLogs = snap.habitLogs,
                    days = snap.coach.rangeDays,
                    nowMs = nowMs,
                    zone = zone,
                    locale = resolved
                )
                val updatedNote = if (snap.coach.story == null && (!snap.aiPreferences.optInEnabled || snap.aiPreferences.apiKey.isBlank())) {
                    resolved.tr(
                        "Bật AI trong Cấu hình AI để Wally kể câu chuyện từ số liệu. Số liệu bên trên do ứng dụng tính, không cần AI.",
                        "Enable AI in AI Settings for Wally's narrative summary. Verified app facts above are computed locally without AI."
                    )
                } else {
                    snap.coach.note
                }
                _uiState.update { st ->
                    st.copy(coach = st.coach.copy(facts = refreshedDigest.facts, note = updatedNote))
                }
            }
        }
        if (snap.dayPlanProposal != null) {
            requestDayPlanPreview(
                preferredDateLocal = snap.dayPlanProposal.targetDateLocal,
                protectHabitualBreaks = snap.dayPlanProposal.protectHabitualBreaks
            )
        }
        reminderScheduler.syncReminders(snap.records, nowMs)
        reminderScheduler.syncFocusPin(snap.focusPinEnabled, snap.records, snap.activeTimer, nowMs)
        WallyFloatingService.syncLocaleIfRunning(getApplication())
        WallyActionController.notifyAllWidgets(getApplication())
        recomputeObservationPulse(localeOverride = resolved)
        showToast(
            when (language) {
                AppLanguage.SYSTEM -> resolved.tr(
                    "Ngôn ngữ theo thiết bị (${if (resolved == AppLocale.VI) "Tiếng Việt" else "English"}).",
                    "Language set to device default (${if (resolved == AppLocale.VI) "Vietnamese" else "English"})."
                )
                AppLanguage.VI -> "Đã chuyển sang Tiếng Việt."
                AppLanguage.EN -> "Switched language to English."
            }
        )
    }

    fun confirmDayPlanProposals() {
        val snap = _uiState.value
        val loc = snap.resolvedLocale
        val proposal = snap.dayPlanProposal ?: return
        val selected = proposal.items.filter { it.selected }
        if (selected.isEmpty()) {
            showToast(loc.tr("Hãy chọn ít nhất 1 khung giờ để lưu vào Lịch trình.", "Select at least 1 block to save to your Schedule."))
            return
        }
        if (proposal.hasConflicts) {
            showToast(loc.tr("Còn khung giờ bị trùng. Hãy điều chỉnh hoặc bỏ chọn mục trùng trước khi xác nhận.", "Resolve or uncheck conflicting blocks before confirming."))
            return
        }
        if (!confirmGuard.tryAcquire()) {
            showToast(loc.tr("Đang lưu, vui lòng chờ giây lát.", "Saving, please wait a moment."))
            return
        }
        _uiState.update { it.copy(dayPlanConfirming = true) }
        val zone = ZoneId.systemDefault()
        val job = viewModelScope.launch(safeHandler) {
            val nowMs = System.currentTimeMillis()
            val existing = ledgerDao.getAllRecordsSnapshot().map { it.toDomain() }
            val inputs = selected.map { item ->
                BatchRecordInput(
                    source = "day_planner",
                    rawTitle = item.title,
                    rawCategory = item.category.key,
                    dateLocal = item.dateLocal,
                    durationMinutes = item.durationMinutes,
                    startHm = item.startHm,
                    endHm = item.endHm,
                    convertFutureToPlanned = true,
                    tagId = item.tagId,
                    taskId = item.taskId,
                    habitId = item.habitId
                )
            }
            when (val step = BatchProposalPlanner.plan(inputs, existing, _uiState.value.activeTimer, nowMs, zone, locale = loc)) {
                is BatchOverlapStep.Invalid -> {
                    _uiState.update { it.copy(dayPlanConfirming = false) }
                    showToast(loc.tr("Không thể lưu lịch gợi ý: ${step.message}", "Cannot save schedule: ${step.message}"))
                }
                is BatchOverlapStep.ConflictAt -> {
                    _uiState.update { it.copy(dayPlanConfirming = false) }
                    val conflictTitle = step.conflicts.firstOrNull()?.title?.takeIf { it.isNotBlank() }
                    showToast(
                        if (conflictTitle != null) {
                            loc.tr(
                                "Khung giờ trùng với '$conflictTitle'. Hãy chỉnh lại giờ trước khi xác nhận.",
                                "Time slot overlaps '$conflictTitle'. Adjust the time before confirming."
                            )
                        } else {
                            loc.tr(
                                "Có khung giờ trùng lịch hiện có. Hãy chỉnh lại giờ trước khi xác nhận.",
                                "A time slot overlaps an existing schedule item. Adjust it before confirming."
                            )
                        }
                    )
                }
                is BatchOverlapStep.ReadyAll -> {
                    val result = if (step.inputs.isEmpty()) {
                        ConfirmResult.Committed(0, step.skippedDuplicates)
                    } else {
                        try {
                            BatchConfirm.run(
                                dao = ledgerDao,
                                inputs = step.inputs,
                                activeTimer = _uiState.value.activeTimer,
                                readActiveTimer = { settingsStore.loadActiveTimer() },
                                nowEpochMs = nowMs,
                                zone = zone,
                                locale = loc
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (t: Throwable) {
                            CrashRecorder.record(t)
                            ConfirmResult.Aborted(loc.tr("Lỗi lưu cục bộ — vui lòng thử lại.", "Local save error — please try again."))
                        }
                    }
                    when (result) {
                        is ConfirmResult.Invalid -> {
                            _uiState.update { it.copy(dayPlanConfirming = false) }
                            showToast(loc.tr("Đã hủy lưu lịch ngày: ${result.message}", "Day plan cancelled: ${result.message}"))
                        }
                        is ConfirmResult.Aborted -> {
                            _uiState.update { it.copy(dayPlanConfirming = false) }
                            showToast(loc.tr("Đã hủy lưu lịch ngày: ${result.message}", "Day plan aborted: ${result.message}"))
                        }
                        is ConfirmResult.Committed -> {
                            _uiState.update {
                                it.copy(
                                    dayPlanProposal = null,
                                    dayPlanConfirming = false,
                                    scheduleFocusDateLocal = proposal.targetDateLocal
                                )
                            }
                            showToast(
                                loc.tr(
                                    "Đã xếp ${result.savedCount} khung dự kiến vào Lịch trình (${proposal.targetDateLocal}).",
                                    "Scheduled ${result.savedCount} planned blocks for ${proposal.targetDateLocal}."
                                )
                            )
                        }
                    }
                }
            }
        }
        job.invokeOnCompletion { confirmGuard.release() }
    }

    fun selectMoreSection(sectionIndex: Int) {
        _uiState.update { it.copy(selectedMoreSection = sectionIndex.coerceIn(0, 1)) }
    }

    fun selectTaskFilter(filter: TaskSmartFilter) {
        _uiState.update { it.copy(taskFilter = filter) }
    }

    fun createTask(
        title: String,
        categoryKey: String = TimeCategory.WORK.key,
        priority: TaskPriority = TaskPriority.P2,
        estimatedMinutes: Int? = 30,
        dueDateLocal: String? = null,
        tagId: String? = null,
        projectId: String? = null,
        eisenhowerQuad: EisenhowerQuad? = null,
        subtasksRaw: List<String> = emptyList()
    ) {
        val loc = _uiState.value.resolvedLocale
        val clean = title.trim()
        if (clean.isEmpty()) {
            showToast(loc.tr("Hãy nhập tên công việc.", "Enter a task title."))
            return
        }
        val matchedRule = Wally20Coordinator.matchLocalRuleCategory(clean, _uiState.value.localRules)
        val resolvedCat = matchedRule?.category ?: TimeCategory.fromKeyOrDefault(categoryKey)
        val resolvedTagId = tagId ?: matchedRule?.tagId
        val nowMs = System.currentTimeMillis()
        val taskId = UUID.randomUUID().toString()
        val status = if (dueDateLocal != null) TaskStatus.TODO else TaskStatus.INBOX
        val task = TaskItem(
            id = taskId,
            title = clean,
            projectId = projectId,
            tagId = resolvedTagId,
            category = resolvedCat,
            priority = priority,
            estimatedMinutes = estimatedMinutes,
            dueDateLocal = dueDateLocal,
            status = status,
            eisenhowerQuad = eisenhowerQuad,
            createdAt = nowMs,
            updatedAt = nowMs
        )
        val subtasks = subtasksRaw.mapIndexedNotNull { idx, s ->
            val st = s.trim()
            if (st.isEmpty()) null else SubtaskItem(
                id = UUID.randomUUID().toString(),
                taskId = taskId,
                title = st,
                isDone = false,
                sortOrder = idx
            )
        }
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(task))
            if (subtasks.isNotEmpty()) {
                taskDao.upsertSubtasks(subtasks.map(SubtaskEntity::fromDomain))
            }
            showToast(loc.tr("Đã thêm việc \"${clean}\".", "Added task \"${clean}\"."))
        }
    }

    fun toggleTaskDone(task: TaskItem) {
        val nowMs = System.currentTimeMillis()
        val becomingDone = !task.isDone
        val nextStatus = if (becomingDone) TaskStatus.DONE else TaskStatus.TODO
        val updated = task.copy(
            status = nextStatus,
            completedAt = if (becomingDone) nowMs else null,
            updatedAt = nowMs
        )
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(updated))
            if (becomingDone) {
                val loggedSec = TaskHabitEngine.computeTaskLoggedSeconds(task.id, _uiState.value.records)
                if (loggedSec <= 0L) {
                    _uiState.update {
                        it.copy(
                            pendingTaskLogPrompt = TaskCompletionPrompt(
                                task = updated,
                                suggestedMinutes = (task.estimatedMinutes ?: 25).coerceIn(5, 480)
                            )
                        )
                    }
                }
            }
        }
    }

    fun dismissTaskLogPrompt() {
        _uiState.update { it.copy(pendingTaskLogPrompt = null) }
    }

    fun openManualLogFromCompletedTask(prompt: TaskCompletionPrompt) {
        val t = prompt.task
        val mins = prompt.suggestedMinutes
        val completedLogForm = ManualEntryState(
            categoryKey = t.category.key,
            hoursText = (mins / 60).takeIf { h -> h > 0 }?.toString().orEmpty(),
            minutesText = (mins % 60).takeIf { m -> m > 0 || mins < 60 }?.toString().orEmpty(),
            dateLocal = _uiState.value.todayDateLocal,
            note = t.title,
            mode = ManualMode.DURATION,
            tagId = t.tagId,
            taskId = t.id
        )
        _uiState.update {
            it.copy(
                pendingTaskLogPrompt = null,
                manualEntry = completedLogForm.copy(dateLocal = it.todayDateLocal)
            )
        }
        syncManualDraftPersistence(
            completedLogForm.copy(dateLocal = _uiState.value.todayDateLocal),
            immediate = true
        )
    }

    fun updateTaskStatus(task: TaskItem, newStatus: TaskStatus) {
        val nowMs = System.currentTimeMillis()
        val updated = task.copy(
            status = newStatus,
            completedAt = if (newStatus == TaskStatus.DONE) nowMs else null,
            updatedAt = nowMs
        )
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(updated))
        }
    }

    fun setTaskEisenhowerQuad(task: TaskItem, quad: EisenhowerQuad?) {
        val updated = task.copy(eisenhowerQuad = quad, updatedAt = System.currentTimeMillis())
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(updated))
        }
    }

    fun addSubtask(taskId: String, title: String) {
        val clean = title.trim()
        if (clean.isEmpty()) return
        val existingCount = _uiState.value.tasks.firstOrNull { it.id == taskId }?.subtasks?.size ?: 0
        val item = SubtaskItem(
            id = UUID.randomUUID().toString(),
            taskId = taskId,
            title = clean,
            isDone = false,
            sortOrder = existingCount
        )
        viewModelScope.launch(safeHandler) {
            taskDao.upsertSubtask(SubtaskEntity.fromDomain(item))
        }
    }

    fun toggleSubtaskDone(subtask: SubtaskItem) {
        viewModelScope.launch(safeHandler) {
            taskDao.upsertSubtask(SubtaskEntity.fromDomain(subtask.copy(isDone = !subtask.isDone)))
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch(safeHandler) {
            taskDao.deleteTaskWithSubtasks(taskId)
            showToast(_uiState.value.resolvedLocale.tr("Đã xóa công việc.", "Deleted task."))
        }
    }

    fun startFocusOnTask(task: TaskItem) {
        val cur = _uiState.value
        val loc = cur.resolvedLocale
        if (cur.activeTimer != null) {
            _uiState.update { it.copy(currentTab = AppTab.FOCUS) }
            showToast(loc.tr("Đang có phiên tập trung chạy. Hãy dừng & lưu trước.", "A focus session is already running. Stop & save it first."))
            return
        }
        val nowEpoch = System.currentTimeMillis()
        val nowElapsed = SystemClock.elapsedRealtime()
        val currentBootCount = TimerAndSettingsStore.readDeviceBootCount(getApplication())
        val targetSecs = if (cur.pomodoroMode) {
            cur.pomodoroTargetMinutes.coerceIn(5, 120) * 60L
        } else {
            task.estimatedMinutes?.let { it.coerceIn(5, 240) * 60L }
        }
        val session = ActiveTimerSession(
            title = task.title,
            categoryKey = task.category.key,
            startedAtEpochMs = nowEpoch,
            startedElapsedRealtimeMs = nowElapsed,
            timezone = ZoneId.systemDefault().id,
            targetDurationSeconds = targetSecs,
            startedBootCount = currentBootCount,
            tagId = task.tagId,
            taskId = task.id
        )
        settingsStore.savePausedTimer(null, immediate = true)
        settingsStore.saveActiveTimer(session)
        settingsStore.saveTimerInputDraft(null, immediate = true)
        _timerTickState.value = TimerTickState()
        _uiState.update {
            it.copy(
                activeTimer = session,
                pausedTimer = null,
                timerInputTitle = task.title,
                timerInputCategoryKey = task.category.key,
                timerInputTagId = task.tagId,
                currentTab = AppTab.FOCUS
            )
        }
        refreshTimerTick()
        startTicker()
        recomputeStats(_uiState.value.records)
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(loc.tr("▶ Đã bắt đầu tập trung: ${task.title}.", "▶ Started focus on: ${task.title}."))
    }

    fun quickAddNaturalTask(rawInput: String) {
        val s = _uiState.value
        val loc = s.resolvedLocale
        val cleanRaw = rawInput.trim()
        if (cleanRaw.isEmpty()) {
            showToast(loc.tr("Hãy nhập nội dung công việc.", "Enter a task description."))
            return
        }
        val today = runCatching { LocalDate.parse(s.todayDateLocal) }.getOrElse { LocalDate.now() }
        val parsed = AiTodoEngine.parseNaturalTaskInput(
            rawInput = cleanRaw,
            today = today,
            tags = s.tags,
            rules = s.localRules
        ) ?: run {
            showToast(loc.tr("Không đọc được tên công việc.", "Could not recognize a task title."))
            return
        }
        val nowMs = System.currentTimeMillis()
        val matchedTag = parsed.tagId ?: TagRules.matchTitle(parsed.title, s.tags)?.id
        val newTask = TaskItem(
            id = UUID.randomUUID().toString(),
            title = parsed.title,
            category = parsed.category,
            tagId = matchedTag,
            priority = parsed.priority,
            estimatedMinutes = parsed.estimatedMinutes,
            dueDateLocal = parsed.dueDateLocal,
            dueTimeLocal = parsed.dueTimeLocal,
            status = if (parsed.dueDateLocal != null) TaskStatus.TODO else TaskStatus.INBOX,
            createdAt = nowMs,
            updatedAt = nowMs
        )
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(newTask))
            showToast(loc.tr("Đã thêm To-do: \"${newTask.title}\".", "Added task: \"${newTask.title}\"."))
        }
    }

    fun editTask(
        task: TaskItem,
        title: String,
        categoryKey: String,
        priority: TaskPriority,
        estimatedMinutes: Int?,
        dueDateLocal: String?,
        dueTimeLocal: String?,
        tagId: String?
    ) {
        val loc = _uiState.value.resolvedLocale
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) {
            showToast(loc.tr("Tên công việc không được để trống.", "Task title cannot be empty."))
            return
        }
        val cleanDate = dueDateLocal?.trim()?.takeIf { it.isNotEmpty() }
        val cleanTime = dueTimeLocal?.trim()?.takeIf { it.isNotEmpty() && cleanDate != null }
        val updated = task.copy(
            title = cleanTitle,
            category = TimeCategory.fromKeyOrDefault(categoryKey),
            priority = priority,
            estimatedMinutes = estimatedMinutes?.coerceIn(5, 480),
            dueDateLocal = cleanDate,
            dueTimeLocal = cleanTime,
            tagId = tagId,
            status = if (cleanDate != null && task.status == TaskStatus.INBOX) TaskStatus.TODO else task.status,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(updated))
            showToast(loc.tr("Đã cập nhật \"${updated.title}\".", "Updated \"${updated.title}\"."))
        }
    }

    fun postponeTask(task: TaskItem, plusDays: Long) {
        val baseDate = task.dueDateLocal?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?: runCatching { LocalDate.parse(_uiState.value.todayDateLocal) }.getOrElse { LocalDate.now() }
        val nextDate = baseDate.plusDays(plusDays.coerceAtLeast(1L)).toString()
        val nextPostponed = task.postponedCount + 1
        val updated = task.copy(
            dueDateLocal = nextDate,
            status = if (task.status == TaskStatus.INBOX) TaskStatus.TODO else task.status,
            postponedCount = nextPostponed,
            updatedAt = System.currentTimeMillis()
        )
        viewModelScope.launch(safeHandler) {
            taskDao.upsertTask(TaskEntity.fromDomain(updated))
            val loc = _uiState.value.resolvedLocale
            val extraHint = if (nextPostponed >= 2) {
                loc.tr(" · Đã hoãn $nextPostponed lần, cân nhắc chia nhỏ.", " · Deferred $nextPostponed times — consider breaking it down.")
            } else ""
            showToast(loc.tr("Đã hoãn \"${task.title}\" sang $nextDate$extraHint", "Postponed \"${task.title}\" to $nextDate$extraHint"))
        }
    }

    fun scheduleTaskOnCalendar(task: TaskItem, dateLocal: String? = null) {
        val targetDate = dateLocal ?: task.dueDateLocal ?: _uiState.value.todayDateLocal
        val mins = (task.estimatedMinutes ?: 30).coerceIn(15, 240)
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val nowMin = Instant.ofEpochMilli(nowMs).atZone(zone).let { it.hour * 60 + it.minute }
        val dayModel = ScheduleGridEngine.buildDayScheduleModel(
            date = runCatching { LocalDate.parse(targetDate) }.getOrElse { LocalDate.now(zone) },
            records = _uiState.value.records,
            activeTimer = _uiState.value.activeTimer,
            nowEpochMs = nowMs,
            zone = zone
        )
        val minStart = if (targetDate == _uiState.value.todayDateLocal) ((nowMin + 14) / 15) * 15 else 9 * 60
        val gap = dayModel.freeGaps.firstOrNull { (it.endMinute - maxOf(it.startMinute, minStart)) >= 15 }
        val startMin = gap?.let { maxOf(it.startMinute, minStart) } ?: 9 * 60
        val endMin = (startMin + mins).coerceAtMost(gap?.endMinute ?: (startMin + mins)).coerceAtLeast(startMin + 15)
        val sHm = TimeRange.formatHm(startMin.coerceIn(0, 1425))
        val eHm = if (endMin >= 1440) "23:59" else TimeRange.formatHm(endMin)
        val scheduledForm = ManualEntryState(
            categoryKey = task.category.key,
            dateLocal = targetDate,
            note = task.title,
            mode = ManualMode.RANGE,
            tagId = task.tagId,
            startText = sHm.filter(Char::isDigit),
            endText = eHm.filter(Char::isDigit),
            saveAsPlanned = true,
            taskId = task.id
        )
        _uiState.update { it.copy(manualEntry = scheduledForm) }
        syncManualDraftPersistence(scheduledForm, immediate = true)
    }

    /**
     * AI chỉ TẠO ĐỀ XUẤT chia nhỏ cần người dùng xác nhận, KHÔNG tự ý ghi subtask xuống DB.
     */
    fun breakDownTaskWithWally(task: TaskItem) {
        val s = _uiState.value
        val loc = s.resolvedLocale
        if (!s.aiReadPermissions.readTasks) {
            showToast(loc.tr("Quyền đọc Công việc & Inbox đang tắt trong Hồ sơ & Cài đặt.", "AI Tasks & Inbox permission is turned off in Settings."))
            return
        }
        val steps = Wally20Coordinator.proposeSubtasksOffline(task, loc)
        val proposal = AiTodoProposal(
            id = "prop_split_${task.id}_${System.currentTimeMillis()}",
            kind = AiTodoProposalKind.SPLIT_SUBTASKS,
            taskId = task.id,
            taskTitle = task.title,
            reasonVi = loc.tr(
                "Đề xuất chia \"${task.title}\" thành ${steps.size} bước dễ bắt đầu hơn",
                "Split \"${task.title}\" into ${steps.size} smaller steps to start smoothly"
            ),
            suggestedSubtasks = steps,
            categoryKey = task.category.key,
            needsConfirmation = true
        )
        val existing = s.todoAiReport
        val mergedProposals = listOf(proposal) + (existing?.proposals.orEmpty().filterNot { it.taskId == task.id && it.kind == AiTodoProposalKind.SPLIT_SUBTASKS })
        val nextReport = (existing ?: AiTodoAnalysisReport(
            generatedAtEpochMs = System.currentTimeMillis(),
            dateLocal = s.todayDateLocal,
            fromCloudAi = false,
            summaryVi = loc.tr(
                "Đã tạo đề xuất chia nhỏ cho \"${task.title}\" — hãy xem lại và bấm Áp dụng.",
                "Created subtask breakdown for \"${task.title}\" — review and tap Apply."
            ),
            orderedTaskIds = s.tasks.filter { !it.isDone }.map { it.id },
            risks = s.todoRiskAlerts,
            proposals = emptyList(),
            permissionsFingerprint = s.aiReadPermissions.fingerprint()
        )).copy(proposals = mergedProposals)
        settingsStore.saveTodoAiAnalysisJson(AiTodoEngine.serializeReport(nextReport))
        _uiState.update { it.copy(todoAiReport = nextReport) }
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(
            loc.tr(
                "✦ Wally đã tạo đề xuất chia nhỏ \"${task.title}\" — xem & bấm Áp dụng.",
                "✦ Wally drafted subtasks for \"${task.title}\" — review & tap Apply."
            )
        )
    }

    fun analyzeTodoPlanWithWally() {
        val s = _uiState.value
        val loc = s.resolvedLocale
        if (s.todoAiAnalyzing) return
        if (!s.aiReadPermissions.readTasks) {
            showToast(
                loc.tr(
                    "Hãy bật quyền AI đọc Công việc trong Hồ sơ & Cài đặt trước.",
                    "Enable AI Task read permission in Profile & Settings first."
                )
            )
            return
        }
        _uiState.update { it.copy(todoAiAnalyzing = true) }
        viewModelScope.launch(safeHandler) {
            try {
                val ai = settingsStore.loadAiPreferences()
                val outcome = com.timewallet.mvp.data.ai.WallyTodoAiPlanner.analyzeTodoPlan(
                    tasks = s.tasks,
                    records = s.records,
                    activeTimer = s.activeTimer,
                    todayLocal = s.todayDateLocal,
                    nowTime = LocalTime.now(),
                    zoneId = ZoneId.systemDefault(),
                    aiReadPermissions = s.aiReadPermissions,
                    optInEnabled = ai.optInEnabled,
                    baseUrl = ai.baseUrl,
                    apiKey = ai.apiKey,
                    modelName = ai.modelName,
                    trustedHost = ai.trustedHost,
                    tags = s.tags,
                    locale = loc
                )
                when (outcome) {
                    is com.timewallet.mvp.data.ai.WallyTodoAiPlanner.TodoPlanOutcome.CloudReady -> {
                        settingsStore.saveTodoAiAnalysisJson(AiTodoEngine.serializeReport(outcome.report))
                        _uiState.update {
                            it.copy(
                                todoAiAnalyzing = false,
                                todoAiReport = outcome.report,
                                todoRiskAlerts = outcome.report.risks
                            )
                        }
                        WallyActionController.notifyAllWidgets(getApplication())
                        showToast(
                            loc.tr(
                                "✦ Wally AI đã phân tích xong (${outcome.report.proposals.size} đề xuất chờ xác nhận).",
                                "✦ Wally AI analysis ready (${outcome.report.proposals.size} pending proposals)."
                            )
                        )
                    }
                    is com.timewallet.mvp.data.ai.WallyTodoAiPlanner.TodoPlanOutcome.OfflineFallback -> {
                        settingsStore.saveTodoAiAnalysisJson(AiTodoEngine.serializeReport(outcome.report))
                        _uiState.update {
                            it.copy(
                                todoAiAnalyzing = false,
                                todoAiReport = outcome.report,
                                todoRiskAlerts = outcome.report.risks
                            )
                        }
                        WallyActionController.notifyAllWidgets(getApplication())
                        showToast(
                            loc.tr(
                                "${outcome.reasonVi} Đã tạo gợi ý trên máy chờ xác nhận.",
                                "${outcome.reasonVi} Created local suggestions waiting for confirmation."
                            )
                        )
                    }
                    is com.timewallet.mvp.data.ai.WallyTodoAiPlanner.TodoPlanOutcome.Blocked -> {
                        _uiState.update { it.copy(todoAiAnalyzing = false) }
                        showToast(outcome.reasonVi)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(todoAiAnalyzing = false) }
                showToast(
                    loc.tr(
                        "Không thể phân tích AI To-do lúc này.",
                        "Unable to analyze To-dos with AI right now."
                    )
                )
            }
        }
    }

    fun applyTodoProposal(proposal: AiTodoProposal) {
        viewModelScope.launch(safeHandler) {
            val s = _uiState.value
            val loc = s.resolvedLocale
            val task = s.tasks.firstOrNull { it.id == proposal.taskId } ?: run {
                dismissTodoProposal(proposal.id)
                showToast(loc.tr("Công việc không còn tồn tại.", "Task no longer exists."))
                return@launch
            }
            val nowMs = System.currentTimeMillis()
            val zone = ZoneId.systemDefault()
            val appliedOk = when (proposal.kind) {
                AiTodoProposalKind.SPLIT_SUBTASKS -> {
                    val existingCount = task.subtasks.size
                    val subs = proposal.suggestedSubtasks.mapIndexed { idx, label ->
                        SubtaskItem(
                            id = UUID.randomUUID().toString(),
                            taskId = task.id,
                            title = label,
                            isDone = false,
                            sortOrder = existingCount + idx
                        )
                    }
                    if (subs.isNotEmpty()) {
                        taskDao.upsertSubtasks(subs.map(SubtaskEntity::fromDomain))
                    }
                    true
                }

                AiTodoProposalKind.PRIORITIZE_TODAY -> {
                    val updated = task.copy(
                        priority = proposal.suggestedPriority ?: TaskPriority.P1,
                        dueDateLocal = task.dueDateLocal ?: proposal.targetDateLocal ?: s.todayDateLocal,
                        status = if (task.status == TaskStatus.INBOX) TaskStatus.TODO else task.status,
                        updatedAt = nowMs
                    )
                    taskDao.upsertTask(TaskEntity.fromDomain(updated))
                    true
                }

                AiTodoProposalKind.POSTPONE_TO_TOMORROW -> {
                    val nextDate = proposal.targetDateLocal ?: LocalDate.parse(s.todayDateLocal).plusDays(1).toString()
                    val updated = task.copy(
                        dueDateLocal = nextDate,
                        postponedCount = task.postponedCount + 1,
                        status = if (task.status == TaskStatus.INBOX) TaskStatus.TODO else task.status,
                        updatedAt = nowMs
                    )
                    taskDao.upsertTask(TaskEntity.fromDomain(updated))
                    true
                }

                AiTodoProposalKind.SCHEDULE_INTO_GAP -> {
                    val targetDate = proposal.targetDateLocal ?: s.todayDateLocal
                    val startHm = proposal.startHm
                    val endHm = proposal.endHm
                    if (startHm.isNullOrBlank() || endHm.isNullOrBlank()) {
                        showToast(loc.tr("Đề xuất thiếu khung giờ — hãy xếp lịch thủ công.", "Proposal is missing a time window — please schedule manually."))
                        false
                    } else {
                        val range = LedgerValidator.parseTimeRangeToEpochMillis(targetDate, startHm, endHm, zone)
                        if (range == null || range.first <= nowMs) {
                            showToast(loc.tr("Khung giờ $startHm–$endHm đã qua hoặc không hợp lệ — hãy bấm Phân tích lại.", "Time slot $startHm–$endHm is past or invalid — please re-analyze."))
                            false
                        } else {
                            val mins = ((range.second - range.first) / 60_000L).toInt().coerceIn(1, 1440)
                            val input = BatchRecordInput(
                                source = "todo_ai_plan",
                                rawTitle = task.title,
                                rawCategory = task.category.key,
                                dateLocal = targetDate,
                                durationMinutes = mins,
                                startHm = startHm,
                                endHm = endHm,
                                convertFutureToPlanned = true,
                                idempotencyKey = "todo_plan_${proposal.id}",
                                tagId = task.tagId,
                                taskId = task.id
                            )
                            when (val commitRes = com.timewallet.mvp.data.local.BatchConfirm.run(
                                dao = ledgerDao,
                                inputs = listOf(input),
                                activeTimer = s.activeTimer,
                                readActiveTimer = { settingsStore.loadActiveTimer() },
                                nowEpochMs = nowMs,
                                zone = zone,
                                locale = loc
                            )) {
                                is com.timewallet.mvp.data.local.ConfirmResult.Committed -> {
                                    // Tuyệt đối giữ nguyên hạn gốc (dueDateLocal/dueTimeLocal) của công việc khi xếp lịch dự kiến;
                                    // chỉ nâng trạng thái Inbox -> TODO và cập nhật mốc chỉnh sửa.
                                    if (task.status == TaskStatus.INBOX) {
                                        taskDao.upsertTask(
                                            TaskEntity.fromDomain(
                                                task.copy(
                                                    status = TaskStatus.TODO,
                                                    updatedAt = nowMs
                                                )
                                            )
                                        )
                                    }
                                    true
                                }
                                is com.timewallet.mvp.data.local.ConfirmResult.Aborted -> {
                                    showToast(loc.tr("Khung giờ $startHm–$endHm vừa bị trùng: ${commitRes.message}", "Time slot $startHm–$endHm just conflicted: ${commitRes.message}"))
                                    false
                                }
                                is com.timewallet.mvp.data.local.ConfirmResult.Invalid -> {
                                    showToast(commitRes.message)
                                    false
                                }
                            }
                        }
                    }
                }
            }
            if (appliedOk) {
                val receipt = when (proposal.kind) {
                    AiTodoProposalKind.SCHEDULE_INTO_GAP -> loc.tr(
                        "✓ Bạn đã duyệt đề xuất → Đã xếp \"${task.title}\" vào Lịch dự kiến (${proposal.targetDateLocal ?: s.todayDateLocal} · ${proposal.startHm}–${proposal.endHm}). Thời gian Thực tế giữ nguyên 0p.",
                        "✓ Approved → Scheduled \"${task.title}\" as Planned (${proposal.targetDateLocal ?: s.todayDateLocal} · ${proposal.startHm}–${proposal.endHm}). Actual logged time remains 0m."
                    )
                    AiTodoProposalKind.PRIORITIZE_TODAY -> loc.tr(
                        "✓ Bạn đã duyệt đề xuất → Đưa \"${task.title}\" lên P1 hôm nay (không thay đổi lịch thực tế).",
                        "✓ Approved → Promoted \"${task.title}\" to P1 for today (actual schedule unchanged)."
                    )
                    AiTodoProposalKind.POSTPONE_TO_TOMORROW -> loc.tr(
                        "✓ Bạn đã duyệt đề xuất → Dời hạn \"${task.title}\" sang ${proposal.targetDateLocal ?: "ngày mai"}.",
                        "✓ Approved → Deferred \"${task.title}\" to ${proposal.targetDateLocal ?: "tomorrow"}."
                    )
                    AiTodoProposalKind.SPLIT_SUBTASKS -> loc.tr(
                        "✓ Bạn đã duyệt đề xuất → Đã tách ${proposal.suggestedSubtasks.size} bước con cho \"${task.title}\".",
                        "✓ Approved → Added ${proposal.suggestedSubtasks.size} subtasks for \"${task.title}\"."
                    )
                }
                _uiState.update { it.copy(lastTodoApprovalReceipt = receipt) }
                dismissTodoProposal(proposal.id, silent = true)
                showToast(
                    loc.tr(
                        "✓ Đã chấp thuận: ${proposal.kind.localizedLabel(loc)} cho \"${task.title}\".",
                        "✓ Applied ${proposal.kind.localizedLabel(loc)} for \"${task.title}\"."
                    )
                )
            }
        }
    }

    fun dismissTodoApprovalReceipt() {
        _uiState.update { it.copy(lastTodoApprovalReceipt = null) }
    }

    fun applyAllTodoProposals() {
        val props = _uiState.value.todoAiReport?.proposals.orEmpty().filter { it.conflictWarningVi == null }
        if (props.isEmpty()) {
            showToast(_uiState.value.resolvedLocale.tr("Không có đề xuất hợp lệ để áp dụng.", "No valid proposals to apply."))
            return
        }
        props.forEach { applyTodoProposal(it) }
    }

    fun dismissTodoProposal(proposalId: String, silent: Boolean = false) {
        val rep = _uiState.value.todoAiReport ?: return
        val remaining = rep.proposals.filterNot { it.id == proposalId }
        val nextRep = if (!rep.fromCloudAi && remaining.isEmpty()) null else rep.copy(proposals = remaining)
        settingsStore.saveTodoAiAnalysisJson(nextRep?.let(AiTodoEngine::serializeReport))
        _uiState.update { it.copy(todoAiReport = nextRep) }
        WallyActionController.notifyAllWidgets(getApplication())
        if (!silent) showToast(_uiState.value.resolvedLocale.tr("Đã bỏ qua đề xuất.", "Dismissed proposal."))
    }

    fun setFloatingAssistantEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        val loc = _uiState.value.resolvedLocale
        if (enabled && !android.provider.Settings.canDrawOverlays(ctx)) {
            showToast(loc.tr("Hãy cấp quyền \"Hiển thị trên ứng dụng khác\" cho Time Wallet trước.", "Grant \"Display over other apps\" permission to Time Wallet first."))
            return
        }
        val prev = settingsStore.loadFloatingAssistantPrefs()
        settingsStore.saveFloatingAssistantPrefs(prev.copy(enabled = enabled), immediate = true)
        _uiState.update { it.copy(floatingAssistantEnabled = enabled) }
        if (enabled) {
            runCatching { WallyFloatingService.start(ctx) }
            showToast(loc.tr("Đã bật Trợ lý nổi Wally (chạm để chat · nhấn giữ mở bảng nhanh).", "Enabled Wally Floating Assistant (tap to chat · long-press for quick panel)."))
        } else {
            runCatching { WallyFloatingService.stop(ctx) }
            showToast(loc.tr("Đã tắt Trợ lý nổi Wally.", "Turned off Wally Floating Assistant."))
        }
    }

    fun requestWallyReplanInbox() {
        val s = _uiState.value
        val loc = s.resolvedLocale
        if (!s.aiReadPermissions.readTasks) {
            val msg = loc.tr(
                "Quyền đọc Công việc & Inbox đang tắt — bật lại trong Cài đặt để Wally gợi ý xếp lịch Inbox.",
                "AI Tasks & Inbox permission is turned off — enable it in Settings for Inbox scheduling suggestions."
            )
            showToast(msg)
            _uiState.update {
                it.copy(
                    proposals = emptyList(),
                    showWallyOverlay = true,
                    wallyOverlayHint = msg
                )
            }
            return
        }
        val zone = ZoneId.systemDefault()
        val nowMs = System.currentTimeMillis()
        val drafts = Wally20Coordinator.buildInboxReplanDrafts(
            tasks = s.tasks,
            records = s.records,
            todayLocal = s.todayDateLocal,
            nowEpochMs = nowMs,
            zone = zone,
            locale = loc
        )
        if (drafts.isEmpty()) {
            showToast(loc.tr("Không còn việc Inbox chưa xếp lịch hoặc không có khoảng trống phù hợp hôm nay.", "No unscheduled Inbox tasks or matching free slots left today."))
            return
        }
        _uiState.update {
            it.copy(
                proposals = drafts,
                showWallyOverlay = true,
                wallyOverlayHint = loc.tr(
                    "Wally đã gợi ý khung giờ cho ${drafts.size} việc từ Inbox — bấm ✓ để xác nhận lên lịch.",
                    "Wally suggested time slots for ${drafts.size} Inbox tasks — tap ✓ to confirm and schedule."
                )
            )
        }
    }

    fun createHabit(
        title: String,
        categoryKey: String = TimeCategory.LEARN.key,
        tagId: String? = null,
        frequency: HabitFrequency = HabitFrequency.DAILY,
        minSessionMinutes: Int = 15
    ) {
        val loc = _uiState.value.resolvedLocale
        val clean = title.trim()
        if (clean.isEmpty()) {
            showToast(loc.tr("Hãy nhập tên thói quen.", "Enter a habit title."))
            return
        }
        val nowMs = System.currentTimeMillis()
        val habit = Habit(
            id = UUID.randomUUID().toString(),
            title = clean,
            tagId = tagId,
            category = TimeCategory.fromKeyOrDefault(categoryKey),
            frequency = frequency,
            minSessionMinutes = minSessionMinutes.coerceIn(1, 240),
            createdAt = nowMs,
            updatedAt = nowMs
        )
        viewModelScope.launch(safeHandler) {
            habitDao.upsertHabit(HabitEntity.fromDomain(habit))
            showToast(loc.tr("Đã thêm thói quen \"${clean}\".", "Added habit \"${clean}\"."))
        }
    }

    fun toggleHabitForDate(habit: Habit, dateLocal: String = _uiState.value.todayDateLocal) {
        val s = _uiState.value
        val existingLog = s.habitLogs.firstOrNull { it.habitId == habit.id && it.dateLocal == dateLocal }
        val nextDone = !(existingLog?.completed ?: false)
        val nowMs = System.currentTimeMillis()
        val updatedLog = HabitLog(
            id = existingLog?.id ?: UUID.randomUUID().toString(),
            habitId = habit.id,
            dateLocal = dateLocal,
            completed = nextDone,
            linkedLedgerId = existingLog?.linkedLedgerId,
            updatedAt = nowMs
        )
        viewModelScope.launch(safeHandler) {
            habitDao.upsertLog(HabitLogEntity.fromDomain(updatedLog))
        }
    }

    fun submitQuickCapture(rawInput: String, preferredKind: CaptureIntentKind? = null) {
        val s = _uiState.value
        val loc = s.resolvedLocale
        val cleanInput = rawInput.trim()
        if (cleanInput.isEmpty()) {
            showToast(loc.tr("Hãy nhập nội dung cần ghi hoặc việc cần làm.", "Enter something to log or a task to add."))
            return
        }
        val parsed = TaskHabitEngine.parseQuickCaptureInput(
            rawInput = cleanInput,
            preferredKind = preferredKind,
            tags = s.tags,
            rules = s.localRules
        )
        when (parsed.kind) {
            CaptureIntentKind.TASK_INBOX -> {
                createTask(
                    title = parsed.cleanTitle,
                    categoryKey = parsed.category.key,
                    priority = parsed.priority,
                    estimatedMinutes = parsed.durationMinutes ?: 30,
                    tagId = parsed.tagId
                )
                _uiState.update { it.copy(showQuickCaptureDialog = false) }
            }
            CaptureIntentKind.TIMED_EVENT -> {
                val mins = parsed.durationMinutes ?: 30
                val form = ManualEntryState(
                    categoryKey = parsed.category.key,
                    dateLocal = s.todayDateLocal,
                    note = parsed.cleanTitle,
                    mode = ManualMode.RANGE,
                    tagId = parsed.tagId,
                    startText = parsed.startHm?.filter(Char::isDigit).orEmpty(),
                    endText = parsed.endHm?.filter(Char::isDigit).orEmpty(),
                    hoursText = (mins / 60).takeIf { it > 0 }?.toString().orEmpty(),
                    minutesText = (mins % 60).toString(),
                    isMarkedWaste = parsed.markWaste
                )
                _uiState.update { it.copy(showQuickCaptureDialog = false, manualEntry = form) }
            }
            CaptureIntentKind.DURATION_ONLY -> {
                val mins = parsed.durationMinutes ?: 30
                val form = ManualEntryState(
                    categoryKey = parsed.category.key,
                    dateLocal = s.todayDateLocal,
                    note = parsed.cleanTitle,
                    mode = ManualMode.DURATION,
                    tagId = parsed.tagId,
                    hoursText = (mins / 60).takeIf { it > 0 }?.toString().orEmpty(),
                    minutesText = (mins % 60).toString(),
                    isMarkedWaste = parsed.markWaste
                )
                _uiState.update { it.copy(showQuickCaptureDialog = false, manualEntry = form) }
            }
        }
    }

    fun setPomodoroMode(enabled: Boolean, targetMinutes: Int = _uiState.value.pomodoroTargetMinutes) {
        val clamped = targetMinutes.coerceIn(5, 120)
        _uiState.update { it.copy(pomodoroMode = enabled, pomodoroTargetMinutes = clamped) }
    }

    fun updateCustomizationSettings(transform: (CustomizationSettings) -> CustomizationSettings) {
        val next = transform(_uiState.value.customization)
        settingsStore.saveCustomizationSettings(next, immediate = true)
        _uiState.update { it.copy(customization = next) }
        showToast(_uiState.value.resolvedLocale.tr("Đã cập nhật tùy chỉnh giao diện.", "Updated display customization."))
    }

    fun updateAiReadPermissions(transform: (AiReadPermissions) -> AiReadPermissions) {
        val next = transform(_uiState.value.aiReadPermissions)
        wallyIntelligence.onPermissionsChanged(next)
        settingsStore.saveAiReadPermissions(next, immediate = true)
        if (!next.readLedger) {
            settingsStore.savePendingTagAssignments(emptyList(), immediate = true)
            settingsStore.saveChatConversationSnapshot(null, immediate = true)
        } else {
            persistSharedConversationSnapshot(_uiState.value.copy(aiReadPermissions = next))
        }
        _uiState.update {
            it.copy(
                aiReadPermissions = next,
                pendingTagAssignments = if (next.readLedger) it.pendingTagAssignments else emptyList()
            )
        }
        WallyActionController.notifyAllWidgets(getApplication())
        showToast(_uiState.value.resolvedLocale.tr("Đã cập nhật quyền đọc dữ liệu cho AI.", "Updated AI data access permissions."))
    }

    fun addLocalCategoryRule(keyword: String, categoryKey: String, tagId: String? = null, markWaste: Boolean = false) {
        val loc = _uiState.value.resolvedLocale
        val cleanKw = keyword.trim()
        if (cleanKw.isEmpty()) {
            showToast(loc.tr("Từ khóa quy tắc không được rỗng.", "Rule keyword cannot be empty."))
            return
        }
        val rule = LocalCategoryRule(
            id = UUID.randomUUID().toString(),
            keyword = cleanKw,
            category = TimeCategory.fromKeyOrDefault(categoryKey),
            tagId = tagId,
            markWasteByDefault = markWaste
        )
        val next = _uiState.value.localRules + rule
        settingsStore.saveLocalRules(next, immediate = true)
        _uiState.update { it.copy(localRules = next) }
        showToast(loc.tr("Đã lưu quy tắc tự động phân loại \"$cleanKw\".", "Saved auto-classification rule \"$cleanKw\"."))
    }

    fun deleteLocalCategoryRule(ruleId: String) {
        val next = _uiState.value.localRules.filterNot { it.id == ruleId }
        settingsStore.saveLocalRules(next, immediate = true)
        _uiState.update { it.copy(localRules = next) }
    }

    fun prepareExportDailyMarkdown() {
        val s = _uiState.value
        val md = Wally20Coordinator.exportDailyMarkdown(
            dateLocal = s.todayDateLocal,
            records = s.records,
            tasks = s.tasks,
            habits = s.habits,
            habitLogs = s.habitLogs,
            dailyReviews = s.dailyReviews,
            weeklyEfficiency = s.weeklyEfficiency,
            zone = ZoneId.systemDefault(),
            locale = s.resolvedLocale
        )
        _uiState.update { it.copy(exportedMarkdownContent = md) }
    }

    fun closeExportMarkdownDialog() {
        _uiState.update { it.copy(exportedMarkdownContent = null) }
    }

    fun openAppUpdateDialog() = appUpdater.openDialog()
    fun dismissAppUpdateDialog() = appUpdater.dismissDialog()
    fun checkForAppUpdates(manual: Boolean = true) = appUpdater.checkForUpdate(manual)
    fun downloadAndVerifyUpdate() = appUpdater.downloadAndVerify()
    fun launchVerifiedInstaller() = appUpdater.launchVerifiedInstaller()
    fun skipAvailableAppUpdate() = appUpdater.skipAvailableCandidate()
    fun setAutoUpdateCheckEnabled(enabled: Boolean) = appUpdater.setAutoCheckEnabled(enabled)
    fun setUpdateCheckInterval(interval: com.timewallet.mvp.domain.usecase.UpdateCheckInterval) = appUpdater.setCheckInterval(interval)
    fun checkUpdatesOnForeground() = appUpdater.checkOnStartupIfDue()
    fun consumePendingApkInstall() = appUpdater.consumePendingInstall()
}
