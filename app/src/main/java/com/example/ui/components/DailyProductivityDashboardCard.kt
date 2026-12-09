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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DailyProductivityBucket
import com.example.data.WeeklyProductivitySummary
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import kotlin.math.ceil

private enum class ProductivityChartMode {
    BARS,
    TREND
}

/**
 * Daily Productivity Dashboard visualizing Completed vs. Active tasks across the rolling 7-day
 * week with Recharts-style grouped bar & smooth area trend charts, dashed Cartesian grid,
 * legend, and interactive day-scrubbing tooltip.
 */
@Composable
fun DailyProductivityDashboardCard(
    summary: WeeklyProductivitySummary,
    modifier: Modifier = Modifier,
    minimized: Boolean = false,
    onToggleMinimized: (() -> Unit)? = null
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    var chartMode by rememberSaveable { mutableStateOf(ProductivityChartMode.BARS) }
    var selectedDayIndex by rememberSaveable { mutableIntStateOf(6) }

    val days = summary.days
    LaunchedEffect(days.size) {
        if (days.isNotEmpty() && selectedDayIndex !in days.indices) {
            selectedDayIndex = days.lastIndex
        }
    }

    val selectedDay = days.getOrNull(selectedDayIndex) ?: days.lastOrNull()
    val headerAccent = if (summary.todayCompleted > 0 || summary.completionRatePercent >= 50) {
        MintPulse
    } else {
        style.accentBright
    }

    GlossyGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_productivity_dashboard_card"),
        accentGlow = headerAccent.copy(alpha = 0.50f),
        borderWidth = 1.dp,
        elevation = if (minimized) 6.dp else 10.dp,
        onClick = if (minimized && onToggleMinimized != null) onToggleMinimized else null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (minimized) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(if (minimized) 0.dp else 12.dp)
        ) {
            // 1. Header Row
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
                                    MintPulse.copy(alpha = 0.28f),
                                    ElectricAmber.copy(alpha = 0.16f)
                                )
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Insights,
                        contentDescription = null,
                        tint = MintPulse,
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
                            text = stringResource(R.string.productivity_dashboard_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MintPulse.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.42f))
                        ) {
                            Text(
                                text = "${summary.completionRatePercent}%",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MintPulse,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = if (minimized) {
                            "Today ${summary.todayCompleted} done • ${summary.todayActive} active • 7d: ${summary.weekCompletedTotal} done"
                        } else {
                            stringResource(R.string.productivity_dashboard_subtitle)
                        },
                        fontFamily = if (minimized) JetBrainsMonoFontFamily else null,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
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
                            .testTag("productivity_dashboard_minimize_button")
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
                    // 2. KPI Summary Row (Completed Today, Active Now, 7-Day Progress / Streak)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ProductivityKpiTile(
                            label = "TODAY DONE",
                            value = summary.todayCompleted.toString(),
                            sublabel = "Completed",
                            accent = MintPulse,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("productivity_kpi_today_done")
                        )
                        ProductivityKpiTile(
                            label = "ACTIVE NOW",
                            value = summary.todayActive.toString(),
                            sublabel = "Open tasks",
                            accent = ElectricAmber,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("productivity_kpi_active_now")
                        )
                        ProductivityKpiTile(
                            label = if (summary.activeStreakDays > 0) "STREAK" else "7D DONE",
                            value = if (summary.activeStreakDays > 0) {
                                "${summary.activeStreakDays}d"
                            } else {
                                summary.weekCompletedTotal.toString()
                            },
                            sublabel = if (summary.activeStreakDays > 0) {
                                "${summary.weekCompletedTotal} this wk"
                            } else {
                                "Best: ${summary.bestDayLabel}"
                            },
                            accent = style.accentBright,
                            showFlame = summary.activeStreakDays > 0,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("productivity_kpi_week_streak")
                        )
                    }

                    // 3. Legend + Chart Mode Switcher (Grouped Bars vs Smooth Area Trend)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ChartLegendDot(label = "Completed", color = MintPulse)
                            ChartLegendDot(label = "Active", color = ElectricAmber)
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                ChartModeChip(
                                    label = "Bars",
                                    icon = Icons.Rounded.BarChart,
                                    selected = chartMode == ProductivityChartMode.BARS,
                                    onClick = {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        chartMode = ProductivityChartMode.BARS
                                    },
                                    modifier = Modifier.testTag("productivity_mode_bars")
                                )
                                ChartModeChip(
                                    label = "Trend",
                                    icon = Icons.AutoMirrored.Rounded.ShowChart,
                                    selected = chartMode == ProductivityChartMode.TREND,
                                    onClick = {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        chartMode = ProductivityChartMode.TREND
                                    },
                                    modifier = Modifier.testTag("productivity_mode_trend")
                                )
                            }
                        }
                    }

                    // 4. Interactive Selected-Day Tooltip Strip (Recharts <Tooltip> equivalent)
                    if (selectedDay != null) {
                        SelectedDayTooltipStrip(day = selectedDay)
                    }

                    // 5. Weekly Chart Canvas (Cartesian Grid + Bars / Smooth Area + Touch Scrubbing)
                    if (days.isNotEmpty()) {
                        WeeklyProductivityChartCanvas(
                            days = days,
                            selectedIndex = selectedDayIndex.coerceIn(0, days.lastIndex),
                            chartMode = chartMode,
                            onSelectDay = { nextIdx ->
                                if (nextIdx != selectedDayIndex) {
                                    if (style.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    selectedDayIndex = nextIdx
                                }
                            }
                        )
                    }

                    // 6. Friendly First-Launch Empty State Tip
                    if (!summary.hasAnyActivity) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.65f))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MintPulse.copy(alpha = 0.85f),
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.productivity_empty_chart_tip),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProductivityKpiTile(
    label: String,
    value: String,
    sublabel: String,
    accent: Color,
    modifier: Modifier = Modifier,
    showFlame: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.11f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                if (showFlame) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
            }
            Text(
                text = sublabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ChartLegendDot(
    label: String,
    color: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ChartModeChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) style.accentPrimary.copy(alpha = 0.24f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, style.accentBright.copy(alpha = 0.5f)) else null,
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) style.accentBright else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SelectedDayTooltipStrip(
    day: DailyProductivityBucket
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("productivity_selected_day_tooltip")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = day.fullDateLabel,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(MintPulse)
                    )
                    Text(
                        text = "${day.completedCount}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MintPulse
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(ElectricAmber)
                    )
                    Text(
                        text = "${day.activeCount}",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = ElectricAmber
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MintPulse.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${day.completionPercent}%",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MintPulse,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyProductivityChartCanvas(
    days: List<DailyProductivityBucket>,
    selectedIndex: Int,
    chartMode: ProductivityChartMode,
    onSelectDay: (Int) -> Unit
) {
    val style = LocalLivePinStyle.current
    val gridColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.18f)
    val cursorHighlightColor = style.accentBright.copy(alpha = 0.10f)
    val cursorLineColor = style.accentBright.copy(alpha = 0.48f)
    val surfaceDotBorder = MaterialTheme.colorScheme.surface

    val rawMax = days.maxOfOrNull { maxOf(it.completedCount, it.activeCount) } ?: 0
    val yMax = when {
        rawMax <= 4 -> 4
        rawMax <= 8 -> 8
        else -> (ceil(rawMax / 4.0) * 4).toInt()
    }
    val yTicks = listOf(yMax, (yMax * 2) / 3, yMax / 3, 0)

    // Smooth animated height/point progress on data or mode change
    val revealProgress by animateFloatAsState(
        targetValue = 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "productivity_chart_reveal"
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(172.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left Y-Axis Scale Labels
            Column(
                modifier = Modifier
                    .width(24.dp)
                    .height(160.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.End
            ) {
                yTicks.forEach { tick ->
                    Text(
                        text = tick.toString(),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f)
                    )
                }
            }

            Spacer(Modifier.width(6.dp))

            // Main Interactive Chart Plot Area
            Canvas(
                modifier = Modifier
                    .weight(1f)
                    .height(164.dp)
                    .testTag("productivity_chart_canvas")
                    .pointerInput(days.size) {
                        detectTapGestures { offset ->
                            if (days.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / days.size.toFloat()
                                val idx = (offset.x / slotWidth).toInt().coerceIn(0, days.lastIndex)
                                onSelectDay(idx)
                            }
                        }
                    }
                    .pointerInput(days.size) {
                        detectHorizontalDragGestures { change, _ ->
                            change.consume()
                            if (days.isNotEmpty() && size.width > 0) {
                                val slotWidth = size.width.toFloat() / days.size.toFloat()
                                val idx = (change.position.x / slotWidth).toInt().coerceIn(0, days.lastIndex)
                                onSelectDay(idx)
                            }
                        }
                    }
            ) {
                val plotTop = 10.dp.toPx()
                val plotBottom = size.height - 6.dp.toPx()
                val plotHeight = (plotBottom - plotTop).coerceAtLeast(1f)
                val slotCount = days.size.coerceAtLeast(1)
                val slotWidth = size.width / slotCount.toFloat()

                // 1. Dashed Horizontal Cartesian Grid (Recharts <CartesianGrid strokeDasharray="4 4" />)
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                for (step in 0..3) {
                    val y = plotTop + (plotHeight * step / 3f)
                    drawLine(
                        color = if (step == 3) gridColor.copy(alpha = 0.35f) else gridColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = if (step == 3) 1.2.dp.toPx() else 1.dp.toPx(),
                        pathEffect = if (step == 3) null else dashEffect
                    )
                }

                // 2. Selected Day Highlight Band + Cursor Line
                val selLeft = selectedIndex * slotWidth
                val selCenterX = selLeft + slotWidth / 2f
                drawRoundRect(
                    color = cursorHighlightColor,
                    topLeft = Offset(selLeft + 2.dp.toPx(), plotTop - 4.dp.toPx()),
                    size = Size((slotWidth - 4.dp.toPx()).coerceAtLeast(4f), plotHeight + 8.dp.toPx()),
                    cornerRadius = CornerRadius(10.dp.toPx(), 10.dp.toPx())
                )
                drawLine(
                    color = cursorLineColor,
                    start = Offset(selCenterX, plotTop),
                    end = Offset(selCenterX, plotBottom),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = dashEffect
                )

                fun valueToY(count: Int): Float {
                    val ratio = (count.toFloat() / yMax.toFloat()).coerceIn(0f, 1f) * revealProgress
                    return plotBottom - (plotHeight * ratio)
                }

                when (chartMode) {
                    ProductivityChartMode.BARS -> {
                        val barGap = 3.dp.toPx()
                        val maxBarWidth = 14.dp.toPx()
                        val barWidth = ((slotWidth - barGap * 3f) / 2.2f).coerceIn(5.dp.toPx(), maxBarWidth)
                        val radius = CornerRadius(5.dp.toPx(), 5.dp.toPx())

                        days.forEachIndexed { idx, bucket ->
                            val centerX = idx * slotWidth + slotWidth / 2f
                            val isSelected = idx == selectedIndex
                            val alphaBoost = if (isSelected) 1f else 0.78f

                            // Completed Bar (Left — MintPulse)
                            val completedTop = valueToY(bucket.completedCount)
                            val completedHeight = (plotBottom - completedTop).coerceAtLeast(
                                if (bucket.completedCount > 0) 4.dp.toPx() else 2.dp.toPx()
                            )
                            val compLeft = centerX - barWidth - barGap / 2f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = if (bucket.completedCount > 0) {
                                        listOf(
                                            MintPulse.copy(alpha = alphaBoost),
                                            MintPulse.copy(alpha = alphaBoost * 0.48f)
                                        )
                                    } else {
                                        listOf(
                                            MintPulse.copy(alpha = 0.20f),
                                            MintPulse.copy(alpha = 0.08f)
                                        )
                                    },
                                    startY = completedTop,
                                    endY = plotBottom
                                ),
                                topLeft = Offset(compLeft, plotBottom - completedHeight),
                                size = Size(barWidth, completedHeight),
                                cornerRadius = radius
                            )

                            // Active Bar (Right — ElectricAmber)
                            val activeTop = valueToY(bucket.activeCount)
                            val activeHeight = (plotBottom - activeTop).coerceAtLeast(
                                if (bucket.activeCount > 0) 4.dp.toPx() else 2.dp.toPx()
                            )
                            val actLeft = centerX + barGap / 2f
                            drawRoundRect(
                                brush = Brush.verticalGradient(
                                    colors = if (bucket.activeCount > 0) {
                                        listOf(
                                            ElectricAmber.copy(alpha = alphaBoost),
                                            ElectricAmber.copy(alpha = alphaBoost * 0.45f)
                                        )
                                    } else {
                                        listOf(
                                            ElectricAmber.copy(alpha = 0.20f),
                                            ElectricAmber.copy(alpha = 0.08f)
                                        )
                                    },
                                    startY = activeTop,
                                    endY = plotBottom
                                ),
                                topLeft = Offset(actLeft, plotBottom - activeHeight),
                                size = Size(barWidth, activeHeight),
                                cornerRadius = radius
                            )
                        }
                    }

                    ProductivityChartMode.TREND -> {
                        val activePoints = days.mapIndexed { idx, bucket ->
                            Offset(idx * slotWidth + slotWidth / 2f, valueToY(bucket.activeCount))
                        }
                        val completedPoints = days.mapIndexed { idx, bucket ->
                            Offset(idx * slotWidth + slotWidth / 2f, valueToY(bucket.completedCount))
                        }

                        // Draw Active Area + Curve first (underneath), then Completed Area + Curve on top
                        drawSmoothAreaSeries(
                            points = activePoints,
                            plotBottom = plotBottom,
                            lineColor = ElectricAmber,
                            strokeWidthPx = 2.4.dp.toPx()
                        )
                        drawSmoothAreaSeries(
                            points = completedPoints,
                            plotBottom = plotBottom,
                            lineColor = MintPulse,
                            strokeWidthPx = 2.6.dp.toPx()
                        )

                        // Data Nodes + Halo Ring on Selected Day
                        activePoints.forEachIndexed { idx, pt ->
                            val isSel = idx == selectedIndex
                            if (isSel) {
                                drawCircle(
                                    color = ElectricAmber.copy(alpha = 0.28f),
                                    radius = 8.dp.toPx(),
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = surfaceDotBorder,
                                radius = if (isSel) 5.dp.toPx() else 3.8.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = ElectricAmber,
                                radius = if (isSel) 3.5.dp.toPx() else 2.5.dp.toPx(),
                                center = pt
                            )
                        }

                        completedPoints.forEachIndexed { idx, pt ->
                            val isSel = idx == selectedIndex
                            if (isSel) {
                                drawCircle(
                                    color = MintPulse.copy(alpha = 0.30f),
                                    radius = 8.5.dp.toPx(),
                                    center = pt
                                )
                            }
                            drawCircle(
                                color = surfaceDotBorder,
                                radius = if (isSel) 5.2.dp.toPx() else 4.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = MintPulse,
                                radius = if (isSel) 3.7.dp.toPx() else 2.7.dp.toPx(),
                                center = pt
                            )
                        }
                    }
                }
            }
        }

        // X-Axis Day Labels (Tappable slots aligned under the plot area)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 30.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            days.forEachIndexed { idx, bucket ->
                val isSelected = idx == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (isSelected) style.accentPrimary.copy(alpha = 0.20f) else Color.Transparent
                        )
                        .clickable { onSelectDay(idx) }
                        .padding(vertical = 5.dp)
                        .testTag("productivity_day_label_$idx"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = bucket.shortDayLabel,
                        fontFamily = if (bucket.isToday || isSelected) JetBrainsMonoFontFamily else null,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected || bucket.isToday) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            isSelected -> style.accentBright
                            bucket.isToday -> MintPulse
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSmoothAreaSeries(
    points: List<Offset>,
    plotBottom: Float,
    lineColor: Color,
    strokeWidthPx: Float
) {
    if (points.size < 2) return

    val linePath = Path().apply {
        moveTo(points.first().x, points.first().y)
        for (i in 0 until points.lastIndex) {
            val p0 = points[i]
            val p1 = points[i + 1]
            val midX = (p0.x + p1.x) / 2f
            cubicTo(
                midX, p0.y,
                midX, p1.y,
                p1.x, p1.y
            )
        }
    }

    val fillPath = Path().apply {
        addPath(linePath)
        lineTo(points.last().x, plotBottom)
        lineTo(points.first().x, plotBottom)
        close()
    }

    drawPath(
        path = fillPath,
        brush = Brush.verticalGradient(
            colors = listOf(
                lineColor.copy(alpha = 0.30f),
                lineColor.copy(alpha = 0.02f)
            ),
            startY = points.minOf { it.y },
            endY = plotBottom
        )
    )

    drawPath(
        path = linePath,
        color = lineColor,
        style = Stroke(
            width = strokeWidthPx,
            cap = StrokeCap.Round,
            join = StrokeJoin.Round
        )
    )
}
