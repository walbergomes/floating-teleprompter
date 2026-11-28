package com.floatingteleprompter

import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.lifecycleScope
import com.floatingteleprompter.importing.ImportResult
import com.floatingteleprompter.importing.ScriptImporter
import com.floatingteleprompter.permissions.AppPermissions
import com.floatingteleprompter.ui.navigation.AppNavHost
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.launch

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appPermissions: AppPermissions

    @Inject
    lateinit var scriptImporter: ScriptImporter

    /** A script just created from "Compartilhar", to open in the editor. */
    private var sharedScriptId by mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        // Light status/navigation bar icons: the app is always dark, even when the system is in light mode.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        setContent {
            TeleprompterTheme {
                // Decided once per launch and kept across rotation, so granting the permission while on the
                // onboarding doesn't swap the start screen underneath the user.
                val startWithOnboarding = rememberSaveable { !appPermissions.canDrawOverlays() }
                AppNavHost(
                    startWithOnboarding = startWithOnboarding,
                    openScriptId = sharedScriptId,
                    onOpenScriptHandled = { sharedScriptId = null },
                )
            }
        }
        // Only for a fresh launch: after a rotation the share was already imported.
        if (savedInstanceState == null) importShared(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        importShared(intent)
    }

    private fun importShared(intent: Intent) {
        lifecycleScope.launch {
            val message = when (val result = scriptImporter.importShared(intent) ?: return@launch) {
                is ImportResult.Imported -> {
                    sharedScriptId = result.scriptId
                    return@launch
                }
                ImportResult.Empty -> R.string.import_empty
                ImportResult.TooLarge -> R.string.import_too_large
                ImportResult.Unreadable -> R.string.import_unreadable
            }
            Toast.makeText(this@MainActivity, message, Toast.LENGTH_LONG).show()
        }
    }
}
