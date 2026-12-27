# 第一阶段：依赖与本步解耦

基线：`main` `d7ff390`（前四步已随 PR #97 合入 `main` `9b48e633`）。本阶段按小步把领域规则与画面类解耦，不改战斗数值、存档键、导演权限、包名、签名或地图规则。

## 现状

- 画面、输入、存档、剧情推进和战斗演出集中在 `AiTrainerGame`（约 5900 行，261,698 字节）。
- 战斗结算已经在 `battle/BattleEngine`，`Skill`、`CardDef`、`Mon` 已迁到 `Cards.kt`，战斗包不再引用画面类。
- 存档文件格式在 `SaveFile`。手机进度键名、默认值和读写接口已迁到 `ProgressStore` / `GdxProgressBag`。
- 导演权限、双日志和模型调用在 `director/`，通过 `DirectorHost` 接口与平台层隔离，零 libGDX 依赖。

## 已完成步骤（PR #97，已合入 main `9b48e633`）

### 第一步
`Skill`、`CardDef`、`Mon` 移到 `Cards.kt`。战斗包不再引用 `AiTrainerGame`。`BattleDecouplingTest` 锁住这一点。

### 第二步
队伍字符串 `id:等级:体力` 和刷怪冷却字符串从 `AiTrainerGame` 移到 `ProgressCodec`。存档键名、缺省值和旧档兼容规则不变。

### 第三步
出场单位和战斗快照的互转移到 `BattleBridge`。扣费、演出、胜负仍由原来的战斗流程处理。

### 第四步
手机进度的键名、缺省值和读写移到 `ProgressStore`。范围裁剪、队伍重建和坐标校正仍由原来的读取流程处理。

## 第五步（Gemini 接力：野怪领域与绘制拆离 + 分层架构门禁）

- 新增纯 Kotlin 领域模块 `WildRules.kt`（`Spec`、`all`、`byId`、`FieldState`），剥离 `com.badlogic.gdx.graphics.Color` 与 `ShapeRenderer` 依赖。
- 新增 `WildRenderer.kt` 承接野怪矢量绘制；`Wild.kt` 保留原有对外签名作为兼容门面，确保 `AiTrainerGame` 与所有既有测试零改动兼容。
- `Campaign.kt` 改读 `WildRules.all`，切断纯寻路/主线规则对图形门面 `Wild` 的依赖。
- 将纯 Kotlin 的辅助角色被动规则 `Support` 从 `Market.kt` 拆出到独立文件 `Support.kt`，与 `Market` 的 `JsonReader`/`Color` 解析隔离。
- 新增 `WildRulesTest.kt` 与 `LayerArchitectureTest.kt`，把 `director/`、`battle/`（仅允许 `MoveKit.kt` 使用非图形 `JsonValue`）、`world/` 12 个纯领域文件及根包 10 个纯领域文件纳入编译/单测级防倒灌门禁。

## 七层依赖图与耦合风险矩阵

| 层级 | 现有模块 | 当前依赖方向与风险 |
| --- | --- | --- |
| 1. 平台壳层（`android/`） | `AndroidLauncher`, `AndroidPlatform`, `OpeningActivity`, `ErrorLog`, `AndroidCredentialStore` | 实现 `GamePlatform` / `DirectorHost`，边界清晰。 |
| 2. 战斗核心（`battle/`） | `BattleEngine`, `BattleState`, `BattleResult`, `BattleBridge`, `MoveKit`, `SkillSheet`, `WeatherBattle` | **已纯净**：纯 Kotlin，无 `AiTrainerGame`、无 libGDX（门禁锁死）。 |
| 3. AI 导演核心（`director/`） | `DirectorRuntime`, `DirectorEngine`, `DirectorRegistry`, `DirectorStory`, `DirectorAdapters`, `DirectorLogs`, `DirectorPersistence`, `DirectorOrchestrator`, `DirectorTransports`, `ApiClient`, `WebFetcher` | **已纯净**：纯 Kotlin + `DirectorHost` 接口，无 libGDX（门禁锁死）。 |
| 4. 世界/经济/剧情领域 | `Story`, `Campaign`, `WildRules`, `WorldTree`, `WorldState`, `AiBosses`, `BossGates`, `BossKits`, `BossTuning`, `Dungeons`, `Economy`, `Items`, `MapLayout`, `MapLayouts`, `ReplayRules` | **已纯净**（门禁锁死）；`Weather.kt` / `SaveFile.kt` / `I18n.kt` 仍借用 `libGDX JsonReader`（非图形类，低风险）；`Market.kt` 的 `Profile` 仍含 `gdx.graphics.Color`（后续拆出颜色表即可纯化）。 |
| 5. 存档与进度适配 | `ProgressCodec`, `ProgressStore`, `GdxProgressBag`, `SaveFile` | 键值与格式已独立；范围裁剪与队伍重建仍在 `AiTrainerGame`。 |
| 6. 渲染/特效/UI 组件 | `WorldMapRenderer`, `WeatherOverlay`, `BagShopUi`, `BossBoardUi`, `BossStatusIcons`, `NightLights`, `WildRenderer`, `SpellStage`, `BossShowController`, `ResultBanner`, `VfxAtlas`, `EnergyArt`, `ArtBook`, `Hud`, `BattleRig`, `BattleAudio` | 与纯领域类同处于根包及 `world/`，后续可按子包进一步归类，接口已与领域状态解耦。 |
| 7. 巨型画面聚合类 | `AiTrainerGame.kt`（261,698 字节，~5900 行） | **高耦合热点**：仍聚集战斗演出/扣费/胜负编排、地图行走与遇敌触发、剧情节点推进、导演设置页与输入分发。 |

## 面向后续三阶段的锁定接口边界

- **给第二阶段（HD-2D 竖屏高清画质升级）**：渲染层只读 `WorldTree`、`MapLayouts`、`WorldState`、`Weather`、`WildRules`、`Story` 输出的纯坐标与状态，不得反向修改经济、战斗或存档格式；进入遇敌/副本仍切回独立立绘战斗场景。
- **给第三阶段（已有美术接入与补缺）**：资源索引与演出只走 `ArtBook`、`VfxAtlas`、`EnergyArt`、`EnergyMappings`、`SpellStage`、`BossShowController`、`ResultBanner`、`WildRenderer`，不侵入 `battle/` 与 `director/`。
- **给第四阶段（后端缺口补齐与联调）**：前后端状态同步以 `WorldState`、`Economy`、`Items`、`Dungeons`、`DirectorRuntime`、`ProgressStore`、`SaveFile` 为契约，遵守敌方不削弱与玩家数据零写入铁律。

## 第六步（Gemini 接力：AiTrainerGame.kt 全量审计 + 寻路/单位数值抽离 + 导演目录解耦）

- 已通过总线分段读取完成 `AiTrainerGame.kt` 全量 5,866 行依赖审计，并采用 `patch + base_sha` 完成小步安全拆离：
  - 新增纯 Kotlin 模块 `world/MapNavigation.kt`，承接主线目标映射 `questLocation`、刷怪冷却递减 `stepSpawnCooldowns`、刷怪区锚点 `zoneAnchor`、野怪轮换 `zoneBeastId`、世界树下一跳 `nextMapToward` 以及单图 BFS 寻路 `layoutRoute`。
  - 新增纯 Kotlin 模块 `UnitStats.kt`，承接 `mkUnit` 的剧情版每级 +6% 数值公式与精英/副本倍率计算。
  - `director/DirectorEnemyCatalog.kt` 改读 `WildRules.all` / `WildRules.byId`，彻底切断导演包对图形门面 `Wild` 的依赖。
  - 修正 `LayerArchitectureTest.kt` 注释剥离正则（改用原始字符串），并将 `MapNavigation.kt`、`UnitStats.kt` 及 `DirectorEnemyCatalog` 禁止引用 `Wild.` 纳入架构门禁。
  - 新增 `MapNavigationTest.kt` 覆盖数值公式、刷怪冷却、世界树导航、全主线节点定位与广场寻路回归。

## 还没拆的耦合与后续拆分计划

- 战斗演出、扣费、胜负编排仍在 `AiTrainerGame.kt`，依赖 `BattleBridge` 与 `BattleEngine`（接口边界已清晰，后续可按控制器小步迁出）。
- 地图行走触发、剧情脚本推进、导演设置页 UI 仍在 `AiTrainerGame.kt`，已具备通过分段读取与 `patch + base_sha` 持续小步拆分的条件。
