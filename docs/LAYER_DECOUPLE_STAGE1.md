# 第一阶段：依赖关系梳理与分层解耦交付文档

基线：`main` `d7ff390`（前四步已随 PR #97 合入 `main` `9b48e633`）。本阶段在不改变既有玩法规则、战斗数值、存档格式、AI 导演权限、包名与正式签名的前提下，完成全仓依赖审计、纯领域模块拆离与编译/单测级防倒灌门禁。

## 分层架构依赖图（第一阶段完成后）

```mermaid
flowchart TD
    P[1. 平台壳层 android/\nAndroidLauncher · AndroidPlatform · AndroidCredentialStore]
    G[7. 画面与输入编排层\nAiTrainerGame.kt]
    R[6. 渲染/特效/UI 组件层\nWorldMapRenderer · WeatherOverlay · WildRenderer\nSpellStage · BossShowController · ResultBanner · Hud · ArtBook]
    B[2. 战斗核心层 battle/\nBattleEngine · BattleState · BattleResult\nBattleBridge · BattleSetup · BattleBilling · MoveKit · SkillSheet · WeatherBattle]
    D[3. AI 导演核心层 director/\nDirectorRuntime · DirectorEngine · DirectorRegistry\nDirectorStory · DirectorAdapters · DirectorUiState · DirectorLogs · ApiClient · WebFetcher]
    W[4. 世界/经济/剧情纯领域层\nStory · Campaign · WildRules · Support · UnitStats · PartyRoster\nWorldTree · WorldState · MapNavigation · MapStepResolver · AiBosses · BossTuning · Dungeons · Economy · Items]
    S[5. 存档与进度恢复层\nProgressCodec · ProgressStore · ProgressRestorer · SaveFile · GdxProgressBag]

    P --> G
    G --> R
    G --> B
    G --> D
    G --> W
    G --> S
    R --> W
    B --> W
    B --> D
    D --> W
    D --> B
    S --> W
```

> 架构红线（由 `LayerArchitectureTest` 自动守卫）：`battle/`、`director/`、`world/` 14 个核心文件以及根包 13 个核心纯领域文件，严禁反向依赖 `AiTrainerGame` 或 `com.badlogic.gdx` 图形/音频/运行时。

## 分步重构清单

### 第一步至第四步（PR #97，已合入 main `9b48e633`）
1. `Skill`、`CardDef`、`Mon` 迁至 `Cards.kt`，战斗包不再引用画面类（`BattleDecouplingTest` 锁死）。
2. 队伍字符串与刷怪冷却编解码迁至 `ProgressCodec.kt`（保留旧格式）。
3. 出场单位与战斗快照互转迁至 `BattleBridge.kt`。
4. 手机进度键名、默认值与读写接口迁至 `ProgressStore.kt` / `GdxProgressBag.kt`。

### 第五步（PR #98 提交 1–2：野怪与辅助领域纯化 + 架构门禁）
- 新增纯 Kotlin `WildRules.kt`（`Spec`、`all`、`byId`、`FieldState`），将矢量绘制迁至 `WildRenderer.kt`；`Wild.kt` 保留兼容门面。
- `Campaign.kt` 改读 `WildRules.all`，切断纯规则层对图形门面 `Wild` 的依赖。
- 将纯 Kotlin 辅助被动规则 `Support` 从 `Market.kt` 拆离为独立 `Support.kt`。
- 新增 `WildRulesTest.kt` 与 `LayerArchitectureTest.kt`。

### 第六步（PR #98 提交 3：主文件全量审计 + 寻路与单位数值抽离 + 导演目录纯化）
- 新增纯 Kotlin `world/MapNavigation.kt`（`questLocation`、`stepSpawnCooldowns`、`zoneAnchor`、`zoneBeastId`、`nextMapToward`、`layoutRoute`）。
- 新增纯 Kotlin `UnitStats.kt`（剧情版每级 +6% 数值公式 `buildUnit` / `resolveUnit`）。
- `director/DirectorEnemyCatalog.kt` 改读 `WildRules`，彻底解除对图形门面 `Wild` 的依赖。
- 新增 `MapNavigationTest.kt`，并在 `LayerArchitectureTest.kt` 锁定上述新模块。

### 第七步（PR #98 提交 4–5：导演数值缩放、战斗准备、存档恢复与导演设置状态机拆离）
- 在 `UnitStats.kt` 新增 `applyEnemyDirectorScaling`，将敌方导演血量/攻击/防御倍率缩放从 `AiTrainerGame.startStoryFight` 抽离；同步更新 `DirectorRegistry.kt` 三条 `sourceRef`，根治导演包对 `AiTrainerGame` 的真实耦合。
- 新增纯 Kotlin `battle/BattleSetup.kt`，将野怪强度等级、敌方/Boss/导演战斗参数组装、开战前与战后队伍恢复、大招预警回合判定及属性克制倍率从 `AiTrainerGame.kt` 抽离。
- 新增纯 Kotlin `ProgressRestorer.kt`，将手机进度与 `.md` 存档的队伍重建、旧档兼容、去重、血量裁剪与世界坐标校验从 `AiTrainerGame.kt` 抽离。
- 新增纯 Kotlin `director/DirectorUiState.kt`，将导演启用开关、明文 HTTP 二次确认流、修改地址撤销同意、预算档位切换与 10 分钟自动运行冷却状态机从 `AiTrainerGame.kt` 抽离。
- 新增 `Stage1DecouplingTest.kt`，并将 `ProgressRestorer.kt`、`BattleSetup.kt`、`DirectorUiState.kt` 全部纳入 `LayerArchitectureTest` 纯领域门禁。

### 第八步（PR #98 提交 8：战斗扣费/反馈、地图落点判定与队伍编组规则拆离）
- 新增纯 Kotlin `battle/BattleBilling.kt`，将预算余量、纳美元累计扣费、营地回血结算、Boss 胜利退款、大活发起校验、受击顿帧/闪白/震屏档位、敌方默认特效键与意图提示键从 `AiTrainerGame.kt` 抽离。
- 新增纯 Kotlin `world/MapStepResolver.kt`，将 32 张地图移动后的 NPC 碰撞筛选、刷怪区命中检测、到达事件优先级决策树（传送门 > 主线目标 > 副本门 > 建筑门 > 榜单 > 营地 > 野怪）与退格安全校验从 `AiTrainerGame.kt` 抽离。
- 新增纯 Kotlin `PartyRoster.kt`，将开局选队、主线升级重建、伙伴招募入队/候补、队伍换人/上阵/移出与存活索引选择规则从 `AiTrainerGame.kt` 抽离。
- 新增 `Stage1Batch2DecouplingTest.kt`，并将 `BattleBilling.kt`、`MapStepResolver.kt`、`PartyRoster.kt` 纳入 `LayerArchitectureTest` 纯领域门禁。

## 七层依赖与风险对照表

| 层级 | 核心模块 | 当前状态与边界 |
| --- | --- | --- |
| 1. 平台壳层（`android/`） | `AndroidLauncher`, `AndroidPlatform`, `OpeningActivity`, `ErrorLog`, `AndroidCredentialStore` | 通过 `GamePlatform` / `DirectorHost` 与核心隔离，无反向侵入。 |
| 2. 战斗核心（`battle/`） | `BattleEngine`, `BattleState`, `BattleResult`, `BattleBridge`, `BattleSetup`, `BattleBilling`, `MoveKit`, `SkillSheet`, `WeatherBattle` | **已纯净**（架构门禁锁死，仅 `MoveKit.kt` 允许非图形 `JsonValue`）。 |
| 3. AI 导演核心（`director/`） | `DirectorRuntime`, `DirectorEngine`, `DirectorRegistry`, `DirectorStory`, `DirectorAdapters`, `DirectorUiState`, `DirectorEnemyCatalog`, `DirectorLogs`, `DirectorPersistence`, `DirectorOrchestrator`, `DirectorTransports`, `ApiClient`, `WebFetcher` | **已纯净**（架构门禁锁死，零 `AiTrainerGame` 与 libGDX 依赖，完全保留敌方不削弱与玩家数据零写入铁律）。 |
| 4. 世界/经济/剧情领域 | `Story`, `Campaign`, `WildRules`, `Support`, `UnitStats`, `PartyRoster`, `WorldTree`, `WorldState`, `MapNavigation`, `MapStepResolver`, `AiBosses`, `BossGates`, `BossKits`, `BossTuning`, `Dungeons`, `Economy`, `Items`, `MapLayout`, `MapLayouts`, `ReplayRules` | **已纯净**（架构门禁锁死）；`Weather.kt` / `SaveFile.kt` / `I18n.kt` 仅借用非图形 `JsonReader`；`Market.kt` 颜色字段留待后续按需拆出。 |
| 5. 存档与进度适配 | `ProgressCodec`, `ProgressStore`, `ProgressRestorer`, `GdxProgressBag`, `SaveFile` | 键名、编解码、重建与旧档兼容已全部脱离 `AiTrainerGame`。 |
| 6. 渲染/特效/UI 组件 | `WorldMapRenderer`, `WeatherOverlay`, `BagShopUi`, `BossBoardUi`, `BossStatusIcons`, `NightLights`, `WildRenderer`, `SpellStage`, `BossShowController`, `ResultBanner`, `VfxAtlas`, `EnergyArt`, `ArtBook`, `Hud`, `BattleRig`, `BattleAudio` | 仅消费纯领域只读状态与坐标，与战斗/导演规则隔离。 |
| 7. 画面编排壳层 | `AiTrainerGame.kt` | 收敛为 libGDX 生命周期、画面绘制调用、按钮布局与剧本演出调度壳层；后续第二/三/四阶段可围绕清晰接口边界安全推进，无需推倒重来。 |

## 面向后续三阶段的锁定接口边界

- **给第二阶段（HD-2D 竖屏高清画质升级）**：渲染层只读 `WorldTree`、`MapLayouts`、`MapNavigation`、`WorldState`、`Weather`、`WildRules`、`Story` 输出的纯坐标与状态，不反向修改经济、战斗或存档格式；遇敌/副本仍切回独立立绘战斗场景。
- **给第三阶段（已有美术接入与补缺）**：资源索引与演出只走 `ArtBook`、`VfxAtlas`、`EnergyArt`、`EnergyMappings`、`SpellStage`、`BossShowController`、`ResultBanner`、`WildRenderer`，不侵入 `battle/` 与 `director/`。
- **给第四阶段（后端缺口补齐与联调）**：前后端状态同步以 `WorldState`、`Economy`、`Items`、`Dungeons`、`DirectorRuntime`、`ProgressStore`、`ProgressRestorer`、`SaveFile` 为契约，严格遵守敌方不削弱与玩家数据零写入铁律。
