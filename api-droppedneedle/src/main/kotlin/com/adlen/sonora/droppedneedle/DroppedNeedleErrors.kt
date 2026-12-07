// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import java.io.IOException

/**
 * A failed v3 call the UI can explain. The server's error envelope carries a stable
 * SCREAMING_SNAKE_CASE `code`; callers switch on the subtype and show [userMessage], never a
 * raw exception or an HTTP status.
 */
sealed class DroppedNeedleException(
    message: String,
    cause: Throwable? = null,
) : IllegalStateException(message, cause) {

    /** Short, user-facing text; never contains the password or the token. */
    abstract val userMessage: String

    class Auth(message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = message.orEmpty().ifBlank { "Sign in to DroppedNeedle again." }
    }

    class Forbidden(message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = message.orEmpty().ifBlank { "This account may not do that on the server." }
    }

    class NotFound(message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = message.orEmpty().ifBlank { "The server no longer has that request." }
    }

    class Conflict(message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = message.orEmpty().ifBlank { "That request clashes with what the server already has." }
    }

    class InvalidInput(message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = message.orEmpty().ifBlank { "The server could not use that request." }
    }

    /** Too many calls: [retryAfterSeconds] is the server's `Retry-After`, when it sent one. */
    class RateLimited(val retryAfterSeconds: Long?) :
        DroppedNeedleException("The server is rate-limiting requests.") {
        override val userMessage: String
            get() = retryAfterSeconds
                ?.let { "The server is busy. Try again in $it s." }
                ?: "The server is busy. Try again in a minute."
    }

    /** An outside service (MusicBrainz, …) is down; [provider] names it when the server says. */
    class ProviderUnavailable(val provider: String?, message: String) :
        DroppedNeedleException(message) {
        override val userMessage: String
            get() = (provider?.let { "The server's $it lookup is unavailable." }
                ?: "An outside service the server needs is unavailable.") +
                message.orEmpty().takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
    }

    class Server(val code: Int, message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = message.orEmpty().ifBlank { "The server answered with an error ($code)." }
    }

    class Protocol(message: String) : DroppedNeedleException(message) {
        override val userMessage: String
            get() = "This address does not answer the DroppedNeedle API."
    }
}

/**
 * The server could not be reached at all. It stays an [IOException] so the app's existing
 * offline handling ("the server is away") applies without a special case.
 */
class DroppedNeedleNetworkException(message: String, cause: Throwable) :
    IOException(message, cause) {
    val userMessage: String
        get() = "Could not reach DroppedNeedle. Check the address and the network."
}

/** Server `error.code` → typed failure; an unknown code falls back to the HTTP status. */
internal fun droppedNeedleFailure(status: Int, text: String, retryAfter: String?): DroppedNeedleException {
    val error = runCatching {
        text.takeIf { it.isNotBlank() }?.let { org.json.JSONObject(it).optJSONObject("error") }
    }.getOrNull()
    val code = error?.optString("code").orEmpty()
    val message = error?.optString("message").orEmpty().takeIf { it.isNotBlank() }.orEmpty()
    return when (code) {
        "UNAUTHORIZED" -> DroppedNeedleException.Auth(message)
        "FORBIDDEN" -> DroppedNeedleException.Forbidden(message)
        "NOT_FOUND" -> DroppedNeedleException.NotFound(message)
        "CONFLICT" -> DroppedNeedleException.Conflict(message)
        "INVALID_INPUT" -> DroppedNeedleException.InvalidInput(message)
        "RATE_LIMITED" -> DroppedNeedleException.RateLimited(retryAfter?.trim()?.toLongOrNull())
        "PROVIDER_UNAVAILABLE" -> DroppedNeedleException.ProviderUnavailable(
            provider = error?.optJSONObject("details")?.optString("provider")?.takeIf { it.isNotBlank() },
            message = message,
        )
        else -> when (status) {
            401 -> DroppedNeedleException.Auth(message)
            403 -> DroppedNeedleException.Forbidden(message)
            404 -> DroppedNeedleException.NotFound(message)
            409 -> DroppedNeedleException.Conflict(message)
            429 -> DroppedNeedleException.RateLimited(retryAfter?.trim()?.toLongOrNull())
            in 500..599 -> DroppedNeedleException.Server(status, message)
            else -> DroppedNeedleException.Server(status, message)
        }
    }
}
