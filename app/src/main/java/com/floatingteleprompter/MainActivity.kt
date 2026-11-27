package com.floatingteleprompter

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.floatingteleprompter.ui.scripts.ScriptListScreen
import com.floatingteleprompter.ui.theme.TeleprompterTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TeleprompterTheme {
                ScriptListScreen()
            }
        }
    }
}
