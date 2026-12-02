package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LocalGroceryStore
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.Wallet
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExpenseCategory
import com.example.data.ExpenseEntryEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

internal val SHORT_MONTH_NAMES = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

internal val FULL_MONTH_NAMES = listOf(
    "January", "February", "March", "April", "May", "June",
    "July", "August", "September", "October", "November", "December"
)

internal fun extractYearMonthDay(dayKey: String, fallbackMillis: Long): Triple<Int, Int, Int> {
    val parts = dayKey.split("-")
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
            return Triple(y, m, d)
        }
    }
    val cal = Calendar.getInstance().apply { timeInMillis = fallbackMillis }
    return Triple(
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH) + 1,
        cal.get(Calendar.DAY_OF_MONTH)
    )
}

internal fun maxDaysInMonth(year: Int, month1Based: Int): Int {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
        set(Calendar.DAY_OF_MONTH, 1)
    }
    return cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceIn(28, 31)
}

internal fun toUtcMidnightMillis(year: Int, month1Based: Int, dayOfMonth: Int): Long {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        clear()
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
        set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDaysInMonth(year, month1Based)))
    }
    return utc.timeInMillis
}

internal fun fromUtcMidnightMillis(utcMillis: Long): Triple<Int, Int, Int> {
    val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
        timeInMillis = utcMillis
    }
    return Triple(
        utc.get(Calendar.YEAR),
        utc.get(Calendar.MONTH) + 1,
        utc.get(Calendar.DAY_OF_MONTH)
    )
}

internal fun formatFullDateDisplay(year: Int, month1Based: Int, dayOfMonth: Int): String {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, (month1Based - 1).coerceIn(0, 11))
        set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, maxDaysInMonth(year, month1Based)))
    }
    return SimpleDateFormat("EEE, dd MMM yyyy", Locale.getDefault()).format(cal.time)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseEditorSheet(
    editingExpense: ExpenseEntryEntity?,
    initialYear: Int? = null,
    initialMonth: Int? = null,
    initialDay: Int? = null,
    currencySymbol: String,
    onDismiss: () -> Unit,
    onSave: (
        existing: ExpenseEntryEntity?,
        amount: Double,
        title: String,
        paidTo: String,
        category: ExpenseCategory,
        note: String,
        year: Int,
        month: Int,
        dayOfMonth: Int
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val defaultDate = remember(editingExpense, initialYear, initialMonth, initialDay) {
        if (editingExpense != null) {
            extractYearMonthDay(editingExpense.dayKey, editingExpense.createdAtMillis)
        } else if (initialYear != null && initialMonth != null && initialDay != null) {
            Triple(initialYear, initialMonth, initialDay)
        } else {
            val now = Calendar.getInstance()
            Triple(
                now.get(Calendar.YEAR),
                now.get(Calendar.MONTH) + 1,
                now.get(Calendar.DAY_OF_MONTH)
            )
        }
    }

    var amountText by remember(editingExpense?.id) {
        mutableStateOf(
            editingExpense?.amount?.let { amt ->
                if (amt % 1.0 == 0.0) amt.toLong().toString() else amt.toString()
            } ?: ""
        )
    }
    var paidToText by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.paidTo?.ifBlank { editingExpense.title } ?: "")
    }
    var titleText by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.title ?: "")
    }
    var noteText by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.note ?: "")
    }
    var category by remember(editingExpense?.id) {
        mutableStateOf(editingExpense?.category ?: ExpenseCategory.FOOD)
    }

    var selectedYear by remember(editingExpense?.id, initialYear) { mutableIntStateOf(defaultDate.first) }
    var selectedMonth by remember(editingExpense?.id, initialMonth) { mutableIntStateOf(defaultDate.second) }
    var selectedDay by remember(editingExpense?.id, initialDay) { mutableIntStateOf(defaultDate.third) }

    var showDayDropdown by remember { mutableStateOf(false) }
    var showMonthDropdown by remember { mutableStateOf(false) }
    var showYearDropdown by remember { mutableStateOf(false) }
    var showCalendarDialog by remember { mutableStateOf(false) }

    val maxDays = remember(selectedYear, selectedMonth) {
        maxDaysInMonth(selectedYear, selectedMonth)
    }
    val safeDay = selectedDay.coerceIn(1, maxDays)
    if (safeDay != selectedDay) {
        selectedDay = safeDay
    }

    val currentYear = remember { Calendar.getInstance().get(Calendar.YEAR) }
    val yearOptions = remember(currentYear) {
        ((currentYear - 5)..(currentYear + 2)).toList().reversed()
    }

    val parsedAmount = amountText.trim().toDoubleOrNull() ?: 0.0
    val canSave = parsedAmount > 0.0

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (editingExpense != null) {
                            stringResource(R.string.ledger_edit_spend_title)
                        } else {
                            stringResource(R.string.ledger_add_spend_title)
                        },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Edit recipient, amount, and exact Date / Month / Year",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (editingExpense != null && onDelete != null) {
                    TextButton(
                        onClick = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onDelete(editingExpense.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("expense_editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = SignalCrimsonBright,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.action_delete),
                            color = SignalCrimsonBright
                        )
                    }
                }
            }

            // Paid To (To Whom) + Amount
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { raw ->
                        val filtered = raw.filter { it.isDigit() || it == '.' }
                        if (filtered.count { it == '.' } <= 1) amountText = filtered
                    },
                    label = { Text("Amount") },
                    prefix = {
                        Text(
                            text = currencySymbol,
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
                        .weight(0.9f)
                        .testTag("expense_editor_amount_input")
                )

                OutlinedTextField(
                    value = paidToText,
                    onValueChange = { paidToText = it },
                    label = { Text("Paid To (To Whom)") },
                    placeholder = { Text("Rahul, Zomato, Shop…") },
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
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = style.accentBright,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .weight(1.35f)
                        .testTag("expense_editor_paid_to_input")
                )
            }

            // Item / Description
            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("Item / Description") },
                placeholder = { Text("Lunch, Petrol, Groceries, Rent…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = style.accentBright,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_editor_title_input")
            )

            // Date / Month / Year Picker Card
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.30f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "DATE • MONTH • YEAR",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = style.accentBright,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatFullDateDisplay(selectedYear, selectedMonth, safeDay),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        OutlinedButton(
                            onClick = { showCalendarDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(40.dp)
                                .testTag("expense_editor_calendar_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CalendarMonth,
                                contentDescription = "Pick from calendar",
                                tint = style.accentBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Calendar",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }

                    // Direct Day / Month / Year Dropdown Selectors
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // DAY
                        Box(modifier = Modifier.weight(0.9f)) {
                            DateDropdownPill(
                                label = "Day",
                                value = safeDay.toString().padStart(2, '0'),
                                onClick = { showDayDropdown = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_editor_day_picker")
                            )
                            DropdownMenu(
                                expanded = showDayDropdown,
                                onDismissRequest = { showDayDropdown = false },
                                modifier = Modifier.heightIn(max = 260.dp)
                            ) {
                                (1..maxDays).forEach { d ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = d.toString().padStart(2, '0'),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = if (d == safeDay) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedDay = d
                                            showDayDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        // MONTH
                        Box(modifier = Modifier.weight(1.15f)) {
                            DateDropdownPill(
                                label = "Month",
                                value = SHORT_MONTH_NAMES[(selectedMonth - 1).coerceIn(0, 11)],
                                onClick = { showMonthDropdown = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_editor_month_picker")
                            )
                            DropdownMenu(
                                expanded = showMonthDropdown,
                                onDismissRequest = { showMonthDropdown = false },
                                modifier = Modifier.heightIn(max = 260.dp)
                            ) {
                                FULL_MONTH_NAMES.forEachIndexed { idx, monthName ->
                                    val mNum = idx + 1
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = monthName,
                                                fontWeight = if (mNum == selectedMonth) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedMonth = mNum
                                            val newMax = maxDaysInMonth(selectedYear, mNum)
                                            if (selectedDay > newMax) selectedDay = newMax
                                            showMonthDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        // YEAR
                        Box(modifier = Modifier.weight(1.05f)) {
                            DateDropdownPill(
                                label = "Year",
                                value = selectedYear.toString(),
                                onClick = { showYearDropdown = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("expense_editor_year_picker")
                            )
                            DropdownMenu(
                                expanded = showYearDropdown,
                                onDismissRequest = { showYearDropdown = false },
                                modifier = Modifier.heightIn(max = 260.dp)
                            ) {
                                yearOptions.forEach { yr ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = yr.toString(),
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = if (yr == selectedYear) FontWeight.Bold else FontWeight.Normal
                                            )
                                        },
                                        onClick = {
                                            selectedYear = yr
                                            val newMax = maxDaysInMonth(yr, selectedMonth)
                                            if (selectedDay > newMax) selectedDay = newMax
                                            showYearDropdown = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Quick Date Presets (Today / Yesterday)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                val cal = Calendar.getInstance()
                                selectedYear = cal.get(Calendar.YEAR)
                                selectedMonth = cal.get(Calendar.MONTH) + 1
                                selectedDay = cal.get(Calendar.DAY_OF_MONTH)
                            },
                            label = { Text("Today", style = MaterialTheme.typography.labelMedium) }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                                selectedYear = cal.get(Calendar.YEAR)
                                selectedMonth = cal.get(Calendar.MONTH) + 1
                                selectedDay = cal.get(Calendar.DAY_OF_MONTH)
                            },
                            label = { Text("Yesterday", style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
            }

            // Category chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "CATEGORY",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ExpenseCategory.entries.forEach { cat ->
                        val selected = category == cat
                        FilterChip(
                            selected = selected,
                            onClick = { category = cat },
                            leadingIcon = {
                                Icon(
                                    imageVector = ledgerCategoryIcon(cat),
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            label = { Text(cat.label, style = MaterialTheme.typography.labelMedium) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = style.accentPrimary.copy(alpha = 0.22f),
                                selectedLabelColor = style.accentBright,
                                selectedLeadingIconColor = style.accentBright
                            )
                        )
                    }
                }
            }

            // Notes / UPI Reference
            OutlinedTextField(
                value = noteText,
                onValueChange = { noteText = it },
                label = { Text("Note / UPI Reference (Optional)") },
                placeholder = { Text("UPI Ref #, cash, split with friend…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Notes,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = style.accentBright,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.16f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("expense_editor_note_input")
            )

            // Save / Cancel Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(0.85f)
                        .height(50.dp)
                ) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(
                    onClick = {
                        if (canSave) {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onSave(
                                editingExpense,
                                parsedAmount,
                                titleText.trim().ifEmpty { paidToText.trim().ifEmpty { category.label } },
                                paidToText.trim(),
                                category,
                                noteText.trim(),
                                selectedYear,
                                selectedMonth,
                                safeDay
                            )
                            onDismiss()
                        }
                    },
                    enabled = canSave,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (editingExpense != null) MintPulse else style.accentPrimary,
                        contentColor = if (editingExpense != null) Color(0xFF042219) else Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.35f)
                        .height(50.dp)
                        .testTag("expense_editor_save_button")
                ) {
                    Text(
                        text = if (editingExpense != null) "Save Changes" else "Save Spend",
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
        }
    }

    if (showCalendarDialog) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = toUtcMidnightMillis(selectedYear, selectedMonth, safeDay)
        )
        DatePickerDialog(
            onDismissRequest = { showCalendarDialog = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val (y, m, d) = fromUtcMidnightMillis(millis)
                            selectedYear = y
                            selectedMonth = m
                            selectedDay = d
                        }
                        showCalendarDialog = false
                    }
                ) {
                    Text("Select")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCalendarDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun DateDropdownPill(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = value,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = "Choose $label",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

internal fun ledgerCategoryIcon(category: ExpenseCategory): ImageVector = when (category) {
    ExpenseCategory.FOOD -> Icons.Rounded.Restaurant
    ExpenseCategory.TRAVEL -> Icons.Rounded.DirectionsCar
    ExpenseCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    ExpenseCategory.BILLS -> Icons.Rounded.ReceiptLong
    ExpenseCategory.GROCERIES -> Icons.Rounded.LocalGroceryStore
    ExpenseCategory.OTHER -> Icons.Rounded.Wallet
}
