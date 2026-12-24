# T64 老板战演出运行时接入核对清单

| 角色 / 事件 | 来源路径 | 实际接入调用处 | `atlas:key` / 槽位 | 触发、跳过与回退 | PR / 提交 | CI 与未测项 |
|---|---|---|---|---|---|---|
| 老板登场 | `art/vfx/energy3.png`（#62） | `SpellStage.triggerBossIntro` → `BossShowController` → `SpellStage.draw`（注：`AiTrainerGame.kt` 236KB 超远端 200KB 补丁上限，战斗入场调用钩子待本地通道补 ~6 行） | `energy3:boss-intro-beam`（8）、`energy3:boss-intro-ring`（9） | 每场仅触发一次，`skipBossShow()` 跳过不复发，`clearVfx()` 退场清空；`motion=false` 静默跳过 | 本草稿 PR（`ai/ui-boss-show`） | 待 CI 校验；实机跳过、立绘与竖屏 9:16/9:20 待测 |
| 二阶段觉醒 | `art/vfx/energy3.png`（#62） | **已接生产调用**：`SpellStage.drawAwaken` → `BossShowController` → `SpellStage.draw` | `energy3:phase2-altman`（4）、`phase2-jensen`（5）、`phase2-baidu`（6）、`phase2-burst`（7） | 每场一次，默认回退 `phase2-burst`（传入 `bossNodeId` 即命中专属键）；保留原觉醒光环与 `soft`/`motion` | 同上 | 同上 |
| 老板倒下 | `art/vfx/energy3.png`（#62） | **已接生产调用**：`VfxParticlePool.emitDownImpact` 回调 → `SpellStage` → `BossShowController` → `SpellStage.draw` | `energy3:boss-defeat-shatter`（10，主线）、`boss-defeat-dissolve`（11，其他） | 仅敌方侧（`x > 135f`）触发一次，不误触我方倒下；退场 `clearVfx()` 清理 | 同上 | 同上 |
| 收服 AI 娘 / 占领大厦 | `art/vfx/energy3.png`（#62） | **已接生产调用**：`ResultBannerRenderer.draw` → `ResultBannerShow` + `drawSettlementEvent` | `energy3:recruit-pillar`（12）、`recruit-burst`（13）、`conquer-pillar`（14）、`conquer-crown`（15） | 结算入场 0–1.15s 单次播放，不循环；`motion=false` 静默跳过，缺图不崩，不改原 HUD 布局 | 同上 | 同上 |
| 名牌扫光 / 金币雨 / 队伍升级（可选） | `人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png`（#82 待本地补图） | `SpellStage.drawBossEvent`（暂不计作已显示） | `energy4:boss-name-sweep`（0）、`boss-coin-rain`（1）、`team-levelup`（2） | 未同步 `energy4` 时安全跳过 | 关联 #82 | 待 #82 补齐 PNG/键表/校验行后生效 |

- 已统一 `SpellStage.draw` 与 `SpellStage.drawParticles` 对 `hasEnergyArt` 的判断，补齐“键表存在但 PNG/槽位缺失时保留通用粒子”单测。
- 本阶段无新增生图需求，未动玩法、结算数值、签名、版本号与 T75（#83）HUD 边界。
