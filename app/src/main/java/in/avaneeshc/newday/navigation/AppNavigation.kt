package `in`.avaneeshc.newday.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import `in`.avaneeshc.newday.ui.screens.HomeScreen
import `in`.avaneeshc.newday.ui.screens.PdfReaderScreen

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = modifier
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                onOpenDocument = { documentId ->
                    navController.navigate(Screen.PdfReader.createRoute(documentId))
                }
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
