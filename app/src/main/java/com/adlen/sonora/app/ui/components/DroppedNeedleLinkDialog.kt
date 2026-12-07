// Sonora, a fork of Myspoti, GPL-3.0.
package com.adlen.sonora.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.adlen.sonora.app.ui.immersive.pages.ImmersiveGroupRow
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppBackground
import com.adlen.sonora.app.ui.theme.AppDestructive
import com.adlen.sonora.app.ui.theme.AppMuted
import com.adlen.sonora.app.ui.theme.AppSans
import com.adlen.sonora.app.ui.theme.AppText
import com.adlen.sonora.droppedneedle.DroppedNeedleClient
import com.adlen.sonora.droppedneedle.DroppedNeedleConfig
import com.adlen.sonora.droppedneedle.DroppedNeedleSettings
import com.adlen.sonora.engine.R
import com.adlen.sonora.host.android.SonoraRuntime
import com.adlen.sonora.subsonic.SubsonicSettings
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** The companion token's label: stable, so reconnecting replaces the previous token. */
internal const val DROPPEDNEEDLE_TOKEN_LABEL = "Sonora on Android"

/**
 * The link form: the site root, the account and its password, once. The password is traded
 * for a named companion token and never stored; the temporary login session is logged out of
 * as soon as the token is in hand.
 */
@Composable
fun DroppedNeedleLinkDialog(
    onDismiss: () -> Unit,
    onLinked: (DroppedNeedleSettings.Link) -> Unit,
    onUnlinked: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val existing = remember { DroppedNeedleSettings.load(context) }
    var server by remember {
        mutableStateOf(
            existing?.baseUrl
                ?: DroppedNeedleConfig.siteRoot(SubsonicSettings.load(context)?.baseUrl.orEmpty())
                ?: "",
        )
    }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun connect() {
        if (working || server.isBlank() || username.isBlank() || password.isBlank()) return
        working = true
        error = null
        scope.launch {
            try {
                val client = DroppedNeedleClient(DroppedNeedleConfig(server))
                val login = client.login(username.trim(), password)
                client.updateToken(login.token)
                val minted = client.mintDeviceSession(DROPPEDNEEDLE_TOKEN_LABEL)
                // The password login was only a way in: end that session, keep the device token.
                runCatching { client.logout() }
                val link = DroppedNeedleSettings.Link(
                    baseUrl = DroppedNeedleConfig(server).normalized().baseUrl,
                    token = minted.token,
                    sessionId = minted.id,
                    expiresAt = minted.expiresAt,
                    accountName = login.account.displayName.ifBlank { login.account.username.orEmpty() },
                    role = login.account.role,
                )
                SonoraRuntime.linkDroppedNeedle(context, link)
                onLinked(link)
            } catch (e: Throwable) {
                error = when (e) {
                    is com.adlen.sonora.droppedneedle.DroppedNeedleException -> e.userMessage
                    is com.adlen.sonora.droppedneedle.DroppedNeedleNetworkException -> e.userMessage
                    else -> e.message ?: "Could not connect."
                }
            } finally {
                working = false
            }
        }
    }

    Dialog(onDismissRequest = { if (!working) onDismiss() }) {
        Column(
            Modifier
                .widthIn(max = 520.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(AppBackground)
                .padding(20.dp),
        ) {
            Text(
                stringResource(R.string.droppedneedle_link_title),
                color = AppText,
                fontFamily = AppSans,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(R.string.droppedneedle_link_intro),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = server,
                onValueChange = { server = it },
                label = { Text(stringResource(R.string.droppedneedle_server)) },
                singleLine = true,
                enabled = !working,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                label = { Text(stringResource(R.string.droppedneedle_username)) },
                singleLine = true,
                enabled = !working,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = { Text(stringResource(R.string.droppedneedle_password)) },
                singleLine = true,
                enabled = !working,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                modifier = Modifier.fillMaxWidth(),
            )
            error?.let {
                Spacer(Modifier.height(8.dp))
                Text(it, color = AppDestructive, fontFamily = AppSans, fontSize = 13.sp)
            }
            Spacer(Modifier.height(16.dp))
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (working) {
                    CircularProgressIndicator(Modifier.padding(end = 12.dp), color = AppAccent, strokeWidth = 2.dp)
                }
                if (existing != null) {
                    TextButton(
                        onClick = {
                            // Revoke the token on the server too, then forget it here.
                            scope.launch {
                                val client = SonoraRuntime.droppedNeedle(context)
                                val sessionId = existing.sessionId
                                if (client != null && sessionId != null) {
                                    runCatching { client.revokeSession(sessionId) }
                                }
                                SonoraRuntime.unlinkDroppedNeedle(context)
                            }
                            onUnlinked()
                            onDismiss()
                        },
                        enabled = !working,
                    ) {
                        Text(stringResource(R.string.droppedneedle_unlink), color = AppDestructive)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { if (!working) onDismiss() }, enabled = !working) {
                    Text(stringResource(R.string.droppedneedle_cancel), color = AppMuted)
                }
                Button(
                    onClick = ::connect,
                    enabled = !working && server.isNotBlank() && username.isNotBlank() && password.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AppAccent),
                ) {
                    Text(stringResource(R.string.droppedneedle_connect))
                }
            }
        }
    }
}

/** Classic Settings row: the link state, and the requests page behind a tap. */
@Composable
fun DroppedNeedleSettingsRow(onOpen: () -> Unit) {
    val context = LocalContext.current
    val detected = rememberDroppedNeedleServer()
    val version by DroppedNeedleSettings.changes.collectAsState()
    // Read every value before the early return: `remember` slots must not move between branches.
    val link = remember(version) { DroppedNeedleSettings.load(context) }
    var showLink by remember { mutableStateOf(false) }
    // Nothing on a Navidrome or Jellyfin server, unless a link was made before the server moved.
    if (!detected && link == null) return
    Row(
        modifier = Modifier.fillMaxWidth().clickable {
            if (link != null) onOpen() else showLink = true
        }.padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.droppedneedle_link_title),
                color = AppText,
                fontFamily = AppSans,
                fontSize = 16.sp,
            )
            Text(
                link?.let { LinkDetail(it) } ?: stringResource(R.string.droppedneedle_link_none),
                color = AppMuted,
                fontFamily = AppSans,
                fontSize = 12.sp,
            )
        }
        if (link != null) {
            TextButton(onClick = { showLink = true }) {
                Text(stringResource(R.string.droppedneedle_reconnect), color = AppAccent, fontSize = 12.sp)
            }
        }
    }
    if (showLink) {
        DroppedNeedleLinkDialog(
            onDismiss = { showLink = false },
            onLinked = { showLink = false },
            onUnlinked = { showLink = false },
        )
    }
}

/** Immersive Settings row. */
@Composable
fun DroppedNeedleImmersiveRow(onOpen: () -> Unit) {
    val context = LocalContext.current
    val detected = rememberDroppedNeedleServer()
    val version by DroppedNeedleSettings.changes.collectAsState()
    val link = remember(version) { DroppedNeedleSettings.load(context) }
    var showLink by remember { mutableStateOf(false) }
    if (!detected && link == null) return
    ImmersiveGroupRow(
        stringResource(R.string.droppedneedle_link_title),
        detail = link?.let { LinkDetail(it) } ?: stringResource(R.string.droppedneedle_link_none),
        icon = Icons.Rounded.QueueMusic,
        chevron = true,
        onClick = { if (link != null) onOpen() else showLink = true },
    )
    if (showLink) {
        DroppedNeedleLinkDialog(
            onDismiss = { showLink = false },
            onLinked = { showLink = false },
            onUnlinked = { showLink = false },
        )
    }
}

@Composable
private fun LinkDetail(link: DroppedNeedleSettings.Link): String {
    val who = stringResource(
        R.string.droppedneedle_link_connected,
        link.accountName ?: link.baseUrl,
    )
    val until = link.expiresAt?.let {
        DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date(it * 1000))
    }
    return if (until != null) {
        "$who · " + stringResource(R.string.droppedneedle_link_expires, until)
    } else {
        who
    }
}

/** The row text for a linked account; also used by the screen's header. */
@Composable
internal fun droppedNeedleAccountLine(link: DroppedNeedleSettings.Link): String =
    link.accountName ?: link.baseUrl
