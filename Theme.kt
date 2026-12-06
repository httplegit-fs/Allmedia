package com.videosaver.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0B0F1A)
val Surface1 = Color(0xFF141B2D)
val Surface2 = Color(0xFF1C2540)
val Purple = Color(0xFF7C4DFF)
val Cyan = Color(0xFF00E5FF)
val TextDim = Color(0xFF9AA4BF)
val ErrorBg = Color(0xFF3A1620)

@Composable
fun VideoSaverTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Purple,
            secondary = Cyan,
            background = Bg,
            surface = Surface1,
            surfaceVariant = Surface2,
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White,
            error = Color(0xFFFF5252)
        ),
        content = content
    )
}
