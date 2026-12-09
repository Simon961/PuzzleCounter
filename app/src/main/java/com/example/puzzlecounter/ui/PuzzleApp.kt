package com.example.puzzlecounter.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

enum class PuzzleScreen {
    Start, Selection, Instruction, PhotoFrame, Capture, Result, HistoryDetail, Settings, SettingsBackground, SettingsInfo
}

/** Opens [screen]; tapping a button twice in a row does not open it twice. */
private fun NavController.open(screen: PuzzleScreen) = navigate(screen.name) { launchSingleTop = true }

/**
 * Closes the screen of [entry] and nothing else. A screen is still on display, and still takes taps, while it slides
 * away (300 ms): `popBackStack()` closes whichever screen is on top at the moment of the tap, so a second tap on the
 * arrow of a closing screen would close the screen below it as well - and, from Settings, the start screen, which
 * leaves the app with an empty window. A screen that is not on the back stack any more is ignored here.
 */
private fun NavController.close(entry: NavBackStackEntry) {
    popBackStack(entry.destination.id, inclusive = true)
}

/** The details of a check of the history, which is told apart by the time it was made. */
private const val HISTORY_DETAIL_DATE = "date"
private val HISTORY_DETAIL_ROUTE = "${PuzzleScreen.HistoryDetail.name}/{$HISTORY_DETAIL_DATE}"

private fun NavController.openHistoryDetail(entry: PuzzleHistoryEntry) =
    navigate("${PuzzleScreen.HistoryDetail.name}/${entry.date}") { launchSingleTop = true }

@Composable
fun PuzzleApp(viewModel: PuzzleViewModel = viewModel()) {
    val navController = rememberNavController()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    // By the time the first photo is taken the model is loaded.
    LaunchedEffect(viewModel) { viewModel.preloadModel() }

    NavHost(
        navController = navController,
        startDestination = PuzzleScreen.Start.name,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        enterTransition = {
            fadeIn(animationSpec = tween(300)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300))
        },
        exitTransition = {
            fadeOut(animationSpec = tween(300)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300))
        },
        popEnterTransition = {
            fadeIn(animationSpec = tween(300)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300))
        },
        popExitTransition = {
            fadeOut(animationSpec = tween(300)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300))
        }
    ) {
        composable(PuzzleScreen.Start.name) {
            StartScreen(
                uiState = uiState,
                onStartClicked = { navController.open(PuzzleScreen.Selection) },
                onEntryClicked = { entry -> navController.openHistoryDetail(entry) },
                onSettingsClicked = { navController.open(PuzzleScreen.Settings) }
            )
        }
        composable(PuzzleScreen.Selection.name) {
            SelectionScreen(
                uiState = uiState,
                onNextClicked = { count ->
                    viewModel.setTargetPieceCount(count)
                    navController.open(PuzzleScreen.Instruction)
                }
            )
        }
        composable(PuzzleScreen.Instruction.name) {
            InstructionScreen(
                uiState = uiState,
                onStartScan = { navController.open(PuzzleScreen.Capture) },
                onPickPhoto = { uri ->
                    viewModel.loadPickedPhoto(uri)
                    navController.open(PuzzleScreen.PhotoFrame)
                }
            )
        }
        composable(PuzzleScreen.PhotoFrame.name) { backStackEntry ->
            PhotoFrameScreen(
                uiState = uiState,
                onConfirm = { region ->
                    viewModel.onPickedPhotoFramed(region)
                    // The analysis of the photo is shown by the capture screen, which may already be below this one.
                    navController.navigate(PuzzleScreen.Capture.name) {
                        popUpTo(PuzzleScreen.PhotoFrame.name) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onBack = { navController.close(backStackEntry) },
                onDiscard = { viewModel.discardPickedPhoto() }
            )
        }
        composable(PuzzleScreen.Capture.name) {
            CaptureScreen(
                uiState = uiState,
                onPhotoCaptured = { bitmap -> viewModel.onPhotoCaptured(bitmap) },
                onPickPhoto = { uri ->
                    viewModel.loadPickedPhoto(uri)
                    navController.open(PuzzleScreen.PhotoFrame)
                },
                onRetake = { viewModel.retakePhoto() },
                onConfirm = {
                    viewModel.confirmPhoto()
                    val updatedState = viewModel.uiState.value
                    if (updatedState.currentPileIndex > updatedState.calculatedPiles) {
                        // Back from the result leads to the start screen, not into the finished check.
                        navController.navigate(PuzzleScreen.Result.name) {
                            popUpTo(PuzzleScreen.Start.name)
                            launchSingleTop = true
                        }
                    }
                }
            )
        }
        composable(PuzzleScreen.Result.name) {
            // However the result is left (the X or going back), the check ends: its photos are deleted, its counts stay.
            ResultScreen(
                uiState = uiState,
                onClose = {
                    viewModel.reset()
                    navController.navigate(PuzzleScreen.Start.name) {
                        popUpTo(PuzzleScreen.Start.name) { inclusive = true }
                    }
                }
            )
        }
        composable(
            route = HISTORY_DETAIL_ROUTE,
            arguments = listOf(navArgument(HISTORY_DETAIL_DATE) { type = NavType.LongType })
        ) { backStackEntry ->
            val date = backStackEntry.arguments?.getLong(HISTORY_DETAIL_DATE)
            val entry = uiState.history.firstOrNull { it.date == date }
            if (entry != null) {
                HistoryDetailScreen(uiState = uiState, entry = entry, onClose = { navController.close(backStackEntry) })
            } else {
                // The check is not in the history (any more): there is nothing to show.
                LaunchedEffect(Unit) { navController.close(backStackEntry) }
            }
        }
        composable(PuzzleScreen.Settings.name) { backStackEntry ->
            SettingsScreen(
                uiState = uiState,
                onBack = { navController.close(backStackEntry) },
                onNavigateToBackground = { navController.open(PuzzleScreen.SettingsBackground) },
                onNavigateToInfo = { navController.open(PuzzleScreen.SettingsInfo) }
            )
        }
        composable(PuzzleScreen.SettingsBackground.name) { backStackEntry ->
            BackgroundSettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.close(backStackEntry) }
            )
        }
        composable(PuzzleScreen.SettingsInfo.name) { backStackEntry ->
            InfoScreen(
                uiState = uiState,
                onBack = { navController.close(backStackEntry) }
            )
        }
    }
}
