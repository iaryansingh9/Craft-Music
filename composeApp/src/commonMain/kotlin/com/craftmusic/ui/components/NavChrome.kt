package com.craftmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.AppScreen
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.WaveProgressStyle
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

private data class NavDestination(
    val screen: AppScreen,
    val label: String,
    val icon: ImageVector,
)

private val primaryDestinations = listOf(
    NavDestination(AppScreen.HOME, "Home", Icons.Rounded.Home),
    NavDestination(AppScreen.SEARCH, "Explore", Icons.Rounded.Search),
    NavDestination(AppScreen.LOCAL, "Local", Icons.Rounded.Folder),
    NavDestination(AppScreen.LIBRARY, "Library", Icons.Rounded.LibraryMusic),
    NavDestination(AppScreen.DOWNLOADS, "Downloads", Icons.Rounded.Download),
)

@Composable
fun DesktopSidebar(
    currentScreen: AppScreen,
    offlineOnly: Boolean,
    onNavigate: (AppScreen) -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenDeskDock: () -> Unit,
    modifier: Modifier = Modifier,
    brandIcon: (@Composable (Modifier) -> Unit)? = null,
) {
    val palette = LocalCraftPalette.current
    CraftSurfaceCard(
        modifier = modifier
            .width(226.dp)
            .fillMaxHeight()
            .padding(12.dp),
        shape = RoundedCornerShape(22.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
                ) {
                    if (brandIcon != null) {
                        brandIcon(Modifier.size(42.dp))
                    } else {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentSoft),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = palette.accent, modifier = Modifier.size(22.dp))
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("Craft Music", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            text = if (offlineOnly) "Offline Mode" else "Ad-Free Music",
                            color = palette.textMuted,
                            fontSize = 11.5.sp,
                            maxLines = 1,
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                (primaryDestinations + NavDestination(AppScreen.SETTINGS, "Settings", Icons.Rounded.Settings)).forEach { item ->
                    val selected = currentScreen == item.screen || (currentScreen == AppScreen.ABOUT && item.screen == AppScreen.SETTINGS)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (selected) palette.accentSoft else Color.Transparent)
                            .clickable { onNavigate(item.screen) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = item.label,
                            tint = if (selected) palette.accent else palette.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(11.dp))
                        Text(
                            text = item.label,
                            color = if (selected) palette.accent else palette.textSecondary,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            fontSize = 13.5.sp,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SidebarShortcutButton(
                    icon = Icons.Rounded.KeyboardArrowUp,
                    label = "Now Playing",
                    onClick = onOpenNowPlaying,
                )
                SidebarShortcutButton(
                    icon = Icons.Rounded.DesktopWindows,
                    label = "Desk Dock Mode",
                    onClick = onOpenDeskDock,
                )
            }
        }
    }
}

@Composable
private fun SidebarShortcutButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
) {
    val palette = LocalCraftPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(palette.bgElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = palette.accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PersistentPlayerBar(
    track: MediaTrack?,
    isPlaying: Boolean,
    positionSeconds: Int,
    durationSeconds: Int,
    playbackMode: PlaybackMode,
    waveStyle: WaveProgressStyle,
    isCompactMobile: Boolean,
    onTogglePlay: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onSeekFraction: (Float) -> Unit,
    onMaximize: () -> Unit,
    onDismissMiniPlayer: () -> Unit,
    onOpenDeskDock: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    val safeTrack = track ?: return
    val progress = if (durationSeconds > 0) positionSeconds.toFloat() / durationSeconds.toFloat() else 0f

    CraftSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = if (isCompactMobile) 10.dp else 14.dp, vertical = 6.dp)
            .craftGlobalSwipeGestures(
                onSwipeUp = onMaximize,
                onSwipeDown = onDismissMiniPlayer,
                onSwipeLeft = onNext,
                onSwipeRight = onPrevious,
            )
            .clickable(onClick = onMaximize),
        shape = RoundedCornerShape(18.dp),
        tintAccent = Color(safeTrack.ambientColors.vibrantArgb),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CraftArtwork(
                    track = safeTrack,
                    modifier = Modifier.size(if (isCompactMobile) 44.dp else 48.dp),
                    shape = RoundedCornerShape(10.dp),
                )
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = safeTrack.title,
                        color = palette.textPrimary,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 13.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = buildString {
                            append(safeTrack.artist)
                            append(" • ")
                            append(if (playbackMode == PlaybackMode.VIDEO) "Video" else "Audio")
                            if (safeTrack.isPlayableOffline) append(" • Offline")
                        },
                        color = palette.textSecondary,
                        fontSize = 11.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                if (!isCompactMobile) {
                    Spacer(Modifier.width(12.dp))
                    WaveScrubber(
                        progress = progress,
                        isPlaying = isPlaying,
                        style = waveStyle,
                        onSeek = onSeekFraction,
                        modifier = Modifier.weight(1.1f).padding(horizontal = 8.dp),
                        height = 24.dp,
                    )
                    Text(
                        text = "${formatDuration(positionSeconds)} / ${formatDuration(durationSeconds)}",
                        color = palette.textMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp),
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isCompactMobile) {
                        IconButton(onClick = onPrevious) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = palette.textPrimary)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(onClick = onNext) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = palette.textPrimary)
                    }
                    if (!isCompactMobile) {
                        IconButton(onClick = onOpenDeskDock) {
                            Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desk Dock", tint = palette.textSecondary)
                        }
                    }
                }
            }
            if (isCompactMobile) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .background(palette.borderSubtle),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .background(Color(safeTrack.ambientColors.vibrantArgb)),
                    )
                }
            }
        }
    }
}

@Composable
fun MobileBottomNavBar(
    currentScreen: AppScreen,
    onNavigate: (AppScreen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    NavigationBar(
        modifier = modifier,
        containerColor = palette.bgSecondary.copy(alpha = 0.96f),
        contentColor = palette.textPrimary,
    ) {
        primaryDestinations.forEach { dest ->
            val selected = currentScreen == dest.screen
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(dest.screen) },
                icon = {
                    Icon(
                        imageVector = dest.icon,
                        contentDescription = dest.label,
                        modifier = Modifier.size(21.dp),
                    )
                },
                label = { Text(dest.label, fontSize = 10.5.sp, maxLines = 1) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = palette.accent,
                    selectedTextColor = palette.accent,
                    indicatorColor = palette.accentSoft,
                    unselectedIconColor = palette.textMuted,
                    unselectedTextColor = palette.textMuted,
                ),
            )
        }
    }
}
