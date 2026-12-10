/*
 * Adapted from BitChord (https://github.com/kushagrasinghx/BitChord), GPL-3.0-or-later,
 * sharedUi/src/jvmSharedMain/kotlin/com/music/bitchord/ui/screens/HomeScreen.kt at edc1e6f.
 * The sheet's rows are those of Sonora's Classic Home profile sheet. Modified for Sonora, 2026-10.
 */
package com.adlen.sonora.app.ui.immersive.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.adlen.sonora.engine.R
import com.adlen.sonora.app.data.api.ProfileCache
import com.adlen.sonora.app.di.Graph
import com.adlen.sonora.app.di.SessionActions
import com.adlen.sonora.app.ui.components.AboutSheet
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.components.ImmersiveCover
import com.adlen.sonora.app.ui.components.spotifyImageUrl
import com.bumptech.glide.integration.compose.CrossFade
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.adlen.sonora.app.ui.immersive.components.immersiveClickable
import com.adlen.sonora.app.ui.navigation.Routes
import com.adlen.sonora.app.ui.navigation.profileRoute

/**
 * The profile picture as a disc (the first letter of the name until it loads), opening [onClick];
 * null when the caller takes the tap on a wider area around it.
 */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun ProfileDisc(onClick: (() -> Unit)?, modifier: Modifier = Modifier) {
    val avatar = ProfileCache.imageUrl
    val initial = ProfileCache.name?.trim()?.firstOrNull()?.uppercase() ?: "•"
    AvatarDisc(
        url = avatar,
        initial = initial,
        contentDescription = stringResource(R.string.recently_played_user_profile),
        onClick = onClick,
        modifier = modifier,
    )
}

/** A round avatar: the picture at [url], or [initial] on the accent while there is none. */
@OptIn(ExperimentalGlideComposeApi::class)
@Composable
internal fun AvatarDisc(
    url: String?,
    initial: String,
    contentDescription: String?,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
    size: Dp = 36.dp,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(size)
            .let { if (onClick != null) it.immersiveClickable(onClick = onClick) else it }
            .clip(CircleShape)
            .background(Immersive.Accent),
    ) {
        // The letter stays under the picture: a cover that fails to load leaves it visible
        // (an empty dark disc was reported when the account image could not be fetched).
        Text(
            text = initial,
            style = Immersive.BodyStrong.copy(color = Immersive.Page, fontWeight = FontWeight.Bold),
        )
        val model = spotifyImageUrl(url)
        if (model != null) {
            GlideImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                transition = CrossFade,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
            )
        }
    }
}

/**
 * The profile sheet behind the avatar: account name and picture (open the public profile),
 * settings, recap, history, the account page, support, about and sign-out. The same rows and
 * actions as the Classic Home screen's sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ImmersiveProfileSheet(onOpen: (route: String) -> Unit, onDismiss: () -> Unit, onOpenAbout: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val config = com.adlen.sonora.subsonic.SubsonicSettings.load(context)
    val name = config?.username ?: ProfileCache.name.orEmpty()
    val avatar = ProfileCache.imageUrl
    val myId = ProfileCache.id
    var showServer by remember { mutableStateOf(false) }
    // Opened in full: half-open, the sheet and its list both moved under the finger.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = Immersive.Raised,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 16.dp),
        ) {
            // Name and picture open the public profile.
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = myId != null, role = Role.Button) { myId?.let { onOpen(profileRoute(it, name)) } }
                    .padding(horizontal = Immersive.Gutter, vertical = 8.dp),
            ) {
                AvatarDisc(
                    url = avatar,
                    initial = name.trim().firstOrNull()?.uppercase() ?: "•",
                    contentDescription = null,
                    onClick = null,
                    size = 48.dp,
                )
                Text(
                    text = name.ifBlank { stringResource(R.string.immersive_screens_account) },
                    style = Immersive.Headline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 14.dp),
                )
            }
            if (myId != null) {
                Text(
                    text = stringResource(R.string.view_profile),
                    style = Immersive.Caption,
                    modifier = Modifier.padding(start = 82.dp, bottom = 4.dp),
                )
            }
            HorizontalDivider(color = Immersive.Separator, modifier = Modifier.padding(vertical = 8.dp))
            SheetRow(stringResource(R.string.settings_title), stringResource(R.string.settings_detail)) {
                onOpen(Routes.Settings.route)
            }
            SheetRow(stringResource(R.string.server_title), config?.baseUrl ?: stringResource(R.string.server_no_server)) { showServer = true }
            SheetRow(stringResource(R.string.creator_biography_section_title), stringResource(R.string.about_detail)) {
                // Over the sheet, About left two stacked sheets; close this one first.
                onDismiss()
                onOpenAbout()
            }
        }
    }
    if (showServer) {
        com.adlen.sonora.app.ui.setup.SubsonicSetupDialog(
            onDismiss = { showServer = false },
            onSaved = {
                showServer = false
                (context as? android.app.Activity)?.recreate()
            },
        )
    }
}

@Composable
private fun SheetRow(
    title: String,
    detail: String?,
    titleColor: androidx.compose.ui.graphics.Color = Immersive.Text,
    onClick: () -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = Immersive.Gutter, vertical = if (detail == null) 14.dp else 10.dp),
    ) {
        Text(title, style = Immersive.Body.copy(color = titleColor))
        if (detail != null) Text(detail, style = Immersive.Caption)
    }
}
