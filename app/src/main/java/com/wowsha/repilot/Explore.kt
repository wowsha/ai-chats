@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.wowsha.repilot

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

private val SORTS = listOf("foryou" to "For you", "popular" to "Popular", "new" to "New")

// ---------------------------------------------------------------- Explore tab

@Composable
fun ExploreTab(nav: Nav) {
    var sort by remember { mutableStateOf("foryou") }
    var query by remember { mutableStateOf("") }
    var items by remember { mutableStateOf<List<RemoteCard>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var reload by remember { mutableStateOf(0) }
    val server = AppState.serverUrl

    LaunchedEffect(sort, query, server, reload) {
        if (server.isBlank()) return@LaunchedEffect
        if (query.isNotBlank()) delay(400)
        error = null
        try {
            items = io { Community.explore(AppState.interestTags(), sort, query) }
        } catch (e: Exception) {
            items = null
            error = e.message ?: "Could not load characters"
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Explore",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f)
            )
            IconButton(onClick = { nav.push(Screen.Settings) }) {
                Icon(Icons.Default.Settings, contentDescription = "Settings")
            }
        }

        if (server.isBlank()) {
            EmptyState(
                icon = Icons.Default.Search,
                title = "Discover characters",
                body = "Connect to a community server to find characters other people shared. " +
                    "This is optional. Everything else in Repilot works without it, and your chats always stay on this device.",
                actionLabel = "Set up a server",
                onAction = { nav.push(Screen.Settings) }
            )
            return@Column
        }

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
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (s in SORTS) {
                FilterChip(selected = sort == s.first, onClick = { sort = s.first }, label = { Text(s.second) })
            }
        }
        if (sort == "foryou") {
            Text(
                if (AppState.interestTags().isEmpty()) "Like or download characters and this list will learn your taste."
                else "Based on characters you liked or downloaded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }

        val list = items
        when {
            error != null -> Column(Modifier.padding(16.dp)) {
                Text(error ?: "", color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { reload++ }) { Text("Try again") }
            }
            list == null -> Text("Loading...", Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            list.isEmpty() -> Text(
                "Nothing here yet. Be the first to share a character.",
                Modifier.padding(20.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { c ->
                    RemoteCardRow(c) { nav.push(Screen.CommunityCharacter(c.id)) }
                }
            }
        }
    }
}

@Composable
private fun RemoteCardRow(c: RemoteCard, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            Modifier
                .clickable(onClick = onClick)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Avatar(c.name, null, 52.dp)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text(
                    c.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "by ${c.owner}  ·  ♥ ${c.likes}  ·  v${c.latestVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (c.description.isNotBlank()) {
                    Text(
                        c.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (c.tags.isNotEmpty()) {
                    Text(
                        c.tags.joinToString("  ") { "#$it" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Character page

@Composable
fun CommunityCharacterScreen(remoteId: String, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var detail by remember { mutableStateOf<RemoteDetail?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    var reload by remember { mutableStateOf(0) }
    var confirmFork by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }

    LaunchedEffect(remoteId, reload) {
        try {
            detail = io { Community.detail(remoteId) }
            error = null
        } catch (e: Exception) {
            error = e.message ?: "Could not load this character"
        }
    }

    val local = AppState.personas.firstOrNull { it.remoteId == remoteId }
    val d = detail

    fun failed(e: Exception) {
        Toast.makeText(ctx, e.message ?: "Something went wrong", Toast.LENGTH_LONG).show()
    }

    /** Downloads a version into the local copy and opens a fresh chat with it. */
    fun useVersion(card: RemoteCard, number: Int) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                val content = io { Community.versionContent(remoteId, number) }
                val p = Community.saveLocalCopy(ctx, card, content, number)
                nav.openChat(AppState.newConversation(p.id))
            } catch (e: Exception) {
                failed(e)
            } finally {
                busy = false
            }
        }
    }

    ScreenBox {
        AppTopBar(title = d?.card?.name ?: "Character", onBack = { nav.back() })
        if (d == null) {
            Text(
                error ?: "Loading...",
                Modifier.padding(20.dp),
                color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@ScreenBox
        }
        val card = d.card
        val mine = card.owner.equals(AppState.serverUser, ignoreCase = true) && AppState.signedIn

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(card.name, local?.avatarPath, 72.dp)
                Column(Modifier.weight(1f).padding(start = 16.dp)) {
                    Text(card.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(
                        "by ${card.owner}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = {
                    if (!AppState.signedIn) {
                        Toast.makeText(ctx, "Sign in in Settings to like characters", Toast.LENGTH_SHORT).show()
                    } else {
                        scope.launch {
                            try {
                                val on = !card.liked
                                io { Community.like(remoteId, on) }
                                if (on) AppState.rememberLiked(card.tags)
                                reload++
                            } catch (e: Exception) {
                                failed(e)
                            }
                        }
                    }
                }) { Text((if (card.liked) "♥ " else "♡ ") + card.likes) }
            }
            if (card.description.isNotBlank()) Text(card.description)
            if (card.tags.isNotEmpty()) {
                Text(card.tags.joinToString("  ") { "#$it" }, color = MaterialTheme.colorScheme.primary)
            }
            if (card.forkedFrom != null) {
                TextButton(onClick = { nav.push(Screen.CommunityCharacter(card.forkedFrom)) }) {
                    Text("Forked from another character. View the original")
                }
            }

            if (local != null && Community.hasUpdate(local)) {
                Text(
                    "A newer version is available. Pick it below. It opens a new chat.",
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Text("Versions", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            for (v in d.versions) {
                val using = local != null && local.remoteVersion == v.number
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                "Version ${v.number}" + if (v.number == card.latestVersion) " (latest)" else "",
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                v.changelog.ifBlank { "No notes" } + "  ·  " + relativeTime(v.createdAt * 1000),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { useVersion(card, v.number) }, enabled = !busy) {
                            Text(if (using) "Chat again" else "Use")
                        }
                    }
                }
            }
            Text(
                "Using a version saves it on this device and opens a new chat. Older chats with this " +
                    "character will use the text of the version you picked.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!mine) {
                if (card.allowForking) {
                    OutlinedButton(
                        onClick = {
                            if (AppState.signedIn) confirmFork = true
                            else Toast.makeText(ctx, "Sign in in Settings to fork", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Fork and make it your own") }
                } else {
                    Text(
                        "The creator does not allow forking.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (AppState.signedIn) {
                    TextButton(onClick = { reporting = true }) { Text("Report this character") }
                }
            } else {
                if (local != null) {
                    OutlinedButton(
                        onClick = { nav.push(Screen.Publish(local.id)) },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Publish a new version") }
                }
                OutlinedButton(
                    onClick = { confirmDelete = true },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Remove from the server", color = MaterialTheme.colorScheme.error) }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }

        if (confirmFork) {
            ConfirmDialog(
                title = "Fork ${card.name}?",
                text = "You get your own copy that you can edit and publish new versions of. " +
                    "It is listed as a fork of the original.",
                confirmLabel = "Fork",
                onConfirm = {
                    confirmFork = false
                    scope.launch {
                        try {
                            val forked = io { Community.fork(remoteId) }
                            val content = io { Community.versionContent(forked.id, 1) }
                            val p = Community.saveLocalCopy(ctx, forked, content, 1)
                            nav.push(Screen.EditCharacter(p.id))
                        } catch (e: Exception) {
                            failed(e)
                        }
                    }
                },
                onDismiss = { confirmFork = false }
            )
        }
        if (confirmDelete) {
            ConfirmDialog(
                title = "Remove from the server?",
                text = "Everyone loses access to it and all its versions. Copies already downloaded stay on their devices.",
                confirmLabel = "Remove",
                onConfirm = {
                    confirmDelete = false
                    scope.launch {
                        try {
                            io { Community.deleteRemote(remoteId) }
                            local?.let { AppState.upsertPersona(it.copy(remoteId = null, remoteVersion = 0, isMine = false)) }
                            nav.back()
                        } catch (e: Exception) {
                            failed(e)
                        }
                    }
                },
                onDismiss = { confirmDelete = false }
            )
        }
        if (reporting) {
            TextInputDialog(
                title = "Report this character",
                initial = "",
                onConfirm = { reason ->
                    reporting = false
                    scope.launch {
                        try {
                            io { Community.report(remoteId, reason) }
                            Toast.makeText(ctx, "Thanks, the server operator can review it.", Toast.LENGTH_LONG).show()
                        } catch (e: Exception) {
                            failed(e)
                        }
                    }
                },
                onDismiss = { reporting = false }
            )
        }
    }
}

// ---------------------------------------------------------------- Publish

@Composable
fun PublishScreen(personaId: String, nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val persona = AppState.personaById(personaId)
    if (persona == null) {
        LaunchedEffect(Unit) { nav.back() }
        return
    }
    val isUpdate = persona.remoteId != null && persona.isMine
    var allowForking by remember { mutableStateOf(persona.allowForking) }
    var tags by remember { mutableStateOf(persona.tags) }
    var changelog by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    ScreenBox {
        AppTopBar(title = if (isUpdate) "Publish new version" else "Share ${persona.name}", onBack = { nav.back() })
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!AppState.signedIn) {
                Text("Sign in to a community server first. It is optional and you can add one in Settings.")
                GradientButton(text = "Open settings") { nav.push(Screen.Settings) }
                return@Column
            }
            Text(
                "Publishing as ${AppState.serverUser} on ${AppState.serverUrl.removePrefix("https://")}. " +
                    "The character's text and picture become visible to everyone on that server. " +
                    "Your chats are never uploaded.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (persona.isExisting) {
                Text(
                    "Web research is not shared. Each person's app researches the character itself.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text("Allow forking?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = allowForking, onClick = { allowForking = true }, label = { Text("Yes") })
                FilterChip(selected = !allowForking, onClick = { allowForking = false }, label = { Text("No") })
            }

            if (!isUpdate) {
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    label = { Text("Tags (comma separated, up to 8)") },
                    placeholder = { Text("fantasy, anime, helper") },
                    supportingText = { Text("Tags are how Explore finds characters for people.") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            OutlinedTextField(
                value = changelog,
                onValueChange = { changelog = it.take(500) },
                label = { Text(if (isUpdate) "What changed?" else "Notes (optional)") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )
            val e = error
            if (e != null) Text(e, color = MaterialTheme.colorScheme.error)

            GradientButton(
                text = if (busy) "Publishing..." else if (isUpdate) "Publish version" else "Publish",
                enabled = !busy
            ) {
                busy = true
                error = null
                scope.launch {
                    try {
                        val me = AppState.serverUser
                        if (isUpdate) {
                            val rid = persona.remoteId ?: return@launch
                            val n = io {
                                if (allowForking != persona.allowForking) Community.setForking(rid, allowForking)
                                Community.publishVersion(rid, persona, changelog)
                            }
                            AppState.upsertPersona(persona.copy(remoteVersion = n, allowForking = allowForking))
                            AppState.latestRemote[rid] = n
                            Toast.makeText(ctx, "Published version $n", Toast.LENGTH_SHORT).show()
                        } else {
                            val list = Community.parseTags(tags)
                            val card = io { Community.publish(persona, allowForking, list, changelog) }
                            AppState.upsertPersona(
                                persona.copy(
                                    remoteId = card.id, remoteVersion = 1, remoteOwner = me, isMine = true,
                                    allowForking = allowForking, tags = list.joinToString(",")
                                )
                            )
                            AppState.latestRemote[card.id] = 1
                            Toast.makeText(ctx, "Shared. Others can find it in Explore.", Toast.LENGTH_SHORT).show()
                        }
                        nav.back()
                    } catch (ex: Exception) {
                        error = ex.message ?: "Could not publish"
                    } finally {
                        busy = false
                    }
                }
            }
            Spacer(Modifier.navigationBarsPadding().height(16.dp))
        }
    }
}
