package com.aitrainer.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Align
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.viewport.FitViewport
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

/**
 * 安卓版主程序。
 * 画面布局照参考视频：上面金色大标题 + 副标题 + 集数小牌，中间一块像素边框"游戏屏"
 * （屏里下方是青底橙边的对话框），屏下面是"累计消费"大字，最底下一行小字。
 */
class AiTrainerGame(private val platform: GamePlatform? = null) : ApplicationAdapter() {
    companion object {
        const val VW = 270f
        const val VH = 480f
        const val TILE = 16f

        // 游戏屏（像素边框里面那块）
        const val SX = 14f
        const val SY = 202f
        const val SW = 242f
        const val SH = 208f

        // 屏里的对话框
        const val DX = 18f
        const val DY = 206f
        const val DW = 234f
        const val DH = 46f

        const val NAME_MAX = 8
    }

    data class Skill(
        val id: String,
        val name: String,
        val pw: Int,
        val cost: Int,
        val acc: Float,
        val eff: String?,
        val risk: String?,
        val line: String
    )

    data class CardDef(
        val id: String,
        val name: String,
        val type: String,
        val art: String,
        val hp: Int,
        val atk: Int,
        val df: Int,
        val spd: Int,
        val skills: List<Skill>
    )

    data class Mon(
        val def: CardDef,
        var lv: Int,
        var hp: Int,
        val hpMax: Int,
        var atk: Int,
        var df: Int,
        var status: String? = null,
        var statusTurn: Int = 0
    )

    /** style: 0 = 深紫方块（方向键）  1 = 奶油色菜单框（视频里背包那种）  2 = 红色大按钮 */
    data class Btn(val rect: Rectangle, val label: String, val style: Int = 1, val onClick: () -> Unit)

    // ---------- 配色（取自参考视频） ----------
    private val cBg = Color.valueOf("1e1630")
    private val cGold = Color.valueOf("f5c542")
    private val cGoldShadow = Color.valueOf("7a3a12")
    private val cBezel = Color.valueOf("3c3a4a")
    private val cBezelHi = Color.valueOf("6e6c7e")
    private val cOrange = Color.valueOf("e0603a")
    private val cTeal = Color.valueOf("5f9c9c")
    private val cTealHi = Color.valueOf("7fb8b4")
    private val cCream = Color.valueOf("f8f0d8")
    private val cInk = Color.valueOf("3a3448")
    private val cGrey = Color.valueOf("8a84a0")

    private lateinit var cam: OrthographicCamera
    private lateinit var viewport: FitViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var fontGen: FreeTypeFontGenerator
    private lateinit var font: BitmapFont
    private lateinit var fontBig: BitmapFont
    private val layout = GlyphLayout()

    private val cards = mutableMapOf<String, CardDef>()
    private val chart = mutableMapOf<String, Map<String, Float>>()
    private val sprites = mutableMapOf<String, Texture>()
    private var budgetCap = 800
    private var dmgFactor = 0.8f

    private var scene = "CREATE" // CREATE, MAP, BATTLE, END
    private var totalSpend = 0
    private var episode = 1
    private var message = ""
    private var battleMenu = "MAIN" // MAIN, FIGHT, BAG

    // ---------- 玩家（训练师）本人 ----------
    private var playerName = ""
    private var playerId = "" // 新建角色时生成一次，之后不变（写进存档）
    private var saveBusy = false // 选文件窗口开着时不重复弹
    private var hairStyle = 0
    private var hairColor = 0
    private var clothColor = 1
    private var playerFront: Texture? = null
    private var playerBack: Texture? = null
    private var facingUp = false
    private var stepBob = 0f

    // 战斗开场：先看到训练师背影，再放出 AI 娘
    private var introT = 0f

    private val party = mutableListOf<Mon>()
    private var activeIdx = 0
    private var foe: Mon? = null
    private var freeBalls = 7
    private var maxBalls = 1

    private val mapRows = listOf(
        "##############",
        "#....**......#",
        "#..**..*.....#",
        "#....=.=.....#",
        "#.**..=..**..#",
        "#....=.=.....#",
        "#..**=.=..*..#",
        "#....=.=.....#",
        "#....=H=.....#",
        "#....=.=.....#",
        "#..**=.=..*..#",
        "#....=.=.....#",
        "#.**..=..**..#",
        "#....=.=.....#",
        "#..**=.=..*..#",
        "#....=.=.....#",
        "#....**......#",
        "#............#",
        "#....~~~~....#",
        "##############"
    )
    private var px = 7
    private var py = 9
    private var shakeT = 0f
    private var animT = 0f

    // ---------- 背景音乐（自己合成的电子风，无版权问题） ----------
    private var bgmMap: Music? = null
    private var bgmBattle: Music? = null
    private var musicOn = true

    private val touchVec = Vector3()
    private val buttons = mutableListOf<Btn>()
    private val stars = List(70) { Triple(Random.nextFloat() * VW, Random.nextFloat() * VH, Random.nextFloat()) }

    override fun create() {
        cam = OrthographicCamera()
        viewport = FitViewport(VW, VH, cam)
        batch = SpriteBatch()
        shapes = ShapeRenderer()

        loadCards()
        I18n.load({ path -> if (Gdx.files.internal(path).exists()) Gdx.files.internal(path).readString("UTF-8") else null }) { where, e ->
            platform?.logError(where, e)
        }
        loadFonts()
        loadSprites()
        loadMusic()

        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        episode = prefs.getInteger("ep", 1)
        totalSpend = prefs.getInteger("total", 0)
        playerName = prefs.getString("name", "")
        playerId = prefs.getString("playerId", "")
        if (playerName.isNotBlank() && playerId.isBlank()) {
            // 老玩家（v0.5.1 及以前建的角色）补发一个玩家 ID
            playerId = SaveFile.newPlayerId()
            prefs.putString("playerId", playerId)
            prefs.flush()
        }
        hairStyle = prefs.getInteger("hairStyle", 0)
        hairColor = prefs.getInteger("hairColor", 0)
        clothColor = prefs.getInteger("clothColor", 1)
        musicOn = prefs.getBoolean("music", true)
        // 语言：玩家选过就用选的，没选过跟手机系统语言
        I18n.set(I18n.Lang.fromCode(prefs.getString("lang", "")) ?: I18n.fromSystem())
        rebuildPlayerLook()

        resetParty()
        if (playerName.isBlank()) {
            scene = "CREATE"
            message = t("msg.welcomeNew")
        } else {
            scene = "MAP"
            message = t("msg.mapHint", playerName)
        }
        rebuildButtons()
        updateMusic()

        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                touchVec.set(screenX.toFloat(), screenY.toFloat(), 0f)
                viewport.unproject(touchVec)
                for (b in buttons.toList()) {
                    if (b.rect.contains(touchVec.x, touchVec.y)) {
                        b.onClick()
                        return true
                    }
                }
                return false
            }

            override fun keyDown(keycode: Int): Boolean {
                if (scene != "MAP") return false
                when (keycode) {
                    Input.Keys.UP, Input.Keys.W -> movePlayer(0, -1)
                    Input.Keys.DOWN, Input.Keys.S -> movePlayer(0, 1)
                    Input.Keys.LEFT, Input.Keys.A -> movePlayer(-1, 0)
                    Input.Keys.RIGHT, Input.Keys.D -> movePlayer(1, 0)
                    else -> return false
                }
                return true
            }
        }
    }

    // ==================== 载入 ====================

    private fun loadCards() {
        val raw = Gdx.files.internal("content/cards.json").readString("UTF-8")
        val root = JsonReader().parse(raw)

        val rules = root.get("rules")
        if (rules != null) {
            budgetCap = rules.getInt("budget", 800)
            dmgFactor = rules.getFloat("dmgFactor", 0.8f)
        }

        val ch = root.get("chart")
        var c = ch?.child
        while (c != null) {
            val row = mutableMapOf<String, Float>()
            var e = c.child
            while (e != null) {
                row[e.name] = e.asFloat()
                e = e.next
            }
            chart[c.name] = row
            c = c.next
        }

        val arr = root.get("cards")
        var item = arr?.child
        while (item != null) {
            val st = item.get("stats")
            val skList = mutableListOf<Skill>()
            var sk = item.get("skills")?.child
            while (sk != null) {
                skList.add(
                    Skill(
                        id = sk.getString("id", "sk"),
                        name = sk.getString("name", "攻击"),
                        pw = sk.getInt("pw", 30),
                        cost = sk.getInt("cost", 0),
                        acc = sk.getFloat("acc", 1f),
                        eff = sk.getString("eff", null),
                        risk = sk.getString("risk", null),
                        line = sk.getString("line", "")
                    )
                )
                sk = sk.next
            }
            val id = item.getString("id")
            cards[id] = CardDef(
                id = id,
                name = item.getString("name", id),
                type = item.getString("type", "流量"),
                art = item.getString("art", id),
                hp = st.getInt("hp", 200),
                atk = st.getInt("atk", 100),
                df = st.getInt("df", 80),
                spd = st.getInt("spd", 60),
                skills = skList
            )
            item = item.next
        }
    }

    /**
     * 字体用"按需生成"：遇到没见过的字（比如玩家起的名字）当场画出来，
     * 不会再出现缺字、空白按钮。用 12 和 24 号（这款像素字体的原生尺寸），字才清楚。
     */
    private fun loadFonts() {
        fontGen = FreeTypeFontGenerator(Gdx.files.internal("fusion-pixel.ttf"))
        val warm = StringBuilder()
        for (ch in 32..126) warm.append(ch.toChar())
        warm.append("AI训练师第集累计消费新建角色名字发型短长色衣服确定野生的出现了去吧使用营地纯属虚构拟人恶搞※—")
        cards.values.forEach { warm.append(it.name) }
        fun gen(sz: Int): BitmapFont {
            val p = FreeTypeFontGenerator.FreeTypeFontParameter().apply {
                size = sz
                mono = true
                incremental = true
                characters = warm.toString().toSet().joinToString("")
                color = Color.WHITE
                minFilter = Texture.TextureFilter.Nearest
                magFilter = Texture.TextureFilter.Nearest
            }
            return fontGen.generateFont(p).also { it.setUseIntegerPositions(true) }
        }
        font = gen(12)
        fontBig = gen(24)
    }

    private fun loadSprites() {
        val keys = setOf("claude", "deepseek", "gemini", "gpt", "kimi", "qianwen", "doubao", "grok", "glm", "minimax")
        keys.forEach { k ->
            val path = "art/sprites/$k.png"
            if (Gdx.files.internal(path).exists()) {
                val tex = Texture(Gdx.files.internal(path))
                tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                sprites[k] = tex
            }
        }
    }

    private fun loadMusic() {
        fun load(path: String): Music? = try {
            if (Gdx.files.internal(path).exists()) Gdx.audio.newMusic(Gdx.files.internal(path)).apply {
                isLooping = true
                volume = 0.45f
            } else null
        } catch (e: Exception) {
            platform?.logError("载入音乐 $path", e)
            null
        }
        bgmMap = load("art/audio/bgm_map.ogg")
        bgmBattle = load("art/audio/bgm_battle.ogg")
    }

    private fun updateMusic() {
        val want = if (!musicOn) null else if (scene == "BATTLE") bgmBattle else if (scene == "END") null else bgmMap
        listOfNotNull(bgmMap, bgmBattle).forEach { if (it != want && it.isPlaying) it.stop() }
        if (want != null && !want.isPlaying) want.play()
    }

    private fun rebuildPlayerLook() {
        playerFront?.dispose()
        playerBack?.dispose()
        playerFront = PlayerLook.build(hairStyle, hairColor, clothColor, back = false)
        playerBack = PlayerLook.build(hairStyle, hairColor, clothColor, back = true)
    }

    private fun mkUnit(id: String, lv: Int): Mon {
        val def = cards[id] ?: cards.values.first()
        val mult = 1f + (lv - 1) * 0.14f
        val hpMax = (def.hp * mult).roundToInt()
        return Mon(
            def = def,
            lv = lv,
            hp = hpMax,
            hpMax = hpMax,
            atk = (def.atk * mult).roundToInt(),
            df = (def.df * mult).roundToInt()
        )
    }

    private fun resetParty() {
        party.clear()
        if (cards.containsKey("doubao")) party.add(mkUnit("doubao", 2))
        if (cards.containsKey("qianwen")) party.add(mkUnit("qianwen", 3))
        if (party.isEmpty() && cards.isNotEmpty()) party.add(mkUnit(cards.keys.first(), 2))
        activeIdx = 0
        freeBalls = 7
        maxBalls = 1
    }

    // ==================== 多语言（需求 #19） ====================

    private fun t(key: String, vararg args: Any?) = I18n.t(key, *args)

    /** 角色名：当前语言有译名就用，没有用 cards.json 里的原名（简体） */
    private fun name(def: CardDef) = I18n.opt("card.${def.id}") ?: def.name
    private fun name(m: Mon) = name(m.def)
    private fun skillName(def: CardDef, sk: Skill) = I18n.opt("skill.${def.id}.${sk.id}") ?: sk.name

    /** 右上角语言按钮：简 → 繁 → EN 轮流，选了就记住（之后不再跟系统语言） */
    private fun switchLang() {
        I18n.set(I18n.next())
        Gdx.app.getPreferences("ai_trainer_save").putString("lang", I18n.lang.code).flush()
        message = t("lang.switched")
        rebuildButtons()
    }

    // ==================== 新建角色 ====================

    private fun askName() {
        Gdx.input.getTextInput(object : Input.TextInputListener {
            override fun input(text: String?) {
                val nm = (text ?: "").trim().replace("\n", "").take(NAME_MAX)
                playerName = nm
                message = if (nm.isEmpty()) t("name.empty") else t("name.ok", nm)
                rebuildButtons()
            }

            override fun canceled() {}
        }, t("name.dialogTitle"), playerName, t("name.dialogHint", NAME_MAX))
    }

    private fun finishCreate() {
        if (playerName.isBlank()) {
            message = t("name.needFirst")
            return
        }
        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        if (playerId.isBlank()) playerId = SaveFile.newPlayerId()
        prefs.putString("name", playerName)
        prefs.putString("playerId", playerId)
        prefs.putInteger("hairStyle", hairStyle)
        prefs.putInteger("hairColor", hairColor)
        prefs.putInteger("clothColor", clothColor)
        prefs.flush()
        scene = "MAP"
        facingUp = false
        message = t("msg.mapHint", playerName)
        rebuildButtons()
        updateMusic()
    }

    // ==================== 地图 ====================

    private fun movePlayer(dx: Int, dy: Int) {
        if (dy != 0) facingUp = dy < 0
        val nx = px + dx
        val ny = py + dy
        if (ny !in mapRows.indices || nx !in mapRows[ny].indices) {
            shakeT = 0.14f
            return
        }
        val ch = mapRows[ny][nx]
        if (ch == '#' || ch == '~') {
            shakeT = 0.14f
            return
        }
        px = nx
        py = ny
        stepBob = 0.12f
        if (ch == 'H') {
            val need = party.filter { it.hp < it.hpMax }
            if (need.isEmpty()) {
                message = t("camp.full")
            } else {
                val cost = 30 * need.size
                totalSpend += cost
                need.forEach { it.hp = it.hpMax }
                message = t("camp.heal", playerName, cost)
                saveProgress()
                if (totalSpend >= budgetCap) triggerEnd(t("end.cardDeclined", playerName, totalSpend))
            }
        } else if (ch == '*' && Random.nextFloat() < 0.2f) {
            startBattle()
        }
    }

    // ==================== 战斗 ====================

    private fun startBattle() {
        val pool = cards.keys.toList()
        val fid = pool[Random.nextInt(pool.size)]
        val lv = if (fid == "claude") 8 else Random.nextInt(2, 6)
        foe = mkUnit(fid, lv)
        if (party.getOrNull(activeIdx)?.hp ?: 0 <= 0) {
            val alive = party.indexOfFirst { it.hp > 0 }
            if (alive >= 0) activeIdx = alive
        }
        scene = "BATTLE"
        battleMenu = "MAIN"
        introT = 1.6f
        message = t("battle.wild", name(foe!!))
        rebuildButtons()
        updateMusic()
    }

    private fun endIntro() {
        if (introT <= 0f) return
        introT = 0f
        val me = party.getOrNull(activeIdx) ?: return
        message = t("battle.go", playerName, name(me))
    }

    private fun typeMul(a: String, b: String): Float {
        return chart[a]?.get(b) ?: 1f
    }

    private fun calcDmg(src: Mon, tgt: Mon, sk: Skill): Int {
        if (sk.pw <= 0) return 0
        val mul = typeMul(src.def.type, tgt.def.type)
        val raw = (sk.pw * (src.atk.toFloat() / max(20, tgt.df)) * dmgFactor * mul)
        return max(4, raw.roundToInt())
    }

    private fun playerAttack(idx: Int) {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return
        val sk = me.def.skills.getOrNull(idx) ?: return

        if (sk.cost > 0) {
            totalSpend += sk.cost
            saveProgress()
            if (totalSpend >= budgetCap) {
                triggerEnd(t("end.cardDeclined", playerName, totalSpend))
                return
            }
        }

        val dmg = calcDmg(me, target, sk)
        target.hp = max(0, target.hp - dmg)
        message = t("battle.used", name(me), skillName(me.def, sk), dmg)

        if (target.hp <= 0) {
            message = t("battle.foeDown", name(target), playerName)
            leaveBattle()
            return
        }
        foeAttack()
    }

    private fun foeAttack() {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return
        val sk = target.def.skills[Random.nextInt(target.def.skills.size)]
        val dmg = calcDmg(target, me, sk)
        me.hp = max(0, me.hp - dmg)
        message = "$message\n" + t("battle.counter", name(target), skillName(target.def, sk), dmg)

        if (me.hp <= 0) {
            val nextAlive = party.indexOfFirst { it.hp > 0 }
            if (nextAlive >= 0) {
                activeIdx = nextAlive
                message = t("battle.meDown", name(me), playerName, name(party[activeIdx]))
            } else {
                triggerEnd(t("end.wipe", playerName, totalSpend))
            }
        }
    }

    private fun tryCatch(useMax: Boolean) {
        val target = foe ?: return
        val ballName = if (useMax) t("ball.max") else t("ball.free")
        if (useMax) {
            if (maxBalls <= 0) { message = t("ball.maxOut"); return }
            maxBalls--
            totalSpend += 200
            saveProgress()
            if (totalSpend >= budgetCap) {
                triggerEnd(t("end.maxBroke", playerName, totalSpend))
                return
            }
        } else {
            if (freeBalls <= 0) { message = t("ball.freeOut"); return }
            freeBalls--
        }
        val hpRatio = target.hp.toFloat() / max(1, target.hpMax)
        val p = if (useMax) (0.95f - hpRatio * 0.45f) else (0.18f - hpRatio * 0.14f)
        if (Random.nextFloat() < p) {
            party.add(target)
            message = t("catch.ok", playerName, name(target))
            leaveBattle()
        } else {
            message = t("catch.threw", playerName, ballName) + "\n" +
                (if (useMax) t("catch.almost", name(target)) else t("catch.freeFail"))
            foeAttack()
        }
    }

    private fun leaveBattle() {
        scene = "MAP"
        foe = null
        introT = 0f
        rebuildButtons()
        updateMusic()
    }

    private fun triggerEnd(msg: String) {
        scene = "END"
        message = msg
        saveProgress()
        rebuildButtons()
        updateMusic()
    }

    private fun saveProgress() {
        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        prefs.putInteger("ep", episode)
        prefs.putInteger("total", totalSpend)
        prefs.flush()
    }

    // ==================== 存档文件（需求 #18） ====================

    /** 地图上点「保存」：生成 .md 存档文件放进「下载/AI训练师」 */
    private fun saveToFile() {
        val pf = platform ?: return
        if (scene != "MAP") return
        if (playerId.isBlank()) playerId = SaveFile.newPlayerId()
        val d = SaveFile.Data(
            playerName = playerName,
            playerId = playerId,
            saveCode = SaveFile.newSaveCode(),
            savedAt = SaveFile.now(),
            version = pf.appVersion,
            episode = episode,
            totalSpend = totalSpend,
            hairStyle = hairStyle,
            hairColor = hairColor,
            clothColor = clothColor,
            px = px,
            py = py,
            party = party.map { SaveFile.Member(it.def.id, it.lv, it.hp, it.hpMax, it.atk, it.df) },
            activeIdx = activeIdx,
            freeBalls = freeBalls,
            maxBalls = maxBalls
        )
        val partyText = party.joinToString(if (I18n.lang == I18n.Lang.EN) ", " else "、") { "${name(it)} Lv${it.lv}" }
        pf.writeSave(SaveFile.fileName(d), SaveFile.toMarkdown(d, partyText)) { ok, msg ->
            val where = if (msg.startsWith("Android/")) t("save.whereOther") else t("save.whereDownloads")
            message = if (ok) t("save.ok", d.saveCode, where) else t("save.fail", msg)
        }
    }

    /** 点「读取」：弹出选文件窗口，选中存档就恢复进度 */
    private fun loadFromFile() {
        val pf = platform ?: return
        if (saveBusy) return
        saveBusy = true
        pf.pickSave { text, err ->
            saveBusy = false
            when {
                text != null -> when (val r = SaveFile.parse(text)) {
                    is SaveFile.Result.Ok -> applySave(r.data)
                    is SaveFile.Result.Bad -> {
                        pf.logError("读取存档", null, r.reason)
                        message = t("load.fail", r.reason)
                    }
                }
                err != null -> message = t("load.fail", err)
            }
        }
    }

    private fun applySave(d: SaveFile.Data) {
        val members = d.party.mapNotNull { m ->
            val def = cards[m.id] ?: return@mapNotNull null
            val hpMax = m.hpMax.coerceIn(1, 99999)
            Mon(
                def = def,
                lv = m.lv.coerceIn(1, 999),
                hp = m.hp.coerceIn(0, hpMax),
                hpMax = hpMax,
                atk = m.atk.coerceIn(1, 99999),
                df = m.df.coerceIn(1, 99999)
            )
        }
        if (members.isEmpty()) {
            message = t("load.fail", t("load.emptyParty"))
            return
        }
        playerName = d.playerName.trim().take(NAME_MAX).ifBlank { t("player.default") }
        playerId = d.playerId.ifBlank { playerId.ifBlank { SaveFile.newPlayerId() } }
        episode = max(1, d.episode)
        totalSpend = max(0, d.totalSpend)
        hairStyle = d.hairStyle.mod(PlayerLook.HAIR_STYLES.size)
        hairColor = d.hairColor.mod(PlayerLook.HAIR_COLORS.size)
        clothColor = d.clothColor.mod(PlayerLook.CLOTH_COLORS.size)
        party.clear()
        party.addAll(members)
        activeIdx = d.activeIdx.coerceIn(0, party.size - 1)
        freeBalls = max(0, d.freeBalls)
        maxBalls = max(0, d.maxBalls)
        val tile = mapRows.getOrNull(d.py)?.getOrNull(d.px)
        if (tile != null && tile != '#' && tile != '~') {
            px = d.px; py = d.py
        } else {
            px = 7; py = 9
        }
        foe = null
        introT = 0f
        facingUp = false
        rebuildPlayerLook()

        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        prefs.putString("name", playerName)
        prefs.putString("playerId", playerId)
        prefs.putInteger("hairStyle", hairStyle)
        prefs.putInteger("hairColor", hairColor)
        prefs.putInteger("clothColor", clothColor)
        prefs.flush()
        saveProgress()

        scene = "MAP"
        message = t("load.ok", playerName, episode, d.saveCode)
        rebuildButtons()
        updateMusic()
    }

    // ==================== 按钮 ====================

    private fun rebuildButtons() {
        buttons.clear()
        // 右上角：音乐开关
        buttons.add(Btn(Rectangle(234f, 456f, 30f, 20f), if (musicOn) "♪" else "×", 0) {
            musicOn = !musicOn
            Gdx.app.getPreferences("ai_trainer_save").putBoolean("music", musicOn).flush()
            updateMusic()
            rebuildButtons()
        })
        // 音乐左边：语言（简 → 繁 → EN 轮流切换，记住选择）
        buttons.add(Btn(Rectangle(198f, 456f, 32f, 20f), I18n.lang.short, 0) { switchLang() })
        // 左上角：导出报错日志（存到手机「下载/AI训练师」并打开分享）
        if (platform != null) {
            buttons.add(Btn(Rectangle(6f, 456f, 34f, 20f), t("btn.log"), 0) { platform.exportLog() })
        }
        when (scene) {
            "CREATE" -> {
                buttons.add(Btn(Rectangle(16f, 154f, 238f, 32f), "", 1) { askName() })
                fun row(y: Float, prev: () -> Unit, next: () -> Unit) {
                    buttons.add(Btn(Rectangle(78f, y, 36f, 28f), "◀", 0) { prev(); rebuildPlayerLook() })
                    buttons.add(Btn(Rectangle(218f, y, 36f, 28f), "▶", 0) { next(); rebuildPlayerLook() })
                }
                val ns = PlayerLook.HAIR_STYLES.size
                val nh = PlayerLook.HAIR_COLORS.size
                val nc = PlayerLook.CLOTH_COLORS.size
                row(118f, { hairStyle = (hairStyle + ns - 1) % ns }, { hairStyle = (hairStyle + 1) % ns })
                row(84f, { hairColor = (hairColor + nh - 1) % nh }, { hairColor = (hairColor + 1) % nh })
                row(50f, { clothColor = (clothColor + nc - 1) % nc }, { clothColor = (clothColor + 1) % nc })
                buttons.add(Btn(Rectangle(75f, 8f, 120f, 32f), t("btn.ok"), 2) { finishCreate() })
                // 换手机或重装后：直接读存档，不用重新建角色
                if (platform != null) buttons.add(Btn(Rectangle(8f, 8f, 62f, 32f), t("btn.loadSave"), 0) { loadFromFile() })
            }
            "MAP" -> {
                buttons.add(Btn(Rectangle(111f, 106f, 48f, 34f), "▲", 0) { movePlayer(0, -1) })
                buttons.add(Btn(Rectangle(57f, 70f, 48f, 34f), "◀", 0) { movePlayer(-1, 0) })
                buttons.add(Btn(Rectangle(165f, 70f, 48f, 34f), "▶", 0) { movePlayer(1, 0) })
                buttons.add(Btn(Rectangle(111f, 34f, 48f, 34f), "▼", 0) { movePlayer(0, 1) })
                // 左下角：保存 / 读取 存档文件
                if (platform != null) {
                    buttons.add(Btn(Rectangle(6f, 106f, 46f, 30f), t("btn.save"), 0) { saveToFile() })
                    buttons.add(Btn(Rectangle(6f, 70f, 46f, 30f), t("btn.load"), 0) { loadFromFile() })
                }
            }
            "BATTLE" -> {
                if (battleMenu == "MAIN") {
                    buttons.add(Btn(Rectangle(16f, 104f, 116f, 36f), t("btn.fight")) { endIntro(); battleMenu = "FIGHT"; rebuildButtons() })
                    buttons.add(Btn(Rectangle(138f, 104f, 116f, 36f), t("btn.bag")) { endIntro(); battleMenu = "BAG"; rebuildButtons() })
                    buttons.add(Btn(Rectangle(16f, 62f, 116f, 36f), t("btn.switch")) {
                        endIntro()
                        val old = party[activeIdx]
                        for (k in 1 until party.size) {
                            val nxt = (activeIdx + k) % party.size
                            if (party[nxt].hp > 0) { activeIdx = nxt; break }
                        }
                        message = if (party[activeIdx] === old) t("switch.none")
                        else t("switch.ok", playerName, name(old), name(party[activeIdx]))
                    })
                    buttons.add(Btn(Rectangle(138f, 62f, 116f, 36f), t("btn.run")) {
                        message = t("run.ok", playerName)
                        leaveBattle()
                    })
                } else if (battleMenu == "FIGHT") {
                    val me = party.getOrNull(activeIdx)
                    val sks = me?.def?.skills ?: emptyList()
                    for (i in 0 until min(4, sks.size)) {
                        val col = i % 2
                        val row = i / 2
                        val sk = sks[i]
                        val skn = skillName(me!!.def, sk)
                        val lbl = if (sk.cost > 0) "$skn $${sk.cost}" else skn
                        buttons.add(Btn(Rectangle(16f + col * 122f, 104f - row * 42f, 116f, 36f), lbl) {
                            battleMenu = "MAIN"
                            playerAttack(i)
                            if (scene == "BATTLE") rebuildButtons()
                        })
                    }
                    buttons.add(Btn(Rectangle(16f, 24f, 238f, 30f), t("btn.back")) { battleMenu = "MAIN"; rebuildButtons() })
                } else if (battleMenu == "BAG") {
                    buttons.add(Btn(Rectangle(16f, 104f, 116f, 36f), t("btn.freeBall", freeBalls)) {
                        battleMenu = "MAIN"; tryCatch(false); if (scene == "BATTLE") rebuildButtons()
                    })
                    buttons.add(Btn(Rectangle(138f, 104f, 116f, 36f), t("btn.maxBall", maxBalls)) {
                        battleMenu = "MAIN"; tryCatch(true); if (scene == "BATTLE") rebuildButtons()
                    })
                    buttons.add(Btn(Rectangle(16f, 62f, 238f, 36f), t("btn.back")) { battleMenu = "MAIN"; rebuildButtons() })
                }
            }
            "END" -> {
                buttons.add(Btn(Rectangle(65f, 100f, 140f, 38f), t("btn.again"), 2) {
                    episode++
                    totalSpend = 0
                    resetParty()
                    px = 7; py = 9
                    scene = "MAP"
                    message = t("again.start", episode, playerName)
                    saveProgress()
                    rebuildButtons()
                    updateMusic()
                })
                if (platform != null) buttons.add(Btn(Rectangle(65f, 56f, 140f, 32f), t("btn.loadSave"), 0) { loadFromFile() })
            }
        }
    }

    // ==================== 画面 ====================

    override fun render() {
        val dt = min(Gdx.graphics.deltaTime, 0.1f)
        animT += dt
        if (shakeT > 0f) shakeT = max(0f, shakeT - dt)
        if (stepBob > 0f) stepBob = max(0f, stepBob - dt)
        if (introT > 0f) {
            introT -= dt
            if (introT <= 0f) { introT = 0.001f; endIntro() }
        }

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        viewport.apply()
        shapes.projectionMatrix = cam.combined
        batch.projectionMatrix = cam.combined

        drawBackdrop()
        when (scene) {
            "CREATE" -> renderCreate()
            "MAP" -> renderMap()
            "BATTLE" -> renderBattle()
            else -> renderEnd()
        }
        drawButtons()
    }

    /** 星空底 + 标题 + 像素边框 + 累计消费（每个画面共用） */
    private fun drawBackdrop() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // 上深下浅的紫色底
        for (i in 0 until 12) {
            val t = i / 11f
            shapes.setColor(cBg.r + 0.06f * t, cBg.g + 0.03f * t, cBg.b + 0.08f * t, 1f)
            shapes.rect(0f, VH - (i + 1) * VH / 12f, VW, VH / 12f + 1f)
        }
        stars.forEach { (x, y, b) ->
            val tw = 0.25f + 0.5f * b + 0.2f * sin(animT * 2f + x)
            shapes.setColor(1f, 1f, 1f, tw.coerceIn(0.1f, 0.9f))
            shapes.rect(x, y, 1f, 1f)
        }
        // 像素边框（深灰外框 + 浅灰内沿）
        shapes.color = cBezel
        shapes.rect(SX - 6f, SY - 6f, SW + 12f, SH + 12f)
        shapes.color = cBezelHi
        shapes.rect(SX - 2f, SY - 2f, SW + 4f, SH + 4f)
        shapes.color = Color.BLACK
        shapes.rect(SX, SY, SW, SH)
        // 集数小牌
        if (scene != "CREATE") {
            shapes.color = cOrange
            shapes.rect(108f, 420f, 54f, 14f)
        }
        shapes.end()

        batch.begin()
        val title = if (scene == "CREATE") t("create.title") else t("app.title")
        drawShadowText(fontBig, title, 0f, 474f, VW, cGold)
        val sub = if (scene == "CREATE") t("create.sub") else t("map.sub", playerName)
        drawShadowText(font, sub, 0f, 446f, VW, Color.WHITE)
        if (scene != "CREATE") {
            font.color = Color.WHITE
            font.draw(batch, t("ep.badge", episode), 108f, 432f, 54f, Align.center, false)
        }
        if (scene == "MAP" || scene == "BATTLE" || scene == "END") {
            font.color = Color.LIGHT_GRAY
            font.draw(batch, t("spend.label"), 0f, 190f, VW, Align.center, false)
            val over = totalSpend >= budgetCap * 0.75f
            drawShadowText(fontBig, "$$totalSpend", 0f, 176f, VW, if (over) Color.valueOf("ff5a4a") else cGold)
            font.color = cGrey
            font.draw(batch, t("disclaimer"), 0f, 16f, VW, Align.center, false)
        }
        font.color = Color.WHITE
        batch.end()
    }

    private fun drawShadowText(f: BitmapFont, s: String, x: Float, y: Float, w: Float, c: Color) {
        f.color = cGoldShadow
        f.draw(batch, s, x + 1f, y - 1f, w, Align.center, false)
        f.color = c
        f.draw(batch, s, x, y, w, Align.center, false)
        f.color = Color.WHITE
    }

    /** 视频里的对话框：橙色边、青色底、白字 */
    private fun drawDialog(text: String) {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = cOrange
        shapes.rect(DX, DY, DW, DH)
        shapes.color = cTeal
        shapes.rect(DX + 3f, DY + 3f, DW - 6f, DH - 6f)
        shapes.color = cTealHi
        shapes.rect(DX + 3f, DY + DH - 5f, DW - 6f, 2f)
        shapes.end()
        batch.begin()
        font.color = Color.valueOf("2a3a3a")
        font.draw(batch, text, DX + 9f, DY + DH - 7f, DW - 16f, Align.left, true)
        font.color = Color.WHITE
        font.draw(batch, text, DX + 8f, DY + DH - 6f, DW - 16f, Align.left, true)
        batch.end()
    }

    /** 浅蓝色横条纹天空（视频战斗画面的底） */
    private fun drawSky(x: Float, y: Float, w: Float, h: Float) {
        val bands = 10
        for (i in 0 until bands) {
            val t = i / (bands - 1f)
            shapes.setColor(0.70f + 0.24f * t, 0.86f + 0.10f * t, 0.96f + 0.03f * t, 1f)
            shapes.rect(x, y + h - (i + 1) * h / bands, w, h / bands + 1f)
        }
        shapes.setColor(1f, 1f, 1f, 0.35f)
        var yy = y + 6f
        while (yy < y + h) { shapes.rect(x, yy, w, 1f); yy += 9f }
    }

    private fun drawPlatform(cx: Float, cy: Float, w: Float, h: Float) {
        shapes.setColor(0.55f, 0.75f, 0.88f, 1f)
        shapes.ellipse(cx - w / 2f, cy - h / 2f - 2f, w, h)
        shapes.setColor(0.84f, 0.93f, 0.98f, 1f)
        shapes.ellipse(cx - w / 2f + 4f, cy - h / 2f + 1f, w - 8f, h - 4f)
    }

    private fun renderCreate() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawSky(SX, SY, SW, SH)
        drawPlatform(110f, 290f, 120f, 22f)
        drawPlatform(206f, 300f, 64f, 14f)
        // 名字框 + 三行选择的底
        shapes.color = cOrange
        shapes.rect(16f, 154f, 238f, 32f)
        shapes.color = cTeal
        shapes.rect(19f, 157f, 232f, 26f)
        listOf(118f, 84f, 50f).forEach { y ->
            shapes.setColor(0.16f, 0.12f, 0.26f, 1f)
            shapes.rect(16f, y, 238f, 28f)
        }
        // 颜色小方块
        shapes.color = Color.valueOf(PlayerLook.HAIR_COLORS[hairColor].second)
        shapes.rect(140f, 91f, 14f, 14f)
        shapes.color = Color.valueOf(PlayerLook.CLOTH_COLORS[clothColor].second)
        shapes.rect(140f, 57f, 14f, 14f)
        shapes.end()

        batch.begin()
        val bob = if ((animT * 2f).toInt() % 2 == 0) 0f else 1f
        playerFront?.let { batch.draw(it, 110f - it.width * 3f, 284f + bob * 2f, it.width * 6f, it.height * 6f) }
        playerBack?.let { batch.draw(it, 206f - it.width * 1.5f, 296f, it.width * 3f, it.height * 3f) }
        font.color = Color.valueOf("3a4a6a")
        font.draw(batch, t("create.back"), 184f, 368f, 44f, Align.center, false)

        font.color = Color.WHITE
        val nameShown = if (playerName.isBlank()) t("create.tapName") else t("create.name", playerName)
        font.draw(batch, nameShown, 16f, 176f, 238f, Align.center, false)
        font.color = cGold
        font.draw(batch, t("create.hairStyle"), 24f, 138f)
        font.draw(batch, t("create.hairColor"), 24f, 104f)
        font.draw(batch, t("create.cloth"), 24f, 70f)
        font.color = Color.WHITE
        font.draw(batch, t("hairStyle.$hairStyle"), 114f, 138f, 104f, Align.center, false)
        font.draw(batch, t("hairColor.$hairColor"), 160f, 104f)
        font.draw(batch, t("clothColor.$clothColor"), 160f, 70f)
        batch.end()

        drawDialog(message)
    }

    private fun renderMap() {
        val rowsVisible = 10
        val camTop = (py - rowsVisible / 2).coerceIn(0, mapRows.size - rowsVisible)
        val mapW = mapRows[0].length * TILE
        val shake = if (shakeT > 0f) (Random.nextFloat() - 0.5f) * 3f else 0f
        val ox = SX + (SW - mapW) / 2f + shake
        val topY = SY + SH // 屏幕顶边
        fun tileY(row: Int) = topY - (row - camTop + 1) * TILE

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // 两侧空白用树林色填满
        shapes.setColor(0.14f, 0.32f, 0.16f, 1f)
        shapes.rect(SX, SY, SW, SH)
        for (row in camTop until camTop + rowsVisible) {
            for (x in mapRows[row].indices) {
                drawTile(mapRows[row][x], ox + x * TILE, tileY(row), x, row)
            }
        }
        shapes.end()

        batch.begin()
        val spr = if (facingUp) playerBack else playerFront
        val bob = if (stepBob > 0f) 1f else 0f
        if (spr != null) batch.draw(spr, ox + px * TILE + 1f, tileY(py) + 1f + bob, spr.width.toFloat(), spr.height.toFloat())
        batch.end()

        drawDialog(message)
    }

    /** 一格地图（16×16），用小色块拼出 GBA 那种草地/小路/树/水 */
    private fun drawTile(ch: Char, x: Float, y: Float, gx: Int, gy: Int) {
        val seed = (gx * 7 + gy * 13) % 5
        when (ch) {
            '#' -> {
                shapes.setColor(0.14f, 0.32f, 0.16f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.22f, 0.48f, 0.22f, 1f); shapes.rect(x + 2f, y + 4f, 12f, 10f)
                shapes.setColor(0.32f, 0.60f, 0.28f, 1f); shapes.rect(x + 4f, y + 9f, 6f, 4f)
                shapes.setColor(0.40f, 0.26f, 0.16f, 1f); shapes.rect(x + 7f, y + 1f, 2f, 3f)
            }
            '~' -> {
                shapes.setColor(0.29f, 0.62f, 0.88f, 1f); shapes.rect(x, y, TILE, TILE)
                val w = ((animT * 4f).toInt() + gx) % 3
                shapes.setColor(0.62f, 0.85f, 0.97f, 1f)
                shapes.rect(x + 2f + w * 2f, y + 10f, 6f, 1f)
                shapes.rect(x + 8f - w * 2f, y + 4f, 5f, 1f)
            }
            '=' -> {
                shapes.setColor(0.88f, 0.79f, 0.56f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.78f, 0.68f, 0.45f, 1f)
                shapes.rect(x + 3f + seed, y + 4f, 2f, 1f)
                shapes.rect(x + 10f - seed, y + 11f, 2f, 1f)
            }
            '*' -> {
                shapes.setColor(0.36f, 0.66f, 0.24f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.22f, 0.50f, 0.16f, 1f)
                for (k in 0..1) {
                    val bx = x + 2f + k * 7f
                    val by = y + 2f + k * 6f
                    shapes.rect(bx, by, 1f, 4f); shapes.rect(bx + 2f, by + 1f, 1f, 5f); shapes.rect(bx + 4f, by, 1f, 4f)
                }
                shapes.setColor(0.55f, 0.82f, 0.36f, 1f)
                shapes.rect(x + 4f, y + 7f, 1f, 1f); shapes.rect(x + 11f, y + 13f, 1f, 1f)
            }
            'H' -> {
                // 营地小帐篷
                shapes.setColor(0.55f, 0.78f, 0.35f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.82f, 0.25f, 0.22f, 1f)
                for (k in 0 until 6) shapes.rect(x + 2f + k, y + 2f + k * 2f, 12f - k * 2f, 2f)
                shapes.setColor(0.98f, 0.92f, 0.80f, 1f); shapes.rect(x + 7f, y + 2f, 2f, 5f)
            }
            else -> {
                shapes.setColor(0.55f, 0.78f, 0.35f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.47f, 0.70f, 0.29f, 1f)
                if (seed == 0) { shapes.rect(x + 3f, y + 5f, 1f, 2f); shapes.rect(x + 5f, y + 5f, 1f, 2f) }
                if (seed == 3) { shapes.rect(x + 10f, y + 10f, 1f, 2f); shapes.rect(x + 12f, y + 10f, 1f, 2f) }
            }
        }
    }

    private fun renderBattle() {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return
        val inIntro = introT > 0f

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawSky(SX, SY, SW, SH)
        drawPlatform(196f, 334f, 100f, 20f)
        drawPlatform(78f, 264f, 120f, 22f)
        // 敌方信息框（左上）
        infoBox(20f, 378f, 118f, 30f)
        hpBar(30f, 384f, 98f, target.hp.toFloat() / max(1, target.hpMax))
        // 我方信息框（右下）
        if (!inIntro) {
            infoBox(140f, 260f, 112f, 44f)
            hpBar(148f, 280f, 96f, me.hp.toFloat() / max(1, me.hpMax))
        }
        shapes.end()

        batch.begin()
        val bob = sin(animT * 4f) * 1.5f
        val fSpr = sprites[target.def.art] ?: sprites[target.def.id]
        if (fSpr != null) batch.draw(fSpr, 158f, 330f + bob, 76f, 76f)
        if (inIntro) {
            // 训练师背影（玩家本人），快结束时往左退场
            val slide = if (introT < 0.4f) (0.4f - introT) / 0.4f * 90f else 0f
            playerBack?.let { batch.draw(it, 50f - slide, 254f, it.width * 4f, it.height * 4f) }
        } else {
            val aSpr = sprites[me.def.art] ?: sprites[me.def.id]
            if (aSpr != null) batch.draw(aSpr, 30f, 256f - bob, 92f, 92f)
        }
        font.color = cInk
        font.draw(batch, "${name(target)}  Lv${target.lv}", 26f, 404f)
        if (!inIntro) {
            font.draw(batch, "${name(me)}  Lv${me.lv}", 146f, 300f)
            font.draw(batch, "${me.hp}/${me.hpMax}", 146f, 276f, 100f, Align.right, false)
        }
        font.color = Color.WHITE
        batch.end()

        drawDialog(message)
    }

    private fun infoBox(x: Float, y: Float, w: Float, h: Float) {
        shapes.color = cInk
        shapes.rect(x, y, w, h)
        shapes.color = cCream
        shapes.rect(x + 2f, y + 2f, w - 4f, h - 4f)
    }

    private fun hpBar(x: Float, y: Float, w: Float, ratio: Float) {
        val r = ratio.coerceIn(0f, 1f)
        shapes.color = cInk
        shapes.rect(x, y, w, 5f)
        shapes.color = when {
            r > 0.5f -> Color.valueOf("48c860")
            r > 0.2f -> Color.valueOf("f0c040")
            else -> Color.valueOf("e85040")
        }
        shapes.rect(x + 1f, y + 1f, (w - 2f) * r, 3f)
    }

    private fun renderEnd() {
        // 黑底"下集预告"式画面
        batch.begin()
        drawShadowText(fontBig, t("end.title"), SX, SY + SH - 40f, SW, cGold)
        font.color = Color.WHITE
        font.draw(batch, message, SX + 16f, SY + SH - 90f, SW - 32f, Align.center, true)
        batch.end()
    }

    private fun drawButtons() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        buttons.forEach { b ->
            val r = b.rect
            if (scene == "CREATE" && r.y == 154f) return@forEach // 名字框自己画过了
            when (b.style) {
                0 -> {
                    shapes.setColor(0.12f, 0.09f, 0.20f, 1f); shapes.rect(r.x, r.y, r.width, r.height)
                    shapes.setColor(0.27f, 0.22f, 0.40f, 1f); shapes.rect(r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f)
                }
                2 -> {
                    shapes.color = cGoldShadow; shapes.rect(r.x, r.y, r.width, r.height)
                    shapes.color = cOrange; shapes.rect(r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f)
                }
                else -> {
                    shapes.color = cInk; shapes.rect(r.x, r.y, r.width, r.height)
                    shapes.color = cCream; shapes.rect(r.x + 2f, r.y + 2f, r.width - 4f, r.height - 4f)
                }
            }
        }
        shapes.end()
        batch.begin()
        buttons.forEach { b ->
            if (b.label.isEmpty()) return@forEach
            val r = b.rect
            font.color = if (b.style == 1) cInk else Color.WHITE
            layout.setText(font, b.label)
            font.draw(batch, b.label, r.x, r.y + (r.height + layout.height) / 2f, r.width, Align.center, false)
        }
        font.color = Color.WHITE
        batch.end()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun dispose() {
        batch.dispose()
        shapes.dispose()
        font.dispose()
        fontBig.dispose()
        fontGen.dispose()
        sprites.values.forEach { it.dispose() }
        playerFront?.dispose()
        playerBack?.dispose()
        bgmMap?.dispose()
        bgmBattle?.dispose()
    }
}
