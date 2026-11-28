@file:OptIn(ExperimentalMaterial3Api::class)

package com.wowsha.repilot

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChatScreen(personaId: String, onBack: () -> Unit) {
    val persona = AppState.personaById(personaId) ?: return
    val messages = AppState.messagesFor(personaId)
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(personaId) {
        if (AppState.messagesFor(personaId).isEmpty() && persona.greeting.isNotBlank()) {
            AppState.appendMessage(
                personaId,
                ChatMessage(newId(), "assistant", persona.greeting, now())
            )
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        val cfg = AppState.activeProvider()
        if (cfg == null) {
            error = "Add an AI provider in Settings first."
            return
        }
        input = ""
        error = null
        AppState.appendMessage(personaId, ChatMessage(newId(), "user", text, now()))
        busy = true

        scope.launch {
            try {
                var current = AppState.personaById(personaId) ?: return@launch

                // Existing characters are researched once, before the first reply.
                if (current.isExisting && current.research == null) {
                    status = "Researching ${current.name}..."
                    val research = try {
                        withContext(Dispatchers.IO) {
                            Research.run(current, cfg, AppState.braveKey)
                        }
                    } catch (e: Exception) {
                        error = "Research failed: ${e.message}"
                        ""
                    }
                    AppState.upsertPersona(current.copy(research = research))
                    current = AppState.personaById(personaId) ?: current
                }

                status = "Thinking..."
                val history = AppState.messagesFor(personaId)
                    .takeLast(40)
                    .map { it.role to it.content }
                val reply = withContext(Dispatchers.IO) {
                    Api.chat(cfg, listOf("system" to current.systemPromptText()) + history)
                }
                AppState.appendMessage(personaId, ChatMessage(newId(), "assistant", reply, now()))
            } catch (e: Exception) {
                error = e.message ?: "Request failed"
            } finally {
                busy = false
                status = null
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(persona.name)
                        status?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        },
        bottomBar = {
            Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
                error?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Row(verticalAlignment = Alignment.Bottom) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("Message ${persona.name}") },
                        maxLines = 4
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = { send() },
                        enabled = !busy && input.isNotBlank()
                    ) { Text("Send") }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages, key = { it.id }) { m -> Bubble(m) }
        }
    }
}

@Composable
private fun Bubble(m: ChatMessage) {
    val isUser = m.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth(0.82f)
        ) {
            Text(
                m.content,
                modifier = Modifier.padding(12.dp),
                color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
