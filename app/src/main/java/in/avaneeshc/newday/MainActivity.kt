package `in`.avaneeshc.newday

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.core.view.WindowCompat
import `in`.avaneeshc.newday.navigation.AppNavigation
import `in`.avaneeshc.newday.ui.theme.AppPreferences
import `in`.avaneeshc.newday.ui.theme.NewDayTheme
import `in`.avaneeshc.newday.ui.theme.ThemeMode
import `in`.avaneeshc.newday.ui.theme.appPreferencesFlow
import `in`.avaneeshc.newday.ui.theme.setDailyProgressionByDefault
import `in`.avaneeshc.newday.ui.theme.setReadAloudByDefault
import `in`.avaneeshc.newday.ui.theme.setThemeMode
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val preferences by applicationContext.appPreferencesFlow.collectAsState(
                initial = AppPreferences()
            )
            val isSystemDark = isSystemInDarkTheme()
            val isDarkTheme = when (preferences.themeMode) {
                ThemeMode.SYSTEM -> isSystemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            val coroutineScope = rememberCoroutineScope()
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDarkTheme
                    isAppearanceLightNavigationBars = !isDarkTheme
                }
            }
            NewDayTheme(darkTheme = isDarkTheme) {
                AppNavigation(
                    modifier = Modifier.fillMaxSize(),
                    themeMode = preferences.themeMode,
                    dailyProgressionByDefault = preferences.dailyProgressionByDefault,
                    readAloudByDefault = preferences.readAloudByDefault,
                    onThemeModeChange = { mode ->
                        coroutineScope.launch {
                            applicationContext.setThemeMode(mode)
                        }
                    },
                    onDailyProgressionByDefaultChange = { enabled ->
                        coroutineScope.launch {
                            applicationContext.setDailyProgressionByDefault(enabled)
                        }
                    },
                    onReadAloudByDefaultChange = { enabled ->
                        coroutineScope.launch {
                            applicationContext.setReadAloudByDefault(enabled)
                        }
                    }
                )
            }
        }
    }
}
