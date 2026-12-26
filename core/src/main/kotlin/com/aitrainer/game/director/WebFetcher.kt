package com.aitrainer.game.director

import java.io.InputStream
import java.net.InetAddress
import java.net.URI
import java.nio.charset.Charset

/**
 * Stage-1 web channel guard + fetcher skeleton.
 *
 * Credential isolation (design v2 section 5): this file is the browsing
 * channel. It has no credential field, never reads any credential store,
 * and never constructs an authentication header. The only headers it
 * builds are Accept and User-Agent. The model API credential lives
 * exclusively in [ApiClient].
 *
 * SSRF posture: only http/https on their default ports, only public
 * addresses. Hostnames must resolve (via the injected [HostResolver])
 * to public addresses only; a single private/reserved answer blocks
 * the whole name. Every redirect hop is re-validated from scratch.
 *
 * No live transport is wired in stage 1: [WebFetcher] without a
 * [WebTransport] returns [WebBlockReason.TRANSPORT_NOT_WIRED] and
 * performs no network I/O of its own (DNS resolution only happens
 * through the resolver the caller injects, and only after the URL
 * syntax checks pass).
 */
data class WebFetchConfig(
    val maxRedirects: Int = DEFAULT_MAX_REDIRECTS,
    val connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
    val readTimeoutMs: Int = DEFAULT_READ_TIMEOUT_MS,
    val maxBytes: Int = DEFAULT_MAX_BYTES,
    val allowedContentTypes: Set<String> = DEFAULT_CONTENT_TYPES,
    val userAgent: String = DEFAULT_USER_AGENT,
) {
    init {
        // Hard caps: configuration may tighten the limits, never loosen
        // them past these ceilings.
        require(maxRedirects in 0..MAX_REDIRECTS_CAP) { "maxRedirects out of range" }
        require(connectTimeoutMs in 1..MAX_TIMEOUT_MS_CAP) { "connectTimeoutMs out of range" }
        require(readTimeoutMs in 1..MAX_TIMEOUT_MS_CAP) { "readTimeoutMs out of range" }
        require(maxBytes in 1..MAX_BYTES_CAP) { "maxBytes out of range" }
        require(allowedContentTypes.isNotEmpty()) { "allowedContentTypes must not be empty" }
        require(userAgent.isNotBlank() && userAgent.none { it.code < 0x20 || it.code == 0x7F }) {
            "userAgent must be a single printable line"
        }
    }

    companion object {
        const val DEFAULT_MAX_REDIRECTS = 3
        const val DEFAULT_CONNECT_TIMEOUT_MS = 5_000
        const val DEFAULT_READ_TIMEOUT_MS = 10_000
        const val DEFAULT_MAX_BYTES = 512 * 1024
        const val DEFAULT_USER_AGENT = "AiTrainerDirector/1.0"

        const val MAX_REDIRECTS_CAP = 5
        const val MAX_TIMEOUT_MS_CAP = 30_000
        const val MAX_BYTES_CAP = 2 * 1024 * 1024

        val DEFAULT_CONTENT_TYPES: Set<String> = setOf(
            "text/html",
            "text/plain",
            "text/markdown",
            "application/xhtml+xml",
            "application/json",
        )
    }
}

enum class WebBlockReason {
    INVALID_URL,
    UNSUPPORTED_SCHEME,
    CREDENTIALS_IN_URL,
    MISSING_HOST,
    LOCAL_HOSTNAME,
    PRIVATE_OR_RESERVED_ADDRESS,
    UNRESOLVED_HOST,
    TOO_MANY_REDIRECTS,
    UNSUPPORTED_CONTENT_TYPE,
    RESPONSE_TOO_LARGE,
    HTTP_ERROR,
    TRANSPORT_NOT_WIRED,
    TRANSPORT_FAILURE,
}

sealed class WebGuardResult {
    /**
     * @param addresses the validated public addresses for [uri]'s host
     * (the literal itself for IP-literal URLs). A production transport
     * MUST connect to one of these addresses (with TLS SNI / certificate
     * verification against [uri]'s host) instead of resolving the name
     * again, otherwise DNS rebinding between check and connect defeats
     * the guard. Empty only for syntax-only validation.
     */
    data class Allowed(val uri: URI, val addresses: List<InetAddress>) : WebGuardResult()

    /** [message] is generic and never echoes the URL (it may carry secrets). */
    data class Blocked(val reason: WebBlockReason, val message: String) : WebGuardResult()
}

fun interface HostResolver {
    /** Returns all addresses for [host]; may throw on lookup failure. */
    fun resolve(host: String): List<InetAddress>
}

/** Production resolver. Not used unless a caller injects it explicitly. */
object SystemHostResolver : HostResolver {
    override fun resolve(host: String): List<InetAddress> =
        InetAddress.getAllByName(host).toList()
}

object WebGuard {
    private const val MAX_URL_LENGTH = 2048

    private val LOCAL_SUFFIXES = listOf(
        ".localhost", ".local", ".internal", ".home.arpa", ".lan", ".intranet", ".corp",
    )

    /**
     * Pure syntax/host-shape validation. No DNS, no I/O: safe and
     * deterministic for unit tests. IP literals are range-checked here;
     * hostnames still need [validateResolved] before any connect.
     */
    fun validateSyntax(rawUrl: String?): WebGuardResult {
        if (rawUrl.isNullOrBlank() || rawUrl.length > MAX_URL_LENGTH) {
            return blocked(WebBlockReason.INVALID_URL, "URL is empty or too long")
        }
        if (rawUrl.any { it.code <= 0x20 || it.code == 0x7F } || rawUrl.contains('\\')) {
            return blocked(WebBlockReason.INVALID_URL, "URL contains whitespace, controls or backslashes")
        }
        val uri = try {
            URI(rawUrl)
        } catch (e: Exception) {
            return blocked(WebBlockReason.INVALID_URL, "URL does not parse")
        }
        val scheme = uri.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") {
            return blocked(WebBlockReason.UNSUPPORTED_SCHEME, "Only http and https URLs are allowed")
        }
        if (uri.rawUserInfo != null) {
            return blocked(WebBlockReason.CREDENTIALS_IN_URL, "URLs with embedded credentials are blocked")
        }
        // uri.host is null for registry-based authorities: underscores,
        // non-ASCII (non-punycode) names, zone ids, malformed IPs.
        val rawHost = uri.host
            ?: return blocked(WebBlockReason.MISSING_HOST, "URL has no usable host")
        // java.net.URI keeps the brackets on IPv6 literal hosts.
        val host = rawHost.lowercase().trimEnd('.')
            .removeSurrounding("[", "]")
        if (host.isEmpty()) {
            return blocked(WebBlockReason.MISSING_HOST, "URL has no usable host")
        }
        // Default ports only: no scanning of alternate services.
        val port = uri.port
        val defaultPort = if (scheme == "https") 443 else 80
        if (port != -1 && port != defaultPort) {
            return blocked(WebBlockReason.INVALID_URL, "Only the default port for the scheme is allowed")
        }

        if (host.contains(':')) {
            // IPv6 literal (brackets stripped above).
            val address = parseIpv6Literal(host)
                ?: return blocked(WebBlockReason.INVALID_URL, "Malformed IPv6 literal")
            return if (isPublicAddress(address)) {
                WebGuardResult.Allowed(uri, listOf(address))
            } else {
                blocked(WebBlockReason.PRIVATE_OR_RESERVED_ADDRESS, "Address is not a public address")
            }
        }

        if (host == "localhost" || LOCAL_SUFFIXES.any { host.endsWith(it) }) {
            return blocked(WebBlockReason.LOCAL_HOSTNAME, "Local hostnames are blocked")
        }

        val labels = host.split('.')
        if (labels.any { it.isEmpty() || it.length > 63 } || host.length > 253) {
            return blocked(WebBlockReason.INVALID_URL, "Malformed hostname")
        }
        val allNumeric = labels.all { label ->
            label.all { it.isDigit() } || label.startsWith("0x")
        }
        if (allNumeric) {
            // Only a strict dotted quad is acceptable. This rejects the
            // classic obfuscations: 2130706433, 0x7f000001, 0177.0.0.1
            // (leading zero), 127.1, 127.0.1, and friends.
            val address = parseStrictIpv4(host)
                ?: return blocked(WebBlockReason.INVALID_URL, "Malformed or obfuscated IPv4 literal")
            return if (isPublicAddress(address)) {
                WebGuardResult.Allowed(uri, listOf(address))
            } else {
                blocked(WebBlockReason.PRIVATE_OR_RESERVED_ADDRESS, "Address is not a public address")
            }
        }
        if (labels.size < 2) {
            // Single-label names are intranet/mDNS territory.
            return blocked(WebBlockReason.LOCAL_HOSTNAME, "Single-label hostnames are blocked")
        }
        if (labels.any { label -> !label.all { it.isLetterOrDigit() || it == '-' } }) {
            return blocked(WebBlockReason.INVALID_URL, "Malformed hostname")
        }
        return WebGuardResult.Allowed(uri, emptyList())
    }

    /**
     * Second stage for hostnames: every resolved address must be
     * public. One private answer poisons the whole name (mixed-answer
     * rebinding). Pure: the caller supplies the addresses.
     */
    fun validateResolved(uri: URI, addresses: List<InetAddress>): WebGuardResult {
        if (addresses.isEmpty()) {
            return blocked(WebBlockReason.UNRESOLVED_HOST, "Host did not resolve")
        }
        if (addresses.any { !isPublicAddress(it) }) {
            return blocked(
                WebBlockReason.PRIVATE_OR_RESERVED_ADDRESS,
                "Host resolves to a non-public address",
            )
        }
        return WebGuardResult.Allowed(uri, addresses)
    }

    /** Full validation: syntax, then resolution for hostnames. */
    fun validate(rawUrl: String?, resolver: HostResolver): WebGuardResult {
        val syntax = validateSyntax(rawUrl)
        if (syntax !is WebGuardResult.Allowed) return syntax
        if (syntax.addresses.isNotEmpty()) return syntax // IP literal, already checked.
        val host = syntax.uri.host.lowercase().trimEnd('.')
        val addresses = try {
            resolver.resolve(host)
        } catch (e: Exception) {
            return blocked(WebBlockReason.UNRESOLVED_HOST, "Host did not resolve")
        }
        return validateResolved(syntax.uri, addresses)
    }

    /**
     * Validates one redirect hop. Relative Locations resolve against
     * [current]; the result goes through the full guard again, and an
     * https -> http downgrade is refused.
     */
    fun validateRedirect(
        current: URI,
        location: String?,
        redirectsAlreadyFollowed: Int,
        config: WebFetchConfig,
        resolver: HostResolver,
    ): WebGuardResult {
        if (redirectsAlreadyFollowed >= config.maxRedirects) {
            return blocked(WebBlockReason.TOO_MANY_REDIRECTS, "Redirect limit exceeded")
        }
        if (location.isNullOrBlank() || location.length > MAX_URL_LENGTH) {
            return blocked(WebBlockReason.INVALID_URL, "Redirect has no usable Location")
        }
        val target = try {
            current.resolve(location)
        } catch (e: Exception) {
            return blocked(WebBlockReason.INVALID_URL, "Redirect Location does not parse")
        }
        if (current.scheme?.lowercase() == "https" && target.scheme?.lowercase() == "http") {
            return blocked(WebBlockReason.UNSUPPORTED_SCHEME, "Redirect downgrades https to http")
        }
        return validate(target.toString(), resolver)
    }

    fun isAllowedContentType(rawContentType: String?, config: WebFetchConfig): Boolean {
        val mediaType = rawContentType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase()
            ?: return false
        return mediaType in config.allowedContentTypes
    }

    /** True only for globally routable unicast addresses. */
    fun isPublicAddress(address: InetAddress): Boolean {
        val bytes = address.address ?: return false
        return when (bytes.size) {
            4 -> isPublicIpv4(bytes, 0)
            16 -> isPublicIpv6(bytes)
            else -> false
        }
    }

    private fun isPublicIpv4(b: ByteArray, offset: Int): Boolean {
        val a = b[offset].toInt() and 0xFF
        val c = b[offset + 1].toInt() and 0xFF
        val d = b[offset + 2].toInt() and 0xFF
        return when {
            a == 0 -> false // 0.0.0.0/8 "this host"
            a == 10 -> false // private
            a == 100 && c in 64..127 -> false // 100.64.0.0/10 CGNAT shared
            a == 127 -> false // loopback
            a == 169 && c == 254 -> false // link-local
            a == 172 && c in 16..31 -> false // private
            a == 192 && c == 0 && d == 0 -> false // 192.0.0.0/24 IETF special
            a == 192 && c == 0 && d == 2 -> false // TEST-NET-1
            a == 192 && c == 88 && d == 99 -> false // deprecated 6to4 relay
            a == 192 && c == 168 -> false // private
            a == 198 && (c == 18 || c == 19) -> false // benchmarking
            a == 198 && c == 51 && d == 100 -> false // TEST-NET-2
            a == 203 && c == 0 && d == 113 -> false // TEST-NET-3
            a >= 224 -> false // multicast 224/4 + reserved 240/4 + broadcast
            else -> true
        }
    }

    private fun isPublicIpv6(b: ByteArray): Boolean {
        fun u(i: Int) = b[i].toInt() and 0xFF
        // IPv4-mapped ::ffff:a.b.c.d -> judge the embedded IPv4.
        if ((0..9).all { u(it) == 0 } && u(10) == 0xFF && u(11) == 0xFF) {
            return isPublicIpv4(b, 12)
        }
        // NAT64 well-known prefix 64:ff9b::/96 -> judge embedded IPv4.
        if (u(0) == 0x00 && u(1) == 0x64 && u(2) == 0xFF && u(3) == 0x9B &&
            (4..11).all { u(it) == 0 }
        ) {
            return isPublicIpv4(b, 12)
        }
        return when {
            (0..15).all { u(it) == 0 } -> false // :: unspecified
            (0..14).all { u(it) == 0 } && u(15) == 1 -> false // ::1 loopback
            u(0) == 0xFF -> false // ff00::/8 multicast
            u(0) == 0xFE && (u(1) and 0xC0) == 0x80 -> false // fe80::/10 link-local
            (u(0) and 0xFE) == 0xFC -> false // fc00::/7 unique local
            u(0) == 0x01 && (1..7).all { u(it) == 0 } -> false // 100::/64 discard
            u(0) == 0x20 && u(1) == 0x01 && u(2) == 0x0D && u(3) == 0xB8 -> false // documentation
            u(0) == 0x20 && u(1) == 0x01 && u(2) == 0x00 && u(3) == 0x00 -> false // Teredo
            u(0) == 0x20 && u(1) == 0x02 -> false // 6to4 (embeds IPv4)
            u(0) == 0x20 && u(1) == 0x01 && u(2) == 0x00 && (u(3) and 0xF0) == 0x20 -> false // ORCHIDv2
            else -> true
        }
    }

    private fun parseStrictIpv4(host: String): InetAddress? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val bytes = ByteArray(4)
        for (i in 0..3) {
            val part = parts[i]
            if (part.isEmpty() || part.length > 3) return null
            if (part.length > 1 && part[0] == '0') return null // octal-looking
            if (!part.all { it.isDigit() }) return null
            val value = part.toIntOrNull() ?: return null
            if (value > 255) return null
            bytes[i] = value.toByte()
        }
        return InetAddress.getByAddress(bytes)
    }

    private fun parseIpv6Literal(host: String): InetAddress? {
        // Only accept literal characters; getByName on a colon-bearing
        // literal never consults DNS.
        if (!host.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }) return null
        val address = try {
            InetAddress.getByName(host)
        } catch (e: Exception) {
            return null
        }
        val bytes = address.address ?: return null
        return when (bytes.size) {
            16 -> address
            // ::ffff:a.b.c.d collapses to a 4-byte Inet4Address on some
            // runtimes; rebuild the mapped form so range checks apply.
            4 -> InetAddress.getByAddress(
                ByteArray(16).also { mapped ->
                    mapped[10] = 0xFF.toByte()
                    mapped[11] = 0xFF.toByte()
                    bytes.copyInto(mapped, 12)
                }
            )
            else -> null
        }
    }

    private fun blocked(reason: WebBlockReason, message: String) =
        WebGuardResult.Blocked(reason, message)
}

/**
 * One guarded request handed to a [WebTransport]. Constructed only by
 * [WebFetcher]; headers contain Accept and User-Agent and nothing else.
 * There is deliberately no credential field on this type.
 */
class WebRequest internal constructor(
    val uri: URI,
    val validatedAddresses: List<InetAddress>,
    val headers: Map<String, String>,
) {
    override fun toString(): String = "WebRequest(uri=$uri, headers=${headers.keys})"
}

class WebRawResponse(
    val statusCode: Int,
    val headers: Map<String, String>,
    val body: InputStream?,
) {
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value
}

/**
 * Single-hop transport. Contract for a production implementation:
 * - must NOT follow redirects (the fetcher re-validates each hop);
 * - must connect only to [WebRequest.validatedAddresses], verifying
 *   TLS against [WebRequest.uri]'s host (no second DNS resolution);
 * - must apply [WebFetchConfig.connectTimeoutMs] / read timeout;
 * - must send exactly [WebRequest.headers] plus transport essentials
 *   (Host), and no authentication or player-identifying headers.
 */
fun interface WebTransport {
    fun execute(request: WebRequest, config: WebFetchConfig): WebRawResponse
}

sealed class WebFetchResult {
    data class Success(
        val uri: URI,
        val statusCode: Int,
        val contentType: String,
        val body: String,
    ) : WebFetchResult()

    data class Failure(val reason: WebBlockReason, val message: String) : WebFetchResult()
}

class WebFetcher(
    private val config: WebFetchConfig = WebFetchConfig(),
    private val resolver: HostResolver = HostResolver { emptyList() },
    private val transport: WebTransport? = null,
) {
    /**
     * Fetches [rawUrl] under the guard. Never throws: every failure is
     * a [WebFetchResult.Failure] the game loop can log and ignore.
     * Without a wired transport (stage 1) this validates and then
     * reports [WebBlockReason.TRANSPORT_NOT_WIRED] without any I/O
     * beyond the injected resolver.
     */
    fun fetch(rawUrl: String?): WebFetchResult {
        return try {
            fetchGuarded(rawUrl)
        } catch (e: Exception) {
            WebFetchResult.Failure(WebBlockReason.TRANSPORT_FAILURE, "Web fetch failed")
        }
    }

    private fun fetchGuarded(rawUrl: String?): WebFetchResult {
        var current = when (val first = WebGuard.validate(rawUrl, resolver)) {
            is WebGuardResult.Blocked -> return failure(first)
            is WebGuardResult.Allowed -> first
        }
        val activeTransport = transport
            ?: return WebFetchResult.Failure(
                WebBlockReason.TRANSPORT_NOT_WIRED,
                "Web transport is not wired in this stage",
            )

        var redirects = 0
        while (true) {
            val request = WebRequest(
                uri = current.uri,
                validatedAddresses = current.addresses,
                headers = mapOf(
                    "Accept" to config.allowedContentTypes.joinToString(", "),
                    "User-Agent" to config.userAgent,
                ),
            )
            val response = try {
                activeTransport.execute(request, config)
            } catch (e: Exception) {
                return WebFetchResult.Failure(
                    WebBlockReason.TRANSPORT_FAILURE,
                    "Web transport failed",
                )
            }

            if (response.statusCode in REDIRECT_STATUSES) {
                val location = response.header("Location")
                closeQuietly(response.body)
                current = when (
                    val next = WebGuard.validateRedirect(
                        current.uri, location, redirects, config, resolver,
                    )
                ) {
                    is WebGuardResult.Blocked -> return failure(next)
                    is WebGuardResult.Allowed -> next
                }
                redirects++
                continue
            }

            if (response.statusCode !in 200..299) {
                closeQuietly(response.body)
                return WebFetchResult.Failure(
                    WebBlockReason.HTTP_ERROR,
                    "Web fetch returned HTTP ${response.statusCode}",
                )
            }

            val contentType = response.header("Content-Type")
            if (!WebGuard.isAllowedContentType(contentType, config)) {
                closeQuietly(response.body)
                return WebFetchResult.Failure(
                    WebBlockReason.UNSUPPORTED_CONTENT_TYPE,
                    "Web fetch returned an unsupported content type",
                )
            }

            val declaredLength = response.header("Content-Length")?.toLongOrNull()
            if (declaredLength != null && declaredLength > config.maxBytes) {
                closeQuietly(response.body)
                return WebFetchResult.Failure(
                    WebBlockReason.RESPONSE_TOO_LARGE,
                    "Web response exceeds the size limit",
                )
            }

            val bytes = readCapped(response.body, config.maxBytes)
                ?: return WebFetchResult.Failure(
                    WebBlockReason.RESPONSE_TOO_LARGE,
                    "Web response exceeds the size limit",
                )
            val charset = charsetOf(contentType)
            return WebFetchResult.Success(
                uri = current.uri,
                statusCode = response.statusCode,
                contentType = contentType!!.substringBefore(';').trim().lowercase(),
                body = String(bytes, charset),
            )
        }
    }

    /** Reads at most [maxBytes]; returns null when the body is larger. */
    private fun readCapped(body: InputStream?, maxBytes: Int): ByteArray? {
        if (body == null) return ByteArray(0)
        body.use { stream ->
            val buffer = ByteArray(8192)
            val out = java.io.ByteArrayOutputStream()
            var total = 0
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                total += read
                if (total > maxBytes) return null
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }
    }

    private fun charsetOf(contentType: String?): Charset {
        val name = contentType
            ?.split(';')
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("charset=", ignoreCase = true) }
            ?.substringAfter('=')
            ?.trim()
            ?.trim('"')
        return try {
            if (name.isNullOrBlank()) Charsets.UTF_8 else Charset.forName(name)
        } catch (e: Exception) {
            Charsets.UTF_8
        }
    }

    private fun closeQuietly(body: InputStream?) {
        try {
            body?.close()
        } catch (e: Exception) {
            // Closing a rejected response must never fail the fetch.
        }
    }

    private fun failure(blocked: WebGuardResult.Blocked) =
        WebFetchResult.Failure(blocked.reason, blocked.message)

    private companion object {
        val REDIRECT_STATUSES = setOf(301, 302, 303, 307, 308)
    }
}
