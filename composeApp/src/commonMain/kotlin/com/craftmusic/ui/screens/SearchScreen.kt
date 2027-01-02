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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.SearchFilterTab
import com.craftmusic.ui.components.CraftTrackListRow
import com.craftmusic.ui.theme.CraftSurfaceCard
import com.craftmusic.ui.theme.LocalCraftPalette
import com.craftmusic.ui.theme.craftChipBorder

@Composable
fun SearchScreen(
    query: String,
    selectedFilter: SearchFilterTab,
    results: List<MediaTrack>,
    searchHistory: List<String>,
    isSearching: Boolean,
    isOfflineOnly: Boolean,
    activeTrackId: String?,
    onQueryChange: (String) -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectFilter: (SearchFilterTab) -> Unit,
    onDeleteHistoryItem: (String) -> Unit,
    onPlayTrack: (MediaTrack, List<MediaTrack>) -> Unit,
    onDownloadClick: (MediaTrack) -> Unit,
    onToggleLike: (MediaTrack) -> Unit,
    onAddToPlaylist: (MediaTrack) -> Unit,
) {
    val palette = LocalCraftPalette.current
    val filters = listOf(
        SearchFilterTab.ALL to "All",
        SearchFilterTab.SONGS to "Songs",
        SearchFilterTab.VIDEOS to "Videos",
        SearchFilterTab.ALBUMS to "Albums",
        SearchFilterTab.ARTISTS to "Artists",
        SearchFilterTab.PLAYLISTS to "Playlists",
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            SectionHeading(
                title = "Explore & Search",
                subtitle = "Zero-login InnerTube & Mystify extractor + Instant offline filter",
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search tracks, music videos, playlists...", color = palette.textMuted) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.accent) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = palette.textSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(query) }),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = palette.accent,
                        unfocusedBorderColor = palette.borderSubtle,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                    ),
                )

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(palette.accent)
                        .clickable { onSubmitSearch(query) }
                        .padding(horizontal = 16.dp, vertical = 16.dp),
                ) {
                    Text(
                        text = "Go",
                        color = if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filters) { (tab, label) ->
                    val selected = tab == selectedFilter
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) palette.accent else palette.bgElevated)
                            .craftChipBorder(CircleShape, selected = selected)
                            .clickable { onSelectFilter(tab) }
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(
                            text = label,
                            color = if (selected) {
                                if (palette.isDark && palette.accent == Color.White) Color.Black else Color.White
                            } else {
                                palette.textSecondary
                            },
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }

        if (isSearching) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), color = palette.accent, strokeWidth = 2.4.dp)
                    Spacer(Modifier.width(12.dp))
                    Text("Extracting streams via NewPipe...", color = palette.textSecondary)
                }
            }
        }

        if (query.isBlank() && searchHistory.isNotEmpty()) {
            item {
                Text("Recent Searches", color = palette.textSecondary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
            }
            items(searchHistory, key = { "hist_$it" }) { hist ->
                CraftSurfaceCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            onQueryChange(hist)
                            onSubmitSearch(hist)
                        },
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = palette.textMuted, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(10.dp))
                            Text(hist, color = palette.textPrimary, fontSize = 14.sp)
                        }
                        IconButton(onClick = { onDeleteHistoryItem(hist) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = palette.textMuted, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        if (results.isNotEmpty()) {
            item {
                Text(
                    text = "${results.size} Results (${selectedFilter.name.lowercase().replaceFirstChar { it.uppercase() }})",
                    color = palette.textSecondary,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            items(results, key = { "sr_${it.id}" }) { track ->
                CraftTrackListRow(
                    track = track,
                    isActive = track.id == activeTrackId,
                    isDimmedOffline = isOfflineOnly && !track.isPlayableOffline,
                    onPlay = { onPlayTrack(track, results) },
                    onDownloadClick = { onDownloadClick(track) },
                    onToggleLike = { onToggleLike(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                )
            }
        } else if (!isSearching) {
            item {
                Text(
                    text = if (query.isBlank()) "Type any song, artist, album, or music video to stream or save offline." else "No matching tracks found. Try another keyword or filter.",
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
        }

        item { Spacer(Modifier.height(80.dp)) }
    }
}
