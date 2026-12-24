# T64 老板战演出运行时接入核对清单

| 角色 / 事件 | 来源路径 | 目标路径 | `atlas:key` / 槽位 | 触发与缺图回退 | PR / 提交 | CI 与未测项 |
|---|---|---|---|---|---|---|
| 老板登场 | `art/vfx/energy3.png`（#62） | `SpellStage.drawBossEvent(INTRO, ...)` | `energy3:boss-intro-beam`（8）、`energy3:boss-intro-ring`（9） | 复用 `ensureEnergyAtlas` 与柔和模式，缺图返回 `false` 跳过 | 本草稿 PR（`ai/ui-boss-show`，叠于 #86） | 待 CI 校验；实机跳过、立绘与竖屏 9:16/9:20 待测 |
| 二阶段觉醒 | `art/vfx/energy3.png`（#62） | `SpellStage.drawBossEvent(PHASE2, ...)` | `energy3:phase2-altman`（4）、`phase2-jensen`（5）、`phase2-baidu`（6）、`phase2-burst`（7） | `EnergyMappings.phase2Entry(nodeId, index)`，其余两条命老板回退 `phase2-burst` | 同上 | 同上 |
| 老板倒下 | `art/vfx/energy3.png`（#62） | `SpellStage.drawBossEvent(DEFEAT_*, ...)` | `energy3:boss-defeat-shatter`（10，主线）、`energy3:boss-defeat-dissolve`（11，其他） | 同上，保留 `soft` 与运动设置 | 同上 | 同上 |
| 收服 AI 娘 / 占领大厦 | `art/vfx/energy3.png`（#62） | `SpellStage.drawBossEvent(RECRUIT/CONQUER, ...)` | `energy3:recruit-pillar`（12）、`recruit-burst`（13）、`conquer-pillar`（14）、`conquer-crown`（15） | 配合既有 `ResultBanner`（#67）横幅与卡框，不额外改 HUD | 同上 | 同上 |
| 名牌扫光 / 金币雨 / 队伍升级（可选） | `人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png`（T59 #82 待同步） | `SpellStage.drawBossEvent(NAME_SWEEP/COIN_RAIN/TEAM_LEVELUP, ...)` | `energy4:boss-name-sweep`（0）、`boss-coin-rain`（1）、`team-levelup`（2） | 未同步 `energy4` 时返回空列表安全跳过 | 关联 #82 | 待 #82 同步二进制 PNG 与键表后生效 |

- `clearVfx()` 与 `draw`/`drawParticles` 同步保留，不触碰 T75（#83）HUD 边界。
- 本阶段无新增生图需求，未动玩法、结算、签名与版本号。
