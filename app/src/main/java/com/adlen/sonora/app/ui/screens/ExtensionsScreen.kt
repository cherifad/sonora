package com.adlen.sonora.app.ui.screens

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.adlen.sonora.engine.R
import com.adlen.sonora.extensions.Category
import com.adlen.sonora.extensions.Action
import com.adlen.sonora.extensions.Area
import com.adlen.sonora.extensions.mode
import com.adlen.sonora.app.extensions.actionIcon
import com.adlen.sonora.app.extensions.actionLabel
import com.adlen.sonora.app.extensions.areaIcon
import com.adlen.sonora.app.extensions.areaLabel
import com.adlen.sonora.app.extensions.Extensions
import com.adlen.sonora.app.extensions.InstalledExtension
import com.adlen.sonora.app.ui.components.SearchClearButton
import com.adlen.sonora.app.ui.navigation.Routes
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppMuted
import com.adlen.sonora.app.ui.theme.AppText
import com.adlen.sonora.app.ui.theme.tone
import kotlinx.coroutines.launch

internal fun installedRoute(id: String) = "${Routes.Extension.route}/${Uri.encode(id)}"

// ── The installed extensions, by area; install from a file or an address ──

@Composable
fun ExtensionsScreen(navController: NavController) {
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

    Page(R.string.extensions_title, navController) {
        SearchField(query) { query = it }
        CategoryChips(Category.entries.filter { it in present || it == category }, category) { categoryKey = it?.key }
        if (downloading) Text(stringResource(R.string.extensions_loading), color = AppMuted, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 20.dp))

        val matches = { e: InstalledExtension ->
            val m = Extensions.manifest(e.id)
            (category == null || m?.category() == category) &&
                query.lowercase().split(' ').filter { it.isNotBlank() }.all { w ->
                    listOf(e.name, e.author, m?.description.orEmpty(), e.id, m?.tags.orEmpty().joinToString(" ")).any { it.lowercase().contains(w) }
                }
        }
        if (registry.extensions.isEmpty()) {
            Text(stringResource(R.string.extensions_none), color = AppMuted, fontSize = 14.sp, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp))
        }
        // A source that said its account needs a sign-in: its page, where the extension offers it.
        signIns.forEach { (id, detail) ->
            val name = registry.find(id)?.name ?: id
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(stringResource(R.string.extension_sign_in_needed, name), color = AppText, fontSize = 14.sp)
                if (detail.isNotBlank()) Text(detail, color = AppMuted, fontSize = 12.sp)
                Row {
                    OutlinedButton(onClick = { navController.navigate(installedRoute(id)) }, border = BorderStroke(1.dp, AppMuted.copy(alpha = 0.6f))) {
                        Text(stringResource(R.string.extension_sign_in), color = AppText)
                    }
                    androidx.compose.material3.TextButton(onClick = { Extensions.dismissSignIn(id) }) { Text(stringResource(R.string.extension_sign_in_later), color = AppMuted) }
                }
            }
        }
        // By area: the extensions acting there, in order; an area without any is not listed.
        Extensions.byArea().forEach { (area, list) ->
            val shown = list.filter(matches)
            if (shown.isNotEmpty()) AreaSection(area, shown, errors, statuses, updates, enable,
                onOpen = { navController.navigate(installedRoute(it)) })
        }
        ExtDivider()
        ExtSection(R.string.extensions_other_ways)
        InstallButtons(onFile = pickFile, onUrl = { askUrl = true })
        Spacer(Modifier.height(com.adlen.sonora.app.ui.components.bottomBarsSpace()))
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

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit) {
    val focus = remember { FocusRequester() }
    if (com.adlen.sonora.app.ui.navigation.isImmersive()) {
        com.adlen.sonora.app.ui.immersive.components.ImmersiveSearchField(
            query = query, onQueryChange = onChange, onSubmit = {},
            placeholder = stringResource(R.string.extensions_search),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        return
    }
    OutlinedTextField(
        value = query, onValueChange = onChange, singleLine = true,
        placeholder = { Text(stringResource(R.string.extensions_search), color = AppMuted) },
        leadingIcon = { Icon(Icons.Default.Search, null, tint = AppMuted) },
        trailingIcon = if (query.isEmpty()) null else { { SearchClearButton(focus, AppMuted) { onChange("") } } },
        shape = RoundedCornerShape(24.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = AppText, unfocusedTextColor = AppText, focusedBorderColor = AppAccent, unfocusedBorderColor = tone(0xFF3E3E3E),
            focusedContainerColor = tone(0xFF1E1E1E), unfocusedContainerColor = tone(0xFF1E1E1E), cursorColor = AppAccent,
        ),
        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp).heightIn(min = 48.dp).focusRequester(focus),
    )
}

/** "All" and the [categories] that have an extension in the tab. */
@Composable
private fun CategoryChips(categories: List<Category>, selected: Category?, onSelect: (Category?) -> Unit) {
    if (categories.isEmpty()) return
    val immersive = com.adlen.sonora.app.ui.navigation.isImmersive()
    val chipOn = if (immersive) com.adlen.sonora.app.ui.immersive.Immersive.Accent else AppAccent
    val chipOff = if (immersive) com.adlen.sonora.app.ui.immersive.Immersive.Raised else tone(0xFF2A2A2A)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        (listOf<Category?>(null) + categories).forEach { c ->
            val on = c == selected
            Text(stringResource(categoryLabel(c)), color = if (on) (if (immersive) Color.White else Color.Black) else AppText, fontSize = 13.sp, maxLines = 1,
                modifier = Modifier.clip(RoundedCornerShape(50)).background(if (on) chipOn else chipOff)
                    .clickable { onSelect(if (on) null else c) }.padding(horizontal = 14.dp, vertical = 7.dp))
        }
    }
}

/**
 * One area of the Installed tab: its icon and name, the extensions acting there in the user's
 * order (arrows to reorder, "Active" / "Idle" for an exclusive action), and who did what lately,
 * with one-tap turn off.
 */
@Composable
private fun AreaSection(
    area: Area, list: List<InstalledExtension>, errors: Map<String, String>, statuses: Map<String, com.adlen.sonora.extensions.ExtensionStatus>, updates: Set<String>, enable: (String, Boolean) -> Unit, onOpen: (String) -> Unit) {
    val activity by Extensions.activity.state.collectAsState()
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 18.dp, bottom = 4.dp)) {
        Icon(areaIcon(area), null, tint = AppAccent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Text(stringResource(areaLabel(area)), color = AppText, fontSize = 17.sp, fontWeight = FontWeight.Bold)
    }
    // The exclusive actions of this area: who acts now.
    val exclusive = Action.entries.filter { it.area == area && it.mode == com.adlen.sonora.extensions.Mode.EXCLUSIVE }
    list.forEachIndexed { i, e ->
        val m = remember(e.id, e.sha256) { Extensions.manifest(e.id) }
        InstalledRow(e, errors[e.id], statuses[e.id], e.id in updates, enable, onOpen = { onOpen(e.id) }) {
            exclusive.filter { m?.actionSet()?.contains(it) == true }.forEach { a ->
                val active = Extensions.activeFor(a) == e.id
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 2.dp)
                    .clickable(enabled = !active && e.enabled) { Extensions.setActive(a, e.id) }) {
                    Icon(actionIcon(a), null, tint = if (active) AppAccent else AppMuted, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (active) stringResource(R.string.area_active) else stringResource(R.string.area_idle) + " · " + stringResource(R.string.area_make_active, stringResource(actionLabel(a)).lowercase()),
                        color = if (active) AppAccent else AppMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            // Sources are ordered per action, in Settings (see the hint under them).
            if (list.size >= 2 && area != Area.AUDIO) Row {
                IconButton(onClick = { Extensions.movePriority(area, e.id, -1) }, enabled = i > 0, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.KeyboardArrowUp, stringResource(R.string.extensions_move_up), tint = if (i > 0) AppText else AppMuted.copy(alpha = 0.3f))
                }
                IconButton(onClick = { Extensions.movePriority(area, e.id, 1) }, enabled = i < list.lastIndex, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.KeyboardArrowDown, stringResource(R.string.extensions_move_down), tint = if (i < list.lastIndex) AppText else AppMuted.copy(alpha = 0.3f))
                }
            }
        }
    }
    if (area == Area.AUDIO && list.size >= 2) Text(stringResource(R.string.sources_order_hint), color = AppMuted, fontSize = 12.sp,
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp))
    // Who did what here lately.
    val recent = remember(activity, area) { activity.filter { it.area == area }.takeLast(3).asReversed() }
    if (recent.isNotEmpty()) {
        Text(stringResource(R.string.area_activity), color = AppMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 20.dp, top = 6.dp))
        recent.forEach { a ->
            val on = Extensions.registry.value.find(a.extensionId)?.enabled == true
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp)) {
                Text(a.text, color = AppMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Text(android.text.format.DateUtils.getRelativeTimeSpanString(a.at, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString(),
                    color = AppMuted.copy(alpha = 0.7f), fontSize = 11.sp, modifier = Modifier.padding(horizontal = 6.dp))
                if (on) androidx.compose.material3.TextButton(onClick = { enable(a.extensionId, false) }) { Text(stringResource(R.string.area_turn_off), color = Warning, fontSize = 12.sp) }
            }
        }
    }
}

/** An installed row: icon (a dot when it failed), name, version, its state or description, its action icons, the switch; [extra] under it. */
@Composable
private fun InstalledRow(e: InstalledExtension, error: String?, status: com.adlen.sonora.extensions.ExtensionStatus?, update: Boolean, enable: (String, Boolean) -> Unit, onOpen: () -> Unit, extra: @Composable () -> Unit = {}) {
    val pkg = remember(e.id, e.sha256) { Extensions.pkg(e.id) }
    val m = pkg?.manifest
    val state = stateLine(e, error, status)
    var askUninstall by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen).padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Box {
            ExtIcon(e.id, e.name, null, pkg?.icon)
            if (state != null) Box(Modifier.align(Alignment.TopEnd).padding(0.dp)) { Dot(state.second) }
        }
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(e.name, color = if (e.enabled) AppText else AppMuted, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(6.dp))
                VersionPill(e.version)
                if (update) { Spacer(Modifier.width(4.dp)); ExtPill(stringResource(R.string.extensions_update_badge), AppAccent, AppAccent.copy(alpha = 0.18f)) }
            }
            when {
                state != null -> Text(state.first, color = state.second, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                !e.enabled -> Text(stringResource(R.string.extension_off), color = AppMuted, fontSize = 12.sp)
                else -> Text(m?.description?.ifBlank { null } ?: authorLine(e.author, e.origin?.repo), color = AppMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            m?.let { ActionIcons(it.asks().filter { a -> a.key in e.granted }) }
            extra()
        }
        IconButton(onClick = { askUninstall = true }) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.extension_uninstall), tint = AppMuted)
        }
        Switch(checked = e.enabled, onCheckedChange = { enable(e.id, it) })
    }
    if (askUninstall) androidx.compose.material3.AlertDialog(
        onDismissRequest = { askUninstall = false },
        containerColor = tone(0xFF282828),
        text = { Text(stringResource(R.string.extension_uninstall_confirm, e.name), color = AppText) },
        confirmButton = {
            TextButton(onClick = {
                askUninstall = false
                scope.launch { Extensions.uninstall(e.id) }
            }) { Text(stringResource(R.string.extension_uninstall), color = Warning) }
        },
        dismissButton = { TextButton(onClick = { askUninstall = false }) { Text(stringResource(R.string.extensions_cancel), color = AppText) } },
    )
}

@Composable
private fun InstallButtons(onFile: () -> Unit, onUrl: () -> Unit) {
    if (com.adlen.sonora.app.ui.navigation.isImmersive()) {
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            com.adlen.sonora.app.ui.immersive.components.ImmersiveButton(stringResource(R.string.extensions_install_file), onFile)
            com.adlen.sonora.app.ui.immersive.components.ImmersiveButton(stringResource(R.string.extensions_install_url), onUrl)
        }
        return
    }
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val border = BorderStroke(1.dp, AppMuted.copy(alpha = 0.5f))
        OutlinedButton(onClick = onFile, border = border) { Text(stringResource(R.string.extensions_install_file), color = AppText, fontSize = 13.sp) }
        OutlinedButton(onClick = onUrl, border = border) { Text(stringResource(R.string.extensions_install_url), color = AppText, fontSize = 13.sp) }
    }
}
