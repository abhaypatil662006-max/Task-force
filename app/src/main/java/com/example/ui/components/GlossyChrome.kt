package com.example.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppBackdropStyle
import com.example.ui.theme.CobaltInfo
import com.example.ui.theme.ElectricAmber
import com.example.ui.theme.LocalLivePinStyle
import com.example.ui.theme.MintPulse
import com.example.ui.theme.OrchidTag
import com.example.ui.theme.SignalCrimsonBright
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ambient animated aurora backdrop that reacts dynamically to user's accent preset,
 * gloss intensity, dark/light mode, and active/overdue status.
 */
@Composable
fun AmbientAuroraBackdrop(
    hasOverdue: Boolean,
    hasActiveLive: Boolean,
    isDoneTab: Boolean,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val baseBg = MaterialTheme.colorScheme.background
    val backdropStyle = style.backdropStyle

    // 1. Custom User Photo Backdrop (zero-permission Photo Picker saved internally)
    if (backdropStyle == AppBackdropStyle.CUSTOM_PHOTO && style.customBackdropPath.isNotBlank()) {
        var loadedBitmap by remember(style.customBackdropPath, style.customBackdropVersion) {
            mutableStateOf<ImageBitmap?>(null)
        }
        LaunchedEffect(style.customBackdropPath, style.customBackdropVersion) {
            loadedBitmap = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(style.customBackdropPath)
                    if (!file.exists()) return@runCatching null
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeFile(file.absolutePath, bounds)
                    var sample = 1
                    val maxDim = 1440
                    while (bounds.outWidth / sample > maxDim || bounds.outHeight / sample > maxDim) {
                        sample *= 2
                    }
                    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                    BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
                }.getOrNull()
            }
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseBg)
        ) {
            loadedBitmap?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            // Adaptive readability scrim so glossy glass cards remain crisp over any photo
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (style.isDark) {
                                listOf(
                                    Color.Black.copy(alpha = 0.52f),
                                    Color.Black.copy(alpha = 0.36f),
                                    Color.Black.copy(alpha = 0.62f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.56f),
                                    Color.White.copy(alpha = 0.42f),
                                    Color.White.copy(alpha = 0.62f)
                                )
                            }
                        )
                    )
            )
        }
        return
    }

    // 2. Pure Minimal Solid Backdrop (or Aurora disabled while on AURORA)
    if (backdropStyle == AppBackdropStyle.PURE_MINIMAL ||
        (backdropStyle == AppBackdropStyle.AURORA && !style.auroraEnabled)
    ) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(baseBg)
        )
        return
    }

    // 3. Curated Static Mesh Backdrops (Midnight, Sunset, Forest, Velvet)
    if (backdropStyle != AppBackdropStyle.AURORA) {
        val (topColor, midColor, lowColor, baseGradient) = when (backdropStyle) {
            AppBackdropStyle.MIDNIGHT_MESH -> QuadBackdrop(
                top = Color(0xFF2563EB),
                mid = Color(0xFF0EA5E9),
                low = Color(0xFF4F46E5),
                gradient = if (style.isDark) {
                    listOf(Color(0xFF060B18), Color(0xFF0B142B), Color(0xFF070C18))
                } else {
                    listOf(Color(0xFFEEF4FF), Color(0xFFE0ECFF), Color(0xFFF3F7FF))
                }
            )
            AppBackdropStyle.SUNSET_GLOW -> QuadBackdrop(
                top = Color(0xFFEC4899),
                mid = Color(0xFFF97316),
                low = Color(0xFFE11D48),
                gradient = if (style.isDark) {
                    listOf(Color(0xFF1A0A12), Color(0xFF211014), Color(0xFF13090E))
                } else {
                    listOf(Color(0xFFFFF1F2), Color(0xFFFFF7ED), Color(0xFFFDF2F8))
                }
            )
            AppBackdropStyle.EMERALD_MIST -> QuadBackdrop(
                top = Color(0xFF10B981),
                mid = Color(0xFF14B8A6),
                low = Color(0xFF0284C7),
                gradient = if (style.isDark) {
                    listOf(Color(0xFF041411), Color(0xFF071D1A), Color(0xFF051114))
                } else {
                    listOf(Color(0xFFECFDF5), Color(0xFFF0FDFA), Color(0xFFF0F9FF))
                }
            )
            AppBackdropStyle.ROYAL_VELVET -> QuadBackdrop(
                top = Color(0xFF8B5CF6),
                mid = Color(0xFFC026D3),
                low = Color(0xFF3B82F6),
                gradient = if (style.isDark) {
                    listOf(Color(0xFF110722), Color(0xFF1A0D30), Color(0xFF0B081A))
                } else {
                    listOf(Color(0xFFF5F3FF), Color(0xFFFAF5FF), Color(0xFFEEF2FF))
                }
            )
            else -> QuadBackdrop(
                top = style.accentPrimary,
                mid = OrchidTag,
                low = MintPulse,
                gradient = listOf(baseBg, baseBg)
            )
        }

        val glossScale = style.glossMultiplier.coerceIn(0.45f, 1.5f)
        Canvas(
            modifier = modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(baseGradient))
        ) {
            val w = size.width
            val h = size.height
            val alphaScale = (if (style.isDark) 0.95f else 0.42f) * glossScale

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topColor.copy(alpha = (0.34f * alphaScale).coerceAtMost(0.52f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.22f, h * 0.14f),
                    radius = w * 0.92f
                ),
                radius = w * 0.92f,
                center = Offset(w * 0.22f, h * 0.14f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        midColor.copy(alpha = (0.26f * alphaScale).coerceAtMost(0.42f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.85f, h * 0.46f),
                    radius = w * 0.78f
                ),
                radius = w * 0.78f,
                center = Offset(w * 0.85f, h * 0.46f)
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        lowColor.copy(alpha = (0.24f * alphaScale).coerceAtMost(0.38f)),
                        Color.Transparent
                    ),
                    center = Offset(w * 0.25f, h * 0.88f),
                    radius = w * 0.74f
                ),
                radius = w * 0.74f,
                center = Offset(w * 0.25f, h * 0.88f)
            )
        }
        return
    }

    // 4. Classic Living Aurora Backdrop
    val infinite = rememberInfiniteTransition(label = "ambient_aurora")
    val animatedDrift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "aurora_drift"
    )
    val drift = if (style.fluidMotionEnabled) animatedDrift else 0.7f

    val topOrbTarget = when {
        hasOverdue -> SignalCrimsonBright
        isDoneTab -> MintPulse
        hasActiveLive -> style.accentPrimary
        else -> CobaltInfo
    }
    val bottomOrbTarget = when {
        hasOverdue -> ElectricAmber
        isDoneTab -> CobaltInfo
        hasActiveLive -> OrchidTag
        else -> MintPulse
    }

    val topOrbColor by animateColorAsState(
        targetValue = topOrbTarget,
        animationSpec = tween(750),
        label = "top_orb_color"
    )
    val bottomOrbColor by animateColorAsState(
        targetValue = bottomOrbTarget,
        animationSpec = tween(750),
        label = "bottom_orb_color"
    )

    val glossScale = style.glossMultiplier.coerceIn(0.35f, 1.5f)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(baseBg)
    ) {
        val w = size.width
        val h = size.height
        val alphaScale = (if (style.isDark) 1f else 0.45f) * glossScale

        val topCenter = Offset(
            x = w * (0.5f + 0.18f * cos(drift)),
            y = h * (0.11f + 0.04f * sin(drift))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    topOrbColor.copy(alpha = (0.24f * alphaScale).coerceAtMost(0.42f)),
                    topOrbColor.copy(alpha = (0.07f * alphaScale).coerceAtMost(0.16f)),
                    Color.Transparent
                ),
                center = topCenter,
                radius = w * 0.85f
            ),
            radius = w * 0.85f,
            center = topCenter
        )

        val midCenter = Offset(
            x = w * (0.86f + 0.10f * sin(drift * 0.8f)),
            y = h * (0.48f + 0.08f * cos(drift * 0.8f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    bottomOrbColor.copy(alpha = (0.16f * alphaScale).coerceAtMost(0.30f)),
                    Color.Transparent
                ),
                center = midCenter,
                radius = w * 0.72f
            ),
            radius = w * 0.72f,
            center = midCenter
        )

        val lowCenter = Offset(
            x = w * (0.14f + 0.12f * cos(drift * 1.1f)),
            y = h * (0.86f + 0.05f * sin(drift * 1.1f))
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    MintPulse.copy(alpha = (0.13f * alphaScale).coerceAtMost(0.24f)),
                    Color.Transparent
                ),
                center = lowCenter,
                radius = w * 0.68f
            ),
            radius = w * 0.68f,
            center = lowCenter
        )
    }
}

private data class QuadBackdrop(
    val top: Color,
    val mid: Color,
    val low: Color,
    val gradient: List<Color>
)

/**
 * Interactive liquid-glass surface that adapts to LocalLivePinStyle
 * (gloss sheen intensity, card roundness, dark/light surface, and haptic feedback).
 */
@Composable
fun GlossyGlassCard(
    modifier: Modifier = Modifier,
    shape: Shape? = null,
    accentGlow: Color = Color.Transparent,
    borderWidth: Dp = 1.dp,
    elevation: Dp = 6.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val style = LocalLivePinStyle.current
    val resolvedShape = shape ?: RoundedCornerShape(style.cardCornerRadius)
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = if (isPressed && onClick != null && style.fluidMotionEnabled) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "gloss_card_scale"
    )

    val animatedAccent by animateColorAsState(
        targetValue = accentGlow,
        animationSpec = tween(350),
        label = "gloss_card_accent"
    )

    val sheen = style.glossMultiplier
    val translucency = style.cardTranslucency.coerceIn(0f, 0.85f)
    val darkAlphaTop = (0.92f - translucency * 0.78f).coerceIn(0.22f, 0.92f)
    val darkAlphaMid = (0.88f - translucency * 0.78f).coerceIn(0.18f, 0.88f)
    val darkAlphaBottom = (0.94f - translucency * 0.76f).coerceIn(0.24f, 0.94f)
    val lightAlphaTop = (0.95f - translucency * 0.68f).coerceIn(0.32f, 0.95f)
    val lightAlphaMid = (0.88f - translucency * 0.66f).coerceIn(0.26f, 0.88f)
    val lightAlphaBottom = (0.92f - translucency * 0.66f).coerceIn(0.30f, 0.92f)
    val resolvedElevation = if (translucency > 0.45f) {
        (elevation.value * (1f - (translucency - 0.45f) * 0.75f)).coerceAtLeast(1f).dp
    } else {
        elevation
    }

    val glassFill = if (style.isDark) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF232333).copy(alpha = darkAlphaTop),
                Color(0xFF14141F).copy(alpha = darkAlphaMid),
                Color(0xFF101018).copy(alpha = darkAlphaBottom)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 900f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = lightAlphaTop),
                Color(0xFFF6F5FA).copy(alpha = lightAlphaMid),
                Color(0xFFEEEFF6).copy(alpha = lightAlphaBottom)
            ),
            start = Offset(0f, 0f),
            end = Offset(900f, 900f)
        )
    }

    val specularBorder = if (animatedAccent != Color.Transparent) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = ((if (style.isDark) 0.42f else 0.90f) * sheen).coerceAtMost(0.95f)),
                animatedAccent.copy(alpha = 0.74f),
                animatedAccent.copy(alpha = 0.28f),
                Color.White.copy(alpha = if (style.isDark) 0.16f else 0.52f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = ((if (style.isDark) 0.34f else 0.92f) * sheen).coerceAtMost(0.95f)),
                Color.White.copy(alpha = if (style.isDark) 0.14f else 0.42f),
                Color.White.copy(alpha = if (style.isDark) 0.08f else 0.26f)
            )
        )
    }

    val clickModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = androidx.compose.material3.ripple(),
            onClick = {
                if (style.hapticsEnabled) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
                onClick()
            }
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .shadow(
                elevation = resolvedElevation,
                shape = resolvedShape,
                ambientColor = if (animatedAccent != Color.Transparent) animatedAccent else Color.Black,
                spotColor = if (animatedAccent != Color.Transparent) animatedAccent else Color.Black
            )
            .clip(resolvedShape)
            .background(glassFill)
            .drawBehind {
                if (animatedAccent != Color.Transparent) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                animatedAccent.copy(alpha = ((if (style.isDark) 0.14f else 0.09f) * sheen).coerceAtMost(0.24f)),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.15f, 0f),
                            radius = size.width * 0.9f
                        )
                    )
                }
            }
            .drawWithContent {
                drawContent()
                // Glossy top-half liquid specular sheen scaled by user's GlossIntensity preference
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = ((if (style.isDark) 0.13f else 0.55f) * sheen).coerceAtMost(0.75f)),
                            Color.White.copy(alpha = ((if (style.isDark) 0.025f else 0.10f) * sheen).coerceAtMost(0.20f)),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = size.height * 0.44f
                    )
                )
            }
            .border(width = borderWidth, brush = specularBorder, shape = resolvedShape)
            .then(clickModifier),
        content = content
    )
}

/**
 * Fluid glossy progress bar with animated spring fill and moving liquid highlight shimmer.
 */
@Composable
fun LiquidProgressBar(
    progress: Float,
    primaryColor: Color,
    secondaryColor: Color = primaryColor,
    height: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0.03f, 1f),
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "liquid_progress_fill"
    )

    val shimmerTransition = rememberInfiniteTransition(label = "progress_shimmer")
    val shimmerOffset by shimmerTransition.animateFloat(
        initialValue = -0.3f,
        targetValue = 1.3f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(50))
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        drawRoundRect(color = trackColor, cornerRadius = corner)

        val fillWidth = (size.width * animatedProgress).coerceAtLeast(size.height)
        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = listOf(primaryColor, secondaryColor),
                startX = 0f,
                endX = fillWidth
            ),
            size = Size(fillWidth, size.height),
            cornerRadius = corner
        )

        drawRoundRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.42f * style.glossMultiplier).coerceAtMost(0.65f)),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.55f
            ),
            size = Size(fillWidth, size.height * 0.55f),
            cornerRadius = corner
        )

        if (style.fluidMotionEnabled) {
            val sweepCenter = fillWidth * shimmerOffset
            drawRoundRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = (0.45f * style.glossMultiplier).coerceAtMost(0.68f)),
                        Color.Transparent
                    ),
                    startX = sweepCenter - fillWidth * 0.25f,
                    endX = sweepCenter + fillWidth * 0.25f
                ),
                size = Size(fillWidth, size.height),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Spring press-bounce modifier for buttons and interactive chips.
 */
fun Modifier.springPressScale(
    pressedScale: Float = 0.94f,
    interactionSource: MutableInteractionSource
): Modifier = composed {
    val style = LocalLivePinStyle.current
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && style.fluidMotionEnabled) pressedScale else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "spring_press_scale"
    )
    this.graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

data class GlossNavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val activeColor: Color,
    val badgeCount: Int = 0,
    val testTag: String
)

/**
 * Floating glossy glass navigation dock with spring-animated pill indicators, system nav bar insets,
 * and optional one-tap minimize/expand pill mode to reclaim vertical screen space.
 */
@Composable
fun FloatingGlossNavBar(
    items: List<GlossNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    minimized: Boolean = false,
    onToggleMinimized: (() -> Unit)? = null
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current
    val dockTranslucency = style.cardTranslucency.coerceIn(0f, 0.85f)
    val dockDarkTop = (0.94f - dockTranslucency * 0.68f).coerceIn(0.32f, 0.94f)
    val dockDarkBot = (0.96f - dockTranslucency * 0.64f).coerceIn(0.36f, 0.96f)
    val dockLightTop = (0.96f - dockTranslucency * 0.58f).coerceIn(0.42f, 0.96f)
    val dockLightBot = (0.93f - dockTranslucency * 0.56f).coerceIn(0.40f, 0.93f)

    val dockBackground = if (style.isDark) {
        Brush.verticalGradient(
            listOf(
                Color(0xFF1F1F2C).copy(alpha = dockDarkTop),
                Color(0xFF111119).copy(alpha = dockDarkBot)
            )
        )
    } else {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = dockLightTop),
                Color(0xFFF3F3F8).copy(alpha = dockLightBot)
            )
        )
    }
    val dockBorder = Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = ((if (style.isDark) 0.28f else 0.9f) * style.glossMultiplier).coerceAtMost(0.95f)),
            Color.White.copy(alpha = if (style.isDark) 0.08f else 0.35f)
        )
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = minimized,
            transitionSpec = {
                (fadeIn(tween(200)) + scaleIn(initialScale = 0.90f, animationSpec = tween(200))) togetherWith
                    (fadeOut(tween(150)) + scaleOut(targetScale = 0.90f, animationSpec = tween(150)))
            },
            label = "floating_nav_bar_minimize"
        ) { isMinimized ->
            if (isMinimized) {
                val activeItem = items.getOrNull(selectedIndex) ?: items.firstOrNull()
                if (activeItem != null) {
                    Row(
                        modifier = Modifier
                            .shadow(
                                elevation = 14.dp,
                                shape = RoundedCornerShape(26.dp),
                                ambientColor = activeItem.activeColor,
                                spotColor = Color.Black
                            )
                            .clip(RoundedCornerShape(26.dp))
                            .background(dockBackground)
                            .border(
                                width = 1.dp,
                                color = activeItem.activeColor.copy(alpha = 0.42f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .minimumInteractiveComponentSize()
                            .clickable {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                onToggleMinimized?.invoke()
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                            .testTag("nav_bar_expand_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BadgedBox(
                            badge = {
                                if (activeItem.badgeCount > 0) {
                                    Badge(
                                        containerColor = style.accentPrimary,
                                        contentColor = Color.White
                                    ) {
                                        Text(activeItem.badgeCount.toString())
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = activeItem.selectedIcon,
                                contentDescription = activeItem.label,
                                tint = activeItem.activeColor,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = activeItem.label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = activeItem.activeColor,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.cd_expand_nav_bar),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 16.dp,
                            shape = RoundedCornerShape(30.dp),
                            ambientColor = Color.Black,
                            spotColor = Color.Black
                        )
                        .clip(RoundedCornerShape(30.dp))
                        .background(dockBackground)
                        .border(
                            width = 1.dp,
                            brush = dockBorder,
                            shape = RoundedCornerShape(30.dp)
                        )
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items.forEachIndexed { index, item ->
                            val selected = index == selectedIndex
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected && style.fluidMotionEnabled) 1.12f else 1f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "nav_icon_scale_$index"
                            )
                            val pillColor by animateColorAsState(
                                targetValue = if (selected) {
                                    item.activeColor.copy(alpha = if (style.isDark) 0.22f else 0.14f)
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = tween(240),
                                label = "nav_pill_color_$index"
                            )
                            val contentColor by animateColorAsState(
                                targetValue = if (selected) {
                                    item.activeColor
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                animationSpec = tween(220),
                                label = "nav_content_color_$index"
                            )

                            Row(
                                modifier = Modifier
                                    .weight(if (selected) 1.55f else 0.88f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(pillColor)
                                    .then(
                                        if (selected) {
                                            Modifier.border(
                                                width = 1.dp,
                                                color = item.activeColor.copy(alpha = 0.38f),
                                                shape = RoundedCornerShape(24.dp)
                                            )
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable {
                                        if (style.hapticsEnabled) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        onSelect(index)
                                    }
                                    .padding(horizontal = 6.dp, vertical = 10.dp)
                                    .testTag(item.testTag),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (item.badgeCount > 0) {
                                            Badge(
                                                containerColor = style.accentPrimary,
                                                contentColor = Color.White
                                            ) {
                                                Text(item.badgeCount.toString())
                                            }
                                        }
                                    },
                                    modifier = Modifier.graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label,
                                        tint = contentColor,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                if (selected) {
                                    Text(
                                        text = item.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = contentColor,
                                        maxLines = 1,
                                        modifier = Modifier.padding(start = 5.dp)
                                    )
                                }
                            }
                        }

                        if (onToggleMinimized != null) {
                            Spacer(Modifier.width(2.dp))
                            IconButton(
                                onClick = {
                                    if (style.hapticsEnabled) {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    onToggleMinimized()
                                },
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = if (style.isDark) 0.06f else 0.55f))
                                    .testTag("nav_bar_minimize_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.cd_minimize_nav_bar),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
