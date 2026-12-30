package com.ultragames.loscity.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val LosCityColorScheme = darkColorScheme(
    primary = VicePink,
    onPrimary = MidnightBg,
    secondary = ViceCyan,
    onSecondary = MidnightBg,
    tertiary = SunsetAmber,
    onTertiary = MidnightBg,
    background = MidnightBg,
    onBackground = IceWhite,
    surface = DeepSlateSurface,
    onSurface = IceWhite,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = MutedSlate,
    outline = OutlineNavy,
    error = DangerRose,
    onError = MidnightBg
)

@Composable
fun LosCityTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LosCityColorScheme,
        typography = LosCityTypography,
        content = content
    )
}
