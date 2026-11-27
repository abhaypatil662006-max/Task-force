package com.example.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.TaskWithSubTasks
import com.example.ui.components.TaskEditorSheet
import com.example.ui.screens.DoneArchiveScreen
import com.example.ui.screens.LiveSetupScreen
import com.example.ui.screens.LiveTasksScreen
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePinApp(
    viewModel: LivePinViewModel
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.LIVE) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskWithSubTasks?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.refreshDiagnostics(context)
        scope.launch {
            snackbarHostState.showSnackbar(
                if (granted) {
                    "Live notifications enabled — pinned tasks stay locked until completed."
                } else {
                    "Notification permission is needed to pin reminders to your status bar."
                }
            )
        }
    }

    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            viewModel.refreshDiagnostics(context)
        }
    }

    // Refresh Android 16/17 Live Updates & OnePlus battery/alarm readiness whenever returning from Settings
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDiagnostics(context)
    }

    // Request notification permission once on initial launch if not yet granted on Android 13–17
    LaunchedEffect(Unit) {
        viewModel.refreshDiagnostics(context)
        val status = com.example.livealert.LiveDiagnostics.inspect(context)
        if (!status.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    // Predictive Back support for secondary tabs
    BackHandler(enabled = currentTab != AppTab.LIVE) {
        currentTab = AppTab.LIVE
    }

    // Android 16 & 17 Adaptive Layout: NavigationRail on medium/expanded screens (sw >= 600dp), NavigationBar on phones
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Row(modifier = Modifier.fillMaxSize()) {
            if (useNavigationRail) {
                NavigationRail(
                    containerColor = MaterialTheme.colorScheme.surface,
                    modifier = Modifier.fillMaxHeight()
                ) {
                    Spacer(Modifier.size(16.dp))
                    NavigationRailItem(
                        selected = currentTab == AppTab.LIVE,
                        onClick = { currentTab = AppTab.LIVE },
                        icon = {
                            LiveTabIcon(
                                selected = currentTab == AppTab.LIVE,
                                pinnedCount = uiState.livePinnedTasks.size
                            )
                        },
                        label = { Text(stringResource(R.string.nav_live)) },
                        modifier = Modifier.testTag("nav_live_tab")
                    )
                    NavigationRailItem(
                        selected = currentTab == AppTab.DONE,
                        onClick = { currentTab = AppTab.DONE },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == AppTab.DONE) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                contentDescription = stringResource(R.string.nav_done)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_done)) },
                        modifier = Modifier.testTag("nav_done_tab")
                    )
                    NavigationRailItem(
                        selected = currentTab == AppTab.SETUP,
                        onClick = { currentTab = AppTab.SETUP },
                        icon = {
                            Icon(
                                imageVector = if (currentTab == AppTab.SETUP) Icons.Rounded.Tune else Icons.Outlined.Tune,
                                contentDescription = stringResource(R.string.nav_setup)
                            )
                        },
                        label = { Text(stringResource(R.string.nav_setup)) },
                        modifier = Modifier.testTag("nav_setup_tab")
                    )
                }
            }

            Scaffold(
                modifier = Modifier.weight(1f),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (uiState.livePinnedTasks.isNotEmpty()) SignalCrimsonBright
                                            else MintPulse
                                        )
                                )
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.headlineMedium
                                )
                            }
                        },
                        actions = {
                            val badgeText = if (uiState.livePinnedTasks.isNotEmpty()) {
                                "${uiState.livePinnedTasks.size} LIVE"
                            } else {
                                "READY"
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (uiState.livePinnedTasks.isNotEmpty()) SignalCrimsonBright else MintPulse,
                                modifier = Modifier.padding(end = 16.dp)
                            )
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 0.dp,
                            modifier = Modifier.navigationBarsPadding()
                        ) {
                            NavigationBarItem(
                                selected = currentTab == AppTab.LIVE,
                                onClick = { currentTab = AppTab.LIVE },
                                icon = {
                                    LiveTabIcon(
                                        selected = currentTab == AppTab.LIVE,
                                        pinnedCount = uiState.livePinnedTasks.size
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_live)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCrimsonBright,
                                    selectedTextColor = SignalCrimsonBright,
                                    indicatorColor = SignalCrimson.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_live_tab")
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.DONE,
                                onClick = { currentTab = AppTab.DONE },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.DONE) Icons.Rounded.CheckCircle else Icons.Outlined.CheckCircle,
                                        contentDescription = stringResource(R.string.nav_done)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_done)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MintPulse,
                                    selectedTextColor = MintPulse,
                                    indicatorColor = MintPulse.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_done_tab")
                            )
                            NavigationBarItem(
                                selected = currentTab == AppTab.SETUP,
                                onClick = { currentTab = AppTab.SETUP },
                                icon = {
                                    Icon(
                                        imageVector = if (currentTab == AppTab.SETUP) Icons.Rounded.Tune else Icons.Outlined.Tune,
                                        contentDescription = stringResource(R.string.nav_setup)
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_setup)) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = SignalCrimsonBright,
                                    selectedTextColor = SignalCrimsonBright,
                                    indicatorColor = SignalCrimson.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.testTag("nav_setup_tab")
                            )
                        }
                    }
                },
                floatingActionButton = {
                    if (currentTab == AppTab.LIVE) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingTask = null
                                showEditorSheet = true
                            },
                            containerColor = SignalCrimson,
                            contentColor = Color.White,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier.testTag("add_reminder_fab"),
                            icon = {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_add_reminder)
                                )
                            },
                            text = {
                                Text(
                                    text = stringResource(R.string.action_create_and_pin),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        )
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(
                        modifier = Modifier
                            .widthIn(max = 760.dp)
                            .fillMaxSize()
                    ) {
                        when (currentTab) {
                            AppTab.LIVE -> LiveTasksScreen(
                                uiState = uiState,
                                onSelectFilter = viewModel::selectFilter,
                                onCreateNew = {
                                    editingTask = null
                                    showEditorSheet = true
                                },
                                onOpenTask = { item ->
                                    editingTask = item
                                    showEditorSheet = true
                                },
                                onCompleteTask = { id ->
                                    viewModel.completeTask(id)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Marked completed & cleared from live bar")
                                    }
                                },
                                onTogglePin = { id, pin ->
                                    viewModel.toggleLivePin(id, pin)
                                    if (pin && uiState.capabilities?.notificationsGranted == false) {
                                        requestNotificationPermission()
                                    }
                                },
                                onFocusInCapsule = viewModel::focusTaskInCapsule,
                                onCycleNext = viewModel::cycleNextLiveFocus,
                                onSnoozeTask = { id ->
                                    viewModel.snoozeTask(id, 10)
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Live countdown extended by 10 minutes")
                                    }
                                },
                                onToggleSubTask = viewModel::toggleSubTask,
                                onOpenSetup = { currentTab = AppTab.SETUP },
                                onRequestNotificationPermission = requestNotificationPermission
                            )

                            AppTab.DONE -> DoneArchiveScreen(
                                completedTasks = uiState.completedTasks,
                                onRestoreTaskLive = { id ->
                                    viewModel.restoreTask(id, pinLive = true)
                                    currentTab = AppTab.LIVE
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Reminder re-pinned to live status bar")
                                    }
                                },
                                onDeleteTask = viewModel::deleteTask,
                                onClearAllCompleted = viewModel::clearCompletedTasks
                            )

                            AppTab.SETUP -> LiveSetupScreen(
                                settings = uiState.settings,
                                capabilities = uiState.capabilities,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onToggleSwipeGuard = viewModel::setSwipeGuardEnabled,
                                onToggleIndividualPins = viewModel::setPinEachTaskSeparately,
                                onToggleChronometer = viewModel::setShowChronometerInPill,
                                onToggleVibrate = viewModel::setVibrateOnTrigger,
                                onTestLiveAlert = {
                                    viewModel.triggerTestLiveAlert()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("Live Alert pinned! Check your OnePlus status bar pill.")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showEditorSheet) {
        TaskEditorSheet(
            editingTask = editingTask,
            onDismiss = {
                showEditorSheet = false
                editingTask = null
            },
            onSave = { existingId, title, notes, category, priority, dueAtMillis, isLivePinned, subTasks ->
                viewModel.saveTask(
                    existingId = existingId,
                    title = title,
                    notes = notes,
                    category = category,
                    priority = priority,
                    dueAtMillis = dueAtMillis,
                    isLivePinned = isLivePinned,
                    subTasks = subTasks
                )
                if (isLivePinned && uiState.capabilities?.notificationsGranted == false) {
                    requestNotificationPermission()
                }
            },
            onDelete = { taskId ->
                viewModel.deleteTask(taskId)
            }
        )
    }
}

@Composable
private fun LiveTabIcon(
    selected: Boolean,
    pinnedCount: Int
) {
    BadgedBox(
        badge = {
            if (pinnedCount > 0) {
                Badge(
                    containerColor = SignalCrimson,
                    contentColor = Color.White
                ) {
                    Text(pinnedCount.toString())
                }
            }
        }
    ) {
        Icon(
            imageVector = if (selected) Icons.Rounded.NotificationsActive else Icons.Outlined.NotificationsActive,
            contentDescription = stringResource(R.string.nav_live)
        )
    }
}
