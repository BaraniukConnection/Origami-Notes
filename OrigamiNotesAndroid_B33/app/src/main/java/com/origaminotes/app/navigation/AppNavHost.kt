package com.origaminotes.app.navigation

import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.CompositionLocalProvider
import com.origaminotes.app.ui.common.LocalNavAnimation
import com.origaminotes.app.ui.common.LocalSharedTransition
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import com.origaminotes.app.AppViewModelProvider
import com.origaminotes.app.feature.editor.EditorScreen
import com.origaminotes.app.feature.home.HomeScreen
import com.origaminotes.app.feature.settings.SettingsScreen

/**
 * The app's screens and the ways between them. Each destination gets its own ViewModel, which
 * lives exactly as long as the destination stays on the back stack.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun AppNavHost(
    navController: NavHostController,
    /** A note to open on top of whatever is showing — a widget was tapped. */
    openNoteId: Long?,
    onOpenNoteHandled: () -> Unit
) {
    // Opaque under the screens: while one fades into the other the window would show through.
    SharedTransitionLayout(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
    CompositionLocalProvider(LocalSharedTransition provides this) {
    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        // Shorter than the default 700ms fade: the note itself carries the motion (noteBounds).
        enterTransition = { fadeIn(tween(ScreenFadeMs)) },
        exitTransition = { fadeOut(tween(ScreenFadeMs)) },
        popEnterTransition = { fadeIn(tween(ScreenFadeMs)) },
        popExitTransition = { fadeOut(tween(ScreenFadeMs)) }
    ) {
        composable(Routes.HOME) {
            CompositionLocalProvider(LocalNavAnimation provides this) {
            HomeScreen(
                viewModel = viewModel(factory = AppViewModelProvider.Factory),
                onNoteClick = { noteId -> navController.navigate(Routes.editNote(noteId)) },
                onAddNote = { type, folderId -> navController.navigate(Routes.newNote(type, folderId)) },
                onSettingsClick = { navController.navigate(Routes.SETTINGS) }
            )
            }
        }
        composable(route = Routes.EDITOR, arguments = Routes.editorArguments) {
            CompositionLocalProvider(LocalNavAnimation provides this) {
            EditorScreen(
                viewModel = viewModel(factory = AppViewModelProvider.Factory),
                onNavigateBack = { navController.popBackStack() },
                // Following a note link opens the target on top, so Back returns to the note
                // that linked out.
                onOpenNote = { targetId -> navController.navigate(Routes.editNote(targetId)) }
            )
            }
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = viewModel(factory = AppViewModelProvider.Factory),
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
    }
    }

    // After the NavHost, so the graph is there to navigate in.
    LaunchedEffect(openNoteId) {
        val id = openNoteId ?: return@LaunchedEffect
        navController.navigate(Routes.editNote(id))
        // Cleared immediately so returning to the list does not bounce straight back in.
        onOpenNoteHandled()
    }
}

/** How long the screen behind a transition takes to fade. */
private const val ScreenFadeMs = 250
