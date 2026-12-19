package app.whatsie.android.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = Color(0xFF008069),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD9FDD3),
    onPrimaryContainer = Color(0xFF00382E),
    secondary = Color(0xFF54656F),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1E8EC),
    onSecondaryContainer = Color(0xFF1F2C34),
    background = Color(0xFFF0F2F5),
    onBackground = Color(0xFF111B21),
    surface = Color.White,
    onSurface = Color(0xFF111B21),
    surfaceVariant = Color(0xFFE9EDEF),
    onSurfaceVariant = Color(0xFF54656F),
    outline = Color(0xFF8696A0),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF00A884),
    onPrimary = Color(0xFF00251D),
    primaryContainer = Color(0xFF005C4B),
    onPrimaryContainer = Color(0xFFD9FDD3),
    secondary = Color(0xFF8696A0),
    onSecondary = Color(0xFF0B141A),
    secondaryContainer = Color(0xFF202C33),
    onSecondaryContainer = Color(0xFFE9EDEF),
    background = Color(0xFF0B141A),
    onBackground = Color(0xFFE9EDEF),
    surface = Color(0xFF111B21),
    onSurface = Color(0xFFE9EDEF),
    surfaceVariant = Color(0xFF202C33),
    onSurfaceVariant = Color(0xFF8696A0),
    outline = Color(0xFF667781),
)

@Composable
fun WhatsieTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) DarkColors else LightColors, content = content)
}
