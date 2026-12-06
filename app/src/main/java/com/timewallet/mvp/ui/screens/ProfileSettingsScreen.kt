package com.timewallet.mvp.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.timewallet.mvp.data.local.AiPreferences
import com.timewallet.mvp.data.local.WallyModelPreset
import com.timewallet.mvp.domain.i18n.AppLanguage
import com.timewallet.mvp.domain.i18n.AppLocale
import com.timewallet.mvp.domain.model.AiReadPermissions
import com.timewallet.mvp.ui.i18n.LocalAppLocale
import com.timewallet.mvp.ui.i18n.systemAppLocale
import com.timewallet.mvp.ui.i18n.tr
import com.timewallet.mvp.domain.model.CustomizationSettings
import com.timewallet.mvp.domain.model.FontScalePreference
import com.timewallet.mvp.domain.model.LocalCategoryRule
import com.timewallet.mvp.domain.model.ThemeModePreference
import com.timewallet.mvp.domain.model.TimeCategory
import com.timewallet.mvp.domain.usecase.AppUpdateUiState
import com.timewallet.mvp.domain.usecase.FocusPinPolicy
import com.timewallet.mvp.domain.usecase.FocusPinState
import com.timewallet.mvp.ui.theme.WalletBg
import com.timewallet.mvp.ui.theme.WalletCardBg
import com.timewallet.mvp.ui.theme.WalletDangerText
import com.timewallet.mvp.ui.theme.WalletDivider
import com.timewallet.mvp.ui.theme.WalletInk
import com.timewallet.mvp.ui.theme.WalletIsDark
import com.timewallet.mvp.ui.theme.WalletMint
import com.timewallet.mvp.ui.theme.WalletMintAccent
import com.timewallet.mvp.ui.theme.WalletMintDark
import com.timewallet.mvp.ui.theme.WalletMintSoft
import com.timewallet.mvp.ui.theme.WalletMintTint
import com.timewallet.mvp.ui.theme.WalletMuted
import com.timewallet.mvp.ui.theme.WalletSoftNeutral
import com.timewallet.mvp.ui.theme.WalletStroke

/**
 * Trang Hồ sơ, Giới thiệu & Cài đặt toàn màn hình (Wave 3, lấy cảm hứng từ Rolly Settings + linh vật Wally).
 */
@Composable
fun ProfileSettingsScreen(
    aiEnabled: Boolean,
    aiPreferences: AiPreferences = AiPreferences(),
    onSelectWallyPreset: (WallyModelPreset) -> Unit = {},
    hasCrashReport: Boolean,
    tagsCount: Int,
    goalsCount: Int,
    onBack: () -> Unit,
    onOpenIntro: () -> Unit,
    onOpenInfo: () -> Unit,
    onOpenTags: () -> Unit,
    onOpenGoals: () -> Unit,
    onOpenData: () -> Unit,
    onOpenAiSettings: () -> Unit,
    focusPinEnabled: Boolean = false,
    focusPinPreview: FocusPinState = FocusPinPolicy.resolve(emptyList(), null, System.currentTimeMillis()),
    onToggleFocusPin: (Boolean) -> Unit = {},
    customization: CustomizationSettings = CustomizationSettings(),
    aiReadPermissions: AiReadPermissions = AiReadPermissions(),
    localRules: List<LocalCategoryRule> = emptyList(),
    onUpdateCustomization: ((CustomizationSettings) -> CustomizationSettings) -> Unit = {},
    onUpdateAiPermissions: ((AiReadPermissions) -> AiReadPermissions) -> Unit = {},
    onAddLocalRule: (keyword: String, categoryKey: String, markWaste: Boolean) -> Unit = { _, _, _ -> },
    onDeleteLocalRule: (String) -> Unit = {},
    appUpdate: AppUpdateUiState = AppUpdateUiState(),
    onOpenAppUpdate: () -> Unit = {},
    floatingAssistantEnabled: Boolean = false,
    onToggleFloatingAssistant: (Boolean) -> Unit = {},
    appLanguage: AppLanguage = AppLanguage.SYSTEM,
    resolvedLocale: AppLocale = AppLocale.VI,
    onSelectAppLanguage: (AppLanguage) -> Unit = {},
    autoObservationEnabled: Boolean = true,
    hasUsageStatsPermission: Boolean = false,
    observationExperimentDays: Int = 0,
    observationVoluntaryOpens: Int = 0,
    observationRecategorizeCount: Int = 0,
    onToggleAutoObservation: (Boolean) -> Unit = {},
    onRequestUsagePermission: () -> Unit = {},
    onClearObservedData: () -> Unit = {},
    onRequestOverlayPermission: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var canDrawOverlays by remember {
        mutableStateOf(android.provider.Settings.canDrawOverlays(context))
    }
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                canDrawOverlays = android.provider.Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val versionLabel = remember {
        runCatching {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "2.3.0"
        }.getOrDefault("2.3.0")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WalletBg),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxSize()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val closeLabel = tr("Đóng Hồ sơ & Cài đặt", "Close Profile & Settings")
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(WalletCardBg)
                        .border(1.dp, WalletStroke, CircleShape)
                        .semantics { contentDescription = closeLabel }
                        .walletClickable(onClickLabel = closeLabel, onClick = onBack),
                    contentAlignment = Alignment.Center
                ) {
                    GlyphIcon(WalletGlyph.BACK, color = WalletInk, size = 18.dp)
                }
                Text(
                    text = tr("Hồ sơ & Cài đặt", "Profile & Settings"),
                    fontSize = 19.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = WalletInk
                )
            }

            val settingsScrollState = rememberScrollState()
            val focusManager = LocalFocusManager.current
            LaunchedEffect(Unit) {
                focusManager.clearFocus(force = true)
                settingsScrollState.scrollTo(0)
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(settingsScrollState)
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Thẻ nhận diện Wally gọn theo phong cách card nổi không viền.
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = WalletCardBg,
                    shadowElevation = if (WalletIsDark) 0.dp else 1.5.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        WallyMascotAvatar(size = 52.dp, contentDescription = tr("Linh vật Wally", "Wally mascot"))
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Time Wallet v$versionLabel",
                                fontSize = 17.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = WalletInk
                            )
                            Text(
                                text = tr(
                                    "Hiểu cách bạn dùng 24 giờ — trung thực, không phán xét.",
                                    "Understand your 24 hours — honest, judgment-free."
                                ),
                                fontSize = 12.sp,
                                color = WalletMuted
                            )
                        }
                    }
                }

                val sysResolvedLocale = remember(resolvedLocale) { systemAppLocale() }
                SettingsGroupSection(title = tr("Ngôn ngữ / Language", "Language")) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tr("Ngôn ngữ ứng dụng & Wally", "App & Wally Language"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletInk
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AppLanguage.entries.forEach { langOption ->
                                val isSel = appLanguage == langOption
                                val optLabel = langOption.label(resolvedLocale)
                                WalletPill(
                                    onClickLabel = optLabel,
                                    containerColor = if (isSel) WalletMintDark else WalletSoftNeutral,
                                    borderColor = if (isSel) WalletMintDark else WalletStroke,
                                    selected = isSel,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 7.dp),
                                    onClick = { onSelectAppLanguage(langOption) }
                                ) {
                                    Text(
                                        text = optLabel,
                                        fontSize = 11.5.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) Color.White else WalletInk,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        Text(
                            text = appLanguage.subtitle(resolvedLocale, sysResolvedLocale),
                            fontSize = 11.5.sp,
                            color = WalletMuted
                        )
                    }
                }

                SettingsGroupSection(title = tr("Giao diện & Module", "Appearance & Modules")) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(tr("Chủ đề giao diện", "Theme"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            ThemeModePreference.entries.forEach { mode ->
                                val isSel = customization.themeMode == mode
                                val modeLbl = mode.localizedLabel(resolvedLocale)
                                WalletPill(
                                    onClickLabel = tr("Chủ đề $modeLbl", "Theme $modeLbl"),
                                    containerColor = if (isSel) WalletMintDark else WalletSoftNeutral,
                                    borderColor = if (isSel) WalletMintDark else WalletStroke,
                                    selected = isSel,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                    onClick = { onUpdateCustomization { it.copy(themeMode = mode) } }
                                ) {
                                    Text(
                                        text = modeLbl,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) Color.White else WalletInk,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                        HorizontalDivider(color = WalletDivider, modifier = Modifier.padding(vertical = 2.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(tr("Cỡ chữ hiển thị", "Display font size"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                            Text(
                                text = tr("Hiện tại: ${customization.fontScale.localizedLabel(resolvedLocale)}", "Current: ${customization.fontScale.localizedLabel(resolvedLocale)}"),
                                fontSize = 11.sp,
                                color = WalletMuted
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FontScalePreference.entries.forEach { scale ->
                                val isSel = customization.fontScale == scale
                                val scaleLbl = scale.localizedLabel(resolvedLocale)
                                WalletPill(
                                    onClickLabel = tr("Cỡ chữ $scaleLbl", "Font size $scaleLbl"),
                                    containerColor = if (isSel) WalletMintDark else WalletSoftNeutral,
                                    borderColor = if (isSel) WalletMintDark else WalletStroke,
                                    selected = isSel,
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 7.dp),
                                    onClick = { onUpdateCustomization { it.copy(fontScale = scale) } }
                                ) {
                                    Text(
                                        text = scaleLbl,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSel) Color.White else WalletInk,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = WalletDivider)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tr("Công cụ trên tab Công việc & Tập trung", "Tools on Tasks & Focus tabs"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMintAccent
                        )
                        SettingsSwitchRow(
                            title = tr("Bảng Kanban", "Kanban Board"),
                            subtitle = tr("Quản lý việc theo cột Cần làm · Đang làm · Xong", "Track tasks across To do · Doing · Done"),
                            checked = customization.enableKanban,
                            onCheckedChange = { v -> onUpdateCustomization { it.copy(enableKanban = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Ma trận Eisenhower", "Eisenhower Matrix"),
                            subtitle = tr("Sắp xếp việc theo mức Gấp & Quan trọng", "Organize tasks by Urgent & Important"),
                            checked = customization.enableEisenhower,
                            onCheckedChange = { v -> onUpdateCustomization { it.copy(enableEisenhower = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Thói quen (Habits)", "Habits"),
                            subtitle = tr("Theo dõi chuỗi 7 ngày & tự đánh dấu từ Sổ cái", "Track 7-day streaks & auto-complete from ledger"),
                            checked = customization.enableHabits,
                            onCheckedChange = { v -> onUpdateCustomization { it.copy(enableHabits = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Chế độ Pomodoro", "Pomodoro Mode"),
                            subtitle = tr("Đặt mục tiêu phiên tập trung 25p / 45p", "Set 25m / 45m focus targets"),
                            checked = customization.enablePomodoro,
                            onCheckedChange = { v -> onUpdateCustomization { it.copy(enablePomodoro = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Xúc xắc thời gian", "Time Dice"),
                            subtitle = tr("Gợi ý phiên ngẫu nhiên theo mức năng lượng", "Suggest a random session by energy level"),
                            checked = customization.enableDice,
                            onCheckedChange = { v -> onUpdateCustomization { it.copy(enableDice = v) } }
                        )
                        HorizontalDivider(color = WalletDivider, modifier = Modifier.padding(vertical = 2.dp))
                        Text(
                            text = tr("Đồng hành Wally & màn hình chính", "Wally Companion & Home Screen"),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMintAccent
                        )
                        SettingsSwitchRow(
                            title = tr("Trợ lý Wally AI", "Wally AI Assistant"),
                            subtitle = tr("Nút mở nhanh Wally ở thanh trên cùng", "Quick access button for Wally in the top bar"),
                            checked = customization.enableAiAssistant,
                            onCheckedChange = { v -> onUpdateCustomization { it.copy(enableAiAssistant = v) } }
                        )
                        if (canDrawOverlays) {
                            SettingsSwitchRow(
                                title = tr("Trợ lý nổi trên ứng dụng khác", "Floating assistant over apps"),
                                subtitle = tr("Bong bóng Wally nổi · Chạm Chat · Nhấn giữ mở Bảng nhanh", "Floating Wally bubble · Tap to chat · Hold for quick panel"),
                                checked = floatingAssistantEnabled,
                                onCheckedChange = onToggleFloatingAssistant
                            )
                        } else {
                            HorizontalDivider(color = WalletDivider)
                            SettingsRowItem(
                                glyph = WalletGlyph.SETTINGS,
                                title = tr("Trợ lý nổi trên ứng dụng khác", "Floating assistant over apps"),
                                subtitle = tr("Chạm để cấp quyền Hiển thị trên ứng dụng khác (SYSTEM_ALERT_WINDOW)", "Tap to grant Display over other apps permission"),
                                badgeText = tr("Cấp quyền", "Grant"),
                                onClick = onRequestOverlayPermission
                            )
                        }
                        HorizontalDivider(color = WalletDivider)
                        SettingsRowItem(
                            glyph = WalletGlyph.GOAL,
                            title = tr("Ghim Widget Wally lên màn hình chính", "Pin Wally Widget to home screen"),
                            subtitle = tr("Xem Đang làm, Sắp làm, thời gian trống & To-do ngay ngoài màn hình chính", "View tracking, upcoming, free time & to-dos from home screen"),
                            badgeText = "Widget",
                            onClick = {
                                val mgr = android.appwidget.AppWidgetManager.getInstance(context)
                                val provider = android.content.ComponentName(
                                    context,
                                    com.timewallet.mvp.widget.WallyHomeWidgetProvider::class.java
                                )
                                if (mgr.isRequestPinAppWidgetSupported) {
                                    mgr.requestPinAppWidget(provider, null, null)
                                } else {
                                    android.widget.Toast.makeText(
                                        context,
                                        resolvedLocale.tr(
                                            "Nhấn giữ màn hình chính → chọn Widget → Wally · Lịch & To-do.",
                                            "Long press home screen → Widgets → Wally · Schedule & To-do."
                                        ),
                                        android.widget.Toast.LENGTH_LONG
                                    ).show()
                                }
                            }
                        )
                    }
                }

                SettingsGroupSection(title = tr("Quan sát tự động (Zero Input)", "Automatic Observation (Zero Input)")) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SettingsSwitchRow(
                            title = tr("Tự động quan sát ứng dụng trên Android", "Passive Android app observation"),
                            subtitle = tr(
                                "Local-first qua UsageStats · Chỉ đọc tên app & thời lượng · Không đọc nội dung màn hình/tin nhắn",
                                "Local-first via UsageStats · App & duration only · Never reads screen or message content"
                            ),
                            checked = autoObservationEnabled,
                            onCheckedChange = onToggleAutoObservation
                        )
                        HorizontalDivider(color = WalletDivider)
                        SettingsRowItem(
                            glyph = WalletGlyph.SETTINGS,
                            title = tr("Quyền Usage Access", "Usage Access permission"),
                            subtitle = if (hasUsageStatsPermission) {
                                tr("Đã cấp quyền · Tự đồng bộ nền mỗi 6 giờ và khi mở app", "Granted · Syncs every 6h in background and on app open")
                            } else {
                                tr("Chạm để bật Usage Access trong Cài đặt Android", "Tap to enable Usage Access in Android Settings")
                            },
                            badgeText = if (hasUsageStatsPermission) tr("Đã bật", "Granted") else tr("Cấp quyền", "Grant"),
                            onClick = onRequestUsagePermission
                        )
                        HorizontalDivider(color = WalletDivider)
                        Text(
                            text = tr(
                                "Chỉ số thử nghiệm cục bộ: $observationExperimentDays ngày có dữ liệu · $observationVoluntaryOpens lượt mở · $observationRecategorizeCount lần hiệu chỉnh nhóm.",
                                "Local experiment metrics: $observationExperimentDays day(s) with data · $observationVoluntaryOpens opens · $observationRecategorizeCount recategorizations."
                            ),
                            fontSize = 11.sp,
                            color = WalletMuted
                        )
                        SettingsRowItem(
                            glyph = WalletGlyph.BOOK,
                            title = tr("Xóa toàn bộ dữ liệu quan sát", "Clear all observed history"),
                            subtitle = tr("Chỉ xóa lịch sử quan sát tự động; sổ cái 24h & dữ liệu xác nhận vẫn giữ nguyên", "Removes passive observation only; keeps your 24h ledger intact"),
                            badgeText = tr("Xóa", "Clear"),
                            onClick = onClearObservedData
                        )
                    }
                }

                SettingsGroupSection(title = tr("Trợ lý AI & Quyền dữ liệu", "AI Assistant & Data Permissions")) {
                    SettingsRowItem(
                        glyph = WalletGlyph.SETTINGS,
                        title = tr("Cấu hình Wally AI", "Wally AI Configuration"),
                        subtitle = if (aiEnabled) {
                            tr(
                                "${aiPreferences.modeTitle(resolvedLocale)} (${aiPreferences.actualModelDisplay(resolvedLocale)}) · đã kết nối API",
                                "${aiPreferences.modeTitle(resolvedLocale)} (${aiPreferences.actualModelDisplay(resolvedLocale)}) · API connected"
                            )
                        } else {
                            tr("Chưa bật API · đang dùng phân tích cục bộ", "API disabled · using on-device insights")
                        },
                        badgeText = if (aiEnabled) tr("Bật", "On") else tr("Tắt", "Off"),
                        onClick = onOpenAiSettings
                    )
                    HorizontalDivider(color = WalletDivider)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val isFoza = com.timewallet.mvp.data.local.AiProviderPreset.detectFromBaseUrl(aiPreferences.baseUrl) == com.timewallet.mvp.data.local.AiProviderPreset.FOZA
                        Text(
                            if (isFoza) tr("Chế độ Wally (Claude)", "Wally Mode (Claude)") else tr("Chế độ Wally (AI)", "Wally Mode (AI)"),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletInk
                        )
                        WallyModelModeSelector(
                            currentModelName = aiPreferences.modelName,
                            onSelectPreset = onSelectWallyPreset,
                            baseUrl = aiPreferences.baseUrl,
                            compact = false,
                            showAutoFutureHint = false
                        )
                    }
                    HorizontalDivider(color = WalletDivider)
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(tr("Quyền đọc dữ liệu của AI", "AI Data Access"), fontSize = 13.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
                        Text(
                            text = tr(
                                "Kiểm soát những phần dữ liệu nào AI được phép đọc khi tóm tắt hoặc đề xuất.",
                                "Control which records AI may read when generating summaries or suggestions."
                            ),
                            fontSize = 11.5.sp,
                            color = WalletMuted
                        )
                        SettingsSwitchRow(
                            title = tr("Sổ cái thời gian (24h)", "Time Ledger (24h)"),
                            subtitle = tr("Lịch sử các khối giờ đã thực hiện & dự kiến", "History of completed & planned time blocks"),
                            checked = aiReadPermissions.readLedger,
                            onCheckedChange = { v -> onUpdateAiPermissions { it.copy(readLedger = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Công việc & Inbox", "Tasks & Inbox"),
                            subtitle = tr("Danh sách việc cần xếp lịch hoặc chia nhỏ", "Tasks awaiting scheduling or breakdown"),
                            checked = aiReadPermissions.readTasks,
                            onCheckedChange = { v -> onUpdateAiPermissions { it.copy(readTasks = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Thói quen", "Habits"),
                            subtitle = tr("Tiến độ hoàn thành thói quen theo ngày", "Daily habit completion progress"),
                            checked = aiReadPermissions.readHabits,
                            onCheckedChange = { v -> onUpdateAiPermissions { it.copy(readHabits = v) } }
                        )
                        SettingsSwitchRow(
                            title = tr("Mục tiêu & Phản tư", "Goals & Reflection"),
                            subtitle = tr("Mục tiêu MIN/MAX và tiến độ kỳ", "MIN/MAX targets and period progress"),
                            checked = aiReadPermissions.readGoals,
                            onCheckedChange = { v -> onUpdateAiPermissions { it.copy(readGoals = v) } }
                        )
                    }
                    HorizontalDivider(color = WalletDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(if (focusPinEnabled) WalletMintSoft else WalletMintTint),
                            contentAlignment = Alignment.Center
                        ) {
                            GlyphIcon(glyph = WalletGlyph.NOTIFY, color = WalletMintAccent, size = 18.dp)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tr("Ghim thông báo tập trung", "Pin focus notification"),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = WalletInk
                            )
                            Text(
                                text = if (focusPinEnabled) {
                                    focusPinPreview.headline
                                } else {
                                    tr(
                                        "Hiện việc theo kế hoạch hoặc gợi ý tuần trước · hôm qua · 3 ngày",
                                        "Show current planned block or past-week · yesterday · 3-day focus suggestions"
                                    )
                                },
                                fontSize = 11.5.sp,
                                color = WalletMuted
                            )
                        }
                        Switch(
                            checked = focusPinEnabled,
                            onCheckedChange = onToggleFocusPin,
                            colors = walletSwitchColors(WalletMint)
                        )
                    }
                }

                var newRuleKw by rememberSaveable { mutableStateOf("") }
                var newRuleCatKey by rememberSaveable { mutableStateOf(TimeCategory.WORK.key) }
                var newRuleWaste by rememberSaveable { mutableStateOf(false) }
                SettingsGroupSection(title = tr("Quy tắc phân loại cục bộ (Offline)", "Local classification rules (Offline)")) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = tr(
                                "Tự gán nhóm danh mục khi ghi nhanh có chứa từ khóa (không cần AI).",
                                "Auto-assign category when quick entries contain a keyword (no AI needed)."
                            ),
                            fontSize = 11.5.sp,
                            color = WalletMuted
                        )
                        localRules.forEach { rule ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(WalletSoftNeutral)
                                    .padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val wasteTag = if (rule.markWasteByDefault) tr(" (Lãng phí)", " (Waste)") else ""
                                Text(
                                    text = "\"${rule.keyword}\" → ${rule.category.localizedName(resolvedLocale)}$wasteTag",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = WalletInk,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = tr("Xóa", "Delete"),
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = WalletDangerText,
                                    modifier = Modifier.walletClickable(
                                        onClickLabel = tr("Xóa quy tắc ${rule.keyword}", "Delete rule ${rule.keyword}")
                                    ) {
                                        onDeleteLocalRule(rule.id)
                                    }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = newRuleKw,
                                onValueChange = { newRuleKw = it },
                                placeholder = { Text(tr("Từ khóa (VD: lướt tiktok)", "Keyword (e.g. youtube shorts)"), fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    if (newRuleKw.isNotBlank()) {
                                        onAddLocalRule(newRuleKw, newRuleCatKey, newRuleWaste)
                                        newRuleKw = ""
                                        newRuleWaste = false
                                    }
                                },
                                enabled = newRuleKw.isNotBlank(),
                                colors = ButtonDefaults.buttonColors(containerColor = WalletMintDark, contentColor = Color.White),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(tr("+ Thêm", "+ Add"), fontWeight = FontWeight.Bold)
                            }
                        }
                        CategoryChipRow(selectedKey = newRuleCatKey, onSelectCategory = { newRuleCatKey = it })
                        SettingsSwitchRow(
                            title = tr("Mặc định đánh dấu Lãng phí", "Mark as Waste by default"),
                            subtitle = tr("Tự đánh dấu tầng Lãng phí khi khớp từ khóa này", "Auto-flag as Waste when this keyword matches"),
                            checked = newRuleWaste,
                            onCheckedChange = { newRuleWaste = it }
                        )
                    }
                }

                SettingsGroupSection(title = tr("Dữ liệu & Tuỳ chỉnh", "Data & Preferences")) {
                    SettingsRowItem(
                        glyph = WalletGlyph.GOAL,
                        title = tr("Mục tiêu cá nhân", "Personal Goals"),
                        subtitle = tr("Đang theo dõi $goalsCount mục tiêu", "Tracking $goalsCount goals"),
                        onClick = onOpenGoals
                    )
                    HorizontalDivider(color = WalletDivider)
                    SettingsRowItem(
                        glyph = WalletGlyph.LIST,
                        title = tr("Quản lý Tag & Danh mục", "Tags & Categories"),
                        subtitle = tr("$tagsCount tag đang hoạt động", "$tagsCount active tags"),
                        onClick = onOpenTags
                    )
                    HorizontalDivider(color = WalletDivider)
                    SettingsRowItem(
                        glyph = WalletGlyph.MORE,
                        title = tr("Dữ liệu & Sao lưu JSON", "Data & JSON Backup"),
                        subtitle = tr("Xuất JSON, khôi phục sao lưu an toàn, nạp mẫu", "Export JSON, restore backup, load sample data"),
                        onClick = onOpenData
                    )
                }

                SettingsGroupSection(title = tr("Khám phá Time Wallet", "About Time Wallet")) {
                    SettingsRowItem(
                        glyph = WalletGlyph.SPARK,
                        title = tr("Giới thiệu ứng dụng & Triết lý", "App Intro & Philosophy"),
                        subtitle = tr("Xem lại 4 trang hướng dẫn nhanh cách dùng app", "Revisit the 4-step quick tour"),
                        onClick = onOpenIntro
                    )
                    HorizontalDivider(color = WalletDivider)
                    SettingsRowItem(
                        glyph = WalletGlyph.BOOK,
                        title = tr("Cách hiểu 5 trạng thái & Lịch trình", "Understanding the 5 States & Schedule"),
                        subtitle = tr("Chú giải sổ cái, nhật ký lỗi và thông tin bản dựng", "Ledger guide, diagnostics log, and build info"),
                        badgeText = if (hasCrashReport) tr("Có nhật ký", "Has log") else null,
                        onClick = onOpenInfo
                    )
                    HorizontalDivider(color = WalletDivider)
                    val updateCand = appUpdate.availableCandidate
                    SettingsRowItem(
                        glyph = WalletGlyph.ARROW_UP,
                        title = tr("Cập nhật ứng dụng (GitHub Releases)", "App Updates (GitHub Releases)"),
                        subtitle = if (updateCand != null) {
                            tr(
                                "Có bản mới ${updateCand.tagName} · hiện tại v$versionLabel",
                                "Update ${updateCand.tagName} available · current v$versionLabel"
                            )
                        } else {
                            tr(
                                "Kiểm tra phiên bản mới · hiện tại v$versionLabel",
                                "Check for updates · current v$versionLabel"
                            )
                        },
                        badgeText = if (updateCand != null) tr("Mới", "New") else null,
                        onClick = onOpenAppUpdate
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
            }
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = WalletInk)
            Text(subtitle, fontSize = 11.sp, color = WalletMuted)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = walletSwitchColors(WalletMintDark)
        )
    }
}

@Composable
private fun SettingsGroupSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
            text = title,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Bold,
            color = WalletMuted,
            modifier = Modifier.padding(start = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = WalletCardBg,
            shadowElevation = if (WalletIsDark) 0.dp else 1.5.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun SettingsRowItem(
    glyph: WalletGlyph,
    title: String,
    subtitle: String,
    badgeText: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .walletClickable(onClickLabel = title, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(13.dp))
                .background(WalletMintTint),
            contentAlignment = Alignment.Center
        ) {
            GlyphIcon(glyph = glyph, color = WalletMintAccent, size = 20.dp)
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = title, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = WalletInk)
            Text(text = subtitle, fontSize = 12.sp, color = WalletMuted, lineHeight = 16.sp)
        }
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(WalletMintSoft)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(badgeText, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = WalletMintAccent)
            }
        }
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(WalletSoftNeutral),
            contentAlignment = Alignment.Center
        ) {
            Text("›", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = WalletMuted)
        }
    }
}

private data class IntroSlide(
    val stepTitle: String,
    val headline: String,
    val body: String,
    val highlight: String
)

/**
 * Onboarding 4 bước giới thiệu triết lý & cách hoạt động của Time Wallet (luôn có nút Bỏ qua).
 */
@Composable
fun AppIntroDialog(
    onDismiss: () -> Unit
) {
    val appLocale = LocalAppLocale.current
    val slides = remember(appLocale) {
        listOf(
            IntroSlide(
                stepTitle = appLocale.tr("1 / 4 · Triết lý 24 giờ", "1 / 4 · 24-Hour Philosophy"),
                headline = appLocale.tr(
                    "Hiểu 24 giờ của bạn, không phán xét nghỉ ngơi",
                    "Understand your 24 hours without judging rest"
                ),
                body = appLocale.tr(
                    "Mỗi ngày đều có 24 giờ. Time Wallet tách rõ thời gian cho Mục tiêu, sinh hoạt phục hồi (ngủ, nghỉ ngơi, giải trí vừa đủ) và chỉ tính Lãng phí khi bạn tự đánh dấu.",
                    "Every day has 24 hours. Time Wallet separates goal-focused work, restorative living (sleep, rest, balanced leisure), and only flags Waste when you choose to."
                ),
                highlight = appLocale.tr(
                    "Cân bằng giữa mục tiêu và phục hồi bền vững",
                    "Balance purposeful work and sustainable rest"
                )
            ),
            IntroSlide(
                stepTitle = appLocale.tr("2 / 4 · Sổ cái trung thực", "2 / 4 · Honest Time Ledger"),
                headline = appLocale.tr(
                    "Không bao giờ tự bịa giờ bắt đầu hay kết thúc",
                    "Never guess start or end timestamps"
                ),
                body = appLocale.tr(
                    "Hoạt động có mốc giờ hiển thị thẳng trên Lịch trình. Việc chỉ có thời lượng (như \"Đọc sách 30p\") nằm ở khay riêng để bạn tự đặt giờ sau.",
                    "Timed activities appear directly on your Schedule. Duration-only logs (like \"Read book 30m\") stay in a separate tray until you place them."
                ),
                highlight = appLocale.tr(
                    "Tách bạch rõ ràng: Đã đo · Có giờ · Chưa gắn giờ · Dự kiến",
                    "Clear layers: Measured · Logged Timed · Untimed · Planned"
                )
            ),
            IntroSlide(
                stepTitle = appLocale.tr("3 / 4 · Dự kiến vs Thực tế", "3 / 4 · Planned vs Actual"),
                headline = appLocale.tr(
                    "Soi chiếu kế hoạch với điều đã diễn ra",
                    "Compare your plan against what really happened"
                ),
                body = appLocale.tr(
                    "Xem Ngày, 3 ngày, Tuần hoặc Tháng. Chạm giữ để kéo ô giờ trống, đổi giờ trực tiếp và đối chiếu Kế hoạch vs Thực tế song song.",
                    "Browse Day, 3-Day, Week, or Month views. Press & drag empty slots, move blocks directly, and compare Planned vs Actual side by side."
                ),
                highlight = appLocale.tr(
                    "Giờ dự kiến không bao giờ tự ghi đè giờ thực tế",
                    "Planned blocks never silently overwrite actual records"
                )
            ),
            IntroSlide(
                stepTitle = appLocale.tr("4 / 4 · Wally đồng hành mọi lúc", "4 / 4 · Wally Everywhere"),
                headline = appLocale.tr(
                    "Tập trung có chủ đích cùng trợ lý AI",
                    "Intentional focus with your AI companion"
                ),
                body = appLocale.tr(
                    "Wally hỗ trợ qua Widget, Bảng nổi và AI To-do — gợi ý việc cần ưu tiên, mọi thay đổi luôn chờ bạn bấm xác nhận.",
                    "Wally helps via Home Widget, Floating Overlay, and AI To-do — suggesting priorities while every ledger write waits for your confirmation."
                ),
                highlight = appLocale.tr(
                    "Wally chỉ đề xuất · Bạn giữ toàn quyền quyết định",
                    "Wally only proposes · You stay in control"
                )
            )
        )
    }
    var page by remember { mutableIntStateOf(0) }
    val current = slides[page]

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WalletBg)
                .padding(12.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = WalletCardBg,
                border = BorderStroke(1.dp, WalletStroke),
                modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = current.stepTitle,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = WalletMintAccent
                        )
                        Text(
                            text = tr("Bỏ qua", "Skip"),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMuted,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .walletClickable(
                                    onClickLabel = tr("Bỏ qua giới thiệu ứng dụng", "Skip intro"),
                                    onClick = onDismiss
                                )
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    WallyMascotAvatar(size = 76.dp, contentDescription = "Wally")

                    Text(
                        text = current.headline,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = WalletInk,
                        textAlign = TextAlign.Center,
                        lineHeight = 25.sp
                    )

                    Text(
                        text = current.body,
                        fontSize = 13.5.sp,
                        color = WalletMuted,
                        textAlign = TextAlign.Center,
                        lineHeight = 19.5.sp
                    )

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = WalletMintTint,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✦ ${current.highlight}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = WalletMintAccent,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        slides.indices.forEach { idx ->
                            Box(
                                modifier = Modifier
                                    .width(if (idx == page) 22.dp else 8.dp)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (idx == page) WalletMint else WalletStroke)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (page > 0) {
                            OutlinedButton(
                                onClick = { page-- },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(0.9f).heightIn(min = 48.dp)
                            ) {
                                Text(tr("‹ Trước", "‹ Back"), fontWeight = FontWeight.Bold)
                            }
                        }
                        Button(
                            onClick = {
                                if (page < slides.lastIndex) page++ else onDismiss()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = WalletMint, contentColor = Color.White),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1.4f).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = if (page < slides.lastIndex) tr("Tiếp theo ›", "Next ›") else tr("Bắt đầu ngay", "Get started"),
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
