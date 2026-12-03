// Subsonic/OpenSubsonic backend for Sonora. GPL-3.0.
package com.adlen.sonora.app.ui.setup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adlen.sonora.engine.R
import com.adlen.sonora.host.android.SonoraRuntime
import com.adlen.sonora.subsonic.SubsonicClient
import com.adlen.sonora.subsonic.SubsonicConfig
import com.adlen.sonora.subsonic.SubsonicException
import com.adlen.sonora.subsonic.SubsonicNetworkException
import com.adlen.sonora.subsonic.SubsonicSettings
import com.adlen.sonora.app.data.preferences.Look
import com.adlen.sonora.app.data.preferences.LookPref
import com.adlen.sonora.app.ui.immersive.Immersive
import com.adlen.sonora.app.ui.immersive.components.ImmersiveButton
import com.adlen.sonora.app.ui.immersive.pages.ImmersivePage
import com.adlen.sonora.app.ui.theme.AppAccent
import com.adlen.sonora.app.ui.theme.AppBackground
import com.adlen.sonora.app.ui.theme.AppMuted
import com.adlen.sonora.app.ui.theme.AppSans
import com.adlen.sonora.app.ui.theme.AppText
import kotlinx.coroutines.launch

/** Re-open the server form from Settings. */
@Composable
fun SubsonicSetupDialog(onDismiss: () -> Unit, onSaved: () -> Unit) {
    val immersive = LookPref.look == Look.IMMERSIVE
    if (immersive) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(Modifier.fillMaxSize().background(Immersive.Page)) {
                ImmersivePage(title = stringResource(R.string.server_title), onBack = onDismiss) {
                    item(key = "server-form") {
                        Column(Modifier.padding(horizontal = Immersive.Gutter)) {
                            SubsonicServerForm(
                                initial = SubsonicSettings.load(LocalContext.current),
                                onCancel = null,
                                onSaved = { onSaved() },
                            )
                        }
                    }
                }
            }
        }
    } else {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 520.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(AppBackground)
                        .padding(24.dp),
                ) {
                    Text(
                        text = stringResource(R.string.server_title),
                        color = AppText,
                        fontFamily = AppSans,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                    )
                    Spacer(Modifier.height(16.dp))
                    SubsonicServerForm(
                        initial = SubsonicSettings.load(LocalContext.current),
                        onCancel = onDismiss,
                        onSaved = { onSaved() },
                    )
                }
            }
        }
    }
}

@Composable
private fun ServerField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    immersive: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
    password: Boolean = false,
    supporting: (@Composable () -> Unit)? = null,
) {
    if (immersive) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Text(
                label,
                style = Immersive.Caption,
                modifier = Modifier.padding(start = 4.dp, bottom = 6.dp),
            )
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = Immersive.Body,
                cursorBrush = SolidColor(Immersive.Accent),
                visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
                keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White.copy(alpha = 0.08f), Immersive.Button)
                    .padding(horizontal = 14.dp, vertical = 14.dp),
            )
            supporting?.invoke()
        }
    } else {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            label = { Text(label) },
            singleLine = true,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = AppText,
                unfocusedTextColor = AppText,
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                cursorColor = AppAccent,
                focusedBorderColor = AppAccent,
                unfocusedBorderColor = AppMuted,
                focusedLabelColor = AppAccent,
                unfocusedLabelColor = AppMuted,
            ),
            visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            supportingText = supporting,
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
        )
    }
}

@Composable
internal fun SubsonicServerForm(
    initial: SubsonicConfig?,
    onCancel: (() -> Unit)?,
    onSaved: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val immersive = LookPref.look == Look.IMMERSIVE
    var url by remember { mutableStateOf(initial?.baseUrl.orEmpty()) }
    var username by remember { mutableStateOf(initial?.username.orEmpty()) }
    var password by remember { mutableStateOf(initial?.password.orEmpty()) }
    var apiKey by remember { mutableStateOf(initial?.apiKey.orEmpty()) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    fun connect() {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank() || username.isBlank() || password.isBlank()) {
            error = context.getString(R.string.server_form_fill_required)
            return
        }
        val config = SubsonicConfig(
            trimmedUrl,
            username.trim(),
            password,
            apiKey.trim().takeIf { it.isNotBlank() },
        )
        scope.launch {
            busy = true
            error = null
            val result = runCatching {
                SubsonicClient(config, com.adlen.sonora.subsonic.SubsonicTls.client(context, config))
                    .probeCapabilities()
            }
            busy = false
            result.onSuccess {
                SubsonicSettings.save(context, config)
                SonoraRuntime.updateSubsonicConfig(config)
                onSaved()
            }.onFailure {
                error = failureText(context, it)
            }
        }
    }

    ServerField(
        label = stringResource(R.string.server_form_url),
        value = url,
        onValueChange = { url = it },
        immersive = immersive,
        keyboardType = KeyboardType.Uri,
    )
    if (url.trim().startsWith("http://")) {
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.server_form_http_warning),
            style = if (immersive) Immersive.Caption else TextStyle(fontFamily = AppSans, fontSize = 12.sp, lineHeight = 16.sp),
            color = Color(0xFFFFB74D),
        )
    }
    ServerField(
        label = stringResource(R.string.server_form_username),
        value = username,
        onValueChange = { username = it },
        immersive = immersive,
    )
    ServerField(
        label = stringResource(R.string.server_form_password),
        value = password,
        onValueChange = { password = it },
        immersive = immersive,
        keyboardType = KeyboardType.Password,
        password = true,
    )
    ServerField(
        label = stringResource(R.string.server_form_api_key),
        value = apiKey,
        onValueChange = { apiKey = it },
        immersive = immersive,
        keyboardType = KeyboardType.Password,
        password = true,
        supporting = {
            Text(
                stringResource(R.string.server_form_api_key_detail),
                style = if (immersive) Immersive.Caption else TextStyle(fontFamily = AppSans, fontSize = 12.sp),
                color = if (immersive) Immersive.TextSecondary else AppMuted,
            )
        },
    )

    if (error != null) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = error.orEmpty(),
            style = if (immersive) Immersive.Subhead else TextStyle(fontFamily = AppSans, fontSize = 14.sp),
            color = if (immersive) Immersive.Destructive else Color(0xFFFF6B6B),
        )
    }

    Spacer(Modifier.height(20.dp))
    if (immersive) {
        ImmersiveButton(
            text = stringResource(R.string.server_form_connect),
            onClick = { connect() },
            filled = true,
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
        )
        if (onCancel != null) {
            ImmersiveButton(
                text = stringResource(R.string.server_form_cancel),
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    } else {
        Button(
            onClick = { connect() },
            enabled = !busy,
            colors = ButtonDefaults.buttonColors(
                containerColor = AppAccent,
                contentColor = Color.Black,
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
        ) {
            if (busy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = Color.Black,
                )
            } else {
                Text(stringResource(R.string.server_form_connect), fontFamily = AppSans, fontWeight = FontWeight.Bold)
            }
        }
        if (onCancel != null) {
            TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.server_form_cancel), color = AppMuted, fontFamily = AppSans)
            }
        }
    }
}

/** The server's answer in the user's language; only a server-sent message is shown as it came. */
private fun failureText(context: android.content.Context, error: Throwable): String = when (error) {
    is SubsonicException.Auth -> context.getString(R.string.server_error_auth)
    is SubsonicException.NotFound -> context.getString(R.string.server_error_not_found)
    is SubsonicException.Protocol -> context.getString(R.string.server_error_not_subsonic)
    is SubsonicException.Unsupported -> context.getString(R.string.server_error_unsupported, error.feature)
    is SubsonicException.Server -> when {
        !error.fromHttp -> error.message?.takeIf { it.isNotBlank() }
            ?: context.getString(R.string.server_error_refused)
        error.code == 401 || error.code == 403 -> context.getString(R.string.server_error_credentials)
        error.code == 429 -> context.getString(R.string.server_error_rate_limited)
        error.code in 500..599 -> context.getString(R.string.server_error_internal, error.code)
        else -> context.getString(R.string.server_error_http, error.code)
    }
    is SubsonicNetworkException -> context.getString(R.string.server_error_unreachable)
    else -> context.getString(R.string.server_error_generic)
}
