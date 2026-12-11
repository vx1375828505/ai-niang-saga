package com.aitrainer.game

import com.badlogic.gdx.utils.JsonReader
import java.util.Locale

/**
 * 多语言（需求 #19）：简体中文、繁體中文、English。
 * - 文字放在 content/lang/zh-Hans.json、zh-Hant.json、en.json（构建时同步进 APK 的 assets）
 * - 第一次打开跟手机系统语言走：中文简体 → 简体；台湾/香港/澳门或繁体 → 繁体；其他语言 → English
 * - 玩家在游戏右上角点语言按钮切换（简 → 繁 → EN），选过之后记住，不再跟系统
 * - 找不到的文字：先用简体中文那份，再找不到就显示 key（方便发现漏翻）
 * - 角色名、技能名：card.<id>、skill.<角色 id>.<技能 id>；简体那份不写，直接用 cards.json 里的名字
 * - 占位符 {0} {1} …；报错日志的内容给开发看，一直是中文，不走这里
 */
object I18n {
    enum class Lang(val code: String, val short: String) {
        ZH_HANS("zh-Hans", "简"),
        ZH_HANT("zh-Hant", "繁"),
        EN("en", "EN");

        companion object {
            fun fromCode(code: String?): Lang? = entries.firstOrNull { it.code == code }
        }
    }

    var lang: Lang = Lang.ZH_HANS
        private set

    private val tables = mutableMapOf<Lang, Map<String, String>>()

    /** read(路径) 返回文件内容，读不到返回 null。onError 用来把读错记进报错日志 */
    fun load(read: (String) -> String?, onError: (String, Throwable) -> Unit = { _, _ -> }) {
        for (l in Lang.entries) {
            val path = "content/lang/${l.code}.json"
            try {
                val raw = read(path) ?: continue
                val root = JsonReader().parse(raw)
                val map = mutableMapOf<String, String>()
                var e = root.child
                while (e != null) {
                    if (e.isString && !e.name.startsWith("_")) map[e.name] = e.asString()
                    e = e.next
                }
                tables[l] = map
            } catch (ex: Throwable) {
                onError("载入语言文件 $path", ex)
            }
        }
    }

    fun set(l: Lang) {
        lang = l
    }

    fun next(): Lang = Lang.entries[(lang.ordinal + 1) % Lang.entries.size]

    /** 按手机系统语言选：中文分简繁，其他一律 English */
    fun fromSystem(locale: Locale = Locale.getDefault()): Lang {
        if (locale.language != "zh") return Lang.EN
        val hant = locale.script.equals("Hant", ignoreCase = true) ||
            locale.country.uppercase() in setOf("TW", "HK", "MO")
        return if (hant) Lang.ZH_HANT else Lang.ZH_HANS
    }

    /** 当前语言里有就返回，没有返回 null（不退回简体） */
    fun opt(key: String): String? = tables[lang]?.get(key)

    fun t(key: String, vararg args: Any?): String {
        var s = tables[lang]?.get(key) ?: tables[Lang.ZH_HANS]?.get(key) ?: key
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a?.toString() ?: "") }
        return s
    }
}
