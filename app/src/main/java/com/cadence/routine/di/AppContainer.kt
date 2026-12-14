package com.cadence.routine.di

import android.content.Context
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.haptics.HapticsEngine
import com.cadence.routine.core.shield.InstalledAppsRepository
import com.cadence.routine.core.shield.ShieldServiceController
import com.cadence.routine.data.local.CadenceDatabase
import com.cadence.routine.data.preferences.UserPreferencesRepository
import com.cadence.routine.data.repository.CadenceRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

/**
 * Lightweight manual dependency container initialized once in [com.cadence.routine.CadenceApplication].
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val userPreferencesRepository: UserPreferencesRepository =
        UserPreferencesRepository(appContext)

    val database: CadenceDatabase = CadenceDatabase.getInstance(appContext)

    val cadenceRepository: CadenceRepository = CadenceRepository(
        dao = database.cadenceDao(),
        shieldDao = database.shieldRuleDao(),
    )

    val habitAlarmScheduler: HabitAlarmScheduler =
        HabitAlarmScheduler(appContext, database.cadenceDao())

    val installedAppsRepository: InstalledAppsRepository =
        InstalledAppsRepository(appContext)

    val shieldServiceController: ShieldServiceController =
        ShieldServiceController(appContext, database.shieldRuleDao())

    val hapticsEngine: HapticsEngine = HapticsEngine(appContext)

    val soundEngine: CadenceSoundEngine = CadenceSoundEngine(appContext, hapticsEngine)

    init {
        userPreferencesRepository.userPreferencesFlow
            .distinctUntilChanged { old, new ->
                old.soundEnabled == new.soundEnabled &&
                    old.soundVolume == new.soundVolume &&
                    old.soundProfile == new.soundProfile &&
                    old.hapticsEnabled == new.hapticsEnabled
            }
            .onEach { prefs ->
                soundEngine.soundEnabled = prefs.soundEnabled
                soundEngine.soundVolume = prefs.soundVolume
                soundEngine.soundProfile = prefs.soundProfile
                hapticsEngine.hapticsEnabled = prefs.hapticsEnabled
            }
            .launchIn(scope)

        scope.launch {
            habitAlarmScheduler.rescheduleAllActiveHabits()
            shieldServiceController.reconcile()
        }
    }
}
