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

enum class LibraryViewMode {
    LIST,
    GRID
}

enum class LibrarySortOrder {
    LAST_OPENED,
    TITLE_ASCENDING,
    TITLE_DESCENDING
}

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dailyProgressionByDefault: Boolean = false,
    val readAloudByDefault: Boolean = false,
    val libraryViewMode: LibraryViewMode = LibraryViewMode.LIST,
    val librarySortOrder: LibrarySortOrder = LibrarySortOrder.LAST_OPENED
)

private val Context.themeDataStore by preferencesDataStore(name = "settings")
private val themeModeKey = stringPreferencesKey("theme_mode")
private val dailyProgressionByDefaultKey = booleanPreferencesKey("daily_progression_by_default")
private val readAloudByDefaultKey = booleanPreferencesKey("read_aloud_by_default")
private val libraryViewModeKey = stringPreferencesKey("library_view_mode")
private val librarySortOrderKey = stringPreferencesKey("library_sort_order")

val Context.appPreferencesFlow
    get() = themeDataStore.data.map { preferences ->
        AppPreferences(
            themeMode = preferences[themeModeKey]
                ?.let { storedMode -> ThemeMode.entries.firstOrNull { it.name == storedMode } }
                ?: ThemeMode.SYSTEM,
            dailyProgressionByDefault = preferences[dailyProgressionByDefaultKey] ?: false,
            readAloudByDefault = preferences[readAloudByDefaultKey] ?: false,
            libraryViewMode = preferences[libraryViewModeKey]
                ?.let { storedMode -> LibraryViewMode.entries.firstOrNull { it.name == storedMode } }
                ?: LibraryViewMode.LIST,
            librarySortOrder = preferences[librarySortOrderKey]
                ?.let { storedOrder -> LibrarySortOrder.entries.firstOrNull { it.name == storedOrder } }
                ?: LibrarySortOrder.LAST_OPENED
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

suspend fun Context.setLibraryViewMode(viewMode: LibraryViewMode) {
    themeDataStore.edit { preferences ->
        preferences[libraryViewModeKey] = viewMode.name
    }
}

suspend fun Context.setLibrarySortOrder(sortOrder: LibrarySortOrder) {
    themeDataStore.edit { preferences ->
        preferences[librarySortOrderKey] = sortOrder.name
    }
}
