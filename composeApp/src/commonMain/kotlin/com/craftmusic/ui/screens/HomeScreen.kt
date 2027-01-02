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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DesktopWindows
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.LocalPlaylist
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.StreamingSource
import com.craftmusic.ui.components.CraftTrackGridCard
import com.craftmusic.ui.components.CraftTrackListRow
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    tracks: List<MediaTrack>,
    playlists: List<LocalPlaylist>,
    activeTrackId: String?,
    isOfflineOnly: Boolean,
    streamingSource: StreamingSource = StreamingSource.INNERTUBE,
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenDeskDock: () -> Unit,
    onOpenLocalMedia: () -> Unit = {},
    onSelectStreamingSource: (StreamingSource) -> Unit = {},
    onToggleOfflineOnly: (Boolean) -> Unit = {},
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
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var pullProgress by remember { mutableStateOf(0f) }
    var isRefreshing by remember { mutableStateOf(false) }

    val pullToRefreshConnection = remember(listState, isRefreshing) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (source == NestedScrollSource.UserInput &&
                    !isRefreshing &&
                    available.y > 0f &&
                    listState.firstVisibleItemIndex == 0 &&
                    listState.firstVisibleItemScrollOffset == 0
                ) {
                    pullProgress = (pullProgress + available.y).coerceIn(0f, 180f)
                } else if (pullProgress > 0f && available.y < 0f) {
                    pullProgress = (pullProgress + available.y).coerceAtLeast(0f)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pullProgress >= 110f && !isRefreshing) {
                    isRefreshing = true
                    pullProgress = 0f
                    onRefreshFeed()
                    scope.launch {
                        delay(1100L)
                        isRefreshing = false
                    }
                } else {
                    pullProgress = 0f
                }
                return Velocity.Zero
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .nestedScroll(pullToRefreshConnection),
    ) {
        val isWide = maxWidth >= 720.dp

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = if (isWide) 24.dp else 14.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            if (isRefreshing || pullProgress > 24f) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(palette.accentSoft)
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = palette.accent,
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = when {
                                    isRefreshing -> if (isOfflineOnly) "Scanning Offline & Local..." else "Refreshing Ad-Free Stream..."
                                    pullProgress >= 110f -> "Release to refresh"
                                    else -> "Pull down to refresh"
                                },
                                color = palette.accent,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            if (brandIcon != null && !isWide) {
                                brandIcon(Modifier.size(46.dp))
                                Spacer(Modifier.width(12.dp))
                            }
                            Column {
                                Text(
                                    text = "Craft Music",
                                    color = palette.textPrimary,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 23.sp,
                                    maxLines = 1,
                                )
                                Text(
                                    text = if (isOfflineOnly) "Offline & Local Mode" else "Ad-Free Stream",
                                    color = palette.textSecondary,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onOpenSettings) {
                                Icon(Icons.Rounded.Settings, contentDescription = "Settings", tint = palette.textPrimary)
                            }
                        }
                    }

                    // Primary Quick Action Bar: 3 compact buttons in ONE non-wrapping horizontal row (Desk Dock | Local | Source)
                    var showSourceMenu by remember { mutableStateOf(false) }
                    val controlBorder = palette.textMuted.copy(alpha = 0.28f)
                    val activePillBg = palette.accentSoft
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 1. Desk Dock (opens Ambient Glass Dock)
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.bgElevated.copy(alpha = 0.65f))
                                .border(1.dp, controlBorder, RoundedCornerShape(10.dp))
                                .clickable(onClick = onOpenDeskDock)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DesktopWindows,
                                contentDescription = "Desk Dock",
                                tint = palette.textPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Desk Dock",
                                color = palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // 2. Local (switches to offline/downloaded local audio & video files)
                        Row(
                            modifier = Modifier
                                .weight(0.86f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isOfflineOnly) activePillBg else palette.bgElevated.copy(alpha = 0.65f))
                                .border(
                                    1.dp,
                                    if (isOfflineOnly) palette.accent else controlBorder,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(onClick = onOpenLocalMedia)
                                .padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (isOfflineOnly) Icons.Rounded.OfflinePin else Icons.Rounded.Folder,
                                contentDescription = "Local",
                                tint = if (isOfflineOnly) palette.accent else palette.textPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = "Local",
                                color = if (isOfflineOnly) palette.accent else palette.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // 3. Source (switches between InnerTube & Mystify cleanly)
                        Box(modifier = Modifier.weight(1.06f)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(activePillBg.copy(alpha = 0.55f))
                                    .border(1.dp, palette.accent.copy(alpha = 0.48f), RoundedCornerShape(10.dp))
                                    .clickable { showSourceMenu = true }
                                    .padding(horizontal = 7.dp, vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Hub,
                                    contentDescription = "Source",
                                    tint = palette.accent,
                                    modifier = Modifier.size(13.dp),
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = streamingSource.displayName,
                                    color = palette.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.ExpandMore,
                                    contentDescription = "Switch Source",
                                    tint = palette.accent,
                                    modifier = Modifier.size(14.dp),
                                )
                            }

                            DropdownMenu(
                                expanded = showSourceMenu,
                                onDismissRequest = { showSourceMenu = false },
                                modifier = Modifier.background(palette.bgElevated),
                            ) {
                                StreamingSource.entries.forEach { source ->
                                    val active = streamingSource == source
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = source.displayName,
                                                        color = if (active) palette.accent else palette.textPrimary,
                                                        fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                                                        fontSize = 13.sp,
                                                    )
                                                    Text(
                                                        text = if (source == StreamingSource.INNERTUBE) {
                                                            "Radio queue & HD video engine"
                                                        } else {
                                                            "Keyless 320k audio mix engine"
                                                        },
                                                        color = palette.textMuted,
                                                        fontSize = 11.sp,
                                                    )
                                                }
                                                if (active) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = palette.accent,
                                                        modifier = Modifier.size(16.dp),
                                                    )
                                                }
                                            }
                                        },
                                        onClick = {
                                            showSourceMenu = false
                                            onSelectStreamingSource(source)
                                        },
                                    )
                                }
                            }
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
                            text = if (isOfflineOnly) "Search offline downloads & local media..." else "Search songs, videos, artists, playlists...",
                            color = palette.textMuted,
                            fontSize = 14.sp,
                        )
                    }
                }
            }

            if (isOfflineOnly && tracks.isEmpty()) {
                item {
                    CraftSurfaceCard(shape = RoundedCornerShape(18.dp)) {
                        Column(
                            modifier = Modifier.fillMaxWidth().padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("No Offline Songs or Videos Yet", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
                            Text(
                                "Download tracks or grant storage access in the Local tab to see your device audio & videos here.",
                                color = palette.textSecondary,
                                fontSize = 12.5.sp,
                            )
                            Text(
                                text = "Switch back to Online Mode",
                                color = palette.accent,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onToggleOfflineOnly(false) }
                                    .padding(vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            if (!isOfflineOnly && playlists.isNotEmpty()) {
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

            if (quickPicks.isNotEmpty()) {
                item {
                    SectionHeading(title = if (isOfflineOnly) "Offline Music & Local Audio" else "Trending & Quick Picks")
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(quickPicks, key = { it.id }) { itemTrack ->
                            CraftTrackGridCard(
                                track = itemTrack,
                                isActive = itemTrack.id == activeTrackId,
                                onPlay = { onPlayTrack(itemTrack, tracks) },
                                onDownloadClick = { onDownloadClick(itemTrack) },
                                onToggleLike = { onToggleLike(itemTrack) },
                                modifier = Modifier.width(if (isWide) 182.dp else 158.dp),
                            )
                        }
                    }
                }
            }

            if (videoPicks.isNotEmpty()) {
                item {
                    SectionHeading(title = if (isOfflineOnly) "Offline & Device Videos" else "Music Videos & Visual Sets")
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

            if (tracks.isNotEmpty()) {
                item {
                    SectionHeading(title = if (isOfflineOnly) "All Offline & Local Media" else "Explore Streams")
                }

                items(tracks, key = { "row_${it.id}" }) { track ->
                    CraftTrackListRow(
                        track = track,
                        isActive = track.id == activeTrackId,
                        isDimmedOffline = false,
                        onPlay = { onPlayTrack(track, tracks) },
                        onDownloadClick = { onDownloadClick(track) },
                        onToggleLike = { onToggleLike(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                    )
                }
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
