package com.cadence.routine.feature.routines

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.habitIconFor
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.data.local.FrequencyType
import com.cadence.routine.data.local.HabitColorTone
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.HabitIconKey
import com.cadence.routine.data.local.StrictnessTier
import com.cadence.routine.data.local.TimeOfDayBucket
import java.time.DayOfWeek

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditHabitSheet(
    existingHabit: HabitEntity?,
    hydrationUnitMl: Int = 300,
    soundEngine: CadenceSoundEngine,
    onSave: (HabitEntity) -> Unit,
    onDelete: ((HabitEntity) -> Unit)? = null,
    onTestReminder: ((HabitEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var title by remember(existingHabit) { mutableStateOf(existingHabit?.title ?: "") }
    var subtitle by remember(existingHabit) { mutableStateOf(existingHabit?.subtitle ?: "") }
    var selectedTone by remember(existingHabit) {
        mutableStateOf(existingHabit?.resolvedColorTone() ?: HabitColorTone.PLUM)
    }
    var selectedIcon by remember(existingHabit) {
        mutableStateOf(existingHabit?.resolvedIconKey() ?: HabitIconKey.FOCUS)
    }
    var frequency by remember(existingHabit) {
        mutableStateOf(existingHabit?.resolvedFrequency() ?: FrequencyType.DAILY)
    }
    var startMinutes by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.startTimeMinutes ?: 8 * 60)
    }
    var endMinutes by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.endTimeMinutes ?: 24 * 60)
    }
    var intervalMinutes by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.intervalMinutes ?: 90)
    }
    var targetCount by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.targetCount ?: if (selectedIcon == HabitIconKey.WATER) 8 else 1)
    }
    var scheduledMinutes by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.scheduledTimeMinutes ?: 19 * 60 + 30)
    }
    var daysMask by remember(existingHabit) {
        mutableIntStateOf(existingHabit?.daysOfWeekMask ?: HabitEntity.dayBit(DayOfWeek.FRIDAY))
    }
    var strictness by remember(existingHabit) {
        mutableStateOf(existingHabit?.resolvedStrictness() ?: StrictnessTier.GENTLE)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheetContainer,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (existingHabit == null) "New Habit" else "Edit Habit",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (existingHabit != null && onDelete != null) {
                        IconButton(
                            onClick = {
                                soundEngine.playUndoOrDelete()
                                onDelete(existingHabit)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Habit",
                                tint = colors.coral,
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            soundEngine.playSoftTap()
                            onDismiss()
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // Title & Note Inputs
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                TextField(
                    value = title,
                    onValueChange = { title = it },
                    placeholder = {
                        Text(
                            text = "Habit name (e.g., Hydration, Evening Dry Fruits)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = colors.sheetField,
                        unfocusedContainerColor = colors.sheetField,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )

                TextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    placeholder = {
                        Text(
                            text = "Short cue or note (optional)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(20.dp),
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = colors.sheetField,
                        unfocusedContainerColor = colors.sheetField,
                        focusedIndicatorColor = Color.Transparent,
                        unfocusedIndicatorColor = Color.Transparent,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            // Tonal Color + Icon Picker
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Color & Icon",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HabitColorTone.entries.forEach { tone ->
                        val active = selectedTone == tone
                        val spec = colors.tonalBento(tone)
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(
                                    if (active) {
                                        ScallopedCookieShape(lobes = 8, depthFraction = 0.12f)
                                    } else {
                                        CircleShape
                                    },
                                )
                                .background(spec.start)
                                .clickable {
                                    soundEngine.playSoftTap()
                                    selectedTone = tone
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (active) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = tone.label,
                                    tint = spec.onContainer,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    HabitIconKey.entries.forEach { iconKey ->
                        val active = selectedIcon == iconKey
                        val bg by animateColorAsState(
                            targetValue = if (active) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                colors.sheetField
                            },
                            animationSpec = motion.expressiveSpring(),
                            label = "icon_pick_bg",
                        )
                        val fg = if (active) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }

                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(bg)
                                .clickable {
                                    soundEngine.playSoftTap()
                                    selectedIcon = iconKey
                                    if (iconKey == HabitIconKey.WATER && frequency == FrequencyType.INTERVAL && targetCount == 1) {
                                        targetCount = 8
                                    }
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = habitIconFor(iconKey),
                                contentDescription = iconKey.label,
                                tint = fg,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }

            // 3-Way Frequency Segmented Pill
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Frequency",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = CircleShape,
                    color = colors.sheetField,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        FrequencyType.entries.forEach { option ->
                            val selected = frequency == option
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = motion.expressiveSpring(),
                                label = "freq_seg_bg",
                            )
                            val fg = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .clickable {
                                        soundEngine.playSoftTap()
                                        frequency = option
                                        if (option == FrequencyType.INTERVAL && targetCount < 2) {
                                            targetCount = 8
                                        }
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                // Dynamic Progressive-Disclosure Controls
                AnimatedContent(
                    targetState = frequency,
                    label = "freq_disclosure",
                ) { mode ->
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = colors.sheetField,
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioNoBouncy,
                                    stiffness = Spring.StiffnessMediumLow,
                                ),
                            ),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (mode) {
                                FrequencyType.INTERVAL -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        TimePillButton(
                                            label = "Start",
                                            minutes = startMinutes,
                                            onClick = {
                                                val h = (startMinutes / 60).coerceIn(0, 23)
                                                val m = startMinutes % 60
                                                TimePickerDialog(
                                                    context,
                                                    { _, pickedH, pickedM ->
                                                        soundEngine.playSoftTap()
                                                        val pickedStart = pickedH * 60 + pickedM
                                                        startMinutes = pickedStart
                                                        if (endMinutes <= pickedStart) {
                                                            endMinutes = (pickedStart + 60).coerceAtMost(24 * 60)
                                                        }
                                                    },
                                                    h,
                                                    m,
                                                    true,
                                                ).show()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        TimePillButton(
                                            label = "End",
                                            minutes = endMinutes,
                                            onClick = {
                                                val h = (endMinutes / 60).coerceIn(0, 23)
                                                val m = endMinutes % 60
                                                TimePickerDialog(
                                                    context,
                                                    { _, pickedH, pickedM ->
                                                        soundEngine.playSoftTap()
                                                        val picked = pickedH * 60 + pickedM
                                                        val resolvedEnd = if (picked == 0) 24 * 60 else picked
                                                        endMinutes = if (resolvedEnd <= startMinutes) {
                                                            (startMinutes + 60).coerceAtMost(24 * 60)
                                                        } else {
                                                            resolvedEnd
                                                        }
                                                    },
                                                    h,
                                                    m,
                                                    true,
                                                ).show()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

                                    // Cadence pills
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(
                                            text = "Cadence",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            listOf(45, 60, 90, 120).forEach { mins ->
                                                val active = intervalMinutes == mins
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (active) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        colors.sheetContainer
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            soundEngine.playSoftTap()
                                                            intervalMinutes = mins
                                                        },
                                                ) {
                                                    Text(
                                                        text = "${mins}m",
                                                        style = cadenceTabularMetricStyle(
                                                            fontFamily = fontFamily,
                                                            sizeSp = 12f,
                                                            fontScale = fontScale,
                                                            weight = FontWeight.SemiBold,
                                                        ),
                                                        color = if (active) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
                                                        textAlign = TextAlign.Center,
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(vertical = 9.dp),
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Daily Target stepper
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = "Daily Target",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = if (selectedIcon == HabitIconKey.WATER) {
                                                    "${targetCount * hydrationUnitMl} ml total"
                                                } else {
                                                    "$targetCount check-ins per day"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        ) {
                                            StepperCircleButton(
                                                icon = Icons.Rounded.Remove,
                                                contentDescription = "Decrease target",
                                                onClick = {
                                                    if (targetCount > 1) {
                                                        targetCount -= 1
                                                        soundEngine.playDetentTick()
                                                    }
                                                },
                                            )
                                            Text(
                                                text = targetCount.toString(),
                                                style = cadenceTabularMetricStyle(
                                                    fontFamily = fontFamily,
                                                    sizeSp = 16f,
                                                    fontScale = fontScale,
                                                    weight = FontWeight.Bold,
                                                ),
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                            StepperCircleButton(
                                                icon = Icons.Rounded.Add,
                                                contentDescription = "Increase target",
                                                onClick = {
                                                    if (targetCount < 16) {
                                                        targetCount += 1
                                                        soundEngine.playDetentTick()
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }

                                FrequencyType.DAILY -> {
                                    TimePillButton(
                                        label = "Reminder Time",
                                        minutes = scheduledMinutes,
                                        showPeriodBadge = true,
                                        onClick = {
                                            val h = (scheduledMinutes / 60).coerceIn(0, 23)
                                            val m = scheduledMinutes % 60
                                            TimePickerDialog(
                                                context,
                                                { _, pickedH, pickedM ->
                                                    soundEngine.playSoftTap()
                                                    scheduledMinutes = pickedH * 60 + pickedM
                                                },
                                                h,
                                                m,
                                                true,
                                            ).show()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }

                                FrequencyType.WEEKLY -> {
                                    Text(
                                        text = "Active Weekdays",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )

                                    val dayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        dayLetters.forEachIndexed { idx, letter ->
                                            val bit = 1 shl idx
                                            val active = (daysMask and bit) != 0
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(
                                                        if (active) {
                                                            ScallopedCookieShape(lobes = 8, depthFraction = 0.11f)
                                                        } else {
                                                            CircleShape
                                                        },
                                                    )
                                                    .background(
                                                        if (active) {
                                                            MaterialTheme.colorScheme.primary
                                                        } else {
                                                            colors.sheetContainer
                                                        },
                                                    )
                                                    .clickable {
                                                        soundEngine.playSoftTap()
                                                        val toggled = daysMask xor bit
                                                        if (toggled != 0) {
                                                            daysMask = toggled
                                                        }
                                                    },
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Text(
                                                    text = letter,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (active) {
                                                        MaterialTheme.colorScheme.onPrimary
                                                    } else {
                                                        MaterialTheme.colorScheme.onSurface
                                                    },
                                                )
                                            }
                                        }
                                    }

                                    TimePillButton(
                                        label = "Reminder Time",
                                        minutes = scheduledMinutes,
                                        showPeriodBadge = true,
                                        onClick = {
                                            val h = (scheduledMinutes / 60).coerceIn(0, 23)
                                            val m = scheduledMinutes % 60
                                            TimePickerDialog(
                                                context,
                                                { _, pickedH, pickedM ->
                                                    soundEngine.playSoftTap()
                                                    scheduledMinutes = pickedH * 60 + pickedM
                                                },
                                                h,
                                                m,
                                                true,
                                            ).show()
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3-Way Strictness Segmented Pill
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Strictness",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    shape = CircleShape,
                    color = colors.sheetField,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        StrictnessTier.entries.forEach { tier ->
                            val selected = strictness == tier
                            val bg by animateColorAsState(
                                targetValue = if (selected) {
                                    when (tier) {
                                        StrictnessTier.GENTLE -> MaterialTheme.colorScheme.primary
                                        StrictnessTier.ALARM -> colors.lime
                                        StrictnessTier.LOCKDOWN -> colors.coral
                                    }
                                } else {
                                    Color.Transparent
                                },
                                animationSpec = motion.expressiveSpring(),
                                label = "strictness_seg_bg",
                            )
                            val fg = if (selected) {
                                when (tier) {
                                    StrictnessTier.GENTLE -> MaterialTheme.colorScheme.onPrimary
                                    StrictnessTier.ALARM -> colors.onLime
                                    StrictnessTier.LOCKDOWN -> colors.onCoral
                                }
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(CircleShape)
                                    .background(bg)
                                    .clickable {
                                        soundEngine.playSoftTap()
                                        strictness = tier
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tier.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = strictness.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )
            }

            val buildHabitEntity = { resolvedTitle: String ->
                val finalTarget = if (frequency == FrequencyType.INTERVAL) {
                    targetCount.coerceAtLeast(1)
                } else {
                    1
                }
                HabitEntity(
                    id = existingHabit?.id ?: 0L,
                    title = resolvedTitle,
                    subtitle = subtitle.trim(),
                    iconKey = selectedIcon.name,
                    colorTone = selectedTone.name,
                    frequencyType = frequency.name,
                    startTimeMinutes = startMinutes,
                    endTimeMinutes = endMinutes,
                    intervalMinutes = intervalMinutes,
                    targetCount = finalTarget,
                    scheduledTimeMinutes = scheduledMinutes,
                    daysOfWeekMask = if (frequency == FrequencyType.WEEKLY) daysMask else HabitEntity.ALL_DAYS_MASK,
                    strictness = strictness.name,
                    isActive = existingHabit?.isActive ?: true,
                    sortOrder = existingHabit?.sortOrder ?: 10,
                )
            }

            if (existingHabit != null && onTestReminder != null) {
                val testInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = colors.sheetField,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactilePressScale(interactionSource = testInteraction)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = testInteraction,
                            indication = null,
                        ) {
                            val cleanTitle = title.trim().ifEmpty { existingHabit.title }
                            soundEngine.playSoftTap()
                            onTestReminder(buildHabitEntity(cleanTitle))
                        },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Test Reminder (5s)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.sheetContainer,
                        ) {
                            Text(
                                text = strictness.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            // Save Button
            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) return@Button
                    val entity = buildHabitEntity(cleanTitle)
                    soundEngine.playHabitComplete()
                    onSave(entity)
                },
                enabled = title.trim().isNotEmpty(),
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (existingHabit == null) "Save Habit" else "Update Habit",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }
}

@Composable
private fun TimePillButton(
    label: String,
    minutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showPeriodBadge: Boolean = false,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.sheetContainer,
        modifier = modifier
            .tactilePressScale(interactionSource = interactionSource)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = HabitEntity.formatMinutes(minutes),
                    style = cadenceTabularMetricStyle(
                        fontFamily = fontFamily,
                        sizeSp = 14f,
                        fontScale = fontScale,
                        weight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (showPeriodBadge) {
                    val period = TimeOfDayBucket.fromMinutes(minutes)
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = period.label,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StepperCircleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .tactilePressScale(interactionSource = interactionSource)
            .size(34.dp)
            .clip(CircleShape)
            .background(colors.sheetContainer)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(18.dp),
        )
    }
}
