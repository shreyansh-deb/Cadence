package com.cadence.routine.feature.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.cadence.routine.core.alarm.HabitAlarmScheduler
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.preferences.UserPreferencesRepository
import com.cadence.routine.data.repository.CadenceRepository
import com.cadence.routine.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Immutable
data class OnboardingHydrationUiState(
    val startTimeMinutes: Int = 8 * 60,
    val endTimeMinutes: Int = 24 * 60,
    val glassSizeMl: Int = 300,
    val targetGlasses: Int = 8,
    val intervalMinutes: Int = 90,
    val strictness: StrictnessTier = StrictnessTier.GENTLE,
    val isSaving: Boolean = false,
    val hydrationSaved: Boolean = false,
) {
    val dailyGoalMl: Int
        get() = glassSizeMl * targetGlasses
}

class OnboardingViewModel(
    private val cadenceRepository: CadenceRepository,
    private val preferencesRepository: UserPreferencesRepository,
    private val alarmScheduler: HabitAlarmScheduler,
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingHydrationUiState())
    val uiState: StateFlow<OnboardingHydrationUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val prefs = preferencesRepository.userPreferencesFlow.first()
            val allHabits = cadenceRepository.observeAllHabits().first()
            val existingHydration = allHabits.firstOrNull {
                it.resolvedFrequency() == FrequencyType.INTERVAL &&
                    (it.resolvedIconKey() == HabitIconKey.WATER ||
                        it.title.equals("Hydration", ignoreCase = true))
            }
            if (existingHydration != null) {
                _uiState.update {
                    it.copy(
                        startTimeMinutes = existingHydration.startTimeMinutes,
                        endTimeMinutes = existingHydration.endTimeMinutes,
                        glassSizeMl = prefs.hydrationUnitMl,
                        targetGlasses = existingHydration.targetCount.coerceIn(1, 20),
                        intervalMinutes = existingHydration.intervalMinutes,
                        strictness = existingHydration.resolvedStrictness(),
                    )
                }
            } else {
                _uiState.update { it.copy(glassSizeMl = prefs.hydrationUnitMl) }
            }
        }
    }

    fun setStartTimeMinutes(minutes: Int) {
        val clampedStart = minutes.coerceIn(0, 23 * 60 + 30)
        _uiState.update { state ->
            val adjustedEnd = if (state.endTimeMinutes <= clampedStart) {
                (clampedStart + 60).coerceAtMost(24 * 60)
            } else {
                state.endTimeMinutes
            }
            state.copy(startTimeMinutes = clampedStart, endTimeMinutes = adjustedEnd)
        }
    }

    fun setEndTimeMinutes(minutes: Int) {
        _uiState.update { state ->
            val rawEnd = if (minutes == 0) 24 * 60 else minutes.coerceIn(30, 24 * 60)
            val validEnd = if (rawEnd <= state.startTimeMinutes) {
                (state.startTimeMinutes + 60).coerceAtMost(24 * 60)
            } else {
                rawEnd
            }
            state.copy(endTimeMinutes = validEnd)
        }
    }

    fun setGlassSizeMl(ml: Int) {
        _uiState.update { it.copy(glassSizeMl = ml.coerceIn(100, 2000)) }
    }

    fun stepTargetGlasses(delta: Int) {
        _uiState.update { state ->
            state.copy(targetGlasses = (state.targetGlasses + delta).coerceIn(1, 20))
        }
    }

    fun setIntervalMinutes(minutes: Int) {
        _uiState.update { it.copy(intervalMinutes = minutes.coerceIn(15, 240)) }
    }

    fun setStrictness(strictness: StrictnessTier) {
        _uiState.update { it.copy(strictness = strictness) }
    }

    fun saveHydrationAndContinue(onSaved: () -> Unit) {
        val snapshot = _uiState.value
        if (snapshot.isSaving) return
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            try {
                val savedHabit = cadenceRepository.upsertOnboardingHydrationHabit(
                    startTimeMinutes = snapshot.startTimeMinutes,
                    endTimeMinutes = snapshot.endTimeMinutes,
                    intervalMinutes = snapshot.intervalMinutes,
                    targetCount = snapshot.targetGlasses,
                    glassSizeMl = snapshot.glassSizeMl,
                    strictness = snapshot.strictness,
                )
                preferencesRepository.setHydrationUnitMl(snapshot.glassSizeMl)
                alarmScheduler.scheduleHabit(savedHabit)
                _uiState.update { it.copy(isSaving = false, hydrationSaved = true) }
                onSaved()
            } catch (_: Throwable) {
                _uiState.update { it.copy(isSaving = false) }
            }
        }
    }

    companion object {
        fun factory(container: AppContainer): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return OnboardingViewModel(
                        cadenceRepository = container.cadenceRepository,
                        preferencesRepository = container.userPreferencesRepository,
                        alarmScheduler = container.habitAlarmScheduler,
                    ) as T
                }
            }
    }
}
