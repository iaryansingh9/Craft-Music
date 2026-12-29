package com.craftmusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.CraftSettings
import com.craftmusic.core.model.CraftThemeId
import com.craftmusic.core.model.PlayerLayoutStyle
import com.craftmusic.core.model.PreferredAudioCodec
import com.craftmusic.core.model.PreferredVideoCodec
import com.craftmusic.core.model.StorageDestination
import com.craftmusic.core.model.SurfaceStyle
import com.craftmusic.core.model.WaveProgressStyle
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette
import com.craftmusic.ui.theme.paletteFor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: CraftSettings,
    onUpdateSettings: (CraftSettings) -> Unit,
    onOpenAbout: () -> Unit,
) {
    val palette = LocalCraftPalette.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            SectionHeading(
                title = "Craft Music Settings",
                subtitle = "Native themes, Liquid vs Solid blur, Player Layouts, Wave Styles & Storage",
            )
        }

        // 1. Color Theme (6 Exact Themes)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Color Theme", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CraftThemeId.entries.forEach { theme ->
                            val themePal = paletteFor(theme)
                            val selected = settings.themeId == theme
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) palette.accentSoft else palette.bgElevated)
                                    .border(
                                        width = if (selected) 1.6.dp else 1.dp,
                                        color = if (selected) palette.accent else palette.borderSubtle,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onUpdateSettings(settings.copy(themeId = theme)) }
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(themePal.bgPrimary)
                                        .border(2.dp, themePal.accent, CircleShape),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = theme.displayName,
                                    color = if (selected) palette.accent else palette.textPrimary,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 2. Surface Style + Blur Intensity Slider (0-100%, default 65%)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Surface Style & Glass Blur", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SurfaceStyle.entries.forEach { style ->
                            val active = settings.surfaceStyle == style
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (active) palette.accentSoft else palette.bgElevated)
                                    .border(1.dp, if (active) palette.accent else palette.borderSubtle, RoundedCornerShape(12.dp))
                                    .clickable { onUpdateSettings(settings.copy(surfaceStyle = style)) }
                                    .padding(vertical = 10.dp, horizontal = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = style.label,
                                    color = if (active) palette.accent else palette.textSecondary,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.5.sp,
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Glass Blur Intensity", color = palette.textSecondary, fontSize = 13.sp)
                        Text("${settings.blurIntensityPercent}%", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                    Slider(
                        value = settings.blurIntensityPercent.toFloat(),
                        onValueChange = { value ->
                            onUpdateSettings(settings.copy(blurIntensityPercent = value.toInt().coerceIn(0, 100)))
                        },
                        valueRange = 0f..100f,
                        enabled = settings.surfaceStyle == SurfaceStyle.LIQUID_BLUR,
                        colors = SliderDefaults.colors(thumbColor = palette.accent, activeTrackColor = palette.accent),
                    )
                }
            }
        }

        // 3. Player Layouts (Selectable for Normal Mode and Desk Dock independently; keep defaults untouched until chosen)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Player & Desk Dock Layouts", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)

                    val normalChoices = listOf(
                        PlayerLayoutStyle.YT_CLEAN,
                        PlayerLayoutStyle.SPLIT_FADE,
                        PlayerLayoutStyle.NEBULA_HERO,
                    )
                    Text("Normal Player Layout (Default: YT Music Clean)", color = palette.textSecondary, fontSize = 12.5.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        normalChoices.forEach { layout ->
                            OptionChip(
                                label = layout.displayName,
                                selected = settings.normalLayout == layout,
                                onClick = { onUpdateSettings(settings.copy(normalLayout = layout)) },
                            )
                        }
                    }

                    val dockChoices = listOf(
                        PlayerLayoutStyle.STANDBY_CLASSIC,
                        PlayerLayoutStyle.SPLIT_FADE,
                        PlayerLayoutStyle.NEBULA_HERO,
                    )
                    Text("Desk Dock Layout (Default: StandBy Classic)", color = palette.textSecondary, fontSize = 12.5.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dockChoices.forEach { layout ->
                            OptionChip(
                                label = layout.displayName,
                                selected = settings.dockLayout == layout,
                                onClick = { onUpdateSettings(settings.copy(dockLayout = layout)) },
                            )
                        }
                    }
                }
            }
        }

        // 4. Progress Wave Styles (5 smooth designs, independently configurable for Normal vs Desk Dock)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Progress Wave Designs", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)

                    Text("Normal Mode Wave", color = palette.textSecondary, fontSize = 12.5.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WaveProgressStyle.entries.forEach { wave ->
                            OptionChip(
                                label = wave.displayName,
                                selected = settings.normalWaveStyle == wave,
                                onClick = { onUpdateSettings(settings.copy(normalWaveStyle = wave)) },
                            )
                        }
                    }

                    Text("Desk Dock Wave", color = palette.textSecondary, fontSize = 12.5.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        WaveProgressStyle.entries.forEach { wave ->
                            OptionChip(
                                label = wave.displayName,
                                selected = settings.dockWaveStyle == wave,
                                onClick = { onUpdateSettings(settings.copy(dockWaveStyle = wave)) },
                            )
                        }
                    }
                }
            }
        }

        // 5. Storage & Codecs & Privacy
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Offline Storage & High-Efficiency Codecs", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)

                    Text("Download Location", color = palette.textSecondary, fontSize = 12.5.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StorageDestination.entries.forEach { dest ->
                            OptionChip(
                                label = dest.label,
                                selected = settings.storageDestination == dest,
                                onClick = { onUpdateSettings(settings.copy(storageDestination = dest)) },
                            )
                        }
                    }

                    Text("Preferred Audio Codec", color = palette.textSecondary, fontSize = 12.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreferredAudioCodec.entries.forEach { codec ->
                            OptionChip(
                                label = codec.label,
                                selected = settings.preferredAudioCodec == codec,
                                onClick = { onUpdateSettings(settings.copy(preferredAudioCodec = codec)) },
                            )
                        }
                    }

                    Text("Preferred Video Codec", color = palette.textSecondary, fontSize = 12.5.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PreferredVideoCodec.entries.forEach { codec ->
                            OptionChip(
                                label = codec.label,
                                selected = settings.preferredVideoCodec == codec,
                                onClick = { onUpdateSettings(settings.copy(preferredVideoCodec = codec)) },
                            )
                        }
                    }

                    SettingSwitchRow(
                        title = "Keep Screen Awake in Desk Dock (WAKE_LOCK)",
                        subtitle = "Prevent sleep while Desk Dock Mode is displayed",
                        checked = settings.wakeLockInDock,
                        onCheckedChange = { onUpdateSettings(settings.copy(wakeLockInDock = it)) },
                    )
                    SettingSwitchRow(
                        title = "Offline Only Mode",
                        subtitle = "Play only downloaded tracks and local device files",
                        checked = settings.offlineOnlyMode,
                        onCheckedChange = { onUpdateSettings(settings.copy(offlineOnlyMode = it)) },
                    )
                }
            }
        }

        item {
            CraftSurfaceCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenAbout),
                shape = RoundedCornerShape(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(palette.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("About Craft Music", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text(
                                text = "Developer: AryanCraft (@iaryansingh9) • Author • Website • GitHub",
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open About Page",
                        tint = palette.accent,
                    )
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}

@Composable
private fun OptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) palette.accent else palette.bgElevated)
            .border(1.dp, if (selected) palette.accent else palette.borderSubtle, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp),
    ) {
        Text(
            text = label,
            color = if (selected) {
                if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White
            } else {
                palette.textSecondary
            },
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val palette = LocalCraftPalette.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(title, color = palette.textPrimary, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = palette.textMuted, fontSize = 11.5.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = palette.accent, checkedTrackColor = palette.accentSoft),
        )
    }
}
