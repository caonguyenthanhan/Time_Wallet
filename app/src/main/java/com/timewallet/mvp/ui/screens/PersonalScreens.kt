package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.GoalGroupState
import com.timewallet.mvp.domain.model.GoalKind
import com.timewallet.mvp.domain.model.GoalPeriod
import com.timewallet.mvp.domain.model.GoalTargetType
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.usecase.CoachActionItem
import com.timewallet.mvp.domain.usecase.CoachBrief
import com.timewallet.mvp.domain.usecase.CoachSuggestion
import com.timewallet.mvp.domain.usecase.GoalDisplayMath
import com.timewallet.mvp.domain.usecase.GoalRules
import com.timewallet.mvp.domain.usecase.TagRules
import com.timewallet.mvp.domain.usecase.TimeRange
import com.timewallet.mvp.ui.CoachUiState
import com.timewallet.mvp.ui.GoalEditorState
import com.timewallet.mvp.ui.TagManagerState
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletClarificationBg
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletDivider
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
import com.timewallet.mvp.ui.theme.WalletWarningBorder
import com.timewallet.mvp.ui.theme.WalletWarningText

private val ErrorRed: Color @Composable get() = WalletDangerText

/** Chip chọn có vùng chạm >= 48dp, biểu tượng vector danh mục/hành động tùy chọn và trạng thái chọn cho TalkBack. */
@Composable
fun ChoiceChip(
    text: String,
    selected: Boolean,
    description: String,
    leadingCategory: TimeCategory? = null,
    leadingGlyph: WalletGlyph? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) WalletMint else WalletCardBg)
            .border(BorderStroke(1.dp, if (selected) WalletMint else WalletStroke), RoundedCornerShape(14.dp))
            .semantics {
                contentDescription = description
                role = Role.RadioButton
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (selected) {
            GlyphIcon(WalletGlyph.CONFIRM, color = Color.White, size = 14.dp)
        }
        when {
            leadingCategory != null -> CategoryIcon(
                category = leadingCategory,
                size = 15.dp,
                tint = if (selected) Color.White else WalletMint
            )
            leadingGlyph != null -> GlyphIcon(
                glyph = leadingGlyph,
                color = if (selected) Color.White else WalletMint,
                size = 15.dp
            )
        }
        Text(
            text = text,
            fontSize = 13.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else WalletInk
        )
    }
}

@Composable
fun SmallLabel(text: String) {
    Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = WalletMuted)
}

/** Dãy Category 9 nhóm (dùng khi tạo Tag, mục tiêu theo nhóm, đổi nhóm). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChoiceRow(selectedKey: String?, onSelect: (String) -> Unit) {
    val appLocale = LocalAppLocale.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        TimeCategory.entries.forEach { c ->
            val catName = c.localizedName(appLocale)
            ChoiceChip(
                text = catName,
                selected = selectedKey == c.key,
                description = tr("Nhóm $catName", "$catName category"),
                leadingCategory = c
            ) { onSelect(c.key) }
        }
    }
}

/**
 * Chọn Tag ít thao tác: Tag gần đây / thường dùng trước (do [TagRules.suggestions]), ô tìm chỉ hiện khi có nhiều Tag.
 * Bấm lại Tag đang chọn = bỏ chọn.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagPicker(
    suggestions: List<Tag>,
    allActiveTags: List<Tag>,
    selectedTagId: String?,
    query: String,
    onQueryChange: (String) -> Unit,
    onSelect: (String?) -> Unit,
    onCreateClick: (() -> Unit)?
) {
    val searching = query.isNotBlank()
    val shown = if (searching) TagRules.search(allActiveTags, query) else suggestions
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        shown.forEach { t ->
            ChoiceChip(
                text = t.name,
                selected = selectedTagId == t.id,
                description = "Tag ${t.name}",
                leadingCategory = t.category
            ) { onSelect(t.id) }
        }
        if (onCreateClick != null) {
            ChoiceChip(tr("Tag mới", "New tag"), false, tr("Tạo Tag mới", "Create new tag"), leadingGlyph = WalletGlyph.PLUS, onClick = onCreateClick)
        }
    }
    if (allActiveTags.size > suggestions.size || searching) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            label = { Text(tr("Tìm Tag", "Search tags")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        if (searching && shown.isEmpty()) {
            Text(tr("Không thấy Tag nào. Bấm \"＋ Tag mới\" để tạo.", "No matching tags. Tap \"＋ New tag\" to create one."), fontSize = 12.sp, color = WalletMuted)
        }
    }
}

// ------------------------------------------------------------------------------------------------ thẻ Mục tiêu & Coach (Tổng quan)

@Composable
fun GoalProgressRow(summary: GoalRules.Summary) {
    val p = summary.progress
    val g = summary.latest
    val locale = LocalAppLocale.current
    val labels = if (locale == AppLocale.VI) GoalDisplayMath.rowLabels(summary) else GoalDisplayMath.rowLabels(summary, locale)
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(summary.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WalletInk, modifier = Modifier.weight(1f))
            Text(labels.headerTargetText, fontSize = 12.sp, color = WalletMuted)
        }
        if (p != null) {
            LinearProgressIndicator(
                progress = { p.fraction },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    .semantics { contentDescription = labels.accessibilityText },
                color = if (g.kind == GoalKind.MAX && !p.met) Color(0xFFD97706) else WalletMintAccent,
                trackColor = WalletUntrackedBar
            )
            Text("${labels.progressText} · ${labels.statusText}", fontSize = 12.sp, color = WalletMuted)
        } else {
            Text(labels.statusText, fontSize = 12.sp, color = WalletMuted)
        }
    }
}

@Composable
fun PersonalHubCard(
    goalSummaries: List<GoalRules.Summary>,
    coach: CoachUiState,
    aiEnabled: Boolean,
    onOpenGoals: () -> Unit,
    onOpenTags: () -> Unit,
    onAskCoach: (Int) -> Unit,
    onDismissCoach: () -> Unit,
    onConfirmSuggestion: (Int) -> Unit,
    onDismissSuggestion: (Int) -> Unit,
    onTriggerAction: (CoachActionItem) -> Unit = {}
) {
    SoftCard(modifier = Modifier.padding(top = 12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GlyphIcon(WalletGlyph.GOAL, color = WalletMintAccent, size = 18.dp)
                Box(modifier = Modifier.weight(1f)) {
                    SectionTitle(text = tr("Mục tiêu của bạn", "Your Goals"), actionText = tr("Quản lý", "Manage"), onAction = onOpenGoals)
                }
            }
            if (goalSummaries.isEmpty()) {
                Text(
                    tr(
                        "Đặt mục tiêu theo hoạt động (Tag) hoặc nhóm, ví dụ \"Chạy bộ ít nhất 30 phút mỗi ngày\". Wally sẽ theo dõi tiến độ giúp bạn.",
                        "Set targets by Tag or category, e.g. \"Exercise at least 30 min/day\". Wally tracks your progress automatically."
                    ),
                    fontSize = 12.5.sp, color = WalletMuted
                )
                Button(
                    onClick = onOpenGoals,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("＋ Tạo mục tiêu", "＋ New goal"), fontWeight = FontWeight.Bold) }
            } else {
                goalSummaries.take(3).forEach { GoalProgressRow(it) }
            }

            // Khối Spotlight riêng cho Wally AI Coach: tách biệt rõ khỏi phần số liệu thô.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(WalletMintTint)
                    .border(BorderStroke(1.2.dp, WalletStroke), RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WallyMascotAvatar(
                        size = 40.dp,
                        contentDescription = null
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Wally AI Coach",
                                fontSize = 15.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WalletInk
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(if (aiEnabled) WalletMintDark else WalletSoftNeutral)
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (aiEnabled) tr("✦ AI Bật", "✦ AI On") else tr("Số liệu máy", "Local stats"),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (aiEnabled) Color.White else WalletMuted,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Text(
                            text = tr("Tóm tắt 5 giây · Điểm sáng · Action items", "5-sec brief · Highlights · Action items"),
                            fontSize = 12.sp,
                            color = WalletMuted
                        )
                    }
                }

                val hasCoachSelection = coach.requested || coach.loading
                val isTodaySelected = !hasCoachSelection || coach.rangeDays <= 1
                val isWeekSelected = hasCoachSelection && coach.rangeDays > 1
                FlowRow2 {
                    if (isTodaySelected) {
                        Button(
                            onClick = { onAskCoach(1) },
                            enabled = !(coach.loading && coach.rangeDays <= 1),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(tr("✦ Hôm nay", "✦ Today"), fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(
                            onClick = { onAskCoach(1) },
                            enabled = !(coach.loading && coach.rangeDays <= 1),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WalletMintAccent.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = WalletCardBg,
                                contentColor = WalletMintAccent
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(tr("✦ Hôm nay", "✦ Today"), fontWeight = FontWeight.Bold) }
                    }
                    if (isWeekSelected) {
                        Button(
                            onClick = { onAskCoach(7) },
                            enabled = !(coach.loading && coach.rangeDays > 1),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(tr("✦ 7 ngày qua", "✦ Last 7 days"), fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(
                            onClick = { onAskCoach(7) },
                            enabled = !(coach.loading && coach.rangeDays > 1),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, WalletMintAccent.copy(alpha = 0.55f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = WalletCardBg,
                                contentColor = WalletMintAccent
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) { Text(tr("✦ 7 ngày qua", "✦ Last 7 days"), fontWeight = FontWeight.Bold) }
                    }
                    TextButton(onClick = onOpenTags, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Quản lý Tag", "Tags")) }
                }

                if (!aiEnabled && !coach.requested) {
                    Text(
                        tr(
                            "Số liệu do ứng dụng tính sẵn. Bật AI trong ⚙ để Wally tóm tắt ngắn gọn và gợi ý action item.",
                            "Metrics are computed locally. Enable AI in ⚙ for concise summaries and action items."
                        ),
                        fontSize = 12.sp,
                        color = WalletMuted
                    )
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlowRow2(content: @Composable () -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) { content() }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CoachPanel(
    coach: CoachUiState,
    onDismiss: () -> Unit,
    onConfirmSuggestion: (Int) -> Unit,
    onDismissSuggestion: (Int) -> Unit,
    onTriggerAction: (CoachActionItem) -> Unit = {}
) {
    val activeBrief: CoachBrief? = coach.brief ?: coach.story?.let { raw ->
        val clean = raw.trim()
        if (clean.isEmpty()) null else CoachBrief(headline = clean)
    }
    val hasAiCard = activeBrief != null
    var factsExpanded by remember(hasAiCard, coach.rangeDays) { mutableStateOf(!hasAiCard) }
    val checkedActions = remember(activeBrief) { mutableStateMapOf<Int, Boolean>() }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(WalletCardBg)
            .border(BorderStroke(1.dp, WalletStroke), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Thanh tiêu đề mang dấu ấn riêng của Wally AI
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(WalletMintTint)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = if (coach.rangeDays <= 1) {
                        tr("✦ WALLY AI · HÔM NAY", "✦ WALLY AI · TODAY")
                    } else {
                        tr("✦ WALLY AI · ${coach.rangeDays} NGÀY QUA", "✦ WALLY AI · LAST ${coach.rangeDays} DAYS")
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletMintAccent,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = tr("Đóng ✕", "Close ✕"),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                color = WalletMuted,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .walletClickable(onClickLabel = tr("Đóng phân tích Wally", "Close Wally brief"), onClick = onDismiss)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        if (coach.loading) {
            Text(
                text = tr(
                    "✦ Wally đang tóm tắt dữ liệu và chọn gợi ý hành động…",
                    "✦ Wally is summarizing your logs and preparing action items…"
                ),
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = WalletMintAccent
            )
        }

        // Thẻ đầu ra AI có cấu trúc: Tóm tắt 1 dòng -> Điểm sáng -> Lưu ý -> Action Items
        if (activeBrief != null) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(WalletSoftNeutral)
                    .border(BorderStroke(1.dp, WalletStroke), RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(22.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(WalletMint)
                    )
                    Text(
                        text = activeBrief.headline,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (activeBrief.highlights.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        activeBrief.highlights.forEach { bullet ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(WalletMint)
                                )
                                Text(
                                    text = bullet,
                                    fontSize = 13.sp,
                                    color = WalletInk,
                                    lineHeight = 18.5.sp,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                activeBrief.watchout?.takeIf { it.isNotBlank() }?.let { noteLine ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WalletClarificationBg)
                            .border(BorderStroke(1.dp, WalletWarningBorder), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = tr("Lưu ý:", "Watchout:"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WalletWarningText
                        )
                        Text(
                            text = noteLine,
                            fontSize = 12.5.sp,
                            color = WalletInk,
                            lineHeight = 17.5.sp,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (activeBrief.actionItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text(
                        text = tr("◆ ACTION ITEMS · BẠN TỰ QUYẾT ĐỊNH", "◆ ACTION ITEMS · YOU DECIDE"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletMintAccent
                    )
                    activeBrief.actionItems.forEachIndexed { idx, action ->
                        val isDone = checkedActions[idx] == true
                        ActionItemCard(
                            action = action,
                            checked = isDone,
                            onToggleCheck = { checkedActions[idx] = !isDone },
                            onActionClick = { onTriggerAction(action) }
                        )
                    }
                }
            }
        }

        coach.note?.let { Text(it, fontSize = 12.5.sp, color = WalletMuted) }

        coach.suggestions.forEachIndexed { i, s ->
            SuggestionCard(s, onConfirm = { onConfirmSuggestion(i) }, onDismiss = { onDismissSuggestion(i) })
        }

        if (coach.facts.isNotEmpty()) {
            HorizontalDivider(color = WalletDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .walletClickable(
                        onClickLabel = if (factsExpanded) {
                            tr("Thu gọn số liệu ứng dụng", "Collapse app facts")
                        } else {
                            tr("Xem số liệu ứng dụng tính", "Expand app facts")
                        }
                    ) { factsExpanded = !factsExpanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tr(
                        "Số liệu xác thực từ ứng dụng (${coach.facts.size})",
                        "App-verified facts (${coach.facts.size})"
                    ),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletMuted,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (factsExpanded) tr("Thu gọn ▴", "Hide ▴") else tr("Đối chiếu ▾", "Inspect ▾"),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletMintAccent
                )
            }
            if (factsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    coach.facts.forEach { Text("• $it", fontSize = 12.5.sp, color = WalletInk, lineHeight = 17.5.sp) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActionItemCard(
    action: CoachActionItem,
    checked: Boolean,
    onToggleCheck: () -> Unit,
    onActionClick: () -> Unit
) {
    val locale = LocalAppLocale.current
    val ctaLabel = action.kind.localizedCta(locale)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (checked) WalletSoftNeutral else WalletCardBg)
            .border(
                BorderStroke(1.dp, WalletStroke),
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .walletClickable(
                    onClickLabel = if (checked) {
                        tr("Bỏ đánh dấu ${action.title}", "Uncheck ${action.title}")
                    } else {
                        tr("Đánh dấu xong ${action.title}", "Mark done ${action.title}")
                    },
                    onClick = onToggleCheck
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (checked) WalletMint else WalletCardBg)
                    .border(BorderStroke(1.5.dp, if (checked) WalletMint else WalletStroke), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (checked) {
                    GlyphIcon(WalletGlyph.CONFIRM, color = Color.White, size = 13.dp)
                }
            }
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = action.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = if (checked) WalletMuted else WalletInk,
                textDecoration = if (checked) TextDecoration.LineThrough else TextDecoration.None,
                lineHeight = 18.sp
            )
            val metaParts = listOfNotNull(
                action.targetLabel,
                action.durationMinutes?.let { TimeRange.formatDuration(it, locale) }
            )
            if (metaParts.isNotEmpty()) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    metaParts.forEach { tagText ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(WalletMintTint)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = tagText,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WalletMintAccent,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(WalletMintTint)
                .walletClickable(onClickLabel = "$ctaLabel: ${action.title}", onClick = onActionClick)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$ctaLabel →",
                fontSize = 11.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletMintAccent,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun SuggestionCard(s: CoachSuggestion, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    val locale = LocalAppLocale.current
    val per = if (s.period == GoalPeriod.DAY) tr("ngày", "day") else tr("tuần", "week")
    val kind = if (s.kind == GoalKind.MIN) tr("ít nhất", "at least") else tr("tối đa", "at most")
    val durTxt = TimeRange.formatDuration((s.targetSeconds / 60).toInt(), locale)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(WalletSoftNeutral)
            .border(BorderStroke(1.dp, WalletStroke), RoundedCornerShape(14.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(tr("✦ Gợi ý mục tiêu (chưa tạo)", "✦ Suggested goal (not created yet)"), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, color = WalletMintAccent)
        Text("${s.targetLabel}: $kind $durTxt/$per", fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onConfirm, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("✓ Tạo mục tiêu", "✓ Create goal")) }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Bỏ qua", "Dismiss")) }
        }
    }
}

// ------------------------------------------------------------------------------------------------ Quản lý Tag

@Composable
fun TagManagerDialog(
    state: TagManagerState,
    tags: List<Tag>,
    onChange: ((TagManagerState) -> TagManagerState) -> Unit,
    onCreate: () -> Unit,
    onRename: (String) -> Unit,
    onSetCategory: (String, String) -> Unit,
    onArchive: (String) -> Unit,
    onRestore: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val active = tags.filter { !it.isArchived }.sortedBy { it.nameKey }
    val archived = tags.filter { it.isArchived }.sortedBy { it.nameKey }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Tag của bạn", "Your tags"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    tr(
                        "Nhóm là loại chung; Tag là hoạt động cụ thể của bạn (Chạy bộ, Đọc sách, Chơi game). Đổi tên hoặc lưu trữ Tag không làm mất lịch sử.",
                        "Categories are broad buckets; Tags are your specific activities (Running, Reading, Gaming). Renaming or archiving a tag preserves history."
                    ),
                    fontSize = 12.sp, color = WalletMuted
                )
                SmallLabel(tr("Tag mới", "New tag"))
                OutlinedTextField(
                    value = state.newName,
                    onValueChange = { v -> onChange { it.copy(newName = v.take(TagRules.MAX_NAME_LENGTH)) } },
                    label = { Text(tr("Tên Tag", "Tag name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                CategoryChoiceRow(state.newCategoryKey) { k -> onChange { it.copy(newCategoryKey = k) } }
                Button(
                    onClick = onCreate,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(tr("Tạo Tag", "Create tag"), fontWeight = FontWeight.Bold) }
                state.error?.let {
                    Text(it, color = ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { contentDescription = appLocale.tr("Lỗi: $it", "Error: $it") })
                }

                SmallLabel(tr("Đang dùng (${active.size})", "Active (${active.size})"))
                if (active.isEmpty()) Text(tr("Chưa có Tag nào.", "No tags yet."), fontSize = 12.5.sp, color = WalletMuted)
                active.forEach { t ->
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WalletSoftNeutral).padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            CategoryIcon(category = t.category, size = 16.dp, tint = WalletMintAccent)
                            Text(t.name, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                        }
                        Text(tr("Nhóm: ${t.category.localizedName(appLocale)}", "Category: ${t.category.localizedName(appLocale)}"), fontSize = 11.5.sp, color = WalletMuted)
                        if (state.renamingId == t.id) {
                            OutlinedTextField(
                                value = state.renameText,
                                onValueChange = { v -> onChange { it.copy(renameText = v.take(TagRules.MAX_NAME_LENGTH)) } },
                                label = { Text(tr("Tên mới", "New name")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { onRename(t.id) }, shape = RoundedCornerShape(12.dp), colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White), modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Lưu tên", "Save name")) }
                                TextButton(onClick = { onChange { it.copy(renamingId = null) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Hủy", "Cancel")) }
                            }
                        } else if (state.recategorizingId == t.id) {
                            CategoryChoiceRow(t.category.key) { k -> onSetCategory(t.id, k) }
                            TextButton(onClick = { onChange { it.copy(recategorizingId = null) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Hủy", "Cancel")) }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                TextButton(onClick = { onChange { it.copy(renamingId = t.id, renameText = t.name, recategorizingId = null) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Đổi tên", "Rename"), fontSize = 12.5.sp) }
                                TextButton(onClick = { onChange { it.copy(recategorizingId = t.id, renamingId = null) } }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Đổi nhóm", "Category"), fontSize = 12.5.sp) }
                                TextButton(onClick = { onArchive(t.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Lưu trữ", "Archive"), fontSize = 12.5.sp) }
                            }
                        }
                    }
                }
                if (archived.isNotEmpty()) {
                    TextButton(onClick = { onChange { it.copy(showArchived = !it.showArchived) } }, modifier = Modifier.heightIn(min = 48.dp)) {
                        Text(
                            if (state.showArchived) tr("Ẩn Tag đã lưu trữ (${archived.size})", "Hide archived tags (${archived.size})")
                            else tr("Hiện Tag đã lưu trữ (${archived.size})", "Show archived tags (${archived.size})")
                        )
                    }
                    if (state.showArchived) {
                        archived.forEach { t ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CategoryIcon(category = t.category, size = 15.dp, tint = WalletMuted)
                                Text(t.name, fontSize = 13.sp, color = WalletMuted, modifier = Modifier.weight(1f))
                                TextButton(onClick = { onRestore(t.id) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Khôi phục", "Restore")) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Xong", "Done"), fontWeight = FontWeight.Bold) } }
    )
}

// ------------------------------------------------------------------------------------------------ Mục tiêu

@Composable
fun GoalsDialog(
    summaries: List<GoalRules.Summary>,
    onCreate: () -> Unit,
    onEdit: (String) -> Unit,
    onPause: (String) -> Unit,
    onResume: (String) -> Unit,
    onEnd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var confirmEnd by remember { mutableStateOf<String?>(null) }
    confirmEnd?.let { gid ->
        AlertDialog(
            onDismissRequest = { confirmEnd = null },
            containerColor = WalletCardBg,
            title = { Text(tr("Kết thúc mục tiêu?", "End goal?"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
            text = { Text(tr("Mục tiêu sẽ dừng từ hôm nay. Dữ liệu hoạt động và tiến độ trước đó được giữ nguyên.", "This goal will stop starting today. Past records and progress stay intact."), fontSize = 12.sp, color = WalletMuted) },
            confirmButton = { Button(onClick = { onEnd(gid); confirmEnd = null }, colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)) { Text(tr("Kết thúc", "End goal"), fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { confirmEnd = null }) { Text(tr("Hủy", "Cancel")) } }
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlyphIcon(WalletGlyph.GOAL, color = WalletMintAccent, size = 20.dp)
                Text(tr("Mục tiêu thời gian", "Time goals"), fontWeight = FontWeight.ExtraBold, color = WalletInk)
            }
        },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (summaries.isEmpty()) Text(tr("Chưa có mục tiêu nào.", "No goals yet."), fontSize = 13.sp, color = WalletMuted)
                summaries.forEach { s ->
                    Column(modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(WalletSoftNeutral).padding(10.dp)) {
                        GoalProgressRow(s)
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            TextButton(onClick = { onEdit(s.groupId) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Sửa", "Edit"), fontSize = 12.5.sp) }
                            if (s.state == GoalGroupState.PAUSED) TextButton(onClick = { onResume(s.groupId) }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Tiếp tục", "Resume"), fontSize = 12.5.sp) }
                            else TextButton(onClick = { onPause(s.groupId) }, modifier = Modifier.heightIn(min = 48.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    GlyphIcon(WalletGlyph.PAUSE, color = WalletMintAccent, size = 14.dp)
                                    Text(tr("Tạm dừng", "Pause"), fontSize = 12.5.sp)
                                }
                            }
                            TextButton(onClick = { confirmEnd = s.groupId }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Kết thúc", "End"), fontSize = 12.5.sp) }
                        }
                    }
                }
                Button(
                    onClick = onCreate,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        GlyphIcon(WalletGlyph.PLUS, color = Color.White, size = 16.dp)
                        Text(tr("Mục tiêu mới", "New goal"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close"), fontWeight = FontWeight.Bold) } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalEditorDialog(
    state: GoalEditorState,
    activeTags: List<Tag>,
    onChange: ((GoalEditorState) -> GoalEditorState) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val editing = state.editingGroupId != null
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(if (editing) tr("Sửa mục tiêu", "Edit goal") else tr("Mục tiêu mới", "New goal"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!editing) {
                    SmallLabel(tr("Áp dụng cho", "Apply to"))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ChoiceChip(tr("Hoạt động (Tag)", "Activity (Tag)"), state.targetType == GoalTargetType.TAG, tr("Mục tiêu theo Tag", "Goal by tag")) { onChange { it.copy(targetType = GoalTargetType.TAG, targetKey = null) } }
                        ChoiceChip(tr("Nhóm", "Category"), state.targetType == GoalTargetType.CATEGORY, tr("Mục tiêu theo nhóm", "Goal by category")) { onChange { it.copy(targetType = GoalTargetType.CATEGORY, targetKey = null) } }
                    }
                    if (state.targetType == GoalTargetType.TAG) {
                        if (activeTags.isEmpty()) Text(tr("Chưa có Tag. Hãy tạo Tag (ví dụ \"Chạy bộ\") trong Quản lý Tag trước.", "No tags yet. Create a tag (e.g. \"Running\") in Tag Manager first."), fontSize = 12.5.sp, color = WalletMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            activeTags.forEach { t ->
                                ChoiceChip(t.name, state.targetKey == t.id, "Tag ${t.name}", leadingCategory = t.category) {
                                    onChange { it.copy(targetKey = t.id) }
                                }
                            }
                        }
                    } else {
                        CategoryChoiceRow(state.targetKey) { k -> onChange { it.copy(targetKey = k) } }
                    }
                }
                SmallLabel(tr("Loại mục tiêu", "Goal type"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip(tr("Ít nhất", "At least"), state.kind == GoalKind.MIN, tr("Đạt tối thiểu", "Minimum target")) { onChange { it.copy(kind = GoalKind.MIN) } }
                    ChoiceChip(tr("Tối đa", "At most"), state.kind == GoalKind.MAX, tr("Giới hạn tối đa", "Maximum cap")) { onChange { it.copy(kind = GoalKind.MAX) } }
                }
                SmallLabel(tr("Kỳ", "Period"))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChoiceChip(tr("Mỗi ngày", "Daily"), state.period == GoalPeriod.DAY, tr("Theo ngày", "Daily period")) { onChange { it.copy(period = GoalPeriod.DAY) } }
                    ChoiceChip(tr("Mỗi tuần", "Weekly"), state.period == GoalPeriod.WEEK, tr("Theo tuần Thứ Hai đến Chủ Nhật", "Monday to Sunday week")) { onChange { it.copy(period = GoalPeriod.WEEK) } }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = state.hoursText,
                        onValueChange = { v -> onChange { it.copy(hoursText = v.filter(Char::isDigit).take(3)) } },
                        label = { Text(tr("Giờ", "Hours")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = state.minutesText,
                        onValueChange = { v -> onChange { it.copy(minutesText = v.filter(Char::isDigit).take(2)) } },
                        label = { Text(tr("Phút", "Minutes")) }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f)
                    )
                }
                if (editing) Text(tr("Thay đổi áp dụng từ hôm nay; dữ liệu và tiến độ trước đó không đổi.", "Changes take effect today; earlier records and progress stay unchanged."), fontSize = 12.sp, color = WalletMuted)
                state.error?.let {
                    Text(it, color = ErrorRed, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.semantics { contentDescription = appLocale.tr("Lỗi: $it", "Error: $it") })
                }
            }
        },
        confirmButton = { Button(onClick = onSave, colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)) { Text(tr("Lưu", "Save"), fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Hủy", "Cancel")) } }
    )
}
