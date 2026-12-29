package com.craftmusic.ui.modals

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.craftmusic.core.model.DownloadPresetOption
import com.craftmusic.core.model.LocalPlaylist
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.StorageDestination
import com.craftmusic.ui.components.CraftArtwork
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

fun buildDownloadPresets(track: MediaTrack): List<DownloadPresetOption> = listOf(
    DownloadPresetOption(
        id = "opus_hq",
        title = "Opus (.opus) • Recommended",
        subtitle = "160 kbps • Smallest Crisp Audio",
        sizeEstimate = "~3.4 MB",
        isVideo = false,
        container = "opus",
    ),
    DownloadPresetOption(
        id = "m4a_compat",
        title = "AAC M4A (.m4a)",
        subtitle = "256 kbps • Universal Audio",
        sizeEstimate = "~5.6 MB",
        isVideo = false,
        container = "m4a",
    ),
    DownloadPresetOption(
        id = "av1_1080",
        title = "AV1 / VP9 (.mkv) • High Efficiency",
        subtitle = "1080p HD • 45% Smaller Size",
        sizeEstimate = "~24 MB",
        isVideo = true,
        container = "mkv",
    ),
    DownloadPresetOption(
        id = "vp9_720",
        title = "VP9 (.webm) • Space Saver",
        subtitle = "720p HD • Efficient Muxed",
        sizeEstimate = "~14 MB",
        isVideo = true,
        container = "webm",
    ),
    DownloadPresetOption(
        id = "mp4_360",
        title = "H.264 MP4 (.mp4)",
        subtitle = "720p / 360p • Progressive Fallback",
        sizeEstimate = "~18 MB",
        isVideo = true,
        container = "mp4",
    ),
)

@Composable
fun DownloadFormatModal(
    track: MediaTrack,
    activeDestination: StorageDestination,
    onDismiss: () -> Unit,
    onConfirm: (DownloadPresetOption, StorageDestination) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val presets = remember(track.id) { buildDownloadPresets(track) }
    var selectedPreset by remember { mutableStateOf(presets.first()) }
    var destination by remember { mutableStateOf(activeDestination) }

    Dialog(onDismissRequest = onDismiss) {
        CraftSurfaceCard(shape = RoundedCornerShape(24.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Offline Download",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(bottom = 12.dp),
                ) {
                    CraftArtwork(track = track, modifier = Modifier.size(44.dp), shape = RoundedCornerShape(10.dp))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(track.title, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(track.artist, color = palette.textSecondary, fontSize = 12.sp)
                    }
                }

                Text("Format & Codec", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(230.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items(presets, key = { it.id }) { option ->
                        val selected = option.id == selectedPreset.id
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (selected) palette.accentSoft else palette.bgElevated)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) palette.accent else palette.borderSubtle,
                                    shape = RoundedCornerShape(14.dp),
                                )
                                .clickable { selectedPreset = option }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = if (option.isVideo) Icons.Rounded.Videocam else Icons.Rounded.Audiotrack,
                                contentDescription = null,
                                tint = if (selected) palette.accent else palette.textSecondary,
                                modifier = Modifier.size(20.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(option.title, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                Text(option.subtitle, color = palette.textMuted, fontSize = 11.5.sp)
                            }
                            Text(option.sizeEstimate, color = palette.accent, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text("Save Location", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StorageOptionPill(
                        label = "App Internal",
                        selected = destination == StorageDestination.APP_INTERNAL,
                        onClick = { destination = StorageDestination.APP_INTERNAL },
                        modifier = Modifier.weight(1f),
                    )
                    StorageOptionPill(
                        label = "Music/Movies Folder",
                        selected = destination == StorageDestination.PUBLIC_FOLDER,
                        onClick = { destination = StorageDestination.PUBLIC_FOLDER },
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { onConfirm(selectedPreset, destination) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Text(
                        text = "Start Offline Download (${selectedPreset.container.uppercase()})",
                        color = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageOptionPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.accentSoft else palette.bgElevated)
            .border(1.dp, if (selected) palette.accent else palette.borderSubtle, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = if (selected) palette.accent else palette.textSecondary,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
fun ImportYouTubeModal(
    onDismiss: () -> Unit,
    onImportPlaylistUrl: (String) -> Unit,
    onPickTakeoutCsvFile: () -> Unit,
    onImportRawCsvText: (String) -> Unit,
) {
    val palette = LocalCraftPalette.current
    var playlistUrl by remember { mutableStateOf("") }
    var rawCsvText by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        CraftSurfaceCard(shape = RoundedCornerShape(24.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Import YouTube Music (No Login)", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                    }
                }

                Text("1. Public / Unlisted Playlist Link", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = playlistUrl,
                    onValueChange = { playlistUrl = it },
                    placeholder = { Text("https://music.youtube.com/playlist?list=...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                    ),
                )
                Button(
                    onClick = { if (playlistUrl.isNotBlank()) onImportPlaylistUrl(playlistUrl.trim()) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) {
                    Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Extract & Save Playlist Locally", fontWeight = FontWeight.SemiBold)
                }

                Text("2. Private Liked Songs (Google Takeout CSV)", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                OutlinedButton(
                    onClick = onPickTakeoutCsvFile,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Rounded.FileUpload, contentDescription = null, tint = palette.accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Pick Liked videos.csv File", color = palette.textPrimary)
                }

                OutlinedTextField(
                    value = rawCsvText,
                    onValueChange = { rawCsvText = it },
                    placeholder = { Text("Or paste CSV rows / Video IDs (dQw4w9WgXcQ, ...)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                    ),
                )
                if (rawCsvText.isNotBlank()) {
                    Button(
                        onClick = { onImportRawCsvText(rawCsvText) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Import Video IDs into Liked Songs")
                    }
                }
            }
        }
    }
}

@Composable
fun CreateOrPickPlaylistModal(
    playlists: List<LocalPlaylist>,
    trackToAdd: MediaTrack?,
    onDismiss: () -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onSelectPlaylistForTrack: (String) -> Unit,
) {
    val palette = LocalCraftPalette.current
    var newName by remember { mutableStateOf("") }

    Dialog(onDismissRequest = onDismiss) {
        CraftSurfaceCard(shape = RoundedCornerShape(24.dp)) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (trackToAdd != null) "Add to Playlist" else "Create Local Playlist",
                        color = palette.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textSecondary)
                    }
                }

                if (trackToAdd != null) {
                    LazyColumn(modifier = Modifier.height(170.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(playlists, key = { it.id }) { pl ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(palette.bgElevated)
                                    .clickable { onSelectPlaylistForTrack(pl.id) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(pl.name, color = palette.textPrimary, fontWeight = FontWeight.Medium)
                                Text("${pl.trackIds.size} tracks", color = palette.textMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("New playlist name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                    ),
                )
                Button(
                    onClick = { if (newName.isNotBlank()) onCreatePlaylist(newName.trim()) },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.accent),
                ) {
                    Icon(Icons.Rounded.PlaylistAdd, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Create Playlist", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
