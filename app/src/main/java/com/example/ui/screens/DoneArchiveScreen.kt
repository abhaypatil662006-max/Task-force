package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.TaskWithSubTasks
import com.example.data.WeeklyProductivitySummary
import com.example.ui.components.CompletedTaskCard
import com.example.ui.components.DailyProductivityDashboardCard
import com.example.ui.components.GlossyGlassCard
import com.example.ui.theme.MintPulse

@Composable
fun DoneArchiveScreen(
    completedTasks: List<TaskWithSubTasks>,
    weeklyProductivitySummary: WeeklyProductivitySummary,
    onRestoreTaskLive: (Long) -> Unit,
    onDeleteTask: (Long) -> Unit,
    onClearAllCompleted: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            GlossyGlassCard(
                accentGlow = MintPulse.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "CLEARED FROM BAR",
                            style = MaterialTheme.typography.labelSmall,
                            color = MintPulse
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "${completedTasks.size} completed",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (completedTasks.isNotEmpty()) {
                        OutlinedButton(
                            onClick = onClearAllCompleted,
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("clear_completed_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteSweep,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(stringResource(R.string.action_clear_completed))
                        }
                    }
                }
            }
        }

        item(key = "done_weekly_productivity_dashboard") {
            DailyProductivityDashboardCard(
                summary = weeklyProductivitySummary
            )
        }

        if (completedTasks.isEmpty()) {
            item {
                GlossyGlassCard(
                    accentGlow = MintPulse.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateItem(fadeInSpec = tween(220), fadeOutSpec = tween(180))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 44.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MintPulse.copy(alpha = 0.85f),
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = stringResource(R.string.empty_done_title),
                            style = MaterialTheme.typography.titleLarge,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.empty_done_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            item(key = "done_swipe_hint") {
                Text(
                    text = stringResource(R.string.swipe_hint_done),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp)
                        .testTag("done_swipe_hint_label")
                )
            }
            items(completedTasks, key = { it.task.id }) { item ->
                CompletedTaskCard(
                    item = item,
                    onRestoreLive = { onRestoreTaskLive(item.task.id) },
                    onDelete = { onDeleteTask(item.task.id) },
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

        item {
            Spacer(Modifier.height(96.dp))
        }
    }
}
