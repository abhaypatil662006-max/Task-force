package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardDoubleArrowUp
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskPriority
import com.example.data.TaskWithSubTasks
import com.example.livealert.LiveDiagnostics
import com.example.ui.LivePinUiState
import com.example.ui.TaskFilter
import com.example.ui.TaskSortMode
import com.example.ui.components.DailyProductivityDashboardCard
import com.example.ui.components.GlossyGlassCard
import com.example.ui.components.MonthlyBudgetDashboardCard
import com.example.ui.components.ReminderTaskCard
import com.example.ui.components.springPressScale
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LiveTasksScreen(
    uiState: LivePinUiState,
    onSelectFilter: (TaskFilter) -> Unit,
    onSelectSortMode: (TaskSortMode) -> Unit,
    onUpdateTaskPriority: (Long, TaskPriority) -> Unit,
    onQuickAddTask: (title: String, pinLive: Boolean, dueAtMillis: Long?, priority: TaskPriority) -> Unit,
    onCreateNew: () -> Unit,
    onOpenTask: (TaskWithSubTasks) -> Unit,
    onCompleteTask: (Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onFocusInCapsule: (Long) -> Unit,
    onCycleNext: () -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onToggleSubTask: (Long, Boolean) -> Unit,
    onOpenMoneyTab: () -> Unit,
    onOpenUpiImport: () -> Unit,
    onOpenSpendLedger: () -> Unit,
    onQuickLogExpense: (Double, String) -> Unit,
    onUpdateMonthlyBudget: (Double) -> Unit,
    onOpenBackdropPicker: () -> Unit,
    onOpenSetup: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    onOpenFocusTimer: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val tasks = uiState.filteredActiveTasks
    val focusId = uiState.focusTask?.task?.id ?: -1L

    var quickTaskTitle by rememberSaveable { mutableStateOf("") }
    var quickPinLive by rememberSaveable { mutableStateOf(true) }
    var quickDueAtMillis by rememberSaveable { mutableStateOf<Long?>(null) }
    var quickPriority by rememberSaveable { mutableStateOf(TaskPriority.MEDIUM) }
    var quickAddMinimized by rememberSaveable { mutableStateOf(false) }
    var productivityMinimized by rememberSaveable { mutableStateOf(false) }
    var monthlyBudgetMinimized by rememberSaveable { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }

    var showQuickDatePicker by remember { mutableStateOf(false) }
    var showQuickTimePicker by remember { mutableStateOf(false) }
    var pendingPickedDateMillis by remember { mutableStateOf<Long?>(null) }

    val coroutineScope = rememberCoroutineScope()
    val exitingTaskIds = remember { mutableStateListOf<Long>() }

    val completeWithExitAnimation: (Long) -> Unit = { taskId ->
        if (!exitingTaskIds.contains(taskId)) {
            exitingTaskIds.add(taskId)
            coroutineScope.launch {
                delay(240L)
                onCompleteTask(taskId)
                exitingTaskIds.remove(taskId)
            }
        }
    }

    val submitQuickTask: () -> Unit = {
        val trimmed = quickTaskTitle.trim()
        if (trimmed.isNotEmpty()) {
            if (style.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            onQuickAddTask(trimmed, quickPinLive, quickDueAtMillis, quickPriority)
            quickTaskTitle = ""
            quickDueAtMillis = null
            quickPriority = TaskPriority.MEDIUM
        }
    }

    val pinIconRotation by animateFloatAsState(
        targetValue = if (quickPinLive) 0f else 42f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "quick_pin_rot"
    )

    Column(modifier = modifier.fillMaxSize()) {
        // Glossy Quick-Add Composer (Collapsible to 1-line bar)
        GlossyGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (quickAddMinimized) 6.dp else 10.dp),
            accentGlow = if (quickTaskTitle.isNotBlank()) {
                style.accentBright
            } else if (quickPinLive) {
                style.accentPrimary.copy(alpha = if (quickAddMinimized) 0.45f else 0.65f)
            } else {
                Color.Transparent
            },
            borderWidth = if (quickTaskTitle.isNotBlank()) 1.4.dp else 1.dp,
            elevation = if (quickAddMinimized) 5.dp else 8.dp,
            onClick = if (quickAddMinimized) {
                { quickAddMinimized = false }
            } else {
                null
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = if (quickAddMinimized) 6.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (quickAddMinimized) 0.dp else 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(style.accentPrimary.copy(alpha = 0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = style.accentBright,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = if (quickAddMinimized) {
                                if (quickTaskTitle.isNotBlank()) "Draft: $quickTaskTitle" else "Quick Pin Reminder…"
                            } else {
                                "QUICK PIN"
                            },
                            style = if (quickAddMinimized) {
                                MaterialTheme.typography.titleSmall
                            } else {
                                MaterialTheme.typography.labelMedium
                            },
                            fontWeight = FontWeight.SemiBold,
                            color = if (quickAddMinimized) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                style.accentBright
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    IconButton(
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            quickAddMinimized = !quickAddMinimized
                        },
                        modifier = Modifier
                            .size(36.dp)
                            .testTag(if (quickAddMinimized) "quick_add_expand_button" else "quick_add_minimize_button")
                    ) {
                        Icon(
                            imageVector = if (quickAddMinimized) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = stringResource(
                                if (quickAddMinimized) R.string.cd_expand_section else R.string.cd_minimize_section
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !quickAddMinimized,
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = quickTaskTitle,
                        onValueChange = { quickTaskTitle = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.hint_quick_add_task),
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitQuickTask() }),
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    if (style.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    quickPinLive = !quickPinLive
                                },
                                modifier = Modifier.testTag("quick_add_pin_toggle")
                            ) {
                                Icon(
                                    imageVector = if (quickPinLive) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                    contentDescription = stringResource(R.string.cd_toggle_live_pin),
                                    tint = if (quickPinLive) style.accentBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(20.dp)
                                        .graphicsLayer { rotationZ = pinIconRotation }
                                )
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = style.accentBright,
                            unfocusedBorderColor = Color.White.copy(alpha = if (style.isDark) 0.14f else 0.4f),
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.72f),
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.56f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_task_textfield")
                    )

                    val submitInteraction = remember { MutableInteractionSource() }
                    val addScale by animateFloatAsState(
                        targetValue = if (quickTaskTitle.isNotBlank() && style.fluidMotionEnabled) 1.05f else 0.96f,
                        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                        label = "add_btn_scale"
                    )
                    FilledIconButton(
                        onClick = submitQuickTask,
                        enabled = quickTaskTitle.isNotBlank(),
                        interactionSource = submitInteraction,
                        shape = RoundedCornerShape(16.dp),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = style.accentPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = addScale
                                scaleY = addScale
                            }
                            .springPressScale(interactionSource = submitInteraction)
                            .testTag("quick_add_task_submit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_submit_quick_task)
                        )
                    }
                }

                // Fluid Optional Date/Time Picker & Countdown Presets Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AnimatedContent(
                        targetState = quickDueAtMillis,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.92f)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.92f))
                        },
                        label = "quick_due_chip_anim"
                    ) { due ->
                        if (due != null) {
                            val formattedDue = SimpleDateFormat("MMM d • h:mm a", Locale.getDefault())
                                .format(Date(due))
                            InputChip(
                                selected = true,
                                onClick = { showQuickDatePicker = true },
                                label = {
                                    Text(
                                        text = formattedDue,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Event,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { quickDueAtMillis = null },
                                        modifier = Modifier
                                            .size(22.dp)
                                            .testTag("quick_add_clear_due_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Clear due date",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    }
                                },
                                colors = InputChipDefaults.inputChipColors(
                                    selectedContainerColor = ElectricAmber.copy(alpha = 0.20f),
                                    selectedLabelColor = ElectricAmber,
                                    selectedLeadingIconColor = ElectricAmber,
                                    selectedTrailingIconColor = ElectricAmber
                                ),
                                border = BorderStroke(1.dp, ElectricAmber.copy(alpha = 0.45f)),
                                modifier = Modifier.testTag("quick_add_selected_due_chip")
                            )
                        } else {
                            FilterChip(
                                selected = false,
                                onClick = { showQuickDatePicker = true },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Event,
                                        contentDescription = null,
                                        tint = ElectricAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Date & Time",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag("quick_add_datetime_button")
                            )
                        }
                    }

                    listOf("+15m" to 15L, "+30m" to 30L, "+1h" to 60L).forEach { (label, mins) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                quickDueAtMillis = System.currentTimeMillis() + mins * 60_000L
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }

                // Inline Priority Selector (Low, Medium, High)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Priority",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 2.dp)
                    )
                    TaskPriority.entries.forEach { level ->
                        val selected = quickPriority == level
                        val levelColor = when (level) {
                            TaskPriority.HIGH -> SignalCrimsonBright
                            TaskPriority.MEDIUM -> ElectricAmber
                            TaskPriority.LOW -> MintPulse
                        }
                        FilterChip(
                            selected = selected,
                            onClick = {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                quickPriority = level
                            },
                            leadingIcon = if (level == TaskPriority.HIGH) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Flag,
                                        contentDescription = null,
                                        tint = if (selected) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else null,
                            label = {
                                Text(
                                    text = level.label,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = levelColor.copy(alpha = if (level == TaskPriority.HIGH) 0.22f else 0.16f),
                                selectedLabelColor = levelColor,
                                selectedLeadingIconColor = levelColor
                            ),
                            border = if (selected) {
                                BorderStroke(1.dp, levelColor.copy(alpha = 0.55f))
                            } else {
                                FilterChipDefaults.filterChipBorder(enabled = true, selected = false)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_priority_${level.name.lowercase()}")
                        )
                    }
                }
                    }
                }
            }
        }

        // Scrollable LazyColumn of Current Pending Tasks
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("pending_tasks_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(if (style.isCompact) 10.dp else 14.dp)
        ) {
            // Daily Productivity Dashboard (Completed vs Active Tasks over the Week)
            item(key = "daily_productivity_dashboard") {
                DailyProductivityDashboardCard(
                    summary = uiState.weeklyProductivitySummary,
                    minimized = productivityMinimized,
                    onToggleMinimized = { productivityMinimized = !productivityMinimized }
                )
            }

            // Monthly Spending vs. Budget Dashboard Card (Collapsible)
            item(key = "monthly_budget_dashboard") {
                MonthlyBudgetDashboardCard(
                    summary = uiState.monthlySpendSummary,
                    peopleDuesSummary = uiState.peopleDuesSummary,
                    onOpenMoneyTab = onOpenMoneyTab,
                    onQuickLogExpense = onQuickLogExpense,
                    onUpdateMonthlyBudget = onUpdateMonthlyBudget,
                    minimized = monthlyBudgetMinimized,
                    onToggleMinimized = { monthlyBudgetMinimized = !monthlyBudgetMinimized }
                )
            }

            // Filter Bar + Visual Sort Selector + Quick Customize Shortcut
            item(key = "filter_bar") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 1-Tap Pomodoro Focus Studio Launcher Chip
                    FilterChip(
                        selected = false,
                        onClick = onOpenFocusTimer,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Timer,
                                contentDescription = "Open Pomodoro Focus Studio",
                                tint = MintPulse,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                text = "Focus",
                                color = MintPulse,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.45f)),
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MintPulse.copy(alpha = 0.12f)
                        ),
                        modifier = Modifier.testTag("open_focus_timer_chip")
                    )

                    // Visual Sort Selector Chip + Dropdown
                    Box {
                        FilterChip(
                            selected = uiState.selectedSortMode == TaskSortMode.PRIORITY,
                            onClick = { showSortMenu = true },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.cd_sort_tasks),
                                    tint = if (uiState.selectedSortMode == TaskSortMode.PRIORITY) {
                                        SignalCrimsonBright
                                    } else {
                                        style.accentBright
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "Sort: ${uiState.selectedSortMode.label}",
                                    fontWeight = FontWeight.SemiBold
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = SignalCrimsonBright.copy(alpha = 0.16f),
                                selectedLabelColor = SignalCrimsonBright
                            ),
                            border = if (uiState.selectedSortMode == TaskSortMode.PRIORITY) {
                                BorderStroke(1.dp, SignalCrimsonBright.copy(alpha = 0.45f))
                            } else {
                                FilterChipDefaults.filterChipBorder(enabled = true, selected = false)
                            },
                            modifier = Modifier.testTag("task_sort_mode_chip")
                        )

                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            TaskSortMode.entries.forEach { mode ->
                                val isSelected = uiState.selectedSortMode == mode
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = when (mode) {
                                                TaskSortMode.PRIORITY -> "Priority (High → Low)"
                                                TaskSortMode.PINNED_FIRST -> "Live Pinned First"
                                                TaskSortMode.DUE_SOON -> "Due Soonest"
                                            },
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    },
                                    trailingIcon = if (isSelected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = style.accentBright,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    onClick = {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelectSortMode(mode)
                                        showSortMenu = false
                                    },
                                    modifier = Modifier.testTag("sort_mode_option_${mode.name.lowercase()}")
                                )
                            }
                        }
                    }

                    FilterChip(
                        selected = uiState.selectedFilter == TaskFilter.ALL_ACTIVE,
                        onClick = { onSelectFilter(TaskFilter.ALL_ACTIVE) },
                        label = {
                            Text("${stringResource(R.string.filter_all_active)} (${uiState.activeTasks.size})")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = style.accentPrimary.copy(alpha = 0.22f),
                            selectedLabelColor = style.accentBright
                        ),
                        modifier = Modifier.testTag("filter_all_chip")
                    )

                    FilterChip(
                        selected = uiState.selectedFilter == TaskFilter.HIGH_PRIORITY,
                        onClick = { onSelectFilter(TaskFilter.HIGH_PRIORITY) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardDoubleArrowUp,
                                contentDescription = null,
                                tint = SignalCrimsonBright,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text("High (${uiState.highPriorityCount})")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SignalCrimsonBright.copy(alpha = 0.20f),
                            selectedLabelColor = SignalCrimsonBright,
                            selectedLeadingIconColor = SignalCrimsonBright
                        ),
                        border = if (uiState.selectedFilter == TaskFilter.HIGH_PRIORITY) {
                            BorderStroke(1.dp, SignalCrimsonBright.copy(alpha = 0.50f))
                        } else {
                            FilterChipDefaults.filterChipBorder(enabled = true, selected = false)
                        },
                        modifier = Modifier.testTag("filter_high_priority_chip")
                    )

                    FilterChip(
                        selected = uiState.selectedFilter == TaskFilter.PINNED_LIVE,
                        onClick = { onSelectFilter(TaskFilter.PINNED_LIVE) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text("${stringResource(R.string.filter_live_pinned)} (${uiState.livePinnedTasks.size})")
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = style.accentPrimary.copy(alpha = 0.22f),
                            selectedLabelColor = style.accentBright
                        ),
                        modifier = Modifier.testTag("filter_pinned_chip")
                    )

                    FilterChip(
                        selected = uiState.selectedFilter == TaskFilter.SCHEDULED,
                        onClick = { onSelectFilter(TaskFilter.SCHEDULED) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = {
                            Text(stringResource(R.string.filter_scheduled))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = style.accentPrimary.copy(alpha = 0.22f),
                            selectedLabelColor = style.accentBright
                        ),
                        modifier = Modifier.testTag("filter_scheduled_chip")
                    )

                    val allCardsMinimized = quickAddMinimized && monthlyBudgetMinimized
                    FilterChip(
                        selected = allCardsMinimized,
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            val next = !allCardsMinimized
                            quickAddMinimized = next
                            monthlyBudgetMinimized = next
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = if (allCardsMinimized) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                                contentDescription = null,
                                tint = if (allCardsMinimized) style.accentBright else ElectricAmber,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text(if (allCardsMinimized) "Expand Cards" else "Minimize") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = style.accentPrimary.copy(alpha = 0.22f),
                            selectedLabelColor = style.accentBright
                        ),
                        modifier = Modifier.testTag("home_toggle_minimize_cards_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = onOpenSpendLedger,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = null,
                                tint = style.accentBright,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Day & Month") },
                        modifier = Modifier.testTag("home_open_spend_ledger_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = onOpenUpiImport,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.UploadFile,
                                contentDescription = null,
                                tint = MintPulse,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("UPI History") },
                        modifier = Modifier.testTag("home_open_upi_import_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = onOpenBackdropPicker,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = null,
                                tint = MintPulse,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Glass & BG") },
                        modifier = Modifier.testTag("quick_open_backdrop_chip")
                    )

                    FilterChip(
                        selected = false,
                        onClick = onOpenSetup,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = style.accentBright,
                                modifier = Modifier.size(15.dp)
                            )
                        },
                        label = { Text("Style") },
                        modifier = Modifier.testTag("quick_open_style_chip")
                    )
                }
            }

            if (tasks.isEmpty()) {
                item(key = "empty_active") {
                    GlossyGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem(
                                fadeInSpec = tween(250),
                                fadeOutSpec = tween(180)
                            )
                            .padding(vertical = 8.dp),
                        accentGlow = style.accentPrimary.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 420.dp)
                                .fillMaxWidth()
                                .align(Alignment.Center)
                                .padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_livepin_1795794451475),
                                contentDescription = stringResource(R.string.cd_empty_illustration),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                                    .clip(RoundedCornerShape(style.cardCornerRadius))
                            )
                            Text(
                                text = stringResource(R.string.empty_active_title),
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = stringResource(R.string.empty_active_subtitle),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = onCreateNew,
                                modifier = Modifier
                                    .height(50.dp)
                                    .testTag("empty_create_reminder_button"),
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = style.accentPrimary,
                                    contentColor = Color.White
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    text = stringResource(R.string.sheet_new_reminder),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "tasks_swipe_hint") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.swipe_hint_tasks),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                            modifier = Modifier.testTag("tasks_swipe_hint_label")
                        )
                        Text(
                            text = "Tap badge for priority",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                        )
                    }
                }

                val showPriorityGroups = uiState.selectedSortMode == TaskSortMode.PRIORITY &&
                    uiState.selectedFilter != TaskFilter.HIGH_PRIORITY

                if (showPriorityGroups) {
                    val groupedOrder = listOf(TaskPriority.HIGH, TaskPriority.MEDIUM, TaskPriority.LOW)
                    groupedOrder.forEach { priorityLevel ->
                        val groupItems = tasks.filter { it.task.priority == priorityLevel }
                        if (groupItems.isNotEmpty()) {
                            item(key = "priority_header_${priorityLevel.name}") {
                                PriorityGroupHeader(
                                    priority = priorityLevel,
                                    count = groupItems.size,
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(200),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    )
                                )
                            }
                            items(groupItems, key = { it.task.id }) { item ->
                                val isExiting = exitingTaskIds.contains(item.task.id)
                                var entered by remember(item.task.id) { mutableStateOf(false) }

                                LaunchedEffect(item.task.id) {
                                    entered = true
                                }

                                AnimatedVisibility(
                                    visible = entered && !isExiting,
                                    enter = fadeIn(animationSpec = tween(220)) +
                                        slideInVertically(
                                            initialOffsetY = { -it / 4 },
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioLowBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) +
                                        expandVertically(
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ),
                                    exit = fadeOut(animationSpec = tween(190)) +
                                        slideOutHorizontally(
                                            targetOffsetX = { it / 2 },
                                            animationSpec = tween(220)
                                        ) +
                                        shrinkVertically(animationSpec = tween(220)),
                                    modifier = Modifier.animateItem(
                                        fadeInSpec = tween(220),
                                        placementSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        ),
                                        fadeOutSpec = tween(190)
                                    )
                                ) {
                                    ReminderTaskCard(
                                        item = item,
                                        isFocusedInCapsule = item.task.id == focusId && item.task.isLivePinned,
                                        nowMillis = uiState.nowMillis,
                                        onClick = { onOpenTask(item) },
                                        onComplete = { completeWithExitAnimation(item.task.id) },
                                        onDelete = { onDeleteTask(item.task.id) },
                                        onTogglePin = { pin -> onTogglePin(item.task.id, pin) },
                                        onFocusInCapsule = { onFocusInCapsule(item.task.id) },
                                        onToggleSubTask = onToggleSubTask,
                                        onCyclePriority = { next -> onUpdateTaskPriority(item.task.id, next) }
                                    )
                                }
                            }
                        }
                    }
                } else {
                    items(tasks, key = { it.task.id }) { item ->
                        val isExiting = exitingTaskIds.contains(item.task.id)
                        var entered by remember(item.task.id) { mutableStateOf(false) }

                        LaunchedEffect(item.task.id) {
                            entered = true
                        }

                        AnimatedVisibility(
                            visible = entered && !isExiting,
                            enter = fadeIn(animationSpec = tween(220)) +
                                slideInVertically(
                                    initialOffsetY = { -it / 4 },
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioLowBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) +
                                expandVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                            exit = fadeOut(animationSpec = tween(190)) +
                                slideOutHorizontally(
                                    targetOffsetX = { it / 2 },
                                    animationSpec = tween(220)
                                ) +
                                shrinkVertically(animationSpec = tween(220)),
                            modifier = Modifier.animateItem(
                                fadeInSpec = tween(220),
                                placementSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                fadeOutSpec = tween(190)
                            )
                        ) {
                            ReminderTaskCard(
                                item = item,
                                isFocusedInCapsule = item.task.id == focusId && item.task.isLivePinned,
                                nowMillis = uiState.nowMillis,
                                onClick = { onOpenTask(item) },
                                onComplete = { completeWithExitAnimation(item.task.id) },
                                onDelete = { onDeleteTask(item.task.id) },
                                onTogglePin = { pin -> onTogglePin(item.task.id, pin) },
                                onFocusInCapsule = { onFocusInCapsule(item.task.id) },
                                onToggleSubTask = onToggleSubTask,
                                onCyclePriority = { next -> onUpdateTaskPriority(item.task.id, next) }
                            )
                        }
                    }
                }
            }

            item(key = "bottom_spacer") {
                Spacer(Modifier.height(104.dp))
            }
        }
    }

    if (showQuickDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = quickDueAtMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showQuickDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPickedDateMillis = datePickerState.selectedDateMillis
                        showQuickDatePicker = false
                        showQuickTimePicker = true
                    }
                ) {
                    Text("Next: Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showQuickTimePicker) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = quickDueAtMillis ?: (System.currentTimeMillis() + 30 * 60_000L)
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showQuickTimePicker = false },
            title = { Text("Select Reminder Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetCal = Calendar.getInstance()
                        pendingPickedDateMillis?.let { utcDate ->
                            val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                            utcCal.timeInMillis = utcDate
                            targetCal.set(
                                utcCal.get(Calendar.YEAR),
                                utcCal.get(Calendar.MONTH),
                                utcCal.get(Calendar.DAY_OF_MONTH)
                            )
                        }
                        targetCal.set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        targetCal.set(Calendar.MINUTE, timePickerState.minute)
                        targetCal.set(Calendar.SECOND, 0)
                        targetCal.set(Calendar.MILLISECOND, 0)
                        quickDueAtMillis = targetCal.timeInMillis
                        showQuickTimePicker = false
                    }
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQuickTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun PriorityGroupHeader(
    priority: TaskPriority,
    count: Int,
    modifier: Modifier = Modifier
) {
    val (accentColor, icon, titleRes) = when (priority) {
        TaskPriority.HIGH -> Triple(
            SignalCrimsonBright,
            Icons.Rounded.KeyboardDoubleArrowUp,
            R.string.priority_group_high
        )
        TaskPriority.MEDIUM -> Triple(
            ElectricAmber,
            Icons.Rounded.DragHandle,
            R.string.priority_group_medium
        )
        TaskPriority.LOW -> Triple(
            MintPulse,
            Icons.Rounded.KeyboardArrowDown,
            R.string.priority_group_low
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp, bottom = 2.dp, start = 2.dp, end = 2.dp)
            .testTag("priority_group_header_${priority.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = accentColor.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.40f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = stringResource(titleRes),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = "• $count",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = accentColor.copy(alpha = 0.85f)
                )
            }
        }
        Box(
            modifier = Modifier
                .weight(1f)
                .height(1.dp)
                .background(accentColor.copy(alpha = 0.22f))
        )
    }
}
