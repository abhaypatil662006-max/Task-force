package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.TaskWithSubTasks
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderTaskCard(
    item: TaskWithSubTasks,
    isFocusedInCapsule: Boolean,
    nowMillis: Long,
    onClick: () -> Unit,
    onComplete: () -> Unit,
    onDelete: () -> Unit,
    onTogglePin: (Boolean) -> Unit,
    onFocusInCapsule: () -> Unit,
    onToggleSubTask: (Long, Boolean) -> Unit,
    onCyclePriority: (TaskPriority) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val task = item.task
    val haptic = LocalHapticFeedback.current
    val style = LocalLivePinStyle.current
    val isOverdue = task.dueAtMillis != null && task.dueAtMillis <= nowMillis
    val isHighPriority = task.priority == TaskPriority.HIGH
    val priorityColor = when (task.priority) {
        TaskPriority.HIGH -> SignalCrimsonBright
        TaskPriority.MEDIUM -> ElectricAmber
        TaskPriority.LOW -> MintPulse
    }

    val overduePulse = rememberInfiniteTransition(label = "overdue_card_pulse")
    val pulseAlpha by overduePulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "overdue_alpha"
    )

    val glowColor = when {
        isOverdue -> SignalCrimsonBright.copy(alpha = if (style.fluidMotionEnabled) pulseAlpha else 0.9f)
        isHighPriority -> SignalCrimsonBright.copy(alpha = 0.68f)
        isFocusedInCapsule && task.isLivePinned -> style.accentBright
        task.isLivePinned -> style.accentPrimary.copy(alpha = 0.72f)
        else -> priorityColor.copy(alpha = 0.36f)
    }

    val pinRotation by animateFloatAsState(
        targetValue = if (task.isLivePinned) 0f else 42f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "pin_rotation_${task.id}"
    )

    val completeDescription = stringResource(R.string.cd_complete_task)

    // Interactive Swipe Gesture: Swipe Right to Complete, Swipe Left to Delete
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (style.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onComplete()
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (style.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.36f }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("task_swipe_box_${task.id}"),
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MintPulse.copy(alpha = 0.28f)
                    SwipeToDismissBoxValue.EndToStart -> SignalCrimson.copy(alpha = 0.30f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "swipe_bg_color"
            )
            val borderColor by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MintPulse.copy(alpha = 0.55f)
                    SwipeToDismissBoxValue.EndToStart -> SignalCrimsonBright.copy(alpha = 0.55f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "swipe_border_color"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) 1.18f else 0.88f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "swipe_icon_scale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(style.cardCornerRadius))
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(style.cardCornerRadius)
                    )
                    .padding(horizontal = 22.dp),
                contentAlignment = when (dir) {
                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.scale(iconScale)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.action_complete),
                            tint = MintPulse,
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_complete),
                            style = MaterialTheme.typography.labelLarge,
                            color = MintPulse,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.scale(iconScale)
                    ) {
                        Text(
                            text = stringResource(R.string.action_delete),
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCrimsonBright,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = SignalCrimsonBright,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }
    ) {
        GlossyGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("task_card_${task.id}"),
            accentGlow = glowColor,
            borderWidth = if (isOverdue || isFocusedInCapsule || isHighPriority) 1.35.dp else 1.dp,
            elevation = if (isFocusedInCapsule || isOverdue || isHighPriority) 9.dp else 5.dp,
            onClick = onClick
        ) {
            // Color-coded vertical leading priority indicator bar (High = Crimson, Medium = Amber, Low = Mint)
            val stripeWidth = when (task.priority) {
                TaskPriority.HIGH -> 4.dp
                TaskPriority.MEDIUM -> 3.dp
                TaskPriority.LOW -> 2.5.dp
            }
            val stripeHeight = when (task.priority) {
                TaskPriority.HIGH -> 50.dp
                TaskPriority.MEDIUM -> 38.dp
                TaskPriority.LOW -> 28.dp
            }
            val stripeColor = if (isOverdue) SignalCrimsonBright else priorityColor
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 4.dp, top = 12.dp, bottom = 12.dp)
                    .width(stripeWidth)
                    .height(stripeHeight)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                stripeColor,
                                stripeColor.copy(alpha = if (isHighPriority) 0.50f else 0.30f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = if (style.isCompact) 14.dp else 17.dp,
                        end = if (style.isCompact) 10.dp else 14.dp,
                        top = if (style.isCompact) 9.dp else 14.dp,
                        bottom = if (style.isCompact) 9.dp else 14.dp
                    ),
                verticalArrangement = Arrangement.spacedBy(if (style.isCompact) 6.dp else 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Checkbox(
                        checked = task.isCompleted,
                        onCheckedChange = { checked ->
                            if (checked) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onComplete()
                            }
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MintPulse,
                            checkmarkColor = Color(0xFF002419),
                            uncheckedColor = if (isOverdue) SignalCrimsonBright else priorityColor
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .semantics { contentDescription = completeDescription }
                            .testTag("task_checkbox_${task.id}")
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(top = 6.dp),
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
                                    .background(if (isOverdue) SignalCrimsonBright else priorityColor)
                            )
                            Text(
                                text = task.category.label.uppercase(Locale.getDefault()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (task.sourceApp.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = style.accentPrimary.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.36f))
                                ) {
                                    Text(
                                        text = task.sourceApp,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = style.accentBright,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (task.recurrence != TaskRecurrence.NONE) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MintPulse.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.38f)),
                                    modifier = Modifier.testTag("task_recurrence_badge_${task.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Repeat,
                                            contentDescription = "Repeats ${task.recurrence.label}",
                                            tint = MintPulse,
                                            modifier = Modifier.size(11.dp)
                                        )
                                        Text(
                                            text = task.recurrence.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MintPulse,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            // Distinct Priority Indicator Pill (High / Medium / Low) — tap to cycle priority
                            val nextPriority = when (task.priority) {
                                TaskPriority.LOW -> TaskPriority.MEDIUM
                                TaskPriority.MEDIUM -> TaskPriority.HIGH
                                TaskPriority.HIGH -> TaskPriority.LOW
                            }
                            val priorityIcon = when (task.priority) {
                                TaskPriority.HIGH -> Icons.Rounded.KeyboardDoubleArrowUp
                                TaskPriority.MEDIUM -> Icons.Rounded.DragHandle
                                TaskPriority.LOW -> Icons.Rounded.KeyboardArrowDown
                            }
                            val priorityBadgeText = when (task.priority) {
                                TaskPriority.HIGH -> "HIGH"
                                TaskPriority.MEDIUM -> "MED"
                                TaskPriority.LOW -> "LOW"
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = priorityColor.copy(alpha = if (isHighPriority) 0.20f else 0.14f),
                                border = BorderStroke(
                                    1.dp,
                                    priorityColor.copy(alpha = if (isHighPriority) 0.55f else 0.38f)
                                ),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onCyclePriority(nextPriority)
                                    }
                                    .testTag("task_priority_badge_${task.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = priorityIcon,
                                        contentDescription = "${task.priority.label} priority — tap to change",
                                        tint = priorityColor,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = priorityBadgeText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = priorityColor,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            if (isOverdue) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = SignalCrimson,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.3f))
                                ) {
                                    Text(
                                        text = "OVERDUE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            } else if (task.isLivePinned) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (isFocusedInCapsule) style.accentPrimary else style.accentPrimary.copy(alpha = 0.18f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isFocusedInCapsule) Color.White.copy(alpha = 0.35f)
                                        else style.accentBright.copy(alpha = 0.4f)
                                    ),
                                    modifier = Modifier.clickable {
                                        if (!isFocusedInCapsule) {
                                            if (style.hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            }
                                            onFocusInCapsule()
                                        }
                                    }
                                ) {
                                    Text(
                                        text = if (isFocusedInCapsule) "LIVE IN PILL" else "PINNED",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isFocusedInCapsule) Color.White else style.accentBright,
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

                        val timeProgress = item.timeProgress(nowMillis)
                        if (task.dueAtMillis != null && timeProgress != null) {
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
                                    text = if (isOverdue) {
                                        "100% elapsed • Overdue ($countdown)"
                                    } else {
                                        "${timeProgress.percent}% elapsed • $countdown left • $timeText"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isOverdue) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            LiquidProgressBar(
                                progress = timeProgress.fraction,
                                primaryColor = when {
                                    isOverdue -> SignalCrimson
                                    timeProgress.percent >= 75 -> ElectricAmber
                                    else -> MintPulse
                                },
                                secondaryColor = when {
                                    isOverdue -> SignalCrimsonBright
                                    timeProgress.percent >= 75 -> SignalCrimsonBright
                                    else -> Color(0xFF4FFFB8)
                                },
                                height = 6.dp
                            )
                        }
                    }

                    // Live Pin Lock Toggle with Spring Rotation Animation
                    IconButton(
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onTogglePin(!task.isLivePinned)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("pin_task_button_${task.id}")
                    ) {
                        Icon(
                            imageVector = if (task.isLivePinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                            contentDescription = stringResource(R.string.cd_toggle_live_pin),
                            tint = if (task.isLivePinned) style.accentBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer { rotationZ = pinRotation }
                        )
                    }
                }

                // Glossy Explicit Complete Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 48.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val completeInteraction = remember { MutableInteractionSource() }
                    FilledTonalButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onComplete()
                        },
                        interactionSource = completeInteraction,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.4f)),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MintPulse.copy(alpha = 0.16f),
                            contentColor = MintPulse
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(40.dp)
                            .minimumInteractiveComponentSize()
                            .springPressScale(interactionSource = completeInteraction)
                            .testTag("complete_task_button_${task.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.action_complete),
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }

                // Inline interactive glossy subtask glass tray
                if (item.orderedSubTasks.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Color.White.copy(alpha = 0.08f),
                                RoundedCornerShape(16.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        item.orderedSubTasks.forEach { step ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSubTask(step.id, !step.isDone)
                                    }
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = step.isDone,
                                    onCheckedChange = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        onToggleSubTask(step.id, it)
                                    },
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
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CompletedTaskCard(
    item: TaskWithSubTasks,
    onRestoreLive: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val task = item.task
    val haptic = LocalHapticFeedback.current
    val style = LocalLivePinStyle.current
    val doneTime = task.completedAtMillis?.let {
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(it))
    } ?: "Completed"

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (style.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    }
                    onRestoreLive()
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (style.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.36f }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier
            .fillMaxWidth()
            .testTag("completed_swipe_box_${task.id}"),
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MintPulse.copy(alpha = 0.26f)
                    SwipeToDismissBoxValue.EndToStart -> SignalCrimson.copy(alpha = 0.30f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "completed_swipe_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MintPulse.copy(alpha = 0.55f)
                    SwipeToDismissBoxValue.EndToStart -> SignalCrimsonBright.copy(alpha = 0.55f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "completed_swipe_border"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) 1.18f else 0.88f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "completed_swipe_scale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(20.dp))
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = when (dir) {
                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.scale(iconScale)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = stringResource(R.string.action_repin_live),
                            tint = MintPulse,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.action_repin_live),
                            style = MaterialTheme.typography.labelLarge,
                            color = MintPulse,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else if (dir == SwipeToDismissBoxValue.EndToStart) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.scale(iconScale)
                    ) {
                        Text(
                            text = stringResource(R.string.action_delete),
                            style = MaterialTheme.typography.labelLarge,
                            color = SignalCrimsonBright,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = SignalCrimsonBright,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    ) {
        GlossyGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("completed_card_${task.id}"),
            shape = RoundedCornerShape(20.dp),
            accentGlow = MintPulse.copy(alpha = 0.45f),
            elevation = 4.dp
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
                val repinInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = SignalCrimson.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, SignalCrimsonBright.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .springPressScale(interactionSource = repinInteraction)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(
                            interactionSource = repinInteraction,
                            indication = androidx.compose.material3.ripple()
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRestoreLive()
                        }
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
}
