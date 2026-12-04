package `in`.avaneeshc.newday.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColorScheme = lightColorScheme(
    primary = PrimarySlate,
    onPrimary = OnPrimarySlate,
    primaryContainer = PrimaryContainerSlate,
    onPrimaryContainer = OnPrimaryContainerSlate,
    secondary = SecondaryMutedText,
    background = WarmPaperBackground,
    onBackground = DarkText,
    surface = WarmPaperSurface,
    onSurface = DarkText,
    surfaceVariant = WarmPaperSurfaceVariant,
    onSurfaceVariant = DarkText,
    outline = OutlineWarm
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkPrimary,
    background = DarkBackground,
    onBackground = LightTextDarkTheme,
    surface = DarkSurface,
    onSurface = LightTextDarkTheme,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = LightTextDarkTheme,
    outline = DarkOutline
)

@Composable
fun NewDayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
