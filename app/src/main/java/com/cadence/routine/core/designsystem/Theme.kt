package com.cadence.routine.core.designsystem

import android.app.Activity
import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontFamily
import androidx.core.view.WindowCompat
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.preferences.AccentPalette
import com.cadence.routine.data.preferences.AppFont
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.PerformanceMode
import com.cadence.routine.data.preferences.ThemeMode

private val ThemeMorphSpec = tween<Color>(
    durationMillis = 220,
    easing = FastOutSlowInEasing,
)

@Immutable
data class CadenceMotionConfig(
    val animationsEnabled: Boolean,
    val performanceMode: PerformanceMode,
) {
    val themeMorphEnabled: Boolean
        get() = animationsEnabled && performanceMode != PerformanceMode.LITE

    fun <T> expressiveSpring(): SpringSpec<T> {
        return if (!animationsEnabled || performanceMode == PerformanceMode.LITE) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
        } else {
            spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            )
        }
    }

    fun <T> snappyDockSpring(): SpringSpec<T> {
        return if (!animationsEnabled || performanceMode == PerformanceMode.LITE) {
            spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessHigh,
            )
        } else {
            spring(
                dampingRatio = Spring.DampingRatioLowBouncy,
                stiffness = Spring.StiffnessMedium,
            )
        }
    }
}

val LocalCadenceColors = staticCompositionLocalOf {
    CadenceExtendedColors(
        canvas = CadencePaletteTokens.OledCanvas,
        card = CadencePaletteTokens.OledSurface,
        elevated = CadencePaletteTokens.OledElevated,
        nestedPill = CadencePaletteTokens.OledNestedPill,
        sheetContainer = CadencePaletteTokens.OledSheetSurface,
        sheetField = CadencePaletteTokens.OledSheetField,
        hairlineBorder = Color.Transparent,
        lime = CadencePaletteTokens.Lime,
        onLime = CadencePaletteTokens.OnLime,
        emerald = CadencePaletteTokens.Emerald,
        onEmerald = CadencePaletteTokens.OnEmerald,
        coral = CadencePaletteTokens.Coral,
        onCoral = CadencePaletteTokens.OnCoral,
        snackbarIndigo = CadencePaletteTokens.SnackbarIndigo,
        promo = Color(0xFF5E1B75),
        isDark = true,
        resolvedMode = ThemeMode.OLED,
        accentPalette = AccentPalette.IRIS,
    )
}

val LocalCadenceMotion = staticCompositionLocalOf {
    CadenceMotionConfig(
        animationsEnabled = true,
        performanceMode = PerformanceMode.AUTO,
    )
}

val LocalCadenceFontScale = staticCompositionLocalOf { 1.0f }

val LocalCadenceFontFamily = staticCompositionLocalOf<FontFamily> { FontFamily.SansSerif }

val LocalCadenceGlassStyle = staticCompositionLocalOf { GlassStyle.TRANSLUCENT }

@Composable
fun CadenceTheme(
    themeMode: ThemeMode = ThemeMode.OLED,
    accentPalette: AccentPalette = AccentPalette.IRIS,
    useDynamicColor: Boolean = false,
    appFont: AppFont = AppFont.PLUS_JAKARTA,
    glassStyle: GlassStyle = GlassStyle.TRANSLUCENT,
    fontScale: Float = 1.0f,
    performanceMode: PerformanceMode = PerformanceMode.AUTO,
    disableAnimations: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedMode = when (themeMode) {
        ThemeMode.SYSTEM -> if (systemDark) ThemeMode.DARK else ThemeMode.LIGHT
        else -> themeMode
    }
    val isDark = resolvedMode != ThemeMode.LIGHT
    val animateTheme = !disableAnimations && performanceMode != PerformanceMode.LITE
    val accentSpec = accentSpecFor(accentPalette)

    val surfaceBundle = when (resolvedMode) {
        ThemeMode.LIGHT -> SurfaceBundle(
            canvas = CadencePaletteTokens.LightCanvas,
            card = CadencePaletteTokens.LightSurface,
            elevated = CadencePaletteTokens.LightElevated,
            nestedPill = CadencePaletteTokens.LightNestedPill,
            sheetContainer = CadencePaletteTokens.LightSheetSurface,
            sheetField = CadencePaletteTokens.LightSheetField,
            hairline = Color(0x0D181A45),
            onCanvas = CadencePaletteTokens.LightOnCanvas,
            onSurfaceVar = CadencePaletteTokens.LightOnSurfaceVariant,
        )

        ThemeMode.DUSK -> SurfaceBundle(
            canvas = CadencePaletteTokens.DuskCanvas,
            card = CadencePaletteTokens.DuskSurface,
            elevated = CadencePaletteTokens.DuskElevated,
            nestedPill = CadencePaletteTokens.DuskNestedPill,
            sheetContainer = CadencePaletteTokens.DuskSheetSurface,
            sheetField = CadencePaletteTokens.DuskSheetField,
            hairline = Color(0x14B4B8FF),
            onCanvas = CadencePaletteTokens.DuskOnCanvas,
            onSurfaceVar = CadencePaletteTokens.DuskOnSurfaceVariant,
        )

        ThemeMode.DARK -> SurfaceBundle(
            canvas = CadencePaletteTokens.DarkCanvas,
            card = CadencePaletteTokens.DarkSurface,
            elevated = CadencePaletteTokens.DarkElevated,
            nestedPill = CadencePaletteTokens.DarkNestedPill,
            sheetContainer = CadencePaletteTokens.DarkSheetSurface,
            sheetField = CadencePaletteTokens.DarkSheetField,
            hairline = Color(0x0FFFFFFF),
            onCanvas = CadencePaletteTokens.DarkOnCanvas,
            onSurfaceVar = CadencePaletteTokens.DarkOnSurfaceVariant,
        )

        ThemeMode.OLED, ThemeMode.SYSTEM -> SurfaceBundle(
            canvas = CadencePaletteTokens.OledCanvas,
            card = CadencePaletteTokens.OledSurface,
            elevated = CadencePaletteTokens.OledElevated,
            nestedPill = CadencePaletteTokens.OledNestedPill,
            sheetContainer = CadencePaletteTokens.OledSheetSurface,
            sheetField = CadencePaletteTokens.OledSheetField,
            hairline = Color(0x0AFFFFFF),
            onCanvas = CadencePaletteTokens.OledOnCanvas,
            onSurfaceVar = CadencePaletteTokens.OledOnSurfaceVariant,
        )
    }
    val targetCanvas = surfaceBundle.canvas
    val targetCard = surfaceBundle.card
    val targetElevated = surfaceBundle.elevated
    val targetNestedPill = surfaceBundle.nestedPill
    val targetSheetContainer = surfaceBundle.sheetContainer
    val targetSheetField = surfaceBundle.sheetField
    val targetHairline = surfaceBundle.hairline
    val targetOnCanvas = surfaceBundle.onCanvas
    val targetOnSurfaceVar = surfaceBundle.onSurfaceVar

    val context = LocalContext.current
    val rawColorScheme: ColorScheme = if (useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dynamic.copy(
            background = targetCanvas,
            onBackground = targetOnCanvas,
            surface = targetCard,
            onSurface = targetOnCanvas,
            surfaceVariant = targetNestedPill,
            onSurfaceVariant = targetOnSurfaceVar,
            surfaceContainerLowest = targetCanvas,
            surfaceContainerLow = targetCard,
            surfaceContainer = targetCard,
            surfaceContainerHigh = targetElevated,
            surfaceContainerHighest = targetNestedPill,
            outline = targetHairline,
            outlineVariant = targetHairline,
            error = CadencePaletteTokens.Coral,
            onError = CadencePaletteTokens.OnCoral,
        )
    } else if (isDark) {
        darkColorScheme(
            primary = accentSpec.darkPrimary,
            onPrimary = accentSpec.darkOnPrimary,
            primaryContainer = accentSpec.darkPrimaryContainer,
            onPrimaryContainer = accentSpec.darkOnPrimaryContainer,
            secondary = accentSpec.secondary,
            onSecondary = accentSpec.darkOnPrimary,
            secondaryContainer = targetNestedPill,
            onSecondaryContainer = targetOnCanvas,
            tertiary = CadencePaletteTokens.Lime,
            onTertiary = CadencePaletteTokens.OnLime,
            background = targetCanvas,
            onBackground = targetOnCanvas,
            surface = targetCard,
            onSurface = targetOnCanvas,
            surfaceVariant = targetNestedPill,
            onSurfaceVariant = targetOnSurfaceVar,
            surfaceContainerLowest = targetCanvas,
            surfaceContainerLow = targetCard,
            surfaceContainer = targetCard,
            surfaceContainerHigh = targetElevated,
            surfaceContainerHighest = targetNestedPill,
            outline = targetHairline,
            outlineVariant = targetHairline,
            error = CadencePaletteTokens.Coral,
            onError = CadencePaletteTokens.OnCoral,
        )
    } else {
        lightColorScheme(
            primary = accentSpec.lightPrimary,
            onPrimary = accentSpec.lightOnPrimary,
            primaryContainer = accentSpec.lightPrimaryContainer,
            onPrimaryContainer = accentSpec.lightOnPrimaryContainer,
            secondary = accentSpec.secondary,
            onSecondary = accentSpec.lightOnPrimary,
            secondaryContainer = targetNestedPill,
            onSecondaryContainer = targetOnCanvas,
            tertiary = CadencePaletteTokens.Emerald,
            onTertiary = CadencePaletteTokens.OnEmerald,
            background = targetCanvas,
            onBackground = targetOnCanvas,
            surface = targetCard,
            onSurface = targetOnCanvas,
            surfaceVariant = targetNestedPill,
            onSurfaceVariant = targetOnSurfaceVar,
            surfaceContainerLowest = targetElevated,
            surfaceContainerLow = targetCanvas,
            surfaceContainer = targetCard,
            surfaceContainerHigh = targetNestedPill,
            surfaceContainerHighest = targetNestedPill,
            outline = targetHairline,
            outlineVariant = targetHairline,
            error = CadencePaletteTokens.Coral,
            onError = Color.White,
        )
    }

    val animatedColorScheme = animateColorScheme(target = rawColorScheme, animate = animateTheme)

    val animCanvas by animateThemeColor(targetCanvas, animateTheme, "ext_canvas")
    val animCard by animateThemeColor(targetCard, animateTheme, "ext_card")
    val animElevated by animateThemeColor(targetElevated, animateTheme, "ext_elevated")
    val animNestedPill by animateThemeColor(targetNestedPill, animateTheme, "ext_nested")
    val animSheetContainer by animateThemeColor(targetSheetContainer, animateTheme, "ext_sheet_ctr")
    val animSheetField by animateThemeColor(targetSheetField, animateTheme, "ext_sheet_field")
    val animHairline by animateThemeColor(targetHairline, animateTheme, "ext_hairline")
    val animPromo by animateThemeColor(accentSpec.promo, animateTheme, "ext_promo")

    val animatedTonalMap = HabitColorTone.entries.associateWith { tone ->
        animateTonalBentoSpec(
            target = tonalBentoSpecFor(tone, isDark),
            animate = animateTheme,
            key = tone.name,
        )
    }

    val extendedColors = CadenceExtendedColors(
        canvas = animCanvas,
        card = animCard,
        elevated = animElevated,
        nestedPill = animNestedPill,
        sheetContainer = animSheetContainer,
        sheetField = animSheetField,
        hairlineBorder = animHairline,
        lime = CadencePaletteTokens.Lime,
        onLime = CadencePaletteTokens.OnLime,
        emerald = CadencePaletteTokens.Emerald,
        onEmerald = CadencePaletteTokens.OnEmerald,
        coral = CadencePaletteTokens.Coral,
        onCoral = CadencePaletteTokens.OnCoral,
        snackbarIndigo = CadencePaletteTokens.SnackbarIndigo,
        promo = animPromo,
        isDark = isDark,
        resolvedMode = resolvedMode,
        accentPalette = accentPalette,
        tonalSpecs = animatedTonalMap,
    )

    val motionConfig = CadenceMotionConfig(
        animationsEnabled = !disableAnimations,
        performanceMode = performanceMode,
    )

    val activeFontFamily = fontFamilyFor(appFont)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDark
            insetsController.isAppearanceLightNavigationBars = !isDark
        }
    }

    CompositionLocalProvider(
        LocalCadenceColors provides extendedColors,
        LocalCadenceMotion provides motionConfig,
        LocalCadenceFontScale provides fontScale,
        LocalCadenceFontFamily provides activeFontFamily,
        LocalCadenceGlassStyle provides glassStyle,
    ) {
        MaterialTheme(
            colorScheme = animatedColorScheme,
            typography = cadenceTypography(appFont = appFont, fontScale = fontScale),
            shapes = CadenceShapes,
            content = content,
        )
    }
}

@Composable
private fun animateThemeColor(
    target: Color,
    animate: Boolean,
    label: String,
): androidx.compose.runtime.State<Color> {
    return if (animate) {
        animateColorAsState(targetValue = target, animationSpec = ThemeMorphSpec, label = label)
    } else {
        androidx.compose.runtime.rememberUpdatedState(target)
    }
}

@Composable
private fun animateTonalBentoSpec(
    target: TonalBentoSpec,
    animate: Boolean,
    key: String,
): TonalBentoSpec {
    if (!animate) return target
    val start by animateColorAsState(target.start, ThemeMorphSpec, label = "${key}_start")
    val end by animateColorAsState(target.end, ThemeMorphSpec, label = "${key}_end")
    val onContainer by animateColorAsState(target.onContainer, ThemeMorphSpec, label = "${key}_on")
    val subtleText by animateColorAsState(target.subtleText, ThemeMorphSpec, label = "${key}_subtle")
    val pillContainer by animateColorAsState(target.pillContainer, ThemeMorphSpec, label = "${key}_pill")
    val onPill by animateColorAsState(target.onPill, ThemeMorphSpec, label = "${key}_onpill")
    return TonalBentoSpec(
        start = start,
        end = end,
        onContainer = onContainer,
        subtleText = subtleText,
        pillContainer = pillContainer,
        onPill = onPill,
    )
}

@Composable
private fun animateColorScheme(target: ColorScheme, animate: Boolean): ColorScheme {
    if (!animate) return target
    val primary by animateColorAsState(target.primary, ThemeMorphSpec, label = "cs_primary")
    val onPrimary by animateColorAsState(target.onPrimary, ThemeMorphSpec, label = "cs_on_primary")
    val primaryContainer by animateColorAsState(target.primaryContainer, ThemeMorphSpec, label = "cs_primary_ctr")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, ThemeMorphSpec, label = "cs_on_primary_ctr")
    val secondary by animateColorAsState(target.secondary, ThemeMorphSpec, label = "cs_secondary")
    val onSecondary by animateColorAsState(target.onSecondary, ThemeMorphSpec, label = "cs_on_secondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, ThemeMorphSpec, label = "cs_secondary_ctr")
    val onSecondaryContainer by animateColorAsState(target.onSecondaryContainer, ThemeMorphSpec, label = "cs_on_secondary_ctr")
    val tertiary by animateColorAsState(target.tertiary, ThemeMorphSpec, label = "cs_tertiary")
    val onTertiary by animateColorAsState(target.onTertiary, ThemeMorphSpec, label = "cs_on_tertiary")
    val background by animateColorAsState(target.background, ThemeMorphSpec, label = "cs_bg")
    val onBackground by animateColorAsState(target.onBackground, ThemeMorphSpec, label = "cs_on_bg")
    val surface by animateColorAsState(target.surface, ThemeMorphSpec, label = "cs_surface")
    val onSurface by animateColorAsState(target.onSurface, ThemeMorphSpec, label = "cs_on_surface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, ThemeMorphSpec, label = "cs_surface_var")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, ThemeMorphSpec, label = "cs_on_surface_var")
    val surfaceContainerLowest by animateColorAsState(target.surfaceContainerLowest, ThemeMorphSpec, label = "cs_sclowest")
    val surfaceContainerLow by animateColorAsState(target.surfaceContainerLow, ThemeMorphSpec, label = "cs_sclow")
    val surfaceContainer by animateColorAsState(target.surfaceContainer, ThemeMorphSpec, label = "cs_sc")
    val surfaceContainerHigh by animateColorAsState(target.surfaceContainerHigh, ThemeMorphSpec, label = "cs_schigh")
    val surfaceContainerHighest by animateColorAsState(target.surfaceContainerHighest, ThemeMorphSpec, label = "cs_schighest")
    val outline by animateColorAsState(target.outline, ThemeMorphSpec, label = "cs_outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, ThemeMorphSpec, label = "cs_outline_var")

    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
        outline = outline,
        outlineVariant = outlineVariant,
    )
}

private data class SurfaceBundle(
    val canvas: Color,
    val card: Color,
    val elevated: Color,
    val nestedPill: Color,
    val sheetContainer: Color,
    val sheetField: Color,
    val hairline: Color,
    val onCanvas: Color,
    val onSurfaceVar: Color,
)
