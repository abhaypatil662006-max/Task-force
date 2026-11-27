package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Circle
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReminderTaskCard(
    item: TaskWithSubTasks,
    isFocusedInCapsule: Boolean,
    nowMillis: Long,
    onClick: () -> Unit,
    onComplete: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onFocusInCapsule: () -> Unit,
    onToggleSubTask: (Long, Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val task = item.task
    val isOverdue = task.dueAtMillis != null && task.dueAtMillis <= nowMillis
    val priorityColor = when (task.priority) {
        TaskPriority.CRITICAL -> SignalCrimsonBright
        TaskPriority.HIGH -> ElectricAmber
        TaskPriority.NORMAL -> MintPulse
    }

    val borderColor = when {
        isFocusedInCapsule && task.isLivePinned -> SignalCrimsonBright.copy(alpha = 0.7f)
        task.isLivePinned -> SignalCrimson.copy(alpha = 0.35f)
        else -> MaterialTheme.colorScheme.outlineVariant
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_card_${task.id}"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(if (isFocusedInCapsule) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (task.isLivePinned) 2.dp else 0.dp
    ) {
        Column(
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Complete Button (48dp touch target)
                IconButton(
                    onClick = onComplete,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("complete_task_button_${task.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Circle,
                        contentDescription = stringResource(R.string.cd_complete_task),
                        tint = priorityColor,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(top = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(priorityColor)
                        )
                        Text(
                            text = task.category.label.uppercase(Locale.getDefault()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (task.isLivePinned) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isFocusedInCapsule) SignalCrimson else SignalCrimson.copy(alpha = 0.16f),
                                modifier = Modifier.clickable {
                                    if (!isFocusedInCapsule) onFocusInCapsule()
                                }
                            ) {
                                Text(
                                    text = if (isFocusedInCapsule) "LIVE IN PILL" else "PINNED",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isFocusedInCapsule) Color.White else SignalCrimsonBright,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (task.notes.isNotBlank()) {
                        Text(
                            text = task.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (task.dueAtMillis != null) {
                        val timeText = SimpleDateFormat("EEE, h:mm a", Locale.getDefault())
                            .format(Date(task.dueAtMillis))
                        val countdown = formatLiveCountdown(task.dueAtMillis - nowMillis)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = if (isOverdue) SignalCrimsonBright else ElectricAmber,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (isOverdue) "Overdue ($countdown) • $timeText" else "$countdown • $timeText",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isOverdue) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Live Pin Lock Toggle (48dp touch target)
                IconButton(
                    onClick = { onTogglePin(!task.isLivePinned) },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("pin_task_button_${task.id}")
                ) {
                    Icon(
                        imageVector = if (task.isLivePinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = stringResource(R.string.cd_toggle_live_pin),
                        tint = if (task.isLivePinned) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Inline interactive subtasks — ticking them live-updates the Android 16/17 ProgressStyle bar
            if (item.orderedSubTasks.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    item.orderedSubTasks.forEach { step ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleSubTask(step.id, !step.isDone) }
                                .padding(end = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = step.isDone,
                                onCheckedChange = { onToggleSubTask(step.id, it) },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = MintPulse,
                                    checkmarkColor = Color(0xFF002419)
                                )
                            )
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (step.isDone) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textDecoration = if (step.isDone) TextDecoration.LineThrough else null,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CompletedTaskCard(
    item: TaskWithSubTasks,
    onRestoreLive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val task = item.task
    val doneTime = task.completedAtMillis?.let {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(it))
    } ?: "Completed"

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("completed_card_${task.id}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = MintPulse,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = TextDecoration.LineThrough,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${task.category.label} • $doneTime",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                )
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = SignalCrimson.copy(alpha = 0.14f),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onRestoreLive)
                    .testTag("repin_task_button_${task.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = SignalCrimsonBright,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_repin_live),
                        style = MaterialTheme.typography.labelLarge,
                        color = SignalCrimsonBright
                    )
                }
            }
        }
    }
}
