package com.example.capsule

import android.content.Context
import android.graphics.Color
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

data class CountdownTimerState(
    val label: String = "Focus Timer",
    val totalDurationMillis: Long = 0L,
    val startMillis: Long = 0L,
    val endMillis: Long = 0L,
    val pausedRemainingMillis: Long = 0L,
    val isRunning: Boolean = false,
    val isPaused: Boolean = false
) {
    val isActive: Boolean
        get() = totalDurationMillis > 0L && (isRunning || isPaused)

    fun remainingAt(nowMillis: Long): Long {
        return when {
            isRunning -> (endMillis - nowMillis).coerceAtLeast(0L)
            isPaused -> pausedRemainingMillis.coerceAtLeast(0L)
            else -> 0L
        }
    }

    fun isFinishedAt(nowMillis: Long): Boolean {
        return isRunning && totalDurationMillis > 0L && nowMillis >= endMillis
    }
}

/**
 * Concrete [ReminderProvider] for the Countdown Timer module.
 * Demonstrates how any independent app module can push a live ticking countdown,
 * pause/resume/+1m/reset controls, and quick timer presets straight to the background
 * floating capsule and in-app capsule purely via the generic [ReminderProvider] interface.
 */
class CountdownTimerReminderProvider(
    context: Context
) : ReminderProvider {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _timerState = MutableStateFlow(loadPersistedState())
    val timerState: StateFlow<CountdownTimerState> = _timerState.asStateFlow()

    override val providerId: String = PROVIDER_ID
    override val displayName: String = "Timer"
    override val description: String = "Live countdown timer with quick presets, pause/resume & +1m controls."
    override val basePriority: Int = 92

    override fun observeCapsuleItem(): Flow<CapsuleItem?> {
        return _timerState.map { state ->
            buildCapsuleItem(state, System.currentTimeMillis())
        }
    }

    override suspend fun getCurrentCapsuleItem(nowMillis: Long): CapsuleItem? {
        val fresh = loadPersistedState()
        _timerState.value = fresh
        return buildCapsuleItem(fresh, nowMillis)
    }

    override suspend fun handleAction(action: CapsuleAction) {
        if (action.providerId != providerId) return
        when (action.actionId) {
            ACTION_START_PRESET -> {
                val parts = action.payload.split("|", limit = 2)
                val minutes = (parts.firstOrNull()?.toIntOrNull() ?: 15).coerceIn(1, 240)
                val label = parts.getOrNull(1)?.trim().orEmpty().ifEmpty { "${minutes}m Countdown" }
                startTimer(minutes, label)
            }

            ACTION_PAUSE -> pauseTimer()
            ACTION_RESUME -> resumeTimer()
            ACTION_ADD_MINUTES -> {
                val mins = (action.payload.toIntOrNull() ?: 1).coerceIn(1, 60)
                addMinutes(mins)
            }

            ACTION_RESTART -> {
                val current = _timerState.value
                val mins = ((current.totalDurationMillis / 60_000L).toInt()).coerceIn(1, 240)
                startTimer(mins, current.label)
            }

            ACTION_RESET -> resetTimer()
        }
    }

    fun startTimer(minutes: Int, label: String = "${minutes}m Countdown") {
        val now = System.currentTimeMillis()
        val durationMillis = minutes.coerceIn(1, 240) * 60_000L
        val next = CountdownTimerState(
            label = label.trim().ifEmpty { "${minutes}m Countdown" },
            totalDurationMillis = durationMillis,
            startMillis = now,
            endMillis = now + durationMillis,
            pausedRemainingMillis = 0L,
            isRunning = true,
            isPaused = false
        )
        persistAndEmit(next)
    }

    fun pauseTimer() {
        val current = _timerState.value
        if (!current.isRunning) return
        val remaining = current.remainingAt(System.currentTimeMillis())
        if (remaining <= 0L) {
            resetTimer()
            return
        }
        persistAndEmit(
            current.copy(
                isRunning = false,
                isPaused = true,
                pausedRemainingMillis = remaining
            )
        )
    }

    fun resumeTimer() {
        val current = _timerState.value
        if (!current.isPaused || current.pausedRemainingMillis <= 0L) return
        val now = System.currentTimeMillis()
        val elapsedSoFar = (current.totalDurationMillis - current.pausedRemainingMillis).coerceAtLeast(0L)
        persistAndEmit(
            current.copy(
                startMillis = now - elapsedSoFar,
                endMillis = now + current.pausedRemainingMillis,
                pausedRemainingMillis = 0L,
                isRunning = true,
                isPaused = false
            )
        )
    }

    fun addMinutes(minutes: Int) {
        val current = _timerState.value
        if (!current.isActive) {
            startTimer(minutes)
            return
        }
        val extraMillis = minutes.coerceIn(1, 60) * 60_000L
        val now = System.currentTimeMillis()
        if (current.isRunning) {
            val baseEnd = current.endMillis.coerceAtLeast(now)
            persistAndEmit(
                current.copy(
                    totalDurationMillis = current.totalDurationMillis + extraMillis,
                    endMillis = baseEnd + extraMillis
                )
            )
        } else {
            persistAndEmit(
                current.copy(
                    totalDurationMillis = current.totalDurationMillis + extraMillis,
                    pausedRemainingMillis = current.pausedRemainingMillis + extraMillis
                )
            )
        }
    }

    fun resetTimer() {
        persistAndEmit(CountdownTimerState())
    }

    private fun buildCapsuleItem(
        state: CountdownTimerState,
        nowMillis: Long
    ): CapsuleItem {
        if (!state.isActive) {
            val presetButtons = listOf(
                5 to "5m Quick",
                15 to "15m Focus",
                25 to "25m Sprint"
            ).map { (mins, label) ->
                CapsuleActionButton(
                    label = "${mins}m",
                    action = CapsuleAction(
                        providerId = providerId,
                        actionId = ACTION_START_PRESET,
                        payload = "$mins|$label"
                    ),
                    tone = CapsuleButtonTone.ACCENT,
                    weight = 1f
                )
            }

            val extraChips = listOf(10, 30, 45, 60).map { mins ->
                CapsuleActionButton(
                    label = if (mins == 60) "1h" else "${mins}m",
                    action = CapsuleAction(
                        providerId = providerId,
                        actionId = ACTION_START_PRESET,
                        payload = "$mins|${if (mins == 60) "1h Session" else "${mins}m Focus"}"
                    ),
                    tone = CapsuleButtonTone.NEUTRAL
                )
            }

            return CapsuleItem(
                providerId = providerId,
                tabLabel = "Timer",
                title = "Countdown Timer Ready",
                subtitle = "Start a live ticking countdown directly in your background capsule.",
                collapsedStatText = "TIMER",
                accentColorArgb = Color.parseColor("#2970FF"),
                badgeSymbol = "T",
                isUrgent = false,
                isActiveContent = false,
                priorityScore = 20,
                primaryActions = presetButtons,
                quickChipsLabel = "MORE:",
                quickChips = extraChips,
                openAppTarget = CapsuleNavigationTarget.MAIN
            )
        }

        val remaining = state.remainingAt(nowMillis)
        val finished = state.isFinishedAt(nowMillis)
        val total = state.totalDurationMillis.coerceAtLeast(1_000L)
        val elapsed = (total - remaining).coerceIn(0L, total)
        val fraction = (elapsed.toFloat() / total.toFloat()).coerceIn(0.03f, 1f)

        val accentColor = when {
            finished -> Color.parseColor("#EB0028")
            state.isPaused -> Color.parseColor("#FFA726")
            else -> Color.parseColor("#2970FF")
        }

        val collapsedStat = when {
            finished -> "DONE"
            state.isPaused -> "PAUSE"
            else -> CapsuleTimeFormat.compactCountdown(remaining)
        }

        val primaryActions = when {
            finished -> listOf(
                CapsuleActionButton(
                    label = "✓ Dismiss",
                    action = CapsuleAction(providerId, ACTION_RESET),
                    tone = CapsuleButtonTone.POSITIVE,
                    weight = 1.2f
                ),
                CapsuleActionButton(
                    label = "+5m",
                    action = CapsuleAction(providerId, ACTION_ADD_MINUTES, payload = "5"),
                    tone = CapsuleButtonTone.NEUTRAL,
                    weight = 0.8f
                ),
                CapsuleActionButton(
                    label = "Restart",
                    action = CapsuleAction(providerId, ACTION_RESTART),
                    tone = CapsuleButtonTone.ACCENT,
                    weight = 0.9f
                )
            )
            state.isPaused -> listOf(
                CapsuleActionButton(
                    label = "Resume",
                    action = CapsuleAction(providerId, ACTION_RESUME),
                    tone = CapsuleButtonTone.POSITIVE,
                    weight = 1.2f
                ),
                CapsuleActionButton(
                    label = "+1m",
                    action = CapsuleAction(providerId, ACTION_ADD_MINUTES, payload = "1"),
                    tone = CapsuleButtonTone.NEUTRAL,
                    weight = 0.8f
                ),
                CapsuleActionButton(
                    label = "Reset",
                    action = CapsuleAction(providerId, ACTION_RESET),
                    tone = CapsuleButtonTone.DANGER,
                    weight = 0.8f
                )
            )
            else -> listOf(
                CapsuleActionButton(
                    label = "Pause",
                    action = CapsuleAction(providerId, ACTION_PAUSE),
                    tone = CapsuleButtonTone.ACCENT,
                    weight = 1.15f
                ),
                CapsuleActionButton(
                    label = "+1m",
                    action = CapsuleAction(providerId, ACTION_ADD_MINUTES, payload = "1"),
                    tone = CapsuleButtonTone.NEUTRAL,
                    weight = 0.85f
                ),
                CapsuleActionButton(
                    label = "Reset",
                    action = CapsuleAction(providerId, ACTION_RESET),
                    tone = CapsuleButtonTone.DANGER,
                    weight = 0.85f
                )
            )
        }

        val quickTap = when {
            finished -> CapsuleAction(providerId, ACTION_RESET)
            state.isPaused -> CapsuleAction(providerId, ACTION_RESUME)
            else -> CapsuleAction(providerId, ACTION_PAUSE)
        }

        return CapsuleItem(
            providerId = providerId,
            tabLabel = when {
                finished -> "Timer !"
                state.isPaused -> "Timer ⏸"
                else -> "Timer"
            },
            title = if (finished) "${state.label} — Time's Up!" else state.label,
            subtitle = when {
                finished -> "Countdown completed • Tap Dismiss or add +5m"
                state.isPaused -> "Paused • ${CapsuleTimeFormat.shortClock(remaining)} remaining"
                else -> "Live countdown • ${CapsuleTimeFormat.shortClock(remaining)} left"
            },
            collapsedStatText = collapsedStat,
            accentColorArgb = accentColor,
            badgeSymbol = if (finished) "!" else "T",
            isUrgent = finished,
            isActiveContent = true,
            priorityScore = if (finished) 130 else basePriority,
            progress = CapsuleProgress(
                fraction = fraction,
                leftLabel = CapsuleTimeFormat.shortClock(elapsed),
                rightLabel = when {
                    finished -> "TIME UP"
                    state.isPaused -> "PAUSED"
                    else -> "${CapsuleTimeFormat.shortClock(remaining)} left"
                },
                startMillis = state.startMillis,
                endMillis = if (state.isRunning) state.endMillis else null,
                isTicking = state.isRunning && !finished,
                isOverdue = finished
            ),
            warningBanner = if (finished) "Countdown finished! Dismiss or extend by +5 minutes." else null,
            quickTapAction = quickTap,
            primaryActions = primaryActions,
            openAppTarget = CapsuleNavigationTarget.MAIN,
            nextUrgentTransitionMillis = if (state.isRunning && !finished) state.endMillis else null
        )
    }

    private fun persistAndEmit(state: CountdownTimerState) {
        prefs.edit()
            .putString(KEY_LABEL, state.label)
            .putLong(KEY_TOTAL_MS, state.totalDurationMillis)
            .putLong(KEY_START_MS, state.startMillis)
            .putLong(KEY_END_MS, state.endMillis)
            .putLong(KEY_PAUSED_REMAINING_MS, state.pausedRemainingMillis)
            .putBoolean(KEY_IS_RUNNING, state.isRunning)
            .putBoolean(KEY_IS_PAUSED, state.isPaused)
            .apply()
        _timerState.value = state
    }

    private fun loadPersistedState(): CountdownTimerState {
        return CountdownTimerState(
            label = prefs.getString(KEY_LABEL, "Focus Timer") ?: "Focus Timer",
            totalDurationMillis = prefs.getLong(KEY_TOTAL_MS, 0L),
            startMillis = prefs.getLong(KEY_START_MS, 0L),
            endMillis = prefs.getLong(KEY_END_MS, 0L),
            pausedRemainingMillis = prefs.getLong(KEY_PAUSED_REMAINING_MS, 0L),
            isRunning = prefs.getBoolean(KEY_IS_RUNNING, false),
            isPaused = prefs.getBoolean(KEY_IS_PAUSED, false)
        )
    }

    companion object {
        const val PROVIDER_ID = "countdown_timer"
        const val ACTION_START_PRESET = "start_preset"
        const val ACTION_PAUSE = "pause"
        const val ACTION_RESUME = "resume"
        const val ACTION_ADD_MINUTES = "add_minutes"
        const val ACTION_RESTART = "restart"
        const val ACTION_RESET = "reset"

        private const val PREFS_NAME = "livepin_countdown_timer"
        private const val KEY_LABEL = "label"
        private const val KEY_TOTAL_MS = "total_ms"
        private const val KEY_START_MS = "start_ms"
        private const val KEY_END_MS = "end_ms"
        private const val KEY_PAUSED_REMAINING_MS = "paused_remaining_ms"
        private const val KEY_IS_RUNNING = "is_running"
        private const val KEY_IS_PAUSED = "is_paused"
    }
}
