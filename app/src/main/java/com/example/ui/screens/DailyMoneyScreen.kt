package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailySpendSummary
import com.example.data.ExpenseCategory
import com.example.data.ExpenseEntryEntity
import com.example.data.MonthlySpendSummary
import com.example.data.PeopleDuesSummary
import com.example.data.TransactionImportResult
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.data.strictMonthlyOverspendHeadline
import com.example.data.strictMonthlyOverspendWarning
import com.example.data.strictOverspendHeadline
import com.example.data.strictOverspendWarning
import com.example.ui.components.CategoryBreakdownCard
import com.example.ui.components.GlossyGlassCard
import com.example.ui.components.LiquidProgressBar
import com.example.ui.components.PeopleDuesSection
import com.example.ui.components.UpiSafetyGuideSheet
import com.example.ui.components.springPressScale
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

@Composable
fun DailyMoneyScreen(
    summary: DailySpendSummary,
    monthlySummary: MonthlySpendSummary,
    peopleDuesSummary: PeopleDuesSummary,
    pinDailyBudgetLive: Boolean,
    autoTrackTransactionMessages: Boolean,
    onAddExpense: (amount: Double, title: String, category: ExpenseCategory, paidTo: String) -> Unit,
    onEditExpense: (ExpenseEntryEntity) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onOpenSpendLedger: (focusDayKey: String?) -> Unit,
    onClearToday: () -> Unit,
    onUpdateBudget: (amount: Double, currencySymbol: String) -> Unit,
    onUpdateMonthlyBudget: (amount: Double) -> Unit,
    onTogglePinBudgetLive: (Boolean) -> Unit,
    onToggleAutoTrackTransactions: (Boolean) -> Unit,
    onReadClipboardTransaction: () -> Unit,
    onPickUpiStatementFile: () -> Unit,
    onImportTransactionMessages: (rawBlock: String, onResult: (TransactionImportResult) -> Unit) -> Unit,
    onAddPersonDue: (personName: String, amount: Double, note: String, alsoLogToday: Boolean) -> Unit,
    onRecordPersonPayment: (id: Long, receivedDelta: Double) -> Unit,
    onAddMoreSpentOnPerson: (id: Long, additionalAmount: Double, note: String, alsoLogToday: Boolean) -> Unit,
    onSettlePersonDue: (id: Long) -> Unit,
    onDeletePersonDue: (id: Long) -> Unit,
    onClearSettledPersonDues: () -> Unit,
    categoryBudgets: Map<ExpenseCategory, Double> = emptyMap(),
    onSetCategoryBudget: (ExpenseCategory, Double) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current

    var useMonthlyMode by rememberSaveable { mutableStateOf(true) }
    var logFilter by rememberSaveable { mutableStateOf("MONTH") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var paidToInput by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf(ExpenseCategory.FOOD) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showPasteTxnDialog by remember { mutableStateOf(false) }
    var showUpiSafetyGuide by remember { mutableStateOf(false) }
    var showOverspendRoastDialog by remember { mutableStateOf(false) }
    var roastDialogSummary by remember { mutableStateOf<DailySpendSummary?>(null) }

    val pulseTransition = rememberInfiniteTransition(label = "overspend_pulse")
    val warnPulse by pulseTransition.animateFloat(
        initialValue = 0.60f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(720, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "overspend_alpha"
    )

    val triggerSpend: (Double, String, ExpenseCategory, String) -> Unit = { amt, label, category, paidTo ->
        if (amt > 0.0) {
            val projectedSpent = summary.spentToday + amt
            val willOverspend = summary.dailyBudget > 0.0 && projectedSpent > summary.dailyBudget
            if (style.hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            onAddExpense(amt, label, category, paidTo)
            if (willOverspend) {
                roastDialogSummary = summary.copy(spentToday = projectedSpent)
                showOverspendRoastDialog = true
            }
        }
    }

    val submitManualExpense: () -> Unit = {
        val parsed = amountInput.trim().toDoubleOrNull()
        if (parsed != null && parsed > 0.0) {
            triggerSpend(parsed, titleInput.trim(), selectedCategory, paidToInput.trim())
            amountInput = ""
            titleInput = ""
            paidToInput = ""
        }
    }

    val activeIsOverBudget = if (useMonthlyMode) monthlySummary.isOverBudget else summary.isOverBudget
    val activeSpentFraction = if (useMonthlyMode) monthlySummary.spentFraction else summary.spentFraction
    val activeSpentPercent = if (useMonthlyMode) monthlySummary.spentPercent else summary.spentPercent
    val activeLimitAmount = if (useMonthlyMode) monthlySummary.effectiveMonthlyBudget else summary.dailyBudget
    val activeRemaining = if (useMonthlyMode) monthlySummary.remainingThisMonth else summary.remainingToday
    val activeSpent = if (useMonthlyMode) monthlySummary.spentThisMonth else summary.spentToday

    val animatedFraction by animateFloatAsState(
        targetValue = activeSpentFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "budget_ring_progress"
    )

    val gaugeColor = when {
        activeIsOverBudget -> SignalCrimsonBright
        activeSpentPercent >= 75 -> ElectricAmber
        else -> MintPulse
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("daily_money_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. STRICT OVERSPEND WARNING BANNER (Pulses crimson whenever user exceeds active limit)
        item(key = "overspend_banner") {
            AnimatedVisibility(
                visible = activeIsOverBudget,
                enter = fadeIn(tween(220)) + expandVertically(),
                exit = fadeOut(tween(180)) + shrinkVertically()
            ) {
                GlossyGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("overspend_strict_warning_banner"),
                    accentGlow = SignalCrimsonBright.copy(alpha = if (style.fluidMotionEnabled) warnPulse else 0.95f),
                    borderWidth = 1.8.dp,
                    elevation = 14.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        SignalCrimson.copy(alpha = 0.28f),
                                        SignalCrimsonBright.copy(alpha = 0.14f)
                                    )
                                )
                            )
                            .padding(14.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(SignalCrimson),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = "Overspent warning",
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (useMonthlyMode) {
                                    strictMonthlyOverspendHeadline(monthlySummary)
                                } else {
                                    strictOverspendHeadline(summary)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = SignalCrimsonBright
                            )
                            Text(
                                text = if (useMonthlyMode) {
                                    strictMonthlyOverspendWarning(monthlySummary)
                                } else {
                                    strictOverspendWarning(summary)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        // 2. HERO MONTHLY / DAILY SPENT & REMAINING BALANCE CARD
        item(key = "hero_budget_card") {
            GlossyGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("daily_budget_hero_card"),
                accentGlow = gaugeColor.copy(alpha = 0.72f),
                borderWidth = 1.4.dp,
                elevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = gaugeColor,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = if (useMonthlyMode) {
                                    monthlySummary.monthLabel.uppercase()
                                } else {
                                    "TODAY'S RADAR"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = gaugeColor,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showBudgetDialog = true }
                                .testTag("edit_daily_budget_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = if (useMonthlyMode) "Edit monthly limit" else "Edit daily limit",
                                    tint = style.accentBright,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "${if (useMonthlyMode) "Monthly" else "Daily"}: ${formatCompactMoney(activeLimitAmount, summary.currencySymbol)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    // Monthly Limit vs Daily Limit Mode Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(true to "Monthly Limit", false to "Daily Limit").forEach { (isMonthly, label) ->
                            val selected = useMonthlyMode == isMonthly
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) style.accentPrimary else Color.Transparent,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        useMonthlyMode = isMonthly
                                        if (isMonthly && logFilter == "TODAY") {
                                            logFilter = "MONTH"
                                        } else if (!isMonthly && logFilter == "MONTH") {
                                            logFilter = "TODAY"
                                        }
                                    }
                                    .testTag(if (isMonthly) "money_mode_monthly_chip" else "money_mode_daily_chip")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Glossy circular spend gauge
                        Box(
                            modifier = Modifier.size(90.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.size(90.dp)) {
                                val strokePx = 9.dp.toPx()
                                drawArc(
                                    color = gaugeColor.copy(alpha = 0.22f),
                                    startAngle = -90f,
                                    sweepAngle = (animatedFraction * 360f).coerceAtLeast(10f),
                                    useCenter = false,
                                    style = Stroke(width = strokePx * 1.6f, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = Color.White.copy(alpha = 0.12f),
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                drawArc(
                                    color = gaugeColor,
                                    startAngle = -90f,
                                    sweepAngle = (animatedFraction * 360f).coerceAtLeast(8f),
                                    useCenter = false,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "$activeSpentPercent%",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (activeIsOverBudget) "OVER" else "USED",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = gaugeColor
                                )
                            }
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(
                                    text = when {
                                        activeIsOverBudget -> "OVERSPENT BY"
                                        useMonthlyMode -> "REMAINING THIS MONTH"
                                        else -> "REMAINING TODAY"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatMoney(abs(activeRemaining), summary.currencySymbol),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (activeIsOverBudget) SignalCrimsonBright else MintPulse
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (useMonthlyMode) "SPENT" else "TODAY",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatCompactMoney(activeSpent, summary.currencySymbol),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (useMonthlyMode) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "SAFE/DAY",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = formatCompactMoney(monthlySummary.dailySafeAllowance, summary.currencySymbol),
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MintPulse
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "TO TAKE",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatCompactMoney(peopleDuesSummary.totalRemainingToTake, summary.currencySymbol),
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (peopleDuesSummary.totalRemainingToTake > 0.005) ElectricAmber else MintPulse
                                    )
                                }
                            }
                        }
                    }

                    LiquidProgressBar(
                        progress = animatedFraction,
                        primaryColor = gaugeColor,
                        secondaryColor = if (activeIsOverBudget) SignalCrimson else style.accentBright,
                        height = 8.dp
                    )

                    // Pin Monthly & Daily Money Live Toggle Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f))
                            .border(1.dp, Color.White.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            tint = if (pinDailyBudgetLive) style.accentBright else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pin Monthly & Daily Spend in Live Capsule",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Shows monthly spent, remaining & today's spend in your Live Capsule & status bar.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = pinDailyBudgetLive,
                            onCheckedChange = onTogglePinBudgetLive,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = style.accentPrimary
                            ),
                            modifier = Modifier.testTag("toggle_pin_daily_budget_live")
                        )
                    }
                }
            }
        }

        // 2B. AUTO-TRACK SPEND FROM TRANSACTION MESSAGES (Zero Sensitive Permissions — Samsung & Play Safe)
        item(key = "auto_track_transactions_card") {
            val badgeAccent = if (autoTrackTransactionMessages) MintPulse else ElectricAmber
            GlossyGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auto_track_transactions_card"),
                accentGlow = badgeAccent.copy(alpha = 0.55f),
                elevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(badgeAccent.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = badgeAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "UPI Spend Tracker",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = badgeAccent.copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, badgeAccent.copy(alpha = 0.45f))
                                ) {
                                    Text(
                                        text = if (autoTrackTransactionMessages) "UPI READY" else "PAUSED",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeAccent,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "Upload Navi Pay, PhonePe, Paytm, GPay & Bank UPI PDF/CSV statements to auto-log spends — 100% offline with zero sensitive permissions.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoTrackTransactionMessages,
                            onCheckedChange = onToggleAutoTrackTransactions,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = MintPulse
                            ),
                            modifier = Modifier.testTag("toggle_auto_track_transactions")
                        )
                    }

                    // Primary Safe & Legal UPI History Importer (Zero-permission Android Document Picker)
                    Button(
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onPickUpiStatementFile()
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = style.accentPrimary,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("import_upi_history_file_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.UploadFile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.upi_import_file_action),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onReadClipboardTransaction()
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.42f)),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("read_clipboard_txn_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentPaste,
                                contentDescription = null,
                                tint = style.accentBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Read Copied SMS",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = { showPasteTxnDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("paste_transaction_sms_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Sms,
                                contentDescription = null,
                                tint = style.accentBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "Paste / Batch SMS",
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // 100% Offline Privacy & Legal Security Shield Strip
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MintPulse.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showUpiSafetyGuide = true }
                            .testTag("open_upi_safety_guide_button")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VerifiedUser,
                                contentDescription = stringResource(R.string.upi_safety_badge),
                                tint = MintPulse,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = stringResource(R.string.upi_safety_badge),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MintPulse,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "How it works →",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // 2B-2. MONTHLY CATEGORY BREAKDOWN DONUT & CATEGORY CAPS
        item(key = "category_breakdown_section") {
            CategoryBreakdownCard(
                monthlySummary = monthlySummary,
                categoryBudgets = categoryBudgets,
                onSetCategoryBudget = onSetCategoryBudget
            )
        }

        // 2C. PEOPLE & MONEY TO TAKE (Spent on people + Remaining to collect)
        item(key = "people_dues_section") {
            PeopleDuesSection(
                summary = peopleDuesSummary,
                onAddPersonDue = onAddPersonDue,
                onRecordPayment = onRecordPersonPayment,
                onAddMoreSpent = onAddMoreSpentOnPerson,
                onSettleDue = onSettlePersonDue,
                onDeleteDue = onDeletePersonDue,
                onClearSettled = onClearSettledPersonDues
            )
        }

        // 3. QUICK EXPENSE LOGGER COMPOSER
        item(key = "quick_expense_logger") {
            GlossyGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = style.accentPrimary.copy(alpha = 0.55f),
                elevation = 8.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "LOG SPENDING",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = style.accentBright,
                        fontWeight = FontWeight.Bold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { raw ->
                                val filtered = raw.filter { it.isDigit() || it == '.' }
                                if (filtered.count { it == '.' } <= 1) {
                                    amountInput = filtered
                                }
                            },
                            prefix = {
                                Text(
                                    text = summary.currencySymbol,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            placeholder = { Text("0") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal,
                                imeAction = ImeAction.Next
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = style.accentBright,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .weight(0.95f)
                                .testTag("expense_amount_input")
                        )

                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            placeholder = { Text("Coffee, Metro, Lunch…") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(onDone = { submitManualExpense() }),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = style.accentBright,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                            ),
                            modifier = Modifier
                                .weight(1.35f)
                                .testTag("expense_title_input")
                        )

                        val addInteraction = remember { MutableInteractionSource() }
                        val validAmount = (amountInput.trim().toDoubleOrNull() ?: 0.0) > 0.0
                        FilledIconButton(
                            onClick = submitManualExpense,
                            enabled = validAmount,
                            interactionSource = addInteraction,
                            shape = RoundedCornerShape(14.dp),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = style.accentPrimary,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .size(52.dp)
                                .springPressScale(interactionSource = addInteraction)
                                .testTag("expense_submit_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Log expense"
                            )
                        }
                    }

                    OutlinedTextField(
                        value = paidToInput,
                        onValueChange = { paidToInput = it },
                        placeholder = { Text("Paid to whom? (Person, Shop, UPI…)") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = style.accentBright,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { submitManualExpense() }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = style.accentBright,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.14f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("expense_paid_to_input")
                    )

                    // One-Tap Quick Spend Presets
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Quick:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        listOf(20.0, 50.0, 100.0, 200.0, 500.0).forEach { preset ->
                            FilterChip(
                                selected = false,
                                onClick = {
                                    triggerSpend(
                                        preset,
                                        titleInput.trim().ifEmpty { selectedCategory.label },
                                        selectedCategory,
                                        paidToInput.trim()
                                    )
                                },
                                label = {
                                    Text(
                                        text = "+${summary.currencySymbol}${preset.toInt()}",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                modifier = Modifier.testTag("quick_spend_${preset.toInt()}")
                            )
                        }
                    }

                    // Expense Category Selector
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        ExpenseCategory.entries.forEach { cat ->
                            val selected = selectedCategory == cat
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    if (style.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    selectedCategory = cat
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = expenseCategoryIcon(cat),
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text(cat.label, style = MaterialTheme.typography.labelMedium) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = style.accentPrimary.copy(alpha = 0.22f),
                                    selectedLabelColor = style.accentBright,
                                    selectedLeadingIconColor = style.accentBright
                                ),
                                modifier = Modifier.testTag("expense_cat_${cat.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        // 4. CATEGORY BREAKDOWN (Monthly or Today based on mode)
        val activeCategories = if (useMonthlyMode) monthlySummary.categoryTotals else summary.categoryTotals
        if (activeCategories.isNotEmpty()) {
            item(key = "category_breakdown") {
                GlossyGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = ElectricAmber.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (useMonthlyMode) "THIS MONTH BY CATEGORY" else "TODAY BY CATEGORY",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            activeCategories.forEach { (cat, total) ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = expenseCategoryIcon(cat),
                                            contentDescription = null,
                                            tint = style.accentBright,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "${cat.label} • ${formatMoney(total, summary.currencySymbol)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 5. SPENDING LOG HEADER + FILTER CHIPS (This Month / Today / UPI)
        val upiMonthEntries = monthlySummary.monthEntries.filter {
            it.note.contains("Auto (", ignoreCase = true) || it.note.contains("UPI", ignoreCase = true)
        }
        val displayedEntries = when (logFilter) {
            "TODAY" -> summary.todayEntries
            "UPI" -> upiMonthEntries
            else -> monthlySummary.monthEntries
        }

        item(key = "today_log_header") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when (logFilter) {
                                "TODAY" -> "TODAY'S SPENDING LOG (${summary.todayEntries.size})"
                                "UPI" -> "UPI & AUTO-TRACKED (${upiMonthEntries.size})"
                                else -> "${monthlySummary.monthLabel.uppercase()} LOG (${monthlySummary.monthEntries.size})"
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (displayedEntries.isNotEmpty()) {
                            Text(
                                text = stringResource(R.string.swipe_hint_expenses),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier.testTag("expenses_swipe_hint_label")
                            )
                        }
                    }
                    if (summary.todayEntries.isNotEmpty()) {
                        TextButton(
                            onClick = onClearToday,
                            modifier = Modifier.testTag("clear_today_expenses_button")
                        ) {
                            Text("Reset Today", color = SignalCrimsonBright)
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = logFilter == "MONTH",
                        onClick = { logFilter = "MONTH" },
                        label = { Text("This Month (${monthlySummary.monthEntries.size})") },
                        modifier = Modifier.testTag("expense_log_filter_month")
                    )
                    FilterChip(
                        selected = logFilter == "TODAY",
                        onClick = { logFilter = "TODAY" },
                        label = { Text("Today (${summary.todayEntries.size})") },
                        modifier = Modifier.testTag("expense_log_filter_today")
                    )
                    FilterChip(
                        selected = logFilter == "UPI",
                        onClick = { logFilter = "UPI" },
                        label = { Text("UPI (${upiMonthEntries.size})") },
                        modifier = Modifier.testTag("expense_log_filter_upi")
                    )
                }
            }
        }

        if (displayedEntries.isEmpty()) {
            item(key = "empty_expenses") {
                GlossyGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = MintPulse.copy(alpha = 0.35f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MintPulse.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallet,
                                contentDescription = null,
                                tint = MintPulse
                            )
                        }
                        Column {
                            Text(
                                text = when (logFilter) {
                                    "UPI" -> "No UPI spends imported yet"
                                    "TODAY" -> "Zero spent today!"
                                    else -> "No expenses logged this month"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (logFilter) {
                                    "UPI" -> "Tap 'Import UPI History (CSV / PDF)' above or share a PhonePe / Paytm / GPay receipt to LivePin."
                                    else -> "Full ${formatMoney(activeLimitAmount, summary.currencySymbol)} limit remaining. Log expenses or import UPI history above."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(displayedEntries, key = { it.id }) { entry ->
                ExpenseItemCard(
                    entry = entry,
                    todayKey = summary.dayKey,
                    currencySymbol = summary.currencySymbol,
                    onEdit = { onEditExpense(entry) },
                    onDelete = { onDeleteExpense(entry.id) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = tween(220),
                        placementSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        fadeOutSpec = tween(190)
                    )
                )
            }
        }

        // 6. RECENT 7-DAY HISTORY (Tap any day to open the Day & Month Side Bar)
        if (summary.recentHistory.isNotEmpty()) {
            item(key = "recent_history") {
                GlossyGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = style.accentPrimary.copy(alpha = 0.3f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "RECENT DAILY SUMMARY",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { onOpenSpendLedger(null) },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                            ) {
                                Text("Open Ledger →", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                        summary.recentHistory.forEach { day ->
                            val dayOver = summary.dailyBudget > 0.0 && day.totalSpent > summary.dailyBudget
                            val frac = if (summary.dailyBudget > 0.0) {
                                (day.totalSpent / summary.dailyBudget).toFloat().coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenSpendLedger(day.dayKey) }
                                    .padding(vertical = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${day.displayLabel} (${day.entryCount} logs)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatMoney(day.totalSpent, summary.currencySymbol) +
                                            if (dayOver) " • OVER" else "",
                                        fontFamily = JetBrainsMonoFontFamily,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (dayOver) SignalCrimsonBright else MintPulse
                                    )
                                }
                                LiquidProgressBar(
                                    progress = frac,
                                    primaryColor = if (dayOver) SignalCrimsonBright else MintPulse,
                                    secondaryColor = if (dayOver) SignalCrimson else style.accentBright,
                                    height = 5.dp
                                )
                            }
                        }
                    }
                }
            }
        }

        item(key = "money_bottom_spacer") {
            Spacer(Modifier.height(104.dp))
        }
    }

    if (showBudgetDialog) {
        EditBudgetLimitDialog(
            initialMonthlyMode = useMonthlyMode,
            currentMonthlyBudget = monthlySummary.effectiveMonthlyBudget,
            currentDailyBudget = summary.dailyBudget,
            daysInMonth = monthlySummary.daysInMonth,
            currentCurrency = summary.currencySymbol,
            onDismiss = { showBudgetDialog = false },
            onSaveMonthly = { newMonthly, newCurrency ->
                onUpdateMonthlyBudget(newMonthly)
                val derivedDaily = (newMonthly / monthlySummary.daysInMonth.coerceAtLeast(1)).coerceAtLeast(1.0)
                onUpdateBudget(derivedDaily, newCurrency)
                useMonthlyMode = true
                showBudgetDialog = false
            },
            onSaveDaily = { newDaily, newCurrency ->
                onUpdateBudget(newDaily, newCurrency)
                onUpdateMonthlyBudget(0.0)
                useMonthlyMode = false
                showBudgetDialog = false
            }
        )
    }

    if (showOverspendRoastDialog) {
        val warnSummary = roastDialogSummary ?: summary
        AlertDialog(
            onDismissRequest = { showOverspendRoastDialog = false },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = SignalCrimsonBright,
                    modifier = Modifier.size(34.dp)
                )
            },
            title = {
                Text(
                    text = strictOverspendHeadline(warnSummary),
                    color = SignalCrimsonBright,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Text(
                    text = strictOverspendWarning(warnSummary),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = { showOverspendRoastDialog = false },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SignalCrimson,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("dismiss_overspend_warning_button")
                ) {
                    Text("Fine, I'll Stop")
                }
            }
        )
    }

    if (showPasteTxnDialog) {
        PasteTransactionMessageDialog(
            currencySymbol = summary.currencySymbol,
            onDismiss = { showPasteTxnDialog = false },
            onParseAndLog = { rawMessage, onFeedback ->
                onImportTransactionMessages(rawMessage) { result ->
                    if (result.logged.isNotEmpty()) {
                        val addedAmount = result.logged.sumOf { it.amount }
                        val projectedSpent = summary.spentToday + addedAmount
                        val willOverspend = summary.dailyBudget > 0.0 && projectedSpent > summary.dailyBudget
                        showPasteTxnDialog = false
                        if (willOverspend) {
                            roastDialogSummary = summary.copy(spentToday = projectedSpent)
                            showOverspendRoastDialog = true
                        }
                    } else if (result.skippedDuplicates > 0) {
                        onFeedback("Already logged today (${result.skippedDuplicates} duplicate skipped).")
                    } else {
                        onFeedback("Could not detect a debit amount. Make sure the message includes a debit keyword (debited, paid, spent) and amount.")
                    }
                }
            }
        )
    }

    if (showUpiSafetyGuide) {
        UpiSafetyGuideSheet(
            onDismiss = { showUpiSafetyGuide = false },
            onPickStatementFile = onPickUpiStatementFile
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpenseItemCard(
    entry: ExpenseEntryEntity,
    todayKey: String,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val timeText = remember(entry.createdAtMillis, entry.dayKey, todayKey) {
        if (entry.dayKey == todayKey) {
            SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(entry.createdAtMillis))
        } else {
            SimpleDateFormat("dd MMM yyyy • h:mm a", Locale.getDefault()).format(Date(entry.createdAtMillis))
        }
    }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                if (style.hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
                onDelete()
                true
            } else {
                false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.36f }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        modifier = modifier
            .fillMaxWidth()
            .testTag("expense_swipe_box_${entry.id}"),
        backgroundContent = {
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
            val bgColor by animateColorAsState(
                targetValue = if (isSwiping) SignalCrimson.copy(alpha = 0.30f) else Color.Transparent,
                animationSpec = tween(200),
                label = "expense_swipe_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = if (isSwiping) SignalCrimsonBright.copy(alpha = 0.55f) else Color.Transparent,
                animationSpec = tween(200),
                label = "expense_swipe_border"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart) 1.18f else 0.88f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "expense_swipe_scale"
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
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                if (isSwiping) {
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
                            contentDescription = "Delete expense",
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
                .testTag("expense_row_${entry.id}"),
            accentGlow = style.accentPrimary.copy(alpha = 0.28f),
            elevation = 4.dp,
            onClick = onEdit
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                        imageVector = expenseCategoryIcon(entry.category),
                        contentDescription = entry.category.label,
                        tint = style.accentBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val metaLine = buildString {
                        if (entry.paidTo.isNotBlank() && !entry.paidTo.equals(entry.title, ignoreCase = true)) {
                            append("To: ${entry.paidTo} • ")
                        }
                        append("${entry.category.label} • $timeText")
                        if (entry.note.isNotBlank()) {
                            append(" • ${entry.note}")
                        }
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "-${formatMoney(entry.amount, currencySymbol)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = SignalCrimsonBright
                )
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("edit_expense_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit expense",
                        tint = style.accentBright,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("delete_expense_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete expense",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditBudgetLimitDialog(
    initialMonthlyMode: Boolean,
    currentMonthlyBudget: Double,
    currentDailyBudget: Double,
    daysInMonth: Int,
    currentCurrency: String,
    onDismiss: () -> Unit,
    onSaveMonthly: (Double, String) -> Unit,
    onSaveDaily: (Double, String) -> Unit
) {
    var editingMonthly by remember { mutableStateOf(initialMonthlyMode) }
    var monthlyText by remember {
        mutableStateOf(
            if (currentMonthlyBudget % 1.0 == 0.0) currentMonthlyBudget.toLong().toString() else currentMonthlyBudget.toString()
        )
    }
    var dailyText by remember {
        mutableStateOf(
            if (currentDailyBudget % 1.0 == 0.0) currentDailyBudget.toLong().toString() else currentDailyBudget.toString()
        )
    }
    var currency by remember { mutableStateOf(currentCurrency) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (editingMonthly) "Set Monthly Spend Limit" else "Set Daily Spend Limit") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = editingMonthly,
                        onClick = { editingMonthly = true },
                        label = { Text("Monthly Limit") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_mode_monthly_chip")
                    )
                    FilterChip(
                        selected = !editingMonthly,
                        onClick = { editingMonthly = false },
                        label = { Text("Daily Limit") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("dialog_mode_daily_chip")
                    )
                }

                Text(
                    text = if (editingMonthly) {
                        "Track your full monthly budget and automatically calculate a safe daily spending pace across $daysInMonth days."
                    } else {
                        "Track your spending against a strict daily cap and warn you if you overspend today."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("₹", "$", "€", "£").forEach { sym ->
                        FilterChip(
                            selected = currency == sym,
                            onClick = { currency = sym },
                            label = { Text(sym, fontWeight = FontWeight.Bold) },
                            modifier = Modifier.testTag("currency_chip_$sym")
                        )
                    }
                }

                if (editingMonthly) {
                    OutlinedTextField(
                        value = monthlyText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) monthlyText = filtered
                        },
                        label = { Text("Monthly Limit") },
                        prefix = { Text(currency, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_monthly_limit_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(5000, 10000, 15000, 25000, 50000).forEach { preset ->
                            OutlinedButton(
                                onClick = { monthlyText = preset.toString() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("$currency${preset / 1000}k", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = dailyText,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() || it == '.' }
                            if (filtered.count { it == '.' } <= 1) dailyText = filtered
                        },
                        label = { Text("Daily Limit") },
                        prefix = { Text(currency, fontWeight = FontWeight.Bold) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("budget_limit_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(300, 500, 1000, 2000, 5000).forEach { preset ->
                            OutlinedButton(
                                onClick = { dailyText = preset.toString() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("$currency$preset", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (editingMonthly) {
                        val value = monthlyText.trim().toDoubleOrNull() ?: currentMonthlyBudget
                        if (value > 0.0) onSaveMonthly(value, currency)
                    } else {
                        val value = dailyText.trim().toDoubleOrNull() ?: currentDailyBudget
                        if (value > 0.0) onSaveDaily(value, currency)
                    }
                },
                modifier = Modifier.testTag("save_daily_budget_button")
            ) {
                Text(if (editingMonthly) "Save Monthly Limit" else "Save Daily Limit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun PasteTransactionMessageDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onParseAndLog: (rawMessage: String, onError: (String) -> Unit) -> Unit
) {
    var messageText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Sms,
                contentDescription = null,
                tint = MintPulse
            )
        },
        title = { Text("Paste / Batch Transaction SMS") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Paste one or multiple bank SMS / UPI alerts (separated by blank lines). LivePin extracts amounts, merchants, UTR IDs, and skips duplicates automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = messageText,
                    onValueChange = {
                        messageText = it
                        errorText = null
                    },
                    placeholder = {
                        Text("e.g. A/c XX4812 debited by ${currencySymbol}245.00 and credited to VPA zomato@okaxis")
                    },
                    minLines = 4,
                    maxLines = 7,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("paste_txn_message_input")
                )
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = SignalCrimsonBright
                    )
                }
                TextButton(
                    onClick = {
                        messageText = "Dear UPI user A/c X4812 debited by Rs.245.00 and credited to VPA zomato@okaxis Ref 412890123456.\n\nA/c XX1029 debited by 180.0 on date 28Nov at Blinkit UPI Ref 412890654321."
                        errorText = null
                    },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                    modifier = Modifier.testTag("fill_sample_txn_button")
                ) {
                    Text("Fill sample multi-SMS alerts")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (messageText.isNotBlank()) {
                        onParseAndLog(messageText) { err -> errorText = err }
                    }
                },
                enabled = messageText.isNotBlank(),
                modifier = Modifier.testTag("parse_and_log_txn_button")
            ) {
                Text("Parse & Log")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun expenseCategoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.FOOD -> Icons.Rounded.Restaurant
    ExpenseCategory.TRAVEL -> Icons.Rounded.DirectionsCar
    ExpenseCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    ExpenseCategory.BILLS -> Icons.Rounded.ReceiptLong
    ExpenseCategory.GROCERIES -> Icons.Rounded.LocalGroceryStore
    ExpenseCategory.OTHER -> Icons.Rounded.Wallet
}
