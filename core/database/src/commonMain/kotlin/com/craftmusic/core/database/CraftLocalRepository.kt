package com.craftmusic.core.database

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import app.cash.sqldelight.coroutines.mapToOneOrNull
import com.craftmusic.core.model.AmbientColors
import com.craftmusic.core.model.CraftSettings
import com.craftmusic.core.model.DownloadStatus
import com.craftmusic.core.model.DownloadTask
import com.craftmusic.core.model.LocalPlaylist
import com.craftmusic.core.model.LyricLine
import com.craftmusic.core.model.MediaKind
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.StorageDestination
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class CraftLocalRepository(
    driverFactory: DatabaseDriverFactory,
) {
    private val db = CraftMusicDatabase(driverFactory.createDriver())
    private val queries = db.craftMusicDatabaseQueries
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    init {
        seedInitialDataIfNeeded()
    }

    fun observeSettings(): Flow<CraftSettings> =
        queries.selectSettings()
            .asFlow()
            .mapToOneOrNull(Dispatchers.IO)
            .map { raw ->
                if (raw.isNullOrBlank()) {
                    CraftSettings()
                } else {
                    val migrated = raw.replace("\"STANDBY_CLASSIC\"", "\"AMBIENT_GLASS_DOCK\"")
                    runCatching { json.decodeFromString<CraftSettings>(migrated) }.getOrDefault(CraftSettings())
                }
            }

    suspend fun saveSettings(settings: CraftSettings) = withContext(Dispatchers.IO) {
        queries.upsertSettings(json.encodeToString(settings))
    }

    fun observeTracks(): Flow<List<MediaTrack>> =
        queries.selectAllTracks()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toModel() } }

    fun observePlaylists(): Flow<List<LocalPlaylist>> =
        combine(
            queries.selectAllPlaylists().asFlow().mapToList(Dispatchers.IO),
            queries.selectAllPlaylistRefs().asFlow().mapToList(Dispatchers.IO),
        ) { playlists, refs ->
            val grouped = refs.groupBy { it.playlistId }
            playlists.map { p ->
                LocalPlaylist(
                    id = p.id,
                    name = p.name,
                    sourceLabel = p.sourceLabel,
                    trackIds = grouped[p.id]?.map { it.trackId }.orEmpty(),
                    isPinnedLiked = p.isPinnedLiked == 1L,
                    createdAtMs = p.createdAtMs,
                )
            }
        }

    fun observeSearchHistory(): Flow<List<String>> =
        queries.selectSearchHistory()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { list -> list.map { it.query } }

    fun observeDownloads(): Flow<List<DownloadTask>> =
        queries.selectAllDownloads()
            .asFlow()
            .mapToList(Dispatchers.IO)
            .map { rows -> rows.map { it.toModel() } }

    suspend fun upsertTracks(tracks: List<MediaTrack>) = withContext(Dispatchers.IO) {
        queries.transaction {
            tracks.forEach { t -> upsertTrackInternal(t) }
        }
    }

    suspend fun upsertTrack(track: MediaTrack) = withContext(Dispatchers.IO) {
        upsertTrackInternal(track)
    }

    suspend fun getTracksNeedingHydration(): List<MediaTrack> = withContext(Dispatchers.IO) {
        queries.selectTracksNeedingHydration().executeAsList().map { it.toModel() }
    }

    suspend fun getTrackById(id: String): MediaTrack? = withContext(Dispatchers.IO) {
        queries.selectTrackById(id).executeAsOneOrNull()?.toModel()
    }

    suspend fun toggleLiked(trackId: String): Boolean = withContext(Dispatchers.IO) {
        val current = queries.selectTrackById(trackId).executeAsOneOrNull()
        val nextLiked = (current?.isLiked ?: 0L) == 0L
        queries.setTrackLiked(if (nextLiked) 1L else 0L, trackId)
        if (nextLiked) {
            val count = queries.selectTracksForPlaylist(LIKED_PLAYLIST_ID).executeAsList().size
            queries.insertPlaylistRef(LIKED_PLAYLIST_ID, trackId, count.toLong())
        } else {
            queries.removePlaylistRef(LIKED_PLAYLIST_ID, trackId)
        }
        nextLiked
    }

    suspend fun markTrackOffline(trackId: String, filePath: String?) = withContext(Dispatchers.IO) {
        val available = if (filePath.isNullOrBlank()) 0L else 1L
        queries.setTrackOfflinePath(available, filePath, trackId)
    }

    suspend fun createPlaylist(
        name: String,
        sourceLabel: String = "Custom Playlist",
        initialTrackIds: List<String> = emptyList(),
    ): String = withContext(Dispatchers.IO) {
        val id = "pl_${System.currentTimeMillis()}_${name.hashCode().toUInt()}"
        val now = System.currentTimeMillis()
        queries.transaction {
            queries.upsertPlaylist(id, name.trim(), sourceLabel, 0L, now)
            initialTrackIds.distinct().forEachIndexed { idx, tid ->
                queries.insertPlaylistRef(id, tid, idx.toLong())
            }
        }
        id
    }

    suspend fun renamePlaylist(playlistId: String, newName: String) = withContext(Dispatchers.IO) {
        if (newName.isNotBlank()) queries.renamePlaylist(newName.trim(), playlistId)
    }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        queries.transaction {
            queries.deletePlaylistRefsById(playlistId)
            queries.deletePlaylistById(playlistId)
        }
    }

    suspend fun addTrackToPlaylist(playlistId: String, trackId: String) = withContext(Dispatchers.IO) {
        val existing = queries.selectTracksForPlaylist(playlistId).executeAsList()
        if (!existing.contains(trackId)) {
            queries.insertPlaylistRef(playlistId, trackId, existing.size.toLong())
        }
    }

    suspend fun importTakeoutVideoIds(
        targetPlaylistId: String,
        videoIds: List<String>,
        newPlaylistName: String? = null,
    ): String = withContext(Dispatchers.IO) {
        val resolvedId = if (targetPlaylistId == LIKED_PLAYLIST_ID || newPlaylistName.isNullOrBlank()) {
            LIKED_PLAYLIST_ID
        } else {
            val id = "pl_csv_${System.currentTimeMillis()}"
            queries.upsertPlaylist(id, newPlaylistName.trim(), "Google Takeout CSV (${videoIds.size})", 0L, System.currentTimeMillis())
            id
        }
        val existing = queries.selectTracksForPlaylist(resolvedId).executeAsList().toMutableList()
        queries.transaction {
            videoIds.distinct().forEach { vid ->
                val cur = queries.selectTrackById(vid).executeAsOneOrNull()
                if (cur == null) {
                    val stub = MediaTrack(
                        id = vid,
                        sourceUrl = "https://www.youtube.com/watch?v=$vid",
                        title = "YouTube Track ($vid)",
                        artist = "Syncing metadata...",
                        album = "Takeout Import",
                        durationSeconds = 210,
                        thumbnailUrl = "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
                        kind = MediaKind.AUDIO,
                        codecLabel = "OPUS",
                        isLiked = resolvedId == LIKED_PLAYLIST_ID,
                        needsMetadataHydration = true,
                    )
                    upsertTrackInternal(stub)
                } else if (resolvedId == LIKED_PLAYLIST_ID) {
                    queries.setTrackLiked(1L, vid)
                }
                if (!existing.contains(vid)) {
                    queries.insertPlaylistRef(resolvedId, vid, existing.size.toLong())
                    existing.add(vid)
                }
            }
        }
        resolvedId
    }

    suspend fun recordSearch(query: String) = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isNotEmpty()) {
            queries.upsertSearchHistory(clean, System.currentTimeMillis())
        }
    }

    suspend fun deleteSearchQuery(query: String) = withContext(Dispatchers.IO) {
        queries.deleteSearchHistory(query)
    }

    suspend fun upsertDownload(task: DownloadTask) = withContext(Dispatchers.IO) {
        queries.upsertDownload(
            id = task.id,
            trackId = task.trackId,
            title = task.title,
            artist = task.artist,
            thumbnailUrl = task.thumbnailUrl,
            formatLabel = task.formatLabel,
            isVideo = if (task.isVideo) 1L else 0L,
            expectedSizeLabel = task.expectedSizeLabel,
            progressPercent = task.progressPercent.toLong(),
            status = task.status.name,
            storageDestination = task.storageDestination.name,
            savedFilePath = task.savedFilePath,
            primaryUrl = task.primaryUrl,
            secondaryAudioUrl = task.secondaryAudioUrl,
        )
    }

    suspend fun updateDownloadState(
        id: String,
        progress: Int,
        status: DownloadStatus,
        savedPath: String?,
        trackId: String? = null,
    ) = withContext(Dispatchers.IO) {
        queries.updateDownloadState(progress.toLong(), status.name, savedPath, id)
        if (status == DownloadStatus.COMPLETED && trackId != null && !savedPath.isNullOrBlank()) {
            queries.setTrackOfflinePath(1L, savedPath, trackId)
        }
    }

    suspend fun deleteDownload(id: String) = withContext(Dispatchers.IO) {
        val existing = queries.selectAllDownloads().executeAsList().find { it.id == id }
        queries.deleteDownloadById(id)
        if (existing != null) {
            queries.setTrackOfflinePath(0L, null, existing.trackId)
        }
    }

    private fun upsertTrackInternal(t: MediaTrack) {
        val existing = queries.selectTrackById(t.id).executeAsOneOrNull()
        val keepOffline = (existing?.isOfflineAvailable ?: 0L) == 1L || t.isOfflineAvailable
        val offlinePath = existing?.offlineFilePath ?: t.offlineFilePath
        val liked = (existing?.isLiked ?: 0L) == 1L || t.isLiked
        val localFlag = (existing?.isLocal ?: 0L) == 1L || t.isLocal ||
            t.id.startsWith("ms_") || t.id.startsWith("local_") ||
            t.sourceUrl.startsWith("content://") || t.sourceUrl.startsWith("file://")
        val localPath = existing?.localFilePath ?: t.localFilePath ?: if (localFlag) t.sourceUrl else null
        queries.upsertTrack(
            id = t.id,
            sourceUrl = t.sourceUrl,
            title = t.title,
            artist = t.artist,
            album = t.album,
            durationSeconds = t.durationSeconds.toLong(),
            thumbnailUrl = t.thumbnailUrl,
            kind = t.kind.name,
            codecLabel = t.codecLabel,
            viewCountLabel = t.viewCountLabel,
            mood = t.mood,
            dominantArgb = t.ambientColors.dominantArgb,
            vibrantArgb = t.ambientColors.vibrantArgb,
            darkArgb = t.ambientColors.darkArgb,
            lyricsJson = json.encodeToString(t.lyrics),
            isLiked = if (liked) 1L else 0L,
            isOfflineAvailable = if (keepOffline) 1L else 0L,
            offlineFilePath = offlinePath,
            needsMetadataHydration = if (t.needsMetadataHydration) 1L else 0L,
            isLocal = if (localFlag) 1L else 0L,
            localFilePath = localPath,
        )
    }

    private fun TrackEntity.toModel(): MediaTrack {
        val parsedLyrics = runCatching { json.decodeFromString<List<LyricLine>>(lyricsJson) }.getOrDefault(emptyList())
        val resolvedIsLocal = isLocal == 1L ||
            id.startsWith("ms_") || id.startsWith("local_") ||
            sourceUrl.startsWith("content://") || sourceUrl.startsWith("file://")
        return MediaTrack(
            id = id,
            sourceUrl = sourceUrl,
            title = title,
            artist = artist,
            album = album,
            durationSeconds = durationSeconds.toInt(),
            thumbnailUrl = thumbnailUrl,
            kind = if (kind == MediaKind.VIDEO.name) MediaKind.VIDEO else MediaKind.AUDIO,
            codecLabel = codecLabel,
            viewCountLabel = viewCountLabel,
            mood = mood,
            ambientColors = AmbientColors(dominantArgb, vibrantArgb, darkArgb),
            lyrics = parsedLyrics,
            isLocal = resolvedIsLocal,
            localFilePath = localFilePath ?: if (resolvedIsLocal) sourceUrl else null,
            isLiked = isLiked == 1L,
            isOfflineAvailable = isOfflineAvailable == 1L,
            offlineFilePath = offlineFilePath,
            needsMetadataHydration = needsMetadataHydration == 1L,
        )
    }

    private fun DownloadEntity.toModel(): DownloadTask = DownloadTask(
        id = id,
        trackId = trackId,
        title = title,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        formatLabel = formatLabel,
        isVideo = isVideo == 1L,
        expectedSizeLabel = expectedSizeLabel,
        progressPercent = progressPercent.toInt(),
        status = runCatching { DownloadStatus.valueOf(status) }.getOrDefault(DownloadStatus.QUEUED),
        storageDestination = runCatching { StorageDestination.valueOf(storageDestination) }.getOrDefault(StorageDestination.APP_INTERNAL),
        savedFilePath = savedFilePath,
        primaryUrl = primaryUrl,
        secondaryAudioUrl = secondaryAudioUrl,
    )

    private fun seedInitialDataIfNeeded() {
        val existingPlaylists = queries.selectAllPlaylists().executeAsList()
        if (existingPlaylists.isNotEmpty()) {
            // Migrate older broken livestream IDs and fix any legacy unflagged local rows
            val deprecatedLiveIds = setOf("jfKfPfyJRdk", "5qap5aO4i9A", "4xDzrJKXOOY")
            val existingTracks = queries.selectAllTracks().executeAsList()
            val needsLiveMigration = existingTracks.any { it.id in deprecatedLiveIds }
            val needsLocalFlagFix = existingTracks.any {
                it.isLocal == 0L && (
                    it.id.startsWith("ms_") || it.id.startsWith("local_") ||
                        it.sourceUrl.startsWith("content://") || it.sourceUrl.startsWith("file://")
                    )
            }
            if (needsLiveMigration || needsLocalFlagFix) {
                queries.transaction {
                    if (needsLiveMigration) {
                        SEEDED_TRACKS.forEach { upsertTrackInternal(it) }
                    }
                    if (needsLocalFlagFix) {
                        existingTracks.forEach { row ->
                            if (row.id.startsWith("ms_") || row.id.startsWith("local_") ||
                                row.sourceUrl.startsWith("content://") || row.sourceUrl.startsWith("file://")
                            ) {
                                upsertTrackInternal(row.toModel().copy(isLocal = true, localFilePath = row.localFilePath ?: row.sourceUrl))
                            }
                        }
                    }
                }
            }
            return
        }

        val now = System.currentTimeMillis()
        queries.transaction {
            queries.upsertSettings(json.encodeToString(CraftSettings()))
            SEEDED_TRACKS.forEach { upsertTrackInternal(it) }

            queries.upsertPlaylist(LIKED_PLAYLIST_ID, "Liked Songs", "Local Favorites", 1L, now)
            listOf("aqz-KE-bpKQ", "M7lc1UVf-VE", "kJQP7kiw5Fk").forEachIndexed { idx, id ->
                queries.insertPlaylistRef(LIKED_PLAYLIST_ID, id, idx.toLong())
            }

            queries.upsertPlaylist("pl_night_drive", "Night Drive Mix", "Custom Playlist", 0L, now - 10_000)
            listOf("kJQP7kiw5Fk", "JGwWNGJdvx8", "aqz-KE-bpKQ").forEachIndexed { idx, id ->
                queries.insertPlaylistRef("pl_night_drive", id, idx.toLong())
            }

            queries.upsertPlaylist("pl_deep_focus", "Chill & Visual Sets", "Custom Playlist", 0L, now - 20_000)
            listOf("M7lc1UVf-VE", "dQw4w9WgXcQ", "EngW7tLk6R8").forEachIndexed { idx, id ->
                queries.insertPlaylistRef("pl_deep_focus", id, idx.toLong())
            }

            listOf("Chill Acoustic", "Big Buck Bunny 4K", "Arijit Singh Songs", "Indie Focus").forEachIndexed { idx, q ->
                queries.upsertSearchHistory(q, now - idx * 5_000L)
            }
        }
    }

    companion object {
        const val LIKED_PLAYLIST_ID = "pl_liked"

        val SEEDED_TRACKS = listOf(
            MediaTrack(
                id = "aqz-KE-bpKQ",
                sourceUrl = "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
                title = "Big Buck Bunny — 60fps Showcase",
                artist = "Blender Studio",
                album = "Open Cinema",
                durationSeconds = 262,
                thumbnailUrl = "https://i.ytimg.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
                kind = MediaKind.VIDEO,
                codecLabel = "VP9 1080p",
                viewCountLabel = "14M views",
                mood = "Energize",
                ambientColors = AmbientColors(0xFF10B981, 0xFF6EE7B7, 0xFF04291B),
                lyrics = listOf(
                    LyricLine(0, "Morning sunlight breaks across the emerald meadow"),
                    LyricLine(42, "Birds awaken as the breezy forest stirs"),
                    LyricLine(90, "Open-source animation rendered crystal clear"),
                    LyricLine(150, "Rolling through green valleys in high-efficiency VP9"),
                ),
                isLiked = true,
            ),
            MediaTrack(
                id = "M7lc1UVf-VE",
                sourceUrl = "https://www.youtube.com/watch?v=M7lc1UVf-VE",
                title = "Acoustic Horizon Session",
                artist = "Studio Craft",
                album = "Warm Sessions",
                durationSeconds = 196,
                thumbnailUrl = "https://i.ytimg.com/vi/M7lc1UVf-VE/hqdefault.jpg",
                kind = MediaKind.AUDIO,
                codecLabel = "OPUS 128k",
                viewCountLabel = "890K streams",
                mood = "Chill",
                ambientColors = AmbientColors(0xFFF59E0B, 0xFFFCD34D, 0xFF451A03),
                lyrics = listOf(
                    LyricLine(0, "Golden strings ringing through a quiet wooden studio"),
                    LyricLine(38, "Fingers brushing warm amber melodies"),
                    LyricLine(84, "Coffee cooling slowly on the mixing desk"),
                ),
                isLiked = true,
            ),
            MediaTrack(
                id = "kJQP7kiw5Fk",
                sourceUrl = "https://www.youtube.com/watch?v=kJQP7kiw5Fk",
                title = "Despacito — Acoustic Visual Mix",
                artist = "Luis Fonsi",
                album = "VIDA",
                durationSeconds = 281,
                thumbnailUrl = "https://i.ytimg.com/vi/kJQP7kiw5Fk/hqdefault.jpg",
                kind = MediaKind.VIDEO,
                codecLabel = "MP4 720p",
                viewCountLabel = "8.5B views",
                mood = "Commute",
                ambientColors = AmbientColors(0xFFEF4444, 0xFFFCA5A5, 0xFF450A0A),
                lyrics = listOf(
                    LyricLine(0, "Warm coastal breeze lifting every acoustic chord"),
                    LyricLine(36, "Slow island rhythm echoing along the bay"),
                    LyricLine(84, "Sunlight fading over vibrant lantern streets"),
                ),
                isLiked = true,
            ),
            MediaTrack(
                id = "JGwWNGJdvx8",
                sourceUrl = "https://www.youtube.com/watch?v=JGwWNGJdvx8",
                title = "Shape of You — Studio Session",
                artist = "Ed Sheeran",
                album = "Divide",
                durationSeconds = 263,
                thumbnailUrl = "https://i.ytimg.com/vi/JGwWNGJdvx8/hqdefault.jpg",
                kind = MediaKind.AUDIO,
                codecLabel = "OPUS 160k",
                viewCountLabel = "6.3B streams",
                mood = "Workout",
                ambientColors = AmbientColors(0xFF3B82F6, 0xFF93C5FD, 0xFF081938),
                lyrics = listOf(
                    LyricLine(0, "Crisp percussion groove locking in the tempo"),
                    LyricLine(40, "Marimba plucks dancing beneath cobalt stage lights"),
                    LyricLine(92, "Late evening melody carrying through the night"),
                ),
            ),
            MediaTrack(
                id = "dQw4w9WgXcQ",
                sourceUrl = "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
                title = "Never Gonna Give You Up",
                artist = "Rick Astley",
                album = "Whenever You Need Somebody",
                durationSeconds = 213,
                thumbnailUrl = "https://i.ytimg.com/vi/dQw4w9WgXcQ/hqdefault.jpg",
                kind = MediaKind.VIDEO,
                codecLabel = "VP9 1080p",
                viewCountLabel = "1.6B views",
                mood = "Energize",
                ambientColors = AmbientColors(0xFF818CF8, 0xFFC7D2FE, 0xFF1E1B4B),
                lyrics = listOf(
                    LyricLine(0, "Classic analog synth brass ringing crystal bright"),
                    LyricLine(35, "Stepping into rhythm with the eighties bassline"),
                    LyricLine(76, "Clean lossless chorus lifting up the room"),
                ),
            ),
            MediaTrack(
                id = "EngW7tLk6R8",
                sourceUrl = "https://www.youtube.com/watch?v=EngW7tLk6R8",
                title = "Velocity Demo — Commute Beats",
                artist = "Transit Sound",
                album = "Motion Mix",
                durationSeconds = 205,
                thumbnailUrl = "https://i.ytimg.com/vi/EngW7tLk6R8/hqdefault.jpg",
                kind = MediaKind.VIDEO,
                codecLabel = "MP4 720p",
                viewCountLabel = "1.1M views",
                mood = "Focus",
                ambientColors = AmbientColors(0xFFF43F5E, 0xFFFB923C, 0xFF3B0717),
                lyrics = listOf(
                    LyricLine(0, "Subway doors closing to a crisp bassline groove"),
                    LyricLine(36, "Keeping tempo while the city blurs past glass"),
                ),
            ),
        )
    }
}
