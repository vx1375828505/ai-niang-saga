package com.aitrainer.game.director

/**
 * Strict minimal JSON parser for director payloads.
 *
 * Why not libGDX JsonReader: it misparses string values containing
 * escaped quotes followed by `:`/numbers — exactly the shape of a
 * chat-completions response whose message content is itself JSON
 * text (the director proposal). That made every real model reply a
 * PARSE_ERROR. This parser is strict RFC 8259: no trailing commas,
 * no unquoted keys, no NaN/Infinity, control characters in strings
 * must be escaped, duplicate object keys keep the last value.
 * Depth and node count are capped so hostile payloads cannot exhaust
 * the stack or heap; any deviation returns null.
 */
sealed class DirectorJson {
    data class Obj(val fields: Map<String, DirectorJson>) : DirectorJson() {
        operator fun get(name: String): DirectorJson? = fields[name]
    }

    data class Arr(val items: List<DirectorJson>) : DirectorJson()
    data class Str(val value: String) : DirectorJson()
    data class Num(val value: Double) : DirectorJson()
    data class Bool(val value: Boolean) : DirectorJson()
    object Null : DirectorJson()

    companion object {
        private const val MAX_DEPTH = 64
        private const val MAX_NODES = 100_000

        /** Parses [text] as one JSON value; null on any deviation. */
        fun parse(text: String): DirectorJson? {
            val parser = Parser(text)
            val value = parser.value(0) ?: return null
            parser.skipWhitespace()
            return if (parser.atEnd()) value else null
        }

        private class Parser(private val text: String) {
            private var pos = 0
            private var nodes = 0

            fun atEnd(): Boolean = pos >= text.length

            fun skipWhitespace() {
                while (pos < text.length &&
                    (text[pos] == ' ' || text[pos] == '\t' ||
                        text[pos] == '\n' || text[pos] == '\r')
                ) pos++
            }

            fun value(depth: Int): DirectorJson? {
                if (depth > MAX_DEPTH || ++nodes > MAX_NODES) return null
                skipWhitespace()
                if (atEnd()) return null
                return when (text[pos]) {
                    '{' -> obj(depth)
                    '[' -> arr(depth)
                    '"' -> string()?.let { Str(it) }
                    't' -> literal("true", Bool(true))
                    'f' -> literal("false", Bool(false))
                    'n' -> literal("null", Null)
                    else -> number()
                }
            }

            private fun literal(word: String, result: DirectorJson): DirectorJson? {
                if (!text.startsWith(word, pos)) return null
                pos += word.length
                return result
            }

            private fun obj(depth: Int): DirectorJson? {
                pos++ // '{'
                val fields = LinkedHashMap<String, DirectorJson>()
                skipWhitespace()
                if (!atEnd() && text[pos] == '}') {
                    pos++
                    return Obj(fields)
                }
                while (true) {
                    skipWhitespace()
                    if (atEnd() || text[pos] != '"') return null
                    val key = string() ?: return null
                    skipWhitespace()
                    if (atEnd() || text[pos] != ':') return null
                    pos++
                    val value = value(depth + 1) ?: return null
                    fields[key] = value
                    skipWhitespace()
                    if (atEnd()) return null
                    when (text[pos]) {
                        ',' -> pos++
                        '}' -> {
                            pos++
                            return Obj(fields)
                        }
                        else -> return null
                    }
                }
            }

            private fun arr(depth: Int): DirectorJson? {
                pos++ // '['
                val items = mutableListOf<DirectorJson>()
                skipWhitespace()
                if (!atEnd() && text[pos] == ']') {
                    pos++
                    return Arr(items)
                }
                while (true) {
                    val value = value(depth + 1) ?: return null
                    items += value
                    skipWhitespace()
                    if (atEnd()) return null
                    when (text[pos]) {
                        ',' -> pos++
                        ']' -> {
                            pos++
                            return Arr(items)
                        }
                        else -> return null
                    }
                }
            }

            private fun string(): String? {
                // Caller has verified text[pos] == '"'.
                pos++
                val out = StringBuilder()
                while (true) {
                    if (atEnd()) return null
                    val ch = text[pos++]
                    when {
                        ch == '"' -> return out.toString()
                        ch == '\\' -> {
                            if (atEnd()) return null
                            when (val esc = text[pos++]) {
                                '"' -> out.append('"')
                                '\\' -> out.append('\\')
                                '/' -> out.append('/')
                                'b' -> out.append('\b')
                                'f' -> out.append('\u000C')
                                'n' -> out.append('\n')
                                'r' -> out.append('\r')
                                't' -> out.append('\t')
                                'u' -> {
                                    val first = hex4() ?: return null
                                    if (first in 0xD800..0xDBFF &&
                                        pos + 1 < text.length &&
                                        text[pos] == '\\' && text[pos + 1] == 'u'
                                    ) {
                                        val save = pos
                                        pos += 2
                                        val second = hex4()
                                        if (second != null && second in 0xDC00..0xDFFF) {
                                            out.append(first.toChar())
                                            out.append(second.toChar())
                                        } else {
                                            pos = save
                                            out.append(first.toChar())
                                        }
                                    } else {
                                        out.append(first.toChar())
                                    }
                                }
                                else -> return null
                            }
                        }
                        ch.code < 0x20 -> return null
                        else -> out.append(ch)
                    }
                }
            }

            private fun hex4(): Int? {
                if (pos + 4 > text.length) return null
                var value = 0
                repeat(4) {
                    val digit = text[pos++].digitToIntOrNull(16) ?: return null
                    value = value * 16 + digit
                }
                return value
            }

            private fun number(): DirectorJson? {
                val start = pos
                if (!atEnd() && text[pos] == '-') pos++
                if (atEnd()) return null
                when {
                    text[pos] == '0' -> pos++
                    text[pos] in '1'..'9' -> {
                        while (!atEnd() && text[pos].isDigit()) pos++
                    }
                    else -> return null
                }
                if (!atEnd() && text[pos] == '.') {
                    pos++
                    if (atEnd() || !text[pos].isDigit()) return null
                    while (!atEnd() && text[pos].isDigit()) pos++
                }
                if (!atEnd() && (text[pos] == 'e' || text[pos] == 'E')) {
                    pos++
                    if (!atEnd() && (text[pos] == '+' || text[pos] == '-')) pos++
                    if (atEnd() || !text[pos].isDigit()) return null
                    while (!atEnd() && text[pos].isDigit()) pos++
                }
                val value = text.substring(start, pos).toDoubleOrNull() ?: return null
                return if (value.isFinite()) Num(value) else null
            }
        }
    }
}
