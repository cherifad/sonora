// Sonora, a fork of Myspoti, GPL-3.0.
package com.adlen.sonora.app.ui.screens

import android.text.format.Formatter
import android.text.format.DateUtils
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.adlen.sonora.app.data.droppedneedle.DroppedNeedleState
import com.adlen.sonora.app.ui.components.DroppedNeedleLinkDialog
import com.adlen.sonora.app.ui.components.bottomBarsSpace
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.pages.ImmersiveGroupRow
import com.adlen.sonora.app.ui.immersive.pages.ImmersivePage
import com.adlen.sonora.app.ui.immersive.components.ImmersiveSearchField
import com.adlen.sonora.app.ui.immersive.components.immersiveClickable
import com.adlen.sonora.app.ui.immersive.pages.immersiveBlock
import com.adlen.sonora.app.ui.immersive.pages.immersiveGroup
import com.adlen.sonora.app.ui.immersive.screens.ImmersiveChip
import com.adlen.sonora.app.ui.navigation.isImmersive
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppBackground
import com.adlen.sonora.app.ui.theme.AppDestructive
import com.adlen.sonora.app.ui.theme.AppMuted
import com.adlen.sonora.app.ui.theme.AppSans
import com.adlen.sonora.app.ui.theme.AppText
import com.adlen.sonora.app.ui.theme.tone
import com.adlen.sonora.droppedneedle.DroppedNeedleCutoffItem
import com.adlen.sonora.droppedneedle.DroppedNeedleHit
import com.adlen.sonora.droppedneedle.DroppedNeedleHitKind
import com.adlen.sonora.droppedneedle.DroppedNeedleRequest
import com.adlen.sonora.droppedneedle.DroppedNeedleRequestKind
import com.adlen.sonora.droppedneedle.DroppedNeedleRequestStatus
import com.adlen.sonora.engine.R
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.load.model.GlideUrl
import kotlinx.coroutines.delay

/**
 * Requests, on a DroppedNeedle server: the catalog search and the asks in flight. The link is
 * optional and separate from the Subsonic account; without it the screen only explains how to
 * connect. Every action reports the server's own message, never a guessed outcome.
 */
@Composable
fun DroppedNeedleScreen(navController: NavController, initialQuery: String = "") {
    if (isImmersive()) ImmersiveDroppedNeedleScreen(navController, initialQuery)
    else ClassicDroppedNeedleScreen(navController, initialQuery)
}

/* ---------------------------------------------------------------------------------------- */
/* Classic look                                                                              */
/* ---------------------------------------------------------------------------------------- */

@Composable
private fun ClassicDroppedNeedleScreen(navController: NavController, initialQuery: String) {
    val context = LocalContext.current
    val state = rememberDroppedNeedleState()
    var tab by rememberSaveable { mutableIntStateOf(1) }
    var linkDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { state.reload() }
    // Opened from the library's own search with no result: search the catalog for the same words.
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            tab = 0
            state.onQueryChange(initialQuery)
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            state.message = null
        }
    }
    LaunchedEffect(tab, state.canUpgrade) {
        if (tab == 2 && state.canUpgrade) state.loadUpgrades()
        if (tab == 2 && !state.canUpgrade) tab = 1
    }
    // While the asks are on screen, follow the server's events; a slow poll is the safety net
    // for a proxy that buffers the stream.
    DisposableEffect(tab, state.link) { onDispose { state.stopEvents() } }
    LaunchedEffect(tab, state.link) {
        if (tab != 1 || state.link == null) return@LaunchedEffect
        state.watchEvents()
        while (true) {
            // Every tick is cheap: a waiting ask reloads, otherwise one count call notices a new
            // ask from another client (the server sends no event for a new await).
            delay(10_000)
            if (state.loading) continue
            if (state.active.any { it.status == DroppedNeedleRequestStatus.AWAITING_APPROVAL }) {
                state.reload()
            } else {
                state.refreshCount()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.accessibility_navigate_back), tint = AppText)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.droppedneedle_entry_title), color = AppText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                state.link?.let {
                    Text(
                        it.accountName ?: it.baseUrl,
                        color = AppMuted,
                        fontFamily = AppSans,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            IconButton(onClick = { linkDialog = true }) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.droppedneedle_link_title), tint = AppText)
            }
        }
        TabRow(selectedTabIndex = tab, containerColor = AppBackground, contentColor = AppText) {
            Tab(selected = tab == 0, onClick = { tab = 0 }, text = { Text(stringResource(R.string.droppedneedle_tab_find)) })
            Tab(
                selected = tab == 1,
                onClick = { tab = 1 },
                text = {
                    Text(
                        if (state.active.isEmpty()) {
                            stringResource(R.string.droppedneedle_tab_requests)
                        } else {
                            stringResource(R.string.droppedneedle_requests_with_count, state.active.size)
                        },
                    )
                },
            )
            if (state.canUpgrade) {
                Tab(selected = tab == 2, onClick = { tab = 2 }, text = { Text(stringResource(R.string.droppedneedle_tab_upgrades)) })
            }
        }
        if (state.link == null || state.needsSignIn) {
            ConnectPrompt(state, onConnect = { linkDialog = true })
        } else if (tab == 0) {
            FindMusic(state)
        } else if (tab == 2 && state.canUpgrade) {
            UpgradesList(state)
        } else {
            RequestsList(state) { tab = 0 }
        }
    }

    if (linkDialog) {
        DroppedNeedleLinkDialog(
            onDismiss = { linkDialog = false },
            onLinked = { state.onLinkChanged(it); linkDialog = false },
            onUnlinked = { state.onLinkChanged(null) },
        )
    }
}

/* ---------------------------------------------------------------------------------------- */
/* Immersive look                                                                            */
/* ---------------------------------------------------------------------------------------- */

@Composable
private fun ImmersiveDroppedNeedleScreen(navController: NavController, initialQuery: String) {
    val context = LocalContext.current
    val state = rememberDroppedNeedleState()
    var tab by rememberSaveable { mutableIntStateOf(1) }
    var linkDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { state.reload() }
    // Opened from the library's own search with no result: search the catalog for the same words.
    LaunchedEffect(initialQuery) {
        if (initialQuery.isNotBlank()) {
            tab = 0
            state.onQueryChange(initialQuery)
        }
    }
    LaunchedEffect(state.message) {
        state.message?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            state.message = null
        }
    }
    LaunchedEffect(tab, state.canUpgrade) {
        if (tab == 2 && state.canUpgrade) state.loadUpgrades()
        if (tab == 2 && !state.canUpgrade) tab = 1
    }
    // Events refresh the asks the moment they move; the slow poll covers a buffering proxy.
    DisposableEffect(tab, state.link) { onDispose { state.stopEvents() } }
    LaunchedEffect(tab, state.link) {
        if (tab != 1 || state.link == null) return@LaunchedEffect
        state.watchEvents()
        while (true) {
            // Every tick is cheap: a waiting ask reloads, otherwise one count call notices a new
            // ask from another client (the server sends no event for a new await).
            delay(10_000)
            if (state.loading) continue
            if (state.active.any { it.status == DroppedNeedleRequestStatus.AWAITING_APPROVAL }) {
                state.reload()
            } else {
                state.refreshCount()
            }
        }
    }

    // Read outside the list builder: `stringResource` is a composable call.
    val cutoffHeader = state.upgrades?.let {
        stringResource(R.string.droppedneedle_cutoff, it.cutoff)
    }.orEmpty()

    ImmersivePage(
        title = stringResource(R.string.droppedneedle_entry_title),
        onBack = { navController.popBackStack() },
        actions = {
            IconButton(onClick = { linkDialog = true }) {
                Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.droppedneedle_link_title), tint = Immersive.Text)
            }
        },
    ) {
        item("tabs") {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = Immersive.Gutter, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ImmersiveChip(stringResource(R.string.droppedneedle_tab_find), tab == 0) { tab = 0 }
                val requestsLabel = if (state.active.isEmpty()) {
                    stringResource(R.string.droppedneedle_tab_requests)
                } else {
                    stringResource(R.string.droppedneedle_requests_with_count, state.active.size)
                }
                ImmersiveChip(requestsLabel, tab == 1) { tab = 1 }
                if (state.canUpgrade) {
                    ImmersiveChip(stringResource(R.string.droppedneedle_tab_upgrades), tab == 2) { tab = 2 }
                }
            }
        }
        if (state.link == null || state.needsSignIn) {
            immersiveBlock("connect") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        stringResource(
                            if (state.needsSignIn) R.string.droppedneedle_signin_expired
                            else R.string.droppedneedle_not_linked,
                        ),
                        style = Immersive.Body,
                    )
                    Text(
                        stringResource(
                            if (state.needsSignIn) R.string.droppedneedle_reconnect
                            else R.string.droppedneedle_connect,
                        ),
                        style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                        modifier = Modifier.immersiveClickable(onClick = { linkDialog = true }).padding(vertical = 8.dp),
                    )
                }
            }
        } else if (tab == 0) {
            item("search") {
                ImmersiveSearchField(
                    query = state.searchQuery,
                    onQueryChange = state::onQueryChange,
                    onSubmit = {
                        if (state.searchQuery.trim().length >= 2) state.onQueryChange(state.searchQuery)
                    },
                    modifier = Modifier.padding(horizontal = Immersive.Gutter, vertical = 6.dp),
                    placeholder = stringResource(R.string.droppedneedle_search_hint),
                )
            }
            val results = state.results
            if (state.searchError != null) {
                immersiveBlock("error") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.searchError!!, style = Immersive.Body, color = Immersive.TextSecondary)
                        Text(
                            stringResource(R.string.droppedneedle_retry),
                            style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                            modifier = Modifier
                                .immersiveClickable(onClick = { state.onQueryChange(state.searchQuery) })
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            } else if (state.searching && results == null) {
                immersiveBlock("searching") {
                    Text(stringResource(R.string.droppedneedle_searching), style = Immersive.Subhead)
                }
            } else if (results == null) {
                immersiveBlock("prompt") {
                    Text(
                        stringResource(R.string.droppedneedle_search_prompt),
                        style = Immersive.Subhead.copy(color = Immersive.TextSecondary),
                    )
                }
            } else {
                if (results.isEmpty) {
                    immersiveBlock("empty") { Text(stringResource(R.string.droppedneedle_search_empty), style = Immersive.Body) }
                }
                if (results.albums.isNotEmpty()) {
                    immersiveGroup("albums", headerRes = R.string.droppedneedle_album) {
                        results.albums.forEach { hit ->
                            row { ImmersiveHitRow(hit, state, onOpen = { state.request(hit) }) }
                        }
                    }
                }
                if (results.tracks.isNotEmpty()) {
                    immersiveGroup("tracks", headerRes = R.string.droppedneedle_song) {
                        results.tracks.forEach { hit ->
                            row { ImmersiveHitRow(hit, state, onOpen = { state.request(hit) }) }
                        }
                    }
                }
            }
        } else if (tab == 2 && state.canUpgrade) {
            val worklist = state.upgrades
            if (state.upgradeError != null) {
                immersiveBlock("upgrades-error") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.upgradeError.orEmpty(), style = Immersive.Body, color = Immersive.TextSecondary)
                        Text(
                            stringResource(R.string.droppedneedle_retry),
                            style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                            modifier = Modifier
                                .immersiveClickable(onClick = { state.loadUpgrades() })
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            } else if (worklist == null) {
                immersiveBlock("upgrades-loading") {
                    Text(
                        stringResource(
                            if (state.loadingUpgrades) R.string.droppedneedle_loading
                            else R.string.droppedneedle_upgrades_empty,
                        ),
                        style = Immersive.Subhead.copy(color = Immersive.TextSecondary),
                    )
                }
            } else if (!worklist.upgradeAllowed) {
                immersiveBlock("upgrades-off") {
                    Text(stringResource(R.string.droppedneedle_upgrades_off), style = Immersive.Body, color = Immersive.TextSecondary)
                }
            } else if (worklist.items.isEmpty()) {
                immersiveBlock("upgrades-empty") {
                    Text(stringResource(R.string.droppedneedle_upgrades_empty), style = Immersive.Body, color = Immersive.TextSecondary)
                }
            } else {
                immersiveGroup("upgrades", header = cutoffHeader) {
                    worklist.items.forEach { item ->
                        row {
                            ImmersiveGroupRow(
                                title = item.albumTitle ?: item.artistName.orEmpty(),
                                detail = listOfNotNull(
                                    item.artistName,
                                    item.year?.toString(),
                                    stringResource(R.string.droppedneedle_upgrade_tier, item.currentTier, item.trackCount.toInt()),
                                ).joinToString(" · "),
                                trailing = {
                                    Text(
                                        stringResource(
                                            if (state.upgradeBusy == item.releaseGroupMbid) R.string.droppedneedle_upgrading
                                            else R.string.droppedneedle_upgrade,
                                        ),
                                        style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                                        modifier = Modifier
                                            .immersiveClickable(
                                                onClick = { state.upgrade(item) },
                                                enabled = state.upgradeBusy == null,
                                            )
                                            .padding(8.dp),
                                    )
                                },
                            )
                        }
                    }
                }
            }
        } else {
            val active = state.active
            val history = state.historyOnly
            if (state.loading && active.isEmpty() && state.history == null) {
                immersiveBlock("loading") {
                    Text(stringResource(R.string.droppedneedle_loading), style = Immersive.Subhead.copy(color = Immersive.TextSecondary))
                }
            } else if (state.error != null && active.isEmpty() && history.isEmpty()) {
                immersiveBlock("error") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(state.error.orEmpty(), style = Immersive.Body, color = Immersive.TextSecondary)
                        Text(
                            stringResource(R.string.droppedneedle_retry),
                            style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                            modifier = Modifier
                                .immersiveClickable(onClick = { state.reload() })
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            } else if (active.isEmpty() && history.isEmpty()) {
                immersiveBlock("empty") {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(stringResource(R.string.droppedneedle_no_requests), style = Immersive.Body, color = Immersive.TextSecondary)
                        Text(
                            stringResource(R.string.droppedneedle_tab_find),
                            style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                            modifier = Modifier
                                .immersiveClickable(onClick = { tab = 0 })
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            }
            if (active.isNotEmpty()) {
                immersiveGroup("active", headerRes = R.string.droppedneedle_active_title) {
                    active.forEach { request ->
                        row {
                            ImmersiveRequestRow(state, request, active = true)
                        }
                    }
                }
            }
            if (history.isNotEmpty()) {
                immersiveGroup("history", headerRes = R.string.droppedneedle_history_title) {
                    history.forEach { request ->
                        row { ImmersiveRequestRow(state, request, active = false) }
                    }
                }
            }
            if (state.history?.hasNext == true) {
                immersiveBlock("more") {
                    TextButton(
                        onClick = { state.loadMoreHistory() },
                        enabled = !state.loadingMore,
                    ) { Text(stringResource(R.string.droppedneedle_load_more), color = Immersive.Accent) }
                }
            }
        }
    }

    if (linkDialog) {
        DroppedNeedleLinkDialog(
            onDismiss = { linkDialog = false },
            onLinked = { state.onLinkChanged(it); linkDialog = false },
            onUnlinked = { state.onLinkChanged(null) },
        )
    }
}

@Composable
private fun ImmersiveHitRow(hit: DroppedNeedleHit, state: DroppedNeedleState, onOpen: () -> Unit) {
    val action: (@Composable () -> Unit) = {
        when {
            hit.inLibrary -> Text(stringResource(R.string.droppedneedle_in_library), style = Immersive.Caption)
            hit.requested -> Text(stringResource(R.string.droppedneedle_requested), style = Immersive.Caption)
            hit.kind != DroppedNeedleHitKind.ARTIST -> Text(
                stringResource(if (state.busy == hit.musicBrainzId) R.string.droppedneedle_requesting else R.string.droppedneedle_request),
                style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                modifier = Modifier
                    .immersiveClickable(onClick = onOpen, enabled = state.busy == null)
                    .padding(8.dp),
            )
            else -> Unit
        }
    }
    ImmersiveGroupRow(
        title = hit.title,
        detail = listOfNotNull(hit.artist, hit.year?.toString()).joinToString(" · "),
        trailing = action,
    )
}

@Composable
private fun ImmersiveRequestRow(state: DroppedNeedleState, request: DroppedNeedleRequest, active: Boolean) {
    val detail = buildList {
        add(stringResource(statusLabel(request.status)))
        request.progress?.let { add(stringResource(R.string.droppedneedle_progress, it.toInt())) }
        request.eta?.let { remainingText(it)?.let { text -> add(stringResource(R.string.droppedneedle_eta, text)) } }
        request.errorMessage?.takeIf { it.isNotBlank() }?.let { add(it) }
    }.joinToString(" · ")
    ImmersiveGroupRow(
        title = request.displayTitle(),
        detail = detail,
        trailing = {
            if (active) {
                Text(
                    stringResource(R.string.droppedneedle_cancel_request),
                    style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                    modifier = Modifier
                        .immersiveClickable(onClick = { state.cancel(request) }, enabled = state.busy == null)
                        .padding(8.dp),
                )
            } else {
                Text(
                    stringResource(R.string.droppedneedle_retry),
                    style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                    modifier = Modifier
                        .immersiveClickable(onClick = { state.retry(request) }, enabled = state.busy == null)
                        .padding(start = 8.dp, top = 8.dp, bottom = 8.dp),
                )
                Text(
                    stringResource(R.string.droppedneedle_remove),
                    style = Immersive.Body.copy(color = Immersive.TextSecondary, fontWeight = FontWeight.Medium),
                    modifier = Modifier
                        .immersiveClickable(onClick = { state.removeFromHistory(request) }, enabled = state.busy == null)
                        .padding(8.dp),
                )
            }
        },
    )
}

/* ---------------------------------------------------------------------------------------- */
/* Shared content                                                                            */
/* ---------------------------------------------------------------------------------------- */

@Composable
private fun rememberDroppedNeedleState(): DroppedNeedleState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    return remember { DroppedNeedleState(context, scope) }
}

@Composable
private fun ConnectPrompt(state: DroppedNeedleState, onConnect: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            stringResource(R.string.droppedneedle_not_linked),
            color = AppText,
            fontFamily = AppSans,
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = onConnect) {
            Text(
                stringResource(if (state.needsSignIn) R.string.droppedneedle_reconnect else R.string.droppedneedle_connect),
                color = AppAccent,
            )
        }
    }
}

@Composable
private fun FindMusic(state: DroppedNeedleState) {
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = state.searchQuery,
            onValueChange = state::onQueryChange,
            placeholder = { Text(stringResource(R.string.droppedneedle_search_hint)) },
            singleLine = true,
            shape = RoundedCornerShape(50),
            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                focusedBorderColor = AppAccent,
                unfocusedBorderColor = tone(0xFF2A2A2A),
                cursorColor = AppAccent,
            ),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (state.searching) {
            LinearProgressIndicator(Modifier.fillMaxWidth(), color = AppAccent)
        }
        val results = state.results
        when {
            state.searchError != null -> Text(
                state.searchError.orEmpty(),
                color = AppDestructive,
                fontFamily = AppSans,
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp),
            )
            results == null -> Text(
                stringResource(R.string.droppedneedle_search_prompt),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp),
            )
            results.isEmpty -> Text(
                stringResource(R.string.droppedneedle_search_empty),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 14.sp,
                modifier = Modifier.padding(24.dp),
            )
            else -> LazyColumn(contentPadding = PaddingValues(bottom = bottomBarsSpace())) {
                if (results.albums.isNotEmpty()) {
                    item("albums-title") { SectionLabel(stringResource(R.string.droppedneedle_album)) }
                    itemsIndexed(results.albums, key = { i, hit -> "album-${hit.musicBrainzId ?: i}" }) { _, hit ->
                        HitRow(state, hit)
                    }
                }
                if (results.tracks.isNotEmpty()) {
                    item("tracks-title") { SectionLabel(stringResource(R.string.droppedneedle_song)) }
                    itemsIndexed(results.tracks, key = { i, hit -> "track-${hit.musicBrainzId ?: i}" }) { _, hit ->
                        HitRow(state, hit)
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestsList(state: DroppedNeedleState, onFind: () -> Unit) {
    val active = state.active
    val history = state.historyOnly
    when {
        state.loading && active.isEmpty() && state.history == null ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppAccent)
            }
        state.error != null && active.isEmpty() && history.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(state.error.orEmpty(), color = AppMuted, fontFamily = AppSans, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            TextButton(onClick = { state.reload() }) {
                Text(stringResource(R.string.droppedneedle_retry), color = AppAccent)
            }
        }
        active.isEmpty() && history.isEmpty() -> Column(
            Modifier.fillMaxSize().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                stringResource(R.string.droppedneedle_no_requests),
                color = AppMuted,
                fontFamily = AppSans,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
            TextButton(onClick = { onFind() }) {
                Text(stringResource(R.string.droppedneedle_tab_find), color = AppAccent)
            }
        }
        else -> LazyColumn(contentPadding = PaddingValues(bottom = bottomBarsSpace())) {
            if (active.isNotEmpty()) {
                item("active-title") { SectionLabel(stringResource(R.string.droppedneedle_active_title)) }
                itemsIndexed(active, key = { i, row -> "active-${row.musicBrainzId}-$i" }) { _, row ->
                    RequestRow(state, row, active = true)
                }
            }
            if (history.isNotEmpty()) {
                item("history-title") { SectionLabel(stringResource(R.string.droppedneedle_history_title)) }
                itemsIndexed(history, key = { i, row -> "history-${row.musicBrainzId}-$i" }) { _, row ->
                    RequestRow(state, row, active = false)
                }
            }
            if (state.history?.hasNext == true) {
                item("more") {
                    TextButton(
                        onClick = { state.loadMoreHistory() },
                        enabled = !state.loadingMore,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(stringResource(R.string.droppedneedle_load_more), color = AppAccent)
                    }
                }
            }
        }
    }
}

@Composable
private fun UpgradesList(state: DroppedNeedleState) {
    val worklist = state.upgrades
    when {
        state.upgradeError != null -> Column(
            Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(state.upgradeError.orEmpty(), color = AppMuted, fontFamily = AppSans, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            TextButton(onClick = { state.loadUpgrades() }) {
                Text(stringResource(R.string.droppedneedle_retry), color = AppAccent)
            }
        }
        worklist == null && state.loadingUpgrades -> Box(
            Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) { CircularProgressIndicator(color = AppAccent) }
        worklist != null && !worklist.upgradeAllowed -> CenteredNote(stringResource(R.string.droppedneedle_upgrades_off))
        worklist != null && worklist.items.isEmpty() -> CenteredNote(stringResource(R.string.droppedneedle_upgrades_empty))
        else -> LazyColumn(contentPadding = PaddingValues(bottom = bottomBarsSpace())) {
            worklist?.items?.let { items ->
                item("cutoff") { SectionLabel(stringResource(R.string.droppedneedle_cutoff, worklist.cutoff)) }
                itemsIndexed(items, key = { i, item -> "upgrade-${item.releaseGroupMbid}-$i" }) { _, item ->
                    UpgradeRow(state, item)
                }
            }
        }
    }
}

@Composable
private fun CenteredNote(text: String) {
    Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Text(text, color = AppMuted, fontFamily = AppSans, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
    }
}

@Composable
private fun UpgradeRow(state: DroppedNeedleState, item: DroppedNeedleCutoffItem) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                item.albumTitle ?: item.artistName.orEmpty(),
                color = AppText,
                fontFamily = AppSans,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(item.artistName, item.year?.toString()).joinToString(" · "),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                stringResource(R.string.droppedneedle_upgrade_tier, item.currentTier, item.trackCount.toInt()),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 11.sp,
            )
        }
        TextButton(onClick = { state.upgrade(item) }, enabled = state.upgradeBusy == null) {
            Text(
                stringResource(
                    if (state.upgradeBusy == item.releaseGroupMbid) R.string.droppedneedle_upgrading
                    else R.string.droppedneedle_upgrade,
                ),
                color = AppAccent,
                fontSize = 12.sp,
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    HorizontalDivider(color = tone(0xFF2A2A2A))
    Text(
        text,
        color = AppMuted,
        fontFamily = AppSans,
        fontSize = 12.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun HitRow(state: DroppedNeedleState, hit: DroppedNeedleHit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(state.coverUrl(hit), state.token)
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            Text(
                hit.title,
                color = AppText,
                fontFamily = AppSans,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(hit.artist, hit.year?.toString(), hit.typeInfo).joinToString(" · "),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        when {
            hit.inLibrary -> StateChip(stringResource(R.string.droppedneedle_in_library))
            hit.requested -> StateChip(stringResource(R.string.droppedneedle_requested))
            hit.kind != DroppedNeedleHitKind.ARTIST -> TextButton(
                onClick = { state.request(hit) },
                enabled = state.busy == null,
            ) {
                Text(
                    stringResource(if (state.busy == hit.musicBrainzId) R.string.droppedneedle_requesting else R.string.droppedneedle_request),
                    color = AppAccent,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun RequestRow(state: DroppedNeedleState, request: DroppedNeedleRequest, active: Boolean) {
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Cover(state.coverUrl(request), state.token)
            Column(Modifier.weight(1f).padding(start = 12.dp)) {
                Text(
                    request.displayTitle(),
                    color = AppText,
                    fontFamily = AppSans,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    listOfNotNull(
                        request.artistName.takeIf { it.isNotBlank() },
                        if (request.kind == DroppedNeedleRequestKind.TRACK) stringResource(R.string.droppedneedle_song) else null,
                        if (request.isTerminal) relativeDate(request.requestedAt) else null,
                    ).joinToString(" · "),
                    color = AppMuted,
                    fontFamily = AppSans,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            StateChip(stringResource(statusLabel(request.status)), emphasised = request.status == DroppedNeedleRequestStatus.DOWNLOADING)
        }
        if (active && request.progress != null) {
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { (request.progress!! / 100.0).toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = AppAccent,
                trackColor = tone(0xFF2A2A2A),
            )
        }
        val detail = buildList {
            request.progress?.let { add(stringResource(R.string.droppedneedle_progress, it.toInt())) }
            request.eta?.let { remainingText(it)?.let { text -> add(stringResource(R.string.droppedneedle_eta, text)) } }
            if (request.size != null && request.sizeRemaining != null && request.size!! > 0) {
                add(
                    Formatter.formatShortFileSize(
                        context,
                        (request.size!! - request.sizeRemaining!!).coerceAtLeast(0),
                    ) + " / " + Formatter.formatShortFileSize(context, request.size!!),
                )
            }
        }
        if (detail.isNotEmpty()) {
            Text(
                detail.joinToString(" · "),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        request.errorMessage?.takeIf { it.isNotBlank() }?.let {
            Text(it, color = AppDestructive, fontFamily = AppSans, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (active) {
                TextButton(onClick = { state.cancel(request) }, enabled = state.busy == null) {
                    Text(stringResource(R.string.droppedneedle_cancel_request), color = AppMuted, fontSize = 12.sp)
                }
            } else {
                TextButton(onClick = { state.retry(request) }, enabled = state.busy == null) {
                    Text(stringResource(R.string.droppedneedle_retry), color = AppAccent, fontSize = 12.sp)
                }
                TextButton(onClick = { state.removeFromHistory(request) }, enabled = state.busy == null) {
                    Text(stringResource(R.string.droppedneedle_remove), color = AppMuted, fontSize = 12.sp)
                }
            }
        }
    }
}

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
private fun Cover(url: String?, token: String?, size: Dp = 48.dp) {
    Box(
        Modifier.size(size).clip(RoundedCornerShape(6.dp)).background(tone(0xFF2A2A2A)),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null && token != null) {
            GlideImage(
                model = TokenedUrl(url, token),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = AppMuted)
        }
    }
}

@Composable
private fun StateChip(text: String, emphasised: Boolean = false) {
    Text(
        text,
        color = if (emphasised) AppAccent else AppMuted,
        fontFamily = AppSans,
        fontSize = 11.sp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(tone(0xFF2A2A2A))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    )
}

/** Cover art is session-gated: the image request carries the bearer token as a header. */
private class TokenedUrl(url: String, private val token: String) : GlideUrl(url) {
    override fun getHeaders(): Map<String, String> = mapOf("Authorization" to "Bearer $token")
}

@StringRes
private fun statusLabel(status: DroppedNeedleRequestStatus): Int = when (status) {
    DroppedNeedleRequestStatus.PENDING -> R.string.droppedneedle_status_pending
    DroppedNeedleRequestStatus.QUEUED -> R.string.droppedneedle_status_queued
    DroppedNeedleRequestStatus.DOWNLOADING -> R.string.droppedneedle_status_downloading
    DroppedNeedleRequestStatus.AWAITING_APPROVAL -> R.string.droppedneedle_status_awaiting_approval
    DroppedNeedleRequestStatus.CANCELLING -> R.string.droppedneedle_status_cancelling
    DroppedNeedleRequestStatus.CANCELLED -> R.string.droppedneedle_status_cancelled
    DroppedNeedleRequestStatus.FAILED -> R.string.droppedneedle_status_failed
    DroppedNeedleRequestStatus.IMPORTED -> R.string.droppedneedle_status_imported
    DroppedNeedleRequestStatus.INCOMPLETE -> R.string.droppedneedle_status_incomplete
    DroppedNeedleRequestStatus.REJECTED -> R.string.droppedneedle_status_rejected
    DroppedNeedleRequestStatus.UNKNOWN -> R.string.droppedneedle_status_unknown
}

/** A song ask is named by its song; an album ask by its album. */
private fun DroppedNeedleRequest.displayTitle(): String =
    (if (kind == DroppedNeedleRequestKind.TRACK) trackTitle else null)
        ?.takeIf { it.isNotBlank() }
        ?: albumTitle.ifBlank { artistName }

private fun relativeDate(epochSeconds: Long): String =
    DateUtils.getRelativeTimeSpanString(
        epochSeconds * 1000,
        System.currentTimeMillis(),
        DateUtils.MINUTE_IN_MILLIS,
    ).toString()

/** "3 min", "42 s", "2 h 5 min": what is left of a transfer. */
private fun remainingText(untilEpochSeconds: Long): String? {
    val seconds = untilEpochSeconds - System.currentTimeMillis() / 1000
    if (seconds <= 0) return null
    return when {
        seconds < 60 -> "$seconds s"
        seconds < 3600 -> "${seconds / 60} min"
        else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
    }
}
