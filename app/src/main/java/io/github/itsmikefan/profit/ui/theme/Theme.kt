package io.github.itsmikefan.profit.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext

/** The palette in use, for colours Material has no slot for (status, categories). */
val LocalPalette = staticCompositionLocalOf { Palettes.first() }

/** WCAG contrast ratio between two colours. */
fun contrast(a: Color, b: Color): Float {
    val (lo, hi) = listOf(a.luminance(), b.luminance()).sorted()
    return (hi + 0.05f) / (lo + 0.05f)
}

/** Material slots filled from the sheet's tokens; mapping in the UI redesign doc. */
fun Palette.toColorScheme(): ColorScheme {
    val base = if (isLight) lightColorScheme() else darkColorScheme()
    val on = { c: Color -> if (contrast(c, bgApp) >= contrast(c, textPrimary)) bgApp else textPrimary }
    return base.copy(
        background = bgApp, surface = bgApp, surfaceDim = bgApp, surfaceBright = bgRaised,
        surfaceContainerLowest = bgApp, surfaceContainerLow = bgSurface, surfaceContainer = bgSurface,
        surfaceContainerHigh = bgRaised, surfaceContainerHighest = bgRaised, surfaceVariant = bgRaised,
        surfaceTint = Color.Transparent,
        onBackground = textPrimary, onSurface = textPrimary, onSurfaceVariant = textSecondary,
        inverseSurface = textPrimary, inverseOnSurface = bgApp, inversePrimary = accent,
        // border.subtle is too faint (about 1.3:1) for field outlines, so those use text.secondary.
        outline = textSecondary, outlineVariant = borderSubtle,
        primary = accent, onPrimary = onAccent,
        primaryContainer = accent.copy(alpha = 0.16f).compositeOver(bgSurface), onPrimaryContainer = textPrimary,
        secondary = likely, onSecondary = on(likely), tertiary = likely, onTertiary = on(likely),
        secondaryContainer = bgRaised, onSecondaryContainer = textPrimary,
        tertiaryContainer = bgRaised, onTertiaryContainer = textPrimary,
        error = danger, onError = on(danger),
        errorContainer = danger.copy(alpha = 0.16f).compositeOver(bgSurface), onErrorContainer = textPrimary,
        scrim = Color.Black.copy(alpha = 0.5f),
    )
}

@Composable
fun ProFitTheme(themeId: String, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val palette = resolvePalette(themeId, dark)
    val colors = if (themeId == THEME_DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val context = LocalContext.current
        if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        palette.toColorScheme()
    }
    MaterialTheme(colorScheme = colors, shapes = ProFitShapes, typography = ProFitType) {
        CompositionLocalProvider(LocalPalette provides palette, content = content)
    }
}
