package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AppBackdropStyle
import com.example.ui.theme.LocalLivePinStyle

@Composable
fun BackdropPickerSection(
    selectedStyle: AppBackdropStyle,
    hasCustomPhoto: Boolean,
    onSelectBackdrop: (AppBackdropStyle) -> Unit,
    onPickCustomPhoto: () -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val haptic = LocalHapticFeedback.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wallpaper,
                    contentDescription = null,
                    tint = style.accentBright,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "App Background",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = style.accentPrimary.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.35f)),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        if (style.hapticsEnabled) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onPickCustomPhoto()
                    }
                    .testTag("pick_custom_backdrop_photo_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddPhotoAlternate,
                        contentDescription = "Choose photo from gallery",
                        tint = style.accentBright,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = if (hasCustomPhoto) "Change Photo" else "Gallery Photo",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = style.accentBright
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            AppBackdropStyle.entries.forEach { preset ->
                val isSelected = selectedStyle == preset
                val isCustom = preset == AppBackdropStyle.CUSTOM_PHOTO
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(66.dp)
                            .height(84.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        Color(preset.previewTopHex),
                                        Color(preset.previewBottomHex)
                                    )
                                )
                            )
                            .border(
                                width = if (isSelected) 2.2.dp else 1.dp,
                                color = if (isSelected) {
                                    style.accentBright
                                } else {
                                    Color.White.copy(alpha = if (style.isDark) 0.22f else 0.55f)
                                },
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clickable {
                                if (style.hapticsEnabled) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                if (isCustom && !hasCustomPhoto) {
                                    onPickCustomPhoto()
                                } else {
                                    onSelectBackdrop(preset)
                                }
                            }
                            .testTag("backdrop_preset_${preset.name.lowercase()}"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isCustom && !isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.AddPhotoAlternate,
                                contentDescription = preset.label,
                                tint = Color.White.copy(alpha = 0.90f),
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(style.accentPrimary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Selected background",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                        color = if (isSelected) style.accentBright else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun GlassTranslucencySlider(
    translucency: Float,
    onTranslucencyChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val style = LocalLivePinStyle.current
    val percent = (translucency.coerceIn(0f, 0.85f) * 100f).toInt()
    val modeTag = when {
        percent <= 15 -> "Solid"
        percent <= 45 -> "Frosted"
        percent <= 70 -> "Translucent"
        else -> "Crystal Glass"
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Opacity,
                    contentDescription = null,
                    tint = style.accentBright,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Glass Translucency",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = style.accentPrimary.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, style.accentBright.copy(alpha = 0.35f))
            ) {
                Text(
                    text = "$modeTag • $percent%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = style.accentBright,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        }

        Slider(
            value = translucency.coerceIn(0f, 0.85f),
            onValueChange = onTranslucencyChange,
            valueRange = 0f..0.85f,
            colors = SliderDefaults.colors(
                thumbColor = style.accentBright,
                activeTrackColor = style.accentPrimary,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("glass_translucency_slider")
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackdropPickerSheet(
    selectedStyle: AppBackdropStyle,
    hasCustomPhoto: Boolean,
    cardTranslucency: Float,
    onSelectBackdrop: (AppBackdropStyle) -> Unit,
    onChangeCardTranslucency: (Float) -> Unit,
    onPickCustomPhoto: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Background & Glass Translucency",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Pick an atmospheric backdrop or gallery photo, and slide Glass Translucency to see more wallpaper through cards.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            GlassTranslucencySlider(
                translucency = cardTranslucency,
                onTranslucencyChange = onChangeCardTranslucency
            )

            BackdropPickerSection(
                selectedStyle = selectedStyle,
                hasCustomPhoto = hasCustomPhoto,
                onSelectBackdrop = onSelectBackdrop,
                onPickCustomPhoto = onPickCustomPhoto
            )

            OutlinedButton(
                onClick = onPickCustomPhoto,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sheet_pick_gallery_photo_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.AddPhotoAlternate,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Choose Custom Background Photo")
            }
        }
    }
}
