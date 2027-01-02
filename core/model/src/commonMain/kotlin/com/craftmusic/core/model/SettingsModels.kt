package com.craftmusic.core.model

import kotlinx.serialization.Serializable

@Serializable
enum class CraftThemeId(
    val displayName: String,
    val description: String,
) {
    AURORA_DARK("Aurora Dark", "Midnight navy + indigo sky"),
    AURORA_LIGHT("Aurora Light", "Luminous sky + crisp slate"),
    PURE_NATIVE_BLACK("Pure Native Black", "True #000000 AMOLED pitch black"),
    MINIMAL_GRAY("Minimal Gray", "Monochrome graphite slate"),
    SOFT_FOREST_GREEN("Soft Forest Green", "Calm muted sage & pine"),
    WARM_PAPER("Warm Paper", "Cream paper & terracotta"),
}

@Serializable
enum class SurfaceStyle(val label: String) {
    LIQUID_BLUR("Liquid Blur"),
    SOLID_MATTE("Solid Matte"),
}

@Serializable
enum class PlayerLayoutStyle(
    val displayName: String,
    val badge: String,
    val description: String,
) {
    YT_CLEAN(
        "Minimal Clean",
        "Default: Normal",
        "Minimal top bar (Audio/Video + Dock), swipe-down minimize, clean square art & bottom LYRICS sheet.",
    ),
    AMBIENT_GLASS_DOCK(
        "Ambient Glass Dock",
        "Default: Desk Dock",
        "Pure #000000 OLED glow, large rounded art/video split, translucent controls & live clock/lyrics.",
    ),
    SPLIT_FADE(
        "Edge-Fade Split",
        "Split Fade",
        "Full-bleed left artwork fading seamlessly into dark minimalist controls + Up Next pill.",
    ),
    NEBULA_HERO(
        "Nebula Fullscreen Hero",
        "Hero Stage",
        "Edge-to-edge hero art vignette with floating right-rail pills & 3 chunky transport pads.",
    ),
}

@Serializable
enum class StreamingSource(
    val displayName: String,
    val description: String,
) {
    INNERTUBE("InnerTube", "ANDROID_MUSIC & WEB_REMIX engine with Radio queue & Media3 cache"),
    MYSTIFY("Mystify", "Keyless 320kbps CDN & Mix Queue discovery engine"),
}

@Serializable
enum class VideoAspectMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    ZOOM("Zoom"),
}

@Serializable
enum class WaveProgressStyle(
    val displayName: String,
    val shortName: String,
    val badge: String,
    val description: String,
) {
    M3_WAVY(
        "M3 Expressive Wave",
        "M3 Wave",
        "Default: Normal",
        "Flowing sine wave when playing that calms flat on pause + vertical pill thumb.",
    ),
    DUAL_SILK_HELIX(
        "Dual Silk Helix",
        "Silk Helix",
        "New Harmonic Braid",
        "Two intertwined liquid glow ribbons weaving cleanly across the timeline.",
    ),
    GLASS_PILL(
        "Apple Glass Pill Glow",
        "Glass Pill",
        "Spatial Pill",
        "Sleek frosted capsule bar with ambient inner glow and zero knob clutter.",
    ),
    ELASTIC_BEAM(
        "Elastic Sonic Beam",
        "Elastic Beam",
        "Spatial Pulse",
        "Crisp laser rail that arches smoothly into a glowing swell around the playhead.",
    ),
    COMET_RIBBON(
        "Aurora Comet Ribbon",
        "Comet Ribbon",
        "Default: Desk Dock",
        "Dual-harmonic tapered ribbon wave with luminous comet head matched to artwork.",
    ),
}

@Serializable
enum class StorageDestination(val label: String) {
    APP_INTERNAL("App Internal Storage"),
    PUBLIC_FOLDER("Public Media Folders"),
}

@Serializable
enum class PreferredAudioCodec(val label: String) {
    OPUS("Opus (.opus/.webm)"),
    M4A("M4A / AAC (.m4a)"),
}

@Serializable
enum class PreferredVideoCodec(val label: String) {
    AV1_VP9("AV1 / VP9 (.webm)"),
    MP4_H264("MP4 H.264 (.mp4)"),
}

@Serializable
data class CraftSettings(
    val themeId: CraftThemeId = CraftThemeId.AURORA_DARK,
    val surfaceStyle: SurfaceStyle = SurfaceStyle.LIQUID_BLUR,
    val blurIntensityPercent: Int = 65,
    val normalLayout: PlayerLayoutStyle = PlayerLayoutStyle.YT_CLEAN,
    val dockLayout: PlayerLayoutStyle = PlayerLayoutStyle.AMBIENT_GLASS_DOCK,
    val normalWaveStyle: WaveProgressStyle = WaveProgressStyle.M3_WAVY,
    val dockWaveStyle: WaveProgressStyle = WaveProgressStyle.COMET_RIBBON,
    val streamingSource: StreamingSource = StreamingSource.INNERTUBE,
    val storageDestination: StorageDestination = StorageDestination.APP_INTERNAL,
    val preferredAudioCodec: PreferredAudioCodec = PreferredAudioCodec.OPUS,
    val preferredVideoCodec: PreferredVideoCodec = PreferredVideoCodec.AV1_VP9,
    val wakeLockInDock: Boolean = true,
    val offlineOnlyMode: Boolean = false,
)
