package com.wowsha.repilot

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

sealed class Screen {
    object Home : Screen()
    object Settings : Screen()
    data class EditCharacter(val id: String?) : Screen()
    data class Chat(val personaId: String) : Screen()
    data class EditProvider(val id: String?) : Screen()
}

@Composable
fun RepilotApp() {
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }

    BackHandler(enabled = screen != Screen.Home) {
        screen = when (screen) {
            is Screen.EditProvider -> Screen.Settings
            else -> Screen.Home
        }
    }

    when (val s = screen) {
        Screen.Home -> HomeScreen(
            onChat = { screen = Screen.Chat(it) },
            onNew = { screen = Screen.EditCharacter(null) },
            onEdit = { screen = Screen.EditCharacter(it) },
            onSettings = { screen = Screen.Settings }
        )
        is Screen.EditCharacter -> CharacterEditorScreen(s.id) { screen = Screen.Home }
        is Screen.Chat -> ChatScreen(s.personaId) { screen = Screen.Home }
        Screen.Settings -> SettingsScreen(
            onBack = { screen = Screen.Home },
            onAddProvider = { screen = Screen.EditProvider(null) },
            onEditProvider = { screen = Screen.EditProvider(it) }
        )
        is Screen.EditProvider -> ProviderEditorScreen(s.id) { screen = Screen.Settings }
    }
}
