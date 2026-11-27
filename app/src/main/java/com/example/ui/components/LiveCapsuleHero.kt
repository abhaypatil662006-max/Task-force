package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskWithSubTasks
import com.example.livealert.LiveCapabilitiesStatus
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.MintPulse
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.util.Locale

/**
 * Interactive mirror of the OnePlus Live Alert / Android 16-17 Promoted Live Update capsule
 * currently pinned to the user's status bar.
 */
@Composable
fun LiveCapsuleHero(
    focusTask: TaskWithSubTasks?,
    totalPinnedCount: Int,
    completedCount: Int,
    nowMillis: Long,
    swipeGuardEnabled: Boolean,
    capabilities: LiveCapabilitiesStatus?,
    onCompleteTask: (Long) -> Unit,
    onCycleNext: () -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onOpenTask: (TaskWithSubTasks) -> Unit,
    onOpenSetup: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_beacon")
    val beaconScale by pulseTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "beacon_scale"
    )

    val hasActivePin = focusTask != null
    val gradientColors = if (hasActivePin) {
        listOf(Color(0xFF1A0D11), Color(0xFF121218), Color(0xFF14141C))
    } else {
        listOf(Color(0xFF12141A), Color(0xFF14151C))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_capsule_hero"),
        shape = RoundedCornerShape(26.dp),
        color = Color(0xFF141419),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .background(Brush.linearGradient(gradientColors))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        if (hasActivePin) {
                            listOf(SignalCrimsonBright.copy(alpha = 0.55f), ObsidianBorder)
                        } else {
                            listOf(ObsidianBorder, ObsidianBorder.copy(alpha = 0.4f))
                        }
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Status Bar Bezel Strip — mirrors the actual Android 16/17 & OnePlus Status Bar Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (hasActivePin) SignalCrimson else Color(0xFF23232E))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .scale(if (hasActivePin) beaconScale else 1f)
                            .clip(CircleShape)
                            .background(if (hasActivePin) Color.White else MintPulse)
                    )
                    val chipLabel = buildHeroPillBadge(focusTask, totalPinnedCount, nowMillis)
                    Text(
                        text = chipLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Swipe-guard / OS readiness badge
                val needsAttention = capabilities != null && !capabilities.isFullyReadyForLiveAction
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(
                            if (needsAttention) ElectricAmber.copy(alpha = 0.16f)
                            else Color(0xFF20202A)
                        )
                        .clickable {
                            if (capabilities != null && !capabilities.notificationsGranted) {
                                onRequestNotificationPermission()
                            } else {
                                onOpenSetup()
                            }
                        }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .testTag("hero_diagnostics_chip")
                ) {
                    Icon(
                        imageVector = if (needsAttention) Icons.Rounded.WarningAmber else Icons.Rounded.Tune,
                        contentDescription = stringResource(R.string.cd_open_settings),
                        tint = if (needsAttention) ElectricAmber else Color(0xFFA0A0AE),
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = when {
                            capabilities != null && !capabilities.notificationsGranted -> "ENABLE ALERTS"
                            capabilities != null && capabilities.isAndroid16OrHigher && !capabilities.promotedLiveUpdatesAllowed -> "ENABLE LIVE PILL"
                            swipeGuardEnabled -> "LOCK GUARD ON"
                            else -> "LIVE SETUP"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (needsAttention) ElectricAmber else Color(0xFFD0D0DC)
                    )
                }
            }

            // Main Live Capsule Content
            AnimatedContent(
                targetState = focusTask,
                label = "capsule_focus_content"
            ) { active ->
                if (active == null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1F2429)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = MintPulse,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.hero_empty_pill_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color(0xFFF5F5F7)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.hero_empty_pill_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF9A9AA8)
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenTask(active) },
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${active.task.category.label.uppercase(Locale.getDefault())} • ${active.task.priority.label.uppercase(Locale.getDefault())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SignalCrimsonBright
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = active.task.title,
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (active.task.notes.isNotBlank()) {
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = active.task.notes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFA0A0AE),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            if (active.task.dueAtMillis != null) {
                                Spacer(Modifier.width(12.dp))
                                CountdownReadoutPill(
                                    dueAtMillis = active.task.dueAtMillis,
                                    nowMillis = nowMillis
                                )
                            }
                        }

                        // Segmented Android 16/17 ProgressStyle Preview Bar
                        val progressRatio = if (active.totalSubTaskCount > 0) {
                            active.progressFraction
                        } else {
                            val pool = (completedCount + totalPinnedCount).coerceAtLeast(1)
                            (completedCount.toFloat() / pool.toFloat()).coerceIn(0.08f, 0.96f)
                        }
                        val progressCaption = if (active.totalSubTaskCount > 0) {
                            "${active.completedSubTaskCount} of ${active.totalSubTaskCount} steps completed"
                        } else if (totalPinnedCount > 1) {
                            "$totalPinnedCount reminders locked in live bar"
                        } else {
                            stringResource(R.string.notif_locked_until_done)
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = progressCaption,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFB4B4C2)
                                )
                                Text(
                                    text = "${(progressRatio * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MintPulse
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF282834))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(progressRatio.coerceIn(0.04f, 1f))
                                        .height(7.dp)
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(MintPulse, SignalCrimsonBright)
                                            )
                                        )
                                )
                            }
                        }

                        // Direct Mirror Actions matching the actual Notification Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { onCompleteTask(active.task.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("hero_complete_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MintPulse,
                                    contentColor = Color(0xFF002419)
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = stringResource(R.string.cd_complete_task),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.notif_action_complete),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }

                            if (totalPinnedCount > 1) {
                                OutlinedButton(
                                    onClick = onCycleNext,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("hero_next_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    border = androidx.compose.foundation.BorderStroke(
                                        1.dp,
                                        ObsidianBorder
                                    ),
                                    contentPadding = PaddingValues(horizontal = 12.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.SkipNext,
                                        contentDescription = stringResource(R.string.cd_next_pinned),
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "+${totalPinnedCount - 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { onSnoozeTask(active.task.id) },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("hero_snooze_button"),
                                shape = RoundedCornerShape(14.dp),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    ObsidianBorder
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = ElectricAmber,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.notif_action_snooze),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricAmber
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CountdownReadoutPill(
    dueAtMillis: Long,
    nowMillis: Long
) {
    val diff = dueAtMillis - nowMillis
    val isOverdue = diff <= 0L
    val formatted = formatLiveCountdown(diff)

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isOverdue) SignalCrimson.copy(alpha = 0.22f) else Color(0xFF23232F),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            if (isOverdue) SignalCrimsonBright.copy(alpha = 0.7f) else ObsidianBorder
        )
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.End
        ) {
            Text(
                text = if (isOverdue) "OVERDUE" else "COUNTDOWN",
                style = MaterialTheme.typography.labelSmall,
                color = if (isOverdue) SignalCrimsonBright else Color(0xFF9A9AA8)
            )
            Text(
                text = formatted,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (isOverdue) Color(0xFFFF8A99) else Color.White
            )
        }
    }
}

private fun buildHeroPillBadge(
    focusTask: TaskWithSubTasks?,
    totalPinnedCount: Int,
    nowMillis: Long
): String {
    if (focusTask == null) return "STATUS BAR CLEAR"
    val dueAt = focusTask.task.dueAtMillis
    val suffix = when {
        dueAt == null -> if (totalPinnedCount > 1) "$totalPinnedCount PINNED" else "LIVE"
        dueAt <= nowMillis -> "DUE NOW"
        else -> formatCompactChipTime(dueAt - nowMillis)
    }
    return "LIVE ALERT • $suffix"
}

fun formatLiveCountdown(diffMillis: Long): String {
    val absSec = kotlin.math.abs(diffMillis) / 1000L
    val hours = absSec / 3600L
    val mins = (absSec % 3600L) / 60L
    val secs = absSec % 60L
    val prefix = if (diffMillis < 0L) "-" else ""
    return if (hours > 0L) {
        String.format(Locale.US, "%s%dh %02dm", prefix, hours, mins)
    } else {
        String.format(Locale.US, "%s%02d:%02d", prefix, mins, secs)
    }
}

private fun formatCompactChipTime(diffMillis: Long): String {
    val mins = (diffMillis / 60_000L).coerceAtLeast(1L)
    return when {
        mins < 60L -> "${mins}m"
        mins < 24 * 60L -> "${mins / 60L}h ${mins % 60L}m"
        else -> "${mins / (24 * 60L)}d"
    }
}
