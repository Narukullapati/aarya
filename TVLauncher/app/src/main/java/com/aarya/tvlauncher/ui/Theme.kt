package com.aarya.tvlauncher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme
import androidx.tv.material3.lightColorScheme
import com.aarya.tvlauncher.data.ThemeStyle
import kotlin.math.cos
import kotlin.math.sin

// --- Legacy dark constants (kept for the launch splash, which stays dark) ---
val BackgroundColor = Color(0xFF050607)
val TileColor = Color(0xFF14171B)
val TileFocusedColor = Color(0xFF1E242A)
val AccentColor = Color(0xFF22C55E)
val MutedTextColor = Color(0xFF9CA3AF)

/** Per-theme color palette. Add entries here for new themes. */
data class ThemePalette(
    val background: Color,
    val tile: Color,
    val tileFocused: Color,
    val accent: Color,
    val onAccent: Color,
    val text: Color,
    val muted: Color,
    val aurora: Boolean = false,
    val auroraColors: List<Color> = emptyList(),
    val bgImage: Int = 0,
)

val DarkPalette = ThemePalette(
    background = BackgroundColor,
    tile = TileColor,
    tileFocused = TileFocusedColor,
    accent = AccentColor,
    onAccent = Color(0xFF052E16),
    text = Color.White,
    muted = MutedTextColor,
)

val LightPalette = ThemePalette(
    background = Color(0xFFF3F5FB),
    tile = Color(0xFFFFFFFF),
    tileFocused = Color(0xFFE8EEFB),
    accent = Color(0xFF16A34A),
    onAccent = Color.White,
    text = Color(0xFF1F2937),
    muted = Color(0xFF64748B),
    aurora = true,
    auroraColors = listOf(
        Color(0xFFBDEFD1), // mint
        Color(0xFFBFE0FF), // sky
        Color(0xFFFFDCC4), // peach
        Color(0xFFE3D6FF), // lilac
    ),
)

val SkyPalette = ThemePalette(
    background = Color(0xFFE6F1FC),
    tile = Color(0xFFFFFFFF),
    tileFocused = Color(0xFFD6E8FA),
    accent = Color(0xFF0284C7),
    onAccent = Color.White,
    text = Color(0xFF0F2A43),
    muted = Color(0xFF5B7A99),
    aurora = true,
    auroraColors = listOf(
        Color(0xFFBAE6FD), // sky
        Color(0xFFBFDBFE), // blue
        Color(0xFFA5F3FC), // cyan
        Color(0xFFC7D2FE), // indigo
    ),
    bgImage = com.aarya.tvlauncher.R.drawable.bg_sky,
)

val LocalPalette = compositionLocalOf { DarkPalette }

fun paletteFor(style: ThemeStyle): ThemePalette = when (style) {
    ThemeStyle.LIGHT -> LightPalette
    ThemeStyle.SKY -> SkyPalette
    ThemeStyle.DARK, ThemeStyle.CLASSIC -> DarkPalette
}

@Composable
fun TvLauncherTheme(style: ThemeStyle, content: @Composable () -> Unit) {
    val palette = paletteFor(style)
    val scheme = if (style == ThemeStyle.LIGHT || style == ThemeStyle.SKY) {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.tile,
            onSurface = palette.text,
        )
    } else {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.onAccent,
            background = palette.background,
            onBackground = palette.text,
            surface = palette.tile,
            onSurface = palette.text,
        )
    }
    MaterialTheme(colorScheme = scheme) {
        androidx.compose.runtime.CompositionLocalProvider(LocalPalette provides palette) {
            content()
        }
    }
}

/** Soft drifting color blobs — the "dynamic graphical" backdrop for aurora themes. */
@Composable
fun AuroraBackground(modifier: Modifier = Modifier) {
    var frame by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            withFrameMillis { frame = (System.nanoTime() - start) / 1_000_000 }
        }
    }
    val t = frame / 1000f
    val colors = LocalPalette.current.auroraColors
    val blobs = colors.mapIndexed { i, color ->
        Triple(color, 0.6f - i * 0.04f, 0.9f + i * 0.9f)
    }
    Canvas(modifier.fillMaxSize()) {
        blobs.forEachIndexed { i, (color, sizeFactor, speed) ->
            val phase = t * 0.18f * speed + i * 1.9f
            val cx = size.width * (0.5f + 0.42f * cos(phase))
            val cy = size.height * (0.5f + 0.38f * sin(phase * 0.8f))
            val r = size.minDimension * sizeFactor
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color.copy(alpha = 0.85f), color.copy(alpha = 0f)),
                    center = Offset(cx, cy),
                    radius = r,
                ),
                radius = r,
                center = Offset(cx, cy),
            )
        }
    }
}
