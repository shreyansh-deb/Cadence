package com.cadence.routine.feature.settings

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.NotificationsPaused
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.SelfImprovement
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.alarm.ActiveQuietState
import com.cadence.routine.core.alarm.QuietWindowEvaluator
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.ExpressiveSwitch
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.data.local.HabitEntity
import com.cadence.routine.data.local.entity.QuietAfterWindowPolicy
import com.cadence.routine.data.local.entity.QuietWindowEntity

fun quietWindowIconFor(iconKey: String): ImageVector = when (iconKey) {
    QuietWindowEntity.ICON_BEDTIME -> Icons.Rounded.Bedtime
    QuietWindowEntity.ICON_SCHOOL -> Icons.Rounded.School
    QuietWindowEntity.ICON_WORK -> Icons.Rounded.Work
    QuietWindowEntity.ICON_SELF_IMPROVEMENT -> Icons.Rounded.SelfImprovement
    QuietWindowEntity.ICON_NOTIFICATIONS_PAUSED -> Icons.Rounded.NotificationsPaused
    else -> Icons.Rounded.Bedtime
}

private enum class PauseDurationOption(val label: String, val subtitle: String) {
    INDEFINITE("Until turned off", "Stay paused until you turn it off"),
    ONE_HOUR("1 hour", "Auto-resumes in 60 minutes"),
    TWO_HOURS("2 hours", "Auto-resumes in 120 minutes"),
    UNTIL_TOMORROW("Until Tomorrow 07:00", "Auto-resumes at 07:00"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManualPauseSheet(
    manualPauseEnabled: Boolean,
    manualPauseUntilEpochMs: Long,
    currentPolicy: QuietAfterWindowPolicy,
    soundEngine: CadenceSoundEngine,
    onApplyPause: (untilEpochMs: Long, policy: QuietAfterWindowPolicy) -> Unit,
    onResumeNow: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedDuration by remember {
        mutableStateOf(
            if (manualPauseEnabled && manualPauseUntilEpochMs > 0L) {
                val remainingMin = ((manualPauseUntilEpochMs - System.currentTimeMillis()) / 60_000L)
                when {
                    remainingMin in 1L..75L -> PauseDurationOption.ONE_HOUR
                    remainingMin in 76L..140L -> PauseDurationOption.TWO_HOURS
                    else -> PauseDurationOption.UNTIL_TOMORROW
                }
            } else {
                PauseDurationOption.INDEFINITE
            },
        )
    }
    var selectedPolicy by remember { mutableStateOf(currentPolicy) }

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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsPaused,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(21.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Manual Pause",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (manualPauseEnabled && manualPauseUntilEpochMs > 0L) {
                            "Paused until ${QuietWindowEvaluator.formatEpochTime(manualPauseUntilEpochMs)}"
                        } else if (manualPauseEnabled) {
                            "Active until you resume"
                        } else {
                            "Pause notifications, alarms, Lockdowns, and snoozes"
                        },
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12.5f,
                            fontScale = fontScale,
                            weight = FontWeight.Normal,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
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

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Duration",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                PauseDurationOption.entries.forEach { option ->
                    val selected = selectedDuration == option
                    val interaction = remember { MutableInteractionSource() }
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            colors.sheetField
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactilePressScale(interactionSource = interaction)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = interaction,
                                indication = null,
                            ) {
                                soundEngine.playSoftTap()
                                selectedDuration = option
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "After Pause Behavior",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                QuietPolicySelector(
                    selectedPolicy = selectedPolicy,
                    soundEngine = soundEngine,
                    onSelectPolicy = { selectedPolicy = it },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (manualPauseEnabled) {
                    OutlinedButton(
                        onClick = {
                            soundEngine.playToggle(false)
                            onResumeNow()
                            onDismiss()
                        },
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                    ) {
                        Text("Resume Now")
                    }
                }
                Button(
                    onClick = {
                        val nowMs = System.currentTimeMillis()
                        val untilEpochMs = when (selectedDuration) {
                            PauseDurationOption.INDEFINITE -> 0L
                            PauseDurationOption.ONE_HOUR -> nowMs + 60L * 60_000L
                            PauseDurationOption.TWO_HOURS -> nowMs + 120L * 60_000L
                            PauseDurationOption.UNTIL_TOMORROW ->
                                QuietWindowEvaluator.computeTomorrowMorningMillis(hour = 7, minute = 0, nowEpochMs = nowMs)
                        }
                        soundEngine.playToggle(true)
                        onApplyPause(untilEpochMs, selectedPolicy)
                        onDismiss()
                    },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                ) {
                    Text(if (manualPauseEnabled) "Update Pause" else "Pause Reminders")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuietWindowsSheet(
    windows: List<QuietWindowEntity>,
    activeQuietState: ActiveQuietState,
    soundEngine: CadenceSoundEngine,
    onToggleWindow: (Long, Boolean) -> Unit,
    onSaveWindow: (QuietWindowEntity) -> Unit,
    onDeleteWindow: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var editingWindow by remember { mutableStateOf<QuietWindowEntity?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.sheetContainer,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        AnimatedContent(
            targetState = editingWindow,
            transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
            label = "quiet_windows_sheet_mode",
        ) { targetEdit ->
            if (targetEdit == null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bedtime,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Quiet Schedules",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (activeQuietState.isActive) {
                                    val untilStr = if (activeQuietState.endsAtEpochMs > 0L) {
                                        " until ${QuietWindowEvaluator.formatEpochTime(activeQuietState.endsAtEpochMs)}"
                                    } else {
                                        ""
                                    }
                                    "${activeQuietState.label} active$untilStr"
                                } else {
                                    "Silence alarms, Lockdowns, and snoozes during focus or sleep"
                                },
                                style = cadenceTabularMetricStyle(
                                    fontFamily = fontFamily,
                                    sizeSp = 12.5f,
                                    fontScale = fontScale,
                                    weight = FontWeight.Normal,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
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

                    if (windows.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = colors.sheetField,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "No schedules yet. Tap Add Schedule to create Sleep or College quiet hours.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    } else {
                        windows.forEach { window ->
                            val policy = window.resolvedPolicy()
                            val interaction = remember { MutableInteractionSource() }
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = colors.sheetField,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tactilePressScale(interactionSource = interaction)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(
                                        interactionSource = interaction,
                                        indication = null,
                                    ) {
                                        soundEngine.playSoftTap()
                                        editingWindow = window
                                    },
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
                                            .size(42.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (window.isEnabled) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    colors.sheetContainer
                                                },
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = quietWindowIconFor(window.iconKey),
                                            contentDescription = null,
                                            tint = if (window.isEnabled) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Text(
                                                text = window.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Surface(
                                                shape = CircleShape,
                                                color = if (policy == QuietAfterWindowPolicy.DROP) {
                                                    colors.coral.copy(alpha = 0.18f)
                                                } else {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                                },
                                            ) {
                                                Text(
                                                    text = policy.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (policy == QuietAfterWindowPolicy.DROP) {
                                                        colors.coral
                                                    } else {
                                                        MaterialTheme.colorScheme.primary
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                )
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            Text(
                                                text = window.timeRangeLabel(),
                                                style = cadenceTabularMetricStyle(
                                                    fontFamily = fontFamily,
                                                    sizeSp = 12.5f,
                                                    fontScale = fontScale,
                                                    weight = FontWeight.SemiBold,
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            if (window.isOvernight()) {
                                                Text(
                                                    text = "Next day",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }

                                        Text(
                                            text = HabitEntity.formatDaysMask(window.daysOfWeekMask),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }

                                    ExpressiveSwitch(
                                        checked = window.isEnabled,
                                        onCheckedChange = { enabled ->
                                            soundEngine.playToggle(enabled)
                                            onToggleWindow(window.id, enabled)
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            soundEngine.playSoftTap()
                            editingWindow = QuietWindowEntity(
                                id = 0L,
                                name = "",
                                iconKey = QuietWindowEntity.ICON_WORK,
                                startMinuteOfDay = 9 * 60,
                                endMinuteOfDay = 17 * 60,
                                daysOfWeekMask = 31,
                                afterWindowPolicy = QuietAfterWindowPolicy.HOLD_AND_RESUME.name,
                                isEnabled = true,
                            )
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("Add Schedule")
                    }
                }
            } else {
                QuietWindowEditorContent(
                    initial = targetEdit,
                    soundEngine = soundEngine,
                    onBack = { editingWindow = null },
                    onSave = { saved ->
                        onSaveWindow(saved)
                        editingWindow = null
                    },
                    onDelete = { deleteId ->
                        onDeleteWindow(deleteId)
                        editingWindow = null
                    },
                )
            }
        }
    }
}

@Composable
private fun QuietWindowEditorContent(
    initial: QuietWindowEntity,
    soundEngine: CadenceSoundEngine,
    onBack: () -> Unit,
    onSave: (QuietWindowEntity) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current

    var name by remember(initial) { mutableStateOf(initial.name) }
    var iconKey by remember(initial) { mutableStateOf(initial.iconKey) }
    var startMinutes by remember(initial) { mutableIntStateOf(initial.startMinuteOfDay) }
    var endMinutes by remember(initial) { mutableIntStateOf(initial.endMinuteOfDay) }
    var daysMask by remember(initial) { mutableIntStateOf(initial.daysOfWeekMask.takeIf { it != 0 } ?: 127) }
    var policy by remember(initial) { mutableStateOf(initial.resolvedPolicy()) }

    val isOvernight = startMinutes > endMinutes

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            IconButton(
                onClick = {
                    soundEngine.playSoftTap()
                    onBack()
                },
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Text(
                text = if (initial.id == 0L) "New Schedule" else "Edit Schedule",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            if (initial.id > 0L) {
                IconButton(
                    onClick = {
                        soundEngine.playUndoOrDelete()
                        onDelete(initial.id)
                    },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete schedule",
                        tint = colors.coral,
                    )
                }
            }
        }

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Schedule Name") },
            placeholder = { Text("e.g., Sleep, College, Deep Work") },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = colors.sheetField,
                unfocusedContainerColor = colors.sheetField,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = Color.Transparent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Icon",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                QuietWindowEntity.ALL_ICON_KEYS.forEach { key ->
                    val selected = iconKey == key
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(
                                if (selected) {
                                    ScallopedCookieShape(lobes = 8, depthFraction = 0.12f)
                                } else {
                                    CircleShape
                                },
                            )
                            .background(
                                if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    colors.sheetField
                                },
                            )
                            .clickable {
                                soundEngine.playSoftTap()
                                iconKey = key
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = quietWindowIconFor(key),
                            contentDescription = key,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Time Window",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (isOvernight) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "Ends next day",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuietTimeFieldPill(
                    label = "Start",
                    minutes = startMinutes,
                    suffix = null,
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
                QuietTimeFieldPill(
                    label = "End",
                    minutes = endMinutes,
                    suffix = if (isOvernight) "Next day" else null,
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
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Active Days",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    PresetDayChip(
                        label = "Every day",
                        active = daysMask == HabitEntity.ALL_DAYS_MASK,
                        onClick = {
                            soundEngine.playSoftTap()
                            daysMask = HabitEntity.ALL_DAYS_MASK
                        },
                    )
                    PresetDayChip(
                        label = "Mon–Fri",
                        active = daysMask == 31,
                        onClick = {
                            soundEngine.playSoftTap()
                            daysMask = 31
                        },
                    )
                }
            }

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
                            .size(40.dp)
                            .clip(
                                if (active) {
                                    ScallopedCookieShape(lobes = 8, depthFraction = 0.11f)
                                } else {
                                    CircleShape
                                },
                            )
                            .background(
                                if (active) MaterialTheme.colorScheme.primary else colors.sheetField,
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

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "After Window Behavior",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            QuietPolicySelector(
                selectedPolicy = policy,
                soundEngine = soundEngine,
                onSelectPolicy = { policy = it },
            )
        }

        Button(
            onClick = {
                val resolvedName = name.trim().ifBlank {
                    when (iconKey) {
                        QuietWindowEntity.ICON_BEDTIME -> "Sleep"
                        QuietWindowEntity.ICON_SCHOOL -> "College"
                        QuietWindowEntity.ICON_WORK -> "Work"
                        else -> "Quiet Hours"
                    }
                }
                soundEngine.playHabitComplete()
                onSave(
                    initial.copy(
                        name = resolvedName,
                        iconKey = iconKey,
                        startMinuteOfDay = startMinutes,
                        endMinuteOfDay = endMinutes,
                        daysOfWeekMask = daysMask,
                        afterWindowPolicy = policy.name,
                        isEnabled = if (initial.id == 0L) true else initial.isEnabled,
                    ),
                )
            },
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
        ) {
            Text("Save Schedule")
        }
    }
}

@Composable
private fun QuietPolicySelector(
    selectedPolicy: QuietAfterWindowPolicy,
    soundEngine: CadenceSoundEngine,
    onSelectPolicy: (QuietAfterWindowPolicy) -> Unit,
) {
    val colors = LocalCadenceColors.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuietAfterWindowPolicy.entries.forEach { option ->
            val selected = selectedPolicy == option
            val interaction = remember { MutableInteractionSource() }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (selected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    colors.sheetField
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .tactilePressScale(interactionSource = interaction)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(
                        interactionSource = interaction,
                        indication = null,
                    ) {
                        soundEngine.playSoftTap()
                        onSelectPolicy(option)
                    },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                        Text(
                            text = option.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                        )
                    }
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuietTimeFieldPill(
    label: String,
    minutes: Int,
    suffix: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val interaction = remember { MutableInteractionSource() }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = colors.sheetField,
        modifier = modifier
            .tactilePressScale(interactionSource = interaction)
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick,
            ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (suffix != null) {
                    Text(
                        text = "• $suffix",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                    )
                }
            }
            Text(
                text = HabitEntity.formatMinutes(minutes),
                style = cadenceTabularMetricStyle(
                    fontFamily = fontFamily,
                    sizeSp = 18f,
                    fontScale = fontScale,
                    weight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun PresetDayChip(
    label: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    Surface(
        shape = CircleShape,
        color = if (active) MaterialTheme.colorScheme.primaryContainer else colors.sheetField,
        modifier = Modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (active) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}
