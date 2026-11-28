@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)

package com.wowsha.repilot

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable
fun ChatScreen(convId: String, nav: Nav) {
    val conv = AppState.conversation(convId)
    val persona = if (conv == null) null else AppState.personaById(conv.personaId)
    if (conv == null || persona == null) {
        // The chat or character was deleted. Leave this screen.
        LaunchedEffect(Unit) { nav.back() }
        return
    }

    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val clipboard = LocalClipboardManager.current

    var input by rememberSaveable(convId) { mutableStateOf("") }
    var menuOpen by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }

    val streamingText: String? = Generator.streaming[convId]
    val streamId: String? = Generator.streamIds[convId]
    val busy = streamingText != null
    val status: String? = Generator.status[convId]
    val error: String? = Generator.errors[convId]
    val provider = AppState.activeProvider()

    val messages = conv.messages
    val lastRole = messages.lastOrNull()?.role
    val needsReply = !busy && lastRole == "user"
    val bannerText: String? = error ?: if (needsReply) "No reply yet." else null
    val canRetry = provider != null && (lastRole == "user" || messages.size >= 2)
    val lastAssistantId: String? =
        if (!busy && lastRole == "assistant" && messages.size >= 2) messages.last().id else null
    val showJump by remember { derivedStateOf { listState.firstVisibleItemIndex > 3 } }

    LaunchedEffect(messages.size) { listState.animateScrollToItem(0) }

    fun send() {
        val text = input.trim()
        if (text.isEmpty() || busy) return
        input = ""
        AppState.appendMessage(convId, ChatMessage(newId(), "user", text, now()))
        Generator.start(convId)
    }

    fun retry() {
        if (lastRole == "assistant" && messages.size >= 2) {
            AppState.deleteMessage(convId, messages.last().id)
        }
        Generator.start(convId)
    }

    ScreenBox(ime = false) {
        AppTopBar(
            title = persona.name,
            subtitle = status ?: if (busy) "typing..." else conv.title,
            onBack = { nav.back() },
            leading = {
                Avatar(
                    persona.name,
                    persona.avatarPath,
                    38.dp,
                    Modifier.clickable { nav.push(Screen.EditCharacter(persona.id)) }
                )
            },
            actions = {
                IconButton(onClick = {
                    val id = AppState.newConversation(persona.id)
                    if (id == convId) {
                        Toast.makeText(ctx, "This is already a fresh chat", Toast.LENGTH_SHORT).show()
                    } else {
                        nav.openChat(id)
                    }
                }) { Icon(Icons.Default.Add, contentDescription = "New chat") }
                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(text = { Text("Chat history") }, onClick = {
                            menuOpen = false
                            nav.push(Screen.History(persona.id))
                        })
                        DropdownMenuItem(text = { Text("Rename chat") }, onClick = {
                            menuOpen = false
                            showRename = true
                        })
                        DropdownMenuItem(text = { Text("Edit character") }, onClick = {
                            menuOpen = false
                            nav.push(Screen.EditCharacter(persona.id))
                        })
                        if (persona.isExisting) {
                            DropdownMenuItem(text = { Text("Refresh research") }, onClick = {
                                menuOpen = false
                                AppState.upsertPersona(persona.copy(research = null))
                                Toast.makeText(ctx, "Research will run before the next reply", Toast.LENGTH_SHORT).show()
                            })
                        }
                        DropdownMenuItem(
                            text = { Text("Delete this chat", color = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menuOpen = false
                                showDelete = true
                            }
                        )
                    }
                }
            }
        )

        Box(modifier = Modifier
            .weight(1f)
            .fillMaxWidth()) {
            LazyColumn(
                state = listState,
                reverseLayout = true,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (bannerText != null) {
                    item(key = "banner") {
                        ReplyBanner(
                            message = bannerText,
                            canRetry = canRetry,
                            needsProvider = provider == null,
                            onRetry = { retry() },
                            onDismiss = { Generator.errors.remove(convId) },
                            onSettings = { nav.push(Screen.Settings) }
                        )
                    }
                }
                if (busy && streamId != null) {
                    item(key = streamId) {
                        MessageBubble(
                            m = ChatMessage(streamId, "assistant", streamingText ?: "", 0L),
                            persona = persona,
                            status = status,
                            animateIn = true,
                            interactive = false,
                            canRegenerate = false,
                            onCopy = {},
                            onDelete = {},
                            onRegenerate = {}
                        )
                    }
                }
                items(messages.asReversed(), key = { it.id }) { m ->
                    MessageBubble(
                        m = m,
                        persona = persona,
                        status = null,
                        animateIn = false,
                        interactive = true,
                        canRegenerate = m.id == lastAssistantId,
                        onCopy = { clipboard.setText(AnnotatedString(m.content)) },
                        onDelete = { AppState.deleteMessage(convId, m.id) },
                        onRegenerate = { retry() }
                    )
                }
                item(key = "header") {
                    CharacterHeader(
                        persona = persona,
                        modelLabel = provider?.let { it.name + " · " + it.model.ifBlank { "no model" } }
                    )
                }
            }

            JumpButton(
                visible = showJump,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                onClick = { scope.launch { listState.animateScrollToItem(0) } }
            )
        }

        ChatInput(
            value = input,
            onChange = { input = it },
            hint = "Message ${persona.name}",
            busy = busy,
            onSend = { send() },
            onStop = { Generator.stop(convId) }
        )
    }

    if (showRename) {
        TextInputDialog(
            title = "Rename chat",
            initial = conv.title,
            onConfirm = {
                AppState.renameConversation(convId, it)
                showRename = false
            },
            onDismiss = { showRename = false }
        )
    }
    if (showDelete) {
        ConfirmDialog(
            title = "Delete this chat?",
            text = "All messages in this chat will be removed. This can't be undone.",
            confirmLabel = "Delete",
            onConfirm = {
                showDelete = false
                AppState.deleteConversation(convId)
            },
            onDismiss = { showDelete = false }
        )
    }
}

@Composable
private fun JumpButton(visible: Boolean, modifier: Modifier, onClick: () -> Unit) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn() + scaleIn(),
        exit = fadeOut() + scaleOut()
    ) {
        Box(
            modifier = Modifier
                .shadow(6.dp, CircleShape)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface)
                .clickable(onClick = onClick)
                .size(40.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.KeyboardArrowDown, contentDescription = "Jump to latest")
        }
    }
}

@Composable
private fun MessageBubble(
    m: ChatMessage,
    persona: Persona,
    status: String?,
    animateIn: Boolean,
    interactive: Boolean,
    canRegenerate: Boolean,
    onCopy: () -> Unit,
    onDelete: () -> Unit,
    onRegenerate: () -> Unit
) {
    val isUser = m.role == "user"
    val fresh = remember { animateIn || (isUser && now() - m.createdAt < 1500) }
    var shown by remember { mutableStateOf(!fresh) }
    LaunchedEffect(Unit) { shown = true }
    var menu by remember { mutableStateOf(false) }

    val maxWidth = (LocalConfiguration.current.screenWidthDp * 0.78f).dp
    val shape = if (isUser) {
        RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp)
    } else {
        RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp)
    }
    val background: Brush = SolidColor(
        if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    )
    val textColor = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(220)) +
            slideInVertically(tween(280)) { it / 3 } +
            scaleIn(tween(280), initialScale = 0.92f, transformOrigin = TransformOrigin(if (isUser) 1f else 0f, 1f))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
            verticalAlignment = Alignment.Bottom
        ) {
            if (!isUser) {
                Avatar(persona.name, persona.avatarPath, 30.dp)
                Spacer(Modifier.width(8.dp))
            }
            Box {
                Box(
                    modifier = Modifier
                        .widthIn(max = maxWidth)
                        .clip(shape)
                        .background(background)
                        .combinedClickable(
                            enabled = interactive,
                            onClick = {},
                            onLongClick = { menu = true }
                        )
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    if (m.content.isBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TypingDots(MaterialTheme.colorScheme.onSurfaceVariant)
                            if (status != null) {
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    status,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        Text(
                            text = renderMarkdown(m.content),
                            color = textColor,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    DropdownMenuItem(text = { Text("Copy") }, onClick = {
                        menu = false
                        onCopy()
                    })
                    if (canRegenerate) {
                        DropdownMenuItem(text = { Text("Regenerate") }, onClick = {
                            menu = false
                            onRegenerate()
                        })
                    }
                    DropdownMenuItem(
                        text = { Text("Delete message", color = MaterialTheme.colorScheme.error) },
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

@Composable
private fun CharacterHeader(persona: Persona, modelLabel: String?) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Avatar(persona.name, persona.avatarPath, 88.dp)
        Spacer(Modifier.size(12.dp))
        Text(
            persona.name,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        if (persona.description.isNotBlank()) {
            Text(
                persona.description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 4,
                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 4.dp)
            )
        }
        val chips = buildList {
            if (persona.isExisting) {
                add(
                    if (!persona.research.isNullOrBlank()) "Researched from the web"
                    else "Will research before the first reply"
                )
            }
            if (modelLabel != null) add(modelLabel)
        }
        for (label in chips) {
            Spacer(Modifier.size(8.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            )
        }
    }
}

@Composable
private fun ReplyBanner(
    message: String,
    canRetry: Boolean,
    needsProvider: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
        Row {
            if (needsProvider) {
                TextButton(onClick = onSettings) { Text("Open settings") }
            }
            if (canRetry) {
                TextButton(onClick = onRetry) { Text("Retry") }
            }
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

@Composable
private fun ChatInput(
    value: String,
    onChange: (String) -> Unit,
    hint: String,
    busy: Boolean,
    onSend: () -> Unit,
    onStop: () -> Unit
) {
    val canSend = value.isNotBlank()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            if (value.isEmpty()) {
                Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )
        }
        Spacer(Modifier.width(8.dp))
        SendButton(busy = busy, canSend = canSend, onSend = onSend, onStop = onStop)
    }
}

@Composable
private fun SendButton(busy: Boolean, canSend: Boolean, onSend: () -> Unit, onStop: () -> Unit) {
    val active = busy || canSend
    val scale by animateFloatAsState(if (active) 1f else 0.9f, label = "sendScale")
    val background: Brush = SolidColor(
        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant
    )
    val onAccent = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(background)
            .clickable(enabled = active) { if (busy) onStop() else onSend() },
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = busy,
            transitionSpec = {
                (fadeIn(tween(150)) + scaleIn(initialScale = 0.6f)) togetherWith
                    (fadeOut(tween(100)) + scaleOut(targetScale = 0.6f))
            },
            label = "sendIcon"
        ) { isBusy ->
            if (isBusy) {
                Box(
                    modifier = Modifier
                        .size(14.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(onAccent)
                )
            } else {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = if (active) onAccent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
