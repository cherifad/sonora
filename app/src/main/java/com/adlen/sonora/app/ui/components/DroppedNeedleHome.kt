// Sonora, a fork of Myspoti, GPL-3.0.
package com.adlen.sonora.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.components.immersiveClickable
import com.adlen.sonora.app.ui.navigation.Routes
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppMuted
import com.adlen.sonora.app.ui.theme.AppSans
import com.adlen.sonora.app.ui.theme.AppText
import com.adlen.sonora.app.ui.theme.tone
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import com.adlen.sonora.droppedneedle.DroppedNeedleSettings
import com.adlen.sonora.engine.R
import com.adlen.sonora.host.android.SonoraRuntime
import com.adlen.sonora.subsonic.ServerCapabilities
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Whether the connected server says it is DroppedNeedle. The Subsonic probe already carries
 * this (`ping`'s `type`), so the home card costs no extra call.
 */
@Composable
fun rememberDroppedNeedleServer(): Boolean {
    val caps by (SonoraRuntime.subsonicApi?.capabilities ?: NullCapabilities).collectAsState()
    return caps?.isDroppedNeedle == true
}

private val NullCapabilities = MutableStateFlow<ServerCapabilities?>(null)

/**
 * The Immersive Home entry: the same 16 dp margin and 64 dp artwork column as the shortcut
 * grid, so its text sits on that column instead of floating between two grids.
 */
@Composable
fun DroppedNeedleHomeEntry(navController: NavController) {
    val context = LocalContext.current
    val detected = rememberDroppedNeedleServer()
    val version by DroppedNeedleSettings.changes.collectAsState()
    val link = remember(version) { DroppedNeedleSettings.load(context) }
    if (!detected && link == null) return
    val openCount = rememberOpenRequestCount(link)
    // The shortcut tile's own metrics: Immersive.Gutter, 56 dp of art, 10 dp to the text.
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Immersive.Gutter, vertical = 5.dp)
            .height(56.dp)
            .clip(Immersive.CoverMedium)
            .background(Immersive.Raised)
            .immersiveClickable(onClick = { navController.navigate(Routes.Requests.route) }),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(Immersive.Page),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = Immersive.Accent)
            }
        }
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(
                stringResource(R.string.droppedneedle_entry_title),
                style = Immersive.Subhead.copy(color = Immersive.Text, fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (link != null) {
                    stringResource(R.string.droppedneedle_entry_linked, link.accountName ?: link.baseUrl)
                } else {
                    stringResource(R.string.droppedneedle_entry_unlinked)
                },
                style = Immersive.Caption,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (openCount != null && openCount!! > 0) {
            Text(
                stringResource(R.string.droppedneedle_open_count, openCount!!),
                style = Immersive.Caption.copy(color = Immersive.Accent),
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Icon(
            Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = Immersive.TextTertiary,
            modifier = Modifier.padding(end = 12.dp),
        )
    }
}

/** The live-ask count for a tile, refreshed while it stays on screen. */
@Composable
internal fun rememberOpenRequestCount(link: DroppedNeedleSettings.Link?): Int? {
    val context = LocalContext.current
    var count by remember(link?.token) { mutableStateOf<Int?>(null) }
    androidx.compose.runtime.LaunchedEffect(link?.token) {
        val client = SonoraRuntime.droppedNeedle(context) ?: return@LaunchedEffect
        while (true) {
            count = runCatching { client.activeCount() }.getOrNull()
            delay(30_000)
        }
    }
    return count
}

/** Home: a way into Requests, shown only on a DroppedNeedle server. */
@Composable
fun DroppedNeedleHomeCard(navController: NavController) {
    val context = LocalContext.current
    val detected = rememberDroppedNeedleServer()
    // Read before the early return: a composable must not add or drop `remember` slots by branch.
    val version by DroppedNeedleSettings.changes.collectAsState()
    val link = remember(version) { DroppedNeedleSettings.load(context) }
    // A linked account is enough: the server can be any Subsonic one, requests have their own link.
    if (!detected && link == null) return
    val openCount = rememberOpenRequestCount(link)
    Row(
        modifier = Modifier.fillMaxWidth()
            .clickable { navController.navigate(Routes.Requests.route) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // The classic grid's columns: 16 dp margin, 48 dp of art, 8 dp to the text.
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            Box(
                Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(tone(0xFF2A2A2A)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.QueueMusic, contentDescription = null, tint = AppAccent)
            }
        }
        Column(Modifier.weight(1f).padding(start = 8.dp)) {
            Text(
                stringResource(R.string.droppedneedle_entry_title),
                color = AppText,
                fontFamily = AppSans,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                if (link != null) {
                    stringResource(R.string.droppedneedle_entry_linked, link.accountName ?: link.baseUrl)
                } else {
                    stringResource(R.string.droppedneedle_entry_unlinked)
                },
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (openCount != null && openCount!! > 0) {
            Text(
                stringResource(R.string.droppedneedle_open_count, openCount!!),
                color = AppAccent,
                fontFamily = AppSans,
                fontSize = 12.sp,
                modifier = Modifier.padding(end = 6.dp),
            )
        }
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = AppMuted)
    }
}
