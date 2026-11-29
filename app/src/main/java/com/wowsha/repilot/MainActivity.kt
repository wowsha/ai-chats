package com.wowsha.repilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppState.init(applicationContext)
        setContent {
            RepilotTheme(AppState.themeMode, AppState.fontId) {
                // Show nothing for the brief moment while the database loads.
                if (AppState.loaded) {
                    RepilotApp()
                }
            }
        }
    }
}
