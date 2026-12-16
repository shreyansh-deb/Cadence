package com.cadence.routine.feature.update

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.cadence.routine.BuildConfig
import com.cadence.routine.core.audio.CadenceSoundEngine
import com.cadence.routine.core.designsystem.LocalCadenceColors
import com.cadence.routine.core.designsystem.LocalCadenceFontFamily
import com.cadence.routine.core.designsystem.LocalCadenceFontScale
import com.cadence.routine.core.designsystem.ScallopedCookieShape
import com.cadence.routine.core.designsystem.cadenceTabularMetricStyle
import com.cadence.routine.core.designsystem.components.WavyProgressIndicator
import com.cadence.routine.core.designsystem.components.tactilePressScale
import com.cadence.routine.core.update.GitHubReleaseInfo
import com.cadence.routine.core.update.UpdateUiState
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UpdateAvailableSheet(
    release: GitHubReleaseInfo,
    uiState: UpdateUiState,
    soundEngine: CadenceSoundEngine,
    onStartDownload: (GitHubReleaseInfo) -> Unit,
    onCancelDownload: () -> Unit,
    onRequestInstallPermission: () -> Unit,
    onInstallReady: (File, GitHubReleaseInfo) -> Unit,
    onSimulatedInstallComplete: () -> Unit,
    onSkipVersion: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = LocalCadenceColors.current
    val fontFamily = LocalCadenceFontFamily.current
    val fontScale = LocalCadenceFontScale.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val formattedDate = remember(release.publishedAtIso) {
        formatReleaseDate(release.publishedAtIso)
    }
    val apkSizeText = remember(release.apkSizeBytes) {
        if (release.apkSizeBytes > 0L) formatMegabytes(release.apkSizeBytes) + " MB" else "Signed APK"
    }
    val changelogBullets = remember(release.changelogBody) {
        parseCleanChangelogBullets(release.changelogBody)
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
                .padding(bottom = 28.dp)
                .animateContentSize(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header with Scalloped Badge + Close Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(ScallopedCookieShape(lobes = 8, depthFraction = 0.12f))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(23.dp),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = if (release.isSimulated) "Update Preview Ready" else "Update Available",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$formattedDate  •  $apkSizeText",
                        style = cadenceTabularMetricStyle(
                            fontFamily = fontFamily,
                            sizeSp = 12.5f,
                            fontScale = fontScale,
                            weight = FontWeight.Medium,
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
                        contentDescription = "Close Update Sheet",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Version Jump Pill Surface
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = release.releaseTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = release.apkAssetName,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} -> v${release.normalizedVersion}",
                            style = cadenceTabularMetricStyle(
                                fontFamily = fontFamily,
                                sizeSp = 12f,
                                fontScale = fontScale,
                                weight = FontWeight.SemiBold,
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            // Changelog Bullets
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = colors.sheetField,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "What's New",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    changelogBullets.forEach { bullet ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 7.dp)
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Text(
                                text = bullet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }

            // Interactive Download / Permission / Install Section
            when (uiState) {
                is UpdateUiState.Downloading -> {
                    val total = uiState.totalBytes.coerceAtLeast(uiState.downloadedBytes)
                    val pct = (uiState.progress * 100f).roundToInt().coerceIn(0, 100)
                    val dlReadout = if (total > 0L) {
                        "${formatMegabytes(uiState.downloadedBytes)} / ${formatMegabytes(total)} MB  •  $pct%"
                    } else {
                        "${formatMegabytes(uiState.downloadedBytes)} MB downloaded"
                    }
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = colors.sheetField,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Downloading update...",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = dlReadout,
                                    style = cadenceTabularMetricStyle(
                                        fontFamily = fontFamily,
                                        sizeSp = 12f,
                                        fontScale = fontScale,
                                        weight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }

                            WavyProgressIndicator(
                                progress = if (uiState.totalBytes > 0L) uiState.progress else null,
                                showPercentage = false,
                                trackColor = colors.sheetContainer,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            soundEngine.playUndoOrDelete()
                            onCancelDownload()
                        },
                        shape = CircleShape,
                        contentPadding = PaddingValues(vertical = 14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Cancel Download",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                is UpdateUiState.PermissionRequired -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = colors.sheetField,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "Install permission needed",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Enable unknown app installs for Cadence. Once allowed, your update starts right away without re-downloading.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            soundEngine.playSoftTap()
                            onRequestInstallPermission()
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Allow Cadence to Install Updates",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                is UpdateUiState.ReadyToInstall -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = colors.sheetField,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (colors.isDark) colors.lime else colors.emerald,
                                modifier = Modifier.size(22.dp),
                            )
                            Text(
                                text = if (uiState.release.isSimulated) {
                                    "Preview download finished cleanly."
                                } else {
                                    "Package verified and ready to install."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            soundEngine.playHabitComplete()
                            if (uiState.release.isSimulated) {
                                onSimulatedInstallComplete()
                            } else {
                                onInstallReady(uiState.apkFile, uiState.release)
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.InstallMobile,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (uiState.release.isSimulated) "Finish Simulation" else "Install Update",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                is UpdateUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = colors.coral.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = colors.coral,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = uiState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    Button(
                        onClick = {
                            soundEngine.playSoftTap()
                            onStartDownload(uiState.release ?: release)
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        contentPadding = PaddingValues(vertical = 15.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Retry Download",
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }

                else -> {
                    val ctaInteraction = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tactilePressScale(interactionSource = ctaInteraction)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                            .clickable(
                                interactionSource = ctaInteraction,
                                indication = null,
                            ) {
                                soundEngine.playSoftTap()
                                onStartDownload(release)
                            }
                            .padding(vertical = 15.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(19.dp),
                            )
                            Text(
                                text = "Update Now",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }

            // Secondary Later + Skip Version actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        soundEngine.playSoftTap()
                        onSkipVersion(release.normalizedVersion)
                    },
                ) {
                    Text(
                        text = "Skip Version",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                TextButton(
                    onClick = {
                        soundEngine.playSoftTap()
                        onDismiss()
                    },
                ) {
                    Text(
                        text = "Later",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

private fun formatMegabytes(bytes: Long): String {
    val mb = bytes / (1024.0 * 1024.0)
    return String.format(Locale.US, "%.1f", mb)
}

private fun formatReleaseDate(iso: String): String {
    if (iso.isBlank()) return "Latest Release"
    return runCatching {
        val instant = Instant.parse(iso)
        DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.ENGLISH)
            .withZone(ZoneId.systemDefault())
            .format(instant)
    }.getOrDefault("Latest Release")
}

private fun parseCleanChangelogBullets(rawMarkdown: String): List<String> {
    val parsed = rawMarkdown.lineSequence()
        .map { line -> line.trim() }
        .filter { line ->
            line.isNotBlank() &&
                !line.startsWith("#") &&
                !line.startsWith("SHA-256", ignoreCase = true) &&
                !line.startsWith("1. Open **Settings", ignoreCase = true) &&
                !line.startsWith("2. Tap **", ignoreCase = true) &&
                !line.startsWith("3. Return", ignoreCase = true)
        }
        .map { line ->
            line.trimStart('-', '*', '•', ' ')
                .replace("**", "")
                .replace("`", "")
                .trim()
        }
        .filter { it.isNotBlank() && !it.startsWith("SHA-256:", ignoreCase = true) }
        .take(6)
        .toList()

    return if (parsed.isNotEmpty()) {
        parsed
    } else {
        listOf("Stability, Liquid Glass visuals, and focus reliability improvements.")
    }
}
