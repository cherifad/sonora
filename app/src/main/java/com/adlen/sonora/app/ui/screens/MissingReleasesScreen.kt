// Sonora, a fork of Myspoti, GPL-3.0.
package com.adlen.sonora.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.adlen.sonora.app.ui.components.bottomBarsSpace
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.components.immersiveClickable
import com.adlen.sonora.app.ui.immersive.pages.ImmersiveGroupRow
import com.adlen.sonora.app.ui.immersive.pages.ImmersivePage
import com.adlen.sonora.app.ui.immersive.pages.immersiveBlock
import com.adlen.sonora.app.ui.immersive.pages.immersiveGroup
import com.adlen.sonora.app.ui.navigation.isImmersive
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppBackground
import com.adlen.sonora.app.ui.theme.AppMuted
import com.adlen.sonora.app.ui.theme.AppSans
import com.adlen.sonora.app.ui.theme.AppText
import com.adlen.sonora.app.ui.theme.tone
import com.adlen.sonora.droppedneedle.DroppedNeedleException
import com.adlen.sonora.droppedneedle.DroppedNeedleNetworkException
import com.adlen.sonora.droppedneedle.DroppedNeedleRelease
import com.adlen.sonora.engine.R
import com.adlen.sonora.host.android.SonoraRuntime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Every album and EP of one artist that the library lacks, in one page: the artist page shows
 * the first ten, and this is the rest without burying the shelves. Same requests, same rules.
 */
@Composable
fun MissingReleasesScreen(navController: NavController, mbid: String, artistName: String) {
    if (isImmersive()) ImmersiveMissingReleases(navController, mbid, artistName)
    else ClassicMissingReleases(navController, mbid, artistName)
}

/* Shared state ---------------------------------------------------------------------------- */

private class MissingState(
    private val context: android.content.Context,
    private val scope: CoroutineScope,
    private val mbid: String,
) {
    var items by mutableStateOf<List<DroppedNeedleRelease>>(emptyList())
        private set
    var loading by mutableStateOf(true)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var busy by mutableStateOf<String?>(null)
        private set
    var hasMore by mutableStateOf(false)
        private set

    private var offset = 0
    private val client get() = SonoraRuntime.droppedNeedle(context)

    fun load(more: Boolean = false) {
        val client = client
        if (client == null) {
            loading = false
            error = context.getString(R.string.droppedneedle_not_linked)
            return
        }
        scope.launch {
            if (more) loadingMore = true else loading = true
            try {
                var attempt = 0
                while (true) {
                    // A big discography answers `warming` first: one more ask fills it in.
                    val page = client.artistReleases(mbid, offset = offset, limit = 100)
                    val missing = (page.albums + page.eps).filter { !it.inLibrary && !it.requested }
                    items = if (more) items + missing else missing
                    offset += page.items.size
                    hasMore = page.hasMore
                    error = null
                    if (!page.warming || attempt >= 1) break
                    attempt++
                    kotlinx.coroutines.delay(2_500)
                }
            } catch (e: DroppedNeedleException.Auth) {
                error = e.userMessage
            } catch (e: Throwable) {
                error = (e as? DroppedNeedleException)?.userMessage
                    ?: (e as? DroppedNeedleNetworkException)?.userMessage
                    ?: e.message
            } finally {
                loading = false
                loadingMore = false
            }
        }
    }

    fun request(item: DroppedNeedleRelease, artistName: String) {
        val client = client ?: return
        if (busy != null) return
        busy = item.id
        scope.launch {
            try {
                val intake = client.requestAlbum(
                    releaseGroupMbid = item.id,
                    artist = artistName,
                    album = item.title,
                    year = item.year,
                )
                items = items.filterNot { it.id == item.id }
                Toast.makeText(
                    context,
                    intake.message.ifBlank { context.getString(R.string.droppedneedle_request_sent) },
                    Toast.LENGTH_SHORT,
                ).show()
            } catch (e: Throwable) {
                val message = (e as? DroppedNeedleException)?.userMessage
                    ?: (e as? DroppedNeedleNetworkException)?.userMessage
                    ?: e.message.orEmpty()
                Toast.makeText(context, message, Toast.LENGTH_LONG).show()
            } finally {
                busy = null
            }
        }
    }
}

@Composable
private fun rememberMissingState(mbid: String): MissingState {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember(mbid) { MissingState(context, scope, mbid) }
    LaunchedEffect(mbid) { state.load() }
    return state
}

/* Classic look ----------------------------------------------------------------------------- */

@Composable
private fun ClassicMissingReleases(navController: NavController, mbid: String, artistName: String) {
    val state = rememberMissingState(mbid)
    Column(Modifier.fillMaxSize().background(AppBackground).statusBarsPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(4.dp)) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.accessibility_navigate_back),
                    tint = AppText,
                )
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.droppedneedle_missing_screen_title), color = AppText, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                if (artistName.isNotBlank()) {
                    Text(artistName, color = AppMuted, fontFamily = AppSans, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        when {
            state.loading && state.items.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AppAccent)
            }
            state.error != null && state.items.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(state.error.orEmpty(), color = AppMuted, fontFamily = AppSans, textAlign = TextAlign.Center)
                TextButton(onClick = { state.load() }) { Text(stringResource(R.string.droppedneedle_retry), color = AppAccent) }
            }
            state.items.isEmpty() -> Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.droppedneedle_missing_empty), color = AppMuted, fontFamily = AppSans, textAlign = TextAlign.Center)
            }
            else -> LazyColumn(contentPadding = PaddingValues(bottom = bottomBarsSpace())) {
                items(state.items, key = { "dn-missing:${it.id}" }) { item ->
                    MissingReleaseRow(item, busy = state.busy == item.id) {
                        state.request(item, artistName)
                    }
                }
                if (state.hasMore) item("more") {
                    TextButton(
                        onClick = { state.load(more = true) },
                        enabled = !state.loadingMore,
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(stringResource(R.string.droppedneedle_load_more), color = AppAccent) }
                }
            }
        }
    }
}

@Composable
private fun MissingReleaseRow(
    release: DroppedNeedleRelease,
    busy: Boolean,
    onRequest: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().padding(16.dp, 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(AppText.copy(alpha = 0.06f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = AppMuted)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                release.title,
                color = AppText,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOfNotNull(release.type, release.year?.toString()).joinToString(" • "),
                color = AppMuted,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (release.requested) {
            Text(stringResource(R.string.droppedneedle_requested), color = AppMuted, fontSize = 12.sp)
        } else {
            TextButton(onClick = onRequest, enabled = !busy) {
                Text(
                    stringResource(if (busy) R.string.droppedneedle_requesting else R.string.droppedneedle_request),
                    color = AppAccent,
                    fontSize = 12.sp,
                )
            }
        }
    }
}

/* Immersive look --------------------------------------------------------------------------- */

@Composable
private fun ImmersiveMissingReleases(navController: NavController, mbid: String, artistName: String) {
    val state = rememberMissingState(mbid)
    ImmersivePage(
        title = stringResource(R.string.droppedneedle_missing_screen_title),
        subtitle = artistName.takeIf { it.isNotBlank() },
        onBack = { navController.popBackStack() },
    ) {
        when {
            state.loading && state.items.isEmpty() -> immersiveBlock("loading") {
                Text(stringResource(R.string.droppedneedle_loading), style = Immersive.Subhead)
            }
            state.error != null && state.items.isEmpty() -> immersiveBlock("error") {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(state.error.orEmpty(), style = Immersive.Body, color = Immersive.TextSecondary)
                    Text(
                        stringResource(R.string.droppedneedle_retry),
                        style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                        modifier = Modifier.immersiveClickable(onClick = { state.load() }).padding(vertical = 8.dp),
                    )
                }
            }
            state.items.isEmpty() -> immersiveBlock("empty") {
                Text(stringResource(R.string.droppedneedle_missing_empty), style = Immersive.Body, color = Immersive.TextSecondary)
            }
            else -> {
                immersiveGroup("missing") {
                    state.items.forEach { item ->
                        row {
                            ImmersiveGroupRow(
                                title = item.title,
                                detail = listOfNotNull(item.type, item.year?.toString()).joinToString(" · "),
                                trailing = {
                                    if (item.requested) {
                                        Text(stringResource(R.string.droppedneedle_requested), style = Immersive.Caption)
                                    } else {
                                        Text(
                                            stringResource(
                                                if (state.busy == item.id) R.string.droppedneedle_requesting
                                                else R.string.droppedneedle_request,
                                            ),
                                            style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                                            modifier = Modifier
                                                .immersiveClickable(onClick = { state.request(item, artistName) }, enabled = state.busy == null)
                                                .padding(8.dp),
                                        )
                                    }
                                },
                            )
                        }
                    }
                }
                if (state.hasMore) immersiveBlock("more") {
                    Text(
                        stringResource(R.string.droppedneedle_load_more),
                        style = Immersive.Body.copy(color = Immersive.Accent, fontWeight = FontWeight.Medium),
                        modifier = Modifier
                            .immersiveClickable(onClick = { state.load(more = true) }, enabled = !state.loadingMore)
                            .padding(vertical = 8.dp),
                    )
                }
            }
        }
    }
}
