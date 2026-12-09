package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskCategory
import com.example.data.TaskPriority
import com.example.data.TaskRecurrence
import com.example.data.TaskWithSubTasks
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class DraftSubTask(
    val id: Long,
    val title: String,
    val isDone: Boolean
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TaskEditorSheet(
    editingTask: TaskWithSubTasks?,
    onDismiss: () -> Unit,
    onSave: (
        existingId: Long?,
        title: String,
        notes: String,
        category: TaskCategory,
        priority: TaskPriority,
        dueAtMillis: Long?,
        isLivePinned: Boolean,
        subTasks: List<Pair<Long, Pair<String, Boolean>>>,
        sourceApp: String,
        recurrence: TaskRecurrence
    ) -> Unit,
    onDelete: ((Long) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(editingTask) { mutableStateOf(editingTask?.task?.title ?: "") }
    var notes by remember(editingTask) { mutableStateOf(editingTask?.task?.notes ?: "") }
    var sourceApp by remember(editingTask) { mutableStateOf(editingTask?.task?.sourceApp ?: "") }
    var category by remember(editingTask) {
        mutableStateOf(editingTask?.task?.category ?: TaskCategory.URGENT)
    }
    var priority by remember(editingTask) {
        mutableStateOf(editingTask?.task?.priority ?: TaskPriority.MEDIUM)
    }
    var isLivePinned by remember(editingTask) {
        mutableStateOf(editingTask?.task?.isLivePinned ?: true)
    }
    var dueAtMillis by remember(editingTask) {
        mutableStateOf(editingTask?.task?.dueAtMillis)
    }
    var recurrence by remember(editingTask) {
        mutableStateOf(editingTask?.task?.recurrence ?: TaskRecurrence.NONE)
    }

    val draftSteps = remember(editingTask) {
        mutableStateListOf<DraftSubTask>().apply {
            editingTask?.orderedSubTasks?.forEach {
                add(DraftSubTask(it.id, it.title, it.isDone))
            }
        }
    }
    var newStepText by remember { mutableStateOf("") }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingPickedDateMillis by remember { mutableStateOf<Long?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (editingTask == null) {
                        stringResource(R.string.sheet_new_reminder)
                    } else {
                        stringResource(R.string.sheet_edit_reminder)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (editingTask != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onDelete(editingTask.task.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("editor_delete_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.action_delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(stringResource(R.string.label_title)) },
                placeholder = { Text(stringResource(R.string.hint_title)) },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_title_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(stringResource(R.string.label_notes)) },
                placeholder = { Text(stringResource(R.string.hint_notes)) },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("editor_notes_input")
            )

            // Live Pin Lock Toggle Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isLivePinned) SignalCrimson.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(
                    1.dp,
                    if (isLivePinned) SignalCrimsonBright.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = null,
                        tint = if (isLivePinned) SignalCrimsonBright else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.label_pin_live_now),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.label_pin_live_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isLivePinned,
                        onCheckedChange = { isLivePinned = it },
                        modifier = Modifier.testTag("editor_pin_live_switch"),
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = SignalCrimson
                        )
                    )
                }
            }

            // Quick Schedule / Live Countdown Presets
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_schedule),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (dueAtMillis != null) {
                        val formatted = SimpleDateFormat("EEE, MMM d • h:mm a", Locale.getDefault())
                            .format(Date(dueAtMillis!!))
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.labelMedium,
                            color = ElectricAmber
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = dueAtMillis == null,
                        onClick = { dueAtMillis = null },
                        label = { Text("No Timer") },
                        modifier = Modifier.testTag("schedule_none_chip")
                    )
                    listOf(
                        "+15m" to 15L,
                        "+30m" to 30L,
                        "+1h" to 60L,
                        "+3h" to 180L
                    ).forEach { (label, mins) ->
                        FilterChip(
                            selected = false,
                            onClick = {
                                dueAtMillis = System.currentTimeMillis() + mins * 60_000L
                            },
                            label = { Text(label) }
                        )
                    }
                    FilterChip(
                        selected = dueAtMillis != null,
                        onClick = { showDatePicker = true },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Pick Date & Time") },
                        modifier = Modifier.testTag("schedule_custom_chip")
                    )
                }

                // Repeat Schedule (Recurring Tasks & Bill Reminders)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = if (recurrence != TaskRecurrence.NONE) MintPulse else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "Repeat / Bill Cycle",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (recurrence != TaskRecurrence.NONE) {
                        Text(
                            text = "Auto-renews ${recurrence.label.lowercase()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintPulse
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskRecurrence.entries.forEach { option ->
                        FilterChip(
                            selected = recurrence == option,
                            onClick = { recurrence = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MintPulse.copy(alpha = 0.2f),
                                selectedLabelColor = MintPulse
                            ),
                            modifier = Modifier.testTag("editor_recurrence_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // Priority Picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.label_priority),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TaskPriority.entries.forEach { option ->
                        val chipColor = when (option) {
                            TaskPriority.HIGH -> SignalCrimsonBright
                            TaskPriority.MEDIUM -> ElectricAmber
                            TaskPriority.LOW -> MintPulse
                        }
                        FilterChip(
                            selected = priority == option,
                            onClick = { priority = option },
                            label = { Text(option.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor.copy(alpha = 0.2f),
                                selectedLabelColor = chipColor
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("editor_priority_${option.name.lowercase()}")
                        )
                    }
                }
            }

            // Category Chips
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.label_category),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    TaskCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }

            // Linked App / Source Reminder Tag (so reminders for WhatsApp, Gmail, Calls, etc. shine in Live Capsule)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Linked App / Source (Optional)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("WhatsApp", "Gmail", "Calendar", "Calls", "Instagram", "Slack", "Medicine", "Bills").forEach { appName ->
                        FilterChip(
                            selected = sourceApp.equals(appName, ignoreCase = true),
                            onClick = {
                                sourceApp = if (sourceApp.equals(appName, ignoreCase = true)) "" else appName
                            },
                            label = { Text(appName) },
                            modifier = Modifier.testTag("editor_source_app_${appName.lowercase()}")
                        )
                    }
                }
                OutlinedTextField(
                    value = sourceApp,
                    onValueChange = { sourceApp = it },
                    placeholder = { Text("Or type any app name (e.g. Telegram, Zoom, Bank)…") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("editor_source_app_input")
                )
            }

            // Checklist Subtasks (powers Android 16/17 Notification.ProgressStyle milestones)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.label_subtasks),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newStepText,
                        onValueChange = { newStepText = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.hint_add_step),
                                style = MaterialTheme.typography.bodySmall
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (newStepText.isNotBlank()) {
                                    draftSteps.add(DraftSubTask(0L, newStepText.trim(), false))
                                    newStepText = ""
                                }
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("editor_step_input")
                    )

                    OutlinedButton(
                        onClick = {
                            if (newStepText.isNotBlank()) {
                                draftSteps.add(DraftSubTask(0L, newStepText.trim(), false))
                                newStepText = ""
                            }
                        },
                        modifier = Modifier
                            .height(54.dp)
                            .testTag("editor_add_step_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.cd_add_step)
                        )
                    }
                }

                draftSteps.forEachIndexed { index, step ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${index + 1}. ${step.title}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { draftSteps.removeAt(index) }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.cd_delete_step),
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            // Primary Submit CTA
            Button(
                onClick = {
                    val trimmed = title.trim()
                    if (trimmed.isNotEmpty()) {
                        if (newStepText.isNotBlank()) {
                            draftSteps.add(DraftSubTask(0L, newStepText.trim(), false))
                        }
                        onSave(
                            editingTask?.task?.id,
                            trimmed,
                            notes.trim(),
                            category,
                            priority,
                            dueAtMillis,
                            isLivePinned,
                            draftSteps.map { it.id to (it.title to it.isDone) },
                            sourceApp.trim(),
                            recurrence
                        )
                        onDismiss()
                    }
                },
                enabled = title.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("editor_save_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = SignalCrimson,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = when {
                        editingTask != null -> stringResource(R.string.action_save)
                        isLivePinned -> stringResource(R.string.action_create_and_pin)
                        else -> stringResource(R.string.action_create_task)
                    },
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = dueAtMillis ?: System.currentTimeMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pendingPickedDateMillis = datePickerState.selectedDateMillis
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) {
                    Text("Next: Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dueAtMillis ?: (System.currentTimeMillis() + 30 * 60_000L)
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE),
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Reminder Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(
                    onClick = {
                        val targetCal = Calendar.getInstance()
                        pendingPickedDateMillis?.let { utcDate ->
                            val utcCal = Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"))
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
                        dueAtMillis = targetCal.timeInMillis
                        showTimePicker = false
                    }
                ) {
                    Text("Set Time")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
