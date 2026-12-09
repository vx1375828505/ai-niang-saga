package com.aitrainer.game

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.OrthographicCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.JsonReader
import com.badlogic.gdx.utils.JsonValue
import com.badlogic.gdx.utils.viewport.FitViewport
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.random.Random

class AiTrainerGame : ApplicationAdapter() {
    companion object {
        const val VW = 270f
        const val VH = 480f
        const val TILE = 16f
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

    data class Unit(
        val def: CardDef,
        var lv: Int,
        var hp: Int,
        val hpMax: Int,
        var atk: Int,
        var df: Int,
        var status: String? = null,
        var statusTurn: Int = 0
    )

    data class Btn(val rect: Rectangle, val label: String, val onClick: () -> Unit)

    private lateinit var cam: OrthographicCamera
    private lateinit var viewport: FitViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer
    private lateinit var font: BitmapFont
    private lateinit var fontSmall: BitmapFont

    private val cards = mutableMapOf<String, CardDef>()
    private val chart = mutableMapOf<String, Map<String, Float>>()
    private val sprites = mutableMapOf<String, Texture>()
    private var budgetCap = 800
    private var dmgFactor = 0.8f

    private var scene = "MAP" // MAP, BATTLE, END
    private var totalSpend = 0
    private var episode = 1
    private var message = "走到草丛里 会遇到 野生的 AI 娘"
    private var battleBusy = false
    private var battleMenu = "MAIN" // MAIN, FIGHT, BAG

    private val party = mutableListOf<Unit>()
    private var activeIdx = 0
    private var foe: Unit? = null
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

    private val touchVec = Vector3()
    private val buttons = mutableListOf<Btn>()

    override fun create() {
        cam = OrthographicCamera()
        viewport = FitViewport(VW, VH, cam)
        batch = SpriteBatch()
        shapes = ShapeRenderer()

        loadCards()
        loadFonts()
        loadSprites()

        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        episode = prefs.getInteger("ep", 1)
        totalSpend = prefs.getInteger("total", 0)

        resetParty()
        rebuildButtons()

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
        }
    }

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

    private fun collectCharset(): String {
        val sb = StringBuilder()
        for (ch in 32..126) sb.append(ch.toChar())
        sb.append("AI训练师第集累计消费信用卡拒绝预算爆了回到地图再来一集走到草丛里会遇到野生的娘营地回满全员不需要休息花块战斗背包逃跑换人免费球订阅使用受到点伤害类型克制被抵抗封印账号审核中无法行动混乱幻觉自己掉捕捉成功失败太贵了！")
        cards.values.forEach { card ->
            sb.append(card.name).append(card.type)
            card.skills.forEach { sb.append(it.name).append(it.line) }
        }
        return sb.toString().toSet().joinToString("")
    }

    private fun loadFonts() {
        val gen = FreeTypeFontGenerator(Gdx.files.internal("fusion-pixel.ttf"))
        val chars = collectCharset()
        val p1 = FreeTypeFontGenerator.FreeTypeFontParameter().apply {
            size = 11
            characters = chars
            color = Color.WHITE
        }
        val p2 = FreeTypeFontGenerator.FreeTypeFontParameter().apply {
            size = 9
            characters = chars
            color = Color.WHITE
        }
        font = gen.generateFont(p1)
        fontSmall = gen.generateFont(p2)
        gen.dispose()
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

    private fun mkUnit(id: String, lv: Int): Unit {
        val def = cards[id] ?: cards.values.first()
        val mult = 1f + (lv - 1) * 0.14f
        val hpMax = (def.hp * mult).roundToInt()
        return Unit(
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

    private fun movePlayer(dx: Int, dy: Int) {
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
        if (ch == 'H') {
            val need = party.filter { it.hp < it.hpMax }
            if (need.isEmpty()) {
                message = "队伍全员满血，不需要休息。"
            } else {
                val cost = 30 * need.size
                totalSpend += cost
                need.forEach { it.hp = it.hpMax }
                message = "在营地花了 $$cost，全员回满！"
                saveProgress()
                if (totalSpend >= budgetCap) triggerEnd("信用卡拒绝！预算已达 $$totalSpend")
            }
        } else if (ch == '*' && Random.nextFloat() < 0.2f) {
            startBattle()
        }
    }

    private fun startBattle() {
        val pool = cards.keys.toList()
        val fid = pool[Random.nextInt(pool.size)]
        val lv = if (fid == "claude") 8 else Random.nextInt(2, 6)
        foe = mkUnit(fid, lv)
        scene = "BATTLE"
        battleMenu = "MAIN"
        battleBusy = false
        message = "野生的 ${foe!!.def.name} Lv${foe!!.lv} 出现了！"
        rebuildButtons()
    }

    private fun typeMul(a: String, b: String): Float {
        return chart[a]?.get(b) ?: 1f
    }

    private fun calcDmg(src: Unit, tgt: Unit, sk: Skill): Int {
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
                triggerEnd("信用卡拒绝！累计消费 $$totalSpend")
                return
            }
        }

        val dmg = calcDmg(me, target, sk)
        target.hp = max(0, target.hp - dmg)
        message = "${me.def.name} 使用 ${sk.name}！造成 $dmg 点伤害"

        if (target.hp <= 0) {
            message = "${target.def.name} 倒下了！回到地图继续探索。"
            scene = "MAP"
            foe = null
            rebuildButtons()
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
        message = "$message\n${target.def.name} 反击 ${sk.name}，造成 $dmg 伤害！"

        if (me.hp <= 0) {
            val nextAlive = party.indexOfFirst { it.hp > 0 }
            if (nextAlive >= 0) {
                activeIdx = nextAlive
                message = "${me.def.name} 倒下！${party[activeIdx].def.name} 顶上！"
            } else {
                triggerEnd("全员下线！本集累计消费 $$totalSpend")
            }
        }
    }

    private fun tryCatch(useMax: Boolean) {
        val target = foe ?: return
        if (useMax) {
            if (maxBalls <= 0) { message = "Max订阅球已用完！"; return }
            maxBalls--
            totalSpend += 200
            saveProgress()
            if (totalSpend >= budgetCap) {
                triggerEnd("买订阅球刷爆信用卡！$$totalSpend")
                return
            }
        } else {
            if (freeBalls <= 0) { message = "免费球已用完！"; return }
            freeBalls--
        }
        val hpRatio = target.hp.toFloat() / max(1, target.hpMax)
        val p = if (useMax) (0.95f - hpRatio * 0.45f) else (0.18f - hpRatio * 0.14f)
        if (Random.nextFloat() < p) {
            party.add(target)
            message = "捕捉成功！${target.def.name} 加入队伍！"
            scene = "MAP"
            foe = null
            rebuildButtons()
        } else {
            message = if (useMax) "差点抓到！${target.def.name} 挣脱了！" else "免费球根本抓不住！"
            foeAttack()
        }
    }

    private fun triggerEnd(msg: String) {
        scene = "END"
        message = msg
        saveProgress()
        rebuildButtons()
    }

    private fun saveProgress() {
        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        prefs.putInteger("ep", episode)
        prefs.putInteger("total", totalSpend)
        prefs.flush()
    }

    private fun rebuildButtons() {
        buttons.clear()
        if (scene == "MAP") {
            buttons.add(Btn(Rectangle(111f, 92f, 48f, 32f), "▲") { movePlayer(0, -1) })
            buttons.add(Btn(Rectangle(55f, 54f, 48f, 32f), "◀") { movePlayer(-1, 0) })
            buttons.add(Btn(Rectangle(167f, 54f, 48f, 32f), "▶") { movePlayer(1, 0) })
            buttons.add(Btn(Rectangle(111f, 54f, 48f, 32f), "▼") { movePlayer(0, 1) })
        } else if (scene == "BATTLE") {
            if (battleMenu == "MAIN") {
                buttons.add(Btn(Rectangle(16f, 64f, 114f, 34f), "战斗") { battleMenu = "FIGHT"; rebuildButtons() })
                buttons.add(Btn(Rectangle(140f, 64f, 114f, 34f), "背包") { battleMenu = "BAG"; rebuildButtons() })
                buttons.add(Btn(Rectangle(16f, 24f, 114f, 34f), "换人") {
                    val nxt = (activeIdx + 1) % party.size
                    if (party[nxt].hp > 0) activeIdx = nxt
                    message = "切换为 ${party[activeIdx].def.name}！"
                })
                buttons.add(Btn(Rectangle(140f, 24f, 114f, 34f), "逃跑") {
                    scene = "MAP"; foe = null; message = "顺利逃回地图。"; rebuildButtons()
                })
            } else if (battleMenu == "FIGHT") {
                val me = party.getOrNull(activeIdx)
                val sks = me?.def?.skills ?: emptyList()
                for (i in 0 until min(4, sks.size)) {
                    val col = i % 2
                    val row = i / 2
                    val bx = 16f + col * 124f
                    val by = 64f - row * 40f
                    val sk = sks[i]
                    val lbl = if (sk.cost > 0) "${sk.name}($${sk.cost})" else sk.name
                    buttons.add(Btn(Rectangle(bx, by, 114f, 34f), lbl) {
                        battleMenu = "MAIN"
                        playerAttack(i)
                        rebuildButtons()
                    })
                }
                buttons.add(Btn(Rectangle(200f, 102f, 54f, 22f), "返回") { battleMenu = "MAIN"; rebuildButtons() })
            } else if (battleMenu == "BAG") {
                buttons.add(Btn(Rectangle(16f, 64f, 114f, 34f), "免费球 x$freeBalls") {
                    battleMenu = "MAIN"; tryCatch(false); rebuildButtons()
                })
                buttons.add(Btn(Rectangle(140f, 64f, 114f, 34f), "Max球 x$maxBalls") {
                    battleMenu = "MAIN"; tryCatch(true); rebuildButtons()
                })
                buttons.add(Btn(Rectangle(16f, 24f, 238f, 34f), "返回") { battleMenu = "MAIN"; rebuildButtons() })
            }
        } else if (scene == "END") {
            buttons.add(Btn(Rectangle(65f, 140f, 140f, 38f), "再来一集") {
                episode++
                totalSpend = 0
                resetParty()
                scene = "MAP"
                message = "第 $episode 集开始！"
                saveProgress()
                rebuildButtons()
            })
        }
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime
        animT += dt
        if (shakeT > 0f) shakeT = max(0f, shakeT - dt)

        Gdx.gl.glClearColor(0.06f, 0.05f, 0.10f, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
        viewport.apply()

        shapes.projectionMatrix = cam.combined
        batch.projectionMatrix = cam.combined

        if (scene == "MAP") renderMap()
        else if (scene == "BATTLE") renderBattle()
        else renderEnd()
    }

    private fun renderMap() {
        val ox = 23f + if (shakeT > 0f) (Random.nextFloat() - 0.5f) * 3f else 0f
        val oy = 136f

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for (y in mapRows.indices) {
            val ry = mapRows.size - 1 - y
            for (x in mapRows[y].indices) {
                val ch = mapRows[y][x]
                when (ch) {
                    '.' -> shapes.setColor(0.49f, 0.78f, 0.31f, 1f)
                    '=' -> shapes.setColor(0.85f, 0.77f, 0.54f, 1f)
                    '*' -> shapes.setColor(0.35f, 0.66f, 0.24f, 1f)
                    '#' -> shapes.setColor(0.18f, 0.42f, 0.16f, 1f)
                    '~' -> shapes.setColor(0.29f, 0.66f, 0.88f, 1f)
                    'H' -> shapes.setColor(0.85f, 0.20f, 0.16f, 1f)
                    else -> shapes.setColor(0.49f, 0.78f, 0.31f, 1f)
                }
                shapes.rect(ox + x * TILE, oy + ry * TILE, TILE, TILE)
            }
        }
        // 玩家红点兜底 + 按钮背景
        val pDrawY = oy + (mapRows.size - 1 - py) * TILE
        shapes.setColor(0.95f, 0.42f, 0.16f, 1f)
        shapes.rect(ox + px * TILE + 3f, pDrawY + 2f, 10f, 12f)
        buttons.forEach { b ->
            shapes.setColor(0.23f, 0.19f, 0.31f, 1f)
            shapes.rect(b.rect.x, b.rect.y, b.rect.width, b.rect.height)
        }
        shapes.end()

        batch.begin()
        val me = party.getOrNull(activeIdx)
        val spr = if (me != null) sprites[me.def.art] ?: sprites[me.def.id] else null
        if (spr != null) {
            batch.draw(spr, ox + px * TILE - 3f, pDrawY, 22f, 22f)
        }
        font.draw(batch, "AI 训练师 · 第${episode}集", 14f, 472f)
        font.draw(batch, "累计消费: $$totalSpend / $$budgetCap", 14f, 458f)
        fontSmall.draw(batch, message, 14f, 34f, VW - 28f, -1, true)
        buttons.forEach { b ->
            font.draw(batch, b.label, b.rect.x + 17f, b.rect.y + 21f)
        }
        batch.end()
    }

    private fun renderBattle() {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return

        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // 战场背景
        shapes.setColor(0.86f, 0.92f, 0.84f, 1f)
        shapes.rect(12f, 180f, 246f, 240f)
        // 血条背景
        shapes.setColor(0.2f, 0.2f, 0.25f, 1f)
        shapes.rect(18f, 386f, 110f, 8f)
        shapes.rect(142f, 200f, 110f, 8f)
        // 敌方血条
        val er = max(0f, target.hp.toFloat() / max(1, target.hpMax))
        shapes.setColor(0.25f, 0.82f, 0.42f, 1f)
        shapes.rect(18f, 386f, 110f * er, 8f)
        // 我方血条
        val ar = max(0f, me.hp.toFloat() / max(1, me.hpMax))
        shapes.setColor(0.25f, 0.82f, 0.42f, 1f)
        shapes.rect(142f, 200f, 110f * ar, 8f)
        // 消息框与按钮
        shapes.setColor(0.14f, 0.12f, 0.20f, 1f)
        shapes.rect(12f, 110f, 246f, 64f)
        buttons.forEach { b ->
            shapes.setColor(0.26f, 0.22f, 0.36f, 1f)
            shapes.rect(b.rect.x, b.rect.y, b.rect.width, b.rect.height)
        }
        shapes.end()

        batch.begin()
        val fSpr = sprites[target.def.art] ?: sprites[target.def.id]
        val aSpr = sprites[me.def.art] ?: sprites[me.def.id]
        val bob = (kotlin.math.sin(animT * 4f) * 2f)
        if (fSpr != null) batch.draw(fSpr, 154f, 304f + bob, 92f, 92f)
        if (aSpr != null) batch.draw(aSpr, 22f, 196f - bob, 102f, 102f)

        font.color = Color.BLACK
        font.draw(batch, "${target.def.name} Lv${target.lv}", 18f, 412f)
        font.draw(batch, "${me.def.name} Lv${me.lv} (${me.hp}/${me.hpMax})", 142f, 224f)
        font.color = Color.WHITE
        font.draw(batch, "累计消费: $$totalSpend / $$budgetCap", 14f, 464f)
        fontSmall.draw(batch, message, 18f, 166f, 234f, -1, true)
        buttons.forEach { b ->
            fontSmall.draw(batch, b.label, b.rect.x + 8f, b.rect.y + 22f)
        }
        batch.end()
    }

    private fun renderEnd() {
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        buttons.forEach { b ->
            shapes.setColor(0.84f, 0.20f, 0.17f, 1f)
            shapes.rect(b.rect.x, b.rect.y, b.rect.width, b.rect.height)
        }
        shapes.end()

        batch.begin()
        font.draw(batch, "本集结束", 104f, 300f)
        fontSmall.draw(batch, message, 24f, 250f, VW - 48f, -1, true)
        buttons.forEach { b ->
            font.draw(batch, b.label, b.rect.x + 38f, b.rect.y + 24f)
        }
        batch.end()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, true)
    }

    override fun dispose() {
        batch.dispose()
        shapes.dispose()
        font.dispose()
        fontSmall.dispose()
        sprites.values.forEach { it.dispose() }
    }
}
