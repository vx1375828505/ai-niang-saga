# T59 + T64 独立整合候选（PR #88）接线与最小本地补丁清单

- **分支**：`ai/integration-t59-t64-energy4`（基于 `#87` `ai/ui-boss-show@6c807fb`，原 `#82` 与 `#87` 草稿保持不动）
- **远端已落地模块**：
  1. 文本资产与规范化键表：`art/vfx/energy-ai1.keys.txt`、`energy-ai2.keys.txt`、`energy-boss4.keys.txt`、`energy4.keys.txt`（均 16 行），及 `人物虚拟形象资产/特效/原图归档/老板战与升级/{images.sha256,prompts.md}`、`docs/T59_DIFF_AND_PORT_NOTES.md`。
  2. `NAME_SWEEP`：`BossShowController.kt` + `SpellStage.kt` 新增独立 `sweepActive` 槽，仅真 Boss 登场（`bossNodeId != null`）延迟调度，不覆盖 `INTRO`，支持 `skip`/`clear`/`motion`/`soft`。
  3. `TEAM_LEVELUP`：`BossShowController.kt` 新增纯逻辑 `TeamLevelUpShow`（仅 `newLv > prevLv` 单次触发，绝不把 `storyWin` 战斗胜利误当升级）；`ResultBanner.kt` 新增 `triggerTeamLevelUp` / `tickAndDrawTeamLevelUp` / `clearTeamLevelUp`（复用 `ensureEnergy4()`，遵守 `motion`/`soft`/缺图静默跳过）。
  4. `COIN_RAIN` 经济核实结论（不虚构奖励、不改经济）：
     - `Economy.kt:6–13` 明确写明「不另设钱包；野怪、副本只掉道具。打野怪 / 副本要不要也加总金额：老板还没定，先不加」。
     - `AiBosses.kt:299` 明确写明公司市值（`assetsUsd`）只显示不能花；`Market.kt:67` 仅在出招时实时累计消费。
     - 因此当前主线**无金币入账奖励机制**，生产路径明确不启用 `COIN_RAIN`（`hasCoinReward = false`），仅保留 `ResultBannerShow.extraEventsFor` 与回归单测待未来老板拍板真实入账机制后再接入。
  5. 回归单测：`EnergyMappingsTest.kt` 覆盖实盘 `energy4` 键表、归档 PNG SHA256、`art/vfx/energy4.png` 与 `art/images.sha256` 落地后强校验、缺图兜底、有奖/无奖、升级/未升级/降级、关闭动效与温和模式。

## 必须由本地 Git 完成的 2 项真实接线（放行合并前必需，非可选）

### 1. 复制 `energy4.png` 并登记 `art/images.sha256`
- 原图已在本提交归档树中：`人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png`（git blob `a7e20176be919963d88272ecd04612d5dcfad5f1`，SHA256 `5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045`）。
- 原样复制到 `art/vfx/energy4.png`。
- 在 `art/images.sha256` 中紧接 `art/vfx/energy3.png` 之后插入一行：
  `5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045  art/vfx/energy4.png`
- 落地后 `EnergyMappingsTest.optionalEnergy4KeysAndThreeEventTriggersBehaveSafely` 会自动校验图本体 SHA256 与清单登记行；建议再补一行 `assertTrue(runtimeEnergy4.exists())` 锁死实盘存在性。

### 2. `AiTrainerGame.kt` 最小定位补丁（超远端 200KB 限制，共 4 处）
1. **`completeQuest()`（约 `AiTrainerGame.kt:1305` `teamLv` 递增处）**：
   - 变更前记录 `val prevTeamLv = teamLv`，变更后调用：
     `resultBanner.triggerTeamLevelUp(prevTeamLv, teamLv, motion = motionOn, soft = softFx)`（动效布尔变量名按该文件实际字段对齐）。
   - 说明：`storyWin()`（1990–1999）早于 `completeQuest()`，不在此处把胜利当升级。
2. **主渲染循环顶层叠加处**：
   - 每帧调用 `resultBanner.tickAndDrawTeamLevelUp(dt, vw, vh, batch)`。
3. **读档 / 新开局重置处**：
   - 调用 `resultBanner.clearTeamLevelUp()`。
4. **`resultBanner.draw(...)` 唯一调用点（`AiTrainerGame.kt:4807–4836`）**：
   - 显式传参 `hasCoinReward = false, teamLeveledUp = false`（注明：当前无金币入账机制不启用 `COIN_RAIN`；`teamLv` 升档由 `completeQuest()` 独立触发 `triggerTeamLevelUp`）。
