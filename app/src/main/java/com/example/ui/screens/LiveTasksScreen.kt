package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskWithSubTasks
import com.example.ui.LivePinUiState
import com.example.ui.TaskFilter
import com.example.ui.components.LiveCapsuleHero
import com.example.ui.components.ReminderTaskCard
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright

@Composable
fun LiveTasksScreen(
    uiState: LivePinUiState,
    onSelectFilter: (TaskFilter) -> Unit,
    onCreateNew: () -> Unit,
    onOpenTask: (TaskWithSubTasks) -> Unit,
    onCompleteTask: (Long) -> Unit,
    onTogglePin: (Long, Boolean) -> Unit,
    onFocusInCapsule: (Long) -> Unit,
    onCycleNext: () -> Unit,
    onSnoozeTask: (Long) -> Unit,
    onToggleSubTask: (Long, Boolean) -> Unit,
    onOpenSetup: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tasks = uiState.filteredActiveTasks
    val focusId = uiState.focusTask?.task?.id ?: -1L

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Signature Hero: Live OnePlus / Android 16-17 Status Bar Capsule Mirror
        item(key = "hero_capsule") {
            LiveCapsuleHero(
                focusTask = uiState.focusTask,
                totalPinnedCount = uiState.livePinnedTasks.size,
                completedCount = uiState.completedTasks.size,
                nowMillis = uiState.nowMillis,
                swipeGuardEnabled = uiState.settings.swipeGuardEnabled,
                capabilities = uiState.capabilities,
                onCompleteTask = onCompleteTask,
                onCycleNext = onCycleNext,
                onSnoozeTask = onSnoozeTask,
                onOpenTask = onOpenTask,
                onOpenSetup = onOpenSetup,
                onRequestNotificationPermission = onRequestNotificationPermission
            )
        }

        // Filter Bar
        item(key = "filter_bar") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = uiState.selectedFilter == TaskFilter.ALL_ACTIVE,
                    onClick = { onSelectFilter(TaskFilter.ALL_ACTIVE) },
                    label = {
                        Text("${stringResource(R.string.filter_all_active)} (${uiState.activeTasks.size})")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalCrimson.copy(alpha = 0.18f),
                        selectedLabelColor = SignalCrimsonBright
                    ),
                    modifier = Modifier.testTag("filter_all_chip")
                )

                FilterChip(
                    selected = uiState.selectedFilter == TaskFilter.PINNED_LIVE,
                    onClick = { onSelectFilter(TaskFilter.PINNED_LIVE) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text("${stringResource(R.string.filter_live_pinned)} (${uiState.livePinnedTasks.size})")
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalCrimson.copy(alpha = 0.18f),
                        selectedLabelColor = SignalCrimsonBright
                    ),
                    modifier = Modifier.testTag("filter_pinned_chip")
                )

                FilterChip(
                    selected = uiState.selectedFilter == TaskFilter.SCHEDULED,
                    onClick = { onSelectFilter(TaskFilter.SCHEDULED) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp)
                        )
                    },
                    label = {
                        Text(stringResource(R.string.filter_scheduled))
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SignalCrimson.copy(alpha = 0.18f),
                        selectedLabelColor = SignalCrimsonBright
                    ),
                    modifier = Modifier.testTag("filter_scheduled_chip")
                )
            }
        }

        if (tasks.isEmpty()) {
            item(key = "empty_active") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_livepin_1795794451475),
                            contentDescription = stringResource(R.string.cd_empty_illustration),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(4f / 3f)
                                .clip(RoundedCornerShape(22.dp))
                        )
                        Text(
                            text = stringResource(R.string.empty_active_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.empty_active_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onCreateNew,
                            modifier = Modifier
                                .height(50.dp)
                                .testTag("empty_create_reminder_button"),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SignalCrimson,
                                contentColor = Color.White
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                text = stringResource(R.string.sheet_new_reminder),
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        } else {
            items(tasks, key = { it.task.id }) { item ->
                ReminderTaskCard(
                    item = item,
                    isFocusedInCapsule = item.task.id == focusId && item.task.isLivePinned,
                    nowMillis = uiState.nowMillis,
                    onClick = { onOpenTask(item) },
                    onComplete = { onCompleteTask(item.task.id) },
                    onTogglePin = { pin -> onTogglePin(item.task.id, pin) },
                    onFocusInCapsule = { onFocusInCapsule(item.task.id) },
                    onToggleSubTask = onToggleSubTask
                )
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(88.dp))
        }
    }
}
