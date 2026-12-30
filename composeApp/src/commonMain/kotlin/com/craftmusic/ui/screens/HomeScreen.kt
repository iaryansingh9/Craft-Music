package com.craftmusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.LocalPlaylist
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.ui.components.CraftTrackGridCard
import com.craftmusic.ui.components.CraftTrackListRow
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

@Composable
fun HomeScreen(
    tracks: List<MediaTrack>,
    playlists: List<LocalPlaylist>,
    activeTrackId: String?,
    isOfflineOnly: Boolean,
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onRefreshFeed: () -> Unit,
    onToggleLike: (MediaTrack) -> Unit,
    onDownloadClick: (MediaTrack) -> Unit,
    onOpenPlaylist: (LocalPlaylist) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit,
    brandIcon: (@Composable (Modifier) -> Unit)? = null,
) {
    val palette = LocalCraftPalette.current
    val quickPicks = tracks.take(8)
    val videoPicks = tracks.filter { it.kind == MediaKind.VIDEO }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        if (brandIcon != null && !isWide) {
                            brandIcon(Modifier.size(36.dp))
                            Spacer(Modifier.width(10.dp))
                        }
                        Column {
                            Text(
                                text = "Craft Music",
                                color = palette.textPrimary,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 24.sp,
                            )
                            Text(
                                text = if (isOfflineOnly) "Offline Only Active • Saved Media Ready" else "Ad-Free Stream • Zero Login",
                                color = palette.textSecondary,
                                fontSize = 12.5.sp,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (isOfflineOnly) {
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(palette.accentSoft)
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = palette.accent, modifier = Modifier.size(15.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Offline", color = palette.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        IconButton(onClick = onRefreshFeed) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh Feed", tint = palette.textSecondary)
                        }
                        IconButton(onClick = onOpenDeskDock) {
                            Icon(Icons.Rounded.DesktopWindows, contentDescription = "Desk Dock", tint = palette.textSecondary)
                        }
                        IconButton(onClick = onOpenSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = palette.textPrimary)
                        }
                    }
                }
            }

            item {
                CraftSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(onClick = onOpenSearch),
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = "Search songs, videos, artists, playlists...",
                            color = palette.textMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            if (playlists.isNotEmpty()) {
                item {
                    SectionHeading(title = "Quick Access Playlists")
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            CraftSurfaceCard(
                                modifier = Modifier
                                    .width(190.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { onOpenPlaylist(pl) },
                                shape = RoundedCornerShape(16.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(palette.accentSoft),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = palette.accent)
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = pl.name,
                                            color = palette.textPrimary,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.5.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${pl.trackIds.size} tracks",
                                            color = palette.textMuted,
                                            fontSize = 11.5.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                SectionHeading(title = "Trending & Quick Picks")
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(quickPicks, key = { it.id }) { itemTrack ->
                        val blocked = isOfflineOnly && !itemTrack.isPlayableOffline
                        CraftTrackGridCard(
                            track = itemTrack,
                            isActive = itemTrack.id == activeTrackId,
                            onPlay = { onPlayTrack(itemTrack, tracks) },
                            onDownloadClick = { onDownloadClick(itemTrack) },
                            onToggleLike = { onToggleLike(itemTrack) },
                            modifier = Modifier.width(if (isWide) 182.dp else 158.dp)
                                .then(if (blocked) Modifier.border(1.dp, Color.Transparent) else Modifier),
                        )
                    }
                }
            }

            if (videoPicks.isNotEmpty()) {
                item {
                    SectionHeading(title = "Music Videos & Visual Sets")
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(videoPicks, key = { "vid_${it.id}" }) { vid ->
                            CraftTrackGridCard(
                                track = vid,
                                isActive = vid.id == activeTrackId,
                                onPlay = { onPlayTrack(vid, videoPicks) },
                                onDownloadClick = { onDownloadClick(vid) },
                                onToggleLike = { onToggleLike(vid) },
                                modifier = Modifier.width(if (isWide) 186.dp else 162.dp),
                            )
                        }
                    }
                }
            }

            item {
                SectionHeading(title = "Recently Played & All Tracks")
            }

            items(tracks, key = { "row_${it.id}" }) { track ->
                val dimmed = isOfflineOnly && !track.isPlayableOffline
                CraftTrackListRow(
                    track = track,
                    isActive = track.id == activeTrackId,
                    isDimmedOffline = dimmed,
                    onPlay = { onPlayTrack(track, tracks) },
                    onDownloadClick = { onDownloadClick(track) },
                    onToggleLike = { onToggleLike(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                )
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
fun SectionHeading(title: String, subtitle: String? = null) {
    val palette = LocalCraftPalette.current
    Column {
        Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 17.5.sp,
            fontWeight = FontWeight.Bold,
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = palette.textMuted,
                fontSize = 12.sp,
            )
        }
    }
}
