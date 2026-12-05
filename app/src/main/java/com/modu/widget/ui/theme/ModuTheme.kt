package com.modu.widget.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object ModuColors {
    // Light tokens (Toss × One UI 7)
    val CanvasLight = Color(0xFFF4F6F9)
    val SurfaceCardLight = Color(0xFFFFFFFF)
    val SurfaceSubtleLight = Color(0xFFF2F4F7)
    val BorderHairlineLight = Color(0xFFE5E8EB)
    val BrandPrimaryLight = Color(0xFF3182F6)
    val BrandPrimaryTintLight = Color(0xFFEBF3FE)
    val TextPrimaryLight = Color(0xFF191F28)
    val TextSecondaryLight = Color(0xFF4E5968)
    val TextMutedLight = Color(0xFF8B95A1)

    // Dark tokens
    val CanvasDark = Color(0xFF0B0E14)
    val SurfaceCardDark = Color(0xFF161B22)
    val SurfaceSubtleDark = Color(0xFF1F2630)
    val BorderHairlineDark = Color(0xFF2A323D)
    val BrandPrimaryDark = Color(0xFF4E9AF8)
    val BrandPrimaryTintDark = Color(0xFF172A45)
    val TextPrimaryDark = Color(0xFFF2F4F6)
    val TextSecondaryDark = Color(0xFFB0B8C1)
    val TextMutedDark = Color(0xFF6B7684)

    // Semantic
    val SuccessBgLight = Color(0xFFE8F8F0)
    val SuccessFgLight = Color(0xFF0F9D58)
    val SuccessBgDark = Color(0xFF113023)
    val SuccessFgDark = Color(0xFF4ADE80)

    val WarnBgLight = Color(0xFFFFF4E5)
    val WarnFgLight = Color(0xFFD97706)
    val WarnBgDark = Color(0xFF362511)
    val WarnFgDark = Color(0xFFFBBF24)

    val DangerBgLight = Color(0xFFFEECEE)
    val DangerFgLight = Color(0xFFE53935)
    val DangerBgDark = Color(0xFF3B1519)
    val DangerFgDark = Color(0xFFF87171)
}

private val ModuLightScheme = lightColorScheme(
    primary = ModuColors.BrandPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = ModuColors.BrandPrimaryTintLight,
    onPrimaryContainer = ModuColors.BrandPrimaryLight,
    background = ModuColors.CanvasLight,
    onBackground = ModuColors.TextPrimaryLight,
    surface = ModuColors.SurfaceCardLight,
    onSurface = ModuColors.TextPrimaryLight,
    surfaceVariant = ModuColors.SurfaceSubtleLight,
    onSurfaceVariant = ModuColors.TextSecondaryLight,
    outline = ModuColors.BorderHairlineLight,
    outlineVariant = ModuColors.BorderHairlineLight,
    error = ModuColors.DangerFgLight,
    errorContainer = ModuColors.DangerBgLight,
    onErrorContainer = ModuColors.DangerFgLight
)

private val ModuDarkScheme = darkColorScheme(
    primary = ModuColors.BrandPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = ModuColors.BrandPrimaryTintDark,
    onPrimaryContainer = ModuColors.BrandPrimaryDark,
    background = ModuColors.CanvasDark,
    onBackground = ModuColors.TextPrimaryDark,
    surface = ModuColors.SurfaceCardDark,
    onSurface = ModuColors.TextPrimaryDark,
    surfaceVariant = ModuColors.SurfaceSubtleDark,
    onSurfaceVariant = ModuColors.TextSecondaryDark,
    outline = ModuColors.BorderHairlineDark,
    outlineVariant = ModuColors.BorderHairlineDark,
    error = ModuColors.DangerFgDark,
    errorContainer = ModuColors.DangerBgDark,
    onErrorContainer = ModuColors.DangerFgDark
)

@Composable
fun ModuTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) ModuDarkScheme else ModuLightScheme,
        content = content
    )
}

