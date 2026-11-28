@file:OptIn(ExperimentalMaterial3Api::class)

package com.wowsha.repilot

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChoiceButton(label: String, selected: Boolean, onClick: () -> Unit) {
    if (selected) {
        Button(onClick = onClick) { Text(label) }
    } else {
        OutlinedButton(onClick = onClick) { Text(label) }
    }
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit
) {
    var brave by remember { mutableStateOf(AppState.braveKey) }
    val themeOptions: List<Pair<String, String>> = listOf(
        Pair("system", "System"),
        Pair("light", "White"),
        Pair("dark", "Dark")
    )
    val activeId: String? = AppState.activeProvider()?.id

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = { TextButton(onClick = onBack) { Text("Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Theme", style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (option in themeOptions) {
                    ChoiceButton(option.second, AppState.themeMode == option.first) {
                        AppState.setTheme(option.first)
                    }
                }
            }

            HorizontalDivider()

            Text("Web search", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(
                value = brave,
                onValueChange = { newValue ->
                    brave = newValue
                    AppState.updateBraveKey(newValue.trim())
                },
                label = { Text("Brave Search API key (optional)") },
                supportingText = { Text("Leave empty to use DuckDuckGo, which needs no key.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            HorizontalDivider()

            Text("AI providers", style = MaterialTheme.typography.titleMedium)
            if (AppState.providers.isEmpty()) {
                Text(
                    "No providers yet. Add one to start chatting.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            for (c in AppState.providers) {
                val activeMark = if (c.id == activeId) "  (active)" else ""
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(c.name + activeMark)
                        Text(
                            c.model.ifBlank { "No model selected" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { AppState.setActiveProvider(c.id) }) { Text("Use") }
                    TextButton(onClick = { onEditProvider(c.id) }) { Text("Edit") }
                }
            }
            Button(onClick = onAddProvider, modifier = Modifier.fillMaxWidth()) {
                Text("Add provider")
            }
        }
    }
}

@Composable
fun ProviderEditorScreen(id: String?, onDone: () -> Unit) {
    val existing: ProviderConfig? = remember(id) {
        if (id == null) null else AppState.providers.firstOrNull { it.id == id }
    }
    val scope = rememberCoroutineScope()

    var presetId by remember { mutableStateOf(existing?.presetId ?: "openai") }
    var name by remember { mutableStateOf(existing?.name ?: "OpenAI") }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: PRESETS.first().baseUrl) }
    var apiKey by remember { mutableStateOf(existing?.apiKey ?: "") }
    var model by remember { mutableStateOf(existing?.model ?: "") }
    var effort by remember { mutableStateOf(existing?.effort ?: "off") }
    var models by remember { mutableStateOf<List<String>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    val shownModels: List<String> = models
        .filter { it.contains(model, ignoreCase = true) }
        .take(40)
    val currentError: String? = error

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New provider" else "Edit provider") },
                navigationIcon = { TextButton(onClick = onDone) { Text("Back") } }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Preset", style = MaterialTheme.typography.titleSmall)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (p in PRESETS) {
                    ChoiceButton(p.name, presetId == p.id) {
                        presetId = p.id
                        name = p.name
                        baseUrl = p.baseUrl
                        models = emptyList()
                    }
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = baseUrl,
                onValueChange = { baseUrl = it },
                label = { Text("Base URL (OpenAI-compatible)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API key") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = {
                    loading = true
                    error = null
                    val url = baseUrl.trim()
                    val key = apiKey.trim()
                    scope.launch {
                        try {
                            models = withContext(Dispatchers.IO) { Api.listModels(url, key) }
                        } catch (e: Exception) {
                            error = e.message ?: "Could not load models"
                        } finally {
                            loading = false
                        }
                    }
                },
                enabled = !loading && baseUrl.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text(if (loading) "Loading models..." else "Fetch models") }

            if (currentError != null) {
                Text(
                    currentError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (shownModels.isNotEmpty()) {
                Text("Tap a model", style = MaterialTheme.typography.bodySmall)
                for (m in shownModels) {
                    TextButton(onClick = { model = m }) { Text(m) }
                }
            }

            if (supportsThinking(model)) {
                Text("Thinking", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    for (e in EFFORTS) {
                        ChoiceButton(e.replaceFirstChar { it.uppercase() }, effort == e) {
                            effort = e
                        }
                    }
                }
            }

            Button(
                onClick = {
                    AppState.upsertProvider(
                        ProviderConfig(
                            id = existing?.id ?: newId(),
                            presetId = presetId,
                            name = name.trim(),
                            baseUrl = baseUrl.trim(),
                            apiKey = apiKey.trim(),
                            model = model.trim(),
                            effort = if (supportsThinking(model)) effort else "off"
                        )
                    )
                    onDone()
                },
                enabled = name.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save") }

            if (existing != null) {
                OutlinedButton(
                    onClick = {
                        AppState.deleteProvider(existing.id)
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete provider") }
            }
        }
    }
}
