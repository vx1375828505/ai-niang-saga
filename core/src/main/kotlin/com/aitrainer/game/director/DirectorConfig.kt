package com.aitrainer.game.director

/**
 * 导演配置与凭据接口（stage0/1 只定义形状，不接线、不发网络请求）。
 *
 * [DirectorConfig] 只含非敏感配置：API 地址、模型名、预算上限、市场数据新鲜度窗口，
 * 以及凭据的引用名（key），绝不含凭据值本身。凭据值只经 [CredentialStore] 存取，
 * 且永不写入日志（日志字段最小化，见 DirectorLogs）。
 */
data class DirectorConfig(
    /** 是否启用导演。默认关闭：未配置/未启用时游戏行为零变化。 */
    val enabled: Boolean = false,
    /** 模型服务 API 基地址，如 https://api.example.com/v1。 */
    val apiBaseUrl: String = "",
    /** 模型名。 */
    val model: String = "",
    /** 凭据在 CredentialStore 中的键名（只是引用，不是凭据值）。 */
    val credentialRef: String? = null,
    /** 单次运行最多请求次数（预算上限）。 */
    val maxRequestsPerRun: Int = 0,
    /** 单次运行最多 token 数（预算上限）。 */
    val maxTokensPerRun: Long = 0L,
    /** 单次运行费用上限（微单位，避免浮点金额；只作上限配置，不进日志）。 */
    val maxCostMicrosPerRun: Long = 0L,
    /** 市场数据引用允许的最大年龄（毫秒）；超过即视为不新鲜，市场门暂停新改动。 */
    val marketFreshnessMs: Long = DEFAULT_MARKET_FRESHNESS_MS,
    /**
     * Explicit, persisted consent to send the credential over plaintext
     * http to a non-loopback host. Default false: a warning alone is
     * never consent. Changing the API URL must reset this to false.
     */
    val plaintextHttpConsent: Boolean = false
) {
    /** 配置是否足以启用：启用开关 + 地址 + 模型 + 正的预算上限。凭据是否存在由接线层查 CredentialStore。 */
    fun isUsable(): Boolean =
        enabled &&
            apiBaseUrl.isNotBlank() &&
            model.isNotBlank() &&
            maxRequestsPerRun > 0 &&
            maxTokensPerRun > 0 &&
            maxCostMicrosPerRun > 0 &&
            marketFreshnessMs > 0 &&
            (!ApiClientConfig(apiBaseUrl, model).isPlaintextHttpToRemoteHost ||
                plaintextHttpConsent)

    companion object {
        const val DEFAULT_MARKET_FRESHNESS_MS: Long = 15L * 60L * 1000L
    }
}

/**
 * 凭据存储接口。实现由平台层提供（Android Keystore 等，后续接线）；
 * 本包只依赖接口。约定：任何实现都不得把凭据值写入日志或 toString。
 */
interface CredentialStore {
    fun put(key: String, secret: String)
    fun get(key: String): String?
    fun delete(key: String)
}

/**
 * 内存实现，仅供测试与本地开发；进程结束即消失。
 * toString 只暴露键名数量，永不暴露值。
 */
class InMemoryCredentialStore : CredentialStore {
    private val secrets = mutableMapOf<String, String>()

    @Synchronized
    override fun put(key: String, secret: String) {
        secrets[key] = secret
    }

    @Synchronized
    override fun get(key: String): String? = secrets[key]

    @Synchronized
    override fun delete(key: String) {
        secrets.remove(key)
    }

    override fun toString(): String = "InMemoryCredentialStore(keys=${secrets.size})"
}
