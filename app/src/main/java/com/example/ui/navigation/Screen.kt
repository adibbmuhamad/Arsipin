package com.example.ui.navigation

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Home : Screen("home")
    object Scan : Screen("scan")
    object Crop : Screen("crop/{pageIndex}") {
        fun createRoute(pageIndex: Int) = "crop/$pageIndex"
    }
    object PreviewPdf : Screen("preview")
    object DocumentDetail : Screen("detail/{docId}") {
        fun createRoute(docId: Long) = "detail/$docId"
    }
    object DocumentList : Screen("document_list")
    object Settings : Screen("settings")
}
