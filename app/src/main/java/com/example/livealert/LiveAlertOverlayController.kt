package com.example.livealert

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import com.example.capsule.CapsuleAction
import com.example.capsule.CapsuleButtonTone
import com.example.capsule.CapsuleItem
import com.example.capsule.CapsuleNavigationTarget
import com.example.capsule.CapsuleSnapshot
import com.example.data.CapsuleRightStyle
import com.example.data.LivePinSettings
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Module-agnostic system-wide floating Top-Center Live Capsule renderer.
 *
 * Completely decoupled from Task Manager, Budget Tracker, Countdown Timer, or any other module:
 * it renders arbitrary [CapsuleSnapshot] payloads produced by registered [com.example.capsule.ReminderProvider]
 * instances and dispatches generic [CapsuleAction] commands back to the registry.
 */
class LiveAlertOverlayController(
    private val context: Context,
    private val onDispatchAction: (CapsuleAction) -> Unit,
    private val onSelectProvider: (String) -> Unit,
    private val onOpenApp: (CapsuleNavigationTarget) -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager = context.getSystemService(WindowManager::class.java)

    private var rootContainer: FrameLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var isAdded = false
    private var isExpanded = false

    private var currentSnapshot: CapsuleSnapshot = CapsuleSnapshot()
    private var currentSettings: LivePinSettings = LivePinSettings()
    private var localSelectedProviderId: String? = null
    private var customCollapsedOffsetX: Int = 0
    private var customCollapsedOffsetY: Int? = null

    private var expandedElapsedLabel: TextView? = null
    private var expandedRemainingLabel: TextView? = null
    private var expandedProgressBar: GlowingProgressTrackView? = null
    private var collapsedStatTextView: TextView? = null
    private var collapsedRingView: StaticRingGaugeView? = null

    private val liveTickerRunnable = object : Runnable {
        override fun run() {
            if (!isAdded) return
            updateLiveTimingViews()
            mainHandler.postDelayed(this, 1_000L)
        }
    }

    fun update(
        snapshot: CapsuleSnapshot,
        settings: LivePinSettings
    ) {
        mainHandler.post {
            currentSnapshot = snapshot
            currentSettings = settings

            val canDraw = runCatching { Settings.canDrawOverlays(context) }.getOrDefault(false)
            val shouldShow = settings.floatingIslandOverlayEnabled &&
                canDraw &&
                (snapshot.hasAnyActiveContent || settings.keepPinnedWhenEmpty)

            if (!shouldShow) {
                hideInternal()
                return@post
            }

            if (localSelectedProviderId != null &&
                snapshot.items.none { it.providerId == localSelectedProviderId }
            ) {
                localSelectedProviderId = null
            }

            ensureWindowAttached()
            renderCurrentState(animateTransition = false)
            scheduleLiveTicker()
        }
    }

    fun hide() {
        mainHandler.post { hideInternal() }
    }

    fun destroy() {
        mainHandler.post { hideInternal() }
    }

    private fun activeExpandedItem(): CapsuleItem? {
        val id = localSelectedProviderId ?: currentSnapshot.selectedProviderId
        return id?.let { target -> currentSnapshot.items.firstOrNull { it.providerId == target } }
            ?: currentSnapshot.primaryItem
    }

    private fun hideInternal() {
        mainHandler.removeCallbacks(liveTickerRunnable)
        expandedElapsedLabel = null
        expandedRemainingLabel = null
        expandedProgressBar = null
        collapsedStatTextView = null
        collapsedRingView = null

        val container = rootContainer
        if (isAdded && container != null && windowManager != null) {
            runCatching { windowManager.removeViewImmediate(container) }
                .onFailure { Log.w(TAG, "Failed removing overlay view: ${it.message}") }
        }
        isAdded = false
        isExpanded = false
        rootContainer = null
        layoutParams = null
    }

    private fun ensureWindowAttached() {
        if (isAdded || windowManager == null) return

        val container = object : FrameLayout(context) {
            override fun onTouchEvent(event: MotionEvent): Boolean {
                if (event.action == MotionEvent.ACTION_OUTSIDE && isExpanded) {
                    toggleExpanded(expand = false)
                    return true
                }
                return super.onTouchEvent(event)
            }
        }.apply {
            clipChildren = false
            clipToPadding = false
        }

        val params = createLayoutParams(expanded = isExpanded)
        runCatching {
            windowManager.addView(container, params)
            rootContainer = container
            layoutParams = params
            isAdded = true
        }.onFailure { err ->
            Log.w(TAG, "Unable to attach Live Alert overlay: ${err.message}")
        }
    }

    private fun getTopCutoutRect(): Rect? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && windowManager != null) {
            return runCatching {
                val rect = windowManager.currentWindowMetrics.windowInsets.displayCutout?.boundingRectTop
                if (rect != null && rect.width() > 0 && rect.height() > 0) rect else null
            }.getOrNull()
        }
        return null
    }

    private fun getMinSafeOverlayTopY(): Int {
        val statusBarHeight = getStatusBarHeightPx()
        val cutoutBottom = getTopCutoutRect()?.bottom ?: 0
        return max(statusBarHeight, cutoutBottom) + dp(4)
    }

    private fun createLayoutParams(expanded: Boolean): WindowManager.LayoutParams {
        val dm = context.resources.displayMetrics
        val screenWidthPx = dm.widthPixels
        val screenHeightPx = dm.heightPixels
        val expandedWidthPx = min(screenWidthPx - dp(24), dp(420))

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val minSafeTop = getMinSafeOverlayTopY()
        val maxSafeY = (screenHeightPx - dp(120)).coerceAtLeast(minSafeTop)
        val collapsedY = (customCollapsedOffsetY ?: minSafeTop).coerceIn(minSafeTop, maxSafeY)
        val yOffset = if (expanded) minSafeTop else collapsedY

        return WindowManager.LayoutParams(
            if (expanded) expandedWidthPx else WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = if (expanded) 0 else customCollapsedOffsetX
            y = yOffset
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                runCatching {
                    this.flags = this.flags or WindowManager.LayoutParams.FLAG_BLUR_BEHIND
                    blurBehindRadius = if (expanded) dp(38) else dp(22)
                }
            }
        }
    }

    private fun toggleExpanded(expand: Boolean) {
        if (isExpanded == expand) return
        isExpanded = expand
        val container = rootContainer ?: return
        val wm = windowManager ?: return
        val newParams = createLayoutParams(expanded = isExpanded)
        layoutParams = newParams
        runCatching { wm.updateViewLayout(container, newParams) }
        renderCurrentState(animateTransition = true)
        scheduleLiveTicker()
    }

    private fun renderCurrentState(animateTransition: Boolean) {
        val container = rootContainer ?: return
        expandedElapsedLabel = null
        expandedRemainingLabel = null
        expandedProgressBar = null
        collapsedStatTextView = null
        collapsedRingView = null

        container.removeAllViews()

        val contentView = if (isExpanded) {
            buildExpandedFrostedCard()
        } else {
            buildSteadyCollapsedPill()
        }

        container.addView(contentView)

        if (animateTransition) {
            contentView.alpha = 0.25f
            contentView.scaleX = if (isExpanded) 0.84f else 1.08f
            contentView.scaleY = if (isExpanded) 0.80f else 1.05f
            AnimatorSet().apply {
                playTogether(
                    ObjectAnimator.ofFloat(contentView, View.ALPHA, 0.25f, 1f),
                    ObjectAnimator.ofFloat(contentView, View.SCALE_X, contentView.scaleX, 1f),
                    ObjectAnimator.ofFloat(contentView, View.SCALE_Y, contentView.scaleY, 1f)
                )
                duration = if (isExpanded) 210L else 170L
                interpolator = if (isExpanded) OvershootInterpolator(0.6f) else DecelerateInterpolator()
                start()
            }
        }
    }

    /**
     * Compact, translucent frosted liquid-glass floating pill positioned cleanly below the system
     * status bar (zero overlap with clock, notifications, VoLTE/5G, or battery) and freely draggable.
     */
    private fun buildSteadyCollapsedPill(): View {
        val item = currentSnapshot.primaryItem
        val now = System.currentTimeMillis()
        val evalProgress = item?.progress?.evaluateAt(now)
        val isUrgent = item?.isUrgent == true || evalProgress?.isOverdue == true
        val accentInt = item?.accentColorArgb ?: Color.parseColor("#00D49E")

        val ar = Color.red(accentInt)
        val ag = Color.green(accentInt)
        val ab = Color.blue(accentInt)
        val tintR = (20 + (ar * 0.18f).toInt()).coerceAtMost(255)
        val tintG = (20 + (ag * 0.18f).toInt()).coerceAtMost(255)
        val tintB = (28 + (ab * 0.18f).toInt()).coerceAtMost(255)

        val baseGlass = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            if (isUrgent) {
                intArrayOf(Color.argb(214, 78, 16, 28), Color.argb(204, 44, 10, 18))
            } else {
                intArrayOf(Color.argb(198, tintR, tintG, tintB), Color.argb(192, 14, 14, 22))
            }
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(100).toFloat()
            setStroke(
                dp(1),
                if (isUrgent) Color.argb(185, 255, 78, 106) else Color.argb(92, 255, 255, 255)
            )
        }
        val sheenLayer = GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM,
            intArrayOf(Color.argb(56, 255, 255, 255), Color.TRANSPARENT)
        ).apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(100).toFloat()
        }

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var isDragging = false
        val dragSlopPx = dp(10)

        val pill = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(32)
            )
            setPadding(dp(5), dp(3), dp(8), dp(3))
            background = LayerDrawable(arrayOf(baseGlass, sheenLayer))
            elevation = dp(10).toFloat()
            isClickable = true
            isFocusable = false
            contentDescription = "Expand or drag LivePin capsule"
            setOnTouchListener { _, event ->
                val params = this@LiveAlertOverlayController.layoutParams ?: return@setOnTouchListener false
                val container = rootContainer ?: return@setOnTouchListener false
                val wm = windowManager ?: return@setOnTouchListener false
                val dm = context.resources.displayMetrics

                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downRawX = event.rawX
                        downRawY = event.rawY
                        startX = params.x
                        startY = params.y
                        isDragging = false
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val dx = (event.rawX - downRawX).toInt()
                        val dy = (event.rawY - downRawY).toInt()
                        if (!isDragging && (abs(dx) > dragSlopPx || abs(dy) > dragSlopPx)) {
                            isDragging = true
                        }
                        if (isDragging) {
                            val maxAbsX = ((dm.widthPixels - width).coerceAtLeast(0)) / 2 - dp(6)
                            val minY = getMinSafeOverlayTopY()
                            val maxY = (dm.heightPixels - dp(110)).coerceAtLeast(minY)
                            val nextX = (startX + dx).coerceIn(-maxAbsX.coerceAtLeast(0), maxAbsX.coerceAtLeast(0))
                            val nextY = (startY + dy).coerceIn(minY, maxY)
                            params.x = nextX
                            params.y = nextY
                            customCollapsedOffsetX = nextX
                            customCollapsedOffsetY = nextY
                            runCatching { wm.updateViewLayout(container, params) }
                        }
                        true
                    }
                    MotionEvent.ACTION_UP -> {
                        if (!isDragging) {
                            toggleExpanded(expand = true)
                        }
                        true
                    }
                    else -> false
                }
            }
        }

        // Left: Steady circular emblem
        val badgeView = CircularEmblemView(
            context = context,
            primaryColor = accentInt,
            symbol = item?.badgeSymbol ?: "✓",
            isUrgent = isUrgent
        ).apply {
            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
        }
        pill.addView(badgeView)

        // Compact title / label snippet (max 76dp) so pill stays sleek & narrow with zero overlap
        val compactTitle = TextView(context).apply {
            text = item?.title?.take(14) ?: "LivePin"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            maxWidth = dp(82)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = dp(7)
                marginEnd = dp(7)
            }
        }
        pill.addView(compactTitle)

        // Right: User's chosen steady indicator driven by CapsuleItem
        when (currentSettings.capsuleRightStyle) {
            CapsuleRightStyle.METRIC -> {
                val statLabel = evalProgress?.collapsedStatOverride
                    ?: item?.collapsedStatText
                    ?: "+PIN"
                val statText = TextView(context).apply {
                    text = statLabel
                    setTextColor(if (isUrgent) Color.parseColor("#FFC5CF") else Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(50).toFloat()
                        setColor(if (isUrgent) Color.argb(105, 235, 0, 40) else Color.argb(42, 255, 255, 255))
                        setStroke(dp(1), if (isUrgent) Color.argb(160, 255, 80, 108) else Color.argb(54, 255, 255, 255))
                    }
                }
                collapsedStatTextView = statText
                pill.addView(statText)
            }

            CapsuleRightStyle.PROGRESS_RING -> {
                val ring = StaticRingGaugeView(
                    context = context,
                    ringColor = if (isUrgent) Color.parseColor("#FF4B64") else accentInt,
                    initialProgress = evalProgress?.fraction ?: 1f
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(22), dp(22))
                }
                collapsedRingView = ring
                pill.addView(ring)
            }

            CapsuleRightStyle.QUICK_DONE -> {
                val quickAction = item?.quickTapAction
                val quickBtn = MiniActionChipView(
                    context = context,
                    isAddIcon = quickAction == null
                ).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                    contentDescription = if (quickAction != null) "Quick action" else "Add reminder"
                    setOnClickListener {
                        if (quickAction != null) {
                            onDispatchAction(quickAction)
                        } else {
                            onOpenApp(CapsuleNavigationTarget.QUICK_ADD_REMINDER)
                        }
                    }
                }
                pill.addView(quickBtn)
            }

            CapsuleRightStyle.MINIMAL -> {
                pill.addView(
                    StaticDotView(
                        context = context,
                        dotColor = if (isUrgent) Color.parseColor("#FF4B64") else Color.parseColor("#00E5AC")
                    ).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(10), dp(10)).apply {
                            marginEnd = dp(4)
                        }
                    }
                )
            }
        }

        return pill
    }

    /**
     * Expanded Translucent Frosted Command Card rendered generically for ANY registered [com.example.capsule.ReminderProvider].
     */
    private fun buildExpandedFrostedCard(): View {
        val activeItem = activeExpandedItem()
        val now = System.currentTimeMillis()
        val evalProgress = activeItem?.progress?.evaluateAt(now)
        val isUrgent = activeItem?.isUrgent == true || evalProgress?.isOverdue == true
        val accentInt = activeItem?.accentColorArgb ?: currentSettings.accentPreset.primaryHex.toInt()

        var downY = 0f
        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(14), dp(16), dp(14))
            val ar = Color.red(accentInt)
            val ag = Color.green(accentInt)
            val ab = Color.blue(accentInt)
            val topTintR = (28 + (ar * 0.22f).toInt()).coerceAtMost(255)
            val topTintG = (26 + (ag * 0.22f).toInt()).coerceAtMost(255)
            val topTintB = (34 + (ab * 0.22f).toInt()).coerceAtMost(255)
            val midTintR = (18 + (ar * 0.14f).toInt()).coerceAtMost(255)
            val midTintG = (17 + (ag * 0.14f).toInt()).coerceAtMost(255)
            val midTintB = (24 + (ab * 0.14f).toInt()).coerceAtMost(255)

            val baseGlass = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                if (isUrgent) {
                    intArrayOf(
                        Color.argb(176, 82, 16, 28),
                        Color.argb(158, 46, 10, 18),
                        Color.argb(168, 66, 14, 24)
                    )
                } else {
                    intArrayOf(
                        Color.argb(162, topTintR, topTintG, topTintB),
                        Color.argb(148, midTintR, midTintG, midTintB),
                        Color.argb(158, topTintR, topTintG, topTintB)
                    )
                }
            ).apply {
                cornerRadius = dp(28).toFloat()
                setStroke(
                    dp(1),
                    if (isUrgent) Color.argb(178, 255, 84, 112) else Color.argb(115, 255, 255, 255)
                )
            }
            val topGlossSheen = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(
                    Color.argb(74, 255, 255, 255),
                    Color.argb(18, 255, 255, 255),
                    Color.TRANSPARENT
                )
            ).apply {
                cornerRadius = dp(28).toFloat()
            }
            background = LayerDrawable(arrayOf(baseGlass, topGlossSheen))
            elevation = dp(18).toFloat()
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        downY = event.rawY
                        false
                    }
                    MotionEvent.ACTION_UP -> {
                        if (event.rawY - downY < -dp(26)) {
                            toggleExpanded(expand = false)
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
            }
        }

        // 1. DYNAMIC PROVIDER TAB BAR (Automatically reflects every registered ReminderProvider)
        val tabBar = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        currentSnapshot.items.forEachIndexed { idx, providerItem ->
            val selected = providerItem.providerId == activeItem?.providerId
            tabBar.addView(
                buildProviderTabChip(
                    text = providerItem.tabLabel,
                    selected = selected,
                    accentColor = providerItem.accentColorArgb,
                    marginStartDp = if (idx == 0) 0 else 6
                ) {
                    if (localSelectedProviderId != providerItem.providerId) {
                        localSelectedProviderId = providerItem.providerId
                        onSelectProvider(providerItem.providerId)
                        renderCurrentState(animateTransition = false)
                        scheduleLiveTicker()
                    }
                }
            )
        }

        tabBar.addView(
            ControlIconButtonView(context, 215).apply {
                layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { marginStart = dp(4) }
                contentDescription = "Collapse capsule"
                setOnClickListener { toggleExpanded(expand = false) }
            }
        )
        card.addView(tabBar)

        if (activeItem == null) {
            card.addView(
                TextView(context).apply {
                    text = "No active capsule modules right now."
                    setTextColor(Color.argb(200, 224, 220, 232))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    setPadding(dp(4), dp(8), dp(4), dp(8))
                }
            )
            return card
        }

        // 2. PROVIDER HEADER ROW (Badge Tile + Title + Subtitle)
        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                toggleExpanded(expand = false)
                onOpenApp(activeItem.openAppTarget)
            }
        }

        topRow.addView(
            RoundedEmblemTileView(
                context = context,
                accentColor = accentInt,
                symbol = activeItem.badgeSymbol ?: activeItem.tabLabel.firstOrNull()?.uppercase() ?: "L"
            ).apply {
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            }
        )

        val titleCol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(12)
            }
        }
        titleCol.addView(
            TextView(context).apply {
                text = activeItem.title
                setTextColor(if (isUrgent && !activeItem.warningBanner.isNullOrBlank()) Color.parseColor("#FF6B81") else Color.WHITE)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }
        )
        titleCol.addView(
            TextView(context).apply {
                text = activeItem.subtitle
                setTextColor(if (isUrgent) Color.parseColor("#FF93A3") else Color.argb(198, 224, 220, 232))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                setPadding(0, dp(2), 0, 0)
            }
        )
        topRow.addView(titleCol)
        card.addView(topRow)

        // 3. GENERIC PROGRESS TRACK + TIMESTAMPS (Auto-ticks if progress.isTicking == true)
        if (activeItem.progress != null && evalProgress != null) {
            val progressBar = GlowingProgressTrackView(
                context = context,
                glowColor = if (evalProgress.isOverdue) Color.parseColor("#FF3B56") else accentInt
            ).apply {
                setProgress(evalProgress.fraction)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(12)
                ).apply { topMargin = dp(12) }
            }
            expandedProgressBar = progressBar
            card.addView(progressBar)

            val timeRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            }
            val leftTimeView = TextView(context).apply {
                text = evalProgress.leftLabel
                setTextColor(Color.argb(185, 220, 216, 228))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.MONOSPACE
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            expandedElapsedLabel = leftTimeView
            timeRow.addView(leftTimeView)

            val rightTimeView = TextView(context).apply {
                text = evalProgress.rightLabel
                setTextColor(if (evalProgress.isOverdue) Color.parseColor("#FF5C74") else Color.argb(215, 235, 232, 242))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
                gravity = Gravity.END
            }
            expandedRemainingLabel = rightTimeView
            timeRow.addView(rightTimeView)
            card.addView(timeRow)
        }

        // 4. OPTIONAL URGENT / OVERSPEND WARNING BANNER
        if (!activeItem.warningBanner.isNullOrBlank()) {
            card.addView(
                TextView(context).apply {
                    text = activeItem.warningBanner
                    setTextColor(Color.parseColor("#FFD2DA"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(14).toFloat()
                        setColor(Color.argb(78, 235, 0, 40))
                        setStroke(dp(1), Color.argb(150, 255, 75, 100))
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(10) }
                }
            )
        }

        // 5. GENERIC PRIMARY ACTION BUTTONS (Defined purely by the ReminderProvider)
        if (activeItem.primaryActions.isNotEmpty()) {
            val actionsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
            }
            activeItem.primaryActions.forEachIndexed { idx, btn ->
                actionsRow.addView(
                    TextView(context).apply {
                        text = btn.label
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                        gravity = Gravity.CENTER
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        setPadding(dp(10), dp(10), dp(10), dp(10))
                        background = buildButtonToneBackground(btn.tone, accentInt)
                        layoutParams = LinearLayout.LayoutParams(
                            0,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            btn.weight
                        ).apply {
                            if (idx > 0) marginStart = dp(8)
                        }
                        setOnClickListener { onDispatchAction(btn.action) }
                    }
                )
            }
            card.addView(actionsRow)
        } else if (!activeItem.isActiveContent) {
            card.addView(
                TextView(context).apply {
                    text = "+ Pin Any App Reminder"
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    setPadding(dp(12), dp(10), dp(12), dp(10))
                    background = buildButtonToneBackground(CapsuleButtonTone.ACCENT, accentInt)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(12) }
                    setOnClickListener {
                        toggleExpanded(expand = false)
                        onOpenApp(activeItem.openAppTarget)
                    }
                }
            )
        }

        // 6. OPTIONAL QUICK CHIPS ROW (e.g., quick timer presets)
        if (activeItem.quickChips.isNotEmpty()) {
            val chipsRow = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            if (!activeItem.quickChipsLabel.isNullOrBlank()) {
                chipsRow.addView(
                    TextView(context).apply {
                        text = activeItem.quickChipsLabel
                        setTextColor(Color.argb(150, 210, 206, 218))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                        typeface = Typeface.MONOSPACE
                        setPadding(0, 0, dp(6), 0)
                    }
                )
            }
            activeItem.quickChips.forEach { chip ->
                chipsRow.addView(
                    TextView(context).apply {
                        text = chip.label
                        setTextColor(Color.WHITE)
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                        typeface = Typeface.MONOSPACE
                        setPadding(dp(8), dp(4), dp(8), dp(4))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = dp(12).toFloat()
                            setColor(Color.argb(30, 255, 255, 255))
                        }
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { marginEnd = dp(6) }
                        setOnClickListener { onDispatchAction(chip.action) }
                    }
                )
            }
            card.addView(chipsRow)
        }

        // 7. OPTIONAL QUEUE / SECONDARY LIST
        if (activeItem.queueItems.isNotEmpty()) {
            val queueBox = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                setPadding(dp(10), dp(8), dp(10), dp(6))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.argb(22, 255, 255, 255))
                    setStroke(dp(1), Color.argb(26, 255, 255, 255))
                }
            }
            if (!activeItem.queueSectionTitle.isNullOrBlank()) {
                queueBox.addView(
                    TextView(context).apply {
                        text = activeItem.queueSectionTitle
                        setTextColor(Color.argb(148, 210, 206, 218))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f)
                        typeface = Typeface.MONOSPACE
                        setPadding(dp(4), 0, 0, dp(4))
                    }
                )
            }
            activeItem.queueItems.forEach { qItem ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(4), dp(4), dp(2), dp(4))
                    qItem.onClickAction?.let { clickAct ->
                        setOnClickListener { onDispatchAction(clickAct) }
                    }
                }
                row.addView(
                    TextView(context).apply {
                        text = qItem.label
                        setTextColor(if (qItem.isHighlighted) Color.parseColor("#FFD6DE") else Color.argb(232, 240, 238, 245))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }
                )
                if (!qItem.trailingText.isNullOrBlank()) {
                    row.addView(
                        TextView(context).apply {
                            text = qItem.trailingText
                            setTextColor(Color.argb(180, 210, 206, 224))
                            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                            typeface = Typeface.MONOSPACE
                            setPadding(dp(6), 0, dp(6), 0)
                        }
                    )
                }
                qItem.onCheckAction?.let { checkAct ->
                    row.addView(
                        MiniActionChipView(context, isAddIcon = false).apply {
                            layoutParams = LinearLayout.LayoutParams(dp(24), dp(24))
                            contentDescription = "Complete ${qItem.label}"
                            setOnClickListener { onDispatchAction(checkAct) }
                        }
                    )
                }
                queueBox.addView(row)
            }
            card.addView(queueBox)
        }

        // 8. COMPACT CROSS-MODULE STATUS FOOTER (Shows another active module if available)
        val secondaryActive = currentSnapshot.activeItems.firstOrNull { it.providerId != activeItem.providerId }
        if (secondaryActive != null) {
            val strip = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                setPadding(dp(10), dp(7), dp(10), dp(7))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(if (secondaryActive.isUrgent) Color.argb(66, 235, 0, 40) else Color.argb(24, 255, 255, 255))
                    setStroke(dp(1), if (secondaryActive.isUrgent) Color.argb(140, 255, 75, 100) else Color.argb(32, 255, 255, 255))
                }
                setOnClickListener {
                    localSelectedProviderId = secondaryActive.providerId
                    onSelectProvider(secondaryActive.providerId)
                    renderCurrentState(animateTransition = false)
                    scheduleLiveTicker()
                }
            }
            strip.addView(
                TextView(context).apply {
                    text = "${secondaryActive.tabLabel}: ${secondaryActive.title}"
                    setTextColor(if (secondaryActive.isUrgent) Color.parseColor("#FFD2DA") else Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                    typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
            )
            strip.addView(
                TextView(context).apply {
                    text = secondaryActive.collapsedStatText
                    setTextColor(Color.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                    typeface = Typeface.MONOSPACE
                    setPadding(dp(7), dp(2), dp(7), dp(2))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = dp(10).toFloat()
                        setColor(Color.argb(40, 255, 255, 255))
                    }
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { marginStart = dp(6) }
                }
            )
            card.addView(strip)
        }

        return card
    }

    private fun buildProviderTabChip(
        text: String,
        selected: Boolean,
        accentColor: Int,
        marginStartDp: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            this.text = text
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = Typeface.create("sans-serif-medium", if (selected) Typeface.BOLD else Typeface.NORMAL)
            gravity = Gravity.CENTER
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setPadding(dp(8), dp(7), dp(8), dp(7))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(12).toFloat()
                if (selected) {
                    setColor(Color.argb(84, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                    setStroke(dp(1), Color.argb(180, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor)))
                } else {
                    setColor(Color.argb(24, 255, 255, 255))
                    setStroke(dp(1), Color.argb(36, 255, 255, 255))
                }
            }
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (marginStartDp > 0) marginStart = dp(marginStartDp)
            }
            setOnClickListener { onClick() }
        }
    }

    private fun buildButtonToneBackground(tone: CapsuleButtonTone, accentInt: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(14).toFloat()
            when (tone) {
                CapsuleButtonTone.POSITIVE -> {
                    setColor(Color.argb(76, 0, 229, 172))
                    setStroke(dp(1), Color.argb(165, 0, 229, 172))
                }
                CapsuleButtonTone.ACCENT -> {
                    setColor(Color.argb(90, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                    setStroke(dp(1), Color.argb(175, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt)))
                }
                CapsuleButtonTone.DANGER -> {
                    setColor(Color.argb(78, 235, 0, 40))
                    setStroke(dp(1), Color.argb(165, 255, 75, 100))
                }
                CapsuleButtonTone.NEUTRAL -> {
                    setColor(Color.argb(38, 255, 255, 255))
                    setStroke(dp(1), Color.argb(60, 255, 255, 255))
                }
            }
        }
    }

    private fun updateLiveTimingViews() {
        val now = System.currentTimeMillis()

        // Update collapsed pill ticking stat / ring if primary item has a ticking progress
        val primary = currentSnapshot.primaryItem
        val primaryEval = primary?.progress?.evaluateAt(now)
        if (primaryEval != null) {
            primaryEval.collapsedStatOverride?.let { stat ->
                collapsedStatTextView?.text = stat
            }
            collapsedRingView?.setProgress(primaryEval.fraction)
        }

        // Update expanded card ticking progress track & labels
        val expandedItem = activeExpandedItem()
        val expandedEval = expandedItem?.progress?.evaluateAt(now) ?: return
        expandedElapsedLabel?.text = expandedEval.leftLabel
        expandedRemainingLabel?.text = expandedEval.rightLabel
        expandedProgressBar?.setProgress(expandedEval.fraction)
    }

    private fun scheduleLiveTicker() {
        mainHandler.removeCallbacks(liveTickerRunnable)
        val anyTicking = currentSnapshot.items.any { it.progress?.isTicking == true }
        if (isAdded && anyTicking) {
            mainHandler.postDelayed(liveTickerRunnable, 1_000L)
        }
    }

    private fun getStatusBarHeightPx(): Int {
        val resId = context.resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resId > 0) context.resources.getDimensionPixelSize(resId) else dp(34)
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    // -------------------------------------------------------------------------
    // Calm, steady Canvas views (zero infinite animation / jitter)
    // -------------------------------------------------------------------------

    private class CircularEmblemView(
        context: Context,
        private val primaryColor: Int,
        private val symbol: String,
        private val isUrgent: Boolean
    ) : View(context) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val r = min(w, h) / 2f
            val cx = w / 2f
            val cy = h / 2f

            val base = if (isUrgent) Color.parseColor("#EB0028") else primaryColor
            bgPaint.shader = LinearGradient(
                0f, 0f, w, h,
                brighten(base),
                base,
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(cx, cy, r, bgPaint)

            textPaint.textSize = r * 1.05f
            val fm = textPaint.fontMetrics
            val baseline = cy - (fm.ascent + fm.descent) / 2f
            canvas.drawText(symbol.take(2), cx, baseline, textPaint)
        }
    }

    private class StaticRingGaugeView(
        context: Context,
        ringColor: Int,
        initialProgress: Float
    ) : View(context) {
        private var progress = initialProgress
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(54, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = ringColor
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
        }
        private val rect = RectF()

        fun setProgress(value: Float) {
            val clamped = value.coerceIn(0.05f, 1f)
            if (abs(clamped - progress) > 0.005f) {
                progress = clamped
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            val stroke = width * 0.14f
            trackPaint.strokeWidth = stroke
            fillPaint.strokeWidth = stroke
            val inset = stroke / 2f + 1f
            rect.set(inset, inset, width - inset, height - inset)
            canvas.drawArc(rect, 0f, 360f, false, trackPaint)
            canvas.drawArc(rect, -90f, 360f * progress.coerceIn(0.08f, 1f), false, fillPaint)
        }
    }

    private class StaticDotView(
        context: Context,
        dotColor: Int
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = dotColor
            style = Paint.Style.FILL
        }

        override fun onDraw(canvas: Canvas) {
            val r = min(width, height) / 2f
            canvas.drawCircle(width / 2f, height / 2f, r, paint)
        }
    }

    private class RoundedEmblemTileView(
        context: Context,
        private val accentColor: Int,
        private val symbol: String
    ) : View(context) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(72, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
        }
        private val rect = RectF()

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val corner = w * 0.28f
            rect.set(1f, 1f, w - 1f, h - 1f)

            bgPaint.shader = LinearGradient(
                0f, 0f, w, h,
                brighten(accentColor),
                darken(accentColor),
                Shader.TileMode.CLAMP
            )
            canvas.drawRoundRect(rect, corner, corner, bgPaint)
            canvas.drawRoundRect(rect, corner, corner, strokePaint)

            textPaint.textSize = w * 0.44f
            val fm = textPaint.fontMetrics
            canvas.drawText(symbol.take(2), w / 2f, h / 2f - (fm.ascent + fm.descent) / 2f, textPaint)
        }
    }

    private class GlowingProgressTrackView(
        context: Context,
        private val glowColor: Int
    ) : View(context) {
        private var progress = 0.25f
        private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(68, 255, 255, 255)
            style = Paint.Style.FILL
        }
        private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, Color.red(glowColor), Color.green(glowColor), Color.blue(glowColor))
            style = Paint.Style.FILL
        }
        private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }

        fun setProgress(value: Float) {
            val clamped = value.coerceIn(0.03f, 1f)
            if (abs(clamped - progress) > 0.002f) {
                progress = clamped
                invalidate()
            }
        }

        override fun onDraw(canvas: Canvas) {
            val w = width.toFloat()
            val h = height.toFloat()
            val trackH = h * 0.34f
            val top = (h - trackH) / 2f
            val radius = trackH / 2f

            canvas.drawRoundRect(0f, top, w, top + trackH, radius, radius, trackPaint)

            val fillW = max(trackH * 1.4f, w * progress)
            val haloPad = trackH * 0.55f
            canvas.drawRoundRect(
                0f,
                (top - haloPad).coerceAtLeast(0f),
                fillW,
                (top + trackH + haloPad).coerceAtMost(h),
                radius * 1.8f,
                radius * 1.8f,
                glowPaint
            )
            canvas.drawRoundRect(0f, top, fillW, top + trackH, radius, radius, fillPaint)
        }
    }

    private class ControlIconButtonView(
        context: Context,
        iconAlpha: Int
    ) : View(context) {
        private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(iconAlpha, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val s = min(width, height) * 0.24f
            paint.strokeWidth = s * 0.30f
            val p = Path().apply {
                moveTo(cx - s * 0.72f, cy + s * 0.24f)
                lineTo(cx, cy - s * 0.36f)
                lineTo(cx + s * 0.72f, cy + s * 0.24f)
            }
            canvas.drawPath(p, paint)
        }
    }

    private class MiniActionChipView(
        context: Context,
        private val isAddIcon: Boolean = false
    ) : View(context) {
        private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(58, 0, 229, 172)
            style = Paint.Style.FILL
        }
        private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(145, 0, 229, 172)
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        private val iconPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#00E5AC")
            style = Paint.Style.STROKE
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

        override fun onDraw(canvas: Canvas) {
            val cx = width / 2f
            val cy = height / 2f
            val r = min(width, height) / 2f - 1.5f
            canvas.drawCircle(cx, cy, r, bgPaint)
            canvas.drawCircle(cx, cy, r, rimPaint)
            iconPaint.strokeWidth = r * 0.22f
            if (isAddIcon) {
                canvas.drawLine(cx - r * 0.36f, cy, cx + r * 0.36f, cy, iconPaint)
                canvas.drawLine(cx, cy - r * 0.36f, cx, cy + r * 0.36f, iconPaint)
            } else {
                val p = Path().apply {
                    moveTo(cx - r * 0.34f, cy + r * 0.02f)
                    lineTo(cx - r * 0.06f, cy + r * 0.28f)
                    lineTo(cx + r * 0.36f, cy - r * 0.24f)
                }
                canvas.drawPath(p, iconPaint)
            }
        }
    }

    companion object {
        private const val TAG = "LiveAlertOverlay"

        private fun brighten(color: Int): Int {
            val r = min(255, Color.red(color) + 46)
            val g = min(255, Color.green(color) + 38)
            val b = min(255, Color.blue(color) + 42)
            return Color.rgb(r, g, b)
        }

        private fun darken(color: Int): Int {
            val r = max(0, Color.red(color) - 46)
            val g = max(0, Color.green(color) - 40)
            val b = max(0, Color.blue(color) - 40)
            return Color.rgb(r, g, b)
        }
    }
}
