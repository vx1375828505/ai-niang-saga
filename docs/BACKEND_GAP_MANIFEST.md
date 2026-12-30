# AI 娘物语 · 真实后端缺口与前后端接线清单（`#99` 阶段交接）

> **基线提交**：`ai/gemini-hd2d-stage2`（`cf667937d6e41d33dd4c53299ea7c6bb21b44067` 实查代码）  
> **边界声明**：本清单仅基于仓库真实源码逐模块盘点，不重复第一阶段分层解耦、不修改玩法数值/存档键/AI 导演权限、不涉及生图或最终素材拼接。

---

## 1. 地图、区域与副本（`WorldTree` / `MapLayouts` / `Dungeons` / `WorldMapRenderer`）

| 项 | 当前源码状态 | 真实缺口 / 风险 | 建议归属与优先级 |
|---|---|---|---|
| 全 32 张地图与 9 大分支 | `WorldTree.WORLD`（32 张）与 `MapLayouts.ALL` 一一对应；`Hd2dSceneRules` 与 `WorldMapRenderer` 已扩展至全 32 图与 9 分支配色/遮挡/切图释放 | `WorldMapRenderer.setQualityTier()` 与 `perfSnapshot()` 已实现，但尚未在 `AiTrainerGame.kt` 设置页暴露画质档切换与性能采样开关 | P1 · 第四阶段前后端联调 |
| 预留放射线传送台 | `MapLayouts` 中 `reservedPads` 已在 `WorldMapRenderer` 绘制占位光环 | 尚无目标地图路由与解锁条件接线（当前仅作未来扩图预留） | P2 · 后续扩图阶段 |
| 26 个副本与 3 位初始搭档 | `Dungeons.ALL` 覆盖 26 个副本（2 `MAIN` + 1 `STORY` + 2 `BOSS` + 21 `NORMAL`）+ 3 初始搭档 = 29 位 AI 娘，支持首胜收服与重打升难 | 重打奖励遵循 `ReplayRules`（饮料），未接入可选额外掉落扩展项 | P2 · 保持现规则，待需求明确 |
| 全图 HD-2D 道具与屋檐资源 | 程序已支持单图 → 分支 → 广场兜底链，缺图零崩溃 | 24 张分支道具（P1-A）与 6 张主线 Boss 屋檐（P1-B）待 Muse 补齐与 Codex 拼接（详见 `docs/HD2D_FULL_MAP_HANDOFF.md`） | P1 · Muse 制图 / Codex 拼接 |

---

## 2. 战斗、角色形态、经济与解锁（`BattleEngine` / `BattleBilling` / `Market` / `Economy`）

| 项 | 当前源码状态 | 真实缺口 / 风险 | 建议归属与优先级 |
|---|---|---|---|
| 两套经济体系 | `Market.charge` 累计 AI 娘个人消费（只涨不减，决定 0..11 形态档位）；`Economy.balance = Market.total() - WorldState.paidNano` | `Economy.kt` 明确注释待老板确认：**野怪/副本胜利是否计入玩家总消费余额**（当前未加）；商店定价（`drink=50`、`revive=2000`）亦标注待最终拍板 | P1 · 产品拍板后第四阶段接线 |
| 战后金币雨演出 | `Economy.kt` 无独立钱包，`AiBosses.assetsUsd` 仅展示不可花，`COIN_RAIN` 明确保持关闭（`hasCoinReward = false`） | 非缺陷，属设计边界，严禁伪造金币奖励 | 已确认保留 |
| 主线 Boss 门槛与 26 位公司老板 | `BossGates.TABLE` 仅索引 6 位主线 Boss（`bossQuest != null`）；其余 20 位公司老板通过 `AiBosses.check(...)` 判定 | 广场导览牌与大厦门口校验存在 `BossGates` 与 `AiBosses` 两套入口，第四阶段需核对 26 位老板的门票、重刷 20% 与连输叠层展示完全一致 | P1 · 第四阶段联调回归 |

---

## 3. 剧情、道具、商店与存档（`Story` / `Items` / `ProgressStore` / `SaveFile` / `WorldState`）

| 项 | 当前源码状态 | 真实缺口 / 风险 | 建议归属与优先级 |
|---|---|---|---|
| **手机本地存档 vs `.md` 导出存档不对称** | `ProgressStore.kt` 持久化 18 个键（含 `world`、`weather`、`zoneSpawns`）；`SaveFile.kt` 已包含 `world` 与 `weather` | **真实缺口**：`SaveFile.Data` 与 JSON 序列化**缺少 `zoneSpawns` 字段**，玩家导出并重新导入 `.md` 存档后会丢失野怪（24 步）与精英怪（120 步）刷新冷却进度 | **P0 · 第四阶段补齐（向后兼容老 `.md` 档）** |
| 非战斗道具系统 | `Items.kt` 已定义 `Kind.BATTLE`、`Kind.FIELD`、`Kind.KEY` 与 `Effect.Heal / Revive / None` | **真实缺口**：`Items.DEFS` 仅含 `drink` 与 `revive` 两项战斗消耗品，尚无 `FIELD`（地图外使用）与 `KEY`（关键道具触发）的运行时执行与 UI 入口 | P2 · 后续新增特殊道具时同步补齐 |
| 老存档兼容与损坏容错 | `WorldState.decode` 支持 v1.5.0 迁移与坏字段丢弃，`ProgressRestorer` 处理队伍恢复 | 需在真机实测阶段补跑老签名覆盖安装与真实旧档读写回归（模拟器不能替代真机） | P0 · Codex/真机验收阶段 |

---

## 4. AI 导演与权限边界（`DirectorEngine` / `DirectorStory` / `DirectorEnemyCatalog` / `DirectorRuntime`）

| 项 | 当前源码状态 | 真实缺口 / 风险 | 建议归属与优先级 |
|---|---|---|---|
| 权限铁律与双日志 | 敌方禁止削弱（`WEAKENING_FORBIDDEN`）、玩家字段零写入（`PLAYER_FIELD_FORBIDDEN`）、过去剧情拒绝（`STORY_TRIGGER_PAST`）、运行/报错双日志分离、凭据零泄露、对话只读通道均已落盘并由单测与模拟器验收覆盖 | 无权限漏洞；须在后续任何改动中持续保持零弱化 | 已锁定红线 |
| **`ENTER_AREA` 剧情触发器未全量接线** | `DirectorStory.kt` 定义了 `StoryTriggerType.ENTER_AREA` 与 `MANUAL` | **真实缺口**：① `DirectorStoryModules.AVAILABLE` 未声明 `backend:enter-area-trigger`；② `StoryNodeValidator` 仅校验 `Story.REGIONS` 与 `AiBosses.of(refId)`，**未纳入 `WorldTree.has(refId)`**，导致 `plaza`、`workshop`、`studio` 等非老板地图无法作为进入区域触发点 | **P1 · 第四阶段补齐校验与地图切换触发点** |
| 敌方技能表静态副本 | `DirectorEnemyCatalog.CARD_MOVES` 为 `content/cards.json` 静态副本，由 `DirectorGapsTest` 锁定一致性 | 若后续版本新增 AI 娘或调整卡牌技能，必须同步更新 `CARD_MOVES`（测试会自动拦截漏更） | 已有测试门禁保护 |

---

## 5. 本次 `#99` 模拟器验收稳定性修复说明

- **现象**：`cf667937` 上 `Build Android APK (libGDX)` 全绿，但 `AI Director emulator acceptance` 两轮各有一端（首轮 API 35、次轮 API 33）在 `DIRECTOR_STORY_EVENTS` 报 `BLOCKED` / `DIRECTOR_STORY_NODE_SHOWN` 报 `FAIL`（而另一端同 SHA 均为 30/30 `PASS`）。
- **根因**：AI 导演为竞技场对手 `normal:ernie:arena2023` 施加 1.2× 血量增幅（`hpMax=750`）后，自动测试仅循环点击一技能，偶发因战斗随机波动战败并回满血退回广场；`tools/director_acceptance_ci/director_emulator.py` 中 `advance_story` 检测到广场底栏（`plaza_map_visible`）后即直接退出，未再次点击任务追踪重入竞技场。
- **修复**：在 `director_emulator.py` 外层增加最多 3 轮真实重入竞技场的重试（仅在未产生 `STORY_PROGRESS` 且退回广场时重试；不弱化任何断言、不改任何战斗数值或玩法规则）。
- **真机说明**：通用竖屏安卓多机型真机实测与视觉验收尚未执行，CI 与模拟器通过均不替代真机验收。
