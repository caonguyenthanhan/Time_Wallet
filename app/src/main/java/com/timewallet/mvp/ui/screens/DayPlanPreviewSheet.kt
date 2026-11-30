package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.domain.usecase.DayPlanItem
import com.timewallet.mvp.domain.usecase.DayPlanProposal
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDangerBg
import com.timewallet.mvp.ui.theme.WalletDangerBorder
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletMint
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMintSoft
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke
import com.timewallet.mvp.ui.theme.WalletWarningBg
import com.timewallet.mvp.ui.theme.WalletWarningText
import java.time.LocalDate

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DayPlanPreviewSheet(
    proposal: DayPlanProposal,
    todayDateLocal: String,
    tomorrowDateLocal: String,
    isConfirming: Boolean,
    onSwitchTargetDate: (String) -> Unit,
    onToggleItem: (String) -> Unit,
    onAdjustItemTime: (itemId: String, deltaStartMin: Int, deltaDurationMin: Int) -> Unit,
    onToggleProtectBreaks: (Boolean) -> Unit = {},
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val locale = LocalAppLocale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedItems = proposal.selectedItems
    val selectedDurText = AppTimeFormat.compactMinutes(proposal.selectedMinutes, locale)
    val canConfirm = selectedItems.isNotEmpty() && !proposal.hasConflicts && !isConfirming

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = WalletCardBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = tr("✦ Gợi ý lịch cả ngày", "✦ Full-Day Schedule Plan"),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk
                    )
                    Text(
                        text = tr(
                            "Dự kiến (PLANNED) · Chỉ lưu vào lịch khi bạn xác nhận",
                            "PLANNED · Only saved to your schedule when you confirm"
                        ),
                        fontSize = 11.5.sp,
                        color = WalletMuted
                    )
                }
                WalletPill(
                    onClickLabel = tr("Đóng gợi ý lịch", "Close day plan"),
                    containerColor = WalletSoftNeutral,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    onClick = onDismiss
                ) {
                    Text(tr("Đóng", "Close"), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, color = WalletInk)
                }
            }

            // Chuyển nhanh Hôm nay / Ngày mai
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(WalletSoftNeutral)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    todayDateLocal to tr("Hôm nay", "Today"),
                    tomorrowDateLocal to tr("Ngày mai", "Tomorrow")
                ).forEach { (dateStr, label) ->
                    val isSelected = proposal.targetDateLocal == dateStr
                    val formattedDay = runCatching {
                        val d = LocalDate.parse(dateStr)
                        AppTimeFormat.shortMonthDay(d, locale)
                    }.getOrDefault(dateStr)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (isSelected) WalletCardBg else Color.Transparent)
                            .then(
                                if (isSelected) Modifier.border(1.dp, WalletMint.copy(alpha = 0.5f), RoundedCornerShape(9.dp))
                                else Modifier
                            )
                            .walletClickable(onClickLabel = tr("Xem gợi ý $label", "View plan for $label")) {
                                if (!isSelected) onSwitchTargetDate(dateStr)
                            }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "$label ($formattedDay)",
                            fontSize = 12.5.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = if (isSelected) WalletMintAccent else WalletMuted,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Tùy chọn tôn trọng khung nghỉ thói quen (dựa trên dữ liệu người dùng, không ép giờ ăn cố định)
            if (proposal.inferredRestSummary != null || !proposal.protectHabitualBreaks) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WalletSoftNeutral.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = proposal.inferredRestSummary ?: tr(
                            "Đang mở toàn bộ khoảng trống chưa ghi lịch",
                            "Using all open gaps without habitual rest blocks"
                        ),
                        fontSize = 11.sp,
                        color = WalletMuted,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Switch(
                        checked = proposal.protectHabitualBreaks,
                        onCheckedChange = onToggleProtectBreaks,
                        colors = SwitchDefaults.colors(checkedTrackColor = WalletMint)
                    )
                }
            }

            // Tóm tắt đồng bộ theo các mục đang chọn + cảnh báo xung đột ngay lập tức
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = if (proposal.hasConflicts) WalletDangerBg else WalletMintSoft,
                border = if (proposal.hasConflicts) BorderStroke(1.dp, WalletDangerBorder) else null,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = proposal.summaryLine,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (proposal.hasConflicts) WalletDangerText else WalletMintAccent,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }

            if (proposal.items.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = WalletSoftNeutral,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = tr("Không có khung mới được đề xuất cho ngày này.", "No new schedule blocks suggested for this date."),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletInk
                        )
                        if (proposal.skippedReasons.isNotEmpty()) {
                            proposal.skippedReasons.forEach { reason ->
                                Text("• $reason", fontSize = 11.5.sp, color = WalletMuted)
                            }
                        } else {
                            Text(
                                text = tr(
                                    "Hãy thử chuyển sang Ngày mai hoặc thêm việc/mục tiêu mới trong tab Công việc.",
                                    "Try switching to Tomorrow or adding tasks/goals in the Tasks tab."
                                ),
                                fontSize = 11.5.sp,
                                color = WalletMuted
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 350.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(proposal.items, key = { it.id }) { item ->
                        DayPlanItemCard(
                            item = item,
                            onToggle = { onToggleItem(item.id) },
                            onAdjustTime = { dStart, dDur -> onAdjustItemTime(item.id, dStart, dDur) }
                        )
                    }
                }
            }

            if (proposal.skippedReasons.isNotEmpty() && proposal.items.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = WalletWarningBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = proposal.skippedReasons.joinToString(" · "),
                        fontSize = 11.sp,
                        color = WalletWarningText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = if (selectedItems.isEmpty()) {
                            tr("Chưa chọn khung nào", "No slots selected")
                        } else {
                            tr(
                                "Đã chọn ${selectedItems.size} khối ($selectedDurText)",
                                "${selectedItems.size} selected ($selectedDurText)"
                            )
                        },
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (proposal.hasConflicts) WalletDangerText else WalletInk
                    )
                    if (proposal.hasConflicts) {
                        Text(
                            text = tr("Hãy dời hoặc bỏ chọn ô trùng giờ", "Adjust or uncheck overlapping blocks"),
                            fontSize = 10.5.sp,
                            color = WalletDangerText
                        )
                    }
                }
                Button(
                    onClick = onConfirm,
                    enabled = canConfirm,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = WalletMint,
                        contentColor = Color.White
                    )
                ) {
                    Text(
                        text = when {
                            isConfirming -> tr("Đang lưu…", "Saving…")
                            else -> tr("✓ Xác nhận vào Lịch", "✓ Add to Schedule")
                        },
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun DayPlanItemCard(
    item: DayPlanItem,
    onToggle: () -> Unit,
    onAdjustTime: (deltaStartMin: Int, deltaDurationMin: Int) -> Unit
) {
    val locale = LocalAppLocale.current
    val catColor = Color(item.category.colorHex)
    val borderColor = when {
        item.selected && item.hasConflict -> WalletDangerBorder
        item.selected -> catColor.copy(alpha = 0.55f)
        else -> WalletStroke
    }
    val containerColor = when {
        item.selected && item.hasConflict -> WalletDangerBg
        item.selected -> WalletCardBg
        else -> WalletSoftNeutral
    }
    val durBadge = AppTimeFormat.compactMinutes(item.durationMinutes, locale)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = containerColor,
        border = BorderStroke(if (item.hasConflict && item.selected) 1.5.dp else 1.dp, borderColor),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Checkbox(
                    checked = item.selected,
                    onCheckedChange = { onToggle() },
                    colors = CheckboxDefaults.colors(
                        checkedColor = if (item.hasConflict) WalletDangerText else WalletMint
                    ),
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = item.title,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${item.category.localizedName(locale)} · ${item.source.localizedLabel(locale)} · ${item.reason}",
                        fontSize = 11.sp,
                        color = WalletMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (item.hasConflict && item.selected) {
                        WalletDangerText.copy(alpha = 0.14f)
                    } else {
                        catColor.copy(alpha = 0.14f)
                    }
                ) {
                    Text(
                        text = "${item.startHm}–${item.endHm} ($durBadge)",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (item.hasConflict && item.selected) WalletDangerText else WalletInk,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            if (item.selected && !item.conflictMessage.isNullOrBlank()) {
                Text(
                    text = "⚠ ${item.conflictMessage}",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WalletDangerText,
                    modifier = Modifier.padding(start = 30.dp)
                )
            }

            if (item.selected) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 30.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DayPlanChip(tr("-30p giờ", "-30m start")) { onAdjustTime(-30, 0) }
                    DayPlanChip(tr("+30p giờ", "+30m start")) { onAdjustTime(30, 0) }
                    DayPlanChip(tr("-15p", "-15m")) { onAdjustTime(0, -15) }
                    DayPlanChip(tr("+15p", "+15m")) { onAdjustTime(0, 15) }
                }
            }
        }
    }
}

@Composable
private fun DayPlanChip(
    label: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = WalletSoftNeutral,
        modifier = Modifier.walletClickable(onClickLabel = label, onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = WalletInk,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}
