package com.cadence.routine.feature.settings

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.CadencePaletteTokens
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.accentSpecFor
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.designsystem.fontFamilyFor
import com.cadence.routine.data.preferences.AccentPalette
import com.cadence.routine.data.preferences.AppFont
import com.cadence.routine.data.preferences.DockStyle
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.preferences.UserPreferences
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceSheet(
    preferences: UserPreferences,
    soundEngine: CadenceSoundEngine,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectAccentPalette: (AccentPalette) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit,
    onSelectAppFont: (AppFont) -> Unit,
    onSelectGlassStyle: (GlassStyle) -> Unit,
    onSelectDockStyle: (DockStyle) -> Unit,
    onChangeDockScale: (Float) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dynamicSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    var lastDockStep by remember { mutableIntStateOf(-1) }
    var lastFontStep by remember { mutableIntStateOf(-1) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheetContainer,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Personalize",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Look & Feel",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }

                IconButton(
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 1. Miniature Wireframe Theme Mode Cards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Theme mode",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 4.dp),
                ) {
                    items(
                        items = ThemeMode.entries,
                        key = { it.name },
                        contentType = { "theme_wireframe" },
                    ) { mode ->
                        ThemeWireframeCard(
                            mode = mode,
                            selected = preferences.themeMode == mode,
                            accentColor = MaterialTheme.colorScheme.primary,
                            lightAccentColor = if (preferences.useDynamicColor) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                accentSpecFor(preferences.accentPalette).lightPrimary
                            },
                            onClick = {
                                soundEngine.playSoftTap()
                                onSelectThemeMode(mode)
                            },
                        )
                    }
                }
            }

            // 2. Scalloped Accent Swatches + Material You Toggle
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Accent palette",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AccentPalette.entries.forEach { palette ->
                        val active = preferences.accentPalette == palette && !preferences.useDynamicColor
                        val spec = accentSpecFor(palette)
                        val swatchColor = if (colors.isDark) spec.darkPrimary else spec.lightPrimary
                        val onSwatch = if (colors.isDark) spec.darkOnPrimary else spec.lightOnPrimary

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    soundEngine.playSoftTap()
                                    if (preferences.useDynamicColor) {
                                        onToggleDynamicColor(false)
                                    }
                                    onSelectAccentPalette(palette)
                                }
                                .padding(horizontal = 4.dp, vertical = 4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(
                                        if (active) {
                                            ScallopedCookieShape(lobes = 8, depthFraction = 0.12f)
                                        } else {
                                            CircleShape
                                        },
                                    )
                                    .background(swatchColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (active) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "${palette.displayName} selected",
                                        tint = onSwatch,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            Text(
                                text = palette.displayName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.sheetField,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dynamic Material You",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (dynamicSupported) {
                                    "Adapt accents from your system wallpaper"
                                } else {
                                    "Requires Android 12 or newer"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        ExpressiveSwitch(
                            checked = preferences.useDynamicColor && dynamicSupported,
                            enabled = dynamicSupported,
                            onCheckedChange = { enabled ->
                                soundEngine.playToggle(enabled)
                                onToggleDynamicColor(enabled)
                            },
                        )
                    }
                }
            }

            // 3. Typography Family Live Preview Selector
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Typography",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                AppFont.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { fontOption ->
                            FontPreviewPill(
                                appFont = fontOption,
                                selected = preferences.appFont == fontOption,
                                onClick = {
                                    soundEngine.playSoftTap()
                                    onSelectAppFont(fontOption)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // 4. Dock Style Visual Chips + 3-Way Glass Surface Mode
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Floating dock & glass",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                DockStyle.entries.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        pair.forEach { style ->
                            DockStyleMockupCard(
                                style = style,
                                selected = preferences.dockStyle == style,
                                onClick = {
                                    soundEngine.playTabSelect(style.ordinal)
                                    onSelectDockStyle(style)
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = colors.sheetField,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Glass surface style",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = when (preferences.glassStyle) {
                                    GlassStyle.SOLID -> "Crisp opaque cards and floating navigation pills"
                                    GlassStyle.TRANSLUCENT -> "Blurred optical glass with luminous sheen and refracted edges"
                                    GlassStyle.LIQUID_GLASS -> "Crystal-clear unblurred optical glass with curved edge refraction"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Surface(
                            shape = CircleShape,
                            color = colors.sheetContainer,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(4.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                GlassStyle.entries.forEach { option ->
                                    val selected = preferences.glassStyle == option
                                    val bg by animateColorAsState(
                                        targetValue = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color.Transparent
                                        },
                                        animationSpec = motion.expressiveSpring(),
                                        label = "glass_seg_bg",
                                    )
                                    val fg = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                    val pillInteraction = remember { MutableInteractionSource() }

                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .tactilePressScale(interactionSource = pillInteraction)
                                            .clip(CircleShape)
                                            .background(bg)
                                            .clickable(
                                                interactionSource = pillInteraction,
                                                indication = null,
                                            ) {
                                                soundEngine.playToggle(option != GlassStyle.SOLID)
                                                onSelectGlassStyle(option)
                                            }
                                            .padding(vertical = 10.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = option.displayName,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = fg,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Full-Width Dock Size & Font Scale Sliders with Tick Marks
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Dock size",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${(preferences.dockScale * 100f).roundToInt()}%",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 13f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = preferences.dockScale,
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.85f, 1.15f)
                                val stepIdx = ((snapped - 0.85f) / 0.05f).roundToInt()
                                if (stepIdx != lastDockStep) {
                                    lastDockStep = stepIdx
                                    soundEngine.playDetentTick()
                                }
                                onChangeDockScale(snapped)
                            },
                            valueRange = 0.85f..1.15f,
                            steps = 5,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = colors.sheetContainer,
                                activeTickColor = MaterialTheme.colorScheme.onPrimary,
                                inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Text scale",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${(preferences.fontScale * 100f).roundToInt()}%",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 13f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = preferences.fontScale,
                            onValueChange = { raw ->
                                val snapped = ((raw * 20f).roundToInt() / 20f).coerceIn(0.85f, 1.20f)
                                val stepIdx = ((snapped - 0.85f) / 0.05f).roundToInt()
                                if (stepIdx != lastFontStep) {
                                    lastFontStep = stepIdx
                                    soundEngine.playDetentTick()
                                }
                                onChangeFontScale(snapped)
                            },
                            valueRange = 0.85f..1.20f,
                            steps = 6,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = colors.sheetContainer,
                                activeTickColor = MaterialTheme.colorScheme.onPrimary,
                                inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FontPreviewPill(
    appFont: AppFont,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val previewFamily = remember(appFont) { fontFamilyFor(appFont) }
    val bg by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            colors.sheetField
        },
        label = "font_pill_bg",
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(20.dp),
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = appFont.displayName,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = previewFamily,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "12:30  •  85%",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = previewFamily,
                    fontFeatureSettings = "tnum",
                    fontSize = 11.5.sp,
                ),
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun ThemeWireframeCard(
    mode: ThemeMode,
    selected: Boolean,
    accentColor: Color,
    lightAccentColor: Color,
    onClick: () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val effective = when (mode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        else -> mode
    }

    val (wireCanvas, wireCard, wirePill) = when (effective) {
        ThemeMode.LIGHT -> Triple(
            CadencePaletteTokens.LightCanvas,
            CadencePaletteTokens.LightSurface,
            CadencePaletteTokens.LightNestedPill,
        )

        ThemeMode.DUSK -> Triple(
            CadencePaletteTokens.DuskCanvas,
            CadencePaletteTokens.DuskSurface,
            CadencePaletteTokens.DuskNestedPill,
        )

        ThemeMode.DARK -> Triple(
            CadencePaletteTokens.DarkCanvas,
            CadencePaletteTokens.DarkSurface,
            CadencePaletteTokens.DarkNestedPill,
        )

        ThemeMode.OLED, ThemeMode.SYSTEM -> Triple(
            CadencePaletteTokens.OledCanvas,
            CadencePaletteTokens.OledSurface,
            CadencePaletteTokens.OledNestedPill,
        )
    }

    val wireAccent = if (effective == ThemeMode.LIGHT) lightAccentColor else accentColor
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val ringColor by animateColorAsState(
        targetValue = if (selected) accentColor else Color.Transparent,
        label = "wireframe_ring",
    )

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
        modifier = Modifier
            .width(86.dp)
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer else colors.sheetField,
            )
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = ringColor,
                shape = RoundedCornerShape(22.dp),
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(9.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(wireCanvas)
                .padding(7.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(wireAccent),
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(RoundedCornerShape(7.dp))
                    .background(wireCard),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape)
                    .background(wirePill)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier
                        .width(16.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(wireAccent),
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(Color.Gray.copy(alpha = 0.55f)),
                )
                Box(
                    modifier = Modifier
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(Color.Gray.copy(alpha = 0.55f)),
                )
            }
        }

        Text(
            text = mode.displayName,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}

@Composable
private fun DockStyleMockupCard(
    style: DockStyle,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else colors.sheetField,
        label = "dock_mockup_bg",
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = bg,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .border(
                width = if (selected) 2.dp else 0.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(20.dp),
            )
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Surface(
                shape = CircleShape,
                color = colors.sheetContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(34.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                ) {
                    when (style) {
                        DockStyle.PILL -> {
                            Box(
                                modifier = Modifier
                                    .width(34.dp)
                                    .height(16.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                                )
                            }
                        }

                        DockStyle.ICONS_ONLY -> {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                                )
                            }
                        }

                        DockStyle.LABELED -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(18.dp)
                                        .height(10.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                                Box(
                                    modifier = Modifier
                                        .width(14.dp)
                                        .height(3.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                )
                            }
                            repeat(3) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(10.dp)
                                            .height(3.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)),
                                    )
                                }
                            }
                        }

                        DockStyle.SHAPE_SHIFT -> {
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
                                    .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.14f))
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            repeat(3) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = style.displayName,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}
