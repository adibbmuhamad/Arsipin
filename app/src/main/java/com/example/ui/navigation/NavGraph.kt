package com.example.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.di.AppContainer
import com.example.ui.screen.crop.CropEditScreen
import com.example.ui.screen.detail.DocumentDetailScreen
import com.example.ui.screen.detail.DocumentDetailViewModel
import com.example.ui.screen.documents.DocumentListScreen
import com.example.ui.screen.home.HomeScreen
import com.example.ui.screen.home.HomeViewModel
import com.example.ui.screen.preview.PdfPreviewScreen
import com.example.ui.screen.scan.ScanDocumentScreen
import com.example.ui.screen.scan.ScanViewModel
import com.example.ui.screen.settings.SettingsScreen
import com.example.ui.screen.settings.SettingsViewModel
import com.example.ui.screen.splash.SplashScreen

@Composable
fun NavGraph(
    navController: NavHostController,
    appContainer: AppContainer,
    startDestination: String = Screen.Splash.route
) {
    val context = LocalContext.current

    // Shared ScanViewModel so scan -> crop -> preview state flows seamlessly
    val scanViewModel: ScanViewModel = viewModel(
        factory = ScanViewModel.Factory(
            repository = appContainer.documentRepository,
            pdfGeneratorUseCase = appContainer.pdfGeneratorUseCase,
            imageProcessingUseCase = appContainer.imageProcessingUseCase
        )
    )

    NavHost(
        navController = navController,
        startDestination = startDestination
    ) {
        // Splash Screen
        composable(Screen.Splash.route) {
            SplashScreen(
                onNavigateToHome = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        // Home Screen
        composable(Screen.Home.route) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(appContainer.documentRepository)
            )

            HomeScreen(
                viewModel = homeViewModel,
                onNavigateToScan = {
                    scanViewModel.resetState()
                    navController.navigate(Screen.Scan.route)
                },
                onImportFromGallery = { imagePaths ->
                    scanViewModel.resetState()
                    scanViewModel.addPages(imagePaths)
                    navController.navigate(Screen.PreviewPdf.route)
                },
                onNavigateToDetail = { docId ->
                    navController.navigate(Screen.DocumentDetail.createRoute(docId))
                },
                onNavigateToSettings = {
                    navController.navigate(Screen.Settings.route)
                },
                onEditDocument = { docId ->
                    scanViewModel.resetState()
                    scanViewModel.loadDocumentForEditing(docId, context)
                    navController.navigate(Screen.PreviewPdf.route)
                },
                onNavigateToDocumentList = {
                    navController.navigate(Screen.DocumentList.route)
                }
            )
        }

        // Document List / Management Screen
        composable(Screen.DocumentList.route) {
            val homeViewModel: HomeViewModel = viewModel(
                factory = HomeViewModel.Factory(appContainer.documentRepository)
            )

            DocumentListScreen(
                viewModel = homeViewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToDetail = { docId ->
                    navController.navigate(Screen.DocumentDetail.createRoute(docId))
                },
                onEditDocument = { docId ->
                    scanViewModel.resetState()
                    scanViewModel.loadDocumentForEditing(docId, context)
                    navController.navigate(Screen.PreviewPdf.route)
                }
            )
        }

        // Scan Document Screen (CameraX)
        composable(Screen.Scan.route) {
            ScanDocumentScreen(
                viewModel = scanViewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToCrop = { pageIndex ->
                    navController.navigate(Screen.Crop.createRoute(pageIndex))
                },
                onNavigateToPreview = {
                    navController.navigate(Screen.PreviewPdf.route)
                }
            )
        }

        // Crop / Edit Page Screen
        composable(
            route = Screen.Crop.route,
            arguments = listOf(navArgument("pageIndex") { type = NavType.IntType })
        ) { backStackEntry ->
            val pageIndex = backStackEntry.arguments?.getInt("pageIndex") ?: 0
            CropEditScreen(
                viewModel = scanViewModel,
                pageIndex = pageIndex,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // PDF Preview Screen
        composable(Screen.PreviewPdf.route) {
            PdfPreviewScreen(
                viewModel = scanViewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToCrop = { pageIndex ->
                    navController.navigate(Screen.Crop.createRoute(pageIndex))
                },
                onSaveSuccess = { docId ->
                    navController.navigate(Screen.DocumentDetail.createRoute(docId)) {
                        popUpTo(Screen.Home.route) { inclusive = false }
                    }
                }
            )
        }

        // Document Detail Screen
        composable(
            route = Screen.DocumentDetail.route,
            arguments = listOf(navArgument("docId") { type = NavType.LongType })
        ) { backStackEntry ->
            val docId = backStackEntry.arguments?.getLong("docId") ?: 0L
            val detailViewModel: DocumentDetailViewModel = viewModel(
                factory = DocumentDetailViewModel.Factory(
                    repository = appContainer.documentRepository,
                    docId = docId,
                    context = context
                )
            )

            DocumentDetailScreen(
                viewModel = detailViewModel,
                onNavigateBack = { navController.popBackStack() },
                onEditDocument = { docIdToEdit ->
                    scanViewModel.resetState()
                    scanViewModel.loadDocumentForEditing(docIdToEdit, context)
                    navController.navigate(Screen.PreviewPdf.route)
                }
            )
        }

        // Settings Screen
        composable(Screen.Settings.route) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.Factory(appContainer.documentRepository)
            )

            SettingsScreen(
                viewModel = settingsViewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}
