package `in`.avaneeshc.newday.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Settings : Screen("settings")
    object DocumentDetail : Screen("document_detail/{documentId}") {
        fun createRoute(documentId: String) = "document_detail/$documentId"
    }
    object PdfReader : Screen("pdf_reader/{documentId}") {
        fun createRoute(documentId: String) = "pdf_reader/$documentId"
    }
}
