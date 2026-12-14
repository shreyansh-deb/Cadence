package com.cadence.routine.feature.routines

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.CadenceSnackbarData
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.LocalCadenceHazeState
import com.cadence.routine.core.designsystem.components.ScallopedHaloBadge
import com.cadence.routine.core.designsystem.components.SurfaceBentoCard
import com.cadence.routine.core.designsystem.components.TonalBentoCard
import com.cadence.routine.core.designsystem.components.cadenceGlassSurface
import com.cadence.routine.core.designsystem.components.cadenceItemPlacement
import com.cadence.routine.core.designsystem.components.habitIconFor
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.TimeOfDayBucket
import dev.chrisbanes.haze.hazeSource

@Composable
fun RoutinesScreen(
    habits: List<HabitEntity>,
    soundEngine: CadenceSoundEngine,
    listState: LazyListState = rememberLazyListState(),
    onAddHabit: () -> Unit,
    onEditHabit: (HabitEntity) -> Unit,
    onToggleHabitActive: (HabitEntity, Boolean) -> Unit,
    onDeleteHabit: (HabitEntity) -> Unit,
    onSeedStarterRoutine: () -> Unit,
    onShowSnackbar: (CadenceSnackbarData) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val hazeState = LocalCadenceHazeState.current
    val activeCount = habits.count { it.isActive }
    val sourceModifier = if (hazeState != null) {
        Modifier.hazeSource(state = hazeState, key = "routines")
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(sourceModifier)
                .statusBarsPadding(),
            contentPadding = PaddingValues(
                start = 18.dp,
                end = 18.dp,
                top = 16.dp,
                bottom = 128.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(key = "routines_header", contentType = "header") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 136.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "Schedule & habits",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Routines",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            if (habits.isEmpty()) {
                item(key = "routines_empty_starter", contentType = "empty_state") {
                    val starterInteraction = remember { MutableInteractionSource() }
                    val customInteraction = remember { MutableInteractionSource() }
                    TonalBentoCard(
                        tone = HabitColorTone.PLUM,
                        cornerRadius = 28.dp,
                        watermarkShape = ScallopedCookieShape(lobes = 8, depthFraction = 0.12f),
                        modifier = cadenceItemPlacement(motion.animationsEnabled),
                    ) { spec ->
                        Column(
                            modifier = Modifier.padding(24.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ScallopedHaloBadge(
                                icon = Icons.Rounded.AutoAwesome,
                                badgeColor = spec.pillContainer,
                                iconTint = spec.onPill,
                                haloColor = spec.pillContainer,
                                badgeSize = 48.dp,
                                iconSize = 22.dp,
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Your routine is empty",
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = spec.onContainer,
                                )
                                Text(
                                    text = "Add a starter set with Hydration (08:00 - 24:00), Evening Dry Fruits (19:30), and Friday Content Session (18:00), or craft a habit from scratch.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = spec.subtleText,
                                )
                            }

                            Button(
                                onClick = {
                                    soundEngine.playHabitComplete()
                                    onSeedStarterRoutine()
                                    onShowSnackbar(
                                        CadenceSnackbarData(
                                            message = "Added starter routine",
                                            icon = Icons.Rounded.AutoAwesome,
                                        ),
                                    )
                                },
                                interactionSource = starterInteraction,
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = spec.pillContainer,
                                    contentColor = spec.onPill,
                                ),
                                contentPadding = PaddingValues(vertical = 14.dp, horizontal = 20.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = starterInteraction),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Add Starter Routine",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                            }

                            Surface(
                                shape = CircleShape,
                                color = spec.onContainer.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = customInteraction)
                                    .clip(CircleShape)
                                    .clickable(
                                        interactionSource = customInteraction,
                                        indication = null,
                                    ) {
                                        soundEngine.playSoftTap()
                                        onAddHabit()
                                    },
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = null,
                                        tint = spec.onContainer,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Create Custom Habit",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = spec.onContainer,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                val grouped = FrequencyType.entries.mapNotNull { type ->
                    val list = habits.filter { it.resolvedFrequency() == type }
                    if (list.isEmpty()) null else type to list
                }

                grouped.forEach { (freqType, list) ->
                    item(key = "freq_group_${freqType.name}", contentType = "group_header") {
                        Row(
                            modifier = cadenceItemPlacement(
                                enabled = motion.animationsEnabled,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = 2.dp),
                            ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${freqType.label} Habits",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "${list.size}",
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12.5f,
                                    fontScale = fontScale,
                                    weight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }

                    items(
                        items = list,
                        key = { "routine_habit_${it.id}" },
                        contentType = { "routine_card" },
                    ) { habit ->
                        RoutineManagementCard(
                            habit = habit,
                            onEdit = {
                                soundEngine.playSoftTap()
                                onEditHabit(habit)
                            },
                            onToggleActive = { active ->
                                soundEngine.playToggle(active)
                                onToggleHabitActive(habit, active)
                            },
                            onDelete = {
                                soundEngine.playUndoOrDelete()
                                onDeleteHabit(habit)
                            },
                            modifier = cadenceItemPlacement(motion.animationsEnabled),
                        )
                    }
                }
            }
        }

        if (habits.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(top = 20.dp, end = 18.dp)
                    .shadow(elevation = 8.dp, shape = CircleShape, clip = false)
                    .cadenceGlassSurface(
                        shape = CircleShape,
                        solidColor = colors.card,
                    ),
            ) {
                Text(
                    text = "$activeCount/${habits.size} active",
                    style = cadenceTabularMetricStyle(
                        fontFamily = fontFamily,
                        sizeSp = 12f,
                        fontScale = fontScale,
                        weight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun RoutineManagementCard(
    habit: HabitEntity,
    onEdit: () -> Unit,
    onToggleActive: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val spec = colors.tonalBento(habit.resolvedColorTone())
    val strictness = habit.resolvedStrictness()

    val editInteraction = remember { MutableInteractionSource() }
    val deleteInteraction = remember { MutableInteractionSource() }

    SurfaceBentoCard(
        containerColor = colors.card,
        cornerRadius = 24.dp,
        watermarkShape = FourLeafCloverShape(),
        watermarkColor = spec.start,
        onClick = onEdit,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ScallopedHaloBadge(
                    icon = habitIconFor(habit.resolvedIconKey()),
                    badgeColor = spec.start,
                    iconTint = spec.onContainer,
                    haloColor = spec.pillContainer,
                    badgeSize = 44.dp,
                    iconSize = 20.dp,
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Text(
                        text = habit.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (habit.isActive) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = habit.scheduleSummary(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                ExpressiveSwitch(
                    checked = habit.isActive,
                    onCheckedChange = onToggleActive,
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = CircleShape,
                        color = colors.nestedPill,
                    ) {
                        Text(
                            text = strictness.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp),
                        )
                    }
                    if (habit.resolvedFrequency() != FrequencyType.INTERVAL) {
                        val period = TimeOfDayBucket.fromMinutes(habit.scheduledTimeMinutes)
                        Surface(
                            shape = CircleShape,
                            color = colors.nestedPill,
                        ) {
                            Text(
                                text = period.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    if (habit.subtitle.isNotBlank()) {
                        Text(
                            text = habit.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        interactionSource = editInteraction,
                        modifier = Modifier
                            .tactilePressScale(interactionSource = editInteraction)
                            .size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = "Edit",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        interactionSource = deleteInteraction,
                        modifier = Modifier
                            .tactilePressScale(interactionSource = deleteInteraction)
                            .size(34.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete",
                            tint = colors.coral,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
