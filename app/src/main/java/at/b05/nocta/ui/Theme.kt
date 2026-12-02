package at.b05.nocta.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

@Composable
fun NoctaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Color(0xFF8EC5FF),
            secondary = Color(0xFF4FD1C5),
            tertiary = Color(0xFFFFB547),
            background = Color(0xFF0B0F14),
            surface = Color(0xFF121821),
        ),
        content = content,
    )
}
