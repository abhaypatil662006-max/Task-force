package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AppSettingsAlt
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccentPreset
import com.example.data.AppBackdropStyle
import com.example.data.AppThemeMode
import com.example.data.CapsuleRightStyle
import com.example.data.CardDensity
import com.example.data.CardRoundness
import com.example.data.GlossIntensity
import com.example.data.LivePinSettings
import com.example.livealert.LiveCapabilitiesStatus
import com.example.livealert.LiveDiagnostics
import com.example.ui.components.BackdropPickerSection
import com.example.ui.components.GlassTranslucencySlider
import com.example.ui.components.GlossyGlassCard
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.widget.LiveCapsuleWidgetProvider

@Composable
fun LiveSetupScreen(
    settings: LivePinSettings,
    capabilities: LiveCapabilitiesStatus?,
    onRequestNotificationPermission: () -> Unit,
    onToggleSwipeGuard: (Boolean) -> Unit,
    onToggleFloatingOverlay: (Boolean) -> Unit,
    onTogglePinDailyBudgetLive: (Boolean) -> Unit,
    onToggleAutoTrackTransactions: (Boolean) -> Unit,
    onToggleKeepPinnedWhenEmpty: (Boolean) -> Unit,
    onToggleIndividualPins: (Boolean) -> Unit,
    onToggleChronometer: (Boolean) -> Unit,
    onToggleVibrate: (Boolean) -> Unit,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onSelectAccentPreset: (AccentPreset) -> Unit,
    onSelectBackdropStyle: (AppBackdropStyle) -> Unit,
    onPickCustomBackdropPhoto: () -> Unit,
    onSelectCapsuleRightStyle: (CapsuleRightStyle) -> Unit,
    onSelectGlossIntensity: (GlossIntensity) -> Unit,
    onChangeCardTranslucency: (Float) -> Unit,
    onSelectCardRoundness: (CardRoundness) -> Unit,
    onSelectCardDensity: (CardDensity) -> Unit,
    onToggleAurora: (Boolean) -> Unit,
    onToggleFluidMotion: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onSelectDefaultSnooze: (Int) -> Unit,
    onRequestPinHomeWidget: () -> Unit,
    onTestLiveAlert: () -> Unit,
    onExportJsonBackup: () -> Unit = {},
    onRestoreJsonBackup: () -> Unit = {},
    onExportCsvLedger: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. APPEARANCE & GLOSS CUSTOMIZATION STUDIO
        item {
            Text(
                text = "APPEARANCE & GLOSS STUDIO",
                style = MaterialTheme.typography.labelMedium,
                color = style.accentBright,
                modifier = Modifier.padding(start = 4.dp)
            )
        }

        item {
            GlossyGlassCard(
                accentGlow = style.accentPrimary.copy(alpha = 0.72f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(style.accentPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = style.accentBright
                            )
                        }
                        Column {
                            Text(
                                text = "Customize LivePin",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Colors, liquid glass sheen, corners & motion update live.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Accent Color Swatches (Glossy Glowing Orbs)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Accent Glow",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AccentPreset.entries.forEach { preset ->
                                val selected = settings.accentPreset == preset
                                val primary = Color(preset.primaryHex)
                                val bright = Color(preset.brightHex)
                                val orbScale by animateFloatAsState(
                                    targetValue = if (selected) 1.14f else 1f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    ),
                                    label = "accent_orb_${preset.name}"
                                )

                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .graphicsLayer {
                                                scaleX = orbScale
                                                scaleY = orbScale
                                            }
                                            .shadow(
                                                elevation = if (selected) 12.dp else 4.dp,
                                                shape = CircleShape,
                                                ambientColor = bright,
                                                spotColor = bright
                                            )
                                            .clip(CircleShape)
                                            .background(
                                                Brush.radialGradient(
                                                    listOf(bright, primary)
                                                )
                                            )
                                            .border(
                                                width = if (selected) 2.5.dp else 1.dp,
                                                color = if (selected) Color.White else Color.White.copy(alpha = 0.25f),
                                                shape = CircleShape
                                            )
                                            .clickable {
                                                if (style.hapticsEnabled) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                }
                                                onSelectAccentPreset(preset)
                                            }
                                            .testTag("accent_preset_${preset.name.lowercase()}"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = preset.label,
                                                tint = Color.White,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) bright else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // App Background / Wallpaper Picker
                    BackdropPickerSection(
                        selectedStyle = settings.backdropStyle,
                        hasCustomPhoto = settings.customBackdropPath.isNotBlank(),
                        onSelectBackdrop = onSelectBackdropStyle,
                        onPickCustomPhoto = onPickCustomBackdropPhoto
                    )

                    // Live Capsule Steady Indicator Style
                    SegmentedChoiceRow(
                        label = "Live Capsule Indicator (Steady)",
                        options = CapsuleRightStyle.entries.map { it to it.shortLabel },
                        selected = settings.capsuleRightStyle,
                        onSelect = onSelectCapsuleRightStyle,
                        testTagPrefix = "setup_capsule_right_style"
                    )

                    // Theme Mode Segmented Selector
                    SegmentedChoiceRow(
                        label = "Theme Mode",
                        options = AppThemeMode.entries.map { it to it.label },
                        selected = settings.themeMode,
                        onSelect = onSelectThemeMode,
                        testTagPrefix = "theme_mode"
                    )

                    // Gloss Intensity Selector
                    SegmentedChoiceRow(
                        label = "Glass Gloss Sheen",
                        options = GlossIntensity.entries.map { it to it.label },
                        selected = settings.glossIntensity,
                        onSelect = onSelectGlossIntensity,
                        testTagPrefix = "gloss_intensity"
                    )

                    // Live Card Glass Translucency Slider
                    GlassTranslucencySlider(
                        translucency = settings.cardTranslucency,
                        onTranslucencyChange = onChangeCardTranslucency
                    )

                    // Card Roundness Selector
                    SegmentedChoiceRow(
                        label = "Card Corners",
                        options = CardRoundness.entries.map { it to it.label },
                        selected = settings.cardRoundness,
                        onSelect = onSelectCardRoundness,
                        testTagPrefix = "card_roundness"
                    )

                    // Card Density Selector
                    SegmentedChoiceRow(
                        label = "List Spacing",
                        options = CardDensity.entries.map { it to it.label },
                        selected = settings.cardDensity,
                        onSelect = onSelectCardDensity,
                        testTagPrefix = "card_density"
                    )

                    // Default Snooze / Timer Increment
                    SegmentedChoiceRow(
                        label = "Quick Timer / Shade Snooze",
                        options = listOf(5 to "+5m", 10 to "+10m", 15 to "+15m", 30 to "+30m"),
                        selected = settings.defaultSnoozeMinutes,
                        onSelect = onSelectDefaultSnooze,
                        testTagPrefix = "default_snooze"
                    )

                    // Motion & Tactile Toggles
                    SettingsToggleRow(
                        title = "Living Aurora Backdrop",
                        description = "Ambient color-reactive glow drifting behind glossy cards.",
                        checked = settings.auroraEnabled,
                        testTag = "toggle_aurora",
                        onCheckedChange = onToggleAurora
                    )
                    SettingsToggleRow(
                        title = "Fluid Motion & Shimmer",
                        description = "Spring press physics, pulsing live dot, and liquid bar shimmer.",
                        checked = settings.fluidMotionEnabled,
                        testTag = "toggle_fluid_motion",
                        onCheckedChange = onToggleFluidMotion
                    )
                    SettingsToggleRow(
                        title = "Tactile Haptic Feedback",
                        description = "Subtle vibration responses on card swipes, taps, and capsule morphs.",
                        checked = settings.hapticsEnabled,
                        testTag = "toggle_haptics",
                        onCheckedChange = onToggleHaptics
                    )
                }
            }
        }

        // 2. ONEPLUS / ANDROID 16-17 LIVE ALERTS HEADER BANNER
        item {
            GlossyGlassCard(
                accentGlow = MintPulse.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(style.accentPrimary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Smartphone,
                                contentDescription = null,
                                tint = style.accentBright
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.setup_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                            val deviceTag = capabilities?.let {
                                "${it.manufacturerLabel} • Android API ${it.sdkInt}"
                            } ?: "Android 16 & 17 Live Updates Ready"
                            Text(
                                text = deviceTag,
                                style = MaterialTheme.typography.labelMedium,
                                color = MintPulse
                            )
                        }
                    }

                    Text(
                        text = stringResource(R.string.setup_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                if (capabilities != null && !capabilities.notificationsGranted) {
                                    onRequestNotificationPermission()
                                } else {
                                    onTestLiveAlert()
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("test_live_alert_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = style.accentPrimary,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.setup_test_button),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        OutlinedButton(
                            onClick = { LiveDiagnostics.openNotificationChannelSettings(context) },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("open_channel_settings_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = stringResource(R.string.cd_open_settings),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2B. HOME SCREEN LIVE CAPSULE WIDGET CARD
        item {
            GlossyGlassCard(
                accentGlow = style.accentBright.copy(alpha = 0.55f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_widget_setup_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(style.accentPrimary.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Widgets,
                                contentDescription = null,
                                tint = style.accentBright
                            )
                        }
                        Column {
                            Text(
                                text = "Live Capsule Home Widget",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Mirror active tasks, quick Done/Snooze buttons, and daily budget right on your Home Screen.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onRequestPinHomeWidget,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("add_home_widget_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = style.accentPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Widgets,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Add Widget to Home Screen",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // 3. SYSTEM PERMISSIONS & SAMSUNG / ONEPLUS LIVE ALERT READINESS CHECKLIST
        item {
            Text(
                text = when {
                    capabilities?.isSamsungDevice == true -> "SAMSUNG ONE UI NOW BAR & LIVE ALERTS"
                    capabilities?.isOnePlusDevice == true -> "ONEPLUS OXYGENOS LIVE ALERTS"
                    else -> "SAMSUNG NOW BAR, ONEPLUS & ANDROID LIVE READINESS"
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                CapabilityRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = stringResource(R.string.setup_perm_notifications),
                    description = "Required to post continuous pinned reminders to your status bar & lock screen.",
                    isEnabled = capabilities?.notificationsGranted == true,
                    actionLabel = "Grant",
                    testTag = "perm_notifications_action",
                    onAction = onRequestNotificationPermission
                )

                CapabilityRow(
                    icon = Icons.Rounded.PictureInPictureAlt,
                    title = "Floating Live Alert Pill (Home Screen)",
                    description = "Displays the sleek draggable frosted pill cleanly below the status bar without overlapping icons.",
                    isEnabled = capabilities?.overlayPermissionGranted == true,
                    actionLabel = "Enable",
                    testTag = "perm_overlay_action",
                    onAction = { LiveDiagnostics.openOverlayPermissionSettings(context) }
                )

                CapabilityRow(
                    icon = Icons.Rounded.Security,
                    title = if (capabilities?.isSamsungDevice == true) {
                        "Samsung Now Bar & Live Notifications"
                    } else {
                        "Live Updates, Samsung Now Bar & OnePlus Alerts"
                    },
                    description = when {
                        capabilities?.isSamsungDevice == true && capabilities.isAndroid16OrHigher ->
                            "Enabled for One UI 8 Now Bar & Android 16 Promoted Live Updates. Turn on Live notifications for LivePin in Lock screen & AOD → Now Bar."
                        capabilities?.isSamsungDevice == true ->
                            "Includes Samsung One UI 7 Now Bar ongoing-activity metadata. Enable Live notifications for LivePin under Lock screen → Now Bar."
                        capabilities?.isAndroid16OrHigher == true ->
                            "Enables Android 16/17 ProgressStyle, Samsung Now Bar & OnePlus Live Alert capsule promotion."
                        else ->
                            "Uses ongoing foreground pill with Samsung Now Bar & OnePlus Live Alert metadata; auto-upgrades on Android 16+."
                    },
                    isEnabled = capabilities?.promotedLiveUpdatesAllowed == true,
                    actionLabel = if (capabilities?.isSamsungDevice == true) "Now Bar" else "Enable",
                    testTag = "perm_promoted_action",
                    onAction = {
                        if (capabilities?.isSamsungDevice == true) {
                            LiveDiagnostics.openSamsungLiveNotificationsSettings(context)
                        } else {
                            LiveDiagnostics.openPromotedNotificationsSettings(context)
                        }
                    }
                )

                CapabilityRow(
                    icon = Icons.Rounded.Alarm,
                    title = stringResource(R.string.setup_perm_exact_alarm),
                    description = "Ensures scheduled reminders & recurring bills enter Live Action at the exact minute.",
                    isEnabled = capabilities?.exactAlarmsAllowed == true,
                    actionLabel = "Allow",
                    testTag = "perm_exact_alarm_action",
                    onAction = { LiveDiagnostics.openExactAlarmSettings(context) }
                )

                CapabilityRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = stringResource(R.string.setup_perm_battery),
                    description = if (capabilities?.isSamsungDevice == true) {
                        "Set LivePin to Unrestricted and add it to 'Never auto sleeping apps' in One UI Battery settings."
                    } else {
                        "Set LivePin to Unrestricted so Samsung One UI / OxygenOS never clears pinned live pills overnight."
                    },
                    isEnabled = capabilities?.batteryUnrestricted == true,
                    actionLabel = "Configure",
                    testTag = "perm_battery_action",
                    onAction = { LiveDiagnostics.openBatteryOptimizationSettings(context) }
                )

                // Direct App Info shortcut for Samsung Never-Sleeping & OnePlus Auto-Launch
                CapabilityRow(
                    icon = Icons.Rounded.AppSettingsAlt,
                    title = if (capabilities?.isSamsungDevice == true) {
                        "Samsung App Info & Lock Screen Alerts"
                    } else {
                        "App Info, Auto-Launch & Lock Screen"
                    },
                    description = if (capabilities?.isSamsungDevice == true) {
                        "Ensure Notifications → Lock screen is 'Show content' and Battery is 'Unrestricted' for Samsung Live Alerts."
                    } else {
                        "On OnePlus enable 'Allow auto-launch'; on Samsung ensure Lock screen shows content & Battery is Unrestricted."
                    },
                    isEnabled = false,
                    actionLabel = "Open",
                    testTag = "perm_app_info_action",
                    onAction = { LiveDiagnostics.openAppInfoSettings(context) }
                )
            }
        }

        // 3B. 100% OFFLINE BACKUP, RESTORE & SPREADSHEET EXPORT
        item {
            Text(
                text = "OFFLINE BACKUP & SPREADSHEET EXPORT",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
        }

        item {
            GlossyGlassCard(
                accentGlow = MintPulse.copy(alpha = 0.45f),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("offline_backup_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MintPulse.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Backup,
                                contentDescription = null,
                                tint = MintPulse
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Local Vault Backup & CSV Export",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "100% offline • Zero cloud or storage permissions. Back up tasks, expenses, dues & learned UPI rules.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onExportJsonBackup,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MintPulse,
                                contentColor = Color(0xFF002419)
                            ),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("export_json_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Backup,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Backup JSON",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onRestoreJsonBackup,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("restore_json_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Restore,
                                contentDescription = null,
                                tint = MintPulse,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Restore JSON",
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onExportCsvLedger,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("export_csv_ledger_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            tint = style.accentBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Export Spend Ledger to CSV (Excel / Sheets)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }

        // 4. CONTINUOUS NOTIFICATION ENGINE CONTROLS
        item {
            Text(
                text = "CONTINUOUS NOTIFICATION ENGINE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
        }

        item {
            GlossyGlassCard(
                accentGlow = style.accentPrimary.copy(alpha = 0.35f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SettingsToggleRow(
                        title = "Floating Live Alert Pill",
                        description = "Show the compact draggable frosted pill and expandable card cleanly below the status bar whenever tasks or budget are pinned.",
                        checked = settings.floatingIslandOverlayEnabled,
                        testTag = "toggle_floating_overlay",
                        onCheckedChange = { enabled ->
                            onToggleFloatingOverlay(enabled)
                            if (enabled && capabilities?.overlayPermissionGranted == false) {
                                LiveDiagnostics.openOverlayPermissionSettings(context)
                            }
                        }
                    )
                    SettingsToggleRow(
                        title = "Pin Daily Spend & Remaining Live",
                        description = "Keep today's spent & remaining balance pinned in the floating phone-screen capsule & notification bar with overspend warnings.",
                        checked = settings.pinDailyBudgetLive,
                        testTag = "toggle_setup_pin_budget",
                        onCheckedChange = onTogglePinDailyBudgetLive
                    )
                    SettingsToggleRow(
                        title = "Auto-Log Copied Bank & UPI SMS",
                        description = "Auto-detect copied bank SMS / UPI alerts when opening LivePin (zero sensitive permissions; also works via Share → LivePin).",
                        checked = settings.autoTrackTransactionMessages,
                        testTag = "toggle_setup_auto_track_txn",
                        onCheckedChange = onToggleAutoTrackTransactions
                    )
                    SettingsToggleRow(
                        title = stringResource(R.string.setup_toggle_swipe_guard),
                        description = stringResource(R.string.setup_toggle_swipe_guard_desc),
                        checked = settings.swipeGuardEnabled,
                        testTag = "toggle_swipe_guard",
                        onCheckedChange = onToggleSwipeGuard
                    )
                    SettingsToggleRow(
                        title = "Keep Capsule Pinned When Clear",
                        description = "Stay docked in the notification shade with a '+ Quick Pin' inline input even when 0 tasks are pending.",
                        checked = settings.keepPinnedWhenEmpty,
                        testTag = "toggle_keep_pinned_empty",
                        onCheckedChange = onToggleKeepPinnedWhenEmpty
                    )
                    SettingsToggleRow(
                        title = stringResource(R.string.setup_toggle_individual),
                        description = stringResource(R.string.setup_toggle_individual_desc),
                        checked = settings.pinEachTaskSeparately,
                        testTag = "toggle_individual_pins",
                        onCheckedChange = onToggleIndividualPins
                    )
                    SettingsToggleRow(
                        title = stringResource(R.string.setup_toggle_chronometer),
                        description = stringResource(R.string.setup_toggle_chronometer_desc),
                        checked = settings.showChronometerInPill,
                        testTag = "toggle_chronometer",
                        onCheckedChange = onToggleChronometer
                    )
                    SettingsToggleRow(
                        title = stringResource(R.string.setup_toggle_vibrate),
                        description = stringResource(R.string.setup_toggle_vibrate_desc),
                        checked = settings.vibrateOnTrigger,
                        testTag = "toggle_vibrate",
                        onCheckedChange = onToggleVibrate
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(96.dp))
        }
    }
}

@Composable
private fun <T> SegmentedChoiceRow(
    label: String,
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    testTagPrefix: String
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f))
                .border(1.dp, Color.White.copy(alpha = if (style.isDark) 0.08f else 0.35f), RoundedCornerShape(14.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (value, title) ->
                val isSelected = value == selected
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) style.accentPrimary else Color.Transparent,
                    animationSpec = tween(220),
                    label = "seg_bg_$title"
                )
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(220),
                    label = "seg_txt_$title"
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(bgColor)
                        .clickable {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onSelect(value)
                        }
                        .padding(vertical = 8.dp, horizontal = 4.dp)
                        .testTag("${testTagPrefix}_${title.lowercase()}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = textColor,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
private fun CapabilityRow(
    icon: ImageVector,
    title: String,
    description: String,
    isEnabled: Boolean,
    actionLabel: String,
    testTag: String,
    onAction: () -> Unit
) {
    GlossyGlassCard(
        accentGlow = if (isEnabled) MintPulse.copy(alpha = 0.55f) else ElectricAmber.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (isEnabled) MintPulse.copy(alpha = 0.16f)
                        else ElectricAmber.copy(alpha = 0.16f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isEnabled) MintPulse else ElectricAmber,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isEnabled) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Enabled",
                    tint = MintPulse,
                    modifier = Modifier.size(24.dp)
                )
            } else {
                OutlinedButton(
                    onClick = onAction,
                    modifier = Modifier
                        .height(42.dp)
                        .testTag(testTag),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, ElectricAmber.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = ElectricAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    val style = LocalLivePinStyle.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = style.accentPrimary
            )
        )
    }
}
