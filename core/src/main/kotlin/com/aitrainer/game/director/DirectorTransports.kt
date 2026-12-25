package com.aitrainer.game.director

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.net.UnknownHostException
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLPeerUnverifiedException
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Production transports for the director's two channels, implemented as
 * real HTTP/1.1 over [Socket] / [SSLSocket] so the connection can be
 * pinned to an already-validated address. A stock HttpURLConnection
 * would resolve the hostname again at connect time, reopening the DNS
 * rebinding window the web guard exists to close.
 *
 * Shared posture (both channels):
 * - Redirects are never followed here. The web fetcher re-validates
 *   every hop itself; the API client gets a 3xx back as-is, so the
 *   credential is never forwarded to a redirect target.
 * - `Accept-Encoding: identity` only: no gzip decoding, so the byte
 *   caps below count exactly what was read off the wire.
 * - Response bodies are read with a hard cap of limit+1 bytes while
 *   streaming; anything larger is truncated at the cap and the caller
 *   rejects it as too large. The socket is closed either way.
 * - TLS uses the platform default [SSLSocketFactory] (system trust
 *   store) layered over the pinned plain socket, with SNI and HTTPS
 *   endpoint identification attempted, plus an explicit hostname
 *   verification after the handshake that fails closed.
 * - Nothing is logged, ever: no URLs, headers, or bodies.
 *
 * Known limits: HTTP/1.1 only (no h2 ALPN), no gzip, no connection
 * reuse (`Connection: close`, one request per socket), and the read
 * timeout is per-read (a slow-drip peer under the byte cap can hold a
 * call open longer than one read timeout).
 */

/**
 * Web channel transport. Connects only to
 * [WebRequest.validatedAddresses] — the addresses the guard already
 * checked as public — and never resolves [WebRequest.uri]'s host
 * again. Sends exactly [WebRequest.headers] plus Host /
 * Connection: close / Accept-Encoding: identity, and refuses to send
 * any authentication or cookie header even if a caller put one in the
 * map: this channel must never carry credentials.
 */
class PinnedWebTransport : WebTransport {
    override fun execute(request: WebRequest, config: WebFetchConfig): WebRawResponse {
        if (request.validatedAddresses.isEmpty()) {
            throw IllegalArgumentException("Web request has no validated addresses to connect to")
        }
        for (name in request.headers.keys) {
            if (name.lowercase() in FORBIDDEN_WEB_HEADERS) {
                throw IllegalArgumentException("Web channel must not send authentication headers")
            }
        }
        val response = PinnedHttpClient.execute(
            method = "GET",
            uri = request.uri,
            addresses = request.validatedAddresses,
            headers = request.headers,
            body = null,
            connectTimeoutMs = config.connectTimeoutMs,
            readTimeoutMs = config.readTimeoutMs,
            // +1 so the fetcher can tell "exactly at cap" from "over cap".
            bodyReadLimit = config.maxBytes + 1,
        )
        return WebRawResponse(
            statusCode = response.statusCode,
            headers = response.headers,
            body = ByteArrayInputStream(response.body),
        )
    }

    private companion object {
        val FORBIDDEN_WEB_HEADERS = setOf("authorization", "proxy-authorization", "cookie")
    }
}

/**
 * Model API transport. POSTs [ApiHttpRequest.body] as UTF-8 to exactly
 * [ApiHttpRequest.url] with exactly its headers (which include the
 * credential) plus Host / Content-Length / Connection: close /
 * Accept-Encoding: identity.
 *
 * The URL is the player-configured endpoint, so unlike the web
 * channel there is no public-address guard; the host is resolved once
 * through [resolver] (IP literals are used directly, without a lookup)
 * and the connection is pinned to a resolved address. A 3xx is
 * returned as-is instead of followed, so the credential can never be
 * forwarded to another origin by a redirect.
 */
class PinnedApiTransport(
    private val resolver: HostResolver = SystemHostResolver,
) : ApiTransport {
    override fun execute(request: ApiHttpRequest, config: ApiClientConfig): ApiRawResponse {
        // Defence in depth, checked before DNS or any socket: even a
        // hand-built request cannot put the credential on plaintext
        // http to a remote host without explicit consent. The error
        // deliberately contains no header value.
        val carriesCredential = request.headers.keys.any {
            it.equals("Authorization", ignoreCase = true) ||
                it.equals("Proxy-Authorization", ignoreCase = true) ||
                it.equals("Cookie", ignoreCase = true) ||
                it.equals("x-api-key", ignoreCase = true)
        }
        if (carriesCredential && !config.allowPlaintextHttpCredential &&
            (config.isPlaintextHttpToRemoteHost ||
                ApiClientConfig.isPlaintextHttpToRemoteHost(request.url))
        ) {
            throw IllegalArgumentException(
                "Plaintext http credential transport requires explicit consent"
            )
        }
        val host = request.url.host?.removeSurrounding("[", "]")
            ?: throw IllegalArgumentException("API URL has no usable host")
        val addresses = parseIpLiteral(host)?.let { listOf(it) }
            ?: resolver.resolve(host.lowercase().trimEnd('.'))
        if (addresses.isEmpty()) {
            throw UnknownHostException("API host did not resolve")
        }
        val response = PinnedHttpClient.execute(
            method = "POST",
            uri = request.url,
            addresses = addresses,
            headers = request.headers,
            body = request.body.toByteArray(Charsets.UTF_8),
            connectTimeoutMs = config.connectTimeoutMs,
            readTimeoutMs = config.readTimeoutMs,
            // +1 so the client can tell "exactly at cap" from "over cap".
            bodyReadLimit = config.maxResponseBytes + 1,
        )
        return ApiRawResponse(
            statusCode = response.statusCode,
            body = String(response.body, Charsets.UTF_8),
        )
    }
}

internal class PinnedHttpResponse(
    val statusCode: Int,
    val headers: Map<String, String>,
    val body: ByteArray,
)

/**
 * Minimal pinned HTTP/1.1 client shared by both transports. Connects
 * to one of [addresses] (in order, falling back only when the plain
 * TCP connect itself fails), verifies TLS against the URI host, sends
 * one request, reads one response, closes the socket.
 */
internal object PinnedHttpClient {

    /** Status line + header block cap, trailers included. */
    private const val MAX_HEADER_BYTES = 64 * 1024
    private const val MAX_CHUNK_LINE_BYTES = 8 * 1024
    private const val MAX_INTERIM_RESPONSES = 5

    /** Headers this client owns; callers must not supply them. */
    private val RESERVED_HEADERS = setOf(
        "host", "connection", "accept-encoding", "content-length", "transfer-encoding",
    )

    fun execute(
        method: String,
        uri: URI,
        addresses: List<InetAddress>,
        headers: Map<String, String>,
        body: ByteArray?,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
        bodyReadLimit: Int,
    ): PinnedHttpResponse {
        val scheme = uri.scheme?.lowercase()
        require(scheme == "http" || scheme == "https") { "Only http and https URLs are supported" }
        require(uri.rawUserInfo == null) { "URLs with embedded credentials are not supported" }
        val rawHost = uri.host ?: throw IllegalArgumentException("URL has no usable host")
        val host = rawHost.trimEnd('.').removeSurrounding("[", "]")
        require(host.isNotEmpty()) { "URL has no usable host" }
        require(addresses.isNotEmpty()) { "No address to connect to" }
        require(bodyReadLimit >= 1) { "bodyReadLimit must be positive" }

        val defaultPort = if (scheme == "https") 443 else 80
        val port = if (uri.port != -1) uri.port else defaultPort
        require(port in 1..65535) { "Port out of range" }

        // Validate every header before opening a socket: header
        // injection (CR/LF or other controls) must never reach the wire.
        val seen = HashSet<String>()
        for ((name, value) in headers) {
            validateHeader(name, value)
            val lower = name.lowercase()
            require(lower !in RESERVED_HEADERS) { "Header is managed by the transport" }
            require(seen.add(lower)) { "Duplicate header" }
        }

        val hostHeader = buildString {
            if (host.contains(':')) append('[').append(host).append(']') else append(host)
            if (port != defaultPort) append(':').append(port)
        }
        validateHeader("Host", hostHeader)

        val socket = connectPinned(
            addresses = addresses,
            port = port,
            useTls = scheme == "https",
            host = host,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs,
        )
        try {
            writeRequest(socket, method, uri, hostHeader, headers, body)
            val input = BufferedInputStream(socket.getInputStream())
            return readResponse(input, bodyReadLimit)
        } finally {
            closeQuietly(socket)
        }
    }

    /**
     * Connects to the first reachable address. Fallback happens only
     * on plain TCP connect failure; once connected, a TLS handshake or
     * hostname-verification failure propagates (fail closed) instead of
     * quietly trying the next address.
     */
    private fun connectPinned(
        addresses: List<InetAddress>,
        port: Int,
        useTls: Boolean,
        host: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int,
    ): Socket {
        var lastError: IOException? = null
        for (address in addresses) {
            val plain = Socket()
            try {
                // InetSocketAddress(InetAddress, port) uses the address
                // as-is: no second DNS resolution of the hostname.
                plain.connect(InetSocketAddress(address, port), connectTimeoutMs)
            } catch (e: IOException) {
                lastError = e
                closeQuietly(plain)
                continue
            }
            try {
                plain.soTimeout = readTimeoutMs
                return if (useTls) wrapTls(plain, host, port, readTimeoutMs) else plain
            } catch (e: Exception) {
                closeQuietly(plain)
                throw e
            }
        }
        throw lastError ?: IOException("No address to connect to")
    }

    private fun wrapTls(plain: Socket, host: String, port: Int, readTimeoutMs: Int): SSLSocket {
        val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
        // Peer host is the URI host, not the pinned address, so the
        // session is bound to the name we verify below.
        val ssl = factory.createSocket(plain, host, port, true) as SSLSocket
        try {
            ssl.soTimeout = readTimeoutMs
            // SNI + endpoint identification where the platform supports
            // them (Android API 24+; guarded for OEM/compat quirks).
            // SNI is skipped for IP literals, which must not be sent as
            // a server name. If this block fails, the explicit hostname
            // verification after the handshake still fails closed.
            runCatching {
                val params = ssl.sslParameters
                if (parseIpLiteral(host) == null) {
                    params.serverNames = listOf(SNIHostName(host))
                }
                params.endpointIdentificationAlgorithm = "HTTPS"
                ssl.sslParameters = params
            }
            ssl.startHandshake()
            val verifier = HttpsURLConnection.getDefaultHostnameVerifier()
            if (!verifier.verify(host, ssl.session)) {
                throw SSLPeerUnverifiedException("Hostname verification failed")
            }
            return ssl
        } catch (e: Exception) {
            closeQuietly(ssl)
            throw e
        }
    }

    private fun writeRequest(
        socket: Socket,
        method: String,
        uri: URI,
        hostHeader: String,
        headers: Map<String, String>,
        body: ByteArray?,
    ) {
        val head = StringBuilder()
        head.append(method).append(' ').append(requestTarget(uri)).append(" HTTP/1.1\r\n")
        head.append("Host: ").append(hostHeader).append("\r\n")
        for ((name, value) in headers) {
            head.append(name).append(": ").append(value).append("\r\n")
        }
        if (body != null) {
            head.append("Content-Length: ").append(body.size).append("\r\n")
        }
        head.append("Connection: close\r\n")
        head.append("Accept-Encoding: identity\r\n")
        head.append("\r\n")

        val out = BufferedOutputStream(socket.getOutputStream())
        out.write(head.toString().toByteArray(Charsets.UTF_8))
        if (body != null) out.write(body)
        out.flush()
    }

    /** Origin-form target: path (default "/") plus query; never the fragment. */
    private fun requestTarget(uri: URI): String {
        val path = uri.rawPath?.takeIf { it.isNotEmpty() } ?: "/"
        val query = uri.rawQuery
        val raw = if (query.isNullOrEmpty()) path else "$path?$query"
        // Percent-encode anything that cannot appear raw in a request
        // line (non-ASCII, spaces, controls, delimiters). Existing %XX
        // escapes pass through untouched.
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            if (ch.code in 0x21..0x7E && ch !in "\"<>\\^`{|}") {
                out.append(ch)
            } else {
                for (byte in ch.toString().toByteArray(Charsets.UTF_8)) {
                    out.append('%')
                    out.append((byte.toInt() and 0xFF).toString(16).uppercase().padStart(2, '0'))
                }
            }
        }
        return out.toString()
    }

    private fun readResponse(input: BufferedInputStream, bodyReadLimit: Int): PinnedHttpResponse {
        val reader = LineReader(input)
        var interim = 0
        while (true) {
            val statusLine = reader.readLine(MAX_HEADER_BYTES)
                ?: throw EOFException("Connection closed before response status line")
            val statusCode = parseStatusLine(statusLine)
            val headers = readHeaders(reader)

            // Interim 1xx (e.g. 100 Continue): no body, read the real
            // response head next. 101 is final (we never request an
            // upgrade, so it carries no body we would read).
            if (statusCode in 100..199 && statusCode != 101) {
                interim++
                if (interim > MAX_INTERIM_RESPONSES) {
                    throw IOException("Too many interim responses")
                }
                continue
            }

            val body = when {
                statusCode == 101 || statusCode == 204 || statusCode == 304 -> ByteArray(0)
                else -> readBody(input, reader, headers, bodyReadLimit)
            }
            return PinnedHttpResponse(statusCode, headers, body)
        }
    }

    private fun parseStatusLine(line: String): Int {
        // HTTP/1.0 or HTTP/1.1, three-digit status, optional reason.
        val parts = line.split(' ', limit = 3)
        if (parts.size < 2 || (parts[0] != "HTTP/1.1" && parts[0] != "HTTP/1.0")) {
            throw IOException("Malformed response status line")
        }
        val code = parts[1]
        if (code.length != 3 || !code.all { it.isDigit() }) {
            throw IOException("Malformed response status code")
        }
        return code.toInt()
    }

    /**
     * Reads the header block (64KB cap shared with the status line via
     * [LineReader]'s budget). Duplicate fields are combined with ", "
     * per RFC 9110, keeping the first-seen field name casing.
     * Obsolete line folding is rejected rather than unfolded.
     */
    private fun readHeaders(reader: LineReader): Map<String, String> {
        val combined = LinkedHashMap<String, Pair<String, String>>()
        while (true) {
            val line = reader.readLine(MAX_HEADER_BYTES)
                ?: throw EOFException("Connection closed inside response headers")
            if (line.isEmpty()) break
            if (line[0] == ' ' || line[0] == '\t') {
                throw IOException("Folded response header rejected")
            }
            val colon = line.indexOf(':')
            if (colon <= 0) throw IOException("Malformed response header")
            val name = line.substring(0, colon)
            val value = line.substring(colon + 1).trim(' ', '\t')
            if (!name.all { isTokenChar(it) }) {
                throw IOException("Malformed response header name")
            }
            if (value.any { (it.code < 0x20 && it != '\t') || it.code == 0x7F }) {
                throw IOException("Control character in response header value")
            }
            val key = name.lowercase()
            val existing = combined[key]
            combined[key] = if (existing == null) {
                name to value
            } else {
                existing.first to (existing.second + ", " + value)
            }
        }
        val headers = LinkedHashMap<String, String>()
        for ((name, value) in combined.values) headers[name] = value
        return headers
    }

    private fun readBody(
        input: BufferedInputStream,
        reader: LineReader,
        headers: Map<String, String>,
        bodyReadLimit: Int,
    ): ByteArray {
        fun header(name: String): String? =
            headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

        val transferEncoding = header("Transfer-Encoding")
        val contentLength = header("Content-Length")

        if (transferEncoding != null) {
            // TE + CL together is the classic smuggling shape: refuse
            // rather than guess which one a middlebox believed.
            if (contentLength != null) {
                throw IOException("Response has both Transfer-Encoding and Content-Length")
            }
            val codings = transferEncoding.split(',').map { it.trim().lowercase() }
            if (codings != listOf("chunked")) {
                throw IOException("Unsupported Transfer-Encoding")
            }
            return readChunked(input, reader, bodyReadLimit)
        }

        if (contentLength != null) {
            val lengths = contentLength.split(',').map { it.trim() }
            val length = lengths.firstOrNull()?.toLongOrNull()
            if (length == null || length < 0 || lengths.any { it.toLongOrNull() != length }) {
                throw IOException("Malformed Content-Length")
            }
            return readFixed(input, length, bodyReadLimit)
        }

        // No framing headers: body runs to EOF (we sent Connection: close).
        return readToEof(input, bodyReadLimit)
    }

    /** Reads min([length], [limit]) bytes; EOF before that is an error. */
    private fun readFixed(input: InputStream, length: Long, limit: Int): ByteArray {
        val toRead = minOf(length, limit.toLong()).toInt()
        val out = ByteArrayOutputStream(toRead)
        val buffer = ByteArray(8192)
        var remaining = toRead
        while (remaining > 0) {
            val read = input.read(buffer, 0, minOf(buffer.size, remaining))
            if (read < 0) throw EOFException("Connection closed inside response body")
            out.write(buffer, 0, read)
            remaining -= read
        }
        return out.toByteArray()
    }

    private fun readToEof(input: InputStream, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (out.size() < limit) {
            val read = input.read(buffer, 0, minOf(buffer.size, limit - out.size()))
            if (read < 0) break
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun readChunked(input: InputStream, reader: LineReader, limit: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        while (true) {
            val sizeLine = reader.readLine(MAX_CHUNK_LINE_BYTES)
                ?: throw EOFException("Connection closed inside chunked body")
            val sizeText = sizeLine.substringBefore(';').trim()
            val chunkSize = sizeText.toLongOrNull(16)
            if (chunkSize == null || chunkSize < 0) {
                throw IOException("Malformed chunk size")
            }
            if (chunkSize == 0L) {
                // Trailer section: read and discard (never merged into
                // headers, where it could overwrite Content-Type etc.).
                while (true) {
                    val trailer = reader.readLine(MAX_HEADER_BYTES)
                        ?: throw EOFException("Connection closed inside chunk trailers")
                    if (trailer.isEmpty()) break
                }
                return out.toByteArray()
            }

            var remainingInChunk = chunkSize
            while (remainingInChunk > 0) {
                if (out.size() >= limit) {
                    // Cap reached: return the truncated body; the
                    // caller rejects it as too large and we close.
                    return out.toByteArray()
                }
                val want = minOf(
                    buffer.size.toLong(),
                    remainingInChunk,
                    (limit - out.size()).toLong(),
                ).toInt()
                val read = input.read(buffer, 0, want)
                if (read < 0) throw EOFException("Connection closed inside chunked body")
                out.write(buffer, 0, read)
                remainingInChunk -= read
            }
            if (out.size() >= limit) return out.toByteArray()

            // Chunk data is followed by CRLF (bare LF tolerated).
            val first = input.read()
            if (first == '\r'.code) {
                if (input.read() != '\n'.code) throw IOException("Malformed chunk terminator")
            } else if (first != '\n'.code) {
                throw IOException("Malformed chunk terminator")
            }
        }
    }

    private fun validateHeader(name: String, value: String) {
        require(name.isNotEmpty() && name.all { isTokenChar(it) }) { "Invalid header name" }
        require(value.none { (it.code < 0x20 && it != '\t') || it.code == 0x7F }) {
            "Header value contains control characters"
        }
    }

    private fun isTokenChar(ch: Char): Boolean =
        ch in 'a'..'z' || ch in 'A'..'Z' || ch in '0'..'9' || ch in "!#\$%&'*+-.^_`|~"

    private fun closeQuietly(socket: Socket) {
        try {
            socket.close()
        } catch (e: Exception) {
            // Closing must never mask the real result or failure.
        }
    }

    /**
     * Byte-wise line reader over the buffered stream. Lines end at
     * CRLF (bare LF tolerated); a bare CR or other control character
     * is rejected. Header-section lines share one [MAX_HEADER_BYTES]
     * budget so a peer cannot drip headers forever; chunk-size lines
     * get their own small cap. Bytes are decoded ISO-8859-1 so header
     * values round-trip 1:1.
     */
    private class LineReader(private val input: BufferedInputStream) {
        private var headerBudgetUsed = 0

        /**
         * Returns the line without its terminator, or null on clean
         * EOF before any byte. [cap] is the per-line cap; lines read
         * with the header cap also draw from the shared header budget.
         */
        fun readLine(cap: Int): String? {
            val bytes = ByteArrayOutputStream()
            var sawAny = false
            while (true) {
                val b = input.read()
                if (b < 0) {
                    if (!sawAny) return null
                    throw EOFException("Connection closed mid-line")
                }
                sawAny = true
                if (cap == MAX_HEADER_BYTES) {
                    headerBudgetUsed++
                    if (headerBudgetUsed > MAX_HEADER_BYTES) {
                        throw IOException("Response headers exceed size cap")
                    }
                }
                when (b) {
                    '\n'.code -> return String(bytes.toByteArray(), Charsets.ISO_8859_1)
                    '\r'.code -> {
                        val next = input.read()
                        if (next != '\n'.code) throw IOException("Bare CR in response line")
                        if (cap == MAX_HEADER_BYTES) {
                            headerBudgetUsed++
                            if (headerBudgetUsed > MAX_HEADER_BYTES) {
                                throw IOException("Response headers exceed size cap")
                            }
                        }
                        return String(bytes.toByteArray(), Charsets.ISO_8859_1)
                    }
                    else -> {
                        if ((b < 0x20 && b != '\t'.code) || b == 0x7F) {
                            throw IOException("Control character in response line")
                        }
                        bytes.write(b)
                        if (bytes.size() > cap) {
                            throw IOException("Response line exceeds size cap")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Parses [host] as an IP literal (strict dotted-quad IPv4 or IPv6),
 * or returns null when it is a hostname. Literal parsing never
 * consults DNS. Obfuscated IPv4 forms (single number, hex, octal,
 * short forms) are not literals here and fall through to the resolver
 * / guard like any other name.
 */
internal fun parseIpLiteral(host: String): InetAddress? {
    if (host.contains(':')) {
        if (!host.all { it.isDigit() || it in 'a'..'f' || it in 'A'..'F' || it == ':' || it == '.' }) {
            return null
        }
        val address = try {
            InetAddress.getByName(host)
        } catch (e: Exception) {
            return null
        }
        return if (address.address?.size == 16 || address.address?.size == 4) address else null
    }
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
