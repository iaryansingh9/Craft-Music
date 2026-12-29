package com.craftmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.ui.theme.AmbientPaletteExtractor
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette

fun formatDuration(seconds: Int): String {
    val safe = seconds.coerceAtLeast(0)
    val mins = safe / 60
    val secs = safe % 60
    return "$mins:${secs.toString().padStart(2, '0')}"
}

@Composable
fun CraftArtwork(
    track: MediaTrack?,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(16.dp),
    showVideoBadge: Boolean = true,
) {
    val ambient = track?.let { AmbientPaletteExtractor.extractForTrack(it) }
    val dominant = ambient?.let { Color(it.dominantArgb) } ?: Color(0xFF4F6DF5)
    val vibrant = ambient?.let { Color(it.vibrantArgb) } ?: Color(0xFF2ED3B7)
    val dark = ambient?.let { Color(it.darkArgb) } ?: Color(0xFF0A1432)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(dominant.copy(alpha = 0.92f), vibrant.copy(alpha = 0.85f), dark),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (track?.kind == MediaKind.VIDEO) Icons.Rounded.Videocam else Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.68f),
            modifier = Modifier.fillMaxSize(0.38f),
        )
        val thumbUrl = track?.thumbnailUrl.orEmpty()
        if (thumbUrl.isNotBlank()) {
            AsyncImage(
                model = thumbUrl,
                contentDescription = track?.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        if (showVideoBadge && track?.kind == MediaKind.VIDEO) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.68f))
                    .padding(horizontal = 6.dp, vertical = 2.dp),
            ) {
                Text(
                    text = "VIDEO",
                    color = Color.White,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
fun CraftTrackGridCard(
    track: MediaTrack,
    isActive: Boolean,
    onPlay: () -> Unit,
    onDownloadClick: () -> Unit,
    onToggleLike: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    CraftSurfaceCard(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(18.dp),
        tintAccent = if (isActive) Color(track.ambientColors.vibrantArgb) else null,
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box {
                CraftArtwork(
                    track = track,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (isActive) palette.accent else Color.Black.copy(alpha = 0.72f))
                        .clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isActive) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = "Play",
                        tint = Color.White,
                        modifier = Modifier.size(19.dp),
                    )
                }
            }
            Spacer(Modifier.size(8.dp))
            Text(
                text = track.title,
                color = if (isActive) palette.accent else palette.textPrimary,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = track.artist,
                color = palette.textSecondary,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = buildString {
                        append(formatDuration(track.durationSeconds))
                        if (track.isPlayableOffline) append(" • Offline")
                    },
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                )
                Row {
                    Icon(
                        imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "Like",
                        tint = if (track.isLiked) Color(0xFFFB7185) else palette.textMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onToggleLike)
                            .padding(2.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        imageVector = if (track.isPlayableOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                        contentDescription = "Download",
                        tint = if (track.isPlayableOffline) palette.accent else palette.textMuted,
                        modifier = Modifier
                            .size(20.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDownloadClick)
                            .padding(2.dp),
                    )
                }
            }
        }
    }
}

@Composable
fun CraftTrackListRow(
    track: MediaTrack,
    isActive: Boolean,
    isDimmedOffline: Boolean,
    onPlay: () -> Unit,
    onDownloadClick: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylist: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val palette = LocalCraftPalette.current
    CraftSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onPlay),
        shape = RoundedCornerShape(16.dp),
        tintAccent = if (isActive) Color(track.ambientColors.vibrantArgb) else null,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CraftArtwork(
                track = track,
                modifier = Modifier.size(50.dp),
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    color = when {
                        isDimmedOffline -> palette.textMuted
                        isActive -> palette.accent
                        else -> palette.textPrimary
                    },
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${track.artist} • ${formatDuration(track.durationSeconds)}" +
                        if (track.isLocal) " • Local" else if (track.isOfflineAvailable) " • Saved" else " • Stream",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (onAddToPlaylist != null) {
                IconButton(onClick = onAddToPlaylist, modifier = Modifier.size(34.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = palette.textSecondary,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            IconButton(onClick = onToggleLike, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (track.isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Favorite",
                    tint = if (track.isLiked) Color(0xFFFB7185) else palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                )
            }
            IconButton(onClick = onDownloadClick, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = if (track.isPlayableOffline) Icons.Rounded.DownloadDone else Icons.Rounded.Download,
                    contentDescription = "Offline Download",
                    tint = if (track.isPlayableOffline) palette.accent else palette.textSecondary,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
