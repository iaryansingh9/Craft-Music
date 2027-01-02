package com.craftmusic.app

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.drm.DrmSessionManagerProvider
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.craftmusic.android.AndroidMediaController
import com.craftmusic.data.extractor.OkHttpNewPipeDownloader
import okhttp3.Interceptor
import java.io.File

@OptIn(UnstableApi::class)
class CraftPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var mediaCache: SimpleCache? = null

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        // Match InnerTube client parameter to appropriate User-Agent so CDN never returns HTTP 403
        val headerInterceptor = Interceptor { chain ->
            val req = chain.request()
            val targetUa = OkHttpNewPipeDownloader.streamUserAgentForUrl(req.url.toString())
            val updated = req.newBuilder()
                .header("User-Agent", targetUa)
                .build()
            chain.proceed(updated)
        }

        val streamingClient = OkHttpNewPipeDownloader.sharedOkHttpClient.newBuilder()
            .addInterceptor(headerInterceptor)
            .build()

        val httpFactory = OkHttpDataSource.Factory(streamingClient)
        val upstreamFactory = DefaultDataSource.Factory(this, httpFactory)

        // 150 MB persistent disk cache for instant repeat plays & fast scrubbing
        val cacheDir = File(cacheDir, "craft_media_cache")
        val dataSourceFactory = runCatching {
            val cache = SimpleCache(
                cacheDir,
                LeastRecentlyUsedCacheEvictor(150L * 1024L * 1024L),
                StandaloneDatabaseProvider(this),
            )
            mediaCache = cache
            CacheDataSource.Factory()
                .setCache(cache)
                .setUpstreamDataSourceFactory(upstreamFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        }.getOrElse { upstreamFactory }

        val delegateFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(dataSourceFactory)
        val mergingFactory = MergingAwareMediaSourceFactory(delegateFactory)

        // Ultra-responsive buffer thresholds so cached and pre-fetched tracks start immediately
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 48_000, 180, 600)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val player = ExoPlayer.Builder(this, mergingFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(pendingActivity)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == Player.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        runCatching { mediaCache?.release() }
        mediaCache = null
        super.onDestroy()
    }

    private class MergingAwareMediaSourceFactory(
        private val delegate: DefaultMediaSourceFactory,
    ) : MediaSource.Factory {
        override fun setDrmSessionManagerProvider(
            drmSessionManagerProvider: DrmSessionManagerProvider,
        ): MediaSource.Factory {
            delegate.setDrmSessionManagerProvider(drmSessionManagerProvider)
            return this
        }

        override fun setLoadErrorHandlingPolicy(
            loadErrorHandlingPolicy: LoadErrorHandlingPolicy,
        ): MediaSource.Factory {
            delegate.setLoadErrorHandlingPolicy(loadErrorHandlingPolicy)
            return this
        }

        override fun getSupportedTypes(): IntArray = delegate.supportedTypes

        override fun createMediaSource(mediaItem: MediaItem): MediaSource {
            val primary = delegate.createMediaSource(mediaItem)
            val pairedAudioUrl = mediaItem.mediaMetadata.extras
                ?.getString(AndroidMediaController.EXTRA_PAIRED_AUDIO_URL)
            return if (!pairedAudioUrl.isNullOrBlank()) {
                MergingMediaSource(
                    true,
                    true,
                    primary,
                    delegate.createMediaSource(MediaItem.fromUri(pairedAudioUrl)),
                )
            } else {
                primary
            }
        }
    }
}
