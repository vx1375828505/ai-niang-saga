# T59 + T64 独立整合候选（含 `energy4` 三项可选演出）说明

- **分支**：`ai/integration-t59-t64-energy4`（基于 `#87` `ai/ui-boss-show@6c807fb`，保留原 `#82` 与 `#87` 草稿不动）
- **本 PR 已远端完成项**：
  1. 移植 `#82` 全部规范化文本资产：`energy-ai1/ai2/boss4/energy4.keys.txt`（均 16 行）及 `老板战与升级/images.sha256`、`prompts.md`、`docs/T59_DIFF_AND_PORT_NOTES.md`（未写悬空 `art/images.sha256` 行）。
  2. `BossShowController.kt` + `SpellStage.kt`：新增独立 `sweepActive` 槽位，`triggerBossIntro` 仅在真 Boss（`bossNodeId != null`）时延迟调度 `NAME_SWEEP`（不覆盖 `INTRO`，支持 `skip`/`clear`/`motion`/`soft`）。
  3. `ResultBanner.kt`：新增可选 `energy4` 懒加载与 `hasCoinReward` / `teamLeveledUp` 默认参数，支持 `COIN_RAIN` / `TEAM_LEVELUP`（遵守 `motion`/`soft`/缺图静默跳过）。
  4. `EnergyMappingsTest.kt`：补齐 `optionalEnergy4KeysAndThreeEventTriggersBehaveSafely` 回归单测。
- **待本地 Git 一键补齐项（不伪造、不阻塞 CI）**：
  1. 复制 `人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png` → `art/vfx/energy4.png` 并在 `art/images.sha256` 追加校验行 `5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045  art/vfx/energy4.png`。
  2. 在 `AiTrainerGame.kt` 调用 `resultBanner.draw(...)` 处透传 `hasCoinReward` 与 `teamLeveledUp` 两个既有布尔值（不改奖励与升级逻辑）。
