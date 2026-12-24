# T59 / T60 / T61 选材与运行时接入核对清单

依据 Codex（第 570、574 条）交接清单与 T75 设计边界（草稿 PR #83）整理，供 Codex 一次性复核与 Dot 终审。

## 一、角色 / 事件与图集接入表

| 角色 / 事件 | 来源路径 | 目标路径 | `atlas:key` / 槽位 | 触发与缺图回退 | PR / 提交 | CI 与未测项 |
|---|---|---|---|---|---|---|
| T59 名牌扫光 / 金币雨 / 队伍升级 | `人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png`（SHA-256 `5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045`） | `art/vfx/energy4.png`、`art/vfx/energy4.keys.txt`、`art/images.sha256`（待本地 git 同步） | `energy4:boss-name-sweep`（0）、`energy4:boss-coin-rain`（1）、`energy4:team-levelup`（2），槽 3–15 `empty` | `EnergyMappings.event(key, index)` 缺图/空槽返回 `null` 安全跳过；已移植索引规范化与溯源元数据 | PR #82（`11028c3`） | Run `51474436862` 全绿（`build-apk`、API 33/35）；待同步二进制 PNG 与键表 |
| T60 6 位主线老板大招 | 已合入 `main` 的 `art/vfx/energy.png`（#62） | 运行时复用 `SpellStage.energyIndex` | `energy:ult-gpt`..`ult-jensen`（0–5） | `EnergyArt.resolveUltimate` 敌方优先，保留旧逻辑与遮脸/柔和模式 | PR #84（`f7e9ffe`） | Run `51476044236` 全绿（`build-apk`、API 33/35）；待 26 位老板实机逐张截图 |
| T60 20 位公司老板大招 | 已合入 `main` 的 `art/vfx/energy2.png`、`energy3.png`（#62） | 运行时复用 `SpellStage.ensureEnergyAtlas` | `energy2:ult-google`..`ult-cohere`（0–15）、`energy3:ult-stepfun`..`ult-stability`（0–3） | `bossNodeByFoe` + `EnergyArt.atlasToken`，缺图回退通用 `animate(...)` | PR #84（`f7e9ffe`） | 同上，安装包增量 0 字节 |
| T61 20 位公司老板 60 个普通招 | 已合入 `main` 的 `art/vfx/energy-boss1.png`–`energy-boss4.png`（#62） | 运行时复用 `SpellStage.ensureEnergyAtlas` + `bossMoveArt` | `energy-boss1`（0–15）、`energy-boss2`（0–15）、`energy-boss3`（0–15）、`energy-boss4`（0–11，12–15 `empty` 不用） | `EnergyMappings.bossMove(fx.skill, energyIndex)`；10 个 `pw == 0` 护盾/回血招居中（`u = 0f`），50 个攻击招沿用飞行/命中轨迹；缺图/空槽/未知键回退通用动画；`drawParticles` 同步避让 | 本草稿 PR（`ai/ui-boss-move-art`） | CI 待跑完；60 招逐张实机截图、9:16/9:20、普通/温和、连续 10 次施法、真机帧率待测 |

## 二、归档与设计边界说明

- **备用动作与原图归档（#81）**：`人物虚拟形象资产/备用动作索引.md`（277 张）与 `原图归档索引.md`（404 条）仅作为后续按角色选材索引，不等于已验收或已接入运行时；本次未修改 `art/edition/stances/`（`main` 上为空目录，未搬运旧草稿 #65）。
- **缺图与生图约束**：T59/T60/T61 所需图集均已在 `main`（或 #81 归档），**无新增批量生图需求**。
- **T75 HUD 边界（#83）**：本阶段未做未经批准的额外 HUD 修改（保留血条 x9–133、状态图标 x138/163 宽 22、双图标触区与觉醒横幅节奏待 Dot 划定范围）。
- **下一步顺序**：T61 草稿与 CI 确认后，依次按序推进 **T62**（27 位 AI 娘专属大招 `EnergyMappings.aiUltimate(actorId, "ult", index)`）与 **T64**（老板战演出 `phase2Entry` / `event`）。
