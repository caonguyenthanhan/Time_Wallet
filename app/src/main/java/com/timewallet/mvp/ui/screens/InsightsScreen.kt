package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.TimeBudgetProgress
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.usecase.CoachActionItem
import com.timewallet.mvp.domain.usecase.DonutSlice
import com.timewallet.mvp.domain.usecase.EfficiencyTier
import com.timewallet.mvp.domain.usecase.FocusPinPolicy
import com.timewallet.mvp.domain.usecase.FocusPinState
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.domain.usecase.PeakFocusWindow
import com.timewallet.mvp.domain.usecase.PlanAccuracySummary
import com.timewallet.mvp.domain.usecase.WallyStoryAction
import com.timewallet.mvp.domain.usecase.WeeklyEfficiencySummary
import com.timewallet.mvp.domain.usecase.WeeklyInsightsSummary
import com.timewallet.mvp.ui.CoachUiState
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletBg
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletIsDark
import com.timewallet.mvp.ui.theme.WalletMint
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMintDark
import com.timewallet.mvp.ui.theme.WalletMintTint
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletRing
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke
import java.time.LocalDate

private val EfficiencyGoalMint = Color(0xFF33A378)
private val EfficiencyNeutralBlue = Color(0xFF7894CF)
private val EfficiencyWasteCoral = Color(0xFFDE846F)
private val EfficiencyUnknownGray: Color
    @Composable
    @androidx.compose.runtime.ReadOnlyComposable
    get() = if (WalletIsDark) Color(0xFF2B3036) else Color(0xFFE2E4E0)

/** Nhãn đỉnh cột: ngắn để vừa cột hẹp ("2h15", "10h", "45p"/"45m"); 0 = "–". */
internal fun compactBarLabel(seconds: Long, locale: AppLocale = AppLocale.VI): String {
    if (seconds <= 0L) return "–"
    val total = ((seconds + 30L) / 60L).coerceAtLeast(1L)
    val h = total / 60L
    val m = total % 60L
    val mSuffix = AppTimeFormat.minuteSuffix(locale)
    return when {
        h >= 10L -> "${h}h"
        h > 0L && m > 0L -> "${h}h${m.toString().padStart(2, '0')}"
        h > 0L -> "${h}h"
        else -> "${m}$mSuffix"
    }
}

/** Khi thu gọn chỉ hiện câu hỏi gợi ý (số liệu đã có ở thẻ ngân sách); không có mốc thì chỉ giữ câu cuối. */
internal fun reflectionQuestion(prompt: String): String {
    val questionVi = prompt.substringAfter("Gợi ý phản tư:", "").trim()
    if (questionVi.isNotEmpty()) return questionVi
    val questionEn = prompt.substringAfter("Reflection:", "").trim()
    if (questionEn.isNotEmpty()) return questionEn
    return prompt.trim().substringAfterLast(". ", prompt)
}

/** Tính vị trí thả mục tiêu khi kéo thẻ ngân sách theo trục Y trong phạm vi [minIndex]..[maxIndex]. */
internal fun computeDragTargetIndex(
    currentIndex: Int,
    dragOffsetY: Float,
    itemHeightsPx: List<Float>,
    spacingPx: Float,
    minIndex: Int,
    maxIndex: Int
): Int {
    if (currentIndex !in itemHeightsPx.indices || minIndex > maxIndex) return currentIndex
    var target = currentIndex
    if (dragOffsetY > 0f) {
        var remaining = dragOffsetY
        while (target < maxIndex) {
            val nextH = itemHeightsPx.getOrElse(target + 1) { 180f } + spacingPx
            val threshold = (nextH * 0.52f).coerceAtLeast(36f)
            if (remaining >= threshold) {
                remaining -= nextH
                target++
            } else {
                break
            }
        }
    } else if (dragOffsetY < 0f) {
        var remaining = -dragOffsetY
        while (target > minIndex) {
            val prevH = itemHeightsPx.getOrElse(target - 1) { 180f } + spacingPx
            val threshold = (prevH * 0.52f).coerceAtLeast(36f)
            if (remaining >= threshold) {
                remaining -= prevH
                target--
            } else {
                break
            }
        }
    }
    return target.coerceIn(minIndex, maxIndex)
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InsightsScreen(
    weeklyInsights: WeeklyInsightsSummary,
    weeklyEfficiency: WeeklyEfficiencySummary = WeeklyEfficiencySummary(
        days = emptyList(),
        totalGoalSeconds = 0L,
        totalNeutralSeconds = 0L,
        totalWasteSeconds = 0L,
        totalUnknownSeconds = 0L,
        totalUntimedSeconds = 0L,
        goalItems = emptyList(),
        actionableInsight = ""
    ),
    goalsCount: Int = 0,
    tagsCount: Int = 0,
    coach: CoachUiState = CoachUiState(),
    aiEnabled: Boolean = false,
    aiModeLabel: String = "",
    hasSavedTodayReview: Boolean = false,
    onOpenBudgetEditor: (TimeCategory?) -> Unit = {},
    onDeleteBudget: (String) -> Unit = {},
    onReorderBudgetPriority: (String, String) -> Unit = { _, _ -> },
    onOpenGoals: () -> Unit = {},
    onOpenTags: () -> Unit = {},
    onOpenDailyReview: () -> Unit = {},
    onOpenTimer: () -> Unit = {},
    onOpenDataDialog: () -> Unit = {},
    onAskCoach: (Int) -> Unit = {},
    onDismissCoach: () -> Unit = {},
    onConfirmSuggestion: (Int) -> Unit = {},
    onDismissSuggestion: (Int) -> Unit = {},
    onTriggerAction: (CoachActionItem) -> Unit = {},
    focusPinEnabled: Boolean = false,
    focusPinPreview: FocusPinState = FocusPinPolicy.resolve(emptyList(), null, System.currentTimeMillis()),
    onToggleFocusPin: (Boolean) -> Unit = {},
    peakFocusWindow: PeakFocusWindow? = null,
    planAccuracySummary: PlanAccuracySummary? = null,
    onOpenMarkdownExport: () -> Unit = {},
    onOpenWallyChat: () -> Unit = {},
    onOpenProfileSettings: () -> Unit = {},
    onExecuteWallyStoryAction: (WallyStoryAction) -> Unit = {},
    onRequestDayPlan: () -> Unit = {}
) {
    var showToolsSegment by rememberSaveable { mutableStateOf(false) }
    var showActivityView by rememberSaveable { mutableStateOf(true) }
    var selectedDayIndex by remember(weeklyEfficiency.days) {
        mutableIntStateOf((weeklyEfficiency.days.size - 1).coerceAtLeast(0))
    }
    var activeBucketFilter by remember { mutableStateOf<com.timewallet.mvp.domain.usecase.ActivityBucket?>(null) }
    var activeTierFilter by remember { mutableStateOf<EfficiencyTier?>(null) }
    var showEfficiencyInfoSheet by remember { mutableStateOf(false) }
    var showBudgetsSheet by remember { mutableStateOf(false) }
    var showCoachSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Đầu trang Mở rộng rõ nét hơn + chuyển đổi 2 ngăn Thống kê | Công cụ trên nền trung tính sạch.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tr("Mở rộng", "Insights"),
                fontSize = 26.sp,
                letterSpacing = (-0.4).sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk,
                modifier = Modifier.weight(1f)
            )
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(WalletSoftNeutral)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf(false to tr("Thống kê", "Analytics"), true to tr("Công cụ", "Tools")).forEach { (isTools, label) ->
                    val isSel = showToolsSegment == isTools
                    WalletPill(
                        onClickLabel = tr("Chuyển sang $label", "Switch to $label"),
                        containerColor = if (isSel) WalletMint else Color.Transparent,
                        selected = isSel,
                        role = Role.Tab,
                        contentDescription = tr("Ngăn $label", "$label tab"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        onClick = { showToolsSegment = isTools }
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) Color.White else WalletMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (!showToolsSegment) {
            EfficiencyAnalyticsSegment(
                weeklyInsights = weeklyInsights,
                weeklyEfficiency = weeklyEfficiency,
                selectedDayIndex = selectedDayIndex,
                onSelectDay = { selectedDayIndex = it },
                showActivityView = showActivityView,
                onToggleActivityView = { isAct ->
                    showActivityView = isAct
                    if (isAct) activeTierFilter = null else activeBucketFilter = null
                },
                activeBucketFilter = activeBucketFilter,
                onToggleBucketFilter = { clicked ->
                    activeBucketFilter = if (activeBucketFilter == clicked) null else clicked
                },
                activeTierFilter = activeTierFilter,
                onToggleTierFilter = { clicked ->
                    activeTierFilter = if (activeTierFilter == clicked) null else clicked
                },
                onOpenInfo = { showEfficiencyInfoSheet = true },
                onEditGoals = onOpenGoals,
                onOpenCoach = { showCoachSheet = true },
                onOpenWallyChat = onOpenWallyChat,
                aiEnabled = aiEnabled,
                peakFocusWindow = peakFocusWindow,
                planAccuracySummary = planAccuracySummary,
                onExecuteWallyStoryAction = onExecuteWallyStoryAction,
                hasTags = tagsCount > 0
            )
        } else {
            ToolsHubSegment(
                goalsCount = goalsCount,
                budgetsCount = weeklyInsights.budgetProgressList.size,
                tagsCount = tagsCount,
                hasSavedTodayReview = hasSavedTodayReview,
                aiEnabled = aiEnabled,
                aiModeLabel = aiModeLabel,
                focusPinEnabled = focusPinEnabled,
                focusPinPreview = focusPinPreview,
                onToggleFocusPin = onToggleFocusPin,
                onOpenGoals = onOpenGoals,
                onOpenBudgets = { showBudgetsSheet = true },
                onOpenTags = onOpenTags,
                onOpenDailyReview = onOpenDailyReview,
                onOpenCoach = { showCoachSheet = true },
                onOpenTimer = onOpenTimer,
                onOpenDataDialog = onOpenDataDialog,
                onOpenMarkdownExport = onOpenMarkdownExport,
                onOpenWallyChat = onOpenWallyChat,
                onOpenProfileSettings = onOpenProfileSettings
            )
        }
    }

    if (showEfficiencyInfoSheet) {
        val infoSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showEfficiencyInfoSheet = false },
            sheetState = infoSheetState,
            containerColor = WalletCardBg
        ) {
            EfficiencyInfoSheetContent()
        }
    }

    if (showBudgetsSheet) {
        val budgetSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showBudgetsSheet = false },
            sheetState = budgetSheetState,
            containerColor = WalletBg
        ) {
            BudgetsManagerSheetContent(
                budgets = weeklyInsights.budgetProgressList,
                onOpenBudgetEditor = onOpenBudgetEditor,
                onDeleteBudget = onDeleteBudget,
                onReorderBudgetPriority = onReorderBudgetPriority
            )
        }
    }

    if (showCoachSheet) {
        val coachSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showCoachSheet = false },
            sheetState = coachSheetState,
            containerColor = WalletCardBg
        ) {
            CoachSheetContent(
                coach = coach,
                weeklyEfficiency = weeklyEfficiency,
                peakFocusWindow = peakFocusWindow,
                planAccuracySummary = planAccuracySummary,
                aiEnabled = aiEnabled,
                aiModeLabel = aiModeLabel,
                onAskCoach = onAskCoach,
                onDismissCoach = onDismissCoach,
                onConfirmSuggestion = onConfirmSuggestion,
                onDismissSuggestion = onDismissSuggestion,
                onTriggerAction = { action ->
                    showCoachSheet = false
                    onTriggerAction(action)
                },
                onExecuteWallyStoryAction = { action ->
                    showCoachSheet = false
                    onExecuteWallyStoryAction(action)
                },
                onOpenWallyChat = {
                    showCoachSheet = false
                    onOpenWallyChat()
                },
                onRequestDayPlan = {
                    showCoachSheet = false
                    onRequestDayPlan()
                }
            )
        }
    }
}

@Composable
private fun EfficiencyAnalyticsSegment(
    weeklyInsights: WeeklyInsightsSummary,
    weeklyEfficiency: WeeklyEfficiencySummary,
    selectedDayIndex: Int,
    onSelectDay: (Int) -> Unit,
    showActivityView: Boolean,
    onToggleActivityView: (Boolean) -> Unit,
    activeBucketFilter: com.timewallet.mvp.domain.usecase.ActivityBucket?,
    onToggleBucketFilter: (com.timewallet.mvp.domain.usecase.ActivityBucket) -> Unit,
    activeTierFilter: EfficiencyTier?,
    onToggleTierFilter: (EfficiencyTier) -> Unit,
    onOpenInfo: () -> Unit,
    onEditGoals: () -> Unit,
    onOpenCoach: () -> Unit = {},
    onOpenWallyChat: () -> Unit = {},
    aiEnabled: Boolean = false,
    peakFocusWindow: PeakFocusWindow? = null,
    planAccuracySummary: PlanAccuracySummary? = null,
    onExecuteWallyStoryAction: (WallyStoryAction) -> Unit = {},
    hasTags: Boolean = true
) {
    val appLocale = LocalAppLocale.current
    val fmt = LedgerAnalyticsCalculator::formatHoursMinutesFromSeconds
    val fmtCompact: (Long) -> String = { secs -> LedgerAnalyticsCalculator.formatCompactDurationSeconds(secs, appLocale) }
    val days = weeklyEfficiency.days
    val activityDays = weeklyEfficiency.activityDays
    val safeDayIdx = selectedDayIndex.coerceIn(0, (days.size - 1).coerceAtLeast(0))
    val selectedDay = days.getOrNull(safeDayIdx)
    val selectedActDay = activityDays.getOrNull(safeDayIdx)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Tách riêng tổng chưa gắn giờ (nếu có) theo bất biến sản phẩm, không trộn vào cột 24h.
        if (weeklyInsights.totalUntimedSeconds > 0L) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = WalletCardBg,
                border = BorderStroke(1.dp, WalletStroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr("Chưa gắn giờ (7 ngày · tách riêng)", "Untimed (7 days · separate)"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletMuted,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = fmt(weeklyInsights.totalUntimedSeconds),
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk
                    )
                }
            }
        }

        // Lớp 1: Biểu đồ 24h x 7 ngày (mặc định chia theo nhóm hoạt động thực tế; chuyển nhanh sang tầng mục tiêu).
        SoftCard(padding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("Phân bổ 24 giờ · 7 ngày", "24h Breakdown · 7 days"),
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk
                    )
                    Text(
                        text = if (showActivityView) {
                            tr("Chạm cột ngày hoặc nhóm bên dưới", "Tap a day column or group below")
                        } else {
                            tr("Chạm cột ngày hoặc tầng để lọc", "Tap a day column or tier to filter")
                        },
                        fontSize = 11.sp,
                        color = WalletMuted
                    )
                }
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(WalletMintTint)
                        .border(1.dp, WalletStroke, CircleShape)
                        .semantics { contentDescription = appLocale.tr("Giải thích 4 tầng hiệu quả 24h", "Explain the 4 efficiency tiers") }
                        .walletClickable(onClickLabel = tr("Giải thích 4 tầng thời gian", "Explain the 4 time tiers"), onClick = onOpenInfo),
                    contentAlignment = Alignment.Center
                ) {
                    Text("ⓘ", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WalletMintAccent)
                }
            }

            Spacer(modifier = Modifier.height(5.dp))

            // Chuyển góc nhìn gọn trong cùng thẻ trên surface trung tính không viền.
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(WalletSoftNeutral)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(true to tr("Hoạt động", "Activities"), false to tr("Mục tiêu", "Goals")).forEach { (isAct, label) ->
                    val isSel = showActivityView == isAct
                    WalletPill(
                        onClickLabel = tr("Xem theo $label", "View by $label"),
                        containerColor = if (isSel) WalletMint else Color.Transparent,
                        selected = isSel,
                        role = Role.Tab,
                        contentDescription = tr("Góc nhìn $label", "$label view"),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp),
                        onClick = { onToggleActivityView(isAct) }
                    ) {
                        Text(
                            text = label,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSel) Color.White else WalletMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            val activeDaysCount = days.count { it.calendarDaySeconds - it.unknownSeconds > 0L }
            val adaptiveChartHeight = when {
                activeDaysCount == 0 -> 114.dp
                activeDaysCount <= 2 -> 140.dp
                else -> 178.dp
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(adaptiveChartHeight),
                horizontalArrangement = Arrangement.spacedBy(7.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                days.forEachIndexed { idx, day ->
                    val actDay = activityDays.getOrNull(idx)
                    val isSelectedDay = idx == safeDayIdx
                    val totalDaySecs = day.calendarDaySeconds.coerceAtLeast(1L).toFloat()
                    val topLabelSecs = if (showActivityView && actDay != null) {
                        actDay.secondsFor(activeBucketFilter)
                    } else {
                        day.secondsFor(activeTierFilter)
                    }
                    val shortDayLabel = remember(day.dateLocal, appLocale) {
                        try {
                            AppTimeFormat.shortWeekday(LocalDate.parse(day.dateLocal), appLocale)
                        } catch (_: Exception) {
                            day.dateLocal.takeLast(2)
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(12.dp))
                            .walletClickable(onClickLabel = tr("Xem chi tiết ngày ${day.dateLocal}", "Inspect ${day.dateLocal}")) { onSelectDay(idx) }
                            .padding(horizontal = 1.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Bottom
                    ) {
                        Text(
                            text = compactBarLabel(topLabelSecs, appLocale),
                            fontSize = cappedSp(10.5f),
                            fontWeight = FontWeight.Bold,
                            color = if (isSelectedDay) MaterialTheme.colorScheme.primary else WalletMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        // Cột 24h sạch không viền xám lặp lại; chỉ tô khung xanh thương hiệu cho ngày đang chọn.
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(0.84f)
                                .clip(RoundedCornerShape(10.dp))
                                .then(
                                    if (isSelectedDay) {
                                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp))
                                    } else {
                                        Modifier
                                    }
                                ),
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            if (showActivityView && actDay != null) {
                                val unrecSecs = actDay.unrecordedSeconds
                                if (unrecSecs > 0L) {
                                    val wUnrec = (unrecSecs.toFloat() / totalDaySecs).coerceAtLeast(0.008f)
                                    val dimmedUnrec = activeBucketFilter != null
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .weight(wUnrec)
                                            .alpha(if (dimmedUnrec) 0.25f else 1f)
                                            .background(EfficiencyUnknownGray)
                                    )
                                }
                                val bucketsBottomUp = listOf(
                                    com.timewallet.mvp.domain.usecase.ActivityBucket.FUN_SOCIAL,
                                    com.timewallet.mvp.domain.usecase.ActivityBucket.HEALTH_LIFE,
                                    com.timewallet.mvp.domain.usecase.ActivityBucket.LEARN,
                                    com.timewallet.mvp.domain.usecase.ActivityBucket.WORK,
                                    com.timewallet.mvp.domain.usecase.ActivityBucket.SLEEP_REST
                                )
                                bucketsBottomUp.forEach { bucket ->
                                    val secs = actDay.bucketSeconds[bucket] ?: 0L
                                    if (secs > 0L) {
                                        val w = (secs.toFloat() / totalDaySecs).coerceAtLeast(0.008f)
                                        val dimmed = activeBucketFilter != null && activeBucketFilter != bucket
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(w)
                                                .alpha(if (dimmed) 0.22f else 1f)
                                                .background(Color(bucket.colorHex))
                                        )
                                    }
                                }
                            } else {
                                val tiersBottomUp = listOf(
                                    EfficiencyTier.UNKNOWN to day.unknownSeconds,
                                    EfficiencyTier.WASTE to day.wasteSeconds,
                                    EfficiencyTier.NEUTRAL to day.neutralSeconds,
                                    EfficiencyTier.GOAL to day.goalSeconds
                                )
                                tiersBottomUp.forEach { (tier, secs) ->
                                    if (secs > 0L) {
                                        val w = (secs.toFloat() / totalDaySecs).coerceAtLeast(0.008f)
                                        val dimmed = activeTierFilter != null && activeTierFilter != tier
                                        val segColor = when (tier) {
                                            EfficiencyTier.GOAL -> EfficiencyGoalMint
                                            EfficiencyTier.NEUTRAL -> EfficiencyNeutralBlue
                                            EfficiencyTier.WASTE -> EfficiencyWasteCoral
                                            EfficiencyTier.UNKNOWN -> EfficiencyUnknownGray
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .weight(w)
                                                .alpha(if (dimmed) 0.25f else 1f)
                                                .background(segColor)
                                        )
                                    }
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = shortDayLabel,
                            fontSize = cappedSp(12f),
                            fontWeight = if (isSelectedDay) FontWeight.ExtraBold else FontWeight.Medium,
                            color = if (isSelectedDay) WalletInk else WalletMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Clip
                        )
                    }
                }
            }

            if (selectedDay != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val dayTitle = remember(selectedDay.dateLocal, appLocale) {
                    runCatching {
                        AppTimeFormat.shortDate(LocalDate.parse(selectedDay.dateLocal), appLocale)
                    }.getOrDefault(selectedDay.dateLocal)
                }
                val filteredActDay = selectedActDay.takeIf { showActivityView }
                val filterLabel = when {
                    filteredActDay != null -> activeBucketFilter?.localizedLabel(appLocale) ?: tr("Đã ghi nhận", "Logged")
                    else -> activeTierFilter?.localizedLabel(appLocale) ?: tr("Đã ghi nhận", "Logged")
                }
                val shownSecs = when {
                    filteredActDay != null -> filteredActDay.secondsFor(activeBucketFilter)
                    activeTierFilter == null -> (selectedDay.calendarDaySeconds - selectedDay.unknownSeconds).coerceAtLeast(0L)
                    else -> selectedDay.secondsFor(activeTierFilter)
                }
                val zeroLabel = "0${AppTimeFormat.minuteSuffix(appLocale)}"
                val shownLabel = if (shownSecs > 0L) fmtCompact(shownSecs) else zeroLabel

                val prevCompSecs = if (filteredActDay != null) {
                    if (activeBucketFilter != null) filteredActDay.prevWeekBucketSeconds[activeBucketFilter] ?: 0L
                    else filteredActDay.prevWeekRecordedTimedSeconds
                } else 0L
                val prevDeltaPct = if (prevCompSecs >= 600L) {
                    kotlin.math.round(((shownSecs - prevCompSecs).toDouble() / prevCompSecs.toDouble()) * 100.0).toInt()
                } else null

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(WalletSoftNeutral)
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = dayTitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletMuted,
                            modifier = Modifier.weight(1f)
                        )
                        if (prevDeltaPct != null) {
                            val sign = if (prevDeltaPct > 0) "+$prevDeltaPct%" else "$prevDeltaPct%"
                            Text(
                                text = tr("$sign so với t.trước", "$sign vs last wk"),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (prevDeltaPct >= 0) WalletMintAccent else WalletMuted,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = shownLabel,
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                            letterSpacing = (-0.5).sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WalletInk,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = "/ 24h",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletMuted,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
                    }
                    Text(
                        text = "$filterLabel: $shownLabel / 24h",
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletMuted,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeDaysCount == 0) {
                        Text(
                            text = tr(
                                "Tuần này chưa có bản ghi nào — bắt đầu đo hoặc ghi lịch để thấy phân bổ 24h.",
                                "No logs yet this week — start tracking or log a session to see your 24h breakdown."
                            ),
                            fontSize = 11.sp,
                            color = WalletMuted
                        )
                    } else if (activeDaysCount == 1 && shownSecs in 1L..179L) {
                        Text(
                            text = tr(
                                "Dữ liệu ít ($shownLabel trên 1 ngày) — cần thêm ngày ghi nhận để rút ra xu hướng.",
                                "Light data ($shownLabel across 1 day) — log more days to spot reliable trends."
                            ),
                            fontSize = 11.sp,
                            color = WalletMuted
                        )
                    }

                    if (filteredActDay != null) {
                        val filteredItems = remember(filteredActDay, activeBucketFilter) {
                            filteredActDay.topItems.filter { activeBucketFilter == null || it.bucket == activeBucketFilter }
                        }
                        if (filteredItems.isNotEmpty()) {
                            filteredItems.take(4).forEach { item ->
                                val timedStr = if (item.durationSeconds > 0L) fmtCompact(item.durationSeconds) else ""
                                val untimedStr = if (item.untimedSeconds > 0L) "${fmtCompact(item.untimedSeconds)} ${tr("chưa gắn giờ", "untimed")}" else ""
                                val durCombined = listOf(timedStr, untimedStr).filter { it.isNotEmpty() }.joinToString(" · ")
                                val prefix = if (item.tagName != null) "Tag: ${item.tagName}" else item.category.localizedName(appLocale)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(Color(item.bucket.colorHex))
                                        )
                                        Text(
                                            text = when {
                                                item.tagName != null && item.tagName == item.label -> "Tag: ${item.tagName}"
                                                item.tagName != null -> "${item.label} · Tag: ${item.tagName}"
                                                item.label != prefix -> "$prefix · ${item.label}"
                                                else -> prefix
                                            },
                                            fontSize = 11.5.sp,
                                            color = WalletInk,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = durCombined,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WalletMuted,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = if (activeBucketFilter != null) {
                                    tr(
                                        "Ngày này chưa ghi nhận hoạt động thuộc nhóm ${activeBucketFilter.localizedLabel(appLocale)}.",
                                        "No ${activeBucketFilter.localizedLabel(appLocale)} activities logged on this day."
                                    )
                                } else {
                                    tr(
                                        "Chưa có hoạt động được ghi nhận trong ngày này (phần còn lại là chưa ghi nhận).",
                                        "No timed activities logged on this day (remaining hours are unlogged)."
                                    )
                                },
                                fontSize = 11.5.sp,
                                color = WalletMuted
                            )
                        }
                        if (filteredActDay.uncategorizedOrUntaggedSeconds > 0L && activeBucketFilter == null) {
                            val untaggedPrefix = if (hasTags) tr("Đã ghi nhận nhưng chưa gắn Tag", "Logged without a Tag") else tr("Đã ghi nhận khác", "Other logged time")
                            Text(
                                text = "$untaggedPrefix: ${fmtCompact(filteredActDay.uncategorizedOrUntaggedSeconds)} · ${tr("Chưa ghi nhận", "Unlogged")}: ${fmtCompact(filteredActDay.unrecordedSeconds)}",
                                fontSize = 10.5.sp,
                                color = WalletMuted
                            )
                        }
                    } else if (!showActivityView && weeklyEfficiency.totalGoalSeconds == 0L && weeklyEfficiency.totalNeutralSeconds > 0L) {
                        Text(
                            text = tr(
                                "Mục tiêu 0p không đồng nghĩa bỏ trống — phần lớn thời gian hiện nằm ở sinh hoạt & nghỉ ngơi cần thiết.",
                                "0m on goal does not mean empty — most of your logged time went to essential daily life and rest."
                            ),
                            fontSize = 11.sp,
                            color = WalletMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (showActivityView) {
                val wowText = weeklyEfficiency.weekOverWeekDeltaPercent?.let { d ->
                    val sign = if (d > 0) "+$d%" else "$d%"
                    tr(" · $sign so với tuần trước", " · $sign vs last week")
                }.orEmpty()
                Text(
                    text = tr("Phân tích hoạt động 7 ngày$wowText · Chạm để lọc", "7-day activity breakdown$wowText · Tap to filter"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WalletMuted,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                val totalsByBucket = remember(weeklyEfficiency.activityTotals) {
                    weeklyEfficiency.activityTotals.associateBy { it.bucket }
                }
                val legendCells: List<Pair<com.timewallet.mvp.domain.usecase.ActivityBucket?, String>> = listOf(
                    com.timewallet.mvp.domain.usecase.ActivityBucket.SLEEP_REST to com.timewallet.mvp.domain.usecase.ActivityBucket.SLEEP_REST.localizedShortLabel(appLocale),
                    com.timewallet.mvp.domain.usecase.ActivityBucket.WORK to com.timewallet.mvp.domain.usecase.ActivityBucket.WORK.localizedShortLabel(appLocale),
                    com.timewallet.mvp.domain.usecase.ActivityBucket.LEARN to com.timewallet.mvp.domain.usecase.ActivityBucket.LEARN.localizedShortLabel(appLocale),
                    com.timewallet.mvp.domain.usecase.ActivityBucket.HEALTH_LIFE to com.timewallet.mvp.domain.usecase.ActivityBucket.HEALTH_LIFE.localizedShortLabel(appLocale),
                    com.timewallet.mvp.domain.usecase.ActivityBucket.FUN_SOCIAL to com.timewallet.mvp.domain.usecase.ActivityBucket.FUN_SOCIAL.localizedShortLabel(appLocale),
                    null to tr("Chưa ghi nhận", "Unlogged")
                )
                legendCells.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { (bucket, label) ->
                            val stats = bucket?.let { totalsByBucket[it] }
                            val weekSecs = if (bucket == null) weeklyEfficiency.totalUnknownSeconds else (stats?.durationSeconds ?: 0L)
                            val deltaPct = stats?.deltaPercentVsPrevWeek
                            val isActive = bucket != null && activeBucketFilter == bucket
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (isActive) WalletMintTint else WalletSoftNeutral)
                                    .then(
                                        if (isActive) Modifier.border(1.2.dp, WalletMint, RoundedCornerShape(11.dp))
                                        else Modifier
                                    )
                                    .then(
                                        if (bucket != null) {
                                            Modifier
                                                .semantics { this.selected = isActive }
                                                .walletClickable(onClickLabel = tr("Lọc nhóm $label", "Filter $label")) { onToggleBucketFilter(bucket) }
                                        } else Modifier
                                    )
                                    .padding(horizontal = 8.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                val dotColor = bucket?.let { Color(it.colorHex) } ?: EfficiencyUnknownGray
                                Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(dotColor))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        color = WalletInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (deltaPct != null) {
                                        val s = if (deltaPct > 0) "+$deltaPct%" else "$deltaPct%"
                                        Text(
                                            text = tr("$s t.trước", "$s prev wk"),
                                            fontSize = 9.sp,
                                            color = WalletMuted,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                                Text(
                                    text = if (weekSecs > 0L) fmtCompact(weekSecs) else "0${AppTimeFormat.minuteSuffix(appLocale)}",
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
                val selectedBucketTotal = activeBucketFilter?.let { totalsByBucket[it] }
                if (selectedBucketTotal != null && selectedBucketTotal.topItems.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val itemsLine = selectedBucketTotal.topItems.take(3).joinToString(" · ") { it ->
                        val t = if (it.durationSeconds > 0L) fmtCompact(it.durationSeconds) else fmtCompact(it.untimedSeconds)
                        "${it.tagName ?: it.label} ($t)"
                    }
                    Text(
                        text = tr(
                            "${selectedBucketTotal.bucket.localizedLabel(appLocale)} 7 ngày: $itemsLine",
                            "7-day ${selectedBucketTotal.bucket.localizedLabel(appLocale)}: $itemsLine"
                        ),
                        fontSize = 11.sp,
                        color = WalletInk
                    )
                }
            } else {
                // Chú giải 2x2 tương tác lọc theo từng tầng (tổng cả 7 ngày).
                Text(
                    text = tr("Tổng 7 ngày theo tầng · Chạm để lọc", "7-day tier totals · Tap to filter"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WalletMuted,
                    modifier = Modifier.padding(bottom = 2.dp)
                )
                val legendItems = listOf(
                    Triple(EfficiencyTier.GOAL, EfficiencyGoalMint, weeklyEfficiency.totalGoalSeconds),
                    Triple(EfficiencyTier.NEUTRAL, EfficiencyNeutralBlue, weeklyEfficiency.totalNeutralSeconds),
                    Triple(EfficiencyTier.WASTE, EfficiencyWasteCoral, weeklyEfficiency.totalWasteSeconds),
                    Triple(EfficiencyTier.UNKNOWN, EfficiencyUnknownGray, weeklyEfficiency.totalUnknownSeconds)
                )
                legendItems.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { (tier, color, weekSecs) ->
                            val isActive = activeTierFilter == tier
                            val tierLabel = tier.localizedLabel(appLocale)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (isActive) WalletMintTint else WalletSoftNeutral)
                                    .then(
                                        if (isActive) Modifier.border(1.2.dp, WalletMint, RoundedCornerShape(11.dp))
                                        else Modifier
                                    )
                                    .semantics { this.selected = isActive }
                                    .walletClickable(onClickLabel = tr("Lọc tầng $tierLabel", "Filter $tierLabel")) { onToggleTierFilter(tier) }
                                    .padding(horizontal = 9.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(9.dp).clip(CircleShape).background(color))
                                Text(
                                    text = tierLabel,
                                    fontSize = 11.5.sp,
                                    fontWeight = if (isActive) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = WalletInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = if (weekSecs > 0L) fmtCompact(weekSecs) else "0${AppTimeFormat.minuteSuffix(appLocale)}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }
        }

        // Lớp 2: Tiến độ mục tiêu & ý nghĩa thực tế của các hoạt động khác.
        SoftCard(padding = 14.dp) {
            SectionTitle(
                text = tr("Tiến độ mục tiêu", "Goal progress"),
                actionText = tr("Sửa ›", "Edit ›"),
                onAction = onEditGoals
            )
            Spacer(modifier = Modifier.height(8.dp))
            if (weeklyEfficiency.goalItems.isEmpty()) {
                Text(
                    text = tr(
                        "Chưa đặt mục tiêu để đối chiếu. Bạn có thể chạm 'Sửa ›' để thêm mục tiêu học tập, vận động hoặc dự án.",
                        "No goals set yet. Tap 'Edit ›' to add learning, workout, or project goals."
                    ),
                    fontSize = 12.5.sp,
                    color = WalletMuted
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    weeklyEfficiency.goalItems.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = item.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = item.progressText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (item.met) MaterialTheme.colorScheme.primary else WalletMuted
                                )
                            }
                            LinearProgressIndicator(
                                progress = { item.fraction.coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp)),
                                color = Color(item.accentHex),
                                trackColor = WalletRing
                            )
                            if (!item.hintVi.isNullOrBlank()) {
                                Text(
                                    text = item.hintVi,
                                    fontSize = 11.sp,
                                    color = WalletMintAccent
                                )
                            }
                        }
                    }
                }
            }
            if (weeklyEfficiency.totalNeutralSeconds > 0L) {
                Spacer(modifier = Modifier.height(8.dp))
                val recoverySecs = weeklyEfficiency.activityTotals
                    .filter {
                        it.bucket == com.timewallet.mvp.domain.usecase.ActivityBucket.SLEEP_REST ||
                            it.bucket == com.timewallet.mvp.domain.usecase.ActivityBucket.HEALTH_LIFE
                    }
                    .sumOf { it.durationSeconds }
                val valueLine = if (recoverySecs > 0L) {
                    tr(
                        "Ngoài mục tiêu chính còn ${fmtCompact(weeklyEfficiency.totalNeutralSeconds)} sinh hoạt/phục hồi (gồm ${fmtCompact(recoverySecs)} ngủ, nghỉ, sức khỏe) — vẫn cần thiết và không phải lãng phí.",
                        "Beyond core goals, you logged ${fmtCompact(weeklyEfficiency.totalNeutralSeconds)} in daily life & recovery (${fmtCompact(recoverySecs)} sleep, rest, health) — essential, not waste."
                    )
                } else {
                    tr(
                        "Thời gian ngoài mục tiêu (${fmtCompact(weeklyEfficiency.totalNeutralSeconds)}) chủ yếu là sinh hoạt bình thường, không bị xem là kém hiệu quả.",
                        "Non-goal time (${fmtCompact(weeklyEfficiency.totalNeutralSeconds)}) reflects normal daily life, not wasted effort."
                    )
                }
                Text(
                    text = valueLine,
                    fontSize = 11.sp,
                    color = WalletMuted,
                    lineHeight = 15.5.sp
                )
            }
        }

        // Lớp 3: Wally kể từ dữ liệu — tối đa 1 phát hiện chính + tối đa 1 hành động (+ lưu ý nếu làm thay đổi cách hiểu).
        // Khi dữ liệu chỉ đủ tính tổng (wallyStory == null), ẩn phần lời kể để tránh lặp lại biểu đồ hoặc suy diễn.
        val story = weeklyEfficiency.wallyStory
        SoftCard(padding = 14.dp, tint = WalletMintTint) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(WalletMintDark)
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Text("✦ Wally", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = Color.White, maxLines = 1, softWrap = false)
                        }
                        Text(
                            text = tr("Wally kể từ dữ liệu", "Wally Data Story"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WalletInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    WalletPill(
                        onClickLabel = tr("Xem căn cứ và phân tích AI", "View evidence and AI analysis"),
                        containerColor = WalletCardBg,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        onClick = onOpenCoach
                    ) {
                        Text(
                            text = tr("Phân tích AI ›", "AI Coach ›"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMintAccent,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (story == null) {
                    Text(
                        text = tr(
                            "Đã ẩn lời kể — dữ liệu hiện tại chỉ đủ tổng hợp giờ trên biểu đồ.",
                            "Story hidden — current logs are only enough for chart totals."
                        ),
                        fontSize = 12.sp,
                        color = WalletMuted,
                        lineHeight = 17.sp
                    )
                } else {
                    Text(
                        text = story.mainFinding.ifBlank { weeklyEfficiency.actionableInsight },
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk,
                        lineHeight = 20.sp
                    )
                    story.findingDetail?.takeIf { it.isNotBlank() }?.let { detail ->
                        Text(
                            text = detail,
                            fontSize = 12.sp,
                            color = WalletMuted,
                            lineHeight = 17.sp
                        )
                    }
                    val storyAction = story.action
                    val storyActionLabel = story.actionLabel
                    if (storyAction != null && !storyActionLabel.isNullOrBlank()) {
                        Button(
                            onClick = { onExecuteWallyStoryAction(storyAction) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                            modifier = Modifier.heightIn(min = 38.dp)
                        ) {
                            Text(
                                text = storyActionLabel,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (!story.uncertaintyNote.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalletCardBg)
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = story.uncertaintyNote,
                                fontSize = 11.sp,
                                color = WalletMuted,
                                lineHeight = 15.sp
                            )
                        }
                    }
                }
            }
        }

        // Thẻ Nhịp tập trung & Độ sát kế hoạch (chỉ hiện từng chỉ số khi có đủ cặp dữ liệu hợp lệ).
        val validPeakFocus = peakFocusWindow?.takeIf { it.goalMinutes > 0L && it.sharePercent in 1..100 }
        val hasPlanAccuracy = planAccuracySummary != null && planAccuracySummary.sampleCount > 0 && planAccuracySummary.summaryText.isNotBlank()
        if (validPeakFocus != null || hasPlanAccuracy) {
            SoftCard(padding = 14.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tr("Nhịp tập trung & Độ sát kế hoạch", "Focus Rhythm & Plan Accuracy"),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WalletInk,
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                        Text(
                            text = tr("Đối chiếu ›", "Details ›"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletMintAccent,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .walletClickable(
                                    onClickLabel = tr(
                                        "Xem căn cứ Nhịp tập trung và Độ sát kế hoạch",
                                        "View Focus Rhythm & Plan Accuracy details"
                                    ),
                                    onClick = onOpenCoach
                                )
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                        )
                    }
                    if (validPeakFocus != null) {
                        val peakFormatted = LedgerAnalyticsCalculator.formatCompactDurationSeconds(validPeakFocus.goalMinutes * 60L, appLocale)
                        Text(
                            text = tr(
                                "Khung ghi nhận nhiều nhất: ${validPeakFocus.windowLabel} ($peakFormatted · ${validPeakFocus.sharePercent}% giờ hoạt động 14 ngày)",
                                "Peak logged window: ${validPeakFocus.windowLabel} ($peakFormatted · ${validPeakFocus.sharePercent}% of 14-day focus hours)"
                            ),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (hasPlanAccuracy) {
                        Text(
                            text = planAccuracySummary!!.summaryText,
                            fontSize = 13.sp,
                            color = WalletInk
                        )
                    }
                }
            }
        }

        // Phân bổ theo danh mục (thu gọn mặc định để Thống kê thoáng gọn).
        val timedTotal = remember(weeklyInsights.categoryTotals) { weeklyInsights.categoryTotals.sumOf { it.durationSeconds } }
        val slices = remember(weeklyInsights.categoryTotals, timedTotal) {
            if (timedTotal <= 0L) emptyList() else weeklyInsights.categoryTotals
                .filter { it.durationSeconds > 0L }
                .sortedByDescending { it.durationSeconds }
                .map { DonutSlice(it.category, it.durationSeconds, it.durationSeconds.toFloat() / timedTotal.toFloat()) }
        }
        InfoToggle(label = tr("Chi tiết Donut 7 ngày theo danh mục", "7-day category breakdown (Donut)")) {
            if (slices.isEmpty()) {
                Text(tr("Chưa có dữ liệu có mốc giờ trong 7 ngày qua.", "No timed logs in the past 7 days."), fontSize = 12.sp, color = WalletMuted)
            } else {
                val displaySlices = remember(slices) { capDonutSlices(slices, maxSlices = 6) }
                var selectedSliceIndex by remember(displaySlices) { mutableStateOf<Int?>(null) }
                val selectedSlice = selectedSliceIndex?.let { displaySlices.getOrNull(it) }
                val description = displaySlices.joinToString(", ") { "${it.category.localizedName(appLocale)} ${it.percent}%" }
                DonutWithLegend(
                    slices = displaySlices,
                    centerTop = selectedSlice?.let { fmt(it.seconds) } ?: fmt(timedTotal),
                    centerBottom = selectedSlice?.let { "${it.category.localizedName(appLocale)} · ${it.percent}%" } ?: tr("7 ngày", "7 days"),
                    description = tr("Phân bổ thời gian có mốc giờ trong 7 ngày: $description", "7-day timed time distribution: $description"),
                    selectedIndex = selectedSliceIndex,
                    onSelectSlice = { selectedSliceIndex = it }
                ) {
                    displaySlices.forEachIndexed { idx, slice ->
                        LegendRow(
                            label = slice.category.localizedName(appLocale),
                            value = fmt(slice.seconds),
                            dot = Color(slice.category.colorHex),
                            category = slice.category,
                            percentText = "${slice.percent}%",
                            isSelected = selectedSliceIndex == idx,
                            onClick = {
                                selectedSliceIndex = if (selectedSliceIndex == idx) null else idx
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ToolsHubSegment(
    goalsCount: Int,
    budgetsCount: Int,
    tagsCount: Int,
    hasSavedTodayReview: Boolean,
    aiEnabled: Boolean,
    aiModeLabel: String = "",
    focusPinEnabled: Boolean,
    focusPinPreview: FocusPinState,
    onToggleFocusPin: (Boolean) -> Unit,
    onOpenGoals: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenDailyReview: () -> Unit,
    onOpenCoach: () -> Unit,
    onOpenTimer: () -> Unit,
    onOpenDataDialog: () -> Unit,
    onOpenMarkdownExport: () -> Unit,
    onOpenWallyChat: () -> Unit,
    onOpenProfileSettings: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Thẻ Ghim thông báo tập trung nổi bật ở đầu trang Công cụ
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = WalletCardBg,
            border = BorderStroke(if (focusPinEnabled) 1.5.dp else 1.dp, if (focusPinEnabled) WalletMint else WalletStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(WalletMintTint),
                    contentAlignment = Alignment.Center
                ) {
                    GlyphIcon(glyph = WalletGlyph.NOTIFY, color = WalletMintAccent, size = 20.dp)
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = tr("Ghim thông báo tập trung", "Pin focus notification"),
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk
                    )
                    Text(
                        text = if (focusPinEnabled) {
                            focusPinPreview.headline
                        } else {
                            tr("Hiện việc theo lịch hoặc gợi ý từ lịch sử", "Show upcoming schedule or history hint")
                        },
                        fontSize = 12.sp,
                        color = WalletMuted,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = focusPinEnabled,
                    onCheckedChange = onToggleFocusPin,
                    colors = walletSwitchColors(WalletMint)
                )
            }
        }

        // 2. Nhóm Quản lý & Theo dõi (Lưới 2x2 ngay ngắn, cùng chiều cao mỗi hàng)
        Text(
            text = tr("KẾ HOẠCH & MỤC TIÊU", "PLANS & GOALS"),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            color = WalletMuted,
            modifier = Modifier.padding(start = 2.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGridTile(
                    glyph = WalletGlyph.GOAL,
                    title = tr("Mục tiêu", "Goals"),
                    meta = if (goalsCount > 0) tr("$goalsCount đang theo dõi", "$goalsCount active") else tr("Đặt MIN / MAX", "Set MIN / MAX"),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenGoals
                )
                ToolGridTile(
                    glyph = WalletGlyph.BARS,
                    title = tr("Ngân sách thời gian", "Time budgets"),
                    meta = if (budgetsCount > 0) tr("$budgetsCount hạn mức tuần", "$budgetsCount weekly limits") else tr("Giới hạn danh mục", "Category caps"),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenBudgets
                )
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGridTile(
                    glyph = WalletGlyph.SPARK,
                    title = tr("Tag & danh mục", "Tags & categories"),
                    meta = if (tagsCount > 0) tr("$tagsCount tag hoạt động", "$tagsCount active tags") else tr("Nhãn cá nhân", "Personal labels"),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTags
                )
                ToolGridTile(
                    glyph = WalletGlyph.BOOK,
                    title = tr("Nhìn lại ngày", "Daily review"),
                    meta = if (hasSavedTodayReview) tr("✓ Đã lưu hôm nay", "✓ Saved today") else tr("Phản tư cuối ngày", "End-of-day check-in"),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDailyReview
                )
            }
        }

        // 3. Nhóm Trợ lý & Tập trung (Lưới 2 cột + Nút mở nhanh Wally Chat)
        Text(
            text = tr("TRỢ LÝ & TẬP TRUNG", "ASSISTANT & FOCUS"),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            color = WalletMuted,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ToolGridTile(
                    glyph = WalletGlyph.WALLY_BOT,
                    title = "Wally AI Coach",
                    meta = when {
                        aiEnabled && aiModeLabel.isNotBlank() -> aiModeLabel
                        aiEnabled -> tr("Tóm tắt 5 giây · Đã bật", "5-sec summary · Enabled")
                        else -> tr("Tổng kết & gợi ý", "Summary & tips")
                    },
                    modifier = Modifier.weight(1f),
                    onClick = onOpenCoach
                )
                ToolGridTile(
                    glyph = WalletGlyph.DICE,
                    title = tr("Xúc xắc thời gian", "Time dice"),
                    meta = tr("Gợi ý phiên ngẫu nhiên", "Suggest next session"),
                    modifier = Modifier.weight(1f),
                    onClick = onOpenTimer
                )
            }
            ToolRowCard(
                glyph = WalletGlyph.WALLY_BOT,
                title = tr("Chat với Wally AI", "Chat with Wally AI"),
                subtitle = tr("Ghi nhiều hoạt động tự nhiên, hỏi dữ liệu & duyệt đề xuất", "Log naturally, query history & review proposals"),
                onClick = onOpenWallyChat
            )
        }

        // 4. Nhóm Dữ liệu & Hệ thống gộp gọn trong một thẻ có vạch phân tách mảnh
        Text(
            text = tr("DỮ LIỆU & CÀI ĐẶT", "DATA & SETTINGS"),
            fontSize = 11.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 0.6.sp,
            color = WalletMuted,
            modifier = Modifier.padding(start = 2.dp, top = 2.dp)
        )
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = WalletCardBg,
            border = BorderStroke(1.dp, WalletStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                GroupedToolRow(
                    glyph = WalletGlyph.SETTINGS,
                    title = tr("Dữ liệu & sao lưu", "Data & backup"),
                    subtitle = tr("Xuất / nhập JSON an toàn, nạp mẫu hoặc dọn dữ liệu", "Export/import JSON, load samples or clean data"),
                    onClick = onOpenDataDialog
                )
                HorizontalDivider(color = WalletStroke, modifier = Modifier.padding(horizontal = 14.dp))
                GroupedToolRow(
                    glyph = WalletGlyph.BOOK,
                    title = tr("Xuất nhật ký Markdown (Obsidian)", "Export Markdown log (Obsidian)"),
                    subtitle = tr("Tóm tắt ngày cục bộ sẵn sàng dán vào kho ghi chú", "Local day summary ready to paste into notes"),
                    onClick = onOpenMarkdownExport
                )
                HorizontalDivider(color = WalletStroke, modifier = Modifier.padding(horizontal = 14.dp))
                GroupedToolRow(
                    glyph = WalletGlyph.SETTINGS,
                    title = tr("Giao diện, Module & Quyền AI", "Theme, Modules & AI Access"),
                    subtitle = tr("Ngôn ngữ, chủ đề Sáng/Tối, module, quyền AI & tự động hóa", "Language, theme, modules, AI permissions & automation"),
                    onClick = onOpenProfileSettings
                )
            }
        }
    }
}

@Composable
private fun ToolGridTile(
    glyph: WalletGlyph,
    title: String,
    meta: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WalletCardBg,
        border = BorderStroke(1.dp, WalletStroke),
        modifier = modifier
            .heightIn(min = 98.dp)
            .walletClickable(onClickLabel = tr("Mở $title", "Open $title"), onClick = onClick)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(WalletMintTint),
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(glyph = glyph, color = WalletMint, size = 18.dp)
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    lineHeight = 17.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = meta,
                    fontSize = 11.5.sp,
                    color = WalletMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun GroupedToolRow(
    glyph: WalletGlyph,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .walletClickable(onClickLabel = tr("Mở $title", "Open $title"), onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(WalletMintTint),
            contentAlignment = Alignment.Center
        ) {
            GlyphIcon(glyph = glyph, color = WalletMint, size = 18.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WalletInk)
            Text(text = subtitle, fontSize = 12.sp, color = WalletMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        GlyphIcon(glyph = WalletGlyph.CHEVRON, color = WalletMuted, size = 18.dp)
    }
}

@Composable
private fun ToolRowCard(
    glyph: WalletGlyph,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = WalletCardBg,
        border = BorderStroke(1.dp, WalletStroke),
        modifier = Modifier
            .fillMaxWidth()
            .walletClickable(onClickLabel = tr("Mở $title", "Open $title"), onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(WalletMintTint),
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(glyph = glyph, color = WalletMint, size = 20.dp)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                Text(text = subtitle, fontSize = 12.sp, color = WalletMuted, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            GlyphIcon(glyph = WalletGlyph.CHEVRON, color = WalletMuted, size = 18.dp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EfficiencyInfoSheetContent() {
    val locale = LocalAppLocale.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = tr("Phân loại 24 giờ hiệu quả", "24h Efficiency Classification"),
            fontSize = 17.sp,
            fontWeight = FontWeight.ExtraBold,
            color = WalletInk
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(
                EfficiencyTier.GOAL.localizedLabel(locale) to EfficiencyGoalMint,
                EfficiencyTier.NEUTRAL.localizedLabel(locale) to EfficiencyNeutralBlue,
                EfficiencyTier.WASTE.localizedLabel(locale) to EfficiencyWasteCoral,
                EfficiencyTier.UNKNOWN.localizedLabel(locale) to EfficiencyUnknownGray
            ).forEach { (label, c) ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(WalletBg)
                        .border(1.dp, WalletStroke, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c))
                    Text(label, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                }
            }
        }
        Text(
            text = tr(
                "• Phi mục tiêu gồm giấc ngủ, ăn uống sinh hoạt, nghỉ ngơi phục hồi và giải trí vừa đủ — hoàn toàn không bị đánh đồng là lãng phí.\n" +
                    "• Chỉ tính Lãng phí khi chính bạn chủ động đánh dấu ở biểu mẫu hoạt động.\n" +
                    "• Chưa rõ là khoảng giờ chưa có dữ liệu chi tiết; mục chưa gắn mốc giờ luôn tách riêng, không cộng trùng.",
                "• Non-goal covers sleep, meals, daily routines, restorative rest, and moderate leisure — never mislabeled as waste.\n" +
                    "• Waste is counted only when you explicitly mark an activity as waste.\n" +
                    "• Unknown covers intervals without detailed logs; untimed entries are always kept separate."
            ),
            fontSize = 12.5.sp,
            color = WalletInk,
            lineHeight = 18.sp
        )
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WalletBg,
            border = BorderStroke(1.dp, WalletStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = tr("Cơ sở khoa học của tầng Phi mục tiêu", "Evidence behind Non-goal recovery time"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tr(
                        "• Giấc ngủ (AASM & SRS Consensus, Watson et al., 2015): người trưởng thành cần từ 7 giờ ngủ/ngày trở lên để duy trì nhận thức, miễn dịch và hạn chế sai sót.\n" +
                            "• Nghỉ phục hồi (Albulescu et al., 2022, PLOS ONE): khoảng nghỉ giữa phiên giúp tăng sinh lực (d = 0.36) và giảm mệt mỏi (d = 0.35).\n" +
                            "• Giải trí vừa đủ (Sonnentag, Effort-Recovery & Detachment): ngắt khỏi áp lực công việc giúp tái tạo tài nguyên chú ý và nâng hiệu suất hôm sau.",
                        "• Sleep (AASM & SRS Consensus, Watson et al., 2015): adults need at least 7h/day to sustain cognition, immunity, and low error rates.\n" +
                            "• Rest breaks (Albulescu et al., 2022, PLOS ONE): micro-breaks between sessions boost vigor (d = 0.36) and reduce fatigue (d = 0.35).\n" +
                            "• Detachment & leisure (Sonnentag, Effort-Recovery): disengaging from work stress restores attention for the next day."
                    ),
                    fontSize = 11.5.sp,
                    color = WalletMuted,
                    lineHeight = 16.5.sp
                )
            }
        }
    }
}

@Composable
private fun BudgetsManagerSheetContent(
    budgets: List<TimeBudgetProgress>,
    onOpenBudgetEditor: (TimeCategory?) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onReorderBudgetPriority: (String, String) -> Unit
) {
    val locale = LocalAppLocale.current
    var editSortMode by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = tr("Ngân sách tuần", "Weekly Budgets"),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (budgets.isNotEmpty()) {
                    OutlinedButton(
                        onClick = { editSortMode = !editSortMode },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (editSortMode) tr("Xong", "Done") else tr("Sắp xếp / Sửa", "Sort / Edit"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Button(
                    onClick = { onOpenBudgetEditor(null) },
                    colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(tr("+ Đặt", "+ Set"), fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (budgets.isEmpty()) {
            SoftCard {
                EmptyState(
                    glyph = WalletGlyph.BARS,
                    title = tr("Chưa có ngân sách tuần", "No weekly budgets yet"),
                    hint = tr("Đặt hạn mức để đối chiếu thực tế cho từng danh mục.", "Set a limit to track actual hours per category."),
                    actionLabel = tr("+ Tạo ngân sách", "+ Create budget"),
                    onAction = { onOpenBudgetEditor(null) }
                )
            }
        } else {
            val itemHeightsPx = remember { mutableStateMapOf<String, Float>() }
            var draggingKey by remember { mutableStateOf<String?>(null) }
            var dragOffsetY by remember { mutableFloatStateOf(0f) }
            var dropTargetIndex by remember { mutableStateOf<Int?>(null) }
            var reorderLiveMessage by remember { mutableStateOf("") }
            val spacingPx = with(LocalDensity.current) { 10.dp.toPx() }
            val draggingIndex = budgets.indexOfFirst { it.category.key == draggingKey }

            if (reorderLiveMessage.isNotBlank()) {
                Text(
                    text = reorderLiveMessage,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WalletMint,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                )
            }

            budgets.forEachIndexed { idx, item ->
                val key = item.category.key
                val isPriorityGroup = item.budget.isPriority
                val groupIndices = budgets.indices.filter { budgets[it].budget.isPriority == isPriorityGroup }
                val groupMinIdx = groupIndices.firstOrNull() ?: idx
                val groupMaxIdx = groupIndices.lastOrNull() ?: idx
                val canMoveUp = idx > groupMinIdx
                val canMoveDown = idx < groupMaxIdx
                val isDragged = draggingKey == key

                if (draggingKey != null && dropTargetIndex == idx && draggingIndex >= 0 && dropTargetIndex!! < draggingIndex) {
                    BudgetInsertionLine()
                }

                val shiftPx = when {
                    isDragged -> dragOffsetY
                    draggingKey == null || draggingIndex < 0 || dropTargetIndex == null -> 0f
                    idx in (draggingIndex + 1)..dropTargetIndex!! ->
                        -(itemHeightsPx[draggingKey] ?: 180f) - spacingPx
                    idx in dropTargetIndex!! until draggingIndex ->
                        (itemHeightsPx[draggingKey] ?: 180f) + spacingPx
                    else -> 0f
                }

                TimeBudgetItemCard(
                    progress = item,
                    compactMode = !editSortMode,
                    onEditClick = { cat -> onOpenBudgetEditor(cat) },
                    onDeleteClick = if (editSortMode) { cat -> onDeleteBudget(cat.key) } else null,
                    isBeingDragged = isDragged,
                    modifier = Modifier
                        .zIndex(if (isDragged) 10f else 0f)
                        .graphicsLayer {
                            translationY = shiftPx
                            if (isDragged) {
                                scaleX = 1.02f
                                scaleY = 1.02f
                                alpha = 0.94f
                            }
                        }
                        .onGloballyPositioned { coords ->
                            itemHeightsPx[key] = coords.size.height.toFloat()
                        },
                    dragHandleContent = if (editSortMode && groupIndices.size > 1) {
                        {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (isDragged) WalletMintTint else WalletSoftNeutral)
                                    .semantics {
                                        contentDescription = locale.tr(
                                            "Tay kéo sắp xếp ngân sách ${item.category.localizedName(locale)}",
                                            "Reorder handle for ${item.category.localizedName(locale)} budget"
                                        )
                                    }
                                    .pointerInput(key, budgets, groupMinIdx, groupMaxIdx, locale) {
                                        detectDragGestures(
                                            onDragStart = {
                                                draggingKey = key
                                                dragOffsetY = 0f
                                                dropTargetIndex = idx
                                                reorderLiveMessage = if (locale == AppLocale.EN) {
                                                    "Picked up ${item.category.localizedName(locale)}."
                                                } else {
                                                    "Đã nhấc ${item.category.localizedName(locale)}."
                                                }
                                            },
                                            onDragCancel = {
                                                draggingKey = null
                                                dragOffsetY = 0f
                                                dropTargetIndex = null
                                            },
                                            onDragEnd = {
                                                val targetIdx = dropTargetIndex
                                                val fromKey = draggingKey
                                                draggingKey = null
                                                dragOffsetY = 0f
                                                dropTargetIndex = null
                                                if (fromKey != null && targetIdx != null && targetIdx != idx && targetIdx in budgets.indices) {
                                                    val targetCat = budgets[targetIdx].category
                                                    onReorderBudgetPriority(fromKey, targetCat.key)
                                                }
                                            },
                                            onDrag = { change, dragAmount ->
                                                change.consume()
                                                dragOffsetY += dragAmount.y
                                                val heights = budgets.map { itemHeightsPx[it.category.key] ?: 180f }
                                                val nextTarget = computeDragTargetIndex(
                                                    currentIndex = idx,
                                                    dragOffsetY = dragOffsetY,
                                                    itemHeightsPx = heights,
                                                    spacingPx = spacingPx,
                                                    minIndex = groupMinIdx,
                                                    maxIndex = groupMaxIdx
                                                )
                                                if (nextTarget != dropTargetIndex) {
                                                    dropTargetIndex = nextTarget
                                                }
                                            }
                                        )
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                GlyphIcon(WalletGlyph.DRAG, color = if (isDragged) WalletMint else WalletMuted, size = 20.dp)
                            }
                        }
                    } else null,
                    extraFooterContent = if (editSortMode && groupIndices.size > 1) {
                        {
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.Start),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (canMoveUp) {
                                    Text(
                                        text = tr("↑ Lên", "↑ Move up"),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletMint,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .walletClickable(
                                                onClickLabel = tr(
                                                    "Đưa ${item.category.localizedName(locale)} lên trước",
                                                    "Move ${item.category.localizedName(locale)} up"
                                                )
                                            ) {
                                                onReorderBudgetPriority(key, budgets[idx - 1].category.key)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                if (canMoveDown) {
                                    Text(
                                        text = tr("↓ Xuống", "↓ Move down"),
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletMint,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .walletClickable(
                                                onClickLabel = tr(
                                                    "Đưa ${item.category.localizedName(locale)} xuống sau",
                                                    "Move ${item.category.localizedName(locale)} down"
                                                )
                                            ) {
                                                onReorderBudgetPriority(key, budgets[idx + 1].category.key)
                                            }
                                            .padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    } else null
                )

                if (draggingKey != null && dropTargetIndex == idx && draggingIndex >= 0 && dropTargetIndex!! > draggingIndex) {
                    BudgetInsertionLine()
                }
            }
        }
    }
}

@Composable
private fun CoachSheetContent(
    coach: CoachUiState,
    weeklyEfficiency: WeeklyEfficiencySummary,
    peakFocusWindow: PeakFocusWindow? = null,
    planAccuracySummary: PlanAccuracySummary? = null,
    aiEnabled: Boolean,
    aiModeLabel: String = "",
    onAskCoach: (Int) -> Unit,
    onDismissCoach: () -> Unit,
    onConfirmSuggestion: (Int) -> Unit,
    onDismissSuggestion: (Int) -> Unit,
    onTriggerAction: (CoachActionItem) -> Unit,
    onExecuteWallyStoryAction: (WallyStoryAction) -> Unit,
    onOpenWallyChat: () -> Unit,
    onRequestDayPlan: () -> Unit = {}
) {
    val locale = LocalAppLocale.current
    val story = weeklyEfficiency.wallyStory
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            WallyMascotAvatar(size = 40.dp, contentDescription = null)
            Column(modifier = Modifier.weight(1f)) {
                Text(tr("Phân tích & Căn cứ dữ liệu", "Analysis & Evidence"), fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = WalletInk)
                Text(
                    text = tr(
                        "Đối chiếu kỳ so sánh, ngày/phiên gốc và lý do gợi ý ngay tại đây",
                        "Compare timeframes, source sessions, and rationale right here"
                    ),
                    fontSize = 12.sp,
                    color = WalletMuted
                )
            }
        }

        // Khối 1: Căn cứ đối chiếu cục bộ (luôn sẵn sàng, người dùng không cần vào Chat hỏi lại).
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = WalletSoftNeutral,
            border = BorderStroke(1.dp, WalletStroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (story != null) {
                    Text(
                        text = tr("Phát hiện hiện tại", "Current Finding"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletMintAccent
                    )
                    Text(
                        text = story.mainFinding.ifBlank { weeklyEfficiency.actionableInsight },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletInk,
                        lineHeight = 19.sp
                    )
                    if (story.comparisonPeriodVi.isNotBlank()) {
                        Text(
                            text = tr("Kỳ so sánh: ${story.comparisonPeriodVi}", "Period: ${story.comparisonPeriodVi}"),
                            fontSize = 12.sp,
                            color = WalletMuted,
                            lineHeight = 17.sp
                        )
                    }
                    if (story.rationaleVi.isNotBlank()) {
                        Text(
                            text = tr("Lý do gợi ý: ${story.rationaleVi}", "Why: ${story.rationaleVi}"),
                            fontSize = 12.sp,
                            color = WalletInk,
                            lineHeight = 17.sp
                        )
                    }
                    if (story.evidenceItems.isNotEmpty()) {
                        HorizontalDivider(color = WalletStroke)
                        Text(
                            text = tr(
                                "Các ngày / phiên làm căn cứ (${story.evidenceItems.size})",
                                "Supporting days / sessions (${story.evidenceItems.size})"
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WalletMintAccent
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            story.evidenceItems.forEach { ev ->
                                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        text = "${ev.dateLocal} · ${ev.label}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletInk
                                    )
                                    Text(
                                        text = ev.detailVi,
                                        fontSize = 11.5.sp,
                                        color = WalletMuted,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        }
                    }
                    val action = story.action
                    val actionLabel = story.actionLabel
                    if (action != null && !actionLabel.isNullOrBlank()) {
                        Button(
                            onClick = { onExecuteWallyStoryAction(action) },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)
                        ) {
                            Text(actionLabel, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                } else {
                    Text(
                        text = tr("Chưa có phát hiện nâng cao", "No advanced patterns yet"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletMintAccent
                    )
                    Text(
                        text = tr(
                            "Dữ liệu kỳ này hiện chỉ đủ tính tổng giờ theo ngày/danh mục trên biểu đồ; chưa thấy mẫu lặp, chênh lệch cùng kỳ hay mục tiêu cần cảnh báo.",
                            "Current logs support daily/category totals on charts; no repeating drift, week-over-week shift, or at-risk goal was detected yet."
                        ),
                        fontSize = 12.5.sp,
                        color = WalletInk,
                        lineHeight = 18.sp
                    )
                }

                if (planAccuracySummary != null && (planAccuracySummary.sampleCount > 0 || !planAccuracySummary.excludedNote.isNullOrBlank())) {
                    HorizontalDivider(color = WalletStroke)
                    Text(
                        text = tr(
                            "Đối chiếu Kế hoạch vs Thực tế (${planAccuracySummary.sampleCount} phiên tập trung)",
                            "Planned vs. Actual Accuracy (${planAccuracySummary.sampleCount} focus sessions)"
                        ),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletMintAccent
                    )
                    if (planAccuracySummary.summaryText.isNotBlank()) {
                        Text(
                            text = planAccuracySummary.summaryText,
                            fontSize = 12.sp,
                            color = WalletInk,
                            lineHeight = 17.sp
                        )
                    }
                    val minSfx = AppTimeFormat.minuteSuffix(locale)
                    planAccuracySummary.sessionEvidence.take(5).forEach { ev ->
                        val sign = if (ev.deltaMinutes > 0L) "+" else ""
                        Text(
                            text = "• ${ev.dateLocal} · ${ev.title} (${ev.category.localizedName(locale)}): ${tr("KH", "Plan")} ${ev.plannedMinutes}$minSfx → ${tr("TT", "Act")} ${ev.actualMinutes}$minSfx ($sign${ev.deltaMinutes}$minSfx)",
                            fontSize = 11.5.sp,
                            color = WalletMuted,
                            lineHeight = 16.sp
                        )
                    }
                    planAccuracySummary.excludedNote?.takeIf { it.isNotBlank() }?.let { excl ->
                        Text(
                            text = excl,
                            fontSize = 11.sp,
                            color = WalletMuted,
                            lineHeight = 15.sp
                        )
                    }
                }

                if (peakFocusWindow != null && peakFocusWindow.goalMinutes > 0L) {
                    val fmtPeak = LedgerAnalyticsCalculator.formatCompactDurationSeconds(peakFocusWindow.goalMinutes * 60L, locale)
                    Text(
                        text = tr(
                            "Khung ghi nhận nhiều nhất 14 ngày: ${peakFocusWindow.windowLabel} ($fmtPeak · ${peakFocusWindow.sharePercent}% giờ hoạt động chính).",
                            "14-day peak window: ${peakFocusWindow.windowLabel} ($fmtPeak · ${peakFocusWindow.sharePercent}% of focus hours)."
                        ),
                        fontSize = 11.5.sp,
                        color = WalletMuted,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        HorizontalDivider(color = WalletStroke)
        Text(
            text = when {
                aiEnabled && aiModeLabel.isNotBlank() -> "Wally AI Coach · $aiModeLabel"
                aiEnabled -> "Wally AI Coach"
                else -> tr(
                    "Phân tích sâu bằng AI (tùy chọn — số liệu đối chiếu đã hiện đầy đủ ở trên)",
                    "Deep AI analysis (optional — verified stats are already shown above)"
                )
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = WalletMuted
        )
        val hasCoachSelection = coach.requested || coach.loading
        val isTodaySelected = !hasCoachSelection || coach.rangeDays <= 1
        val isWeekSelected = hasCoachSelection && coach.rangeDays > 1
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (isTodaySelected) {
                Button(
                    onClick = { onAskCoach(1) },
                    enabled = !(coach.loading && coach.rangeDays <= 1),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                ) { Text(tr("✦ Hôm nay", "✦ Today"), fontWeight = FontWeight.Bold) }
            } else {
                OutlinedButton(
                    onClick = { onAskCoach(1) },
                    enabled = !(coach.loading && coach.rangeDays <= 1),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                ) { Text(tr("✦ Hôm nay", "✦ Today"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            }
            if (isWeekSelected) {
                Button(
                    onClick = { onAskCoach(7) },
                    enabled = !(coach.loading && coach.rangeDays > 1),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                ) { Text(tr("✦ 7 ngày qua", "✦ Last 7 days"), fontWeight = FontWeight.Bold) }
            } else {
                OutlinedButton(
                    onClick = { onAskCoach(7) },
                    enabled = !(coach.loading && coach.rangeDays > 1),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                ) { Text(tr("✦ 7 ngày qua", "✦ Last 7 days"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            }
        }
        OutlinedButton(
            onClick = onRequestDayPlan,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)
        ) {
            Text(tr("✦ Gợi ý lịch cả ngày (vào Lịch trình)", "✦ Plan full day (add to Schedule)"), fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = WalletMintAccent)
        }
        if (!aiEnabled) {
            OutlinedButton(
                onClick = onOpenWallyChat,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 42.dp)
            ) {
                Text(tr("Mở Chat Wally ›", "Open Wally Chat ›"), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        if (coach.requested || coach.loading) {
            CoachPanel(
                coach = coach,
                onDismiss = onDismissCoach,
                onConfirmSuggestion = onConfirmSuggestion,
                onDismissSuggestion = onDismissSuggestion,
                onTriggerAction = onTriggerAction
            )
        }
    }
}

/** Đường vạch vị trí chèn mục tiêu khi đang kéo thẻ ngân sách. */
@Composable
private fun BudgetInsertionLine() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(WalletMint)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(WalletMint)
        )
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(WalletMint)
        )
    }
}
