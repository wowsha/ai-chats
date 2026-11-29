package com.wowsha.repilot

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

sealed class Screen {
    object Home : Screen()
    object Settings : Screen()
    data class EditCharacter(val id: String?) : Screen()
    data class Chat(val convId: String) : Screen()
    data class History(val personaId: String) : Screen()
    data class EditProvider(val id: String?) : Screen()
    data class CommunityCharacter(val remoteId: String) : Screen()
    data class Publish(val personaId: String) : Screen()
    object Welcome : Screen()
}

/** A simple back stack. */
class Nav {
    val stack = mutableStateListOf<Screen>(Screen.Home)

    /** Main screen tab: 0 = Explore, 1 = History. */
    var tab by mutableIntStateOf(1)

    /** True while moving deeper, false while going back. Used to pick the animation. */
    var forward = true

    val current: Screen get() = stack.last()

    fun push(screen: Screen) {
        forward = true
        stack.add(screen)
    }

    fun back() {
        if (stack.size > 1) {
            forward = false
            stack.removeAt(stack.lastIndex)
        }
    }

    fun home() {
        forward = false
        stack.clear()
        stack.add(Screen.Home)
    }

    fun openChat(convId: String) {
        forward = true
        stack.clear()
        stack.add(Screen.Home)
        stack.add(Screen.Chat(convId))
    }
}

@Composable
fun RepilotApp() {
    val nav = remember { Nav() }

    BackHandler(enabled = nav.stack.size > 1) { nav.back() }

    // The Surface sets the default icon and text color. Without it they render black,
    // which is invisible on the dark theme.
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        if (!AppState.welcomeSeen) {
            WelcomeScreen("Get started") { AppState.markWelcomeSeen() }
            return@Surface
        }
        AnimatedContent(
            targetState = nav.current,
            transitionSpec = {
                if (nav.forward) {
                    (slideInHorizontally(tween(300)) { it / 4 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { -it / 6 } + fadeOut(tween(200)))
                } else {
                    (slideInHorizontally(tween(300)) { -it / 6 } + fadeIn(tween(300))) togetherWith
                        (slideOutHorizontally(tween(300)) { it / 4 } + fadeOut(tween(200)))
                }
            },
            label = "screens"
        ) { screen ->
            when (screen) {
                Screen.Home -> MainScreen(nav)
                Screen.Settings -> SettingsScreen(nav)
                is Screen.EditCharacter -> CharacterEditorScreen(screen.id, nav)
                is Screen.Chat -> ChatScreen(screen.convId, nav)
                is Screen.History -> HistoryScreen(screen.personaId, nav)
                is Screen.EditProvider -> ProviderEditorScreen(screen.id, nav)
                is Screen.CommunityCharacter -> CommunityCharacterScreen(screen.remoteId, nav)
                is Screen.Publish -> PublishScreen(screen.personaId, nav)
                Screen.Welcome -> WelcomeScreen("Close") { nav.back() }
            }
        }
    }
}
