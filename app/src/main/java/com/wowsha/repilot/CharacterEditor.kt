@file:OptIn(ExperimentalMaterial3Api::class)

package com.wowsha.repilot

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun CharacterEditorScreen(id: String?, nav: Nav) {
    val existing: Persona? = remember(id) { if (id == null) null else AppState.personaById(id) }
    val ctx = LocalContext.current

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var personality by remember { mutableStateOf(existing?.personality ?: "") }
    var greeting by remember { mutableStateOf(existing?.greeting ?: "") }
    var exampleDialogue by remember { mutableStateOf(existing?.exampleDialogue ?: "") }
    var systemPrompt by remember { mutableStateOf(existing?.systemPrompt ?: "") }
    var isExisting by remember { mutableStateOf(existing?.isExisting ?: false) }
    var avatarPath by remember { mutableStateOf(existing?.avatarPath) }
    var allowForking by remember { mutableStateOf<Boolean?>(if (existing != null) existing.allowForking else null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val saved = saveAvatar(ctx, uri)
            if (saved != null) avatarPath = saved
        }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            val card = CardImport.read(ctx, uri)
            if (card == null) {
                Toast.makeText(
                    ctx,
                    "Could not read that file. Use a character card (.png or .json).",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                name = card.name
                description = card.description
                personality = card.personality
                greeting = card.greeting
                exampleDialogue = card.exampleDialogue
                systemPrompt = card.systemPrompt
                if (card.avatarPath != null) avatarPath = card.avatarPath
                Toast.makeText(ctx, "Imported ${card.name}. Review it, then save.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun buildPersona(): Persona {
        val trimmedName = name.trim()
        val keepResearch = existing != null && existing.name == trimmedName
        val fields = Persona(
            id = existing?.id ?: newId(),
            name = trimmedName,
            avatarPath = avatarPath,
            description = description.trim(),
            personality = personality.trim(),
            greeting = greeting.trim(),
            exampleDialogue = exampleDialogue.trim(),
            systemPrompt = systemPrompt.trim(),
            isExisting = isExisting,
            research = if (isExisting && keepResearch) existing?.research else null,
            createdAt = existing?.createdAt ?: now(),
            allowForking = allowForking ?: false
        )
        // Keep the community link when editing a shared or downloaded character.
        return if (existing == null) fields else existing.copy(
            name = fields.name, avatarPath = fields.avatarPath, description = fields.description,
            personality = fields.personality, greeting = fields.greeting,
            exampleDialogue = fields.exampleDialogue, systemPrompt = fields.systemPrompt,
            isExisting = fields.isExisting, research = fields.research,
            allowForking = if (existing.remoteId != null && !existing.isMine) existing.allowForking else fields.allowForking
        )
    }

    val canSave = name.isNotBlank() && (existing != null || allowForking != null)

    fun save() {
        val persona = buildPersona()
        AppState.upsertPersona(persona)
        if (existing == null) {
            nav.openChat(AppState.newConversation(persona.id))
        } else {
            nav.back()
        }
    }

    ScreenBox {
        AppTopBar(
            title = if (existing == null) "New character" else "Edit character",
            onBack = { nav.back() },
            actions = {
                TextButton(onClick = { save() }, enabled = canSave) { Text("Save") }
            }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box {
                    Avatar(
                        name.ifBlank { "?" },
                        avatarPath,
                        104.dp,
                        Modifier.clickable {
                            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Edit,
                            contentDescription = "Choose picture",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (existing == null) {
                OutlinedButton(
                    onClick = { importer.launch("*/*") },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Import a character card (.png or .json)") }
            }

            Text("Who is this?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ChoiceCard(
                    title = "Original",
                    body = "A new character you made up.",
                    selected = !isExisting,
                    modifier = Modifier.weight(1f)
                ) { isExisting = false }
                ChoiceCard(
                    title = "Existing",
                    body = "A real or fictional character. Repilot researches them on the web first.",
                    selected = isExisting,
                    modifier = Modifier.weight(1f)
                ) { isExisting = true }
            }

            if (existing == null || existing.remoteId == null || existing.isMine) {
                Text("Allow forking?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    ChoiceCard(
                        title = "Yes",
                        body = "If you share this character, others may make their own copy and change it.",
                        selected = allowForking == true,
                        modifier = Modifier.weight(1f)
                    ) { allowForking = true }
                    ChoiceCard(
                        title = "No",
                        body = "If you share it, people can chat with it but not copy it.",
                        selected = allowForking == false,
                        modifier = Modifier.weight(1f)
                    ) { allowForking = false }
                }
                if (allowForking == null) {
                    Text(
                        "Choose one to continue. It only matters if you share the character.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
                value = description,
                onValueChange = { description = it },
                label = { Text("Description") },
                supportingText = { Text("Who they are, in a sentence or two.") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = personality,
                onValueChange = { personality = it },
                label = { Text("Personality") },
                supportingText = { Text("How they talk and behave.") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = greeting,
                onValueChange = { greeting = it },
                label = { Text("Greeting message") },
                supportingText = { Text("The first message in every new chat.") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = exampleDialogue,
                onValueChange = { exampleDialogue = it },
                label = { Text("Example dialogue (optional)") },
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

            GradientButton(text = "Save", enabled = canSave) { save() }

            if (existing != null && (existing.remoteId == null || existing.isMine)) {
                OutlinedButton(
                    onClick = {
                        val p = buildPersona()
                        AppState.upsertPersona(p)
                        nav.push(Screen.Publish(p.id))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (existing.remoteId == null) "Share to the community" else "Publish a new version") }
            }

            if (existing != null) {
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Delete character", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }

    if (confirmDelete && existing != null) {
        val chats = AppState.conversationsFor(existing.id).size
        ConfirmDialog(
            title = "Delete ${existing.name}?",
            text = if (chats > 0) "This also deletes $chats chat(s). This can't be undone."
            else "This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                confirmDelete = false
                AppState.deletePersona(existing.id)
                nav.home()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun ChoiceCard(
    title: String,
    body: String,
    selected: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val border = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
        border = border
    ) {
        Column(
            modifier = Modifier
                .clickable(onClick = onClick)
                .padding(14.dp)
        ) {
            Text(
                title,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
            )
            Text(
                body,
                style = MaterialTheme.typography.bodySmall,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
