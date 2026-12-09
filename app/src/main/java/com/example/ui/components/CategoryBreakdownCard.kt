package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ExpenseCategory
import com.example.data.MonthlySpendSummary
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import kotlin.math.roundToInt

private val CategoryChartPalette: Map<ExpenseCategory, Color> = mapOf(
    ExpenseCategory.FOOD to Color(0xFFFF7A59),
    ExpenseCategory.GROCERIES to Color(0xFF00D49E),
    ExpenseCategory.TRAVEL to Color(0xFF38BDF8),
    ExpenseCategory.BILLS to Color(0xFFFBBF24),
    ExpenseCategory.SHOPPING to Color(0xFFA78BFA),
    ExpenseCategory.OTHER to Color(0xFF94A3B8)
)

@Composable
fun CategoryBreakdownCard(
    monthlySummary: MonthlySpendSummary,
    categoryBudgets: Map<ExpenseCategory, Double>,
    onSetCategoryBudget: (ExpenseCategory, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val currency = monthlySummary.currencySymbol
    var editingCategory by remember { mutableStateOf<ExpenseCategory?>(null) }

    val spentByCategory = remember(monthlySummary.monthEntries) {
        ExpenseCategory.entries.associateWith { cat ->
            monthlySummary.monthEntries.filter { it.category == cat }.sumOf { it.amount }
        }
    }
    val totalMonthSpend = monthlySummary.spentThisMonth
    val sortedCategories = remember(spentByCategory, categoryBudgets) {
        ExpenseCategory.entries.sortedWith(
            compareByDescending<ExpenseCategory> { spentByCategory[it] ?: 0.0 }
                .thenByDescending { categoryBudgets[it] ?: 0.0 }
        )
    }
    val overCapCount = remember(spentByCategory, categoryBudgets) {
        ExpenseCategory.entries.count { cat ->
            val cap = categoryBudgets[cat] ?: 0.0
            cap > 0.0 && (spentByCategory[cat] ?: 0.0) > cap
        }
    }

    val chartReveal by animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donut_reveal"
    )

    GlossyGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("category_breakdown_card"),
        accentGlow = if (overCapCount > 0) SignalCrimsonBright else style.accentBright,
        borderWidth = if (overCapCount > 0) 1.3.dp else 1.dp,
        elevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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
                        imageVector = Icons.Rounded.PieChart,
                        contentDescription = null,
                        tint = style.accentBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "Category Breakdown & Caps",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "${monthlySummary.monthLabel} • Tap any category to set a monthly cap",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (overCapCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = SignalCrimson.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, SignalCrimsonBright.copy(alpha = 0.55f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = SignalCrimsonBright,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$overCapCount OVER",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = SignalCrimsonBright
                            )
                        }
                    }
                }
            }

            // Donut Ring + Top Category Summary Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(116.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val emptyTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.55f)
                    Canvas(modifier = Modifier.size(112.dp)) {
                        val strokePx = 15.dp.toPx()
                        val arcSize = Size(size.width - strokePx, size.height - strokePx)
                        val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                        drawArc(
                            color = emptyTrackColor,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokePx)
                        )

                        if (totalMonthSpend > 0.0) {
                            var startAngle = -90f
                            val nonZero = sortedCategories.filter { (spentByCategory[it] ?: 0.0) > 0.0 }
                            val gapDegrees = if (nonZero.size > 1) 4f else 0f
                            nonZero.forEach { cat ->
                                val spent = spentByCategory[cat] ?: 0.0
                                val rawSweep = ((spent / totalMonthSpend).toFloat() * 360f) * chartReveal
                                val sweep = (rawSweep - gapDegrees).coerceAtLeast(3f)
                                val color = CategoryChartPalette[cat] ?: style.accentBright
                                drawArc(
                                    color = color,
                                    startAngle = startAngle,
                                    sweepAngle = sweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                                )
                                startAngle += rawSweep
                            }
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = formatCompactMoney(totalMonthSpend, currency),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Text(
                            text = "This Month",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Compact top-3 breakdown summary next to donut
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val topThree = sortedCategories.take(3)
                    if (totalMonthSpend <= 0.0) {
                        Text(
                            text = "Log expenses or upload a Navi Pay / UPI PDF to see your live category split.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        topThree.forEach { cat ->
                            val spent = spentByCategory[cat] ?: 0.0
                            val sharePct = ((spent / totalMonthSpend) * 100.0).roundToInt()
                            val dotColor = CategoryChartPalette[cat] ?: style.accentBright
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(dotColor)
                                    )
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = "${formatCompactMoney(spent, currency)} ($sharePct%)",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Per-category interactive rows with budget cap bars
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                sortedCategories.forEach { cat ->
                    val spent = spentByCategory[cat] ?: 0.0
                    val cap = categoryBudgets[cat] ?: 0.0
                    val hasCap = cap > 0.0
                    val isOver = hasCap && spent > cap
                    val fraction = when {
                        hasCap -> (spent / cap).toFloat().coerceIn(0f, 1f)
                        totalMonthSpend > 0.0 -> (spent / totalMonthSpend).toFloat().coerceIn(0f, 1f)
                        else -> 0f
                    }
                    val accent = CategoryChartPalette[cat] ?: style.accentBright
                    val barColor = when {
                        isOver -> SignalCrimsonBright
                        hasCap && fraction >= 0.8f -> ElectricAmber
                        else -> accent
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isOver) {
                            SignalCrimson.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (isOver) SignalCrimsonBright.copy(alpha = 0.45f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { editingCategory = cat }
                            .testTag("category_cap_row_${cat.name.lowercase()}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (isOver) {
                                        Text(
                                            text = "OVER CAP",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = SignalCrimsonBright
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = if (hasCap) {
                                            "${formatMoney(spent, currency)} / ${formatCompactMoney(cap, currency)}"
                                        } else if (spent > 0.0) {
                                            "${formatMoney(spent, currency)} • Set Cap"
                                        } else {
                                            "Set Cap"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (hasCap) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isOver) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit ${cat.label} budget cap",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            LiquidProgressBar(
                                progress = fraction,
                                primaryColor = barColor,
                                secondaryColor = if (isOver) SignalCrimson else barColor.copy(alpha = 0.7f),
                                height = 5.dp
                            )
                        }
                    }
                }
            }
        }
    }

    editingCategory?.let { targetCat ->
        val existingCap = categoryBudgets[targetCat] ?: 0.0
        var capInput by remember(targetCat) {
            mutableStateOf(if (existingCap > 0.0) existingCap.toLong().toString() else "")
        }
        AlertDialog(
            onDismissRequest = { editingCategory = null },
            title = { Text("${targetCat.label} Monthly Cap") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Set a monthly spending limit for ${targetCat.label}. Leave empty or tap Clear to remove the cap.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = capInput,
                        onValueChange = { next ->
                            capInput = next.filter { it.isDigit() || it == '.' }
                        },
                        label = { Text("Monthly Cap ($currency)") },
                        placeholder = { Text("e.g. 5000") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("category_cap_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val parsed = capInput.toDoubleOrNull() ?: 0.0
                        onSetCategoryBudget(targetCat, parsed.coerceAtLeast(0.0))
                        editingCategory = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MintPulse, contentColor = Color(0xFF002419)),
                    modifier = Modifier.testTag("save_category_cap_button")
                ) {
                    Text("Save Cap", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (existingCap > 0.0) {
                        TextButton(
                            onClick = {
                                onSetCategoryBudget(targetCat, 0.0)
                                editingCategory = null
                            }
                        ) {
                            Text("Clear", color = SignalCrimsonBright)
                        }
                    }
                    TextButton(onClick = { editingCategory = null }) {
                        Text("Cancel")
                    }
                }
            }
        )
    }
}
