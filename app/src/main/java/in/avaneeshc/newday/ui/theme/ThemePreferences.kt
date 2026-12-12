package `in`.avaneeshc.newday.ui.theme

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.map

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyProgressionByDefault: Boolean = false,
    val readAloudByDefault: Boolean = false
)

private val Context.themeDataStore by preferencesDataStore(name = "settings")
private val themeModeKey = stringPreferencesKey("theme_mode")
private val dailyProgressionByDefaultKey = booleanPreferencesKey("daily_progression_by_default")
private val readAloudByDefaultKey = booleanPreferencesKey("read_aloud_by_default")

val Context.appPreferencesFlow
    get() = themeDataStore.data.map { preferences ->
        AppPreferences(
            themeMode = preferences[themeModeKey]
                ?.let { storedMode -> ThemeMode.entries.firstOrNull { it.name == storedMode } }
                ?: ThemeMode.SYSTEM,
            dailyProgressionByDefault = preferences[dailyProgressionByDefaultKey] ?: false,
            readAloudByDefault = preferences[readAloudByDefaultKey] ?: false
        )
    }

suspend fun Context.setThemeMode(themeMode: ThemeMode) {
    themeDataStore.edit { preferences ->
        preferences[themeModeKey] = themeMode.name
    }
}

suspend fun Context.setDailyProgressionByDefault(enabled: Boolean) {
    themeDataStore.edit { preferences ->
        preferences[dailyProgressionByDefaultKey] = enabled
    }
}

suspend fun Context.setReadAloudByDefault(enabled: Boolean) {
    themeDataStore.edit { preferences ->
        preferences[readAloudByDefaultKey] = enabled
    }
}
