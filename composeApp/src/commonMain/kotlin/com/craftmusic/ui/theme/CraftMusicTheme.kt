package com.craftmusic.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.craftmusic.core.model.AmbientColors
import com.craftmusic.core.model.CraftThemeId
import com.craftmusic.core.model.SurfaceStyle

@Immutable
data class CraftPalette(
    val themeId: CraftThemeId,
    val isDark: Boolean,
    val bgPrimary: Color,
    val bgSecondary: Color,
    val bgElevated: Color,
    val cardGlassBase: Color,
    val cardSolidBase: Color,
    val accent: Color,
    val accentSoft: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val borderSubtle: Color,
    val badgeBg: Color,
    val danger: Color,
)

@Immutable
data class CraftSurfaceConfig(
    val surfaceStyle: SurfaceStyle = SurfaceStyle.LIQUID_BLUR,
    val blurPercent: Int = 65,
    val dynamicAmbient: Boolean = true,
    val ambientColors: AmbientColors = AmbientColors(0xFF4F6DF5, 0xFF2ED3B7, 0xFF0A1432),
)

val LocalCraftPalette = staticCompositionLocalOf { paletteFor(CraftThemeId.AURORA_DARK) }
val LocalCraftSurface = staticCompositionLocalOf { CraftSurfaceConfig() }

fun paletteFor(themeId: CraftThemeId): CraftPalette = when (themeId) {
    CraftThemeId.AURORA_DARK -> CraftPalette(
        themeId = themeId,
        isDark = true,
        bgPrimary = Color(0xFF070A12),
        bgSecondary = Color(0xFF0E1424),
        bgElevated = Color(0xFF151D33),
        cardGlassBase = Color(0xFF162038),
        cardSolidBase = Color(0xFF121829),
        accent = Color(0xFF60A5FA),
        accentSoft = Color(0x3360A5FA),
        textPrimary = Color(0xFFF8FAFC),
        textSecondary = Color(0xFFC2CEE0),
        textMuted = Color(0xFF7B8AA4),
        borderSubtle = Color(0x28FFFFFF),
        badgeBg = Color(0xFF1E2942),
        danger = Color(0xFFF87171),
    )

    CraftThemeId.AURORA_LIGHT -> CraftPalette(
        themeId = themeId,
        isDark = false,
        bgPrimary = Color(0xFFF2F6FC),
        bgSecondary = Color(0xFFE7EEF9),
        bgElevated = Color(0xFFFFFFFF),
        cardGlassBase = Color(0xFFFFFFFF),
        cardSolidBase = Color(0xFFFFFFFF),
        accent = Color(0xFF2563EB),
        accentSoft = Color(0x222563EB),
        textPrimary = Color(0xFF0F172A),
        textSecondary = Color(0xFF334155),
        textMuted = Color(0xFF64748B),
        borderSubtle = Color(0x1E0F172A),
        badgeBg = Color(0xFFE0E9F8),
        danger = Color(0xFFDC2626),
    )

    // Strict zero-bleed native #000000 AMOLED pitch black everywhere
    CraftThemeId.PURE_NATIVE_BLACK -> CraftPalette(
        themeId = themeId,
        isDark = true,
        bgPrimary = Color(0xFF000000),
        bgSecondary = Color(0xFF000000),
        bgElevated = Color(0xFF101012),
        cardGlassBase = Color(0xFF0C0C0E),
        cardSolidBase = Color(0xFF0F0F12),
        accent = Color(0xFFFFFFFF),
        accentSoft = Color(0x24FFFFFF),
        textPrimary = Color(0xFFFFFFFF),
        textSecondary = Color(0xFFC8C8C8),
        textMuted = Color(0xFF7E7E7E),
        borderSubtle = Color(0x18FFFFFF),
        badgeBg = Color(0xFF161618),
        danger = Color(0xFFFF6B6B),
    )

    CraftThemeId.MINIMAL_GRAY -> CraftPalette(
        themeId = themeId,
        isDark = true,
        bgPrimary = Color(0xFF181A1E),
        bgSecondary = Color(0xFF202329),
        bgElevated = Color(0xFF272B33),
        cardGlassBase = Color(0xFF262A32),
        cardSolidBase = Color(0xFF242830),
        accent = Color(0xFFD6DBE4),
        accentSoft = Color(0x26D6DBE4),
        textPrimary = Color(0xFFF3F4F6),
        textSecondary = Color(0xFFB5BCC7),
        textMuted = Color(0xFF818894),
        borderSubtle = Color(0x18FFFFFF),
        badgeBg = Color(0xFF2E333D),
        danger = Color(0xFFF87171),
    )

    CraftThemeId.SOFT_FOREST_GREEN -> CraftPalette(
        themeId = themeId,
        isDark = true,
        bgPrimary = Color(0xFF0D1712),
        bgSecondary = Color(0xFF13221B),
        bgElevated = Color(0xFF1A2D24),
        cardGlassBase = Color(0xFF182B22),
        cardSolidBase = Color(0xFF16271F),
        accent = Color(0xFF6EE7B7),
        accentSoft = Color(0x286EE7B7),
        textPrimary = Color(0xFFECFDF5),
        textSecondary = Color(0xFFB2D8C7),
        textMuted = Color(0xFF78A390),
        borderSubtle = Color(0x1CA7F3D0),
        badgeBg = Color(0xFF1D3529),
        danger = Color(0xFFFCA5A5),
    )

    CraftThemeId.WARM_PAPER -> CraftPalette(
        themeId = themeId,
        isDark = false,
        bgPrimary = Color(0xFFF6F1E7),
        bgSecondary = Color(0xFFEDE4D4),
        bgElevated = Color(0xFFFAF6EE),
        cardGlassBase = Color(0xFFFDFBF7),
        cardSolidBase = Color(0xFFFDF9F2),
        accent = Color(0xFFB45309),
        accentSoft = Color(0x24B45309),
        textPrimary = Color(0xFF29211B),
        textSecondary = Color(0xFF54473B),
        textMuted = Color(0xFF827364),
        borderSubtle = Color(0x1829211B),
        badgeBg = Color(0xFFE7DBC6),
        danger = Color(0xFFB91C1C),
    )
}

@Composable
fun CraftMusicTheme(
    themeId: CraftThemeId,
    surfaceStyle: SurfaceStyle,
    blurPercent: Int,
    dynamicAmbient: Boolean,
    ambientColors: AmbientColors,
    content: @Composable () -> Unit,
) {
    val palette = paletteFor(themeId)
    val surfaceCfg = CraftSurfaceConfig(
        surfaceStyle = surfaceStyle,
        blurPercent = blurPercent.coerceIn(0, 100),
        dynamicAmbient = dynamicAmbient,
        ambientColors = ambientColors,
    )

    val m3Scheme = if (palette.isDark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = if (palette.themeId == CraftThemeId.PURE_NATIVE_BLACK) Color.Black else palette.bgPrimary,
            secondary = palette.accent,
            background = palette.bgPrimary,
            surface = palette.bgSecondary,
            surfaceVariant = palette.bgElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = if (surfaceStyle == SurfaceStyle.SOLID_MATTE) Color.Transparent else palette.borderSubtle,
            error = palette.danger,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = Color.White,
            secondary = palette.accent,
            background = palette.bgPrimary,
            surface = palette.bgSecondary,
            surfaceVariant = palette.bgElevated,
            onBackground = palette.textPrimary,
            onSurface = palette.textPrimary,
            onSurfaceVariant = palette.textSecondary,
            outline = if (surfaceStyle == SurfaceStyle.SOLID_MATTE) Color.Transparent else palette.borderSubtle,
            error = palette.danger,
        )
    }

    val typography = Typography(
        headlineMedium = androidx.compose.ui.text.TextStyle(
            fontSize = 24.sp,
            lineHeight = 30.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
            color = palette.textPrimary,
        ),
        titleLarge = androidx.compose.ui.text.TextStyle(
            fontSize = 19.sp,
            lineHeight = 24.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = palette.textPrimary,
        ),
        titleMedium = androidx.compose.ui.text.TextStyle(
            fontSize = 15.sp,
            lineHeight = 20.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
            color = palette.textPrimary,
        ),
        bodyMedium = androidx.compose.ui.text.TextStyle(
            fontSize = 13.5.sp,
            lineHeight = 19.sp,
            color = palette.textSecondary,
        ),
        labelMedium = androidx.compose.ui.text.TextStyle(
            fontSize = 12.sp,
            lineHeight = 16.sp,
            fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
            color = palette.textSecondary,
        ),
    )

    CompositionLocalProvider(
        LocalCraftPalette provides palette,
        LocalCraftSurface provides surfaceCfg,
    ) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = typography,
            content = content,
        )
    }
}

/**
 * Thumbnail-matched ambient radial backdrop that blends softly atop whichever
 * color theme is active, staying ultra-clean on Pure Native Black when not on player screens.
 */
@Composable
fun AmbientLightingBackdrop(
    modifier: Modifier = Modifier,
    intensityMultiplier: Float = 1f,
) {
    val palette = LocalCraftPalette.current
    val surface = LocalCraftSurface.current

    val dominantTarget = Color(surface.ambientColors.dominantArgb)
    val vibrantTarget = Color(surface.ambientColors.vibrantArgb)
    val animDominant by animateColorAsState(dominantTarget, tween(700))
    val animVibrant by animateColorAsState(vibrantTarget, tween(700))

    val baseScale = when {
        !surface.dynamicAmbient -> 0f
        palette.themeId == CraftThemeId.PURE_NATIVE_BLACK -> 0.24f * intensityMultiplier
        palette.isDark -> 0.34f * intensityMultiplier
        else -> 0.18f * intensityMultiplier
    }

    Box(modifier = modifier.fillMaxSize().background(palette.bgPrimary)) {
        if (baseScale > 0.01f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animDominant.copy(alpha = baseScale.coerceIn(0f, 0.55f)),
                            animDominant.copy(alpha = (baseScale * 0.32f).coerceIn(0f, 0.22f)),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.24f, size.height * 0.22f),
                        radius = size.maxDimension * 0.72f,
                    ),
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animVibrant.copy(alpha = (baseScale * 0.72f).coerceIn(0f, 0.42f)),
                            animVibrant.copy(alpha = (baseScale * 0.20f).coerceIn(0f, 0.15f)),
                            Color.Transparent,
                        ),
                        center = Offset(size.width * 0.80f, size.height * 0.72f),
                        radius = size.maxDimension * 0.65f,
                    ),
                )
            }
        }
    }
}

@Composable
fun Modifier.craftChipBorder(
    shape: Shape,
    selected: Boolean = false,
): Modifier {
    val palette = LocalCraftPalette.current
    val surface = LocalCraftSurface.current
    return when {
        selected -> border(1.4.dp, palette.accent, shape)
        surface.surfaceStyle == SurfaceStyle.SOLID_MATTE -> this
        else -> border(0.75.dp, palette.borderSubtle.copy(alpha = 0.42f), shape)
    }
}

/**
 * Shared glass/matte card container driven by Surface Style (Liquid Blur vs Solid Matte)
 * and Blur Intensity Slider (0-100%, default 65%).
 */
@Composable
fun CraftSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    tintAccent: Color? = null,
    elevationDp: Dp = 0.dp,
    content: @Composable BoxScope.() -> Unit,
) {
    val palette = LocalCraftPalette.current
    val surface = LocalCraftSurface.current
    val isLiquid = surface.surfaceStyle == SurfaceStyle.LIQUID_BLUR
    val normalizedBlur = (surface.blurPercent / 100f).coerceIn(0f, 1f)

    val bgColor = if (isLiquid) {
        val alpha = if (palette.isDark) 0.52f + 0.30f * normalizedBlur else 0.58f + 0.28f * normalizedBlur
        val mixed = tintAccent?.let {
            Color(
                red = palette.cardGlassBase.red * 0.86f + it.red * 0.14f,
                green = palette.cardGlassBase.green * 0.86f + it.green * 0.14f,
                blue = palette.cardGlassBase.blue * 0.86f + it.blue * 0.14f,
            )
        } ?: palette.cardGlassBase
        mixed.copy(alpha = alpha.coerceIn(0.32f, 0.94f))
    } else {
        tintAccent?.let {
            Color(
                red = palette.cardSolidBase.red * 0.90f + it.red * 0.10f,
                green = palette.cardSolidBase.green * 0.90f + it.green * 0.10f,
                blue = palette.cardSolidBase.blue * 0.90f + it.blue * 0.10f,
            )
        } ?: palette.cardSolidBase
    }

    val blurRadius = if (isLiquid && normalizedBlur > 0.02f) (normalizedBlur * 22f).dp else 0.dp

    Box(
        modifier = modifier
            .clip(shape)
            .then(
                if (isLiquid) {
                    Modifier.border(
                        width = 0.75.dp,
                        color = palette.borderSubtle.copy(alpha = 0.45f),
                        shape = shape,
                    )
                } else {
                    Modifier
                },
            ),
    ) {
        // Blurred backdrop sheet isolated behind crisp foreground content
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(if (blurRadius > 0.dp) Modifier.blur(blurRadius) else Modifier)
                .background(bgColor),
        )
        content()
    }
}
