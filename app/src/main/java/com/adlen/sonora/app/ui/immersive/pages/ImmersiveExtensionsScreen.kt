package com.adlen.sonora.app.ui.immersive.pages

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.adlen.sonora.engine.R
import com.adlen.sonora.extensions.Action
import com.adlen.sonora.extensions.Area
import com.adlen.sonora.extensions.Category
import com.adlen.sonora.extensions.mode
import com.adlen.sonora.app.extensions.Extensions
import com.adlen.sonora.app.extensions.InstalledExtension
import com.adlen.sonora.app.extensions.Registry
import com.adlen.sonora.app.extensions.actionIcon
import com.adlen.sonora.app.extensions.actionLabel
import com.adlen.sonora.app.extensions.areaLabel
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.components.ImmersiveButton
import com.adlen.sonora.app.ui.immersive.components.ImmersiveSearchField
import com.adlen.sonora.app.ui.immersive.components.immersiveClickable
import com.adlen.sonora.app.ui.immersive.screens.ImmersiveChip
import com.adlen.sonora.app.ui.immersive.screens.ImmersiveChipRow
import com.adlen.sonora.app.ui.screens.ActionIcons
import com.adlen.sonora.app.ui.screens.Dot
import com.adlen.sonora.app.ui.screens.ExtIcon
import com.adlen.sonora.app.ui.screens.ExtPill
import com.adlen.sonora.app.ui.screens.InstallPrompt
import com.adlen.sonora.app.ui.screens.UrlDialog
import com.adlen.sonora.app.ui.screens.VersionPill
import com.adlen.sonora.app.ui.screens.Warning
import com.adlen.sonora.app.ui.screens.appVersion
import com.adlen.sonora.app.ui.screens.authorLine
import com.adlen.sonora.app.ui.screens.categoryLabel
import com.adlen.sonora.app.ui.screens.installedRoute
import com.adlen.sonora.app.ui.screens.offer
import com.adlen.sonora.app.ui.screens.rememberEnabler
import com.adlen.sonora.app.ui.screens.rememberPackagePicker
import com.adlen.sonora.app.ui.screens.stateLine
import com.adlen.sonora.app.ui.screens.toastError
import kotlinx.coroutines.launch

/**
 * The extensions page of the Immersive look: the installed ones by area, in grouped rows, with
 * their state and helpers, and the install-from-file / install-from-address actions. Everything
 * the Classic `ExtensionsScreen` does, in this look.
 */
@Composable
fun ImmersiveExtensionsScreen(navController: NavController) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val registry by Extensions.registry.collectAsState()
    val errors by Extensions.errors.collectAsState()
    val statuses by Extensions.statuses.collectAsState()
    val signIns by Extensions.signIns.collectAsState()
    val pickFile = rememberPackagePicker()
    val enable = rememberEnabler()
    var askUrl by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var categoryKey by rememberSaveable { mutableStateOf<String?>(null) }
    val category = categoryKey?.let { Category.of(it) }
    val updates = registry.extensions.filter { it.pendingUpdate != null }.map { it.id }.toSet()
    val present = registry.extensions.mapNotNull { Extensions.manifest(it.id)?.category() }.toSet()
    val categories = Category.entries.filter { it in present || it == category }

    ImmersivePage(title = stringResource(R.string.extensions_title), onBack = { navController.popBackStack() }) {
        item(key = "ext:search") {
            ImmersiveSearchField(
                query = query, onQueryChange = { query = it }, onSubmit = {},
                placeholder = stringResource(R.string.extensions_search),
                modifier = Modifier.padding(horizontal = Immersive.Gutter, vertical = 8.dp),
            )
        }
        if (categories.isNotEmpty()) item(key = "ext:categories") {
            ImmersiveChipRow {
                (listOf<Category?>(null) + categories).forEach { c ->
                    ImmersiveChip(stringResource(categoryLabel(c)), selected = c == category) { categoryKey = if (c == category) null else c?.key }
                }
            }
        }
        if (downloading) immersiveBlock("downloading") {
            Text(stringResource(R.string.extensions_loading), style = Immersive.Caption)
        }

        val matches = { e: InstalledExtension ->
            val m = Extensions.manifest(e.id)
            (category == null || m?.category() == category) &&
                query.lowercase().split(' ').filter { it.isNotBlank() }.all { w -> listOf(e.name, e.author, m?.description.orEmpty(), e.id, m?.tags.orEmpty().joinToString(" ")).any { it.lowercase().contains(w) } }
        }
        if (registry.extensions.isEmpty()) immersiveBlock("none") {
            Text(stringResource(R.string.extensions_none), style = Immersive.Subhead)
        }
        // A source that said its account needs a sign-in: its page, where the extension offers it.
        signIns.forEach { (id, detail) ->
            immersiveBlock("sign-in-$id") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.extension_sign_in_needed, registry.find(id)?.name ?: id), style = Immersive.Subhead)
                    if (detail.isNotBlank()) Text(detail, style = Immersive.Caption)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImmersiveButton(stringResource(R.string.extension_sign_in), onClick = { navController.navigate(installedRoute(id)) })
                        ImmersiveButton(stringResource(R.string.extension_sign_in_later), onClick = { Extensions.dismissSignIn(id) })
                    }
                }
            }
        }
        // By area: the extensions acting there, in order; an area without any is not listed.
        Extensions.byArea().forEach { (area, list) ->
            val inArea = list.filter(matches)
            if (inArea.isNotEmpty()) areaSection(area, inArea, errors, statuses, updates, enable, onOpen = { navController.navigate(installedRoute(it)) })
        }

        immersiveGroup("other-ways", headerRes = R.string.extensions_other_ways) {
            row { ImmersiveGroupRow(stringResource(R.string.extensions_install_file), icon = Icons.Rounded.Folder, chevron = true, onClick = pickFile) }
            row { ImmersiveGroupRow(stringResource(R.string.extensions_install_url), icon = Icons.Rounded.Link, chevron = true, onClick = { askUrl = true }) }
        }
    }

    if (askUrl) UrlDialog(R.string.extensions_install_url, R.string.extensions_url_hint, onDismiss = { askUrl = false }) { url ->
        askUrl = false
        downloading = true
        scope.launch {
            // A GitHub repository's address: its newest release (or default branch), kept on the phone and updated from there.
            // (GitHub, GitLab or Codeberg; `gitlab:group/name` and `codeberg:owner/name` work too.)
            val gitHub = com.adlen.sonora.extensions.GitHubRepo.parse(url)?.takeIf { !url.endsWith(".zip") }
            runCatching {
                if (gitHub != null) com.adlen.sonora.app.extensions.ExtensionUpdates.fromGitHub(gitHub)
                else Extensions.downloadPackage(url).let { (zip, p) -> com.adlen.sonora.app.extensions.ExtensionUpdates.Fetched(zip, p, null) }
            }
                .onSuccess { f -> offer(ctx, f.zip, f.origin?.page() ?: url, f.origin) }
                .onFailure { toastError(ctx, it) }
            downloading = false
        }
    }
    InstallPrompt()
}

/**
 * One area of the Installed tab: its extensions in the user's order (arrows to reorder, "Active" /
 * "Idle" for an exclusive action), and who did what lately, with one-tap turn off.
 */
private fun LazyListScope.areaSection(
    area: Area, list: List<InstalledExtension>, errors: Map<String, String>, statuses: Map<String, com.adlen.sonora.extensions.ExtensionStatus>,
    updates: Set<String>, enable: (String, Boolean) -> Unit, onOpen: (String) -> Unit,
) {
    // The exclusive actions of this area: who acts now.
    val exclusive = Action.entries.filter { it.area == area && it.mode == com.adlen.sonora.extensions.Mode.EXCLUSIVE }
    immersiveGroup(
        "area:$area",
        headerRes = areaLabel(area),
        footerRes = if (area == Area.AUDIO && list.size >= 2) R.string.sources_order_hint else null,
    ) {
        list.forEachIndexed { i, e ->
            row {
                val m = remember(e.id, e.sha256) { Extensions.manifest(e.id) }
                InstalledRow(e, errors[e.id], statuses[e.id], e.id in updates, enable, onOpen = { onOpen(e.id) }) {
                    exclusive.filter { m?.actionSet()?.contains(it) == true }.forEach { a ->
                        val active = Extensions.activeFor(a) == e.id
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 2.dp)
                                .then(if (!active && e.enabled) Modifier.immersiveClickable(onClick = { Extensions.setActive(a, e.id) }, pressedScale = 0.98f) else Modifier),
                        ) {
                            Icon(actionIcon(a), null, tint = if (active) Immersive.Accent else Immersive.TextSecondary, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                if (active) stringResource(R.string.area_active) else stringResource(R.string.area_idle) + " · " + stringResource(R.string.area_make_active, stringResource(actionLabel(a)).lowercase()),
                                style = Immersive.Caption.copy(color = if (active) Immersive.Accent else Immersive.TextSecondary), maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    // Sources are ordered per action, in Settings (see the hint under them).
                    if (list.size >= 2 && area != Area.AUDIO) Row {
                        ImmersiveRowIcon(Icons.Rounded.KeyboardArrowUp, stringResource(R.string.extensions_move_up), enabled = i > 0, tint = Immersive.Text,
                            onClick = { Extensions.movePriority(area, e.id, -1) })
                        ImmersiveRowIcon(Icons.Rounded.KeyboardArrowDown, stringResource(R.string.extensions_move_down), enabled = i < list.lastIndex, tint = Immersive.Text,
                            onClick = { Extensions.movePriority(area, e.id, 1) })
                    }
                }
            }
        }
    }
    item(key = "area-activity:$area") { AreaActivity(area, enable) }
}

/** Who did what in an area lately, each with a one-tap turn off while the extension is on. */
@Composable
private fun AreaActivity(area: Area, enable: (String, Boolean) -> Unit) {
    val activity by Extensions.activity.state.collectAsState()
    val recent = remember(activity, area) { activity.filter { it.area == area }.takeLast(3).asReversed() }
    if (recent.isEmpty()) return
    Column(Modifier.fillMaxWidth().padding(start = Immersive.Gutter + 16.dp, end = Immersive.Gutter - 8.dp, top = 8.dp)) {
        Text(stringResource(R.string.area_activity).uppercase(), style = Immersive.Caption)
        recent.forEach { a ->
            val on = Extensions.registry.value.find(a.extensionId)?.enabled == true
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(a.text, style = Immersive.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(
                    android.text.format.DateUtils.getRelativeTimeSpanString(a.at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString(),
                    style = Immersive.Caption.copy(color = Immersive.TextTertiary), modifier = Modifier.padding(horizontal = 6.dp),
                )
                if (on) TextButton(onClick = { enable(a.extensionId, false) }) {
                    Text(stringResource(R.string.area_turn_off), style = Immersive.Caption.copy(color = Warning))
                }
            }
        }
    }
}

/** An installed row: icon (a dot when it failed), name, version, its state or description, its action icons, the switch; [extra] under it. */
@Composable
private fun InstalledRow(
    e: InstalledExtension, error: String?, status: com.adlen.sonora.extensions.ExtensionStatus?, update: Boolean,
    enable: (String, Boolean) -> Unit, onOpen: () -> Unit, extra: @Composable () -> Unit = {},
) {
    val pkg = remember(e.id, e.sha256) { Extensions.pkg(e.id) }
    val m = pkg?.manifest
    val state = stateLine(e, error, status)
    var askUninstall by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    ImmersiveExtRow(
        onClick = onOpen,
        leading = {
            Box {
                ExtIcon(e.id, e.name, null, pkg?.icon)
                if (state != null) Box(Modifier.align(Alignment.TopEnd)) { Dot(state.second) }
            }
        },
        trailing = {
            ImmersiveRowIcon(Icons.Rounded.DeleteOutline, stringResource(R.string.extension_uninstall), onClick = { askUninstall = true })
            ImmersiveSwitch(e.enabled) { enable(e.id, it) }
        },
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(e.name, style = Immersive.BodyStrong.copy(color = if (e.enabled) Immersive.Text else Immersive.TextSecondary),
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(6.dp))
            VersionPill(e.version)
            if (update) {
                Spacer(Modifier.width(4.dp))
                ExtPill(stringResource(R.string.extensions_update_badge), Immersive.Accent, Immersive.Accent.copy(alpha = 0.18f))
            }
        }
        when {
            state != null -> Text(state.first, style = Immersive.Caption.copy(color = state.second), maxLines = 2, overflow = TextOverflow.Ellipsis)
            !e.enabled -> Text(stringResource(R.string.extension_off), style = Immersive.Caption)
            else -> Text(m?.description?.ifBlank { null } ?: authorLine(e.author, e.origin?.repo), style = Immersive.Caption, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        m?.let { ActionIcons(it.asks().filter { a -> a.key in e.granted }) }
        extra()
    }
    if (askUninstall) AlertDialog(
        onDismissRequest = { askUninstall = false },
        containerColor = Immersive.Raised,
        text = { Text(stringResource(R.string.extension_uninstall_confirm, e.name), style = Immersive.Body) },
        confirmButton = {
            TextButton(onClick = {
                askUninstall = false
                scope.launch { Extensions.uninstall(e.id) }
            }) { Text(stringResource(R.string.extension_uninstall), style = Immersive.BodyStrong.copy(color = Immersive.Destructive)) }
        },
        dismissButton = {
            TextButton(onClick = { askUninstall = false }) {
                Text(stringResource(R.string.extensions_cancel), style = Immersive.BodyStrong.copy(color = Immersive.Accent))
            }
        },
    )
}
