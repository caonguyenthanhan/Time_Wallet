package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.CustomizationSettings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import com.timewallet.mvp.domain.model.EisenhowerQuad
import com.timewallet.mvp.domain.model.GoalGroupState
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.Habit
import com.timewallet.mvp.domain.model.HabitFrequency
import com.timewallet.mvp.domain.model.HabitLog
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.SubtaskItem
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TaskPriority
import com.timewallet.mvp.domain.model.TaskStatus
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.usecase.AiTodoAnalysisReport
import com.timewallet.mvp.domain.usecase.AiTodoProposal
import com.timewallet.mvp.domain.usecase.GoalDisplayMath
import com.timewallet.mvp.domain.usecase.GoalRules
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.domain.usecase.TaskHabitEngine
import com.timewallet.mvp.domain.usecase.TaskSmartFilter
import com.timewallet.mvp.domain.usecase.TodoRiskAlert
import com.timewallet.mvp.domain.usecase.TodoRiskKind
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletBg
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDangerBg
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletDivider
import com.timewallet.mvp.ui.theme.WalletInfoBg
import com.timewallet.mvp.ui.theme.WalletInfoText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletMint
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMintDark
import com.timewallet.mvp.ui.theme.WalletMintSoft
import com.timewallet.mvp.ui.theme.WalletMintTint
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke
import com.timewallet.mvp.ui.theme.WalletUntrackedBar
import com.timewallet.mvp.ui.theme.WalletWarningBg
import com.timewallet.mvp.ui.theme.WalletWarningBorder
import com.timewallet.mvp.ui.theme.WalletWarningText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private enum class TasksHubSection(val labelVi: String, val labelEn: String) {
    TASKS("Công việc", "Tasks"),
    HABITS("Thói quen", "Habits"),
    GOALS("Mục tiêu", "Goals"),
    KANBAN("Kanban", "Board"),
    EISENHOWER("Ma trận", "Matrix");

    fun localizedLabel(locale: AppLocale): String = locale.tr(labelVi, labelEn)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TasksHabitsScreen(
    todayDateLocal: String,
    tasks: List<TaskItem>,
    taskFilter: TaskSmartFilter,
    onSelectTaskFilter: (TaskSmartFilter) -> Unit,
    habits: List<Habit>,
    habitLogs: List<HabitLog>,
    records: List<LedgerRecord>,
    tags: List<Tag>,
    unifiedGoals: List<GoalRules.Summary>,
    customization: CustomizationSettings,
    onCreateTask: (title: String, categoryKey: String, priority: TaskPriority, estimatedMinutes: Int?, dueDateLocal: String?, tagId: String?, quad: EisenhowerQuad?, subtasksRaw: List<String>) -> Unit,
    onToggleTaskDone: (TaskItem) -> Unit,
    onUpdateTaskStatus: (TaskItem, TaskStatus) -> Unit,
    onSetTaskEisenhower: (TaskItem, EisenhowerQuad?) -> Unit,
    onAddSubtask: (taskId: String, title: String) -> Unit,
    onToggleSubtaskDone: (SubtaskItem) -> Unit,
    onDeleteTask: (String) -> Unit,
    onStartFocusOnTask: (TaskItem) -> Unit,
    onScheduleTaskOnCalendar: (TaskItem) -> Unit,
    onBreakDownTaskWithWally: (TaskItem) -> Unit,
    onRequestWallyReplanInbox: () -> Unit,
    onCreateHabit: (title: String, categoryKey: String, tagId: String?, frequency: HabitFrequency, minSessionMinutes: Int) -> Unit,
    onToggleHabitForToday: (Habit) -> Unit,
    onOpenGoalEditor: (groupId: String?) -> Unit,
    onPauseGoal: (String) -> Unit,
    onResumeGoal: (String) -> Unit,
    onEndGoal: (String) -> Unit,
    onOpenCustomization: () -> Unit,
    todoRiskAlerts: List<TodoRiskAlert> = emptyList(),
    todoAiReport: AiTodoAnalysisReport? = null,
    todoAiAnalyzing: Boolean = false,
    lastTodoApprovalReceipt: String? = null,
    onQuickAddNaturalTask: (String) -> Unit = {},
    onEditTask: (TaskItem, String, String, TaskPriority, Int?, String?, String?, String?) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onPostponeTask: (TaskItem, Long) -> Unit = { _, _ -> },
    onAnalyzeTodoPlanWithWally: () -> Unit = {},
    onApplyTodoProposal: (AiTodoProposal) -> Unit = {},
    onApplyAllTodoProposals: () -> Unit = {},
    onDismissTodoProposal: (String) -> Unit = {},
    onDismissTodoApprovalReceipt: () -> Unit = {}
) {
    val appLocale = LocalAppLocale.current
    val visibleSections = remember(customization.enableHabits, customization.enableKanban, customization.enableEisenhower) {
        buildList {
            add(TasksHubSection.TASKS)
            if (customization.enableHabits) add(TasksHubSection.HABITS)
            add(TasksHubSection.GOALS)
            if (customization.enableKanban) add(TasksHubSection.KANBAN)
            if (customization.enableEisenhower) add(TasksHubSection.EISENHOWER)
        }
    }
    var selectedSection by rememberSaveable { mutableStateOf(TasksHubSection.TASKS) }
    val activeSection = if (selectedSection in visibleSections) selectedSection else TasksHubSection.TASKS

    var showCreateTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var taskPendingDelete by remember { mutableStateOf<TaskItem?>(null) }
    var naturalTodoText by remember { mutableStateOf("") }
    var showCreateHabitDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Thanh chuyển phân hệ + nút "+ Việc/Thói quen/Mục tiêu" vừa 1 hàng gọn kể cả 320dp (không đẩy Mục tiêu xuống hàng cô lập)
        val narrowScreen = LocalConfiguration.current.screenWidthDp <= 360
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(if (narrowScreen) 4.dp else 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                visibleSections.forEach { sec ->
                    val isSel = activeSection == sec
                    val secLabel = sec.localizedLabel(appLocale)
                    WalletPill(
                        onClickLabel = secLabel,
                        containerColor = if (isSel) WalletMintDark else WalletCardBg,
                        borderColor = if (isSel) WalletMintDark else WalletStroke,
                        selected = isSel,
                        role = Role.Tab,
                        contentPadding = PaddingValues(horizontal = if (narrowScreen) 8.dp else 11.dp, vertical = 6.dp),
                        onClick = { selectedSection = sec }
                    ) {
                        Text(
                            text = secLabel,
                            fontSize = if (narrowScreen) 10.5.sp else 11.5.sp,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isSel) Color.White else WalletMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            WalletPill(
                onClickLabel = tr("Thêm mới", "Add new"),
                containerColor = WalletMintDark,
                contentPadding = PaddingValues(horizontal = if (narrowScreen) 8.dp else 11.dp, vertical = 6.dp),
                onClick = {
                    when (activeSection) {
                        TasksHubSection.GOALS -> onOpenGoalEditor(null)
                        TasksHubSection.HABITS -> showCreateHabitDialog = true
                        else -> showCreateTaskDialog = true
                    }
                }
            ) {
                Text(
                    text = when (activeSection) {
                        TasksHubSection.GOALS -> tr("+ Mục tiêu", "+ Goal")
                        TasksHubSection.HABITS -> tr("+ Thói quen", "+ Habit")
                        else -> tr("+ Việc", "+ Task")
                    },
                    fontSize = if (narrowScreen) 10.5.sp else 11.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        when (activeSection) {
            TasksHubSection.TASKS -> {
                val filteredTasks = remember(tasks, taskFilter, todayDateLocal) {
                    TaskHabitEngine.filterTasks(tasks, taskFilter, todayDateLocal)
                }
                val inboxCount = remember(tasks) { tasks.count { it.status == TaskStatus.INBOX && !it.isDone } }
                val risksByTaskId = remember(todoRiskAlerts) { todoRiskAlerts.groupBy { it.taskId } }
                val hasActiveProposals = todoAiReport != null && todoAiReport.proposals.isNotEmpty()
                val hasAiSummary = todoAiReport != null && (todoAiReport.summaryVi.isNotBlank() || todoAiReport.proposals.isNotEmpty())
                var aiPanelExpanded by rememberSaveable { mutableStateOf(false) }

                // Chỉ tự bung bảng AI To-do khi vừa tạo gợi ý mới có đề xuất; xử lý xong tự thu gọn để ưu tiên danh sách việc
                LaunchedEffect(todoAiReport?.generatedAtEpochMs, todoAiReport?.proposals?.size) {
                    aiPanelExpanded = hasActiveProposals
                }

                // 1. Ô nhập nhanh 1 hàng gọn nổi trên nền trung tính (không viền lồng viền) + nút Wally nổi bật
                val quickTaskFocusRequester = remember { FocusRequester() }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = WalletCardBg,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = naturalTodoText,
                            onValueChange = { naturalTodoText = it },
                            placeholder = {
                                Text(
                                    text = tr("Thêm nhanh (vd 15h mai 45p P1)", "Quick add (e.g. 3pm tomorrow 45m P1)"),
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(13.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = WalletCardBg,
                                unfocusedContainerColor = WalletSoftNeutral,
                                focusedBorderColor = WalletMint,
                                unfocusedBorderColor = Color.Transparent
                            ),
                            trailingIcon = {
                                val hasInput = naturalTodoText.isNotBlank()
                                Box(
                                    modifier = Modifier
                                        .padding(end = 4.dp)
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(if (hasInput) WalletMint else WalletMintSoft)
                                        .walletClickable(
                                            onClickLabel = if (hasInput) tr("Thêm công việc nhanh", "Quick add task") else tr("Bắt đầu nhập công việc", "Start typing task")
                                        ) {
                                            val clean = naturalTodoText.trim()
                                            if (clean.isNotEmpty()) {
                                                onQuickAddNaturalTask(clean)
                                                naturalTodoText = ""
                                            } else {
                                                runCatching { quickTaskFocusRequester.requestFocus() }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+",
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (hasInput) Color.White else WalletMintAccent
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(quickTaskFocusRequester)
                        )
                        WalletPill(
                            onClickLabel = tr("Wally phân tích To-do & xếp lịch", "Wally analyze tasks & schedule"),
                            containerColor = WalletMintSoft,
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            onClick = { if (!todoAiAnalyzing) onAnalyzeTodoPlanWithWally() }
                        ) {
                            Text(
                                text = if (todoAiAnalyzing) tr("Đang...", "Working...") else "✦ Wally",
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = WalletMintAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // 2. Hàng lọc 1 dòng có gợi ý cuộn ngang rõ ràng ngay trước danh sách việc
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TaskSmartFilter.entries.forEach { f ->
                            val isSel = f == taskFilter
                            val fLabel = f.localizedLabel(appLocale)
                            WalletPill(
                                onClickLabel = tr("Lọc $fLabel", "Filter $fLabel"),
                                containerColor = if (isSel) WalletMintSoft else WalletCardBg,
                                selected = isSel,
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp),
                                onClick = { onSelectTaskFilter(f) }
                            ) {
                                Text(
                                    text = fLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) WalletMintAccent else WalletMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                    Text(
                        text = "›",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletMuted.copy(alpha = 0.7f),
                        modifier = Modifier.padding(end = 2.dp)
                    )
                }

                // 3. Dải tóm tắt gọn (1 dòng) cho Cảnh báo / Đề xuất AI / Inbox; phân biệt rõ Quá hạn vs Gần hạn
                val hasSummaryBanner = todoRiskAlerts.isNotEmpty() || hasAiSummary || inboxCount > 0
                if (hasSummaryBanner && !aiPanelExpanded) {
                    val bannerState = buildTodoSummaryBannerState(
                        todoRiskAlerts = todoRiskAlerts,
                        proposalCount = if (hasActiveProposals) todoAiReport!!.proposals.size else 0,
                        inboxCount = inboxCount,
                        locale = appLocale
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                when {
                                    bannerState.hasOverdue && !hasActiveProposals -> WalletDangerBg
                                    bannerState.hasHighSeverity && !hasActiveProposals -> WalletWarningBg
                                    else -> WalletSoftNeutral
                                }
                            )
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = bannerState.label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (bannerState.hasOverdue && !hasActiveProposals) WalletDangerText else WalletInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (hasAiSummary || todoRiskAlerts.isNotEmpty()) {
                            WalletPill(
                                onClickLabel = tr("Xem chi tiết gợi ý và lưu ý To-do", "View task tips and alerts"),
                                containerColor = WalletCardBg,
                                borderColor = WalletStroke,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                                onClick = { aiPanelExpanded = true }
                            ) {
                                Text(tr("Xem", "View"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WalletMintAccent)
                            }
                        }
                        if (inboxCount > 0 && !hasActiveProposals) {
                            WalletPill(
                                onClickLabel = tr("Wally gợi ý xếp lịch Inbox", "Wally schedule Inbox tasks"),
                                containerColor = WalletMintDark,
                                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 3.dp),
                                onClick = onRequestWallyReplanInbox
                            ) {
                                Text(tr("✦ Xếp lịch", "✦ Schedule"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                    }
                }

                // Khung chi tiết AI & Cảnh báo chỉ mở khi đang xử lý đề xuất hoặc người dùng chạm "Xem"
                if (aiPanelExpanded && (todoRiskAlerts.isNotEmpty() || hasAiSummary)) {
                    SoftCard(padding = 10.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = when {
                                        todoAiReport?.fromCloudAi == true -> tr("✦ AI đề xuất · Chờ bạn duyệt", "✦ AI proposals · Needs approval")
                                        hasAiSummary -> tr("⚡ Gợi ý trên máy · Chờ bạn duyệt", "⚡ On-device tips · Needs approval")
                                        else -> tr("⚠ Lưu ý khối lượng & hạn", "⚠ Workload & deadline alerts")
                                    },
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WalletMintAccent,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    if (todoAiReport != null && todoAiReport.proposals.size > 1) {
                                        WalletPill(
                                            onClickLabel = tr("Áp dụng tất cả đề xuất hợp lệ", "Apply all valid proposals"),
                                            containerColor = WalletMintDark,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                            onClick = onApplyAllTodoProposals
                                        ) {
                                            Text(tr("✓ Áp dụng hết", "✓ Apply all"), fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                    }
                                    WalletPill(
                                        onClickLabel = tr("Thu gọn gợi ý", "Collapse suggestions"),
                                        containerColor = WalletBg,
                                        borderColor = WalletStroke,
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 3.dp),
                                        onClick = { aiPanelExpanded = false }
                                    ) {
                                        Text(tr("Thu gọn", "Hide"), fontSize = 10.5.sp, color = WalletMuted)
                                    }
                                }
                            }
                            if (todoRiskAlerts.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                    todoRiskAlerts.take(3).forEach { alert ->
                                        Text(
                                            text = "• ${alert.taskTitle}: ${alert.detailVi}",
                                            fontSize = 11.5.sp,
                                            color = if (alert.severityHigh) WalletDangerText else WalletWarningText
                                        )
                                    }
                                }
                            }
                            if (todoAiReport != null && todoAiReport.summaryVi.isNotBlank()) {
                                Text(
                                    text = todoAiReport.summaryVi,
                                    fontSize = 11.5.sp,
                                    color = WalletInk
                                )
                            }
                            todoAiReport?.proposals?.forEach { prop ->
                                val isCloudSource = todoAiReport.fromCloudAi
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(WalletMintTint)
                                        .border(
                                            1.25.dp,
                                            when {
                                                prop.conflictWarningVi != null -> WalletDangerText
                                                prop.deadlineWarningVi != null -> WalletWarningBorder
                                                else -> WalletMintAccent.copy(alpha = 0.45f)
                                            },
                                            RoundedCornerShape(10.dp)
                                        )
                                        .padding(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${prop.kind.localizedLabel(appLocale)}: ${prop.taskTitle}",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WalletInk,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = if (isCloudSource) tr("AI · Chờ duyệt", "AI · Pending") else tr("Gợi ý máy · Chờ duyệt", "Local tip · Pending"),
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = WalletMintAccent,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(WalletMintSoft)
                                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                                        )
                                    }
                                    val propTag = (prop.tagId ?: tasks.firstOrNull { it.id == prop.taskId }?.tagId)?.let { id ->
                                        tags.firstOrNull { !it.isArchived && it.id == id }
                                    }
                                    val timeHint = if (!prop.startHm.isNullOrBlank() && !prop.endHm.isNullOrBlank()) {
                                        " (${prop.targetDateLocal ?: todayDateLocal} · ${prop.startHm}–${prop.endHm})"
                                    } else if (!prop.targetDateLocal.isNullOrBlank()) {
                                        " → ${prop.targetDateLocal}"
                                    } else ""
                                    Text(
                                        text = buildString {
                                            if (propTag != null) append("🏷 ${propTag.name} · ")
                                            append(prop.reasonVi)
                                            append(timeHint)
                                        },
                                        fontSize = 11.sp,
                                        color = WalletMuted
                                    )
                                    if (!prop.deadlineWarningVi.isNullOrBlank()) {
                                        Text(
                                            text = "⏰ ${prop.deadlineWarningVi}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WalletWarningText
                                        )
                                    }
                                    if (!prop.conflictWarningVi.isNullOrBlank()) {
                                        Text(
                                            text = "⚠ ${prop.conflictWarningVi}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WalletDangerText
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        WalletPill(
                                            onClickLabel = tr("Xác nhận áp dụng ${prop.taskTitle}", "Confirm applying ${prop.taskTitle}"),
                                            containerColor = WalletMintDark,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            onClick = { onApplyTodoProposal(prop) }
                                        ) {
                                            Text(tr("✓ Áp dụng", "✓ Apply"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                        }
                                        WalletPill(
                                            onClickLabel = tr("Bỏ qua đề xuất ${prop.taskTitle}", "Dismiss ${prop.taskTitle} proposal"),
                                            containerColor = WalletCardBg,
                                            borderColor = WalletStroke,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                            onClick = { onDismissTodoProposal(prop.id) }
                                        ) {
                                            Text(tr("Bỏ qua", "Dismiss"), fontSize = 11.sp, color = WalletMuted)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Thông báo xác nhận duyệt được báo qua Toast gọn ở đáy màn hình để tránh lặp biên nhận xanh.
                @Suppress("UNUSED_EXPRESSION")
                lastTodoApprovalReceipt
                @Suppress("UNUSED_EXPRESSION")
                onDismissTodoApprovalReceipt

                // 4. Danh sách công việc làm trọng tâm chính của màn hình
                if (filteredTasks.isEmpty()) {
                    SoftCard {
                        EmptyState(
                            glyph = WalletGlyph.CONFIRM,
                            title = if (taskFilter == TaskSmartFilter.ALL_OPEN) {
                                tr("Chưa có công việc nào", "No tasks yet")
                            } else {
                                tr("Không có việc nào khớp bộ lọc \"${taskFilter.localizedLabel(appLocale)}\"", "No tasks match \"${taskFilter.localizedLabel(appLocale)}\"")
                            },
                            hint = if (taskFilter == TaskSmartFilter.ALL_OPEN) {
                                tr("Bấm '+ Việc' ở góc trên hoặc nhập nhanh phía trên.", "Tap '+ Task' above or use quick add.")
                            } else {
                                tr("Thử chọn mục \"Chưa xong\" hoặc bấm '+ Việc' để thêm công việc mới.", "Try 'Open' or tap '+ Task' to add a new task.")
                            },
                            actionLabel = if (taskFilter == TaskSmartFilter.ALL_OPEN) tr("+ Việc", "+ Task") else tr("Xem Chưa xong", "Show Open"),
                            onAction = {
                                if (taskFilter == TaskSmartFilter.ALL_OPEN) showCreateTaskDialog = true
                                else onSelectTaskFilter(TaskSmartFilter.ALL_OPEN)
                            }
                        )
                    }
                } else {
                    val nowEvalMs = remember(records, tasks) { System.currentTimeMillis() }
                    val firstOpenIndex = remember(filteredTasks) { filteredTasks.indexOfFirst { !it.isDone } }
                    filteredTasks.forEachIndexed { idx, task ->
                        val linkedPlanned = records
                            .filter {
                                !it.isCancelled &&
                                    it.taskId == task.id &&
                                    it.resolveLayerAt(nowEvalMs, todayDateLocal) == TimeLayer.PLANNED &&
                                    it.hasTimeBounds
                            }
                            .minByOrNull { it.startedAt ?: Long.MAX_VALUE }
                        TaskCard(
                            task = task,
                            isPriorityFocus = idx == firstOpenIndex,
                            loggedSeconds = TaskHabitEngine.computeTaskLoggedSeconds(task.id, records),
                            plannedRecord = linkedPlanned,
                            riskAlerts = risksByTaskId[task.id].orEmpty(),
                            onToggleDone = { onToggleTaskDone(task) },
                            onToggleSubtask = onToggleSubtaskDone,
                            onAddSubtask = { subTitle -> onAddSubtask(task.id, subTitle) },
                            onStartFocus = { onStartFocusOnTask(task) },
                            onSchedule = { onScheduleTaskOnCalendar(task) },
                            onBreakDown = { onBreakDownTaskWithWally(task) },
                            onEdit = { editingTask = task },
                            onPostpone = { plusDays -> onPostponeTask(task, plusDays) },
                            onDelete = { taskPendingDelete = task }
                        )
                    }
                }
            }

            TasksHubSection.HABITS -> {
                val todayDate = remember(todayDateLocal) { runCatching { LocalDate.parse(todayDateLocal) }.getOrDefault(LocalDate.now()) }
                val habitWeekdays = remember(todayDate, appLocale) {
                    (6 downTo 0).map { offset ->
                        AppTimeFormat.shortWeekday(todayDate.minusDays(offset.toLong()), appLocale)
                    }
                }
                val minSfx = AppTimeFormat.minuteSuffix(appLocale)
                if (habits.isEmpty()) {
                    SoftCard {
                        EmptyState(
                            glyph = WalletGlyph.GOAL,
                            title = tr("Chưa có thói quen nào", "No habits yet"),
                            hint = tr(
                                "Gắn Tag để Wally tự đánh dấu hoàn thành mỗi khi bạn đo đồng hồ hoặc ghi Sổ cái!",
                                "Link a Tag so Wally checks off this habit whenever you timer-track or log it!"
                            ),
                            actionLabel = tr("+ Tạo thói quen", "+ Add habit"),
                            onAction = { showCreateHabitDialog = true }
                        )
                    }
                } else {
                    val doneTodayCount = habits.count {
                        TaskHabitEngine.isHabitCompletedOnDate(it, todayDateLocal, habitLogs, records)
                    }
                    val totalStreakPoints = habits.sumOf { h ->
                        TaskHabitEngine.habitRecentDots(h, todayDateLocal, 7, habitLogs, records).count { it }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(WalletMintTint)
                            .border(1.dp, WalletStroke, RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                            Text(
                                text = tr("Hôm nay: $doneTodayCount/${habits.size} thói quen", "Today: $doneTodayCount/${habits.size} habits"),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WalletInk
                            )
                            Text(
                                text = tr("Tích lũy 7 ngày: $totalStreakPoints lượt hoàn thành", "7-day total: $totalStreakPoints completions"),
                                fontSize = 11.sp,
                                color = WalletMuted
                            )
                        }
                        Text(
                            text = if (doneTodayCount == habits.size) tr("✓ Đạt đủ", "✓ All done") else tr("Đang theo dõi", "Active"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMintAccent
                        )
                    }

                    habits.forEach { habit ->
                        val autoRec = TaskHabitEngine.findAutoFulfillingRecord(habit, todayDateLocal, records)
                        val doneToday = TaskHabitEngine.isHabitCompletedOnDate(habit, todayDateLocal, habitLogs, records)
                        val dots = TaskHabitEngine.habitRecentDots(habit, todayDateLocal, 7, habitLogs, records)
                        val linkedTag = habit.tagId?.let { tid -> tags.firstOrNull { it.id == tid } }

                        SoftCard(padding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CategoryIcon(habit.category, size = 18.dp, tint = Color(habit.category.colorHex))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(habit.title, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, color = WalletInk)
                                        val meta = buildString {
                                            append(habit.frequency.localizedLabel(appLocale))
                                            append(" · ≥${habit.minSessionMinutes}$minSfx")
                                            if (linkedTag != null) append(" · Tag #${linkedTag.name}")
                                        }
                                        Text(meta, fontSize = 11.sp, color = WalletMuted)
                                    }
                                    WalletPill(
                                        onClickLabel = tr("Đánh dấu ${habit.title}", "Check ${habit.title}"),
                                        containerColor = if (doneToday) WalletMint else WalletMintTint,
                                        borderColor = if (doneToday) WalletMint else WalletStroke,
                                        contentPadding = PaddingValues(horizontal = 11.dp, vertical = 5.dp),
                                        onClick = { onToggleHabitForToday(habit) }
                                    ) {
                                        Text(
                                            text = if (doneToday) tr("✓ Đã xong", "✓ Done") else tr("Đánh dấu", "Check"),
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (doneToday) Color.White else WalletMintAccent,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                if (autoRec != null) {
                                    Text(
                                        text = tr(
                                            "⚡ Tự khớp từ Sổ cái hôm nay (${autoRec.title})",
                                            "⚡ Auto-matched from today's log (${autoRec.title})"
                                        ),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WalletMintAccent
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(WalletSoftNeutral)
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    dots.forEachIndexed { idx, ok ->
                                        val isTodayDot = idx == dots.lastIndex
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(if (isTodayDot) 14.dp else 12.dp)
                                                    .clip(CircleShape)
                                                    .background(if (ok) WalletMint else WalletUntrackedBar)
                                                    .then(
                                                        if (isTodayDot) Modifier.border(1.5.dp, WalletMintAccent, CircleShape)
                                                        else Modifier
                                                    )
                                            )
                                            Text(
                                                text = habitWeekdays.getOrElse(idx) { "" },
                                                fontSize = 9.5.sp,
                                                fontWeight = if (isTodayDot) FontWeight.ExtraBold else FontWeight.Medium,
                                                color = if (isTodayDot) WalletMintAccent else WalletMuted
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (habits.size <= 2) {
                    val habitPresets = listOf(
                        Triple(tr("Ngủ đủ ≥ 7 giờ", "Sleep ≥ 7 hours"), TimeCategory.REST.key, 420),
                        Triple(tr("Đọc sách 20 phút", "Read for 20 mins"), TimeCategory.LEARN.key, 20),
                        Triple(tr("Đi bộ vận động 20p", "Walk / move 20 mins"), TimeCategory.HEALTH.key, 20)
                    ).filter { (title, _, _) -> habits.none { h -> h.title.equals(title, ignoreCase = true) } }
                    if (habitPresets.isNotEmpty()) {
                        SoftCard(padding = 12.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = tr("Gợi ý thói quen lành mạnh", "Healthy habit ideas"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WalletInk
                                )
                                Text(
                                    text = tr(
                                        "Thêm nhanh để cân đối nhịp nghỉ ngơi, học tập và vận động mỗi ngày.",
                                        "Quick-add daily habits to balance rest, learning, and movement."
                                    ),
                                    fontSize = 11.sp,
                                    color = WalletMuted
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    habitPresets.forEach { (pTitle, pCat, pMins) ->
                                        WalletPill(
                                            onClickLabel = tr("Thêm nhanh thói quen $pTitle", "Quick add habit $pTitle"),
                                            containerColor = WalletMintTint,
                                            borderColor = WalletStroke,
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            onClick = { onCreateHabit(pTitle, pCat, null, HabitFrequency.DAILY, pMins) }
                                        ) {
                                            Text(
                                                text = "+ $pTitle",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = WalletMintAccent
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TasksHubSection.GOALS -> {
                if (unifiedGoals.isEmpty()) {
                    SoftCard {
                        EmptyState(
                            glyph = WalletGlyph.GOAL,
                            title = tr("Chưa có mục tiêu thời gian", "No time goals yet"),
                            hint = tr(
                                "Đặt mục tiêu tối thiểu (tăng giờ học/tập) hoặc giới hạn tối đa (ngân sách tuần).",
                                "Set minimum targets (study/workout) or maximum caps (weekly limits)."
                            ),
                            actionLabel = tr("+ Tạo mục tiêu", "+ Create goal"),
                            onAction = { onOpenGoalEditor(null) }
                        )
                    }
                } else {
                    unifiedGoals.forEach { summary ->
                        val goal = summary.latest
                        val isLegacyViewOnly = goal.id.startsWith("budget_view_")
                        val used = summary.progress?.usedSeconds ?: 0L
                        val frac = summary.progress?.fraction ?: 0f
                        val math = GoalDisplayMath.from(used, goal.targetSeconds, appLocale)

                        SoftCard(padding = 14.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = summary.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = WalletInk,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val kindLabel = if (goal.kind == GoalKind.MIN) tr("≥ Tối thiểu", "≥ Minimum") else tr("≤ Giới hạn", "≤ Cap")
                                    val periodLabel = if (goal.period == GoalPeriod.DAY) tr("Ngày", "Day") else tr("Tuần", "Week")
                                    Text(
                                        text = "$kindLabel · $periodLabel",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletMintAccent
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(WalletUntrackedBar)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac.coerceIn(0f, 1f))
                                            .height(8.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(
                                                if (goal.kind == GoalKind.MAX && used > summary.latest.targetSeconds) WalletDangerText else WalletMint
                                            )
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${math.usedLabel} / ${math.targetLabel}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletInk
                                    )
                                    if (!isLegacyViewOnly) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text(
                                                text = tr("Sửa", "Edit"),
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = WalletMintAccent,
                                                modifier = Modifier.walletClickable(onClickLabel = tr("Sửa mục tiêu ${summary.name}", "Edit ${summary.name}")) {
                                                    onOpenGoalEditor(summary.groupId)
                                                }
                                            )
                                            if (summary.state == GoalGroupState.ACTIVE) {
                                                Text(
                                                    text = tr("Tạm dừng", "Pause"),
                                                    fontSize = 11.5.sp,
                                                    color = WalletMuted,
                                                    modifier = Modifier.walletClickable(onClickLabel = tr("Tạm dừng ${summary.name}", "Pause ${summary.name}")) {
                                                        onPauseGoal(summary.groupId)
                                                    }
                                                )
                                            } else if (summary.state == GoalGroupState.PAUSED) {
                                                Text(
                                                    text = tr("Tiếp tục", "Resume"),
                                                    fontSize = 11.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WalletMintAccent,
                                                    modifier = Modifier.walletClickable(onClickLabel = tr("Tiếp tục ${summary.name}", "Resume ${summary.name}")) {
                                                        onResumeGoal(summary.groupId)
                                                    }
                                                )
                                            }
                                            Text(
                                                text = tr("Kết thúc", "End"),
                                                fontSize = 11.5.sp,
                                                color = WalletDangerText,
                                                modifier = Modifier.walletClickable(onClickLabel = tr("Kết thúc ${summary.name}", "End ${summary.name}")) {
                                                    onEndGoal(summary.groupId)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TasksHubSection.KANBAN -> {
                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val colWidth = (maxWidth * 0.74f).coerceIn(220.dp, 290.dp)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        listOf(
                            TaskStatus.TODO to TaskStatus.TODO.localizedLabel(appLocale),
                            TaskStatus.DOING to TaskStatus.DOING.localizedLabel(appLocale),
                            TaskStatus.DONE to TaskStatus.DONE.localizedLabel(appLocale)
                        ).forEach { (colStatus, colTitle) ->
                            val colTasks = tasks.filter {
                                if (colStatus == TaskStatus.TODO) it.status == TaskStatus.TODO || it.status == TaskStatus.INBOX
                                else it.status == colStatus
                            }
                            Column(
                                modifier = Modifier
                                    .width(colWidth)
                                    .heightIn(min = 140.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(WalletCardBg)
                                    .border(1.dp, WalletStroke, RoundedCornerShape(16.dp))
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "$colTitle (${colTasks.size})",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WalletInk
                                )
                                if (colTasks.isEmpty()) {
                                    Text(tr("Trống", "Empty"), fontSize = 11.5.sp, color = WalletMuted)
                                } else {
                                    colTasks.forEach { task ->
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(WalletSoftNeutral)
                                                .padding(10.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = task.title,
                                                fontSize = 12.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = WalletInk,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (colStatus != TaskStatus.DOING) {
                                                    Text(
                                                        text = tr("→ Đang làm", "→ Doing"),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.walletClickable(onClickLabel = tr("Chuyển Đang làm", "Move to Doing")) {
                                                            onUpdateTaskStatus(task, TaskStatus.DOING)
                                                        }
                                                    )
                                                }
                                                if (colStatus != TaskStatus.DONE) {
                                                    Text(
                                                        text = tr("✓ Xong", "✓ Done"),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.walletClickable(onClickLabel = tr("Đánh dấu Xong", "Mark Done")) {
                                                            onToggleTaskDone(task)
                                                        }
                                                    )
                                                }
                                                if (colStatus != TaskStatus.DONE) {
                                                    Text(
                                                        text = tr("▶ Đo", "▶ Focus"),
                                                        fontSize = 11.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = WalletInk,
                                                        modifier = Modifier.walletClickable(onClickLabel = tr("Tập trung", "Focus")) {
                                                            onStartFocusOnTask(task)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            TasksHubSection.EISENHOWER -> {
                val openTasks = tasks.filter { !it.isDone && it.status != TaskStatus.ARCHIVED }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(
                        EisenhowerQuad.Q1 to WalletDangerText,
                        EisenhowerQuad.Q2 to MaterialTheme.colorScheme.primary,
                        EisenhowerQuad.Q3 to WalletWarningText,
                        EisenhowerQuad.Q4 to WalletMuted
                    ).forEach { (quad, accentColor) ->
                        val qTasks = openTasks.filter { it.effectiveQuadrant == quad }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(WalletCardBg)
                                .border(1.2.dp, accentColor.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${quad.name}: ${quad.localizedLabel(appLocale)}",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WalletInk,
                                    modifier = Modifier.weight(1f).padding(end = 6.dp)
                                )
                                Text(
                                    text = quad.localizedShortHint(appLocale),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor
                                )
                            }
                            if (qTasks.isEmpty()) {
                                Text(tr("Không có việc nào trong ô này.", "No tasks in this quadrant."), fontSize = 11.5.sp, color = WalletMuted)
                            } else {
                                qTasks.forEach { t ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(WalletSoftNeutral)
                                            .padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = t.title,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WalletInk,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            if (quad != EisenhowerQuad.Q1) {
                                                Text(
                                                    text = "↑Q1",
                                                    fontSize = 10.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = WalletDangerText,
                                                    modifier = Modifier.walletClickable(onClickLabel = tr("Đưa lên Q1", "Move to Q1")) {
                                                        onSetTaskEisenhower(t, EisenhowerQuad.Q1)
                                                    }
                                                )
                                            }
                                            Text(
                                                text = "▶",
                                                fontSize = 11.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.walletClickable(onClickLabel = tr("Tập trung ${t.title}", "Focus ${t.title}")) {
                                                    onStartFocusOnTask(t)
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

    }

    if (showCreateTaskDialog) {
        CreateTaskDialog(
            todayDateLocal = todayDateLocal,
            tags = tags,
            showEisenhowerPicker = customization.enableEisenhower,
            onCreate = { title, catKey, prio, estMins, dueDate, tagId, quad, subs ->
                onCreateTask(title, catKey, prio, estMins, dueDate, tagId, quad, subs)
                showCreateTaskDialog = false
            },
            onDismiss = { showCreateTaskDialog = false }
        )
    }

    editingTask?.let { targetTask ->
        EditTaskDialog(
            task = targetTask,
            todayDateLocal = todayDateLocal,
            tags = tags,
            onSave = { title, catKey, prio, estMins, dueDate, dueTime, tagId ->
                onEditTask(targetTask, title, catKey, prio, estMins, dueDate, dueTime, tagId)
                editingTask = null
            },
            onDismiss = { editingTask = null }
        )
    }

    taskPendingDelete?.let { targetTask ->
        TaskDeleteConfirmationDialog(
            task = targetTask,
            onConfirmDelete = {
                onDeleteTask(targetTask.id)
                taskPendingDelete = null
            },
            onDismiss = { taskPendingDelete = null }
        )
    }

    if (showCreateHabitDialog) {
        CreateHabitDialog(
            tags = tags,
            onCreate = { title, catKey, tagId, freq, minMins ->
                onCreateHabit(title, catKey, tagId, freq, minMins)
                showCreateHabitDialog = false
            },
            onDismiss = { showCreateHabitDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TaskCard(
    task: TaskItem,
    isPriorityFocus: Boolean = false,
    loggedSeconds: Long,
    plannedRecord: LedgerRecord? = null,
    riskAlerts: List<TodoRiskAlert> = emptyList(),
    onToggleDone: () -> Unit,
    onToggleSubtask: (SubtaskItem) -> Unit,
    onAddSubtask: (String) -> Unit,
    onStartFocus: () -> Unit,
    onSchedule: () -> Unit,
    onBreakDown: () -> Unit,
    onEdit: () -> Unit = {},
    onPostpone: (Long) -> Unit = {},
    onDelete: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val minSfx = AppTimeFormat.minuteSuffix(appLocale)
    var expanded by remember { mutableStateOf(false) }
    var menuOpen by remember { mutableStateOf(false) }
    var newSubTitle by remember { mutableStateOf("") }

    SoftCard(padding = 10.dp, tint = if (isPriorityFocus) WalletMintTint else WalletCardBg) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .semantics { contentDescription = appLocale.tr("Hoàn thành ${task.title}", "Complete ${task.title}") }
                        .walletClickable(onClickLabel = tr("Đánh dấu hoàn thành ${task.title}", "Mark ${task.title} done")) { onToggleDone() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (task.isDone) WalletMint else WalletMintTint)
                            .border(1.5.dp, if (task.isDone) WalletMint else WalletMintAccent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (task.isDone) {
                            Text("✓", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .walletClickable(
                            onClickLabel = if (expanded) {
                                tr("Thu gọn ${task.title}", "Collapse ${task.title}")
                            } else {
                                tr("Xem bước con ${task.title}", "Show subtasks for ${task.title}")
                            }
                        ) {
                            expanded = !expanded
                        },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(
                            text = task.priority.badgeText,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (task.priority == TaskPriority.P1) WalletDangerText else WalletMintAccent,
                            modifier = Modifier
                                .clip(RoundedCornerShape(5.dp))
                                .background(if (task.priority == TaskPriority.P1) WalletDangerBg else WalletMintTint)
                                .padding(horizontal = 5.dp, vertical = 1.5.dp)
                        )
                        if (isPriorityFocus) {
                            Text(
                                text = tr("Tiếp theo", "Next up"),
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WalletMintAccent,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(5.dp))
                                    .background(WalletMintSoft)
                                    .padding(horizontal = 5.dp, vertical = 1.5.dp)
                            )
                        }
                    }
                    Text(
                        text = task.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (task.isDone) WalletMuted else WalletInk,
                        textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                    val duePrefix = tr("Hạn ", "Due ")
                    val metaParts = buildList {
                        add(task.category.localizedName(appLocale))
                        task.estimatedMinutes?.let { add("~${it}$minSfx") }
                        if (loggedSeconds > 0L) {
                            add(
                                tr(
                                    "Thực tế ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(loggedSeconds, appLocale)}",
                                    "Logged ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(loggedSeconds, appLocale)}"
                                )
                            )
                        }
                        if (task.subtasks.isNotEmpty()) {
                            add(
                                tr(
                                    "${task.subtasks.count { it.isDone }}/${task.subtasks.size} bước",
                                    "${task.subtasks.count { it.isDone }}/${task.subtasks.size} steps"
                                )
                            )
                        }
                        task.dueDateLocal?.let { d ->
                            add(if (task.dueTimeLocal != null) "$duePrefix${d.substring(5)} ${task.dueTimeLocal}" else "$duePrefix${d.substring(5)}")
                        }
                        if (task.postponedCount > 0) add(tr("Hoãn ${task.postponedCount}x", "Deferred ${task.postponedCount}x"))
                    }
                    // Dùng FlowRow để các cụm như "Hạn 11-25 15:00" hoặc "Thực tế 2p" xuống dòng trọn vẹn ở 320dp thay vì cắt "Hạn 11-2…".
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        metaParts.forEachIndexed { idx, part ->
                            val label = if (idx < metaParts.lastIndex) "$part ·" else part
                            val isDeadlinePart = part.startsWith(duePrefix)
                            Text(
                                text = label,
                                fontSize = 11.sp,
                                lineHeight = 14.sp,
                                fontWeight = if (isDeadlinePart) FontWeight.SemiBold else FontWeight.Normal,
                                color = WalletMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 36.dp) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!task.isDone) {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (isPriorityFocus) WalletMintDark else WalletMint)
                                    .semantics {
                                        contentDescription = appLocale.tr("Bắt đầu tập trung ${task.title}", "Start focus for ${task.title}")
                                        role = Role.Button
                                    }
                                    .clickable(onClickLabel = tr("Bắt đầu tập trung ${task.title}", "Start focus for ${task.title}"), onClick = onStartFocus)
                                    .padding(horizontal = 11.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("▶", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                            }
                        }
                        Box {
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(WalletSoftNeutral)
                                    .semantics {
                                        contentDescription = appLocale.tr("Thao tác khác cho ${task.title}", "More actions for ${task.title}")
                                        role = Role.Button
                                    }
                                    .clickable(onClickLabel = tr("Thao tác khác cho ${task.title}", "More actions for ${task.title}")) { menuOpen = true }
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⋯", fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, color = WalletInk)
                            }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = WalletCardBg,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (!task.isDone) {
                            DropdownMenuItem(
                                text = { Text(tr("▶ Bắt đầu tập trung", "▶ Start focus"), fontSize = 13.sp, color = WalletInk) },
                                onClick = {
                                    menuOpen = false
                                    onStartFocus()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("📅 Xếp lịch lên Lịch trình", "📅 Add to Schedule"), fontSize = 13.sp, color = WalletInk) },
                                onClick = {
                                    menuOpen = false
                                    onSchedule()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("✦ Đề xuất chia nhỏ (Wally)", "✦ Break down with Wally"), fontSize = 13.sp, color = WalletMintAccent) },
                                onClick = {
                                    menuOpen = false
                                    onBreakDown()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("✎ Sửa công việc", "✎ Edit task"), fontSize = 13.sp, color = WalletInk) },
                                onClick = {
                                    menuOpen = false
                                    onEdit()
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("⏭ Hoãn +1 ngày", "⏭ Defer +1 day"), fontSize = 13.sp, color = WalletWarningText) },
                                onClick = {
                                    menuOpen = false
                                    onPostpone(1L)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text(tr("⏭ Hoãn sang tuần sau (+7 ngày)", "⏭ Defer next week (+7d)"), fontSize = 13.sp, color = WalletWarningText) },
                                onClick = {
                                    menuOpen = false
                                    onPostpone(7L)
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(if (expanded) tr("Thu gọn bước con", "Collapse steps") else tr("Mở bước con & thêm bước", "Steps & add step"), fontSize = 13.sp, color = WalletInk) },
                            onClick = {
                                menuOpen = false
                                expanded = !expanded
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Xóa công việc", "Delete task"), fontSize = 13.sp, color = WalletDangerText) },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                        }
                    }
                }
            }

            if ( plannedRecord != null && plannedRecord.startedAt != null && plannedRecord.endedAt != null || riskAlerts.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (plannedRecord != null && plannedRecord.startedAt != null && plannedRecord.endedAt != null) {
                        val zone = remember { ZoneId.systemDefault() }
                        val hmFmt = remember { DateTimeFormatter.ofPattern("HH:mm") }
                        val st = Instant.ofEpochMilli(plannedRecord.startedAt).atZone(zone).format(hmFmt)
                        val et = Instant.ofEpochMilli(plannedRecord.endedAt).atZone(zone).format(hmFmt)
                        val planText = if (plannedRecord.source == "todo_ai_plan") {
                            tr(
                                "✓ Đã duyệt AI → Lịch dự kiến ${plannedRecord.date.substring(5)} $st–$et",
                                "✓ AI approved → Planned ${plannedRecord.date.substring(5)} $st–$et"
                            )
                        } else {
                            tr(
                                "📅 Lịch dự kiến: ${plannedRecord.date.substring(5)} $st–$et",
                                "📅 Planned: ${plannedRecord.date.substring(5)} $st–$et"
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(WalletInfoBg)
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = planText,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WalletInfoText,
                                maxLines = 2
                            )
                        }
                    }
                    if (riskAlerts.isNotEmpty()) {
                        val topRisk = riskAlerts.first()
                        val riskFg = if (topRisk.severityHigh) WalletDangerText else WalletWarningText
                        val riskBg = if (topRisk.severityHigh) WalletDangerBg else WalletWarningBg
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(7.dp))
                                .background(riskBg)
                                .padding(horizontal = 8.dp, vertical = 3.5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "⚠ ${topRisk.kind.localizedLabel(appLocale)}: ${topRisk.detailVi}",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = riskFg,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (expanded) {
                HorizontalDivider(color = WalletDivider)
                task.subtasks.forEach { sub ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .walletClickable(onClickLabel = tr("Bước ${sub.title}", "Step ${sub.title}")) { onToggleSubtask(sub) }
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (sub.isDone) "☑" else "☐",
                            fontSize = 13.sp,
                            color = if (sub.isDone) WalletMintAccent else WalletMuted
                        )
                        Text(
                            text = sub.title,
                            fontSize = 12.sp,
                            color = if (sub.isDone) WalletMuted else WalletInk,
                            textDecoration = if (sub.isDone) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(
                        value = newSubTitle,
                        onValueChange = { newSubTitle = it },
                        placeholder = { Text(tr("Thêm bước con...", "Add a step..."), fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newSubTitle.trim()
                            if (clean.isNotEmpty()) {
                                onAddSubtask(clean)
                                newSubTitle = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("+", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateTaskDialog(
    todayDateLocal: String,
    tags: List<Tag>,
    showEisenhowerPicker: Boolean,
    onCreate: (title: String, categoryKey: String, priority: TaskPriority, estimatedMinutes: Int?, dueDateLocal: String?, tagId: String?, quad: EisenhowerQuad?, subtasksRaw: List<String>) -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    var title by remember { mutableStateOf("") }
    var categoryKey by remember { mutableStateOf(TimeCategory.WORK.key) }
    var priority by remember { mutableStateOf(TaskPriority.P2) }
    var estMinsText by remember { mutableStateOf("30") }
    var dueToday by remember { mutableStateOf(false) }
    var selectedTagId by remember { mutableStateOf<String?>(null) }
    var selectedQuad by remember { mutableStateOf<EisenhowerQuad?>(null) }
    var subtasksText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Thêm công việc", "New task"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(tr("VD: Hoàn thành báo cáo tuần", "e.g. Finish weekly report")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPriority.entries.forEach { p ->
                        val isSel = priority == p
                        Text(
                            text = p.badgeText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) Color.White else WalletInk,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (isSel) WalletMintDark else WalletMintTint)
                                .walletClickable(onClickLabel = p.localizedLabel(appLocale)) { priority = p }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = if (dueToday) tr("✓ Hôm nay", "✓ Today") else tr("Để Inbox", "Keep in Inbox"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dueToday) Color.White else WalletMintAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (dueToday) WalletMint else WalletMintTint)
                            .walletClickable(onClickLabel = tr("Chuyển Hôm nay hoặc Inbox", "Toggle Today or Inbox")) { dueToday = !dueToday }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                OutlinedTextField(
                    value = estMinsText,
                    onValueChange = { s -> estMinsText = s.filter(Char::isDigit).take(3) },
                    label = { Text(tr("Dự kiến (phút)", "Estimate (minutes)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChipRow(selectedKey = categoryKey, onSelectCategory = { categoryKey = it })
                if (tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.filter { !it.isArchived }.take(6).forEach { t ->
                            ChoiceChip(t.name, selectedTagId == t.id, "Tag ${t.name}", leadingCategory = t.category) {
                                selectedTagId = if (selectedTagId == t.id) null else t.id
                                categoryKey = t.category.key
                            }
                        }
                    }
                }
                if (showEisenhowerPicker) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        EisenhowerQuad.entries.forEach { q ->
                            val isSel = selectedQuad == q
                            Text(
                                text = q.name,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isSel) Color.White else WalletInk,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (isSel) WalletMintDark else WalletMintTint)
                                    .walletClickable(onClickLabel = q.localizedLabel(appLocale)) {
                                        selectedQuad = if (selectedQuad == q) null else q
                                    }
                                    .padding(horizontal = 9.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = subtasksText,
                    onValueChange = { subtasksText = it },
                    label = { Text(tr("Các bước nhỏ (phân cách bằng dấu phẩy)", "Steps (comma-separated)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val est = estMinsText.toIntOrNull()?.coerceIn(5, 480)
                    val subs = subtasksText.split(',').map { it.trim() }.filter { it.isNotEmpty() }
                    onCreate(
                        title,
                        categoryKey,
                        priority,
                        est,
                        if (dueToday) todayDateLocal else null,
                        selectedTagId,
                        selectedQuad,
                        subs
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White)
            ) {
                Text(tr("Tạo việc", "Create"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Hủy", "Cancel"), color = WalletMuted) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreateHabitDialog(
    tags: List<Tag>,
    onCreate: (title: String, categoryKey: String, tagId: String?, frequency: HabitFrequency, minSessionMinutes: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    var title by remember { mutableStateOf("") }
    var categoryKey by remember { mutableStateOf(TimeCategory.HEALTH.key) }
    var selectedTagId by remember { mutableStateOf<String?>(null) }
    var freq by remember { mutableStateOf(HabitFrequency.DAILY) }
    var minMinsText by remember { mutableStateOf("15") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Thêm thói quen", "New habit"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = { Text(tr("VD: Đọc sách / Chạy bộ 20p", "e.g. Read / Run 20m")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(HabitFrequency.DAILY, HabitFrequency.WEEKDAYS, HabitFrequency.TIMES_PER_WEEK).forEach { f ->
                        val isSel = freq == f
                        val fLabel = f.localizedLabel(appLocale)
                        Text(
                            text = fLabel,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) Color.White else WalletInk,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (isSel) WalletMintDark else WalletMintTint)
                                .walletClickable(onClickLabel = fLabel) { freq = f }
                                .padding(horizontal = 9.dp, vertical = 6.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = minMinsText,
                    onValueChange = { s -> minMinsText = s.filter(Char::isDigit).take(3) },
                    label = { Text(tr("Số phút tối thiểu để tự đánh dấu", "Min minutes to auto-check")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChipRow(selectedKey = categoryKey, onSelectCategory = { categoryKey = it })
                if (tags.isNotEmpty()) {
                    Text(
                        text = tr("Liên kết Tag (tự hoàn thành khi đo/ghi tag này):", "Link Tag (auto-checks when timed/logged):"),
                        fontSize = 11.sp,
                        color = WalletMuted
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.filter { !it.isArchived }.take(6).forEach { t ->
                            ChoiceChip(t.name, selectedTagId == t.id, "Tag ${t.name}", leadingCategory = t.category) {
                                selectedTagId = if (selectedTagId == t.id) null else t.id
                                categoryKey = t.category.key
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val minM = minMinsText.toIntOrNull()?.coerceIn(1, 240) ?: 15
                    onCreate(title, categoryKey, selectedTagId, freq, minM)
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White)
            ) {
                Text(tr("Lưu thói quen", "Save habit"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Hủy", "Cancel"), color = WalletMuted) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditTaskDialog(
    task: TaskItem,
    todayDateLocal: String,
    tags: List<Tag>,
    onSave: (title: String, categoryKey: String, priority: TaskPriority, estimatedMinutes: Int?, dueDateLocal: String?, dueTimeLocal: String?, tagId: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    var title by remember(task.id) { mutableStateOf(task.title) }
    var categoryKey by remember(task.id) { mutableStateOf(task.category.key) }
    var priority by remember(task.id) { mutableStateOf(task.priority) }
    var estMinsText by remember(task.id) { mutableStateOf(task.estimatedMinutes?.toString().orEmpty()) }
    var dueDateText by remember(task.id) { mutableStateOf(task.dueDateLocal.orEmpty()) }
    var dueTimeText by remember(task.id) { mutableStateOf(task.dueTimeLocal.orEmpty()) }
    var selectedTagId by remember(task.id) { mutableStateOf(task.tagId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Sửa công việc", "Edit task"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(tr("Tên công việc", "Task name")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TaskPriority.entries.forEach { p ->
                        val isSel = priority == p
                        Text(
                            text = p.badgeText,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) Color.White else WalletInk,
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(if (isSel) WalletMintDark else WalletMintTint)
                                .walletClickable(onClickLabel = p.localizedLabel(appLocale)) { priority = p }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = if (dueDateText == todayDateLocal) tr("Hôm nay", "Today") else tr("Đặt Hôm nay", "Set Today"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (dueDateText == todayDateLocal) Color.White else WalletMintAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (dueDateText == todayDateLocal) WalletMint else WalletMintTint)
                            .walletClickable(onClickLabel = tr("Đặt hạn hôm nay", "Set due today")) {
                                dueDateText = todayDateLocal
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = dueDateText,
                        onValueChange = { dueDateText = it.take(10) },
                        label = { Text(tr("Ngày (YYYY-MM-DD)", "Date (YYYY-MM-DD)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1.3f)
                    )
                    OutlinedTextField(
                        value = dueTimeText,
                        onValueChange = { dueTimeText = it.take(5) },
                        label = { Text(tr("Giờ (HH:mm)", "Time (HH:mm)")) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = estMinsText,
                    onValueChange = { s -> estMinsText = s.filter(Char::isDigit).take(3) },
                    label = { Text(tr("Thời lượng dự kiến (phút)", "Estimated duration (mins)")) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChipRow(selectedKey = categoryKey, onSelectCategory = { categoryKey = it })
                if (tags.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.filter { !it.isArchived }.take(6).forEach { t ->
                            ChoiceChip(t.name, selectedTagId == t.id, "Tag ${t.name}", leadingCategory = t.category) {
                                selectedTagId = if (selectedTagId == t.id) null else t.id
                                categoryKey = t.category.key
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val est = estMinsText.toIntOrNull()?.coerceIn(5, 480)
                    onSave(
                        title,
                        categoryKey,
                        priority,
                        est,
                        dueDateText.trim().takeIf { it.isNotEmpty() },
                        dueTimeText.trim().takeIf { it.isNotEmpty() },
                        selectedTagId
                    )
                },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White)
            ) {
                Text(tr("Lưu", "Save"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Hủy", "Cancel"), color = WalletMuted) }
        }
    )
}

internal data class TodoSummaryBannerState(
    val label: String,
    val hasOverdue: Boolean,
    val hasHighSeverity: Boolean
)

/** Tóm tắt dải cảnh báo To-do trên màn Công việc, tách bạch rõ Quá hạn với Gần hạn. */
internal fun buildTodoSummaryBannerState(
    todoRiskAlerts: List<TodoRiskAlert>,
    proposalCount: Int,
    inboxCount: Int,
    locale: AppLocale = AppLocale.VI
): TodoSummaryBannerState {
    val overdueAlerts = todoRiskAlerts.filter { it.kind == TodoRiskKind.OVERDUE }
    val soonAlerts = todoRiskAlerts.filter { it.kind == TodoRiskKind.DUE_TODAY_SOON }
    val otherAlerts = todoRiskAlerts.filter {
        it.kind != TodoRiskKind.OVERDUE && it.kind != TodoRiskKind.DUE_TODAY_SOON
    }
    val label = buildList {
        if (proposalCount > 0) add(locale.tr("✦ $proposalCount gợi ý xếp lịch", "✦ $proposalCount schedule tips"))
        if (overdueAlerts.isNotEmpty()) {
            val who = if (overdueAlerts.size == 1 && soonAlerts.isEmpty() && otherAlerts.isEmpty()) {
                " (${overdueAlerts.first().taskTitle})"
            } else ""
            add(locale.tr("⚠ ${overdueAlerts.size} quá hạn$who", "⚠ ${overdueAlerts.size} overdue$who"))
        }
        if (soonAlerts.isNotEmpty()) {
            val prefix = if (overdueAlerts.isEmpty()) "⚠ " else ""
            val who = if (soonAlerts.size == 1 && overdueAlerts.isEmpty() && otherAlerts.isEmpty()) {
                " (${soonAlerts.first().taskTitle})"
            } else ""
            add(locale.tr("$prefix${soonAlerts.size} gần hạn$who", "$prefix${soonAlerts.size} due soon$who"))
        }
        if (otherAlerts.isNotEmpty()) {
            val prefix = if (overdueAlerts.isEmpty() && soonAlerts.isEmpty()) "⚠ " else ""
            add(locale.tr("$prefix${otherAlerts.size} lưu ý", "$prefix${otherAlerts.size} alerts"))
        }
        if (inboxCount > 0) add("$inboxCount Inbox")
    }.joinToString(" · ")
    return TodoSummaryBannerState(
        label = label,
        hasOverdue = overdueAlerts.isNotEmpty(),
        hasHighSeverity = todoRiskAlerts.any { it.severityHigh }
    )
}
