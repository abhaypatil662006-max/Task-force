package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.LivePinSettings
import com.example.livealert.LiveCapabilitiesStatus
import com.example.livealert.LiveDiagnostics
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright

@Composable
fun LiveSetupScreen(
    settings: LivePinSettings,
    capabilities: LiveCapabilitiesStatus?,
    onRequestNotificationPermission: () -> Unit,
    onToggleSwipeGuard: (Boolean) -> Unit,
    onToggleIndividualPins: (Boolean) -> Unit,
    onToggleChronometer: (Boolean) -> Unit,
    onToggleVibrate: (Boolean) -> Unit,
    onTestLiveAlert: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Banner Card
        item {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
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
                                .background(SignalCrimson.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Smartphone,
                                contentDescription = null,
                                tint = SignalCrimsonBright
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
                                containerColor = SignalCrimson,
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

        // System Permissions & OnePlus / Android 16-17 Readiness Checklist
        item {
            Text(
                text = "SYSTEM READINESS",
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
                    description = "Required to post continuous pinned reminders to your status bar.",
                    isEnabled = capabilities?.notificationsGranted == true,
                    actionLabel = "Grant",
                    testTag = "perm_notifications_action",
                    onAction = onRequestNotificationPermission
                )

                CapabilityRow(
                    icon = Icons.Rounded.Security,
                    title = stringResource(R.string.setup_perm_promoted),
                    description = if (capabilities?.isAndroid16OrHigher == true) {
                        "Enables Android 16/17 ProgressStyle & OnePlus OxygenOS Live Alert capsule promotion."
                    } else {
                        "Uses high-priority ongoing foreground pill on Android 14–15; auto-upgrades to Promoted Live Updates on Android 16 & 17."
                    },
                    isEnabled = capabilities?.promotedLiveUpdatesAllowed == true,
                    actionLabel = "Enable",
                    testTag = "perm_promoted_action",
                    onAction = { LiveDiagnostics.openPromotedNotificationsSettings(context) }
                )

                CapabilityRow(
                    icon = Icons.Rounded.Alarm,
                    title = stringResource(R.string.setup_perm_exact_alarm),
                    description = "Ensures scheduled reminders enter Live Action at the exact minute.",
                    isEnabled = capabilities?.exactAlarmsAllowed == true,
                    actionLabel = "Allow",
                    testTag = "perm_exact_alarm_action",
                    onAction = { LiveDiagnostics.openExactAlarmSettings(context) }
                )

                CapabilityRow(
                    icon = Icons.Rounded.BatteryChargingFull,
                    title = stringResource(R.string.setup_perm_battery),
                    description = "Set LivePin to Unrestricted so OxygenOS never clears pinned notifications overnight.",
                    isEnabled = capabilities?.batteryUnrestricted == true,
                    actionLabel = "Configure",
                    testTag = "perm_battery_action",
                    onAction = { LiveDiagnostics.openBatteryOptimizationSettings(context) }
                )
            }
        }

        // Continuous Notification Behavior Controls
        item {
            Text(
                text = "CONTINUOUS NOTIFICATION ENGINE",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 4.dp, top = 8.dp)
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(vertical = 4.dp)) {
                    SettingsToggleRow(
                        title = stringResource(R.string.setup_toggle_swipe_guard),
                        description = stringResource(R.string.setup_toggle_swipe_guard_desc),
                        checked = settings.swipeGuardEnabled,
                        testTag = "toggle_swipe_guard",
                        onCheckedChange = onToggleSwipeGuard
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
            Spacer(Modifier.height(72.dp))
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
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (isEnabled) MintPulse.copy(alpha = 0.35f) else ElectricAmber.copy(alpha = 0.45f)
        ),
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
                        if (isEnabled) MintPulse.copy(alpha = 0.14f)
                        else ElectricAmber.copy(alpha = 0.14f)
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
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
                checkedTrackColor = SignalCrimson
            )
        )
    }
}
