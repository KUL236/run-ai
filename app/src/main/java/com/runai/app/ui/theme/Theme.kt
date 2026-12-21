package com.runai.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Orange = Color(0xFFFF8A1F)
val OrangeLight = Color(0xFFFFB066)
val OrangeDark = Color(0xFFD96A00)
val Asphalt = Color(0xFF101010)
val CardBg = Color(0xE61A1410)
val GoodGreen = Color(0xFF8BC34A)
val WarnAmber = Color(0xFFFFC247)
val DangerRed = Color(0xFFFF4D2E)

// Every colour role is set explicitly so no default (blue/purple) ever shows up.
private val RunScheme = darkColorScheme(
    primary = Orange,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF3A1F08),
    onPrimaryContainer = Orange,
    secondary = OrangeLight,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF3A1F08),
    onSecondaryContainer = Orange,
    tertiary = OrangeDark,
    onTertiary = Color.Black,
    background = Asphalt,
    onBackground = Orange,
    surface = Color(0xFF1A1410),
    onSurface = Orange,
    surfaceVariant = Color(0xFF2A1D12),
    onSurfaceVariant = OrangeLight,
    surfaceTint = Orange,
    inversePrimary = OrangeDark,
    outline = Orange,
    outlineVariant = OrangeDark,
    error = DangerRed,
    onError = Color.Black
)

@Composable
fun RunAITheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RunScheme, content = content)
}
