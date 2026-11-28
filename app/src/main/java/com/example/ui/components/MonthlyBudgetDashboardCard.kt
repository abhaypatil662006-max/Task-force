package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.MonthlySpendSummary
import com.example.data.PeopleDuesSummary
import com.example.data.WeeklySpendBucket
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import kotlin.math.abs

/**
 * Dashboard card integrated on the main Live screen visualizing monthly spending
 * versus the monthly budget via a pace-marked glossy progress bar and weekly bar chart.
 */
@Composable
fun MonthlyBudgetDashboardCard(
    summary: MonthlySpendSummary,
    onOpenMoneyTab: () -> Unit,
    onQuickLogExpense: (amount: Double, label: String) -> Unit,
    onUpdateMonthlyBudget: (amount: Double) -> Unit,
    modifier: Modifier = Modifier,
    peopleDuesSummary: PeopleDuesSummary = PeopleDuesSummary(),
    minimized: Boolean = false,
    onToggleMinimized: (() -> Unit)? = null
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    var showEditMonthlyDialog by remember { mutableStateOf(false) }

    val statusColor = when {
        summary.isOverBudget -> SignalCrimsonBright
        summary.isAheadOfPace || summary.spentPercent >= 80 -> ElectricAmber
        else -> MintPulse
    }

    val statusLabel = when {
        summary.isOverBudget -> stringResource(R.string.monthly_budget_over_limit)
        summary.isAheadOfPace || summary.spentPercent >= 80 -> stringResource(R.string.monthly_budget_high_pace)
        else -> stringResource(R.string.monthly_budget_on_track)
    }

    val animatedProgress by animateFloatAsState(
        targetValue = summary.spentFraction,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "monthly_progress_fill"
    )

    GlossyGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_budget_dashboard_card"),
        accentGlow = statusColor.copy(alpha = if (summary.isOverBudget) 0.78f else 0.52f),
        borderWidth = if (summary.isOverBudget) 1.5.dp else 1.dp,
        elevation = if (minimized) 6.dp else 10.dp,
        onClick = if (minimized && onToggleMinimized != null) onToggleMinimized else onOpenMoneyTab
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (minimized) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (minimized) 0.dp else 12.dp)
        ) {
            // 1. Header Row: Month Title + Status Pill + Edit Budget Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    statusColor.copy(alpha = 0.28f),
                                    statusColor.copy(alpha = 0.12f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (summary.isOverBudget) {
                            Icons.Rounded.WarningAmber
                        } else {
                            Icons.Rounded.AccountBalanceWallet
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = summary.monthLabel,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusColor.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = statusLabel,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (minimized) {
                            buildString {
                                append("${formatMoney(summary.spentThisMonth, summary.currencySymbol)} / ${formatMoney(summary.effectiveMonthlyBudget, summary.currencySymbol)} • ${summary.spentPercent}%")
                                if (peopleDuesSummary.totalRemainingToTake > 0.005) {
                                    append(" • Take ${formatCompactMoney(peopleDuesSummary.totalRemainingToTake, peopleDuesSummary.currencySymbol)}")
                                }
                            }
                        } else {
                            "Day ${summary.currentDayOfMonth} of ${summary.daysInMonth} • " +
                                if (summary.isCustomMonthlyBudget) "Custom cap" else "Auto (${formatCompactMoney(summary.dailyBudget, summary.currencySymbol)}/day)"
                        },
                        fontFamily = if (minimized) JetBrainsMonoFontFamily else null,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (minimized && summary.isOverBudget) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!minimized) {
                    IconButton(
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            showEditMonthlyDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monthly_budget_edit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.cd_edit_monthly_budget),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (onToggleMinimized != null) {
                    IconButton(
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            onToggleMinimized()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("monthly_budget_minimize_button")
                    ) {
                        Icon(
                            imageVector = if (minimized) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = stringResource(
                                if (minimized) R.string.cd_expand_section else R.string.cd_minimize_section
                            ),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = !minimized,
                enter = fadeIn(tween(200)) + expandVertically(),
                exit = fadeOut(tween(150)) + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 2. Primary Spent vs Budget Figure Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = formatMoney(summary.spentThisMonth, summary.currencySymbol),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (summary.isOverBudget) SignalCrimsonBright else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "of ${formatMoney(summary.effectiveMonthlyBudget, summary.currencySymbol)} budget",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (summary.isOverBudget) {
                            "${formatCompactMoney(abs(summary.remainingThisMonth), summary.currencySymbol)} over"
                        } else {
                            "${formatCompactMoney(summary.remainingThisMonth, summary.currencySymbol)} left"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor
                    )
                    Text(
                        text = "${summary.spentPercent}% used",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 3. Glossy Pace-Marked Monthly Progress Bar
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                MonthlyPaceProgressBar(
                    progress = animatedProgress,
                    paceFraction = summary.expectedPaceFraction,
                    barColor = statusColor,
                    isDark = style.isDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .testTag("monthly_budget_progress_bar")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f))
                        )
                        Text(
                            text = "Pace ${(summary.expectedPaceFraction * 100).toInt()}% (Day ${summary.currentDayOfMonth})",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = if (summary.isOverBudget) {
                            "Over monthly cap"
                        } else {
                            "Safe: ${formatCompactMoney(summary.dailySafeAllowance, summary.currencySymbol)}/day"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (summary.isOverBudget) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 4. Compact Weekly Spending vs Weekly Target Bar Chart
            if (summary.weeklyBuckets.isNotEmpty()) {
                WeeklySpendBarChart(
                    buckets = summary.weeklyBuckets,
                    currencySymbol = summary.currencySymbol,
                    accentColor = statusColor,
                    hasAnySpend = summary.spentThisMonth > 0.0,
                    isDark = style.isDark,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("monthly_weekly_spend_chart")
                )
            }

            // 4B. People Dues Summary Strip (Spent on People & Remaining to Take)
            if (peopleDuesSummary.totalSpentOnPeople > 0.005 || peopleDuesSummary.totalRemainingToTake > 0.005) {
                val duesAccent = if (peopleDuesSummary.totalRemainingToTake > 0.005) ElectricAmber else MintPulse
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(duesAccent.copy(alpha = if (style.isDark) 0.14f else 0.10f))
                        .clickable { onOpenMoneyTab() }
                        .padding(horizontal = 11.dp, vertical = 8.dp)
                        .testTag("home_people_dues_strip"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = duesAccent,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (peopleDuesSummary.pendingCount > 0) {
                                "To take from ${peopleDuesSummary.pendingCount} ${if (peopleDuesSummary.pendingCount == 1) "person" else "people"}"
                            } else {
                                "People ledger settled"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Spent ${formatCompactMoney(peopleDuesSummary.totalSpentOnPeople, peopleDuesSummary.currencySymbol)} • Taken ${formatCompactMoney(peopleDuesSummary.totalReceivedFromPeople, peopleDuesSummary.currencySymbol)}",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = if (peopleDuesSummary.totalRemainingToTake > 0.005) {
                            "${formatCompactMoney(peopleDuesSummary.totalRemainingToTake, peopleDuesSummary.currencySymbol)} left"
                        } else {
                            "All clear"
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = duesAccent
                    )
                }
            }

            // 5. Footer Quick-Actions Row (+Quick Spend & Open Money Tab)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf(50.0, 100.0).forEach { quickAmt ->
                        val chipInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = if (style.isDark) 0.75f else 0.90f),
                            border = BorderStroke(
                                1.dp,
                                Color.White.copy(alpha = if (style.isDark) 0.14f else 0.55f)
                            ),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .springPressScale(interactionSource = chipInteraction)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(
                                    interactionSource = chipInteraction,
                                    indication = androidx.compose.material3.ripple(),
                                    onClick = {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        }
                                        onQuickLogExpense(quickAmt, "Quick Spend")
                                    }
                                )
                                .testTag("monthly_card_quick_spend_${quickAmt.toInt()}")
                        ) {
                            Text(
                                text = "+${summary.currencySymbol}${quickAmt.toInt()}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                val detailsInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusColor.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.36f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .springPressScale(interactionSource = detailsInteraction)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(
                            interactionSource = detailsInteraction,
                            indication = androidx.compose.material3.ripple(),
                            onClick = onOpenMoneyTab
                        )
                        .testTag("monthly_card_open_money_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.monthly_budget_view_details),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = statusColor
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = stringResource(R.string.cd_open_money_dashboard),
                            tint = statusColor,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
                }
            }
        }
    }

    if (showEditMonthlyDialog) {
        EditMonthlyBudgetDialog(
            summary = summary,
            onDismiss = { showEditMonthlyDialog = false },
            onSaveCustom = { customLimit ->
                onUpdateMonthlyBudget(customLimit)
                showEditMonthlyDialog = false
            },
            onResetAuto = {
                onUpdateMonthlyBudget(0.0)
                showEditMonthlyDialog = false
            }
        )
    }
}

@Composable
private fun MonthlyPaceProgressBar(
    progress: Float,
    paceFraction: Float,
    barColor: Color,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val trackColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val markerColor = if (isDark) Color.White.copy(alpha = 0.92f) else Color(0xFF1A1A22)

    Canvas(modifier = modifier) {
        val barHeight = size.height * 0.64f
        val barTop = (size.height - barHeight) / 2f
        val radius = CornerRadius(barHeight / 2f, barHeight / 2f)

        // Track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barHeight),
            cornerRadius = radius
        )

        // Active glowing gradient fill
        val fillWidth = (size.width * progress.coerceIn(0f, 1f))
        if (fillWidth > 0f) {
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        barColor.copy(alpha = 0.80f),
                        barColor
                    )
                ),
                topLeft = Offset(0f, barTop),
                size = Size(fillWidth.coerceAtLeast(barHeight), barHeight),
                cornerRadius = radius
            )
            // Specular highlight along top of progress fill
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(2f, barTop + 1.2f),
                size = Size((fillWidth - 4f).coerceAtLeast(0f), barHeight * 0.34f),
                cornerRadius = radius
            )
        }

        // Expected monthly calendar pace marker tick
        val markerX = (size.width * paceFraction.coerceIn(0.03f, 0.97f))
        drawLine(
            color = markerColor,
            start = Offset(markerX, 0f),
            end = Offset(markerX, size.height),
            strokeWidth = 2.5.dp.toPx(),
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun WeeklySpendBarChart(
    buckets: List<WeeklySpendBucket>,
    currencySymbol: String,
    accentColor: Color,
    hasAnySpend: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val surfaceBg = if (isDark) Color.White.copy(alpha = 0.045f) else Color.Black.copy(alpha = 0.035f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val guideColor = if (isDark) Color.White.copy(alpha = 0.24f) else Color.Black.copy(alpha = 0.20f)

    val fullWeekTarget = buckets.maxOfOrNull { it.target }?.coerceAtLeast(1.0) ?: 1.0
    val maxSpend = buckets.maxOfOrNull { it.spent } ?: 0.0
    val chartScaleMax = maxOf(maxSpend, fullWeekTarget, 1.0) * 1.12

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(surfaceBg)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrendingUp,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Weekly Spend vs Target",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Target ~${formatCompactMoney(fullWeekTarget, currencySymbol)}/wk",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!hasAnySpend) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.monthly_budget_empty_chart_tip),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            val targetRatio = (fullWeekTarget / chartScaleMax).toFloat().coerceIn(0.15f, 0.92f)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp)
            ) {
                // Dashed weekly budget target reference line
                Canvas(modifier = Modifier.matchParentSize()) {
                    val lineY = size.height * (1f - targetRatio)
                    drawLine(
                        color = guideColor,
                        start = Offset(0f, lineY),
                        end = Offset(size.width, lineY),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                    )
                }

                Row(
                    modifier = Modifier.matchParentSize(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    buckets.forEach { bucket ->
                        val heightFraction by animateFloatAsState(
                            targetValue = (bucket.spent / chartScaleMax).toFloat().coerceIn(0f, 1f),
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioNoBouncy,
                                stiffness = Spring.StiffnessMediumLow
                            ),
                            label = "week_bar_${bucket.weekIndex}"
                        )
                        val barColor = when {
                            bucket.isOverTarget -> SignalCrimsonBright
                            bucket.isCurrentWeek -> accentColor
                            bucket.spent > 0.0 -> MintPulse.copy(alpha = 0.78f)
                            else -> borderColor
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(64.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.68f)
                                    .height((64f * heightFraction.coerceAtLeast(if (bucket.spent > 0.0) 0.09f else 0.05f)).dp)
                                    .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp, bottomStart = 3.dp, bottomEnd = 3.dp))
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(
                                                barColor,
                                                barColor.copy(alpha = if (bucket.isCurrentWeek) 0.72f else 0.48f)
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                buckets.forEach { bucket ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = bucket.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (bucket.isCurrentWeek) FontWeight.Bold else FontWeight.Normal,
                            color = if (bucket.isCurrentWeek) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        if (bucket.spent > 0.0) {
                            Text(
                                text = formatCompactMoney(bucket.spent, currencySymbol),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (bucket.isOverTarget) {
                                    SignalCrimsonBright
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EditMonthlyBudgetDialog(
    summary: MonthlySpendSummary,
    onDismiss: () -> Unit,
    onSaveCustom: (Double) -> Unit,
    onResetAuto: () -> Unit
) {
    val style = LocalLivePinStyle.current
    val autoAmount = summary.dailyBudget * summary.daysInMonth
    var amountText by remember(summary.effectiveMonthlyBudget) {
        mutableStateOf(
            if (summary.effectiveMonthlyBudget % 1.0 == 0.0) {
                summary.effectiveMonthlyBudget.toLong().toString()
            } else {
                summary.effectiveMonthlyBudget.toString()
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.monthly_budget_edit_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Set a custom cap for ${summary.monthLabel}, or leave on Auto to track Daily Budget × ${summary.daysInMonth} days (${formatMoney(autoAmount, summary.currencySymbol)}).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { next ->
                        if (next.isEmpty() || next.matches(Regex("^\\d*\\.?\\d{0,2}$"))) {
                            amountText = next
                        }
                    },
                    label = { Text("Monthly Limit (${summary.currencySymbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_monthly_budget_input")
                )
                if (summary.isCustomMonthlyBudget) {
                    TextButton(
                        onClick = onResetAuto,
                        modifier = Modifier.testTag("reset_monthly_budget_auto_button")
                    ) {
                        Text(
                            text = "Use ${stringResource(R.string.monthly_budget_auto_label)} (${formatCompactMoney(autoAmount, summary.currencySymbol)})",
                            color = style.accentBright
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = amountText.trim().toDoubleOrNull()
                    if (parsed != null && parsed > 0.0) {
                        onSaveCustom(parsed)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accentPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("save_monthly_budget_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
