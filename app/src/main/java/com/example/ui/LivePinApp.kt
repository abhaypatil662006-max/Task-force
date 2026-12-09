package com.example.ui

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.LivePinApplication
import com.example.R
import com.example.budget.UpiStatementParseOutcome
import com.example.capsule.CapsuleNavigationTarget
import com.example.capsule.CountdownTimerReminderProvider
import com.example.data.ExpenseEntryEntity
import com.example.data.TaskWithSubTasks
import com.example.data.formatMoney
import com.example.ui.components.AmbientAuroraBackdrop
import com.example.ui.components.BackdropPickerSheet
import com.example.ui.components.DynamicCameraCapsule
import com.example.ui.components.ExpenseEditorSheet
import android.net.Uri
import com.example.ui.components.FloatingGlossNavBar
import com.example.ui.components.FocusTimerSheet
import com.example.ui.components.GlossNavItem
import com.example.ui.components.PdfPasswordUnlockDialog
import com.example.ui.components.TaskEditorSheet
import com.example.ui.components.UpiHistoryReviewSheet
import com.example.ui.components.springPressScale
import com.example.ui.screens.DailyMoneyScreen
import com.example.ui.screens.DoneArchiveScreen
import com.example.ui.screens.LiveSetupScreen
import com.example.ui.screens.LiveTasksScreen
import com.example.ui.screens.SpendLedgerScreen
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.LivePinTheme
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimsonBright
import com.example.widget.LiveCapsuleWidgetProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LivePinApp(
    viewModel: LivePinViewModel,
    openQuickAddTrigger: Int = 0,
    openMoneyTabTrigger: Int = 0
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LivePinTheme(settings = uiState.settings) {
        LivePinAppContent(
            uiState = uiState,
            viewModel = viewModel,
            openQuickAddTrigger = openQuickAddTrigger,
            openMoneyTabTrigger = openMoneyTabTrigger
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LivePinAppContent(
    uiState: LivePinUiState,
    viewModel: LivePinViewModel,
    openQuickAddTrigger: Int,
    openMoneyTabTrigger: Int
) {
    val context = LocalContext.current
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var currentTab by rememberSaveable { mutableStateOf(AppTab.LIVE) }
    var navBarMinimized by rememberSaveable { mutableStateOf(false) }
    var showEditorSheet by remember { mutableStateOf(false) }
    var showBackdropSheet by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskWithSubTasks?>(null) }
    var pendingUpiOutcome by remember { mutableStateOf<UpiStatementParseOutcome?>(null) }
    var passwordPromptUri by remember { mutableStateOf<Uri?>(null) }
    var passwordPromptFileName by remember { mutableStateOf("") }
    var passwordPromptError by remember { mutableStateOf<String?>(null) }
    var ledgerFocusDayKey by remember { mutableStateOf<String?>(null) }
    var showExpenseEditor by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<ExpenseEntryEntity?>(null) }
    var addingExpenseDate by remember { mutableStateOf<Triple<Int, Int, Int>?>(null) }
    var showFocusTimerSheet by remember { mutableStateOf(false) }

    val app = remember(context) { context.applicationContext as LivePinApplication }
    val timerState by app.countdownTimerProvider.timerState.collectAsStateWithLifecycle()

    val readClipboardText: () -> String? = {
        runCatching {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()
        }.getOrNull()
    }

    val handleStatementAutoImport: (Uri, String) -> Unit = { uri, password ->
        viewModel.autoImportUpiStatementUri(uri, password) { outcome, imported ->
            when {
                outcome.isPasswordProtectedPdf -> {
                    passwordPromptUri = uri
                    passwordPromptFileName = outcome.sourceName
                    passwordPromptError = if (password.isNotBlank()) outcome.errorMessage else null
                }
                imported != null -> {
                    passwordPromptUri = null
                    passwordPromptError = null
                    val currency = uiState.dailySpendSummary.currencySymbol
                    val sourceTag = outcome.transactions.firstOrNull()?.sourceLabel ?: "UPI"
                    val msg = when {
                        imported.logged.isNotEmpty() && imported.skippedDuplicates > 0 -> {
                            val total = imported.logged.sumOf { it.amount }
                            "Auto-logged ${imported.logged.size} $sourceTag spends (${formatMoney(total, currency)}), ${imported.skippedDuplicates} already logged"
                        }
                        imported.logged.isNotEmpty() -> {
                            val total = imported.logged.sumOf { it.amount }
                            "Auto-logged ${imported.logged.size} $sourceTag spends (${formatMoney(total, currency)})"
                        }
                        imported.skippedDuplicates > 0 -> {
                            "All ${imported.skippedDuplicates} spends from ${outcome.sourceName} were already logged"
                        }
                        else -> "No new outgoing spends found in ${outcome.sourceName}"
                    }
                    scope.launch {
                        snackbarHostState.currentSnackbarData?.dismiss()
                        val action = snackbarHostState.showSnackbar(
                            message = msg,
                            actionLabel = if (imported.logged.isNotEmpty()) "Ledger" else null,
                            duration = SnackbarDuration.Long
                        )
                        if (action == SnackbarResult.ActionPerformed) {
                            currentTab = AppTab.LEDGER
                        }
                    }
                }
                else -> {
                    passwordPromptUri = null
                    passwordPromptError = null
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            message = outcome.errorMessage
                                ?: "No outgoing UPI spends found in that statement.",
                            duration = SnackbarDuration.Long
                        )
                    }
                }
            }
        }
    }

    val upiStatementPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            handleStatementAutoImport(uri, "")
        }
    }

    val launchUpiStatementPicker: () -> Unit = {
        upiStatementPickerLauncher.launch(
            arrayOf(
                "application/pdf",
                "application/x-pdf",
                "text/csv",
                "text/comma-separated-values",
                "text/plain",
                "application/vnd.ms-excel",
                "application/octet-stream"
            )
        )
    }

    val backdropPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.setCustomBackdropPhoto(uri) { ok ->
                scope.launch {
                    snackbarHostState.showSnackbar(
                        if (ok) "Custom background applied" else "Unable to load selected image"
                    )
                }
            }
        }
    }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToUri(uri) { result ->
                scope.launch { snackbarHostState.showSnackbar(result.summary) }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackupFromUri(uri) { result ->
                scope.launch { snackbarHostState.showSnackbar(result.summary) }
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportExpensesCsvToUri(uri) { result ->
                scope.launch { snackbarHostState.showSnackbar(result.summary) }
            }
        }
    }

    val launchExportJsonBackup: () -> Unit = {
        val dateTag = com.example.data.todayDayKey()
        exportBackupLauncher.launch("LivePin-Backup-$dateTag.json")
    }
    val launchRestoreJsonBackup: () -> Unit = {
        restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
    }
    val launchExportCsvLedger: () -> Unit = {
        val dateTag = com.example.data.todayDayKey()
        exportCsvLauncher.launch("LivePin-Expenses-$dateTag.csv")
    }

    val launchBackdropPhotoPicker: () -> Unit = {
        backdropPhotoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(openQuickAddTrigger) {
        if (openQuickAddTrigger > 0) {
            currentTab = AppTab.LIVE
            editingTask = null
            showEditorSheet = true
        }
    }

    LaunchedEffect(openMoneyTabTrigger) {
        if (openMoneyTabTrigger > 0) {
            currentTab = AppTab.MONEY
        }
    }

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

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshDiagnostics(context)
        scope.launch {
            delay(250L)
            val clipText = readClipboardText()
            viewModel.checkClipboardForTransaction(
                clipboardText = clipText,
                autoTrackEnabled = uiState.settings.autoTrackTransactionMessages
            ) { result ->
                val currency = uiState.dailySpendSummary.currencySymbol
                val msg = if (result.logged.size == 1) {
                    val item = result.logged.first()
                    "Auto-logged ${formatMoney(item.amount, currency)} (${item.merchant})"
                } else {
                    val total = result.logged.sumOf { it.amount }
                    "Auto-logged ${result.logged.size} spends (${formatMoney(total, currency)})"
                }
                scope.launch { snackbarHostState.showSnackbar(msg) }
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshDiagnostics(context)
        val status = com.example.livealert.LiveDiagnostics.inspect(context)
        if (!status.notificationsGranted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    BackHandler(enabled = currentTab != AppTab.LIVE) {
        currentTab = AppTab.LIVE
    }

    val hasOverdue = uiState.activeTasks.any { it.timeProgress(uiState.nowMillis)?.isOverdue == true } ||
        uiState.monthlySpendSummary.isOverBudget ||
        uiState.dailySpendSummary.isOverBudget
    val navItems = listOf(
        GlossNavItem(
            label = stringResource(R.string.nav_live),
            selectedIcon = Icons.Rounded.NotificationsActive,
            unselectedIcon = Icons.Outlined.NotificationsActive,
            activeColor = style.accentBright,
            badgeCount = uiState.livePinnedTasks.size,
            testTag = "nav_live_tab"
        ),
        GlossNavItem(
            label = stringResource(R.string.nav_money),
            selectedIcon = Icons.Rounded.AccountBalanceWallet,
            unselectedIcon = Icons.Outlined.AccountBalanceWallet,
            activeColor = if (uiState.monthlySpendSummary.isOverBudget) SignalCrimsonBright else MintPulse,
            badgeCount = if (uiState.monthlySpendSummary.isOverBudget) 1 else 0,
            testTag = "nav_money_tab"
        ),
        GlossNavItem(
            label = stringResource(R.string.nav_ledger),
            selectedIcon = Icons.Rounded.CalendarMonth,
            unselectedIcon = Icons.Outlined.CalendarMonth,
            activeColor = ElectricAmber,
            testTag = "nav_ledger_tab"
        ),
        GlossNavItem(
            label = stringResource(R.string.nav_done),
            selectedIcon = Icons.Rounded.CheckCircle,
            unselectedIcon = Icons.Outlined.CheckCircle,
            activeColor = MintPulse,
            testTag = "nav_done_tab"
        ),
        GlossNavItem(
            label = stringResource(R.string.nav_setup),
            selectedIcon = Icons.Rounded.Tune,
            unselectedIcon = Icons.Outlined.Tune,
            activeColor = style.accentBright,
            testTag = "nav_setup_tab"
        )
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Living glossy ambient aurora backdrop behind all screens
        AmbientAuroraBackdrop(
            hasOverdue = hasOverdue,
            hasActiveLive = uiState.livePinnedTasks.isNotEmpty(),
            isDoneTab = currentTab == AppTab.DONE
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useNavigationRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.size(16.dp))
                        NavigationRailItem(
                            selected = currentTab == AppTab.LIVE,
                            onClick = { currentTab = AppTab.LIVE },
                            icon = {
                                LiveTabIcon(
                                    selected = currentTab == AppTab.LIVE,
                                    pinnedCount = uiState.livePinnedTasks.size,
                                    badgeColor = style.accentPrimary
                                )
                            },
                            label = { Text(stringResource(R.string.nav_live)) },
                            modifier = Modifier.testTag("nav_live_tab")
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.MONEY,
                            onClick = { currentTab = AppTab.MONEY },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.MONEY) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet,
                                    contentDescription = stringResource(R.string.nav_money)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_money)) },
                            modifier = Modifier.testTag("nav_money_tab")
                        )
                        NavigationRailItem(
                            selected = currentTab == AppTab.LEDGER,
                            onClick = { currentTab = AppTab.LEDGER },
                            icon = {
                                Icon(
                                    imageVector = if (currentTab == AppTab.LEDGER) Icons.Rounded.CalendarMonth else Icons.Outlined.CalendarMonth,
                                    contentDescription = stringResource(R.string.nav_ledger)
                                )
                            },
                            label = { Text(stringResource(R.string.nav_ledger)) },
                            modifier = Modifier.testTag("nav_ledger_tab")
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
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        DynamicCameraCapsule(
                            capsuleSnapshot = uiState.capsuleSnapshot,
                            nowMillis = uiState.nowMillis,
                            capabilities = uiState.capabilities,
                            onDispatchAction = { action ->
                                viewModel.dispatchCapsuleAction(action)
                            },
                            onSelectProvider = viewModel::selectCapsuleProvider,
                            onQuickAddAppReminder = { title, sourceApp, dueAtMillis, priority ->
                                viewModel.quickAddTask(
                                    title = title,
                                    pinLive = true,
                                    dueAtMillis = dueAtMillis,
                                    priority = priority,
                                    sourceApp = sourceApp
                                )
                                scope.launch {
                                    val prefix = if (sourceApp.isNotBlank()) "[$sourceApp] " else ""
                                    snackbarHostState.showSnackbar("Pinned $prefix$title to Live Capsule")
                                }
                                if (uiState.capabilities?.notificationsGranted == false) {
                                    requestNotificationPermission()
                                }
                            },
                            onSelectCapsuleRightStyle = viewModel::setCapsuleRightStyle,
                            onOpenTarget = { target ->
                                when (target) {
                                    CapsuleNavigationTarget.MAIN -> currentTab = AppTab.LIVE
                                    CapsuleNavigationTarget.MONEY -> currentTab = AppTab.MONEY
                                    CapsuleNavigationTarget.SETUP -> currentTab = AppTab.SETUP
                                    CapsuleNavigationTarget.QUICK_ADD_REMINDER -> {
                                        currentTab = AppTab.LIVE
                                        editingTask = null
                                        showEditorSheet = true
                                    }
                                }
                            },
                            onRequestNotificationPermission = requestNotificationPermission
                        )
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            FloatingGlossNavBar(
                                items = navItems,
                                selectedIndex = currentTab.ordinal,
                                onSelect = { idx ->
                                    currentTab = AppTab.entries[idx]
                                },
                                minimized = navBarMinimized,
                                onToggleMinimized = { navBarMinimized = !navBarMinimized }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (currentTab == AppTab.LIVE) {
                            val fabInteraction = remember { MutableInteractionSource() }
                            ExtendedFloatingActionButton(
                                onClick = {
                                    if (style.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    editingTask = null
                                    showEditorSheet = true
                                },
                                interactionSource = fabInteraction,
                                containerColor = style.accentPrimary,
                                contentColor = Color.White,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .springPressScale(interactionSource = fabInteraction)
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        ambientColor = style.accentPrimary,
                                        spotColor = style.accentBright
                                    )
                                    .testTag("add_reminder_fab"),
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
                        } else if (currentTab == AppTab.LEDGER) {
                            val fabInteraction = remember { MutableInteractionSource() }
                            ExtendedFloatingActionButton(
                                onClick = {
                                    if (style.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                    editingExpense = null
                                    addingExpenseDate = null
                                    showExpenseEditor = true
                                },
                                interactionSource = fabInteraction,
                                containerColor = style.accentPrimary,
                                contentColor = Color.White,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .springPressScale(interactionSource = fabInteraction)
                                    .shadow(
                                        elevation = 14.dp,
                                        shape = RoundedCornerShape(20.dp),
                                        ambientColor = style.accentPrimary,
                                        spotColor = style.accentBright
                                    )
                                    .testTag("ledger_add_spend_fab"),
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = stringResource(R.string.ledger_add_spend_title)
                                    )
                                },
                                text = {
                                    Text(
                                        text = "Add Spend",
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
                            AnimatedContent(
                                targetState = currentTab,
                                transitionSpec = {
                                    val direction = if (targetState.ordinal >= initialState.ordinal) 1 else -1
                                    (fadeIn(tween(220)) +
                                        slideInHorizontally(
                                            initialOffsetX = { it / 8 * direction },
                                            animationSpec = spring(
                                                dampingRatio = Spring.DampingRatioNoBouncy,
                                                stiffness = Spring.StiffnessMediumLow
                                            )
                                        ) +
                                        scaleIn(initialScale = 0.98f, animationSpec = tween(220))) togetherWith
                                        (fadeOut(tween(150)) +
                                            slideOutHorizontally(
                                                targetOffsetX = { -it / 10 * direction },
                                                animationSpec = tween(160)
                                            ))
                                },
                                label = "tab_fluid_transition"
                            ) { tab ->
                                when (tab) {
                                    AppTab.LIVE -> LiveTasksScreen(
                                        uiState = uiState,
                                        onSelectFilter = viewModel::selectFilter,
                                        onSelectSortMode = viewModel::selectSortMode,
                                        onUpdateTaskPriority = { id, nextPriority ->
                                            viewModel.updateTaskPriority(id, nextPriority)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar(
                                                    message = "Priority set to ${nextPriority.label}",
                                                    duration = SnackbarDuration.Short
                                                )
                                            }
                                        },
                                        onQuickAddTask = { title, pinLive, dueAtMillis, priority ->
                                            viewModel.quickAddTask(title, pinLive, dueAtMillis, priority)
                                            if (pinLive && uiState.capabilities?.notificationsGranted == false) {
                                                requestNotificationPermission()
                                            }
                                        },
                                        onCreateNew = {
                                            editingTask = null
                                            showEditorSheet = true
                                        },
                                        onOpenTask = { item ->
                                            editingTask = item
                                            showEditorSheet = true
                                        },
                                        onCompleteTask = { id ->
                                            val snapshot = uiState.activeTasks.firstOrNull { it.task.id == id }
                                            viewModel.completeTask(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Marked completed & cleared from live bar",
                                                    actionLabel = context.getString(R.string.action_undo),
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed) {
                                                    viewModel.restoreTask(id, pinLive = snapshot?.task?.isLivePinned ?: true)
                                                }
                                            }
                                        },
                                        onDeleteTask = { id ->
                                            val snapshot = uiState.activeTasks.firstOrNull { it.task.id == id }
                                            viewModel.deleteTask(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Reminder deleted",
                                                    actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                                                    viewModel.restoreDeletedTask(snapshot)
                                                }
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
                                            val mins = uiState.settings.defaultSnoozeMinutes
                                            viewModel.snoozeTask(id, mins)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Live countdown extended by $mins minutes")
                                            }
                                        },
                                        onToggleSubTask = viewModel::toggleSubTask,
                                        onOpenMoneyTab = { currentTab = AppTab.MONEY },
                                        onOpenUpiImport = launchUpiStatementPicker,
                                        onOpenSpendLedger = {
                                            ledgerFocusDayKey = null
                                            currentTab = AppTab.LEDGER
                                        },
                                        onQuickLogExpense = { amt, label ->
                                            viewModel.addExpense(amt, label)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Logged ${uiState.dailySpendSummary.currencySymbol}${amt.toInt()}")
                                            }
                                        },
                                        onUpdateMonthlyBudget = { amount ->
                                            viewModel.setMonthlyBudget(amount)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (amount <= 0.0) {
                                                        "Monthly budget reset to Auto (Daily × Days)"
                                                    } else {
                                                        "Monthly budget updated"
                                                    }
                                                )
                                            }
                                        },
                                        onOpenBackdropPicker = { showBackdropSheet = true },
                                        onOpenSetup = { currentTab = AppTab.SETUP },
                                        onRequestNotificationPermission = requestNotificationPermission,
                                        onOpenFocusTimer = { showFocusTimerSheet = true }
                                    )

                                    AppTab.MONEY -> DailyMoneyScreen(
                                        summary = uiState.dailySpendSummary,
                                        monthlySummary = uiState.monthlySpendSummary,
                                        peopleDuesSummary = uiState.peopleDuesSummary,
                                        pinDailyBudgetLive = uiState.settings.pinDailyBudgetLive,
                                        autoTrackTransactionMessages = uiState.settings.autoTrackTransactionMessages,
                                        onAddExpense = { amount, title, category, paidTo ->
                                            viewModel.addExpense(
                                                amount = amount,
                                                title = title,
                                                category = category,
                                                paidTo = paidTo
                                            )
                                        },
                                        onEditExpense = { entry ->
                                            editingExpense = entry
                                            addingExpenseDate = null
                                            showExpenseEditor = true
                                        },
                                        onDeleteExpense = { id ->
                                            val snapshot = uiState.allExpenses.firstOrNull { it.id == id }
                                                ?: uiState.monthlySpendSummary.monthEntries.firstOrNull { it.id == id }
                                                ?: uiState.dailySpendSummary.todayEntries.firstOrNull { it.id == id }
                                            viewModel.deleteExpense(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Expense deleted",
                                                    actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                                                    viewModel.restoreExpense(snapshot)
                                                }
                                            }
                                        },
                                        onOpenSpendLedger = { dayKey ->
                                            ledgerFocusDayKey = dayKey
                                            currentTab = AppTab.LEDGER
                                        },
                                        onClearToday = {
                                            viewModel.clearTodayExpenses()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Today's spending log reset")
                                            }
                                        },
                                        onUpdateBudget = { amount, symbol ->
                                            viewModel.setDailyBudget(amount, symbol)
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Spend limit updated")
                                            }
                                        },
                                        onUpdateMonthlyBudget = { amount ->
                                            viewModel.setMonthlyBudget(amount)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (amount > 0.0) "Monthly spend limit updated" else "Switched to daily spend limit"
                                                )
                                            }
                                        },
                                        onTogglePinBudgetLive = viewModel::setPinDailyBudgetLive,
                                        onToggleAutoTrackTransactions = viewModel::setAutoTrackTransactionMessages,
                                        onPickUpiStatementFile = launchUpiStatementPicker,
                                        onImportTransactionMessages = { rawBlock, onResult ->
                                            viewModel.importTransactionMessages(rawBlock) { result ->
                                                onResult(result)
                                                if (result.logged.isNotEmpty()) {
                                                    val currency = uiState.dailySpendSummary.currencySymbol
                                                    val msg = if (result.logged.size == 1) {
                                                        val first = result.logged.first()
                                                        "Auto-logged ${formatMoney(first.amount, currency)} (${first.merchant})"
                                                    } else {
                                                        val total = result.logged.sumOf { it.amount }
                                                        "Auto-logged ${result.logged.size} spends (${formatMoney(total, currency)})"
                                                    }
                                                    scope.launch { snackbarHostState.showSnackbar(msg) }
                                                }
                                            }
                                        },
                                        onReadClipboardTransaction = {
                                            val clip = readClipboardText()?.trim().orEmpty()
                                            if (clip.isBlank()) {
                                                scope.launch {
                                                    snackbarHostState.showSnackbar("Clipboard is empty — copy a bank SMS or UPI alert first.")
                                                }
                                            } else {
                                                viewModel.importTransactionMessages(clip) { result ->
                                                    val currency = uiState.dailySpendSummary.currencySymbol
                                                    val feedback = when {
                                                        result.logged.size == 1 -> {
                                                            val first = result.logged.first()
                                                            "Logged ${formatMoney(first.amount, currency)} (${first.merchant})"
                                                        }
                                                        result.logged.size > 1 -> {
                                                            val total = result.logged.sumOf { it.amount }
                                                            "Logged ${result.logged.size} spends (${formatMoney(total, currency)})"
                                                        }
                                                        result.skippedDuplicates > 0 -> {
                                                            "Already logged today (${result.skippedDuplicates} duplicate skipped)."
                                                        }
                                                        else -> {
                                                            "No debit transaction found in clipboard."
                                                        }
                                                    }
                                                    scope.launch { snackbarHostState.showSnackbar(feedback) }
                                                }
                                            }
                                        },
                                        onAddPersonDue = { name, amount, note, alsoLogToday ->
                                            viewModel.addPersonDue(name, amount, note, alsoLogToday)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Added ${formatMoney(amount, uiState.dailySpendSummary.currencySymbol)} to take from $name"
                                                )
                                            }
                                        },
                                        onRecordPersonPayment = { id, receivedDelta ->
                                            viewModel.recordPersonPayment(id, receivedDelta)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Recorded ${formatMoney(receivedDelta, uiState.dailySpendSummary.currencySymbol)} taken back"
                                                )
                                            }
                                        },
                                        onAddMoreSpentOnPerson = { id, amount, note, alsoLogToday ->
                                            viewModel.addMoreSpentOnPerson(id, amount, note, alsoLogToday)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    "Added ${formatMoney(amount, uiState.dailySpendSummary.currencySymbol)} spent"
                                                )
                                            }
                                        },
                                        onSettlePersonDue = { id ->
                                            val snapshot = uiState.peopleDuesSummary.entries.firstOrNull { it.id == id }
                                            viewModel.settlePersonDue(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Marked as fully settled",
                                                    actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                                                    viewModel.restorePersonDue(snapshot)
                                                }
                                            }
                                        },
                                        onDeletePersonDue = { id ->
                                            val snapshot = uiState.peopleDuesSummary.entries.firstOrNull { it.id == id }
                                            viewModel.deletePersonDue(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Person entry deleted",
                                                    actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                                                    viewModel.restorePersonDue(snapshot)
                                                }
                                            }
                                        },
                                        onClearSettledPersonDues = {
                                            viewModel.clearSettledPersonDues()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Cleared settled entries")
                                            }
                                        },
                                        categoryBudgets = uiState.settings.categoryBudgets,
                                        onSetCategoryBudget = { cat, cap ->
                                            viewModel.setCategoryBudget(cat, cap)
                                            scope.launch {
                                                val msg = if (cap > 0.0) {
                                                    "${cat.label} cap set to ${formatMoney(cap, uiState.dailySpendSummary.currencySymbol)}/mo"
                                                } else {
                                                    "${cat.label} monthly cap cleared"
                                                }
                                                snackbarHostState.showSnackbar(msg)
                                            }
                                        }
                                    )

                                    AppTab.LEDGER -> SpendLedgerScreen(
                                        allExpenses = uiState.allExpenses,
                                        currencySymbol = uiState.dailySpendSummary.currencySymbol,
                                        focusDayKey = ledgerFocusDayKey,
                                        onClearFocusDayKey = { ledgerFocusDayKey = null },
                                        onEditExpense = { entry ->
                                            editingExpense = entry
                                            addingExpenseDate = null
                                            showExpenseEditor = true
                                        },
                                        onAddSpendForDate = { year, month, day ->
                                            editingExpense = null
                                            addingExpenseDate = Triple(year, month, day)
                                            showExpenseEditor = true
                                        },
                                        onDeleteExpense = { id ->
                                            val snapshot = uiState.allExpenses.firstOrNull { it.id == id }
                                            viewModel.deleteExpense(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Expense deleted",
                                                    actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                                                    viewModel.restoreExpense(snapshot)
                                                }
                                            }
                                        },
                                        onExportCsvLedger = launchExportCsvLedger
                                    )

                                    AppTab.DONE -> DoneArchiveScreen(
                                        completedTasks = uiState.completedTasks,
                                        weeklyProductivitySummary = uiState.weeklyProductivitySummary,
                                        onRestoreTaskLive = { id ->
                                            viewModel.restoreTask(id, pinLive = true)
                                            currentTab = AppTab.LIVE
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                snackbarHostState.showSnackbar("Reminder re-pinned to live status bar")
                                            }
                                        },
                                        onDeleteTask = { id ->
                                            val snapshot = uiState.completedTasks.firstOrNull { it.task.id == id }
                                            viewModel.deleteTask(id)
                                            scope.launch {
                                                snackbarHostState.currentSnackbarData?.dismiss()
                                                val result = snackbarHostState.showSnackbar(
                                                    message = "Completed reminder deleted",
                                                    actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                                                    duration = SnackbarDuration.Short
                                                )
                                                if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                                                    viewModel.restoreDeletedTask(snapshot)
                                                }
                                            }
                                        },
                                        onClearAllCompleted = viewModel::clearCompletedTasks
                                    )

                                    AppTab.SETUP -> LiveSetupScreen(
                                        settings = uiState.settings,
                                        capabilities = uiState.capabilities,
                                        onRequestNotificationPermission = requestNotificationPermission,
                                        onToggleSwipeGuard = viewModel::setSwipeGuardEnabled,
                                        onToggleFloatingOverlay = viewModel::setFloatingIslandOverlayEnabled,
                                        onTogglePinDailyBudgetLive = viewModel::setPinDailyBudgetLive,
                                        onToggleAutoTrackTransactions = viewModel::setAutoTrackTransactionMessages,
                                        onToggleKeepPinnedWhenEmpty = viewModel::setKeepPinnedWhenEmpty,
                                        onToggleIndividualPins = viewModel::setPinEachTaskSeparately,
                                        onToggleChronometer = viewModel::setShowChronometerInPill,
                                        onToggleVibrate = viewModel::setVibrateOnTrigger,
                                        onSelectThemeMode = viewModel::setThemeMode,
                                        onSelectAccentPreset = viewModel::setAccentPreset,
                                        onSelectBackdropStyle = viewModel::setBackdropStyle,
                                        onPickCustomBackdropPhoto = launchBackdropPhotoPicker,
                                        onSelectCapsuleRightStyle = viewModel::setCapsuleRightStyle,
                                        onSelectGlossIntensity = viewModel::setGlossIntensity,
                                        onChangeCardTranslucency = viewModel::setCardTranslucency,
                                        onSelectCardRoundness = viewModel::setCardRoundness,
                                        onSelectCardDensity = viewModel::setCardDensity,
                                        onToggleAurora = viewModel::setAuroraEnabled,
                                        onToggleFluidMotion = viewModel::setFluidMotionEnabled,
                                        onToggleHaptics = viewModel::setHapticsEnabled,
                                        onSelectDefaultSnooze = viewModel::setDefaultSnoozeMinutes,
                                        onRequestPinHomeWidget = {
                                            val launched = LiveCapsuleWidgetProvider.requestPinWidget(context)
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (launched) {
                                                        "Confirm to place the Live Capsule widget on your Home Screen."
                                                    } else {
                                                        "Long-press your Home Screen → Widgets → LivePin to place the widget."
                                                    }
                                                )
                                            }
                                        },
                                        onTestLiveAlert = {
                                            viewModel.triggerTestLiveAlert()
                                            scope.launch {
                                                snackbarHostState.showSnackbar("Live Alert pinned! Check your status bar / Now Bar.")
                                            }
                                        },
                                        onExportJsonBackup = launchExportJsonBackup,
                                        onRestoreJsonBackup = launchRestoreJsonBackup,
                                        onExportCsvLedger = launchExportCsvLedger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFocusTimerSheet) {
        FocusTimerSheet(
            timerState = timerState,
            nowMillis = uiState.nowMillis,
            activeTasks = uiState.activeTasks,
            onDispatchAction = viewModel::dispatchCapsuleAction,
            onSelectTimerInCapsule = {
                viewModel.selectCapsuleProvider(CountdownTimerReminderProvider.PROVIDER_ID)
            },
            onDismiss = { showFocusTimerSheet = false }
        )
    }

    if (showEditorSheet) {
        TaskEditorSheet(
            editingTask = editingTask,
            onDismiss = {
                showEditorSheet = false
                editingTask = null
            },
            onSave = { existingId, title, notes, category, priority, dueAtMillis, isLivePinned, subTasks, sourceApp, recurrence ->
                viewModel.saveTask(
                    existingId = existingId,
                    title = title,
                    notes = notes,
                    category = category,
                    priority = priority,
                    dueAtMillis = dueAtMillis,
                    isLivePinned = isLivePinned,
                    subTasks = subTasks,
                    sourceApp = sourceApp,
                    recurrence = recurrence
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

    if (showBackdropSheet) {
        BackdropPickerSheet(
            selectedStyle = uiState.settings.backdropStyle,
            hasCustomPhoto = uiState.settings.customBackdropPath.isNotBlank(),
            cardTranslucency = uiState.settings.cardTranslucency,
            onSelectBackdrop = viewModel::setBackdropStyle,
            onChangeCardTranslucency = viewModel::setCardTranslucency,
            onPickCustomPhoto = launchBackdropPhotoPicker,
            onDismiss = { showBackdropSheet = false }
        )
    }

    passwordPromptUri?.let { lockedUri ->
        PdfPasswordUnlockDialog(
            fileName = passwordPromptFileName.ifBlank { "UPI Statement.pdf" },
            errorMessage = passwordPromptError,
            onDismiss = {
                passwordPromptUri = null
                passwordPromptError = null
            },
            onUnlockAndImport = { enteredPassword ->
                handleStatementAutoImport(lockedUri, enteredPassword)
            }
        )
    }

    pendingUpiOutcome?.let { outcome ->
        UpiHistoryReviewSheet(
            outcome = outcome,
            currencySymbol = uiState.dailySpendSummary.currencySymbol,
            onDismiss = { pendingUpiOutcome = null },
            onConfirmImport = { selectedTransactions ->
                pendingUpiOutcome = null
                viewModel.importParsedTransactions(selectedTransactions) { result ->
                    val currency = uiState.dailySpendSummary.currencySymbol
                    val msg = when {
                        result.logged.isNotEmpty() && result.skippedDuplicates > 0 -> {
                            val total = result.logged.sumOf { it.amount }
                            "Imported ${result.logged.size} UPI spends (${formatMoney(total, currency)}), ${result.skippedDuplicates} duplicate skipped"
                        }
                        result.logged.isNotEmpty() -> {
                            val total = result.logged.sumOf { it.amount }
                            "Imported ${result.logged.size} UPI spends (${formatMoney(total, currency)})"
                        }
                        result.skippedDuplicates > 0 -> {
                            "All ${result.skippedDuplicates} selected spends were already logged"
                        }
                        else -> "No spends imported"
                    }
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                }
            }
        )
    }

    if (showExpenseEditor) {
        ExpenseEditorSheet(
            editingExpense = editingExpense,
            initialYear = addingExpenseDate?.first,
            initialMonth = addingExpenseDate?.second,
            initialDay = addingExpenseDate?.third,
            currencySymbol = uiState.dailySpendSummary.currencySymbol,
            onDismiss = {
                showExpenseEditor = false
                editingExpense = null
                addingExpenseDate = null
            },
            onSave = { existing, amount, title, paidTo, category, note, year, month, day ->
                if (existing != null) {
                    viewModel.updateExpense(
                        existing = existing,
                        amount = amount,
                        title = title,
                        paidTo = paidTo,
                        category = category,
                        note = note,
                        year = year,
                        month = month,
                        dayOfMonth = day
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar("Spend updated")
                    }
                } else {
                    viewModel.addExpense(
                        amount = amount,
                        title = title,
                        category = category,
                        note = note,
                        paidTo = paidTo,
                        year = year,
                        month = month,
                        dayOfMonth = day
                    )
                    scope.launch {
                        snackbarHostState.showSnackbar(
                            "Logged ${formatMoney(amount, uiState.dailySpendSummary.currencySymbol)}"
                        )
                    }
                }
            },
            onDelete = { id ->
                val snapshot = uiState.allExpenses.firstOrNull { it.id == id }
                viewModel.deleteExpense(id)
                scope.launch {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    val result = snackbarHostState.showSnackbar(
                        message = "Expense deleted",
                        actionLabel = if (snapshot != null) context.getString(R.string.action_undo) else null,
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed && snapshot != null) {
                        viewModel.restoreExpense(snapshot)
                    }
                }
            }
        )
    }
}

@Composable
private fun LiveTabIcon(
    selected: Boolean,
    pinnedCount: Int,
    badgeColor: Color
) {
    BadgedBox(
        badge = {
            if (pinnedCount > 0) {
                Badge(
                    containerColor = badgeColor,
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
