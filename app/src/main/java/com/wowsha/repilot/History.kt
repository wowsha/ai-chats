@file:OptIn(ExperimentalMaterial3Api::class)

package com.wowsha.repilot

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** All chats with one character. Open one, start a new one, or delete old ones. */
@Composable
fun HistoryScreen(personaId: String, nav: Nav) {
    val persona = AppState.personaById(personaId)
    if (persona == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val conversations = AppState.conversationsFor(personaId)
    var toDelete by remember { mutableStateOf<Conversation?>(null) }
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    ScreenBox {
        AppTopBar(
            title = "Chats",
            subtitle = persona.name,
            onBack = { nav.back() },
            leading = { Avatar(persona.name, persona.avatarPath, 38.dp) },
            actions = {
                IconButton(onClick = { nav.openChat(AppState.newConversation(personaId)) }) {
                    Icon(Icons.Default.Add, contentDescription = "New chat")
                }
            }
        )

        if (conversations.isEmpty()) {
            EmptyState(
                icon = Icons.Default.Star,
                title = "No chats yet",
                body = "Start a conversation with ${persona.name}.",
                actionLabel = "New chat",
                onAction = { nav.openChat(AppState.newConversation(personaId)) },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 8.dp,
                    bottom = 24.dp + bottomInset
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(conversations, key = { it.id }) { c ->
                    ConversationRow(
                        conversation = c,
                        modifier = Modifier.animateItem(),
                        onOpen = { nav.openChat(c.id) },
                        onDelete = { toDelete = c }
                    )
                }
            }
        }
    }

    val target = toDelete
    if (target != null) {
        ConfirmDialog(
            title = "Delete this chat?",
            text = "\"${target.title}\" and all its messages will be removed. This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                AppState.deleteConversation(target.id)
                toDelete = null
            },
            onDismiss = { toDelete = null }
        )
    }
}

@Composable
private fun ConversationRow(
    conversation: Conversation,
    modifier: Modifier,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    val last = conversation.messages.lastOrNull()
    val preview = last?.let {
        (if (it.role == "user") "You: " else "") + it.content.replace("*", "").replace("\n", " ")
    } ?: "Empty chat"

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .clickable(onClick = onOpen)
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    conversation.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    preview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${conversation.messages.size} messages · ${relativeTime(conversation.updatedAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Delete chat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
