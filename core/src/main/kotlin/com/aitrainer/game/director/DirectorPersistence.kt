package com.aitrainer.game.director

import java.io.File
import java.io.FileOutputStream

/**
 * Stage 2 persistence wiring: append-only JSONL log files and an
 * atomic registry-snapshot committer. Files live wherever the platform
 * layer points them (app-private storage on Android); this class only
 * knows [File]. No player data, money or credentials are ever written
 * here — log lines are already code-only (see DirectorLogs) and the
 * snapshot holds only registry values.
 */
class FileLogSink(private val file: File) : DirectorLogSink {
    @Synchronized
    override fun appendLine(line: String) {
        file.parentFile?.mkdirs()
        FileOutputStream(file, true).use { out ->
            out.write((line + "\n").toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
    }

    companion object {
        /** Reads persisted lines for [DirectorLog.restore]; missing file = empty. */
        fun readLines(file: File): List<String> =
            if (file.isFile) file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }
            else emptyList()
    }
}

/**
 * [RegistryCommitter] that persists the snapshot atomically: write a
 * temp file in the same directory, fsync, rename over the target.
 * A crash mid-commit leaves either the old or the new snapshot, never
 * a torn one; the engine rolls back in memory if commit throws.
 *
 * Format: first line `version=<n>`, then `key=value` lines. Keys are
 * registry value keys (code-style ids), values are plain doubles.
 */
class FileRegistryCommitter(private val file: File) : RegistryCommitter {
    @Synchronized
    override fun commit(snapshot: RegistrySnapshot) {
        file.parentFile?.mkdirs()
        val tmp = File(file.parentFile, file.name + ".tmp")
        val text = buildString {
            append("version=").append(snapshot.version).append('\n')
            for ((key, value) in snapshot.values.toSortedMap()) {
                require(key.none { it == '\n' || it == '=' }) { "invalid registry key" }
                append(key).append('=').append(value).append('\n')
            }
            for (node in snapshot.storyNodes) {
                append("storyNode=").append(StoryNodeJson.encode(node)).append('\n')
            }
        }
        FileOutputStream(tmp).use { out ->
            out.write(text.toByteArray(Charsets.UTF_8))
            out.fd.sync()
        }
        if (!tmp.renameTo(file)) {
            tmp.delete()
            throw IllegalStateException("registry snapshot rename failed")
        }
    }

    companion object {
        /** Loads a persisted snapshot, or null when absent/corrupt (caller uses baseline). */
        fun load(file: File): RegistrySnapshot? {
            if (!file.isFile) return null
            return try {
                val lines = file.readLines(Charsets.UTF_8).filter { it.isNotBlank() }
                val version = lines.firstOrNull()
                    ?.takeIf { it.startsWith("version=") }
                    ?.substringAfter('=')?.toLongOrNull() ?: return null
                if (version < 0) return null
                val values = mutableMapOf<String, Double>()
                val storyNodes = mutableListOf<StoryNode>()
                for (line in lines.drop(1)) {
                    if (line.startsWith("storyNode=")) {
                        // JSON payload may itself contain '='; split once.
                        val node = StoryNodeJson.decodeText(line.removePrefix("storyNode="))
                            ?: return null
                        storyNodes += node
                        continue
                    }
                    val key = line.substringBefore('=', "")
                    val value = line.substringAfter('=', "").toDoubleOrNull() ?: return null
                    if (key.isBlank() || !value.isFinite()) return null
                    values[key] = value
                }
                RegistrySnapshot(version, values, storyNodes)
            } catch (e: Exception) {
                null
            }
        }
    }
}
