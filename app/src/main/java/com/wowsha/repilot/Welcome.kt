package com.wowsha.repilot

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
private fun Point(title: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** First run screen, also reachable from Settings. [onDone] closes it. */
@Composable
fun WelcomeScreen(buttonLabel: String, onDone: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            LogoEasterEgg()
            Text(
                "Chat with characters, on your terms.",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Point(
                "We don't read your data",
                "Repilot has no analytics and no account of its own. Your chats, characters and settings are stored on this device. API keys are encrypted with the Android Keystore."
            )
            Point(
                "Open source",
                "Repilot is MIT licensed and the code is public at github.com/wowsha/ai-chats, so anyone can check what it does."
            )
            Point(
                "Your AI provider is different",
                "Repilot does not read your messages, but your messages are sent to the AI provider you choose so it can reply. What that provider does with them depends on the provider, so check their privacy policy."
            )
            Point(
                "Web research",
                "For existing characters, the character's name is sent to DuckDuckGo and Wikipedia (or Brave if you add a key) to look them up."
            )
            Point(
                "The community server is optional",
                "You can stay fully local. If you connect a server, characters you choose to share are stored there and are visible to others. Chats are never uploaded, they stay on your device. A server you join has its own operator and rules."
            )
            Spacer(Modifier.height(8.dp))
        }
        Column(Modifier.padding(horizontal = 24.dp, vertical = 12.dp)) {
            GradientButton(text = buttonLabel, onClick = onDone)
        }
    }
}
