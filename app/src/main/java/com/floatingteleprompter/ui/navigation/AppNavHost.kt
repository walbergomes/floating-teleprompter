package com.floatingteleprompter.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.floatingteleprompter.ui.fullscreen.FullScreenTeleprompterScreen
import com.floatingteleprompter.ui.onboarding.OnboardingScreen
import com.floatingteleprompter.ui.scripts.ScriptEditorScreen
import com.floatingteleprompter.ui.scripts.ScriptListScreen
import com.floatingteleprompter.ui.settings.SettingsScreen
import kotlinx.serialization.Serializable

@Serializable
data object OnboardingDestination

@Serializable
data object ScriptListDestination

@Serializable
data object NewScriptDestination

@Serializable
data class EditScriptDestination(val scriptId: Long)

@Serializable
data object SettingsDestination

@Serializable
data class FullScreenTeleprompterDestination(val scriptId: Long)

/**
 * @param startWithOnboarding true when a required permission is missing at launch; the onboarding then
 * replaces itself with the script list once the user continues.
 */
@Composable
fun AppNavHost(
    startWithOnboarding: Boolean,
    navController: NavHostController = rememberNavController(),
    openScriptId: Long? = null,
    onOpenScriptHandled: () -> Unit = {},
) {
    NavHost(
        navController = navController,
        startDestination = if (startWithOnboarding) OnboardingDestination else ScriptListDestination,
    ) {
        composable<OnboardingDestination> {
            OnboardingScreen(
                onContinue = dropUnlessResumed {
                    navController.navigate(ScriptListDestination) {
                        popUpTo<OnboardingDestination> { inclusive = true }
                    }
                },
            )
        }
        composable<ScriptListDestination> { entry ->
            ScriptListScreen(
                // dropUnlessResumed / isResumed ignore double taps that would push two editors.
                onNewScriptClick = dropUnlessResumed { navController.navigate(NewScriptDestination) },
                onScriptClick = { id ->
                    if (entry.isResumed()) navController.navigate(EditScriptDestination(id))
                },
                onStartFullScreen = { id -> navController.openFullScreenFrom(entry, id) },
                onSettingsClick = dropUnlessResumed { navController.navigate(SettingsDestination) },
            )
        }
        composable<NewScriptDestination> { entry ->
            ScriptEditorScreen(
                scriptId = null,
                onClose = { navController.popBackStackFrom(entry) },
                onStartFullScreen = { id -> navController.openFullScreenFrom(entry, id) },
            )
        }
        composable<EditScriptDestination> { entry ->
            ScriptEditorScreen(
                scriptId = entry.toRoute<EditScriptDestination>().scriptId,
                onClose = { navController.popBackStackFrom(entry) },
                onStartFullScreen = { id -> navController.openFullScreenFrom(entry, id) },
            )
        }
        composable<SettingsDestination> { entry ->
            SettingsScreen(onBack = { navController.popBackStackFrom(entry) })
        }
        composable<FullScreenTeleprompterDestination> { entry ->
            FullScreenTeleprompterScreen(
                scriptId = entry.toRoute<FullScreenTeleprompterDestination>().scriptId,
                onClose = { navController.popBackStackFrom(entry) },
            )
        }
    }

    // A script shared from another app opens straight in the editor.
    LaunchedEffect(openScriptId) {
        val id = openScriptId ?: return@LaunchedEffect
        navController.navigate(EditScriptDestination(id))
        onOpenScriptHandled()
    }
}

private fun NavBackStackEntry.isResumed() = lifecycle.currentState == Lifecycle.State.RESUMED

/** Opens the full-screen teleprompter over [entry] only if it is on top, so a double tap can't open two. */
private fun NavHostController.openFullScreenFrom(entry: NavBackStackEntry, scriptId: Long) {
    if (currentBackStackEntry?.id == entry.id) navigate(FullScreenTeleprompterDestination(scriptId))
}

/** Pops [entry] only if it is still on top, so a duplicated close event can't pop the screen below it. */
private fun NavHostController.popBackStackFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}
