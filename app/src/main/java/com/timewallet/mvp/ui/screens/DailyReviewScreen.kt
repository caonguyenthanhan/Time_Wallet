package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.model.ActivityReviewNote
import com.timewallet.mvp.domain.model.DailyReviewSnapshot
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.usecase.DailyReviewAssistant
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDivider
import com.timewallet.mvp.ui.theme.WalletInfoBg
import com.timewallet.mvp.ui.theme.WalletInfoText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletMint
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMintSoft
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun DailyReviewScreen(
    todayDateLocal: String,
    snapshot: DailyReviewSnapshot,
    onBackToDashboard: () -> Unit,
    onSelectPreviousDay: () -> Unit,
    onSelectNextDay: () -> Unit,
    onSelectToday: () -> Unit,
    onOpenBudgetEditor: (TimeCategory?) -> Unit,
    onSaveActivityNote: (recordId: String, dateLocal: String, outcomeNote: String, feynmanExplanation: String) -> Unit,
    onSaveFullDailyReview: (
        dateLocal: String,
        summaryText: String,
        question1: String,
        question2: String,
        answer1: String,
        answer2: String,
        generalNote: String,
        pendingActivityNotes: List<ActivityReviewNote>
    ) -> Unit,
    onExportJsonClick: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val dateLocal = snapshot.dateLocal
    val dayStats = snapshot.dayStats
    val saved = snapshot.savedReview

    val questions = remember(dateLocal, snapshot.generatedQuestions, saved) {
        snapshot.effectiveQuestions.take(2)
    }
    val q1 = questions.getOrNull(0) ?: tr(
        "Hoạt động nào hôm nay mang lại giá trị rõ nhất cho bạn?",
        "Which activity brought you the most value today?"
    )
    val q2 = questions.getOrNull(1) ?: ""

    var summaryDraft by remember(dateLocal, saved?.updatedAt, snapshot.generatedSummary) {
        mutableStateOf(snapshot.effectiveSummary)
    }
    var answer1Draft by remember(dateLocal, saved?.updatedAt) {
        mutableStateOf(saved?.answer1 ?: "")
    }
    var answer2Draft by remember(dateLocal, saved?.updatedAt) {
        mutableStateOf(saved?.answer2 ?: "")
    }
    var generalNoteDraft by remember(dateLocal, saved?.updatedAt) {
        mutableStateOf(saved?.generalNote ?: "")
    }

    val outcomeDrafts = remember(dateLocal, snapshot.activityNotesMap) {
        mutableStateMapOf<String, String>().apply {
            snapshot.completedActivities.forEach { rec ->
                put(rec.id, snapshot.activityNotesMap[rec.id]?.outcomeNote ?: "")
            }
        }
    }
    val feynmanDrafts = remember(dateLocal, snapshot.activityNotesMap) {
        mutableStateMapOf<String, String>().apply {
            snapshot.completedActivities.forEach { rec ->
                put(rec.id, snapshot.activityNotesMap[rec.id]?.feynmanExplanation ?: "")
            }
        }
    }

    val friendlyDateTitle = remember(dateLocal, todayDateLocal, appLocale) {
        try {
            val d = LocalDate.parse(dateLocal)
            val t = LocalDate.parse(todayDateLocal)
            val full = AppTimeFormat.fullDate(d, appLocale)
            when (d) {
                t -> appLocale.tr("Hôm nay · $full", "Today · $full")
                t.minusDays(1) -> appLocale.tr("Hôm qua · $full", "Yesterday · $full")
                else -> full
            }
        } catch (_: Exception) {
            dateLocal
        }
    }

    val timedFormatted = LedgerAnalyticsCalculator.formatHoursMinutesFromSeconds(dayStats.timedSeconds)
    val untimedFormatted = LedgerAnalyticsCalculator.formatHoursMinutesFromSeconds(dayStats.untimedSeconds)
    val untrackedFormatted = LedgerAnalyticsCalculator.formatHoursMinutesFromSeconds(dayStats.untrackedPastSeconds)
    val plannedFormatted = LedgerAnalyticsCalculator.formatHoursMinutesFromSeconds(dayStats.plannedSeconds)

    Column(modifier = Modifier.fillMaxWidth()) {
        // Back to Dashboard & Export Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(WalletCardBg)
                    .border(1.dp, WalletStroke, RoundedCornerShape(10.dp))
                    .semantics { role = Role.Button }
                    .clickable(onClick = onBackToDashboard)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Text(
                    text = tr("← Quay lại Tổng quan", "← Back to Home"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletInk
                )
            }

            if (saved != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(WalletMintSoft)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = tr("✓ Đã lưu cục bộ", "✓ Saved locally"),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletMintAccent
                    )
                }
            }
        }

        PageIntroHeader(
            eyebrow = tr("DAILY REVIEW · NHÌN LẠI TRONG NGÀY", "DAILY REVIEW · END-OF-DAY REFLECTION"),
            title = tr("Phản tư từ sổ cái thật.", "Reflect from your real ledger."),
            subtitle = tr(
                "Không chấm điểm năng suất, không tự bịa kết quả và không cộng giờ Dự kiến (PLANNED) vào thực tế.",
                "No productivity scoring, no fabricated metrics, and PLANNED blocks stay separate from actual time."
            )
        )

        // Date Switcher Card
        WalletSurfaceCard(paddingValues = PaddingValues(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(9.dp))
                        .background(WalletSoftNeutral)
                        .semantics { role = Role.Button }
                        .clickable(onClickLabel = tr("Xem ngày trước", "View previous day"), onClick = onSelectPreviousDay)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tr("◀ Trước", "◀ Prev"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .weight(1f)
                        .semantics { role = Role.Button }
                        .heightIn(min = 48.dp)
                        .clickable(onClick = onSelectToday)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = friendlyDateTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk,
                        textAlign = TextAlign.Center
                    )
                    if (dateLocal != todayDateLocal) {
                        Text(
                            text = tr("Bấm để về Hôm nay ($todayDateLocal)", "Tap to return to Today ($todayDateLocal)"),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletMintAccent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(9.dp))
                        .background(WalletSoftNeutral)
                        .semantics { role = Role.Button }
                        .clickable(onClickLabel = tr("Xem ngày sau", "View next day"), onClick = onSelectNextDay)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tr("Sau ▶", "Next ▶"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk
                    )
                }
            }
        }

        // Section 1: 4 Real Ledger Metrics (Requirement 3)
        SectionHeader(
            title = tr("Số liệu Sổ cái ngày $dateLocal", "Ledger metrics · $dateLocal"),
            subtitleOrRightText = tr("PLANNED tách biệt hoàn toàn", "PLANNED kept separate")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReviewMetricBox(
                label = tr("Có mốc giờ (Thực tế)", "Timed (Actual)"),
                valueText = timedFormatted,
                subLabel = tr("Đã khử trùng lặp", "Overlap-deduplicated"),
                accentColor = WalletMint,
                modifier = Modifier.weight(1f)
            )
            ReviewMetricBox(
                label = tr("Chưa gắn giờ (Tách riêng)", "Unplaced (Separate)"),
                valueText = untimedFormatted,
                subLabel = tr("Không cộng vào trục giờ", "Excluded from 24h clock"),
                accentColor = Color(0xFFB46914),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ReviewMetricBox(
                label = tr("Chưa ghi nhận (Quá khứ)", "Untracked (Past)"),
                valueText = untrackedFormatted,
                subLabel = tr("Khoảng trống đã qua", "Past timeline gaps"),
                accentColor = Color(0xFF687A70),
                modifier = Modifier.weight(1f)
            )
            ReviewMetricBox(
                label = tr("Dự kiến (PLANNED)", "Planned (PLANNED)"),
                valueText = plannedFormatted,
                subLabel = tr("Không tính vào thực tế", "Excluded from actuals"),
                accentColor = Color(0xFF7C4DDB),
                modifier = Modifier.weight(1f)
            )
        }

        // Section 2: Budget Progress (Requirement 3)
        SectionHeader(
            title = tr("Tiến độ Ngân sách thời gian", "Time budget progress"),
            actionText = tr("Chỉnh sửa ✎", "Edit ✎"),
            onActionClick = { onOpenBudgetEditor(null) }
        )

        WalletSurfaceCard {
            if (snapshot.budgetProgressList.isEmpty()) {
                Text(
                    text = tr(
                        "Chưa có mục tiêu ngân sách nào được đặt. Bạn có thể bấm \"Chỉnh sửa ✎\" để tự đặt mục tiêu theo danh mục.",
                        "No time budget set yet. Tap \"Edit ✎\" to set daily targets by category."
                    ),
                    fontSize = 11.sp,
                    color = WalletMuted,
                    lineHeight = 15.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    snapshot.budgetProgressList.forEach { progress ->
                        TimeBudgetItemCard(
                            progress = progress,
                            compactMode = true,
                            onEditClick = { cat -> onOpenBudgetEditor(cat) }
                        )
                    }
                }
            }
        }

        // Section 3: Completed Activities + Optional Outcome Note + Feynman Question for LEARN (Requirements 4 & 6)
        SectionHeader(
            title = tr("Hoạt động đã hoàn thành (${snapshot.completedActivities.size})", "Completed activities (${snapshot.completedActivities.size})"),
            subtitleOrRightText = tr("Ghi chú kết quả tùy chọn", "Optional outcome notes")
        )

        WalletSurfaceCard {
            if (snapshot.completedActivities.isEmpty()) {
                Text(
                    text = tr(
                        "Chưa có hoạt động thực tế đã hoàn thành trong ngày $dateLocal.",
                        "No completed actual activities logged for $dateLocal yet."
                    ),
                    fontSize = 11.5.sp,
                    color = WalletMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp)
                )
            } else {
                val hmFmt = DateTimeFormatter.ofPattern("HH:mm")
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    snapshot.completedActivities.forEachIndexed { index, rec ->
                        val isLearn = rec.category == TimeCategory.LEARN
                        val zone = try { ZoneId.of(rec.timezone) } catch (_: Exception) { ZoneId.systemDefault() }
                        val slotLabel = if (rec.startedAt != null && rec.endedAt != null) {
                            val s = Instant.ofEpochMilli(rec.startedAt).atZone(zone).format(hmFmt)
                            val e = Instant.ofEpochMilli(rec.endedAt).atZone(zone).format(hmFmt)
                            "$s–$e · ${rec.layer.localizedBadgeShort(appLocale)}"
                        } else {
                            tr("Chưa gắn giờ · ${rec.layer.localizedBadgeShort(appLocale)}", "No time slot · ${rec.layer.localizedBadgeShort(appLocale)}")
                        }
                        val durLabel = LedgerAnalyticsCalculator.formatCompactDurationSeconds(rec.durationSeconds, appLocale)
                        val currentOutcome = outcomeDrafts[rec.id] ?: ""
                        val currentFeynman = feynmanDrafts[rec.id] ?: ""

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WalletSoftNeutral)
                                .border(1.dp, WalletStroke, RoundedCornerShape(12.dp))
                                .padding(11.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CategoryBadge(category = rec.category, size = 30.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rec.title,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletInk
                                    )
                                    Text(
                                        text = "${rec.category.localizedName(appLocale)} • $slotLabel",
                                        fontSize = 10.sp,
                                        color = WalletMuted
                                    )
                                }
                                Text(
                                    text = durLabel,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = WalletInk
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            OutlinedTextField(
                                value = currentOutcome,
                                onValueChange = { outcomeDrafts[rec.id] = it },
                                label = { Text(tr("Kết quả / Ghi chú phản tư (tùy chọn)", "Outcome / Reflection note (optional)")) },
                                placeholder = { Text(tr("Không bắt buộc — chỉ ghi khi bạn muốn lưu kết quả thực tế", "Optional — add what actually came out of it")) },
                                singleLine = false,
                                maxLines = 3,
                                modifier = Modifier.fillMaxWidth()
                            )

                            // YÊU CẦU 6: Với hoạt động Học tập, bổ sung câu hỏi Feynman
                            if (isLearn) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(WalletInfoBg)
                                        .border(1.dp, WalletInfoText.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                                        .padding(10.dp)
                                ) {
                                    Column {
                                        Text(
                                            text = tr("💡 Câu hỏi Feynman (Học tập):", "💡 Feynman check (Learning):"),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = WalletInfoText
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "“${DailyReviewSnapshot.localizedFeynmanQuestion(appLocale)}”",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = WalletInk,
                                            lineHeight = 15.sp
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        OutlinedTextField(
                                            value = currentFeynman,
                                            onValueChange = { feynmanDrafts[rec.id] = it },
                                            label = { Text(tr("Diễn giải ngắn gọn theo cách của bạn (tùy chọn)", "Explain in your own words (optional)")) },
                                            singleLine = false,
                                            maxLines = 3,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Box(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(WalletMintSoft)
                                        .semantics { role = Role.Button }
                                        .clickable(onClickLabel = tr("Lưu ghi chú kết quả", "Save outcome note")) {
                                            onSaveActivityNote(
                                                rec.id,
                                                dateLocal,
                                                outcomeDrafts[rec.id].orEmpty().trim(),
                                                feynmanDrafts[rec.id].orEmpty().trim()
                                            )
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = tr("✓ Lưu ghi chú mục này", "✓ Save note"),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = WalletMintAccent
                                    )
                                }
                            }
                        }

                        if (index < snapshot.completedActivities.lastIndex) {
                            Spacer(modifier = Modifier.height(2.dp))
                        }
                    }
                }
            }
        }

        // Section 4: AI Summary & Max 2 Reflection Questions from Real Ledger (Requirement 5 & 7)
        SectionHeader(
            title = tr("AI Tổng kết & Câu hỏi phản tư (Tối đa 2)", "AI Summary & Reflection (Max 2)"),
            actionText = tr("↻ Làm mới từ Ledger", "↻ Refresh from Ledger"),
            onActionClick = {
                summaryDraft = snapshot.generatedSummary
            }
        )

        WalletSurfaceCard {
            Text(
                text = tr("Bản tổng kết ngắn (chỉ từ dữ liệu Ledger thật):", "Brief summary (from real Ledger entries only):"),
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Bold,
                color = WalletMuted
            )
            Spacer(modifier = Modifier.height(4.dp))
            OutlinedTextField(
                value = summaryDraft,
                onValueChange = { summaryDraft = it },
                singleLine = false,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = WalletDivider)
            Spacer(modifier = Modifier.height(10.dp))

            // Câu hỏi phản tư 1
            Text(
                text = tr("Câu hỏi phản tư 1: $q1", "Reflection 1: $q1"),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = WalletInk,
                lineHeight = 15.5.sp
            )
            Spacer(modifier = Modifier.height(5.dp))
            OutlinedTextField(
                value = answer1Draft,
                onValueChange = { answer1Draft = it },
                label = { Text(tr("Suy ngẫm của bạn (tùy chọn)", "Your reflection (optional)")) },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            if (q2.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = tr("Câu hỏi phản tư 2: $q2", "Reflection 2: $q2"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletInk,
                    lineHeight = 15.5.sp
                )
                Spacer(modifier = Modifier.height(5.dp))
                OutlinedTextField(
                    value = answer2Draft,
                    onValueChange = { answer2Draft = it },
                    label = { Text(tr("Suy ngẫm của bạn (tùy chọn)", "Your reflection (optional)")) },
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            OutlinedTextField(
                value = generalNoteDraft,
                onValueChange = { generalNoteDraft = it },
                label = { Text(tr("Ghi chú chung cuối ngày (tùy chọn)", "General end-of-day note (optional)")) },
                singleLine = false,
                maxLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    val notesToSave = snapshot.completedActivities.map { rec ->
                        ActivityReviewNote(
                            recordId = rec.id,
                            dateLocal = dateLocal,
                            outcomeNote = outcomeDrafts[rec.id].orEmpty().trim(),
                            feynmanExplanation = feynmanDrafts[rec.id].orEmpty().trim(),
                            updatedAt = System.currentTimeMillis()
                        )
                    }
                    onSaveFullDailyReview(
                        dateLocal,
                        summaryDraft.trim().ifBlank { snapshot.generatedSummary },
                        q1,
                        q2,
                        answer1Draft.trim(),
                        answer2Draft.trim(),
                        generalNoteDraft.trim(),
                        notesToSave
                    )
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Text(
                    text = tr("✓ Lưu Daily Review ngày $dateLocal", "✓ Save Daily Review · $dateLocal"),
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onExportJsonClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, WalletStroke),
                contentPadding = PaddingValues(vertical = 10.dp)
            ) {
                Text(
                    text = tr("⇩ Xuất JSON (kèm Daily Review & Ngân sách)", "⇩ Export JSON (incl. Daily Review & Budgets)"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletMintAccent
                )
            }
        }
    }
}

@Composable
private fun ReviewMetricBox(
    label: String,
    valueText: String,
    subLabel: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = WalletCardBg),
        border = BorderStroke(1.dp, WalletStroke),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp)
    ) {
        Column(modifier = Modifier.padding(11.dp)) {
            Text(
                text = label,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = valueText,
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subLabel,
                fontSize = 9.sp,
                color = WalletMuted
            )
        }
    }
}

