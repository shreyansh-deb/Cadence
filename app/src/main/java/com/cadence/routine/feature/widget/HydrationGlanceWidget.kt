package com.cadence.routine.feature.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.LocalSize
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.cadence.routine.CadenceApplication
import com.cadence.routine.MainActivity
import com.cadence.routine.core.alarm.AlarmNotificationHelper
import com.cadence.routine.core.alarm.CadenceAlarmService
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitIconKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.Locale

data class HydrationWidgetSnapshot(
    val habitTitle: String,
    val completedGlasses: Int,
    val targetGlasses: Int,
    val glassUnitMl: Int,
    val hasHydrationHabit: Boolean,
)

/**
 * Interactive 2x1 / 4x1 Home Screen Hydration widget built with Jetpack Glance.
 * Tapping `+1 Glass` logs directly into Room and refreshes active hydration alarms.
 */
class HydrationGlanceWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = withContext(Dispatchers.IO) {
            loadWidgetSnapshot(context.applicationContext)
        }
        provideContent {
            GlanceTheme {
                HydrationWidgetCard(snapshot = snapshot)
            }
        }
    }

    private suspend fun loadWidgetSnapshot(appContext: Context): HydrationWidgetSnapshot {
        val container = (appContext as? CadenceApplication)?.container
            ?: return HydrationWidgetSnapshot(
                habitTitle = "Hydration",
                completedGlasses = 0,
                targetGlasses = 8,
                glassUnitMl = 300,
                hasHydrationHabit = false,
            )
        val prefs = runCatching { container.userPreferencesRepository.userPreferencesFlow.first() }
            .getOrNull()
        val unitMl = prefs?.hydrationUnitMl ?: 300
        val activeHabits = container.database.cadenceDao().getActiveHabitsOnce()
        val hydration = activeHabits.firstOrNull {
            it.resolvedFrequency() == FrequencyType.INTERVAL &&
                (it.resolvedIconKey() == HabitIconKey.WATER ||
                    it.title.equals("Hydration", ignoreCase = true))
        } ?: activeHabits.firstOrNull { it.resolvedFrequency() == FrequencyType.INTERVAL }

        if (hydration == null) {
            return HydrationWidgetSnapshot(
                habitTitle = "Hydration",
                completedGlasses = 0,
                targetGlasses = 8,
                glassUnitMl = unitMl,
                hasHydrationHabit = false,
            )
        }

        val todayLog = container.cadenceRepository.getTodayLog(hydration.id, LocalDate.now())
        return HydrationWidgetSnapshot(
            habitTitle = hydration.title,
            completedGlasses = todayLog?.completedCount ?: 0,
            targetGlasses = hydration.targetCount.coerceAtLeast(1),
            glassUnitMl = unitMl,
            hasHydrationHabit = true,
        )
    }

    companion object {
        suspend fun refreshAll(context: Context) {
            runCatching {
                HydrationGlanceWidget().updateAll(context.applicationContext)
            }
        }
    }
}

@Composable
private fun HydrationWidgetCard(snapshot: HydrationWidgetSnapshot) {
    val size = LocalSize.current
    val compactWidth = size.width < 225.dp

    val cardBg = Color(0xFF1A1328)
    val trackBg = Color(0xFF33284A)
    val pillBg = Color(0xFFB4B8FF)
    val pillFg = Color(0xFF181A45)
    val titleFg = Color(0xFFF5F3FF)
    val subtleFg = Color(0xFFC8C4DC)

    val target = snapshot.targetGlasses.coerceAtLeast(1)
    val count = snapshot.completedGlasses.coerceAtLeast(0)
    val progress = (count.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val goalMet = count >= target
    val progressColor = if (goalMet) Color(0xFFC6FF66) else Color(0xFFB4B8FF)
    val mlTotal = count * snapshot.glassUnitMl
    val formattedMl = String.format(Locale.US, "%,d ml", mlTotal)

    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(cardBg)
            .clickable(actionStartActivity<MainActivity>())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = GlanceModifier.defaultWeight(),
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = snapshot.habitTitle,
                        style = TextStyle(
                            color = ColorProvider(titleFg),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        maxLines = 1,
                    )
                    Spacer(modifier = GlanceModifier.width(8.dp))
                    Text(
                        text = if (compactWidth) {
                            "$count/$target  •  $formattedMl"
                        } else {
                            "$count / $target glasses  •  $formattedMl"
                        },
                        style = TextStyle(
                            color = ColorProvider(if (goalMet) progressColor else subtleFg),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                LinearProgressIndicator(
                    progress = progress,
                    color = ColorProvider(progressColor),
                    backgroundColor = ColorProvider(trackBg),
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .cornerRadius(99.dp),
                )
            }

            Spacer(modifier = GlanceModifier.width(12.dp))

            val action = if (snapshot.hasHydrationHabit) {
                actionRunCallback<LogHydrationGlassAction>()
            } else {
                actionStartActivity<MainActivity>()
            }

            Box(
                modifier = GlanceModifier
                    .cornerRadius(99.dp)
                    .background(pillBg)
                    .clickable(action)
                    .padding(
                        horizontal = if (compactWidth) 12.dp else 14.dp,
                        vertical = 9.dp,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = when {
                        !snapshot.hasHydrationHabit -> "Open"
                        compactWidth -> "+1"
                        else -> "+1 Glass"
                    },
                    style = TextStyle(
                        color = ColorProvider(pillFg),
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}

class LogHydrationGlassAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        withContext(Dispatchers.IO) {
            val app = context.applicationContext as? CadenceApplication ?: return@withContext
            val container = app.container
            val activeHabits = container.database.cadenceDao().getActiveHabitsOnce()
            val habit = activeHabits.firstOrNull {
                it.resolvedFrequency() == FrequencyType.INTERVAL &&
                    (it.resolvedIconKey() == HabitIconKey.WATER ||
                        it.title.equals("Hydration", ignoreCase = true))
            } ?: activeHabits.firstOrNull { it.resolvedFrequency() == FrequencyType.INTERVAL }

            if (habit != null) {
                AlarmNotificationHelper.cancelNotification(context, habit.id)
                CadenceAlarmService.stop(context)
                container.cadenceRepository.incrementIntervalHabit(habit, delta = 1)
                container.habitAlarmScheduler.scheduleHabit(habit)
            }
        }
        HydrationGlanceWidget.refreshAll(context)
    }
}
