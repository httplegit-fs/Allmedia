package com.videosaver.app

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF0E0E0E)
val Surface1 = Color(0xFF1A1A1A)
val Surface2 = Color(0xFF222222)
val Purple = Color(0xFFEFA950)
val Cyan = Color(0xFFFFC98A)
val TextDim = Color(0xFFA3A3A3)
val ErrorBg = Color(0xFF3A2020)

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
