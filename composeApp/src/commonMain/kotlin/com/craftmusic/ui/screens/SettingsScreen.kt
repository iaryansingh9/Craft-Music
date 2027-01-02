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
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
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
import com.craftmusic.core.model.StreamingSource
import com.craftmusic.core.model.SurfaceStyle
import com.craftmusic.core.model.WaveProgressStyle
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette
import com.craftmusic.ui.theme.craftChipBorder
import com.craftmusic.ui.theme.paletteFor

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: CraftSettings,
    onUpdateSettings: (CraftSettings) -> Unit,
    onSelectStreamingSource: (StreamingSource) -> Unit = { s -> onUpdateSettings(settings.copy(streamingSource = s)) },
    onOpenImportModal: () -> Unit = {},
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
                subtitle = "Native themes, Liquid vs Solid blur, Ambient Glass Dock & Music Sources",
            )
        }

        // 0. Playback / Music Source (Synchronized with Home Top Bar Source Button)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Playback / Music Source", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                    Text(
                        text = "Instant-switch discovery & extraction engine (zero login required)",
                        color = palette.textSecondary,
                        fontSize = 12.sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        StreamingSource.entries.forEach { source ->
                            val selected = settings.streamingSource == source
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (selected) palette.accentSoft else palette.bgElevated)
                                    .border(
                                        width = if (selected) 1.5.dp else 1.dp,
                                        color = if (selected) palette.accent else palette.borderSubtle,
                                        shape = RoundedCornerShape(16.dp),
                                    )
                                    .clickable { onSelectStreamingSource(source) }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = source.displayName,
                                            color = if (selected) palette.accent else palette.textPrimary,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.5.sp,
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (selected) palette.accent else palette.textMuted.copy(alpha = 0.25f)),
                                        )
                                    }
                                    Text(
                                        text = if (source == StreamingSource.INNERTUBE) {
                                            "Radio queue & HD video"
                                        } else {
                                            "Keyless 320k audio mix"
                                        },
                                        color = palette.textMuted,
                                        fontSize = 11.sp,
                                    )
                                }
                            }
                        }
                    }
                }
            }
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
                                    .craftChipBorder(RoundedCornerShape(14.dp), selected = selected)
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
                                    .craftChipBorder(RoundedCornerShape(12.dp), selected = active)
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

        // 3. Player Layouts (Sleek rounded-rectangle preview cards with subtle active glow)
        item {
            CraftSurfaceCard(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Player & Desk Dock Layouts", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)

                    val normalLayouts = listOf(
                        PlayerLayoutStyle.YT_CLEAN,
                        PlayerLayoutStyle.AMBIENT_GLASS_DOCK,
                        PlayerLayoutStyle.SPLIT_FADE,
                        PlayerLayoutStyle.NEBULA_HERO,
                    )
                    val dockLayouts = listOf(
                        PlayerLayoutStyle.AMBIENT_GLASS_DOCK,
                        PlayerLayoutStyle.YT_CLEAN,
                        PlayerLayoutStyle.SPLIT_FADE,
                        PlayerLayoutStyle.NEBULA_HERO,
                    )

                    Text("Normal Player Layout (Default: Minimal Clean)", color = palette.textSecondary, fontSize = 12.5.sp)
                    LayoutPreviewCardGrid(
                        layouts = normalLayouts,
                        selectedLayout = settings.normalLayout,
                        onSelect = { onUpdateSettings(settings.copy(normalLayout = it)) },
                    )

                    Text("Desk Dock Layout (Default: Ambient Glass Dock)", color = palette.textSecondary, fontSize = 12.5.sp)
                    LayoutPreviewCardGrid(
                        layouts = dockLayouts,
                        selectedLayout = settings.dockLayout,
                        onSelect = { onUpdateSettings(settings.copy(dockLayout = it)) },
                    )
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
                    .clickable(onClick = onOpenImportModal),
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
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                contentDescription = null,
                                tint = palette.accent,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Import Playlists & Library",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                            )
                            Text(
                                text = "Paste playlist URLs or Google Takeout CSV (no login)",
                                color = palette.textMuted,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Open Playlist Importer",
                        tint = palette.accent,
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
private fun LayoutPreviewCardGrid(
    layouts: List<PlayerLayoutStyle>,
    selectedLayout: PlayerLayoutStyle,
    onSelect: (PlayerLayoutStyle) -> Unit,
) {
    val palette = LocalCraftPalette.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        layouts.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                pair.forEach { layout ->
                    val selected = selectedLayout == layout
                    val subtitle = when (layout) {
                        PlayerLayoutStyle.AMBIENT_GLASS_DOCK -> "OLED Glass + Clock"
                        PlayerLayoutStyle.YT_CLEAN -> "Centered Cover + Wave"
                        PlayerLayoutStyle.SPLIT_FADE -> "Split Art + Edge Fade"
                        PlayerLayoutStyle.NEBULA_HERO -> "Full Bleed Artwork"
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .background(
                                if (selected) palette.accentSoft.copy(alpha = 0.72f) else palette.bgElevated,
                            )
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) palette.accent else palette.borderSubtle,
                                shape = RoundedCornerShape(16.dp),
                            )
                            .clickable { onSelect(layout) }
                            .padding(11.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        // Miniature Wireframe Diagram
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (layout == PlayerLayoutStyle.AMBIENT_GLASS_DOCK) Color.Black else palette.bgPrimary,
                                )
                                .border(1.dp, palette.textMuted.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                                .padding(6.dp),
                        ) {
                            when (layout) {
                                PlayerLayoutStyle.AMBIENT_GLASS_DOCK -> {
                                    Row(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(7.dp))
                                                .background(palette.accent.copy(alpha = 0.55f)),
                                        )
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                        ) {
                                            Box(Modifier.fillMaxWidth(0.55f).height(5.dp).background(Color.White.copy(alpha = 0.85f), CircleShape))
                                            Box(Modifier.fillMaxWidth().height(3.dp).background(palette.accent.copy(alpha = 0.8f), CircleShape))
                                        }
                                    }
                                }
                                PlayerLayoutStyle.YT_CLEAN -> {
                                    Column(
                                        modifier = Modifier.fillMaxSize(),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.SpaceEvenly,
                                    ) {
                                        Box(Modifier.size(18.dp).clip(RoundedCornerShape(5.dp)).background(palette.accent.copy(alpha = 0.45f)))
                                        Box(Modifier.fillMaxWidth(0.7f).height(3.dp).background(palette.textMuted.copy(alpha = 0.6f), CircleShape))
                                    }
                                }
                                PlayerLayoutStyle.SPLIT_FADE -> {
                                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Box(Modifier.weight(1f).fillMaxSize().clip(RoundedCornerShape(6.dp)).background(palette.accent.copy(alpha = 0.42f)))
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.SpaceEvenly) {
                                            Box(Modifier.fillMaxWidth().height(5.dp).background(palette.textPrimary.copy(alpha = 0.5f), CircleShape))
                                            Box(Modifier.fillMaxWidth(0.7f).height(4.dp).background(palette.accent.copy(alpha = 0.6f), CircleShape))
                                        }
                                    }
                                }
                                PlayerLayoutStyle.NEBULA_HERO -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(palette.accent.copy(alpha = 0.32f)),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(4.dp)
                                                .fillMaxWidth(0.65f)
                                                .height(4.dp)
                                                .background(Color.White.copy(alpha = 0.8f), CircleShape),
                                        )
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = layout.displayName,
                                color = if (selected) palette.accent else palette.textPrimary,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                maxLines = 1,
                            )
                            Text(
                                text = subtitle,
                                color = palette.textMuted,
                                fontSize = 10.5.sp,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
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
            .craftChipBorder(CircleShape, selected = selected)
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
