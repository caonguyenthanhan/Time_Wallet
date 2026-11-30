package com.timewallet.mvp.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.timewallet.mvp.data.diagnostics.CrashRecorder
import com.timewallet.mvp.data.diagnostics.CrashReportInfo
import com.timewallet.mvp.R
import com.timewallet.mvp.data.local.AiPreferences
import com.timewallet.mvp.data.local.AiProviderPreset
import com.timewallet.mvp.data.local.BackupRestoreMode
import com.timewallet.mvp.domain.model.BudgetPeriod
import com.timewallet.mvp.domain.model.CategoryTimeBudget
import com.timewallet.mvp.domain.model.ConfirmationState
import com.timewallet.mvp.domain.model.LedgerRecord
import com.timewallet.mvp.domain.model.LocalCategoryRule
import com.timewallet.mvp.domain.model.OverlapResolution
import com.timewallet.mvp.domain.model.Tag
import com.timewallet.mvp.domain.model.TaskItem
import com.timewallet.mvp.domain.model.TimeBudgetProgress
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.model.TimeLayer
import com.timewallet.mvp.domain.usecase.ApiKeyHygiene
import com.timewallet.mvp.domain.usecase.CaptureIntentKind
import com.timewallet.mvp.domain.usecase.ConfirmationEngine
import com.timewallet.mvp.domain.usecase.DeleteConfirmationCopy
import com.timewallet.mvp.domain.usecase.LedgerAnalyticsCalculator
import com.timewallet.mvp.domain.usecase.LinkedTaskDisplay
import com.timewallet.mvp.domain.usecase.TaskHabitEngine
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.i18n.AppTimeFormat
import com.timewallet.mvp.ui.AppTab
import com.timewallet.mvp.ui.ImportBackupUiState
import com.timewallet.mvp.ui.TaskCompletionPrompt
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.ui.theme.WalletBg
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDangerBg
import com.timewallet.mvp.ui.theme.WalletDangerBorder
import com.timewallet.mvp.ui.theme.WalletDangerSolid
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletDivider
import com.timewallet.mvp.ui.theme.WalletInfoBg
import com.timewallet.mvp.ui.theme.WalletInfoText
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletIsDark
import com.timewallet.mvp.ui.theme.WalletMicroBg
import com.timewallet.mvp.ui.theme.WalletMicroText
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
import com.timewallet.mvp.ui.theme.WalletWarningText
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun TimeWalletTopBar(
    isTimerRunning: Boolean,
    timerSeconds: Long,
    onTimerBadgeClick: () -> Unit,
    onDataClick: () -> Unit,
    onAiSettingsClick: () -> Unit,
    onInfoClick: () -> Unit,
    onOpenProfileSettings: (() -> Unit)? = null,
    onOpenWallyOverlay: (() -> Unit)? = null,
    onOpenQuickCapture: (() -> Unit)? = null,
    wallyHasDrafts: Boolean = false,
    hasUpdateBadge: Boolean = false
) {
    val appLocale = LocalAppLocale.current
    var menuOpen by remember { mutableStateOf(false) }
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val compactTopBar = isTimerRunning || screenWidthDp < 380
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(WalletBg)
            .padding(horizontal = if (compactTopBar) 12.dp else 14.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // v1.0.11+: header gọn một dòng, co giãn hợp lý để không cắt "time wallet." khi đang chạy đồng hồ.
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(end = if (compactTopBar) 4.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactTopBar) 6.dp else 8.dp)
        ) {
            // Icon-only vector (không chứa chữ nhỏ bên trong logo)
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_wallet),
                contentDescription = tr("Biểu tượng Time Wallet", "Time Wallet icon"),
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(if (compactTopBar) 28.dp else 30.dp)
                    .clip(RoundedCornerShape(10.dp))
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (isTimerRunning && screenWidthDp < 350) "Wally" else "time wallet",
                    fontSize = when {
                        isTimerRunning && screenWidthDp < 365 -> 13.5.sp
                        compactTopBar -> 14.5.sp
                        else -> 16.sp
                    },
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletInk,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = ".",
                    fontSize = if (compactTopBar) 17.sp else 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletMint
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compactTopBar) 3.dp else 4.dp)
        ) {
            if (isTimerRunning) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .semantics { role = Role.Button }
                        .clickable(onClickLabel = tr("Mở tab Đồng hồ đang chạy", "Open running Timer tab")) { onTimerBadgeClick() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(WalletMintSoft)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val m = (timerSeconds / 60).toString().padStart(2, '0')
                        val s = (timerSeconds % 60).toString().padStart(2, '0')
                        Text(
                            text = "● $m:$s",
                            color = WalletMintAccent,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            // Nút + Ghi nhanh (tonal phụ), ✦ Wally (điểm nhấn chính) và Cài đặt tối giản không viền.
            if (onOpenQuickCapture != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = appLocale.tr("Thu thập nhanh", "Quick capture") }
                        .walletClickable(onClickLabel = tr("Mở thu thập nhanh", "Open quick capture")) { onOpenQuickCapture() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(WalletSoftNeutral)
                            .padding(horizontal = if (compactTopBar) 9.dp else 11.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tr("+ Ghi", "+ Log"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletInk,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            if (onOpenWallyOverlay != null) {
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = appLocale.tr("Mở trợ lý Wally AI", "Open Wally AI assistant") }
                        .walletClickable(onClickLabel = tr("Mở trợ lý Wally AI", "Open Wally AI assistant")) { onOpenWallyOverlay() },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .background(if (wallyHasDrafts) WalletMintDark else WalletMint)
                            .padding(horizontal = if (compactTopBar) 9.dp else 11.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (wallyHasDrafts && !isTimerRunning) "✦ Wally •" else "✦ Wally",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
            Box {
                if (onOpenProfileSettings != null) {
                    TopBarCircleButton(
                        glyph = WalletGlyph.SETTINGS,
                        contentDescription = if (hasUpdateBadge) {
                            tr("Hồ sơ và cài đặt (Có bản cập nhật mới)", "Profile & settings (Update available)")
                        } else {
                            tr("Hồ sơ và cài đặt", "Profile & settings")
                        },
                        showBadge = hasUpdateBadge,
                        onClick = onOpenProfileSettings
                    )
                } else {
                    TopBarCircleButton(glyph = WalletGlyph.MORE, contentDescription = "Menu", showBadge = hasUpdateBadge, onClick = { menuOpen = true })
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false },
                        containerColor = WalletCardBg,
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        DropdownMenuItem(
                            text = { Text(tr("Dữ liệu & sao lưu", "Data & backup")) },
                            onClick = { menuOpen = false; onDataClick() }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Cấu hình AI", "AI settings")) },
                            onClick = { menuOpen = false; onAiSettingsClick() }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Thông tin & nhật ký lỗi", "About & diagnostics")) },
                            onClick = { menuOpen = false; onInfoClick() }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopBarCircleButton(
    glyph: WalletGlyph,
    contentDescription: String,
    showBadge: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .semantics { this.contentDescription = contentDescription; role = Role.Button }
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(WalletSoftNeutral),
            contentAlignment = Alignment.Center
        ) {
            GlyphIcon(glyph = glyph, color = WalletInk, size = 19.dp)
        }
        if (showBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(WalletDangerSolid)
                    .border(1.5.dp, WalletBg, CircleShape)
            )
        }
    }
}

@Composable
fun TimeWalletBottomBar(
    currentTab: AppTab,
    isTimerRunning: Boolean,
    onSelectTab: (AppTab) -> Unit
) {
    val appLocale = LocalAppLocale.current
    Surface(
        color = WalletCardBg,
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        shadowElevation = if (WalletIsDark) 0.dp else 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            HorizontalDivider(thickness = 0.5.dp, color = WalletDivider)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                AppTab.entries.forEach { tab ->
                    val selected = tab == currentTab
                    val tint = if (selected) WalletMintAccent else WalletMuted
                    val tabLabel = tab.localizedLabel(appLocale)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .semantics {
                                contentDescription = "Tab $tabLabel"
                                role = Role.Tab
                                this.selected = selected
                            }
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 2.dp, vertical = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(56.dp)
                                .height(30.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(if (selected) WalletMintSoft else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphIcon(glyph = tab.glyph(), color = tint, size = 22.dp, filled = selected)
                            if (tab == AppTab.FOCUS && isTimerRunning) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 3.dp, end = 12.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(WalletDangerText)
                                        .border(1.5.dp, WalletCardBg, CircleShape)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tabLabel,
                            fontSize = cappedSp(11f, if (LocalConfiguration.current.screenWidthDp < 360) 1.0f else 1.1f),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) tint else WalletMuted,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitleOrRightText: String? = null,
    actionText: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 13.dp, bottom = 7.dp, start = 2.dp, end = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = WalletInk,
            // v1.0.10: tiêu đề nhường chỗ (xuống dòng) thay vì bị đo trước rồi ép nút/ghi chú bên phải thành cột 1 chữ.
            modifier = if ((actionText != null && onActionClick != null) || subtitleOrRightText != null) {
                Modifier
                    .weight(1f, fill = false)
                    .padding(end = 8.dp)
            } else {
                Modifier
            }
        )
        if (actionText != null && onActionClick != null) {
            Text(
                text = actionText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                color = WalletMint,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(8.dp))
                    .semantics { role = Role.Button }
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            )
        } else if (subtitleOrRightText != null) {
            Text(
                text = subtitleOrRightText,
                fontSize = 10.5.sp,
                color = WalletMuted,
                textAlign = TextAlign.End,
                modifier = Modifier.widthIn(max = 150.dp)
            )
        }
    }
}

@Composable
fun PageIntroHeader(
    eyebrow: String,
    title: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 10.dp, start = 2.dp, end = 2.dp)
    ) {
        Text(
            text = eyebrow.uppercase(),
            fontSize = 9.5.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.3.sp,
            color = Color(0xFF668577)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            color = WalletInk
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = subtitle,
            fontSize = 11.5.sp,
            color = WalletMuted
        )
    }
}

@Composable
fun WalletSurfaceCard(
    modifier: Modifier = Modifier,
    paddingValues: PaddingValues = PaddingValues(14.dp),
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = WalletCardBg),
        border = BorderStroke(1.dp, WalletStroke),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(paddingValues)) {
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ActivityRecordRow(
    record: LedgerRecord,
    nowEpochMs: Long = System.currentTimeMillis(),
    todayDateLocal: String? = null,
    showEditAndDelete: Boolean = false,
    onConfirmActualClick: ((LedgerRecord) -> Unit)? = null,
    onEditClick: ((LedgerRecord) -> Unit)? = null,
    onDeleteClick: ((LedgerRecord) -> Unit)? = null,
    trailingMetaSlot: (@Composable () -> Unit)? = null
) {
    val appLocale = LocalAppLocale.current
    val categoryColor = Color(record.category.colorHex)
    val resolvedLayer = remember(record, nowEpochMs, todayDateLocal) {
        record.resolveLayerAt(nowEpochMs, todayDateLocal)
    }
    val confState = remember(record, nowEpochMs, todayDateLocal) {
        record.resolveConfirmationStateAt(nowEpochMs, todayDateLocal)
    }
    val overlapRes = remember(record) { record.overlapResolution }
    val timeDescription = remember(record, resolvedLayer, nowEpochMs, appLocale) {
        formatRecordWhenLabelVi(record, resolvedLayer, nowEpochMs, appLocale)
    }
    val durationText = remember(record, resolvedLayer, confState, nowEpochMs, appLocale) {
        when {
            record.isCancelled -> if (appLocale == AppLocale.EN) "0m (cancelled)" else "0p (đã hủy)"
            record.isNeedsReconciliation -> if (appLocale == AppLocale.EN) {
                "Needs review · ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(record.durationSeconds, appLocale)}"
            } else {
                "Chưa tính · ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(record.durationSeconds, appLocale)}"
            }
            resolvedLayer == TimeLayer.ACTIVE && confState != ConfirmationState.PENDING_CONFIRMATION -> {
                val actualSecs = record.actualElapsedSecondsAt(nowEpochMs, todayDateLocal)
                "${LedgerAnalyticsCalculator.formatCompactDurationSeconds(actualSecs, appLocale)} / ${
                    LedgerAnalyticsCalculator.formatCompactDurationSeconds(record.durationSeconds, appLocale)
                }"
            }
            else -> LedgerAnalyticsCalculator.formatHoursMinutesFromSeconds(record.durationSeconds)
        }
    }

    val needsCompletionConfirm = remember(record, nowEpochMs) {
        record.requiresCompletionConfirmationAt(nowEpochMs)
    }
    val badgeLabel = when {
        confState == ConfirmationState.CANCELLED -> tr("Đã hủy", "Cancelled")
        overlapRes == OverlapResolution.PENDING -> tr("Chờ đối soát", "Needs check")
        overlapRes == OverlapResolution.BREAK_REJECTED -> tr("Cần làm rõ", "Clarify")
        needsCompletionConfirm -> tr("Chờ xác nhận", "Confirm")
        overlapRes == OverlapResolution.PARALLEL_CONFIRMED -> tr("Song song", "Parallel")
        resolvedLayer == TimeLayer.ACTIVE -> resolvedLayer.localizedBadgeShort(appLocale)
        overlapRes == OverlapResolution.BREAK_CONFIRMED && resolvedLayer != TimeLayer.PLANNED -> tr("Khoảng nghỉ", "Break")
        confState == ConfirmationState.INTERRUPTED -> tr("Gián đoạn", "Ended early")
        confState == ConfirmationState.ADJUSTED -> tr("Đã điều chỉnh", "Adjusted")
        else -> resolvedLayer.localizedBadgeShort(appLocale)
    }

    val (badgeBg, badgeTextColor) = when {
        confState == ConfirmationState.CANCELLED -> WalletSoftNeutral to WalletMuted
        overlapRes == OverlapResolution.PENDING -> WalletWarningBg to WalletWarningText
        overlapRes == OverlapResolution.BREAK_REJECTED -> WalletDangerBg to WalletDangerText
        needsCompletionConfirm -> WalletWarningBg to WalletWarningText
        overlapRes == OverlapResolution.PARALLEL_CONFIRMED -> WalletInfoBg to WalletInfoText
        confState == ConfirmationState.INTERRUPTED -> WalletWarningBg to WalletWarningText
        resolvedLayer == TimeLayer.MEASURED -> WalletMintSoft to WalletMintAccent
        resolvedLayer == TimeLayer.REPORTED_TIMED -> WalletMintTint to WalletMintAccent
        resolvedLayer == TimeLayer.REPORTED_UNTIMED -> WalletSoftNeutral to WalletMuted
        resolvedLayer == TimeLayer.ACTIVE -> WalletInfoBg to WalletInfoText
        else -> WalletWarningBg to WalletWarningText
    }

    val canConfirmToActual = showEditAndDelete &&
        onConfirmActualClick != null &&
        !record.isCancelled &&
        (record.isNeedsReconciliation || resolvedLayer == TimeLayer.PLANNED || resolvedLayer == TimeLayer.ACTIVE)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (showEditAndDelete && onEditClick != null) {
                    Modifier
                        .semantics { role = Role.Button }
                        .heightIn(min = 48.dp)
                        .clickable(onClickLabel = tr("Sửa bản ghi ${record.title}", "Edit ${record.title}")) { onEditClick(record) }
                } else {
                    Modifier
                }
            )
            .padding(vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Hàng 1: Icon nhóm (36.dp) + Tên + Thời lượng dùng hết chiều ngang thẻ
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            CategoryBadge(category = record.category, size = 36.dp)
            Text(
                text = record.title,
                fontSize = 14.sp,
                lineHeight = 18.sp,
                fontWeight = FontWeight.Bold,
                color = WalletInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = durationText,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                color = if (resolvedLayer == TimeLayer.PLANNED) WalletMuted else WalletInk,
                maxLines = 1,
                softWrap = false
            )
        }
        // Hàng 2 (full-width, không bị thụt dưới icon): nhãn trạng thái + mô tả thời gian bên trái; sửa/xóa bên phải.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val rangeOnly = !record.isNeedsReconciliation &&
                !record.isCancelled &&
                (resolvedLayer == TimeLayer.MEASURED || resolvedLayer == TimeLayer.REPORTED_TIMED)
            val untimedPrefix = tr("Chưa gắn giờ · ", "Untimed · ")
            val shownWhen = when {
                rangeOnly -> timeDescription.substringBefore(" · ")
                resolvedLayer == TimeLayer.PLANNED && record.startedAt != null && record.endedAt != null && !record.isNeedsReconciliation ->
                    timeDescription.substringBefore(" · ")
                resolvedLayer == TimeLayer.REPORTED_UNTIMED && timeDescription.startsWith(untimedPrefix) ->
                    timeDescription.removePrefix(untimedPrefix)
                else -> timeDescription
            }
            FlowRow(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(badgeBg)
                        .padding(horizontal = 7.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = badgeLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = badgeTextColor,
                        maxLines = 2
                    )
                }
                Text(
                    text = shownWhen,
                    fontSize = if (rangeOnly) cappedSp(12.5f) else 12.5.sp,
                    color = WalletMuted,
                    maxLines = if (rangeOnly) 1 else 2,
                    softWrap = !rangeOnly,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 3.dp)
                )
            }
            trailingMetaSlot?.invoke()
            if (showEditAndDelete && !canConfirmToActual) {
                if (onEditClick != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .semantics { contentDescription = appLocale.tr("Sửa ${record.title}", "Edit ${record.title}"); role = Role.Button }
                            .clickable { onEditClick(record) },
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphIcon(WalletGlyph.EDIT, color = WalletMintAccent, size = 20.dp)
                    }
                }
                if (onDeleteClick != null) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .semantics { contentDescription = appLocale.tr("Xóa ${record.title}", "Delete ${record.title}"); role = Role.Button }
                            .clickable { onDeleteClick(record) },
                        contentAlignment = Alignment.Center
                    ) {
                        GlyphIcon(WalletGlyph.DELETE, color = WalletDangerText, size = 19.dp)
                    }
                }
            }
        }
        // Hàng 3 (tách bạch nút Xác nhận & Điều chỉnh dùng icon bút chì để không trùng và không tạo khoảng trống trên/dưới).
        if (canConfirmToActual) {
            val confirmBg = if (record.isNeedsReconciliation) Color(0xFFA24C18) else WalletMint
            val (confirmGlyph, confirmLabel) = when {
                record.isNeedsReconciliation -> WalletGlyph.WARNING to tr("Đối soát", "Review")
                needsCompletionConfirm -> WalletGlyph.CONFIRM to tr("Xác nhận", "Confirm")
                else -> WalletGlyph.CONFIRM to tr("Xác nhận", "Confirm")
            }
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 38.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(0.95f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(confirmBg)
                            .semantics { contentDescription = "$confirmLabel ${record.title}"; role = Role.Button }
                            .clickable { onConfirmActualClick?.invoke(record) }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GlyphIcon(confirmGlyph, color = Color.White, size = 12.dp)
                            Text(
                                text = confirmLabel,
                                fontSize = cappedSp(11.5f),
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1.05f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WalletSoftNeutral)
                            .semantics { contentDescription = appLocale.tr("Điều chỉnh ${record.title}", "Adjust ${record.title}"); role = Role.Button }
                            .clickable {
                                if (onEditClick != null) onEditClick(record) else onConfirmActualClick?.invoke(record)
                            }
                            .padding(horizontal = 6.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            GlyphIcon(WalletGlyph.EDIT, color = WalletMintAccent, size = 12.dp)
                            Text(
                                text = tr("Điều chỉnh", "Adjust"),
                                fontSize = cappedSp(11.5f),
                                fontWeight = FontWeight.Bold,
                                color = WalletInk,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                    if (showEditAndDelete && onDeleteClick != null) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalletSoftNeutral)
                                .semantics { contentDescription = appLocale.tr("Xóa ${record.title}", "Delete ${record.title}"); role = Role.Button }
                                .clickable { onDeleteClick(record) },
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphIcon(WalletGlyph.DELETE, color = WalletDangerText, size = 17.dp)
                        }
                    }
                }
            }
        }
    }
}

fun formatRecordWhenLabelVi(
    record: LedgerRecord,
    resolvedLayer: TimeLayer,
    nowEpochMs: Long,
    locale: AppLocale = AppLocale.VI
): String {
    val zone = try {
        ZoneId.of(record.timezone)
    } catch (_: Exception) {
        ZoneId.systemDefault()
    }
    val hmFormatter = DateTimeFormatter.ofPattern("HH:mm")

    if (record.startedAt != null && record.endedAt != null) {
        val startZoned = Instant.ofEpochMilli(record.startedAt).atZone(zone)
        val endZoned = Instant.ofEpochMilli(record.endedAt).atZone(zone)
        val crossDay = startZoned.toLocalDate() != endZoned.toLocalDate()
        val nextDaySuffix = if (crossDay) locale.tr(" (+1 ngày)", " (+1 day)") else ""
        val rangeStr = "${startZoned.format(hmFormatter)}–${endZoned.format(hmFormatter)}$nextDaySuffix"

        val confState = record.resolveConfirmationStateAt(nowEpochMs)
        val overlapSuffix = when (record.overlapResolution) {
            OverlapResolution.PENDING -> locale.tr(
                " · Chờ đối soát (${record.overlapWithTitle ?: "trùng giờ"})",
                " · Needs review (${record.overlapWithTitle ?: "overlap"})"
            )
            OverlapResolution.BREAK_REJECTED -> locale.tr(
                " · Cần làm rõ (${record.overlapWithTitle ?: "không phải nghỉ"})",
                " · Needs clarification (${record.overlapWithTitle ?: "not a break"})"
            )
            OverlapResolution.PARALLEL_CONFIRMED -> locale.tr(" · Hoạt động song song", " · Parallel activity")
            OverlapResolution.BREAK_CONFIRMED -> locale.tr(" · Khoảng nghỉ xác nhận", " · Confirmed break")
            OverlapResolution.NONE -> ""
        }
        if (confState == ConfirmationState.CANCELLED) {
            return "$rangeStr · ${locale.tr("Đã hủy (không diễn ra)", "Cancelled (did not occur)")}"
        }
        if (record.isNeedsReconciliation) {
            return "$rangeStr$overlapSuffix"
        }

        return when (resolvedLayer) {
            TimeLayer.MEASURED -> "$rangeStr · ${locale.tr("Đã đo đồng hồ", "Timer tracked")}$overlapSuffix"
            TimeLayer.REPORTED_TIMED -> {
                val stateLabel = when (confState) {
                    ConfirmationState.ADJUSTED -> locale.tr("Đã điều chỉnh & xác nhận", "Adjusted & confirmed")
                    ConfirmationState.INTERRUPTED -> locale.tr("Gián đoạn / kết thúc sớm", "Interrupted / ended early")
                    else -> locale.tr("Thực tế có giờ", "Logged timed")
                }
                "$rangeStr · $stateLabel$overlapSuffix"
            }
            TimeLayer.ACTIVE -> {
                if (record.requiresCompletionConfirmationAt(nowEpochMs)) {
                    "$rangeStr · ${locale.tr("Đã tới giờ dự kiến, chờ bạn xác nhận", "Planned end reached · confirm actual")}$overlapSuffix"
                } else {
                    val nowHm = Instant.ofEpochMilli(nowEpochMs).atZone(zone).format(hmFormatter)
                    "$rangeStr · ${locale.tr("Đang diễn ra (tính tới $nowHm)", "In progress (up to $nowHm)")}$overlapSuffix"
                }
            }
            TimeLayer.PLANNED -> "$rangeStr · ${locale.tr("Dự kiến (chưa tính vào đã dùng)", "Planned (excluded from actual)")}"
            TimeLayer.REPORTED_UNTIMED -> "$rangeStr · ${locale.tr("Chưa gắn giờ", "Untimed")}"
        }
    }

    return when (resolvedLayer) {
        TimeLayer.PLANNED -> locale.tr("Chưa gắn giờ · Dự kiến", "Untimed · Planned")
        else -> locale.tr("Chưa gắn giờ · Tự khai báo thời lượng", "Untimed · Self-reported duration")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategorySelectorGrid(
    selectedKey: String,
    enabled: Boolean = true,
    onSelectCategory: (String) -> Unit
) {
    val appLocale = LocalAppLocale.current
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        TimeCategory.entries.forEach { category ->
            val selected = category.key == selectedKey
            val bg = if (selected) WalletMint else WalletCardBg
            val textColor = if (selected) Color.White else WalletInk
            val borderColor = if (selected) WalletMint else WalletStroke
            val catName = category.localizedName(appLocale)

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(bg)
                    .border(1.dp, borderColor, RoundedCornerShape(10.dp))
                    .semantics {
                        contentDescription = appLocale.tr("Danh mục $catName", "Category $catName")
                        role = Role.RadioButton
                        this.selected = selected
                    }
                    .clickable(enabled = enabled) { onSelectCategory(category.key) }
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                CategoryIcon(
                    category = category,
                    size = 14.dp,
                    tint = if (selected) Color.White else WalletMint
                )
                Text(
                    text = catName,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = textColor
                )
            }
        }
    }
}

@Composable
private fun LinkedTaskBadgeCard(info: LinkedTaskDisplay) {
    val bg = if (info.isMissingTask) WalletSoftNeutral else WalletMintSoft
    val tint = if (info.isMissingTask) WalletMuted else WalletMintAccent
    val desc = if (info.detailVi != null) "${info.labelVi}. ${info.detailVi}" else info.labelVi
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(11.dp))
            .background(bg)
            .border(1.dp, if (info.isMissingTask) WalletStroke else tint.copy(alpha = 0.25f), RoundedCornerShape(11.dp))
            .semantics(mergeDescendants = true) { contentDescription = desc }
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        GlyphIcon(WalletGlyph.CONFIRM, color = tint, size = 16.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = info.labelVi,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Bold,
                color = if (info.isMissingTask) WalletMuted else WalletInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            info.detailVi?.let { detail ->
                Text(
                    text = detail,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = WalletMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun EditRecordDialog(
    record: LedgerRecord,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        categoryKey: String,
        dateLocal: String,
        durationMinutesText: String,
        startHm: String,
        endHm: String,
        allowFutureAsPlanned: Boolean,
        isMarkedWaste: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null,
    onOpenConfirmation: (() -> Unit)? = null,
    todayDateLocal: String = LocalDate.now().toString(),
    nowEpochMs: Long = System.currentTimeMillis(),
    linkedTask: TaskItem? = null,
    tagSuggestions: List<Tag> = emptyList(),
    allActiveTags: List<Tag> = emptyList(),
    onSaveWithTag: ((
        title: String,
        categoryKey: String,
        dateLocal: String,
        durationMinutesText: String,
        startHm: String,
        endHm: String,
        allowFutureAsPlanned: Boolean,
        isMarkedWaste: Boolean,
        tagId: String?
    ) -> Unit)? = null
) {
    val zone = remember(record.timezone) {
        try {
            ZoneId.of(record.timezone)
        } catch (_: Exception) {
            ZoneId.systemDefault()
        }
    }
    val hmFormatter = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val initialStart = remember(record.startedAt) {
        record.startedAt?.let { Instant.ofEpochMilli(it).atZone(zone).format(hmFormatter) } ?: ""
    }
    val initialEnd = remember(record.endedAt, record.date) {
        record.endedAt?.let { endMs ->
            val endZoned = Instant.ofEpochMilli(endMs).atZone(zone)
            val recDate = runCatching { LocalDate.parse(record.date) }.getOrNull()
            if (recDate != null && endZoned.toLocalDate() == recDate.plusDays(1) && endZoned.hour == 0 && endZoned.minute == 0) {
                "24:00"
            } else {
                endZoned.format(hmFormatter)
            }
        } ?: ""
    }

    var title by remember(record.id) { mutableStateOf(record.title) }
    var categoryKey by remember(record.id) { mutableStateOf(record.category.key) }
    var selectedTagId by remember(record.id) { mutableStateOf(record.tagId) }
    var tagQuery by remember(record.id) { mutableStateOf("") }
    var dateLocal by remember(record.id) { mutableStateOf(record.date) }
    var durationMinutesText by remember(record.id) { mutableStateOf(record.durationMinutes.toString()) }
    var startHm by remember(record.id) { mutableStateOf(initialStart) }
    var endHm by remember(record.id) { mutableStateOf(initialEnd) }
    var allowPlanned by remember(record.id) { mutableStateOf(record.layer == TimeLayer.PLANNED) }
    var markedWaste by remember(record.id) { mutableStateOf(record.isMarkedWaste) }
    var confirmDelete by remember(record.id) { mutableStateOf(false) }

    val appLocale = LocalAppLocale.current
    val nowMs = System.currentTimeMillis()
    val confState = record.resolveConfirmationStateAt(nowMs)
    val canConfirm = !record.isCancelled &&
        (record.layer == TimeLayer.PLANNED || record.layer == TimeLayer.ACTIVE ||
            confState == ConfirmationState.PENDING_CONFIRMATION || record.isNeedsReconciliation)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 480.dp)
                .heightIn(max = 690.dp)
                .imePadding(),
            shape = RoundedCornerShape(24.dp),
            color = WalletCardBg
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr("Chi tiết & Chỉnh sửa", "Details & Edit"),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk,
                        modifier = Modifier.weight(1f)
                    )
                    if (onDelete != null) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(WalletDangerBg)
                                .semantics { contentDescription = appLocale.tr("Xóa ${record.title}", "Delete ${record.title}"); role = Role.Button }
                                .clickable { confirmDelete = true }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphIcon(WalletGlyph.DELETE, color = WalletDangerText, size = 18.dp)
                        }
                    }
                }
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(11.dp))
                            .background(WalletMicroBg)
                            .padding(11.dp)
                    ) {
                        val layerLabel = record.layer.localizedLabel(appLocale)
                        val minSfx = AppTimeFormat.minuteSuffix(appLocale)
                        Text(
                            text = when {
                                record.layer == TimeLayer.REPORTED_UNTIMED ->
                                    tr(
                                        "Hoạt động chưa gắn mốc giờ (chỉ thời lượng). Nhập Giờ bắt đầu & Kết thúc nếu muốn đưa lên dòng thời gian.",
                                        "Untimed activity (duration only). Enter Start & End times to place it on the timeline."
                                    )
                                record.plannedDurationSeconds != null && record.plannedDurationSeconds != record.durationSeconds ->
                                    tr(
                                        "Trạng thái: $layerLabel · Kế hoạch gốc ${((record.plannedDurationSeconds + 30L) / 60L)}$minSfx vs hiện tại ${record.durationMinutes}$minSfx.",
                                        "Status: $layerLabel · Planned ${((record.plannedDurationSeconds + 30L) / 60L)}$minSfx vs actual ${record.durationMinutes}$minSfx."
                                    )
                                else ->
                                    tr(
                                        "Trạng thái hiện tại: $layerLabel. Sửa lịch dự kiến không làm thay đổi lịch sử đã ghi nhận.",
                                        "Current status: $layerLabel. Editing a planned block never alters logged history."
                                    )
                            },
                            fontSize = 12.sp,
                            color = WalletMicroText,
                            lineHeight = 17.sp
                        )
                    }

                    val linkedTaskInfo = remember(record.taskId, linkedTask, appLocale) {
                        ConfirmationEngine.buildLinkedTaskDisplay(record, linkedTask, appLocale)
                    }
                    if (linkedTaskInfo != null) {
                        LinkedTaskBadgeCard(info = linkedTaskInfo)
                    }

                    if (canConfirm && onOpenConfirmation != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(11.dp))
                                .background(WalletMintTint)
                                .border(1.dp, WalletMintAccent.copy(alpha = 0.35f), RoundedCornerShape(11.dp))
                                .walletClickable(onClickLabel = tr("Xác nhận kết quả thực tế", "Confirm actual result")) {
                                    onDismiss()
                                    onOpenConfirmation()
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            GlyphIcon(WalletGlyph.CONFIRM, color = WalletMintAccent, size = 18.dp)
                            Text(
                                text = tr("Xác nhận kết quả thực tế / kết thúc sớm / đối soát", "Confirm actual result / ended early / resolve"),
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = WalletMintAccent
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(110) },
                        label = { Text(tr("Tên hoạt động", "Activity title")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text(
                        text = tr("Danh mục", "Category"),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletMuted
                    )
                    CategorySelectorGrid(
                        selectedKey = categoryKey,
                        onSelectCategory = { categoryKey = it }
                    )

                    val tagPool = allActiveTags.ifEmpty { tagSuggestions }
                    if (tagPool.isNotEmpty() || selectedTagId != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tr("Tag cá nhân", "Personal tag"),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = WalletMuted
                            )
                            if (selectedTagId != null) {
                                TextButton(
                                    onClick = { selectedTagId = null },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                                ) {
                                    Text(tr("Bỏ Tag", "Remove Tag"), fontSize = 11.5.sp, color = WalletDangerText, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                        TagPicker(
                            suggestions = tagSuggestions.ifEmpty { tagPool.take(8) },
                            allActiveTags = tagPool,
                            selectedTagId = selectedTagId,
                            query = tagQuery,
                            onQueryChange = { tagQuery = it },
                            onSelect = { picked ->
                                val nextId = if (selectedTagId == picked) null else picked
                                selectedTagId = nextId
                                val pickedTag = tagPool.firstOrNull { it.id == nextId }
                                if (pickedTag != null) categoryKey = pickedTag.category.key
                            },
                            onCreateClick = null
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dateLocal,
                            onValueChange = { dateLocal = it.trim() },
                            label = { Text(tr("Ngày (YYYY-MM-DD)", "Date (YYYY-MM-DD)")) },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f)
                        )
                        OutlinedTextField(
                            value = durationMinutesText,
                            onValueChange = { durationMinutesText = it.filter { ch -> ch.isDigit() } },
                            label = { Text(tr("Số phút", "Minutes")) },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(0.8f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = startHm,
                            onValueChange = { startHm = it.trim() },
                            label = { Text(tr("Bắt đầu (HH:mm)", "Start (HH:mm)")) },
                            placeholder = { Text("13:00") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = endHm,
                            onValueChange = { endHm = it.trim() },
                            label = { Text(tr("Kết thúc (HH:mm)", "End (HH:mm)")) },
                            placeholder = { Text("14:30") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = tr("Lưu ở trạng thái Dự kiến", "Save as Planned"),
                            fontSize = 12.5.sp,
                            color = WalletInk,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = allowPlanned,
                            onCheckedChange = { allowPlanned = it }
                        )
                    }
                    if (!allowPlanned) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = tr("Đánh dấu lãng phí", "Mark as waste"),
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WalletInk
                                )
                                Text(
                                    text = tr(
                                        "Tắt = giữ ở Phi mục tiêu hoặc Mục tiêu (ngủ/nghỉ/giải trí vừa đủ không phải lãng phí).",
                                        "Off = counts under Non-goal or Goal (rest & moderate leisure are never marked as waste)."
                                    ),
                                    fontSize = 11.sp,
                                    color = WalletMuted,
                                    lineHeight = 14.sp
                                )
                            }
                            Switch(
                                checked = markedWaste,
                                onCheckedChange = { markedWaste = it }
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text(tr("Hủy", "Cancel"), color = WalletMuted, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = {
                            if (onSaveWithTag != null) {
                                onSaveWithTag(
                                    title,
                                    categoryKey,
                                    dateLocal,
                                    durationMinutesText,
                                    startHm,
                                    endHm,
                                    allowPlanned,
                                    markedWaste && !allowPlanned,
                                    selectedTagId
                                )
                            } else {
                                onSave(
                                    title,
                                    categoryKey,
                                    dateLocal,
                                    durationMinutesText,
                                    startHm,
                                    endHm,
                                    allowPlanned,
                                    markedWaste && !allowPlanned
                                )
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)
                    ) {
                        Text(tr("Lưu thay đổi", "Save changes"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    if (confirmDelete && onDelete != null) {
        RecordDeleteConfirmationDialog(
            record = record,
            todayDateLocal = todayDateLocal,
            nowEpochMs = nowEpochMs,
            onConfirmDelete = {
                confirmDelete = false
                onDismiss()
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
fun RecordDeleteConfirmationDialog(
    record: LedgerRecord,
    todayDateLocal: String,
    nowEpochMs: Long = System.currentTimeMillis(),
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val zone = remember { ZoneId.systemDefault() }
    val copy = remember(record, todayDateLocal, nowEpochMs, zone, appLocale) {
        ConfirmationEngine.buildRecordDeleteCopy(
            record = record,
            nowEpochMs = nowEpochMs,
            todayDateLocal = todayDateLocal,
            zoneId = zone,
            locale = appLocale
        )
    }
    WalletDeleteConfirmDialog(
        copy = copy,
        onConfirmDelete = onConfirmDelete,
        onDismiss = onDismiss
    )
}

@Composable
fun TaskDeleteConfirmationDialog(
    task: TaskItem,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val copy = remember(task, appLocale) { ConfirmationEngine.buildTaskDeleteCopy(task, appLocale) }
    WalletDeleteConfirmDialog(
        copy = copy,
        onConfirmDelete = onConfirmDelete,
        onDismiss = onDismiss
    )
}

@Composable
private fun WalletDeleteConfirmDialog(
    copy: DeleteConfirmationCopy,
    onConfirmDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Text(copy.titleVi, fontWeight = FontWeight.ExtraBold, color = WalletInk)
        },
        text = {
            Text(
                text = copy.messageVi,
                fontSize = 12.5.sp,
                lineHeight = 18.sp,
                color = WalletMuted
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirmDelete,
                colors = ButtonDefaults.buttonColors(containerColor = WalletDangerSolid, contentColor = Color.White)
            ) {
                Text(copy.confirmLabelVi, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(copy.cancelLabelVi, color = WalletMuted)
            }
        }
    )
}

@Composable
fun ExportJsonDialog(
    jsonContent: String,
    todayDateLocal: String,
    onDismiss: () -> Unit,
    onSaveToFileClick: (fileName: String, content: String) -> Unit,
    onCopiedToast: () -> Unit
) {
    val context = LocalContext.current
    val shareTitle = tr("Chia sẻ dữ liệu JSON", "Share JSON backup")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Text(
                text = tr("Xuất dữ liệu Time Wallet (JSON)", "Export Time Wallet Data (JSON)"),
                fontSize = 16.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr(
                        "Lưu thành tệp .json vào thiết bị, chia sẻ hoặc sao chép trực tiếp.",
                        "Save as a .json file on this device, share, or copy directly."
                    ),
                    fontSize = 11.sp,
                    color = WalletMuted,
                    lineHeight = 15.sp
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(WalletSoftNeutral)
                        .border(1.dp, WalletStroke, RoundedCornerShape(10.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        // WALLY F6 giả thuyết 4: chỉ xem trước phần đầu; toàn bộ nội dung vẫn dùng để lưu/sao chép.
                        text = if (jsonContent.length > 20_000) {
                            jsonContent.take(20_000) + tr(
                                "\n… (đã rút gọn phần xem trước; tệp lưu có đầy đủ)",
                                "\n… (preview truncated; saved file is complete)"
                            )
                        } else jsonContent,
                        fontSize = 10.sp,
                        color = WalletInk
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            try {
                                val clipboard =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("time-wallet-json", jsonContent))
                                onCopiedToast()
                            } catch (_: Exception) {
                                // Dữ liệu quá lớn cho clipboard: hãy dùng "Lưu thành tệp".
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr("Sao chép", "Copy"), fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "application/json"
                                putExtra(Intent.EXTRA_TITLE, "time-wallet-$todayDateLocal.json")
                                putExtra(Intent.EXTRA_TEXT, jsonContent)
                            }
                            try {
                                context.startActivity(Intent.createChooser(sendIntent, shareTitle))
                            } catch (_: Exception) {
                                // Quá lớn để chia sẻ qua Intent (TransactionTooLarge): hãy dùng "Lưu thành tệp".
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(tr("Chia sẻ", "Share"), fontSize = 12.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSaveToFileClick("time-wallet-$todayDateLocal.json", jsonContent)
                },
                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)
            ) {
                Text(tr("Lưu tệp .JSON", "Save .JSON file"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Đóng", "Close"), color = WalletMuted)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportJsonDialog(
    state: ImportBackupUiState,
    onJsonChange: (String) -> Unit,
    onPickFileClick: () -> Unit,
    onConfirm: (BackupRestoreMode) -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    var selectedMode by remember { mutableStateOf(BackupRestoreMode.MERGE_SAFE) }
    val parsed = state.parsedPayload

    AlertDialog(
        onDismissRequest = { if (!state.isRestoring) onDismiss() },
        containerColor = WalletCardBg,
        title = {
            Text(
                text = tr("Nhập & khôi phục dữ liệu (JSON)", "Import & Restore Data (JSON)"),
                fontSize = 16.5.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(WalletMicroBg)
                        .padding(9.dp)
                ) {
                    Text(
                        text = tr(
                            "• Chọn tệp .json đã xuất (hoặc dán nội dung JSON) để chuyển dữ liệu sang bản Release mà không mất bản ghi, tag, mục tiêu, ngân sách hay phản tư.\n" +
                                "• Khóa API AI & cấu hình bảo mật được giữ riêng trên thiết bị, không bị ghi đè.",
                            "• Choose an exported .json file (or paste JSON) to migrate data cleanly without losing records, tags, goals, budgets, or reviews.\n" +
                                "• AI API keys and security settings stay local on your device and are never overwritten."
                        ),
                        fontSize = 10.5.sp,
                        color = WalletMicroText,
                        lineHeight = 14.5.sp
                    )
                }

                OutlinedButton(
                    onClick = onPickFileClick,
                    enabled = !state.isRestoring,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text(tr("Chọn tệp .JSON từ thiết bị", "Choose .JSON file from device"), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }

                if (state.rawJson.length > 20_000) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WalletSoftNeutral)
                            .border(1.dp, WalletStroke, RoundedCornerShape(10.dp))
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = tr(
                                    "Đã nạp tệp JSON (${state.rawJson.length} ký tự). Xem trước 500 ký tự đầu:\n" + state.rawJson.take(500) + "…",
                                    "Loaded JSON file (${state.rawJson.length} chars). First 500 chars preview:\n" + state.rawJson.take(500) + "…"
                                ),
                                fontSize = 10.sp,
                                color = WalletInk,
                                lineHeight = 14.sp
                            )
                            TextButton(
                                onClick = { onJsonChange("") },
                                enabled = !state.isRestoring,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(tr("Xóa nội dung đã nạp", "Clear loaded content"), fontSize = 11.5.sp)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = state.rawJson,
                        onValueChange = onJsonChange,
                        enabled = !state.isRestoring,
                        label = { Text(tr("Nội dung sao lưu JSON", "JSON backup content")) },
                        placeholder = { Text("{\"schemaVersion\": 1, \"items\": [...]}") },
                        minLines = 3,
                        maxLines = 6,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(WalletDangerBg)
                            .border(1.dp, WalletDangerBorder, RoundedCornerShape(9.dp))
                            .padding(9.dp)
                    ) {
                        Text(
                            text = state.errorMessage,
                            fontSize = 11.sp,
                            color = WalletDangerText,
                            lineHeight = 15.sp
                        )
                    }
                }

                if (parsed != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(9.dp))
                            .background(WalletMintSoft)
                            .border(1.dp, WalletMint.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                            .padding(9.dp)
                    ) {
                        Text(
                            text = tr(
                                "Hợp lệ · Phát hiện ${parsed.records.size} bản ghi, ${parsed.tags.size} tag, ${parsed.goals.size} mục tiêu, ${parsed.budgets.size} ngân sách, ${parsed.dailyReviews.size} phản tư ngày.",
                                "Valid · Found ${parsed.records.size} records, ${parsed.tags.size} tags, ${parsed.goals.size} goals, ${parsed.budgets.size} budgets, ${parsed.dailyReviews.size} daily reviews."
                            ),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletInk,
                            lineHeight = 15.sp
                        )
                    }
                }

                Text(
                    text = tr("Chế độ khôi phục", "Restore mode"),
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletInk
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    BackupRestoreMode.entries.forEach { mode ->
                        val active = selectedMode == mode
                        val modeLabel = mode.localizedLabel(appLocale)
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) (if (mode == BackupRestoreMode.REPLACE_ALL) WalletDangerBg else WalletMintSoft) else WalletSoftNeutral)
                                .border(
                                    1.dp,
                                    if (active) (if (mode == BackupRestoreMode.REPLACE_ALL) WalletDangerText else WalletMint) else WalletStroke,
                                    RoundedCornerShape(10.dp)
                                )
                                .walletClickable(
                                    onClickLabel = modeLabel,
                                    enabled = !state.isRestoring,
                                    onClick = { selectedMode = mode }
                                )
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = modeLabel,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                color = if (active && mode == BackupRestoreMode.REPLACE_ALL) WalletDangerText else WalletInk
                            )
                        }
                    }
                }
                Text(
                    text = if (selectedMode == BackupRestoreMode.MERGE_SAFE) {
                        tr(
                            "Gộp an toàn: Giữ dữ liệu đang có, chỉ thêm bản ghi chưa trùng mã/khóa và không chồng lấn giờ.",
                            "Safe merge: Keeps existing data, adding only non-duplicate items without time overlaps."
                        )
                    } else {
                        tr(
                            "Khôi phục toàn bộ: Thay thế toàn bộ sổ cái, tag, mục tiêu, ngân sách và phản tư hiện tại bằng tệp sao lưu (nên dùng khi chuyển máy/Debug → Release).",
                            "Replace all: Replaces current ledger, tags, goals, budgets, and reviews with this backup (ideal when migrating devices)."
                        )
                    },
                    fontSize = 10.5.sp,
                    color = if (selectedMode == BackupRestoreMode.REPLACE_ALL) WalletDangerText else WalletMuted,
                    lineHeight = 14.5.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMode) },
                enabled = parsed != null && state.errorMessage == null && !state.isRestoring,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedMode == BackupRestoreMode.REPLACE_ALL) WalletDangerText else WalletMint
                )
            ) {
                Text(
                    text = if (state.isRestoring) tr("Đang khôi phục…", "Restoring…") else selectedMode.localizedLabel(appLocale),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !state.isRestoring) {
                Text(tr("Hủy", "Cancel"), color = WalletMuted)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiSettingsDialog(
    initialPreferences: AiPreferences,
    onDismiss: () -> Unit,
    onSave: (optIn: Boolean, baseUrl: String, apiKey: String, modelName: String) -> Unit,
    connectionTestMessage: String? = null,
    connectionTesting: Boolean = false,
    diagnosticsText: String = "",
    onTestConnection: (baseUrl: String, apiKey: String, modelName: String) -> Unit = { _, _, _ -> },
    availableModels: List<String> = emptyList(),
    modelsLoading: Boolean = false,
    onFetchModels: (baseUrl: String, apiKey: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val appLocale = LocalAppLocale.current
    var optIn by remember { mutableStateOf(initialPreferences.optInEnabled) }
    var baseUrl by remember { mutableStateOf(initialPreferences.baseUrl) }
    var apiKey by remember { mutableStateOf(initialPreferences.apiKey) }
    var modelName by remember { mutableStateOf(initialPreferences.modelName) }

    val initialHost = remember(initialPreferences.baseUrl) {
        AiPreferences.extractValidatedHttpsHost(initialPreferences.baseUrl) ?: initialPreferences.trustedHost
    }
    val currentValidatedHost = remember(baseUrl) {
        AiPreferences.extractValidatedHttpsHost(baseUrl)
    }
    val activeProvider = remember(baseUrl) {
        AiProviderPreset.detectFromBaseUrl(baseUrl)
    }
    val modelChoices = remember(availableModels, activeProvider) {
        (availableModels + activeProvider.suggestedModels).distinct()
    }
    // v1.0.12 (P1-AI): báo NGAY trong hộp thoại (thông báo dạng toast nằm sau hộp thoại nên người dùng không thấy) và không cho lưu/kiểm tra khóa hỏng.
    val keyProblem = remember(apiKey) { ApiKeyHygiene.check(ApiKeyHygiene.normalize(apiKey)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GlyphIcon(WalletGlyph.SETTINGS, color = WalletMint, size = 20.dp)
                Text(
                    text = tr("Cấu hình AI đề xuất (Opt-in)", "AI Assistant Settings (Opt-in)"),
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletInk
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(9.dp))
                        .background(WalletMicroBg)
                        .padding(horizontal = 9.dp, vertical = 7.dp)
                ) {
                    val hostDisplay = currentValidatedHost ?: tr("URL cần https://", "https:// URL required")
                    Text(
                        text = tr(
                            "HTTPS · Key mã hóa AES-GCM gắn theo host ($hostDisplay) · Không gửi sổ cái.",
                            "HTTPS · API key AES-GCM scoped to $hostDisplay · Ledger stays local."
                        ),
                        fontSize = 10.5.sp,
                        color = WalletMicroText,
                        lineHeight = 14.sp
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (currentValidatedHost != null) {
                            tr("Bật AI qua $currentValidatedHost", "Enable AI via $currentValidatedHost")
                        } else {
                            tr("Bật AI API (Opt-in)", "Enable AI API (Opt-in)")
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = optIn,
                        onCheckedChange = { optIn = it },
                        colors = walletSwitchColors(WalletMint)
                    )
                }

                var showAdvanced by remember { mutableStateOf(false) }

                if (activeProvider == AiProviderPreset.FOZA) {
                    WallyModelModeSelector(
                        currentModelName = modelName,
                        onSelectPreset = { modelName = it.modelId },
                        compact = false,
                        showAutoFutureHint = false
                    )
                }

                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = {
                        Text(
                            if (currentValidatedHost != null && !currentValidatedHost.equals(initialHost, ignoreCase = true)) {
                                tr("Nhập lại API Key cho $currentValidatedHost", "Re-enter API Key for $currentValidatedHost")
                            } else {
                                "API Key (Bearer Token)"
                            }
                        )
                    },
                    placeholder = { Text("sk-...") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                    modifier = Modifier.fillMaxWidth()
                )
                if (keyProblem != null) {
                    Text(
                        text = tr(
                            "Khóa API có ký tự không hợp lệ ở vị trí ${keyProblem.position} (${keyProblem.localizedKind(appLocale)}). Hãy dán lại khóa.",
                            "API key has an invalid character at position ${keyProblem.position} (${keyProblem.localizedKind(appLocale)}). Please paste again."
                        ),
                        fontSize = 11.sp, color = WalletDangerText, lineHeight = 15.sp,
                        modifier = Modifier.semantics { contentDescription = appLocale.tr("Lỗi khóa API", "API key error") }
                    )
                }
                if (initialPreferences.keyUnavailable && apiKey.isEmpty()) {
                    Text(
                        text = tr(
                            "Khóa đã lưu không đọc được trên thiết bị này. Hãy nhập lại. Sổ cái và nhập thủ công không bị ảnh hưởng.",
                            "Saved API key could not be unlocked on this device. Please re-enter it. Your ledger and manual logging remain unaffected."
                        ),
                        fontSize = 10.5.sp, color = WalletWarningText, lineHeight = 15.sp
                    )
                }

                // WALLY: kiểm tra kết nối bằng payload tổng hợp "ping"; không gửi nhật ký của bạn.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedButton(
                        onClick = { onTestConnection(baseUrl, apiKey, modelName) },
                        enabled = !connectionTesting && !modelsLoading && currentValidatedHost != null && apiKey.isNotBlank() && keyProblem == null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (connectionTesting) tr("Đang kiểm tra…", "Testing…") else tr("Kiểm tra kết nối", "Test connection"),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
                if (!connectionTestMessage.isNullOrBlank()) {
                    Text(text = connectionTestMessage, fontSize = 11.sp, color = WalletInk, lineHeight = 15.sp)
                    if (connectionTestMessage.startsWith("✗") && (connectionTestMessage.contains("503") || connectionTestMessage.contains("5xx") || connectionTestMessage.contains("403") || connectionTestMessage.contains("404"))) {
                        Text(
                            text = tr(
                                "Gợi ý: Kiểm tra lại Base URL hoặc đổi model trong Cài đặt nâng cao rồi Thử lại.",
                                "Tip: Verify Base URL or change the model in Advanced settings and retry."
                            ),
                            fontSize = 10.sp,
                            color = WalletWarningText,
                            lineHeight = 14.sp
                        )
                    }
                }

                // Mục Nâng cao: gom toàn bộ nhà cung cấp, Base URL, routing ID (`cinb/...`), Tải model & ghi chú kỹ thuật
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WalletSoftNeutral)
                        .walletClickable(onClickLabel = tr("Bật hoặc ẩn cài đặt AI nâng cao", "Toggle advanced AI settings")) { showAdvanced = !showAdvanced }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = tr("Cài đặt nâng cao (Nhà cung cấp, URL, Model ID)", "Advanced settings (Provider, URL, Model ID)"),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (showAdvanced) "▴" else "▾",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletMintAccent
                    )
                }

                if (showAdvanced) {
                    Text(tr("Nhà cung cấp", "Provider"), fontSize = 11.sp, fontWeight = FontWeight.Bold, color = WalletMuted)
                    CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 34.dp) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            AiProviderPreset.entries.forEach { preset ->
                                val isSel = activeProvider == preset
                                val presetLabel = preset.localizedLabel(appLocale)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (isSel) WalletMintDark else WalletSoftNeutral)
                                        .border(
                                            1.dp,
                                            if (isSel) WalletMintDark else WalletStroke,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .semantics { selected = isSel }
                                        .walletClickable(
                                            onClickLabel = tr("Chọn nhà cung cấp $presetLabel", "Select provider $presetLabel"),
                                            role = Role.RadioButton
                                        ) {
                                            if (preset == AiProviderPreset.CUSTOM) {
                                                if (activeProvider != AiProviderPreset.CUSTOM) {
                                                    baseUrl = ""
                                                }
                                            } else if (activeProvider != preset && preset.baseUrl.isNotEmpty()) {
                                                val nextHost = AiPreferences.extractValidatedHttpsHost(preset.baseUrl)
                                                if (nextHost != null && !nextHost.equals(initialHost, ignoreCase = true) && apiKey == initialPreferences.apiKey) {
                                                    apiKey = ""
                                                }
                                                baseUrl = preset.baseUrl
                                                if (preset.suggestedModels.isNotEmpty() && (modelName.isBlank() || modelName.trim() in activeProvider.suggestedModels)) {
                                                    modelName = preset.suggestedModels.first()
                                                }
                                            }
                                        }
                                        .padding(horizontal = 10.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = presetLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isSel) Color.White else WalletInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = { nextUrl ->
                            val nextHost = AiPreferences.extractValidatedHttpsHost(nextUrl)
                            if (nextHost != null && !nextHost.equals(initialHost, ignoreCase = true) && apiKey == initialPreferences.apiKey) {
                                // Không tự động giữ lại khóa API cũ khi người dùng đổi sang host mới
                                apiKey = ""
                            }
                            baseUrl = nextUrl
                        },
                        label = { Text("Base URL (OpenAI-compatible https://)") },
                        placeholder = { Text("https://api.openai.com/v1") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = modelName,
                        onValueChange = { modelName = it },
                        label = { Text(tr("Tên model (ID gửi API)", "Model ID (sent to API)")) },
                        placeholder = { Text(activeProvider.suggestedModels.firstOrNull() ?: AiPreferences.DEFAULT_AI_MODEL) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (modelChoices.isNotEmpty()) {
                        CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 34.dp) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                modelChoices.take(12).forEach { id ->
                                    val isSel = modelName.trim().equals(id, ignoreCase = true)
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isSel) WalletMintSoft else WalletSoftNeutral)
                                            .border(1.dp, if (isSel) WalletMint else WalletStroke, RoundedCornerShape(8.dp))
                                            .semantics { selected = isSel }
                                            .walletClickable(
                                                onClickLabel = tr("Chọn model $id", "Select model $id"),
                                                role = Role.RadioButton
                                            ) { modelName = id }
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = id,
                                            fontSize = 10.sp,
                                            fontWeight = if (isSel) FontWeight.ExtraBold else FontWeight.SemiBold,
                                            color = if (isSel) WalletMintAccent else WalletInk,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = { onFetchModels(baseUrl, apiKey) },
                        enabled = !modelsLoading && !connectionTesting && currentValidatedHost != null && apiKey.isNotBlank() && keyProblem == null,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (modelsLoading) tr("Đang tải…", "Loading…") else tr("Tải danh sách model từ host", "Load models from host"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }

                    WallyAiDeveloperRoutingNote()
                }
                if (diagnosticsText.isNotBlank() && showAdvanced) {
                    Text(
                        text = tr("Chẩn đoán gần đây (không chứa khóa hay nội dung nhật ký)", "Recent diagnostics (no keys or log content)"),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletMuted
                    )
                    Text(text = diagnosticsText.take(1800), fontSize = 8.5.sp, color = WalletMicroText, lineHeight = 11.sp)
                    TextButton(onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("time-wallet-ai-diagnostics", diagnosticsText))
                    }, modifier = Modifier.heightIn(min = 48.dp)) { Text(tr("Sao chép chẩn đoán", "Copy diagnostics"), fontSize = 11.sp) }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(optIn, baseUrl, apiKey, modelName) },
                enabled = (!optIn || currentValidatedHost != null) && keyProblem == null,
                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)
            ) {
                Text(tr("Xác nhận & Lưu", "Confirm & Save"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Hủy", "Cancel"), color = WalletMuted)
            }
        }
    )
}

@Composable
fun ProductInfoDialog(
    onDismiss: () -> Unit,
    crashReport: String? = null,
    onClearCrashReport: () -> Unit = {}
) {
    val context = LocalContext.current
    // Hiển thị phiên bản thật của bản đang cài để Owner đối chiếu với APK candidate.
    val versionLabel = remember {
        try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_launcher_wallet),
                    contentDescription = null,
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                )
                Text(
                    text = if (versionLabel.isBlank()) "Time Wallet" else "Time Wallet v$versionLabel",
                    fontSize = 16.5.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletInk
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tr(
                        "Trợ lý thời gian cá nhân giúp sinh viên và người đi làm học tập, làm việc có chủ đích hơn — hiểu đúng 24 giờ để chủ động phân bổ mà không phán xét nghỉ ngơi.",
                        "A personal time assistant that helps students and professionals work and study with intention — seeing a full 24h day clearly without shaming rest."
                    ),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = WalletMicroText,
                    lineHeight = 16.sp
                )
                HorizontalDivider(color = WalletStroke)
                Text(
                    text = tr(
                        "• 5 trạng thái sổ cái:\n" +
                            "  1. Đã đo đồng hồ (MEASURED)\n" +
                            "  2. Thực tế có giờ (REPORTED_TIMED)\n" +
                            "  3. Thực tế chưa gắn giờ (REPORTED_UNTIMED)\n" +
                            "  4. Đang diễn ra (ACTIVE — chỉ tính phần đã qua)\n" +
                            "  5. Dự kiến (PLANNED — không tính vào thời gian đã dùng)\n" +
                            "• Dashboard tách rõ Quỹ còn lại trong ngày và Thời gian chưa ghi nhận trong quá khứ.",
                        "• 5 Ledger states:\n" +
                            "  1. Measured by timer (MEASURED)\n" +
                            "  2. Reported with timestamps (REPORTED_TIMED)\n" +
                            "  3. Untimed duration only (REPORTED_UNTIMED)\n" +
                            "  4. In progress (ACTIVE — counts elapsed portion only)\n" +
                            "  5. Planned (PLANNED — excluded from actual time)\n" +
                            "• Dashboard separates remaining day time and unlogged past hours cleanly."
                    ),
                    fontSize = 11.sp,
                    color = WalletInk,
                    lineHeight = 16.sp
                )
                if (!crashReport.isNullOrBlank()) {
                    // v1.0.10: hiện THỜI ĐIỂM và PHIÊN BẢN thực sự phát sinh lỗi. Bản ghi cũ chưa có phiên bản => "không xác định",
                    // tuyệt đối không gán cho bản đang cài. Văn bản thô bên dưới giữ nguyên; không có gì bị xóa hay sửa tự động.
                    val latestHeader = remember(crashReport) { CrashReportInfo.parse(crashReport).header() }
                    val previousReport = remember(crashReport) { CrashRecorder.readPrevious() }
                    val prevSectionTitle = tr("Bản ghi lỗi trước đó", "Previous error log")
                    HorizontalDivider(color = WalletStroke)
                    Text(
                        text = tr(
                            "Nhật ký lỗi gần nhất (đã che nội dung riêng tư, không chứa khóa API hay nhật ký của bạn)",
                            "Latest error log (privacy-redacted, no API keys or ledger entries)"
                        ),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletInk
                    )
                    Text(
                        text = latestHeader,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = WalletInk,
                        lineHeight = 14.sp
                    )
                    Text(
                        text = crashReport.take(900),
                        fontSize = 9.sp,
                        color = WalletMicroText,
                        lineHeight = 12.sp
                    )
                    if (!previousReport.isNullOrBlank()) {
                        Text(
                            text = tr("Bản ghi lỗi trước đó (được giữ lại, không bị ghi đè)", "Previous error log (retained, never overwritten)"),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletInk
                        )
                        Text(
                            text = CrashReportInfo.parse(previousReport).header(),
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletInk,
                            lineHeight = 14.sp
                        )
                        Text(
                            text = previousReport.take(600),
                            fontSize = 9.sp,
                            color = WalletMicroText,
                            lineHeight = 12.sp
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            val copied = latestHeader + "\n" + crashReport + if (!previousReport.isNullOrBlank()) {
                                "\n\n--- $prevSectionTitle ---\n" + CrashReportInfo.parse(previousReport).header() + "\n" + previousReport
                            } else {
                                ""
                            }
                            cm.setPrimaryClip(ClipData.newPlainText("time-wallet-error-log", copied))
                        }) { Text(tr("Sao chép", "Copy"), fontSize = 12.sp) }
                        TextButton(onClick = onClearCrashReport) { Text(tr("Xóa nhật ký", "Clear log"), fontSize = 12.sp) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)
            ) {
                Text(tr("Đã hiểu", "Got it"), fontWeight = FontWeight.Bold)
            }
        }
    )
}

@Composable
fun DangerOutlineButton(
    text: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, WalletDangerBorder),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = WalletDangerBg,
            contentColor = WalletDangerText
        ),
        contentPadding = PaddingValues(vertical = 11.dp, horizontal = 12.dp)
    ) {
        Text(text = text, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeBudgetItemCard(
    progress: TimeBudgetProgress,
    compactMode: Boolean = false,
    onEditClick: (TimeCategory) -> Unit,
    onDeleteClick: ((TimeCategory) -> Unit)? = null,
    modifier: Modifier = Modifier,
    isBeingDragged: Boolean = false,
    dragHandleContent: (@Composable () -> Unit)? = null,
    extraFooterContent: (@Composable () -> Unit)? = null
) {
    val appLocale = LocalAppLocale.current
    val cat = progress.category
    val catName = cat.localizedName(appLocale)
    val catColor = Color(cat.colorHex)
    val barColor = if (progress.combinedIsExceeded) Color(0xFFD97706) else catColor
    val diffBadgeBg = if (progress.combinedIsExceeded) WalletWarningBg else WalletMintSoft
    val diffBadgeText = if (progress.combinedIsExceeded) WalletWarningText else WalletMintAccent
    val percentInt = (progress.combinedProgressFraction * 100f).toInt()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(if (isBeingDragged) WalletMintSoft else WalletCardBg)
            .border(
                width = if (isBeingDragged) 2.dp else 1.dp,
                color = if (isBeingDragged) WalletMint else WalletStroke,
                shape = RoundedCornerShape(20.dp)
            )
            .semantics { role = Role.Button }
            .heightIn(min = 48.dp)
            .clickable { onEditClick(cat) }
            .padding(if (compactMode) 14.dp else 16.dp)
    ) {
        // v1.0.10 - bố cục XẾP CHỒNG (không còn một hàng ngang ép chữ):
        // hàng 1 = (tay kéo) + biểu tượng + TÊN (tối đa 2 dòng) + sửa/xóa; hàng 2 = chip kỳ hạn/ưu tiên + nhãn còn/vượt (tự xuống dòng nguyên khối);
        // hàng 3 = câu tiến độ ở TOÀN BỘ chiều rộng thẻ; sau đó là thanh tiến độ như cũ.
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            dragHandleContent?.invoke()
            CategoryBadge(category = cat, size = if (compactMode) 38.dp else 42.dp)

            Text(
                text = catName,
                fontSize = if (compactMode) 15.sp else 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .semantics { contentDescription = appLocale.tr("Sửa ngân sách $catName", "Edit $catName budget"); role = Role.Button }
                    .clickable { onEditClick(cat) },
                contentAlignment = Alignment.Center
            ) {
                GlyphIcon(WalletGlyph.EDIT, color = WalletMintAccent, size = 20.dp)
            }

            if (!compactMode && onDeleteClick != null) {
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .semantics { contentDescription = appLocale.tr("Xóa ngân sách $catName", "Delete $catName budget"); role = Role.Button }
                        .clickable { onDeleteClick(cat) },
                    contentAlignment = Alignment.Center
                ) {
                    GlyphIcon(WalletGlyph.DELETE, color = WalletDangerText, size = 19.dp)
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(WalletSoftNeutral)
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text(
                    text = progress.period.localizedLabel(appLocale),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletMuted,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (!compactMode && progress.budget.isPriority) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(WalletMintSoft)
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = tr("★ Ưu tiên", "★ Priority"),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = WalletMintAccent,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(diffBadgeBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = progress.combinedDifferenceLabel(appLocale),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = diffBadgeText,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = tr(
                "Đã ghi nhận: ${progress.combinedUsedFormatted(appLocale)} / Mục tiêu: ${progress.targetFormatted(appLocale)}",
                "Logged: ${progress.combinedUsedFormatted(appLocale)} / Target: ${progress.targetFormatted(appLocale)}"
            ),
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = WalletMuted
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Progress Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(10.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(WalletUntrackedBar)
            ) {
                if (progress.combinedProgressFraction > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.combinedProgressFraction.coerceIn(0.03f, 1f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(8.dp))
                            .background(barColor)
                    )
                }
            }
            Text(
                text = "$percentInt%",
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = WalletMuted,
                maxLines = 1,
                softWrap = false
            )
        }

        if (progress.untimedNoteSeconds > 0L || progress.plannedSeconds > 0L) {
            Spacer(modifier = Modifier.height(5.dp))
            val extraParts = buildList {
                if (progress.untimedNoteSeconds > 0L) {
                    add(
                        tr(
                            "Đã gồm chưa gắn giờ: ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(progress.untimedNoteSeconds, appLocale)}",
                            "Includes untimed: ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(progress.untimedNoteSeconds, appLocale)}"
                        )
                    )
                }
                if (progress.plannedSeconds > 0L) {
                    add(
                        tr(
                            "Dự kiến: ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(progress.plannedSeconds, appLocale)}",
                            "Planned: ${LedgerAnalyticsCalculator.formatCompactDurationSeconds(progress.plannedSeconds, appLocale)}"
                        )
                    )
                }
            }.joinToString(" · ")
            Text(
                text = extraParts + if (progress.plannedSeconds > 0L) {
                    tr(" (dự kiến không tính vào đã ghi nhận)", " (planned excluded from logged)")
                } else "",
                fontSize = 11.5.sp,
                color = Color(0xFF7B8C81)
            )
        }
        extraFooterContent?.invoke()
    }
}

data class BudgetEditorDraft(
    val categoryKey: String,
    val period: BudgetPeriod,
    val hoursText: String,
    val minutesText: String,
    val isPriority: Boolean
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TimeBudgetEditorDialog(
    initialCategory: TimeCategory?,
    existingBudgets: List<CategoryTimeBudget>,
    onDismiss: () -> Unit,
    onSave: (
        categoryKey: String,
        period: BudgetPeriod,
        targetHoursText: String,
        targetMinutesText: String,
        isPriority: Boolean
    ) -> Unit,
    onDelete: (categoryKey: String) -> Unit,
    preservedDraft: BudgetEditorDraft? = null,
    onDeleteWithDraft: ((BudgetEditorDraft) -> Unit)? = null
) {
    val startCategory = initialCategory ?: existingBudgets.firstOrNull()?.category ?: TimeCategory.WORK
    val seedCategoryKey = preservedDraft?.categoryKey ?: startCategory.key
    var selectedCategoryKey by remember { mutableStateOf(seedCategoryKey) }

    val matchedBudget = remember(selectedCategoryKey, existingBudgets) {
        existingBudgets.firstOrNull { it.category.key == selectedCategoryKey }
    }
    val usePreserved = preservedDraft != null && preservedDraft.categoryKey == seedCategoryKey

    var selectedPeriod by remember {
        mutableStateOf(
            if (usePreserved) preservedDraft!!.period
            else matchedBudget?.period ?: BudgetPeriod.WEEKLY
        )
    }
    var hoursText by remember {
        mutableStateOf(
            if (usePreserved) preservedDraft!!.hoursText
            else ((matchedBudget?.targetMinutes ?: 600) / 60).toString()
        )
    }
    var minutesText by remember {
        mutableStateOf(
            if (usePreserved) preservedDraft!!.minutesText
            else ((matchedBudget?.targetMinutes ?: 0) % 60).toString()
        )
    }
    var isPriority by remember {
        mutableStateOf(
            if (usePreserved) preservedDraft!!.isPriority
            else matchedBudget?.isPriority ?: true
        )
    }

    val appLocale = LocalAppLocale.current
    val shareMdTitle = tr("Chia sẻ Markdown", "Share Markdown")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Text(
                text = if (matchedBudget != null) tr("Chỉnh sửa ngân sách thời gian", "Edit Time Budget") else tr("Đặt ngân sách thời gian", "Set Time Budget"),
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                color = WalletInk
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = tr("Chọn danh mục", "Select category"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletMuted
                )
                CategorySelectorGrid(
                    selectedKey = selectedCategoryKey,
                    onSelectCategory = { nextKey ->
                        if (nextKey != selectedCategoryKey) {
                            selectedCategoryKey = nextKey
                            val nextBudget = existingBudgets.firstOrNull { it.category.key == nextKey }
                            selectedPeriod = nextBudget?.period ?: BudgetPeriod.WEEKLY
                            hoursText = ((nextBudget?.targetMinutes ?: 600) / 60).toString()
                            minutesText = ((nextBudget?.targetMinutes ?: 0) % 60).toString()
                            isPriority = nextBudget?.isPriority ?: true
                        }
                    }
                )

                Text(
                    text = tr("Chu kỳ ngân sách", "Budget period"),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = WalletMuted
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BudgetPeriod.entries.forEach { period ->
                        val selected = period == selectedPeriod
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) WalletMint else WalletSoftNeutral)
                                .border(
                                    1.dp,
                                    if (selected) WalletMint else WalletStroke,
                                    RoundedCornerShape(10.dp)
                                )
                                .semantics { role = Role.Button }
                                .clickable { selectedPeriod = period }
                                .padding(vertical = 9.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = period.localizedLabel(appLocale),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (selected) Color.White else WalletInk
                            )
                        }
                    }
                }

                // Quick preset chips
                val presetsHours = if (selectedPeriod == BudgetPeriod.WEEKLY) {
                    listOf(5, 10, 15, 20)
                } else {
                    listOf(1, 2, 4, 8)
                }
                // WALLY F5: nhãn riêng một dòng + FlowRow; chip không lặp "/tuần" và không xuống dòng từng ký tự.
                val periodLower = selectedPeriod.localizedLabel(appLocale).lowercase()
                Text(
                    text = tr("Chọn nhanh ($periodLower)", "Quick presets ($periodLower)"),
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = WalletMuted
                )
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    presetsHours.forEach { presetH ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(WalletMintTint)
                                .semantics { contentDescription = appLocale.tr("Đặt ${presetH} giờ $periodLower", "Set ${presetH}h $periodLower"); role = Role.Button }
                                .clickable {
                                    hoursText = presetH.toString()
                                    minutesText = "0"
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "${presetH}h",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = WalletMint,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = hoursText,
                        onValueChange = { hoursText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text(tr("Số giờ", "Hours")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minutesText,
                        onValueChange = { minutesText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text(tr("Số phút (0–59)", "Minutes (0–59)")) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(WalletSoftNeutral)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = tr("Ưu tiên trên Dashboard", "Pin to Home Dashboard"),
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletInk
                        )
                        Text(
                            text = tr("Dashboard hiển thị tối đa 3 ngân sách ưu tiên.", "Home shows up to 3 priority budgets."),
                            fontSize = 9.5.sp,
                            color = WalletMuted
                        )
                    }
                    Switch(
                        checked = isPriority,
                        onCheckedChange = { isPriority = it }
                    )
                }

                if (matchedBudget != null) {
                    DangerOutlineButton(
                        text = tr("Xóa ngân sách danh mục này", "Delete this category budget"),
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            val draft = BudgetEditorDraft(
                                categoryKey = selectedCategoryKey,
                                period = selectedPeriod,
                                hoursText = hoursText,
                                minutesText = minutesText,
                                isPriority = isPriority
                            )
                            if (onDeleteWithDraft != null) {
                                onDeleteWithDraft(draft)
                            } else {
                                onDelete(selectedCategoryKey)
                            }
                        }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        selectedCategoryKey,
                        selectedPeriod,
                        hoursText,
                        minutesText,
                        isPriority
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White)
            ) {
                Text(tr("Lưu mục tiêu", "Save goal"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(tr("Hủy", "Cancel"), color = WalletMuted)
            }
        }
    )
    @Suppress("UNUSED_VARIABLE")
    val unusedShareTitle = shareMdTitle
}

/** v1.0.10: xác nhận ngắn trước khi xóa MỤC TIÊU ngân sách (từ nút × ở Phân tích và từ hộp thoại sửa). Không đụng bản ghi thời gian. */
@Composable
fun BudgetDeleteConfirmDialog(
    categoryKey: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val name = TimeCategory.fromKeyOrDefault(categoryKey).localizedName(appLocale)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Xóa ngân sách?", "Delete budget?"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Text(
                text = tr(
                    "Xóa mục tiêu ngân sách \"$name\"? Các bản ghi thời gian đã lưu không bị ảnh hưởng.",
                    "Remove the \"$name\" budget goal? Your logged time records remain safe."
                ),
                fontSize = 12.sp,
                color = WalletMuted
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = WalletDangerSolid, contentColor = Color.White)
            ) {
                Text(tr("Xóa", "Delete"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Hủy", "Cancel"), color = WalletMuted) }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UniversalQuickCaptureDialog(
    tags: List<Tag>,
    localRules: List<LocalCategoryRule>,
    onSubmit: (rawInput: String, preferredKind: CaptureIntentKind?) -> Unit,
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val minSfx = AppTimeFormat.minuteSuffix(appLocale)
    var inputText by remember { mutableStateOf("") }
    var preferredKind by remember { mutableStateOf<CaptureIntentKind?>(null) }
    val preview = remember(inputText, preferredKind, tags, localRules) {
        if (inputText.isBlank()) null
        else TaskHabitEngine.parseQuickCaptureInput(
            rawInput = inputText,
            preferredKind = preferredKind,
            tags = tags,
            rules = localRules
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = {
            Text(tr("Ghi nhanh", "Quick Capture"), fontWeight = FontWeight.ExtraBold, color = WalletInk)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = tr(
                        "Gõ tự nhiên: ví dụ \"Đọc báo cáo P1 45p\" (tự nhận việc cần làm, khoảng giờ hoặc thời lượng).",
                        "Type naturally, e.g. \"Read report P1 45m\" (auto-detects task, time range, or duration)."
                    ),
                    fontSize = 11.5.sp,
                    color = WalletMuted
                )
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(tr("VD: Ôn IELTS 19:30-20:30 hoặc Dọn Inbox P1", "e.g. Study IELTS 19:30-20:30 or Clean Inbox P1")) },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                val chipRows = listOf(
                    listOf(
                        null to tr("Tự động", "Auto"),
                        CaptureIntentKind.TASK_INBOX to tr("Việc Inbox", "Inbox task")
                    ),
                    listOf(
                        CaptureIntentKind.TIMED_EVENT to tr("Lên lịch có giờ", "Timed entry"),
                        CaptureIntentKind.DURATION_ONLY to tr("Ghi thời lượng", "Duration only")
                    )
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    chipRows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (kindVal, label) ->
                                val selected = preferredKind == kindVal
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(100.dp))
                                        .background(if (selected) WalletMintDark else WalletMintTint)
                                        .border(
                                            1.dp,
                                            if (selected) WalletMintDark else WalletStroke,
                                            RoundedCornerShape(100.dp)
                                        )
                                        .walletClickable(onClickLabel = label) { preferredKind = kindVal }
                                        .padding(horizontal = 8.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else WalletInk,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
                if (preview != null) {
                    val kindLabel = when (preview.kind) {
                        CaptureIntentKind.TASK_INBOX -> tr("Tạo Việc Inbox (${preview.priority.name})", "Create Inbox task (${preview.priority.name})")
                        CaptureIntentKind.TIMED_EVENT -> tr("Ghi có giờ (${preview.startHm ?: "?"}–${preview.endHm ?: "?"})", "Timed entry (${preview.startHm ?: "?"}–${preview.endHm ?: "?"})")
                        CaptureIntentKind.DURATION_ONLY -> tr("Ghi thời lượng (${preview.durationMinutes ?: 30}$minSfx)", "Duration entry (${preview.durationMinutes ?: 30}$minSfx)")
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WalletMintTint)
                            .padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "$kindLabel · ${preview.category.localizedName(appLocale)}",
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMintAccent
                        )
                        Text(
                            text = preview.cleanTitle,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = WalletInk
                        )
                        if (preview.matchedRuleKeyword != null) {
                            Text(
                                text = tr("Khớp quy tắc cục bộ: \"${preview.matchedRuleKeyword}\"", "Matched local rule: \"${preview.matchedRuleKeyword}\""),
                                fontSize = 11.sp,
                                color = WalletMuted
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(inputText, preferredKind) },
                enabled = inputText.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White)
            ) {
                Text(tr("Lưu nhanh", "Quick save"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close"), color = WalletMuted) }
        }
    )
}

@Composable
fun TaskCompletionLogPromptDialog(
    prompt: TaskCompletionPrompt,
    onLogToLedger: () -> Unit,
    onSkip: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val minSfx = AppTimeFormat.minuteSuffix(appLocale)
    AlertDialog(
        onDismissRequest = onSkip,
        containerColor = WalletCardBg,
        title = { Text(tr("Đã xong công việc!", "Task completed!"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tr(
                        "\"${prompt.task.title}\" chưa có bản ghi thời gian nào trong Sổ cái hôm nay.",
                        "\"${prompt.task.title}\" has no time log recorded in today's ledger yet."
                    ),
                    fontSize = 13.sp,
                    color = WalletInk
                )
                Text(
                    text = tr(
                        "Bạn có muốn ghi lại ~${prompt.suggestedMinutes} phút vào Sổ cái để giữ số liệu & mục tiêu chính xác?",
                        "Would you like to log ~${prompt.suggestedMinutes} mins to keep your stats and goals accurate?"
                    ),
                    fontSize = 12.sp,
                    color = WalletMuted
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onLogToLedger,
                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White)
            ) {
                Text(tr("Ghi ~${prompt.suggestedMinutes}$minSfx vào Sổ", "Log ~${prompt.suggestedMinutes}$minSfx"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onSkip) { Text(tr("Chỉ đánh dấu xong", "Only mark done"), color = WalletMuted) }
        }
    )
}

@Composable
fun MarkdownExportDialog(
    markdownText: String,
    onDismiss: () -> Unit,
    onCopied: () -> Unit
) {
    val context = LocalContext.current
    val shareMdTitle = tr("Chia sẻ Markdown", "Share Markdown")
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WalletCardBg,
        title = { Text(tr("Xuất nhật ký Markdown (Obsidian)", "Export Markdown log (Obsidian)"), fontWeight = FontWeight.ExtraBold, color = WalletInk) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tr(
                        "Nội dung thuần cục bộ (không chứa khóa API), sẵn sàng dán vào Obsidian hoặc kho ghi chú cá nhân.",
                        "Pure local summary (no API keys included), ready to paste into Obsidian or your personal notes."
                    ),
                    fontSize = 11.5.sp,
                    color = WalletMuted
                )
                OutlinedTextField(
                    value = markdownText,
                    onValueChange = {},
                    readOnly = true,
                    minLines = 6,
                    maxLines = 12,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("Wally Markdown", markdownText))
                    onCopied()
                },
                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White)
            ) {
                Text(tr("Sao chép Markdown", "Copy Markdown"), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/markdown"
                        putExtra(Intent.EXTRA_TEXT, markdownText)
                    }
                    context.startActivity(Intent.createChooser(sendIntent, shareMdTitle))
                }) {
                    Text(tr("Chia sẻ", "Share"), color = WalletMintAccent, fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onDismiss) { Text(tr("Đóng", "Close"), color = WalletMuted) }
            }
        }
    )
}
