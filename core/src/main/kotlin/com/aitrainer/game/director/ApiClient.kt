package com.aitrainer.game.director

import java.net.URI

/**
 * Stage-1 model API client skeleton (OpenAI-style chat completions).
 *
 * Credential isolation (design v2 section 5): this is the only
 * component that ever sees the model credential, obtained through
 * [credentialProvider] at request-build time, and it is placed only
 * in the Authorization header of a request whose URL is derived from
 * the player-configured [ApiClientConfig.apiBaseUrl]. Nothing here is
 * shared with the browsing channel ([WebFetcher]).
 *
 * No network transport is wired in stage 1 and nothing calls this
 * from the game loop yet. Every failure mode — bad config, missing
 * credential, transport error, HTTP error, malformed JSON — returns
 * [ApiResult.Failure]; this class never throws into caller code and
 * never logs (in particular it never logs the credential, headers,
 * request body, or response body).
 */
data class ApiClientConfig(
    /** Player-configured base, e.g. "https://api.example.com/v1". */
    val apiBaseUrl: String,
    val modelName: String,
    val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    val maxResponseBytes: Int = DEFAULT_MAX_RESPONSE_BYTES,
    /** Null leaves the provider default. */
    val temperature: Double? = null,
    /** Null leaves the provider default; otherwise sent as "max_tokens". */
    val maxTokens: Int? = null,
    /**
     * Explicit consent for plaintext-http credential transport to a
     * non-loopback host. Default false (fail closed).
     */
    val allowPlaintextHttpCredential: Boolean = false,
) {
    init {
        require(connectTimeoutMs in 1..MAX_TIMEOUT_MS_CAP) { "connectTimeoutMs out of range" }
        require(readTimeoutMs in 1..MAX_TIMEOUT_MS_CAP) { "readTimeoutMs out of range" }
        require(maxResponseBytes in 1..MAX_RESPONSE_BYTES_CAP) { "maxResponseBytes out of range" }
        require(temperature == null || (temperature.isFinite() && temperature in 0.0..2.0)) {
            "temperature out of range"
        }
        require(maxTokens == null || maxTokens in 1..MAX_TOKENS_CAP) { "maxTokens out of range" }
    }

    /**
     * True when the configured base would send the credential over
     * plaintext http to a non-loopback host. This requires explicit
     * [allowPlaintextHttpCredential] consent; the settings warning by
     * itself is not consent. Loopback http (local model) is exempt.
     */
    val isPlaintextHttpToRemoteHost: Boolean
        get() {
            val uri = try {
                URI(apiBaseUrl.trim())
            } catch (e: Exception) {
                return false
            }
            return isPlaintextHttpToRemoteHost(uri)
        }

    companion object {
        /** Shared URL classification for client, settings and transport guards. */
        fun isPlaintextHttpToRemoteHost(uri: URI): Boolean {
            if (!uri.scheme.equals("http", ignoreCase = true)) return false
            val host = uri.host?.lowercase()?.trimEnd('.')?.removeSurrounding("[", "]")
                ?: return true
            val loopback = host == "localhost" || host.endsWith(".localhost") ||
                host == "::1" || host == "0:0:0:0:0:0:0:1" ||
                (host.split('.').let { parts ->
                    parts.size == 4 && parts[0] == "127" &&
                        parts.all { part ->
                            part.isNotEmpty() && part.all(Char::isDigit) &&
                                (part.toIntOrNull() ?: 256) in 0..255 &&
                                !(part.length > 1 && part[0] == '0')
                        }
                })
            return !loopback
        }

        const val DEFAULT_CONNECT_TIMEOUT_MS = 10_000
        const val DEFAULT_READ_TIMEOUT_MS = 60_000
        const val DEFAULT_MAX_RESPONSE_BYTES = 1024 * 1024

        const val MAX_TIMEOUT_MS_CAP = 120_000
        const val MAX_RESPONSE_BYTES_CAP = 4 * 1024 * 1024
        const val MAX_TOKENS_CAP = 200_000
    }
}

data class ChatMessage(val role: String, val content: String)

enum class ApiFailureReason {
    INVALID_CONFIG,
    PLAINTEXT_HTTP_NOT_CONSENTED,
    MISSING_CREDENTIAL,
    TRANSPORT_NOT_WIRED,
    TRANSPORT_FAILURE,
    HTTP_ERROR,
    RESPONSE_TOO_LARGE,
    PARSE_ERROR,
    EMPTY_RESPONSE,
}

sealed class ApiResult {
    data class Success(
        val content: String,
        val model: String?,
        val finishReason: String?,
    ) : ApiResult()

    /** [message] is generic; it never contains the credential or bodies. */
    data class Failure(val reason: ApiFailureReason, val message: String) : ApiResult()
}

/**
 * A fully built request. [headers] contains the credential, so
 * [toString] is redacted and callers must not log [headers] or [body].
 */
class ApiHttpRequest internal constructor(
    val url: URI,
    val headers: Map<String, String>,
    val body: String,
) {
    override fun toString(): String = "ApiHttpRequest(url=$url, headers=<redacted>, body=<redacted>)"
}

sealed class ApiBuildResult {
    data class Ready(val request: ApiHttpRequest) : ApiBuildResult()
    data class Failed(val failure: ApiResult.Failure) : ApiBuildResult()
}

class ApiRawResponse(
    val statusCode: Int,
    val body: String?,
)

/**
 * Transport contract for a later stage: POST [ApiHttpRequest.body] to
 * exactly [ApiHttpRequest.url] with exactly its headers, apply the
 * config timeouts, cap the response at
 * [ApiClientConfig.maxResponseBytes] while streaming (not after
 * buffering), do not follow redirects to a different origin with the
 * credential attached, and never log headers or bodies. A transport
 * must also refuse plaintext-http credential transport to a
 * non-loopback host unless the config carries explicit consent.
 */
fun interface ApiTransport {
    fun execute(request: ApiHttpRequest, config: ApiClientConfig): ApiRawResponse
}

class ApiClient(
    private val config: ApiClientConfig,
    private val credentialProvider: () -> String?,
    private val transport: ApiTransport? = null,
) {
    /**
     * Builds the chat-completions request. The URL is always
     * [ApiClientConfig.apiBaseUrl] + "/chat/completions" (or the base
     * itself when it already ends with that path); no caller-supplied
     * URL is accepted, so the credential cannot be redirected to a
     * browsing target or any other host by construction.
     */
    fun buildRequest(messages: List<ChatMessage>): ApiBuildResult {
        val endpoint = endpointUri()
            ?: return failed(
                ApiFailureReason.INVALID_CONFIG,
                "API base URL is not a valid http/https URL without credentials, query or fragment",
            )
        val model = config.modelName.trim()
        if (model.isEmpty() || model.length > MAX_MODEL_LENGTH || model.any { it.isControl() }) {
            return failed(ApiFailureReason.INVALID_CONFIG, "Model name is missing or invalid")
        }
        if (messages.isEmpty() || messages.size > MAX_MESSAGES) {
            return failed(ApiFailureReason.INVALID_CONFIG, "Message list is empty or too large")
        }
        var totalContent = 0
        for (message in messages) {
            if (message.role !in ALLOWED_ROLES) {
                return failed(ApiFailureReason.INVALID_CONFIG, "Unsupported message role")
            }
            totalContent += message.content.length
            if (totalContent > MAX_TOTAL_CONTENT_CHARS) {
                return failed(ApiFailureReason.INVALID_CONFIG, "Message content is too large")
            }
        }

        // Fail closed before even reading the credential: plaintext
        // http to a remote host needs explicit consent, not just a
        // settings warning the player may have dismissed.
        if (config.isPlaintextHttpToRemoteHost && !config.allowPlaintextHttpCredential) {
            return failed(
                ApiFailureReason.PLAINTEXT_HTTP_NOT_CONSENTED,
                "Plaintext http API endpoint requires explicit consent before the credential can be sent",
            )
        }

        val credential = try {
            credentialProvider()?.trim()
        } catch (e: Exception) {
            null
        }
        if (credential.isNullOrEmpty()) {
            return failed(ApiFailureReason.MISSING_CREDENTIAL, "No API credential is stored")
        }
        // Header-injection guard: a credential is one printable token.
        if (credential.length > MAX_CREDENTIAL_LENGTH ||
            credential.any { it.code <= 0x20 || it.code == 0x7F }
        ) {
            return failed(ApiFailureReason.INVALID_CONFIG, "Stored credential has an invalid format")
        }

        val body = buildString {
            append("{\"model\":")
            appendJsonString(model)
            append(",\"messages\":[")
            messages.forEachIndexed { index, message ->
                if (index > 0) append(',')
                append("{\"role\":")
                appendJsonString(message.role)
                append(",\"content\":")
                appendJsonString(message.content)
                append('}')
            }
            append("],\"stream\":false")
            config.temperature?.let { append(",\"temperature\":").append(it) }
            config.maxTokens?.let { append(",\"max_tokens\":").append(it) }
            append('}')
        }

        return ApiBuildResult.Ready(
            ApiHttpRequest(
                url = endpoint,
                headers = mapOf(
                    "Content-Type" to "application/json",
                    "Accept" to "application/json",
                    "Authorization" to "Bearer $credential",
                ),
                body = body,
            ),
        )
    }

    /**
     * Parses a chat-completions response. Any malformed shape is a
     * [ApiFailureReason.PARSE_ERROR] / [ApiFailureReason.EMPTY_RESPONSE]
     * result, never an exception (design v2 section 8: parse failure
     * rejects the whole proposal and the game falls back to preset).
     * The response body is never echoed into the failure message.
     */
    fun parseResponse(statusCode: Int, body: String?): ApiResult {
        if (statusCode !in 200..299) {
            return ApiResult.Failure(
                ApiFailureReason.HTTP_ERROR,
                "Model API returned HTTP $statusCode",
            )
        }
        if (body.isNullOrBlank()) {
            return ApiResult.Failure(ApiFailureReason.EMPTY_RESPONSE, "Model API returned an empty body")
        }
        if (body.toByteArray(Charsets.UTF_8).size > config.maxResponseBytes) {
            return ApiResult.Failure(
                ApiFailureReason.RESPONSE_TOO_LARGE,
                "Model API response exceeds the size limit",
            )
        }
        // DirectorJson, not libGDX JsonReader: the latter misparses
        // content strings containing escaped JSON (see DirectorJson).
        val root = DirectorJson.parse(body) as? DirectorJson.Obj
            ?: return parseError()

        val choices = (root["choices"] as? DirectorJson.Arr)?.items
        if (choices.isNullOrEmpty()) {
            return ApiResult.Failure(
                ApiFailureReason.EMPTY_RESPONSE,
                "Model API response contains no choices",
            )
        }
        val first = choices[0] as? DirectorJson.Obj ?: return parseError()
        val message = first["message"] as? DirectorJson.Obj ?: return parseError()
        val content = extractContent(message["content"])
        if (content.isNullOrBlank()) {
            return ApiResult.Failure(
                ApiFailureReason.EMPTY_RESPONSE,
                "Model API response contains no message content",
            )
        }
        return ApiResult.Success(
            content = content,
            model = (root["model"] as? DirectorJson.Str)?.value,
            finishReason = (first["finish_reason"] as? DirectorJson.Str)?.value,
        )
    }

    /**
     * Build + (injected) transport + parse, as one never-throwing call
     * for the future director engine. Stage 1 wires no transport, so
     * this reports [ApiFailureReason.TRANSPORT_NOT_WIRED] after a
     * successful build.
     */
    fun complete(messages: List<ChatMessage>): ApiResult {
        return try {
            val request = when (val built = buildRequest(messages)) {
                is ApiBuildResult.Failed -> return built.failure
                is ApiBuildResult.Ready -> built.request
            }
            val activeTransport = transport
                ?: return ApiResult.Failure(
                    ApiFailureReason.TRANSPORT_NOT_WIRED,
                    "Model API transport is not wired in this stage",
                )
            val raw = try {
                activeTransport.execute(request, config)
            } catch (e: Exception) {
                return ApiResult.Failure(
                    ApiFailureReason.TRANSPORT_FAILURE,
                    "Model API transport failed",
                )
            }
            parseResponse(raw.statusCode, raw.body)
        } catch (e: Exception) {
            ApiResult.Failure(ApiFailureReason.TRANSPORT_FAILURE, "Model API call failed")
        }
    }

    private fun endpointUri(): URI? {
        val base = config.apiBaseUrl.trim().trimEnd('/')
        if (base.isEmpty() || base.length > MAX_BASE_URL_LENGTH) return null
        if (base.any { it.code <= 0x20 || it.code == 0x7F } || base.contains('\\')) return null
        val uri = try {
            URI(base)
        } catch (e: Exception) {
            return null
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        if (uri.rawUserInfo != null || uri.rawQuery != null || uri.rawFragment != null) return null
        if (uri.host.isNullOrBlank()) return null
        if (uri.port != -1 && uri.port !in 1..65535) return null
        val path = uri.rawPath ?: ""
        val endpoint = if (path.endsWith("/chat/completions")) base else "$base/chat/completions"
        return try {
            URI(endpoint)
        } catch (e: Exception) {
            null
        }
    }

    /** Content is a string in the common shape, or an array of parts. */
    private fun extractContent(content: DirectorJson?): String? = when (content) {
        is DirectorJson.Str -> content.value
        is DirectorJson.Arr -> content.items
            .mapNotNull { ((it as? DirectorJson.Obj)?.get("text") as? DirectorJson.Str)?.value }
            .joinToString("")
            .ifEmpty { null }
        else -> null
    }

    private fun StringBuilder.appendJsonString(value: String) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> {
                    if (ch.code < 0x20) {
                        append("\\u")
                        append(ch.code.toString(16).padStart(4, '0'))
                    } else {
                        append(ch)
                    }
                }
            }
        }
        append('"')
    }

    private fun Char.isControl(): Boolean = code < 0x20 || code == 0x7F

    private fun failed(reason: ApiFailureReason, message: String) =
        ApiBuildResult.Failed(ApiResult.Failure(reason, message))

    private fun parseError() = ApiResult.Failure(
        ApiFailureReason.PARSE_ERROR,
        "Model API response is not valid chat-completions JSON",
    )

    private companion object {
        val ALLOWED_ROLES = setOf("system", "user", "assistant", "tool")
        const val MAX_MESSAGES = 64
        const val MAX_TOTAL_CONTENT_CHARS = 200_000
        const val MAX_MODEL_LENGTH = 256
        const val MAX_CREDENTIAL_LENGTH = 8192
        const val MAX_BASE_URL_LENGTH = 2048
    }
}
