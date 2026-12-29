package com.lumina.liquidgallery.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.lumina.liquidgallery.core.common.Formatters
import com.lumina.liquidgallery.core.common.GraphicsMode
import com.lumina.liquidgallery.core.common.GraphicsProfile
import com.lumina.liquidgallery.core.common.ThemeMode
import com.lumina.liquidgallery.core.common.UiStyle
import com.lumina.liquidgallery.core.common.UserSettings
import com.lumina.liquidgallery.core.glass.liquidGlassSurface
import com.lumina.liquidgallery.core.performance.DeviceGraphicsCapabilities
import com.lumina.liquidgallery.core.ui.components.GlassIconButton

data class LibraryStats(
    val totalPhotos: Int = 0,
    val totalVideos: Int = 0,
    val totalBytes: Long = 0L,
    val potentialDuplicates: Int = 0
)

@Composable
fun SettingsScreen(
    settings: UserSettings,
    activeProfile: GraphicsProfile,
    capabilities: DeviceGraphicsCapabilities,
    stats: LibraryStats,
    vaultCount: Int,
    onBack: () -> Unit,
    onGraphicsModeChange: (GraphicsMode) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onUiStyleChange: (UiStyle) -> Unit,
    onUserNameChange: (String) -> Unit,
    onFontScaleChange: (Float) -> Unit,
    onIconScaleChange: (Float) -> Unit,
    onGlassTranslucencyChange: (Float) -> Unit,
    onGridColumnsChange: (Int) -> Unit,
    onHapticsToggle: (Boolean) -> Unit,
    onVideoDurationToggle: (Boolean) -> Unit,
    onOpenLargeFiles: () -> Unit,
    onOpenVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            GlassIconButton(
                icon = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Back",
                onClick = onBack
            )
            Column {
                Text(
                    text = "Settings & Tools",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Glamzry · v1.3.0",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Personalization greeting card (local synchronous buffer fixes reverse-typing cursor jump)
        val nameDraftState = androidx.compose.runtime.remember {
            androidx.compose.runtime.mutableStateOf(settings.userName)
        }
        androidx.compose.runtime.LaunchedEffect(settings.userName) {
            if (nameDraftState.value.isEmpty() && settings.userName.isNotEmpty()) {
                nameDraftState.value = settings.userName
            }
        }
        SettingsCard(title = "Personalization") {
            OutlinedTextField(
                value = nameDraftState.value,
                onValueChange = { updated ->
                    val clipped = updated.take(24)
                    nameDraftState.value = clipped
                    onUserNameChange(clipped)
                },
                label = { Text("Your Name") },
                placeholder = { Text("e.g. Alex") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Text(
                text = if (nameDraftState.value.trim().isNotEmpty()) {
                    "Preview: Hi ${nameDraftState.value.trim()}"
                } else {
                    "Shows a personal \"Hi {Name}\" greeting at the top of Photos."
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Visual Style Switcher (Liquid Glass / Material Expressive / Minimalistic)
        SettingsCard(title = "Interface Style") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                UiStyle.entries.forEach { style ->
                    FilterChip(
                        selected = settings.uiStyle == style,
                        onClick = { onUiStyleChange(style) },
                        label = {
                            Text(
                                text = when (style) {
                                    UiStyle.LIQUID_GLASS -> "Glass"
                                    UiStyle.MATERIAL_EXPRESSIVE -> "Expressive"
                                    UiStyle.MINIMALISTIC -> "Minimal"
                                },
                                maxLines = 1
                            )
                        }
                    )
                }
            }
            Text(
                text = "Active: ${settings.uiStyle.label}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Liquid Glass tuning card
        SettingsCard(title = "Liquid Glass Appearance") {
            Text(
                text = "Glass Translucency: ${(settings.glassTranslucency * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = settings.glassTranslucency,
                onValueChange = onGlassTranslucencyChange,
                valueRange = 0.15f..0.95f
            )
            Text(
                text = "Lower values feel frosted and opaque; higher values reveal more refraction behind the lens.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Rendering Quality (Active: ${activeProfile.label})",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                GraphicsMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.graphicsMode == mode,
                        onClick = { onGraphicsModeChange(mode) },
                        label = {
                            Text(
                                text = when (mode) {
                                    GraphicsMode.AUTO -> "Auto"
                                    GraphicsMode.HIGH_QUALITY -> "High"
                                    GraphicsMode.BALANCED -> "Balanced"
                                    GraphicsMode.BATTERY_SAVER -> "Saver"
                                },
                                maxLines = 1
                            )
                        }
                    )
                }
            }
            Text(
                text = "Hardware: ${capabilities.socHardware} · ${capabilities.totalRamMb} MB RAM · API ${capabilities.apiLevel}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Display, Font & Icon scaling card
        SettingsCard(title = "Display, Text & Icon Size") {
            Text(
                text = "Text / Font Size: ${(settings.fontScale * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = settings.fontScale,
                onValueChange = onFontScaleChange,
                valueRange = 0.8f..1.4f
            )

            Text(
                text = "Icon Size: ${(settings.iconScale * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = settings.iconScale,
                onValueChange = onIconScaleChange,
                valueRange = 0.8f..1.4f
            )

            Text(
                text = "Grid Columns: ${settings.gridColumns}",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Slider(
                value = settings.gridColumns.toFloat(),
                onValueChange = { onGridColumnsChange(it.toInt().coerceIn(2, 5)) },
                valueRange = 2f..5f,
                steps = 2
            )

            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Theme",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeModeChange(mode) },
                        label = {
                            Text(
                                text = when (mode) {
                                    ThemeMode.DARK -> "Dark"
                                    ThemeMode.AMOLED -> "AMOLED"
                                    ThemeMode.LIGHT -> "Light"
                                }
                            )
                        }
                    )
                }
            }
        }

        // Interaction toggles
        SettingsCard(title = "Preferences") {
            ToggleRow(
                label = "Haptic feedback on lens & selection",
                checked = settings.hapticsEnabled,
                onCheckedChange = onHapticsToggle
            )
            ToggleRow(
                label = "Show video duration badges",
                checked = settings.showVideoDuration,
                onCheckedChange = onVideoDurationToggle
            )
        }

        // Swiss Army Knife: Private Vault, Storage & Duplicates Analyzer
        SettingsCard(title = "Swiss Army Knife · Library Tools") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Column {
                        Text(
                            text = "Private Vault",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "$vaultCount hidden items · Biometric lock",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onOpenVault,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Open")
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Storage, contentDescription = null)
                    Column {
                        Text(
                            text = Formatters.formatFileSize(stats.totalBytes),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${stats.totalPhotos} photos · ${stats.totalVideos} videos",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Button(
                    onClick = onOpenLargeFiles,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text("Large Files")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.ContentCopy, contentDescription = null)
                Text(
                    text = if (stats.potentialDuplicates > 0) {
                        "${stats.potentialDuplicates} possible duplicate files detected"
                    } else {
                        "No obvious duplicates detected"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "100% Private · Offline Only · Zero Cloud Uploads",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassSurface(shape = RoundedCornerShape(24.dp), cornerRadiusDp = 24.dp)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(2.dp))
        content()
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
