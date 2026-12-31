package com.aitrainer.game

/**
 * 固定槽位的图集页 LRU 缓存（配合区域切片缓存使用）：
 * 命中区域缓存时同步刷新底层页在访问序 LinkedHashMap 中的位置，防止热点页被误淘汰。
 */
internal class ArtPageCache<P : Any, R : Any>(
    private val capacity: Int = 9,
    private val regionPage: (R) -> P
) {
    private val pages = LinkedHashMap<String, P>(16, .75f, true)
    private val regions = mutableMapOf<String, R>()

    val pageCount: Int get() = pages.size
    val regionCount: Int get() = regions.size

    fun hasPage(pagePath: String): Boolean = pagePath in pages
    fun hasRegion(regionKey: String): Boolean = regionKey in regions
    fun cachedPagePaths(): List<String> = pages.keys.toList()

    fun page(
        pagePath: String,
        beforeEvict: () -> Unit = {},
        disposePage: (P) -> Unit,
        loadPage: (String) -> P
    ): P {
        pages[pagePath]?.let { return it }
        if (pages.size >= capacity.coerceAtLeast(1)) {
            beforeEvict()
            val oldestKey = pages.keys.firstOrNull()
            if (oldestKey != null) {
                val evicted = pages.remove(oldestKey)
                if (evicted != null) {
                    regions.entries.removeAll { regionPage(it.value) === evicted }
                    disposePage(evicted)
                }
            }
        }
        return loadPage(pagePath).also { pages[pagePath] = it }
    }

    fun region(
        regionKey: String,
        pagePath: String,
        beforeEvict: () -> Unit = {},
        disposePage: (P) -> Unit,
        loadPage: (String) -> P,
        buildRegion: (P) -> R
    ): R {
        val cached = regions[regionKey]
        if (cached != null) {
            val activePage = pages[pagePath]
            if (activePage != null && regionPage(cached) === activePage) {
                return cached
            }
            regions.remove(regionKey)
        }
        val tex = page(pagePath, beforeEvict, disposePage, loadPage)
        return buildRegion(tex).also { regions[regionKey] = it }
    }

    fun clear(disposePage: (P) -> Unit) {
        pages.values.forEach(disposePage)
        pages.clear()
        regions.clear()
    }
}
