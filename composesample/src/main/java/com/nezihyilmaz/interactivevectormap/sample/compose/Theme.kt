package com.nezihyilmaz.interactivevectormap.sample.compose

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

internal val BrandPrimary = Color(0xFF5E35B1)
internal val BrandPrimaryDark = Color(0xFF4527A0)
internal val BrandSecondary = Color(0xFF00BFA5)
internal val BrandAccent = Color(0xFFFFB300)
internal val BrandWarn = Color(0xFFE53935)

internal val PageBg = Color(0xFFF6F4FB)
internal val CardBg = Color(0xFFFFFFFF)
internal val SoftBg = Color(0xFFEDE7F6)
internal val MutedBg = Color(0xFFF0EEF7)
internal val DividerLine = Color(0xFFE4DEF2)

internal val TextPrimary = Color(0xFF1B1430)
internal val TextSecondary = Color(0xFF5A5377)

internal val MapDefault = Color(0xFFE7E4F3)
internal val MapBorder = Color(0xFFC9C1E5)

internal val ChipWorld = Color(0xFF1E88E5)
internal val ChipTurkey = Color(0xFFE53935)
internal val ChipUsa = Color(0xFF43A047)
internal val ChipDashboard = Color(0xFF8E24AA)

@Composable
internal fun ShowcaseTheme(content: @Composable () -> Unit) {
    val colorScheme = lightColorScheme(
        primary = BrandPrimary,
        onPrimary = Color.White,
        primaryContainer = SoftBg,
        onPrimaryContainer = BrandPrimaryDark,
        secondary = BrandSecondary,
        onSecondary = Color.White,
        background = PageBg,
        onBackground = TextPrimary,
        surface = CardBg,
        onSurface = TextPrimary,
        surfaceVariant = MutedBg,
        onSurfaceVariant = TextSecondary,
        outline = DividerLine
    )
    MaterialTheme(colorScheme = colorScheme, content = content)
}
