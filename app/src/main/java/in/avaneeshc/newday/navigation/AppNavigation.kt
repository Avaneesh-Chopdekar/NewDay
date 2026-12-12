package `in`.avaneeshc.newday.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import `in`.avaneeshc.newday.ui.screens.HomeScreen
import `in`.avaneeshc.newday.ui.screens.PdfReaderScreen
import `in`.avaneeshc.newday.ui.screens.SettingsScreen
import `in`.avaneeshc.newday.ui.theme.ThemeMode

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    dailyProgressionByDefault: Boolean = false,
    readAloudByDefault: Boolean = false,
    onDailyProgressionByDefaultChange: (Boolean) -> Unit = {},
    onReadAloudByDefaultChange: (Boolean) -> Unit = {}
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = modifier,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onOpenDocument = { documentId ->
                    navController.navigate(Screen.PdfReader.createRoute(documentId))
                },
                onOpenSettings = { navController.navigate(Screen.Settings.route) }
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                dailyProgressionByDefault = dailyProgressionByDefault,
                onDailyProgressionByDefaultChange = onDailyProgressionByDefaultChange,
                readAloudByDefault = readAloudByDefault,
                onReadAloudByDefaultChange = onReadAloudByDefaultChange,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Screen.PdfReader.route) { backStackEntry ->
            val documentId = backStackEntry.arguments?.getString("documentId").orEmpty()
            PdfReaderScreen(
                documentId = documentId,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
