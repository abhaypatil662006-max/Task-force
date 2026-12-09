package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExpenseEntryEntity
import com.example.data.formatCompactMoney
import com.example.data.formatMoney
import com.example.data.todayDayKey
import com.example.ui.components.FULL_MONTH_NAMES
import com.example.ui.components.GlossyGlassCard
import com.example.ui.components.SHORT_MONTH_NAMES
import com.example.ui.components.extractYearMonthDay
import com.example.ui.components.formatFullDateDisplay
import com.example.ui.components.fromUtcMidnightMillis
import com.example.ui.components.ledgerCategoryIcon
import com.example.ui.components.maxDaysInMonth
import com.example.ui.components.toUtcMidnightMillis
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class LedgerDayGroup(
    val dayKey: String,
    val year: Int,
    val month: Int,
    val day: Int,
    val entries: List<ExpenseEntryEntity>
) {
    val totalSpent: Double get() = entries.sumOf { it.amount }
}

/**
 * Dedicated top-level tab screen (separate like Live Tasks and Money) showing all money spent
 * grouped by Month and Particular Day, with slide-down accordions, Paid-To ("To Whom") recipient
 * details, search, calendar date jump, and direct editing with Date, Month, and Year.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SpendLedgerScreen(
    allExpenses: List<ExpenseEntryEntity>,
    currencySymbol: String,
    focusDayKey: String?,
    onClearFocusDayKey: () -> Unit,
    onEditExpense: (ExpenseEntryEntity) -> Unit,
    onAddSpendForDate: (year: Int, month: Int, dayOfMonth: Int) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onExportCsvLedger: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val todayKey = remember { todayDayKey() }
    val nowCal = remember { Calendar.getInstance() }

    var selectedYear by rememberSaveable { mutableIntStateOf(nowCal.get(Calendar.YEAR)) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(nowCal.get(Calendar.MONTH) + 1) }
    var selectedDayFilter by rememberSaveable { mutableStateOf<String?>(null) }
    var showMonthYearSlideDown by rememberSaveable { mutableStateOf(false) }
    var showSpecificDayPicker by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchAllMonths by rememberSaveable { mutableStateOf(false) }

    val expandedDays = remember { mutableStateMapOf<String, Boolean>() }

    LaunchedEffect(focusDayKey) {
        if (!focusDayKey.isNullOrBlank()) {
            val (y, m, _) = extractYearMonthDay(focusDayKey, System.currentTimeMillis())
            selectedYear = y
            selectedMonth = m
            selectedDayFilter = focusDayKey
            expandedDays[focusDayKey] = true
            onClearFocusDayKey()
        }
    }

    val monthKeyPrefix = remember(selectedYear, selectedMonth) {
        String.format(Locale.US, "%04d-%02d", selectedYear, selectedMonth)
    }

    val scopedExpenses = remember(allExpenses, monthKeyPrefix, selectedDayFilter, searchQuery, searchAllMonths) {
        val base = when {
            searchAllMonths && searchQuery.isNotBlank() -> allExpenses
            selectedDayFilter != null -> allExpenses.filter { it.dayKey == selectedDayFilter }
            else -> allExpenses.filter { it.dayKey.startsWith(monthKeyPrefix) }
        }
        val q = searchQuery.trim()
        if (q.isEmpty()) {
            base
        } else {
            base.filter { entry ->
                entry.paidTo.contains(q, ignoreCase = true) ||
                    entry.title.contains(q, ignoreCase = true) ||
                    entry.note.contains(q, ignoreCase = true) ||
                    entry.category.label.contains(q, ignoreCase = true)
            }
        }
    }

    val monthTotalAll = remember(allExpenses, monthKeyPrefix) {
        allExpenses.filter { it.dayKey.startsWith(monthKeyPrefix) }.sumOf { it.amount }
    }

    val displayedTotal = remember(scopedExpenses) {
        scopedExpenses.sumOf { it.amount }
    }

    val topRecipients = remember(allExpenses, monthKeyPrefix) {
        allExpenses
            .filter { it.dayKey.startsWith(monthKeyPrefix) }
            .groupBy { it.effectivePaidTo }
            .map { (recipient, list) -> recipient to list.sumOf { it.amount } }
            .sortedByDescending { it.second }
            .take(8)
    }

    val dayGroups = remember(scopedExpenses) {
        scopedExpenses
            .groupBy { it.dayKey }
            .entries
            .sortedByDescending { it.key }
            .map { (dayKey, list) ->
                val (y, m, d) = extractYearMonthDay(dayKey, list.first().createdAtMillis)
                LedgerDayGroup(
                    dayKey = dayKey,
                    year = y,
                    month = m,
                    day = d,
                    entries = list.sortedByDescending { it.createdAtMillis }
                )
            }
    }

    LaunchedEffect(monthKeyPrefix, dayGroups.size) {
        dayGroups.take(2).forEach { grp ->
            if (expandedDays[grp.dayKey] == null) {
                expandedDays[grp.dayKey] = true
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("spend_ledger_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. HERO MONTH / YEAR & PARTICULAR DAY HEADER CARD
        item(key = "ledger_hero_month_card") {
            GlossyGlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentGlow = style.accentBright.copy(alpha = 0.55f),
                borderWidth = 1.3.dp,
                elevation = 10.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Header row: Month / Year switcher
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        IconButton(
                            onClick = {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                selectedDayFilter = null
                                if (selectedMonth == 1) {
                                    selectedMonth = 12
                                    selectedYear -= 1
                                } else {
                                    selectedMonth -= 1
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ledger_prev_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = "Previous month"
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = style.accentPrimary.copy(alpha = 0.18f),
                            border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { showMonthYearSlideDown = !showMonthYearSlideDown }
                                .testTag("ledger_month_year_toggle")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = null,
                                    tint = style.accentBright,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${FULL_MONTH_NAMES[(selectedMonth - 1).coerceIn(0, 11)]} $selectedYear",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Icon(
                                    imageVector = if (showMonthYearSlideDown) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Choose month and year",
                                    tint = style.accentBright,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                selectedDayFilter = null
                                if (selectedMonth == 12) {
                                    selectedMonth = 1
                                    selectedYear += 1
                                } else {
                                    selectedMonth += 1
                                }
                            },
                            modifier = Modifier
                                .size(44.dp)
                                .testTag("ledger_next_month_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = "Next month"
                            )
                        }
                    }

                    // Slide-down Month & Year Grid
                    AnimatedVisibility(
                        visible = showMonthYearSlideDown,
                        enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                val currentYr = Calendar.getInstance().get(Calendar.YEAR)
                                ((currentYr - 4)..(currentYr + 1)).reversed().forEach { yr ->
                                    FilterChip(
                                        selected = selectedYear == yr,
                                        onClick = {
                                            selectedYear = yr
                                            selectedDayFilter = null
                                        },
                                        label = {
                                            Text(
                                                text = yr.toString(),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                        }
                                    )
                                }
                            }

                            SHORT_MONTH_NAMES.chunked(4).forEachIndexed { rowIdx, rowMonths ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    rowMonths.forEachIndexed { colIdx, mLabel ->
                                        val mNum = rowIdx * 4 + colIdx + 1
                                        val isSel = selectedMonth == mNum
                                        val mPrefix = String.format(Locale.US, "%04d-%02d", selectedYear, mNum)
                                        val hasData = allExpenses.any { it.dayKey.startsWith(mPrefix) }
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = when {
                                                isSel -> style.accentPrimary
                                                hasData -> style.accentPrimary.copy(alpha = 0.16f)
                                                else -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f)
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSel) style.accentBright else Color.White.copy(alpha = 0.10f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    selectedMonth = mNum
                                                    selectedDayFilter = null
                                                    showMonthYearSlideDown = false
                                                }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(vertical = 8.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = mLabel,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = if (isSel || hasData) FontWeight.Bold else FontWeight.Normal,
                                                    color = if (isSel) Color.White else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Total Spent + Pick Particular Day Button
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = when {
                                    selectedDayFilter != null -> {
                                        val (y, m, d) = extractYearMonthDay(selectedDayFilter!!, System.currentTimeMillis())
                                        "SPENT ON ${formatFullDateDisplay(y, m, d).uppercase()}"
                                    }
                                    searchAllMonths && searchQuery.isNotBlank() -> "MATCHING ALL MONTHS"
                                    else -> "TOTAL SPENT • ${SHORT_MONTH_NAMES[(selectedMonth - 1).coerceIn(0, 11)].uppercase()} $selectedYear"
                                },
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatMoney(displayedTotal, currencySymbol),
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (displayedTotal > 0.0) SignalCrimsonBright else MintPulse
                                )
                                Text(
                                    text = "${scopedExpenses.size} pays • ${dayGroups.size} days",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(bottom = 5.dp)
                                )
                            }
                            if (selectedDayFilter != null) {
                                Text(
                                    text = "Full month total: ${formatCompactMoney(monthTotalAll, currencySymbol)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = style.accentBright
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            OutlinedButton(
                                onClick = onExportCsvLedger,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MintPulse.copy(alpha = 0.50f)),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("ledger_export_csv_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = "Export CSV",
                                    tint = MintPulse,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "CSV",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                            OutlinedButton(
                                onClick = { showSpecificDayPicker = true },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.50f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .height(44.dp)
                                    .testTag("ledger_pick_day_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = "Pick particular day",
                                    tint = style.accentBright,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (selectedDayFilter != null) "Change Day" else "Pick Day",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. SEARCH BY "TO WHOM" + TOP RECIPIENTS CHIPS
        item(key = "ledger_search_and_recipients") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search to whom (person, shop, UPI) or item…") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = style.accentBright,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ledger_search_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (selectedDayFilter != null) {
                        FilterChip(
                            selected = true,
                            onClick = { selectedDayFilter = null },
                            label = { Text("Show Full Month") },
                            trailingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear day filter",
                                    modifier = Modifier.size(14.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = style.accentPrimary.copy(alpha = 0.26f),
                                selectedLabelColor = style.accentBright
                            ),
                            modifier = Modifier.testTag("ledger_clear_day_filter")
                        )
                    }

                    if (searchQuery.isNotBlank()) {
                        FilterChip(
                            selected = searchAllMonths,
                            onClick = { searchAllMonths = !searchAllMonths },
                            label = { Text("All Months") }
                        )
                    }

                    topRecipients.forEach { (recipient, total) ->
                        val active = searchQuery.equals(recipient, ignoreCase = true)
                        FilterChip(
                            selected = active,
                            onClick = {
                                searchQuery = if (active) "" else recipient
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = if (active) style.accentBright else ElectricAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "$recipient • ${formatCompactMoney(total, currencySymbol)}",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }
        }

        // 3. DAY-BY-DAY SLIDE-DOWN ACCORDION LIST
        if (dayGroups.isEmpty()) {
            item(key = "ledger_empty") {
                GlossyGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    accentGlow = MintPulse.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(CircleShape)
                                .background(MintPulse.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = MintPulse,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                        Text(
                            text = if (selectedDayFilter != null) {
                                "No spending logged on this day"
                            } else {
                                "No spending in ${FULL_MONTH_NAMES[(selectedMonth - 1).coerceIn(0, 11)]} $selectedYear"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Add a spend for any date, month, and year — or import your UPI history in Money.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedButton(
                            onClick = {
                                val target = selectedDayFilter?.let {
                                    extractYearMonthDay(it, System.currentTimeMillis())
                                } ?: Triple(
                                    selectedYear,
                                    selectedMonth,
                                    Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                                        .coerceAtMost(maxDaysInMonth(selectedYear, selectedMonth))
                                )
                                onAddSpendForDate(target.first, target.second, target.third)
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.testTag("ledger_empty_add_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Add Spend for This Date")
                        }
                    }
                }
            }
        } else {
            items(dayGroups, key = { it.dayKey }) { group ->
                val isExpanded = expandedDays[group.dayKey] ?: false
                LedgerDaySlideDownCard(
                    group = group,
                    isToday = group.dayKey == todayKey,
                    currencySymbol = currencySymbol,
                    expanded = isExpanded,
                    onToggleExpand = {
                        if (style.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        expandedDays[group.dayKey] = !isExpanded
                    },
                    onEditExpense = onEditExpense,
                    onDeleteExpense = onDeleteExpense,
                    onAddSpendForThisDay = {
                        onAddSpendForDate(group.year, group.month, group.day)
                    }
                )
            }
        }

        item(key = "ledger_bottom_spacer") {
            Spacer(Modifier.height(110.dp))
        }
    }

    if (showSpecificDayPicker) {
        val currentPick = selectedDayFilter?.let {
            extractYearMonthDay(it, System.currentTimeMillis())
        } ?: Triple(
            selectedYear,
            selectedMonth,
            Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                .coerceAtMost(maxDaysInMonth(selectedYear, selectedMonth))
        )
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = toUtcMidnightMillis(currentPick.first, currentPick.second, currentPick.third)
        )
        DatePickerDialog(
            onDismissRequest = { showSpecificDayPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val (y, m, d) = fromUtcMidnightMillis(millis)
                            val key = String.format(Locale.US, "%04d-%02d-%02d", y, m, d)
                            selectedYear = y
                            selectedMonth = m
                            selectedDayFilter = key
                            expandedDays[key] = true
                        }
                        showSpecificDayPicker = false
                    }
                ) {
                    Text("View Day")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSpecificDayPicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState)
        }
    }
}

@Composable
private fun LedgerDaySlideDownCard(
    group: LedgerDayGroup,
    isToday: Boolean,
    currencySymbol: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEditExpense: (ExpenseEntryEntity) -> Unit,
    onDeleteExpense: (Long) -> Unit,
    onAddSpendForThisDay: () -> Unit
) {
    val style = LocalLivePinStyle.current
    val dayTitle = remember(group.year, group.month, group.day, isToday) {
        val full = formatFullDateDisplay(group.year, group.month, group.day)
        if (isToday) "Today • $full" else full
    }
    val shortMonth = SHORT_MONTH_NAMES[(group.month - 1).coerceIn(0, 11)].uppercase()

    GlossyGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_day_card_${group.dayKey}"),
        accentGlow = if (expanded) style.accentBright.copy(alpha = 0.45f) else style.accentPrimary.copy(alpha = 0.22f),
        borderWidth = if (expanded) 1.2.dp else 1.dp,
        elevation = if (expanded) 8.dp else 5.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Day Header Row — tap to slide down all payments for this day
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(46.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isToday) style.accentPrimary else style.accentPrimary.copy(alpha = 0.18f)
                        )
                        .padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = group.day.toString().padStart(2, '0'),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isToday) Color.White else style.accentBright
                    )
                    Text(
                        text = shortMonth,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isToday) Color.White.copy(alpha = 0.9f) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = dayTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val recipientPreview = remember(group.entries) {
                        val names = group.entries.map { it.effectivePaidTo }.distinct().take(3)
                        "${group.entries.size} pays • ${names.joinToString(", ")}"
                    }
                    Text(
                        text = recipientPreview,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatMoney(group.totalSpent, currencySymbol),
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SignalCrimsonBright
                    )
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = if (expanded) "Collapse day" else "Expand day",
                        tint = style.accentBright,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Slide-Down Day Transactions Detail
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(color = Color.White.copy(alpha = 0.10f))

                    group.entries.forEach { entry ->
                        LedgerExpenseCardRow(
                            entry = entry,
                            currencySymbol = currencySymbol,
                            onEdit = { onEditExpense(entry) },
                            onDelete = { onDeleteExpense(entry.id) }
                        )
                    }

                    TextButton(
                        onClick = onAddSpendForThisDay,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Add spend on ${group.day.toString().padStart(2, '0')} $shortMonth ${group.year}",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerExpenseCardRow(
    entry: ExpenseEntryEntity,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val style = LocalLivePinStyle.current
    val exactDateTime = remember(entry.dayKey, entry.createdAtMillis) {
        val (y, m, d) = extractYearMonthDay(entry.dayKey, entry.createdAtMillis)
        val timePart = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(entry.createdAtMillis))
        "${d.toString().padStart(2, '0')} ${SHORT_MONTH_NAMES[(m - 1).coerceIn(0, 11)]} $y • $timePart"
    }
    val recipient = entry.effectivePaidTo
    val showSeparateItem = entry.paidTo.isNotBlank() && !entry.title.equals(entry.paidTo, ignoreCase = true)

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.68f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onEdit)
            .testTag("ledger_expense_row_${entry.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(11.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(style.accentPrimary.copy(alpha = 0.18f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = ledgerCategoryIcon(entry.category),
                        contentDescription = entry.category.label,
                        tint = style.accentBright,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Paid to:",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricAmber,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = recipient,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (showSeparateItem) {
                        Text(
                            text = entry.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = "-${formatMoney(entry.amount, currencySymbol)}",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = SignalCrimsonBright
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${entry.category.label} • $exactDateTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.note.isNotBlank()) {
                        Text(
                            text = entry.note,
                            style = MaterialTheme.typography.labelSmall,
                            color = style.accentBright.copy(alpha = 0.90f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("ledger_edit_expense_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit spend and date",
                            tint = style.accentBright,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(40.dp)
                            .testTag("ledger_delete_expense_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete spend",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
