package com.cadence.routine.feature.today

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.alarm.ActiveQuietState
import com.cadence.routine.core.alarm.QuietWindowEvaluator
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.CadenceGlassSurface
import com.cadence.routine.core.designsystem.components.CadenceSnackbarData
import com.cadence.routine.core.designsystem.components.LiquidBackdropHost
import com.cadence.routine.core.designsystem.components.ScallopedHaloBadge
import com.cadence.routine.core.designsystem.components.SurfaceBentoCard
import com.cadence.routine.core.designsystem.components.TonalBentoCard
import com.cadence.routine.core.designsystem.components.WavyProgressIndicator
import com.cadence.routine.core.designsystem.components.cadenceItemPlacement
import com.cadence.routine.core.designsystem.components.habitIconFor
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.rewards.RewardsSummary
import com.cadence.routine.feature.migration.CadenceMigrationBanner
import com.cadence.routine.data.local.TimeOfDayBucket
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.preferences.ThemeMode
import com.cadence.routine.data.repository.HabitWithLog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun TodayScreen(
    themeMode: ThemeMode,
    todayHabits: List<HabitWithLog>,
    totalSavedHabitsCount: Int,
    hydrationUnitMl: Int = 300,
    currentDate: LocalDate = LocalDate.now(),
    showHydrationSpotlight: Boolean = false,
    highlightedHabitId: Long? = null,
    onDismissHydrationSpotlight: () -> Unit = {},
    soundEngine: CadenceSoundEngine,
    rewardsSummary: RewardsSummary = RewardsSummary(),
    activeQuietState: ActiveQuietState = ActiveQuietState(),
    heldRemindersCount: Int = 0,
    onResumeManualPause: () -> Unit = {},
    onOpenRewards: () -> Unit = {},
    showMigrationBanner: Boolean = false,
    isInhabitInstalled: Boolean = false,
    onOpenMigration: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    onCycleTheme: () -> Unit,
    onIncrementIntervalHabit: (HabitEntity) -> Unit,
    onDecrementIntervalHabit: (HabitEntity) -> Unit,
    onResetIntervalHabit: (HabitEntity) -> Unit,
    onSetHabitCompleted: (HabitWithLog, Boolean) -> Unit,
    onAddHabitClick: () -> Unit,
    onSeedStarterRoutine: () -> Unit,
    onShowSnackbar: (CadenceSnackbarData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    var showCompletedSection by remember { mutableStateOf(true) }
    val streakPillInteraction = remember { MutableInteractionSource() }
    val themePillInteraction = remember { MutableInteractionSource() }

    val dateString = remember(currentDate) {
        currentDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d", Locale.ENGLISH))
    }

    val intervalHabits = remember(todayHabits) {
        todayHabits.filter { it.habit.resolvedFrequency() == FrequencyType.INTERVAL }
    }
    val scheduledHabits = remember(todayHabits) {
        todayHabits.filter { it.habit.resolvedFrequency() != FrequencyType.INTERVAL }
    }
    val pendingHabits = remember(scheduledHabits) {
        scheduledHabits.filter { !it.isCompleted }
    }
    val completedHabits = remember(scheduledHabits) {
        scheduledHabits.filter { it.isCompleted }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        LiquidBackdropHost(
            key = "today",
            modifier = Modifier.fillMaxSize(),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding(),
                contentPadding = PaddingValues(
                    start = 18.dp,
                    end = 18.dp,
                    top = 16.dp,
                    bottom = 128.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
            item(key = "today_header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 190.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = dateString,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Today",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            if (showMigrationBanner) {
                item(key = "inhabit_migration_banner", contentType = "migration_banner") {
                    CadenceMigrationBanner(
                        isInhabitInstalled = isInhabitInstalled,
                        onSwitchClick = {
                            soundEngine.playSoftTap()
                            onOpenMigration()
                        },
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    )
                }
            }

            if (activeQuietState.isActive) {
                item(key = "quiet_status_banner", contentType = "quiet_banner") {
                    QuietStatusBanner(
                        state = activeQuietState,
                        heldCount = heldRemindersCount,
                        onResumeNow = {
                            soundEngine.playToggle(false)
                            onResumeManualPause()
                        },
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    )
                }
            }

            items(
                items = intervalHabits,
                key = { "interval_${it.habit.id}" },
                contentType = { "interval_hero" },
            ) { item ->
                MorphingIntervalHeroCard(
                    item = item,
                    hydrationUnitMl = hydrationUnitMl,
                    streakDays = rewardsSummary.perHabitStreaks[item.habit.id] ?: 0,
                    soundEngine = soundEngine,
                    onLogStep = {
                        if (showHydrationSpotlight) {
                            onDismissHydrationSpotlight()
                        }
                        onIncrementIntervalHabit(item.habit)
                    },
                    onDecrementStep = { onDecrementIntervalHabit(item.habit) },
                    onResetSteps = { onResetIntervalHabit(item.habit) },
                    modifier = cadenceItemPlacement(motion.animationsEnabled),
                )
            }

            if (showHydrationSpotlight && intervalHabits.isNotEmpty()) {
                item(key = "hydration_spotlight", contentType = "spotlight_tip") {
                    AnimatedVisibility(
                        visible = true,
                        enter = fadeIn(tween(200)),
                        exit = fadeOut(tween(150)) + shrinkVertically(),
                    ) {
                        HydrationSpotlightBanner(
                            onDismiss = {
                                soundEngine.playSoftTap()
                                onDismissHydrationSpotlight()
                            },
                            modifier = cadenceItemPlacement(motion.animationsEnabled),
                        )
                    }
                }
            }

            if (totalSavedHabitsCount == 0) {
                item(key = "empty_db_card", contentType = "empty_state") {
                    StarterRoutineCard(
                        title = "Build your daily rhythm",
                        description = "Start with Hydration, Evening Dry Fruits, and a Friday Focus Session, or create your own custom routine.",
                        showStarterButton = true,
                        onSeedStarter = {
                            soundEngine.playHabitComplete()
                            onSeedStarterRoutine()
                            onShowSnackbar(
                                CadenceSnackbarData(
                                    message = "Starter routine saved",
                                    icon = Icons.Rounded.AutoAwesome,
                                ),
                            )
                        },
                        onCreateHabit = {
                            soundEngine.playSoftTap()
                            onAddHabitClick()
                        },
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    )
                }
            } else if (todayHabits.isEmpty()) {
                item(key = "rest_day_card", contentType = "empty_state") {
                    StarterRoutineCard(
                        title = "Clear schedule today",
                        description = "Your active weekly routines are set for other weekdays. Tap below to add a habit for today.",
                        showStarterButton = false,
                        onSeedStarter = {},
                        onCreateHabit = {
                            soundEngine.playSoftTap()
                            onAddHabitClick()
                        },
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    )
                }
            } else {
                val groupedPending = TimeOfDayBucket.entries.mapNotNull { bucket ->
                    val itemsInBucket = pendingHabits
                        .filter { TimeOfDayBucket.fromMinutes(it.habit.scheduledTimeMinutes) == bucket }
                        .sortedBy { it.habit.scheduledTimeMinutes }
                    if (itemsInBucket.isEmpty()) null else bucket to itemsInBucket
                }

                groupedPending.forEach { (bucket, itemsInBucket) ->
                    item(key = "bucket_${bucket.name}", contentType = "bucket_header") {
                        Row(
                            modifier = cadenceItemPlacement(
                                enabled = motion.animationsEnabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = bucketIcon(bucket),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = bucket.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    items(
                        items = itemsInBucket,
                        key = { "pending_${it.habit.id}" },
                        contentType = { "habit_card" },
                    ) { item ->
                        TodayHabitCard(
                            item = item,
                            soundEngine = soundEngine,
                            streakDays = rewardsSummary.perHabitStreaks[item.habit.id] ?: 0,
                            isHighlighted = item.habit.id == highlightedHabitId,
                            onSetCompleted = { completed -> onSetHabitCompleted(item, completed) },
                            modifier = cadenceItemPlacement(motion.animationsEnabled),
                        )
                    }
                }

                if (completedHabits.isNotEmpty()) {
                    item(key = "completed_header", contentType = "completed_header") {
                        Row(
                            modifier = cadenceItemPlacement(
                                enabled = motion.animationsEnabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .clickable {
                                        soundEngine.playSoftTap()
                                        showCompletedSection = !showCompletedSection
                                    }
                                    .animateContentSize(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                    )
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Completed (${completedHabits.size})",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Icon(
                                imageVector = if (showCompletedSection) {
                                    Icons.Rounded.KeyboardArrowUp
                                } else {
                                    Icons.Rounded.KeyboardArrowDown
                                },
                                contentDescription = "Toggle completed",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    if (showCompletedSection) {
                        items(
                            items = completedHabits,
                            key = { "done_${it.habit.id}" },
                            contentType = { "habit_card" },
                        ) { item ->
                            TodayHabitCard(
                                item = item,
                                soundEngine = soundEngine,
                                streakDays = rewardsSummary.perHabitStreaks[item.habit.id] ?: 0,
                                isHighlighted = item.habit.id == highlightedHabitId,
                                onSetCompleted = { completed -> onSetHabitCompleted(item, completed) },
                                modifier = cadenceItemPlacement(motion.animationsEnabled),
                            )
                        }
                    }
                }
            }
        }
        }

        // Floating glass top-right streak + theme quick switcher pills
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 20.dp, end = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            CadenceGlassSurface(
                shape = CircleShape,
                solidColor = colors.card,
                liquidBlurRadius = 7.dp,
                modifier = Modifier
                    .tactilePressScale(interactionSource = streakPillInteraction)
                    .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                    .clickable(
                        interactionSource = streakPillInteraction,
                        indication = null,
                    ) {
                        soundEngine.playSoftTap()
                        onOpenRewards()
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LocalFireDepartment,
                        contentDescription = "Streaks and Rewards",
                        tint = if (rewardsSummary.momentumStreak > 0) {
                            if (colors.isDark) colors.lime else colors.emerald
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.size(17.dp),
                    )
                    Text(
                        text = "${rewardsSummary.momentumStreak}d",
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12.5f,
                            fontScale = fontScale,
                            weight = FontWeight.SemiBold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            CadenceGlassSurface(
                shape = CircleShape,
                solidColor = colors.card,
                liquidBlurRadius = 7.dp,
                modifier = Modifier
                    .tactilePressScale(interactionSource = themePillInteraction)
                    .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                    .clickable(
                        interactionSource = themePillInteraction,
                        indication = null,
                    ) {
                        soundEngine.playSoftTap()
                        onCycleTheme()
                    },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Cycle Theme",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = themeMode.displayName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}

@Composable
private fun MorphingIntervalHeroCard(
    item: HabitWithLog,
    hydrationUnitMl: Int,
    streakDays: Int = 0,
    soundEngine: CadenceSoundEngine,
    onLogStep: () -> Unit,
    onDecrementStep: () -> Unit,
    onResetSteps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current

    val habit = item.habit
    val target = habit.targetCount.coerceAtLeast(1)
    val count = item.completedCount
    val progress = (count.toFloat() / target.toFloat()).coerceIn(0f, 1f)
    val goalMet = count >= target
    val isWater = habit.resolvedIconKey() == HabitIconKey.WATER

    var buttonMorphed by remember { mutableStateOf(false) }
    LaunchedEffect(buttonMorphed) {
        if (buttonMorphed) {
            delay(210)
            buttonMorphed = false
        }
    }

    val buttonScaleState = animateFloatAsState(
        targetValue = if (buttonMorphed) 0.96f else 1f,
        animationSpec = motion.snappyDockSpring(),
        label = "hydration_btn_morph",
    )

    val mainButtonInteraction = remember { MutableInteractionSource() }
    val decInteraction = remember { MutableInteractionSource() }
    val resetInteraction = remember { MutableInteractionSource() }

    TonalBentoCard(
        tone = habit.resolvedColorTone(),
        cornerRadius = 28.dp,
        watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.12f),
        modifier = modifier,
    ) { spec ->
        val waveColor = when {
            goalMet && colors.isDark -> colors.lime
            goalMet -> colors.emerald
            else -> spec.pillContainer
        }
        val trackColor = if (colors.isDark) {
            Color.Black.copy(alpha = 0.28f)
        } else {
            spec.onContainer.copy(alpha = 0.14f)
        }

        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    ScallopedHaloBadge(
                        icon = habitIconFor(habit.resolvedIconKey()),
                        badgeColor = spec.pillContainer,
                        iconTint = spec.onPill,
                        haloColor = spec.pillContainer,
                        badgeSize = 46.dp,
                        iconSize = 21.dp,
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = habit.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = spec.onContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${HabitEntity.formatMinutes(habit.startTimeMinutes)} - ${HabitEntity.formatMinutes(habit.endTimeMinutes)}",
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 12f,
                                fontScale = fontScale,
                                weight = FontWeight.Medium,
                            ),
                            color = spec.subtleText,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = if (goalMet && colors.isDark) {
                        colors.lime
                    } else if (colors.isDark) {
                        Color.White.copy(alpha = 0.14f)
                    } else {
                        spec.onContainer.copy(alpha = 0.10f)
                    },
                ) {
                    AnimatedContent(
                        targetState = "$count/$target",
                        label = "interval_count_pill",
                    ) { counter ->
                        Text(
                            text = if (isWater) "$counter glasses" else counter,
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 12f,
                                fontScale = fontScale,
                                weight = FontWeight.SemiBold,
                            ),
                            color = if (goalMet && colors.isDark) colors.onLime else spec.onContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // Large clean metric readout
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val mainMetric = if (isWater) {
                        String.format(Locale.US, "%,d", count * hydrationUnitMl)
                    } else {
                        count.toString()
                    }
                    val targetMetric = if (isWater) {
                        String.format(Locale.US, "/ %,d ml", target * hydrationUnitMl)
                    } else {
                        "/ $target today"
                    }

                    AnimatedContent(
                        targetState = mainMetric,
                        label = "hero_metric_morph",
                    ) { value ->
                        Text(
                            text = value,
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 31f,
                                fontScale = fontScale,
                                weight = FontWeight.Bold,
                                letterSpacingSp = -0.6f,
                            ),
                            color = spec.onContainer,
                        )
                    }
                    Text(
                        text = targetMetric,
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 13.5f,
                            fontScale = fontScale,
                            weight = FontWeight.Medium,
                        ),
                        color = spec.subtleText,
                        modifier = Modifier.padding(bottom = 5.dp),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (streakDays >= 1) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = if (colors.isDark) colors.lime else spec.onContainer,
                                modifier = Modifier.size(13.dp),
                            )
                            Text(
                                text = "${streakDays}d",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = if (colors.isDark) colors.lime else spec.onContainer,
                            )
                        }
                    }
                    Text(
                        text = if (goalMet) "Target met" else "Every ${habit.intervalMinutes}m",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (goalMet && colors.isDark) colors.lime else spec.subtleText,
                    )
                }
            }

            WavyProgressIndicator(
                progress = progress,
                activeColor = waveColor,
                trackColor = trackColor,
                endDotColor = waveColor,
                percentageColor = spec.onContainer,
                strokeWidth = 6.dp,
                amplitude = 5.dp,
                showPercentage = true,
            )

            // Action strip: -1 Glass | +1 Glass (300 ml) | Reset
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val canDecrement = count > 0
                Box(
                    modifier = Modifier
                        .tactilePressScale(interactionSource = decInteraction, enabled = canDecrement)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (colors.isDark) {
                                Color.White.copy(alpha = if (canDecrement) 0.14f else 0.06f)
                            } else {
                                spec.onContainer.copy(alpha = if (canDecrement) 0.10f else 0.04f)
                            },
                        )
                        .alpha(if (canDecrement) 1f else 0.42f)
                        .clickable(
                            interactionSource = decInteraction,
                            indication = null,
                            enabled = canDecrement,
                        ) {
                            soundEngine.playUndoOrDelete()
                            onDecrementStep()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Remove one step",
                        tint = spec.onContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Button(
                    onClick = {
                        buttonMorphed = true
                        if (count + 1 == target) {
                            soundEngine.playHabitComplete()
                        } else {
                            soundEngine.playHydrationDroplet()
                        }
                        onLogStep()
                    },
                    interactionSource = mainButtonInteraction,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = spec.pillContainer,
                        contentColor = spec.onPill,
                    ),
                    contentPadding = PaddingValues(vertical = 14.dp, horizontal = 18.dp),
                    modifier = Modifier
                        .weight(1f)
                        .tactilePressScale(interactionSource = mainButtonInteraction)
                        .graphicsLayer {
                            val s = buttonScaleState.value
                            scaleX = s
                            scaleY = s
                        },
                ) {
                    Icon(
                        imageVector = if (isWater) Icons.Rounded.WaterDrop else Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(19.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isWater) "+1 Glass ($hydrationUnitMl ml)" else "Log +1 Step",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Box(
                    modifier = Modifier
                        .tactilePressScale(interactionSource = resetInteraction, enabled = canDecrement)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (colors.isDark) {
                                Color.White.copy(alpha = if (canDecrement) 0.14f else 0.06f)
                            } else {
                                spec.onContainer.copy(alpha = if (canDecrement) 0.10f else 0.04f)
                            },
                        )
                        .alpha(if (canDecrement) 1f else 0.42f)
                        .clickable(
                            interactionSource = resetInteraction,
                            indication = null,
                            enabled = canDecrement,
                        ) {
                            soundEngine.playUndoOrDelete()
                            onResetSteps()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Reset progress",
                        tint = spec.onContainer,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TodayHabitCard(
    item: HabitWithLog,
    soundEngine: CadenceSoundEngine,
    onSetCompleted: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    streakDays: Int = 0,
    isHighlighted: Boolean = false,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val viewConfig = LocalViewConfiguration.current
    val cardScope = rememberCoroutineScope()

    val habit = item.habit
    val spec = colors.tonalBento(habit.resolvedColorTone())
    val strictness = habit.resolvedStrictness()

    val latestIsCompleted by rememberUpdatedState(item.isCompleted)
    val latestOnSetCompleted by rememberUpdatedState(onSetCompleted)

    var isHolding by remember { mutableStateOf(false) }
    var holdTargetToComplete by remember { mutableStateOf(!item.isCompleted) }
    var holdGestureNonce by remember { mutableIntStateOf(0) }
    var didComplete by remember(habit.id, item.isCompleted) { mutableStateOf(false) }
    var visualCompletedOverride by remember(habit.id, item.isCompleted) { mutableStateOf(item.isCompleted) }
    var touchOriginLocal by remember { mutableStateOf(Offset.Zero) }
    val holdAnimatable = remember(habit.id, item.isCompleted) { Animatable(0f) }
    val holdProgressState = remember(habit.id, item.isCompleted) { holdAnimatable.asState() }
    val completionBloom = remember(habit.id) { Animatable(0f) }
    val completionBloomState = remember(habit.id) { completionBloom.asState() }
    val popScaleAnim = remember(habit.id) { Animatable(1f) }
    val popScaleState = remember(habit.id) { popScaleAnim.asState() }

    var tapHintMessage by remember { mutableStateOf<String?>(null) }
    var tapHintNonce by remember { mutableIntStateOf(0) }

    LaunchedEffect(tapHintNonce) {
        if (tapHintNonce > 0) {
            delay(1_600L)
            tapHintMessage = null
        }
    }

    val activeHoldDurationMs = if (holdTargetToComplete) 2_000L else 1_500L

    // Keyed ONLY on holdGestureNonce so setting isHolding = false NEVER cancels persistence or bloom!
    LaunchedEffect(holdGestureNonce) {
        if (holdGestureNonce == 0 || didComplete) return@LaunchedEffect

        val targetComplete = holdTargetToComplete
        val durationMs = if (targetComplete) 2_000L else 1_500L
        val durationNs = durationMs * 1_000_000.0
        val tickIntervalMs = if (targetComplete) 400L else 500L
        val totalBuckets = (durationMs / tickIntervalMs).toInt()
        if (holdAnimatable.value > 0f) {
            holdAnimatable.snapTo(0f)
        }

        var lastBucket = 0
        var progress = 0f
        var lastTimeNs = withFrameNanos { it }
        while (isHolding && !didComplete) {
            val nowNs = withFrameNanos { it }
            val deltaNs = (nowNs - lastTimeNs).coerceAtLeast(0L)
            lastTimeNs = nowNs
            progress = (progress + (deltaNs / durationNs).toFloat()).coerceIn(0f, 1f)
            holdAnimatable.snapTo(progress)
            val bucket = (progress * totalBuckets.toFloat()).toInt()
            if (bucket in 1 until totalBuckets && bucket > lastBucket) {
                lastBucket = bucket
                soundEngine.playDetentTick()
            }
            if (progress >= 1f) {
                didComplete = true
                visualCompletedOverride = targetComplete
                isHolding = false
                tapHintMessage = null
                if (targetComplete) {
                    soundEngine.playHabitComplete()
                } else {
                    soundEngine.playUndoOrDelete()
                }
                // Persist BEFORE any visual animations so the card never drops completion on transition
                latestOnSetCompleted(targetComplete)
                holdAnimatable.snapTo(1f)
                if (targetComplete) {
                    cardScope.launch {
                        completionBloom.snapTo(1f)
                        completionBloom.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(durationMillis = 240),
                        )
                    }
                    cardScope.launch {
                        popScaleAnim.snapTo(0.975f)
                        popScaleAnim.animateTo(
                            targetValue = 1.025f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessHigh,
                            ),
                        )
                        popScaleAnim.animateTo(
                            targetValue = 1f,
                            animationSpec = motion.snappyDockSpring(),
                        )
                    }
                }
                break
            }
        }

        if (!didComplete && holdAnimatable.value > 0f) {
            holdAnimatable.animateTo(
                targetValue = 0f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium,
                ),
            )
        }
    }

    val visualCompleted = if (didComplete) visualCompletedOverride else item.isCompleted

    val scaleState = animateFloatAsState(
        targetValue = when {
            isHolding -> 0.975f
            visualCompleted -> 0.988f
            else -> 1f
        },
        animationSpec = motion.snappyDockSpring(),
        label = "habit_card_scale",
    )

    val containerBg by animateColorAsState(
        targetValue = when {
            isHighlighted -> MaterialTheme.colorScheme.primaryContainer
            visualCompleted -> colors.card.copy(alpha = 0.68f)
            else -> colors.card
        },
        animationSpec = motion.expressiveSpring(),
        label = "habit_card_bg",
    )

    val badgeBg by animateColorAsState(
        targetValue = if (visualCompleted) colors.emerald else spec.start,
        animationSpec = motion.expressiveSpring(),
        label = "habit_badge_bg",
    )
    val badgeFg = if (visualCompleted) colors.onEmerald else spec.onContainer
    val haloTone = if (visualCompleted) colors.emerald else spec.pillContainer
    val habitAccent = if (holdTargetToComplete) spec.pillContainer else colors.coral
    val perimeterGlowColor = if (colors.isDark) {
        lerp(habitAccent, Color.White, 0.35f)
    } else {
        habitAccent
    }
    val undoInteraction = remember { MutableInteractionSource() }

    SurfaceBentoCard(
        containerColor = containerBg,
        cornerRadius = 24.dp,
        onClick = null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isHighlighted) {
                    Modifier.border(
                        width = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
                    )
                } else {
                    Modifier
                },
            )
            .graphicsLayer {
                val baseS = if (popScaleState.value != 1f) popScaleState.value else scaleState.value
                scaleX = baseS
                scaleY = baseS
            }
            .pointerInput(habit.id) {
                val touchSlop = viewConfig.touchSlop
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.isConsumed || didComplete) return@awaitEachGesture

                    val downUptimeMs = SystemClock.uptimeMillis()
                    val disambiguationDeadlineMs = downUptimeMs + 150L
                    val startPos = down.position
                    val startedCompleted = latestIsCompleted

                    touchOriginLocal = startPos
                    tapHintMessage = null
                    holdTargetToComplete = !startedCompleted

                    // Disambiguation window (0..150ms): yield to vertical LazyColumn scrolling or child buttons
                    var yieldedToScrollOrChild = false
                    var liftedInDisambiguation = false
                    while (true) {
                        val remainingMs = disambiguationDeadlineMs - SystemClock.uptimeMillis()
                        if (remainingMs <= 0L) break
                        val event = withTimeoutOrNull(remainingMs) {
                            awaitPointerEvent(PointerEventPass.Main)
                        } ?: break
                        if (event.changes.any { it.isConsumed }) {
                            yieldedToScrollOrChild = true
                            break
                        }
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            liftedInDisambiguation = true
                            break
                        }
                        if (abs(change.position.y - startPos.y) > touchSlop) {
                            yieldedToScrollOrChild = true
                            break
                        }
                    }

                    if (yieldedToScrollOrChild) {
                        isHolding = false
                        return@awaitEachGesture
                    }

                    if (liftedInDisambiguation) {
                        isHolding = false
                        soundEngine.playSoftTap()
                        tapHintMessage = if (startedCompleted) {
                            "Hold 1.5s or tap Undo"
                        } else {
                            "Hold 2s to complete"
                        }
                        tapHintNonce += 1
                        return@awaitEachGesture
                    }

                    // Locked hold (>= 150ms): consume drag until finger lifts or completion triggers
                    isHolding = true
                    holdGestureNonce += 1

                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id }
                        if (change == null || !change.pressed) {
                            break
                        }
                        change.consume()
                    }

                    if (!didComplete) {
                        isHolding = false
                        val totalElapsedMs = SystemClock.uptimeMillis() - downUptimeMs
                        if (totalElapsedMs < 450L) {
                            soundEngine.playSoftTap()
                            tapHintMessage = if (startedCompleted) {
                                "Hold 1.5s or tap Undo"
                            } else {
                                "Hold 2s to complete"
                            }
                            tapHintNonce += 1
                        }
                    } else {
                        isHolding = false
                    }
                }
            },
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .drawBehind {
                        val p = holdProgressState.value
                        val bloom = completionBloomState.value
                        val cornerPx = 24.dp.toPx()
                        if (p > 0.001f && !didComplete) {
                            val center = if (touchOriginLocal == Offset.Zero) {
                                Offset(size.width * 0.5f, size.height * 0.5f)
                            } else {
                                touchOriginLocal
                            }
                            val maxDx = maxOf(center.x, size.width - center.x)
                            val maxDy = maxOf(center.y, size.height - center.y)
                            val fullRadius = hypot(maxDx, maxDy).coerceAtLeast(1f) * 1.15f
                            val currentRadius = (36.dp.toPx() + fullRadius * p).coerceAtLeast(1f)
                            val peakAlpha = (0.14f + 0.08f * p) * if (colors.isDark) 1f else 0.72f
                            drawRect(
                                brush = Brush.radialGradient(
                                    colorStops = arrayOf(
                                        0.0f to habitAccent.copy(alpha = peakAlpha),
                                        0.55f to habitAccent.copy(alpha = peakAlpha * 0.65f),
                                        0.82f to habitAccent.copy(alpha = peakAlpha * 0.22f),
                                        1.0f to Color.Transparent,
                                    ),
                                    center = center,
                                    radius = currentRadius,
                                ),
                                size = size,
                            )
                        }
                        if ((p > 0.001f && !didComplete) || bloom > 0.001f) {
                            val borderAlpha = if (didComplete) bloom * 0.90f else maxOf(p * 0.85f, bloom * 0.90f)
                            val strokeW = if (bloom > 0.01f) 2.25.dp.toPx() else 1.75.dp.toPx()
                            drawRoundRect(
                                color = perimeterGlowColor.copy(alpha = borderAlpha),
                                cornerRadius = CornerRadius(cornerPx, cornerPx),
                                style = Stroke(width = strokeW),
                            )
                        }
                    },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ScallopedHaloBadge(
                    icon = if (visualCompleted) Icons.Rounded.Check else habitIconFor(habit.resolvedIconKey()),
                    badgeColor = badgeBg,
                    iconTint = badgeFg,
                    haloColor = haloTone,
                    badgeSize = 44.dp,
                    iconSize = 20.dp,
                    coreShape = if (visualCompleted) {
                        CircleShape
                    } else {
                        ScallopedCookieShape(lobes = 8, depthFraction = 0.11f)
                    },
                    coreRotationDegrees = { if (didComplete) 0f else 45f * holdProgressState.value },
                    contentDescription = if (visualCompleted) "Completed" else null,
                    modifier = Modifier.graphicsLayer {
                        val badgeScale = if (didComplete) 1f else 1f + 0.12f * holdProgressState.value
                        scaleX = badgeScale
                        scaleY = badgeScale
                    },
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = habit.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            textDecoration = if (visualCompleted) {
                                TextDecoration.LineThrough
                            } else {
                                TextDecoration.None
                            },
                        ),
                        color = if (visualCompleted) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )

                    val detailLine = if (habit.subtitle.isNotBlank()) {
                        habit.subtitle
                    } else {
                        habit.scheduleSummary()
                    }
                    val holdStatusLabel = when {
                        isHolding && holdTargetToComplete -> "Keep holding to complete..."
                        isHolding && !holdTargetToComplete -> "Keep holding to unmark..."
                        else -> null
                    }
                    val displayedSubLine = tapHintMessage ?: holdStatusLabel ?: detailLine
                    val accentSubLine = tapHintMessage != null || holdStatusLabel != null
                    Crossfade(
                        targetState = displayedSubLine to accentSubLine,
                        animationSpec = tween(durationMillis = 120),
                        label = "habit_card_subline",
                    ) { (line, isAccented) ->
                        Text(
                            text = line,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isAccented) FontWeight.SemiBold else FontWeight.Normal,
                            ),
                            color = if (isAccented) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }

                if (visualCompleted) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.nestedPill,
                        ) {
                            Text(
                                text = HabitEntity.formatMinutes(habit.scheduledTimeMinutes),
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 11.5f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .tactilePressScale(interactionSource = undoInteraction)
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(colors.nestedPill)
                                .clickable(
                                    interactionSource = undoInteraction,
                                    indication = null,
                                ) {
                                    soundEngine.playUndoOrDelete()
                                    latestOnSetCompleted(false)
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Undo,
                                contentDescription = "Undo completion",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        HoldTimeOrProgressPill(
                            isHolding = isHolding,
                            holdProgressState = holdProgressState,
                            holdDurationMs = activeHoldDurationMs,
                            scheduledTimeMinutes = habit.scheduledTimeMinutes,
                            accentColor = MaterialTheme.colorScheme.primaryContainer,
                            onAccentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            idleColor = colors.nestedPill,
                            idleTextColor = MaterialTheme.colorScheme.onSurface,
                            fontFamily = fontFamily,
                            fontScale = fontScale,
                        )

                        val strictColor = when (strictness) {
                            StrictnessTier.GENTLE -> MaterialTheme.colorScheme.primary
                            StrictnessTier.ALARM -> if (colors.isDark) colors.lime else colors.emerald
                            StrictnessTier.LOCKDOWN -> colors.coral
                        }
                        val strictIcon = when (strictness) {
                            StrictnessTier.GENTLE -> Icons.Rounded.NotificationsNone
                            StrictnessTier.ALARM -> Icons.Rounded.Alarm
                            StrictnessTier.LOCKDOWN -> Icons.Rounded.Lock
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            if (streakDays >= 1) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalFireDepartment,
                                        contentDescription = null,
                                        tint = if (colors.isDark) colors.lime else colors.emerald,
                                        modifier = Modifier.size(12.dp),
                                    )
                                    Text(
                                        text = "${streakDays}d",
                                        style = cadenceTabularMetricStyle(
                                            fontFamily = fontFamily,
                                            sizeSp = 11f,
                                            fontScale = fontScale,
                                            weight = FontWeight.SemiBold,
                                        ),
                                        color = if (colors.isDark) colors.lime else colors.emerald,
                                    )
                                }
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = strictIcon,
                                    contentDescription = null,
                                    tint = strictColor,
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(
                                    text = strictness.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = strictColor,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HoldTimeOrProgressPill(
    isHolding: Boolean,
    holdProgressState: State<Float>,
    holdDurationMs: Long,
    scheduledTimeMinutes: Int,
    accentColor: Color,
    onAccentColor: Color,
    idleColor: Color,
    idleTextColor: Color,
    fontFamily: androidx.compose.ui.text.font.FontFamily,
    fontScale: Float,
) {
    Crossfade(
        targetState = isHolding,
        animationSpec = tween(durationMillis = 120),
        label = "hold_time_progress_pill",
    ) { holding ->
        if (holding) {
            val remainingSec = ((1f - holdProgressState.value).coerceIn(0f, 1f)) * (holdDurationMs / 1000f)
            val countdownLabel = String.format(Locale.US, "%.1fs", remainingSec)
            Surface(
                shape = CircleShape,
                color = accentColor,
            ) {
                Text(
                    text = countdownLabel,
                    style = cadenceTabularMetricStyle(
                        fontFamily = fontFamily,
                        sizeSp = 11.5f,
                        fontScale = fontScale,
                        weight = FontWeight.SemiBold,
                    ),
                    color = onAccentColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        } else {
            Surface(
                shape = CircleShape,
                color = idleColor,
            ) {
                Text(
                    text = HabitEntity.formatMinutes(scheduledTimeMinutes),
                    style = cadenceTabularMetricStyle(
                        fontFamily = fontFamily,
                        sizeSp = 11.5f,
                        fontScale = fontScale,
                        weight = FontWeight.SemiBold,
                    ),
                    color = idleTextColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun StarterRoutineCard(
    title: String,
    description: String,
    showStarterButton: Boolean,
    onSeedStarter: () -> Unit,
    onCreateHabit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val starterInteraction = remember { MutableInteractionSource() }
    val createInteraction = remember { MutableInteractionSource() }
    TonalBentoCard(
        tone = HabitColorTone.ROYAL_BLUE,
        cornerRadius = 28.dp,
        watermarkShape = FourLeafCloverShape(),
        modifier = modifier,
    ) { spec ->
        Column(
            modifier = Modifier.padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineSmall,
                color = spec.onContainer,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = spec.subtleText,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (showStarterButton) {
                    Button(
                        onClick = onSeedStarter,
                        interactionSource = starterInteraction,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = spec.pillContainer,
                            contentColor = spec.onPill,
                        ),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tactilePressScale(interactionSource = starterInteraction),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Starter Routine",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = spec.onContainer.copy(alpha = 0.12f),
                    modifier = Modifier
                        .tactilePressScale(interactionSource = createInteraction)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = createInteraction,
                            indication = null,
                            onClick = onCreateHabit,
                        ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = spec.onContainer,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Create Habit",
                            style = MaterialTheme.typography.labelLarge,
                            color = spec.onContainer,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HydrationSpotlightBanner(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val bannerInteraction = remember { MutableInteractionSource() }
    val closeInteraction = remember { MutableInteractionSource() }
    SurfaceBentoCard(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        cornerRadius = 22.dp,
        onClick = onDismiss,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp),
                )
            }
            Text(
                text = "Tap +1 Glass to log your first drink — use + anytime to add daily or weekly habits",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.weight(1f),
            )
            Box(
                modifier = Modifier
                    .tactilePressScale(interactionSource = closeInteraction)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (colors.isDark) {
                            Color.Black.copy(alpha = 0.24f)
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.12f)
                        },
                    )
                    .clickable(
                        interactionSource = closeInteraction,
                        indication = null,
                        onClick = onDismiss,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss tip",
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun QuietStatusBanner(
    state: ActiveQuietState,
    heldCount: Int,
    onResumeNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val resumeInteraction = remember { MutableInteractionSource() }

    val untilPart = if (state.endsAtEpochMs > 0L) {
        " until ${QuietWindowEvaluator.formatEpochTime(state.endsAtEpochMs)}"
    } else {
        ""
    }
    val headline = "${state.label}$untilPart"
    val subline = when (state.effectivePolicy) {
        QuietAfterWindowPolicy.DROP -> "All alarms & snoozes paused"
        QuietAfterWindowPolicy.HOLD_AND_RESUME -> if (heldCount > 0) {
            "$heldCount ${if (heldCount == 1) "reminder" else "reminders"} held"
        } else {
            "Holding reminders until ended"
        }
    }

    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsPaused,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "$headline  •  $subline",
                style = cadenceTabularMetricStyle(
                    fontFamily = fontFamily,
                    sizeSp = 12.5f,
                    fontScale = fontScale,
                    weight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (state.isManual) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .tactilePressScale(interactionSource = resumeInteraction)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = resumeInteraction,
                            indication = null,
                            onClick = onResumeNow,
                        ),
                ) {
                    Text(
                        text = "Resume Now",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

private fun bucketIcon(bucket: TimeOfDayBucket): ImageVector = when (bucket) {
    TimeOfDayBucket.MORNING -> Icons.Rounded.WbSunny
    TimeOfDayBucket.AFTERNOON -> Icons.Rounded.WbSunny
    TimeOfDayBucket.EVENING -> Icons.Rounded.WbTwilight
    TimeOfDayBucket.NIGHT -> Icons.Rounded.Bedtime
}
