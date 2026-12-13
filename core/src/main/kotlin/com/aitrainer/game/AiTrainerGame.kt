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
import com.badlogic.gdx.utils.viewport.ExtendViewport
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.cos
import kotlin.math.abs
import kotlin.random.Random

/**
 * 安卓版主程序。
 * 画面布局照参考视频：上面金色大标题 + 副标题 + 集数小牌，中间一块像素边框"游戏屏"
 * （屏里下方是青底橙边的对话框），屏下面是"累计消费"大字，最底下一行小字。
 */
class AiTrainerGame(private val platform: GamePlatform? = null, private val battleRandom: Random = Random.Default) : ApplicationAdapter() {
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
    data class Btn(val rect: Rectangle, val label: String, val style: Int = 1, val hold: Pair<Int, Int>? = null, val onClick: () -> Unit)

    // ---------- 配色（取自参考视频） ----------
    private lateinit var hud: Hud
    private var lastAlly: Mon? = null
    private var lastFoe: Mon? = null
    private var allyTrail = 0f
    private var foeTrail = 0f
    private val cGold = Color.valueOf("f5c542")
    private val cGoldShadow = Color.valueOf("141832")
    private val cOrange = Color.valueOf("e0603a")
    private val cTeal = Color.valueOf("5f9c9c")
    private val cTealHi = Color.valueOf("7fb8b4")
    private val cCream = Color.valueOf("f8f0d8")
    private val cInk = Color.valueOf("3a3448")


    private lateinit var cam: OrthographicCamera
    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var fontGen: FreeTypeFontGenerator
    private lateinit var font: BitmapFont
    private lateinit var fontBig: BitmapFont
    private val layout = GlyphLayout()

    private val cards = mutableMapOf<String, CardDef>()
    private val chart = mutableMapOf<String, Map<String, Float>>()
    private val sprites = mutableMapOf<String, Texture>()
    private val budgetCap = 1_200_000 // Each episode allows reaching the $1M personal gate.
    private var dmgFactor = 0.8f

    private var scene = "CREATE" // CREATE, MAP, BATTLE, END
    private var totalSpend = 0
    private var fraction = 0L
    private lateinit var market: Market
    private var cast: SkillFx? = null
    private var premiere = true
    private var moment: MarketMoment? = null
    private var pendingSkill = 0
    private var archive: List<MarketMoment> = emptyList()
    private var page = 0
    private var preview = false
    private var previewIndex = 0
    private var previewSkill = 0
    private var previewRank = 11
    private var bookPage = 0
    private var soft = true
    private var rig = true
    private lateinit var stage: Stage
    private val city=City()
    private var pad=0f
    private var fromX=0
    private var fromY=0
    private var heading=17f
    private var shownHeading=17f
    private val stepDuration=.185f
    private val topPad get() = min(pad,34f)
    private val mapOpen get() = scene=="MAP" && !storyBusy() && !preview && !premiere &&
        guide==null && archive.isEmpty() && !settings
    private var orbitPointer = -1
    private var orbitX = 0f
    private var orbitAngle = 0f
    private lateinit var trainer: BattleRig.Look
    private val rivalLook = BattleRig.Look(0xF3B055,0xD0413A,0xFFCF82,"cap",0)
    internal val hasDepth get() = stage.ready
    private val puppets by lazy { BattleRig(shapes) }
    private var savedEffort = 1
    private var focused = false
    private var guarded = false
    private var exposed = false
    private var lastMove = ""
    private var receipt = ""
    private fun bill() = Market.money(totalSpend * Market.USD + fraction)
    private val previewIds by lazy { market.profiles.filterValues { it.skills.isNotEmpty() }.keys.sortedBy { if (it == "gpt") "" else it } }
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
    private var rivalAvatar: PlayerLook.Avatar? = null
    private var playerFront: PlayerLook.Avatar? = null
    private var playerBack: PlayerLook.Avatar? = null
    private var facingUp = false
    private var stepBob = 0f

    // 战斗开场：先看到训练师背影，再放出 AI 娘
    private var introT = 0f

    private val party = mutableListOf<Mon>()
    private val bench = mutableListOf<Mon>()   // 候补：队伍满 6 个后新加入的伙伴先放这里（地图右下角「队伍」换人）
    private var teamView = false               // 正在看「队伍」画面
    private var teamSel = -1                   // 队伍画面里选中的出战队员
    private var teamPage = 0                   // 候补翻页（一页 6 个）
    private var sideFight = false              // 正在打路边切磋（不是主线）
    private var activeIdx = 0
    private var foe: Mon? = null

    // ---------- 剧情版（2026-12-11 从网页版搬过来，见 Story.kt） ----------
    private var px = Story.START_X
    private var py = Story.START_Y
    private var questIdx = 0           // 主线进行到第几段（0 = 去协会报到）
    private var teamLv = Story.START_LV // 队伍等级：每过一段主线全队 +2
    private var starter = ""           // 开局选的搭档
    private var drinks = Story.DRINKS  // 能量饮料（战斗里回血，每过一段主线补满）
    private var lastRegion = ""
    private var stepsSinceSave = 0
    private var heldDir: Pair<Int, Int>? = null // 方向键按住不放：一直走
    private var heldT = 0f
    private var heldPointer = -1

    /** 剧本：一段主线 = 一串对话 / 选择 / 战斗，按顺序走 */
    private sealed class Step {
        class Talk(val who: () -> String, val art: String?, val text: () -> String) : Step()
        class Choose(val who: () -> String, val art: String?, val text: () -> String, val options: List<() -> String>, val pick: (Int) -> Unit) : Step()
        class Fight(val foe: String, val lv: Int, val boss: Story.Boss? = null, val side: Boolean = false, val event: String? = null, val intro: () -> String) : Step()
        class Do(val fn: () -> Unit) : Step()
    }
    private val script = ArrayDeque<Step>()
    private var sceneCard: Story.Quest? = null   // 走到楼门口：先弹场景卡（进去 / 先不去）
    private var boss: Story.Boss? = null          // 正在打的大新闻 Boss（null = 普通剧情战）
    private var bossBack = false                  // 「卷土重来」型 Boss 已经回来过一次
    private var turn = 0
    private var battleRegion = "plaza"
    private val bgs = mutableMapOf<String, Texture>()
    private val hdTex = mutableMapOf<String, Texture?>() // 高清立绘（art/hd_android，用到才读）
    private var talk: Step.Talk? = null
    private var choice: Step.Choose? = null
    private var questRunning = false

    private var shakeT = 0f
    private var animT = 0f

    // ---------- 背景音乐（自己合成的电子风，无版权问题） ----------
    private var theme: Music? = null
    private var musicOn = true

    private val touchVec = Vector3()
    private val buttons = mutableListOf<Btn>()
    internal fun availableControls(): List<Btn> =
        if ((cast != null && !preview) || path.isNotEmpty()) emptyList() else buttons.toList()
    private val stars = List(70) { Triple(Random.nextFloat() * VW, Random.nextFloat() * VH, Random.nextFloat()) }

    override fun create() {
        cam = OrthographicCamera()
        viewport = ExtendViewport(VW, VH, cam)
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        stage = Stage(cam)

        market = Market(Gdx.files.internal("content/market.json").readString("UTF-8"))
        loadCards()
        I18n.load({ path -> if (Gdx.files.internal(path).exists()) Gdx.files.internal(path).readString("UTF-8") else null }) { where, e ->
            platform?.logError(where, e)
        }
        addPeopleCards()
        for (b in Wild.all) {
            cards[b.id] = CardDef(b.id, b.id, b.type, b.id, 240 + b.strength * 100,
                60 + b.strength * 15, 55 + b.strength * 10, 50,
                listOf(Skill("pulse", b.id, 36 + b.strength * 6, 0, 1f, null, null, ""),
                    Skill("surge", b.id, 55 + b.strength * 8, 0, 1f, null, null, "")))
        }
        loadFonts()
        hud = Hud(shapes, batch)
        loadSprites()
        loadMusic()
        loadCues()

        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        episode = prefs.getInteger("ep", 1)
        totalSpend = prefs.getInteger("total", 0)
        fraction = prefs.getLong("fraction", 0L)
        market.restore(prefs.getString("ledger", ""))
        field.restore(prefs.getString("field", ""))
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
        effectsOn = prefs.getBoolean("effects",musicOn)
        musicVolume = prefs.getFloat("musicVolume",.45f).coerceIn(0f,1f)
        effectsVolume = prefs.getFloat("effectsVolume",.7f).coerceIn(0f,1f)
        soft = prefs.getBoolean("soft",true)
        rig = prefs.getBoolean("rig",true)
        fast = prefs.getBoolean("speed",false)
        // 语言：玩家选过就用选的，没选过跟手机系统语言
        I18n.set(I18n.Lang.fromCode(prefs.getString("lang", "")) ?: I18n.fromSystem())
        rivalAvatar = PlayerLook.build(0, 2, 1, back = false)
        rebuildPlayerLook()

        loadProgress()
        if (playerName.isBlank()) {
            scene = "CREATE"
            message = t("msg.welcomeNew")
        } else if (totalSpend >= budgetCap) {
            scene = "END"
            message = t("end.cardDeclined", playerName, bill())
        } else {
            scene = "MAP"
            message = t("msg.mapHint", playerName)
        }
        rebuildButtons()
        updateMusic()

        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (cast != null && !preview) return true
                if (path.isNotEmpty()) {
                    path.clear()
                    message = t("guide.stop")
                    return true
                }
                touchVec.set(screenX.toFloat(), screenY.toFloat(), 0f)
                viewport.unproject(touchVec)
                if (!settings && !preview && rig && stage.ready && inspectId!=null &&
                    touchVec.y in 280f..443f && orbitPointer<0) {
                    orbitX=touchVec.x
                    orbitPointer=pointer
                    return true
                }
                if (settings && touchVec.x in 18f..252f &&
                    (touchVec.y in 310f..350f || touchVec.y in 219f..259f)) {
                    dragPointer = pointer
                    dragMusic = touchVec.y > 300f
                    slide(touchVec.x)
                    return true
                }
                for (b in availableControls()) {
                    if (b.rect.contains(touchVec.x, touchVec.y)) {
                        if (b.hold != null) {
                            // 方向键：按下先走一格，按住不放每 0.16 秒再走一格
                            heldDir = b.hold
                            heldPointer = pointer
                            heldT = 0.28f
                        }
                        b.onClick()
                        if (b.hold == null) cue("tap",.22f)
                        return true
                    }
                }
                if(mapOpen && touchVec.x in 0f..VW && touchVec.y in (101f-topPad)..(393f+topPad)) {
                    navigate(touchVec.x,touchVec.y)
                    return true
                }
                return false
            }

            override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
                if(pointer==orbitPointer) {
                    touchVec.set(screenX.toFloat(),screenY.toFloat(),0f)
                    viewport.unproject(touchVec)
                    orbitAngle=(orbitAngle+(touchVec.x-orbitX)*1.5f)%360f
                    orbitX=touchVec.x
                    return true
                }
                if (!settings || dragPointer != pointer) return false
                touchVec.set(screenX.toFloat(),screenY.toFloat(),0f)
                viewport.unproject(touchVec)
                slide(touchVec.x)
                return true
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (pointer == orbitPointer) { orbitPointer=-1; return true }
                if (pointer == dragPointer) {
                    dragPointer = -1
                    saveMix()
                    if (!dragMusic) cue("tap")
                    return true
                }
                if (pointer == heldPointer) { heldDir = null; heldPointer = -1 }
                return false
            }

            override fun keyDown(keycode: Int): Boolean {
                if (settings || premiere || guide != null || teamView || archive.isNotEmpty() || preview || scene != "MAP") return false
                path.clear()
                if (talk != null && (keycode == Input.Keys.SPACE || keycode == Input.Keys.ENTER)) { nextStep(); return true }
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

    private val field = Wild.Field()
    private val domestic = mutableSetOf<String>()
    private fun supports() = party.filter { it.hp > 0 && it.def.id in Support.ids }.map { it.def.id }.toSet()
    private fun rankOf(id: String) = if (id in Support.ids) min(11, Support.rank(teamLv) + field.wins / 3) else market.tier(id)
    private fun battleQuote(id: String, sk: String) =
        market.quote(id, sk, rankOf(id), optimize = "ollama" in supports())

    private fun loadCards() {
        val raw = Gdx.files.internal("content/cards.json").readString("UTF-8")
        val root = JsonReader().parse(raw)

        val rules = root.get("rules")
        if (rules != null) {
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
            if (item.getString("faction", "") in listOf("bigco", "newco") || id in listOf("moss", "ascend")) domestic.add(id)
            skList.add(Skill("signature", "", 92, 0, 1f, null, null, ""))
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
        val keys = setOf("claude", "deepseek", "gemini", "gpt", "kimi", "qianwen", "doubao", "grok", "glm", "minimax",
            "jensen", "altman", "musk", "liang")
        keys.forEach { k ->
            val path = "art/sprites/$k.png"
            if (Gdx.files.internal(path).exists()) {
                val tex = Texture(Gdx.files.internal(path))
                tex.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
                sprites[k] = tex
            }
        }
        (Story.REGIONS + "premiere").forEach { r ->
            val path = "art/bg/$r.jpg"
            if (Gdx.files.internal(path).exists()) {
                val tex = Texture(Gdx.files.internal(path))
                tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                bgs[r] = tex
            }
        }
    }

    /**
     * 高清立绘：每个 AI 娘 3 套造型，跟年代换（2022-23 第 1 套，2025-26 初第 2 套，2026 年中以后第 3 套）；
     * 只有 2 套的（DeepSeek、Gemini）后面一直用第 2 套。真人 Boss 各 1 张。和 tools/make_android_hd.py 保持一致。
     */
    private val LOOKS = mapOf(
        "claude" to listOf("claude", "claude_maid", "claude_noble"),
        "deepseek" to listOf("deepseek", "deepseek_v2"),
        "doubao" to listOf("doubao", "doubao_v3", "doubao_v2"),
        "gemini" to listOf("gemini", "gemini_v2"),
        "glm" to listOf("glm", "glm_v2", "glm_v3"),
        "gpt" to listOf("gpt", "gpt_v2", "gpt_v3"),
        "grok" to listOf("grok", "grok_v2", "grok_v3"),
        "kimi" to listOf("kimi", "kimi_v2", "kimi_v3"),
        "minimax" to listOf("minimax", "minimax_v2", "minimax_v3"),
        "qianwen" to listOf("qianwen", "qianwen_v2", "qianwen_v3"),
        // 第二批 19 个（路边切磋加入）：各 1 套
        "stepfun" to listOf("stepfun"), "ernie" to listOf("ernie"), "hunyuan" to listOf("hunyuan"),
        "ling" to listOf("ling"), "llama" to listOf("llama"), "longcat" to listOf("longcat"),
        "unisound" to listOf("unisound"), "cohere" to listOf("cohere"), "mistral" to listOf("mistral"),
        "mimo" to listOf("mimo_v2"), "cursor" to listOf("cursor"), "nemotron" to listOf("nemotron"),
        "rwkv" to listOf("rwkv"), "comfyui" to listOf("comfyui"), "ollama" to listOf("ollama"),
        "moss" to listOf("moss"), "suno" to listOf("suno"), "stability" to listOf("stability"),
        "ascend" to listOf("ascend")
    )

    private fun hdArt(key: String?): Texture? {
        if (key == null) return null
        val id = if (key == "qwen") "qianwen" else key
        val stage = if (preview) previewRank * 2 / Market.gates.lastIndex else era() / 2
        val file = if (Story.PEOPLE.any { it.id == id }) "boss_$id"
        else LOOKS[id]?.let { it[min(stage, it.size - 1)] } ?: return null
        return hdTex.getOrPut(file) {
            val path = if(file.startsWith("boss_")) "art/hd/$file.png" else "art/hd_android/$file.png"
            if (Gdx.files.internal(path).exists()) Texture(Gdx.files.internal(path)).also {
                it.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
            } else null
        }
    }

    /** 站在 (cx, bottom) 上的立绘，最高 h、最宽 maxW，按比例缩 */
    private fun display(id: String?,x: Float,y: Float,h: Float,w: Float,yaw: Float=-12f) {
        val key=if(id=="qwen") "qianwen" else id
        if (rig && stage.ready && (key in BattleRig.looks || key=="rival")) {
            batch.end()
            stage.draw(requireNotNull(key),x,y,h,animT,yaw,custom=if(key=="rival") rivalLook else null)
            batch.begin()
        } else hdArt(key)?.let { drawStanding(it,x,y,h,w) }
    }

    private fun avatar(x: Float,y: Float,h: Float,back: Boolean,walk: Float=0f) {
        if(rig && stage.ready) {
            batch.end()
            stage.draw("trainer",x,y,h,animT,if(back)165f else 12f,custom=trainer,stride=walk)
            batch.begin()
        } else (if(back) playerBack else playerFront)?.draw(batch,x,y,h)
    }

    private fun drawStanding(tex: Texture, cx: Float, bottom: Float, h: Float, maxW: Float, flip: Boolean = false) {
        var dh = h
        var dw = tex.width * dh / tex.height
        if (dw > maxW) { dw = maxW; dh = tex.height * dw / tex.width }
        batch.draw(tex, cx - dw / 2f, bottom, dw, dh, 0, 0, tex.width, tex.height, flip, false)
    }

    private val cues = mutableMapOf<String, com.badlogic.gdx.audio.Sound>()

    private fun cue(name: String, volume: Float = .42f, pitch: Float = 1f) {
        if (effectsOn) cues[name]?.play(volume * effectsVolume, pitch, 0f)
    }

    private fun loadCues() {
        for ((id,p) in market.profiles) {
            if (p.skills.isEmpty()) continue
            for (stage in listOf("draw","touch","chord","accent")) {
                val key = "${id}_$stage"
                val file = Gdx.files.internal("art/audio/battle/$key.wav")
                try {
                    if (file.exists()) cues[key] = Gdx.audio.newSound(file)
                } catch (e: Exception) {
                    platform?.logError("Sound $key",e)
                }
            }
        }
        for (name in listOf("block","hit","rise","tap","win")) {
            try {
                cues[name] = Gdx.audio.newSound(Gdx.files.internal("art/audio/cue_$name.ogg"))
            } catch (e: Exception) {
                platform?.logError("Sound $name", e)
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
        theme = load("art/audio/theme.mp3")
    }

    private fun updateMusic() {
        val track = theme ?: return
        track.volume = musicVolume
        if (musicOn && !track.isPlaying) track.play()
        if (!musicOn && track.isPlaying) track.pause()
    }

    private var settings = false
    private var notice = ""
    private var musicVolume = .45f
    private var effectsVolume = .7f
    private var effectsOn = true
    private var dragPointer = -1
    private var dragMusic = false

    private fun saveMix() {
        Gdx.app.getPreferences("ai_trainer_save")
            .putBoolean("music",musicOn).putBoolean("effects",effectsOn)
            .putBoolean("soft",soft).putBoolean("rig",rig)
            .putFloat("musicVolume",musicVolume).putFloat("effectsVolume",effectsVolume).flush()
    }

    private fun slide(x: Float) {
        val value = ((x - 32f) / 206f).coerceIn(0f,1f)
        if (dragMusic) {
            musicVolume = value
            theme?.volume = value
        } else effectsVolume = value
    }

    private fun settingsButtons() {
        fun toggleLabel(on: Boolean) = t(if (on) "prefs.on" else "prefs.off")
        action(187,352,57,30,toggleLabel(musicOn),if(musicOn) 1 else 0) {
            musicOn = !musicOn
            updateMusic()
            saveMix()
            rebuildButtons()
        }
        action(187,261,57,30,toggleLabel(effectsOn),if(effectsOn) 1 else 0) {
            effectsOn = !effectsOn
            if (!effectsOn) cues.values.forEach { it.stop() }
            saveMix()
            rebuildButtons()
        }
        val files = platform != null && !storyBusy() && !preview && guide == null &&
            archive.isEmpty() && scene != "BATTLE"
        if (files && scene == "MAP") action(18,138,113,37,t("prefs.save")) { saveToFile() }
        if (files) action(if (scene=="MAP") 139 else 18,138,if(scene=="MAP") 113 else 234,37,t("prefs.load")) {
            notice = ""
            loadFromFile()
        }
        if (!files) notice = t("prefs.map")
        action(18,68,113,31,t("prefs.soft")+" · "+toggleLabel(soft),if (soft) 1 else 0) {
            soft = !soft
            saveMix()
            rebuildButtons()
        }
        action(139,68,113,31,t("prefs.rig")+" · "+toggleLabel(rig),if (rig) 1 else 0) {
            rig = !rig
            saveMix()
            rebuildButtons()
        }
        action(18,17,234,40,t("btn.back"),2) {
            settings = false
            saveMix()
            rebuildButtons()
        }
    }

    private fun drawSettings() {
        studioLights()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        fun track(y: Float, value: Float, enabled: Boolean, color: Color) {
            val accent = if (enabled) color else hud.muted
            hud.plate(16f,y-28f,238f,83f,hud.line,hud.panel)
            hud.pill(32f,y-3f,206f,6f,hud.line)
            hud.pill(32f,y-3f,value*206f,6f,accent)
            shapes.color = accent
            shapes.circle(32f+value*206f,y,8f,24)
            shapes.color = hud.deep
            shapes.circle(32f+value*206f,y,3f,20)
        }
        track(331f,musicVolume,musicOn,hud.mint)
        track(240f,effectsVolume,effectsOn,hud.amber)
        shapes.end()
        batch.begin()
        hud.label(t("prefs.title"),16f,427f,238f,Color.WHITE,19f)
        hud.label(t("prefs.music"),28f,367f,102f,Color.WHITE,13f,Align.left)
        hud.label(t("prefs.effects"),28f,276f,102f,Color.WHITE,13f,Align.left)
        hud.label((musicVolume*100).roundToInt().toString()+"%",132f,367f,46f,hud.mint,12f)
        hud.label((effectsVolume*100).roundToInt().toString()+"%",132f,276f,46f,hud.amber,12f)
        hud.label(t("prefs.files"),16f,191f,238f,hud.muted,11f)
        hud.paragraph(notice,22f,131f,226f,29f,10f)
        batch.end()
    }

    private fun rebuildPlayerLook() {
        trainer = BattleRig.Look(PlayerLook.HAIR_COLORS[hairColor].second.toInt(16),
            PlayerLook.CLOTH_COLORS[clothColor].second.toInt(16),0xFFE1A0,"cap",hairStyle)
        playerFront?.dispose()
        playerBack?.dispose()
        playerFront = PlayerLook.build(hairStyle, hairColor, clothColor, back = false)
        playerBack = PlayerLook.build(hairStyle, hairColor, clothColor, back = true)
    }

    /**
     * 剧情版数值（照网页版 game.js 的 STORY 公式）：各家底子拉近，等级真正起作用（每级 +6%）
     */
    private fun mkUnit(id: String, lv: Int): Mon {
        val def = cards[id] ?: cards.values.first()
        val g = 1f + (lv - 1) * 0.06f
        val hpMax = ((def.hp * 0.25f + 300f) * g).roundToInt()
        return Mon(
            def = def,
            lv = lv,
            hp = hpMax,
            hpMax = hpMax,
            atk = ((def.atk * 0.5f + 65f) * g).roundToInt(),
            df = ((def.df * 0.5f + 50f) * g).roundToInt()
        )
    }

    /** 真人 Boss 也做成卡（只在大新闻 Boss 战出场） */
    private fun addPeopleCards() {
        Story.PEOPLE.forEach { p ->
            cards[p.id] = CardDef(
                id = p.id,
                name = I18n.t("card.${p.id}"),
                type = p.type,
                art = p.id,
                hp = p.hp, atk = p.atk, df = p.df, spd = p.spd,
                skills = p.skills.map { Skill(it.id, it.name, it.pw, 0, it.acc, it.eff, null, "") }
            )
        }
    }

    // ==================== 多语言（需求 #19） ====================

    private fun t(key: String, vararg args: Any?) = I18n.t(key, *args)

    /** 角色名：当前语言有译名就用，没有用 cards.json 里的原名（简体） */
    private fun name(def: CardDef) = I18n.opt("card.${def.id}") ?: def.name
    private fun name(m: Mon) = name(m.def)
    private fun technique(def: CardDef, learned: Int) =
        Skill("art.$learned",t("art.${def.id}.$learned"),64 + 5*learned,0,1f,null,null,"")

    private fun selected(def: CardDef, idx: Int): Skill {
        val tier = idx - def.skills.size
        return def.skills.getOrNull(idx) ?: technique(def,tier.also { require(it in 0..rankOf(def.id)) })
    }

    private fun previewMove(def: CardDef) =
        def.skills.getOrNull(previewSkill) ?: technique(def,previewRank)

    private fun skillName(def: CardDef, sk: Skill): String {
        if (sk.id.startsWith("art.")) return sk.name
        if (sk.id == "signature") {
            val rank = if (preview) previewRank else rankOf(def.id)
            val profile = market.profiles.getValue(def.id)
            return I18n.opt("signature.${def.id}.$rank") ?: profile.titles[rank]
        }
        return I18n.opt("move.${def.id}.${sk.id}")
        ?: I18n.opt("skill.${def.id}.${sk.id}") ?: sk.name
    }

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

    // ==================== 剧情大地图 + 主线（从网页版 world.js 搬过来） ====================

    private fun curQuest(): Story.Quest? = Story.QUESTS.getOrNull(questIdx)
    private fun era() = Story.eraOf(questIdx)
    private fun questTitle(): String = curQuest()?.let { t("q.${it.id}") } ?: t("q.done")
    private fun storyBusy() = questRunning || talk != null || choice != null || sceneCard != null || teamView
    private fun recruited(id: String) = party.any { it.def.id == id } || bench.any { it.def.id == id }

    /** 这个路人现在在不在地图上：主线人物只在轮到他的那段出现；已经入队的 AI 娘不再站在路边 */
    private fun npcVisible(n: Story.Npc) = Campaign.visible(n,questIdx,::recruited)

    private fun npcAt(x: Int, y: Int) = Story.NPCS.firstOrNull { it.x == x && it.y == y && npcVisible(it) }

    private fun movePlayer(dx: Int, dy: Int) {
        if (scene != "MAP" || storyBusy()) return
        if (dy != 0) facingUp = dy < 0
        val nx = px + dx
        val ny = py + dy
        val npc = npcAt(nx, ny)
        if (npc != null) {
            heldDir = null
            bumpNpc(npc)
            return
        }
        val ch = Story.tile(nx, ny)
        if (!Story.walkable(ch)) {
            shakeT = 0.14f
            return
        }
        fromX=px
        fromY=py
        heading=when { dx>0 -> 94f; dx<0 -> -75f; dy<0 -> 197f; else -> 17f }
        px = nx
        py = ny
        field.step()
        stepBob = stepDuration
        if (++stepsSinceSave >= 12) saveProgress()

        val reg = Story.regionAt(px, py)
        if (reg != lastRegion) {
            lastRegion = reg
            message = t("region.$reg") + "\n" + t("region.$reg.hint")
        }
        val q = curQuest()
        if (q != null && q.npc == null && px == q.atX && py == q.atY) {
            heldDir = null
            sceneCard = q
            rebuildButtons()
            return
        }
        if (party.isNotEmpty()) {
            val beast = Wild.all.firstOrNull { it.x == px && it.y == py && field.available(it) }
            if (beast != null) {
                heldDir = null
                val lv = beast.level(teamLv)
                runScript(listOf(Step.Choose({ cardName(beast.id) }, null,
                    { t("wild.ask", cardName(beast.id), lv) },
                    listOf({ t("btn.fight") }, { t("side.no") })) { pick ->
                    if (pick == 0) pushFront(listOf(Step.Fight(beast.id, lv, null, side = true) {
                        t("side.in", cardName(beast.id))
                    }))
                }))
                return
            }
        }
        if (ch == 'D') {
            val b = Story.BUILDINGS.firstOrNull { it.doorX == px && it.doorY == py }
            if (b != null) message = t("bld.${b.id}") + "\n" + t("place.${b.id}")
        } else if (ch == 'H') {
            heldDir = null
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
        }
    }

    /** 撞到路人：主线人物就开始这段主线，别的路人按年代说一句话 */
    private fun bumpNpc(n: Story.Npc) {
        val q = curQuest()
        if (q != null && q.npc == n.id) {
            startQuest(q)
            return
        }
        if (n.recruit) {
            startSide(n.id)
            return
        }
        if (n.lines > 0) {
            val line = min(n.lines - 1, era() / 2)
            runScript(listOf(Step.Talk({ npcName(n) }, n.art, { t("npc.${n.id}.$line") })))
        }
    }

    /** 路边切磋（第二批 19 个）：打个招呼 → 问要不要切磋 → 赢了加入（满 6 个进候补） */
    private fun startSide(id: String) {
        val lv = max(1, teamLv - 1)
        runScript(listOf(
            aiSays(id, if (id in listOf("kimi","gemini","minimax")) "npc.$id.${era()/2}" else "side.$id.hi"),
            Step.Choose({ cardName(id) }, id, { t("side.ask", cardName(id)) }, listOf({ t("side.yes") }, { t("side.no") })) { i ->
                if (i == 0) pushFront(listOf(
                    Step.Fight(id, lv, null, side = true) { t("side.in", cardName(id)) },
                    aiSays(id, "side.$id.win"),
                    Step.Do { addPartner(id); saveProgress() }
                ))
            }
        ))
    }

    private fun npcName(n: Story.Npc): String = n.art?.let { cards[it] }?.let { name(it) } ?: t("npc.${n.id}")
    private fun cardName(id: String): String = cards[id]?.let { name(it) } ?: id

    // ---------- 剧本 ----------

    private fun runScript(steps: List<Step>) {
        script.clear()
        script.addAll(steps)
        questRunning = true
        nextStep()
    }

    private fun pushFront(steps: List<Step>) {
        steps.asReversed().forEach { script.addFirst(it) }
    }

    private fun nextStep() {
        talk = null
        choice = null
        while (true) {
            val s = script.removeFirstOrNull()
            if (s == null) {
                questRunning = false
                rebuildButtons()
                return
            }
            when (s) {
                is Step.Do -> s.fn()
                is Step.Talk -> { talk = s; rebuildButtons(); return }
                is Step.Choose -> { choice = s; rebuildButtons(); return }
                is Step.Fight -> { startStoryFight(s); return }
            }
        }
    }

    private fun chief() = t("npc.chief")
    private fun narrator() = t("npc.narrator")
    private fun say(who: () -> String, art: String?, key: String, vararg args: Any?) =
        Step.Talk(who, art, { t(key, *args) })
    private fun aiSays(id: String, key: String) = Step.Talk({ cardName(id) }, id, { t(key) })

    private fun startQuest(q: Story.Quest) {
        val steps = mutableListOf<Step>()
        when (q.id) {
            "join" -> {
                steps += say(::chief, null, "story.join.1")
                steps += Step.Talk(::chief, null) { t("story.join.2", playerName) }
                val picks = Campaign.starters
                steps += Step.Choose(::chief, null, { t("story.join.pick") }, picks.map { id -> { t("story.join.opt.$id") } }) { i ->
                    val id = picks[i]
                    starter = id
                    party.clear()
                    party.add(mkUnit(id, teamLv))
                    activeIdx = 0
                    pushFront(listOf(
                        aiSays(id, "story.join.hi.$id"),
                        say(::chief, null, "story.join.3"),
                        say(::chief, null, "story.join.4")
                    ))
                }
            }
            "arena2023" -> {
                val foeId = Campaign.rival(starter)
                steps += say({ t("npc.rival") }, null, "story.arena.1")
                steps += aiSays(foeId, "story.arena.2")
                steps += Step.Fight(foeId, 8, null, event = q.id) { t("story.arena.in", cardName(foeId)) }
                steps += aiSays(foeId, "story.arena.win")
                steps += Step.Do { addPartner(foeId) }
            }
            "ds2025" -> {
                steps += aiSays("deepseek", "story.ds.1")
                steps += aiSays("deepseek", "story.ds.2")
                steps += Step.Fight("deepseek", 14, null, event = q.id) { t("story.ds.in") }
                steps += aiSays("deepseek", "story.ds.win1")
                steps += aiSays("deepseek", "story.ds.win2")
                steps += Step.Do { addPartner("deepseek") }
            }
            else -> {
                val b = q.boss ?: return
                steps += Step.Talk(::narrator, null) { "【" + t("boss.${b.id}.title") + "】" }
                for (n in 1..b.lines) steps += say(::narrator, null, "boss.${b.id}.$n")
                if (I18n.opt("boss.${b.id}.mech") != null) steps += say(::narrator, null, "boss.${b.id}.mech")
                steps += Step.Fight(b.foe, b.lv, b, event = q.id) { t("battle.bossIn", t("boss.${b.id}.title"), cardName(b.foe), b.lv) }
                if (b.refund > 0) steps += Step.Do {
                    if (totalSpend < b.refund) fraction = 0L
                    totalSpend = max(0, totalSpend - b.refund)
                }
                steps += say(::narrator, null, "boss.${b.id}.win")
                b.after?.let { a ->
                    steps += aiSays(a, "story.after.$a")
                    steps += Step.Do { addPartner(a) }
                }
            }
        }
        steps += Step.Do { completeQuest() }
        runScript(steps)
    }

    /** 过了一段主线：全队升 2 级、体力回满、饮料补满，进入下一段 */
    private fun completeQuest() {
        val oldEra = era()
        teamLv += Story.LV_PER_QUEST
        val old = party.toList()
        party.clear()
        old.forEach { party.add(mkUnit(it.def.id, teamLv)) }
        val oldBench = bench.toList()
        bench.clear()
        oldBench.forEach { bench.add(mkUnit(it.def.id, teamLv)) }
        drinks = Story.DRINKS
        questIdx++
        saveProgress()
        val next = curQuest()
        message = t("story.levelUp", teamLv) + "\n" +
            (if (next != null) t("story.newQuest", t("q.${next.id}")) else t("q.done"))
        // 进入新年代：旁白交代一句（照网页版 ERAS.intro）
        val e = era()
        if (next == null) {
            pushFront(listOf(Step.Talk(::narrator,null) {
                t("guide.finale",party.size+bench.size,roster.size,field.wins)
            }, Step.Do { openGuide(Guide.SEASON) }))
        }
        if (next != null && e != oldEra) pushFront(listOf(Step.Talk(::narrator, null) { "【" + t("era.$e") + "】\n" + t("era.$e.intro") }))
    }

    /** 伙伴加入（和大家同级）；满 6 个就先进候补，地图右下角「队伍」可以换人 */
    private fun addPartner(id: String) {
        if (!cards.containsKey(id) || recruited(id)) return
        if (party.size >= 6) {
            bench.add(mkUnit(id, teamLv))
            pushFront(listOf(Step.Talk(::narrator, id) { t("story.joinedBench", cardName(id)) }))
            return
        }
        party.add(mkUnit(id, teamLv))
        pushFront(listOf(Step.Talk(::narrator, id) { t("story.joined", cardName(id)) }))
    }

    // ==================== 战斗（剧情战：不能抓，赢了接着走剧本） ====================

    private fun startStoryFight(s: Step.Fight) {
        if (party.isEmpty()) party.add(mkUnit(starter.ifBlank { "doubao" }, teamLv))
        // 倒下的先扶起来一半体力（照网页版）
        party.forEach { if (it.hp <= 0) it.hp = (it.hpMax * 0.5f).roundToInt() }
        foe = mkUnit(s.foe, s.lv)
        boss = s.boss
        sideFight = s.side
        moment = MarketMoment.forQuest(s.event, starter)
        focused = false
        guarded = false
        exposed = false
        lastMove = ""
        receipt = ""
        bossBack = false
        turn = 0
        projectUsed = false
        order = null
        spentInFight = 0L
        bestHit = 0
        news = null
        recovery = false
        shield = false
        planReply()
        val venue = Story.QUESTS.firstOrNull { it.id == s.event }
        battleRegion = venue?.let { Story.regionAt(it.atX,it.atY) } ?: Story.regionAt(px, py)
        party.forEach { it.status = null; it.statusTurn = 0 }
        if ((party.getOrNull(activeIdx)?.hp ?: 0) <= 0) {
            val alive = party.indexOfFirst { it.hp > 0 }
            activeIdx = if (alive >= 0) alive else 0
        }
        scene = "BATTLE"
        battleMenu = "MAIN"
        introT = 1.6f
        message = s.intro()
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

    /** 照网页版剧情公式：训练师指挥加成（我方打出 ×1.4，挨打 ×0.65），带一点随机 */
    private fun calcDmg(src: Mon, tgt: Mon, sk: Skill): Int {
        if (sk.pw <= 0) return 0
        var d = sk.pw * (src.atk.toFloat() / max(10, tgt.df)) * dmgFactor * typeMul(src.def.type, tgt.def.type)
        d *= 0.9f + battleRandom.nextFloat() * 0.16f
        if (party.any { it === src }) d *= 1.4f
        if (party.any { it === tgt }) d *= 0.65f
        return max(1, d.roundToInt())
    }

    private var projectSize = 1
    private var projectUsed = false
    private var order: Market.Project? = null
    private var spentInFight = 0L
    private var bestHit = 0
    private var fast = false
    private var intent = 0
    private var shield = false
    private var recovery = false
    private var news: String? = null

    private fun remaining() = (budgetCap-totalSpend)*Market.USD - fraction
    private fun project() = market.project(party[activeIdx].def.id, "ollama" in supports(), projectSize)

    private fun chooseMove(i: Int, plan: Market.Project? = null) {
        val me = party[activeIdx]
        if (plan != null && (projectUsed || me.status == "ban" || !plan.fits(remaining()))) return
        order = plan
        if (moment?.let { it.selected == null } == true && me.status != "ban") {
            pendingSkill = i
            battleMenu = "LIVE"
        } else {
            battleMenu = "MAIN"
            playerAttack(i)
        }
        if (scene == "BATTLE") rebuildButtons()
    }

    private fun projectButtons() {
        val p = project() ?: return
        for (i in 0..2) action(16+i*81,109,76,32,t("job.$i"),if (i == projectSize) 2 else 0) {
            projectSize = i
            rebuildButtons()
        }
        if (p.fits(remaining())) action(16,62,238,37,t("job.run", Market.money(p.fee)),1) {
            chooseMove(party[activeIdx].def.skills.lastIndex,p)
        }
        action(16,17,116,34,t("effort.${market.effort}"),0) {
            market.effort = (market.effort+1)%4
            rebuildButtons()
        }
        action(138,17,116,34,t("btn.back"),0) { battleMenu = "MAIN"; rebuildButtons() }
    }

    private fun drawProject() {
        val p = requireNotNull(project())
        val q = p.unit
        val def = party[activeIdx].def
        val after = market.spent(def.id) + p.fee
        val gate = Market.gates[q.tier+1]
        val accent = market.profiles.getValue(def.id).color
        studioLights()
        batch.begin()
        drawBg(battleRegion,0f,305f,VW,139f)
        display(def.id,134f,308f,135f,165f)
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.plate(14f,152f,242f,161f,accent,hud.panel)
        hud.pill(19f,300f,146f,22f,accent)
        val start = Market.gates[q.tier]*Market.USD
        val range = (gate*Market.USD-start).toFloat()
        hud.pill(25f,192f,220f,6f,hud.deep)
        hud.pill(25f,192f,220f*((after-start)/range).coerceIn(0f,1f),6f,hud.amber)
        hud.pill(25f,192f,220f*((after-p.fee-start)/range).coerceIn(0f,1f),6f,accent)
        shapes.end()
        batch.begin()
        hud.label(t("job.title"),45f,466f,147f,hud.amber,13f)
        hud.label(skillName(def,def.skills.last()),24f,311f,136f,hud.deep,11f)
        hud.label(q.model+"   T${q.tier}",24f,285f,222f,Color.WHITE,12f)
        hud.label(t("job.work",Market.money(q.fee),p.times,Market.money(p.fee)),24f,265f,222f,hud.amber,12f)
        val units = if (def.id == "stability") t("job.images",p.times) else t("job.tokens",p.input,p.output)
        hud.label(units,24f,246f,222f,hud.muted,10f)
        hud.label(t("job.result",Market.money(after),gate),24f,228f,222f,Color.WHITE,10f)
        hud.label(t("job.left",Market.money(remaining())),24f,211f,222f,hud.muted,10f)
        hud.label(t("job.rule"),22f,172f,226f,hud.mint,10f)
        if (!p.fits(remaining())) hud.label(t("job.over"),14f,81f,242f,hud.coral,11f)
        batch.end()
    }

    private fun planReply() {
        val enemy = foe ?: return
        val moves = enemy.def.skills
        val count = moves.size - if (moves.last().id == "signature") 1 else 0
        val choices = (0 until count).filter {
            moves[it].pw > 0 || (!recovery && turn > 0 && moves[it].eff != "miss")
        }
        intent = choices.randomOrNull(battleRandom) ?: 0
    }

    private fun dangerous() = turn % 3 == 2
    private fun incoming(sk: Skill) = when {
        Support.silence(supports(),turn) -> t("combat.silence")
        sk.pw == 0 && sk.eff == "heal" -> t("combat.heal")
        sk.pw == 0 -> t("combat.guard")
        dangerous() -> t("combat.heavy")
        else -> t("combat.normal")
    }

    private fun switchButtons() {
        val target = foe ?: return
        party.forEachIndexed { i, unit ->
            val mul = typeMul(unit.def.type,target.def.type)
            val state = if (unit.hp <= 0) t("combat.down") else "HP ${unit.hp}    ×$mul"
            action(16+122*(i%2),110-36*(i/2),116,32,name(unit)+"\n"+state,
                if (unit.hp <= 0) 0 else if(i == activeIdx) 2 else 1) {
                if (unit.hp > 0) {
                    val old = party[activeIdx]
                    activeIdx = i
                    if (unit !== old) message = t("switch.ok",playerName,name(old),name(unit))
                    battleMenu = "MAIN"
                    rebuildButtons()
                }
            }
        }
        action(16,7,238,26,t("btn.back"),0) { battleMenu = "MAIN"; rebuildButtons() }
    }

    private fun playerAttack(idx: Int, tactic: MarketMoment.Tactic? = null) {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return
        val sk = selected(me.def,idx)
        if (me.status == "ban") {
            me.status = null
            message = t("mech.banned", name(me))
            foeAttack()
            return
        }

        val id = me.def.id
        val batchOrder = order
        order = null
        val q = batchOrder?.unit ?: battleQuote(id, sk.id)
        if (batchOrder != null) projectUsed = true
        val amount = batchOrder?.fee ?: q.fee
        val moveName = skillName(me.def, sk)
        if (!q.local) market.charge(id, amount)
        spentInFight += amount
        fraction += amount
        totalSpend += (fraction / Market.USD).toInt()
        fraction %= Market.USD
        saveProgress()
        if (totalSpend >= budgetCap) {
            triggerEnd(t("end.cardDeclined", playerName, bill()))
            return
        }
        val bonus = when (q.move.effect) {
            "open" -> if (turn == 0) 1.4f else 1f
            "clutch" -> if (me.hp * 2 <= me.hpMax) 1.5f else 1f
            "press" -> if (target.hp * 2 > target.hpMax) 1.3f else 1f
            "counter" -> if (dangerous()) 1.35f else 1f
            "finish","finale" -> if (target.hp * 2 <= target.hpMax) 1.45f else 1f
            "chain" -> if (lastMove.isNotEmpty() && lastMove != "$id.${sk.id}") 1.22f else 1f
            else -> 1f
        }
        // The image move replaces the old zero-power GPT guard.
        val attack = sk.copy(pw = skillPower(id, sk, q.tier))
        val image = id == "stability" || id == "comfyui" || (id == "gpt" && sk.id == "guard")
        val boost = Support.bonus(supports(), turn, image, market.effort, id in domestic)
        val dmg = (calcDmg(me, target, attack) * q.power * bonus * (1f + boost) *
            (if (shield && q.move.effect != "pierce") .65f else 1f) * (if (batchOrder != null) 1.25f else 1f) * (tactic?.power ?: 1f) *
            (if (focused) 1.3f else 1f) * (if (exposed) 1.2f else 1f)).roundToInt()
        bestHit = max(bestHit,dmg)
        shield = false
        focused = q.move.effect == "focus" || q.move.effect == "brace"
        exposed = q.move.effect == "break" || q.move.effect == "finale"
        guarded = q.move.effect == "guard" || q.move.effect == "brace"
        lastMove = "$id.${sk.id}"
        receipt = if (batchOrder != null) t("job.billed",batchOrder.times,Market.money(amount)) else quoteLine(q)
        if (market.tier(id) > q.tier) {
            val up = t("job.up",cardName(id),market.tier(id),technique(me.def,market.tier(id)).name)
            receipt = up
            news = up
        }
        if (boost > 0f) receipt += "  +" + (boost * 100).roundToInt() + "%"
        message = q.model + "\n" + moveName + " · " + t("fx." + q.move.effect)
        cast = SkillFx(q.move, market.profiles.getValue(id).color, false, dmg, {
            if (q.move.effect == "mend") me.hp = min(me.hpMax, me.hp + max(1,me.hpMax*8/100))
            target.hp = max(0, target.hp - dmg)
            message = t("battle.used", name(me), moveName, dmg)
        }, { afterPlayerHit(target, tactic) }, if (sk.id == "signature") id else null, id)
    }

    private fun afterPlayerHit(target: Mon, tactic: MarketMoment.Tactic?) {
        if (target.hp <= 0) {
            val b = boss
            if (b != null && b.mech == "comeback" && !bossBack) {
                // 罢免 / 辞任了……过几天又回来，满血（照网页版）
                bossBack = true
                target.hp = target.hpMax
                message = t("boss.${b.id}.leave") + "\n" + t("boss.${b.id}.back")
                endTurn()
                return
            }
            storyWin(target)
            return
        }
        if (tactic == MarketMoment.Tactic.PAUSE) {
            guarded = false
            message += "\n" + t("live.paused")
            endTurn()
        } else foeAttack(tactic?.counter ?: 1f)
    }

    /** 一回合结束：Boss 机制（越打越强 / 越打越弱） */
    private fun endTurn() {
        val allies = supports()
        var healed = 0
        for (unit in party) {
            val amount = Support.heal(allies, turn, unit.hp, unit.hpMax)
            unit.hp += amount
            healed += amount
        }
        if (healed > 0) receipt = "Suno  +" + healed + " HP"
        turn++
        planReply()
        val f = foe ?: return
        if (f.hp <= 0) return
        when (boss?.mech) {
            "viral" -> {
                f.atk = (f.atk * 1.04f).roundToInt()
                if (turn % 2 == 0) message = "$message\n" + t("mech.viral", name(f))
            }
            "statute" -> {
                f.atk = max(20, (f.atk * 0.9f).roundToInt())
                if (turn % 2 == 0) message = "$message\n" + t("mech.statute", name(f))
            }
        }
    }

    private fun foeAttack(counter: Float = 1f) {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return
        if (Support.silence(supports(), turn)) {
            guarded = false
            message += "\n" + t("support.silent")
            endTurn()
            return
        }
        val mech = boss?.mech
        if (mech == "busy" && battleRandom.nextFloat() < 0.3f) {
            message = "$message\n" + t("mech.busy", name(target))
            endTurn()
            return
        }
        val sk = target.def.skills[intent]
        recovery = sk.pw == 0
        val power = (if (dangerous()) 1.35f else 1f) * (if (sideFight && boss != null) 1.25f else 1f)
        var dmg = (calcDmg(target, me, sk) * counter * power).roundToInt()
        val accused = mech == "distill" && me.def.id in Story.ACCUSED
        if (accused) dmg = (dmg * 1.5f).roundToInt()
        if (guarded) dmg = (dmg * .55f).roundToInt()
        guarded = false
        val profile = market.profiles[target.def.id]
        val beast = Wild.byId[target.def.id]
        val move = profile?.skills?.get(sk.id) ?: Market.Move(0, 0,
            if (beast != null && sk.id == "pulse") beast.fx else "seal", "", target.lv)
        cast = SkillFx(move, profile?.color ?: beast?.color ?: cGold, true, dmg, {
            if (sk.pw == 0) {
                if (sk.eff == "heal") target.hp = min(target.hpMax,target.hp+max(1,target.hpMax/10))
                else shield = true
            } else me.hp = max(0, me.hp - dmg)
        }, { afterCounter(me, target, sk, dmg, accused && sk.pw > 0) }, actor = target.def.id)
    }

    private fun afterCounter(me: Mon, target: Mon, sk: Skill, dmg: Int, accused: Boolean) {
        message += "\n" + if (sk.pw == 0) name(target)+" · "+incoming(sk)
            else t("battle.counter", name(target), skillName(target.def, sk), dmg)
        if (accused && me.hp > 0 && me.status == null && battleRandom.nextFloat() < 0.4f) {
            me.status = "ban"
            message = "$message\n" + t("mech.distill", name(me))
        }
        endTurn()

        if (me.hp <= 0) {
            val nextAlive = party.indexOfFirst { it.hp > 0 }
            if (nextAlive >= 0) {
                activeIdx = nextAlive
                message = t("battle.meDown", name(me), playerName, name(party[activeIdx]))
            } else {
                storyLose(t(if (sideFight) "side.lose" else "battle.storyLose"))
            }
        }
    }

    /** 能量饮料：当前出战的回 40% 体力，$5 一罐，喝完对手出招 */
    private fun drink() {
        val me = party.getOrNull(activeIdx) ?: return
        if (drinks <= 0) { message = t("drink.out"); return }
        drinks--
        totalSpend += 5
        spentInFight += 5 * Market.USD
        val heal = min(me.hpMax - me.hp, (me.hpMax * 0.4f).roundToInt())
        me.hp += heal
        message = t("drink.ok", name(me), heal)
        saveProgress()
        if (totalSpend >= budgetCap) {
            triggerEnd(t("end.cardDeclined", playerName, totalSpend))
            return
        }
        foeAttack()
    }

    private fun storyWin(target: Mon) {
        cue("win",.48f)
        // 倒下的队友扶起来 30%（照网页版），接着走剧本
        party.forEach { if (it.hp <= 0) it.hp = max(1, (it.hpMax * 0.3f).roundToInt()) }
        val beat = moment
        val medal = if (sideFight) beat?.id else null
        val report = t("combat.report", turn+1, bestHit, Market.money(spentInFight))
        record.win(medal)
        saveProgress()
        leaveBattle()
        val beast = Wild.byId[target.def.id]
        if (beast != null) {
            field.defeat(beast)
            val loot = min(99 - drinks, if (beast.strength == 3) 2 else 1)
            drinks += loot
            val rank = rankOf("suno")
            message = t("wild.win", name(target), loot, field.wins, rank)
            news?.let { message += "\n"+it }
            saveProgress()
            nextStep()
            return
        }
        val result = if (beat?.selected != null) aiSays(beat.speaker, "live.${beat.id}.end${beat.selected}")
            else Step.Talk(::narrator, target.def.art) { t("battle.won", name(target)) }
        val note = news
        val summary = Step.Talk(::narrator,party[activeIdx].def.id) {
            listOfNotNull(report,note,medal?.let { t("guide.won", record.medals.size) }).joinToString("\n")
        }
        pushFront(listOf(summary,result))
        nextStep()
    }

    /** 输了或者撤退：这段主线不算过，回地图，体力恢复到六成，准备好了再去发光的地方 */
    private fun storyLose(msg: String) {
        party.forEach { if (it.hp < it.hpMax * 0.6f) it.hp = max(1, (it.hpMax * 0.6f).roundToInt()) }
        script.clear()
        talk = null
        choice = null
        questRunning = false
        // 往回退一格，免得站在门口又马上触发
        if (Story.walkable(Story.tile(px, py + 1)) && npcAt(px, py + 1) == null) py += 1
        leaveBattle()
        message = msg
        saveProgress()
    }

    private fun leaveBattle() {
        moment = null
        scene = "MAP"
        foe = null
        boss = null
        sideFight = false
        party.forEach { it.status = null }
        introT = 0f
        rebuildButtons()
        updateMusic()
    }

    private fun triggerEnd(msg: String) {
        moment = null
        script.clear()
        talk = null
        choice = null
        questRunning = false
        scene = "END"
        message = msg
        saveProgress()
        rebuildButtons()
        updateMusic()
    }

    /** 进度存在手机里（Preferences）：下次打开接着玩；换手机用存档文件 */
    private fun saveProgress() {
        stepsSinceSave = 0
        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        prefs.putInteger("ep", episode)
        prefs.putInteger("total", totalSpend)
        prefs.putLong("fraction", fraction)
        prefs.putString("ledger", market.encode())
        prefs.putString("field", field.encode())
        prefs.putString("season", record.encode())
        prefs.putInteger("q", questIdx)
        prefs.putInteger("teamLv", teamLv)
        prefs.putString("starter", starter)
        prefs.putInteger("drinks", drinks)
        prefs.putInteger("px", px)
        prefs.putInteger("py", py)
        prefs.putString("party", party.joinToString("|") { "${it.def.id}:${it.lv}:${it.hp}" })
        prefs.putString("bench", bench.joinToString("|") { "${it.def.id}:${it.lv}:${it.hp}" })
        prefs.putInteger("active", activeIdx)
        prefs.flush()
    }

    private fun loadProgress() {
        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        questIdx = prefs.getInteger("q", 0).coerceIn(0, Story.QUESTS.size)
        record.restore(prefs.getString("season", ""), questIdx)
        teamLv = prefs.getInteger("teamLv", Story.START_LV).coerceIn(1, 999)
        starter = prefs.getString("starter", "")
        drinks = prefs.getInteger("drinks", Story.DRINKS).coerceIn(0, 99)
        val x = prefs.getInteger("px", Story.START_X)
        val y = prefs.getInteger("py", Story.START_Y)
        if (Story.walkable(Story.tile(x, y))) { px = x; py = y } else { px = Story.START_X; py = Story.START_Y }
        fun readList(key: String, into: MutableList<Mon>) {
            into.clear()
            prefs.getString(key, "").split("|").forEach { e ->
                val p = e.split(":")
                if (p.size == 3 && p[0] in previewIds && !recruited(p[0])) {
                    val m = mkUnit(p[0], p[1].toIntOrNull()?.coerceIn(1, 999) ?: teamLv)
                    m.hp = p[2].toIntOrNull()?.coerceIn(0, m.hpMax) ?: m.hpMax
                    into.add(m)
                }
            }
        }
        party.clear()
        bench.clear()
        readList("party", party)
        readList("bench", bench)
        activeIdx = prefs.getInteger("active", 0).coerceIn(0, max(0, party.size - 1))
        lastRegion = Story.regionAt(px, py)
    }

    // ==================== 存档文件（需求 #18） ====================

    /** 地图上点「保存」：生成 .md 存档文件放进「下载/AI训练师」 */
    private fun saveToFile() {
        val pf = platform ?: return
        if (scene != "MAP" || storyBusy()) return
        if (playerId.isBlank()) playerId = SaveFile.newPlayerId()
        val d = SaveFile.Data(
            playerName = playerName,
            playerId = playerId,
            saveCode = SaveFile.newSaveCode(),
            savedAt = SaveFile.now(),
            version = pf.appVersion,
            episode = episode,
            totalSpend = totalSpend,
            fraction = fraction,
            ledger = market.encode(),
            field = field.encode(),
            season = record.encode(),
            hairStyle = hairStyle,
            hairColor = hairColor,
            clothColor = clothColor,
            px = px,
            py = py,
            party = party.map { SaveFile.Member(it.def.id, it.lv, it.hp, it.hpMax, it.atk, it.df) },
            bench = bench.map { SaveFile.Member(it.def.id, it.lv, it.hp, it.hpMax, it.atk, it.df) },
            activeIdx = activeIdx,
            freeBalls = 0,
            maxBalls = 0,
            story = SaveFile.StoryState(questIdx, teamLv, starter, drinks)
        )
        val partyText = party.joinToString(if (I18n.lang == I18n.Lang.EN) ", " else "、") { "${name(it)} Lv${it.lv}" } +
            (if (bench.isEmpty()) "" else "（" + t("team.bench", bench.size) + "）")
        val storyText = t("era.${era()}") + " · " + questTitle()
        pf.writeSave(SaveFile.fileName(d), SaveFile.toMarkdown(d, partyText, storyText)) { ok, msg ->
            val where = if (msg.startsWith("Android/")) t("save.whereOther") else t("save.whereDownloads")
            val result = if (ok) t("save.ok", d.saveCode, where) else t("save.fail", msg)
            if (settings) notice = result else message = result
        }
    }

    /** 点「读取」：弹出选文件窗口，选中存档就恢复进度 */
    private fun loadFromFile() {
        val pf = platform ?: return
        if (saveBusy || storyBusy()) return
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
            if (settings && (text != null || err != null)) notice = message
        }
    }

    /**
     * 恢复存档。数值按剧情公式用「角色 + 等级」重新算（体力不超过上限）。
     * v0.5.3 及以前的存档没有剧情进度：名字、外形、累计消费照读，主线从头开始（去协会报到、选搭档）。
     */
    private fun applySave(d: SaveFile.Data) {
        val st = d.story
        val members = if (st == null) emptyList() else d.party.mapNotNull { m ->
            if (m.id !in previewIds) return@mapNotNull null
            mkUnit(m.id, m.lv.coerceIn(1, 999)).also { it.hp = m.hp.coerceIn(0, it.hpMax) }
        }
        val benchMembers = if (st == null) emptyList() else d.bench.mapNotNull { m ->
            if (m.id !in previewIds || members.any { it.def.id == m.id }) return@mapNotNull null
            mkUnit(m.id, m.lv.coerceIn(1, 999)).also { it.hp = m.hp.coerceIn(0, it.hpMax) }
        }.distinctBy { it.def.id }
        val q = st?.q?.coerceIn(0, Story.QUESTS.size) ?: 0
        if (members.isEmpty() && q > 0) {
            message = t("load.fail", t("load.emptyParty"))
            return
        }
        settings = false
        premiere = false
        sceneCard = null
        heldDir = null
        playerName = d.playerName.trim().take(NAME_MAX).ifBlank { t("player.default") }
        playerId = d.playerId.ifBlank { playerId.ifBlank { SaveFile.newPlayerId() } }
        episode = max(1, d.episode)
        totalSpend = max(0, d.totalSpend)
        fraction = d.fraction.coerceIn(0L, Market.USD - 1)
        market.restore(d.ledger)
        field.restore(d.field)
        hairStyle = d.hairStyle.mod(PlayerLook.HAIR_STYLES.size)
        hairColor = d.hairColor.mod(PlayerLook.HAIR_COLORS.size)
        clothColor = d.clothColor.mod(PlayerLook.CLOTH_COLORS.size)
        party.clear()
        party.addAll(members)
        bench.clear()
        bench.addAll(benchMembers)
        teamView = false
        activeIdx = d.activeIdx.coerceIn(0, max(0, party.size - 1))
        questIdx = q
        record.restore(d.season, q)
        teamLv = st?.teamLv?.coerceIn(1, 999) ?: Story.START_LV
        starter = st?.starter ?: ""
        drinks = st?.drinks?.coerceIn(0, 99) ?: Story.DRINKS
        if (st != null && Story.walkable(Story.tile(d.px, d.py)) && npcAt(d.px, d.py) == null) {
            px = d.px; py = d.py
        } else {
            px = Story.START_X; py = Story.START_Y
        }
        lastRegion = Story.regionAt(px, py)
        script.clear()
        talk = null
        choice = null
        questRunning = false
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

        scene = if (totalSpend >= budgetCap) "END" else "MAP"
        message = if (scene == "END") t("end.cardDeclined", playerName, bill()) else t("load.ok", playerName, episode, d.saveCode) + (if (st == null) "\n" + t("load.oldSave") else "")
        rebuildButtons()
        updateMusic()
    }

    // ==================== 按钮 ====================

    private fun rebuildButtons() {
        buildControls()
        if(scene=="BATTLE" && battleMenu!="JOB" && battleMenu!="LIVE" && !settings && !preview) {
            for(btn in buttons) if(btn.rect.y<150f) {
                val old=btn.rect
                val factor=1f+topPad/150f
                old.y=150f-(150f-old.y)*factor
                old.height*=factor
            }
        }
    }

    private fun buildControls() {
        buttons.clear()
        if (settings) {
            settingsButtons()
            return
        }
        val inset=if(mapOpen || premiere && !preview || scene=="BATTLE" && battleMenu !in listOf("JOB","LIVE")) topPad else 0f
        action(231,451+inset.toInt(),34,26,t("prefs.short"),0) {
            heldDir = null
            settings = true
            notice = ""
            rebuildButtons()
        }
        // 音乐左边：语言（简 → 繁 → EN 轮流切换，记住选择）
        buttons.add(Btn(Rectangle(195f,451f+inset,32f,26f), I18n.lang.short, 0) { switchLang() })
        // 左上角：导出报错日志（存到手机「下载/AI训练师」并打开分享）
        if (platform != null) {
            buttons.add(Btn(Rectangle(5f,451f+inset,34f,26f), t("btn.log"), 0) { platform.exportLog() })
        }
        if (preview) {
            previewButtons()
            return
        }
        guide?.let {
            guideButtons(it)
            return
        }
        if (archive.isNotEmpty()) {
            momentButtons(archive[page], true)
            return
        }
        if (premiere) {
            buttons.add(Btn(Rectangle(20f, 68f, 230f, 46f), t(if (scene == "CREATE") "live.start" else "live.resume"), 2) {
                premiere = false
                rebuildButtons()
            })
            val unlocked = questIdx > 1 && scene == "MAP"
            buttons.add(Btn(Rectangle(20f, 25f, if (unlocked) 110f else 230f, 34f), t("lab")) { openPreview() })
            if (unlocked) buttons.add(Btn(Rectangle(140f, 25f, 110f, 34f), t("live.archive")) { openArchive() })
            return
        }
        when (scene) {
            "CREATE" -> {
                buttons.add(Btn(Rectangle(199f, 8f, 63f, 32f), t("lab"), 0) { openPreview() })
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
                val tk = talk
                val ch = choice
                val card = sceneCard
                if (teamView) {
                    addTeamButtons()
                } else if (card != null) {
                    // 场景卡：走进去 / 先不去
                    buttons.add(Btn(Rectangle(16f, 108f, 238f, 34f), t(if (card.boss != null) "scene.enterBoss" else "scene.enter"), 2) {
                        sceneCard = null
                        startQuest(card)
                    })
                    buttons.add(Btn(Rectangle(16f, 66f, 238f, 32f), t("scene.notNow"), 1) {
                        sceneCard = null
                        if (Story.walkable(Story.tile(px, py + 1)) && npcAt(px, py + 1) == null) py += 1
                        saveProgress()
                        rebuildButtons()
                    })
                } else if (tk != null) {
                    // 对话中：点屏幕或「继续」翻下一句
                    buttons.add(Btn(Rectangle(16f, 40f, 238f, 60f), t("btn.next"), 1) { nextStep() })
                    buttons.add(Btn(Rectangle(SX, SY, SW, SH), "", -1) { nextStep() })
                } else if (ch != null) {
                    ch.options.forEachIndexed { i, opt ->
                        buttons.add(Btn(Rectangle(16f, 108f - i * 38f, 238f, 32f), opt(), 1) {
                            choice = null
                            ch.pick(i)
                            nextStep()
                        })
                    }
                } else {
                    action(179,400+topPad.toInt(),79,34,t(if(curQuest()==null) "guide.SEASON" else "guide.go"),2) {
                        followQuest()
                    }
                    action(9,400+topPad.toInt(),166,34,"",-1) { followQuest() }
                    action(10,359+topPad.toInt(),62,29,t("guide.SEASON"),0) { openGuide(Guide.SEASON) }
                    if (questIdx>1) action(76,359+topPad.toInt(),48,29,t("live.archive"),0) { openArchive() }
                    fun dock(i: Int,label: String,press: ()->Unit) =
                        action(3+53*i,6-topPad.toInt(),52,50,label,10+i,press)
                    dock(0,t("nav.cards")) { openGuide(Guide.CARDS) }
                    dock(1,t("nav.hunt")) { openGuide(Guide.HUNT) }
                    dock(2,t("btn.team")) {
                        if(party.isEmpty()) { message=t("guide.need") }
                        else {
                            teamView=true
                            teamSel=-1
                            teamPage=0
                            message=t("team.hint")
                            rebuildButtons()
                        }
                    }
                    dock(3,t("lab")) { openPreview() }
                    dock(4,t("spar")) {
                        if(party.isEmpty()) message=t("guide.need")
                        else {
                            val rival=previewIds.filter { it!=party[activeIdx].def.id }.random()
                            runScript(listOf(Step.Fight(rival,teamLv,null,side=true) {
                                t("side.in",cardName(rival))
                            }))
                        }
                    }
                }
            }
            "BATTLE" -> {
                if (battleMenu == "JOB") {
                    projectButtons()
                } else if (battleMenu == "SWAP") {
                    switchButtons()
                } else if (battleMenu == "LIVE") {
                    momentButtons(requireNotNull(moment), false)
                } else if (battleMenu == "MAIN") {
                    buttons.add(Btn(Rectangle(16f, 104f, 116f, 36f), t("btn.fight"),2) { endIntro(); battleMenu = "FIGHT"; rebuildButtons() })
                    buttons.add(Btn(Rectangle(138f, 104f, 116f, 36f), t("btn.bag")) { endIntro(); battleMenu = "BAG"; rebuildButtons() })
                    action(16,62,116,36,t("btn.switch")) { endIntro(); battleMenu = "SWAP"; rebuildButtons() }
                    if (!projectUsed && party[activeIdx].status != "ban" && project() != null) {
                        action(16,20,116,36,t("job.title"),2) {
                            endIntro()
                            projectSize = 1
                            battleMenu = "JOB"
                            rebuildButtons()
                        }
                    }
                    action(138,20,116,36,t("combat.speed",if (fast) 2 else 1),0) {
                        fast = !fast
                        Gdx.app.getPreferences("ai_trainer_save").putBoolean("speed", fast).flush()
                        rebuildButtons()
                    }
                    buttons.add(Btn(Rectangle(138f, 62f, 116f, 36f), t("btn.run")) {
                        storyLose(t("battle.giveUp", playerName))
                    })
                } else if (battleMenu == "FIGHT" || battleMenu == "ARTS") {
                    val def = party[activeIdx].def
                    val rank = rankOf(def.id)
                    val book = battleMenu == "ARTS"
                    fun cell(pos: Int, label: String, style: Int, press: () -> Unit) =
                        action(16+pos%2*122,114-pos/2*35,116,32,label,style,press)
                    fun option(pos: Int, idx: Int, prefix: String = "") {
                        val sk = selected(def,idx)
                        val q = battleQuote(def.id,sk.id)
                        val cost = if (q.local) t("local") else "$" + Market.money(q.fee)
                        val label = prefix + skillName(def,sk) + "\n" + cost + " · " + t("fx.${q.move.effect}")
                        cell(pos,label,if(sk.id=="signature") 2 else 1) { chooseMove(idx) }
                    }
                    if (book) {
                        for (i in 0..3) {
                            val learned = rank-bookPage*4-i
                            if (learned >= 0) option(i,def.skills.size+learned,"T$learned · ")
                        }
                        if (rank >= 4) {
                            val pages = rank/4+1
                            for (j in 0..1) cell(4+j, (if(j==0) "◀  " else "▶  ")+"${bookPage+1} / $pages",0) {
                                bookPage = (bookPage + if (j==0) -1 else 1).mod(pages)
                                rebuildButtons()
                            }
                        }
                    } else {
                        for (i in def.skills.indices) option(i,i)
                        cell(5,t("arts")+" ×${rank+1}\n"+technique(def,rank).name,1) {
                            bookPage = 0
                            battleMenu = "ARTS"
                            rebuildButtons()
                        }
                    }
                    action(16,10,116,30,t("effort.${market.effort}"),2) {
                        market.effort = (market.effort+1)%4
                        rebuildButtons()
                    }
                    action(138,10,116,30,t("btn.back"),0) {
                        battleMenu = if (book) "FIGHT" else "MAIN"
                        rebuildButtons()
                    }
                } else if (battleMenu == "BAG") {
                    buttons.add(Btn(Rectangle(16f, 104f, 238f, 36f), t("btn.drink", drinks)) {
                        battleMenu = "MAIN"; drink(); if (scene == "BATTLE") rebuildButtons()
                    })
                    buttons.add(Btn(Rectangle(16f, 62f, 238f, 36f), t("btn.back")) { battleMenu = "MAIN"; rebuildButtons() })
                }
            }
            "END" -> {
                buttons.add(Btn(Rectangle(65f, 100f, 140f, 38f), t("btn.again"), 2) {
                    // 再来一集：消费清零、全队回满，主线进度保留
                    episode++
                    totalSpend = 0
                    fraction = 0L
                    party.forEach { it.hp = it.hpMax }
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

    // ==================== 队伍画面（出战 6 个 + 候补） ====================

    private val TEAM_PAGE = 6

    private fun teamInfo(m: Mon): String {
        val id = m.def.id
        if (id in Support.ids) return t("local") + " T" + rankOf(id) + "  HP ${m.hp}/${m.hpMax}\n" + t("support.$id")
        val q = market.quote(id, "signature")
        return "${q.model} · T${q.tier}\nHP ${m.hp}/${m.hpMax}   $" + Market.money(market.spent(id))
    }

    private fun addTeamButtons() {
        fun cell(i: Int, top: Float) = Rectangle(SX + 6f + (i % 2) * 118f, top - (i / 2) * 28f, 112f, 24f)
        party.forEachIndexed { i, m ->
            buttons.add(Btn(cell(i, 362f), if (m.def.id in Support.ids) "+ " + name(m) else name(m), if (teamSel == i) 2 else 1) {
                if (teamSel == i) {
                    teamSel = -1
                    message = t("team.hint")
                } else {
                    teamSel = i
                    message = teamInfo(m)
                }
                rebuildButtons()
            })
        }
        val pages = max(1, (bench.size + TEAM_PAGE - 1) / TEAM_PAGE)
        teamPage = teamPage.coerceIn(0, pages - 1)
        bench.drop(teamPage * TEAM_PAGE).take(TEAM_PAGE).forEachIndexed { k, m ->
            buttons.add(Btn(cell(k, 262f), if (m.def.id in Support.ids) "+ " + name(m) else name(m), 0) {
                val sel = teamSel
                when {
                    sel in party.indices -> {
                        val out = party[sel]
                        party[sel] = m
                        bench[bench.indexOf(m)] = out
                        message = t("team.swapped", name(m), name(out))
                    }
                    party.size < 6 -> {
                        bench.remove(m)
                        party.add(m)
                        message = t("team.toParty", name(m))
                    }
                    else -> message = t("team.full")
                }
                teamSel = -1
                activeIdx = activeIdx.coerceIn(0, max(0, party.size - 1))
                saveProgress()
                rebuildButtons()
            })
        }
        if (pages > 1) {
            buttons.add(Btn(Rectangle(16f, 112f, 60f, 30f), "◀", 0) { teamPage = (teamPage + pages - 1) % pages; rebuildButtons() })
            buttons.add(Btn(Rectangle(194f, 112f, 60f, 30f), "▶", 0) { teamPage = (teamPage + 1) % pages; rebuildButtons() })
        }
        buttons.add(Btn(Rectangle(82f, 112f, 106f, 30f), t("team.out"), 1) {
            val sel = teamSel
            if (sel !in party.indices) {
                message = t("team.hint")
            } else if (party.size <= 1) {
                message = t("team.last")
            } else {
                val m = party.removeAt(sel)
                bench.add(m)
                message = t("team.toBench", name(m))
                teamSel = -1
                activeIdx = activeIdx.coerceIn(0, max(0, party.size - 1))
                saveProgress()
            }
            rebuildButtons()
        })
        buttons.add(Btn(Rectangle(16f, 70f, 238f, 32f), t("team.done"), 2) {
            teamView = false
            teamSel = -1
            saveProgress()
            message = t("msg.mapHint", playerName)
            rebuildButtons()
        })
    }

    /** 队伍画面：屏幕里画两个标题，按钮由 addTeamButtons 放；提示文字写在按钮下面 */
    private fun drawTeam() {
        studioLights()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(10f,301f,250f,113f,hud.panel,12f)
        hud.pill(10f,149f,250f,150f,hud.panel,12f)
        shapes.end()
        batch.begin()
        hud.label(t("team.title")+"  ${party.size}/6",45f,465f,145f,hud.mint,15f)
        for((i,m) in party.withIndex()) display(m.def.id,32f+i*41,389f,55f,43f)

        val pages = max(1, (bench.size + TEAM_PAGE - 1) / TEAM_PAGE)
        val benchTitle = t("team.bench", bench.size) + if (pages > 1) "  ${teamPage + 1}/$pages" else ""
        hud.label(benchTitle,SX,294f,SW,hud.amber,11f)
        if (bench.isEmpty()) {
            font.color = Color.LIGHT_GRAY
            font.draw(batch, t("team.empty"), SX, 262f, SW, Align.center, true)
        }
        font.color = Color.WHITE
        hud.paragraph(message,18f,65f,234f,54f,11f)
        batch.end()
    }

    // ==================== 画面 ====================

    override fun render() = renderFrame(min(Gdx.graphics.deltaTime, 0.1f))

    internal fun renderFrame(dt: Float) {
        animT += dt
        if (settings) {
            Gdx.gl.glClearColor(0f,0f,0f,1f)
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
            viewport.apply()
            shapes.projectionMatrix = cam.combined
            batch.projectionMatrix = cam.combined
            drawSettings()
            drawButtons()
            return
        }
        cast?.let {
            val strong = it.signature != null || it.move.effect == "finale"
            val packed = if (it.move.fx in listOf("plan","mesh","node","wave","orbit","pages")) 1 else 0
            val pitch = .91f + (it.move.variant % 5) * .034f + market.effort * .016f
            fun note(stage: String, fallback: String, level: Float) {
                val key = "${it.actor}_$stage"
                cue(if (key in cues) key else fallback,level,pitch)
            }
            val before = it.time
            if (before == 0f) note(if (strong || packed==1) "chord" else "draw","rise",if (strong) .43f else .34f)
            val finished = it.advance(if (fast && !preview) dt * 2f else dt)
            if (before < .62f && it.time >= .62f) {
                val block = it.damage == 0 || it.move.effect == "guard"
                note(if (strong || (!block && packed==0)) "accent" else "touch",
                    if (block) "block" else "hit",if (strong) .53f else .42f)
            }
            if (finished) {
                cast = null
                it.finish()
            }
        }
        if (shakeT > 0f) shakeT = max(0f, shakeT - dt)
        if (stepBob > 0f) stepBob = max(0f, stepBob - dt)
        tickWalk(dt)
        val delta=(heading-shownHeading+540f)%360f-180f
        shownHeading=(shownHeading+delta*(1f-kotlin.math.exp(-18f*dt))+360f)%360f
        heldDir?.let { (hx, hy) ->
            heldT -= dt
            if (heldT <= 0f) { heldT = 0.16f; movePlayer(hx, hy) }
        }
        if (introT > 0f) {
            introT -= dt
            if (introT <= 0f) { introT = 0.001f; endIntro() }
        }

        Gdx.gl.glClearColor(0f, 0f, 0f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        viewport.apply()
        shapes.projectionMatrix = cam.combined
        batch.projectionMatrix = cam.combined

        if (scene == "BATTLE") {
            party.getOrNull(activeIdx)?.let {
                val hp = it.hp.toFloat() / it.hpMax
                allyTrail = if (lastAlly !== it) hp else max(hp, allyTrail - dt * .78f)
                lastAlly = it
            }
            foe?.let {
                val hp = it.hp.toFloat() / it.hpMax
                foeTrail = if (lastFoe !== it) hp else max(hp, foeTrail - dt * .78f)
                lastFoe = it
            }
        }
        when {
            guide != null && !preview -> drawGuide(requireNotNull(guide))
            archive.isNotEmpty() -> drawMoment(archive[page], true)
            premiere && !preview -> drawPremiere()
            scene == "BATTLE" && battleMenu == "JOB" -> drawProject()
            scene == "BATTLE" && battleMenu == "LIVE" -> drawMoment(requireNotNull(moment), false)
            else -> {
                if(!mapOpen && (preview || scene!="BATTLE")) drawBackdrop()
                if (preview) renderPreview() else when (scene) {
                    "CREATE" -> renderCreate()
                    "MAP" -> renderMap()
                    "BATTLE" -> renderBattle()
                    else -> renderEnd()
                }
            }
        }
        drawButtons()
    }

    private var archivePick: Int? = null

    private enum class Guide { CARDS, HUNT, SEASON }
    private var guide: Guide? = null
    private var sheet = 0
    private var inspectId: String? = null
    private var challenge: Story.Quest? = null
    private val record = SeasonRecord()
    private val path = ArrayDeque<Campaign.Cell>()
    private var walkTime = 0f
    private val roster by lazy {
        (Campaign.starters + listOf("gpt", "deepseek", "claude", "grok", "gemini", "minimax") +
            previewIds.sortedBy { it in Support.ids }).distinct()
    }

    private fun action(x: Int, y: Int, w: Int, h: Int, label: String, style: Int = 1, click: () -> Unit) {
        buttons.add(Btn(Rectangle(x.toFloat(), y.toFloat(), w.toFloat(), h.toFloat()), label, style, onClick = click))
    }

    private fun openGuide(tab: Guide?) {
        heldDir = null
        guide = tab
        sheet = 0
        inspectId = null
        challenge = null
        rebuildButtons()
    }

    private fun follow(x: Int, y: Int) {
        openGuide(null)
        path.clear()
        path.addAll(Campaign.route(Campaign.Cell(px, py), Campaign.Cell(x, y), questIdx, ::recruited))
        walkTime = stepBob
        message = t(if (path.isEmpty()) "guide.blocked" else "guide.walk")
    }

    private fun followQuest() {
        val q = curQuest()
        if (q == null) openGuide(Guide.SEASON) else follow(q.atX, q.atY)
    }

    private fun tickWalk(dt: Float) {
        if (path.isEmpty()) return
        if (scene != "MAP" || storyBusy() || preview || guide != null || archive.isNotEmpty()) {
            path.clear()
            return
        }
        walkTime -= dt
        if (walkTime > 0f) return
        walkTime += stepDuration
        val next = path.removeFirst()
        val dx = next.x - px
        val dy = next.y - py
        if (kotlin.math.abs(dx) + kotlin.math.abs(dy) != 1) {
            path.clear()
            return
        }
        movePlayer(dx, dy)
        // Carry the frame remainder across tiles so the camera never pauses between steps.
        if (px==next.x && py==next.y) stepBob=walkTime
        if (storyBusy() || next.x != px || next.y != py) path.clear()
    }

    private fun source(id: String) = Story.NPCS.firstOrNull { it.recruit && it.id == id && npcVisible(it) }
    private fun cardHint(id: String): String {
        val npc = source(id)
        val chapter = Story.QUESTS.indexOfFirst { Campaign.reward(it, starter) == id }
        return when {
            party.any { it.def.id == id } -> t("guide.deployed")
            recruited(id) -> t("guide.reserve")
            npc != null -> t("region.${Story.regionAt(npc.x,npc.y)}")
            chapter >= 0 -> t("guide.story", chapter+1)
            else -> t("guide.later", Story.NPCS.first { it.id == id }.fromQ)
        }
    }

    private fun guideButtons(tab: Guide) {
        val id = inspectId
        val q = challenge
        if (id != null) {
            val npc = source(id)
            if (npc != null) action(16,94,238,38,t("guide.find",cardName(id)),2) { follow(npc.x,npc.y) }
            else if (!recruited(id) && curQuest() != null) action(16,94,238,38,t("guide.go"),2) { followQuest() }
            else if (recruited(id)) action(16,94,238,38,t("btn.team"),2) {
                guide = null
                inspectId = null
                teamView = true
                teamPage = maxOf(0, bench.indexOfFirst { it.def.id == id }) / TEAM_PAGE
                teamSel = party.indexOfFirst { it.def.id == id }
                message = party.getOrNull(teamSel)?.let { teamInfo(it) } ?: t("team.hint")
                rebuildButtons()
            }
            action(16,44,116,38,t("guide.demo")) {
                previewIndex = previewIds.indexOf(id)
                previewRank = rankOf(id)
                openPreview()
            }
            action(138,44,116,38,t("btn.back"),0) { inspectId = null; rebuildButtons() }
            return
        }
        if (q != null) {
            action(16,90,238,40,t("guide.accept"),2) {
                val rival = Campaign.replayBoss(q, starter, teamLv)
                guide = null
                challenge = null
                runScript(listOf(Step.Fight(rival.foe, rival.lv, rival, true, q.id) {
                    t("side.in",cardName(rival.foe))
                }))
            }
            action(16,40,238,36,t("btn.back"),0) { challenge = null; rebuildButtons() }
            return
        }
        Guide.entries.forEachIndexed { i, mode ->
            action(15+i*81,392,78,28,t("guide.${mode.name}"),if (tab == mode) 2 else 0) { openGuide(mode) }
        }
        val pages = (roster.size + 5) / 6
        when (tab) {
            Guide.CARDS -> {
                roster.drop(sheet*6).take(6).forEachIndexed { i, card ->
                    action(15+i%2*123, 282-i/2*108,117,101,"",-1) { orbitAngle=0f; inspectId = card; rebuildButtons() }
                }
                for (delta in listOf(-1,1)) action(if (delta < 0) 15 else 183,17,72,34,if (delta<0) "◀" else "▶",0) {
                    sheet = (sheet + delta).mod(pages)
                    rebuildButtons()
                }
            }
            Guide.HUNT -> if (party.isNotEmpty()) Wild.all.forEachIndexed { i, b ->
                if (field.available(b)) action(15,338-i*44,240,40,"",-1) { follow(b.x,b.y) }
            }
            Guide.SEASON -> Story.QUESTS.drop(1).forEachIndexed { i, quest ->
                if (questIdx > i+1) action(15,344-i*38,240,34,"",-1) { challenge = quest; rebuildButtons() }
            }
        }
        action(94,17,82,34,t("btn.back"),1) { openGuide(null) }
    }

    private fun drawGuide(tab: Guide) {
        studioLights()
        inspectId?.let { drawProfile(it); return }
        challenge?.let { drawChallenge(it); return }
        val count = party.size + bench.size
        batch.begin()
        hud.label(t("guide.title"),44f,466f,150f,Color.WHITE,14f)
        val stats = when (tab) {
            Guide.CARDS -> t("guide.count",count,roster.size,sheet+1,(roster.size+5)/6)
            Guide.HUNT -> if (party.isEmpty()) t("guide.need") else t("guide.wild",field.wins,rankOf("suno"))
            Guide.SEASON -> t("guide.stats",questIdx,Story.QUESTS.size,record.medals.size,record.victories)
        }
        hud.label(stats,15f,437f,240f,hud.mint,11f)
        batch.end()
        when (tab) {
            Guide.CARDS -> roster.drop(sheet*6).take(6).forEachIndexed { i, id ->
                val x = 15f + i%2 * 123f
                val y = 282f - i/2 * 108f
                val own = recruited(id)
                val accent = market.profiles.getValue(id).color
                shapes.begin(ShapeRenderer.ShapeType.Filled)
                hud.plate(x,y,117f,101f,if(own) accent else hud.line,hud.panel)
                shapes.rect(x+3f,y+28f,111f,69f,hud.deep,hud.raised,hud.dusk,hud.deep)
                shapes.color = if (own) accent else hud.line
                shapes.circle(x+53f,y+60f,30f,48)
                shapes.color = hud.panel
                shapes.circle(x+53f,y+60f,28.5f,48)
                hud.pill(x+83f,y+76f,30f,19f,if (own) accent else hud.line)
                shapes.end()
                batch.begin()
                display(id,x+50f,y+28f,68f,70f)
                hud.label(if (own) "T${rankOf(id)}" else "?",x+83f,y+86f,30f,if(own) hud.deep else Color.WHITE,10f)
                hud.label(cardName(id),x+3f,y+19f,111f,Color.WHITE,11f)
                hud.label(cardHint(id),x+3f,y+7.5f,111f,if(own) hud.mint else hud.muted,8.5f)
                batch.end()
            }
            Guide.HUNT -> Wild.all.forEachIndexed { i,b ->
                val y = 338f-i*44f
                val open = field.available(b) && party.isNotEmpty()
                shapes.begin(ShapeRenderer.ShapeType.Filled)
                hud.plate(15f,y,240f,40f,if(open) b.color else hud.line,hud.panel)
                if(!rig || !stage.ready) Wild.draw(shapes,b,37f,y+5f,11f,animT)
                shapes.end()
                if(rig) stage.draw(b.id,37f,y+4f,31f,animT,12f)
                batch.begin()
                hud.label(cardName(b.id)+"   Lv"+b.level(teamLv),60f,y+27f,114f,Color.WHITE,11f,Align.left)
                hud.label(t("region.${Story.regionAt(b.x,b.y)}"),60f,y+12f,115f,hud.muted,9f,Align.left)
                hud.label(if (open) t("guide.track") else if (party.isEmpty()) "—" else t("guide.wait",field.remaining(b)),
                    176f,y+20f,71f,if (open) hud.mint else hud.muted,10f)
                batch.end()
            }
            Guide.SEASON -> {
                Story.QUESTS.drop(1).forEachIndexed { i,q ->
                    val y = 344f - i*38f
                    val open = questIdx > i+1
                    val won = q.id in record.medals
                    val color = if (won) hud.amber else if(open) hud.mint else hud.line
                    shapes.begin(ShapeRenderer.ShapeType.Filled)
                    hud.plate(15f,y,240f,34f,color,hud.panel)
                    hud.pill(20f,y+6f,24f,22f,color)
                    shapes.end()
                    batch.begin()
                    hud.label((i+1).toString(),20f,y+17f,24f,if(open) hud.deep else Color.WHITE,11f)
                    hud.label(if (open) t("live.${q.id}.title") else "???",50f,y+17f,143f,Color.WHITE,10f,Align.left)
                    hud.label(t(if(won) "guide.gold" else if(open) "guide.rematch" else "guide.locked"),195f,y+17f,55f,if(open) color else hud.muted,9f)
                    batch.end()
                }
                batch.begin()
                hud.label(t("guide.seasonHint"),12f,65f,246f,hud.muted,9f)
                batch.end()
            }
        }
    }

    private fun drawProfile(id: String) {
        val rank = rankOf(id)
        val p = market.profiles.getValue(id)
        val q = battleQuote(id,"signature")
        val next = Market.gates.getOrNull(rank+1)
        val start = Market.gates[rank] * Market.USD
        val progress = if (q.local) rank / 11f else if (next == null) 1f else
            (market.spent(id)-start).toFloat() / (next*Market.USD-start)
        batch.begin()
        hud.label(cardName(id),44f,466f,150f,p.color,15f)
        val place = Story.NPCS.firstOrNull { it.id == id }
        drawBg(place?.let { Story.regionAt(it.x,it.y) } ?: "premiere",0f,260f,VW,182f)
        display(id,135f,279f,164f,195f,orbitAngle-10f)
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.plate(14f,143f,242f,134f,p.color,hud.panel)
        hud.pill(21f,264f,135f,24f,p.color)
        hud.pill(25f,182f,220f,5f,hud.deep)
        hud.pill(25f,182f,220f*progress.coerceIn(0f,1f),5f,p.color)
        shapes.end()
        batch.begin()
        if(rig && stage.ready) hud.label(t("model.drag"),152f,276f,104f,hud.mint,9.5f)
        hud.label(cardHint(id),25f,276f,127f,hud.deep,10f)
        hud.label("T$rank   "+q.model,25f,246f,220f,Color.WHITE,13f)
        hud.label(skillName(cards.getValue(id),cards.getValue(id).skills.last()),24f,224f,222f,p.color,12f)
        hud.label(if (q.local) t("support.$id") else "$"+Market.money(market.spent(id))+
            (next?.let { "  /  $$it" } ?: "  MAX"),24f,202f,222f,hud.amber,10f)
        val hint = when {
            next == null -> t("lab.max")
            q.local -> t("lab.support")
            else -> t("guide.next",I18n.opt("signature.$id.${rank+1}") ?: p.titles[rank+1])
        }
        hud.label(hint,23f,162f,224f,hud.muted,10f)
        batch.end()
    }

    private fun drawChallenge(q: Story.Quest) {
        val b = Campaign.replayBoss(q,starter,teamLv)
        batch.begin()
        hud.label(t("guide.rematch"),44f,466f,150f,hud.amber,13f)
        drawBg(Story.regionAt(q.atX,q.atY),0f,263f,VW,178f)
        display(b.foe,135f,274f,168f,174f)
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.plate(14f,145f,242f,129f,hud.amber,hud.panel)
        shapes.end()
        batch.begin()
        hud.label(t("live.${q.id}.title"),23f,250f,224f,Color.WHITE,13f)
        hud.label(cardName(b.foe)+"    Lv${b.lv}",23f,222f,224f,hud.coral,12f)
        hud.paragraph(t("guide.rules"),25f,204f,220f,51f,11f)
        batch.end()
    }

    private fun openArchive() {
        heldDir = null
        archive = MarketMoment.unlocked(questIdx, starter)
        page = archive.lastIndex
        archivePick = null
        rebuildButtons()
    }

    private fun momentButtons(beat: MarketMoment, replay: Boolean) {
        val key = "live.${beat.id}"
        beat.options.forEachIndexed { i, tactic ->
            val caption = t("$key.pick$i") + "\n" + t("live.${tactic.name}")
            buttons.add(Btn(Rectangle(16f, 105f - i * 46f, 238f, 40f), caption,
                if (replay && archivePick == i) 2 else 1) {
                if (replay) archivePick = i
                else beat.choose(i)?.let {
                    battleMenu = "MAIN"
                    playerAttack(pendingSkill, it)
                }
                rebuildButtons()
            })
        }
        if (replay && archive.size > 1) {
            for (delta in listOf(-1, 1)) {
                buttons.add(Btn(Rectangle(if (delta < 0) 16f else 184f, 18f, 70f, 30f),
                    if (delta < 0) "◀" else "▶", 0) {
                    page = (page + delta).mod(archive.size)
                    archivePick = null
                    rebuildButtons()
                })
            }
        }
        buttons.add(Btn(Rectangle(95f, 18f, 80f, 30f), t("btn.back"), 0) {
            if (replay) archive = emptyList() else {
                battleMenu = if (order == null) "FIGHT" else "JOB"
                order = null
            }
            rebuildButtons()
        })
    }

    private fun studioLights() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.rect((VW-cam.viewportWidth)/2,-pad,cam.viewportWidth,VH+2*pad,hud.deep,hud.panel,hud.dusk,hud.deep)
        stars.forEach { (x, y, b) ->
            val glow = .55f + .3f * sin(animT * 1.8f + x)
            shapes.setColor(.45f * glow, .85f * glow, glow, 1f)
            shapes.circle(x, (y + animT * (1f + 3f * b)) % VH, .2f + b * .46f, 8)
        }
        shapes.end()
    }

    private val clearInk=Color(.04f,.06f,.14f,0f)
    private fun shade(y: Float,h: Float,down: Boolean) {
        val a=if(down) clearInk else hud.deep
        val b=if(down) hud.deep else clearInk
        shapes.rect(0f,y,VW,h,a,a,b,b)
    }

    private fun drawPremiere() {
        studioLights()
        batch.begin()
        drawBg("premiere",0f,112f,VW,368f+pad)
        batch.end()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shade(308f,172f+pad,true)
        shade(112f,182f,false)
        for(i in 0..4) {
            shapes.setColor(.02f,.03f,.11f,.19f)
            shapes.ellipse(19f+5*i,148f+i,232f-i*10,36f-i*2,64)
        }
        shapes.end()
        val center=party.getOrNull(activeIdx)?.def?.id ?: "doubao"
        val sides=listOf("gpt","claude","qianwen").filter { it!=center }
        batch.begin()
        display(sides[0],56f,183f,121f,95f,27f)
        display(sides[1],214f,181f,128f,95f,-25f)
        display(center,135f,154f,160f,134f,7f)
        val peak=topPad
        hud.label("S 0 1    /    2 0 2 2 – 2 0 2 6",45f,464f+peak,144f,hud.mint,9f)
        hud.label(t("app.title"),9f,411f+peak*.58f,252f,hud.deep,39f)
        hud.label(t("app.title"),9f,414f+peak*.58f,252f,Color.WHITE,39f)
        hud.label(t("live.tag"),18f,377f+peak*.58f,234f,hud.amber,13f)
        hud.label(t("q.label")+"  /  "+questTitle(),17f,132f,236f,hud.mint,11f)
        hud.label(t("disclaimer"),12f,10f,246f,hud.muted,8.5f)
        batch.end()
    }

    private fun drawMoment(beat: MarketMoment, replay: Boolean) {
        val key = "live.${beat.id}"
        val quest = Story.QUESTS.first { it.id == beat.id }
        val pick = if (replay) archivePick else null
        studioLights()
        batch.begin()
        drawBg(Story.regionAt(quest.atX, quest.atY), 0f, 243f, VW, 168f)
        display(beat.speaker,173f,267f,143f,174f)
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(13f, 382f, 83f, 21f, hud.deep)
        shapes.color = if (replay) hud.mint else hud.coral
        shapes.circle(24f, 392.5f, 2.9f + .7f * sin(animT * 5f), 18)
        hud.plate(12f, 185f, 246f, 83f, hud.mint, hud.panel)
        hud.pill(20f, 257f, 100f, 21f, hud.mint)
        shapes.color = hud.line
        for (i in 0..11) {
            val h = 5f + 4f * sin(i * 2.8f + animT * 4f)
            shapes.rect(208f + i * 3.4f, 252f - h / 2f, 1.8f, h)
        }
        shapes.end()
        batch.begin()
        hud.label(if (replay) t("live.archive") + "  ${page + 1}/${archive.size}" else t("live.label"),
            44f, 466f, 150f, hud.mint, 11f)
        hud.label(t("$key.title"), 12f, 435f, 246f, Color.WHITE, 17f)
        hud.label(if (replay) "REPLAY" else "LIVE", 31f, 393f, 58f, Color.WHITE, 10f)
        hud.label(cardName(beat.speaker), 24f, 267f, 92f, hud.deep, 11f)
        hud.paragraph(t(if (pick == null) "$key.ask" else "$key.end$pick"), 23f, 247f, 224f, 55f, 12f)
        if (replay) {
            hud.label(t("live.free"), 16f, 165f, 238f, hud.amber, 10f)
        } else {
            val def = party[activeIdx].def
            val sk = selected(def,pendingSkill)
            val q = battleQuote(def.id, sk.id)
            val cost = order?.let { t("job.billed",it.times,Market.money(it.fee)) } ?: quoteLine(q)
            hud.label(skillName(def, sk) + "   " + cost, 14f, 171f, 242f, hud.amber, 10f)
            hud.label(t(if (order == null) "live.confirm" else "job.confirm"), 14f, 156f, 242f, hud.muted, 9f)
        }
        batch.end()
    }

    private fun drawBackdrop() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.rect((VW-cam.viewportWidth)/2,-pad,cam.viewportWidth,VH+2*pad,hud.deep,hud.panel,hud.dusk,hud.deep)
        stars.forEach { (x,y,b) ->
            val tw = .4f + .24f * sin(animT*1.4f + x)
            shapes.setColor(tw*.7f, tw*.84f, tw, 1f)
            shapes.circle(x,y,.18f + b*.43f,8)
        }
        hud.plate(SX-4f,SY-4f,SW+8f,SH+8f,hud.line,hud.deep)
        if (!preview && scene != "CREATE") hud.pill(if (scene == "BATTLE") 16f else 101f,417f,
            if (scene == "BATTLE") 238f else 68f,15f,hud.raised)
        if (preview || scene == "BATTLE") hud.pill(16f,150f,238f,46f,hud.panel,6f)
        shapes.end()

        batch.begin()
        val title = if (preview) t("lab") else if (scene == "CREATE") t("create.title") else t("app.title")
        hud.label(title, 74f, 465f, 121f, Color.WHITE, 17f)
        val sub = if (preview) name(cards.getValue(previewIds[previewIndex])) else if (scene == "CREATE") t("create.sub") else t("era.${era()}")
        hud.label(sub, SX, 443f, SW, hud.mint, 11f)
        if (!preview && scene == "BATTLE") {
            val target = requireNotNull(foe)
            val sk = target.def.skills[intent]
            val risk = when {
                party[activeIdx].status == "ban" -> t("combat.ban")
                shield -> t("combat.guard")
                else -> incoming(sk)
            }
            hud.label(t("combat.intent",turn+1,skillName(target.def,sk),risk),19f,425f,232f,
                if (dangerous() || shield) hud.amber else hud.mint,10f)
        } else if (!preview && scene != "CREATE") hud.label(t("ep.badge", episode),101f,425f,68f,hud.muted,9f)
        if (preview) {
            val id = previewIds[previewIndex]
            val q = previewQuote()
            val casts = market.castsToNext(id, q)
            val estimate = when {
                q.local -> t("lab.support")
                casts == null -> t("lab.max")
                else -> t(if (market.tier(id) == q.tier) "lab.next" else "lab.sim", casts)
            }
            hud.label(t("lab.help"), SX, 425f, SW, hud.muted, 9f)
            hud.label(estimate, 20f, 186f, 230f, hud.amber, 10f)
        } else if (scene == "BATTLE") {
            val id = party[activeIdx].def.id
            val rank = rankOf(id)
            val model = battleQuote(id, party[activeIdx].def.skills.first().id).model
            hud.label(model, 24f, 187f, 190f, hud.mint, 11f, Align.left)
            hud.label("T$rank", 216f, 187f, 30f, hud.amber, 11f, Align.right)
            val next = Market.gates.getOrNull(rank + 1)?.let { " / $$it" } ?: " MAX"
            hud.label(if (id in Support.ids) t("support.$id") else "$" + Market.money(market.spent(id)) + next,
                24f,173f,222f,Color.WHITE,10f,Align.left)
            val budget = t("job.left",Market.money(remaining()))
            hud.label(if (battleMenu == "FIGHT" || battleMenu == "ARTS" || receipt.isEmpty()) budget else receipt,
                24f,159f,222f,hud.muted,9f,Align.left)
        } else if (scene == "MAP" || scene == "END") {
            if (scene == "MAP" && !storyBusy()) {
                hud.label(t("spend.label")+"  $"+bill()+"  /  $"+budgetCap,SX,189f,SW,hud.amber,10f)
            } else {
                hud.label(t("spend.label"), SX, 187f, SW, hud.muted)
                val over = totalSpend >= budgetCap * .75f
                hud.label("$" + bill(), SX, 165f, SW, if (over) hud.coral else hud.amber, 18f)
            }
            hud.label(t("disclaimer"), SX, 9f, SW, hud.muted, 8f)
        }
        batch.end()
    }

    private fun drawShadowText(f: BitmapFont, s: String, x: Float, y: Float, w: Float, c: Color) {
        layout.setText(f, s)
        f.data.setScale(min(1f, (w - 2f) / max(1f, layout.width)))
        f.color = cGoldShadow
        f.draw(batch, s, x + 1f, y - 1f, w, Align.center, false)
        f.color = c
        f.draw(batch, s, x, y, w, Align.center, false)
        f.color = Color.WHITE
        f.data.setScale(1f)
    }

    private fun drawDialog(text: String) {
        layout.setText(font, text, Color.WHITE, DW - 18f, Align.left, true)
        val dh = max(DH, layout.height + 14f)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.plate(DX, DY, DW, dh, hud.line, hud.panel)
        hud.pill(DX+3f,DY+8f,2f,dh-16f,hud.mint)
        shapes.end()
        batch.begin()
        if (scene == "CREATE" || (playerName.isNotBlank() && text.contains(playerName))) {
            font.color = Color.WHITE
            font.draw(batch,text,DX+10f,DY+dh-7f,DW-18f,Align.left,true)
        } else hud.paragraph(text,DX+10f,DY+dh-5f,DW-18f,dh-10f,11f)
        batch.end()
    }

    /** 角色创建和缺失区域背景的星空。 */
    private fun drawSky(x: Float, y: Float, w: Float, h: Float) {
        val low = Color.valueOf("806cd3")
        val high = Color.valueOf("191c48")
        shapes.rect(x, y, w, h, low, low, high, high)
        for (i in 0 until 38) {
            val r = 0.45f + 0.32f * sin(animT * 2f + i)
            shapes.setColor(0.83f, 0.93f, 1f, 1f)
            shapes.circle(x + 4f + (i * 83) % 233, y + 4f + (i * 47) % 198, r, 8)
        }
    }

    private fun drawPlatform(cx: Float, cy: Float, w: Float, h: Float) {
        // Concentric tinted glass rings, with a breathing rim.
        fun disc(scale: Float) {
            shapes.ellipse(cx - w * scale / 2, cy - h * scale / 2, w * scale, h * scale, 64)
        }
        shapes.setColor(0.09f, 0.08f, 0.27f, 0.6f)
        disc(1f)
        shapes.setColor(0.41f, 1f, 0.92f, 0.72f + 0.23f * sin(animT * 3f))
        disc(0.96f)
        shapes.setColor(0.18f, 0.18f, 0.42f, 0.95f)
        disc(0.89f)
        shapes.setColor(0.55f, 0.71f, 1f, 0.36f)
        disc(0.72f)
    }

    private fun renderCreate() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawSky(SX, SY, SW, SH)
        drawPlatform(102f, 286f, 120f, 22f)
        drawPlatform(206f, 292f, 64f, 14f)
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
        avatar(102f,283f,120f,false)
        avatar(206f,290f,61f,true)
        font.color = Color.WHITE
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

    private fun navigate(x: Float,y: Float) {
        if (!stage.ready) {
            val a=(px-7).coerceIn(0,Story.W-15)+((x-SX-1f)/TILE).toInt()
            val b=(py-6).coerceIn(0,Story.H-13)+((SY+SH-y)/TILE).toInt()
            if(Story.walkable(Story.tile(a,b)) && (a!=px || b!=py)) follow(a,b)
            return
        }
        fun close(a: Int,b: Int) = kotlin.math.abs(x-city.x(a.toFloat(),b.toFloat()))<11f &&
            y-city.y(a.toFloat(),b.toFloat()) in -4f..24f
        Story.NPCS.firstOrNull { npcVisible(it) && close(it.x,it.y) }?.let { follow(it.x,it.y); return }
        if(party.isNotEmpty()) Wild.all.firstOrNull { field.available(it) && close(it.x,it.y) }?.let {
            follow(it.x,it.y)
            return
        }
        val cell=city.at(x,y)
        val building=Story.BUILDINGS.firstOrNull { b ->
            b.contains(cell.x,cell.y) || (kotlin.math.abs(x-city.x(b.doorX.toFloat(),b.doorY-1f))<40f &&
                y-city.y(b.doorX.toFloat(),b.doorY-1f) in 0f..49f)
        }
        when {
            building!=null -> if(px!=building.doorX || py!=building.doorY) follow(building.doorX,building.doorY)
            cell.x==px && cell.y==py -> return
            Story.walkable(Story.tile(cell.x,cell.y)) -> follow(cell.x,cell.y)
            else -> message=t("guide.blocked")
        }
    }

    private fun renderMap() {
        if (teamView) { drawTeam(); return }
        if(!mapOpen) {
            when {
                sceneCard!=null -> drawSceneCard(requireNotNull(sceneCard))
                talk!=null -> requireNotNull(talk).let { drawTalk(it.who(),it.art,it.text()) }
                choice!=null -> requireNotNull(choice).let { drawTalk(it.who(),it.art,it.text()) }
            }
            return
        }
        if(!stage.ready) { drawBackdrop(); flatMap(); return }
        val t=(stepBob/stepDuration).coerceIn(0f,1f)
        val x=px+(fromX-px)*t
        val y=py+(fromY-py)*t
        city.draw(stage,x,y)
        fun xx(a: Int,b: Int) = city.x(a.toFloat(),b.toFloat())
        fun yy(a: Int,b: Int) = city.y(a.toFloat(),b.toFloat())
        fun visible(a: Int,b: Int)=xx(a,b) in -22f..292f && yy(a,b) in (53f-topPad)..(449f+topPad)
        val quest=curQuest()
        val beasts=Wild.all.filter { party.isNotEmpty() && field.available(it) && visible(it.x,it.y)
                && (px!=it.x || py!=it.y) }
        val npcs=Story.NPCS.filter { npcVisible(it) && visible(it.x,it.y) }
        val pulse=sin(animT*3.5f)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for((i,cell) in path.withIndex()) {
            shapes.color=if(i==0) hud.amber else Color.WHITE
            shapes.circle(xx(cell.x,cell.y),yy(cell.x,cell.y),2.4f,12)
        }
        fun shadow(a: Float,b: Float,r: Float) {
            shapes.setColor(.07f,.1f,.23f,.38f)
            shapes.ellipse(a-r,b-3f,r*2,7f,24)
        }
        for(n in npcs) shadow(xx(n.x,n.y),yy(n.x,n.y),10f)
        for(b in beasts) shadow(xx(b.x,b.y),yy(b.x,b.y),8f)
        if(quest!=null && visible(quest.atX,quest.atY)) {
            val a=xx(quest.atX,quest.atY)
            val b=yy(quest.atX,quest.atY)
            val tip=b+(if(quest.npc!=null) 34f else 13f)+pulse*1.7f
            shapes.color=hud.deep
            shapes.triangle(a-8,tip+9,a+8,tip+9,a,tip-1)
            shapes.color=hud.amber
            shapes.triangle(a-6,tip+8,a+6,tip+8,a,tip+1)
        }
        shapes.color=hud.amber
        shapes.ellipse(121f,243f,28f,11f,28)
        shadow(135f,249f,13f)
        shapes.end()
        for(b in beasts) stage.draw(b.id,xx(b.x,b.y),yy(b.x,b.y),18f,animT,16f)
        batch.begin()
        for(n in npcs) display(n.art ?: "rival",xx(n.x,n.y),yy(n.x,n.y),29f,24f,14f)
        batch.end()
        if(rig) stage.draw("trainer",135f,249f,35f,animT,shownHeading,custom=trainer,
            stride=sin(t*3.14159f)*(if((px+py)%2==0)1 else -1))
        else { batch.begin(); avatar(135f,249f,35f,facingUp); batch.end() }

        val edge=topPad
        val top=439f+edge
        val low=61f-edge
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val labels=mutableListOf<Triple<String,Float,Float>>()
        for(b in Story.BUILDINGS) {
            val a=xx(b.doorX,b.doorY-1)
            val v=yy(b.doorX,b.doorY-1)+31f
            if(a in 19f..251f && v in (104f-edge)..(354f+edge)) {
                hud.pill(a-35,v-8f,70f,16f,hud.panel)
                labels.add(Triple(t("bld.${b.id}"),a,v))
            }
        }
        shapes.setColor(.04f,.08f,.19f,.96f)
        shapes.rect(0f,top,VW,VH+pad-top)
        shapes.rect(0f,-pad,VW,low+pad)
        hud.pill(7f,396f+edge,256f,42f,hud.panel,9f)
        hud.pill(14f,404f+edge,3f,26f,hud.mint,1.5f)
        hud.pill(8f,low+2f,254f,35f,hud.panel,9f)
        shapes.end()
        batch.begin()
        for((txt,a,v) in labels) hud.label(txt,a-33f,v,66f,Color.WHITE,9f)
        hud.label(t("region."+Story.regionAt(px,py)),43f,465f+edge,72f,Color.WHITE,13f,Align.left)
        hud.label("Lv$teamLv  ·  $"+bill(),118f,465f+edge,72f,hud.amber,10f,Align.right)
        hud.label(t("era.${era()}"),23f,427f+edge,149f,hud.mint,9f,Align.left)
        hud.label(questTitle(),23f,410f+edge,149f,Color.WHITE,11.5f,Align.left)
        val hint=when {
            path.isNotEmpty() -> t("guide.walk")
            message.isBlank() || message==t("guide.walk") || message==t("msg.mapHint",playerName) -> t("nav.walk")
            else -> message
        }
        hud.paragraph(hint,17f,low+33f,236f,28f,10.5f)
        batch.end()
    }

    private fun flatMap() {
        val cols = 15
        val rows = 13
        val cx0 = (px - cols / 2).coerceIn(0, Story.W - cols)
        val cy0 = (py - rows / 2).coerceIn(0, Story.H - rows)
        val shake = if (shakeT > 0f) (Random.nextFloat() - 0.5f) * 3f else 0f
        val ox = SX + 1f + shake
        val top = SY + SH
        fun sx(x: Int) = ox + (x - cx0) * TILE
        fun sy(y: Int) = top - (y - cy0 + 1) * TILE
        val q = curQuest()
        val pulse = 0.5f + 0.5f * sin(animT * 5f)

        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0.14f, 0.32f, 0.16f, 1f)
        shapes.rect(SX, SY, SW, SH)
        for (y in cy0 until cy0 + rows) for (x in cx0 until cx0 + cols) {
            drawTile(Story.tile(x, y), sx(x), sy(y), x, y)
        }
        // 楼：只画看得见的那一截
        for (b in Story.BUILDINGS) {
            val x0 = max(b.x, cx0); val x1 = min(b.x + b.w, cx0 + cols)
            val y0 = max(b.y, cy0); val y1 = min(b.y + b.h, cy0 + rows)
            if (x0 >= x1 || y0 >= y1) continue
            val left = sx(x0); val right = sx(x1); val bottom = sy(y1 - 1); val upper = sy(y0) + TILE
            val wall = Color.valueOf(b.wall)
            val trim = Color.valueOf(b.trim)
            val roof = Color.valueOf(b.roof)
            shapes.rect(left, bottom, right-left, upper-bottom, trim, roof, wall, wall)
            for (yy in y0 until y1) for (xx in x0 until x1) {
                val x = sx(xx)
                val y = sy(yy)
                if (yy == b.y) {
                    shapes.rect(x,y,TILE,TILE,hud.deep,hud.deep,roof,roof)
                    shapes.color = hud.mint
                    shapes.rect(x,y+1f,TILE,1f)
                } else if (xx == b.doorX && yy == b.y+b.h-1) {
                    shapes.color = hud.deep
                    shapes.rect(x+1f,y,14f,15f)
                    for (i in 0..1) shapes.rect(x+2.5f+i*6f,y+1f,5f,11f,hud.raised,hud.panel,trim,wall)
                    shapes.color = hud.amber
                    shapes.rect(x,y+13f,TILE,2f)
                } else {
                    shapes.rect(x+1f,y+2f,14f,13f,hud.raised,hud.deep,roof,hud.panel)
                    if (b.id == "datacenter") {
                        for (i in 0..2) {
                            shapes.color = hud.deep
                            shapes.rect(x+2f,y+3f+i*4f,12f,3f)
                            shapes.color = if ((animT*2f+xx+i).toInt()%3 == 0) hud.amber else hud.mint
                            shapes.rect(x+3f,y+4f+i*4f,2f,1f)
                        }
                    } else if (b.id == "exchange") {
                        for (i in 0..3) {
                            val h = 7f + 4f * sin(animT*2f+xx+1.3f*i)
                            shapes.color = if (i%2 == 0) hud.coral else hud.mint
                            shapes.rect(x+2.5f+i*3f,y+3f,2f,h)
                        }
                    } else {
                        val light = if ((xx*7+yy)%5 == 0) hud.amber else hud.mint
                        shapes.color = light
                        shapes.rect(x+2f,y+12f,12f,1f)
                        shapes.rect(x+2f,y+3f,1f,8f)
                        shapes.color = hud.deep
                        shapes.rect(x+7.5f,y+2f,1f,12f)
                    }
                }
            }
        }
        for ((i, cell) in path.withIndex()) {
            if (cell.x !in cx0 until cx0+cols || cell.y !in cy0 until cy0+rows) continue
            val x = sx(cell.x)+8f
            val y = sy(cell.y)+8f
            shapes.color = hud.deep
            shapes.circle(x,y,2.6f,10)
            shapes.color = if (i == 0) hud.amber else hud.mint
            shapes.circle(x,y,1.8f,10)
        }
        // 主线目标发光
        if (q != null && q.atX in cx0 until cx0 + cols && q.atY in cy0 until cy0 + rows) {
            shapes.setColor(1f, 0.82f, 0.25f, 0.35f + 0.45f * pulse)
            val gx = sx(q.atX); val gy = sy(q.atY)
            shapes.ellipse(gx - 2f, gy - 1f, 20f, 7f, 32)
            val tip = min(top - 37f, gy + 22f + pulse * 2f)
            shapes.setColor(1f, 0.88f, 0.43f, 1f)
            if (tip >= gy+9f) shapes.triangle(gx + 4f, tip + 5f, gx + 12f, tip + 5f, gx + 8f, tip)
        }
        shapes.setColor(0.13f, 0.15f, 0.28f, 0.38f)
        shapes.ellipse(sx(px) + 1f, sy(py), 14f, 4f, 24)
        shapes.setColor(.1f,.27f,.38f,.55f)
        shapes.ellipse(sx(px)-2f,sy(py)-2f,20f,8f,30)
        shapes.color = hud.amber
        shapes.ellipse(sx(px),sy(py),16f,5f,30)
        if (party.isNotEmpty()) for (b in Wild.all) {
            if (b.x !in cx0 until cx0 + cols || b.y !in cy0 until cy0 + rows ||
                !field.available(b) || (px == b.x && py == b.y)) continue
            shapes.setColor(.09f, .08f, .22f, .38f)
            shapes.ellipse(sx(b.x)+1f, sy(b.y), 14f, 4f, 18)
            Wild.draw(shapes, b, sx(b.x)+8f, sy(b.y)+1f, 6f, animT)
        }
        // 路人的影子
        shapes.setColor(0f, 0f, 0f, 0.3f)
        for (n in Story.NPCS) if (npcVisible(n) && n.x in cx0 until cx0 + cols && n.y in cy0 until cy0 + rows) {
            shapes.ellipse(sx(n.x) + 2f, sy(n.y), 12f, 4f)
        }
        shapes.end()

        batch.begin()
        for (n in Story.NPCS) if (npcVisible(n) && n.x in cx0 until cx0 + cols && n.y in cy0 until cy0 + rows) {
            val lift = if (q?.npc == n.id) pulse * 2f else 0f
            val feet = sy(n.y) + 1f + lift
            val sprite = hdArt(n.art) ?: sprites[n.art ?: ""]
            if (sprite != null) drawStanding(sprite, sx(n.x) + 8f, feet, min(24f, top - feet), 16f)
            else rivalAvatar?.draw(batch, sx(n.x) + 8f, feet, min(21f, top - feet))
        }
        val spr = if (facingUp) playerBack else playerFront
        val feet = sy(py) + 1f + 1.4f * sin(stepBob / stepDuration * 3.141593f)
        spr?.draw(batch, sx(px) + 8f, feet, min(27f, top - feet))
        // 楼的招牌
        for (b in Story.BUILDINGS) {
            if (b.y !in cy0 until cy0 + rows) continue
            if (b.x + b.w <= cx0 || b.x >= cx0 + cols) continue
            val w = min(86f, b.w * TILE - 4f)
            val cx = ((sx(b.x) + sx(b.x + b.w)) / 2f).coerceIn(SX + w / 2f, SX + SW - w / 2f)
            hud.label(t("bld.${b.id}"), cx-w/2f, sy(b.y)+8.8f, w, Color.WHITE, 10f)
        }
        batch.end()

        if (sceneCard == null && talk == null && choice == null) drawQuestBanner(q, cx0, cy0, cols, rows, ox, top, pulse)
        Gdx.gl.glDisable(GL20.GL_BLEND)

        val tk = talk
        val ch = choice
        val card = sceneCard
        when {
            card != null -> drawSceneCard(card)
            tk != null -> drawTalk(tk.who(), tk.art, tk.text())
            ch != null -> drawTalk(ch.who(), ch.art, ch.text())
            else -> drawDialog(if (path.isEmpty()) message else t("guide.walk"))
        }
    }

    /** 一个区域的背景图，按比例裁中间铺满 (x, y, w, h)；没有图就不画 */
    private fun drawBg(region: String, x: Float, y: Float, w: Float, h: Float): Boolean {
        val tex = bgs[region] ?: bgs["plaza"] ?: return false
        val tw = tex.width.toFloat()
        val th = tex.height.toFloat()
        var sw = tw
        var sh = tw * h / w
        if (sh > th) { sh = th; sw = th * w / h }
        val sx0 = ((tw - sw) / 2f).toInt()
        val sy0 = ((th - sh) / 2f).toInt()
        batch.draw(tex, x, y, w, h, sx0, sy0, sw.toInt(), sh.toInt(), false, false)
        return true
    }

    /** 场景卡（照网页版 scene.js）：区域背景图 + 年代·地点小字 + 楼名大字 + 一句说明，下面对话框写主线 */
    private fun drawSceneCard(q: Story.Quest) {
        val b = Story.BUILDINGS.firstOrNull { it.doorX == q.atX && it.doorY == q.atY }
        val region = Story.regionAt(q.atX, q.atY)
        batch.begin()
        drawBg(region,0f,189f,VW,255f+topPad)
        batch.end()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0.05f, 0.04f, 0.10f, 0.72f)
        shapes.rect(SX, SY + 50f, SW, 100f)
        shapes.color = cGold
        shapes.rect(SX + 10f, SY + 122f, 2f, 18f)
        shapes.end()
        Gdx.gl.glDisable(GL20.GL_BLEND)
        batch.begin()
        hud.label(t("era.${era()}")+" · "+t("region.$region"), SX+16f,SY+131f,SW-25f,hud.amber,10f,Align.left)
        hud.label(b?.let { t("bld.${it.id}") }.orEmpty(),SX+13f,SY+106f,SW-25f,Color.WHITE,20f,Align.left)
        hud.paragraph(b?.let { t("place.${it.id}") }.orEmpty(),SX+14f,SY+87f,SW-26f,30f,10f)
        batch.end()
        drawDialog(t("q.label") + "  " + questTitle())
    }

    /** 顶部「主线」横条；目标不在屏幕里时，屏幕边上画箭头指过去 */
    private fun drawQuestBanner(q: Story.Quest?, cx0: Int, cy0: Int, cols: Int, rows: Int, ox: Float, top: Float, pulse: Float) {
        val bh = 30f
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = hud.panel
        shapes.rect(SX, SY + SH - bh, SW, bh)
        hud.pill(SX+3f, SY+SH-23f, 34f, 17f, hud.amber)
        if (q != null && (q.atX !in cx0 until cx0 + cols || q.atY !in cy0 + 2 until cy0 + rows - 3)) {
            val cxs = SX + SW / 2f
            val cys = SY + 46f + (SH - bh - 46f) / 2f
            val tx = ox + (q.atX - cx0) * TILE + TILE / 2f
            val ty = top - (q.atY - cy0 + 1) * TILE + TILE / 2f
            var dx = tx - cxs
            var dy = ty - cys
            val len = kotlin.math.sqrt(dx * dx + dy * dy).coerceAtLeast(1f)
            dx /= len; dy /= len
            val hw = SW / 2f - 12f
            val hh = (SH - bh - 46f) / 2f - 8f
            val k = min(if (dx != 0f) hw / kotlin.math.abs(dx) else 9999f, if (dy != 0f) hh / kotlin.math.abs(dy) else 9999f)
            val ax = if (kotlin.math.abs(dx)<.15f) cxs+50f else cxs+dx*k
            val ay = (cys + dy * k).coerceIn(SY + 52f, SY + SH - bh - 8f)
            shapes.color = hud.deep
            shapes.circle(ax,ay,7f+.8f*pulse,24)
            shapes.color = hud.amber
            shapes.triangle(ax + dx * 6f, ay + dy * 6f, ax - dx * 3f - dy * 4f, ay - dy * 3f + dx * 4f, ax - dx * 3f + dy * 4f, ay - dy * 3f - dx * 4f)
        }
        shapes.end()
        batch.begin()
        hud.label(t("q.label"),SX+5f,SY+SH-14f,30f,hud.deep,9f)
        hud.paragraph(questTitle(),SX+42f,SY+SH-3f,SW-47f,24f,10f)
        batch.end()
    }

    /** Fixed dialogue uses the HUD font. Keep the full font for custom trainer names. */
    private fun drawTalk(who: String, art: String?, text: String) {
        batch.begin()
        drawBg(Story.regionAt(px, py),0f,185f,VW,263f+topPad)
        if(art!=null) display(art,160f,283f,156f,157f)
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.plate(DX, DY, DW, 86f, hud.line, hud.panel)
        hud.pill(24f, 282f, 98f, 21f, hud.mint)
        if (talk != null) {
            val tip = 211f + 1.3f * sin(animT*5f)
            shapes.color = hud.amber
            shapes.triangle(238f, tip+4f, 245f, tip+4f, 241.5f, tip)
        }
        shapes.end()
        batch.begin()
        hud.label(who, 28f, 292f, 90f, hud.deep, 11f)
        if (playerName.isNotBlank() && text.contains(playerName)) {
            font.color = Color.WHITE
            font.draw(batch, text, DX+9f, 277f, DW-18f, Align.left, true)
        } else hud.paragraph(text, DX+9f, 277f, DW-18f, 61f, 11.5f)
        batch.end()
    }

    /** 一格地图（16×16），用小色块拼出草地 / 路 / 树 / 水 / 墙 / 喷泉 */
    private fun drawTile(ch: Char, x: Float, y: Float, gx: Int, gy: Int) {
        val seed = (gx * 7 + gy * 13) % 5
        when (ch) {
            'T' -> {
                shapes.setColor(0.48f, 0.76f, 0.61f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.24f, 0.52f, 0.46f, 1f)
                shapes.ellipse(x + 1f, y, 14f, 5f, 18)
                shapes.setColor(0.32f, 0.23f, 0.27f, 1f)
                shapes.rect(x + 7f, y + 1f, 2f, 5f)
                shapes.setColor(0.10f, 0.32f, 0.35f, 1f)
                shapes.circle(x + 8f, y + 9f, 6.9f, 20)
                shapes.setColor(0.14f, 0.52f + seed * 0.02f, 0.44f, 1f)
                shapes.circle(x + 7f, y + 10f, 5.8f, 20)
                shapes.setColor(0.49f, 0.81f, 0.52f, 1f)
                shapes.ellipse(x + 3f, y + 10f, 6f, 5f, 16)
                if (seed == 2) {
                    shapes.color = cGold
                    shapes.circle(x + 10f, y + 8f, 1.2f, 10)
                }
            }
            '~' -> {
                shapes.setColor(0.19f, 0.57f, 0.73f, 1f)
                shapes.rect(x, y, TILE, TILE)
                val wave = sin(animT * 1.8f + gx + gy * 3f)
                shapes.setColor(0.55f, 0.90f, 0.91f, 1f)
                shapes.ellipse(x + 3f + wave * 2f, y + 10f, 7f, 1f, 12)
                shapes.ellipse(x + 7f - wave * 2f, y + 4f, 5f, 0.8f, 12)
            }
            '=', 'D' -> {
                shapes.setColor(0.55f, 0.60f, 0.68f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.80f, 0.83f, 0.87f, 1f)
                if (ch == '=' && seed % 2 == 0) shapes.rect(x + 6f, y + 7f, 4f, 2f)
            }
            ',' -> {
                shapes.setColor(0.83f, 0.64f, 0.45f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.69f, 0.49f, 0.29f, 1f)
                shapes.rect(x + 3f + seed, y + 4f, 2f, 1f)
                shapes.rect(x + 10f - seed, y + 11f, 2f, 1f)
            }
            'o' -> {
                shapes.setColor(.47f,.58f,.63f,1f)
                shapes.rect(x,y,TILE,TILE)
                val edge = gx == 10 || gy == 18 || gx == 18 || gy == 24
                shapes.setColor(if (edge) .64f else .80f, if (edge) .72f else .83f, .82f,1f)
                shapes.rect(x+.5f,y+.5f,15.5f,15.5f)
                shapes.setColor(.94f,.97f,.92f,.67f)
                shapes.rect(x+.5f,y+15f,15.5f,1f)
                shapes.rect(x+.5f,y+.5f,1f,15.5f)
                if (edge && seed % 2 == 0) {
                    shapes.color = hud.line
                    shapes.rect(x+4f,y+7f,8f,2f)
                    shapes.color = hud.mint
                    shapes.rect(x+5f,y+7.4f,6f,1.3f)
                }
            }
            'F' -> {
                shapes.rect(x,y,TILE,TILE,hud.raised,hud.panel,hud.line,hud.raised)
                shapes.setColor(.23f,.67f,.83f,1f)
                shapes.rect(x+.5f,y+.5f,15f,15f)
                for (i in 0..2) {
                    val phase = (animT*1.25f + i*.33f + seed*.1f) % 1f
                    val h = 4f*phase*(1f-phase)
                    shapes.color = if (i == 1) Color.WHITE else hud.mint
                    shapes.circle(x+2f+12f*phase, y+3f+h*10f, 1.1f, 10)
                }
                if (gx == 14 && gy == 21) {
                    shapes.color = hud.deep
                    shapes.ellipse(x+1f, y+1f,14f,6f,20)
                    shapes.color = hud.amber
                    shapes.rect(x+5f, y+4f, 6f, 8f)
                    shapes.ellipse(x+1f,y+10f,14f,5f,20)
                }
            }
            'W' -> {
                shapes.setColor(0.60f, 0.55f, 0.52f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.45f, 0.40f, 0.38f, 1f)
                shapes.rect(x, y + 5f, TILE, 1f); shapes.rect(x, y + 11f, TILE, 1f)
                shapes.rect(x + 4f + (gy % 2) * 6f, y, 1f, TILE)
            }
            'H' -> {
                // 营地小帐篷
                shapes.setColor(0.48f, 0.76f, 0.61f, 1f); shapes.rect(x, y, TILE, TILE)
                shapes.setColor(0.82f, 0.25f, 0.22f, 1f)
                for (k in 0 until 6) shapes.rect(x + 2f + k, y + 2f + k * 2f, 12f - k * 2f, 2f)
                shapes.setColor(0.98f, 0.92f, 0.80f, 1f); shapes.rect(x + 7f, y + 2f, 2f, 5f)
            }
            'B' -> {
                shapes.setColor(0.48f, 0.76f, 0.61f, 1f); shapes.rect(x, y, TILE, TILE)
            }
            else -> {
                val shade = .04f * sin(gx*.9f + gy*1.3f)
                shapes.setColor(.41f + shade,.72f + shade,.59f + shade,1f)
                shapes.rect(x, y, TILE, TILE)
                if ((gx*3+gy*2)%11 == 0) {
                    shapes.color = hud.amber
                    shapes.circle(x+7f,y+6f,1.3f,8)
                    shapes.color = Color.WHITE
                    shapes.circle(x+10f,y+9f,1.1f,8)
                }
                shapes.setColor(0.29f, 0.59f, 0.47f, 1f)
                if (seed == 0) { shapes.rect(x + 3f, y + 5f, 1f, 2f); shapes.rect(x + 5f, y + 5f, 1f, 2f) }
                if (seed == 3) { shapes.rect(x + 10f, y + 10f, 1f, 2f); shapes.rect(x + 12f, y + 10f, 1f, 2f) }
            }
        }
    }

    private fun quoteLine(q: Market.Quote): String = when {
        q.local -> t("local")
        q.input == 0 -> "1 × $" + Market.money(q.fee)
        else -> "${q.input} → ${q.output}   $" + Market.money(q.fee)
    }

    private fun openPreview() {
        heldDir = null
        savedEffort = market.effort
        preview = true
        previewSkill = cards.getValue(previewIds[previewIndex]).skills.lastIndex
        playPreview()
        rebuildButtons()
    }

    private fun previewButtons() {
        val def = cards.getValue(previewIds[previewIndex])
        fun select(delta: Int) {
            previewIndex = (previewIndex + delta).mod(previewIds.size)
            previewSkill = cards.getValue(previewIds[previewIndex]).skills.lastIndex
        }
        fun button(x: Float, y: Float, w: Float, label: String, selected: Boolean = false, action: () -> Unit) {
            buttons.add(Btn(Rectangle(x, y, w, 30f), label, if (selected) 2 else 0) {
                action()
                if (preview) playPreview() else cast = null
                rebuildButtons()
            })
        }
        button(16f, 138f, 42f, "◀") { select(-1) }
        button(212f, 138f, 42f, "▶") { select(1) }
        button(62f, 138f, 146f, name(def) + "  T+") { previewRank = (previewRank + 1) % Market.gates.size }
        def.skills.forEachIndexed { i, sk ->
            button(16f + 122f * (i % 2), 106f - 32f * (i / 2), 116f, skillName(def, sk), i == previewSkill) { previewSkill = i }
        }
        button(138f,42f,116f,"T$previewRank · "+technique(def,previewRank).name,previewSkill==def.skills.size) {
            previewSkill = def.skills.size
        }
        button(16f, 9f, 78f, "T$previewRank ↓") { previewRank = (previewRank - 1).mod(Market.gates.size) }
        button(98f, 9f, 78f, t("effort.${market.effort}")) { market.effort = (market.effort + 1) % 4 }
        button(180f, 9f, 74f, t("btn.back")) { preview = false; market.effort = savedEffort }
    }

    private fun previewQuote(): Market.Quote {
        val id = previewIds[previewIndex]
        return market.quote(id, previewMove(cards.getValue(id)).id, previewRank, optimize = "ollama" in supports())
    }

    private fun skillPower(id: String, sk: Skill, rank: Int): Int = when {
        sk.id == "signature" -> 92 + rank * 6
        id == "gpt" && sk.id == "guard" -> 68
        else -> sk.pw
    }

    private fun playPreview() {
        val id = previewIds[previewIndex]
        val q = previewQuote()
        val sk = previewMove(cards.getValue(id))
        val power = skillPower(id, sk, previewRank)
        cast = SkillFx(q.move, market.profiles.getValue(id).color, false, (power * q.power).roundToInt(), {},
            {}, if (sk.id == "signature") id else null, id)
    }

    // Render the aura beneath the character. It never washes out a face or a health bar.
    private fun aura(id: String,y: Float) {
        val level = market.effort
        val accent = market.profiles.getValue(id).color
        val color = if (level == 3) hud.amber else accent
        val phase = animT * if (soft) 1.85f else 3f
        val charge = cast?.takeIf { !it.enemy }?.let { sin(it.time*3.14159f) } ?: 0f
        val strength = (if(soft) .74f else 1f) * (.85f+.14f*charge)
        fun ink(c: Color,a: Float) = shapes.setColor(c.r,c.g,c.b,a*strength)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        for(i in 0..3) {
            ink(color,.1f+level*.036f)
            shapes.ellipse(31f+i*4,y-5f+i,86f-i*8,14f-i*2,40)
        }
        if (level > 0) {
            val height = when(level) { 1 -> 43f; 2 -> 91f; else -> 112f }
            for(side in -1..1 step 2) for(i in 0..6) {
                val h = height*(1-.073f*i+.043f*sin(phase+i*1.8f+side)) + charge*5
                val x = 74f+side*(11f+i*5.8f)
                val tip = x+side*(7f+4*sin(phase+i*1.1f))
                val base = y+2f+i*1.65f
                val bend = x+side*(8f+3f*cos(phase+i))
                ink(color,.17f)
                shapes.triangle(x-side*10,base,bend,base+h*.38f,tip,y+h)
                shapes.triangle(x-side*10,base,x+side*3,base,bend,base+h*.38f)
                ink(if (level==3) accent else color,.28f)
                shapes.triangle(x-side*7,base,x+side,base,tip,y+h*.78f)
                if(i%2==0 && level>=2) {
                    ink(color,.78f)
                    shapes.rectLine(bend,base+h*.38f,tip,y+h,1.1f)
                }
            }
            for(i in 0 until level*(if(soft) 4 else 7)) {
                val a = (phase*.28f+i*.38197f)%1f
                val x = 74f+(if(i%2==0) -1f else 1f)*(35+12*sin(phase+i*4f))
                val b = y+height*a
                ink(color,.94f*sin(a*3.14159f))
                shapes.triangle(x-1.3f,b,x+1.3f,b+1,x+2f,b+6)
            }
        }
        shapes.flush()
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    private fun performer(id: String,enemy: Boolean) {
        val fx = cast
        val x = (if(enemy) 196f else 74f)+(fx?.offset(enemy,soft) ?: 0f)
        val y = if(preview) 258f else if(enemy) 294f else 222f
        val h = if(preview) 116f else if(enemy) 112f else 143f
        if (rig) {
            if(stage.draw(id,x,y,h,animT,if(enemy)-24f else 24f,fx,enemy,soft,
                    effort=if(enemy) 0 else market.effort)) return
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            puppets.draw(id,x,y,h,animT,enemy,fx,soft)
            shapes.end()
            return
        }
        val pose = when {
            fx == null -> "idle"
            enemy != fx.enemy -> if (fx.hit>0f && fx.damage>0) "dizzy" else "idle"
            fx.time < .24f -> "thinking"
            fx.time < .62f -> when(fx.move.fx) {
                "node","plan","mesh","pages" -> "writing"
                "wave","burst","cut" -> "redhot"
                else -> "searching"
            }
            fx.time < .86f -> if(fx.move.effect=="guard") "puffed" else "proud"
            else -> "idle"
        }
        val asset = if(id=="qianwen") "qwen" else id
        val path = "art/poses/$asset/$pose.png"
        val tex = hdTex.getOrPut(path) {
            val file = Gdx.files.internal(path)
            if(file.exists()) Texture(file).apply {
                setFilter(Texture.TextureFilter.Linear,Texture.TextureFilter.Linear)
            } else hdArt(id)
        } ?: return
        batch.begin()
        drawStanding(tex,x,y+sin(animT*2.6f)*1.3f,h,if(enemy) 87f else 102f,enemy)
        batch.end()
    }

    private fun drawCast() {
        val fx = cast ?: return
        fx.draw(shapes,soft,preview)
        if (fx.hit > 0f && fx.damage > 0) {
            batch.begin()
            hud.label("-${fx.damage}",if(fx.enemy) 103f else 139f,
                (if(preview) 366f else if(fx.enemy) 298f else 354f)+fx.hit*8f,42f,hud.amber,13f)
            batch.end()
        }
    }

    private fun renderPreview() {
        val id = previewIds[previewIndex]
        val q = previewQuote()
        val def = cards.getValue(id)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.rect(SX,SY,SW,SH,hud.deep,hud.deep,hud.raised,hud.dusk)
        val accent = market.profiles.getValue(id).color
        for (i in 1..8) {
            val yy = 255f + i*i*1.8f
            shapes.color = hud.raised
            shapes.rect(SX,yy,SW,.5f)
        }
        for (i in -4..4) shapes.rectLine(135f+i*29f,255f,135f+i*6f,375f,.5f)
        hud.plate(18f,207f,234f,45f,hud.line,hud.panel)
        drawPlatform(74f, 263f, 106f, 16f)
        drawPlatform(196f, 327f, 78f, 14f)
        aura(id,258f)
        for (i in 2 downTo 0) {
            val r = 16f + i*5f + sin(animT*3f + i)
            shapes.color = if (i == 0) accent else hud.line
            shapes.circle(196f,358f,r,48)
            shapes.color = hud.deep
            shapes.circle(196f,358f,r-1f,48)
        }
        shapes.color = accent
        shapes.circle(196f,358f,4f,20)
        shapes.end()
        performer(id,false)
        batch.begin()
        hud.label(q.model, SX, 401f, SW, hud.amber, 12f)
        hud.label(if (q.local) "T$previewRank · " + t("support.$id") else "T$previewRank · $" + Market.gates[previewRank], SX, 385f, SW, hud.muted)
        hud.label(skillName(def, previewMove(def)), 24f, 240f, 105f, accent, 11f, Align.left)
        hud.label(t("fx." + q.move.effect),131f,240f,115f,Color.WHITE,10f,Align.right)
        hud.label(quoteLine(q),24f,220f,222f,hud.muted,10f)
        val power = skillPower(id, previewMove(def), previewRank)
        hud.label(t("power", (power * q.power).roundToInt()), 136f, 279f, 114f, hud.amber, 12f)
        batch.end()
        drawCast()
    }

    private fun renderBattle() {
        val me=party.getOrNull(activeIdx) ?: return
        val target=foe ?: return
        val id=me.def.id
        val inIntro=introT>0f
        val enemy=target.def.id
        val sky=topPad
        studioLights()
        batch.begin()
        drawBg(battleRegion,0f,182f,VW,298f+pad)
        batch.end()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shade(355f,125f+pad,true)
        shade(182f,87f,false)
        for(i in 0..3) {
            shapes.setColor(.043f,.066f,.153f,.22f)
            shapes.ellipse(144f+i*4,286f+i,104f-i*8,18f-2*i,52)
            shapes.ellipse(10f+i*5,212f+i,128f-i*10,19f-2*i,52)
        }
        if(!inIntro) aura(id,222f)
        if(!rig || !stage.ready) Wild.byId[enemy]?.let {
            Wild.draw(shapes,it,196f+(cast?.offset(true) ?: 0f),305f,39f,animT)
        }
        shapes.end()
        when {
            enemy in market.profiles -> performer(enemy,true)
            enemy in Wild.byId -> if(rig) stage.draw(enemy,196f+(cast?.offset(true) ?: 0f),294f,104f,animT,-24f,cast,true,soft)
            else -> {
                batch.begin()
                hdArt(enemy)?.let { drawStanding(it,196f,294f,111f,108f) }
                batch.end()
            }
        }
        if(!inIntro) performer(id,false)
        else {
            batch.begin()
            avatar(74f-max(0f,.4f-introT)*105f,222f,134f,true)
            batch.end()
        }
        val top=366f+sky*.62f
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(9f,top,124f,41f,hud.panel,9f)
        hud.bar(18f,top+9f,106f,target.hp.toFloat()/target.hpMax,foeTrail,hud.coral)
        if(!inIntro) {
            hud.pill(141f,221f,120f,51f,hud.panel,9f)
            hud.bar(149f,245f,104f,me.hp.toFloat()/me.hpMax,allyTrail,hud.mint)
        }
        hud.pill(10f,414f+sky,250f,26f,hud.panel,12f)
        hud.pill(9f,151f,252f,60f,hud.panel,10f)
        hud.pill(17f,180f,236f,.75f,hud.line)
        shapes.end()
        batch.begin()
        val sk=target.def.skills[intent]
        val risk=when {
            me.status=="ban" -> t("combat.ban")
            shield -> t("combat.guard")
            else -> incoming(sk)
        }
        hud.label(t("region.$battleRegion"),44f,464f+sky,146f,Color.WHITE,14f)
        hud.label(t("combat.intent",turn+1,skillName(target.def,sk),risk),15f,427f+sky,240f,
            if(dangerous() || shield) hud.amber else hud.mint,11f)
        hud.label(name(target),18f,top+28,76f,Color.WHITE,12f,Align.left)
        hud.label("Lv${target.lv}",95f,top+28,29f,hud.coral,10f,Align.right)
        if(!inIntro) {
            hud.label(name(me),149f,260f,70f,Color.WHITE,12f,Align.left)
            hud.label("Lv${me.lv}",219f,260f,34f,hud.mint,10f,Align.right)
            hud.label("${me.hp} / ${me.hpMax}",149f,233f,104f,hud.muted,10f,Align.right)
        }
        hud.paragraph(message.replace('\n',' '),18f,208f,234f,26f,10.7f)
        val rank=rankOf(id)
        val q=battleQuote(id,me.def.skills.first().id)
        val next=Market.gates.getOrNull(rank+1)?.let { " / $$it" } ?: " MAX"
        hud.label("T$rank · "+q.model,18f,172f,113f,hud.mint,10f,Align.left)
        hud.label(if(q.local) t("local") else "$"+Market.money(market.spent(id))+next,
            132f,172f,120f,hud.amber,9.6f,Align.right)
        val budget=t("job.left",Market.money(remaining()))
        hud.label(if(battleMenu=="FIGHT" || battleMenu=="ARTS" || receipt.isEmpty()) budget else receipt,
            18f,159f,234f,hud.muted,9f,Align.left)
        batch.end()
        drawCast()
    }

    private fun renderEnd() {
        // 黑底"下集预告"式画面
        batch.begin()
        drawShadowText(fontBig, t("end.title"), SX, SY + SH - 40f, SW, cGold)
        font.color = Color.WHITE
        font.draw(batch, message, SX + 16f, SY + SH - 90f, SW - 32f, Align.center, true)
        batch.end()
    }

    private fun dockIcon(index: Int,x: Float,y: Float) {
        val color=when(index) { 1->hud.coral; 2->hud.amber; 3->hud.muted; else->hud.mint }
        shapes.color=color
        fun line(a: Float,b: Float,c: Float,d: Float)=shapes.rectLine(x+a,y+b,x+c,y+d,1.9f)
        when(index) {
            0 -> for(k in -1..1 step 2) {
                val u=9f*k
                line(0f,-7f,u,-4f); line(u,-4f,u,8f); line(u,8f,0f,5f); line(0f,5f,0f,-7f)
                line(u*.25f,1f,u*.78f,2.6f)
            }
            1 -> {
                shapes.ellipse(x-6,y-7,12f,10f,20)
                for(i in -1..1) shapes.circle(x+i*6,y+7-abs(i)*3,2.6f,14)
            }
            2 -> {
                shapes.circle(x,y+4,5f,20)
                shapes.ellipse(x-8,y-8,16f,6f,20)
                for(k in -1..1 step 2) shapes.circle(x+k*8,y+1,2.6f,14)
            }
            3 -> {
                shapes.circle(x,y,10.5f,30)
                shapes.color=hud.deep
                shapes.circle(x,y,8.6f,30)
                shapes.color=color
                shapes.triangle(x-3,y+5,x-3,y-5,x+5,y)
            }
            else -> {
                line(-8f,-8f,7f,7f); line(7f,7f,1f,7f); line(7f,7f,7f,1f)
                line(-7f,7f,8f,-8f); line(1f,-8f,8f,-8f); line(8f,-8f,8f,-2f)
            }
        }
    }

    private fun drawButtons() {
        val locked = scene == "BATTLE" && cast != null && !preview
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (b in buttons) {
            val r = b.rect
            if (b.style < 0 || b.label.isEmpty()) continue
            if(b.style>=10) {
                dockIcon(b.style-10,r.x+r.width/2,r.y+33f)
                continue
            }
            val edge = when {
                locked -> hud.panel
                b.style == 2 -> hud.amber
                b.style == 1 -> hud.mint
                else -> hud.line
            }
            val fill = when {
                locked -> hud.deep
                b.style == 2 -> hud.amber
                b.style == 1 -> hud.raised
                else -> hud.panel
            }
            hud.button(r.x,r.y,r.width,r.height,edge,fill)
        }
        shapes.end()
        batch.begin()
        for (b in buttons) {
            if (b.label.isEmpty() || b.style < 0) continue
            val r = b.rect
            val cy = r.y + r.height / 2f
            if(b.style>=10) {
                hud.label(b.label,r.x,r.y+9.5f,r.width,Color.WHITE,10.5f)
                continue
            }
            val c = if (locked) hud.muted else if (b.style == 2) hud.deep else Color.WHITE
            val first = b.label.substringBefore('\n')
            val second = b.label.substringAfter('\n', "")
            hud.label(first,r.x+3f,cy + if (second.isEmpty()) 0f else 7f,r.width-6f,c,if (r.height < 28f) 9.8f else if(r.height>=38f && second.isEmpty()) 13f else 11.4f)
            if (second.isNotEmpty()) hud.label(second,r.x+3f,cy-7f,r.width-6f,if (b.style == 2) hud.deep else hud.mint,9f)
        }
        batch.end()
    }

    override fun pause() {
        heldDir = null
        path.clear()
        if (settings) saveMix()
        dragPointer = -1
        if (scene != "CREATE") saveProgress()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width,height,false)
        cam.position.set(VW*.5f,VH*.5f,0f)
        cam.update()
        pad=((cam.viewportHeight-VH)*.5f).coerceAtLeast(0f)
        if(::hud.isInitialized) rebuildButtons()
    }

    override fun dispose() {
        city.dispose()
        stage.dispose()
        batch.dispose()
        shapes.dispose()
        font.dispose()
        fontBig.dispose()
        hud.dispose()
        fontGen.dispose()
        rivalAvatar?.dispose()
        hdTex.values.filterNotNull().distinct().forEach { it.dispose() }
        sprites.values.forEach { it.dispose() }
        bgs.values.forEach { it.dispose() }
        playerFront?.dispose()
        playerBack?.dispose()
        cues.values.forEach { it.dispose() }
        theme?.dispose()
    }
}
