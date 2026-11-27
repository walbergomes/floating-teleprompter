package com.floatingteleprompter.ui.navigation

import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.dropUnlessResumed
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.floatingteleprompter.ui.scripts.ScriptEditorScreen
import com.floatingteleprompter.ui.scripts.ScriptListScreen
import kotlinx.serialization.Serializable

@Serializable
data object ScriptListDestination

@Serializable
data object NewScriptDestination

@Serializable
data class EditScriptDestination(val scriptId: Long)

@Composable
fun AppNavHost(navController: NavHostController = rememberNavController()) {
    NavHost(navController = navController, startDestination = ScriptListDestination) {
        composable<ScriptListDestination> { entry ->
            ScriptListScreen(
                // dropUnlessResumed / isResumed ignore double taps that would push two editors.
                onNewScriptClick = dropUnlessResumed { navController.navigate(NewScriptDestination) },
                onScriptClick = { id ->
                    if (entry.isResumed()) navController.navigate(EditScriptDestination(id))
                },
            )
        }
        composable<NewScriptDestination> { entry ->
            ScriptEditorScreen(
                scriptId = null,
                onClose = { navController.popBackStackFrom(entry) },
            )
        }
        composable<EditScriptDestination> { entry ->
            ScriptEditorScreen(
                scriptId = entry.toRoute<EditScriptDestination>().scriptId,
                onClose = { navController.popBackStackFrom(entry) },
            )
        }
    }
}

private fun NavBackStackEntry.isResumed() = lifecycle.currentState == Lifecycle.State.RESUMED

/** Pops [entry] only if it is still on top, so a duplicated close event can't pop the screen below it. */
private fun NavHostController.popBackStackFrom(entry: NavBackStackEntry) {
    if (currentBackStackEntry?.id == entry.id) popBackStack()
}
