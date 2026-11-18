package com.team11.monkeygsd.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Named semantic roles keep the notebook palette consistent in both appearances.
private val LightColors = lightColorScheme(
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF7F9F3),
    surfaceContainer = Color(0xFFF0F3ED), surfaceContainerHigh = Color(0xFFE9EEE7),
    surfaceContainerHighest = Color(0xFFE3E9E1),
    primary = Color(0xFF215C46), onPrimary = Color.White,
    primaryContainer = Color(0xFFDDEDE3), onPrimaryContainer = Color(0xFF153C2D),
    secondary = Color(0xFF52665A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6EBE6), onSecondaryContainer = Color(0xFF263C30),
    background = Color(0xFFF4F6F2), onBackground = Color(0xFF202B25),
    surface = Color(0xFFFCFDF9), onSurface = Color(0xFF202B25),
    surfaceVariant = Color(0xFFE6EBE6), onSurfaceVariant = Color(0xFF526057),
    outline = Color(0xFF727F76), outlineVariant = Color(0xFFD4DDD5),
    error = Color(0xFFAA3030)
)
private val DarkColors = darkColorScheme(
    surfaceContainerLowest = Color(0xFF101812), surfaceContainerLow = Color(0xFF19231C),
    surfaceContainer = Color(0xFF1D2821), surfaceContainerHigh = Color(0xFF26342B),
    surfaceContainerHighest = Color(0xFF304037),
    primary = Color(0xFFA1D5B6), onPrimary = Color(0xFF103826),
    primaryContainer = Color(0xFF244D38), onPrimaryContainer = Color(0xFFD8F3DF),
    secondary = Color(0xFFBACDBE), onSecondary = Color(0xFF23392B),
    secondaryContainer = Color(0xFF304439), onSecondaryContainer = Color(0xFFDCEADE),
    background = Color(0xFF141D18), onBackground = Color(0xFFE1EAE2),
    surface = Color(0xFF1D2821), onSurface = Color(0xFFE1EAE2),
    surfaceVariant = Color(0xFF304037), onSurfaceVariant = Color(0xFFBBCBBF),
    outline = Color(0xFF8D9E92), outlineVariant = Color(0xFF405347),
    error = Color(0xFFFFB4AB)
)

@Composable
fun MonkeyGSDTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = Typography,
        shapes = Shapes(
            small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
            medium = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
            large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp)
        ),
        content = content
    )
}
