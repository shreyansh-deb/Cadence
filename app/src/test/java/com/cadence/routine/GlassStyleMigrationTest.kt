package com.cadence.routine

import com.cadence.routine.data.preferences.AccentPalette
import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.UserPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassStyleMigrationTest {

    @Test
    fun legacyFrostedAndClearMigrateToTranslucent() {
        assertEquals(GlassStyle.TRANSLUCENT, UserPreferencesRepository.parseGlassStyle("FROSTED"))
        assertEquals(GlassStyle.TRANSLUCENT, UserPreferencesRepository.parseGlassStyle("CLEAR"))
    }

    @Test
    fun legacyTransparentMigratesToLiquidGlass() {
        assertEquals(GlassStyle.LIQUID_GLASS, UserPreferencesRepository.parseGlassStyle("TRANSPARENT"))
    }

    @Test
    fun currentGlassValuesAndFallbackParseCleanly() {
        assertEquals(GlassStyle.SOLID, UserPreferencesRepository.parseGlassStyle("SOLID"))
        assertEquals(GlassStyle.TRANSLUCENT, UserPreferencesRepository.parseGlassStyle("TRANSLUCENT"))
        assertEquals(GlassStyle.LIQUID_GLASS, UserPreferencesRepository.parseGlassStyle("LIQUID_GLASS"))
        assertEquals(GlassStyle.TRANSLUCENT, UserPreferencesRepository.parseGlassStyle(null))
        assertEquals(GlassStyle.TRANSLUCENT, UserPreferencesRepository.parseGlassStyle("UNKNOWN"))
    }

    @Test
    fun legacyOrionPaletteMigratesToIris() {
        assertEquals(AccentPalette.IRIS, UserPreferencesRepository.parseAccentPalette("ORION"))
        assertEquals(AccentPalette.IRIS, UserPreferencesRepository.parseAccentPalette("IRIS"))
        assertEquals(AccentPalette.OCEAN, UserPreferencesRepository.parseAccentPalette("OCEAN"))
        assertEquals(AccentPalette.IRIS, UserPreferencesRepository.parseAccentPalette(null))
        assertEquals(AccentPalette.IRIS, UserPreferencesRepository.parseAccentPalette("UNKNOWN"))
    }
}
