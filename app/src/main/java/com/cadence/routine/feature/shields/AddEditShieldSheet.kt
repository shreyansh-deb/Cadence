package com.cadence.routine.feature.shields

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Preview
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.LocalCadenceMotion
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.shield.InstalledAppsRepository
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.entity.ShieldRuleEntity
import com.cadence.routine.data.local.entity.ShieldRuleType
import kotlin.math.roundToInt

/**
 * 100% solid opaque progressive-disclosure editor sheet for creating and editing [ShieldRuleEntity].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddEditShieldSheet(
    existingRule: ShieldRuleEntity?,
    habits: List<HabitEntity>,
    installedAppsRepository: InstalledAppsRepository,
    soundEngine: CadenceSoundEngine,
    guidedPreset: Boolean = false,
    onSave: (ShieldRuleEntity) -> Unit,
    onDelete: ((ShieldRuleEntity) -> Unit)? = null,
    onPreviewShield: ((ShieldRuleEntity) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val motion = LocalCadenceMotion.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val activeHabits = remember(habits) { habits.filter { it.isActive } }

    var title by remember(existingRule, guidedPreset) {
        mutableStateOf(
            existingRule?.title ?: if (guidedPreset) "Night Wind-Down" else "",
        )
    }
    var hasEditedTitle by remember(existingRule) { mutableStateOf(existingRule != null) }
    var ruleType by remember(existingRule) {
        mutableStateOf(existingRule?.ruleType ?: ShieldRuleType.SCHEDULED)
    }
    var selectedPackages by remember(existingRule) {
        mutableStateOf(existingRule?.blockedPackages() ?: emptyList())
    }
    var startMinutes by remember(existingRule) {
        mutableIntStateOf(
            existingRule?.startTimeMinutes ?: when (ruleType) {
                ShieldRuleType.HABIT_GATED -> 18 * 60
                else -> 23 * 60 + 30
            },
        )
    }
    var endMinutes by remember(existingRule) {
        mutableIntStateOf(existingRule?.endTimeMinutes ?: 7 * 60)
    }
    var daysMask by remember(existingRule) {
        mutableIntStateOf(
            existingRule?.daysOfWeekMask?.takeIf { it != 0 } ?: HabitEntity.ALL_DAYS_MASK,
        )
    }
    var dailyLimitMinutes by remember(existingRule) {
        mutableIntStateOf(existingRule?.dailyLimitMinutes?.coerceIn(10, 180) ?: 45)
    }
    var linkedHabitId by remember(existingRule, activeHabits) {
        mutableStateOf(
            existingRule?.linkedHabitId
                ?.takeIf { id -> activeHabits.any { it.id == id } }
                ?: activeHabits.firstOrNull()?.id,
        )
    }
    var showAppPicker by remember { mutableStateOf(false) }
    var lastSliderStep by remember { mutableIntStateOf(-1) }

    val buildRuleDraft = { cleanTitle: String ->
        ShieldRuleEntity(
            id = existingRule?.id ?: 0L,
            title = cleanTitle,
            ruleType = ruleType,
            blockedPackagesCsv = selectedPackages.joinToString(","),
            startTimeMinutes = startMinutes,
            endTimeMinutes = endMinutes,
            daysOfWeekMask = daysMask,
            dailyLimitMinutes = dailyLimitMinutes,
            linkedHabitId = if (ruleType == ShieldRuleType.HABIT_GATED) linkedHabitId else null,
            isActive = existingRule?.isActive ?: true,
            gracePassUntilEpochMs = existingRule?.gracePassUntilEpochMs ?: 0L,
            gracePassesUsedToday = existingRule?.gracePassesUsedToday ?: 0,
            gracePassDateKey = existingRule?.gracePassDateKey.orEmpty(),
        )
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
                    text = if (existingRule == null) "New Focus Shield" else "Edit Focus Shield",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (existingRule != null && onDelete != null) {
                        IconButton(
                            onClick = {
                                soundEngine.playUndoOrDelete()
                                onDelete(existingRule)
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete Shield",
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

            // Step 1: Name & Mode
            TextField(
                value = title,
                onValueChange = {
                    hasEditedTitle = true
                    title = it
                },
                placeholder = { Text("Rule name (e.g., Night Wind-Down)") },
                singleLine = true,
                shape = RoundedCornerShape(20.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = colors.sheetField,
                    unfocusedContainerColor = colors.sheetField,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                ),
                modifier = Modifier.fillMaxWidth(),
            )

            // 3-Way Segmented Pill
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "1. Choose Shield Style",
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
                        ShieldRuleType.entries.forEach { option ->
                            val selected = ruleType == option
                            val bg by animateColorAsState(
                                targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                animationSpec = motion.expressiveSpring(),
                                label = "shield_mode_pill_bg",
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
                                        if (ruleType != option && existingRule == null) {
                                            when (option) {
                                                ShieldRuleType.HABIT_GATED -> {
                                                    startMinutes = 18 * 60
                                                    if (!hasEditedTitle || title.isBlank()) {
                                                        title = "Evening Earn Unlock"
                                                    }
                                                }
                                                ShieldRuleType.SCHEDULED -> {
                                                    startMinutes = 23 * 60 + 30
                                                    endMinutes = 7 * 60
                                                    if (!hasEditedTitle || title.isBlank()) {
                                                        title = "Night Wind-Down"
                                                    }
                                                }
                                                ShieldRuleType.DAILY_LIMIT -> {
                                                    dailyLimitMinutes = 45
                                                    if (!hasEditedTitle || title.isBlank()) {
                                                        title = "Social Daily Cap"
                                                    }
                                                }
                                            }
                                        }
                                        ruleType = option
                                    }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = fg,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                Text(
                    text = ruleType.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 4.dp),
                )

                Text(
                    text = "2. Configure Conditions",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                // Progressive disclosure parameters container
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
                    AnimatedContent(
                        targetState = ruleType,
                        label = "shield_mode_details",
                    ) { mode ->
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            when (mode) {
                                ShieldRuleType.SCHEDULED -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        ShieldTimeFieldPill(
                                            label = "Start",
                                            minutes = startMinutes,
                                            onClick = {
                                                TimePickerDialog(
                                                    context,
                                                    { _, h, m ->
                                                        soundEngine.playSoftTap()
                                                        startMinutes = h * 60 + m
                                                    },
                                                    (startMinutes / 60).coerceIn(0, 23),
                                                    startMinutes % 60,
                                                    true,
                                                ).show()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                        ShieldTimeFieldPill(
                                            label = "End",
                                            minutes = endMinutes,
                                            onClick = {
                                                TimePickerDialog(
                                                    context,
                                                    { _, h, m ->
                                                        soundEngine.playSoftTap()
                                                        endMinutes = h * 60 + m
                                                    },
                                                    (endMinutes / 60).coerceIn(0, 23),
                                                    endMinutes % 60,
                                                    true,
                                                ).show()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )
                                    }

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
                                                        if (active) MaterialTheme.colorScheme.primary else colors.sheetContainer,
                                                    )
                                                    .clickable {
                                                        soundEngine.playSoftTap()
                                                        val next = daysMask xor bit
                                                        if (next != 0) daysMask = next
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
                                }

                                ShieldRuleType.DAILY_LIMIT -> {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column {
                                            Text(
                                                text = "Daily allowance",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Resets automatically at midnight",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Text(
                                            text = "${dailyLimitMinutes}m",
                                            style = cadenceTabularMetricStyle(
                                                fontFamily = fontFamily,
                                                sizeSp = 17f,
                                                fontScale = fontScale,
                                                weight = FontWeight.Bold,
                                            ),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }

                                    Slider(
                                        value = dailyLimitMinutes.toFloat(),
                                        onValueChange = { raw ->
                                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(10, 180)
                                            val step = (snapped - 10) / 5
                                            if (step != lastSliderStep) {
                                                lastSliderStep = step
                                                soundEngine.playDetentTick()
                                            }
                                            dailyLimitMinutes = snapped
                                        },
                                        valueRange = 10f..180f,
                                        steps = 33,
                                        colors = SliderDefaults.colors(
                                            thumbColor = MaterialTheme.colorScheme.primary,
                                            activeTrackColor = MaterialTheme.colorScheme.primary,
                                            inactiveTrackColor = colors.sheetContainer,
                                            activeTickColor = MaterialTheme.colorScheme.onPrimary,
                                            inactiveTickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                        ),
                                    )
                                }

                                ShieldRuleType.HABIT_GATED -> {
                                    Text(
                                        text = "Unlock once completed",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )

                                    if (activeHabits.isEmpty()) {
                                        Text(
                                            text = "Create an active habit in Routines to link it with an Earn Unlock shield.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.coral,
                                        )
                                    } else {
                                        LazyRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            items(
                                                items = activeHabits,
                                                key = { "gate_habit_${it.id}" },
                                                contentType = { "gate_chip" },
                                            ) { habit ->
                                                val selected = linkedHabitId == habit.id
                                                val chipBg by animateColorAsState(
                                                    targetValue = if (selected) {
                                                        MaterialTheme.colorScheme.primary
                                                    } else {
                                                        colors.sheetContainer
                                                    },
                                                    label = "gate_habit_bg",
                                                )
                                                val chipFg = if (selected) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }

                                                Surface(
                                                    shape = CircleShape,
                                                    color = chipBg,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable {
                                                            soundEngine.playSoftTap()
                                                            linkedHabitId = habit.id
                                                        },
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    ) {
                                                        if (selected) {
                                                            Icon(
                                                                imageVector = Icons.Rounded.Check,
                                                                contentDescription = null,
                                                                tint = chipFg,
                                                                modifier = Modifier.size(15.dp),
                                                            )
                                                        }
                                                        Text(
                                                            text = habit.title,
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = chipFg,
                                                            maxLines = 1,
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        ShieldTimeFieldPill(
                                            label = "Active after",
                                            minutes = startMinutes,
                                            onClick = {
                                                TimePickerDialog(
                                                    context,
                                                    { _, h, m ->
                                                        soundEngine.playSoftTap()
                                                        startMinutes = h * 60 + m
                                                    },
                                                    (startMinutes / 60).coerceIn(0, 23),
                                                    startMinutes % 60,
                                                    true,
                                                ).show()
                                            },
                                            modifier = Modifier.weight(1f),
                                        )

                                        Surface(
                                            shape = CircleShape,
                                            color = if (startMinutes == 0) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                colors.sheetContainer
                                            },
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .clickable {
                                                    soundEngine.playSoftTap()
                                                    startMinutes = 0
                                                },
                                        ) {
                                            Text(
                                                text = "All day",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (startMinutes == 0) {
                                                    MaterialTheme.colorScheme.onPrimary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Step 3: Apps to Shield selector
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "3. Apps to shield",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (selectedPackages.isEmpty()) {
                                    "Choose apps monitored by this rule"
                                } else {
                                    "${selectedPackages.size} selected"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        val selectInteraction = remember { MutableInteractionSource() }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier
                                .tactilePressScale(interactionSource = selectInteraction)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = selectInteraction,
                                    indication = null,
                                ) {
                                    soundEngine.playSoftTap()
                                    showAppPicker = true
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Apps,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = "Select Apps (${selectedPackages.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }

                    if (selectedPackages.isNotEmpty()) {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(
                                items = selectedPackages,
                                key = { "picked_chip_$it" },
                                contentType = { "selected_app_chip" },
                            ) { pkg ->
                                Surface(
                                    shape = CircleShape,
                                    color = colors.sheetContainer,
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 6.dp, end = 10.dp, top = 5.dp, bottom = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        AppIconThumbnail(
                                            packageName = pkg,
                                            installedAppsRepository = installedAppsRepository,
                                            size = 22.dp,
                                        )
                                        Text(
                                            text = installedAppsRepository.getAppLabel(pkg),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.Close,
                                            contentDescription = "Remove app",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier
                                                .size(14.dp)
                                                .clickable {
                                                    soundEngine.playUndoOrDelete()
                                                    selectedPackages = selectedPackages.filterNot { it == pkg }
                                                },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Preview button when editing an existing rule
            if (existingRule != null && onPreviewShield != null) {
                val previewInteraction = remember { MutableInteractionSource() }
                Surface(
                    shape = CircleShape,
                    color = colors.sheetField,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tactilePressScale(interactionSource = previewInteraction)
                        .clip(CircleShape)
                        .clickable(
                            interactionSource = previewInteraction,
                            indication = null,
                        ) {
                            soundEngine.playSoftTap()
                            val cleanTitle = title.trim().ifEmpty { existingRule.title }
                            onPreviewShield(buildRuleDraft(cleanTitle))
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
                                imageVector = Icons.Rounded.Preview,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = "Preview Shield Screen",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.sheetContainer,
                        ) {
                            Text(
                                text = ruleType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            val habitGateValid = ruleType != ShieldRuleType.HABIT_GATED || linkedHabitId != null
            val saveEnabled = title.trim().isNotEmpty() && habitGateValid

            Button(
                onClick = {
                    val cleanTitle = title.trim()
                    if (cleanTitle.isEmpty()) return@Button
                    soundEngine.playHabitComplete()
                    onSave(buildRuleDraft(cleanTitle))
                },
                enabled = saveEnabled,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                contentPadding = PaddingValues(vertical = 15.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = if (existingRule == null) "Save Shield" else "Update Shield",
                    style = MaterialTheme.typography.titleMedium,
                )
            }
        }
    }

    if (showAppPicker) {
        AppPickerSheet(
            installedAppsRepository = installedAppsRepository,
            initialSelectedPackages = selectedPackages,
            soundEngine = soundEngine,
            onConfirmSelection = { updated ->
                selectedPackages = updated
                showAppPicker = false
            },
            onDismiss = { showAppPicker = false },
        )
    }
}

@Composable
private fun ShieldTimeFieldPill(
    label: String,
    minutes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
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
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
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
        }
    }
}
