package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.os.Build
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.example.LivePinApplication
import com.example.MainActivity
import com.example.R
import com.example.capsule.BudgetTrackerReminderProvider
import com.example.capsule.CapsuleAction
import com.example.capsule.CapsuleButtonTone
import com.example.capsule.CapsuleItem
import com.example.capsule.CountdownTimerReminderProvider
import com.example.capsule.LiveCapsuleRegistry
import com.example.capsule.TaskManagerReminderProvider
import com.example.livealert.LivePinService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Interactive Home Screen Widget mirroring the Live Capsule.
 *
 * Driven directly by [LiveCapsuleRegistry] so it stays completely aligned with the generic
 * [com.example.capsule.ReminderProvider] modules (Task Manager, Budget Tracker, Countdown Timer)
 * and lets users complete tasks, snooze, cycle focus, start timers, or log quick expenses directly
 * from the home screen without opening the full app.
 */
class LiveCapsuleWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        widgetScope.launch {
            try {
                updateWidgetsInternal(context.applicationContext, appWidgetManager, appWidgetIds)
            } catch (e: Exception) {
                Log.e(TAG, "Failed updating Live Capsule widget", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_WIDGET_PROVIDER_COMMAND || action == ACTION_WIDGET_REFRESH) {
            val pendingResult = goAsync()
            widgetScope.launch {
                try {
                    val appContext = context.applicationContext
                    val registry = resolveRegistry(appContext)
                    if (action == ACTION_WIDGET_PROVIDER_COMMAND && registry != null) {
                        val providerId = intent.getStringExtra(EXTRA_PROVIDER_ID).orEmpty()
                        val actionId = intent.getStringExtra(EXTRA_ACTION_ID).orEmpty()
                        val targetId = intent.getStringExtra(EXTRA_TARGET_ID).orEmpty()
                        val payload = intent.getStringExtra(EXTRA_PAYLOAD).orEmpty()
                        if (providerId.isNotEmpty() && actionId.isNotEmpty()) {
                            registry.dispatchAction(
                                CapsuleAction(
                                    providerId = providerId,
                                    actionId = actionId,
                                    targetId = targetId,
                                    payload = payload
                                )
                            )
                        }
                    }
                    val manager = AppWidgetManager.getInstance(appContext)
                    val ids = manager.getAppWidgetIds(
                        ComponentName(appContext, LiveCapsuleWidgetProvider::class.java)
                    )
                    if (ids.isNotEmpty()) {
                        updateWidgetsInternal(appContext, manager, ids)
                    }
                    LivePinService.requestSync(appContext)
                } catch (e: Exception) {
                    Log.e(TAG, "Widget command error ($action)", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }

    private suspend fun updateWidgetsInternal(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val registry = resolveRegistry(context) ?: return
        val now = System.currentTimeMillis()
        val snapshot = registry.getCurrentSnapshot(now)

        val taskItem = snapshot.items.firstOrNull { it.providerId == TaskManagerReminderProvider.PROVIDER_ID }
        val timerItem = snapshot.items.firstOrNull { it.providerId == CountdownTimerReminderProvider.PROVIDER_ID }
        val budgetItem = snapshot.items.firstOrNull { it.providerId == BudgetTrackerReminderProvider.PROVIDER_ID }

        // Headline slot prioritizes active Timer if urgent/finished, otherwise active Tasks, otherwise active Timer
        val headlineItem: CapsuleItem? = when {
            timerItem?.isUrgent == true -> timerItem
            taskItem?.isActiveContent == true -> taskItem
            timerItem?.isActiveContent == true -> timerItem
            else -> taskItem ?: snapshot.primaryItem
        }

        val views = buildRemoteViews(
            context = context,
            headlineItem = headlineItem,
            budgetItem = budgetItem,
            timerItem = timerItem,
            nowMillis = now
        )

        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    private fun buildRemoteViews(
        context: Context,
        headlineItem: CapsuleItem?,
        budgetItem: CapsuleItem?,
        timerItem: CapsuleItem?,
        nowMillis: Long
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_live_capsule)
        val headlineEval = headlineItem?.progress?.evaluateAt(nowMillis)
        val isHeadlineUrgent = headlineItem?.isUrgent == true || headlineEval?.isOverdue == true
        val isBudgetUrgent = budgetItem?.isUrgent == true

        // Translucent glossy glass card background (shifts to subtle crimson tint on urgent/overspend)
        views.setInt(
            R.id.widget_root,
            "setBackgroundResource",
            if (isHeadlineUrgent || isBudgetUrgent) R.drawable.widget_glass_bg_urgent else R.drawable.widget_glass_bg
        )

        // 1. HEADLINE SECTION (Active Task or Running Countdown Timer)
        val accentColor = headlineItem?.accentColorArgb ?: Color.parseColor("#00D49E")
        val badgeText = headlineItem?.badgeSymbol?.take(2)?.ifBlank { "✓" } ?: "✓"
        views.setImageViewBitmap(R.id.widget_task_badge, createGlossyOrbBitmap(accentColor, badgeText))

        views.setTextViewText(
            R.id.widget_task_title,
            headlineItem?.title ?: context.getString(R.string.hero_empty_pill_title)
        )
        views.setTextColor(
            R.id.widget_task_title,
            if (isHeadlineUrgent && !headlineItem?.warningBanner.isNullOrBlank()) {
                Color.parseColor("#FF7A8E")
            } else {
                Color.WHITE
            }
        )

        val subtitleText = buildString {
            append(headlineItem?.subtitle ?: "Tap + to pin a reminder from any app")
            if (headlineItem?.providerId != CountdownTimerReminderProvider.PROVIDER_ID &&
                timerItem?.isActiveContent == true
            ) {
                val tEval = timerItem.progress?.evaluateAt(nowMillis)
                append(" • ⏱ ")
                append(tEval?.collapsedStatOverride ?: timerItem.collapsedStatText)
            }
        }
        views.setTextViewText(R.id.widget_task_subtitle, subtitleText)

        val statText = headlineEval?.collapsedStatOverride
            ?: headlineItem?.collapsedStatText
            ?: "+PIN"
        views.setTextViewText(R.id.widget_task_stat_pill, statText)

        // Tapping header opens main app; tapping + opens quick-add reminder sheet directly
        views.setOnClickPendingIntent(
            R.id.widget_task_header,
            createOpenActivityPendingIntent(context, openQuickAdd = false, openMoney = false, requestCode = 7001)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_quick_pin,
            createOpenActivityPendingIntent(context, openQuickAdd = true, openMoney = false, requestCode = 7002)
        )

        // Progress bar for headline task/timer
        val headlinePct = ((headlineEval?.fraction ?: 0f) * 100f).toInt().coerceIn(0, 100)
        if (headlineItem?.progress != null) {
            if (isHeadlineUrgent) {
                views.setViewVisibility(R.id.widget_task_progress_normal, View.GONE)
                views.setViewVisibility(R.id.widget_task_progress_danger, View.VISIBLE)
                views.setProgressBar(R.id.widget_task_progress_danger, 100, headlinePct.coerceAtLeast(8), false)
            } else {
                views.setViewVisibility(R.id.widget_task_progress_danger, View.GONE)
                views.setViewVisibility(R.id.widget_task_progress_normal, View.VISIBLE)
                views.setProgressBar(R.id.widget_task_progress_normal, 100, headlinePct.coerceAtLeast(8), false)
            }
        } else {
            views.setViewVisibility(R.id.widget_task_progress_normal, View.GONE)
            views.setViewVisibility(R.id.widget_task_progress_danger, View.GONE)
        }

        // 2. PRIMARY ACTION BUTTONS (Mirrors the active ReminderProvider's actions!)
        val actions = headlineItem?.primaryActions.orEmpty()
        val btnIds = intArrayOf(R.id.widget_btn_action_1, R.id.widget_btn_action_2, R.id.widget_btn_action_3)
        if (actions.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_task_actions_row, View.VISIBLE)
            btnIds.forEachIndexed { idx, viewId ->
                val actionBtn = actions.getOrNull(idx)
                if (actionBtn != null) {
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(viewId, actionBtn.label)
                    views.setInt(
                        viewId,
                        "setBackgroundResource",
                        when (actionBtn.tone) {
                            CapsuleButtonTone.POSITIVE -> R.drawable.widget_btn_positive_bg
                            CapsuleButtonTone.DANGER -> R.drawable.widget_btn_danger_bg
                            CapsuleButtonTone.ACCENT, CapsuleButtonTone.NEUTRAL -> R.drawable.widget_btn_neutral_bg
                        }
                    )
                    views.setOnClickPendingIntent(
                        viewId,
                        createProviderActionPendingIntent(context, actionBtn.action, 7100 + idx)
                    )
                } else {
                    // When only 2 task buttons exist, offer a handy one-tap 15m Timer shortcut on slot 3!
                    if (idx == 2 && timerItem != null && !timerItem.isActiveContent) {
                        views.setViewVisibility(viewId, View.VISIBLE)
                        views.setTextViewText(viewId, "⏱ 15m")
                        views.setInt(viewId, "setBackgroundResource", R.drawable.widget_btn_neutral_bg)
                        views.setOnClickPendingIntent(
                            viewId,
                            createProviderActionPendingIntent(
                                context,
                                CapsuleAction(
                                    providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                                    actionId = CountdownTimerReminderProvider.ACTION_START_PRESET,
                                    payload = "15|15m Focus"
                                ),
                                7109
                            )
                        )
                    } else {
                        views.setViewVisibility(viewId, View.GONE)
                    }
                }
            }
        } else {
            // Idle state: offer "+ Pin Reminder" and quick "⏱ 15m" / "⏱ 25m" focus timer starters
            views.setViewVisibility(R.id.widget_task_actions_row, View.VISIBLE)
            views.setViewVisibility(R.id.widget_btn_action_1, View.VISIBLE)
            views.setTextViewText(R.id.widget_btn_action_1, "+ Pin Task")
            views.setInt(R.id.widget_btn_action_1, "setBackgroundResource", R.drawable.widget_btn_positive_bg)
            views.setOnClickPendingIntent(
                R.id.widget_btn_action_1,
                createOpenActivityPendingIntent(context, openQuickAdd = true, openMoney = false, requestCode = 7111)
            )

            views.setViewVisibility(R.id.widget_btn_action_2, View.VISIBLE)
            views.setTextViewText(R.id.widget_btn_action_2, "⏱ 15m")
            views.setInt(R.id.widget_btn_action_2, "setBackgroundResource", R.drawable.widget_btn_neutral_bg)
            views.setOnClickPendingIntent(
                R.id.widget_btn_action_2,
                createProviderActionPendingIntent(
                    context,
                    CapsuleAction(
                        providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                        actionId = CountdownTimerReminderProvider.ACTION_START_PRESET,
                        payload = "15|15m Focus"
                    ),
                    7112
                )
            )

            views.setViewVisibility(R.id.widget_btn_action_3, View.VISIBLE)
            views.setTextViewText(R.id.widget_btn_action_3, "⏱ 25m")
            views.setInt(R.id.widget_btn_action_3, "setBackgroundResource", R.drawable.widget_btn_neutral_bg)
            views.setOnClickPendingIntent(
                R.id.widget_btn_action_3,
                createProviderActionPendingIntent(
                    context,
                    CapsuleAction(
                        providerId = CountdownTimerReminderProvider.PROVIDER_ID,
                        actionId = CountdownTimerReminderProvider.ACTION_START_PRESET,
                        payload = "25|25m Sprint"
                    ),
                    7113
                )
            )
        }

        // 3. UP NEXT QUEUED TASK ROW (Quick switch or one-tap complete!)
        val nextQueued = headlineItem?.queueItems?.firstOrNull()
        if (nextQueued != null) {
            views.setViewVisibility(R.id.widget_up_next_row, View.VISIBLE)
            val tail = nextQueued.trailingText?.let { " • $it" }.orEmpty()
            views.setTextViewText(R.id.widget_up_next_label, "Next: ${nextQueued.label}$tail")
            nextQueued.onClickAction?.let { clickAct ->
                views.setOnClickPendingIntent(
                    R.id.widget_up_next_label,
                    createProviderActionPendingIntent(context, clickAct, 7201)
                )
            }
            if (nextQueued.onCheckAction != null) {
                views.setViewVisibility(R.id.widget_up_next_done_btn, View.VISIBLE)
                views.setOnClickPendingIntent(
                    R.id.widget_up_next_done_btn,
                    createProviderActionPendingIntent(context, nextQueued.onCheckAction, 7202)
                )
            } else {
                views.setViewVisibility(R.id.widget_up_next_done_btn, View.GONE)
            }
        } else {
            views.setViewVisibility(R.id.widget_up_next_row, View.GONE)
        }

        // 4. BUDGET STATUS SECTION (Daily spend, remaining, progress bar & one-tap +50/+100/+200 logging)
        if (budgetItem != null) {
            views.setViewVisibility(R.id.widget_budget_panel, View.VISIBLE)
            views.setInt(
                R.id.widget_budget_panel,
                "setBackgroundResource",
                if (budgetItem.isUrgent) R.drawable.widget_inner_panel_alert_bg else R.drawable.widget_inner_panel_bg
            )
            views.setTextViewText(R.id.widget_budget_title, budgetItem.title)
            views.setTextColor(
                R.id.widget_budget_title,
                if (budgetItem.isUrgent) Color.parseColor("#FFD2DA") else Color.WHITE
            )
            views.setTextViewText(
                R.id.widget_budget_stat,
                budgetItem.progress?.rightLabel ?: budgetItem.subtitle
            )
            views.setOnClickPendingIntent(
                R.id.widget_budget_header,
                createOpenActivityPendingIntent(context, openQuickAdd = false, openMoney = true, requestCode = 7301)
            )

            val budgetPct = ((budgetItem.progress?.fraction ?: 0f) * 100f).toInt().coerceIn(0, 100)
            if (budgetItem.isUrgent) {
                views.setViewVisibility(R.id.widget_budget_progress_normal, View.GONE)
                views.setViewVisibility(R.id.widget_budget_progress_danger, View.VISIBLE)
                views.setProgressBar(R.id.widget_budget_progress_danger, 100, budgetPct.coerceAtLeast(6), false)
            } else {
                views.setViewVisibility(R.id.widget_budget_progress_danger, View.GONE)
                views.setViewVisibility(R.id.widget_budget_progress_normal, View.VISIBLE)
                views.setProgressBar(R.id.widget_budget_progress_normal, 100, budgetPct.coerceAtLeast(4), false)
            }

            val spendBtnIds = intArrayOf(R.id.widget_btn_spend_1, R.id.widget_btn_spend_2, R.id.widget_btn_spend_3)
            val spendActions = budgetItem.primaryActions
            spendBtnIds.forEachIndexed { idx, viewId ->
                val spendBtn = spendActions.getOrNull(idx)
                if (spendBtn != null) {
                    views.setViewVisibility(viewId, View.VISIBLE)
                    views.setTextViewText(viewId, spendBtn.label)
                    views.setInt(
                        viewId,
                        "setBackgroundResource",
                        if (budgetItem.isUrgent) R.drawable.widget_btn_danger_bg else R.drawable.widget_btn_neutral_bg
                    )
                    views.setOnClickPendingIntent(
                        viewId,
                        createProviderActionPendingIntent(context, spendBtn.action, 7400 + idx)
                    )
                } else {
                    views.setViewVisibility(viewId, View.GONE)
                }
            }
        } else {
            views.setViewVisibility(R.id.widget_budget_panel, View.GONE)
        }

        return views
    }

    private fun createOpenActivityPendingIntent(
        context: Context,
        openQuickAdd: Boolean,
        openMoney: Boolean,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openQuickAdd) putExtra(MainActivity.EXTRA_OPEN_QUICK_ADD_REMINDER, true)
            if (openMoney) putExtra(MainActivity.EXTRA_OPEN_MONEY_TAB, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createProviderActionPendingIntent(
        context: Context,
        action: CapsuleAction,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, LiveCapsuleWidgetProvider::class.java).apply {
            this.action = ACTION_WIDGET_PROVIDER_COMMAND
            putExtra(EXTRA_PROVIDER_ID, action.providerId)
            putExtra(EXTRA_ACTION_ID, action.actionId)
            putExtra(EXTRA_TARGET_ID, action.targetId)
            putExtra(EXTRA_PAYLOAD, action.payload)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createGlossyOrbBitmap(accentColor: Int, symbol: String): Bitmap {
        val size = 120
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val cx = size / 2f
        val cy = size / 2f
        val outerR = size * 0.48f
        val orbR = size * 0.42f

        val r = Color.red(accentColor)
        val g = Color.green(accentColor)
        val b = Color.blue(accentColor)

        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, outerR,
                intArrayOf(Color.argb(125, r, g, b), Color.argb(38, r, g, b), Color.TRANSPARENT),
                floatArrayOf(0.55f, 0.82f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, outerR, glowPaint)

        val basePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                cx - orbR, cy - orbR, cx + orbR, cy + orbR,
                Color.argb(240, (r + 54).coerceAtMost(255), (g + 48).coerceAtMost(255), (b + 54).coerceAtMost(255)),
                Color.argb(230, (r * 0.62f).toInt(), (g * 0.62f).toInt(), (b * 0.68f).toInt()),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, orbR, basePaint)

        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx - orbR * 0.28f, cy - orbR * 0.42f, orbR * 1.12f,
                intArrayOf(Color.argb(175, 255, 255, 255), Color.argb(44, 255, 255, 255), Color.TRANSPARENT),
                floatArrayOf(0f, 0.42f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(cx, cy, orbR, sheenPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.8f
            color = Color.argb(170, 255, 255, 255)
        }
        canvas.drawCircle(cx, cy, orbR - 1.4f, rimPaint)

        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            textSize = 44f
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            setShadowLayer(4f, 0f, 2f, Color.argb(95, 0, 0, 0))
        }
        val fm = textPaint.fontMetrics
        canvas.drawText(symbol.take(2), cx, cy - (fm.ascent + fm.descent) / 2f, textPaint)
        return bmp
    }

    private fun resolveRegistry(context: Context): LiveCapsuleRegistry? {
        return (context.applicationContext as? LivePinApplication)?.capsuleRegistry
    }

    companion object {
        private const val TAG = "LiveCapsuleWidget"
        private val widgetScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        const val ACTION_WIDGET_PROVIDER_COMMAND = "com.example.widget.ACTION_PROVIDER_COMMAND"
        const val ACTION_WIDGET_REFRESH = "com.example.widget.ACTION_REFRESH"

        private const val EXTRA_PROVIDER_ID = "extra_widget_provider_id"
        private const val EXTRA_ACTION_ID = "extra_widget_action_id"
        private const val EXTRA_TARGET_ID = "extra_widget_target_id"
        private const val EXTRA_PAYLOAD = "extra_widget_payload"

        /**
         * Requests an immediate asynchronous refresh of all placed Live Capsule widgets.
         */
        fun requestUpdateAll(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val ids = manager.getAppWidgetIds(
                ComponentName(appContext, LiveCapsuleWidgetProvider::class.java)
            )
            if (ids.isEmpty()) return
            val intent = Intent(appContext, LiveCapsuleWidgetProvider::class.java).apply {
                action = ACTION_WIDGET_REFRESH
            }
            runCatching { appContext.sendBroadcast(intent) }
        }

        /**
         * Requests the launcher to pin the Live Capsule widget directly to the Home Screen (Android 8+).
         * Returns true if the system pin request dialog was launched.
         */
        fun requestPinWidget(context: Context): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val manager = AppWidgetManager.getInstance(context)
            if (!manager.isRequestPinAppWidgetSupported) return false
            val provider = ComponentName(context, LiveCapsuleWidgetProvider::class.java)
            return runCatching {
                manager.requestPinAppWidget(provider, null, null)
            }.getOrDefault(false)
        }
    }
}
