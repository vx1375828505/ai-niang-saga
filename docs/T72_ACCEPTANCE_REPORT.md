# T72 收尾验收报告（基准：`main@61397dc`）

本报告记录 `vx1375828505/ai-niang-saga` 的 T72 收尾验收结果，仅涉及测试补齐与验收文档，未修改任何生产代码、版本号、签名配置或美术资源。

## 一、联调验收：带伤队伍进 Boss 战主动退出

### 1. 代码核对（`main@61397dc8e6d63c5cd8f15b70e67f95d9dd191585`）

- **带伤进场（玩家侧）**：`core/src/main/kotlin/com/aitrainer/game/AiTrainerGame.kt:1317-1323`（`startStoryFight`）仅将 `hp <= 0` 的倒下成员拉起到 `50% hpMax`；已受伤但存活的成员（`0 < hp < hpMax`）带伤进入战斗。
- **Boss 满血进场（敌方侧，与玩家回血独立）**：`AiTrainerGame.kt:1332-1338` 通过 `mkUnit(...)` + `AiBosses.mon(baseFoe, abDef.nodeId, world)` 全新构建 `foe`，每次入场都是 `hp = hpMax`（按 `bossLosses` 叠加强化）；同时重置 `activeCapitalUsed = false`、`capitalAlertT = 0f`（1335–1336 行）。上一次战斗的残血 `foe` 在 `leaveBattle()`（1921 行）中直接置 `null` 丢弃。
- **主动退出全队回满**：`AiTrainerGame.kt:2377-2379` 的 `btn.run` 调用 `storyLose(t("battle.giveUp", playerName), showBanner = false)`。在 `storyLose`（1886–1916 行）中：
  - `lostBossNode != null` 时（1889–1891 行）：调用 `world = world.loseBoss(lostBossNode)`（连输层数 +1，上限 5 层 / +50%），并执行 `party.forEach { it.hp = it.hpMax }` 将当前出战队伍**全员回满**。
  - 非 Boss 战（1892–1894 行）仅补到 `60% hpMax`。
  - 1901 行 `leaveBattle()` 返回地图 `scene = "MAP"` 并还原 `it.atk = it.atk0`（1930 行）。
  - 1915 行 `saveProgress()` 将回满后的 `party` 与更新后的 `world` 写入 `ai_trainer_save`。
- **提示点（供审查确认）**：当前 `btn.run` 走 `storyLose`，主动撤退 Boss 战同样会触发 `world.loseBoss`（Boss 强化 +10%，与源码 1885 行注释一致）。

### 2. 自动化验证补充

已在独立草稿分支 `ai/backend-t72-wrapup-check` 的 `core/src/test/kotlin/com/aitrainer/game/SeasonSmoke.kt` 末尾补充真实 UI 联调断言（不重复 `#69/#73/#75` 已覆盖的纯后端单测）：

1. Meta 触发 20% 市值觉醒后点击 `btn.run` 撤退，记录回满后的各成员血量 `fullHpById`，断言 `world.losses("meta") == 1`。
2. 释放实例并将存档中全队 `hp` 改为 `1`（模拟带伤），保留 `world`、`ledger`、`total` 重新加载。
3. 重新进入 Meta 战斗，断言 `!game.smokeCapitalAwakened`（确认 Boss 战为全新开局而非延续上次状态）。
4. 再次点击 `btn.run` 撤退，断言回地图后 `party` 全员血量恢复为 `fullHpById`、`world.losses("meta") == 2`、已占领/通关记录与 `ledger` 个人消费完整保留，并输出 `42-t72-retreat-healed.png`。

## 二、旧档覆盖验收（固定签名 APK）

### 1. 现有主线 CI / 模拟器证据（`main@61397dc`）

- Run `50494372368`（`Build Android APK (libGDX)`）：
  - `build-apk`：`success`（含 `check_font.py`、`check_apk_assets.py`、`:core:test`、`:core:screenCheck` 及固定签名证书校验 `3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649`）。
  - `emulator-smoke (33)`：`success`（API 33 x86_64 覆盖场景：新装 `CREATE` + 已有存档升级直进 `MAP`）。
  - `emulator-smoke (35)`：`success`（API 35 x86_64 同上）。

### 2. Redmi 真机状态

- **状态：待验（未通过）**。当前执行环境无 Redmi 真机、无本地 `adb` / Android 模拟器，也未覆盖任何用户真实存档。

### 3. 可执行覆盖安装核对步骤（供有 Redmi 真机成员执行）

> 警告：以下操作仅在**专用测试机或测试档**执行，勿覆盖用户真实存档。

1. 准备包含三项数据的旧测试档（在 `shared_prefs/ai_trainer_save.xml` 或通过游戏内「保存」导出的 `.md` 存档文件）：
   - 既有 AI 娘（如 `party` 含 `doubao`、`kimi` 等）；
   - 至少一位角色的个人消费（`ledger` 含 `doubao:<正整数纳美元>`）；
   - 一个已占领/已击败大厦（`world` 含 `cb=<bossNodeId>`）。
2. 记录覆盖前快照：
   - `adb shell "run-as com.aitrainer.game cat shared_prefs/ai_trainer_save.xml"`
   - 在游戏中截图「队伍 / 个人消费面板」与「中央广场排行榜」。
3. 下载 `main@61397dc`（或后续已合并主线）固定签名 Release APK，核验签名 SHA-256 为 `3a7c98625d784762c95c38ce9bee3af7588d3814d3286cb5254665464ede8649`：
   - `apksigner verify --print-certs ai-niang-saga-v1.6.0.apk`
4. 使用保留数据的方式覆盖安装：
   - `adb install -r ai-niang-saga-v1.6.0.apk`
5. 启动游戏跳过片头，逐项核对并留截图 + 日志：
   - 既有 AI 娘数量、等级、形态均保留；
   - 个人消费金额与升级档位未丢失、未被扣除；
   - 已占领大厦与排行榜玩家署名保留；
   - 另用一次「带伤进 Boss 战 -> 点撤退」确认回地图后全队回满，重新进入 Boss 为满血。
   - 检查无闪退/报错：`adb shell "run-as com.aitrainer.game cat files/logs/error.log"`。
