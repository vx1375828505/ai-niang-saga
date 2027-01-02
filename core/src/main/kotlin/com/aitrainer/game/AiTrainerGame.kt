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
import com.aitrainer.game.battle.BattleBilling
import com.aitrainer.game.battle.BattleBridge
import com.aitrainer.game.battle.BattleBuffs
import com.aitrainer.game.battle.BattleEngine
import com.aitrainer.game.battle.BattleSetup
import com.aitrainer.game.battle.EnemyDirectorParams
import com.aitrainer.game.director.ApplyResult
import com.aitrainer.game.director.DirectorConfig
import com.aitrainer.game.director.DirectorHost
import com.aitrainer.game.director.DirectorRunResult
import com.aitrainer.game.director.DirectorRuntime
import com.aitrainer.game.director.DirectorEnemyCatalog
import com.aitrainer.game.director.DirectorSettings
import com.aitrainer.game.director.DirectorUiState
import com.aitrainer.game.director.StoryNode
import com.aitrainer.game.director.StoryTrigger
import com.aitrainer.game.director.StoryTriggerType
import com.aitrainer.game.director.PinnedApiTransport
import com.aitrainer.game.director.PinnedWebTransport
import com.aitrainer.game.battle.BattleResult
import com.aitrainer.game.battle.BattleRules
import com.aitrainer.game.battle.BattleState
import com.aitrainer.game.battle.Beat
import com.aitrainer.game.battle.BeatKind
import com.aitrainer.game.battle.Cast
import com.aitrainer.game.battle.Fighter
import com.aitrainer.game.battle.Outcome
import com.aitrainer.game.battle.ParryReady
import com.aitrainer.game.battle.Phase
import com.aitrainer.game.battle.Side
import com.aitrainer.game.battle.SkillSheet
import com.aitrainer.game.world.AiBosses
import com.aitrainer.game.world.BagShopLogic
import com.aitrainer.game.world.BagShopMode
import com.aitrainer.game.world.BagShopOverlay
import com.aitrainer.game.world.BattleItems
import com.aitrainer.game.world.BossBoardLogic
import com.aitrainer.game.world.BossBoardOverlay
import com.aitrainer.game.world.BossGates
import com.aitrainer.game.world.BossKits
import com.aitrainer.game.world.BossStatusIcons
import com.aitrainer.game.world.BossStatusRenderer
import com.aitrainer.game.world.Economy
import com.aitrainer.game.world.Items
import com.aitrainer.game.world.Loot
import com.aitrainer.game.world.TicketConfirmSpec
import com.aitrainer.game.world.BossTuning
import com.aitrainer.game.world.Dungeons
import com.aitrainer.game.world.Layouts
import com.aitrainer.game.world.MapLayout
import com.aitrainer.game.world.MapNavigation
import com.aitrainer.game.world.MapStepResolver
import com.aitrainer.game.world.Portal
import com.aitrainer.game.world.ReplayRules
import com.aitrainer.game.world.SpawnZone
import com.aitrainer.game.world.Spawns
import com.aitrainer.game.world.UtilityItems
import com.aitrainer.game.world.WeatherConfig
import com.aitrainer.game.world.WeatherOverlay
import com.aitrainer.game.world.WeatherState
import com.aitrainer.game.world.WeatherSystem
import com.aitrainer.game.world.WeatherVisuals
import com.aitrainer.game.world.WorldMapRenderer
import com.aitrainer.game.world.WorldState
import com.aitrainer.game.world.WorldTree
import com.aitrainer.game.world.Cell as WorldCell

/**
 * 安卓版主程序。
 * 画面布局照参考视频：上面金色大标题 + 副标题 + 集数小牌，中间一块像素边框"游戏屏"
 * （屏里下方是青底橙边的对话框），屏下面是"累计消费"大字，最底下一行小字。
 */
class AiTrainerGame(private val platform: GamePlatform? = null, private val battleRandom: Random = Random.Default) : ApplicationAdapter() {
    companion object {
        const val VW = 270f
        const val VH = 480f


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

    private val budgetCap = 1_200_000 // Each episode allows reaching the $1M personal gate.
    private var dmgFactor = 0.8f

    private var scene = "CREATE" // CREATE, MAP, BATTLE, END
    private var totalSpend = 0
    private var fraction = 0L
    private lateinit var market: Market
    private var cast: SkillFx? = null
    private val feedback = BattleFeedback()
    private var premiere = true
    private var introGuide = false
    private var introPage = 0
    private var introActorIdx = 0
    private var introBossIdx = 0
    private var introBill = 0.0
    private var introTier = 0
    private var introLastHit = ""
    private var introPulseT = 0f
    private val introActors = listOf("doubao", "gpt", "kimi", "deepseek", "claude")
    private val introBosses = listOf("altman", "liang", "musk", "jensen")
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
    private var motion = true
    private lateinit var book: ArtBook
    private lateinit var spells: SpellStage
    private val staging by lazy { Staging(Gdx.files.internal("content/staging.json").readString("UTF-8")) }
    private val worldMap = WorldMapRenderer()
    private var hd2dQualityTier = com.aitrainer.game.world.Hd2dSceneRules.QualityTier.MID
    private var hd2dPerfEnabled = false
    internal fun hd2dQualityTier(): com.aitrainer.game.world.Hd2dSceneRules.QualityTier = hd2dQualityTier
    internal fun setHd2dQualityTier(tier: com.aitrainer.game.world.Hd2dSceneRules.QualityTier) {
        hd2dQualityTier = tier
        worldMap.setQualityTier(tier)
        Gdx.app.getPreferences("ai_trainer_save").putString("hd2dQuality", tier.name).flush()
    }
    internal fun isHd2dPerfSamplingEnabled(): Boolean = hd2dPerfEnabled
    internal fun setHd2dPerfSampling(enabled: Boolean) {
        hd2dPerfEnabled = enabled
        worldMap.setPerfSamplingEnabled(enabled)
        Gdx.app.getPreferences("ai_trainer_save").putBoolean("hd2dPerf", enabled).flush()
    }
    internal fun hd2dPerfSnapshot(): com.aitrainer.game.world.Hd2dSceneRules.FramePerfSnapshot = worldMap.perfSnapshot()
    private var pad=0f
    private var fromX=0
    private var fromY=0


    private val stepDuration=.185f
    private enum class WorldView { TREE, BOARD }
    private var worldView: WorldView? = null
    private var boardPage: Int = 0
    private var bossHallNodeId: String? = null
    private var weakWarnNodeId: String? = null
    private var bagShopMode: BagShopMode? = null
    private var bagShopMsg: String = ""
    private var bagPage: Int = 0
    private var shopPage: Int = 0
    private var guildQty: Long = 1L
    private var panelAiId: String? = null
    private var ticketConfirm: TicketConfirmSpec? = null
    private val battleItemsUsed = mutableMapOf<String, Int>()
    private val battleFielded = mutableSetOf<String>()
    private var treeSel: String = WorldTree.PLAZA
    private var activeDungeonId: String? = null
    private var autoQuestId: String? = null
    private val spawnCooldowns = mutableMapOf<String, Int>()
    private val spawnPicks = mutableMapOf<String, Int>()
    private val worldTextures = mutableMapOf<String, Texture?>()
    private fun spentNano(): Long = totalSpend * Market.USD + fraction
    private fun ownedIds(): Set<String> = (party.map { it.def.id } + bench.map { it.def.id }).toSet()
    private fun currentLayout(): MapLayout = Layouts.of(world.currentMapId) ?: Layouts.of(WorldTree.PLAZA)!!
    private val topPad get() = min(pad,34f)
    private val mapOpen get() = scene=="MAP" && !storyBusy() && !preview && !premiere && !introGuide &&
        worldView == null && !world.inInterior && bossHallNodeId == null && activeDungeonId == null && guide==null && archive.isEmpty() && !settings
    private var posePointer = -1
    private var poseStart = 0f
    private var poseStartIndex = 0
    private var moved = false
    internal var galleryPose = 0
        private set
    internal val readyArt get() = book.ready && spells.ready
    internal val activeBossPose:String? get() {
        val id=foe?.def?.id ?: return null
        val fx=cast ?: return null
        if(!book.boss(id)) return null
        return when {
            fx.enemy && fx.time in .3f.. .6f -> "$id-cast"
            !fx.enemy && fx.hit in .1f.. .7f && fx.damage>0 -> "$id-hit"
            else -> null
        }
    }
    private var savedEffort = 1
    private var focused = false
    private var guarded = false
    private var parry: ParryReady? = null // 架好的格挡反击，跨回合带进引擎（Boss 复活、对手忙碌时没被用掉）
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
    private var playerFacingDir = com.aitrainer.game.world.Hd2dSceneRules.FacingDir.SOUTH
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
    /** 多地图状态（当前图、是否在大厦里、已解锁/通关的 Boss 节点、重打胜场），见 world/WorldState.kt */
    var world = com.aitrainer.game.world.WorldState()
    private var weatherSys = WeatherSystem(WeatherConfig.DEFAULT)
    private var weatherState = WeatherState()
    private val weatherOverlay = WeatherOverlay()
    private val weatherRandom = Random.Default
    private fun isBattleSheltered(): Boolean = world.inInterior || bossHallNodeId != null || boss != null || activeBossNodeId != null
    internal fun currentWeatherVisuals(inInterior: Boolean = world.inInterior || bossHallNodeId != null): WeatherVisuals =
        weatherSys.visuals(weatherState, inInterior)
    internal fun setWeatherForSmoke(state: WeatherState, triggerBolt: Boolean = false) {
        weatherState = state
        val vis = currentWeatherVisuals()
        weatherOverlay.snap(vis)
        if (triggerBolt) weatherOverlay.triggerLightning(vis)
    }
    internal fun smokeSetFoeHpPct(pct: Int) {
        foe?.let { it.hp = max(1, (it.hpMax * pct / 100f).roundToInt()) }
    }
    internal fun smokeShowFired(kind: EnergyMappings.BossShowKind) = spells.bossShow.hasFired(kind)
    internal val smokeCapitalAwakened: Boolean get() = activeCapitalUsed && capitalAlertT > 0f
    private var drinks = Story.DRINKS  // 能量饮料（战斗里回血，每过一段主线补满）
    private var lastRegion = ""
    private var stepsSinceSave = 0
    private var heldDir: Pair<Int, Int>? = null // 方向键按住不放：一直走
    private var heldT = 0f
    private var heldPointer = -1

    /** 剧本：一段主线 = 一串对话 / 选择 / 战斗，按顺序走 */
    private sealed class Step {
        class Talk(val who: () -> String, val art: String?,
                   val banner: ResultBanner.Kind? = null, val bannerName: String? = null,
                   val text: () -> String) : Step()
        class Choose(val who: () -> String, val art: String?, val text: () -> String, val options: List<() -> String>, val pick: (Int) -> Unit) : Step()
        class Fight(
            val foe: String,
            val lv: Int,
            val boss: Story.Boss? = null,
            val side: Boolean = false,
            val event: String? = null,
            val tuning: Dungeons.Tuning? = null,
            val elite: Boolean = false,
            val spawnZoneId: String? = null,
            val foeNameOverride: String? = null,
            val vfxActorOverride: String? = null,
            val bossNodeId: String? = null,
            val intro: () -> String
        ) : Step()
        class Do(val fn: () -> Unit) : Step()
    }
    private val script = ArrayDeque<Step>()
    private var sceneCard: Story.Quest? = null   // 走到楼门口：先弹场景卡（进去 / 先不去）
    private var boss: Story.Boss? = null          // 正在打的大新闻 Boss（null = 普通剧情战）
    private var bossBack = false                  // 「卷土重来」型 Boss 已经回来过一次
    private var activeBossNodeId: String? = null
    private var activeBossMech: String? = null
    private var activeBossHit: Int = 0
    private var activeBossAtk0: Int = 0
    private var activeBossCapital: Int = -1
    private var activeCapitalUsed: Boolean = false
    private var capitalAlertT: Float = 0f
    private val bossStatusIcons = BossStatusRenderer()
    private var mechFlashT = 0f
    private var mechFlashId: String? = null
    private var statusTipMech: String? = null
    private var statusTipT = 0f
    private var bossEnrageFlashed = false
    private var turn = 0
    private var battleRegion = "plaza"
    private val bgs = mutableMapOf<String, Texture>()
    private var activeSpawnZoneId: String? = null
    private var battleUnitBuffs: MutableMap<String, BattleBuffs> = mutableMapOf()
    private var battleBagPage = 0
    private var battleTargetItemId = Items.REVIVE
    private var utilityPickItemId: String? = null
    private var utilityPickPage = 0
    private var sandboxBattle = false
    private var sandboxHpBackup: List<Int> = emptyList()
    private var sandboxSpendBackup = 0
    private var sandboxFractionBackup = 0L
    private var foeElite = false
    private var foeDisplayId = ""
    private var foeVfxActor = ""
    private var foeTitleOverride: String? = null

    private var talk: Step.Talk? = null
    private var talkT = 0f
    private val resultBanner = ResultBannerRenderer()
    private var choice: Step.Choose? = null
    private var questRunning = false

    private var shakeT = 0f
    private var shakeMaxT = 0f
    private var shakeAmp = 0f
    private var hitStopT = 0f
    private var foeFlashT = 0f
    private var allyFlashT = 0f
    private var castEffort = 1
    private var castIsUlt = false
    private var animT = 0f

    // ---------- 背景音乐（自己合成的电子风，无版权问题） ----------
    private var theme: Music? = null
    private var musicOn = true

    private val touchVec = Vector3()
    private val buttons = mutableListOf<Btn>()
    internal fun availableControls(): List<Btn> =
        if ((cast != null && !preview) || path.isNotEmpty()) emptyList() else buttons.toList()
    private val stars = List(70) { Triple(Random.nextFloat() * VW, Random.nextFloat() * VH, Random.nextFloat()) }

    private var booted = false

    override fun create() {
        platform?.markBoot("05:create_start")
        cam = OrthographicCamera()
        viewport = ExtendViewport(VW, VH, cam)
        batch = SpriteBatch()
        shapes = ShapeRenderer()
        book = ArtBook(batch)
        spells = SpellStage(batch)

        platform?.markBoot("06:load_content")
        market = Market(Gdx.files.internal("content/market.json").readString("UTF-8"))
        val rawWeather = Gdx.files.internal("content/weather.json").takeIf { it.exists() }?.readString("UTF-8")
        weatherSys = WeatherSystem(if (rawWeather != null) WeatherConfig.parse(rawWeather) else WeatherConfig.DEFAULT)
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
        platform?.markBoot("07:load_fonts")
        loadFonts()
        hud = Hud(shapes, batch)
        platform?.markBoot("08:load_sprites")
        loadSprites()
        platform?.markBoot("09:load_audio")
        loadMusic()
        loadCues()

        platform?.markBoot("10:load_prefs")
        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        val boot = ProgressStore.read(GdxProgressBag(prefs))
        episode = boot.episode
        totalSpend = boot.totalSpend
        fraction = boot.fraction
        market.restore(boot.ledger)
        field.restore(boot.field)
        playerName = prefs.getString("name", "")
        playerId = prefs.getString("playerId", "")
        if (playerName.isNotBlank() && playerId.isBlank()) {
            // 老玩家（v0.5.1 及以前建的角色）补发一个玩家 ID
            playerId = SaveFile.newPlayerId()
            prefs.putString("playerId", playerId)
            prefs.flush()
        }
        hairStyle = prefs.getInteger("hairStyle", 0).coerceIn(0, PlayerLook.HAIR_STYLES.lastIndex)
        hairColor = prefs.getInteger("hairColor", 0).coerceIn(0, PlayerLook.HAIR_COLORS.lastIndex)
        clothColor = prefs.getInteger("clothColor", 1).coerceIn(0, PlayerLook.CLOTH_COLORS.lastIndex)
        musicOn = prefs.getBoolean("music", true)
        effectsOn = prefs.getBoolean("effects",musicOn)
        musicVolume = prefs.getFloat("musicVolume",AudioLevels.MUSIC_DEFAULT).coerceIn(0f,1f)
        effectsVolume = prefs.getFloat("effectsVolume",AudioLevels.EFFECTS_DEFAULT).coerceIn(0f,1f)
        soft = prefs.getBoolean("soft",true)
        motion = prefs.getBoolean("motion",true)
        fast = prefs.getBoolean("speed",false)
        hd2dQualityTier = com.aitrainer.game.world.Hd2dSceneRules.QualityTier.entries.firstOrNull {
            it.name == prefs.getString("hd2dQuality", com.aitrainer.game.world.Hd2dSceneRules.QualityTier.MID.name)
        } ?: com.aitrainer.game.world.Hd2dSceneRules.QualityTier.MID
        hd2dPerfEnabled = prefs.getBoolean("hd2dPerf", false)
        worldMap.setQualityTier(hd2dQualityTier)
        worldMap.setPerfSamplingEnabled(hd2dPerfEnabled)
        loadDirector()
        // 语言：玩家选过就用选的，没选过跟手机系统语言
        I18n.set(I18n.Lang.fromCode(prefs.getString("lang", "")) ?: I18n.fromSystem())
        platform?.markBoot("11:build_avatar")
        rivalAvatar = PlayerLook.build(0, 2, 1, back = false)
        rebuildPlayerLook()

        loadProgress()
        directorRuntime?.setStoryProgress(questIdx)
        if (playerName.isBlank()) {
            scene = "CREATE"
            message = t("msg.welcomeNew")
            if (!prefs.getBoolean("seenGuide", false)) {
                introGuide = true
                introPage = 0
                preloadIntroAudio()
            }
        } else if (totalSpend >= budgetCap) {
            scene = "END"
            message = t("end.cardDeclined", playerName, bill())
        } else {
            scene = "MAP"
            message = t("msg.mapHint", playerName)
        }
        rebuildButtons()
        updateMusic()
        if (scene == "MAP") maybeAutoRunDirector()
        platform?.markBoot("12:create_done")

        Gdx.input.inputProcessor = object : InputAdapter() {
            override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if (cast != null && !preview) return true
                if (path.isNotEmpty()) {
                    path.clear()
                    autoQuestId = null
                    message = t("guide.stop")
                    return true
                }
                touchVec.set(screenX.toFloat(), screenY.toFloat(), 0f)
                viewport.unproject(touchVec)
                if (!settings && !preview && !introGuide && inspectId!=null &&
                    touchVec.y in 280f..443f && posePointer<0) {
                    poseStart=touchVec.x
                    poseStartIndex=galleryPose
                    moved=false
                    posePointer=pointer
                    return true
                }
                if (settings && !directorPage && touchVec.x in 18f..252f &&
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
                            autoQuestId = null
                            heldDir = b.hold
                            heldPointer = pointer
                            heldT = 0.28f
                        }
                        b.onClick()
                        if (b.hold == null && cast == null) cue("tap",.16f)
                        return true
                    }
                }
                if (scene == "BATTLE" && !preview && !settings) {
                    val barTopY = 374f + topPad * .62f
                    val bossMechShown = activeBossMech ?: boss?.mech
                    val hitMech = BossStatusIcons.hitTest(
                        bossMechShown, activeCapitalUsed, barTopY, touchVec.x, touchVec.y
                    )
                    if (hitMech != null) {
                        if (statusTipMech == hitMech && statusTipT > 0f) {
                            statusTipMech = null
                            statusTipT = 0f
                        } else {
                            statusTipMech = hitMech
                            statusTipT = BossStatusIcons.TIP_DURATION
                        }
                        cue("tap", .16f)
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
                if(pointer==posePointer) {
                    touchVec.set(screenX.toFloat(),screenY.toFloat(),0f)
                    viewport.unproject(touchVec)
                    val distance=touchVec.x-poseStart
                    if(abs(distance)>12f) moved=true
                    if(moved) galleryPose=(poseStartIndex+(distance/73f).roundToInt()).mod(4)
                    return true
                }
                if (!settings || dragPointer != pointer) return false
                touchVec.set(screenX.toFloat(),screenY.toFloat(),0f)
                viewport.unproject(touchVec)
                slide(touchVec.x)
                return true
            }

            override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
                if(pointer==posePointer) {
                    if(!moved) galleryPose=(galleryPose+1)%4
                    posePointer=-1
                    return true
                }
                if (pointer == dragPointer) {
                    dragPointer = -1
                    saveMix()
                    if (!dragMusic && effectsOn) battleAudio.audition(effectsVolume)
                    return true
                }
                if (pointer == heldPointer) { heldDir = null; heldPointer = -1 }
                return false
            }

            override fun keyDown(keycode: Int): Boolean {
                if (settings || premiere || introGuide || worldView != null || world.inInterior || bossHallNodeId != null || activeDungeonId != null || guide != null || teamView || archive.isNotEmpty() || preview || scene != "MAP") return false
                path.clear()
                autoQuestId = null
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

            override fun scrolled(amountX: Float, amountY: Float): Boolean {
                if (worldView != WorldView.BOARD || kotlin.math.abs(amountY) < 0.01f) return false
                val total = AiBosses.leaderboard(questIdx, market.total(), world)
                val maxPage = BossBoardLogic.sliceLeaderboard(total, boardPage).pageCount - 1
                val next = (boardPage + if (amountY > 0f) 1 else -1).coerceIn(0, maxPage)
                if (next != boardPage) {
                    boardPage = next
                    rebuildButtons()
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
        (Story.REGIONS + "premiere").forEach { r ->
            val path = "art/edition/packed/$r.jpg"
            if (Gdx.files.internal(path).exists()) {
                val tex = Texture(Gdx.files.internal(path))
                tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
                bgs[r] = tex
            }
        }
    }

    /** Field, dialogue, party and roster use the actor's own pixel portrait. */
    private fun display(id: String?,x: Float,y: Float,h: Float,w: Float) {
        val key=if(id=="qwen") "qianwen" else id ?: return
        when {
            key=="rival" -> rivalAvatar?.draw(batch,x,y,h)
            book.boss(key) -> book.paint(book.portrait(key),x,y,h,w)
            key in market.profiles -> book.paint(book.field(key),x,y,h,w)
        }
    }

    private fun avatar(x: Float,y: Float,h: Float,back: Boolean) {
        (if(back) playerBack else playerFront)?.draw(batch,x,y,h)
    }

    private lateinit var battleAudio: BattleAudio
    private val cues = mutableMapOf<String, com.badlogic.gdx.audio.Sound>()

    private fun cue(name: String, volume: Float = .42f, pitch: Float = 1f) {
        if (effectsOn) cues[name]?.play(volume * effectsVolume, pitch, 0f)
    }

    private fun loadCues() {
        battleAudio = BattleAudio(spells.score,platform)
        for (name in listOf("tap","win")) {
            try {
                cues[name] = Gdx.audio.newSound(Gdx.files.internal("art/audio/cue_$name.ogg"))
            } catch (e: Exception) {
                platform?.logError("Sound $name", e)
            }
        }
    }

    private fun preloadActorAudio(actorId: String, rank: Int = rankOf(actorId)) {
        val def = cards[actorId] ?: return
        val skills = buildList {
            def.skills.forEach { add(it.id) }
            if (actorId in market.profiles) add("art.$rank")
        }
        battleAudio.preloadActor(actorId, skills, rank)
    }

    private fun preloadIntroAudio() {
        val lightSkill = cards["gpt"]?.skills?.firstOrNull()?.id ?: "guard"
        battleAudio.preloadActor("gpt", listOf(lightSkill, "signature"), 11)
        battleAudio.preloadActor("doubao", listOf(cards["doubao"]?.skills?.firstOrNull()?.id ?: "signature"), 0)
    }

    private fun loadMusic() {
        fun load(path: String): Music? = try {
            if (Gdx.files.internal(path).exists()) Gdx.audio.newMusic(Gdx.files.internal(path)).apply {
                isLooping = true
                volume = AudioLevels.musicGain(musicVolume)
            } else null
        } catch (e: Exception) {
            platform?.logError("载入音乐 $path", e)
            null
        }
        theme = load("art/audio/theme.mp3")
    }

    private fun updateMusic() {
        val track = theme ?: return
        try {
            track.volume = AudioLevels.musicGain(musicVolume)
            if (musicOn && !track.isPlaying) track.play()
            if (!musicOn && track.isPlaying) track.pause()
        } catch (e: Throwable) {
            platform?.logError("播放音乐", e)
        }
    }

    private var settings = false
    private var notice = ""

    // ---------- AI 导演（stage4/5 接线；未配置/未启用时零行为变化） ----------
    private var directorPage = false
    private var directorHost: DirectorHost? = null
    private var directorConfig = DirectorConfig()
    private var directorRuntime: DirectorRuntime? = null
    private var directorBudgetIdx = 0
    private var directorHasCredential = false
    private var directorPlaintextConsentPending = false
    private var lastDirectorAutoRunMs = 0L
    private var activeDirectorParams = EnemyDirectorParams()
    private var activeDirectorEnemyId = ""
    private var directorBattleSeq = 0
    private var pendingDirectorTrigger: StoryTrigger? = null
    private var musicVolume = AudioLevels.MUSIC_DEFAULT
    private var effectsVolume = AudioLevels.EFFECTS_DEFAULT
    private var effectsOn = true
    private var dragPointer = -1
    private var dragMusic = false

    private fun saveMix() {
        Gdx.app.getPreferences("ai_trainer_save")
            .putBoolean("music",musicOn).putBoolean("effects",effectsOn)
            .putBoolean("soft",soft).putBoolean("motion",motion)
            .putFloat("musicVolume",musicVolume).putFloat("effectsVolume",effectsVolume).flush()
    }

    private fun slide(x: Float) {
        val value = ((x - 32f) / 206f).coerceIn(0f,1f)
        if (dragMusic) {
            musicVolume = value
            theme?.volume = AudioLevels.musicGain(value)
        } else effectsVolume = value
    }

    private fun settingsButtons() {
        if (directorPage) {
            directorButtons()
            return
        }
        fun toggleLabel(on: Boolean) = t(if (on) "prefs.on" else "prefs.off")
        action(176,412,76,30,t("director.title"),0) {
            directorPage = true
            notice = ""
            refreshDirectorCredentialFlag()
            rebuildButtons()
        }
        action(187,352,57,30,toggleLabel(musicOn),if(musicOn) 1 else 0) {
            musicOn = !musicOn
            updateMusic()
            saveMix()
            rebuildButtons()
        }
        action(187,261,57,30,toggleLabel(effectsOn),if(effectsOn) 1 else 0) {
            effectsOn = !effectsOn
            if (!effectsOn) {
                battleAudio.stop()
                cues.values.forEach { it.stop() }
            }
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
        action(139,68,113,31,t("prefs.motion")+" · "+toggleLabel(motion),if (motion) 1 else 0) {
            motion = !motion
            if (!motion) {
                spells.skipBossShow()
                resultBanner.clearTeamLevelUp()
            }
            saveMix()
            rebuildButtons()
        }
        action(18,17,234,40,t("btn.back"),2) {
            settings = false
            directorPage = false
            saveMix()
            rebuildButtons()
        }
    }

    private fun drawSettings() {
        if (directorPage) {
            drawDirectorSettings()
            return
        }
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
        hud.label(t("prefs.title"),16f,427f,150f,Color.WHITE,19f)
        hud.label(t("prefs.music"),28f,367f,102f,Color.WHITE,13f,Align.left)
        hud.label(t("prefs.effects"),28f,276f,102f,Color.WHITE,13f,Align.left)
        hud.label((musicVolume*100).roundToInt().toString()+"%",132f,367f,46f,hud.mint,12f)
        hud.label((effectsVolume*100).roundToInt().toString()+"%",132f,276f,46f,hud.amber,12f)
        hud.label(t("prefs.files"),16f,191f,238f,hud.muted,11f)
        hud.paragraph(notice,22f,131f,226f,29f,10f)
        batch.end()
    }


    // ==================== AI 导演设置与运行（stage4/5） ====================

    private fun directorCredentialRef() = directorConfig.credentialRef ?: "modelApiKey"

    private fun refreshDirectorCredentialFlag() {
        directorHasCredential = try {
            directorHost?.credentialStore?.get(directorCredentialRef()) != null
        } catch (e: Exception) {
            false
        }
    }

    /** 读非敏感配置（地址/模型/预算/开关）；密钥只在 Keystore 里，这里不碰明文。 */
    private fun loadDirector() {
        directorHost = try {
            platform?.directorHost()
        } catch (e: Exception) {
            platform?.logError("导演平台初始化", e)
            null
        }
        val prefs = Gdx.app.getPreferences("ai_trainer_director")
        directorBudgetIdx = prefs.getInteger("budgetIdx", 0)
            .coerceIn(0, DirectorSettings.budgetPresets.lastIndex)
        val preset = DirectorSettings.budgetPresets[directorBudgetIdx]
        directorConfig = DirectorConfig(
            enabled = prefs.getBoolean("enabled", false),
            apiBaseUrl = prefs.getString("apiBaseUrl", ""),
            model = prefs.getString("model", ""),
            credentialRef = "modelApiKey",
            maxRequestsPerRun = preset.first,
            maxTokensPerRun = preset.second,
            maxCostMicrosPerRun = preset.third,
            plaintextHttpConsent = prefs.getBoolean("plaintextHttpConsent", false)
        )
        // Legacy config enabled before explicit consent existed:
        // fail closed until the player consents for this endpoint.
        if (directorConfig.enabled &&
            DirectorSettings.validate(directorConfig, true).errors.contains(
                DirectorSettings.ERROR_PLAINTEXT_HTTP_CONSENT_REQUIRED
            )
        ) {
            directorConfig = directorConfig.copy(enabled = false)
        }
        refreshDirectorCredentialFlag()
        rebuildDirectorRuntime()
    }

    private fun saveDirectorConfig() {
        Gdx.app.getPreferences("ai_trainer_director")
            .putBoolean("enabled", directorConfig.enabled)
            .putString("apiBaseUrl", directorConfig.apiBaseUrl)
            .putString("model", directorConfig.model)
            .putInteger("budgetIdx", directorBudgetIdx)
            .putBoolean("plaintextHttpConsent", directorConfig.plaintextHttpConsent)
            .flush()
        rebuildDirectorRuntime()
    }

    private fun rebuildDirectorRuntime() {
        val host = directorHost
        directorRuntime = if (host == null) null else try {
            DirectorRuntime.create(
                config = directorConfig,
                credentialProvider = { host.credentialStore.get(directorCredentialRef()) },
                storageDir = host.storageDir,
                webTransport = PinnedWebTransport(),
                apiTransport = PinnedApiTransport()
            )
        } catch (e: Exception) {
            platform?.logError("导演运行时初始化", e)
            null
        }
        // 重建运行时会丢掉剧情进度。不补回去的话，已发生的剧情节点会被当成未来节点收下。
        directorRuntime?.setStoryProgress(questIdx)
    }

    private fun directorValidation() =
        DirectorSettings.validate(directorConfig, directorHasCredential)

    private fun directorResultText(result: DirectorRunResult): String = when (result) {
        is DirectorRunResult.Skipped -> t("director.skipped")
        is DirectorRunResult.Paused -> t("director.paused")
        is DirectorRunResult.Failed -> t("director.failed", result.code)
        is DirectorRunResult.Submitted -> when (val r = result.applyResult) {
            is ApplyResult.Applied -> t("director.applied")
            is ApplyResult.Paused -> t("director.paused")
            is ApplyResult.Rejected -> t("director.failed", r.issues.firstOrNull()?.code?.name ?: "REJECTED")
            is ApplyResult.FailedRolledBack -> t("director.failed", r.code.name)
        }
    }

    /** 手动运行一次（设置页按钮）：结果写 notice，失败也只是沿用当前设定。 */
    private fun runDirectorNow() {
        val runtime = directorRuntime
        if (runtime == null) {
            notice = t("director.unavailable")
            rebuildButtons()
            return
        }
        val validation = directorValidation()
        if (validation.errors.isNotEmpty()) {
            notice = t("director.invalid", validation.errors.joinToString(","))
            rebuildButtons()
            return
        }
        notice = t("director.running")
        rebuildButtons()
        val started = runtime.runOnceAsync { result ->
            Gdx.app.postRunnable {
                notice = directorResultText(result)
                if (settings) rebuildButtons()
            }
        }
        if (!started) notice = t("director.running")
    }

    /**
     * 自动运行：进地图/战斗结束后触发，10 分钟内最多一次（控费用）。
     * 失败/暂停静默沿用当前设定；只有真正应用了改动才在地图上提示一句。
     */
    private fun maybeAutoRunDirector() {
        val runtime = directorRuntime ?: return
        val now = System.currentTimeMillis()
        if (!DirectorUiState.shouldAutoRun(runtime.isActive(), lastDirectorAutoRunMs, now)) return
        lastDirectorAutoRunMs = now
        runtime.runOnceAsync { result ->
            val applied = result is DirectorRunResult.Submitted &&
                result.applyResult is ApplyResult.Applied
            if (applied) Gdx.app.postRunnable {
                if (scene == "MAP" && !storyBusy() && !settings) {
                    message = t("director.applied")
                    rebuildButtons()
                }
            }
        }
    }

    private fun directorButtons() {
        fun toggleLabel(on: Boolean) = t(if (on) "prefs.on" else "prefs.off")
        val host = directorHost
        action(140,398,112,32,toggleLabel(directorConfig.enabled),
            if (directorConfig.enabled) 1 else 0) {
            if (host == null) {
                notice = t("director.unavailable")
            } else {
                val res = DirectorUiState.toggleEnabled(
                    directorConfig, directorHasCredential, directorPlaintextConsentPending
                )
                directorConfig = res.config
                directorPlaintextConsentPending = res.plaintextConsentPending
                notice = when {
                    res.noticeKey == null -> ""
                    res.noticeArg != null -> t(res.noticeKey, res.noticeArg)
                    else -> t(res.noticeKey)
                }
                if (res.shouldSave) saveDirectorConfig()
            }
            rebuildButtons()
        }
        action(18,356,234,34,t("director.apiUrl")) {
            host?.promptText(t("director.promptUrl"), "https://api.example.com/v1",
                directorConfig.apiBaseUrl, false) { text ->
                if (text != null) {
                    directorPlaintextConsentPending = false
                    directorConfig = DirectorUiState.onApiUrlChanged(directorConfig, text)
                    notice = t("director.saved")
                    saveDirectorConfig()
                }
                rebuildButtons()
            } ?: run { notice = t("director.unavailable"); rebuildButtons() }
        }
        action(18,314,234,34,t("director.model")) {
            host?.promptText(t("director.promptModel"), "model",
                directorConfig.model, false) { text ->
                if (text != null) {
                    directorConfig = directorConfig.copy(model = text.trim())
                    notice = t("director.saved")
                    saveDirectorConfig()
                }
                rebuildButtons()
            } ?: run { notice = t("director.unavailable"); rebuildButtons() }
        }
        action(18,272,150,34,t("director.credential")) {
            // 密码模式输入，永不预填；保存后只记「已设置」，不回显。
            host?.promptText(t("director.promptCredential"), "",
                "", true) { text ->
                if (!text.isNullOrBlank()) {
                    try {
                        host.credentialStore.put(directorCredentialRef(), text.trim())
                        directorHasCredential = true
                        notice = t("director.saved")
                        rebuildDirectorRuntime()
                    } catch (e: Exception) {
                        platform?.logError("保存导演密钥", e)
                        notice = t("director.failed", "KEYSTORE")
                    }
                }
                rebuildButtons()
            } ?: run { notice = t("director.unavailable"); rebuildButtons() }
        }
        action(174,272,78,34,t("director.credentialClear"),0) {
            try {
                host?.credentialStore?.delete(directorCredentialRef())
            } catch (e: Exception) {
                platform?.logError("清除导演密钥", e)
            }
            directorHasCredential = false
            if (directorConfig.enabled) {
                directorConfig = directorConfig.copy(enabled = false)
                saveDirectorConfig()
            } else {
                rebuildDirectorRuntime()
            }
            notice = t("director.saved")
            rebuildButtons()
        }
        action(140,230,112,32,t("director.budget$directorBudgetIdx"),0) {
            val (nextIdx, nextCfg) = DirectorUiState.nextBudgetPreset(directorConfig, directorBudgetIdx)
            directorBudgetIdx = nextIdx
            directorConfig = nextCfg
            saveDirectorConfig()
            rebuildButtons()
        }
        action(18,188,150,36,t("director.runNow"),2) { runDirectorNow() }
        action(174,188,78,36,t("director.ask"),0) { directorAsk() }
        action(18,17,234,40,t("btn.back"),2) {
            directorPage = false
            notice = ""
            rebuildButtons()
        }
    }

    private fun drawDirectorSettings() {
        studioLights()
        batch.begin()
        hud.label(t("director.title"),16f,452f,238f,Color.WHITE,19f)
        hud.label(t("director.enable"),28f,414f,110f,Color.WHITE,13f,Align.left)
        hud.paragraph(
            if (directorConfig.apiBaseUrl.isBlank()) "—" else directorConfig.apiBaseUrl,
            28f,352f,214f,20f,10f)
        hud.paragraph(
            if (directorConfig.model.isBlank()) "—" else directorConfig.model,
            28f,310f,214f,20f,10f)
        hud.label(
            t(if (directorHasCredential) "director.credentialSet" else "director.credentialMissing"),
            28f,264f,214f,hud.muted,11f,Align.left)
        hud.label(t("director.budget"),28f,246f,110f,Color.WHITE,13f,Align.left)
        hud.paragraph(t("director.costWarn"),22f,178f,226f,44f,10f)
        hud.paragraph(
            if (directorConfig.enabled) t("director.statusOn") else t("director.statusOff"),
            22f,128f,226f,30f,10f)
        hud.paragraph(
            notice.ifBlank {
                if (directorValidation().warnings.isNotEmpty() &&
                    !directorConfig.plaintextHttpConsent
                ) t("director.plaintextWarn") else ""
            },
            22f,94f,226f,30f,10f)
        batch.end()
    }

    /**
     * 角色对话（stage5）：撞到非主线 NPC 且导演已启用时，玩家输入一句话，
     * 模型以角色口吻回一句；任何失败都回退预设句。对话结构上无写权限，
     * 玩家输入只是资料，改不了敌方参数、剧情与玩家数据。
     */
    private fun directorTalk(npcId: String) {
        val runtime = directorRuntime ?: return
        val host = directorHost ?: return
        if (!runtime.isActive()) return
        val name = cardName(npcId)
        host.promptText(t("director.talkPrompt", name), t("director.talkHint"), "", false) { text ->
            val line = text?.trim().orEmpty()
            if (line.isEmpty()) return@promptText
            message = t("director.talkThinking", name)
            rebuildButtons()
            val started = runtime.dialogueAsync(npcId, name, line) { reply ->
                Gdx.app.postRunnable {
                    if (scene == "MAP" && !storyBusy()) {
                        talk = Step.Talk({ name }, if (npcId in cards) npcId else null) {
                            reply ?: t("director.talkFallback", name)
                        }
                        talkT = 0f
                    }
                    rebuildButtons()
                }
            }
            if (!started) {
                message = t("director.talkFallback", name)
                rebuildButtons()
            }
        }
    }

    /**
     * 独立玩家询问入口（stage5 gap）：在导演设置页直接问状态/异常，
     * 不依赖撞 NPC。对话零写入；模型失败时用只读状态摘要兜底。
     */
    private fun directorAsk() {
        val runtime = directorRuntime
        val host = directorHost
        if (runtime == null || host == null) {
            notice = t("director.unavailable")
            rebuildButtons()
            return
        }
        host.promptText(t("director.askPrompt"), t("director.askHint"), "", false) { text ->
            val line = text?.trim().orEmpty()
            if (line.isEmpty()) return@promptText
            notice = t("director.askThinking")
            rebuildButtons()
            val started = runtime.playerQueryAsync(line) { reply ->
                Gdx.app.postRunnable {
                    notice = reply ?: directorStatusText()
                    rebuildButtons()
                }
            }
            if (!started) {
                notice = directorStatusText()
                rebuildButtons()
            }
        }
    }

    /** 模型不可用时的确定性状态/异常摘要（只读，不写任何状态）。 */
    private fun directorStatusText(): String {
        val st = directorRuntime?.statusSummary() ?: return t("director.unavailable")
        val base = t(
            "director.statusSummary", st.registryVersion, st.battlesStarted,
            st.wins, st.losses, st.pendingStoryNodes
        )
        val errors = if (st.recentErrorCodes.isEmpty()) t("director.noAnomaly")
            else t("director.anomaly", st.recentErrorCodes.joinToString(","))
        return base + "\n" + errors
    }

    /**
     * 导演新增剧情节点的呈现：只有对话/选择，绝不发奖励、不解锁、
     * 不推进主线（正常解锁与奖励路径完全不变）。呈现后记 RunLog 防重播。
     */
    private fun presentDirectorNodes(trigger: StoryTrigger) {
        val runtime = directorRuntime ?: return
        val nodes = runtime.pendingStoryNodes(trigger)
        if (nodes.isEmpty()) return
        val steps = mutableListOf<Step>()
        for (node in nodes) {
            runtime.markStoryNodeShown(node.nodeId, System.currentTimeMillis())
            steps += directorNodeSteps(node)
        }
        val wasRunning = questRunning
        questRunning = true
        pushFront(steps)
        // Inside a running script the outer nextStep loop picks these
        // up; only kick the script when nothing else is driving it.
        if (!wasRunning && talk == null && choice == null && scene == "MAP") nextStep()
    }

    private fun directorNodeSteps(node: StoryNode): List<Step> {
        val steps = mutableListOf<Step>()
        for (line in node.lines) {
            val speaker = line.speakerId
            steps += Step.Talk(
                { directorSpeakerName(speaker) },
                if (speaker in cards) speaker else null
            ) { line.text }
        }
        if (node.branches.isNotEmpty()) {
            steps += Step.Choose(
                { directorSpeakerName(node.actors.first()) },
                node.actors.firstOrNull { it in cards },
                { t("director.branchPrompt") },
                node.branches.indices.map { i -> { t("director.branchOption", i + 1) } }
            ) { pick ->
                val nextId = node.branches.getOrNull(pick)?.nextNodeId
                val next = nextId?.let { directorRuntime?.storyNodeById(it) }
                if (next != null) {
                    directorRuntime?.markStoryNodeShown(next.nodeId, System.currentTimeMillis())
                    pushFront(directorNodeSteps(next))
                }
            }
        }
        return steps
    }

    private fun directorSpeakerName(id: String): String = when (id) {
        "narrator" -> narrator()
        "chief" -> chief()
        "rival" -> t("npc.rival")
        "player" -> playerName
        else -> cardName(id)
    }

    private fun rebuildPlayerLook() {
        playerFront?.dispose()
        playerBack?.dispose()
        playerFront = PlayerLook.build(hairStyle, hairColor, clothColor, back = false)
        playerBack = PlayerLook.build(hairStyle, hairColor, clothColor, back = true)
    }

    /**
     * 剧情版数值（照网页版 game.js 的 STORY 公式）：各家底子拉近，等级真正起作用（每级 +6%）
     */
    private fun mkUnit(id: String, lv: Int, fallbackId: String? = null, tuning: Dungeons.Tuning? = null): Mon =
        UnitStats.resolveUnit(cards, id, lv, fallbackId, tuning)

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
        val pl = Layouts.of(WorldTree.PLAZA)!!
        px = pl.entry.x
        py = pl.entry.y
        lastRegion = WorldTree.PLAZA
        world = WorldState(currentMapId = WorldTree.PLAZA, mapX = px, mapY = py)
        weatherState = WeatherState()
        weatherOverlay.snap(currentWeatherVisuals())
        prefs.flush()
        resultBanner.clearTeamLevelUp()
        scene = "MAP"
        facingUp = false
        message = t("msg.mapHint", playerName)
        saveProgress()
        rebuildButtons()
        updateMusic()
    }

    // ==================== 32 张独立地图 + 传送点 + 副本 + 野怪精英（T17–T21） ====================

    private fun curQuest(): Story.Quest? = Story.QUESTS.getOrNull(questIdx)
    private fun era() = Story.eraOf(questIdx)
    private fun questTitle(): String = curQuest()?.let { t("q.${it.id}") } ?: t("q.done")
    private fun storyBusy() = questRunning || talk != null || choice != null || sceneCard != null || teamView
    private fun recruited(id: String) = PartyRoster.isRecruited(id, party, bench)

    /** 把主线节点映射到 32 张新图中的准确地点 */
    private fun questLocation(q: Story.Quest): Pair<String, WorldCell> =
        MapNavigation.questLocation(q)

    private fun stepSpawns() {
        MapNavigation.stepSpawnCooldowns(spawnCooldowns)
        if (world.luredZones.isNotEmpty()) {
            val cleared = world.luredZones.filter { (spawnCooldowns[it] ?: 0) <= 0 }.toSet()
            if (cleared.isNotEmpty()) world = world.copy(luredZones = world.luredZones - cleared)
        }
    }

    private fun zoneAnchor(l: MapLayout, z: SpawnZone): Pair<Int, Int>? =
        MapNavigation.zoneAnchor(l, z)

    private fun zoneBeast(z: SpawnZone): Wild.Beast? =
        MapNavigation.zoneBeastId(z, spawnPicks)?.let { Wild.byId[it] }

    private fun spawnAtCell(l: MapLayout, x: Int, y: Int): Pair<SpawnZone, Wild.Beast>? {
        val hit = MapStepResolver.spawnSpecAt(l, x, y, party.isEmpty(), spawnCooldowns, spawnPicks) ?: return null
        val beast = Wild.byId[hit.second.id] ?: return null
        return hit.first to beast
    }

    private fun npcOnLayout(l: MapLayout, x: Int, y: Int): com.aitrainer.game.world.NpcSpot? =
        MapStepResolver.npcAt(l, x, y, curQuest()?.id)

    private fun movePlayer(dx: Int, dy: Int) {
        if (scene != "MAP" || storyBusy()) return
        if (dy != 0) facingUp = dy < 0
        playerFacingDir = com.aitrainer.game.world.Hd2dSceneRules.resolveFacing(dx, dy, playerFacingDir)
        val l = currentLayout()
        val nx = px + dx
        val ny = py + dy
        val npc = npcOnLayout(l, nx, ny)
        if (npc != null) {
            heldDir = null
            autoQuestId = null
            if (npc.id == "guild") {
                openBagShop(BagShopMode.GUILD)
                return
            }
            val q = curQuest()
            if (q != null && q.npc == npc.id) startQuest(q)
            else directorTalk(npc.id)
            return
        }
        if (!l.walkable(nx, ny)) {
            shakeT = 0.14f
            shakeMaxT = 0.14f
            shakeAmp = 2f
            return
        }
        fromX = px
        fromY = py
        px = nx
        py = ny
        field.step()
        stepSpawns()
        world = UtilityItems.stepWorld(world)
        weatherState = weatherSys.onSteps(weatherState, 1, world.currentMapId, world.inInterior || bossHallNodeId != null, weatherRandom)
        stepBob = stepDuration
        if (++stepsSinceSave >= 12) saveProgress()

        when (val ev = MapStepResolver.resolveArrival(
            layout = l,
            x = px,
            y = py,
            pathEmpty = path.isEmpty(),
            currentQuest = curQuest(),
            autoQuestId = autoQuestId,
            partyEmpty = party.isEmpty(),
            spawnCooldowns = spawnCooldowns,
            spawnPicks = spawnPicks
        )) {
            is MapStepResolver.ArrivalEvent.PortalHit -> {
                heldDir = null
                teleportViaPortal(ev.portal)
            }
            is MapStepResolver.ArrivalEvent.QuestJoinCard -> {
                heldDir = null
                autoQuestId = null
                sceneCard = ev.quest
                rebuildButtons()
            }
            is MapStepResolver.ArrivalEvent.EnterBuilding -> {
                heldDir = null
                autoQuestId = null
                enterBuildingInterior(ev.nodeId)
            }
            is MapStepResolver.ArrivalEvent.OpenDungeonGate -> {
                heldDir = null
                autoQuestId = null
                openDungeonGate(ev.dungeonId)
            }
            is MapStepResolver.ArrivalEvent.AssocDoor -> {
                heldDir = null
                if (ev.joinQuest != null) {
                    sceneCard = ev.joinQuest
                    rebuildButtons()
                } else {
                    message = t("bld.assoc") + "\n" + t("place.assoc")
                }
            }
            MapStepResolver.ArrivalEvent.OpenPlazaBoard -> {
                heldDir = null
                autoQuestId = null
                openWorldView(WorldView.BOARD)
            }
            MapStepResolver.ArrivalEvent.CampHeal -> {
                heldDir = null
                val res = BattleBilling.applyCampHeal(party, totalSpend, budgetCap)
                if (res.healedCount == 0) {
                    message = t("camp.full")
                } else {
                    totalSpend = res.totalSpend
                    message = t("camp.heal", playerName, res.cost)
                    saveProgress()
                    if (res.exceeded) triggerEnd(t("end.cardDeclined", playerName, totalSpend))
                }
            }
            is MapStepResolver.ArrivalEvent.WildSpawn -> {
                if (world.isolatorSteps > 0) {
                    heldDir = null
                    path.clear()
                    message = "信号隔离器已拦截野怪遭遇（剩余 ${world.isolatorSteps} 步）"
                    return
                }
                val beast = Wild.byId[ev.beastId] ?: return
                heldDir = null
                path.clear()
                promptSpawnFight(l, ev.zone, beast)
            }
            MapStepResolver.ArrivalEvent.None -> Unit
        }
    }

    private fun promptSpawnFight(l: MapLayout, zone: SpawnZone, beast: Wild.Beast) {
        val node = WorldTree.node(l.id)
        val depth = node?.depth ?: 0
        // AI 导演剧情强度：只增强野怪等级（强度 1.0 = 原样，未配置零变化）。
        val intensity = directorRuntime?.storyIntensity(System.currentTimeMillis()) ?: 1.0
        val lv = BattleSetup.spawnLevel(teamLv, beast.strength, depth, zone.elite, intensity)
        val title = if (zone.elite) t("world.elitePrefix", cardName(beast.id)) else cardName(beast.id)
        val tuning = if (zone.elite) Dungeons.Tunings.ELITE else null
        runScript(listOf(Step.Choose({ title }, null,
            { t("wild.ask", title, lv) },
            listOf({ t("btn.fight") }, { t("side.no") })) { pick ->
            if (pick == 0) pushFront(listOf(Step.Fight(
                foe = beast.id,
                lv = lv,
                side = true,
                tuning = tuning,
                elite = zone.elite,
                spawnZoneId = zone.id,
                foeNameOverride = title
            ) { t("side.in", title) }))
        }))
    }

    private fun npcName(n: Story.Npc): String = n.art?.let { cards[it] }?.let { name(it) } ?: t("npc.${n.id}")
    private fun cardName(id: String): String = I18n.opt("card.$id") ?: cards[id]?.let { name(it) } ?: id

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
                is Step.Talk -> { talk = s; talkT = 0f; rebuildButtons(); return }
                is Step.Choose -> { choice = s; rebuildButtons(); return }
                is Step.Fight -> { startStoryFight(s); return }
            }
        }
    }

    private fun chief() = t("npc.chief")
    private fun narrator() = t("npc.narrator")
    private fun say(who: () -> String, art: String?, key: String, vararg args: Any?) =
        Step.Talk(who, art) { t(key, *args) }
    private fun aiSays(id: String, key: String) = Step.Talk({ cardName(id) }, id) { t(key) }

    private fun startQuest(q: Story.Quest) {
        val steps = mutableListOf<Step>()
        when (q.id) {
            "join" -> {
                steps += say(::chief, null, "story.join.1")
                steps += Step.Talk(::chief, null) { t("story.join.2", playerName) }
                val picks = Campaign.starters
                steps += Step.Choose(::chief, null, { t("story.join.pick") }, picks.map { id -> { t("story.join.opt.$id") } }) { i ->
                    val lead = picks[i]
                    starter = lead
                    party.clear()
                    party.addAll(PartyRoster.buildStarterParty(lead, picks, teamLv) { id, lv -> mkUnit(id, lv) })
                    activeIdx = 0
                    pushFront(listOf(
                        aiSays(lead, "story.join.hi.$lead"),
                        say(::chief, null, "story.join.3"),
                        say(::chief, null, "story.join.4")
                    ))
                }
            }
            "arena2023" -> {
                val foeId = "ernie"
                steps += say({ t("npc.rival") }, null, "story.arena.1")
                steps += aiSays(foeId, "story.arena.2")
                steps += Step.Fight(foeId, 8, null, event = q.id) { t("story.arena.in", cardName(foeId)) }
                steps += Step.Talk({ cardName(foeId) }, foeId) { t("story.arena.win", cardName(foeId)) }
                steps += Step.Do { drinks = min(99, drinks + 2) }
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
                val bossNodeId = AiBosses.ALL.firstOrNull { it.storyQuest == q.id }?.nodeId
                steps += Step.Talk(::narrator, null) { "【" + t("boss.${b.id}.title") + "】" }
                for (n in 1..b.lines) steps += say(::narrator, null, "boss.${b.id}.$n")
                if (I18n.opt("boss.${b.id}.mech") != null) steps += say(::narrator, null, "boss.${b.id}.mech")
                steps += Step.Fight(b.foe, b.lv, b, event = q.id, bossNodeId = bossNodeId) { t("battle.bossIn", t("boss.${b.id}.title"), cardName(b.foe), b.lv) }
                if (b.refund > 0) steps += Step.Do {
                    val refundRes = BattleBilling.applyBossRefund(totalSpend, fraction, b.refund)
                    totalSpend = refundRes.totalSpend
                    fraction = refundRes.fraction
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
        val completedQuest = curQuest()
        val oldEra = era()
        val prevTeamLv = teamLv
        teamLv += Story.LV_PER_QUEST
        resultBanner.triggerTeamLevelUp(prevTeamLv, teamLv, motion = motion, soft = soft)
        PartyRoster.levelUpRoster(party, bench, teamLv) { id, lv -> mkUnit(id, lv) }
        drinks = Story.DRINKS
        questIdx++
        // AI 导演：真实剧情进度进 RunLog；未来节点只呈现对话，不改奖励/解锁。
        if (completedQuest != null) {
            directorRuntime?.recordStoryProgress(
                completedQuest.id, questIdx, System.currentTimeMillis()
            )
            presentDirectorNodes(
                StoryTrigger(StoryTriggerType.STORY_PROGRESS, completedQuest.id)
            )
        }
        world = world.reconcile(questIdx, ownedIds())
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
        when (PartyRoster.recruitPartner(id, cards, party, bench, teamLv) { cid, lv -> mkUnit(cid, lv) }) {
            PartyRoster.RecruitOutcome.ALREADY_OR_INVALID -> return
            PartyRoster.RecruitOutcome.JOINED_BENCH -> {
                pushFront(listOf(Step.Talk(::narrator, id, banner = ResultBanner.Kind.RECRUIT, bannerName = cardName(id)) {
                    t("story.joinedBench", cardName(id))
                }))
            }
            PartyRoster.RecruitOutcome.JOINED_PARTY -> {
                pushFront(listOf(Step.Talk(::narrator, id, banner = ResultBanner.Kind.RECRUIT, bannerName = cardName(id)) {
                    t("story.joined", cardName(id))
                }))
            }
        }
    }

    // ==================== 战斗（剧情战：不能抓，赢了接着走剧本） ====================

    private fun startStoryFight(s: Step.Fight) {
        // AI 导演：按合法目录的 canonical id 注入该敌方参数（未配置 = 基线）。
        activeDirectorEnemyId = BattleSetup.resolveDirectorEnemyId(s.bossNodeId, s.event, s.foe)
        activeDirectorParams = directorRuntime?.paramsFor(activeDirectorEnemyId)
            ?: EnemyDirectorParams()
        directorBattleSeq++
        if (party.isEmpty()) party.add(mkUnit(starter.ifBlank { "doubao" }, teamLv))
        val vfxFallback = s.vfxActorOverride ?: (if (s.foe in cards) null else "moss")
        foeDisplayId = s.foe
        foeVfxActor = vfxFallback ?: s.foe
        foeTitleOverride = s.foeNameOverride ?: if (s.foe !in cards) cardName(s.foe) else null
        foeElite = s.elite
        activeSpawnZoneId = s.spawnZoneId
        val setup = BattleSetup.prepareFoe(
            foeId = s.foe,
            lv = s.lv,
            fallbackId = vfxFallback,
            tuning = s.tuning,
            bossId = s.boss?.id,
            bossMech = s.boss?.mech,
            explicitBossNodeId = s.bossNodeId,
            eventId = s.event,
            cards = cards,
            world = world,
            teamTotalNano = teamTotalNano(),
            directorParams = activeDirectorParams
        )
        foe = setup.foe
        activeBossNodeId = setup.bossNodeId
        activeBossMech = setup.bossMech
        activeBossHit = setup.bossHit
        activeBossAtk0 = setup.bossAtk0
        activeBossCapital = setup.bossCapital
        BattleSetup.preparePartyForBattle(party, setup.partyAtkMul)
        activeCapitalUsed = false
        capitalAlertT = 0f
        mechFlashT = 0f
        mechFlashId = null
        statusTipMech = null
        statusTipT = 0f
        bossEnrageFlashed = false
        boss = s.boss
        sideFight = s.side
        moment = MarketMoment.forQuest(s.event, starter)
        focused = false
        guarded = false
        parry = null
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
        hitStopT = 0f
        foeFlashT = 0f
        allyFlashT = 0f
        mechFlashT = 0f
        mechFlashId = null
        statusTipMech = null
        statusTipT = 0f
        bossEnrageFlashed = false
        planReply()
        val venueQuest = Story.QUESTS.firstOrNull { it.id == s.event }
        battleRegion = venueQuest?.let { questLocation(it).first } ?: activeBossNodeId ?: world.currentMapId
        activeIdx = PartyRoster.firstAliveIndex(party, activeIdx)
        battleItemsUsed.clear()
        battleUnitBuffs.clear()
        battleBagPage = 0
        battleFielded.clear()
        party.getOrNull(activeIdx)?.let { battleFielded += it.def.id }
        feedback.readings.clear()
        scene = "BATTLE"
        battleMenu = "MAIN"
        introT = 1.6f
        spells.clearVfx()
        if (boss != null || activeBossNodeId != null) {
            spells.triggerBossIntro(activeBossNodeId ?: boss?.id, soft = soft, motion = motion)
        }
        party.getOrNull(activeIdx)?.let { preloadActorAudio(it.def.id) }
        preloadActorAudio(foeVfxActor)
        message = s.intro()
        // AI 导演：真实战斗开始进 RunLog，决策时读回（模拟演练沙盒不写入）。
        if (!sandboxBattle) {
            directorRuntime?.recordBattleStarted(
                activeDirectorEnemyId, s.event, System.currentTimeMillis(), foe?.hpMax
            )
        }
        // 敌对剧情对话接管：Boss 与主线剧情战的开场白可由模型改写，失败保留预设句，零写入。
        if (!sandboxBattle && (boss != null || activeBossNodeId != null || s.event != null)) {
            val seq = directorBattleSeq
            val enemyId = activeDirectorEnemyId
            val foeName = foeTitleOverride ?: foe?.let { name(it) } ?: s.foe
            directorRuntime?.hostileDialogueAsync(enemyId, foeName, message) { line ->
                if (line != null) Gdx.app.postRunnable {
                    if (seq == directorBattleSeq && scene == "BATTLE") {
                        message = line
                        rebuildButtons()
                    }
                }
            }
        }
        rebuildButtons()
        updateMusic()
    }

    private fun endIntro() {
        if (introT <= 0f) return
        spells.skipBossShow()
        introT = 0f
        val me = party.getOrNull(activeIdx) ?: return
        message = t("battle.go", playerName, name(me))
    }

    private fun typeMul(a: String, b: String): Float =
        BattleSetup.typeMultiplier(chart, a, b)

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

    private fun remaining() = BattleBilling.remainingNano(budgetCap, totalSpend, fraction)
    private fun project() = market.project(party[activeIdx].def.id, "ollama" in supports(), projectSize)

    private fun chooseMove(i: Int, plan: Market.Project? = null) {
        val me = party[activeIdx]
        if (plan != null && !BattleBilling.canStartProject(plan.fits(remaining()), projectUsed, me.status)) return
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
        intent = engine().planReply(fighter(enemy), recovery, turn, activeBossMech ?: boss?.mech)
    }

    private fun dangerous(): Boolean =
        BattleSetup.isDangerousTurn(turn, activeDirectorParams)
    private fun incoming(sk: Skill) =
        t(BattleBilling.incomingIntentKey(Support.silence(supports(), turn), sk.pw, sk.eff, dangerous()))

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
                    battleFielded += unit.def.id
                    preloadActorAudio(unit.def.id)
                    if (unit !== old) message = t("switch.ok",playerName,name(old),name(unit))
                    battleMenu = "MAIN"
                    rebuildButtons()
                }
            }
        }
        action(16,7,238,26,t("btn.back"),0) { battleMenu = "MAIN"; rebuildButtons() }
    }

    // ---------- 战斗：先结算，后演出。规则在 battle/BattleEngine.kt，这里只负责扣费、存档和按结果播放 ----------
    private fun engine() = BattleEngine(
        BattleRules(chart, dmgFactor, domestic, Story.ACCUSED, weatherSys),
        battleRandom,
        activeDirectorParams
    )
    private fun fighter(m: Mon) = BattleBridge.fighter(m)
    private fun battleState() = BattleState(party.map(::fighter), activeIdx, fighter(requireNotNull(foe)), boss?.id,
        activeBossMech ?: boss?.mech, bossBack, sideFight, turn, intent, focused, guarded, exposed, shield, recovery,
        lastMove, parry, capital = activeBossCapital, capitalUsed = activeCapitalUsed,
        bossHit = activeBossHit, bossAtk0 = activeBossAtk0,
        weather = weatherState, indoor = isBattleSheltered(),
        buffs = party.getOrNull(activeIdx)?.let { battleUnitBuffs[it.def.id] } ?: BattleBuffs(),
        unitBuffs = battleUnitBuffs.toMap())

    /** 一回合播完后收下结算后的状态。血量已按 beat 设过，再设一次结果不变。 */
    private fun adopt(s: BattleState) {
        BattleBridge.applyParty(party, s)
        BattleBridge.applyFoe(foe, s)
        bossBack = s.bossBack
        activeCapitalUsed = s.capitalUsed
        turn = s.turn
        intent = s.intent
        focused = s.focused
        guarded = s.guarded
        parry = s.parry
        exposed = s.exposed
        shield = s.shield
        recovery = s.recovery
        lastMove = s.lastMove
        battleUnitBuffs.clear()
        battleUnitBuffs.putAll(s.unitBuffs)
    }

    private fun triggerHitFeedback(foeHit: Boolean, effort: Int, isUlt: Boolean) {
        val spec = BattleBilling.hitFeedbackSpec(effort, isUlt, soft = soft, fast = fast, motion = motion)
        hitStopT = max(hitStopT, spec.hitStopT)
        if (foeHit) foeFlashT = max(foeFlashT, spec.flash) else allyFlashT = max(allyFlashT, spec.flash)
        if (spec.shakeDur > 0f) {
            shakeT = max(shakeT, spec.shakeDur)
            shakeMaxT = max(shakeMaxT, spec.shakeDur)
            shakeAmp = max(shakeAmp, spec.shakeAmp)
        }
    }

    private fun triggerMechFlash(mech: String?) {
        if (mech != null && mech in BossStatusIcons.ICON_ASSETS) {
            mechFlashId = mech
            mechFlashT = BossStatusIcons.FLASH_DURATION
        }
    }

    private fun bossMechTooltip(mech: String): String {
        if (mech == BossStatusIcons.CAPITAL) {
            val bDef = activeBossNodeId?.let { AiBosses.of(it) }
            return if (bDef != null) {
                val capStr = BossBoardLogic.formatUsd(bDef.companyCapUsd, I18n.lang.code)
                t("aiboss.capitalBanner", bDef.company, capStr)
            } else t("aiboss.worthAwakened", "")
        }
        val nodeId = activeBossNodeId
        val kit = nodeId?.let { BossKits.of(it) }
        if (nodeId != null && kit != null) {
            val title = I18n.opt("aiboss.$nodeId.mech") ?: kit.mechName
            return "$title：${kit.mechDesc}"
        }
        return boss?.let { t("boss.${it.id}.mech") } ?: mech
    }

    /** 显示一拍：血量直接设成 hpAfter（幂等），护盾和禁招状态跟着变。 */
    private fun show(b: Beat, strike: Int = 1) {
        if ("capital" in b.tags) {
            activeCapitalUsed = true
            capitalAlertT = 3.2f
            triggerMechFlash(BossStatusIcons.CAPITAL)
            foeFlashT = max(foeFlashT, 0.9f)
            if (motion) {
                shakeT = max(shakeT, 0.35f)
                shakeMaxT = max(shakeMaxT, 0.35f)
                shakeAmp = max(shakeAmp, 6f)
            }
            if (scene == "BATTLE" && !preview) cue("tap", .55f, 0.8f)
        }
        val unit = if (b.targetSide == Side.FOE) foe
            else party.getOrNull(activeIdx)?.takeIf { it.def.id == b.targetId } ?: party.firstOrNull { it.def.id == b.targetId }
        if (unit != null && (b.targetSide == Side.FOE || unit === party.getOrNull(activeIdx))) {
            feedback.push(b,strike) { key -> t(key) }
        }
        when (b.kind) {
            BeatKind.DAMAGE -> {
                unit?.hp = b.hpAfter
                if (b.targetSide == Side.PLAYER && (activeBossMech ?: boss?.mech) == BattleEngine.THORNS && "thorns" in b.tags) {
                    triggerMechFlash(BattleEngine.THORNS)
                }
                if (b.amount > 0 && scene == "BATTLE" && !preview) {
                    val foeHit = b.targetSide == Side.FOE
                    triggerHitFeedback(foeHit = foeHit, effort = castEffort, isUlt = castIsUlt)
                    val hx = if (foeHit) 196f else 74f
                    val hy = if (foeHit) 328f else 284f
                    val tone = if (foeHit) hud.amber else hud.coral
                    spells.pool.emitHitBurst(hx, hy, tone.r, tone.g, tone.b, soft)
                    val act = cast?.actor
                    val sk = cast?.skill
                    if (act != null && sk != null && staging.cast(act, sk)?.motion == Staging.Motion.slam) {
                        spells.pool.emitSlamLand(hx, if (foeHit) 284f else 220f, soft)
                    }
                    if (b.hpAfter <= 0) {
                        spells.pool.emitDownImpact(hx, if (foeHit) 284f else 220f, soft)
                        val node = activeBossNodeId ?: boss?.id
                        if (BossShowController.isBossDown(foeHit, node)) {
                            spells.triggerBossDefeat(storyBoss = boss != null, x = hx, y = hy,
                                bossNodeId = node, soft = soft, motion = motion)
                        }
                    }
                }
            }
            BeatKind.HEAL, BeatKind.REVIVE -> {
                unit?.hp = b.hpAfter
                if (b.kind == BeatKind.HEAL && b.targetSide == Side.FOE) {
                    val m = activeBossMech ?: boss?.mech
                    if (m == BattleEngine.REGEN || m == BattleEngine.DRAIN) triggerMechFlash(m)
                }
            }
            BeatKind.SHIELD_UP -> if (b.targetSide == Side.FOE) {
                shield = true
                if ((activeBossMech ?: boss?.mech) == BattleEngine.FORTRESS) triggerMechFlash(BattleEngine.FORTRESS)
            }
            BeatKind.SHIELD_BREAK -> if (b.targetSide == Side.FOE) shield = false
            BeatKind.STATUS -> unit?.status = if ("ban" in b.tags) "ban" else null
            else -> {}
        }
    }
    private fun showBeats(r: BattleResult, castId: Int, phase: Phase) =
        r.beatsOf(castId, phase).sortedBy { it.index }.distinctBy { it.index }.forEach { show(it) }

    private fun playerAttack(idx: Int, tactic: MarketMoment.Tactic? = null) {
        val me = party.getOrNull(activeIdx) ?: return
        if (foe == null) return
        val sk = selected(me.def,idx)
        val id = me.def.id
        if (me.status == "ban") {
            val sheet = SkillSheet.from(id, sk, battleQuote(id, sk.id), market.effort)
            val (r, after) = engine().settleMove(battleState(), BattleEngine.PlayerMove(sheet), remaining())
            directorRuntime?.recordBattleTurn(r, System.currentTimeMillis())
            showBeats(r, requireNotNull(r.playerCast).castId, Phase.START)
            message = t("mech.banned", name(me))
            playReply(r, after)
            return
        }

        val batchOrder = order
        order = null
        val q = batchOrder?.unit ?: battleQuote(id, sk.id)
        if (batchOrder != null) projectUsed = true
        val sheet = SkillSheet.from(id, sk, q, market.effort)
        val (r, after) = engine().settleMove(battleState(),
            BattleEngine.PlayerMove(sheet, batchOrder?.times, batchOrder?.fee, tactic), remaining())
        directorRuntime?.recordBattleTurn(r, System.currentTimeMillis())
        val c = requireNotNull(r.playerCast)
        val charge = requireNotNull(c.charge)
        val amount = charge.amountNanoUsd
        val moveName = skillName(me.def, sk)
        if (!charge.local) market.charge(id, amount)
        spentInFight += amount
        val spend = BattleBilling.applySpend(totalSpend, fraction, amount, budgetCap)
        totalSpend = spend.totalSpend
        fraction = spend.fraction
        saveProgress()
        if (r.outcome == Outcome.BUDGET_END || spend.exceeded) {
            directorRuntime?.recordBattleEnded(
                activeDirectorEnemyId, "BUDGET", turn + 1, System.currentTimeMillis()
            )
            triggerEnd(t("end.cardDeclined", playerName, bill()))
            return
        }
        val dmg = c.damage
        bestHit = max(bestHit,dmg)
        receipt = if (batchOrder != null) t("job.billed",batchOrder.times,Market.money(amount)) else quoteLine(q)
        if (market.tier(id) > q.tier) {
            val up = t("job.up",cardName(id),market.tier(id),technique(me.def,market.tier(id)).name)
            receipt = up
            news = up
        }
        if (c.boost > 0f) receipt += "  +" + (c.boost * 100).roundToInt() + "%"
        message = q.model + "\n" + moveName + " · " + t("fx." + q.move.effect)
        castEffort = market.effort
        castIsUlt = false
        showBeats(r, c.castId, Phase.START)
        cast = SkillFx.fromCast(c,r,q.move,market.profiles.getValue(id).color,::show,
            impact = { message = t("battle.used", name(me), moveName, dmg) },
            finish = {
                showBeats(r, c.castId, Phase.AFTER)
                playReply(r, after)
            })
    }

    /** 主动招（含禁招）已播完。喝饮料时也从这里进入，反击与敌方动作共用同一队列。 */
    private fun playReply(r: BattleResult, after: BattleState) {
        val me = party.getOrNull(activeIdx) ?: return
        val target = foe ?: return
        r.playFollowUps(
            phase = { id, phase -> showBeats(r, id, phase) },
            animate = { c, done ->
                if (c.side == Side.PLAYER) {
                    val profile = market.profiles.getValue(c.actorId)
                    val move = profile.skills[c.skillId] ?: Market.Move(0, 0, "seal", c.effect)
                    val skill = me.def.skills.firstOrNull { it.id == c.skillId }
                    val title = skill?.let { skillName(me.def, it) }
                        ?: technique(me.def, c.techniqueTier ?: c.modelTier).name
                    castEffort = c.effort
                    castIsUlt = false
                    cast = SkillFx.fromCast(c, r, move, profile.color, ::show,
                        impact = { message = t("battle.counter", name(me), title, c.damage) },
                        finish = done)
                } else {
                    playEnemyCast(c, r, target, done)
                }
            },
            complete = {
                // 结算结果可能来自反击。等它的伤害、复活和打断提示都播完再离场。
                if (r.outcome == Outcome.FOE_DOWN) {
                    adopt(after)
                    storyWin(target)
                } else {
                    when {
                        r.has("comeback") -> {
                            triggerMechFlash("comeback")
                            val b = requireNotNull(boss)
                            message = t("boss.${b.id}.leave") + "\n" + t("boss.${b.id}.back")
                        }
                        r.has("paused") -> message += "\n" + t("live.paused")
                        r.has("silenced") -> message += "\n" + t("support.silent")
                        r.has("busy") -> {
                            triggerMechFlash("busy")
                            message += "\n" + t("mech.busy", name(target))
                        }
                        r.has("distill") -> {
                            triggerMechFlash("distill")
                            message += "\n" + t("mech.distill", name(me))
                        }
                    }
                    closeTurn(r, after, if (r.foeCast != null) me else null)
                }
            })
    }

    private fun playEnemyCast(c: Cast, r: BattleResult, target: Mon, done: () -> Unit) {
        val sk = target.def.skills.firstOrNull { it.id == c.skillId } ?: target.def.skills[intent]
        val actorKey = if (foeVfxActor.isNotBlank()) foeVfxActor else target.def.id
        val profile = market.profiles[actorKey]
        val beast = Wild.byId[actorKey]
        val move = profile?.skills?.get(sk.id) ?: Market.Move(
            0, 0, BattleBilling.resolveEnemyFxKey(sk.id, beast?.fx), "", sk.id.hashCode().ushr(1)
        )
        val fxCast = if (c.actorId == actorKey) c else c.copy(actorId = actorKey)
        castEffort = if (sk.id == "ult" || boss != null || activeBossNodeId != null || foeElite) 3 else 1
        castIsUlt = sk.id == "ult"
        val foeNameShown = foeTitleOverride ?: name(target)
        cast = SkillFx.fromCast(fxCast,r,move,profile?.color ?: beast?.color ?: cGold,::show,
            impact = {
                message += "\n" + if (sk.pw == 0) foeNameShown+" · "+incoming(sk)
                    else t("battle.counter", foeNameShown, skillName(target.def, sk), c.damage)
            },
            finish = done)
    }

    /** 回合末：辅助回血、收下结算状态、Boss 机制提示；down 不为空时检查出战的是否倒下。 */
    private fun closeTurn(r: BattleResult, after: BattleState, down: Mon?) {
        showBeats(r, -1, Phase.TURN_END)
        r.log.firstOrNull { it.key == "suno" }?.let { receipt = "Suno  +" + it.amount + " HP" }
        adopt(after)
        foe?.let { f ->
            for (line in r.log) when (line.key) {
                "viral" -> {
                    triggerMechFlash("viral")
                    message = "$message\n" + t("mech.viral", foeTitleOverride ?: name(f))
                }
                "statute" -> {
                    triggerMechFlash("statute")
                    message = "$message\n" + t("mech.statute", foeTitleOverride ?: name(f))
                }
                "capital" -> {
                    activeCapitalUsed = true
                    capitalAlertT = max(capitalAlertT, 3.2f)
                    triggerMechFlash(BossStatusIcons.CAPITAL)
                    val bDef = activeBossNodeId?.let { AiBosses.of(it) }
                    if (bDef != null) {
                        val capStr = BossBoardLogic.formatUsd(bDef.companyCapUsd, I18n.lang.code)
                        message = "$message\n" + t("aiboss.capitalLog", t(bDef.nameKey), bDef.company, capStr)
                    }
                }
            }
            if (!bossEnrageFlashed && (activeBossMech ?: boss?.mech) == BattleEngine.ENRAGE && f.hp * 2 <= f.hpMax) {
                bossEnrageFlashed = true
                triggerMechFlash(BattleEngine.ENRAGE)
            }
        }
        val me = down ?: return
        if (me.hp <= 0) {
            battleUnitBuffs.remove(me.def.id)
            val nextAlive = party.indexOfFirst { it.hp > 0 }
            if (nextAlive >= 0) {
                activeIdx = nextAlive
                battleFielded += party[activeIdx].def.id
                message = t("battle.meDown", name(me), playerName, name(party[activeIdx]))
            } else {
                storyLose(t(if (sideFight) "side.lose" else "battle.storyLose"))
            }
        }
    }

    /** 战斗中使用道具（T35：统一走 BattleItems.use 与 WorldState.bag，支持能量饮料与无限次复活卡） */
    private fun drink() = useBattleItem(Items.DRINK, activeIdx)

    private fun useBattleItem(itemId: String, targetIdx: Int) {
        val def = Items.def(itemId) ?: return
        val targetMon = party.getOrNull(targetIdx) ?: return
        val activeUnitId = party.getOrNull(activeIdx)?.def?.id ?: return
        val curUnitBuffs = battleUnitBuffs[activeUnitId] ?: BattleBuffs()
        val res = BattleItems.useWithBuffs(itemId, party.map(::fighter), activeIdx, targetIdx, world.bag, battleItemsUsed, curUnitBuffs)
        if (res.fail != null) {
            message = when (res.fail) {
                BattleItems.Fail.NONE_LEFT -> t("bag.out", t(def.nameKey))
                BattleItems.Fail.FULL_HP -> t("bag.fullHp", name(targetMon))
                BattleItems.Fail.NO_EFFECT -> t("bag.noEffect", t(def.nameKey))
                BattleItems.Fail.ALREADY_ACTIVE -> t("bag.alreadyActive", t(def.nameKey))
                BattleItems.Fail.NO_TARGET -> t("bag.noFallen")
                else -> t("bag.out", t(def.nameKey))
            }
            return
        }
        res.party.forEachIndexed { i, f ->
            party.getOrNull(i)?.let { m ->
                m.hp = f.hp
                m.status = f.status
                m.statusTurn = f.statusTurn
            }
        }
        if (res.buffs.isEmpty()) battleUnitBuffs.remove(activeUnitId) else battleUnitBuffs[activeUnitId] = res.buffs
        world = world.withBag(res.bag)
        drinks = world.bag.count(Items.DRINK)
        battleItemsUsed.clear()
        battleItemsUsed.putAll(res.used)
        message = when (def.effect) {
            is Items.Effect.Revive -> t("bag.reviveOk", name(targetMon), res.healed)
            is Items.Effect.Cleanse -> t("bag.cleanseOk", name(targetMon))
            is Items.Effect.Buff, is Items.Effect.Shield -> t("bag.buffApplied", t(def.nameKey))
            else -> t("drink.ok", name(targetMon), res.healed)
        }
        saveProgress()
        val (r, after) = engine().settleReply(battleState())
        directorRuntime?.recordBattleTurn(r, System.currentTimeMillis())
        playReply(r, after)
    }

    private fun storyWin(target: Mon) {
        if (sandboxBattle) {
            cue("win", .21f)
            val shownTitle = foeTitleOverride ?: name(target)
            leaveBattle()
            message = "模拟演练胜利：$shownTitle（零消费/零掉落/零战绩回写）"
            saveProgress()
            return
        }
        cue("win",.21f)
        // 倒下的队友扶起来 30%（照网页版），接着走剧本；Boss 战撤离/胜利后全队回满
        BattleSetup.recoverPartyAfterWin(party, isAiBossNode = activeBossNodeId != null)
        val beat = moment
        val medal = if (sideFight) beat?.id else null
        val report = t("combat.report", turn+1, bestHit, Market.money(spentInFight))
        val zoneId = activeSpawnZoneId
        val wasElite = foeElite
        val shownTitle = foeTitleOverride ?: name(target)
        val artId = foeDisplayId.ifBlank { target.def.art }
        val wonBossNode = activeBossNodeId
        val bDef = wonBossNode?.let { AiBosses.of(it) }
        var bossClaimLine: String? = null
        var bossAssetLine: String? = null
        if (wonBossNode != null) {
            val firstClear = wonBossNode !in world.beaten
            world = world.beatBoss(wonBossNode)
            party.forEach { it.hp = it.hpMax }
            if (bDef != null) {
                val langCode = I18n.lang.code
                if (firstClear) {
                    bossClaimLine = t("aiboss.winClaimed", t(bDef.nameKey), bDef.company, playerName)
                }
                if (firstClear && wonBossNode in world.captured) {
                    val capStr = BossBoardLogic.formatUsd(bDef.companyCapUsd, langCode)
                    val assetsStr = BossBoardLogic.formatUsd(AiBosses.assetsUsd(world), langCode)
                    bossAssetLine = t("aiboss.assetGained", capStr, assetsStr)
                } else if (AiBosses.assetsUsd(world) > 0L) {
                    bossAssetLine = "${t("aiboss.assets")}: ${BossBoardLogic.formatUsd(AiBosses.assetsUsd(world), langCode)}"
                }
                if (bDef.storyQuest == null) {
                    val drops = Loot.roll(if (firstClear) Loot.Source.BOSS_FIRST else Loot.Source.BOSS_REPLAY, battleRandom)
                    val (newBag, gotDrops) = world.bag.addAll(drops)
                    world = world.withBag(newBag)
                    drinks = world.bag.count(Items.DRINK)
                    val dropTxt = gotDrops.joinToString("、") { d ->
                        val nm = Items.def(d.item)?.let { t(it.nameKey) } ?: d.item
                        "$nm×${d.count}"
                    }
                    if (dropTxt.isNotBlank()) bossAssetLine = listOfNotNull(bossAssetLine, dropTxt).joinToString(" · ")
                }
            }
        }
        record.win(medal)
        if (battleFielded.isNotEmpty()) world = world.recordFight(battleFielded, won = true)
        world = world.copy(lastBattleReport = "${bestHit.coerceAtLeast(0)}:$spentInFight:WIN")
        saveProgress()
        directorRuntime?.recordBattleEnded(
            activeDirectorEnemyId, "WIN", turn + 1, System.currentTimeMillis()
        )
        pendingDirectorTrigger =
            StoryTrigger(StoryTriggerType.BATTLE_WIN, activeDirectorEnemyId)
        leaveBattle()
        val beast = Wild.byId[target.def.id]
        if (zoneId != null || (beast != null && script.isEmpty())) {
            if (zoneId != null) {
                spawnCooldowns[zoneId] = if (wasElite) Spawns.ELITE_RESPAWN_STEPS else Spawns.RESPAWN_STEPS
                spawnPicks[zoneId] = (spawnPicks[zoneId] ?: 0) + 1
            }
            if (beast != null) field.defeat(beast)
            val drops = Loot.roll(if (wasElite) Loot.Source.ELITE else Loot.Source.WILD, battleRandom)
            val (newBag, gotDrops) = world.bag.addAll(drops)
            world = world.withBag(newBag)
            val loot = gotDrops.firstOrNull { it.item == Items.DRINK }?.count ?: 0
            drinks = world.bag.count(Items.DRINK)
            val rank = rankOf("suno")
            val dropSummary = gotDrops.joinToString("、") { d ->
                val nm = Items.def(d.item)?.let { t(it.nameKey) } ?: d.item
                "$nm×${d.count}"
            }
            message = (if (wasElite) t("world.eliteWin", cardName(target.def.id), loot)
                else t("wild.win", shownTitle, loot, field.wins, rank)) +
                if (dropSummary.isNotBlank()) t("bag.dropSuffix", dropSummary) else ""
            news?.let { message += "\n"+it }
            saveProgress()
            nextStep()
            return
        }
        if (script.any { it is Step.Fight }) {
            nextStep()
            return
        }
        val winBanner = if (wonBossNode != null && bossClaimLine != null) ResultBanner.Kind.CONQUER else ResultBanner.Kind.VICTORY
        val result = if (beat?.selected != null) aiSays(beat.speaker, "live.${beat.id}.end${beat.selected}")
            else Step.Talk(::narrator, artId, banner = winBanner) {
                listOfNotNull(t("battle.won", shownTitle), bossClaimLine).joinToString("\n")
            }
        val note = news
        val summary = Step.Talk(::narrator, party[activeIdx].def.id, banner = winBanner) {
            listOfNotNull(report, bossAssetLine, note, medal?.let { t("guide.won", record.medals.size) }).joinToString("\n")
        }
        pushFront(listOf(summary,result))
        nextStep()
    }

    /** 输了或者撤退：这段主线不算过，回地图；Boss 战加 10% 并全队满血 */
    private fun storyLose(msg: String, showBanner: Boolean = true) {
        if (sandboxBattle) {
            val shownTitle = foeTitleOverride ?: foe?.let { name(it) }.orEmpty()
            leaveBattle(deferDirectorNodes = true)
            message = "模拟演练结束：$shownTitle（零消费/零战绩回写）"
            saveProgress()
            return
        }
        directorRuntime?.recordBattleEnded(
            activeDirectorEnemyId, if (showBanner) "LOSS" else "RETREAT",
            turn + 1, System.currentTimeMillis()
        )
        pendingDirectorTrigger =
            StoryTrigger(StoryTriggerType.BATTLE_LOSE, activeDirectorEnemyId)
        if (battleFielded.isNotEmpty()) world = world.recordFight(battleFielded, won = false)
        world = world.copy(lastBattleReport = "${bestHit.coerceAtLeast(0)}:$spentInFight:LOSS")
        val lostBossNode = activeBossNodeId
        if (lostBossNode != null) {
            world = world.loseBoss(lostBossNode)
        }
        BattleSetup.recoverPartyAfterLoss(party, isAiBossNode = lostBossNode != null)
        script.clear()
        talk = null
        choice = null
        questRunning = false
        val l = currentLayout()
        if (MapStepResolver.canStepBack(l, px, py + 1, curQuest()?.id)) py += 1
        // Defer director nodes until after the defeat banner is set,
        // so the banner does not overwrite the node's first line.
        leaveBattle(deferDirectorNodes = true)
        val loseMsg = if (lostBossNode != null) {
            val bDef = AiBosses.of(lostBossNode)
            if (bDef != null) {
                val losses = world.bossLosses[lostBossNode] ?: 1
                t("aiboss.loseStronger", t(bDef.nameKey), losses * 10)
            } else msg
        } else msg
        message = loseMsg
        if (showBanner) {
            talk = Step.Talk(::narrator, party.getOrNull(activeIdx)?.def?.id, banner = ResultBanner.Kind.DEFEAT) { loseMsg }
            talkT = 0f
            rebuildButtons()
        }
        presentPendingDirectorNodes()
        if (!showBanner && talk == null && choice == null) nextStep()
        saveProgress()
    }

    /** 导演剧情节点（胜/负/手动/区域触发）：只呈现对话，奖励路径不变。 */
    private fun presentPendingDirectorNodes() {
        pendingDirectorTrigger?.let { trigger ->
            pendingDirectorTrigger = null
            presentDirectorNodes(trigger)
        }
        presentDirectorNodes(StoryTrigger(StoryTriggerType.MANUAL))
        presentDirectorNodes(
            StoryTrigger(StoryTriggerType.ENTER_AREA, world.currentMapId)
        )
    }

    private fun leaveBattle(deferDirectorNodes: Boolean = false) {
        val wasSandbox = sandboxBattle
        if (wasSandbox) {
            sandboxBattle = false
            sandboxHpBackup.forEachIndexed { i, hp -> party.getOrNull(i)?.let { it.hp = hp } }
            sandboxHpBackup = emptyList()
            totalSpend = sandboxSpendBackup
            fraction = sandboxFractionBackup
        }
        moment = null
        scene = "MAP"
        battleUnitBuffs.clear()
        directorBattleSeq++
        activeDirectorParams = EnemyDirectorParams()
        activeDirectorEnemyId = ""
        if (!wasSandbox && !deferDirectorNodes) presentPendingDirectorNodes()
        if (!wasSandbox) maybeAutoRunDirector()
        foe = null
        boss = null
        activeBossNodeId = null
        activeBossMech = null
        activeBossHit = 0
        activeBossAtk0 = 0
        activeBossCapital = -1
        activeCapitalUsed = false
        capitalAlertT = 0f
        mechFlashT = 0f
        mechFlashId = null
        statusTipMech = null
        statusTipT = 0f
        bossEnrageFlashed = false
        battleBagPage = 0
        party.forEach { it.atk = it.atk0 }
        sideFight = false
        activeSpawnZoneId = null
        foeElite = false
        foeDisplayId = ""
        foeVfxActor = ""
        foeTitleOverride = null
        hitStopT = 0f
        foeFlashT = 0f
        allyFlashT = 0f
        shakeT = 0f
        party.forEach { it.status = null }
        introT = 0f
        spells.clearVfx()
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

    private fun syncPositionFromWorld(rawWorld: String, legacyX: Int, legacyY: Int) {
        val l = currentLayout()
        val (nx, ny) = ProgressRestorer.resolveWorldPosition(rawWorld, world, l)
        px = nx
        py = ny
        world = world.copy(mapX = px, mapY = py)
        lastRegion = l.id
    }

    /** 进度存在手机里（Preferences）：下次打开接着玩；换手机用存档文件 */
    private fun progressBag() = GdxProgressBag(Gdx.app.getPreferences(ProgressStore.PREFS))

    private fun saveProgress() {
        stepsSinceSave = 0
        world = world.copy(mapX = px, mapY = py).reconcile(questIdx, ownedIds())
        ProgressStore.write(
            progressBag(),
            SavedProgress(
                episode = episode,
                totalSpend = totalSpend,
                fraction = fraction,
                ledger = market.encode(),
                field = field.encode(),
                season = record.encode(),
                questIdx = questIdx,
                teamLv = teamLv,
                starter = starter,
                drinks = drinks,
                px = px,
                py = py,
                party = ProgressCodec.encodeMembers(party),
                bench = ProgressCodec.encodeMembers(bench),
                activeIdx = activeIdx,
                world = world.encode(),
                weather = weatherState.encode(),
                zoneSpawns = ProgressCodec.encodeSpawns(spawnCooldowns)
            )
        )
    }

    private fun loadProgress() {
        val saved = ProgressStore.read(progressBag())
        questIdx = saved.questIdx.coerceIn(0, Story.QUESTS.size)
        record.restore(saved.season, questIdx)
        teamLv = saved.teamLv.coerceIn(1, 999)
        starter = saved.starter
        drinks = saved.drinks.coerceIn(0, 99)
        val seenIds = mutableSetOf<String>()
        party.clear()
        party.addAll(ProgressRestorer.restoreMembersFromProgress(saved.party, cards, previewIds, teamLv, seenIds))
        bench.clear()
        bench.addAll(ProgressRestorer.restoreMembersFromProgress(saved.bench, cards, previewIds, teamLv, seenIds))
        activeIdx = saved.activeIdx.coerceIn(0, max(0, party.size - 1))
        world = WorldState.decode(saved.world, questIdx, saved.px, saved.py, ownedIds(), legacyDrinks = drinks)
        drinks = world.bag.count(Items.DRINK)
        syncPositionFromWorld(saved.world, saved.px, saved.py)
        bossHallNodeId = null
        weakWarnNodeId = null
        weatherState = WeatherState.decode(saved.weather)
        weatherOverlay.snap(currentWeatherVisuals())
        spawnCooldowns.clear()
        spawnCooldowns.putAll(ProgressCodec.decodeSpawns(saved.zoneSpawns))
        resultBanner.clearTeamLevelUp()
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
            story = SaveFile.StoryState(questIdx, teamLv, starter, drinks),
            world = world.copy(mapX = px, mapY = py).reconcile(questIdx, ownedIds()).encode(),
            weather = weatherState.encode(),
            zoneSpawns = ProgressCodec.encodeSpawns(spawnCooldowns)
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
        val members = if (st == null) emptyList()
            else ProgressRestorer.restoreMembersFromSave(d.party, cards, previewIds)
        val benchMembers = if (st == null) emptyList()
            else ProgressRestorer.restoreMembersFromSave(
                d.bench, cards, previewIds, excludeIds = members.map { it.def.id }.toSet()
            )
        val q = st?.q?.coerceIn(0, Story.QUESTS.size) ?: 0
        if (members.isEmpty() && q > 0) {
            message = t("load.fail", t("load.emptyParty"))
            return
        }
        settings = false
        directorPage = false
        premiere = false
        sceneCard = null
        heldDir = null
        autoQuestId = null
        activeDungeonId = null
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
        world = WorldState.decode(d.world, q, d.px, d.py, ownedIds(), legacyDrinks = drinks)
        drinks = world.bag.count(Items.DRINK)
        syncPositionFromWorld(d.world, d.px, d.py)
        bossHallNodeId = null
        weakWarnNodeId = null
        worldView = null
        bagShopMode = null
        weatherState = WeatherState.decode(d.weather)
        weatherOverlay.snap(currentWeatherVisuals())
        spawnCooldowns.clear()
        spawnCooldowns.putAll(ProgressCodec.decodeSpawns(d.zoneSpawns))
        spawnPicks.clear()
        script.clear()
        talk = null
        choice = null
        questRunning = false
        foe = null
        introT = 0f
        facingUp = false
        playerFacingDir = com.aitrainer.game.world.Hd2dSceneRules.FacingDir.SOUTH
        rebuildPlayerLook()

        val prefs = Gdx.app.getPreferences("ai_trainer_save")
        prefs.putString("name", playerName)
        prefs.putString("playerId", playerId)
        prefs.putInteger("hairStyle", hairStyle)
        prefs.putInteger("hairColor", hairColor)
        prefs.putInteger("clothColor", clothColor)
        prefs.flush()
        saveProgress()

        resultBanner.clearTeamLevelUp()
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
        if (introGuide) {
            introGuideButtons()
            return
        }
        val inset=if(mapOpen || premiere && !preview || scene=="BATTLE" && battleMenu !in listOf("JOB","LIVE")) topPad else 0f
        action(231,451+inset.toInt(),34,26,t("prefs.short"),0) {
            heldDir = null
            battleAudio.stop()
            battleAudio.preloadAudition()
            settings = true
            directorPage = false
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
        worldView?.let {
            if (it == WorldView.TREE) worldTreeButtons() else plazaBoardButtons()
            return
        }
        bagShopMode?.let {
            bagShopButtons(it)
            return
        }
        if (scene == "MAP" && !premiere && (world.inInterior || bossHallNodeId != null) && !storyBusy() && !teamView && guide == null && archive.isEmpty()) {
            interiorButtons()
            return
        }
        if (scene == "MAP" && !premiere && activeDungeonId != null && !storyBusy() && !teamView && guide == null && archive.isEmpty()) {
            dungeonGateButtons()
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
            buttons.add(Btn(Rectangle(204f, 338f, 52f, 26f), t("intro.btn"), 1) { openIntroGuide() })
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
                buttons.add(Btn(Rectangle(147f, 451f + inset, 44f, 26f), t("intro.btn"), 1) { openIntroGuide() })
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
                        val l = currentLayout()
                        if (MapStepResolver.canStepBack(l, px, py + 1, curQuest()?.id, checkGate = true)) py += 1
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
                    action(130,359+topPad.toInt(),58,29,t("world.boardBtn"),1) { openWorldView(WorldView.BOARD) }
                    action(192,359+topPad.toInt(),66,29,t("world.treeBtn"),2) { openWorldView(WorldView.TREE) }
                    action(130,326+topPad.toInt(),58,26,t("bag.title"),0) { openBagShop(BagShopMode.BAG) }
                    action(192,326+topPad.toInt(),66,26,t("shop.title"),1) { openBagShop(BagShopMode.SHOP) }
                    if (AiBosses.of(world.currentMapId) != null) {
                        action(10,314+topPad.toInt(),88,20,t("aiboss.hallBtn"),2) { enterBossHall(world.currentMapId) }
                    }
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
                        storyLose(t("battle.giveUp", playerName), showBanner = false)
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
                    val battleDefs = Items.DEFS.filter { it.kind == Items.Kind.BATTLE }
                    val perPage = 4
                    val pages = max(1, (battleDefs.size + perPage - 1) / perPage)
                    if (battleBagPage >= pages) battleBagPage = 0
                    val pageItems = battleDefs.drop(battleBagPage * perPage).take(perPage)
                    pageItems.forEachIndexed { idx, def ->
                        val cnt = world.bag.count(def.id)
                        val x = 16f + (idx % 2) * 122f
                        val y = 104f - (idx / 2) * 38f
                        buttons.add(Btn(Rectangle(x, y, 116f, 34f), "${t(def.nameKey)}\n×$cnt", if (cnt > 0) 2 else 0) {
                            when (def.effect) {
                                is Items.Effect.Revive -> {
                                    if (cnt <= 0) {
                                        message = t("bag.out", t(def.nameKey))
                                    } else if (BattleItems.targets(def.id, party.map(::fighter), activeIdx).isEmpty()) {
                                        message = t("bag.noFallen")
                                    } else {
                                        battleTargetItemId = def.id
                                        battleMenu = "BAG_TARGET"
                                        message = t("bag.pickRevive")
                                    }
                                    rebuildButtons()
                                }
                                is Items.Effect.Cleanse -> {
                                    if (cnt <= 0) {
                                        message = t("bag.out", t(def.nameKey))
                                    } else if (BattleItems.targets(def.id, party.map(::fighter), activeIdx).isEmpty()) {
                                        message = t("bag.noDebuff")
                                    } else {
                                        battleTargetItemId = def.id
                                        battleMenu = "BAG_TARGET"
                                        message = t("bag.pickCleanse")
                                    }
                                    rebuildButtons()
                                }
                                else -> {
                                    battleMenu = "MAIN"
                                    useBattleItem(def.id, activeIdx)
                                    if (scene == "BATTLE") rebuildButtons()
                                }
                            }
                        })
                    }
                    if (pages > 1) {
                        buttons.add(Btn(Rectangle(16f, 22f, 56f, 30f), "◀", 0) {
                            battleBagPage = (battleBagPage - 1).mod(pages)
                            rebuildButtons()
                        })
                        buttons.add(Btn(Rectangle(76f, 22f, 56f, 30f), "${battleBagPage + 1}/$pages ▶", 0) {
                            battleBagPage = (battleBagPage + 1).mod(pages)
                            rebuildButtons()
                        })
                        buttons.add(Btn(Rectangle(138f, 22f, 116f, 30f), t("btn.back"), 0) { battleMenu = "MAIN"; rebuildButtons() })
                    } else {
                        buttons.add(Btn(Rectangle(16f, 22f, 238f, 32f), t("btn.back"), 0) { battleMenu = "MAIN"; rebuildButtons() })
                    }
                } else if (battleMenu == "BAG_TARGET") {
                    val targetId = battleTargetItemId
                    val targets = BattleItems.targets(targetId, party.map(::fighter), activeIdx)
                    targets.take(4).forEachIndexed { idx, pIdx ->
                        val m = party[pIdx]
                        val x = 16f + (idx % 2) * 122f
                        val y = 104f - (idx / 2) * 38f
                        buttons.add(Btn(Rectangle(x, y, 116f, 32f), name(m), 2) {
                            battleMenu = "MAIN"
                            useBattleItem(targetId, pIdx)
                            if (scene == "BATTLE") rebuildButtons()
                        })
                    }
                    buttons.add(Btn(Rectangle(16f, 22f, 238f, 32f), t("btn.back"), 0) { battleMenu = "BAG"; rebuildButtons() })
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
        val spentStr = BagShopLogic.formatMoney(market.spent(id), I18n.lang.code)
        return "${q.model} · T${q.tier}\nHP ${m.hp}/${m.hpMax}   $spentStr"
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
                when (val res = PartyRoster.swapOrPromoteBench(party, bench, teamSel, m)) {
                    is PartyRoster.BenchActionResult.Swapped ->
                        message = t("team.swapped", name(res.incoming), name(res.outgoing))
                    is PartyRoster.BenchActionResult.Promoted ->
                        message = t("team.toParty", name(res.incoming))
                    PartyRoster.BenchActionResult.PartyFull ->
                        message = t("team.full")
                }
                teamSel = -1
                activeIdx = PartyRoster.clampActiveIndex(party.size, activeIdx)
                saveProgress()
                rebuildButtons()
            })
        }
        if (pages > 1) {
            buttons.add(Btn(Rectangle(16f, 112f, 60f, 30f), "◀", 0) { teamPage = (teamPage + pages - 1) % pages; rebuildButtons() })
            buttons.add(Btn(Rectangle(194f, 112f, 60f, 30f), "▶", 0) { teamPage = (teamPage + 1) % pages; rebuildButtons() })
        }
        buttons.add(Btn(Rectangle(82f, 112f, 106f, 30f), t("team.out"), 1) {
            when (val res = PartyRoster.movePartyToBench(party, bench, teamSel)) {
                PartyRoster.MoveToBenchResult.NoSelection -> message = t("team.hint")
                PartyRoster.MoveToBenchResult.LastMember -> message = t("team.last")
                is PartyRoster.MoveToBenchResult.Moved -> {
                    message = t("team.toBench", name(res.member))
                    teamSel = -1
                    activeIdx = PartyRoster.clampActiveIndex(party.size, activeIdx)
                    saveProgress()
                }
            }
            rebuildButtons()
        })
        buttons.add(Btn(Rectangle(16f, 70f, 108f, 32f), t("panel.btn"), 1) {
            val target = party.getOrNull(teamSel) ?: party.firstOrNull()
            if (target != null) openBagShop(BagShopMode.PANEL, target.def.id)
        })
        buttons.add(Btn(Rectangle(128f, 70f, 126f, 32f), t("team.done"), 2) {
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
        val benchTitle = t("team.bench", bench.size) +
            " · 预设位 ${world.presetSlots}/3" +
            if (pages > 1) "  ${teamPage + 1}/$pages" else ""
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
        if (introPulseT > 0f) introPulseT = max(0f, introPulseT - dt)
        battleAudio.tick(dt)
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
        if (introGuide) {
            Gdx.gl.glClearColor(0f,0f,0f,1f)
            Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)
            viewport.apply()
            shapes.projectionMatrix = cam.combined
            batch.projectionMatrix = cam.combined
            drawIntroGuide()
            drawButtons()
            if (!booted) {
                booted = true
                platform?.markBoot("ok")
            }
            return
        }
        feedback.tick(dt)
        spells.tickVfx(dt)
        if (foeFlashT > 0f) foeFlashT = max(0f, foeFlashT - dt)
        if (allyFlashT > 0f) allyFlashT = max(0f, allyFlashT - dt)
        if (capitalAlertT > 0f) capitalAlertT = max(0f, capitalAlertT - dt)
        if (mechFlashT > 0f) mechFlashT = max(0f, mechFlashT - dt)
        if (statusTipT > 0f) {
            statusTipT = max(0f, statusTipT - dt)
            if (statusTipT <= 0f) statusTipMech = null
        }
        val castDt = if (hitStopT > 0f) {
            hitStopT = max(0f, hitStopT - dt)
            0f
        } else dt
        cast?.let {
            val before = it.time
            val accelerated = fast && !preview
            val finished = it.advance(if (accelerated) castDt * 2f else castDt)
            if (effectsOn) battleAudio.frame(it,before,accelerated,effectsVolume)
            if (finished) {
                cast = null
                it.finish()
            }
        }
        if (shakeT > 0f) shakeT = max(0f, shakeT - dt)
        if (stepBob > 0f) stepBob = max(0f, stepBob - dt)
        if (talk != null) talkT += dt
        tickWalk(dt)
        if (scene == "MAP" && !premiere && worldView == null && activeDungeonId == null && guide == null && archive.isEmpty() && !storyBusy()) {
            weatherState = weatherSys.onTick(weatherState, dt, world.currentMapId, world.inInterior || bossHallNodeId != null, weatherRandom)
        }
        val weatherShelteredNow = if (scene == "BATTLE") isBattleSheltered() else (world.inInterior || bossHallNodeId != null)
        weatherOverlay.update(dt, currentWeatherVisuals(weatherShelteredNow), motion)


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
            worldView == WorldView.TREE -> drawWorldTree()
            worldView == WorldView.BOARD -> drawPlazaBoard()
            bagShopMode != null -> drawBagShop(bagShopMode!!)
            scene == "MAP" && !premiere && (world.inInterior || bossHallNodeId != null) && !storyBusy() && !teamView && guide == null && archive.isEmpty() -> drawBuildingInterior()
            scene == "MAP" && !premiere && activeDungeonId != null && !storyBusy() && !teamView && guide == null && archive.isEmpty() -> drawDungeonGate(activeDungeonId!!)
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
        // 顶层叠加：batch 此时已结束，tickAndDraw 自行 begin/end，避免嵌套。
        resultBanner.tickAndDrawTeamLevelUp(dt, VW, VH, batch)
        if (!booted) {
            booted = true
            platform?.markBoot("ok")
        }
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

    private fun layoutRoute(
        l: MapLayout,
        from: Campaign.Cell,
        to: Campaign.Cell,
        avoidSpawns: Boolean = true
    ): List<Campaign.Cell> = MapNavigation.layoutRoute(
        layout = l,
        from = from,
        to = to,
        avoidSpawns = avoidSpawns,
        isNpcAt = { x, y -> npcOnLayout(l, x, y) != null },
        isSpawnAt = { x, y -> spawnAtCell(l, x, y) != null }
    )

    private fun nextMapToward(from: String, to: String): String? =
        MapNavigation.nextMapToward(from, to)

    private fun follow(x: Int, y: Int, keepAutoQuest: Boolean = false) {
        if (!keepAutoQuest) autoQuestId = null
        openGuide(null)
        path.clear()
        val l = currentLayout()
        val start = Campaign.Cell(px, py)
        val goal = Campaign.Cell(x, y)
        val route = layoutRoute(l, start, goal, avoidSpawns = true)
            .ifEmpty { layoutRoute(l, start, goal, avoidSpawns = false) }
        path.addAll(route)
        walkTime = stepBob
        message = t(if (path.isEmpty()) "guide.blocked" else "guide.walk")
    }

    private fun followQuest() {
        val q = curQuest()
        if (q == null) {
            autoQuestId = null
            openGuide(Guide.SEASON)
            return
        }
        val l = currentLayout()
        val (qNode, qCell) = questLocation(q)
        if (l.id == qNode) {
            if (px == qCell.x && py == qCell.y) {
                heldDir = null
                autoQuestId = null
                openGuide(null)
                when {
                    q.id == "join" -> { sceneCard = q; rebuildButtons() }
                    q.boss != null && (AiBosses.of(l.id) != null || WorldTree.interiorOf(l.id) != null) -> enterBuildingInterior(l.id)
                    q.id == "ds2025" -> openDungeonGate("deepseek")
                    else -> startQuest(q)
                }
            } else {
                autoQuestId = q.id
                follow(qCell.x, qCell.y, keepAutoQuest = true)
            }
            return
        }
        val hop = nextMapToward(l.id, qNode)
        val portal = hop?.let { target -> l.portals.firstOrNull { it.to == target } }
        if (portal != null) {
            autoQuestId = q.id
            follow(portal.x, portal.y, keepAutoQuest = true)
        } else {
            autoQuestId = q.id
            travelToNode(qNode)
        }
    }

    private fun tickWalk(dt: Float) {
        if (path.isEmpty()) return
        if (scene != "MAP" || storyBusy() || preview || guide != null || archive.isNotEmpty() || worldView != null || world.inInterior || bossHallNodeId != null || activeDungeonId != null) {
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
        val mapBefore = world.currentMapId
        movePlayer(dx, dy)
        // Carry the frame remainder across tiles so the camera never pauses between steps.
        if (world.currentMapId == mapBefore && px == next.x && py == next.y) stepBob = walkTime
        if (storyBusy() || world.inInterior || bossHallNodeId != null || activeDungeonId != null || (world.currentMapId == mapBefore && (next.x != px || next.y != py))) path.clear()
    }

    private fun source(id: String) = Story.NPCS.firstOrNull { it.recruit && it.id == id && Campaign.visible(it, questIdx, ::recruited) }
    private fun cardHint(id: String): String {
        val npc = source(id)
        val dun = Dungeons.of(id)
        val chapter = Story.QUESTS.indexOfFirst { Campaign.reward(it, starter) == id }
        val npcAny = Story.NPCS.firstOrNull { it.id == id }
        return when {
            party.any { it.def.id == id } -> t("guide.deployed")
            recruited(id) -> t("guide.reserve")
            id in Campaign.starters -> t("guide.story", 1)
            dun != null -> t("guide.dungeon", t("region.${dun.nodeId}"))
            npc != null -> t("region.${Story.regionAt(npc.x,npc.y)}")
            chapter >= 0 -> t("guide.story", chapter + 1)
            else -> t("guide.later", npcAny?.fromQ ?: 1)
        }
    }

    private fun guideButtons(tab: Guide) {
        val id = inspectId
        val q = challenge
        if (id != null) {
            val npc = source(id)
            val dun = Dungeons.of(id)
            if (!recruited(id) && dun != null && Dungeons.status(dun, questIdx, world) != Dungeons.Status.STORY_LOCKED) {
                action(16,94,238,38,t("world.goDungeon"),2) { travelToDungeon(dun.id) }
            } else if (npc != null) {
                action(16,94,238,38,t("guide.find",cardName(id)),2) { follow(npc.x,npc.y) }
            } else if (!recruited(id) && curQuest() != null) {
                action(16,94,238,38,t("guide.go"),2) { followQuest() }
            } else if (recruited(id)) action(16,94,238,38,t("btn.team"),2) {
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
                    action(15+i%2*123, 282-i/2*108,117,101,"",-1) { galleryPose=0; inspectId = card; rebuildButtons() }
                }
                for (delta in listOf(-1,1)) action(if (delta < 0) 15 else 183,17,72,34,if (delta<0) "◀" else "▶",0) {
                    sheet = (sheet + delta).mod(pages)
                    rebuildButtons()
                }
            }
            Guide.HUNT -> {
                val l = currentLayout()
                if (party.isNotEmpty()) l.spawns.take(6).forEachIndexed { i, z ->
                    if ((spawnCooldowns[z.id] ?: 0) == 0) {
                        action(15, 338 - i * 44, 240, 40, "", -1) {
                            zoneAnchor(l, z)?.let { (zx, zy) -> follow(zx, zy) }
                        }
                    }
                }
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
        val curLayout = currentLayout()
        batch.begin()
        hud.label(t("guide.title"),44f,466f,150f,Color.WHITE,14f)
        val assets = if (tab == Guide.SEASON) AiBosses.assetsUsd(world) else 0L
        val stats = when (tab) {
            Guide.CARDS -> t("guide.count",count,roster.size,sheet+1,(roster.size+5)/6)
            Guide.HUNT -> when {
                party.isEmpty() -> t("guide.need")
                curLayout.spawns.isEmpty() -> t("world.spawnEmpty")
                else -> t("world.spawnReady")
            }
            Guide.SEASON -> t("guide.stats",questIdx,Story.QUESTS.size,record.medals.size,record.victories) +
                if (assets > 0L) " · ${t("aiboss.assets")}: ${BossBoardLogic.formatUsd(assets, I18n.lang.code)}" else ""
        }
        hud.label(stats,15f,437f,240f,hud.mint,if (assets > 0L) 9.6f else 11f)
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
            Guide.HUNT -> {
                val depth = WorldTree.node(curLayout.id)?.depth ?: 0
                curLayout.spawns.take(6).forEachIndexed { i, z ->
                    val y = 338f - i * 44f
                    val rem = spawnCooldowns[z.id] ?: 0
                    val open = party.isNotEmpty() && rem == 0
                    val beast = zoneBeast(z) ?: return@forEachIndexed
                    val lv = Spawns.level(teamLv, beast.strength, depth, z.elite)
                    val rim = when {
                        !open -> hud.line
                        z.elite -> hud.coral
                        else -> beast.color
                    }
                    shapes.begin(ShapeRenderer.ShapeType.Filled)
                    hud.plate(15f, y, 240f, 40f, rim, hud.panel)
                    Wild.draw(shapes, beast, 37f, y + 5f, if (z.elite) 12.5f else 11f, animT)
                    shapes.end()
                    batch.begin()
                    val title = if (z.elite) t("world.elitePrefix", cardName(beast.id)) else cardName(beast.id)
                    hud.label("$title  Lv$lv", 60f, y + 27f, 114f, if (z.elite) hud.amber else Color.WHITE, 11f, Align.left)
                    val sub = "${t("region.${curLayout.id}")} · ${t(if (z.elite) "world.spawnEliteTag" else "world.spawnNormalTag")}"
                    hud.label(sub, 60f, y + 12f, 115f, if (z.elite) hud.coral else hud.muted, 9f, Align.left)
                    hud.label(if (open) t("guide.track") else if (party.isEmpty()) "—" else t("guide.wait", rem),
                        176f, y + 20f, 71f, if (open) hud.mint else hud.muted, 10f)
                    batch.end()
                }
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
        val dun = Dungeons.of(id)
        val place = Story.NPCS.firstOrNull { it.id == id }
        drawBg(dun?.nodeId ?: place?.let { Story.regionAt(it.x,it.y) } ?: "premiere",0f,260f,VW,182f)
        val pose=galleryPose
        if(pose==0) display(id,135f,284f,152f,167f)
        else book.paint(book.action(id,pose),135f,284f,154f,192f)
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.plate(14f,143f,242f,134f,p.color,hud.panel)
        hud.pill(21f,264f,135f,24f,p.color)
        hud.pill(25f,182f,220f,5f,hud.deep)
        hud.pill(25f,182f,220f*progress.coerceIn(0f,1f),5f,p.color)
        shapes.end()
        batch.begin()
        hud.label(t("model.drag")+"  ${galleryPose+1}/4",154f,276f,98f,hud.mint,9f)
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
        drawBg(questLocation(q).first,0f,263f,VW,178f)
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

    private fun openIntroGuide() {
        heldDir = null
        battleAudio.stop()
        introGuide = true
        introPage = 0
        introBill = 0.0
        introTier = 0
        introLastHit = ""
        introPulseT = 0f
        preloadIntroAudio()
        rebuildButtons()
    }

    private fun closeIntroGuide(enterNow: Boolean = false) {
        introGuide = false
        battleAudio.stop()
        Gdx.app.getPreferences("ai_trainer_save").putBoolean("seenGuide", true).flush()
        if (enterNow && scene == "CREATE") premiere = false
        rebuildButtons()
    }

    private fun introGuideButtons() {
        buttons.add(Btn(Rectangle(166f, 448f, 34f, 26f), I18n.lang.short, 0) { switchLang() })
        buttons.add(Btn(Rectangle(204f, 448f, 52f, 26f), t("intro.skip"), 0) { closeIntroGuide(false) })
        when (introPage) {
            0 -> buttons.add(Btn(Rectangle(24f, 232f, 222f, 28f), t("intro.p0.act"), 1) {
                introActorIdx = (introActorIdx + 1) % introActors.size
                introPulseT = 0.35f
            })
            1 -> {
                buttons.add(Btn(Rectangle(24f, 232f, 106f, 28f), t("intro.p1.light"), 1) {
                    introBill += 0.12
                    introLastHit = t("intro.p1.resLight")
                    introPulseT = 0.28f
                    if (effectsOn) {
                        val sk = cards["gpt"]?.skills?.firstOrNull()?.id ?: "guard"
                        battleAudio.audition(effectsVolume, "gpt", sk, 0, false)
                    }
                })
                buttons.add(Btn(Rectangle(140f, 232f, 106f, 28f), t("intro.p1.heavy"), 2) {
                    introBill += 18.50
                    introTier = (introTier + 1).coerceAtMost(Market.gates.lastIndex)
                    introLastHit = t("intro.p1.resHeavy")
                    introPulseT = 0.42f
                    if (effectsOn) battleAudio.audition(effectsVolume, "gpt", "signature", 11, true)
                })
            }
            2 -> buttons.add(Btn(Rectangle(24f, 232f, 222f, 28f), t("intro.p2.act"), 1) {
                introBossIdx = (introBossIdx + 1) % introBosses.size
                introPulseT = 0.35f
            })
        }
        if (introPage > 0) {
            buttons.add(Btn(Rectangle(16f, 18f, 96f, 42f), t("intro.prev"), 0) {
                introPage--
                rebuildButtons()
            })
        }
        if (introPage < 3) {
            val x = if (introPage == 0) 16f else 122f
            val w = if (introPage == 0) 238f else 132f
            buttons.add(Btn(Rectangle(x, 18f, w, 42f), t("intro.next"), 2) {
                introPage++
                rebuildButtons()
            })
        } else {
            buttons.add(Btn(Rectangle(122f, 18f, 132f, 42f), t("intro.start"), 2) {
                closeIntroGuide(true)
            })
        }
    }

    private fun drawIntroText(text: String, x: Float, topY: Float, width: Float, color: Color, scale: Float = 0.9f, align: Int = Align.left) {
        font.data.setScale(scale)
        layout.setText(font, text, color, width, align, true)
        font.draw(batch, layout, x, topY)
        font.data.setScale(1f)
    }

    private fun drawIntroGuide() {
        studioLights()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(14f, 449f, 108f, 24f, hud.panel)
        hud.plate(14f, 224f, 242f, 182f, hud.mint, hud.panel)
        hud.plate(14f, 92f, 242f, 122f, hud.line, hud.deep)
        if (introPage == 1) {
            hud.pill(22f, 376f, 226f, 22f, hud.deep)
        } else if (introPage == 3) {
            hud.pill(22f, 348f, 226f, 46f, hud.raised)
            hud.pill(22f, 294f, 226f, 46f, hud.raised)
            hud.pill(22f, 240f, 226f, 46f, hud.raised)
        }
        for (i in 0..3) {
            shapes.color = if (i == introPage) hud.mint else hud.line
            shapes.circle(114f + i * 14f, 75f, if (i == introPage) 3.8f else 2.5f, 16)
        }
        shapes.end()

        val hop = if (introPulseT > 0f) sin(introPulseT * 24f) * 5f else 0f
        batch.begin()
        hud.label(t("intro.badge", introPage + 1), 14f, 461f, 108f, hud.mint, 10.5f)
        drawIntroText(t("intro.p$introPage.title"), 14f, 434f, 242f, hud.amber, 1.25f, Align.center)

        when (introPage) {
            0 -> {
                val actorId = introActors[introActorIdx]
                drawIntroText(t("intro.p0.tag"), 20f, 397f, 230f, hud.amber, 0.85f, Align.center)
                book.paint(book.portrait(actorId), 66f, 268f + abs(hop), 102f, 82f)
                drawIntroText(t("intro.p0.say.$actorId"), 114f, 368f, 132f, Color.WHITE, 0.9f)
            }
            1 -> {
                val cents = (introBill * 100.0).roundToInt()
                val billStr = "${cents / 100}.${(cents % 100).toString().padStart(2, '0')}"
                drawIntroText(t("intro.p1.bill", billStr, introTier), 24f, 392f, 222f, hud.amber, 0.88f, Align.center)
                book.paint(book.portrait("gpt"), 64f, 268f + abs(hop), 98f, 78f)
                val info = introLastHit.ifEmpty { t("intro.p1.hint") }
                drawIntroText(info, 110f, 362f, 136f, if (introLastHit.isEmpty()) hud.muted else hud.mint, 0.9f)
            }
            2 -> {
                val bossId = introBosses[introBossIdx]
                drawIntroText(t("intro.p2.tag"), 20f, 397f, 230f, hud.mint, 0.82f, Align.center)
                book.paint(book.portrait(bossId), 66f, 268f + abs(hop), 102f, 82f)
                drawIntroText(t("intro.p2.boss.$bossId"), 114f, 368f, 132f, Color.WHITE, 0.9f)
            }
            else -> {
                drawIntroText(t("intro.p3.s1"), 30f, 384f, 210f, Color.WHITE, 0.88f)
                drawIntroText(t("intro.p3.s2"), 30f, 330f, 210f, hud.mint, 0.88f)
                drawIntroText(t("intro.p3.s3"), 30f, 276f, 210f, hud.amber, 0.88f)
            }
        }
        drawIntroText(t("intro.p$introPage.body"), 24f, 204f, 222f, Color.WHITE, 0.92f)
        batch.end()
    }

    // ==================== 中央广场、无根径向系统发育树多图（32图）、传送与副本入口 ====================

    // ==================== T35 / T37 背包、商店、AI 娘消费面板与门票确认弹窗 ====================

    internal fun openBagShop(mode: BagShopMode, aiId: String? = null) {
        bagShopMode = mode
        bagShopMsg = ""
        if (aiId != null) panelAiId = aiId
        rebuildButtons()
    }

    /** 供 T33 老板进门调用的买门票确认弹窗入口：玩家确认后通过 Economy.enterBoss 扣票并回调。 */
    internal fun openTicketConfirm(nodeId: String, onConfirm: (WorldState) -> Unit) {
        ticketConfirm = TicketConfirmSpec(nodeId, onConfirm)
        bagShopMode = BagShopMode.TICKET
        bagShopMsg = ""
        rebuildButtons()
    }

    private fun closeBagShop() {
        bagShopMode = null
        bagShopMsg = ""
        ticketConfirm = null
        utilityPickItemId = null
        utilityPickPage = 0
        rebuildButtons()
    }

    private fun bagShopButtons(mode: BagShopMode) {
        val lang = I18n.lang.code
        val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
        val acts = when (mode) {
            BagShopMode.BAG -> {
                val picking = utilityPickItemId
                if (picking != null) {
                    BagShopOverlay.pickerButtons(
                        candidates = utilityCandidates(picking),
                        page = utilityPickPage,
                        onPage = { p -> utilityPickPage = p; rebuildButtons() },
                        onPick = { targetId ->
                            utilityPickItemId = null
                            utilityPickPage = 0
                            useUtilityItem(picking, targetId)
                        },
                        onCancel = {
                            utilityPickItemId = null
                            utilityPickPage = 0
                            bagShopMsg = "已取消，未消耗道具"
                            rebuildButtons()
                        },
                        t = tr
                    )
                } else {
                    BagShopOverlay.bagButtons(
                        onOpenShop = { openBagShop(BagShopMode.SHOP) },
                        onClose = { closeBagShop() },
                        t = tr,
                        world = world,
                        page = bagPage,
                        onPage = { p -> bagPage = p; rebuildButtons() },
                        onUseItem = { itemId -> onClickUseUtility(itemId) }
                    )
                }
            }
            BagShopMode.SHOP -> BagShopOverlay.shopButtons(
                market = market,
                world = world,
                lang = lang,
                onBuy = { itemId, count -> buyGoldItem(itemId, count, lang) },
                onOpenBag = { openBagShop(BagShopMode.BAG) },
                onOpenGuild = { openBagShop(BagShopMode.GUILD) },
                onClose = { closeBagShop() },
                t = tr,
                page = shopPage,
                onPage = { p -> shopPage = p; rebuildButtons() },
                onBuyGold = { itemId, count -> buyGoldItem(itemId, count, lang) }
            )
            BagShopMode.GUILD -> {
                val preview = BagShopLogic.guildPreview(market.total(), world, guildQty, lang)
                BagShopOverlay.guildButtons(
                    preview = preview,
                    onSelectQty = { q ->
                        guildQty = q
                        bagShopMsg = ""
                        rebuildButtons()
                    },
                    onConfirm = {
                        val res = Economy.exchangeGold(market.total(), world, guildQty)
                        if (res.fail == null) {
                            world = res.world
                            saveProgress()
                            bagShopMsg = t(
                                "guild.ok",
                                BagShopLogic.formatGold(res.goldGained, lang),
                                BagShopLogic.formatMoney(res.costNano, lang)
                            )
                        } else {
                            bagShopMsg = when (res.fail) {
                                Economy.ExchangeFail.OVERFLOW -> t("guild.overflow")
                                else -> t("guild.noMoney")
                            }
                        }
                        rebuildButtons()
                    },
                    onCancel = { closeBagShop() },
                    t = tr
                )
            }
            BagShopMode.PANEL -> {
                val allIds = (party + bench).map { it.def.id }.distinct()
                val curId = panelAiId?.takeIf { it in allIds } ?: allIds.firstOrNull()
                val idx = allIds.indexOf(curId).coerceAtLeast(0)
                BagShopOverlay.panelButtons(
                    canCycle = allIds.size > 1,
                    onPrev = {
                        panelAiId = allIds[(idx + allIds.size - 1) % allIds.size]
                        rebuildButtons()
                    },
                    onNext = {
                        panelAiId = allIds[(idx + 1) % allIds.size]
                        rebuildButtons()
                    },
                    onClose = { closeBagShop() },
                    t = tr
                )
            }
            BagShopMode.TICKET -> {
                val spec = ticketConfirm
                val preview = spec?.let { BagShopLogic.ticketPreview(it.nodeId, questIdx, market.total(), world, lang) }
                if (spec == null || preview == null) {
                    closeBagShop()
                    return
                }
                BagShopOverlay.ticketConfirmButtons(
                    preview = preview,
                    onConfirm = {
                        val nextW = Economy.enterBoss(spec.nodeId, questIdx, market.total(), world)
                        if (nextW != null) {
                            world = nextW
                            saveProgress()
                            val cb = spec.onConfirm
                            closeBagShop()
                            cb(nextW)
                        } else {
                            bagShopMsg = t("shop.noMoney")
                            rebuildButtons()
                        }
                    },
                    onCancel = { closeBagShop() },
                    t = tr
                )
            }
        }
        acts.forEach { a -> buttons.add(Btn(a.rect, a.label, a.style, onClick = a.onClick)) }
    }

    private fun drawBagShop(mode: BagShopMode) {
        studioLights()
        val lang = I18n.lang.code
        val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
        when (mode) {
            BagShopMode.BAG -> {
                val picking = utilityPickItemId
                if (picking != null) {
                    val def = Items.def(picking)
                    val title = def?.let { t(it.nameKey) } ?: picking
                    BagShopOverlay.drawPicker(
                        shapes, batch, hud, title,
                        utilityCandidates(picking), utilityPickPage, bagShopMsg
                    )
                } else {
                    BagShopOverlay.drawBag(shapes, batch, hud, market, world, lang, bagShopMsg, tr, page = bagPage)
                }
            }
            BagShopMode.SHOP -> BagShopOverlay.drawShop(shapes, batch, hud, market, world, lang, bagShopMsg, tr, page = shopPage)
            BagShopMode.PANEL -> {
                val id = panelAiId ?: party.firstOrNull()?.def?.id ?: return
                BagShopOverlay.drawPanel(shapes, batch, hud, market, world, id, cardName(id), lang, tr)
            }
            BagShopMode.TICKET -> {
                val spec = ticketConfirm ?: return
                val preview = BagShopLogic.ticketPreview(spec.nodeId, questIdx, market.total(), world, lang) ?: return
                BagShopOverlay.drawTicketConfirm(shapes, batch, hud, preview, tr)
            }
            BagShopMode.GUILD -> {
                val preview = BagShopLogic.guildPreview(market.total(), world, guildQty, lang)
                BagShopOverlay.drawGuild(shapes, batch, hud, preview, bagShopMsg, tr)
            }
        }
    }

    private fun openWorldView(view: WorldView) {
        heldDir = null
        path.clear()
        sceneCard = null
        activeDungeonId = null
        bossHallNodeId = null
        weakWarnNodeId = null
        if (view == WorldView.BOARD) boardPage = 0
        worldView = view
        treeSel = world.currentMapId.takeIf { WorldTree.has(it) } ?: WorldTree.PLAZA
        rebuildButtons()
    }

    private fun closeWorldView() {
        worldView = null
        rebuildButtons()
    }

    private fun nodeEntrance(nodeId: String): Pair<Int, Int> {
        val l = Layouts.of(nodeId) ?: return Story.START_X to Story.START_Y
        return l.entry.x to l.entry.y
    }

    private fun travelToNode(nodeId: String) {
        if (!WorldTree.has(nodeId)) return
        val (nx, ny) = nodeEntrance(nodeId)
        px = nx
        py = ny
        fromX = px
        fromY = py
        lastRegion = nodeId
        path.clear()
        heldDir = null
        autoQuestId = null
        activeDungeonId = null
        worldView = null
        sceneCard = null
        world = world.enter(nodeId, px, py)
        weatherState = weatherSys.onMapChange(weatherState, nodeId, weatherRandom)
        message = t("region.$nodeId") + "\n" + t("region.$nodeId.hint")
        saveProgress()
        presentDirectorNodes(StoryTrigger(StoryTriggerType.ENTER_AREA, nodeId))
        rebuildButtons()
    }

    private fun teleportViaPortal(portal: Portal) {
        val dest = portal.to
        val arrive = Layouts.teleport(world.currentMapId, dest)
            ?: Layouts.of(dest)?.entry
            ?: WorldCell(Story.START_X, Story.START_Y)
        px = arrive.x
        py = arrive.y
        fromX = px
        fromY = py
        lastRegion = dest
        path.clear()
        heldDir = null
        activeDungeonId = null
        world = world.enter(dest, px, py)
        weatherState = weatherSys.onMapChange(weatherState, dest, weatherRandom)
        message = t("world.teleported", t("region.$dest"))
        saveProgress()
        if (autoQuestId != null && autoQuestId == curQuest()?.id) {
            followQuest()
        } else {
            autoQuestId = null
            presentDirectorNodes(StoryTrigger(StoryTriggerType.ENTER_AREA, dest))
            rebuildButtons()
        }
    }

    private fun openDungeonGate(dungeonId: String) {
        if (Dungeons.of(dungeonId) == null) return
        heldDir = null
        path.clear()
        sceneCard = null
        worldView = null
        activeDungeonId = dungeonId
        rebuildButtons()
    }

    private fun closeDungeonGate() {
        activeDungeonId = null
        rebuildButtons()
    }

    private fun travelToDungeon(dungeonId: String) {
        val d = Dungeons.of(dungeonId) ?: return
        val l = Layouts.of(d.nodeId) ?: return
        val gate = l.gateOf(d.id)?.at ?: l.entry
        px = gate.x
        py = gate.y
        fromX = px
        fromY = py
        lastRegion = d.nodeId
        path.clear()
        heldDir = null
        autoQuestId = null
        guide = null
        inspectId = null
        worldView = null
        sceneCard = null
        world = world.enter(d.nodeId, px, py)
        weatherState = weatherSys.onMapChange(weatherState, d.nodeId, weatherRandom)
        activeDungeonId = d.id
        saveProgress()
        presentDirectorNodes(StoryTrigger(StoryTriggerType.ENTER_AREA, d.nodeId))
        rebuildButtons()
    }

    private fun startDungeonRun(d: Dungeons.Dungeon) {
        val st = Dungeons.status(d, questIdx, world)
        if (st == Dungeons.Status.STORY_LOCKED) {
            message = t("world.gateLockedMsg", questTitle())
            return
        }
        val q = curQuest()
        if (d.id == "deepseek" && q?.id == "ds2025") {
            activeDungeonId = null
            world = world.clearDungeon(d.id)
            saveProgress()
            startQuest(q)
            return
        }
        val run = Dungeons.run(d, teamLv, world)
        activeDungeonId = null
        saveProgress()
        val steps = ArrayList<Step>()
        if (run.guard != run.foe) {
            steps += Step.Fight(
                foe = run.guard,
                lv = run.guardLv,
                boss = null,
                side = true,
                event = "dungeon:${d.id}",
                tuning = if (run.isReplay) run.tuning else Dungeons.Tunings.ELITE,
                elite = true,
                foeNameOverride = t("world.elitePrefix", cardName(run.guard)),
                vfxActorOverride = if (run.guard in cards) run.guard else "moss"
            ) {
                t("world.gateGuard", cardName(run.guard), run.guardLv)
            }
            steps += Step.Talk({ t("guide.dungeon", t("region.${d.nodeId}")) }, d.id) {
                t("world.dungeonStep2", cardName(d.id))
            }
        }
        steps += Step.Fight(
            foe = run.foe,
            lv = run.foeLv,
            boss = null,
            side = true,
            event = "dungeon:${d.id}",
            tuning = run.tuning,
            foeNameOverride = if (d.id !in cards) cardName(d.id) else null,
            vfxActorOverride = if (run.foe in cards) run.foe else "moss"
        ) {
            t("world.gateFoe", cardName(d.id), run.foeLv)
        }
        steps += Step.Do {
            val firstClear = d.id !in world.dungeons && d.id !in ownedIds()
            val res = Dungeons.win(d, world, ownedIds(), drinks)
            world = res.state
            val drops = Loot.roll(if (firstClear) Loot.Source.DUNGEON_FIRST else Loot.Source.DUNGEON_REPLAY, battleRandom)
            val (newBag, gotDrops) = world.bag.addAll(drops)
            world = world.withBag(newBag)
            drinks = world.bag.count(Items.DRINK)
            val dropSummary = gotDrops.joinToString("、") { dr ->
                val nm = Items.def(dr.item)?.let { t(it.nameKey) } ?: dr.item
                "$nm×${dr.count}"
            }
            val recruitedId = res.recruit?.takeIf { it in cards && !recruited(it) }
            if (recruitedId != null) {
                addPartner(recruitedId)
                message = t("world.dungeonFirstWin", cardName(recruitedId)) +
                    if (dropSummary.isNotBlank()) t("bag.dropSuffix", dropSummary) else ""
            } else {
                val wins = world.dungeonWins[d.id] ?: 0
                message = t("world.dungeonReplayWin", cardName(d.id), res.reward.drinks, wins) +
                    if (dropSummary.isNotBlank()) t("bag.dropSuffix", dropSummary) else ""
            }
            saveProgress()
        }
        runScript(steps)
    }

    private fun enterBuildingInterior(nodeId: String) = enterBossHall(nodeId)

    private fun enterBossHall(nodeId: String) {
        if (AiBosses.of(nodeId) == null && WorldTree.interiorOf(nodeId) == null) return
        val l = Layouts.of(nodeId)
        val (nx, ny) = l?.building?.door?.let { it.x to it.y } ?: nodeEntrance(nodeId)
        px = nx
        py = ny
        fromX = px
        fromY = py
        lastRegion = nodeId
        path.clear()
        heldDir = null
        autoQuestId = null
        activeDungeonId = null
        worldView = null
        sceneCard = null
        weakWarnNodeId = null
        bossHallNodeId = nodeId
        world = world.enter(nodeId, px, py)
        if (WorldTree.interiorOf(nodeId) != null) world = world.enterInterior()
        saveProgress()
        rebuildButtons()
    }

    private fun leaveBuildingInterior() {
        val cur = world.currentMapId
        val l = currentLayout()
        val door = l.building?.door
        if (door != null) {
            px = door.x
            py = door.y
        } else {
            val (nx, ny) = nodeEntrance(cur)
            px = nx
            py = ny
        }
        fromX = px
        fromY = py
        bossHallNodeId = null
        weakWarnNodeId = null
        world = world.leaveInterior()
        saveProgress()
        rebuildButtons()
    }

    private fun startBossHallChallenge(nodeId: String, chk: AiBosses.Check) {
        if (!chk.canChallenge) {
            message = t("aiboss.needMoneyDetail", BossBoardLogic.formatMoney(chk.gapNano, I18n.lang.code))
            return
        }
        val risk = BossBoardLogic.assessRisk(nodeId, world, party.map { it.lv }, teamTotalNano())
        if (risk.isWeak) {
            weakWarnNodeId = nodeId
            rebuildButtons()
            return
        }
        openTicketConfirmForBoss(nodeId)
    }

    private fun buyGoldItem(itemId: String, count: Int, lang: String) {
        val res = Economy.buyWithGold(itemId, count, world)
        if (res.fail == null) {
            world = res.world
            val itemName = Items.def(itemId)?.let { t(it.nameKey) } ?: itemId
            bagShopMsg = t("shop.buyOk", itemName, res.bought, BagShopLogic.formatGold(res.costGold, lang))
            saveProgress()
        } else {
            bagShopMsg = when (res.fail) {
                Economy.BuyFail.NO_MONEY -> t("shop.noMoney")
                Economy.BuyFail.BAG_FULL -> t("shop.bagFull")
                else -> t("shop.noMoney")
            }
        }
        rebuildButtons()
    }

    private fun needsUtilityTargetPicker(itemId: String): Boolean = when (itemId) {
        Items.WARP_CHIP, Items.ROUTE_INDEX, Items.LURE_SIGNAL,
        Items.MEMORY_CHIP, Items.COMPANY_PASS, Items.KEYNOTE_TICKET,
        Items.PORTAL_CORE, Items.SIM_LICENSE, Items.WAREHOUSE_EXT -> true
        else -> false
    }

    private fun utilityCandidates(itemId: String): List<Pair<String, String>> = when (itemId) {
        Items.WARP_CHIP -> {
            (listOf(WorldTree.PLAZA) + world.activatedPortals.sorted())
                .distinct()
                .filter { it != world.currentMapId }
                .map { it to t("region.$it") }
        }
        Items.ROUTE_INDEX -> {
            val questNode = curQuest()?.let { questLocation(it).first }
            val ordered = (listOfNotNull(questNode) + WorldTree.WORLD.map { it.id }).distinct()
            ordered.map { id ->
                val tag = if (id == questNode) "（当前主线）" else ""
                id to "${t("region.$id")}$tag"
            }
        }
        Items.LURE_SIGNAL -> currentLayout().spawns
            .filter { it.id !in world.luredZones }
            .map { z ->
                val beastName = zoneBeast(z)?.let { cardName(it.id) } ?: z.id
                val cd = spawnCooldowns[z.id] ?: 0
                z.id to "$beastName（冷却 ${cd} 步）"
            }
        Items.MEMORY_CHIP -> ownedIds()
            .filter { it !in world.memoryArchives }
            .sorted()
            .map { it to cardName(it) }
        Items.COMPANY_PASS -> world.beaten
            .filter { it !in world.companyArchives }
            .sorted()
            .map { it to t("region.$it") }
        Items.KEYNOTE_TICKET -> Story.QUESTS.take(questIdx)
            .filter { it.id !in world.keynoteRecaps }
            .map { it.id to t("q.${it.id}") }
        Items.PORTAL_CORE -> {
            val reached = (setOf(world.currentMapId, WorldTree.PLAZA) + world.unlocked + world.cleared + world.beaten).toList()
            reached.distinct()
                .filter { WorldTree.has(it) && it !in world.activatedPortals }
                .map { it to t("region.$it") }
        }
        Items.SIM_LICENSE -> (world.beaten + world.cleared + world.dungeons)
            .distinct()
            .sorted()
            .map { it to cardName(it) }
        Items.WAREHOUSE_EXT -> Items.UTILITY_IDS
            .filter { (world.stackExt[it] ?: 0) < 2 }
            .map { id ->
                val nm = Items.def(id)?.let { t(it.nameKey) } ?: id
                id to "$nm（上限 ${world.effectiveStackCap(id)}→${world.effectiveStackCap(id) + 10}）"
            }
        else -> emptyList()
    }

    private fun onClickUseUtility(itemId: String) {
        if (world.bag.count(itemId) <= 0) {
            useUtilityItem(itemId, "")
            return
        }
        if (needsUtilityTargetPicker(itemId)) {
            val cands = utilityCandidates(itemId)
            if (cands.isNotEmpty()) {
                utilityPickItemId = itemId
                utilityPickPage = 0
                bagShopMsg = ""
                rebuildButtons()
                return
            }
        }
        useUtilityItem(itemId, "")
    }

    private fun useUtilityItem(itemId: String, pickedTarget: String = "") {
        val def = Items.def(itemId) ?: return
        val reached = world.unlocked + world.cleared + world.beaten + world.activatedPortals +
            setOf(WorldTree.PLAZA, world.currentMapId)
        val ctx = UtilityItems.Context(
            inBattle = scene == "BATTLE",
            mapId = world.currentMapId,
            x = px,
            y = py,
            targetId = pickedTarget,
            ownedIds = ownedIds(),
            completedQuests = Story.QUESTS.take(questIdx).map { it.id }.toSet(),
            openClues = listOfNotNull(curQuest()?.let { questTitle() }),
            party = party.map(::fighter),
            reachedNodes = reached
        )
        val res = UtilityItems.use(itemId, world, ctx)
        if (res.fail != null) {
            bagShopMsg = "${t(def.nameKey)}：无法使用（${res.fail.name}）"
            rebuildButtons()
            return
        }
        world = res.world
        res.party.forEachIndexed { i, f -> party.getOrNull(i)?.let { m -> m.hp = f.hp } }
        if (res.triggerCampHeal) {
            val campRes = BattleBilling.applyCampHeal(party, totalSpend, budgetCap)
            totalSpend = campRes.totalSpend
            if (campRes.exceeded) {
                saveProgress()
                closeBagShop()
                triggerEnd(t("end.cardDeclined", playerName, totalSpend))
                return
            }
            bagShopMsg = "${t(def.nameKey)}：" + t("camp.heal", playerName, campRes.cost)
            saveProgress()
            rebuildButtons()
            return
        }
        if (res.lureReduceSteps > 0 && pickedTarget.isNotBlank()) {
            val cd = spawnCooldowns[pickedTarget]
            if (cd != null) {
                spawnCooldowns[pickedTarget] = (cd - res.lureReduceSteps).coerceAtLeast(0)
            }
            if ((spawnCooldowns[pickedTarget] ?: 0) <= 0) {
                world = world.copy(luredZones = world.luredZones - pickedTarget)
            }
        }
        val dest = res.teleportTo
        if (dest != null) {
            val layout = Layouts.of(dest.first)
            val targetPos = if (layout != null && dest.second >= 0 && dest.third >= 0 && layout.walkable(dest.second, dest.third)) {
                dest.second to dest.third
            } else {
                nodeEntrance(dest.first)
            }
            px = targetPos.first
            py = targetPos.second
            fromX = px
            fromY = py
            lastRegion = dest.first
            path.clear()
            heldDir = null
            world = world.enter(dest.first, px, py)
            weatherState = weatherSys.onMapChange(weatherState, dest.first, weatherRandom)
            saveProgress()
            closeBagShop()
            message = t("world.teleported", t("region.${dest.first}"))
            return
        }
        val sandboxId = res.sandboxFoeId
        if (sandboxId != null) {
            saveProgress()
            closeBagShop()
            sandboxHpBackup = party.map { it.hp }
            sandboxSpendBackup = totalSpend
            sandboxFractionBackup = fraction
            sandboxBattle = true
            val foeKey = if (sandboxId in cards) sandboxId else (AiBosses.of(sandboxId)?.foe ?: "gpt")
            val foeLabel = "【模拟】${cardName(sandboxId)}"
            startStoryFight(
                Step.Fight(
                    foe = foeKey,
                    lv = teamLv,
                    side = true,
                    foeNameOverride = foeLabel,
                    vfxActorOverride = if (foeKey in cards) foeKey else "moss"
                ) { "模拟演练开始：$foeLabel（零消费/零掉落/零战绩回写）" }
            )
            return
        }
        saveProgress()
        bagShopMsg = "${t(def.nameKey)}：已使用（${res.info}）"
        rebuildButtons()
    }

    private fun openTicketConfirmForBoss(nodeId: String) {
        openTicketConfirm(nodeId) {
            launchBossHallBattle(nodeId)
        }
    }

    private fun launchBossHallBattle(nodeId: String) {
        val bossDef = AiBosses.of(nodeId) ?: return
        bossHallNodeId = null
        weakWarnNodeId = null
        if (BossGates.gate(nodeId) != null) world = world.unlock(nodeId)
        world = world.leaveInterior()
        saveProgress()
        val qId = bossDef.storyQuest
        val q = qId?.let { id -> Story.QUESTS.firstOrNull { it.id == id } }
        val qIdx = qId?.let { id -> Story.QUESTS.indexOfFirst { it.id == id } } ?: -1
        when {
            q != null && questIdx == qIdx -> startQuest(q)
            q != null -> {
                val oldWins = world.wins(nodeId)
                val replayBoss = ReplayRules.opponent(q.id, starter, teamLv, oldWins)
                runScript(listOf(
                    Step.Fight(replayBoss.foe, replayBoss.lv, replayBoss, side = true, event = q.id, bossNodeId = nodeId) {
                        t("battle.bossIn", t("boss.${replayBoss.id}.title"), cardName(replayBoss.foe), replayBoss.lv)
                    },
                    Step.Do {
                        val loot = ReplayRules.reward(oldWins, drinks)
                        world = world.winReplay(nodeId)
                        val (newBag, _) = world.bag.add(Items.DRINK, loot.drinks)
                        world = world.withBag(newBag)
                        drinks = world.bag.count(Items.DRINK)
                        message = t("world.replayWin", cardName(replayBoss.foe), loot.drinks, world.wins(nodeId))
                        saveProgress()
                    }
                ))
            }
            else -> {
                val bName = t(bossDef.nameKey)
                runScript(listOf(
                    Step.Fight(
                        foe = bossDef.foe,
                        lv = bossDef.level,
                        boss = null,
                        side = false,
                        event = null,
                        foeNameOverride = bName,
                        bossNodeId = nodeId
                    ) {
                        t("aiboss.fightIntro", bName, bossDef.company, bossDef.level)
                    }
                ))
            }
        }
    }

    private fun formatUsd(usd: Long): String {
        val s = usd.toString()
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append(',')
            sb.append(s[i])
        }
        return sb.toString()
    }

    private fun starsText(stars: Int): String = "★".repeat(stars.coerceIn(1, 5)) + "☆".repeat((5 - stars).coerceAtLeast(0))

    private fun dirLabel(nodeId: String): String {
        val code = WorldTree.direction(nodeId)
        return if (code.isEmpty()) t("world.plazaBtn") else t("world.dir.$code")
    }

    private fun treeNodeCenter(nodeId: String): Pair<Float, Float> {
        val maxR = WorldTree.WORLD.map {
            val (ux, uy) = WorldTree.position(it.id)
            kotlin.math.hypot(ux.toDouble(), uy.toDouble())
        }.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val (ux, uy) = WorldTree.position(nodeId)
        val scaleX = 102f / maxR.toFloat()
        val scaleY = 92f / maxR.toFloat()
        return (135f + ux.toFloat() * scaleX) to (312f + uy.toFloat() * scaleY)
    }

    private fun drawWorldBg(artKey: String, legacyBg: String, x: Float, y: Float, w: Float, h: Float) {
        val custom = if (artKey.startsWith("map/")) worldMap.mapTexture(artKey.substringAfter("/"))
        else worldTextures.getOrPut(artKey) {
            val jpg = Gdx.files.internal("art/world/$artKey.jpg")
            val png = Gdx.files.internal("art/world/$artKey.png")
            val handle = when {
                jpg.exists() -> jpg
                png.exists() -> png
                else -> null
            }
            handle?.let {
                Texture(it).apply { setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear) }
            }
        }
        val bgKey = legacyBg.substringAfterLast('/').substringBeforeLast('.')
        val tex = custom ?: bgs[bgKey] ?: bgs[legacyBg] ?: bgs["premiere"] ?: return
        if (custom != null && artKey.startsWith("map/")) {
            // 副本舞台取地图中景，保持原始纵横比。
            val cropH = (tex.width * h / w).toInt().coerceIn(1, tex.height)
            batch.draw(tex, x, y, w, h, 0, (tex.height - cropH) / 2, tex.width, cropH, false, false)
        } else batch.draw(tex, x, y, w, h)
    }

    private fun worldTreeButtons() {
        for (n in WorldTree.WORLD) {
            val (cx, cy) = treeNodeCenter(n.id)
            val hit = if (n.depth == 0) 16f else if (n.depth == 1) 13f else 11f
            buttons.add(Btn(Rectangle(cx - hit, cy - hit, hit * 2f, hit * 2f), "", -1) {
                treeSel = n.id
                rebuildButtons()
            })
        }
        val sel = WorldTree.node(treeSel) ?: WorldTree.node(WorldTree.PLAZA)!!
        val kids = WorldTree.children(sel.id)
        if (kids.isNotEmpty()) {
            val shown = kids.take(3)
            val cw = ((250f - 8f * (shown.size - 1)) / shown.size)
            shown.forEachIndexed { i, kid ->
                val kidId = kid.id
                buttons.add(Btn(Rectangle(10f + i * (cw + 8f), 90f, cw, 26f), t("region.$kidId").take(5), 1) {
                    treeSel = kidId
                    rebuildButtons()
                })
            }
        } else if (sel.parent != null) {
            val pid = sel.parent!!
            val duns = Dungeons.on(sel.id)
            if (duns.isNotEmpty()) {
                val dun = duns.first()
                buttons.add(Btn(Rectangle(10f, 90f, 120f, 26f), "↑ " + t("region.$pid").take(5), 0) {
                    treeSel = pid
                    rebuildButtons()
                })
                buttons.add(Btn(Rectangle(138f, 90f, 122f, 26f), t("world.goDungeon"), 1) {
                    travelToDungeon(dun.id)
                })
            } else {
                buttons.add(Btn(Rectangle(10f, 90f, 250f, 26f), "↑ " + t("region.$pid"), 0) {
                    treeSel = pid
                    rebuildButtons()
                })
            }
        }
        val localDuns = Dungeons.on(sel.id)
        if (sel.id == WorldTree.PLAZA) {
            buttons.add(Btn(Rectangle(16f, 50f, 114f, 34f), t("world.openBoard"), 2) { openWorldView(WorldView.BOARD) })
            buttons.add(Btn(Rectangle(140f, 50f, 114f, 34f), t("world.goMap"), 1) { travelToNode(WorldTree.PLAZA) })
        } else if (AiBosses.of(sel.id) != null || WorldTree.interiorOf(sel.id) != null) {
            buttons.add(Btn(Rectangle(16f, 50f, 114f, 34f), t("world.enterBld"), 2) { enterBuildingInterior(sel.id) })
            buttons.add(Btn(Rectangle(140f, 50f, 114f, 34f), t("world.goMap"), 1) { travelToNode(sel.id) })
        } else if (localDuns.isNotEmpty()) {
            buttons.add(Btn(Rectangle(16f, 50f, 114f, 34f), t("world.goDungeon"), 2) { travelToDungeon(localDuns.first().id) })
            buttons.add(Btn(Rectangle(140f, 50f, 114f, 34f), t("world.goMap"), 1) { travelToNode(sel.id) })
        } else {
            buttons.add(Btn(Rectangle(16f, 50f, 238f, 34f), t("world.goMap"), 2) { travelToNode(sel.id) })
        }
        buttons.add(Btn(Rectangle(16f, 12f, 114f, 32f), t("world.openBoard"), 0) { openWorldView(WorldView.BOARD) })
        buttons.add(Btn(Rectangle(140f, 12f, 114f, 32f), t("btn.back"), 0) { closeWorldView() })
    }

    private fun drawWorldTree() {
        if (!worldBackdrop("ui/world-tree-bg")) studioLights()
        val total = market.total()
        val sel = WorldTree.node(treeSel) ?: WorldTree.node(WorldTree.PLAZA)!!
        val selKids = WorldTree.children(sel.id).map { it.id }.toSet()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        val gold = Color.valueOf("FFD48C")
        val ice = Color.valueOf("9EDBFF")
        val glass = Color.valueOf("1B1450")
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.glassPlate(22f, 419f, 226f, 48f, gold, glass, .76f, 14f)
        hud.glassPlate(10f, 204f, 250f, 216f, gold, glass, .68f, 13f)
        val (hx, hy) = treeNodeCenter(WorldTree.PLAZA)
        shapes.setColor(0.35f, 0.68f, 1f, 0.14f)
        shapes.ellipse(hx - 98f, hy - 88f, 196f, 176f, 64)
        shapes.setColor(0.92f, 0.55f, 0.87f, 0.10f)
        shapes.ellipse(hx - 50f, hy - 45f, 100f, 90f, 48)
        for (n in WorldTree.WORLD) {
            val pid = n.parent ?: continue
            val (px1, py1) = treeNodeCenter(pid)
            val (px2, py2) = treeNodeCenter(n.id)
            val activeBranch = n.id == sel.id || pid == sel.id || n.id in selKids
            if (activeBranch) {
                shapes.setColor(1f, .76f, .42f, .18f)
                shapes.rectLine(px1, py1, px2, py2, 6.2f)
                shapes.color = hud.amber
                shapes.rectLine(px1, py1, px2, py2, 2.0f)
            } else {
                shapes.setColor(0.55f, 0.78f, 1f, 0.38f)
                shapes.rectLine(px1, py1, px2, py2, 1.15f)
            }
        }
        for (n in WorldTree.WORLD) {
            val (cx, cy) = treeNodeCenter(n.id)
            val chk = AiBosses.check(n.id, questIdx, total, world)
            val duns = Dungeons.on(n.id)
            val allCleared = duns.isNotEmpty() && duns.all { it.id in world.dungeons }
            val ring = when {
                n.id == sel.id -> Color.WHITE
                n.id == world.currentMapId -> hud.mint
                chk != null && chk.status == AiBosses.Status.BEATEN -> hud.mint
                chk != null && chk.status == AiBosses.Status.READY -> hud.amber
                chk != null && chk.status == AiBosses.Status.NEED_MONEY -> hud.coral
                allCleared -> hud.mint
                n.id in world.unlocked -> hud.amber
                else -> hud.line
            }
            val r = when (n.depth) {
                0 -> 11f
                1 -> if (n.id == sel.id) 8.5f else 6.8f
                else -> if (n.id == sel.id) 6.4f else 4.4f
            }
            shapes.setColor(ring.r, ring.g, ring.b, .28f)
            shapes.circle(cx, cy, r + 4.6f, 24)
            shapes.color = ring
            shapes.circle(cx, cy, r + 1.6f, 20)
            shapes.color = when (n.depth) {
                0 -> Color.valueOf("5A3796")
                1 -> Color.valueOf("293B80")
                else -> Color.valueOf("1C2F69")
            }
            shapes.circle(cx, cy, r, 20)
            shapes.setColor(1f, .96f, .9f, .34f)
            shapes.circle(cx - r * .28f, cy + r * .28f, r * .32f, 12)
        }
        hud.glassPlate(33f, 130f, 68f, 58f, gold, Color.valueOf("21174F"), .82f, 10f)
        hud.glassPlate(10f, 122f, 250f, 76f, ice, glass, .80f, 12f)
        shapes.end()

        batch.begin()
        hud.label(t("world.treeTitle"), 10f, 439f, 250f, hud.amber, 13f)
        hud.label(t("world.treeFullSub"), 10f, 424f, 250f, hud.muted, 9.2f)
        for (n in WorldTree.WORLD) {
            val (cx, cy) = treeNodeCenter(n.id)
            val showLabel = n.depth <= 1 || n.id == sel.id || n.id == sel.parent || n.id in selKids || n.id == world.currentMapId
            if (!showLabel) continue
            val r = when (n.depth) {
                0 -> 11f
                1 -> 7f
                else -> 5f
            }
            val label = t("region.${n.id}").take(4)
            val col = if (n.id == sel.id) hud.amber else if (n.id == world.currentMapId) hud.mint else Color.WHITE
            hud.label(label, cx - 19f, cy - r - 7f, 38f, col, if (n.depth <= 1) 7.4f else 6.8f)
        }
        val pathStr = WorldTree.pathFromPlaza(sel.id).joinToString("→") { t("region.$it").take(4) }
        val chk = AiBosses.check(sel.id, questIdx, total, world)
        val localDuns = Dungeons.on(sel.id)
        if (chk != null) {
            val b = chk.boss
            val bName = t(b.nameKey)
            val langCode = I18n.lang.code
            val ticketStr = BossBoardLogic.formatTicket(chk.ticketNano, b.worthEstimate, langCode, t("aiboss.freeTicket"), t("aiboss.estTag"))
            val capStr = BossBoardLogic.formatUsd(b.companyCapUsd, langCode)
            book.paint(book.portrait(b.foe), 38f, 127f, 58f, 48f)
            hud.label("${t("region.${sel.id}")} (${dirLabel(sel.id)})", 68f, 187f, 184f, hud.amber, 10.0f, Align.left)
            hud.label(t("world.bossLabel", bName, b.level) + " · ${b.company}", 68f, 171f, 184f, Color.WHITE, 8.8f, Align.left)
            val statusTxt = when (chk.status) {
                AiBosses.Status.READY -> t("world.status.READY")
                AiBosses.Status.BEATEN -> if (world.wins(b.nodeId) > 0) t("world.wins", world.wins(b.nodeId)) else t("aiboss.held")
                AiBosses.Status.NEED_MONEY -> t("world.status.NEED_SPEND", BossBoardLogic.formatMoney(chk.gapNano, langCode))
                AiBosses.Status.STORY_LOCKED -> t("world.status.STORY_LOCKED")
            }
            hud.label("${t("aiboss.ticketShort", ticketStr)} · ${t("aiboss.capShort", capStr)} · $statusTxt", 68f, 155f, 184f, hud.mint, 8.6f, Align.left)
            hud.label(t("world.path", pathStr), 68f, 138f, 184f, hud.muted, 8.5f, Align.left)
        } else {
            hud.label("${t("region.${sel.id}")} (${dirLabel(sel.id)})", 18f, 184f, 234f, hud.amber, 10.5f, Align.left)
            val midInfo = when {
                sel.id == WorldTree.PLAZA -> t("world.hubTag")
                localDuns.isNotEmpty() -> t("world.dungeonHere", localDuns.joinToString("·") { cardName(it.id) })
                else -> t("world.wildTag")
            }
            hud.label(midInfo, 18f, 163f, 234f, Color.WHITE, 9.5f, Align.left)
            hud.label(t("world.path", pathStr), 18f, 141f, 234f, hud.muted, 8.8f, Align.left)
        }
        batch.end()
    }

    private fun dungeonGateButtons() {
        val dId = activeDungeonId ?: return
        val d = Dungeons.of(dId) ?: return
        val st = Dungeons.status(d, questIdx, world)
        if (st != Dungeons.Status.STORY_LOCKED) {
            val label = if (st == Dungeons.Status.CLEARED) t("world.replay") else t("world.enterDungeon")
            buttons.add(Btn(Rectangle(16f, 70f, 238f, 38f), label, 2) { startDungeonRun(d) })
        } else if (curQuest() != null) {
            buttons.add(Btn(Rectangle(16f, 70f, 238f, 38f), t("guide.go"), 1) {
                closeDungeonGate()
                followQuest()
            })
        } else {
            buttons.add(Btn(Rectangle(16f, 70f, 238f, 38f), t("btn.back"), 0) { closeDungeonGate() })
        }
        buttons.add(Btn(Rectangle(16f, 22f, 114f, 34f), t("world.treeBtn"), 0) {
            closeDungeonGate()
            openWorldView(WorldView.TREE)
        })
        buttons.add(Btn(Rectangle(140f, 22f, 114f, 34f), t("btn.back"), 0) { closeDungeonGate() })
    }

    private fun drawDungeonGate(dungeonId: String) {
        if (!worldBackdrop("ui/world-hall-bg")) studioLights()
        val d = Dungeons.of(dungeonId) ?: return
        val st = Dungeons.status(d, questIdx, world)
        val run = Dungeons.run(d, teamLv, world)
        val node = WorldTree.node(d.nodeId)
        val legacyBg = node?.art?.legacyBg ?: "plaza"
        batch.begin()
        drawWorldBg("map/${d.nodeId}", legacyBg, 12f, 224f, 246f, 186f)
        batch.end()
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(0.03f, 0.05f, 0.12f, 0.08f)
        shapes.rect(12f, 224f, 246f, 186f)
        shapes.setColor(0.42f, 0.78f, 0.88f, 0.22f)
        shapes.ellipse(52f, 234f, 166f, 34f, 48)
        val rim = when (st) {
            Dungeons.Status.READY -> hud.amber
            Dungeons.Status.CLEARED -> hud.mint
            Dungeons.Status.STORY_LOCKED -> hud.coral
        }
        hud.glassPlate(22f, 419f, 226f, 48f, Color.valueOf("FFD48C"), Color.valueOf("1B1450"), .78f, 14f)
        hud.glassPlate(12f, 120f, 246f, 96f, rim, Color.valueOf("1B1450"), .80f, 12f)
        shapes.end()

        batch.begin()
        hud.label(t("world.gateTitle", cardName(d.id)), 12f, 440f, 246f, hud.amber, 13.5f)
        hud.label("${t("world.gateKind.${d.kind.name}")} · ${t("region.${d.nodeId}")}", 14f, 421f, 242f, hud.mint, 10f)
        val bob = sin(animT * 2.4f) * 2.2f
        display(d.id, 135f, 244f + bob, 146f, 118f)
        val hasSeparateGuard = run.guard != run.foe
        if (hasSeparateGuard) {
            hud.label(t("world.gateGuard", cardName(run.guard), run.guardLv), 20f, 203f, 230f, hud.amber, 10f, Align.left)
            hud.label(t("world.gateFoe", cardName(d.id), run.foeLv), 20f, 185f, 230f, Color.WHITE, 10f, Align.left)
        } else {
            hud.label(t("world.gateFoe", cardName(d.id), run.foeLv), 20f, 196f, 230f, hud.amber, 10.5f, Align.left)
        }
        val tip = when (st) {
            Dungeons.Status.STORY_LOCKED -> t("world.gateLockedMsg", questTitle())
            Dungeons.Status.READY -> t("world.gateFirstTip", cardName(d.id))
            Dungeons.Status.CLEARED -> {
                val wins = world.dungeonWins[d.id] ?: 0
                val drop = if (d.kind == Dungeons.Kind.BOSS || d.kind == Dungeons.Kind.MAIN) 2 else 1
                t("world.gateReplayTip", wins, drop)
            }
        }
        hud.paragraph(tip, 20f, 170f, 230f, 42f, 9.8f)
        batch.end()
    }

    private fun plazaBoardButtons() {
        val rows = AiBosses.leaderboard(questIdx, market.total(), world)
        val slice = BossBoardLogic.sliceLeaderboard(rows, boardPage)
        boardPage = slice.page
        val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
        val acts = BossBoardOverlay.boardButtons(
            slice = slice,
            onSelectBoss = { nodeId -> enterBossHall(nodeId) },
            onPrevPage = {
                boardPage = (boardPage - 1).coerceAtLeast(0)
                rebuildButtons()
            },
            onNextPage = {
                boardPage = (boardPage + 1).coerceAtMost(slice.pageCount - 1)
                rebuildButtons()
            },
            onOpenTree = { openWorldView(WorldView.TREE) },
            onClose = { closeWorldView() },
            t = tr
        )
        acts.forEach { a -> buttons.add(Btn(a.rect, a.label, a.style, onClick = a.onClick)) }
    }

    private fun optionalWorldTex(subPath: String): Texture? = worldTextures.getOrPut(subPath) {
        val png = Gdx.files.internal("art/world/$subPath.png")
        val jpg = Gdx.files.internal("art/world/$subPath.jpg")
        val file = when {
            png.exists() -> png
            jpg.exists() -> jpg
            else -> null
        }
        file?.let { Texture(it) }?.apply {
            setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear)
        }
    }

    private fun worldUi(key: String, x: Float, y: Float, w: Float, h: Float) {
        val tex = optionalWorldTex("ui/$key") ?: return
        val old = batch.packedColor
        batch.color = Color.WHITE
        batch.draw(tex, x, y, w, h)
        batch.packedColor = old
    }

    /** 可选加载世界界面背景，缺图时返回 null，由调用方回退到原来的渐变底。 */
    private fun worldBackdrop(key: String): Boolean {
        val tex = optionalWorldTex(key) ?: return false
        val x = (VW - cam.viewportWidth) * .5f
        val y = -pad
        val w = cam.viewportWidth
        val h = VH + 2f * pad
        val dstAspect = w / h
        var sw = tex.width
        var sh = tex.height
        when {
            sw.toFloat() / sh > dstAspect -> sw = (sh * dstAspect).toInt()
            sw.toFloat() / sh < dstAspect -> sh = (sw / dstAspect).toInt()
        }
        val sx = (tex.width - sw) / 2
        val sy = (tex.height - sh) / 2
        val old = batch.packedColor
        batch.begin()
        batch.color = Color.WHITE
        batch.draw(tex, x, y, w, h, sx, sy, sw, sh, false, false)
        batch.packedColor = old
        batch.end()
        return true
    }

    private fun drawPlazaBoard() {
        if (!worldBackdrop("ui/plaza-board-bg")) studioLights()
        val lang = I18n.lang.code
        val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
        BossBoardOverlay.drawBoard(
            shapes = shapes,
            batch = batch,
            hud = hud,
            questIdx = questIdx,
            totalNano = market.total(),
            world = world,
            playerName = playerName,
            page = boardPage,
            lang = lang,
            tex = ::optionalWorldTex,
            drawPortrait = { foeId, x, y, w, h -> book.paint(book.portrait(foeId), x, y, w, h) },
            drawCustomText = ::drawIntroText,
            cardName = ::cardName,
            t = tr
        )
    }

    private fun currentBossHallNodeId(): String = bossHallNodeId ?: world.currentMapId

    private fun teamTotalNano(): Long = party.sumOf { market.spent(it.def.id) }

    private fun interiorButtons() {
        val nodeId = currentBossHallNodeId()
        val chk = AiBosses.check(nodeId, questIdx, market.total(), world) ?: return
        val risk = BossBoardLogic.assessRisk(nodeId, world, party.map { it.lv }, teamTotalNano())
        val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
        val acts = BossBoardOverlay.bossHallButtons(
            nodeId = nodeId,
            chk = chk,
            weakWarnActive = weakWarnNodeId == nodeId,
            risk = risk,
            lang = I18n.lang.code,
            onChallenge = { startBossHallChallenge(nodeId, chk) },
            onForceFight = {
                weakWarnNodeId = null
                openTicketConfirmForBoss(nodeId)
            },
            onCancelWeak = {
                weakWarnNodeId = null
                rebuildButtons()
            },
            onBlockedMoney = {
                message = t("aiboss.needMoneyDetail", BossBoardLogic.formatMoney(chk.gapNano, I18n.lang.code))
            },
            onOpenBoard = {
                bossHallNodeId = null
                weakWarnNodeId = null
                world = world.leaveInterior()
                openWorldView(WorldView.BOARD)
            },
            onLeaveHall = { leaveBuildingInterior() },
            onOpenTree = {
                bossHallNodeId = null
                weakWarnNodeId = null
                world = world.leaveInterior()
                openWorldView(WorldView.TREE)
            },
            t = tr
        )
        acts.forEach { a -> buttons.add(Btn(a.rect, a.label, a.style, onClick = a.onClick)) }
    }

    private fun drawBuildingInterior() {
        if (!worldBackdrop("ui/world-hall-bg")) studioLights()
        val nodeId = currentBossHallNodeId()
        val chk = AiBosses.check(nodeId, questIdx, market.total(), world) ?: return
        val risk = BossBoardLogic.assessRisk(nodeId, world, party.map { it.lv }, teamTotalNano())
        val unlockTitle = Story.QUESTS.getOrNull(chk.boss.storyUnlock)?.let { t("q.${it.id}") } ?: questTitle()
        val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
        BossBoardOverlay.drawBossHall(
            shapes = shapes,
            batch = batch,
            hud = hud,
            nodeId = nodeId,
            chk = chk,
            totalNano = market.total(),
            world = world,
            risk = risk,
            weakWarnActive = weakWarnNodeId == nodeId,
            reviveCount = world.bag.count(Items.REVIVE),
            animT = animT,
            lang = I18n.lang.code,
            tex = ::optionalWorldTex,
            drawHallBg = { nid, x, y, w, h ->
                val interior = WorldTree.interiorOf(nid)
                val artKey = interior?.art?.interior ?: "map/$nid"
                val legacyBg = WorldTree.node(nid)?.art?.legacyBg?.substringAfterLast('/')?.substringBeforeLast('.') ?: "plaza"
                drawWorldBg(artKey, legacyBg, x, y, w, h)
            },
            drawBossSprite = { foeId, x, y, w, h -> book.paint(book.portrait(foeId), x, y, w, h) },
            cardName = ::cardName,
            unlockTitle = unlockTitle,
            starsText = starsText(chk.boss.stars),
            t = tr
        )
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
        display(sides[0],51f,178f,128f,96f)
        display(sides[1],219f,178f,128f,96f)
        display(center,135f,151f,171f,129f)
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
        drawBg(questLocation(quest).first, 0f, 243f, VW, 168f)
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
        val l = currentLayout()
        fun inRect(r: com.aitrainer.game.world.Rect, cx: Int, cy: Int) =
            cx in r.x until (r.x + r.w) && cy in r.y until (r.y + r.h)
        fun close(a: Int, b: Int) = abs(x - worldMap.x(a.toFloat())) < 13f &&
            abs(y - worldMap.y(b.toFloat())) < 13f
        val cell = worldMap.at(x, y)
        l.npcs.firstOrNull { npcOnLayout(l, it.at.x, it.at.y) != null && ((cell.x == it.at.x && cell.y == it.at.y) || close(it.at.x, it.at.y)) }?.let {
            follow(it.at.x, it.at.y)
            return
        }
        if (party.isNotEmpty()) {
            for (z in l.spawns) {
                if ((spawnCooldowns[z.id] ?: 0) > 0) continue
                val anchor = zoneAnchor(l, z) ?: continue
                if ((cell.x == anchor.first && cell.y == anchor.second) || close(anchor.first, anchor.second)) {
                    follow(anchor.first, anchor.second)
                    return
                }
            }
        }
        l.gates.firstOrNull { (cell.x == it.at.x && cell.y == it.at.y) || close(it.at.x, it.at.y) }?.let { g ->
            follow(g.at.x, g.at.y)
            return
        }
        l.portals.firstOrNull { (cell.x == it.x && cell.y == it.y) || close(it.x, it.y) }?.let { p ->
            follow(p.x, p.y)
            return
        }
        l.board?.let { brd ->
            if (inRect(brd.rect, cell.x, cell.y) || (cell.x == brd.use.x && cell.y == brd.use.y) || close(brd.use.x, brd.use.y)) {
                follow(brd.use.x, brd.use.y)
                return
            }
        }
        val building = listOfNotNull(l.building, l.assoc).firstOrNull { b ->
            inRect(b.rect, cell.x, cell.y) || (cell.x == b.door.x && cell.y == b.door.y) || close(b.door.x, b.door.y)
        }
        when {
            building != null -> if (px != building.door.x || py != building.door.y) follow(building.door.x, building.door.y)
            cell.x == px && cell.y == py -> return
            l.walkable(cell.x, cell.y) -> follow(cell.x, cell.y)
            else -> message = t("guide.blocked")
        }
    }

    private fun renderMap() {
        if (teamView) { drawTeam(); return }
        if (!mapOpen) {
            when {
                sceneCard != null -> drawSceneCard(requireNotNull(sceneCard))
                talk != null -> requireNotNull(talk).let { drawTalk(it.who(), it.art, it.text(), it.banner, it.bannerName) }
                choice != null -> requireNotNull(choice).let { drawTalk(it.who(), it.art, it.text()) }
            }
            return
        }
        val l = currentLayout()
        val node = WorldTree.node(l.id) ?: WorldTree.WORLD.first()
        val t = (stepBob / stepDuration).coerceIn(0f, 1f)
        val x = px + (fromX - px) * t
        val y = py + (fromY - py) * t
        worldMap.draw(
            batch, shapes, book, l, node, x, y, animT,
            { id -> Dungeons.of(id)?.let { Dungeons.status(it, questIdx, world) } ?: Dungeons.Status.READY },
            { z -> (spawnCooldowns[z.id] ?: 0) == 0 }
        )
        fun xx(a: Int, b: Int) = worldMap.x(a.toFloat())
        fun yy(a: Int, b: Int) = worldMap.y(b.toFloat())
        fun visible(a: Int, b: Int) = xx(a, b) in -24f..294f && yy(a, b) in (53f - topPad)..(449f + topPad)
        val quest = curQuest()
        val qLoc = quest?.let { questLocation(it) }
        val beaconCell = when {
            qLoc == null -> null
            qLoc.first == l.id -> qLoc.second
            else -> nextMapToward(l.id, qLoc.first)?.let { hopId ->
                l.portals.firstOrNull { it.to == hopId }?.let { WorldCell(it.x, it.y) }
            }
        }
        val activeSpawns = if (party.isEmpty()) emptyList() else l.spawns.mapNotNull { z ->
            if ((spawnCooldowns[z.id] ?: 0) > 0) return@mapNotNull null
            val anchor = zoneAnchor(l, z) ?: return@mapNotNull null
            if (!visible(anchor.first, anchor.second) || (px == anchor.first && py == anchor.second)) return@mapNotNull null
            val beast = zoneBeast(z) ?: return@mapNotNull null
            Triple(z, anchor, beast)
        }
        val npcs = l.npcs.filter { npcOnLayout(l, it.at.x, it.at.y) != null && visible(it.at.x, it.at.y) }
        val pulse = sin(animT * 3.5f)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        for ((i, cell) in path.withIndex()) {
            shapes.color = if (i == 0) hud.amber else Color.WHITE
            shapes.circle(xx(cell.x, cell.y), yy(cell.x, cell.y), 2.4f, 12)
        }
        fun shadow(a: Float, b: Float, r: Float) {
            shapes.setColor(.07f, .1f, .23f, .38f)
            shapes.ellipse(a - r, b - 3f, r * 2, 7f, 24)
        }
        for (n in npcs) shadow(xx(n.at.x, n.at.y), yy(n.at.x, n.at.y), 10f)
        for ((z, anchor, _) in activeSpawns) {
            val sx = xx(anchor.first, anchor.second)
            val sy = yy(anchor.first, anchor.second)
            shadow(sx, sy, if (z.elite) 12f else 8f)
            if (world.detectorSteps > 0) {
                shapes.setColor(0.35f, 0.95f, 0.78f, 0.36f + 0.14f * sin(animT * 4f))
                shapes.circle(sx, sy + 2f, if (z.elite) 16f else 12.5f, 24)
            }
            if (z.elite) {
                shapes.setColor(0.95f, 0.28f, 0.36f, 0.42f + 0.16f * sin(animT * 5f))
                shapes.circle(sx, sy + 2f, 13.5f, 24)
            }
        }
        val savedBeacon = UtilityItems.parseBeacon(world.beacon)
        if (savedBeacon != null && savedBeacon.first == l.id && visible(savedBeacon.second, savedBeacon.third)) {
            val bx = xx(savedBeacon.second, savedBeacon.third)
            val by = yy(savedBeacon.second, savedBeacon.third) + 12f + pulse * 1.4f
            shapes.setColor(0.28f, 0.92f, 0.98f, 0.85f)
            shapes.triangle(bx, by + 6f, bx + 5f, by, bx, by - 6f)
            shapes.triangle(bx, by + 6f, bx - 5f, by, bx, by - 6f)
        }
        if (world.routeSteps > 0 && world.routeTarget.isNotBlank() && world.routeTarget != l.id) {
            nextMapToward(l.id, world.routeTarget)?.let { hop ->
                l.portals.firstOrNull { it.to == hop }?.let { rp ->
                    if (visible(rp.x, rp.y)) {
                        shapes.setColor(0.35f, 0.95f, 0.72f, 0.42f + 0.16f * sin(animT * 4.5f))
                        shapes.circle(xx(rp.x, rp.y), yy(rp.x, rp.y) + 2f, 14f, 24)
                    }
                }
            }
        }
        if (beaconCell != null && visible(beaconCell.x, beaconCell.y)) {
            val a = xx(beaconCell.x, beaconCell.y)
            val b = yy(beaconCell.x, beaconCell.y)
            val hasNpcHere = npcs.any { it.at.x == beaconCell.x && it.at.y == beaconCell.y }
            val tip = b + (if (hasNpcHere) 40f else 15f) + pulse * 1.7f
            shapes.color = hud.deep
            shapes.triangle(a - 8, tip + 9, a + 8, tip + 9, a, tip - 1)
            shapes.color = hud.amber
            shapes.triangle(a - 6, tip + 8, a + 6, tip + 8, a, tip + 1)
        }
        val partner = party.getOrNull(activeIdx)?.def?.id
        val beside = if (partner == null) null else listOf(165f, 105f).firstOrNull { u ->
            val cell = worldMap.at(u, 247f)
            fun clear(a: Int, b: Int) = abs(xx(a, b) - u) > 23f || abs(yy(a, b) - 247f) > 29f
            l.walkable(cell.x, cell.y) && npcs.all { clear(it.at.x, it.at.y) } &&
                activeSpawns.all { clear(it.second.first, it.second.second) } &&
                (beaconCell == null || clear(beaconCell.x, beaconCell.y))
        }
        val playerFacing = com.aitrainer.game.world.Hd2dSceneRules.resolveFacing(
            px - fromX,
            py - fromY,
            playerFacingDir
        )
        val playerMotion = com.aitrainer.game.world.Hd2dSceneRules.sampleCharacterMotion(
            timeSec = animT,
            stepProgress = 1f - t,
            isMoving = t > 0.01f || path.isNotEmpty() || heldDir != null,
            isRunning = path.size >= 3,
            facing = playerFacing,
            reducedMotion = !motion
        )
        val walkFrameIdx = com.aitrainer.game.world.Hd2dSceneRules.resolveWalkFrameIndex(
            stepProgress = 1f - t,
            isMoving = playerMotion.state != com.aitrainer.game.world.Hd2dSceneRules.LocomotionState.IDLE,
            isRunning = playerMotion.state == com.aitrainer.game.world.Hd2dSceneRules.LocomotionState.RUN,
            reducedMotion = !motion
        )
        if (beside != null) shadow(beside, 247f, 11f * playerMotion.shadowScaleX)
        shapes.color = hud.amber
        val ringW = 26f * playerMotion.shadowScaleX
        val ringH = 9f * playerMotion.shadowScaleY
        shapes.ellipse(135f - ringW * 0.5f, 248.5f - ringH * 0.5f, ringW, ringH, 28)
        shapes.setColor(.06f, .11f, .21f, 1f)
        shapes.ellipse(135f - (ringW - 3f) * 0.5f, 248.5f - (ringH - 2f) * 0.5f, ringW - 3f, ringH - 2f, 28)
        for ((z, anchor, beast) in activeSpawns) {
            Wild.draw(shapes, beast, xx(anchor.first, anchor.second), yy(anchor.first, anchor.second), if (z.elite) 10.5f else 8f, animT)
        }
        shapes.end()
        val depthActors = buildList {
            for (n in npcs) {
                val nx = xx(n.at.x, n.at.y)
                val ny = yy(n.at.x, n.at.y)
                add(
                    com.aitrainer.game.world.Hd2dSceneRules.DepthSortable(
                        stableId = "npc:${n.id}:${n.at.x}:${n.at.y}",
                        screenY = ny,
                        payload = {
                            if (n.id == "guild") {
                                val badge = optionalWorldTex("ui/valuation")
                                if (badge != null) {
                                    batch.draw(badge, nx - 12f, ny, 24f, 24f)
                                } else {
                                    display("rival", nx, ny, 32f, 30f)
                                }
                            } else {
                                display(if (n.id == "rival") "rival" else n.id, nx, ny, 35f, 32f)
                            }
                        }
                    )
                )
            }
            if (beside != null) {
                add(
                    com.aitrainer.game.world.Hd2dSceneRules.DepthSortable(
                        stableId = "partner:${partner!!}",
                        screenY = 247f,
                        payload = {
                            if (!worldMap.drawHd2dActor(batch, partner, playerFacing, walkFrameIdx, beside, 247f, 38f)) {
                                display(partner, beside, 247f + playerMotion.bobY * 0.72f, 38f, 32f)
                            }
                        }
                    )
                )
            }
            add(
                com.aitrainer.game.world.Hd2dSceneRules.DepthSortable(
                    stableId = "player",
                    screenY = 249f,
                    payload = {
                        if (!worldMap.drawHd2dActor(batch, "trainer", playerFacing, walkFrameIdx, 135f, 249f, 39f)) {
                            avatar(135f + playerMotion.swayX, 249f + playerMotion.bobY, 39f, facingUp)
                        }
                    }
                )
            )
        }
        batch.begin()
        for (actor in com.aitrainer.game.world.Hd2dSceneRules.sortByDepth(depthActors)) {
            actor.payload()
        }
        batch.end()
        worldMap.drawForegroundCanopy(batch, book, l, node, x, y)

        val edge = topPad
        val top = 439f + edge
        val low = 61f - edge
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val pillLabels = mutableListOf<Pair<String, Triple<Float, Float, Float>>>()
        fun queueLabel(text: String, ax: Float, vy: Float) {
            if (ax in 24f..246f && vy in (104f - edge)..(360f + edge)) {
                val w = min(82f, max(46f, text.length * 8.5f + 12f))
                hud.pill(ax - w * 0.5f, vy - 8f, w, 16f, hud.panel)
                pillLabels.add(text to Triple(ax - w * 0.5f + 2f, vy, w - 4f))
            }
        }
        l.assoc?.let { queueLabel(t("bld.assoc"), xx(it.door.x, it.door.y), yy(it.door.x, it.door.y) + 28f) }
        l.building?.let {
            val ab = AiBosses.of(l.id)
            if (ab == null) {
                val lbl = I18n.opt("bld.${l.id}") ?: t("region.${l.id}")
                queueLabel(lbl, xx(it.door.x, it.door.y), yy(it.door.x, it.door.y) + 28f)
            }
        }
        l.board?.let { queueLabel(t("world.boardTag"), xx(it.use.x, it.use.y), yy(it.use.x, it.use.y) + 24f) }
        l.npcs.firstOrNull { it.id == "guild" }?.let { queueLabel(t("npc.guild"), xx(it.at.x, it.at.y), yy(it.at.x, it.at.y) + 24f) }
        for (g in l.gates) {
            queueLabel(cardName(g.dungeon), xx(g.at.x, g.at.y), yy(g.at.x, g.at.y) + 22f)
        }
        for (p in l.portals) {
            queueLabel(t("world.portalTo", t("region.${p.to}").take(4)), xx(p.x, p.y), yy(p.x, p.y) + 18f)
        }
        shapes.end()
        val weatherVis = currentWeatherVisuals(world.inInterior || bossHallNodeId != null)
        weatherOverlay.drawAtmosphere(batch, shapes, weatherVis, 0f, low, VW, top - low, motion, soft)
        weatherOverlay.drawNightLights(
            batch, weatherVis, l,
            { worldMap.x(it) }, { worldMap.y(it) }, WorldMapRenderer.TILE,
            0f, low, VW, top, motion, soft
        )
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.setColor(.04f, .08f, .19f, .96f)
        shapes.rect(0f, top, VW, VH + pad - top)
        shapes.rect(0f, -pad, VW, low + pad)
        hud.pill(7f, 396f + edge, 256f, 42f, hud.panel, 9f)
        hud.pill(14f, 404f + edge, 3f, 26f, hud.mint, 1.5f)
        hud.pill(8f, low + 2f, 254f, 35f, hud.panel, 9f)
        shapes.end()
        batch.begin()
        for ((txt, box) in pillLabels) hud.label(txt, box.first, box.second, box.third, Color.WHITE, 8.8f)
        l.building?.let { b ->
            val ab = AiBosses.of(l.id)
            if (ab != null) {
                val dx = xx(b.door.x, b.door.y)
                val dy = yy(b.door.x, b.door.y)
                if (dx in -36f..306f && dy in (low - 10f)..(top - 32f)) {
                    val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
                    BossBoardOverlay.drawSignage(
                        batch, hud, l.id, ab.company, ab.companyCapUsd, I18n.lang.code,
                        (dx - 66f).coerceIn(4f, VW - 136f), dy + 24f, 132f, 23.4f,
                        ::optionalWorldTex, tr
                    )
                }
            }
        }
        hud.label(t("region.${l.id}"), 43f, 465f + edge, 72f, Color.WHITE, 13f, Align.left)
        hud.label("Lv$teamLv  ·  $" + bill(), 118f, 465f + edge, 72f, hud.amber, 10f, Align.right)
        hud.label(t("era.${era()}"), 23f, 427f + edge, 149f, hud.mint, 9f, Align.left)
        hud.label(questTitle(), 23f, 410f + edge, 149f, Color.WHITE, 11.5f, Align.left)
        val hint = when {
            path.isNotEmpty() -> t("guide.walk")
            message.isBlank() || message == t("guide.walk") || message == t("msg.mapHint", playerName) -> t("nav.walk")
            else -> message
        }
        hud.paragraph(hint, 17f, low + 33f, 236f, 28f, 10.5f)
        batch.end()
        if (!weatherVis.indoorSheltered) {
            weatherOverlay.drawHudBadge(
                shapes, batch, hud, weatherVis,
                t("weather.hud", t(weatherVis.phaseI18nKey), t(weatherVis.weatherI18nKey)),
                10f, 336f + edge, 88f, 18f
            )
        }
        val utilTags = buildList {
            if (l.id in world.surveyedMaps) add("测绘:${activeSpawns.size}")
            if (l.id in world.activatedPortals) add("传送台")
            if (world.detectorSteps > 0) add("探测:${activeSpawns.size}/${world.detectorSteps}")
            if (world.isolatorSteps > 0) add("隔离:${world.isolatorSteps}")
            if (world.routeSteps > 0 && world.routeTarget.isNotBlank()) add("路线:${t("region.${world.routeTarget}").take(2)}/${world.routeSteps}")
        }
        if (utilTags.isNotEmpty()) {
            val tagText = utilTags.joinToString(" · ")
            val tagW = min(158f, max(54f, tagText.length * 7.2f + 10f))
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            hud.pill(10f, 314f + edge, tagW, 16f, hud.panel, 5f)
            shapes.end()
            batch.begin()
            hud.label(tagText, 14f, 322f + edge, tagW - 8f, hud.mint, 8.2f, Align.left)
            batch.end()
        }
    }

    /** 一个区域的背景图，按比例裁中间铺满 (x, y, w, h)；没有图就不画 */
    private fun drawBg(region: String, x: Float, y: Float, w: Float, h: Float): Boolean {
        val fallbackKey = WorldTree.node(region)?.art?.legacyBg?.substringAfterLast('/')?.substringBeforeLast('.')
        val tex = bgs[region] ?: fallbackKey?.let { bgs[it] } ?: bgs["plaza"] ?: return false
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
        val (region, _) = questLocation(q)
        val bldKey = if (region == WorldTree.PLAZA) "assoc" else region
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
        hud.label(I18n.opt("bld.$bldKey") ?: t("region.$region"),SX+13f,SY+106f,SW-25f,Color.WHITE,20f,Align.left)
        hud.paragraph(I18n.opt("place.$bldKey") ?: t("region.$region.hint"),SX+14f,SY+87f,SW-26f,30f,10f)
        batch.end()
        drawDialog(t("q.label") + "  " + questTitle())
    }

    /** Fixed dialogue uses the HUD font. Keep the full font for custom trainer names. */
    private fun drawTalk(who: String, art: String?, text: String,
                         banner: ResultBanner.Kind? = null, bannerName: String? = null) {
        if (banner != null) {
            resultBanner.draw(
                kind = banner,
                title = t(banner.titleKey),
                nameplateText = bannerName ?: art?.let { id -> if (cards.containsKey(id)) cardName(id) else who },
                elapsed = talkT,
                soft = soft,
                motion = motion,
                vw = VW,
                vh = VH,
                topPad = topPad,
                batch = batch,
                shapes = shapes,
                hud = hud,
                drawBodyText = { x, top, w, h ->
                    if (playerName.isNotBlank() && text.contains(playerName)) {
                        font.color = Color.WHITE
                        font.draw(batch, text, x, top, w, Align.left, true)
                    } else {
                        hud.paragraph(text, x, top, w, h, 11.5f)
                    }
                },
                drawPortrait = { cx, bottomY, h, maxW ->
                    val key = if (art == "qwen") "qianwen" else art
                    if (key != null && banner == ResultBanner.Kind.RECRUIT && key in market.profiles) {
                        book.paint(book.portrait(key), cx, bottomY, h, maxW)
                    } else if (key != null) {
                        display(key, cx, bottomY, h, maxW)
                    }
                },
                hasCoinReward = false,
                teamLeveledUp = false
            )
            return
        }
        batch.begin()
        drawBg(world.currentMapId,0f,185f,VW,263f+topPad)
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

    private fun quoteLine(q: Market.Quote): String = when {
        q.local -> t("local")
        q.input == 0 -> "1 × $" + Market.money(q.fee)
        else -> "${q.input} → ${q.output}   $" + Market.money(q.fee)
    }

    private fun openPreview() {
        heldDir = null
        savedEffort = market.effort
        preview = true
        val id = previewIds[previewIndex]
        previewSkill = cards.getValue(id).skills.lastIndex
        preloadActorAudio(id, previewRank)
        playPreview()
        rebuildButtons()
    }

    private fun previewButtons() {
        val def = cards.getValue(previewIds[previewIndex])
        fun select(delta: Int) {
            previewIndex = (previewIndex + delta).mod(previewIds.size)
            val id = previewIds[previewIndex]
            previewSkill = cards.getValue(id).skills.lastIndex
            preloadActorAudio(id, previewRank)
        }
        fun button(x: Float, y: Float, w: Float, label: String, selected: Boolean = false, action: () -> Unit) {
            buttons.add(Btn(Rectangle(x, y, w, 30f), label, if (selected) 2 else 0) {
                action()
                if (preview) playPreview() else {
                    battleAudio.stop()
                    cast = null
                }
                rebuildButtons()
            })
        }
        button(16f, 138f, 42f, "◀") { select(-1) }
        button(212f, 138f, 42f, "▶") { select(1) }
        button(62f, 138f, 146f, name(def) + "  T+") {
            previewRank = (previewRank + 1) % Market.gates.size
            preloadActorAudio(def.id, previewRank)
        }
        def.skills.forEachIndexed { i, sk ->
            button(16f + 122f * (i % 2), 106f - 32f * (i / 2), 116f, skillName(def, sk), i == previewSkill) { previewSkill = i }
        }
        button(138f,42f,116f,"T$previewRank · "+technique(def,previewRank).name,previewSkill==def.skills.size) {
            previewSkill = def.skills.size
        }
        button(16f, 9f, 78f, "T$previewRank ↓") {
            previewRank = (previewRank - 1).mod(Market.gates.size)
            preloadActorAudio(def.id, previewRank)
        }
        button(98f, 9f, 78f, t("effort.${market.effort}")) { market.effort = (market.effort + 1) % 4 }
        button(180f, 9f, 74f, t("btn.back")) { preview = false; market.effort = savedEffort }
    }

    private fun previewQuote(): Market.Quote {
        val id = previewIds[previewIndex]
        return market.quote(id, previewMove(cards.getValue(id)).id, previewRank, optimize = "ollama" in supports())
    }

    private fun playPreview() {
        val id = previewIds[previewIndex]
        val q = previewQuote()
        val sk = previewMove(cards.getValue(id))
        val sheet = SkillSheet.from(id, sk, q, market.effort)
        cast = SkillFx(q.move, market.profiles.getValue(id).color, false, sheet.shownDamage, {},
            {}, if (sk.id == "signature") id else null, id, sk.id, q.tier)
    }

    // Render the aura beneath the character. It never washes out a face or a health bar.
    /** Flow behind the actor. The tighter silhouette light is drawn from the actual atlas frame. */
    private fun aura(x:Float,y:Float,h:Float,tone:Color,level:Int,phase:Float,charge:Float) {
        val gl=Gdx.gl
        gl.glEnable(GL20.GL_BLEND)
        gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val k=if(soft) .74f else 1f
        val hot=if(level==3) hud.amber else tone
        val power=k*(.35f+.2f*level+.22f*charge)
        fun ink(c:Color,a:Float)=shapes.setColor(c.r,c.g,c.b,power*a)
        for(i in 0..7) {
            val w=h*(.63f-i*.045f)
            ink(hot,.12f)
            shapes.ellipse(x-w/2,y-w*.068f,w,w*.16f,48)
        }
        if(level>0) {
            val height=h*(.29f+.275f*level)
            for(side in listOf(-1f,1f)) for(i in 0 until 2+level) {
                val phi=phase+side*1.7f+i*1.3f
                val length=height*(.98f-.088f*i+.045f*sin(phi))
                fun px(t:Float)=x+side*h*(.103f+.044f*i+(.153f+.025f*sin(phi+t*6))*sin(t*3.14159f)+t*.033f)
                for(j in 0 until 14) {
                    val t=j/14f
                    val u=t+1f/14
                    val a=px(t)
                    val b=px(u)
                    val v=y+t*length
                    val w=y+u*length
                    val glow=.27f+.73f*sin(.12f+t*2.96f)
                    ink(hot,(.08f+.036f*level)*glow)
                    shapes.rectLine(a,v,b,w,7f*(1-t)+.6f)
                    ink(if(i%2==0) tone else hot,(.24f+.145f*level)*glow)
                    shapes.rectLine(a,v,b,w,(1.45f+.28f*level)*(1f-t)+.24f)
                }
            }
            for(i in 0 until level*8) {
                val t=(phase*.24f+i*.38197f)%1f
                val a=x+(if(i%2==0) -1 else 1)*h*(.22f+.085f*sin(phase+i*4f))
                val b=y+height*t
                ink(if(i%3==0)tone else hot,.84f*sin(t*3.14159f))
                shapes.rectLine(a,b,a+.46f,b+2+i%5,.75f)
            }
        }
        shapes.end()
        gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    private fun performer(id:String,enemy:Boolean) {
        val fx=cast
        val artId = if (enemy) foeDisplayId.ifBlank { id } else id
        val bossForm=book.boss(artId)
        val x=(if(enemy)196f else 74f)+(if(motion) fx?.offset(enemy,soft) ?: 0f else 0f)
        val y=if(preview)258f else if(enemy)284f else 220f
        val h=if(preview)120f else if(enemy)124f else 145f+min(topPad*.41f,13f)
        val attack=motion && fx!=null && fx.enemy==enemy
        val t=fx?.time ?: 0f
        val hurt=motion && !attack && fx!=null && fx.damage>0 && fx.recoil in .001f.. .86f
        val frame = if (attack) CastPose.at(t) else CastPose.READY
        val pose = when {
            hurt -> if (bossForm) 2 else 3
            bossForm -> if (attack && t in .14f.. .78f) 1 else 0
            else -> frame.key
        }
        val tone=market.profiles[artId]?.color ?: market.profiles[id]?.color ?: hud.amber
        val phase=animT*(if(soft)1.7f else 2.6f)
        val power=if(attack) sin(t*3.14159f) else 0f
        val level=if(enemy) -1 else market.effort
        if(!enemy) aura(x,y,h,tone,level,phase,power)
        val castMotion = if (attack && fx != null) staging.cast(artId, fx.skill)?.motion else null
        if (attack) spells.charge(x,y,h,if (preview) market.effort else castEffort,t,soft, castMotion)
        if (enemy && activeCapitalUsed && capitalAlertT > 0f && !preview) {
            spells.drawAwaken(x, y, h, animT, soft, activeBossNodeId ?: boss?.id, motion)
        }
        if (attack && castMotion == Staging.Motion.dash && t in 0.14f..0.28f && (animT * 18f).toInt() % 3 == 0) {
            spells.pool.emitDashDust(x, y, if (enemy) -1f else 1f, soft)
        }
        batch.begin()
        val sample = if (artId == "kimi" && attack) book.kimiTransition(frame) else null
        val r = sample ?: book.action(artId,pose)
        val flip=if(bossForm) false else if(pose==0) artId=="kimi" && !enemy else enemy
        val flash = ((if (enemy) foeFlashT else allyFlashT) / 0.14f).coerceIn(0f, 1f)
        book.paint(r,x,y,h,if(enemy)122f else 137f,flip,
            level,tone,phase,(if(soft).8f else 1f)*(1f+.18f*power),
            if (sample != null || hurt) CastPose.READY else frame, flash = flash)
        batch.end()
    }

    private fun drawCast() {
        val fx = cast
        val readings = if (preview) emptyList() else feedback.readings
        if (!spells.bossShow.shouldDraw(fx != null, readings.isNotEmpty(), spells.pool.activeCount)) return
        spells.draw(fx,soft,preview,readings,if (preview) market.effort else castEffort, if (preview) null else activeBossNodeId ?: boss?.id)
        batch.begin()
        if (preview && fx!=null && fx.hit>0f && fx.damage>0) {
            hud.label("-${fx.damage}",139f,366f+fx.hit*8f,42f,hud.amber,13f)
        } else if (!preview) feedback.draw(hud,soft)
        batch.end()
    }

    private fun renderPreview() {
        val id = previewIds[previewIndex]
        val q = previewQuote()
        val def = cards.getValue(id)
        batch.begin()
        batch.setColor(.47f,.52f,.64f,1f)
        drawBg("plaza",0f,203f,VW,208f)
        batch.color=Color.WHITE
        batch.end()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        val accent = market.profiles.getValue(id).color
        hud.plate(18f,207f,234f,45f,hud.line,hud.panel)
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
        spells.drawParticles(cast,soft,true)
        performer(id,false)
        batch.begin()
        hud.label(q.model, SX, 401f, SW, hud.amber, 12f)
        hud.label(if (q.local) "T$previewRank · " + t("support.$id") else "T$previewRank · $" + Market.gates[previewRank], SX, 385f, SW, hud.muted)
        hud.label(skillName(def, previewMove(def)), 24f, 240f, 105f, accent, 11f, Align.left)
        hud.label(t("fx." + q.move.effect),131f,240f,115f,Color.WHITE,10f,Align.right)
        hud.label(quoteLine(q),24f,220f,222f,hud.muted,10f)
        hud.label(t("power", SkillSheet.from(id, previewMove(def), q, market.effort).shownDamage), 136f, 279f, 114f, hud.amber, 12f)
        batch.end()
        drawCast()
    }

    private fun renderBattle() {
        val me=party.getOrNull(activeIdx) ?: return
        val target=foe ?: return
        val id=me.def.id
        val inIntro=introT>0f
        val enemy=target.def.id
        val artEnemy=foeDisplayId.ifBlank { enemy }
        val sky=topPad
        if (motion && shakeT > 0f && shakeMaxT > 0f) {
            val decay = (shakeT / shakeMaxT).coerceIn(0f, 1f)
            val mag = shakeAmp * decay
            cam.position.set(VW * .5f + sin(animT * 78f) * mag, VH * .5f + cos(animT * 61f) * mag * 0.7f, 0f)
            cam.update()
            shapes.projectionMatrix = cam.combined
            batch.projectionMatrix = cam.combined
        }
        studioLights()
        batch.begin()
        drawBg(battleRegion,0f,182f,VW,298f+pad)
        batch.end()
        weatherOverlay.drawAtmosphere(batch, shapes, currentWeatherVisuals(isBattleSheltered()), 0f, 182f, VW, 298f + pad, motion, soft)
        spells.drawParticles(cast,soft,false,activeBossNodeId ?: boss?.id)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA,GL20.GL_ONE_MINUS_SRC_ALPHA)
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shade(355f,125f+pad,true)
        shade(182f,87f,false)
        for(i in 0..3) {
            shapes.setColor(.043f,.066f,.153f,.22f)
            shapes.ellipse(144f+i*4,276f+i,104f-i*8,18f-2*i,52)
            shapes.ellipse(10f+i*5,212f+i,128f-i*10,19f-2*i,52)
        }
        Wild.byId[artEnemy]?.let {
            val bx = 196f + (cast?.offset(true) ?: 0f)
            if (foeElite) {
                shapes.setColor(0.95f, 0.25f, 0.35f, 0.34f + 0.14f * sin(animT * 5f))
                shapes.circle(bx, 336f, 52f, 40)
            }
            Wild.draw(shapes, it, bx, 305f, if (foeElite) 48f else 39f, animT)
            if (foeFlashT > 0f) {
                shapes.setColor(1f, 1f, 1f, (foeFlashT * 3.8f).coerceIn(0f, 0.72f))
                shapes.circle(bx, 336f, if (foeElite) 42f else 34f, 36)
            }
        }
        shapes.end()
        if (Wild.byId[artEnemy] == null) performer(enemy, true)
        if(!inIntro) performer(id,false)
        else {
            batch.begin()
            display(id,74f-max(0f,.4f-introT)*105f,222f,134f,118f)
            batch.end()
        }
        if (cam.position.x != VW * .5f || cam.position.y != VH * .5f) {
            cam.position.set(VW * .5f, VH * .5f, 0f)
            cam.update()
            shapes.projectionMatrix = cam.combined
            batch.projectionMatrix = cam.combined
        }
        val top=374f+sky*.62f
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        hud.pill(9f,top,124f,35f,hud.panel,9f)
        hud.bar(18f,top+6f,106f,target.hp.toFloat()/target.hpMax,foeTrail,hud.coral)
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
        if (boss != null || activeBossNodeId != null || sk.id == "ult") {
            val hp = (target.hp.toFloat()/target.hpMax).coerceIn(0f,1f)
            if (hp > 0f) worldUi("hp-fill",18f,top+6f,106f*hp,5f)
            worldUi("hp-frame",9f,top,124f,35f)
        }
        if (sk.id == "ult") worldUi("warning",10f,414f+sky,250f,26f)
        val risk=when {
            me.status=="ban" -> t("combat.ban")
            shield -> t("combat.guard")
            else -> incoming(sk)
        }
        hud.label(t("region.$battleRegion"),44f,464f+sky,146f,Color.WHITE,14f)
        hud.label(t("combat.intent",turn+1,skillName(target.def,sk),risk),15f,427f+sky,240f,
            if(dangerous() || shield) hud.amber else hud.mint,11f)
        if(book.boss(artEnemy)) {
            val r=book.portrait(artEnemy)
            val tex=r.texture
            val edge=min(tex.width,(tex.height*.21f).toInt())
            batch.draw(tex,15f,top+13f,21f,21f,(tex.width-edge)/2,0,edge,edge,false,false)
        }
        hud.label(foeTitleOverride ?: name(target),if(book.boss(artEnemy))38f else 18f,top+23,if(book.boss(artEnemy))56f else 76f,Color.WHITE,12f,Align.left)
        hud.label("Lv${target.lv}",95f,top+23,29f,hud.coral,10f,Align.right)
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
        activeBossNodeId?.let { bNode ->
            if (AiBosses.of(bNode) != null) {
                val tr: (String, Array<out Any>) -> String = { k, a -> I18n.t(k, *a) }
                BossBoardOverlay.drawBattleBossMoney(
                    shapes, batch, hud, bNode, target.hp, target.hpMax,
                    activeCapitalUsed, capitalAlertT, top, sky, I18n.lang.code, tr
                )
            }
        }
        val shownBossMech = activeBossMech ?: boss?.mech
        if (shownBossMech != null || activeCapitalUsed) {
            bossStatusIcons.draw(
                shapes = shapes,
                batch = batch,
                hud = hud,
                bossMech = shownBossMech,
                capitalAwakened = activeCapitalUsed,
                barTopY = top,
                flashMech = mechFlashId,
                flashT = mechFlashT,
                tipMech = statusTipMech,
                tipT = statusTipT,
                tipText = statusTipMech?.let(::bossMechTooltip),
                motion = motion
            )
        }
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
        val animeScene = worldView != null ||
            (scene == "MAP" && !preview && !storyBusy() && bagShopMode == null &&
                (world.inInterior || bossHallNodeId != null || activeDungeonId != null))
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
                b.style == 1 -> if (animeScene) Color.valueOf("A6EEFF") else hud.mint
                else -> if (animeScene) Color.valueOf("FF9AD5") else hud.line
            }
            val fill = when {
                locked -> hud.deep
                b.style == 2 -> hud.amber
                b.style == 1 -> if (animeScene) Color.valueOf("2F7BD9") else hud.raised
                else -> if (animeScene) Color.valueOf("5142A0") else hud.panel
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
        battleAudio.stop()
        heldDir = null
        path.clear()
        if (settings) saveMix()
        dragPointer = -1
        if (scene != "CREATE") saveProgress()
        resultBanner.clearTeamLevelUp()
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width,height,false)
        cam.position.set(VW*.5f,VH*.5f,0f)
        cam.update()
        pad=((cam.viewportHeight-VH)*.5f).coerceAtLeast(0f)
        if(::hud.isInitialized) rebuildButtons()
    }

    override fun dispose() {
        worldMap.dispose()
        weatherOverlay.dispose()
        bossStatusIcons.dispose()
        com.aitrainer.game.world.BagShopOverlay.disposeIcons()
        book.dispose()
        resultBanner.dispose()
        spells.dispose()
        batch.dispose()
        shapes.dispose()
        font.dispose()
        fontBig.dispose()
        hud.dispose()
        fontGen.dispose()
        rivalAvatar?.dispose()


        bgs.values.forEach { it.dispose() }
        worldTextures.values.filterNotNull().forEach { it.dispose() }
        worldTextures.clear()
        playerFront?.dispose()
        playerBack?.dispose()
        battleAudio.dispose()
        cues.values.forEach { it.dispose() }
        theme?.dispose()
    }
}
