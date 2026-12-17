package com.cadence.routine.data.preferences

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.cadenceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "cadence_preferences",
)

enum class ThemeMode(val displayName: String, val shortLabel: String) {
    SYSTEM("System", "System"),
    LIGHT("Light", "Light"),
    DUSK("Dusk", "Dusk"),
    DARK("Dark", "Dark"),
    OLED("OLED", "OLED"),
}

enum class AccentPalette(val displayName: String) {
    IRIS("Iris"),
    OCEAN("Ocean"),
    FOREST("Forest"),
    SUNSET("Sunset"),
    ROSE("Rose"),
}

enum class AppFont(val displayName: String, val subtitle: String) {
    PLUS_JAKARTA("Plus Jakarta", "Warm geometric sans"),
    OUTFIT("Outfit", "Soft rounded M3"),
    SPACE_GROTESK("Space Grotesk", "Modern editorial"),
    SYSTEM("System", "Default device font"),
}

enum class GlassStyle(val displayName: String) {
    SOLID("Solid"),
    TRANSLUCENT("Translucent"),
    LIQUID_GLASS("Liquid Glass"),
}

enum class DockStyle(val displayName: String, val description: String) {
    PILL("Expressive Pill", "Active tab expands with pill label"),
    ICONS_ONLY("Icons Only", "Ultra-compact circular icon bar"),
    LABELED("Labeled", "Compact icons with persistent labels"),
    SHAPE_SHIFT("Shape Shift", "Organic scalloped active indicator"),
}

enum class PerformanceMode(val displayName: String) {
    AUTO("Auto"),
    LITE("Lite"),
    BALANCED("Balanced"),
    BOOST("Boost"),
}

enum class SoundProfile(val displayName: String) {
    DROPLET("Droplet"),
    WOOD("Wood"),
    GLASS("Glass"),
}

@Immutable
data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.OLED,
    val accentPalette: AccentPalette = AccentPalette.IRIS,
    val useDynamicColor: Boolean = false,
    val appFont: AppFont = AppFont.PLUS_JAKARTA,
    val glassStyle: GlassStyle = GlassStyle.TRANSLUCENT,
    val dockStyle: DockStyle = DockStyle.PILL,
    val dockScale: Float = 1.0f,
    val fontScale: Float = 1.0f,
    val soundEnabled: Boolean = true,
    val soundVolume: Float = 0.70f,
    val soundProfile: SoundProfile = SoundProfile.DROPLET,
    val hapticsEnabled: Boolean = true,
    val respectRingerMode: Boolean = true,
    val performanceMode: PerformanceMode = PerformanceMode.AUTO,
    val disableAnimations: Boolean = false,
    val onboardingCompleted: Boolean = false,
    val hydrationUnitMl: Int = 300,
    val hydrationSpotlightVisible: Boolean = false,
    val shieldsIntroDismissed: Boolean = false,
    val unlockedMilestones: Set<String> = emptySet(),
    val unlockedEasterEggs: Set<String> = emptySet(),
    val easterEggDailyKeys: Set<String> = emptySet(),
    val snoozedHabitTodayKeys: Set<String> = emptySet(),
    val shieldKeeperEarned: Boolean = false,
    val autoUpdateNotificationsEnabled: Boolean = true,
    val lastNotifiedVersion: String = "",
    val skippedVersion: String = "",
    val lastUpdateCheckEpochMs: Long = 0L,
    val simulateMissingPermissions: Boolean = false,
    val forceBypassFreeze: Boolean = false,
    val manualPauseEnabled: Boolean = false,
    val manualPauseUntilEpochMs: Long = 0L,
    val manualPausePolicy: String = QuietAfterWindowPolicy.DROP.name,
) {
    fun resolvedManualPausePolicy(): QuietAfterWindowPolicy =
        runCatching { QuietAfterWindowPolicy.valueOf(manualPausePolicy) }
            .getOrDefault(QuietAfterWindowPolicy.DROP)
}

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PALETTE = stringPreferencesKey("accent_palette")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
        val APP_FONT = stringPreferencesKey("app_font")
        val GLASS_STYLE = stringPreferencesKey("glass_style")
        val DOCK_STYLE = stringPreferencesKey("dock_style")
        val DOCK_SCALE = floatPreferencesKey("dock_scale")
        val FONT_SCALE = floatPreferencesKey("font_scale")
        val SOUND_ENABLED = booleanPreferencesKey("sound_enabled")
        val SOUND_VOLUME = floatPreferencesKey("sound_volume")
        val SOUND_PROFILE = stringPreferencesKey("sound_profile")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val RESPECT_RINGER_MODE = booleanPreferencesKey("respect_ringer_mode")
        val PERFORMANCE_MODE = stringPreferencesKey("performance_mode")
        val DISABLE_ANIMATIONS = booleanPreferencesKey("disable_animations")
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val HYDRATION_UNIT_ML = intPreferencesKey("hydration_unit_ml")
        val HYDRATION_SPOTLIGHT_VISIBLE = booleanPreferencesKey("hydration_spotlight_visible")
        val SHIELDS_INTRO_DISMISSED = booleanPreferencesKey("shields_intro_dismissed")
        val UNLOCKED_MILESTONES = stringSetPreferencesKey("unlocked_milestones")
        val UNLOCKED_EASTER_EGGS = stringSetPreferencesKey("unlocked_easter_eggs")
        val EASTER_EGG_DAILY_KEYS = stringSetPreferencesKey("easter_egg_daily_keys")
        val SNOOZED_HABIT_TODAY_KEYS = stringSetPreferencesKey("snoozed_habit_today_keys")
        val SHIELD_KEEPER_EARNED = booleanPreferencesKey("shield_keeper_earned")
        val AUTO_UPDATE_NOTIFICATIONS_ENABLED = booleanPreferencesKey("auto_update_notifications_enabled")
        val LAST_NOTIFIED_VERSION = stringPreferencesKey("last_notified_version")
        val SKIPPED_VERSION = stringPreferencesKey("skipped_version")
        val LAST_UPDATE_CHECK_EPOCH_MS = longPreferencesKey("last_update_check_epoch_ms")
        val SIMULATE_MISSING_PERMISSIONS = booleanPreferencesKey("simulate_missing_permissions")
        val FORCE_BYPASS_FREEZE = booleanPreferencesKey("force_bypass_freeze")
        val MANUAL_PAUSE_ENABLED = booleanPreferencesKey("manual_pause_enabled")
        val MANUAL_PAUSE_UNTIL_EPOCH_MS = longPreferencesKey("manual_pause_until_epoch_ms")
        val MANUAL_PAUSE_POLICY = stringPreferencesKey("manual_pause_policy")
    }

    val userPreferencesFlow: Flow<UserPreferences> = context.cadenceDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs -> mapPreferences(prefs) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.cadenceDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun cycleThemeMode(): ThemeMode {
        var nextMode = ThemeMode.OLED
        context.cadenceDataStore.edit { prefs ->
            val current = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.OLED)
            val entries = ThemeMode.entries
            nextMode = entries[(current.ordinal + 1) % entries.size]
            prefs[Keys.THEME_MODE] = nextMode.name
        }
        return nextMode
    }

    suspend fun setAccentPalette(palette: AccentPalette) {
        context.cadenceDataStore.edit { it[Keys.ACCENT_PALETTE] = palette.name }
    }

    suspend fun setUseDynamicColor(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.USE_DYNAMIC_COLOR] = enabled }
    }

    suspend fun setAppFont(font: AppFont) {
        context.cadenceDataStore.edit { it[Keys.APP_FONT] = font.name }
    }

    suspend fun setGlassStyle(style: GlassStyle) {
        context.cadenceDataStore.edit { it[Keys.GLASS_STYLE] = style.name }
    }

    suspend fun cycleGlassStyle(): GlassStyle {
        var nextStyle = GlassStyle.TRANSLUCENT
        context.cadenceDataStore.edit { prefs ->
            val current = parseGlassStyle(prefs[Keys.GLASS_STYLE])
            val entries = GlassStyle.entries
            nextStyle = entries[(current.ordinal + 1) % entries.size]
            prefs[Keys.GLASS_STYLE] = nextStyle.name
        }
        return nextStyle
    }

    suspend fun setDockStyle(style: DockStyle) {
        context.cadenceDataStore.edit { it[Keys.DOCK_STYLE] = style.name }
    }

    suspend fun setDockScale(scale: Float) {
        context.cadenceDataStore.edit { it[Keys.DOCK_SCALE] = scale.coerceIn(0.85f, 1.15f) }
    }

    suspend fun setFontScale(scale: Float) {
        context.cadenceDataStore.edit { it[Keys.FONT_SCALE] = scale.coerceIn(0.85f, 1.20f) }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SOUND_ENABLED] = enabled }
    }

    suspend fun setSoundVolume(volume: Float) {
        context.cadenceDataStore.edit { it[Keys.SOUND_VOLUME] = volume.coerceIn(0f, 1f) }
    }

    suspend fun setSoundProfile(profile: SoundProfile) {
        context.cadenceDataStore.edit { it[Keys.SOUND_PROFILE] = profile.name }
    }

    suspend fun setHapticsEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    suspend fun setPerformanceMode(mode: PerformanceMode) {
        context.cadenceDataStore.edit { it[Keys.PERFORMANCE_MODE] = mode.name }
    }

    suspend fun setDisableAnimations(disabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.DISABLE_ANIMATIONS] = disabled }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        context.cadenceDataStore.edit { it[Keys.ONBOARDING_COMPLETED] = completed }
    }

    suspend fun setHydrationUnitMl(unitMl: Int) {
        context.cadenceDataStore.edit { it[Keys.HYDRATION_UNIT_ML] = unitMl.coerceIn(100, 2000) }
    }

    suspend fun setHydrationSpotlightVisible(visible: Boolean) {
        context.cadenceDataStore.edit { it[Keys.HYDRATION_SPOTLIGHT_VISIBLE] = visible }
    }

    suspend fun setShieldsIntroDismissed(dismissed: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SHIELDS_INTRO_DISMISSED] = dismissed }
    }

    suspend fun recordRewardProgress(
        milestoneIds: Set<String> = emptySet(),
        easterEggIds: Set<String> = emptySet(),
        dateKey: String,
        markShieldKeeper: Boolean = false,
    ) {
        if (milestoneIds.isEmpty() && easterEggIds.isEmpty() && !markShieldKeeper) return
        context.cadenceDataStore.edit { prefs ->
            if (milestoneIds.isNotEmpty()) {
                val prevM = prefs[Keys.UNLOCKED_MILESTONES].orEmpty()
                prefs[Keys.UNLOCKED_MILESTONES] = prevM + milestoneIds
            }
            if (easterEggIds.isNotEmpty()) {
                val prevE = prefs[Keys.UNLOCKED_EASTER_EGGS].orEmpty()
                prefs[Keys.UNLOCKED_EASTER_EGGS] = prevE + easterEggIds
                val daily = prefs[Keys.EASTER_EGG_DAILY_KEYS].orEmpty()
                    .filter { it.endsWith("@$dateKey") }
                    .toSet()
                val addedDaily = easterEggIds.map { "${it}@$dateKey" }
                prefs[Keys.EASTER_EGG_DAILY_KEYS] = daily + addedDaily
            }
            if (markShieldKeeper) {
                prefs[Keys.SHIELD_KEEPER_EARNED] = true
                val prevM = prefs[Keys.UNLOCKED_MILESTONES].orEmpty()
                prefs[Keys.UNLOCKED_MILESTONES] = prevM + "SHIELD_KEEPER"
            }
        }
    }

    suspend fun markHabitSnoozedToday(habitId: Long, dateKey: String) {
        if (habitId <= 0L) return
        context.cadenceDataStore.edit { prefs ->
            val current = prefs[Keys.SNOOZED_HABIT_TODAY_KEYS].orEmpty()
                .filter { it.endsWith("@$dateKey") }
                .toSet()
            prefs[Keys.SNOOZED_HABIT_TODAY_KEYS] = current + "${habitId}@$dateKey"
        }
    }

    suspend fun markShieldKeeperEarned() {
        context.cadenceDataStore.edit { prefs ->
            prefs[Keys.SHIELD_KEEPER_EARNED] = true
            val prevM = prefs[Keys.UNLOCKED_MILESTONES].orEmpty()
            prefs[Keys.UNLOCKED_MILESTONES] = prevM + "SHIELD_KEEPER"
        }
    }

    suspend fun setAutoUpdateNotificationsEnabled(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.AUTO_UPDATE_NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setLastNotifiedVersion(version: String) {
        context.cadenceDataStore.edit { it[Keys.LAST_NOTIFIED_VERSION] = version }
    }

    suspend fun setSkippedVersion(version: String) {
        context.cadenceDataStore.edit { it[Keys.SKIPPED_VERSION] = version }
    }

    suspend fun setLastUpdateCheckEpochMs(epochMs: Long) {
        context.cadenceDataStore.edit { it[Keys.LAST_UPDATE_CHECK_EPOCH_MS] = epochMs }
    }

    suspend fun setSimulateMissingPermissions(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.SIMULATE_MISSING_PERMISSIONS] = enabled }
    }

    suspend fun setRespectRingerMode(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.RESPECT_RINGER_MODE] = enabled }
    }

    suspend fun setForceBypassFreeze(enabled: Boolean) {
        context.cadenceDataStore.edit { it[Keys.FORCE_BYPASS_FREEZE] = enabled }
    }

    suspend fun setManualPause(
        enabled: Boolean,
        untilEpochMs: Long = 0L,
        policy: String? = null,
    ) {
        context.cadenceDataStore.edit { prefs ->
            prefs[Keys.MANUAL_PAUSE_ENABLED] = enabled
            prefs[Keys.MANUAL_PAUSE_UNTIL_EPOCH_MS] = if (enabled) untilEpochMs.coerceAtLeast(0L) else 0L
            if (policy != null) {
                prefs[Keys.MANUAL_PAUSE_POLICY] = parseManualPolicy(policy).name
            }
        }
    }

    suspend fun setManualPausePolicy(policy: String) {
        context.cadenceDataStore.edit { prefs ->
            prefs[Keys.MANUAL_PAUSE_POLICY] = parseManualPolicy(policy).name
        }
    }

    suspend fun clearManualPause() {
        context.cadenceDataStore.edit { prefs ->
            prefs[Keys.MANUAL_PAUSE_ENABLED] = false
            prefs[Keys.MANUAL_PAUSE_UNTIL_EPOCH_MS] = 0L
        }
    }

    suspend fun clearExpiredManualPauseIfNeeded(
        nowEpochMs: Long = System.currentTimeMillis(),
    ): Boolean {
        var cleared = false
        context.cadenceDataStore.edit { prefs ->
            val enabled = prefs[Keys.MANUAL_PAUSE_ENABLED] ?: false
            val until = prefs[Keys.MANUAL_PAUSE_UNTIL_EPOCH_MS] ?: 0L
            if (enabled && until > 0L && nowEpochMs >= until) {
                prefs[Keys.MANUAL_PAUSE_ENABLED] = false
                prefs[Keys.MANUAL_PAUSE_UNTIL_EPOCH_MS] = 0L
                cleared = true
            }
        }
        return cleared
    }

    suspend fun completeOnboarding(showHydrationSpotlight: Boolean) {
        context.cadenceDataStore.edit { prefs ->
            prefs[Keys.ONBOARDING_COMPLETED] = true
            prefs[Keys.HYDRATION_SPOTLIGHT_VISIBLE] = showHydrationSpotlight
        }
    }

    suspend fun resetPreferences(keepOnboardingState: Boolean = true) {
        context.cadenceDataStore.edit { prefs ->
            val wasOnboarded = prefs[Keys.ONBOARDING_COMPLETED] ?: false
            val savedHydrationMl = prefs[Keys.HYDRATION_UNIT_ML]
            prefs.clear()
            if (keepOnboardingState && wasOnboarded) {
                prefs[Keys.ONBOARDING_COMPLETED] = true
            }
            if (savedHydrationMl != null) {
                prefs[Keys.HYDRATION_UNIT_ML] = savedHydrationMl
            }
        }
    }

    suspend fun clearAllForFreshInstall() {
        context.cadenceDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun mapPreferences(prefs: Preferences): UserPreferences {
        return UserPreferences(
            themeMode = parseEnum(prefs[Keys.THEME_MODE], ThemeMode.OLED),
            accentPalette = Companion.parseAccentPalette(prefs[Keys.ACCENT_PALETTE]),
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: false,
            appFont = parseEnum(prefs[Keys.APP_FONT], AppFont.PLUS_JAKARTA),
            glassStyle = parseGlassStyle(prefs[Keys.GLASS_STYLE]),
            dockStyle = parseEnum(prefs[Keys.DOCK_STYLE], DockStyle.PILL),
            dockScale = (prefs[Keys.DOCK_SCALE] ?: 1.0f).coerceIn(0.85f, 1.15f),
            fontScale = (prefs[Keys.FONT_SCALE] ?: 1.0f).coerceIn(0.85f, 1.20f),
            soundEnabled = prefs[Keys.SOUND_ENABLED] ?: true,
            soundVolume = (prefs[Keys.SOUND_VOLUME] ?: 0.70f).coerceIn(0f, 1f),
            soundProfile = parseEnum(prefs[Keys.SOUND_PROFILE], SoundProfile.DROPLET),
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            respectRingerMode = prefs[Keys.RESPECT_RINGER_MODE] ?: true,
            performanceMode = parseEnum(prefs[Keys.PERFORMANCE_MODE], PerformanceMode.AUTO),
            disableAnimations = prefs[Keys.DISABLE_ANIMATIONS] ?: false,
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            hydrationUnitMl = (prefs[Keys.HYDRATION_UNIT_ML] ?: 300).coerceIn(100, 2000),
            hydrationSpotlightVisible = prefs[Keys.HYDRATION_SPOTLIGHT_VISIBLE] ?: false,
            shieldsIntroDismissed = prefs[Keys.SHIELDS_INTRO_DISMISSED] ?: false,
            unlockedMilestones = prefs[Keys.UNLOCKED_MILESTONES].orEmpty(),
            unlockedEasterEggs = prefs[Keys.UNLOCKED_EASTER_EGGS].orEmpty(),
            easterEggDailyKeys = prefs[Keys.EASTER_EGG_DAILY_KEYS].orEmpty(),
            snoozedHabitTodayKeys = prefs[Keys.SNOOZED_HABIT_TODAY_KEYS].orEmpty(),
            shieldKeeperEarned = prefs[Keys.SHIELD_KEEPER_EARNED] ?: false,
            autoUpdateNotificationsEnabled = prefs[Keys.AUTO_UPDATE_NOTIFICATIONS_ENABLED] ?: true,
            lastNotifiedVersion = prefs[Keys.LAST_NOTIFIED_VERSION].orEmpty(),
            skippedVersion = prefs[Keys.SKIPPED_VERSION].orEmpty(),
            lastUpdateCheckEpochMs = prefs[Keys.LAST_UPDATE_CHECK_EPOCH_MS] ?: 0L,
            simulateMissingPermissions = prefs[Keys.SIMULATE_MISSING_PERMISSIONS] ?: false,
            forceBypassFreeze = prefs[Keys.FORCE_BYPASS_FREEZE] ?: false,
            manualPauseEnabled = prefs[Keys.MANUAL_PAUSE_ENABLED] ?: false,
            manualPauseUntilEpochMs = (prefs[Keys.MANUAL_PAUSE_UNTIL_EPOCH_MS] ?: 0L).coerceAtLeast(0L),
            manualPausePolicy = parseManualPolicy(prefs[Keys.MANUAL_PAUSE_POLICY]).name,
        )
    }

    private fun parseManualPolicy(raw: String?): QuietAfterWindowPolicy =
        if (raw == null) {
            QuietAfterWindowPolicy.DROP
        } else {
            runCatching { QuietAfterWindowPolicy.valueOf(raw) }
                .getOrDefault(QuietAfterWindowPolicy.DROP)
        }

    private fun parseGlassStyle(raw: String?): GlassStyle = Companion.parseGlassStyle(raw)

    private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
        if (raw == null) return fallback
        return runCatching { enumValueOf<T>(raw) }.getOrDefault(fallback)
    }

    companion object {
        fun parseAccentPalette(raw: String?): AccentPalette {
            return when (raw) {
                "ORION", null -> AccentPalette.IRIS
                else -> runCatching { enumValueOf<AccentPalette>(raw) }.getOrDefault(AccentPalette.IRIS)
            }
        }

        fun parseGlassStyle(raw: String?): GlassStyle {
            return when (raw) {
                "FROSTED", "CLEAR" -> GlassStyle.TRANSLUCENT
                "TRANSPARENT" -> GlassStyle.LIQUID_GLASS
                else -> if (raw == null) {
                    GlassStyle.TRANSLUCENT
                } else {
                    runCatching { enumValueOf<GlassStyle>(raw) }.getOrDefault(GlassStyle.TRANSLUCENT)
                }
            }
        }
    }
}
