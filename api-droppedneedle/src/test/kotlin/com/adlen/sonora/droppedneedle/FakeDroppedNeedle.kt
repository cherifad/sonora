// The DroppedNeedle v3 REST API for Sonora: music requests, not playback. GPL-3.0.
package com.adlen.sonora.droppedneedle

import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import java.io.IOException

/** One request a test server was asked to answer. */
internal data class RecordedRequest(
    val method: String,
    val url: HttpUrl,
    val authorization: String?,
    val body: String?,
) {
    fun json(): org.json.JSONObject =
        org.json.JSONObject(requireNotNull(body) { "the request carried no body" })
}

/**
 * A v3 server in an interceptor: the test answers [handler], and every request is recorded so
 * a contract test can assert the method, the path, the auth header and the body.
 */
internal class FakeDroppedNeedle(
    private val handler: (RecordedRequest) -> Pair<Int, String> = { 200 to "{}" },
) {
    val requests = mutableListOf<RecordedRequest>()

    /** Sent as `Retry-After` on the next answers, when set. */
    var retryAfter: String? = null

    val http: OkHttpClient = OkHttpClient.Builder().addInterceptor { chain ->
        val request: Request = chain.request()
        val body = request.body?.let { b ->
            Buffer().also { b.writeTo(it) }.readUtf8().takeIf { b.contentLength() != 0L }
        }
        val recorded = RecordedRequest(
            method = request.method,
            url = request.url,
            authorization = request.header("Authorization"),
            body = body,
        )
        requests += recorded
        val (code, text) = handler(recorded)
        Response.Builder()
            .request(request)
            .protocol(Protocol.HTTP_1_1)
            .code(code)
            .message(if (code in 200..299) "OK" else "Error")
            .apply { retryAfter?.let { header("Retry-After", it) } }
            .body(text.toResponseBody("application/json".toMediaType()))
            .build()
    }.build()

    fun client(token: String? = "dnk_test"): DroppedNeedleClient = DroppedNeedleClient(
        DroppedNeedleConfig("https://music.example", token),
        http,
    )
}

/** A client whose connections are refused, like a server out of reach. */
internal fun offlineDroppedNeedle(): DroppedNeedleClient = DroppedNeedleClient(
    DroppedNeedleConfig("https://music.example", "dnk_test"),
    OkHttpClient.Builder().addInterceptor { throw IOException("connection refused") }.build(),
)

internal fun ok(body: String): Pair<Int, String> = 200 to body

/** The server's error envelope, with the code and message a given status carries. */
internal fun error(code: Int, message: String? = null, provider: String? = null): Pair<Int, String> {
    val name = when (code) {
        400 -> "INVALID_INPUT"
        401 -> "UNAUTHORIZED"
        403 -> "FORBIDDEN"
        404 -> "NOT_FOUND"
        409 -> "CONFLICT"
        429 -> "RATE_LIMITED"
        503 -> "PROVIDER_UNAVAILABLE"
        else -> "INTERNAL_ERROR"
    }
    val text = message ?: when (code) {
        401 -> "Invalid username or password."
        409 -> "The library already holds that song."
        429 -> "Too many requests."
        503 -> "MusicBrainz is unavailable."
        else -> "Something went wrong."
    }
    val details = provider?.let { """{"provider":"$it"}""" } ?: "null"
    return code to """{"error":{"code":"$name","message":"$text","details":$details}}"""
}
