package com.wowsha.repilot

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        AppState.init(File(filesDir, "data.json"))
        setContent {
            RepilotTheme(AppState.themeMode) {
                RepilotApp()
            }
        }
    }
}
