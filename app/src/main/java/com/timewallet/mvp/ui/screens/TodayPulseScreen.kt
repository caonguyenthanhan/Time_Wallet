package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.domain.observation.ClassificationSource
import com.timewallet.mvp.domain.observation.ObservationDataType
import com.timewallet.mvp.domain.observation.ObservedAppSummary
import com.timewallet.mvp.domain.observation.ObservedGroup
import com.timewallet.mvp.domain.observation.ZeroInputPulseReport
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletBg
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDivider
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMintDark
import com.timewallet.mvp.ui.theme.WalletMintTint
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke
import com.timewallet.mvp.ui.theme.WalletWarningBg
import com.timewallet.mvp.ui.theme.WalletWarningBorder
import com.timewallet.mvp.ui.theme.WalletWarningText

/**
 * Màn hình mở đầu mật độ thông tin cao (Wally Zero Input — Phase 2):
 * Trả lời ngay 5 câu hỏi từ dữ liệu quan sát tự động & sổ cái hiện có mà không cần nhập liệu hằng ngày hay phụ thuộc LLM.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TodayPulseScreen(
    report: ZeroInputPulseReport,
    isSyncing: Boolean,
    onSwitchToSchedule: () -> Unit,
    onRequestUsagePermission: () -> Unit,
    onSyncNow: () -> Unit,
    onRecategorizeApp: (packageName: String, appLabel: String, group: ObservedGroup) -> Unit,
    onOpenSettings: () -> Unit
) {
    val locale = LocalAppLocale.current
    var recategorizeTarget by remember { mutableStateOf<ObservedAppSummary?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header: Tiêu đề + Chuyển nhanh Pulse / Schedule (1 chạm)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tr("Nhịp hôm nay", "Today Pulse"),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletInk
                )
                Text(
                    text = tr("Quan sát tự động · Không cần nhập tay", "Passive observation · Zero mandatory input"),
                    fontSize = 11.5.sp,
                    color = WalletMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = WalletSoftNeutral,
                    border = BorderStroke(1.dp, WalletStroke)
                ) {
                    Row(modifier = Modifier.padding(2.dp)) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(WalletMintDark)
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = tr("Nhịp", "Pulse"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .walletClickable(
                                    onClickLabel = tr("Chuyển sang Lịch trình", "Switch to Schedule"),
                                    onClick = onSwitchToSchedule
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = tr("Lịch trình", "Schedule"),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = WalletMuted
                            )
                        }
                    }
                }
            }
        }

        // Banner quyền truy cập hoặc khoảng thiếu dữ liệu (minh bạch 100%, không che giấu)
        if (!report.observationEnabled || !report.hasUsagePermission || report.missingDataNotices.isNotEmpty()) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = WalletWarningBg,
                border = BorderStroke(1.dp, WalletWarningBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = when {
                            !report.observationEnabled -> tr("Quan sát tự động đang tắt", "Automatic observation is off")
                            !report.hasUsagePermission -> tr("Bật quyền Usage Access để Wally tự quan sát", "Grant Usage Access for automatic observation")
                            else -> tr("Lưu ý độ phủ dữ liệu quan sát", "Observation coverage notice")
                        },
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletWarningText
                    )
                    report.missingDataNotices.forEach { notice ->
                        Text(
                            text = "• $notice",
                            fontSize = 12.sp,
                            color = WalletInk,
                            lineHeight = 17.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (report.observationEnabled && !report.hasUsagePermission) {
                            Button(
                                onClick = onRequestUsagePermission,
                                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(tr("Cấp quyền Usage Access", "Grant Usage Access"), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        } else if (!report.observationEnabled) {
                            OutlinedButton(
                                onClick = onOpenSettings,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text(tr("Mở Cài đặt", "Open Settings"), fontSize = 12.sp, color = WalletInk)
                            }
                        }
                    }
                }
            }
        }

        // 1) HÔM NAY THỜI GIAN ĐÃ ĐI ĐÂU? (Hero Card)
        PulseSectionCard(
            title = tr("1. Hôm nay thời gian đã đi đâu?", "1. Where did today go?"),
            trailing = {
                if (report.observationEnabled && report.hasUsagePermission) {
                    Text(
                        text = if (isSyncing) tr("Đang đồng bộ…", "Syncing…") else tr("↻ Làm mới", "↻ Refresh"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletMintAccent,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .walletClickable(
                                enabled = !isSyncing,
                                onClickLabel = tr("Làm mới dữ liệu quan sát", "Refresh observed data"),
                                onClick = onSyncNow
                            )
                            .padding(horizontal = 6.dp, vertical = 3.dp)
                    )
                }
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        DataTypeBadge(ObservationDataType.OBSERVED)
                        Text(
                            text = tr("Trên điện thoại hôm nay", "Phone today"),
                            fontSize = 12.sp,
                            color = WalletMuted
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = LedgerAnalyticsCalculator.formatCompactDurationSeconds(report.today.observedPhoneSeconds, locale),
                        fontSize = 30.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = tr("${report.today.pickupCount} phiên mở máy", "${report.today.pickupCount} phone sessions"),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletInk
                    )
                    if (report.today.shortPickupCount > 0) {
                        Text(
                            text = tr("${report.today.shortPickupCount} phiên < 2p", "${report.today.shortPickupCount} under 2m"),
                            fontSize = 11.sp,
                            color = WalletMuted
                        )
                    }
                }
            }

            // Phân tách minh bạch 3 lớp số liệu: Confirmed / Planned / Ngoài điện thoại
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MetricMiniPill(
                    label = ObservationDataType.CONFIRMED.localizedLabel(locale),
                    value = LedgerAnalyticsCalculator.formatCompactDurationSeconds(report.today.confirmedLedgerSeconds, locale),
                    tint = WalletMintTint,
                    textColor = WalletMintDark
                )
                MetricMiniPill(
                    label = ObservationDataType.PLANNED.localizedLabel(locale),
                    value = LedgerAnalyticsCalculator.formatCompactDurationSeconds(report.today.plannedSeconds, locale),
                    tint = WalletSoftNeutral,
                    textColor = WalletInk
                )
                MetricMiniPill(
                    label = tr("Ngoài điện thoại", "Off-phone"),
                    value = LedgerAnalyticsCalculator.formatCompactDurationSeconds(report.today.offPhoneUnobservedSeconds, locale),
                    tint = WalletSoftNeutral,
                    textColor = WalletMuted
                )
            }

            if (report.today.groupBreakdowns.isNotEmpty()) {
                HorizontalDivider(color = WalletDivider)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.today.groupBreakdowns.forEach { grp ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(Color(grp.group.colorHex))
                                    )
                                    Text(
                                        text = grp.group.localizedLabel(locale),
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = WalletInk
                                    )
                                }
                                Text(
                                    text = "${LedgerAnalyticsCalculator.formatCompactDurationSeconds(grp.durationSeconds, locale)} · ${grp.sharePercent}%",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletInk
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(WalletSoftNeutral)
                            ) {
                                val frac = (grp.sharePercent / 100f).coerceIn(0.03f, 1f)
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(frac)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Color(grp.group.colorHex))
                                )
                            }
                        }
                    }
                }
            }

            if (report.today.topApps.isNotEmpty()) {
                HorizontalDivider(color = WalletDivider)
                Text(
                    text = tr("Ứng dụng hôm nay (chạm để hiệu chỉnh nhóm)", "Today's apps (tap any app to recategorize)"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WalletMuted
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    report.today.topApps.take(6).forEach { app ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalletSoftNeutral.copy(alpha = 0.6f))
                                .walletClickable(
                                    onClickLabel = tr("Hiệu chỉnh nhóm cho ${app.appLabel}", "Recategorize ${app.appLabel}"),
                                    onClick = { recategorizeTarget = app }
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appLabel,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WalletInk,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = app.group.localizedLabel(locale),
                                        fontSize = 11.sp,
                                        color = WalletMuted
                                    )
                                    Text(
                                        text = if (app.classificationSource == ClassificationSource.USER_CONFIRMED) {
                                            tr("· Đã xác nhận ✓", "· Confirmed ✓")
                                        } else {
                                            tr("· Suy luận", "· Inferred")
                                        },
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = if (app.classificationSource == ClassificationSource.USER_CONFIRMED) WalletMintAccent else WalletMuted
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = LedgerAnalyticsCalculator.formatCompactDurationSeconds(app.durationSeconds, locale),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = WalletInk
                            )
                        }
                    }
                }
            }
        }

        // 2) TUẦN NÀY KHÁC TUẦN TRƯỚC THẾ NÀO?
        PulseSectionCard(
            title = tr("2. Tuần này khác tuần trước thế nào?", "2. How is this week different from last week?")
        ) {
            Text(
                text = report.weekComparison.headline,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = WalletInk,
                lineHeight = 19.sp
            )
            Text(
                text = report.weekComparison.detail,
                fontSize = 12.5.sp,
                color = WalletMuted,
                lineHeight = 18.sp
            )
            if (report.weekComparison.currentDaysWithData > 0) {
                Text(
                    text = tr(
                        "Trung bình mở máy: ${report.weekComparison.avgDailyPickupsCurrent} lần/ngày" +
                            if (report.weekComparison.priorDaysWithData > 0) " (tuần trước: ${report.weekComparison.avgDailyPickupsPrior}/ngày)." else ".",
                        "Avg phone sessions: ${report.weekComparison.avgDailyPickupsCurrent}/day" +
                            if (report.weekComparison.priorDaysWithData > 0) " (prior week: ${report.weekComparison.avgDailyPickupsPrior}/day)." else "."
                    ),
                    fontSize = 11.5.sp,
                    color = WalletMuted
                )
            }
        }

        // 3) HÀNH VI HOẶC XU HƯỚNG ĐÁNG CHÚ Ý?
        PulseSectionCard(
            title = tr("3. Hành vi & xu hướng đáng chú ý", "3. Notable patterns & trends")
        ) {
            if (report.notablePatterns.isEmpty()) {
                Text(
                    text = tr(
                        "Chưa phát hiện mẫu hành vi nổi bật (Wally chỉ đưa nhận xét khi có đủ dữ liệu quan sát thực).",
                        "No notable pattern flagged yet (Wally only reports patterns backed by real observed sessions)."
                    ),
                    fontSize = 12.5.sp,
                    color = WalletMuted,
                    lineHeight = 18.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    report.notablePatterns.forEach { item ->
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                DataTypeBadge(item.dataType)
                                Text(
                                    text = item.headline,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletInk,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (item.detail.isNotBlank()) {
                                Text(text = item.detail, fontSize = 12.sp, color = WalletInk, lineHeight = 17.sp)
                            }
                            Text(text = item.sourceEvidence, fontSize = 11.sp, color = WalletMuted)
                        }
                    }
                }
            }
        }

        // 4) THỰC TẾ KHÁC KẾ HOẠCH NHƯ THẾ NÀO?
        PulseSectionCard(
            title = tr("4. Thực tế khác kế hoạch như thế nào?", "4. Reality vs Plan")
        ) {
            if (report.planVsReality.isEmpty()) {
                Text(
                    text = tr(
                        "Hôm nay chưa có khối Dự kiến (Planned) có mốc giờ. Bạn không bắt buộc phải lập kế hoạch để dùng chế độ quan sát.",
                        "No timed Planned blocks today. Planning is optional — passive observation still works."
                    ),
                    fontSize = 12.5.sp,
                    color = WalletMuted,
                    lineHeight = 18.sp
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.planVsReality.forEach { item ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalletSoftNeutral.copy(alpha = 0.55f))
                                .padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = item.planTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletInk,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.planTimeRange,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WalletMuted
                                )
                            }
                            Text(text = item.note, fontSize = 12.sp, color = WalletInk, lineHeight = 17.sp)
                        }
                    }
                }
            }
        }

        // 5) ĐIỀU GÌ CÓ THỂ CẢI THIỆN?
        report.suggestion?.let { sug ->
            PulseSectionCard(
                title = tr("5. Một điểm có thể cải thiện", "5. One thing to improve")
            ) {
                Text(text = sug.title, fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                Text(text = sug.detail, fontSize = 12.5.sp, color = WalletMuted, lineHeight = 18.sp)
                val targetPkg = sug.targetPackageName
                val actionLbl = sug.actionLabel
                if (targetPkg != null && actionLbl != null) {
                    val matched = report.today.topApps.firstOrNull { it.packageName == targetPkg }
                        ?: ObservedAppSummary(
                            packageName = targetPkg,
                            appLabel = sug.targetAppLabel?.takeIf { it.isNotBlank() }
                                ?: com.timewallet.mvp.domain.observation.UsageEventsReconstructor.fallbackAppLabel(targetPkg),
                            group = ObservedGroup.OTHER,
                            classificationSource = ClassificationSource.SYSTEM_INFERRED,
                            durationSeconds = 0L,
                            sessionCount = 0
                        )
                    OutlinedButton(
                        onClick = { recategorizeTarget = matched },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(actionLbl, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = WalletMintAccent)
                    }
                }
            }
        }

        // Ghi chú giới hạn phạm vi quan sát (bắt buộc minh bạch)
        Text(
            text = report.observationScopeNote,
            fontSize = 11.sp,
            color = WalletMuted,
            lineHeight = 16.sp,
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
        )
        Spacer(Modifier.height(72.dp))
    }

    // Dialog 1 chạm hiệu chỉnh phân loại (chuyển Inferred -> Confirmed và tái sử dụng về sau)
    val editingApp = recategorizeTarget
    if (editingApp != null) {
        AlertDialog(
            onDismissRequest = { recategorizeTarget = null },
            title = {
                Text(
                    text = tr("Phân loại: ${editingApp.appLabel}", "Categorize: ${editingApp.appLabel}"),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = tr(
                            "Lựa chọn của bạn được lưu là Đã xác nhận (Confirmed) và tự áp dụng cho cả dữ liệu sau này.",
                            "Your choice is saved as Confirmed and automatically reused going forward."
                        ),
                        fontSize = 12.sp,
                        color = WalletMuted
                    )
                    ObservedGroup.entries.forEach { grp ->
                        val selected = grp == editingApp.group
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) WalletMintTint else WalletSoftNeutral,
                            border = BorderStroke(1.dp, if (selected) WalletMintDark else WalletStroke),
                            modifier = Modifier
                                .fillMaxWidth()
                                .walletClickable(
                                    onClickLabel = grp.localizedLabel(locale),
                                    onClick = {
                                        onRecategorizeApp(editingApp.packageName, editingApp.appLabel, grp)
                                        recategorizeTarget = null
                                    }
                                )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Color(grp.colorHex))
                                    )
                                    Text(
                                        text = grp.localizedLabel(locale),
                                        fontSize = 13.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = WalletInk
                                    )
                                }
                                if (selected) {
                                    Text("✓", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WalletMintDark)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { recategorizeTarget = null }) {
                    Text(tr("Đóng", "Close"))
                }
            }
        )
    }
}

@Composable
private fun PulseSectionCard(
    title: String,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = WalletCardBg,
        border = BorderStroke(1.dp, WalletStroke),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletInk,
                    modifier = Modifier.weight(1f)
                )
                trailing?.invoke()
            }
            content()
        }
    }
}

@Composable
private fun DataTypeBadge(type: ObservationDataType) {
    val locale = LocalAppLocale.current
    val (bg, fg) = when (type) {
        ObservationDataType.OBSERVED -> Color(0xFFE0F2FE) to Color(0xFF0369A1)
        ObservationDataType.CONFIRMED -> WalletMintTint to WalletMintDark
        ObservationDataType.PLANNED -> Color(0xFFEDE9FE) to Color(0xFF6D28D9)
        ObservationDataType.INFERRED -> Color(0xFFFEF3C7) to Color(0xFF92400E)
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = type.localizedLabel(locale),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            color = fg
        )
    }
}

@Composable
private fun MetricMiniPill(
    label: String,
    value: String,
    tint: Color,
    textColor: Color
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = tint
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(text = label, fontSize = 11.sp, color = textColor.copy(alpha = 0.8f))
            Text(text = value, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = textColor)
        }
    }
}
