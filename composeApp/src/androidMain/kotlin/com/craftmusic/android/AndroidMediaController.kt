package com.craftmusic.android

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.craftmusic.app.CraftPlaybackService
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.core.model.VideoAspectMode
import com.craftmusic.platform.PlatformMediaController
import com.craftmusic.platform.PlaybackEngineState
import com.google.common.util.concurrent.MoreExecutors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AndroidMediaController(
    private val context: Context,
) : PlatformMediaController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackEngineState())
    override val state: StateFlow<PlaybackEngineState> = _state.asStateFlow()

    private var controller: MediaController? = null
    private var pendingCommand: (() -> Unit)? = null
    private var tickerJob: Job? = null

    private var lastTrack: MediaTrack? = null
    private var lastFallbackUrl: String? = null
    private var lastMode: PlaybackMode = PlaybackMode.AUDIO
    private var fallbackAttempted: Boolean = false

    init {
        val sessionToken = SessionToken(
            context,
            ComponentName(context, CraftPlaybackService::class.java),
        )
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        future.addListener(
            {
                runCatching {
                    val ctrl = future.get()
                    controller = ctrl
                    attachListener(ctrl)
                    pendingCommand?.invoke()
                    pendingCommand = null
                }
            },
            MoreExecutors.directExecutor(),
        )
    }

    private fun attachListener(ctrl: MediaController) {
        ctrl.addListener(
            object : Player.Listener {
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    val posMs = ctrl.currentPosition.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            isPlaying = isPlaying,
                            isBuffering = ctrl.playbackState == Player.STATE_BUFFERING,
                            positionMs = posMs,
                            positionSeconds = (posMs / 1000L).toInt(),
                        )
                    }
                    if (isPlaying) startTicker()
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    val durSec = (ctrl.duration.coerceAtLeast(0L) / 1000L).toInt()
                    val posMs = ctrl.currentPosition.coerceAtLeast(0L)
                    _state.update {
                        it.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            positionMs = posMs,
                            positionSeconds = (posMs / 1000L).toInt(),
                            durationSeconds = if (durSec > 0) durSec else it.durationSeconds,
                        )
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    val fb = lastFallbackUrl
                    val track = lastTrack
                    if (!fallbackAttempted && !fb.isNullOrBlank() && track != null) {
                        fallbackAttempted = true
                        val resumeMs = ctrl.currentPosition.coerceAtLeast(_state.value.positionMs)
                        dispatchPlay(
                            track = track,
                            uriString = fb,
                            pairedAudioUrl = null,
                            mode = lastMode,
                            sourceLabel = "InnerTube Fallback",
                            startPositionMs = resumeMs,
                            fallbackStreamUrl = null,
                        )
                    } else {
                        _state.update {
                            it.copy(
                                isPlaying = false,
                                isBuffering = false,
                                errorMessage = "Playback failed (${error.errorCodeName}) — try Audio mode or switch Source",
                            )
                        }
                    }
                }
            },
        )
    }

    private fun withController(action: (MediaController) -> Unit) {
        val c = controller
        if (c != null) {
            action(c)
        } else {
            pendingCommand = { controller?.let(action) }
        }
    }

    override fun currentPositionMs(): Long {
        val ctrlPos = runCatching { controller?.currentPosition ?: -1L }.getOrDefault(-1L)
        return if (ctrlPos >= 0L) ctrlPos else _state.value.positionMs
    }

    override fun playStream(
        track: MediaTrack,
        streamUrl: String,
        pairedAudioUrl: String?,
        mode: PlaybackMode,
        startPositionMs: Long,
        fallbackStreamUrl: String?,
    ) {
        fallbackAttempted = false
        dispatchPlay(
            track = track,
            uriString = streamUrl,
            pairedAudioUrl = pairedAudioUrl,
            mode = mode,
            sourceLabel = "InnerTube Stream",
            startPositionMs = startPositionMs,
            fallbackStreamUrl = fallbackStreamUrl,
        )
    }

    override fun playLocalOrOffline(
        track: MediaTrack,
        filePath: String,
        mode: PlaybackMode,
        startPositionMs: Long,
    ) {
        fallbackAttempted = false
        val uri = if (filePath.startsWith("content://") || filePath.startsWith("file://")) {
            filePath
        } else {
            "file://$filePath"
        }
        dispatchPlay(
            track = track,
            uriString = uri,
            pairedAudioUrl = null,
            mode = mode,
            sourceLabel = if (track.isLocal) "Local Media" else "Offline Saved",
            startPositionMs = startPositionMs,
            fallbackStreamUrl = null,
        )
    }

    private fun dispatchPlay(
        track: MediaTrack,
        uriString: String,
        pairedAudioUrl: String?,
        mode: PlaybackMode,
        sourceLabel: String,
        startPositionMs: Long,
        fallbackStreamUrl: String?,
    ) {
        lastTrack = track
        lastMode = mode
        lastFallbackUrl = fallbackStreamUrl

        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        _state.update {
            it.copy(
                isPlaying = true,
                isBuffering = uriString.startsWith("http"),
                positionMs = safeStartMs,
                positionSeconds = (safeStartMs / 1000L).toInt(),
                durationSeconds = track.durationSeconds.coerceAtLeast(18),
                playbackMode = mode,
                activeSourceDescription = sourceLabel,
                errorMessage = null,
                hasActiveVideoSurface = mode == PlaybackMode.VIDEO,
            )
        }

        val extras = Bundle().apply {
            if (!pairedAudioUrl.isNullOrBlank()) {
                putString(EXTRA_PAIRED_AUDIO_URL, pairedAudioUrl)
            }
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .apply {
                if (track.thumbnailUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(track.thumbnailUrl))
                }
            }
            .setExtras(extras)
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uriString)
            .setMediaMetadata(metadata)
            .build()

        withController { ctrl ->
            ctrl.setMediaItem(mediaItem, safeStartMs)
            ctrl.setPlaybackSpeed(_state.value.playbackSpeed)
            ctrl.prepare()
            ctrl.playWhenReady = true
            ctrl.play()
        }
        startTicker()
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(250L)
                val ctrl = controller ?: continue
                val posMs = ctrl.currentPosition.coerceAtLeast(0L)
                val durSec = (ctrl.duration.coerceAtLeast(0L) / 1000L).toInt()
                _state.update {
                    it.copy(
                        positionMs = posMs,
                        positionSeconds = (posMs / 1000L).toInt(),
                        durationSeconds = if (durSec > 0) durSec else it.durationSeconds,
                        isPlaying = ctrl.isPlaying,
                        isBuffering = ctrl.playbackState == Player.STATE_BUFFERING,
                    )
                }
            }
        }
    }

    override fun pause() {
        controller?.pause()
        _state.update { it.copy(isPlaying = false) }
    }

    override fun resume() {
        controller?.play()
        _state.update { it.copy(isPlaying = true) }
    }

    override fun seekTo(seconds: Int) {
        val dur = _state.value.durationSeconds.coerceAtLeast(1)
        val clamped = seconds.coerceIn(0, dur)
        val ms = clamped * 1000L
        controller?.seekTo(ms)
        _state.update { it.copy(positionSeconds = clamped, positionMs = ms) }
    }

    override fun switchPlaybackMode(mode: PlaybackMode) {
        _state.update {
            it.copy(
                playbackMode = mode,
                hasActiveVideoSurface = mode == PlaybackMode.VIDEO,
            )
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        controller?.setPlaybackSpeed(clamped)
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    override fun setVideoAspectMode(mode: com.craftmusic.core.model.VideoAspectMode) {
        _state.update { it.copy(aspectMode = mode) }
    }

    override fun stop() {
        tickerJob?.cancel()
        controller?.stop()
        _state.update { it.copy(isPlaying = false, isBuffering = false, positionSeconds = 0, positionMs = 0L, errorMessage = null) }
    }

    override fun release() {
        tickerJob?.cancel()
        controller?.release()
        controller = null
        scope.cancel()
    }

    @Composable
    fun AndroidVideoSurfaceView(
        isVideoMode: Boolean,
        modifier: Modifier = Modifier,
    ) {
        if (!isVideoMode) return
        val engineState = state.collectAsState()
        val resizeModeInt = when (engineState.value.aspectMode) {
            com.craftmusic.core.model.VideoAspectMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
            com.craftmusic.core.model.VideoAspectMode.FILL -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            com.craftmusic.core.model.VideoAspectMode.ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        }
        AndroidView(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(16.dp)),
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    resizeMode = resizeModeInt
                    keepScreenOn = true
                    player = controller
                }
            },
            update = { view ->
                if (view.player !== controller) {
                    view.player = controller
                }
                if (view.resizeMode != resizeModeInt) {
                    view.resizeMode = resizeModeInt
                }
            },
            onRelease = { view ->
                view.player = null
            },
        )
    }

    companion object {
        const val EXTRA_PAIRED_AUDIO_URL = "craft_paired_audio_url"
    }
}
