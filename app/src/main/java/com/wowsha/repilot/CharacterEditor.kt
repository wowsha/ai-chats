@file:OptIn(ExperimentalMaterial3Api::class)

package com.wowsha.repilot

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File

@Composable
fun CharacterEditorScreen(id: String?, onDone: () -> Unit) {
    val existing = remember(id) { id?.let { AppState.personaById(it) } }
    val ctx = LocalContext.current

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var personality by remember { mutableStateOf(existing?.personality ?: "") }
    var greeting by remember { mutableStateOf(existing?.greeting ?: "") }
    var exampleDialogue by remember { mutableStateOf(existing?.exampleDialogue ?: "") }
    var systemPrompt by remember { mutableStateOf(existing?.systemPrompt ?: "") }
    var isExisting by remember { mutableStateOf(existing?.isExisting ?: false) }
    var avatarPath by remember { mutableStateOf(existing?.avatarPath) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val out = File(ctx.filesDir, "avatars/${newId()}.jpg")
            out.parentFile?.mkdirs()
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                out.outputStream().use { input.copyTo(it) }
            }
            avatarPath = out.absolutePath
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (existing == null) "New character" else "Edit character") },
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
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(name.ifBlank { "?" }, avatarPath, 80.dp)
                Spacer(Modifier.width(12.dp))
                OutlinedButton(onClick = { picker.launch("image/*") }) { Text("Choose picture") }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text("Personality") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = greeting,
                onValueChange = { greeting = it },
                label = { Text("Greeting message") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = exampleDialogue,
                onValueChange = { exampleDialogue = it },
                label = { Text("Example dialogue") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = systemPrompt,
                onValueChange = { systemPrompt = it },
                label = { Text("Extra instructions (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Existing character")
                    Text(
                        "Research this character on the web before the first message",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = isExisting, onCheckedChange = { isExisting = it })
            }

            Button(
                onClick = {
                    val trimmedName = name.trim()
                    val keepResearch = existing != null && existing.name == trimmedName
                    AppState.upsertPersona(
                        Persona(
                            id = existing?.id ?: newId(),
                            name = trimmedName,
                            avatarPath = avatarPath,
                            description = description.trim(),
                            personality = personality.trim(),
                            greeting = greeting.trim(),
                            exampleDialogue = exampleDialogue.trim(),
                            systemPrompt = systemPrompt.trim(),
                            isExisting = isExisting,
                            research = if (isExisting && keepResearch) existing?.research else null
                        )
                    )
                    onDone()
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("Save") }

            if (existing != null) {
                OutlinedButton(
                    onClick = {
                        AppState.deletePersona(existing.id)
                        onDone()
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete character") }
            }
        }
    }
}
