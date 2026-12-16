package com.cadence.routine

import com.cadence.routine.data.preferences.GlassStyle
import com.cadence.routine.data.preferences.UserPreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Test

class GlassStyleMigrationTest {

    @Test
    fun legacyFrostedMigratesToClear() {
        assertEquals(GlassStyle.CLEAR, UserPreferencesRepository.parseGlassStyle("FROSTED"))
    }

    @Test
    fun legacyTransparentMigratesToLiquidGlass() {
        assertEquals(GlassStyle.LIQUID_GLASS, UserPreferencesRepository.parseGlassStyle("TRANSPARENT"))
    }

    @Test
    fun currentValuesAndFallbackParseCleanly() {
        assertEquals(GlassStyle.SOLID, UserPreferencesRepository.parseGlassStyle("SOLID"))
        assertEquals(GlassStyle.CLEAR, UserPreferencesRepository.parseGlassStyle("CLEAR"))
        assertEquals(GlassStyle.LIQUID_GLASS, UserPreferencesRepository.parseGlassStyle("LIQUID_GLASS"))
        assertEquals(GlassStyle.CLEAR, UserPreferencesRepository.parseGlassStyle(null))
        assertEquals(GlassStyle.CLEAR, UserPreferencesRepository.parseGlassStyle("UNKNOWN"))
    }
}
