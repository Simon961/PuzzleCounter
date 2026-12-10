package com.example.puzzlecounter.ui

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
    Start, Selection, Instruction, PhotoFrame, Capture, Result, HistoryDetail, Settings, SettingsBackground, SettingsInfo, SettingsCounting
}

/** How long a change of screens takes. */
private const val TRANSITION_MILLIS = 300

/** A new screen comes in from the end (the right) and pushes the old one out to the start. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.forwardEnter(): EnterTransition =
    fadeIn(tween(TRANSITION_MILLIS)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(TRANSITION_MILLIS))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.forwardExit(): ExitTransition =
    fadeOut(tween(TRANSITION_MILLIS)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(TRANSITION_MILLIS))

/** Going back is the same movement the other way round. */
private fun AnimatedContentTransitionScope<NavBackStackEntry>.backEnter(): EnterTransition =
    fadeIn(tween(TRANSITION_MILLIS)) + slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(TRANSITION_MILLIS))

private fun AnimatedContentTransitionScope<NavBackStackEntry>.backExit(): ExitTransition =
    fadeOut(tween(TRANSITION_MILLIS)) + slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(TRANSITION_MILLIS))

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
        enterTransition = { forwardEnter() },
        exitTransition = { forwardExit() },
        popEnterTransition = { backEnter() },
        popExitTransition = { backExit() },
        // The back gesture and the back key of the phone (predictive back) must look like the back arrow of the app.
        // Without these two NavHost uses its own default for them, which shrinks the old screen to 70 % and fades it.
        predictivePopEnterTransition = { backEnter() },
        predictivePopExitTransition = { backExit() },
    ) {
        composable(PuzzleScreen.Start.name) {
            StartScreen(
                uiState = uiState,
                onStartClicked = { navController.open(PuzzleScreen.Selection) },
                onEntryClicked = { entry -> navController.openHistoryDetail(entry) },
                onSettingsClicked = { navController.open(PuzzleScreen.Settings) }
            )
        }
        composable(PuzzleScreen.Selection.name) { backStackEntry ->
            SelectionScreen(
                uiState = uiState,
                onNextClicked = { count ->
                    viewModel.setTargetPieceCount(count)
                    navController.open(PuzzleScreen.Instruction)
                },
                onBack = { navController.close(backStackEntry) }
            )
        }
        composable(PuzzleScreen.Instruction.name) { backStackEntry ->
            InstructionScreen(
                uiState = uiState,
                onBack = { navController.close(backStackEntry) },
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
        composable(PuzzleScreen.Capture.name) { backStackEntry ->
            CaptureScreen(
                uiState = uiState,
                onBack = { navController.close(backStackEntry) },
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
                    // Back to the start screen below the result, with the animation of going back; only if it is not
                    // there (it always is) the start screen is opened anew.
                    if (!navController.popBackStack(PuzzleScreen.Start.name, inclusive = false)) {
                        navController.navigate(PuzzleScreen.Start.name) {
                            popUpTo(PuzzleScreen.Start.name) { inclusive = true }
                        }
                    }
                }
            )
        }
        composable(
            route = HISTORY_DETAIL_ROUTE,
            arguments = listOf(navArgument(HISTORY_DETAIL_DATE) { type = NavType.LongType })
        ) { backStackEntry ->
            val date = backStackEntry.arguments?.getLong(HISTORY_DETAIL_DATE)
            // Taken once: a check that is deleted from here stays on the screen while it slides away.
            val entry = remember(date) { uiState.history.firstOrNull { it.date == date } }
            if (entry != null) {
                HistoryDetailScreen(
                    uiState = uiState,
                    entry = entry,
                    onClose = { navController.close(backStackEntry) },
                    onDelete = {
                        navController.close(backStackEntry)
                        viewModel.deleteHistoryEntry(entry.date)
                    }
                )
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
                onNavigateToInfo = { navController.open(PuzzleScreen.SettingsInfo) },
                onNavigateToCounting = { navController.open(PuzzleScreen.SettingsCounting) }
            )
        }
        composable(PuzzleScreen.SettingsBackground.name) { backStackEntry ->
            BackgroundSettingsScreen(
                uiState = uiState,
                viewModel = viewModel,
                onBack = { navController.close(backStackEntry) }
            )
        }
        composable(PuzzleScreen.SettingsCounting.name) { backStackEntry ->
            CountingSettingsScreen(
                uiState = uiState,
                onChange = { viewModel.updateCountingParameters(it) },
                onReset = { viewModel.resetCountingParameters() },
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
