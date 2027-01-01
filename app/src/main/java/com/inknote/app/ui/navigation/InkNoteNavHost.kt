package com.inknote.app.ui.navigation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.inknote.app.ui.screen.HomeScreen
import com.inknote.app.ui.screen.SettingsScreen
import com.inknote.app.ui.screen.SplitEditorHost

private const val NAV_ANIM_MS = 340

/**
 * Notera ekranları arasında yumuşak (`FastOutSlowInEasing`) kayma, ölçekleme ve solma geçişli
 * akıcı Compose Navigation grafiği.
 */
@Composable
fun InkNoteNavHost() {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.HOME,
        enterTransition = {
            slideInHorizontally(
                initialOffsetX = { it / 8 },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.98f, animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing))
        },
        exitTransition = {
            slideOutHorizontally(
                targetOffsetX = { -it / 10 },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(NAV_ANIM_MS - 40, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.98f, animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing))
        },
        popEnterTransition = {
            slideInHorizontally(
                initialOffsetX = { -it / 10 },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)
            ) + fadeIn(animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.98f, animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing))
        },
        popExitTransition = {
            slideOutHorizontally(
                targetOffsetX = { it / 8 },
                animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing)
            ) + fadeOut(animationSpec = tween(NAV_ANIM_MS - 40, easing = FastOutSlowInEasing)) +
                scaleOut(targetScale = 0.98f, animationSpec = tween(NAV_ANIM_MS, easing = FastOutSlowInEasing))
        }
    ) {
        composable(route = Routes.HOME) {
            HomeScreen(
                onOpenNote = { noteId ->
                    navController.navigate(Routes.editorRoute(noteId))
                },
                onOpenSettings = {
                    navController.navigate(Routes.SETTINGS)
                }
            )
        }

        composable(route = Routes.SETTINGS) {
            SettingsScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.EDITOR,
            arguments = listOf(
                navArgument(Routes.ARG_NOTE_ID) { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val noteId = backStackEntry.arguments?.getString(Routes.ARG_NOTE_ID).orEmpty()
            SplitEditorHost(
                primaryNoteId = noteId,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
}

private object Routes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ARG_NOTE_ID = "noteId"
    const val EDITOR = "editor/{$ARG_NOTE_ID}"

    fun editorRoute(noteId: String): String = "editor/$noteId"
}
