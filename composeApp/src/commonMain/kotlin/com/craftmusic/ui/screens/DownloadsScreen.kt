package com.craftmusic.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import com.craftmusic.core.model.DownloadStatus
import com.craftmusic.core.model.DownloadTask
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.ui.components.CraftTrackListRow
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

@Composable
fun DownloadsScreen(
    downloads: List<DownloadTask>,
    offlineTracks: List<MediaTrack>,
    isOfflineOnly: Boolean,
    storageSummary: String,
    activeTrackId: String?,
    onToggleOfflineOnly: (Boolean) -> Unit,
    onPauseOrResume: (DownloadTask) -> Unit,
    onCancelTask: (DownloadTask) -> Unit,
    onDeleteTask: (DownloadTask) -> Unit,
    onPlayOfflineTrack: (MediaTrack) -> Unit,
    onToggleLike: (MediaTrack) -> Unit,
) {
    val palette = LocalCraftPalette.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeading(
                title = "Offline Downloads",
                subtitle = storageSummary,
            )
        }

        item {
            CraftSurfaceCard(shape = RoundedCornerShape(18.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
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
                            Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = palette.accent, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Offline Only Mode", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.5.sp)
                            Text(
                                text = "Restricts playback strictly to saved & local files",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                    Switch(
                        checked = isOfflineOnly,
                        onCheckedChange = onToggleOfflineOnly,
                        colors = SwitchDefaults.colors(checkedThumbColor = palette.accent, checkedTrackColor = palette.accentSoft),
                    )
                }
            }
        }

        if (downloads.isNotEmpty()) {
            item {
                Text("Download Queue & History", color = palette.textSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            items(downloads, key = { it.id }) { task ->
                CraftSurfaceCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(task.title, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${task.artist} • ${task.formatLabel} • ${task.expectedSizeLabel}",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                when (task.status) {
                                    DownloadStatus.DOWNLOADING, DownloadStatus.MUXING -> {
                                        IconButton(onClick = { onPauseOrResume(task) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Pause, contentDescription = "Pause", tint = palette.textPrimary)
                                        }
                                        IconButton(onClick = { onCancelTask(task) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.Cancel, contentDescription = "Cancel", tint = palette.danger)
                                        }
                                    }
                                    DownloadStatus.PAUSED, DownloadStatus.FAILED -> {
                                        IconButton(onClick = { onPauseOrResume(task) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.PlayArrow, contentDescription = "Resume", tint = palette.accent)
                                        }
                                        IconButton(onClick = { onDeleteTask(task) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.danger)
                                        }
                                    }
                                    else -> {
                                        Icon(Icons.Rounded.DownloadDone, contentDescription = "Done", tint = palette.accent, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(4.dp))
                                        IconButton(onClick = { onDeleteTask(task) }, modifier = Modifier.size(32.dp)) {
                                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.danger)
                                        }
                                    }
                                }
                            }
                        }

                        if (task.status != DownloadStatus.COMPLETED) {
                            LinearProgressIndicator(
                                progress = { (task.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                                color = palette.accent,
                                trackColor = palette.borderSubtle,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = when (task.status) {
                                    DownloadStatus.QUEUED -> "Queued..."
                                    DownloadStatus.DOWNLOADING -> "Downloading ${task.progressPercent}%"
                                    DownloadStatus.MUXING -> "Muxing HD stream ${task.progressPercent}%"
                                    DownloadStatus.PAUSED -> "Paused (${task.progressPercent}%)"
                                    DownloadStatus.COMPLETED -> "Saved • ${task.storageDestination.label}"
                                    DownloadStatus.FAILED -> "Failed — tap resume to retry"
                                },
                                color = if (task.status == DownloadStatus.FAILED) palette.danger else palette.textMuted,
                                fontSize = 11.5.sp,
                            )
                            if (task.status == DownloadStatus.COMPLETED) {
                                Text(
                                    text = "Play Offline",
                                    color = palette.accent,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    modifier = Modifier.clickable {
                                        offlineTracks.firstOrNull { it.id == task.trackId }?.let(onPlayOfflineTrack)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Text("Saved Offline Library (${offlineTracks.size})", color = palette.textSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
        }
        items(offlineTracks, key = { "off_${it.id}" }) { track ->
            CraftTrackListRow(
                track = track,
                isActive = track.id == activeTrackId,
                isDimmedOffline = false,
                onPlay = { onPlayOfflineTrack(track) },
                onDownloadClick = {},
                onToggleLike = { onToggleLike(track) },
            )
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}
