@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.wowsha.repilot

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

@Composable
fun HomeScreen(nav: Nav) {
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var toDelete by remember { mutableStateOf<Persona?>(null) }
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) { withContext(Dispatchers.IO) { Community.checkUpdates() } }
    val fabExpanded by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 60 }
    }

    val rows = AppState.personas
        .map { p -> Triple(p, AppState.latestConversation(p.id), AppState.conversationsFor(p.id).size) }
        .filter {
            query.isBlank() ||
                it.first.name.contains(query, ignoreCase = true) ||
                it.first.description.contains(query, ignoreCase = true)
        }
        .sortedByDescending { maxOf(it.second?.updatedAt ?: 0L, it.first.createdAt) }

    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(modifier = Modifier.weight(1f)) { LogoEasterEgg() }
                IconButton(onClick = {
                    searching = !searching
                    if (!searching) query = ""
                }) { Icon(Icons.Default.Search, contentDescription = "Search") }
                IconButton(onClick = { nav.push(Screen.Settings) }) {
                    Icon(Icons.Default.Settings, contentDescription = "Settings")
                }
            }

            AnimatedVisibility(visible = searching) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("Search characters") },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }

            if (AppState.providers.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .clickable { nav.push(Screen.Settings) }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Connect an AI provider",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            "Add your API key to start chatting.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Text(
                        "Set up",
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (rows.isEmpty()) {
                if (AppState.personas.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.Person,
                        title = "Create your first character",
                        body = "Make an original character, or pick an existing one and Repilot will research them first.",
                        actionLabel = "New character",
                        onAction = { nav.push(Screen.EditCharacter(null)) }
                    )
                } else {
                    EmptyState(
                        icon = Icons.Default.Search,
                        title = "No matches",
                        body = "No character matches \"$query\"."
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 8.dp,
                        bottom = 16.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(rows, key = { it.first.id }) { row ->
                        val persona = row.first
                        CharacterRow(
                            persona = persona,
                            last = row.second,
                            count = row.third,
                            modifier = Modifier.animateItem(),
                            onOpen = {
                                val id = AppState.latestConversation(persona.id)?.id
                                    ?: AppState.newConversation(persona.id)
                                nav.openChat(id)
                            },
                            update = Community.hasUpdate(persona),
                            onCommunity = persona.remoteId?.let { rid -> { nav.push(Screen.CommunityCharacter(rid)) } },
                            onHistory = { nav.push(Screen.History(persona.id)) },
                            onEdit = { nav.push(Screen.EditCharacter(persona.id)) },
                            onDelete = { toDelete = persona }
                        )
                    }
                }
            }
        }

    }

    val target = toDelete
    if (target != null) {
        val chats = AppState.conversationsFor(target.id).size
        ConfirmDialog(
            title = "Delete ${target.name}?",
            text = if (chats > 0) "This also deletes $chats chat(s) with ${target.name}. This can't be undone."
            else "This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                AppState.deletePersona(target.id)
                toDelete = null
            },
            onDismiss = { toDelete = null }
        )
    }
}

@Composable
private fun CharacterRow(
    persona: Persona,
    last: Conversation?,
    count: Int,
    modifier: Modifier,
    update: Boolean,
    onCommunity: (() -> Unit)?,
    onOpen: () -> Unit,
    onHistory: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val lastMessage = last?.messages?.lastOrNull()
    val preview = when {
        lastMessage != null ->
            (if (lastMessage.role == "user") "You: " else "") +
                lastMessage.content.replace("*", "").replace("\n", " ")
        persona.description.isNotBlank() -> persona.description
        else -> "Tap to start chatting"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(start = 14.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(persona.name, persona.avatarPath, 56.dp)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        persona.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (last != null) {
                        Text(
                            relativeTime(last.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (update) {
                    Text(
                        "New version available",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (count > 1) {
                    Text(
                        "$count chats",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Box {
                IconButton(onClick = { menu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Chat history") }, onClick = {
                        menu = false
                        onHistory()
                    })
                    if (onCommunity != null) {
                        DropdownMenuItem(text = { Text("Community page and versions") }, onClick = {
                            menu = false
                            onCommunity()
                        })
                    }
                    DropdownMenuItem(text = { Text("Edit character") }, onClick = {
                        menu = false
                        onEdit()
                    })
                    DropdownMenuItem(
                        text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                        onClick = {
                            menu = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}
