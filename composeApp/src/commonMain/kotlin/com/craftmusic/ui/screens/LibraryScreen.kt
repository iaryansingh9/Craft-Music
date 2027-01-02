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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.LocalPlaylist
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.ui.components.CraftTrackListRow
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette
import com.craftmusic.ui.theme.craftChipBorder

@Composable
fun LibraryScreen(
    playlists: List<LocalPlaylist>,
    allTracks: List<MediaTrack>,
    selectedPlaylistId: String?,
    activeTrackId: String?,
    isOfflineOnly: Boolean,
    onSelectPlaylist: (String) -> Unit,
    onOpenCreatePlaylist: () -> Unit,
    onOpenImportModal: () -> Unit,
    onRenamePlaylist: (LocalPlaylist, String) -> Unit,
    onDeletePlaylist: (LocalPlaylist) -> Unit,
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    onDownloadClick: (MediaTrack) -> Unit,
    onToggleLike: (MediaTrack) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val tracksById = remember(allTracks) { allTracks.associateBy { it.id } }
    val activePlaylist = playlists.firstOrNull { it.id == selectedPlaylistId } ?: playlists.firstOrNull()
    val playlistTracks = remember(activePlaylist, tracksById, allTracks, isOfflineOnly) {
        val raw = if (activePlaylist?.isPinnedLiked == true) {
            val likedViaFlag = allTracks.filter { it.isLiked }
            val byIds = activePlaylist.trackIds.mapNotNull { tracksById[it] }
            (likedViaFlag + byIds).distinctBy { it.id }
        } else {
            activePlaylist?.trackIds?.mapNotNull { tracksById[it] }.orEmpty()
        }
        if (isOfflineOnly) {
            raw.filter { it.isPlayableOffline || it.isLocal }
        } else {
            raw.filter { !it.isLocal || it.isLiked }
        }
    }

    var renamingPlaylist by remember { mutableStateOf<LocalPlaylist?>(null) }
    var renameText by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                SectionHeading(
                    title = "Library & Playlists",
                    subtitle = "100% local playlists • Zero login needed",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOpenImportModal, shape = CircleShape) {
                        Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = palette.accent, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import YT / CSV", color = palette.textPrimary, fontSize = 12.sp)
                    }
                    Button(
                        onClick = onOpenCreatePlaylist,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    ) {
                        Icon(
                            Icons.Rounded.Add,
                            contentDescription = null,
                            tint = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "New",
                            color = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                            fontSize = 12.sp,
                        )
                    }
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(playlists, key = { it.id }) { pl ->
                    val selected = pl.id == activePlaylist?.id
                    CraftSurfaceCard(
                        modifier = Modifier
                            .width(196.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .craftChipBorder(RoundedCornerShape(18.dp), selected = selected)
                            .clickable { onSelectPlaylist(pl.id) },
                        shape = RoundedCornerShape(18.dp),
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) palette.accentSoft else palette.bgElevated),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = if (pl.isPinnedLiked) Icons.Rounded.Favorite else Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                        tint = if (pl.isPinnedLiked) Color(0xFFFB7185) else palette.accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                if (!pl.isPinnedLiked) {
                                    Row {
                                        IconButton(
                                            onClick = {
                                                renameText = pl.name
                                                renamingPlaylist = pl
                                            },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Rename", tint = palette.textMuted, modifier = Modifier.size(15.dp))
                                        }
                                        IconButton(
                                            onClick = { onDeletePlaylist(pl) },
                                            modifier = Modifier.size(28.dp),
                                        ) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.danger, modifier = Modifier.size(15.dp))
                                        }
                                    }
                                }
                            }
                            Text(
                                text = pl.name,
                                color = palette.textPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${if (pl.isPinnedLiked) playlistTracks.size else pl.trackIds.size} tracks • ${pl.sourceLabel}",
                                color = palette.textMuted,
                                fontSize = 11.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        if (activePlaylist != null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(activePlaylist.name, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            text = "${playlistTracks.size} tracks • ${activePlaylist.sourceLabel}",
                            color = palette.textSecondary,
                            fontSize = 12.sp,
                        )
                    }
                    if (playlistTracks.isNotEmpty()) {
                        Button(
                            onClick = { onPlayTrack(playlistTracks.first(), playlistTracks) },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Play All",
                                color = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
            }

            if (playlistTracks.isEmpty()) {
                item {
                    Text(
                        text = "This playlist is empty. Import a Playlist URL or Takeout CSV, or add tracks from Home/Search.",
                        color = palette.textMuted,
                        fontSize = 13.sp,
                    )
                }
            } else {
                items(playlistTracks, key = { "pl_${activePlaylist.id}_${it.id}" }) { track ->
                    CraftTrackListRow(
                        track = track,
                        isActive = track.id == activeTrackId,
                        isDimmedOffline = isOfflineOnly && !track.isPlayableOffline,
                        onPlay = { onPlayTrack(track, playlistTracks) },
                        onDownloadClick = { onDownloadClick(track) },
                        onToggleLike = { onToggleLike(track) },
                    )
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }

    renamingPlaylist?.let { target ->
        AlertDialog(
            onDismissRequest = { renamingPlaylist = null },
            title = { Text("Rename Playlist") },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { renameText = it },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (renameText.isNotBlank()) {
                            onRenamePlaylist(target, renameText.trim())
                        }
                        renamingPlaylist = null
                    },
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renamingPlaylist = null }) { Text("Cancel") }
            },
        )
    }
}
