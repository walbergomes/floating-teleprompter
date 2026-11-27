package com.floatingteleprompter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.saveable.rememberSaveable
import com.floatingteleprompter.permissions.AppPermissions
import com.floatingteleprompter.ui.navigation.AppNavHost
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var appPermissions: AppPermissions

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TeleprompterTheme {
                // Decided once per launch and kept across rotation, so granting the permission while on the
                // onboarding doesn't swap the start screen underneath the user.
                val startWithOnboarding = rememberSaveable { !appPermissions.canDrawOverlays() }
                AppNavHost(startWithOnboarding = startWithOnboarding)
            }
        }
    }
}
