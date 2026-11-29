@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wowsha.repilot

import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.material3.Switch
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(nav: Nav) {
    var brave by remember { mutableStateOf(AppState.braveKey) }
    var confirmClear by remember { mutableStateOf(false) }
    val uriHandler = LocalUriHandler.current
    val themeOptions: List<Pair<String, String>> = listOf(
        Pair("system", "System"),
        Pair("light", "White"),
        Pair("dark", "Dark")
    )
    val activeId: String? = AppState.activeProvider()?.id

    ScreenBox {
        AppTopBar(title = "Settings", onBack = { nav.back() })

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Section("AI providers") {
                if (AppState.providers.isEmpty()) {
                    Text(
                        "No provider yet. Add one with your API key to start chatting.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                for (c in AppState.providers) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(
                            selected = c.id == activeId,
                            onClick = { AppState.setActiveProvider(c.id) }
                        )
                        Column(modifier = Modifier
                            .weight(1f)
                            .clickable { AppState.setActiveProvider(c.id) }) {
                            Text(c.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                c.model.ifBlank { "No model selected" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { nav.push(Screen.EditProvider(c.id)) }) { Text("Edit") }
                    }
                }
                GradientButton(text = "Add provider") { nav.push(Screen.EditProvider(null)) }
            }

            Section("Appearance") {
                Text("Theme", style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (option in themeOptions) {
                        FilterChip(
                            selected = AppState.themeMode == option.first,
                            onClick = { AppState.setTheme(option.first) },
                            label = { Text(option.second) }
                        )
                    }
                }
            }

            Section("Reading speed") {
                Text(
                    "Fast models can produce a whole reply in a second, which is hard to follow. " +
                        "This reveals the text at a readable pace. The reply is not slowed down for real, " +
                        "only what you see, and very long replies speed up gradually. Stop still works.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (option in READING_SPEEDS) {
                        FilterChip(
                            selected = AppState.readingSpeed == option.first,
                            onClick = { AppState.updateReadingSpeed(option.first) },
                            label = { Text(option.second) }
                        )
                    }
                }
            }

            Section("Font") {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (option in FONT_OPTIONS) {
                        FilterChip(
                            selected = AppState.fontId == option.first,
                            onClick = { AppState.setFont(option.first) },
                            label = { Text(option.second, fontFamily = fontFamilyFor(option.first)) }
                        )
                    }
                }
            }

            Section("Instructions") {
                Text(
                    "Rules sent with every chat, before the character details. Edit them to change " +
                        "how all characters write. Em dashes and en dashes are also removed from " +
                        "every reply automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = AppState.globalPrompt,
                    onValueChange = { AppState.updateGlobalPrompt(it) },
                    minLines = 8,
                    maxLines = 16,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { AppState.updateGlobalPrompt(DEFAULT_GLOBAL_PROMPT) },
                    enabled = AppState.globalPrompt != DEFAULT_GLOBAL_PROMPT,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Reset to default") }
            }

            Section("Web research") {
                Text(
                    "Used to look up existing characters before the first reply. " +
                        "DuckDuckGo is used by default and needs no key.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = brave,
                    onValueChange = { newValue ->
                        brave = newValue
                        AppState.updateBraveKey(newValue.trim())
                    },
                    label = { Text("Brave Search API key (optional)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Section("Community server (optional)") {
                CommunitySection(nav)
            }

            Section("Developer") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Nerd mode", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Shows what research searches and finds, and the speed and size " +
                                "(tokens per second, estimated tokens, time to first word) under each reply.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = AppState.nerdMode, onCheckedChange = { AppState.updateNerdMode(it) })
                }
            }

            Section("Data") {
                Text(
                    "Everything is stored on this device only. API keys are encrypted with the Android Keystore.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = { confirmClear = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete all chats", color = MaterialTheme.colorScheme.error) }
            }

            Section("About") {
                Text("Repilot 0.3.0", fontWeight = FontWeight.SemiBold)
                Text(
                    "Open source under the MIT license.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = { nav.push(Screen.Welcome) }) { Text("Privacy and welcome") }
                TextButton(onClick = { uriHandler.openUri("https://github.com/wowsha/ai-chats") }) {
                    Text("View on GitHub")
                }
            }

            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            title = "Delete all chats?",
            text = "Every chat with every character will be removed. Your characters and providers stay. This can't be undone.",
            confirmLabel = "Delete all",
            onConfirm = {
                AppState.clearAllChats()
                confirmClear = false
            },
            onDismiss = { confirmClear = false }
        )
    }
}

@Composable
fun ProviderEditorScreen(id: String?, nav: Nav) {
    val existing: ProviderConfig? = remember(id) {
        if (id == null) null else AppState.providers.firstOrNull { it.id == id }
    }
    val scope = rememberCoroutineScope()

    var presetId by remember { mutableStateOf(existing?.presetId ?: "openai") }
    var name by remember { mutableStateOf(existing?.name ?: "OpenAI") }
    var baseUrl by remember { mutableStateOf(existing?.baseUrl ?: PRESETS.first().baseUrl) }
    var apiKey by remember { mutableStateOf(existing?.apiKey ?: "") }
    var showKey by remember { mutableStateOf(false) }
    var model by remember { mutableStateOf(existing?.model ?: "") }
    var effort by remember { mutableStateOf(existing?.effort ?: "off") }
    var models by remember { mutableStateOf<List<ModelInfo>>(emptyList()) }
    var windowText by remember { mutableStateOf(if ((existing?.contextWindow ?: 0) > 0) existing!!.contextWindow.toString() else "") }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var info by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val shownModels: List<ModelInfo> = models
        .filter { it.id.contains(model, ignoreCase = true) }
        .take(60)
    val currentError: String? = error
    val currentInfo: String? = info

    ScreenBox {
        AppTopBar(
            title = if (existing == null) "New provider" else "Edit provider",
            onBack = { nav.back() }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("Preset", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (p in PRESETS) {
                    FilterChip(
                        selected = presetId == p.id,
                        onClick = {
                            presetId = p.id
                            name = p.name
                            baseUrl = p.baseUrl
                            models = emptyList()
                            info = null
                            error = null
                        },
                        label = { Text(p.name) }
                    )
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
                placeholder = { Text("https://example.com/v1") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it },
                label = { Text("API key") },
                singleLine = true,
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showKey = !showKey }) { Text(if (showKey) "Hide" else "Show") }
                },
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedButton(
                onClick = {
                    loading = true
                    error = null
                    info = null
                    val url = baseUrl.trim()
                    val key = apiKey.trim()
                    scope.launch {
                        try {
                            val list = withContext(Dispatchers.IO) { Api.listModels(url, key) }
                            models = list
                            info = "Found ${list.size} models. Tap one to select it."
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
            if (currentInfo != null) {
                Text(
                    currentInfo,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Model") },
                supportingText = { Text("Type a model name, or fetch the list above and tap one.") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (shownModels.isNotEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier
                            .heightIn(max = 240.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        for (m in shownModels) {
                            Text(
                                m.id,
                                fontWeight = if (m.id == model) FontWeight.Bold else FontWeight.Normal,
                                color = if (m.id == model) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        model = m.id
                                        if (m.contextLength != null) windowText = m.contextLength.toString()
                                    }
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = windowText,
                onValueChange = { v -> windowText = v.filter { it.isDigit() }.take(9) },
                label = { Text("Context window (tokens)") },
                supportingText = {
                    Text(
                        "Leave blank to guess (about ${"%,d".format(defaultContextWindow(model))} for this model). " +
                            "Repilot fits the chat to this size and summarizes old messages near the limit."
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )

            val style = thinkingStyle(
                ProviderConfig("", presetId, name, baseUrl, "", model, "off")
            )
            val choices = thinkingChoices(style)
            Text("Thinking", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                when (style) {
                    "nvidia" -> "NVIDIA NIM models have a thinking switch, not levels. Default sends nothing."
                    "anthropic" -> "Sent as an extended thinking budget (low 2k, medium 8k, high 16k tokens). Default sends nothing."
                    "openrouter" -> "Sent as OpenRouter's reasoning setting. Default sends nothing."
                    else -> "Sent as reasoning_effort. Default sends nothing. Only models that support thinking use it, so pick Default if you get an error."
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                for (c in choices) {
                    FilterChip(
                        selected = effort == c.first,
                        onClick = { effort = c.first },
                        label = { Text(c.second) }
                    )
                }
            }
            if (style != "nvidia") {
                OutlinedTextField(
                    value = if (choices.any { it.first == effort }) "" else effort,
                    onValueChange = { effort = it.trim().ifEmpty { "off" } },
                    label = { Text("Other value (optional)") },
                    supportingText = {
                        Text(
                            if (style == "anthropic") "A number sets the thinking budget in tokens."
                            else "For providers with their own levels, for example xhigh."
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            GradientButton(
                text = "Save",
                enabled = name.isNotBlank() && baseUrl.isNotBlank() && model.isNotBlank()
            ) {
                AppState.upsertProvider(
                    ProviderConfig(
                        id = existing?.id ?: newId(),
                        presetId = presetId,
                        name = name.trim(),
                        baseUrl = baseUrl.trim(),
                        apiKey = apiKey.trim(),
                        model = model.trim(),
                        effort = effort,
                        contextWindow = windowText.toIntOrNull() ?: 0
                    )
                )
                nav.back()
            }

            if (existing != null) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete provider", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    if (confirmDelete && existing != null) {
        ConfirmDialog(
            title = "Delete ${existing.name}?",
            text = "The saved API key will be removed from this device.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                AppState.deleteProvider(existing.id)
                nav.back()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun CommunitySection(nav: Nav) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(AppState.serverUrl) }
    var user by remember { mutableStateOf(AppState.serverUser) }
    var password by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    Text(
        "Share characters and discover other people's. Chats always stay on this device. " +
            "You can skip this and stay fully local.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    if (AppState.signedIn) {
        Text("Signed in as ${AppState.serverUser}", fontWeight = FontWeight.SemiBold)
        Text(
            AppState.serverUrl,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedButton(
            onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { Community.logout() }
                    AppState.setSession("", "")
                    password = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Sign out") }
        return
    }

    OutlinedTextField(
        value = url,
        onValueChange = { url = it },
        label = { Text("Server address") },
        placeholder = { Text("https://repilot.example.com") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = user,
        onValueChange = { user = it },
        label = { Text("Username") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = password,
        onValueChange = { password = it },
        label = { Text("Password (8 or more characters)") },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        modifier = Modifier.fillMaxWidth()
    )
    val e = error
    if (e != null) Text(e, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (create in listOf(false, true)) {
            OutlinedButton(
                onClick = {
                    busy = true
                    error = null
                    scope.launch {
                        try {
                            val base = Community.normalizeUrl(url)
                            val result = withContext(Dispatchers.IO) {
                                if (create) Community.register(base, user, password)
                                else Community.login(base, user, password)
                            }
                            AppState.setServer(base)
                            AppState.setSession(result.first, result.second)
                            url = base
                            password = ""
                            android.widget.Toast.makeText(ctx, "Signed in as ${result.first}", android.widget.Toast.LENGTH_SHORT).show()
                        } catch (ex: Exception) {
                            error = ex.message ?: "Could not connect"
                        } finally {
                            busy = false
                        }
                    }
                },
                enabled = !busy && url.isNotBlank() && user.isNotBlank() && password.isNotEmpty(),
                modifier = Modifier.weight(1f)
            ) { Text(if (create) "Create account" else "Sign in") }
        }
    }
    OutlinedButton(
        onClick = {
            try {
                AppState.setServer(Community.normalizeUrl(url))
                error = null
            } catch (ex: Exception) {
                error = ex.message
            }
        },
        enabled = url.isNotBlank(),
        modifier = Modifier.fillMaxWidth()
    ) { Text("Only browse (no account)") }
    if (AppState.serverUrl.isNotBlank()) {
        TextButton(onClick = {
            AppState.setServer("")
            url = ""
        }) { Text("Remove server") }
    }
}
