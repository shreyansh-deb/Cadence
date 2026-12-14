package com.cadence.routine.core.designsystem

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.preferences.AccentPalette
import com.cadence.routine.data.preferences.ThemeMode

object CadencePaletteTokens {
    // Semantic Accents
    val Lime = Color(0xFFC6FF66)
    val OnLime = Color(0xFF141A08)
    val Emerald = Color(0xFF246D48)
    val OnEmerald = Color(0xFFD6FFE8)
    val Coral = Color(0xFFFF5C77)
    val OnCoral = Color(0xFF2B0710)
    val SnackbarIndigo = Color(0xFF474ED1)

    // Light Mode Surface Tokens
    val LightCanvas = Color(0xFFF8F8FC)
    val LightSurface = Color(0xFFECECF4)
    val LightElevated = Color(0xFFFFFFFF)
    val LightNestedPill = Color(0xFFE0E2F0)
    val LightSheetSurface = Color(0xFFF2F2F8)
    val LightSheetField = Color(0xFFE4E4EE)
    val LightOnCanvas = Color(0xFF141526)
    val LightOnSurfaceVariant = Color(0xFF4D5170)

    // Dusk Mode Surface Tokens
    val DuskCanvas = Color(0xFF191926)
    val DuskSurface = Color(0xFF242436)
    val DuskElevated = Color(0xFF2E2E44)
    val DuskNestedPill = Color(0xFF34344D)
    val DuskSheetSurface = Color(0xFF242436)
    val DuskSheetField = Color(0xFF303046)
    val DuskOnCanvas = Color(0xFFEFEFFE)
    val DuskOnSurfaceVariant = Color(0xFFB0B3D1)

    // Dark Mode Surface Tokens
    val DarkCanvas = Color(0xFF121216)
    val DarkSurface = Color(0xFF1E1E26)
    val DarkElevated = Color(0xFF282834)
    val DarkNestedPill = Color(0xFF2D2D3C)
    val DarkSheetSurface = Color(0xFF1E1E26)
    val DarkSheetField = Color(0xFF282834)
    val DarkOnCanvas = Color(0xFFF2F2FA)
    val DarkOnSurfaceVariant = Color(0xFFA8AAC2)

    // OLED Mode Surface Tokens (Default)
    val OledCanvas = Color(0xFF000000)
    val OledSurface = Color(0xFF14141C)
    val OledElevated = Color(0xFF1C1C26)
    val OledNestedPill = Color(0xFF1E1E28)
    val OledSheetSurface = Color(0xFF16161F)
    val OledSheetField = Color(0xFF20202C)
    val OledOnCanvas = Color(0xFFF5F5FD)
    val OledOnSurfaceVariant = Color(0xFFA6A8C0)
}

@Immutable
data class AccentSpec(
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkPrimaryContainer: Color,
    val darkOnPrimaryContainer: Color,
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightPrimaryContainer: Color,
    val lightOnPrimaryContainer: Color,
    val secondary: Color,
    val promo: Color,
)

@Immutable
data class TonalBentoSpec(
    val start: Color,
    val end: Color,
    val onContainer: Color,
    val subtleText: Color,
    val pillContainer: Color,
    val onPill: Color,
)

fun tonalBentoSpecFor(tone: HabitColorTone, isDark: Boolean): TonalBentoSpec {
    return if (isDark) {
        when (tone) {
            HabitColorTone.ROYAL_BLUE -> TonalBentoSpec(
                start = Color(0xFF1E3A7A),
                end = Color(0xFF162C5E),
                onContainer = Color(0xFFFFFFFF),
                subtleText = Color(0xFFC8D8FF),
                pillContainer = Color(0xFFB4B8FF),
                onPill = Color(0xFF181A45),
            )

            HabitColorTone.PLUM -> TonalBentoSpec(
                start = Color(0xFF5E1B75),
                end = Color(0xFF48145C),
                onContainer = Color(0xFFFFFFFF),
                subtleText = Color(0xFFEBCBF7),
                pillContainer = Color(0xFFB4B8FF),
                onPill = Color(0xFF181A45),
            )

            HabitColorTone.TEAL -> TonalBentoSpec(
                start = Color(0xFF1A5C52),
                end = Color(0xFF12443D),
                onContainer = Color(0xFFFFFFFF),
                subtleText = Color(0xFFBCEEE5),
                pillContainer = Color(0xFF78D696),
                onPill = Color(0xFF0B2616),
            )

            HabitColorTone.BRONZE -> TonalBentoSpec(
                start = Color(0xFF5C4317),
                end = Color(0xFF45310E),
                onContainer = Color(0xFFFFFFFF),
                subtleText = Color(0xFFF6DEB0),
                pillContainer = Color(0xFFC6FF66),
                onPill = Color(0xFF141A08),
            )

            HabitColorTone.ROSE -> TonalBentoSpec(
                start = Color(0xFF6B1F35),
                end = Color(0xFF501526),
                onContainer = Color(0xFFFFFFFF),
                subtleText = Color(0xFFFFD1DF),
                pillContainer = Color(0xFFF7B8CC),
                onPill = Color(0xFF360E1D),
            )
        }
    } else {
        when (tone) {
            HabitColorTone.ROYAL_BLUE -> TonalBentoSpec(
                start = Color(0xFFDDE2FF),
                end = Color(0xFFCFD6FF),
                onContainer = Color(0xFF141B4D),
                subtleText = Color(0xFF374285),
                pillContainer = Color(0xFF4347C7),
                onPill = Color(0xFFFFFFFF),
            )

            HabitColorTone.PLUM -> TonalBentoSpec(
                start = Color(0xFFF0DCFA),
                end = Color(0xFFE5C8F5),
                onContainer = Color(0xFF360E47),
                subtleText = Color(0xFF613178),
                pillContainer = Color(0xFF5E1B75),
                onPill = Color(0xFFFFFFFF),
            )

            HabitColorTone.TEAL -> TonalBentoSpec(
                start = Color(0xFFD0EFE8),
                end = Color(0xFFBFE6DD),
                onContainer = Color(0xFF0B2E29),
                subtleText = Color(0xFF235950),
                pillContainer = Color(0xFF1A5C52),
                onPill = Color(0xFFFFFFFF),
            )

            HabitColorTone.BRONZE -> TonalBentoSpec(
                start = Color(0xFFF8E7CA),
                end = Color(0xFFF1DAB2),
                onContainer = Color(0xFF382609),
                subtleText = Color(0xFF6B4C19),
                pillContainer = Color(0xFF5C4317),
                onPill = Color(0xFFFFFFFF),
            )

            HabitColorTone.ROSE -> TonalBentoSpec(
                start = Color(0xFFFADBE5),
                end = Color(0xFFF4C8D6),
                onContainer = Color(0xFF420E20),
                subtleText = Color(0xFF752942),
                pillContainer = Color(0xFF6B1F35),
                onPill = Color(0xFFFFFFFF),
            )
        }
    }
}

fun accentSpecFor(palette: AccentPalette): AccentSpec = when (palette) {
    AccentPalette.ORION -> AccentSpec(
        darkPrimary = Color(0xFFB4B8FF),
        darkOnPrimary = Color(0xFF181A45),
        darkPrimaryContainer = Color(0xFF4347C7),
        darkOnPrimaryContainer = Color(0xFFECEEFF),
        lightPrimary = Color(0xFF4347C7),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFDDE0FF),
        lightOnPrimaryContainer = Color(0xFF181A45),
        secondary = Color(0xFF9EA3F5),
        promo = Color(0xFF5E1B75),
    )

    AccentPalette.OCEAN -> AccentSpec(
        darkPrimary = Color(0xFF7CC6FE),
        darkOnPrimary = Color(0xFF0B2239),
        darkPrimaryContainer = Color(0xFF1A365D),
        darkOnPrimaryContainer = Color(0xFFDFF1FF),
        lightPrimary = Color(0xFF145FA0),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD6ECFF),
        lightOnPrimaryContainer = Color(0xFF0B2239),
        secondary = Color(0xFF64B5F6),
        promo = Color(0xFF1E3A7A),
    )

    AccentPalette.FOREST -> AccentSpec(
        darkPrimary = Color(0xFF78D696),
        darkOnPrimary = Color(0xFF0B2616),
        darkPrimaryContainer = Color(0xFF183D2B),
        darkOnPrimaryContainer = Color(0xFFDCFCE7),
        lightPrimary = Color(0xFF1D7442),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFD6F5E1),
        lightOnPrimaryContainer = Color(0xFF0B2616),
        secondary = Color(0xFF69C688),
        promo = Color(0xFF1A5C52),
    )

    AccentPalette.SUNSET -> AccentSpec(
        darkPrimary = Color(0xFFF4A582),
        darkOnPrimary = Color(0xFF33150C),
        darkPrimaryContainer = Color(0xFF4A2525),
        darkOnPrimaryContainer = Color(0xFFFFE9DF),
        lightPrimary = Color(0xFFB84E2C),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFE2D6),
        lightOnPrimaryContainer = Color(0xFF33150C),
        secondary = Color(0xFFEB9872),
        promo = Color(0xFF5C4317),
    )

    AccentPalette.ROSE -> AccentSpec(
        darkPrimary = Color(0xFFF7B8CC),
        darkOnPrimary = Color(0xFF360E1D),
        darkPrimaryContainer = Color(0xFF4A1C2E),
        darkOnPrimaryContainer = Color(0xFFFFE6EF),
        lightPrimary = Color(0xFFB03462),
        lightOnPrimary = Color(0xFFFFFFFF),
        lightPrimaryContainer = Color(0xFFFFDFEA),
        lightOnPrimaryContainer = Color(0xFF360E1D),
        secondary = Color(0xFFECA1BA),
        promo = Color(0xFF6B1F35),
    )
}

@Immutable
data class CadenceExtendedColors(
    val canvas: Color,
    val card: Color,
    val elevated: Color,
    val nestedPill: Color,
    val sheetContainer: Color,
    val sheetField: Color,
    val hairlineBorder: Color,
    val lime: Color,
    val onLime: Color,
    val emerald: Color,
    val onEmerald: Color,
    val coral: Color,
    val onCoral: Color,
    val snackbarIndigo: Color,
    val promo: Color,
    val isDark: Boolean,
    val resolvedMode: ThemeMode,
    val accentPalette: AccentPalette,
    private val tonalSpecs: Map<HabitColorTone, TonalBentoSpec> = emptyMap(),
) {
    fun tonalBento(tone: HabitColorTone): TonalBentoSpec =
        tonalSpecs[tone] ?: tonalBentoSpecFor(tone, isDark)
}
