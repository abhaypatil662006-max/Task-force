package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.capsule.CapsuleAction
import com.example.capsule.CapsuleTimeFormat
import com.example.capsule.CountdownTimerReminderProvider
import com.example.capsule.CountdownTimerState
import com.example.capsule.FocusPhase
import com.example.data.TaskWithSubTasks
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimsonBright

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FocusTimerSheet(
    timerState: CountdownTimerState,
    nowMillis: Long,
    activeTasks: List<TaskWithSubTasks>,
    onDispatchAction: (CapsuleAction) -> Unit,
    onSelectTimerInCapsule: () -> Unit,
    onDismiss: () -> Unit
) {
    val style = LocalLivePinStyle.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTaskTitle by remember { mutableStateOf("") }

    val remaining = timerState.remainingAt(nowMillis)
    val finished = timerState.isFinishedAt(nowMillis)
    val total = timerState.totalDurationMillis.coerceAtLeast(1_000L)
    val fraction = if (timerState.isActive) {
        ((total - remaining).toFloat() / total.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }

    val ringAccent = when {
        finished -> SignalCrimsonBright
        timerState.isPaused -> ElectricAmber
        timerState.phase != FocusPhase.FOCUS -> MintPulse
        else -> style.accentBright
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Timer,
                        contentDescription = null,
                        tint = ringAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Pomodoro Focus Studio",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Live-synced to Live Capsule, Samsung Now Bar & OnePlus Pill",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (timerState.completedFocusSessions > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MintPulse.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = "${timerState.completedFocusSessions} done",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MintPulse,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // Large circular countdown progress ring
            Box(
                modifier = Modifier.size(188.dp),
                contentAlignment = Alignment.Center
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                Canvas(modifier = Modifier.size(182.dp)) {
                    val strokePx = 14.dp.toPx()
                    val arcSize = Size(size.width - strokePx, size.height - strokePx)
                    val topLeft = Offset(strokePx / 2f, strokePx / 2f)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx)
                    )
                    if (timerState.isActive) {
                        drawArc(
                            color = ringAccent,
                            startAngle = -90f,
                            sweepAngle = (fraction * 360f).coerceAtLeast(6f),
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round)
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (timerState.isActive) {
                            if (finished) "00:00" else CapsuleTimeFormat.shortClock(remaining)
                        } else {
                            "25:00"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.displaySmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            finished -> "TIME UP!"
                            timerState.isPaused -> "PAUSED"
                            timerState.isRunning -> timerState.label
                            else -> "READY TO FOCUS"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = ringAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Optional linked task chips
            if (activeTasks.isNotEmpty() && !timerState.isActive) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Focus on a pinned task (optional)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeTasks.take(5).forEach { item ->
                            val picked = selectedTaskTitle == item.task.title
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    selectedTaskTitle = if (picked) "" else item.task.title
                                },
                                label = {
                                    Text(
                                        text = item.task.title.take(24),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }

            // Work & Break Presets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val focusLabel = selectedTaskTitle.ifBlank { "25m Focus" }
                listOf(
                    Triple(25, focusLabel, FocusPhase.FOCUS),
                    Triple(50, selectedTaskTitle.ifBlank { "50m Deep Work" }, FocusPhase.FOCUS),
                    Triple(5, "5m Break", FocusPhase.SHORT_BREAK),
                    Triple(15, "15m Long Break", FocusPhase.LONG_BREAK)
                ).forEach { (mins, label, phase) ->
                    val isBreak = phase != FocusPhase.FOCUS
                    FilterChip(
                        selected = timerState.isActive && timerState.phase == phase &&
                            (timerState.totalDurationMillis / 60_000L).toInt() == mins,
                        onClick = {
                            onDispatchAction(
                                CapsuleAction(
                                    providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                                    actionId = CountdownTimerReminderProvider.ACTION_START_PRESET,
                                    payload = "$mins|$label|${phase.name}"
                                )
                            )
                            onSelectTimerInCapsule()
                        },
                        label = {
                            Text(if (isBreak) "${mins}m Break" else "${mins}m Focus")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = (if (isBreak) MintPulse else style.accentPrimary).copy(alpha = 0.2f),
                            selectedLabelColor = if (isBreak) MintPulse else style.accentBright
                        ),
                        modifier = Modifier.testTag("pomodoro_preset_${mins}m")
                    )
                }
            }

            // Primary Controls
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!timerState.isActive) {
                    Button(
                        onClick = {
                            val lbl = selectedTaskTitle.ifBlank { "Focus Sprint" }
                            onDispatchAction(
                                CapsuleAction(
                                    providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                                    actionId = CountdownTimerReminderProvider.ACTION_START_PRESET,
                                    payload = "25|$lbl|${FocusPhase.FOCUS.name}"
                                )
                            )
                            onSelectTimerInCapsule()
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = style.accentPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pomodoro_start_button")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Start 25m Focus in Live Pill", fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            val actionId = when {
                                finished -> CountdownTimerReminderProvider.ACTION_NEXT_PHASE
                                timerState.isPaused -> CountdownTimerReminderProvider.ACTION_RESUME
                                else -> CountdownTimerReminderProvider.ACTION_PAUSE
                            }
                            onDispatchAction(
                                CapsuleAction(
                                    providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                                    actionId = actionId
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ringAccent,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1.3f)
                            .height(50.dp)
                            .testTag("pomodoro_primary_control_button")
                    ) {
                        Icon(
                            imageVector = when {
                                finished -> Icons.Rounded.SkipNext
                                timerState.isPaused -> Icons.Rounded.PlayArrow
                                else -> Icons.Rounded.Pause
                            },
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = when {
                                finished -> if (timerState.phase == FocusPhase.FOCUS) "Start Break" else "Next Focus"
                                timerState.isPaused -> "Resume"
                                else -> "Pause"
                            },
                            fontWeight = FontWeight.Bold
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onDispatchAction(
                                CapsuleAction(
                                    providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                                    actionId = CountdownTimerReminderProvider.ACTION_ADD_MINUTES,
                                    payload = "5"
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(50.dp)
                    ) {
                        Text("+5m", fontWeight = FontWeight.Bold)
                    }

                    OutlinedButton(
                        onClick = {
                            onDispatchAction(
                                CapsuleAction(
                                    providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                                    actionId = CountdownTimerReminderProvider.ACTION_RESET
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(50.dp)
                            .testTag("pomodoro_reset_button")
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer")
                    }
                }
            }
        }
    }
}
