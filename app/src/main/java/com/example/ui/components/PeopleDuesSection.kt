package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.PeopleDuesSummary
import com.example.data.PersonDueEntity
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Interactive People Ledger section for tracking money spent on / lent to people
 * and money remaining to be taken back, with partial repayments and one-tap settle.
 */
@Composable
fun PeopleDuesSection(
    summary: PeopleDuesSummary,
    onAddPersonDue: (personName: String, amount: Double, note: String, alsoLogToday: Boolean) -> Unit,
    onRecordPayment: (id: Long, receivedDelta: Double) -> Unit,
    onAddMoreSpent: (id: Long, additionalAmount: Double, note: String, alsoLogToday: Boolean) -> Unit,
    onSettleDue: (id: Long) -> Unit,
    onDeleteDue: (id: Long) -> Unit,
    onClearSettled: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current

    var minimized by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by remember { mutableStateOf(false) }
    var activePaymentTarget by remember { mutableStateOf<PersonDueEntity?>(null) }
    var activeAddSpendTarget by remember { mutableStateOf<PersonDueEntity?>(null) }

    val accentColor = if (summary.totalRemainingToTake > 0.005) ElectricAmber else MintPulse

    GlossyGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("people_dues_section_card"),
        accentGlow = accentColor.copy(alpha = 0.52f),
        borderWidth = 1.2.dp,
        elevation = 8.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(if (minimized) 0.dp else 12.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accentColor.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Groups,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.people_dues_title),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary.pendingCount > 0) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ElectricAmber.copy(alpha = 0.18f),
                                border = BorderStroke(1.dp, ElectricAmber.copy(alpha = 0.45f))
                            ) {
                                Text(
                                    text = "${summary.pendingCount} pending",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ElectricAmber,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (minimized) {
                            "To take: ${formatMoney(summary.totalRemainingToTake, summary.currencySymbol)} • Spent: ${formatMoney(summary.totalSpentOnPeople, summary.currencySymbol)}"
                        } else {
                            "Track money spent for others & remaining balance to collect."
                        },
                        fontFamily = if (minimized) JetBrainsMonoFontFamily else null,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (minimized && summary.totalRemainingToTake > 0.005) {
                            ElectricAmber
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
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
                        minimized = !minimized
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("people_dues_minimize_button")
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

            AnimatedVisibility(
                visible = !minimized,
                enter = fadeIn(tween(180)) + expandVertically(),
                exit = fadeOut(tween(140)) + shrinkVertically()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    // 3-Metric Summary Strip: Remaining To Take | Spent on People | Taken Back
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.62f))
                            .border(
                                width = 1.dp,
                                color = Color.White.copy(alpha = if (style.isDark) 0.10f else 0.45f),
                                shape = RoundedCornerShape(14.dp)
                            )
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1.15f)) {
                            Text(
                                text = stringResource(R.string.people_dues_remaining_label),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatMoney(summary.totalRemainingToTake, summary.currencySymbol),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(R.string.people_dues_spent_label),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCompactMoney(summary.totalSpentOnPeople, summary.currencySymbol),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }

                        Column(
                            modifier = Modifier.weight(0.95f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = stringResource(R.string.people_dues_taken_label),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = formatCompactMoney(summary.totalReceivedFromPeople, summary.currencySymbol),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MintPulse,
                                maxLines = 1
                            )
                        }
                    }

                    if (summary.totalSpentOnPeople > 0.0) {
                        LiquidProgressBar(
                            progress = summary.recoveryFraction,
                            primaryColor = MintPulse,
                            secondaryColor = style.accentBright,
                            height = 6.dp
                        )
                    }

                    // Action Row: Add Person + Clear Settled
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                showAddDialog = true
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = style.accentPrimary,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("add_person_due_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.people_dues_add_action),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }

                        if (summary.settledCount > 0) {
                            OutlinedButton(
                                onClick = onClearSettled,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("clear_settled_people_button")
                            ) {
                                Text(
                                    text = "Clear Settled (${summary.settledCount})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    // Entries List or Empty State
                    if (summary.entries.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.45f))
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.people_dues_empty_title),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.people_dues_empty_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = stringResource(R.string.swipe_hint_people),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .padding(horizontal = 2.dp)
                                    .testTag("people_dues_swipe_hint_label")
                            )
                            summary.entries.forEach { entry ->
                                key(entry.id) {
                                    PersonDueItemRow(
                                        entry = entry,
                                        currencySymbol = summary.currencySymbol,
                                        onGotPaidClick = { activePaymentTarget = entry },
                                        onAddMoreSpendClick = { activeAddSpendTarget = entry },
                                        onSettleClick = {
                                            if (style.hapticsEnabled) {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            }
                                            onSettleDue(entry.id)
                                        },
                                        onDeleteClick = { onDeleteDue(entry.id) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddPersonDueDialog(
            currencySymbol = summary.currencySymbol,
            onDismiss = { showAddDialog = false },
            onSave = { name, amount, note, alsoLogToday ->
                onAddPersonDue(name, amount, note, alsoLogToday)
                showAddDialog = false
            }
        )
    }

    activePaymentTarget?.let { target ->
        RecordPersonPaymentDialog(
            entry = target,
            currencySymbol = summary.currencySymbol,
            onDismiss = { activePaymentTarget = null },
            onConfirm = { receivedDelta ->
                onRecordPayment(target.id, receivedDelta)
                activePaymentTarget = null
            }
        )
    }

    activeAddSpendTarget?.let { target ->
        AddMoreSpendToPersonDialog(
            entry = target,
            currencySymbol = summary.currencySymbol,
            onDismiss = { activeAddSpendTarget = null },
            onConfirm = { extraAmount, note, alsoLogToday ->
                onAddMoreSpent(target.id, extraAmount, note, alsoLogToday)
                activeAddSpendTarget = null
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonDueItemRow(
    entry: PersonDueEntity,
    currencySymbol: String,
    onGotPaidClick: () -> Unit,
    onAddMoreSpendClick: () -> Unit,
    onSettleClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val statusColor = if (entry.isSettled) MintPulse else ElectricAmber
    val dateLabel = remember(entry.updatedAtMillis) {
        SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(entry.updatedAtMillis))
    }
    val initialChar = entry.personName.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    if (!entry.isSettled) {
                        if (style.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        onSettleClick()
                    }
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    if (style.hapticsEnabled) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                    onDeleteClick()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        },
        positionalThreshold = { totalDistance -> totalDistance * 0.36f }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = !entry.isSettled,
        enableDismissFromEndToStart = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("person_due_swipe_box_${entry.id}"),
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MintPulse.copy(alpha = 0.28f)
                    SwipeToDismissBoxValue.EndToStart -> SignalCrimson.copy(alpha = 0.30f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "person_due_swipe_bg"
            )
            val borderColor by animateColorAsState(
                targetValue = when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> MintPulse.copy(alpha = 0.55f)
                    SwipeToDismissBoxValue.EndToStart -> SignalCrimsonBright.copy(alpha = 0.55f)
                    else -> Color.Transparent
                },
                animationSpec = tween(200),
                label = "person_due_swipe_border"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (dismissState.targetValue != SwipeToDismissBoxValue.Settled) 1.18f else 0.88f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "person_due_swipe_scale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(bgColor)
                    .border(
                        width = 1.dp,
                        color = borderColor,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .padding(horizontal = 20.dp),
                contentAlignment = when (dir) {
                    SwipeToDismissBoxValue.EndToStart -> Alignment.CenterEnd
                    else -> Alignment.CenterStart
                }
            ) {
                if (dir == SwipeToDismissBoxValue.StartToEnd && !entry.isSettled) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.scale(iconScale)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = stringResource(R.string.people_dues_settle_action),
                            tint = MintPulse,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = stringResource(R.string.people_dues_settle_action),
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
                            contentDescription = stringResource(R.string.cd_delete_person_due),
                            tint = SignalCrimsonBright,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.92f))
                .border(
                    width = 1.dp,
                    color = statusColor.copy(alpha = if (entry.isSettled) 0.25f else 0.35f),
                    shape = RoundedCornerShape(16.dp)
                )
                .padding(12.dp)
                .testTag("person_due_row_${entry.id}"),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(
                                statusColor.copy(alpha = 0.32f),
                                statusColor.copy(alpha = 0.14f)
                            )
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = initialChar,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = statusColor
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = entry.personName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = statusColor.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (entry.isSettled) "SETTLED" else "TO TAKE",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                val meta = buildString {
                    append("Spent ${formatMoney(entry.totalAmount, currencySymbol)}")
                    if (entry.receivedAmount > 0.005) {
                        append(" • Taken ${formatMoney(entry.receivedAmount, currencySymbol)}")
                    }
                    if (entry.note.isNotBlank()) {
                        append(" • ${entry.note}")
                    }
                    append(" • $dateLabel")
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (entry.isSettled) {
                        formatMoney(entry.totalAmount, currencySymbol)
                    } else {
                        formatMoney(entry.remainingAmount, currencySymbol)
                    },
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = statusColor
                )
                Text(
                    text = if (entry.isSettled) "paid back" else "remaining",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            IconButton(
                onClick = onDeleteClick,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("delete_person_due_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete_person_due),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        LiquidProgressBar(
            progress = entry.receivedFraction,
            primaryColor = if (entry.isSettled) MintPulse else ElectricAmber,
            secondaryColor = MintPulse,
            height = 5.dp
        )

        // Per-person quick actions
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!entry.isSettled) {
                Button(
                    onClick = onGotPaidClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MintPulse.copy(alpha = 0.22f),
                        contentColor = MintPulse
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("person_got_paid_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payments,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.people_dues_received_action),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                OutlinedButton(
                    onClick = onSettleClick,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.45f)),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(36.dp)
                        .testTag("person_settle_${entry.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = MintPulse,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.people_dues_settle_action),
                        style = MaterialTheme.typography.labelMedium,
                        color = MintPulse
                    )
                }
            }

            OutlinedButton(
                onClick = onAddMoreSpendClick,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.40f)),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                modifier = Modifier
                    .height(36.dp)
                    .testTag("person_add_more_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    tint = style.accentBright,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.people_dues_add_more_action),
                        style = MaterialTheme.typography.labelMedium,
                        color = style.accentBright
                    )
                }
            }
        }
    }
}

@Composable
private fun AddPersonDueDialog(
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (personName: String, amount: Double, note: String, alsoLogToday: Boolean) -> Unit
) {
    val style = LocalLivePinStyle.current
    var personName by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var alsoLogInDailySpend by remember { mutableStateOf(true) }

    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val isValid = personName.trim().isNotEmpty() && parsedAmount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.PersonAdd,
                contentDescription = null,
                tint = ElectricAmber
            )
        },
        title = { Text("Add Money To Take") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Person's Name") },
                    placeholder = { Text("e.g. Rahul, Priya, Amit") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_person_due_name_input")
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) amountText = filtered
                    },
                    label = { Text("Amount Spent / Lent") },
                    prefix = { Text(currencySymbol, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_person_due_amount_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(100, 200, 500, 1000).forEach { preset ->
                        OutlinedButton(
                            onClick = { amountText = preset.toString() },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("$currencySymbol$preset", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("Dinner split, Movie tickets, Cab…") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_person_due_note_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Also count in today's spending",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = alsoLogInDailySpend,
                        onCheckedChange = { alsoLogInDailySpend = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = style.accentPrimary
                        ),
                        modifier = Modifier.testTag("add_person_due_also_log_switch")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid) {
                        onSave(personName.trim(), parsedAmount, noteText.trim(), alsoLogInDailySpend)
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accentPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("save_person_due_button")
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

@Composable
private fun RecordPersonPaymentDialog(
    entry: PersonDueEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var receivedText by remember(entry.id) {
        mutableStateOf(
            if (entry.remainingAmount % 1.0 == 0.0) {
                entry.remainingAmount.toLong().toString()
            } else {
                String.format(Locale.US, "%.2f", entry.remainingAmount)
            }
        )
    }
    val parsed = receivedText.trim().toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Payments,
                contentDescription = null,
                tint = MintPulse
            )
        },
        title = { Text("Payment from ${entry.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Remaining to take: ${formatMoney(entry.remainingAmount, currencySymbol)} (of ${formatMoney(entry.totalAmount, currencySymbol)} spent)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = receivedText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) receivedText = filtered
                    },
                    label = { Text("Amount Taken Back") },
                    prefix = { Text(currencySymbol, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("record_payment_amount_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val half = (entry.remainingAmount / 2.0)
                    if (half >= 1.0) {
                        OutlinedButton(
                            onClick = {
                                receivedText = if (half % 1.0 == 0.0) half.toLong().toString() else String.format(Locale.US, "%.2f", half)
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Half (${formatCompactMoney(half, currencySymbol)})", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            receivedText = if (entry.remainingAmount % 1.0 == 0.0) {
                                entry.remainingAmount.toLong().toString()
                            } else {
                                String.format(Locale.US, "%.2f", entry.remainingAmount)
                            }
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Full (${formatCompactMoney(entry.remainingAmount, currencySymbol)})", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed > 0.0) onConfirm(parsed) },
                enabled = parsed > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MintPulse,
                    contentColor = Color.Black
                ),
                modifier = Modifier.testTag("confirm_record_payment_button")
            ) {
                Text("Record Payment")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun AddMoreSpendToPersonDialog(
    entry: PersonDueEntity,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onConfirm: (additionalAmount: Double, note: String, alsoLogToday: Boolean) -> Unit
) {
    val style = LocalLivePinStyle.current
    var amountText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var alsoLogToday by remember { mutableStateOf(true) }
    val parsed = amountText.trim().toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = style.accentBright
            )
        },
        title = { Text("Add Spend for ${entry.personName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Currently spent ${formatMoney(entry.totalAmount, currencySymbol)} • ${formatMoney(entry.remainingAmount, currencySymbol)} remaining to take.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) amountText = filtered
                    },
                    label = { Text("Additional Amount") },
                    prefix = { Text(currencySymbol, fontWeight = FontWeight.Bold) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_more_spend_amount_input")
                )
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("What was it for? (optional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Also count in today's spending",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = alsoLogToday,
                        onCheckedChange = { alsoLogToday = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = style.accentPrimary
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (parsed > 0.0) onConfirm(parsed, noteText.trim(), alsoLogToday) },
                enabled = parsed > 0.0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = style.accentPrimary,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("confirm_add_more_spend_button")
            ) {
                Text("Add Spend")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
