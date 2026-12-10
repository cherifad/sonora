/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0-or-later,
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/LibraryScreen.kt and
 * app/src/main/java/com/music/bitchord/ui/screens/LibraryPhoneParts.kt at edc1e6f.
 * Modified for Sonora, 2026-10.
 */
package com.adlen.sonora.app.ui.immersive.screens

import com.adlen.sonora.app.ui.immersive.shell.immersiveHazeSource
import com.adlen.sonora.app.ui.immersive.shell.immersiveChromeScroll
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.adlen.sonora.engine.R
import com.adlen.sonora.app.data.api.Api
import com.adlen.sonora.app.data.api.ProfileCache
import com.adlen.sonora.app.data.api.Response
import com.adlen.sonora.app.data.entity.AccountModel
import com.adlen.sonora.app.data.entity.ArtistsModel
import com.adlen.sonora.app.data.entity.LibraryEntry
import com.adlen.sonora.app.data.local.LibraryOrder
import com.adlen.sonora.app.data.preferences.isLibraryGridView
import com.adlen.sonora.app.data.preferences.setLibraryGridView
import com.adlen.sonora.app.ui.components.FastScrollbar
import com.adlen.sonora.app.ui.components.pressHint
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.components.ImmersiveCover
import com.adlen.sonora.app.ui.immersive.components.ImmersiveMessageState
import com.adlen.sonora.app.ui.immersive.components.ImmersiveMoreButton
import com.adlen.sonora.app.ui.immersive.components.ImmersiveSearchField
import com.adlen.sonora.app.ui.immersive.components.SectionHeader
import com.adlen.sonora.app.ui.immersive.components.immersiveClickable
import com.adlen.sonora.app.ui.immersive.components.immersiveLibrarySkeleton
import com.adlen.sonora.app.ui.immersive.components.immersiveThumbnailBorder
import com.adlen.sonora.app.ui.immersive.shell.ImmersiveBarAction
import com.adlen.sonora.app.ui.immersive.shell.ImmersiveLargeTitle
import com.adlen.sonora.app.ui.immersive.shell.ImmersiveTopBar
import com.adlen.sonora.app.ui.immersive.shell.immersiveTopContentPadding
import com.adlen.sonora.app.ui.immersive.shell.rememberTopBarCollapse
import com.adlen.sonora.app.ui.navigation.Routes
import com.adlen.sonora.app.ui.navigation.TabReselect
import com.adlen.sonora.app.ui.navigation.albumRoute
import com.adlen.sonora.app.ui.navigation.artistRoute
import com.adlen.sonora.app.ui.navigation.folderRoute
import com.adlen.sonora.app.ui.navigation.localPlaylistRoute
import com.adlen.sonora.app.ui.navigation.showRoute
import com.adlen.sonora.app.ui.navigation.playlistRoute
import com.adlen.sonora.app.ui.screens.ContextViewModel
import com.adlen.sonora.app.ui.screens.LOCAL_PLAYLIST_PREFIX
import com.adlen.sonora.app.ui.screens.LibraryCreateSheet
import com.adlen.sonora.app.ui.screens.LibraryEntryCover
import com.adlen.sonora.app.ui.screens.LibraryItemSheet
import com.adlen.sonora.app.ui.viewmodel.LibraryViewModel
import com.adlen.sonora.app.data.local.LibraryChip
import com.adlen.sonora.app.data.local.LibraryChips
import androidx.compose.runtime.saveable.rememberSaveable

/** The chips under the title, in the Classic order; their logic is the shared [LibraryChips]. */
private val LibraryChipLabels = listOfNotNull(
    LibraryChip.PLAYLISTS to R.string.library_chip_playlists,
    LibraryChip.BY_ME to R.string.library_chip_by_me,
    LibraryChip.ARTISTS to R.string.library_chip_artists,
    LibraryChip.ALBUMS to R.string.library_chip_albums,
    // No podcast support in this backend: the chip would open an empty list.
    (LibraryChip.PODCASTS to R.string.library_chip_podcasts)
        .takeIf { com.adlen.sonora.app.data.api.Features.PODCASTS },
    // No "Songs" chip: the library lists folders, artists and albums, and that filter could only
    // ever show the pinned Liked Songs / Local Files rows under an empty page (reported).
)

/**
 * Your Library in the Immersive look: the page's large title, the sort and list/grid controls,
 * kind pills and an optional search, then the saved playlists and albums (Liked Songs, Local
 * Files, Downloaded and the phone's own playlists pinned on top) and the followed artists. The
 * data, ordering, drag-to-reorder, sheets and re-tap-to-top are those of the Classic screen.
 */
@Composable
fun ImmersiveLibraryScreen(navController: NavController) {
    val vm: LibraryViewModel = viewModel()
    val entries by vm.entries.collectAsState()
    val account by vm.account.collectAsState()
    val followedArtists by vm.followedArtists.collectAsState()
    val followedShows by vm.followedShows.collectAsState()
    val context = LocalContext.current
    LaunchedEffect(Unit) { ProfileCache.ensure(context) }

    // The first lists of the library load in the background, ready before a tap.
    LaunchedEffect((entries as? Response.Success)?.data?.take(8)?.map { it.spotifyId }) {
        val top = (entries as? Response.Success)?.data.orEmpty().take(8).mapNotNull { e ->
            when {
                e.isFolder || e.spotifyId.startsWith(LOCAL_PLAYLIST_PREFIX) -> null
                e.spotifyId in setOf(Api.HomeCache.LOCAL_FILES_ID, Api.HomeCache.DOWNLOADS_ID, Api.HomeCache.EPISODES_ID) -> null
                e.spotifyId == Api.HomeCache.LIKED_SONGS_ID -> "liked" to ""
                e.isPlaylist -> "playlist" to e.spotifyId
                else -> "album" to e.spotifyId
            }
        }
        if (top.isNotEmpty()) ContextViewModel.prefetchSoon(top)
    }

    var showAccount by remember { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var sorting by remember { mutableStateOf(false) }
    var itemMenu by remember { mutableStateOf<LibraryEntry?>(null) }
    // Rows or a grid of covers, persisted across runs.
    var gridView by remember { mutableStateOf(isLibraryGridView(context)) }
    var searchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf(LibraryChip.ALL) }
    // The shows are only read once the Podcasts chip is chosen.
    LaunchedEffect(kind) { if (kind == LibraryChip.PODCASTS) vm.loadFollowedShows() }

    if (showAccount) {
        ImmersiveAccountSheet(
            account = (account as? Response.Success)?.data ?: AccountModel(),
            navController = navController,
            onDismiss = { showAccount = false },
        )
    }
    if (creating) LibraryCreateSheet(navController, onDismiss = { creating = false }, onLibraryChanged = { vm.load() })
    if (sorting) ImmersiveLibrarySortSheet(onDismiss = { sorting = false })
    itemMenu?.let { LibraryItemSheet(it, onDismiss = { itemMenu = null }, onChanged = { vm.load() }) }

    val loading = entries is Response.Loading
    val (allEntries, pinned) = libraryEntries(entries)
    // "By me" filters on Spotify parent URIs: without any, the chip could never match anything.
    val showByMe = remember(allEntries) { allEntries.any { it.ownerUri.startsWith("spotify:user:") } }
    // The kind and search filters only run again when their inputs change, not on every recomposition.
    // Read through the name, which redraws the screen once the account is known.
    val myId = ProfileCache.name?.let { ProfileCache.id }
    val (shownEntries, shownArtists) = remember(kind, allEntries, followedArtists, followedShows, searchQuery, myId) {
        val (byKind, artists) = LibraryChips.apply(
            kind, allEntries, followedArtists, LIBRARY_SONG_IDS, myId, followedShows, setOf(Api.HomeCache.EPISODES_ID),
        )
        if (searchQuery.isBlank()) byKind to artists
        else byKind.filter {
            it.name.contains(searchQuery, ignoreCase = true) || it.subtitle.contains(searchQuery, ignoreCase = true)
        } to artists.filter { it.name.contains(searchQuery, ignoreCase = true) }
    }
    // Only the whole library, unfiltered, can be put in a new order.
    val reorderLevel = if (kind == LibraryChip.ALL && searchQuery.isBlank()) LibraryOrder.ROOT else null

    val title = stringResource(R.string.navigationbar_musicappitems_yourlibrary_title)
    // A search with no match is not an empty library: name the query, as the Search page does.
    val emptyMessage = when {
        searchQuery.isNotBlank() -> stringResource(R.string.assisted_curation_search_empty_view_no_result_title, searchQuery)
        // A kind filter with nothing in it is not an empty library either.
        kind != LibraryChip.ALL -> stringResource(R.string.library_filter_empty)
        else -> stringResource(R.string.library_empty)
    }
    val listState = rememberLazyListState()
    val gridState = rememberLazyGridState()
    val header: @Composable () -> Unit = {
        LibraryHeader(
            title = title,
            gridView = gridView,
            onToggleGrid = {
                gridView = !gridView
                setLibraryGridView(context, gridView)
            },
            onSort = { sorting = true },
            searchActive = searchActive,
            query = searchQuery,
            onQuery = { searchQuery = it },
            onCloseSearch = {
                searchActive = false
                searchQuery = ""
            },
            kind = kind,
            onKind = { kind = LibraryChips.toggle(kind, it) },
            showByMe = showByMe,
        )
    }
    val avatar = (account as? Response.Success)?.data

    val refreshing by vm.refreshing.collectAsState()
    Box(Modifier.fillMaxSize().background(Immersive.Page)) {
      // Pull down to read the library again, as in the Classic look.
      androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = { vm.refresh() },
        modifier = Modifier.fillMaxSize(),
      ) {
        if (gridView && !loading) {
            LibraryGrid(
                gridState = gridState,
                header = header,
                entries = shownEntries,
                artists = shownArtists,
                emptyMessage = emptyMessage,
                loadFailed = entries !is Response.Success,
                onRetry = { vm.load() },
                navController = navController,
                reorderLevel = reorderLevel,
                pinned = pinned,
                onMenu = { itemMenu = it },
            )
        } else {
            LibraryList(
                listState = listState,
                header = header,
                loading = loading,
                entries = shownEntries,
                artists = shownArtists,
                emptyMessage = emptyMessage,
                loadFailed = !loading && entries !is Response.Success,
                onRetry = { vm.load() },
                navController = navController,
                reorderLevel = reorderLevel,
                pinned = pinned,
                onMenu = { itemMenu = it },
            )
        }
      }
        val collapse = if (gridView && !loading) gridCollapse(gridState) else rememberTopBarCollapse(listState)
        ImmersiveTopBar(title, collapse) {
            ImmersiveBarAction(
                Icons.Rounded.Add,
                stringResource(R.string.create_playlist_content_description),
                onClick = { creating = true },
            )
            ImmersiveBarAction(
                Icons.Rounded.Search,
                stringResource(R.string.library_search_text_hint),
                onClick = {
                    searchActive = !searchActive
                    if (!searchActive) searchQuery = ""
                },
                tint = if (searchActive) Immersive.Accent else Immersive.Text,
            )
            // The whole 44 dp slot takes the tap, not only the 36 dp disc in it.
            Box(
                Modifier.size(44.dp).immersiveClickable(onClick = { showAccount = true }),
                contentAlignment = Alignment.Center,
            ) {
                AvatarDisc(
                    url = avatar?.imageUrl,
                    initial = avatar?.name?.trim()?.firstOrNull()?.uppercase() ?: "•",
                    contentDescription = stringResource(R.string.account_title),
                    onClick = null,
                )
            }
        }
    }

    // Re-tap on the Library tab: an animated scroll back to the top of the rows already loaded.
    LaunchedEffect(gridView, loading) {
        TabReselect.library.collect {
            if (gridView && !loading) {
                if (gridState.firstVisibleItemIndex != 0 || gridState.firstVisibleItemScrollOffset != 0) gridState.animateScrollToItem(0)
            } else if (listState.firstVisibleItemIndex != 0 || listState.firstVisibleItemScrollOffset != 0) {
                listState.animateScrollToItem(0)
            }
        }
    }
}

/** The library rows that hold songs rather than a playlist, for [LibraryChips.apply]. */
private val LIBRARY_SONG_IDS = setOf(Api.HomeCache.LIKED_SONGS_ID, Api.HomeCache.LOCAL_FILES_ID, Api.HomeCache.DOWNLOADS_ID)

/** The collapse fraction (0..1) of a grid page, as [rememberTopBarCollapse] gives a list's. */
@Composable
internal fun gridCollapse(state: LazyGridState): () -> Float {
    val distancePx = with(LocalDensity.current) { 40.dp.toPx() }
    return remember(state, distancePx) {
        val fraction: () -> Float = {
            if (state.firstVisibleItemIndex > 0) 1f
            else (state.firstVisibleItemScrollOffset / distancePx).coerceIn(0f, 1f)
        }
        fraction
    }
}

/**
 * The library's entries with the app's own folders in: Liked Songs, Local Files and Downloaded
 * stay on top, then the phone's own playlists, the rest following the chosen sort. The second
 * value is how many entries at the top never move.
 */
@Composable
private fun libraryEntries(entries: Response<List<LibraryEntry>>): Pair<List<LibraryEntry>, Int> {
    val localName = stringResource(R.string.local_files_title)
    val downloadsName = stringResource(R.string.collection_downloaded)
    val localSubtitle = stringResource(R.string.assisted_curation_search_playlist) + " • " + stringResource(R.string.local_playlist_subtitle)
    val likedName = stringResource(R.string.collection_liked_songs_title)
    val packageName = LocalContext.current.packageName
    val hasDownloads = com.adlen.sonora.app.data.offline.OfflineStore.tracks.isNotEmpty() ||
        com.adlen.sonora.app.data.offline.OfflineDownloader.requests.isNotEmpty()
    val base = (entries as? Response.Success)?.data ?: emptyList()
    val rootPinned = base.indexOfFirst { it.spotifyId == Api.HomeCache.LIKED_SONGS_ID } + 2 + (if (hasDownloads) 1 else 0)
    val all = base.map {
        if (it.spotifyId == Api.HomeCache.LIKED_SONGS_ID) it.copy(name = likedName, subtitle = "") else it
    }.let { list ->
        val local = LibraryEntry(
            spotifyId = Api.HomeCache.LOCAL_FILES_ID, name = localName, subtitle = "",
            coverUri = "android.resource://$packageName/drawable/local_files_cover", isPlaylist = true,
        )
        val downloads = LibraryEntry(
            spotifyId = Api.HomeCache.DOWNLOADS_ID, name = downloadsName, subtitle = "", coverUri = "", isPlaylist = true,
        )
        val at = list.indexOfFirst { it.spotifyId == Api.HomeCache.LIKED_SONGS_ID } + 1
        // The phone's own playlists: files of this phone, not on the account.
        val localLists = com.adlen.sonora.app.data.local.LocalPlaylists.list().map { p ->
            LibraryEntry(
                spotifyId = LOCAL_PLAYLIST_PREFIX + p.id, name = p.name,
                subtitle = localSubtitle, coverUri = "", isPlaylist = true,
            )
        }
        list.take(at) + local + (if (hasDownloads) listOf(downloads) else emptyList()) + localLists + list.drop(at)
    }.let { list ->
        LibraryOrder.version
        LibraryOrder.arrange(list, LibraryOrder.sort, LibraryOrder.custom(LibraryOrder.ROOT), rootPinned)
    }
    return all to rootPinned
}

/** Title, sort and view controls, the optional search field and the kind pills: one list item. */
@Composable
private fun LibraryHeader(
    title: String,
    gridView: Boolean,
    onToggleGrid: () -> Unit,
    onSort: () -> Unit,
    searchActive: Boolean,
    query: String,
    onQuery: (String) -> Unit,
    onCloseSearch: () -> Unit,
    kind: LibraryChip,
    onKind: (LibraryChip) -> Unit,
    showByMe: Boolean,
) {
    Column {
        // The title itself scrolls the list to its top.
        Box(
            Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                TabReselect.emit(Routes.Library.route)
            },
        ) { ImmersiveLargeTitle(title) }
        // Offline: say it here too. Home had the banner, the Library silently showed cached rows.
        com.adlen.sonora.app.ui.components.OfflineBanner(
            Modifier.padding(horizontal = Immersive.Gutter, vertical = 6.dp),
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = Immersive.Gutter).padding(bottom = 2.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.immersiveClickable(onClick = onSort)
                    .heightIn(min = 48.dp)
                    .wrapContentHeight(Alignment.CenterVertically)
                    .padding(vertical = 6.dp),
            ) {
                Icon(Icons.Rounded.SwapVert, contentDescription = null, tint = Immersive.Text, modifier = Modifier.size(18.dp))
                Text(
                    text = stringResource(libraryOrderLabel(LibraryOrder.sort)),
                    style = Immersive.Subhead.copy(color = Immersive.Text, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onToggleGrid),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painter = painterResource(if (gridView) R.drawable.ic_view_list else R.drawable.ic_view_grid),
                    contentDescription = stringResource(if (gridView) R.string.list_view else R.string.grid_view),
                    tint = Immersive.Text,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        AnimatedVisibility(
            visible = searchActive,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(horizontal = Immersive.Gutter).padding(top = 4.dp, bottom = 4.dp),
            ) {
                ImmersiveSearchField(
                    query = query,
                    onQueryChange = onQuery,
                    onSubmit = {},
                    placeholder = stringResource(R.string.library_search_text_hint),
                    modifier = Modifier.weight(1f),
                )
                // A visible way out of the search: the top bar's icon toggles it, which nobody
                // could see once the field was open (reported).
                Text(
                    text = stringResource(R.string.cancel),
                    style = Immersive.Subhead.copy(color = Immersive.Accent, fontWeight = FontWeight.SemiBold),
                    modifier = Modifier
                        .immersiveClickable(onClick = onCloseSearch)
                        .heightIn(min = 48.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .padding(start = 12.dp, end = 4.dp),
                )
            }
        }
        // The selected chip is scrolled into view: with six chips on a narrow phone the last one
        // was left half off-screen after being chosen (reported).
        val chipScroll = rememberScrollState()
        val chipRequester = remember { BringIntoViewRequester() }
        LaunchedEffect(kind) { chipRequester.bringIntoView() }
        ImmersiveChipRow(scrollState = chipScroll) {
            LibraryChipLabels
                .filter { (chip, _) -> chip != LibraryChip.BY_ME || showByMe }
                .forEach { (k, label) ->
                ImmersiveChip(
                    label = stringResource(label),
                    selected = k == kind,
                    onClick = { onKind(k) },
                    modifier = if (k == kind) Modifier.bringIntoViewRequester(chipRequester) else Modifier,
                )
            }
        }
    }
}

/** Lays the content out [inset] wider on each side, for a full-width row inside a padded grid. */
internal fun Modifier.immersiveBleed(inset: Dp): Modifier = layout { measurable, constraints ->
    val px = inset.roundToPx()
    val width = constraints.maxWidth + 2 * px
    val placeable = measurable.measure(constraints.copy(minWidth = width, maxWidth = width))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-px, 0) }
}

/** Albums, playlists and folders start loading under the finger. */
private fun prefetchLibraryEntry(entry: LibraryEntry) = when {
    entry.isFolder || entry.spotifyId.startsWith(LOCAL_PLAYLIST_PREFIX) || entry.spotifyId.startsWith(Api.HomeCache.SHOW_PREFIX) -> Unit
    entry.spotifyId == Api.HomeCache.LOCAL_FILES_ID || entry.spotifyId == Api.HomeCache.DOWNLOADS_ID || entry.spotifyId == Api.HomeCache.EPISODES_ID || entry.spotifyId == Api.HomeCache.NEW_EPISODES_ID -> Unit
    entry.spotifyId == Api.HomeCache.LIKED_SONGS_ID -> ContextViewModel.prefetch("liked", "")
    entry.isPlaylist -> ContextViewModel.prefetch("playlist", entry.spotifyId)
    else -> ContextViewModel.prefetch("album", entry.spotifyId)
}

private fun openLibraryEntry(entry: LibraryEntry, navController: NavController) {
    if (entry.isFolder) navController.navigate(folderRoute(entry.folderUri, entry.name))
    else if (entry.spotifyId.startsWith(LOCAL_PLAYLIST_PREFIX)) navController.navigate(localPlaylistRoute(entry.spotifyId.removePrefix(LOCAL_PLAYLIST_PREFIX)))
    else if (entry.spotifyId.startsWith(Api.HomeCache.SHOW_PREFIX)) navController.navigate(showRoute(entry.spotifyId.removePrefix(Api.HomeCache.SHOW_PREFIX), entry.name))
    else if (entry.spotifyId == Api.HomeCache.DOWNLOADS_ID) navController.navigate(Routes.Downloads.route)
    else if (entry.spotifyId == Api.HomeCache.LOCAL_FILES_ID) navController.navigate(Routes.LocalFiles.route)
    else if (entry.spotifyId == Api.HomeCache.LIKED_SONGS_ID) navController.navigate(Routes.Liked.route)
    else if (entry.spotifyId == Api.HomeCache.EPISODES_ID) navController.navigate(Routes.Episodes.route)
    else if (entry.spotifyId == Api.HomeCache.NEW_EPISODES_ID) navController.navigate(Routes.NewEpisodes.route)
    else if (entry.isPlaylist) navController.navigate(playlistRoute(entry.spotifyId, entry.name))
    else navController.navigate(albumRoute(entry.name, entry.artists, entry.spotifyId))
}

/** The rows layout. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LibraryList(
    listState: LazyListState,
    header: @Composable () -> Unit,
    loading: Boolean,
    entries: List<LibraryEntry>,
    artists: List<ArtistsModel>,
    emptyMessage: String,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    navController: NavController,
    reorderLevel: String?,
    pinned: Int,
    onMenu: (LibraryEntry) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    // The rows as shown, moved live under the finger; saved when the finger lifts. One state
    // for the screen's life: the drag gestures hold on to it.
    var rows by remember { mutableStateOf(entries.distinctBy { LibraryOrder.key(it) }) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(0f) }
    val level by rememberUpdatedState(reorderLevel)
    val fixed by rememberUpdatedState(pinned)
    LaunchedEffect(entries) {
        if (dragKey == null) rows = entries.distinctBy { LibraryOrder.key(it) }
    }

    // Moves the dragged row to the row its centre is over (pinned rows excluded).
    fun follow() {
        val key = dragKey ?: return
        val info = listState.layoutInfo.visibleItemsInfo
        val dragged = info.firstOrNull { it.key == key } ?: return
        val centre = dragged.offset + dragOffset + dragged.size / 2f
        val target = info.firstOrNull { it.key != key && it.key is String && centre.toInt() in it.offset until it.offset + it.size } ?: return
        val from = rows.indexOfFirst { LibraryOrder.key(it) == key }
        val to = rows.indexOfFirst { LibraryOrder.key(it) == target.key }
        if (from < fixed || to < fixed || from < 0 || to < 0) return
        // Keeps the list still when the first visible row is involved.
        if (listState.firstVisibleItemIndex == from || listState.firstVisibleItemIndex == to) {
            listState.requestScrollToItem(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset)
        }
        rows = rows.toMutableList().apply { add(to, removeAt(from)) }
        dragOffset += dragged.offset - target.offset
    }

    fun finish() {
        val at = level
        if (dragKey != null && at != null) LibraryOrder.saveCustom(at, rows.drop(fixed).map { LibraryOrder.key(it) })
        dragKey = null
        dragOffset = 0f
    }

    // Near the top or bottom edge, the list scrolls by itself while a row is dragged.
    LaunchedEffect(dragKey) {
        if (dragKey == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        while (dragKey != null) {
            val info = listState.layoutInfo
            val dragged = info.visibleItemsInfo.firstOrNull { it.key == dragKey }
            if (dragged != null) {
                val top = dragged.offset + dragOffset
                val bottom = top + dragged.size
                val speed = when {
                    bottom > info.viewportEndOffset - edge -> 18f
                    top < info.viewportStartOffset + edge -> -18f
                    else -> 0f
                }
                if (speed != 0f) {
                    val moved = listState.scrollBy(speed)
                    dragOffset += moved
                    follow()
                }
            }
            withFrameNanos { }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(top = immersiveTopContentPadding(), bottom = Immersive.BottomChrome),
            modifier = Modifier.fillMaxSize().immersiveHazeSource().immersiveChromeScroll(),
        ) {
            item(key = "library:header") { header() }
            if (loading) {
                immersiveLibrarySkeleton()
                return@LazyColumn
            }
            if (entries.isEmpty() && artists.isEmpty() && !loadFailed) {
                item(key = "library:empty") { ImmersiveMessageState(emptyMessage) }
            }
            itemsIndexed(rows, key = { _, e -> LibraryOrder.key(e) }) { index, entry ->
                val key = LibraryOrder.key(entry)
                val dragged = dragKey == key
                val movable = reorderLevel != null && index >= pinned
                LibraryEntryRow(
                    entry = entry,
                    onMenu = { onMenu(entry) },
                    modifier = Modifier
                        // Same modifier chain while dragging: changing its shape would rebuild the
                        // gesture detector below and cancel the drag as soon as it starts.
                        .animateItem(
                            fadeInSpec = null, fadeOutSpec = null,
                            placementSpec = if (dragged) null else spring(
                                stiffness = Spring.StiffnessMediumLow,
                                visibilityThreshold = IntOffset.VisibilityThreshold,
                            ),
                        )
                        .zIndex(if (dragged) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragged) dragOffset else 0f
                            if (dragged) { scaleX = 1.03f; scaleY = 1.03f }
                        }
                        .background(if (dragged) Immersive.Raised else androidx.compose.ui.graphics.Color.Transparent, Immersive.CoverMedium)
                        .pressHint { prefetchLibraryEntry(entry) }
                        .immersiveClickable(onClick = { openLibraryEntry(entry, navController) }, pressedScale = 0.98f)
                        // Inside the clickable, so a long press that ends without moving opens nothing.
                        .then(
                            if (!movable) Modifier else Modifier.pointerInput(key) {
                                try {
                                    detectDragGesturesAfterLongPress(
                                        onDragStart = {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            dragKey = key
                                            dragOffset = 0f
                                        },
                                        onDrag = { change, amount -> change.consume(); dragOffset += amount.y; follow() },
                                        onDragEnd = { finish() },
                                        onDragCancel = { finish() },
                                    )
                                } finally {
                                    if (dragKey == key) finish()
                                }
                            },
                        ),
                )
            }
            // Artists followed on the account.
            if (artists.isNotEmpty()) {
                item(key = "library:artists-header") { SectionHeader(stringResource(R.string.song_dna_search_chip_followed_artists)) }
                itemsIndexed(artists, key = { _, a -> "artist:${a.id.ifBlank { a.name }}" }) { _, artist ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .immersiveClickable(onClick = { navController.navigate(artistRoute(artist.name, artist.id)) }, pressedScale = 0.98f)
                            .padding(horizontal = Immersive.Gutter, vertical = 4.dp),
                    ) {
                        ImmersiveCover(artist.coverUri, Modifier.size(52.dp), CircleShape)
                        Column(Modifier.padding(start = 14.dp)) {
                            Text(
                                text = artist.name,
                                style = Immersive.Body.copy(fontWeight = FontWeight.Medium),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(text = stringResource(R.string.artist_subtitle), style = Immersive.Subhead)
                        }
                    }
                }
            }
            if (loadFailed) {
                item(key = "library:error") {
                    ImmersiveMessageState(
                        message = stringResource(R.string.library_error),
                        actionLabel = stringResource(R.string.home_retry),
                        onAction = onRetry,
                    )
                }
            }
        }
        FastScrollbar(listState, Modifier.align(Alignment.CenterEnd))
    }
}

/** One row of the library: a cover, the name, the creator or kind, a pin mark and the menu. */
@Composable
private fun LibraryEntryRow(entry: LibraryEntry, onMenu: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Immersive.Gutter, vertical = 4.dp),
    ) {
        val shape = Immersive.CoverSmall
        LibraryEntryCover(
            entry,
            Modifier.size(52.dp).clip(shape).background(Immersive.Raised).immersiveThumbnailBorder(shape),
        )
        Column(modifier = Modifier.padding(start = 14.dp).weight(1f)) {
            Text(
                text = entry.name,
                style = Immersive.Body.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (entry.pinned) {
                    Icon(
                        Icons.Rounded.PushPin, contentDescription = null, tint = Immersive.Accent,
                        modifier = Modifier.padding(end = 4.dp).size(12.dp),
                    )
                }
                Text(text = entry.subtitle, style = Immersive.Subhead, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        if (entry.uri.isNotBlank()) ImmersiveMoreButton(onClick = onMenu)
    }
}

/** The grid layout: square covers with the name and creator underneath, artists as circles. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LibraryGrid(
    gridState: LazyGridState,
    header: @Composable () -> Unit,
    entries: List<LibraryEntry>,
    artists: List<ArtistsModel>,
    emptyMessage: String,
    loadFailed: Boolean,
    onRetry: () -> Unit,
    navController: NavController,
    reorderLevel: String?,
    pinned: Int,
    onMenu: (LibraryEntry) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    // Same as the list view, in two dimensions: the tile follows the finger and takes the place
    // of the tile its centre is over.
    var rows by remember { mutableStateOf(entries.distinctBy { LibraryOrder.key(it) }) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragOffset by remember { mutableStateOf(Offset.Zero) }
    val level by rememberUpdatedState(reorderLevel)
    val fixed by rememberUpdatedState(pinned)
    LaunchedEffect(entries) {
        if (dragKey == null) rows = entries.distinctBy { LibraryOrder.key(it) }
    }

    fun follow() {
        val key = dragKey ?: return
        val info = gridState.layoutInfo.visibleItemsInfo
        val dragged = info.firstOrNull { it.key == key } ?: return
        val cx = dragged.offset.x + dragOffset.x + dragged.size.width / 2f
        val cy = dragged.offset.y + dragOffset.y + dragged.size.height / 2f
        val target = info.firstOrNull {
            it.key != key && it.key is String &&
                cx >= it.offset.x && cx < it.offset.x + it.size.width && cy >= it.offset.y && cy < it.offset.y + it.size.height
        } ?: return
        val from = rows.indexOfFirst { LibraryOrder.key(it) == key }
        val to = rows.indexOfFirst { LibraryOrder.key(it) == target.key }
        if (from < fixed || to < fixed || from < 0 || to < 0) return
        if (gridState.firstVisibleItemIndex == from || gridState.firstVisibleItemIndex == to) {
            gridState.requestScrollToItem(gridState.firstVisibleItemIndex, gridState.firstVisibleItemScrollOffset)
        }
        rows = rows.toMutableList().apply { add(to, removeAt(from)) }
        dragOffset += Offset((dragged.offset.x - target.offset.x).toFloat(), (dragged.offset.y - target.offset.y).toFloat())
    }

    fun finish() {
        val at = level
        if (dragKey != null && at != null) LibraryOrder.saveCustom(at, rows.drop(fixed).map { LibraryOrder.key(it) })
        dragKey = null
        dragOffset = Offset.Zero
    }

    LaunchedEffect(dragKey) {
        if (dragKey == null) return@LaunchedEffect
        val edge = with(density) { 72.dp.toPx() }
        while (dragKey != null) {
            val info = gridState.layoutInfo
            val dragged = info.visibleItemsInfo.firstOrNull { it.key == dragKey }
            if (dragged != null) {
                val top = dragged.offset.y + dragOffset.y
                val bottom = top + dragged.size.height
                val speed = when {
                    bottom > info.viewportEndOffset - edge -> 18f
                    top < info.viewportStartOffset + edge -> -18f
                    else -> 0f
                }
                if (speed != 0f) {
                    val moved = gridState.scrollBy(speed)
                    dragOffset += Offset(0f, moved)
                    follow()
                }
            }
            withFrameNanos { }
        }
    }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(com.adlen.sonora.app.ui.components.windowSize().columns(3, 170.dp)),
        modifier = Modifier.fillMaxSize().immersiveHazeSource().immersiveChromeScroll(),
        contentPadding = PaddingValues(
            start = Immersive.Gutter, end = Immersive.Gutter,
            top = immersiveTopContentPadding(), bottom = Immersive.BottomChrome,
        ),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "library:header", span = { GridItemSpan(maxLineSpan) }) {
            Box(Modifier.immersiveBleed(Immersive.Gutter)) { header() }
        }
        if (entries.isEmpty() && artists.isEmpty() && !loadFailed) {
            item(key = "library:empty", span = { GridItemSpan(maxLineSpan) }) {
                ImmersiveMessageState(emptyMessage)
            }
        }
        itemsIndexed(rows, key = { _, e -> LibraryOrder.key(e) }) { index, entry ->
            val key = LibraryOrder.key(entry)
            val dragged = dragKey == key
            val movable = reorderLevel != null && index >= pinned
            val shape = Immersive.CoverMedium
            Column(
                modifier = Modifier
                    // Same modifier chain while dragging (see the list view).
                    .animateItem(
                        fadeInSpec = null, fadeOutSpec = null,
                        placementSpec = if (dragged) null else spring(
                            stiffness = Spring.StiffnessMediumLow,
                            visibilityThreshold = IntOffset.VisibilityThreshold,
                        ),
                    )
                    .zIndex(if (dragged) 1f else 0f)
                    .graphicsLayer {
                        translationX = if (dragged) dragOffset.x else 0f
                        translationY = if (dragged) dragOffset.y else 0f
                        if (dragged) { scaleX = 1.06f; scaleY = 1.06f }
                    }
                    .pressHint { prefetchLibraryEntry(entry) }
                    .immersiveClickable(onClick = { openLibraryEntry(entry, navController) })
                    .then(
                        if (!movable) Modifier else Modifier.pointerInput(key) {
                            try {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        dragKey = key
                                        dragOffset = Offset.Zero
                                    },
                                    onDrag = { change, amount -> change.consume(); dragOffset += amount; follow() },
                                    onDragEnd = { finish() },
                                    onDragCancel = { finish() },
                                )
                            } finally {
                                if (dragKey == key) finish()
                            }
                        },
                    ),
            ) {
                Box {
                    LibraryEntryCover(
                        entry,
                        Modifier.fillMaxWidth().aspectRatio(1f).clip(shape).background(Immersive.Raised).immersiveThumbnailBorder(shape),
                    )
                    if (!movable) {
                        // The list rows have this menu; the grid tiles had no way to rename, pin or delete.
                        androidx.compose.material3.IconButton(
                            onClick = { onMenu(entry) },
                            modifier = Modifier.align(Alignment.TopEnd).padding(2.dp).size(36.dp),
                        ) {
                            androidx.compose.material3.Icon(
                                Icons.Rounded.MoreHoriz,
                                contentDescription = stringResource(R.string.immersive_detail_more),
                                tint = Immersive.Text,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = entry.name,
                    style = Immersive.Subhead.copy(color = Immersive.Text, fontWeight = FontWeight.Medium),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.subtitle.isNotBlank()) {
                    Text(text = entry.subtitle, style = Immersive.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (artists.isNotEmpty()) {
            item(key = "library:artists-header", span = { GridItemSpan(maxLineSpan) }) {
                Box(Modifier.immersiveBleed(Immersive.Gutter)) { SectionHeader(stringResource(R.string.song_dna_search_chip_followed_artists)) }
            }
            itemsIndexed(artists, key = { _, a -> "artist:${a.id.ifBlank { a.name }}" }) { _, artist ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.immersiveClickable(onClick = { navController.navigate(artistRoute(artist.name, artist.id)) }),
                ) {
                    ImmersiveCover(artist.coverUri, Modifier.fillMaxWidth().aspectRatio(1f), CircleShape)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = artist.name,
                        style = Immersive.Subhead.copy(color = Immersive.Text, fontWeight = FontWeight.Medium),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    Text(text = stringResource(R.string.artist_subtitle), style = Immersive.Caption, textAlign = TextAlign.Center)
                }
            }
        }
        if (loadFailed) {
            item(key = "library:error", span = { GridItemSpan(maxLineSpan) }) {
                ImmersiveMessageState(
                    message = stringResource(R.string.library_error),
                    actionLabel = stringResource(R.string.home_retry),
                    onAction = onRetry,
                )
            }
        }
    }
}
