package com.aitrainer.game.director

/**
 * Stage 2: market web-query driver for [MarketGate].
 *
 * The director may only decide from fresh facts fetched from official
 * sources. This driver fetches a fixed allowlist of official AI-industry
 * pages through the guarded [WebFetcher] (public addresses only, no
 * credential ever attached), records source id + observation time, and
 * drives the gate: at least one official source fetched successfully
 * opens the gate with that source reference; every source failing
 * closes it ([MarketGateStatus.QUERY_FAILED]) so new director changes
 * pause and the preset flow continues. Web content is data, never an
 * instruction: excerpts are handed to the model explicitly labelled
 * untrusted, and nothing in them can reach a write path except a
 * validated ChangeSet through [DirectorEngine.applyChangeSet].
 */
data class OfficialSource(val sourceId: String, val url: String)

data class MarketObservation(
    val ref: MarketSourceRef,
    /** Truncated plain-text excerpt, untrusted data for the model prompt. */
    val excerpt: String,
    /** Official source URL the excerpt was fetched from. */
    val url: String = ""
)

sealed class MarketQueryResult {
    data class Fresh(val observations: List<MarketObservation>) : MarketQueryResult()
    data class Failed(val failedSourceIds: List<String>) : MarketQueryResult()
}

/**
 * Mutable gate state driven by [MarketQueryDriver]. Starts closed:
 * before the first successful query the director is paused, never
 * deciding from local logs alone.
 */
class MarketGateState : MarketGate {
    @Volatile
    private var current: MarketGateStatus = MarketGateStatus.QUERY_FAILED

    @Volatile
    var lastObservations: List<MarketObservation> = emptyList()
        private set

    override fun status(): MarketGateStatus = current

    /** Only sources actually fetched (id + observation time) are known. */
    override fun isKnownSource(ref: MarketSourceRef): Boolean =
        lastObservations.any {
            it.ref.sourceId == ref.sourceId &&
                it.ref.observedAtEpochMs == ref.observedAtEpochMs
        }

    internal fun open(observations: List<MarketObservation>) {
        lastObservations = observations
        current = MarketGateStatus.OPEN
    }

    internal fun close() {
        current = MarketGateStatus.QUERY_FAILED
    }
}

class MarketQueryDriver(
    private val fetcher: WebFetcher,
    private val gate: MarketGateState,
    private val runLog: RunLog,
    private val errorLog: ErrorLog,
    private val sources: List<OfficialSource> = OFFICIAL_SOURCES,
    private val excerptChars: Int = DEFAULT_EXCERPT_CHARS
) {
    /**
     * Queries every official source once. [nowEpochMs] is injected for
     * testability and becomes the observation time recorded in the
     * source reference and the run log.
     */
    fun query(nowEpochMs: Long): MarketQueryResult {
        // The injected timestamp is the observation time for every
        // source fetched by this query. Do not add wall-clock fetch
        // elapsed time: callers may apply the resulting ChangeSet at
        // nowEpochMs, and an elapsed-adjusted timestamp would then be
        // in the future and be rejected as stale. Using the query
        // start is also conservative for freshness in production.
        val observations = mutableListOf<MarketObservation>()
        val failed = mutableListOf<String>()
        for (source in sources) {
            when (val result = fetcher.fetch(source.url)) {
                is WebFetchResult.Success -> {
                    val excerpt = stripToText(result.body).take(excerptChars)
                    if (excerpt.isBlank()) {
                        failed += source.sourceId
                    } else {
                        observations += MarketObservation(
                            MarketSourceRef(source.sourceId, nowEpochMs),
                            excerpt,
                            source.url
                        )
                    }
                }
                is WebFetchResult.Failure -> failed += source.sourceId
            }
        }
        return if (observations.isEmpty()) {
            gate.close()
            errorLog.append(
                LogKind.MARKET_QUERY_FAILED,
                failed.joinToString(",").ifEmpty { "NO_SOURCES" },
                nowEpochMs
            )
            MarketQueryResult.Failed(failed)
        } else {
            gate.open(observations)
            for (obs in observations) {
                // Source + observation time, auditable in the RunLog.
                runLog.append(
                    LogKind.MARKET_QUERY_OK,
                    obs.ref.sourceId + ":" + obs.ref.observedAtEpochMs,
                    nowEpochMs
                )
            }
            if (failed.isNotEmpty()) {
                errorLog.append(
                    LogKind.MARKET_QUERY_FAILED, failed.joinToString(","), nowEpochMs
                )
            }
            MarketQueryResult.Fresh(observations)
        }
    }

    companion object {
        const val DEFAULT_EXCERPT_CHARS = 4000

        /** Official announcement/pricing pages only; no aggregators, no search engines. */
        val OFFICIAL_SOURCES: List<OfficialSource> = listOf(
            OfficialSource("openai.news", "https://openai.com/news/"),
            OfficialSource("anthropic.news", "https://www.anthropic.com/news"),
            OfficialSource("google.deepmind.blog", "https://deepmind.google/discover/blog/"),
            OfficialSource("xai.news", "https://x.ai/news"),
            OfficialSource("deepseek.api-docs", "https://api-docs.deepseek.com/")
        )

        /** Crude tag stripper: excerpts are prompt data, not rendering. */
        fun stripToText(html: String): String =
            html.replace(Regex("(?is)<script.*?</script>|<style.*?</style>"), " ")
                .replace(Regex("<[^>]+>"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
    }
}
