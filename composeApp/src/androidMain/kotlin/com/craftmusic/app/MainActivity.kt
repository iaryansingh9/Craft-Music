package com.craftmusic.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.craftmusic.android.AndroidPlatformHooks
import com.craftmusic.core.database.CraftLocalRepository
import com.craftmusic.core.model.AppScreen
import com.craftmusic.core.model.PlaybackMode
import com.craftmusic.data.extractor.NewPipeYouTubeExtractor
import com.craftmusic.platform.createCraftPlatformBundle
import com.craftmusic.ui.CraftMusicApp
import com.craftmusic.ui.CraftViewModel

class MainActivity : ComponentActivity() {

    private var viewModel: CraftViewModel? = null
    private var hooks: AndroidPlatformHooks? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        viewModel?.scanLocalMedia()
    }

    private val csvPickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        val content = uri?.let { u ->
            runCatching {
                contentResolver.openInputStream(u)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
        }
        hooks?.deliverPickedCsvContent(content)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val platformBundle = createCraftPlatformBundle(applicationContext)
        val androidHooks = platformBundle.systemHooks as? AndroidPlatformHooks
        hooks = androidHooks
        androidHooks?.attachActivity(this) {
            csvPickerLauncher.launch(arrayOf("text/*", "text/csv", "application/vnd.ms-excel"))
        }

        val extractor = NewPipeYouTubeExtractor()
        val repository = CraftLocalRepository(platformBundle.driverFactory)
        val vm = CraftViewModel(
            repository = repository,
            extractor = extractor,
            platform = platformBundle,
        )
        viewModel = vm

        requestMissingMediaPermissions()

        setContent {
            CraftMusicApp(
                viewModel = vm,
                platformBundle = platformBundle,
                isDesktop = false,
            )
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val st = viewModel?.uiState?.value ?: return
        if (st.playbackMode == PlaybackMode.VIDEO &&
            st.isPlaying &&
            (st.isVideoFullscreen || st.currentScreen == AppScreen.NOW_PLAYING || st.currentScreen == AppScreen.DESK_DOCK)
        ) {
            hooks?.enterPictureInPicture()
        }
    }

    private fun requestMissingMediaPermissions() {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.READ_MEDIA_AUDIO)
                add(Manifest.permission.READ_MEDIA_VIDEO)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.READ_EXTERNAL_STORAGE)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    override fun onDestroy() {
        hooks?.attachActivity(null) {}
        if (isFinishing) {
            viewModel?.close()
        }
        super.onDestroy()
    }
}
