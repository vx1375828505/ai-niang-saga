package com.aitrainer.game.director

import java.security.MessageDigest

/**
 * 导演双日志：RunLog（运行/审计）与 ErrorLog（错误）分离，均为 JSONL + 哈希链。
 *
 * - 字段最小化：只有序号、时间、类别、代码、ChangeSet id、注册表版本与哈希；
 *   不记录金额、库存、凭据或任何自由文本（detail 只接受代码式标识符，见 [DirectorLog.sanitize]）。
 * - 哈希链：每行 hash = SHA-256(prevHash + 本行规范字段)，首行 prevHash 为全零；
 *   改动/删除/重排任一行都会使 [DirectorLog.verify] 失败。
 * - 活跃运行期间没有清空/编辑 API：只有 append 与只读快照。落盘与轮转由后续接线层负责，
 *   本类只维护内存中的行序列与链完整性。
 */
enum class LogKind {
    // RunLog
    CHANGESET_APPLIED,
    CHANGESET_PAUSED,
    ENGINE_STARTED,
    MARKET_QUERY_OK,
    STORY_APPLIED,
    BATTLE_STARTED,
    BATTLE_ACTION,
    BATTLE_TURN,
    BATTLE_ENDED,
    STORY_PROGRESS,
    STORY_NODE_SHOWN,

    // ErrorLog
    CHANGESET_REJECTED,
    MARKET_GATE_BLOCKED,
    STORY_MODULE_MISSING,
    APPLY_FAILED_ROLLED_BACK,
    REGISTRY_INVALID,
    MARKET_QUERY_FAILED,
    MODEL_CALL_FAILED,
    CHANGESET_PARSE_FAILED
}

/** Persistence sink for log lines (stage 2 wiring). Implementations append one JSONL line. */
fun interface DirectorLogSink {
    fun appendLine(line: String)
}

/** 一行日志的解析结果（verify 与测试用）。 */
data class LogRecord(
    val seq: Long,
    val tsEpochMs: Long,
    val kind: LogKind,
    val code: String,
    val changeSetId: String?,
    val registryVersion: Long?,
    val prevHash: String,
    val hash: String
)

/**
 * 哈希链 JSONL 日志基类。子类限定可写入的 [LogKind] 集合，实现双日志分离：
 * 运行事件进不了 ErrorLog，错误事件进不了 RunLog。
 */
abstract class DirectorLog(
    private val allowedKinds: Set<LogKind>,
    private val sink: DirectorLogSink? = null
) {

    private val lines = mutableListOf<String>()
    private var lastHash: String = GENESIS_HASH
    private var nextSeq: Long = 0L

    /**
     * 追加一行。code/detail 只接受代码式标识符（字母、数字、._:-），
     * 其它字符一律替换为 '_'，从源头避免把自由文本（金额、凭据等）写进日志。
     */
    @Synchronized
    fun append(
        kind: LogKind,
        code: String,
        tsEpochMs: Long,
        changeSetId: String? = null,
        registryVersion: Long? = null
    ): LogRecord {
        require(kind in allowedKinds) { "kind $kind does not belong in this log" }
        val safeCode = sanitize(code)
        val safeChangeSetId = changeSetId?.let { sanitize(it) }
        val seq = nextSeq
        val hash = computeHash(seq, tsEpochMs, kind, safeCode, safeChangeSetId, registryVersion, lastHash)
        val record = LogRecord(seq, tsEpochMs, kind, safeCode, safeChangeSetId, registryVersion, lastHash, hash)
        val line = toJsonLine(record)
        lines += line
        // Persistence is best-effort: a sink failure must never break gameplay.
        runCatching { sink?.appendLine(line) }
        lastHash = hash
        nextSeq = seq + 1
        return record
    }

    /**
     * Stage 2: restore persisted lines at startup. The whole chain must
     * verify and every kind must belong to this log; otherwise nothing
     * is restored and false is returned (caller logs and starts fresh,
     * which disables the director until investigated). Only valid on
     * an empty log.
     */
    @Synchronized
    fun restore(persisted: List<String>): Boolean {
        if (lines.isNotEmpty()) return false
        if (!verify(persisted)) return false
        for (line in persisted) {
            val r = parse(line) ?: return false
            if (r.kind !in allowedKinds) return false
        }
        lines += persisted
        if (persisted.isNotEmpty()) {
            val last = parse(persisted.last())!!
            lastHash = last.hash
            nextSeq = last.seq + 1
        }
        return true
    }

    /** 只读快照（副本）；没有清空/编辑入口。 */
    @Synchronized
    fun lines(): List<String> = lines.toList()

    @Synchronized
    fun size(): Int = lines.size

    /** 校验当前内存中全部行的哈希链完整性。 */
    fun verify(): Boolean = verify(lines())

    companion object {
        const val GENESIS_HASH =
            "0000000000000000000000000000000000000000000000000000000000000000"

        private val SAFE_CHARS = Regex("[^A-Za-z0-9._:\\-]")

        fun sanitize(raw: String): String = raw.replace(SAFE_CHARS, "_").take(128)

        internal fun computeHash(
            seq: Long,
            tsEpochMs: Long,
            kind: LogKind,
            code: String,
            changeSetId: String?,
            registryVersion: Long?,
            prevHash: String
        ): String {
            val canonical = listOf(
                seq.toString(),
                tsEpochMs.toString(),
                kind.name,
                code,
                changeSetId ?: "",
                registryVersion?.toString() ?: "",
                prevHash
            ).joinToString("|")
            val digest = MessageDigest.getInstance("SHA-256")
                .digest(canonical.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }

        internal fun toJsonLine(r: LogRecord): String {
            val sb = StringBuilder()
            sb.append("{\"seq\":").append(r.seq)
            sb.append(",\"ts\":").append(r.tsEpochMs)
            sb.append(",\"kind\":\"").append(r.kind.name).append('"')
            sb.append(",\"code\":\"").append(r.code).append('"')
            if (r.changeSetId != null) sb.append(",\"changeSetId\":\"").append(r.changeSetId).append('"')
            if (r.registryVersion != null) sb.append(",\"registryVersion\":").append(r.registryVersion)
            sb.append(",\"prevHash\":\"").append(r.prevHash).append('"')
            sb.append(",\"hash\":\"").append(r.hash).append('"')
            sb.append('}')
            return sb.toString()
        }

        /** 解析一行（字段顺序固定由 toJsonLine 产生；解析失败返回 null）。 */
        fun parse(line: String): LogRecord? {
            fun strField(name: String): String? =
                Regex("\"$name\":\"([^\"]*)\"").find(line)?.groupValues?.get(1)
            fun longField(name: String): Long? =
                Regex("\"$name\":(-?\\d+)").find(line)?.groupValues?.get(1)?.toLongOrNull()

            val seq = longField("seq") ?: return null
            val ts = longField("ts") ?: return null
            val kindName = strField("kind") ?: return null
            val kind = LogKind.entries.firstOrNull { it.name == kindName } ?: return null
            val code = strField("code") ?: return null
            val prevHash = strField("prevHash") ?: return null
            val hash = strField("hash") ?: return null
            return LogRecord(
                seq, ts, kind, code,
                strField("changeSetId"), longField("registryVersion"),
                prevHash, hash
            )
        }

        /**
         * 校验一串 JSONL 行的完整性：序号连续、prevHash 衔接、每行 hash 可重算。
         * 任一行被篡改、删除或重排都会返回 false。
         */
        fun verify(lines: List<String>): Boolean {
            var prevHash = GENESIS_HASH
            var expectedSeq = 0L
            for (line in lines) {
                val r = parse(line) ?: return false
                if (r.seq != expectedSeq) return false
                if (r.prevHash != prevHash) return false
                val recomputed = computeHash(
                    r.seq, r.tsEpochMs, r.kind, r.code, r.changeSetId, r.registryVersion, r.prevHash
                )
                if (recomputed != r.hash) return false
                prevHash = r.hash
                expectedSeq++
            }
            return true
        }
    }
}

/** 运行/审计日志：只收运行事件。 */
class RunLog(sink: DirectorLogSink? = null) : DirectorLog(
    setOf(
        LogKind.CHANGESET_APPLIED, LogKind.CHANGESET_PAUSED, LogKind.ENGINE_STARTED,
        LogKind.MARKET_QUERY_OK, LogKind.STORY_APPLIED,
        LogKind.BATTLE_STARTED, LogKind.BATTLE_ACTION, LogKind.BATTLE_TURN,
        LogKind.BATTLE_ENDED, LogKind.STORY_PROGRESS, LogKind.STORY_NODE_SHOWN
    ),
    sink
)

/** 错误日志：只收错误事件，与 RunLog 物理分离。 */
class ErrorLog(sink: DirectorLogSink? = null) : DirectorLog(
    setOf(
        LogKind.CHANGESET_REJECTED,
        LogKind.MARKET_GATE_BLOCKED,
        LogKind.STORY_MODULE_MISSING,
        LogKind.APPLY_FAILED_ROLLED_BACK,
        LogKind.REGISTRY_INVALID,
        LogKind.MARKET_QUERY_FAILED,
        LogKind.MODEL_CALL_FAILED,
        LogKind.CHANGESET_PARSE_FAILED
    ),
    sink
)
