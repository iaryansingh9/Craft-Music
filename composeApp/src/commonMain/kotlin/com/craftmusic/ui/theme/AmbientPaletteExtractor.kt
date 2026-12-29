package com.craftmusic.ui.theme

import androidx.compose.ui.graphics.Color
import com.craftmusic.core.model.AmbientColors
import com.craftmusic.core.model.MediaTrack
import kotlin.math.abs

/**
 * Resolves thumbnail-matched ambient lighting colors for any track.
 * On Android/Desktop, extracted Bitmap/BufferedImage palettes can be fed directly
 * into [AmbientColors]; deterministic fallback ensures vibrant matching hues even
 * before remote artwork finishes loading or for local files without cover tags.
 */
object AmbientPaletteExtractor {

    fun toComposeColors(ambient: AmbientColors): Triple<Color, Color, Color> = Triple(
        Color(ambient.dominantArgb),
        Color(ambient.vibrantArgb),
        Color(ambient.darkArgb),
    )

    fun extractForTrack(track: MediaTrack): AmbientColors {
        val current = track.ambientColors
        if (current.dominantArgb != 0L && current.vibrantArgb != 0L) {
            return current
        }
        val titleHint = "${track.title} ${track.artist} ${track.mood}".lowercase()
        return when {
            titleHint.contains("crimson") || titleHint.contains("midnight") || titleHint.contains("rock") || titleHint.contains("red") ->
                AmbientColors(0xFFE04848, 0xFFF28B50, 0xFF340C0C)
            titleHint.contains("forest") || titleHint.contains("pine") || titleHint.contains("emerald") || titleHint.contains("green") ->
                AmbientColors(0xFF3B9A6E, 0xFF8BE0B0, 0xFF0C2419)
            titleHint.contains("nebula") || titleHint.contains("violet") || titleHint.contains("dream") || titleHint.contains("velvet") ->
                AmbientColors(0xFF9E5CF7, 0xFFEA5C98, 0xFF1F0D36)
            titleHint.contains("amber") || titleHint.contains("paper") || titleHint.contains("acoustic") || titleHint.contains("warm") ->
                AmbientColors(0xFFD67D3E, 0xFFF6C26B, 0xFF2B180B)
            titleHint.contains("arctic") || titleHint.contains("teal") || titleHint.contains("cobalt") || titleHint.contains("cyber") ->
                AmbientColors(0xFF4F6DF5, 0xFF2ED3B7, 0xFF0A1432)
            else -> {
                val palettes = listOf(
                    AmbientColors(0xFFE04848, 0xFFF28B50, 0xFF340C0C),
                    AmbientColors(0xFF4F6DF5, 0xFF2ED3B7, 0xFF0A1432),
                    AmbientColors(0xFF9E5CF7, 0xFFEA5C98, 0xFF1F0D36),
                    AmbientColors(0xFF3B9A6E, 0xFF8BE0B0, 0xFF0C2419),
                    AmbientColors(0xFFD67D3E, 0xFFF6C26B, 0xFF2B180B),
                    AmbientColors(0xFF1FA2B8, 0xFF7BE8D8, 0xFF08222B),
                )
                palettes[abs(track.id.hashCode()) % palettes.size]
            }
        }
    }
}
