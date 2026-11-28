package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.capsule.CapsuleAction
import com.example.capsule.CapsuleButtonTone
import com.example.capsule.CapsuleItem
import com.example.capsule.CapsuleNavigationTarget
import com.example.capsule.CapsuleSnapshot
import com.example.data.CapsuleRightStyle
import com.example.data.TaskPriority
import com.example.livealert.LiveCapabilitiesStatus
import com.example.livealert.LiveDiagnostics
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.SignalCrimson
import com.example.ui.theme.SignalCrimsonBright

private const val MODE_QUICK_PIN_APP = "__quick_pin_app__"

private val QUICK_APP_PRESETS = listOf(
    "WhatsApp", "Gmail", "Calendar", "Calls", "Instagram", "Slack", "Medicine", "Bills"
)

/**
 * Module-agnostic in-app Dynamic Camera Capsule driven purely by [CapsuleSnapshot]
 * from registered [com.example.capsule.ReminderProvider] instances (Task Manager, Budget Tracker,
 * Countdown Timer, or any future module).
 */
@Composable
fun DynamicCameraCapsule(
    capsuleSnapshot: CapsuleSnapshot,
    nowMillis: Long,
    capabilities: LiveCapabilitiesStatus?,
    onDispatchAction: (CapsuleAction) -> Unit,
    onSelectProvider: (String) -> Unit,
    onQuickAddAppReminder: (title: String, sourceApp: String, dueAtMillis: Long?, priority: TaskPriority) -> Unit,
    onSelectCapsuleRightStyle: (CapsuleRightStyle) -> Unit,
    onOpenTarget: (CapsuleNavigationTarget) -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isExpanded by rememberSaveable { mutableStateOf(false) }
    var showQuickPinComposer by rememberSaveable { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val style = LocalLivePinStyle.current

    BackHandler(enabled = isExpanded) {
        isExpanded = false
        showQuickPinComposer = false
    }

    val primaryItem = capsuleSnapshot.primaryItem
    val expandedItem = capsuleSnapshot.selectedItem ?: primaryItem
    val displayItem = if (isExpanded) expandedItem else primaryItem
    val evalProgress = displayItem?.progress?.evaluateAt(nowMillis)
    val isUrgent = displayItem?.isUrgent == true || evalProgress?.isOverdue == true

    val animatedProgress by animateFloatAsState(
        targetValue = (evalProgress?.fraction ?: 1f).coerceIn(0.03f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "capsule_progress_anim"
    )

    val cornerRadius by animateDpAsState(
        targetValue = if (isExpanded) 28.dp else 50.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "capsule_corner_radius"
    )

    val activeAccent by animateColorAsState(
        targetValue = when {
            showQuickPinComposer && isExpanded -> ElectricAmber
            isUrgent -> SignalCrimsonBright
            displayItem != null -> Color(displayItem.accentColorArgb)
            else -> MintPulse
        },
        animationSpec = tween(320),
        label = "capsule_accent"
    )

    val needsPermission = capabilities != null && !capabilities.isFullyReadyForLiveAction
    var dragAccumulated by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 14.dp, vertical = 6.dp)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            activeAccent.copy(
                                alpha = ((if (isExpanded) 0.22f else 0.12f) * style.glossMultiplier).coerceAtMost(0.32f)
                            ),
                            Color.Transparent
                        ),
                        center = Offset(size.width / 2f, size.height * 0.45f),
                        radius = size.width * (if (isExpanded) 0.56f else 0.36f)
                    ),
                    radius = size.width * (if (isExpanded) 0.56f else 0.36f),
                    center = Offset(size.width / 2f, size.height * 0.45f)
                )
            },
        contentAlignment = Alignment.TopCenter
    ) {
        val capsuleShape = RoundedCornerShape(cornerRadius)

        Box(
            modifier = Modifier
                .then(
                    if (isExpanded) {
                        Modifier
                            .fillMaxWidth()
                            .widthIn(max = 520.dp)
                    } else {
                        Modifier.widthIn(min = 216.dp, max = 338.dp)
                    }
                )
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = 0.78f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
                .shadow(
                    elevation = if (isExpanded) 24.dp else 12.dp,
                    shape = capsuleShape,
                    ambientColor = activeAccent,
                    spotColor = activeAccent
                )
                .clip(capsuleShape)
                .background(
                    if (isExpanded) {
                        if (isUrgent && !showQuickPinComposer) {
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color(0xC24C0E1A),
                                    Color(0xB4280810),
                                    Color(0xBC3D0C16)
                                )
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(
                                    activeAccent.copy(alpha = 0.20f).compositeOver(Color(0xB8211E2B)),
                                    activeAccent.copy(alpha = 0.12f).compositeOver(Color(0xAC14121C)),
                                    activeAccent.copy(alpha = 0.18f).compositeOver(Color(0xB61E1A27))
                                )
                            )
                        }
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF07070A), Color(0xFF000000))
                        )
                    }
                )
                .drawWithContent {
                    drawContent()
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (isExpanded) 0.20f else 0.09f),
                                Color.White.copy(alpha = if (isExpanded) 0.04f else 0.0f),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.36f
                        )
                    )
                }
                .border(
                    width = if (isExpanded) 1.15.dp else 1.dp,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (isExpanded) 0.32f else 0.18f),
                            if (isUrgent) SignalCrimsonBright.copy(alpha = 0.52f)
                            else Color.White.copy(alpha = 0.10f)
                        )
                    ),
                    shape = capsuleShape
                )
                .pointerInput(isExpanded) {
                    detectVerticalDragGestures(
                        onDragStart = { dragAccumulated = 0f },
                        onVerticalDrag = { _, dragAmount ->
                            dragAccumulated += dragAmount
                            if (!isExpanded && dragAccumulated > 34f) {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                }
                                showQuickPinComposer = false
                                isExpanded = true
                                dragAccumulated = 0f
                            } else if (isExpanded && dragAccumulated < -34f) {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                isExpanded = false
                                showQuickPinComposer = false
                                dragAccumulated = 0f
                            }
                        }
                    )
                }
                .testTag("dynamic_camera_capsule")
        ) {
            AnimatedContent(
                targetState = isExpanded,
                transitionSpec = {
                    (fadeIn(tween(190)) + scaleIn(
                        initialScale = 0.94f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )) togetherWith (fadeOut(tween(120)) + scaleOut(targetScale = 0.96f))
                },
                label = "capsule_expand_collapse"
            ) { expanded ->
                if (!expanded) {
                    SteadyCameraPill(
                        item = primaryItem,
                        nowMillis = nowMillis,
                        progressFraction = animatedProgress,
                        rightStyle = style.capsuleRightStyle,
                        accentColor = activeAccent,
                        onExpand = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            showQuickPinComposer = false
                            isExpanded = true
                        },
                        onQuickTapAction = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            val quickAct = primaryItem?.quickTapAction
                            if (quickAct != null) {
                                onDispatchAction(quickAct)
                            } else {
                                showQuickPinComposer = true
                                isExpanded = true
                            }
                        }
                    )
                } else {
                    ExpandedProviderCommandCard(
                        snapshot = capsuleSnapshot,
                        activeItem = expandedItem,
                        showQuickPinComposer = showQuickPinComposer,
                        onSelectProviderTab = { providerId ->
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            if (providerId == MODE_QUICK_PIN_APP) {
                                showQuickPinComposer = true
                            } else {
                                showQuickPinComposer = false
                                onSelectProvider(providerId)
                            }
                        },
                        animatedProgress = animatedProgress,
                        accentColor = activeAccent,
                        nowMillis = nowMillis,
                        needsPermission = needsPermission,
                        capabilities = capabilities,
                        selectedRightStyle = style.capsuleRightStyle,
                        onSelectRightStyle = onSelectCapsuleRightStyle,
                        onMinimize = {
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            }
                            isExpanded = false
                            showQuickPinComposer = false
                        },
                        onDispatchAction = { act ->
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onDispatchAction(act)
                        },
                        onQuickAddAppReminder = { title, appName, dueMillis, priority ->
                            if (style.hapticsEnabled) {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            onQuickAddAppReminder(title, appName, dueMillis, priority)
                            showQuickPinComposer = false
                        },
                        onOpenTarget = { target ->
                            isExpanded = false
                            showQuickPinComposer = false
                            onOpenTarget(target)
                        },
                        onRequestNotificationPermission = onRequestNotificationPermission
                    )
                }
            }
        }
    }
}

@Composable
private fun SteadyCameraPill(
    item: CapsuleItem?,
    nowMillis: Long,
    progressFraction: Float,
    rightStyle: CapsuleRightStyle,
    accentColor: Color,
    onExpand: () -> Unit,
    onQuickTapAction: () -> Unit
) {
    val eval = item?.progress?.evaluateAt(nowMillis)
    val isUrgent = item?.isUrgent == true || eval?.isOverdue == true
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .springPressScale(pressedScale = 0.97f, interactionSource = interactionSource)
            .clickable(
                interactionSource = interactionSource,
                indication = androidx.compose.material3.ripple(color = Color.White),
                onClick = onExpand
            )
            .padding(start = 7.dp, end = 10.dp, top = 6.dp, bottom = 6.dp)
            .testTag("camera_capsule_minimized"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Left: Steady circular provider emblem
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(accentColor, accentColor.copy(alpha = 0.72f))
                    )
                )
                .border(0.8.dp, Color.White.copy(alpha = 0.34f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = (item?.badgeSymbol ?: "✓").take(2),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.ExtraBold,
                color = Color.White
            )
        }

        // Middle: Concise live headline + subtitle from primary ReminderProvider
        Column(
            modifier = Modifier.weight(1f, fill = false),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = item?.title ?: "LivePin Ready",
                style = MaterialTheme.typography.labelLarge,
                color = if (isUrgent && item?.warningBanner != null) SignalCrimsonBright else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val subText = if (eval != null && item?.progress?.isTicking == true) {
                "${item.tabLabel} • ${eval.rightLabel}"
            } else {
                item?.subtitle ?: "Tap to open live modules"
            }
            Text(
                text = subText,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (isUrgent) SignalCrimsonBright else Color(0xFFB4B4C6),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Right: User's chosen steady indicator
        when (rightStyle) {
            CapsuleRightStyle.METRIC -> {
                val statText = eval?.collapsedStatOverride ?: item?.collapsedStatText ?: "+PIN"
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isUrgent) SignalCrimson.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.14f),
                    border = BorderStroke(
                        0.8.dp,
                        if (isUrgent) SignalCrimsonBright.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.22f)
                    )
                ) {
                    Text(
                        text = statText,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isUrgent) Color(0xFFFFC5CF) else Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            CapsuleRightStyle.PROGRESS_RING -> {
                StaticRingIndicator(
                    progress = progressFraction,
                    ringColor = if (isUrgent) SignalCrimsonBright else accentColor,
                    modifier = Modifier.size(26.dp)
                )
            }

            CapsuleRightStyle.QUICK_DONE -> {
                val hasAction = item?.quickTapAction != null
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasAction) MintPulse.copy(alpha = 0.24f) else accentColor.copy(alpha = 0.24f)
                        )
                        .border(
                            1.dp,
                            if (hasAction) MintPulse.copy(alpha = 0.65f) else accentColor.copy(alpha = 0.65f),
                            CircleShape
                        )
                        .clickable { onQuickTapAction() }
                        .testTag("capsule_pill_quick_action"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (hasAction) Icons.Rounded.Check else Icons.Rounded.Add,
                        contentDescription = if (hasAction) "Quick action" else "Quick pin reminder",
                        tint = if (hasAction) MintPulse else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            CapsuleRightStyle.MINIMAL -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isUrgent) SignalCrimsonBright else MintPulse)
                    )
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = "Expand capsule",
                        tint = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedProviderCommandCard(
    snapshot: CapsuleSnapshot,
    activeItem: CapsuleItem?,
    showQuickPinComposer: Boolean,
    onSelectProviderTab: (String) -> Unit,
    animatedProgress: Float,
    accentColor: Color,
    nowMillis: Long,
    needsPermission: Boolean,
    capabilities: LiveCapabilitiesStatus?,
    selectedRightStyle: CapsuleRightStyle,
    onSelectRightStyle: (CapsuleRightStyle) -> Unit,
    onMinimize: () -> Unit,
    onDispatchAction: (CapsuleAction) -> Unit,
    onQuickAddAppReminder: (title: String, sourceApp: String, dueAtMillis: Long?, priority: TaskPriority) -> Unit,
    onOpenTarget: (CapsuleNavigationTarget) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("camera_capsule_maximized"),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. DYNAMIC PROVIDER TAB BAR (Automatically lists every registered ReminderProvider + "+ Pin")
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                snapshot.items.forEach { providerItem ->
                    val selected = !showQuickPinComposer && providerItem.providerId == activeItem?.providerId
                    CapsuleProviderTab(
                        label = providerItem.tabLabel,
                        selected = selected,
                        accent = Color(providerItem.accentColorArgb),
                        onClick = { onSelectProviderTab(providerItem.providerId) },
                        testTag = "capsule_provider_tab_${providerItem.providerId}"
                    )
                }
                CapsuleProviderTab(
                    label = "+ Pin",
                    selected = showQuickPinComposer,
                    accent = ElectricAmber,
                    onClick = { onSelectProviderTab(MODE_QUICK_PIN_APP) },
                    testTag = "capsule_mode_pin_app"
                )
            }
            IconButton(
                onClick = onMinimize,
                modifier = Modifier
                    .size(34.dp)
                    .testTag("camera_capsule_minimize_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = "Minimize live capsule",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // 2. BODY: Either inline Quick Pin App composer or Generic Provider Content
        if (showQuickPinComposer) {
            QuickPinAppModeBody(
                accentColor = ElectricAmber,
                onPinReminder = onQuickAddAppReminder
            )
        } else if (activeItem != null) {
            GenericProviderBody(
                item = activeItem,
                snapshot = snapshot,
                nowMillis = nowMillis,
                animatedProgress = animatedProgress,
                accentColor = accentColor,
                needsPermission = needsPermission,
                capabilities = capabilities,
                onDispatchAction = onDispatchAction,
                onSelectProvider = onSelectProviderTab,
                onOpenPinAppMode = { onSelectProviderTab(MODE_QUICK_PIN_APP) },
                onOpenTarget = onOpenTarget,
                onRequestNotificationPermission = onRequestNotificationPermission
            )
        }

        // 3. COMPACT STEADY PILL INDICATOR SELECTOR
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White.copy(alpha = 0.06f))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "PILL:",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF9E99AC)
            )
            CapsuleRightStyle.entries.forEach { option ->
                val isSel = option == selectedRightStyle
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSel) accentColor.copy(alpha = 0.34f) else Color.Transparent,
                    border = if (isSel) BorderStroke(1.dp, accentColor.copy(alpha = 0.72f)) else null,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectRightStyle(option) }
                        .testTag("capsule_style_${option.name.lowercase()}")
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.shortLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSel) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSel) Color.White else Color(0xFFB4B0C2)
                        )
                    }
                }
            }
        }

        // One-tap prompt to enable the system-wide Home Screen floating pill
        if (capabilities != null && !capabilities.overlayPermissionGranted) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { LiveDiagnostics.openOverlayPermissionSettings(context) }
                    .testTag("capsule_enable_home_overlay_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Float this capsule on Home Screen",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFDAD6E2)
                    )
                    Text(
                        text = "ENABLE",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ElectricAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun GenericProviderBody(
    item: CapsuleItem,
    snapshot: CapsuleSnapshot,
    nowMillis: Long,
    animatedProgress: Float,
    accentColor: Color,
    needsPermission: Boolean,
    capabilities: LiveCapabilitiesStatus?,
    onDispatchAction: (CapsuleAction) -> Unit,
    onSelectProvider: (String) -> Unit,
    onOpenPinAppMode: () -> Unit,
    onOpenTarget: (CapsuleNavigationTarget) -> Unit,
    onRequestNotificationPermission: () -> Unit
) {
    val evalProgress = item.progress?.evaluateAt(nowMillis)
    val isUrgent = item.isUrgent || evalProgress?.isOverdue == true

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Header Row (Badge + Title + Subtitle)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable { onOpenTarget(item.openAppTarget) },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(accentColor, accentColor.copy(alpha = 0.62f))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.30f), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = (item.badgeSymbol ?: item.tabLabel.firstOrNull()?.uppercase() ?: "L").take(2),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isUrgent && item.warningBanner != null) SignalCrimsonBright else Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (isUrgent) Color(0xFFFF93A3) else Color(0xFFC2BDD0),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Generic Glowing Progress Track + Labels
        if (item.progress != null && evalProgress != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                GlowingProgressBar(
                    progress = animatedProgress,
                    glowColor = if (evalProgress.isOverdue) SignalCrimsonBright else accentColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = evalProgress.leftLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFB5B0C4)
                    )
                    Text(
                        text = evalProgress.rightLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (evalProgress.isOverdue) SignalCrimsonBright else Color.White
                    )
                }
            }
        }

        // Optional Urgent / Warning Banner
        if (!item.warningBanner.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = SignalCrimson.copy(alpha = 0.28f),
                border = BorderStroke(1.dp, SignalCrimsonBright.copy(alpha = 0.58f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = Color(0xFFFFC5CF),
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = item.warningBanner,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFFFD6DE)
                    )
                }
            }
        }

        // Generic Primary Actions Row (Driven purely by ReminderProvider)
        if (item.primaryActions.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item.primaryActions.forEach { btn ->
                    val (bgColor, borderColor) = when (btn.tone) {
                        CapsuleButtonTone.POSITIVE -> MintPulse.copy(alpha = 0.26f) to MintPulse.copy(alpha = 0.65f)
                        CapsuleButtonTone.ACCENT -> accentColor.copy(alpha = 0.30f) to accentColor.copy(alpha = 0.70f)
                        CapsuleButtonTone.DANGER -> SignalCrimson.copy(alpha = 0.32f) to SignalCrimsonBright.copy(alpha = 0.65f)
                        CapsuleButtonTone.NEUTRAL -> Color.White.copy(alpha = 0.14f) to Color.White.copy(alpha = 0.24f)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = bgColor,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(btn.weight)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onDispatchAction(btn.action) }
                            .testTag("capsule_action_${btn.action.providerId}_${btn.action.actionId}")
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = btn.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        } else if (!item.isActiveContent) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentColor.copy(alpha = 0.24f),
                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenPinAppMode() }
                    .testTag("capsule_empty_pin_app_cta")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "  Pin Any App Reminder",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
        }

        // Optional Quick Chips Row (e.g., timer presets)
        if (item.quickChips.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!item.quickChipsLabel.isNullOrBlank()) {
                    Text(
                        text = item.quickChipsLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA09AB0)
                    )
                }
                item.quickChips.forEach { chip ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White.copy(alpha = 0.12f),
                        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.20f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onDispatchAction(chip.action) }
                    ) {
                        Text(
                            text = chip.label,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }
        }

        // Optional Queue / Secondary List
        if (item.queueItems.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!item.queueSectionTitle.isNullOrBlank()) {
                    Text(
                        text = item.queueSectionTitle,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color(0xFFA6A1B4)
                    )
                }
                item.queueItems.forEach { qItem ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .then(
                                if (qItem.onClickAction != null) {
                                    Modifier.clickable { onDispatchAction(qItem.onClickAction) }
                                } else {
                                    Modifier
                                }
                            )
                            .padding(vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = qItem.label,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (qItem.isHighlighted) Color(0xFFFFD6DE) else Color(0xFFEBE8F2),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (!qItem.trailingText.isNullOrBlank()) {
                            Text(
                                text = qItem.trailingText,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFB4B0C4)
                            )
                        }
                        if (qItem.onCheckAction != null) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(MintPulse.copy(alpha = 0.22f))
                                    .border(1.dp, MintPulse.copy(alpha = 0.62f), CircleShape)
                                    .clickable { onDispatchAction(qItem.onCheckAction) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Complete ${qItem.label}",
                                    tint = MintPulse,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Cross-module quick switch footer strip (if another ReminderProvider is also active)
        val otherActive = snapshot.activeItems.firstOrNull { it.providerId != item.providerId }
        if (otherActive != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (otherActive.isUrgent) SignalCrimson.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                border = BorderStroke(
                    1.dp,
                    if (otherActive.isUrgent) SignalCrimsonBright.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.14f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onSelectProvider(otherActive.providerId) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${otherActive.tabLabel}: ${otherActive.title}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (otherActive.isUrgent) Color(0xFFFFD2DA) else Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color.White.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = otherActive.collapsedStatText,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }

        // Notification permission prompt if not yet granted
        if (needsPermission && capabilities?.notificationsGranted == false) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = ElectricAmber.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, ElectricAmber.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onRequestNotificationPermission() }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = ElectricAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Enable live notifications",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                    Text(
                        text = "ALLOW",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = ElectricAmber
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickPinAppModeBody(
    accentColor: Color,
    onPinReminder: (title: String, sourceApp: String, dueAtMillis: Long?, priority: TaskPriority) -> Unit
) {
    var selectedApp by rememberSaveable { mutableStateOf("WhatsApp") }
    var reminderTitle by rememberSaveable { mutableStateOf("") }
    var selectedMinutes by rememberSaveable { mutableStateOf<Int?>(15) }
    var isHighPriority by rememberSaveable { mutableStateOf(false) }

    val submit: () -> Unit = {
        val clean = reminderTitle.trim()
        if (clean.isNotEmpty()) {
            val due = selectedMinutes?.let { System.currentTimeMillis() + it * 60_000L }
            onPinReminder(
                clean,
                selectedApp,
                due,
                if (isHighPriority) TaskPriority.HIGH else TaskPriority.MEDIUM
            )
            reminderTitle = ""
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = null,
                tint = accentColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Pin Reminder From Any App",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // App Source Presets
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            QUICK_APP_PRESETS.forEach { appName ->
                val selected = selectedApp == appName
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) accentColor.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (selected) accentColor.copy(alpha = 0.76f) else Color.White.copy(alpha = 0.16f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { selectedApp = appName }
                ) {
                    Text(
                        text = appName,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        }

        OutlinedTextField(
            value = reminderTitle,
            onValueChange = { reminderTitle = it },
            placeholder = {
                Text(
                    text = "e.g. Reply on $selectedApp or pay bill...",
                    color = Color(0xFF9C97AD),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { submit() }),
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = accentColor,
                unfocusedBorderColor = Color.White.copy(alpha = 0.24f),
                cursorColor = accentColor
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("capsule_quick_pin_input")
        )

        // Timer & High Priority Quick Toggles
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(null to "No timer", 15 to "15m", 30 to "30m", 60 to "1h").forEach { (mins, lbl) ->
                val sel = selectedMinutes == mins
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (sel) Color.White.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedMinutes = mins }
                ) {
                    Text(
                        text = lbl,
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = if (isHighPriority) SignalCrimson.copy(alpha = 0.36f) else Color.White.copy(alpha = 0.08f),
                border = if (isHighPriority) BorderStroke(1.dp, SignalCrimsonBright) else null,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { isHighPriority = !isHighPriority }
            ) {
                Text(
                    text = "▲ High",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (isHighPriority) Color(0xFFFFC5CF) else Color(0xFFC2BDD0),
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (reminderTitle.isNotBlank()) accentColor.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.10f),
            border = BorderStroke(
                1.dp,
                if (reminderTitle.isNotBlank()) accentColor.copy(alpha = 0.80f) else Color.White.copy(alpha = 0.16f)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .clickable(enabled = reminderTitle.isNotBlank()) { submit() }
                .testTag("capsule_quick_pin_submit")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "  Pin [$selectedApp] to Live Capsule",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
private fun CapsuleProviderTab(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) accent.copy(alpha = 0.34f) else Color.White.copy(alpha = 0.09f),
        border = BorderStroke(
            1.dp,
            if (selected) accent.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.16f)
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable { onClick() }
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
        )
    }
}

@Composable
private fun StaticRingIndicator(
    progress: Float,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.14f
        val inset = stroke / 2f + 1f
        val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
        val topLeft = Offset(inset, inset)
        drawArc(
            color = Color.White.copy(alpha = 0.22f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
        drawArc(
            color = ringColor,
            startAngle = -90f,
            sweepAngle = 360f * progress.coerceIn(0.08f, 1f),
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = stroke, cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun GlowingProgressBar(
    progress: Float,
    glowColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val trackH = size.height * 0.42f
        val top = (size.height - trackH) / 2f
        val radius = CornerRadius(trackH / 2f, trackH / 2f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.24f),
            topLeft = Offset(0f, top),
            size = Size(size.width, trackH),
            cornerRadius = radius
        )
        val fillW = (size.width * progress.coerceIn(0.03f, 1f)).coerceAtLeast(trackH * 1.4f)
        drawRoundRect(
            color = glowColor.copy(alpha = 0.48f),
            topLeft = Offset(0f, (top - trackH * 0.55f).coerceAtLeast(0f)),
            size = Size(fillW, (trackH * 2.1f).coerceAtMost(size.height)),
            cornerRadius = CornerRadius(trackH, trackH)
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(0f, top),
            size = Size(fillW, trackH),
            cornerRadius = radius
        )
    }
}
