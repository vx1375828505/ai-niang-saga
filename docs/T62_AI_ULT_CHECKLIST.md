# T62 29 位 AI 娘专属大招运行时接入核对清单

| 角色 / 事件 | 来源路径 | 目标路径 | `atlas:key` / 槽位 | 触发与缺图回退 | PR / 提交 | CI 与未测项 |
|---|---|---|---|---|---|---|
| 27 位 AI 娘专属大招（含 MiMo） | 已合入 `main` 的 `art/vfx/energy-ai1.png`、`energy-ai2.png`（#62） | 运行时复用 `SpellStage.energyIndex` + `ensureEnergyAtlas` | `energy-ai1:ult-kimi`..`ult-cohere`（0–15）、`energy-ai2:ult-mistral`..`ult-ascend`（0–10，11–15 空槽不用） | `!fx.enemy && fx.skill == "ult"` 时调 `EnergyMappings.aiUltimate(fx.actor, fx.skill, energyIndex)`，经 `atlasToken` 避免与老板同名键冲突；缺图/未知键安全回退通用动画 | 本草稿 PR（`ai/ui-ai-ult-art`，叠于 #85） | 待 CI 校验；29 位逐张实机截图、9:16/9:20、普通/温和、连续 10 次施法与真机帧率待测 |
| GPT / Claude 大招 | 已合入 `main` 的 `art/vfx/energy.png`（#62） | 运行时复用 `SpellStage.ensureEnergyAtlas` | `energy:ult-gpt`（0）、`energy:ult-claude`（3） | 同上，保留原有旧图集映射 | 同上，安装包增量 0 字节 | 同上 |

- 键表兼容说明：`EnergyArt.parseKeys` 同时兼容主分支带序号/`(empty)` 与 PR #66/#82 去序号/`empty` 格式。
- 无新增批量生图需求；未做额外 HUD 修改（遵循 T75 #83 边界）。
