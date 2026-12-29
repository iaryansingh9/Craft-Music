package com.craftmusic.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.LocalMediaTab
import com.craftmusic.core.model.LocalSortOrder
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.ui.components.CraftTrackListRow
import com.craftmusic.ui.theme.LocalCraftPalette

@Composable
fun LocalMediaScreen(
    localTracks: List<MediaTrack>,
    selectedTab: LocalMediaTab,
    sortOrder: LocalSortOrder,
    filterQuery: String,
    isScanning: Boolean,
    supportsFolderPicker: Boolean,
    activeTrackId: String?,
    onSelectTab: (LocalMediaTab) -> Unit,
    onSelectSort: (LocalSortOrder) -> Unit,
    onFilterQueryChange: (String) -> Unit,
    onRescan: () -> Unit,
    onPickFolder: () -> Unit,
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    onToggleLike: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val filtered = localTracks
        .filter { track ->
            val matchesKind = when (selectedTab) {
                LocalMediaTab.AUDIO -> track.kind == MediaKind.AUDIO
                LocalMediaTab.VIDEO -> track.kind == MediaKind.VIDEO
            }
            val matchesQuery = filterQuery.isBlank() ||
                track.title.contains(filterQuery, ignoreCase = true) ||
                track.artist.contains(filterQuery, ignoreCase = true)
            matchesKind && matchesQuery
        }
        .let { list ->
            when (sortOrder) {
                LocalSortOrder.NAME -> list.sortedBy { it.title.lowercase() }
                LocalSortOrder.DURATION -> list.sortedByDescending { it.durationSeconds }
                LocalSortOrder.DATE -> list
            }
        }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeading(
                    title = "Local Device Media",
                    subtitle = "${localTracks.size} scanned files • Offline ready",
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (supportsFolderPicker) {
                        IconButton(onClick = onPickFolder) {
                            Icon(Icons.Rounded.CreateNewFolder, contentDescription = "Pick Folder", tint = palette.accent)
                        }
                    }
                    IconButton(onClick = onRescan) {
                        if (isScanning) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                        } else {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Scan Media", tint = palette.textPrimary)
                        }
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LocalMediaTab.entries.forEach { tab ->
                    val active = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) palette.accent else palette.bgElevated)
                            .border(1.dp, if (active) palette.accent else palette.borderSubtle, CircleShape)
                            .clickable { onSelectTab(tab) }
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = tab.title,
                            color = if (active) {
                                if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White
                            } else {
                                palette.textSecondary
                            },
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = onFilterQueryChange,
                placeholder = { Text("Filter local ${selectedTab.title.lowercase()} files...", color = palette.textMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.textMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = palette.accent,
                    unfocusedBorderColor = palette.borderSubtle,
                    focusedTextColor = palette.textPrimary,
                    unfocusedTextColor = palette.textPrimary,
                ),
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(LocalSortOrder.entries) { order ->
                    val selected = order == sortOrder
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.accentSoft else palette.bgElevated)
                            .border(1.dp, if (selected) palette.accent else palette.borderSubtle, CircleShape)
                            .clickable { onSelectSort(order) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = "Sort: ${order.title}",
                            color = if (selected) palette.accent else palette.textSecondary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Text(
                    text = "No matching local ${selectedTab.title.lowercase()} files found. Tap Refresh or choose a folder with MP3/Opus/MP4 files.",
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        } else {
            items(filtered, key = { "loc_${it.id}" }) { itemTrack ->
                CraftTrackListRow(
                    track = itemTrack,
                    isActive = itemTrack.id == activeTrackId,
                    isDimmedOffline = false,
                    onPlay = { onPlayTrack(itemTrack, filtered) },
                    onDownloadClick = {},
                    onToggleLike = { onToggleLike(itemTrack) },
                    onAddToPlaylist = { onAddToPlaylist(itemTrack) },
                )
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}
