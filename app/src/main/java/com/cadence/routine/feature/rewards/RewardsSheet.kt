package com.cadence.routine.feature.rewards

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.FourLeafCloverShape
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.rewards.EasterEggId
import com.cadence.routine.core.rewards.MilestoneId
import com.cadence.routine.core.rewards.RewardsSummary
import com.cadence.routine.data.local.HabitColorTone

/**
 * 100% solid opaque Rewards, Streaks & Secret Trophies bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RewardsSheet(
    summary: RewardsSummary,
    soundEngine: CadenceSoundEngine,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Rewards & Milestones",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Consistent days, habit streaks, and hidden trophies",
                        style = MaterialTheme.typography.bodySmall,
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
                        contentDescription = "Close Rewards",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 3-tile Hero Streak Metrics
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StreakHeroMetricTile(
                    label = "Momentum",
                    value = "${summary.momentumStreak}d",
                    icon = Icons.Rounded.LocalFireDepartment,
                    tone = HabitColorTone.BRONZE,
                    modifier = Modifier.weight(1f),
                )
                StreakHeroMetricTile(
                    label = "Best Habit",
                    value = "${summary.bestHabitStreak}d",
                    icon = Icons.AutoMirrored.Rounded.TrendingUp,
                    tone = HabitColorTone.ROYAL_BLUE,
                    modifier = Modifier.weight(1f),
                )
                StreakHeroMetricTile(
                    label = "Perfect Days",
                    value = summary.perfectDaysCount.toString(),
                    icon = Icons.Rounded.AutoAwesome,
                    tone = HabitColorTone.TEAL,
                    modifier = Modifier.weight(1f),
                )
            }

            // Milestones Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Milestones",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MetricCountPill(
                        text = "${summary.unlockedMilestones.size}/${MilestoneId.entries.size}",
                    )
                }

                val milestonePairs = MilestoneId.entries.chunked(2)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    milestonePairs.forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { milestone ->
                                MilestoneBadgeCard(
                                    milestone = milestone,
                                    unlocked = milestone in summary.unlockedMilestones,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (pair.size == 1) {
                                Box(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // Hidden Trophies (Easter Eggs) Section
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Secret Trophies",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    MetricCountPill(
                        text = "${summary.unlockedEasterEggs.size}/${EasterEggId.entries.size}",
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    EasterEggId.entries.forEach { egg ->
                        EasterEggRowCard(
                            egg = egg,
                            unlocked = egg in summary.unlockedEasterEggs,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StreakHeroMetricTile(
    label: String,
    value: String,
    icon: ImageVector,
    tone: HabitColorTone,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val spec = colors.tonalBento(tone)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.sheetField,
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.Start,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                    .background(spec.start),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = spec.onContainer,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = value,
                style = cadenceTabularMetricStyle(
                    fontFamily = fontFamily,
                    sizeSp = 22f,
                    fontScale = fontScale,
                    weight = FontWeight.Bold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun MilestoneBadgeCard(
    milestone: MilestoneId,
    unlocked: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val spec = colors.tonalBento(
        when (milestone) {
            MilestoneId.FIRST_SIP, MilestoneId.HYDRATION_HERO -> HabitColorTone.PLUM
            MilestoneId.SPARK_3D, MilestoneId.RHYTHM_7D -> HabitColorTone.BRONZE
            MilestoneId.LOCKED_IN_14D, MilestoneId.UNBREAKABLE_30D -> HabitColorTone.ROYAL_BLUE
            MilestoneId.SHIELD_KEEPER, MilestoneId.PERFECT_DAY -> HabitColorTone.TEAL
        },
    )

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.sheetField,
        modifier = modifier.alpha(if (unlocked) 1f else 0.56f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(FourLeafCloverShape())
                        .background(if (unlocked) spec.start else colors.sheetContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = milestoneIcon(milestone),
                        contentDescription = null,
                        tint = if (unlocked) spec.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }

                Surface(
                    shape = CircleShape,
                    color = if (unlocked) colors.emerald else colors.sheetContainer,
                ) {
                    Text(
                        text = if (unlocked) "Unlocked" else milestone.badgeMetric,
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 10.5f,
                            fontScale = fontScale,
                            weight = FontWeight.SemiBold,
                        ),
                        color = if (unlocked) colors.onEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = milestone.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = milestone.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun EasterEggRowCard(
    egg: EasterEggId,
    unlocked: Boolean,
) {
    val colors = LocalCadenceColors.current
    val spec = colors.tonalBento(HabitColorTone.PLUM)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = colors.sheetField,
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (unlocked) 1f else 0.58f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                    .background(if (unlocked) spec.start else colors.sheetContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (unlocked) easterEggIcon(egg) else Icons.AutoMirrored.Rounded.HelpOutline,
                    contentDescription = null,
                    tint = if (unlocked) spec.onContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = if (unlocked) egg.badgeTitle else "???",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (unlocked) {
                        egg.wittyMessage
                    } else {
                        "Hidden trophy — keep building your daily rhythm to discover"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun MetricCountPill(text: String) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    Surface(
        shape = CircleShape,
        color = colors.sheetField,
    ) {
        Text(
            text = text,
            style = cadenceTabularMetricStyle(
                fontFamily = fontFamily,
                sizeSp = 12f,
                fontScale = fontScale,
                weight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

private fun milestoneIcon(milestone: MilestoneId): ImageVector = when (milestone) {
    MilestoneId.FIRST_SIP -> Icons.Rounded.WaterDrop
    MilestoneId.SPARK_3D -> Icons.Rounded.LocalFireDepartment
    MilestoneId.RHYTHM_7D -> Icons.Rounded.Bolt
    MilestoneId.LOCKED_IN_14D -> Icons.Rounded.Shield
    MilestoneId.UNBREAKABLE_30D -> Icons.Rounded.WorkspacePremium
    MilestoneId.HYDRATION_HERO -> Icons.Rounded.WaterDrop
    MilestoneId.SHIELD_KEEPER -> Icons.Rounded.LockOpen
    MilestoneId.PERFECT_DAY -> Icons.Rounded.AutoAwesome
}

private fun easterEggIcon(egg: EasterEggId): ImageVector = when (egg) {
    EasterEggId.HYDRATION_200, EasterEggId.HYDRATION_300 -> Icons.Rounded.WaterDrop
    EasterEggId.EARLY_BIRD -> Icons.Rounded.WbSunny
    EasterEggId.MIDNIGHT_CLUTCH -> Icons.Rounded.Bedtime
    EasterEggId.NUTRITION_CONNOISSEUR -> Icons.Rounded.Spa
    EasterEggId.CLEAN_SWEEP -> Icons.Rounded.AutoAwesome
    EasterEggId.IRON_WILL -> Icons.Rounded.EmojiEvents
    EasterEggId.SPEED_RUNNER -> Icons.Rounded.Speed
}
