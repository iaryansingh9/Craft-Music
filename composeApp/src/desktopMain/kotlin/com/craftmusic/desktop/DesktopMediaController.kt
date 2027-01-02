package com.craftmusic.desktop

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.awt.SwingPanel
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.MediaTrack
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.platform.PlatformMediaController
import com.craftmusic.platform.PlaybackEngineState
import com.craftmusic.ui.components.CraftArtwork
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
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import java.awt.Canvas as AwtCanvas
import java.io.File
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.Clip

class DesktopMediaController : PlatformMediaController {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(PlaybackEngineState())
    override val state: StateFlow<PlaybackEngineState> = _state.asStateFlow()

    private var factory: MediaPlayerFactory? = null
    private var vlcPlayer: EmbeddedMediaPlayer? = null
    private var vlcAvailable: Boolean = false
    private var attachedCanvas: AwtCanvas? = null

    private var wavClip: Clip? = null
    private var tickerJob: Job? = null
    private var currentStreamUrl: String = ""
    private var currentPairedAudioUrl: String? = null
    private var activeTrack: MediaTrack? = null

    init {
        tryInitializeVlc()
    }

    private fun tryInitializeVlc() {
        runCatching {
            val found = NativeDiscovery().discover()
            if (found) {
                val fac = MediaPlayerFactory("--no-video-title-show", "--quiet")
                val player = fac.mediaPlayers().newEmbeddedMediaPlayer()
                player.events().addMediaPlayerEventListener(
                    object : MediaPlayerEventAdapter() {
                        override fun playing(mediaPlayer: MediaPlayer) {
                            _state.update { it.copy(isPlaying = true, isBuffering = false, errorMessage = null) }
                        }

                        override fun paused(mediaPlayer: MediaPlayer) {
                            _state.update { it.copy(isPlaying = false, isBuffering = false) }
                        }

                        override fun stopped(mediaPlayer: MediaPlayer) {
                            _state.update { it.copy(isPlaying = false, isBuffering = false) }
                        }

                        override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
                            val clampedMs = newTime.coerceAtLeast(0L)
                            val sec = (clampedMs / 1000L).toInt()
                            _state.update { it.copy(positionSeconds = sec, positionMs = clampedMs) }
                        }

                        override fun lengthChanged(mediaPlayer: MediaPlayer, newLength: Long) {
                            val dur = (newLength / 1000L).toInt()
                            if (dur > 0) _state.update { it.copy(durationSeconds = dur) }
                        }

                        override fun error(mediaPlayer: MediaPlayer) {
                            _state.update { it.copy(isBuffering = false, errorMessage = "Stream error — using local engine fallback") }
                            startClockTicker()
                        }
                    },
                )
                factory = fac
                vlcPlayer = player
                vlcAvailable = true
            }
        }
    }

    val isNativeVlcAvailable: Boolean get() = vlcAvailable

    fun attachVideoCanvas(canvas: AwtCanvas?) {
        attachedCanvas = canvas
        val fac = factory ?: return
        val player = vlcPlayer ?: return
        if (canvas != null) {
            runCatching {
                player.videoSurface().set(fac.videoSurfaces().newVideoSurface(canvas))
            }
        }
    }

    override fun currentPositionMs(): Long = _state.value.positionMs

    override fun playStream(
        track: MediaTrack,
        streamUrl: String,
        pairedAudioUrl: String?,
        mode: PlaybackMode,
        startPositionMs: Long,
        fallbackStreamUrl: String?,
    ) {
        activeTrack = track
        currentStreamUrl = streamUrl
        currentPairedAudioUrl = pairedAudioUrl
        stopNonVlcAudio()
        tickerJob?.cancel()

        val prevSpeed = _state.value.playbackSpeed
        val prevAspect = _state.value.aspectMode
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        val safeStartSec = (safeStartMs / 1000L).toInt()
        _state.value = PlaybackEngineState(
            isPlaying = true,
            isBuffering = streamUrl.startsWith("http"),
            positionSeconds = safeStartSec,
            positionMs = safeStartMs,
            durationSeconds = track.durationSeconds.coerceAtLeast(180),
            playbackMode = mode,
            activeSourceDescription = if (streamUrl.startsWith("http")) "InnerTube Stream" else "Offline",
            hasActiveVideoSurface = vlcAvailable && mode == PlaybackMode.VIDEO,
            playbackSpeed = prevSpeed,
            aspectMode = prevAspect,
        )

        val player = vlcPlayer
        if (player != null && streamUrl.isNotBlank()) {
            val startOpt = if (safeStartSec > 0) ":start-time=$safeStartSec" else null
            val ok = runCatching {
                when {
                    !pairedAudioUrl.isNullOrBlank() && startOpt != null ->
                        player.media().play(streamUrl, ":input-slave=$pairedAudioUrl", startOpt)
                    !pairedAudioUrl.isNullOrBlank() ->
                        player.media().play(streamUrl, ":input-slave=$pairedAudioUrl")
                    startOpt != null ->
                        player.media().play(streamUrl, startOpt)
                    else ->
                        player.media().play(streamUrl)
                }
            }.isSuccess
            if (ok) {
                runCatching { player.controls().setRate(prevSpeed) }
                startClockTicker()
                return
            }
        }

        // Local WAV or software ticker fallback (zero-crash guaranteed on headless machines)
        tryPlayLocalWavIfFile(streamUrl)
        _state.update { it.copy(isBuffering = false) }
        startClockTicker()
    }

    override fun playLocalOrOffline(
        track: MediaTrack,
        filePath: String,
        mode: PlaybackMode,
        startPositionMs: Long,
    ) {
        activeTrack = track
        currentStreamUrl = filePath
        currentPairedAudioUrl = null
        stopNonVlcAudio()
        tickerJob?.cancel()

        val prevSpeed = _state.value.playbackSpeed
        val prevAspect = _state.value.aspectMode
        val safeStartMs = startPositionMs.coerceAtLeast(0L)
        val safeStartSec = (safeStartMs / 1000L).toInt()
        _state.value = PlaybackEngineState(
            isPlaying = true,
            isBuffering = false,
            positionSeconds = safeStartSec,
            positionMs = safeStartMs,
            durationSeconds = track.durationSeconds.coerceAtLeast(18),
            playbackMode = mode,
            activeSourceDescription = if (track.isLocal) "Local Device File" else "Offline Saved",
            hasActiveVideoSurface = vlcAvailable && mode == PlaybackMode.VIDEO,
            playbackSpeed = prevSpeed,
            aspectMode = prevAspect,
        )

        val player = vlcPlayer
        if (player != null && filePath.isNotBlank() && File(filePath).exists()) {
            val ok = runCatching {
                if (safeStartSec > 0) player.media().play(filePath, ":start-time=$safeStartSec")
                else player.media().play(filePath)
            }.isSuccess
            if (ok) {
                startClockTicker()
                return
            }
        }

        tryPlayLocalWavIfFile(filePath)
        startClockTicker()
    }

    private fun tryPlayLocalWavIfFile(path: String) {
        val file = File(path)
        if (!file.exists() || !file.name.endsWith(".wav", ignoreCase = true)) return
        runCatching {
            AudioSystem.getAudioInputStream(file).use { stream ->
                val clip = AudioSystem.getClip()
                clip.open(stream)
                clip.loop(Clip.LOOP_CONTINUOUSLY)
                clip.start()
                wavClip = clip
            }
        }
    }

    private fun stopNonVlcAudio() {
        runCatching {
            wavClip?.stop()
            wavClip?.close()
        }
        wavClip = null
    }

    private fun startClockTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                delay(1000L)
                _state.update { st ->
                    if (!st.isPlaying) {
                        st
                    } else {
                        val vlcTime = runCatching {
                            vlcPlayer?.status()?.time()?.let { (it / 1000L).toInt() }
                        }.getOrNull()
                        val nextPos = if (vlcTime != null && vlcTime > 0) {
                            vlcTime
                        } else {
                            (st.positionSeconds + 1).let { p ->
                                if (st.durationSeconds > 0 && p > st.durationSeconds) 0 else p
                            }
                        }
                        st.copy(positionSeconds = nextPos, isBuffering = false)
                    }
                }
            }
        }
    }

    override fun pause() {
        runCatching { vlcPlayer?.controls()?.setPause(true) }
        runCatching { wavClip?.stop() }
        _state.update { it.copy(isPlaying = false, isBuffering = false) }
    }

    override fun resume() {
        runCatching { vlcPlayer?.controls()?.setPause(false) }
        runCatching { wavClip?.start() }
        _state.update { it.copy(isPlaying = true) }
        if (tickerJob?.isActive != true) {
            startClockTicker()
        }
    }

    override fun seekTo(seconds: Int) {
        val dur = _state.value.durationSeconds.coerceAtLeast(1)
        val clamped = seconds.coerceIn(0, dur)
        val ms = clamped * 1000L
        runCatching { vlcPlayer?.controls()?.setTime(ms) }
        _state.update { it.copy(positionSeconds = clamped, positionMs = ms) }
    }

    override fun switchPlaybackMode(mode: PlaybackMode) {
        _state.update {
            it.copy(
                playbackMode = mode,
                hasActiveVideoSurface = vlcAvailable && mode == PlaybackMode.VIDEO,
            )
        }
    }

    override fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        runCatching { vlcPlayer?.controls()?.setRate(clamped) }
        _state.update { it.copy(playbackSpeed = clamped) }
    }

    override fun setVideoAspectMode(mode: com.craftmusic.core.model.VideoAspectMode) {
        _state.update { it.copy(aspectMode = mode) }
        runCatching {
            when (mode) {
                com.craftmusic.core.model.VideoAspectMode.FIT -> {
                    vlcPlayer?.video()?.setAspectRatio(null)
                    vlcPlayer?.video()?.setScale(0f)
                }
                com.craftmusic.core.model.VideoAspectMode.FILL -> {
                    vlcPlayer?.video()?.setAspectRatio("16:9")
                    vlcPlayer?.video()?.setScale(0f)
                }
                com.craftmusic.core.model.VideoAspectMode.ZOOM -> {
                    vlcPlayer?.video()?.setAspectRatio(null)
                    vlcPlayer?.video()?.setScale(1.35f)
                }
            }
        }
    }

    override fun stop() {
        tickerJob?.cancel()
        stopNonVlcAudio()
        runCatching { vlcPlayer?.controls()?.stop() }
        _state.update { it.copy(isPlaying = false, positionSeconds = 0, positionMs = 0L) }
    }

    override fun release() {
        stop()
        runCatching { vlcPlayer?.release() }
        runCatching { factory?.release() }
        vlcPlayer = null
        factory = null
        scope.cancel()
    }

    @Composable
    fun DesktopVideoSurfaceView(
        track: MediaTrack?,
        isVideoMode: Boolean,
        modifier: Modifier = Modifier,
    ) {
        if (!isVideoMode) return
        if (vlcAvailable) {
            val canvas = remember { AwtCanvas().apply { background = java.awt.Color.BLACK } }
            DisposableEffect(canvas) {
                attachVideoCanvas(canvas)
                onDispose { attachVideoCanvas(null) }
            }
            SwingPanel(
                factory = { canvas },
                modifier = modifier.clip(RoundedCornerShape(20.dp)),
            )
        } else {
            Box(
                modifier = modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black),
                contentAlignment = Alignment.Center,
            ) {
                CraftArtwork(
                    track = track,
                    modifier = Modifier.fillMaxSize(),
                    shape = RoundedCornerShape(20.dp),
                    showVideoBadge = false,
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.72f)),
                            ),
                        ),
                )
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp),
                ) {
                    Text(
                        text = "VIDEO STREAM STAGE",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        letterSpacing = 1.4.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "vlcj video renderer activates automatically when libVLC is installed",
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 11.5.sp,
                    )
                }
            }
        }
    }
}
