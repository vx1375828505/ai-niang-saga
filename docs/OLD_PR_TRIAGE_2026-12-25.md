# 旧 PR 分诊（2026-12-25）

- 分诊时间：2026-12-25（Asia/Shanghai），Muse 接管首批文档工作。
- 基线：`main` = `984836431e62ce2ae7199c4e426f01c10cbaea6b`（PR #88 已合并，#88 为 #82+#87 的超集整合）。
- 范围与边界：只读核对全部开放 PR，给出合并 / 关闭 / 重做建议与证据。**本次未对任何 PR 做合并、关闭、转 Ready 或其他动作**，最终处置由用户/Dot 决定。
- 证据来源：GitHub 只读接口 `list_pull_requests`（开放 PR 共 14 个，全部 Draft）与逐个 `pull_request_read get_files` 的文件清单；与 #88 的 23 个文件清单逐项比对重叠。注：代码搜索接口本次返回不完整（已知在 main 的 `VfxAtlas` 也搜不到），故不以搜索结果判断「是否已在 main」，只用文件清单与 base 证据。

## 汇总表

| PR | 标题 | 分支 @ head | base | 建议 |
| --- | --- | --- | --- | --- |
| #9 | 主角 3D 模型固定 + 真人 Boss 换成全身插画 | `claude/hero-model` @ `edac7d3499` | `main` @ `9ce0ee749f`（旧） | 关闭（需要时小步重做） |
| #36 | 修复安卓点「跳过」后闪退 | `ai/system-crashfix` @ `e9e58e7e39` | `main` @ `cc04114cb5`（旧） | 关闭或重做（先在新 main 复现） |
| #63 | 文档：美术十倍量排产规格（T53–T71） | `ai/system-art-10x` @ `daae5bf810` | `main` @ `61fcd72345`（旧） | 暂留草稿，待用户定美术范围后再议 |
| #64 | art: AI 美术扩充批次 01 试画（未完成 10 倍全量，勿合） | `ai/art-expansion-20261217` @ `8907b03b35` | `main` @ `61fcd72345`（旧） | 关闭（标题已注明勿合） |
| #65 | 战斗演出：按形态和技能选取动作，缺图回退旧帧 | `ai/staging-runtime` @ `ffed864abe` | `main` @ `61fcd72345`（旧） | 重做（在新 main 上重新接入；与 T65 无关） |
| #66 | T59 · 补名牌扫光、金币雨、队伍升级特效及索引规范化 | `ai/t59-energy4` @ `b4e7993b0c` | `main` @ `61fcd72345`（旧） | 关闭（已被 #82/#88 取代） |
| #68 | 素材归档：MiniMax 场记板与五张分角色待审图 | `ai/character-archive-review` @ `98602e97f2` | `main` @ `61fcd72345`（旧） | 审图通过后可合并（仅归档） |
| #71 | T74 · 七种野怪待机候选按 Wild ID 归档 | `ai/wild-idle-candidates` @ `bdc5b00258` | `main` @ `61fcd72345`（旧） | 审图通过后可合并（仅归档） |
| #72 | T67: 接入夜景灯光（路灯、暖色窗光、青粉招牌光） | `ai/ui-night-lights` @ `1a1578577b` | `main` @ `61fcd72345`（旧） | 重做（rebase 到新 main 后复核） |
| #74 | T66: 接入 12 枚老板机制状态图标、点击说明与触发闪烁 | `ai/ui-status-icons` @ `88e33ba094` | `main` @ `61fcd72345`（旧） | 重做（rebase 到新 main 后复核） |
| #77 | T63: 接入 particles/dust/runes 对象池粒子、法阵与状态新图 | `ai/ui-fx-particles` @ `97ca8c5f52` | `main` @ `61fcd72345`（旧） | 重做（与 #88 同域，先比对差异） |
| #82 | T59（草稿）：规范特效索引并补齐老板战原图归档元数据 | `ai/t59-missing-energy4-and-keys` @ `e056a7c048` | `main` @ `7f849483d1` | 关闭（已被 #88 吸收） |
| #83 | T75 竖屏战斗和结算设计初稿 | `ai/codex/ui-design-support` @ `04695b9d20` | `main` @ `7f849483d1` | 暂留草稿，Dot 审核后合并文档 |
| #85 | T61（草稿）：SpellStage 接入 60 个公司老板普通招与核对清单 | `ai/ui-boss-move-art` @ `e8ef373dab` | `ai/ui-boss-ult-art` @ `f7e9ffeaa4`（#84，已关闭） | 关闭（已被 main 吸收，仅逐项核对缺失部分再补） |

全部 14 个均为 Draft。已不在开放列表：#84、#86、#87、#88（#88 已合并至 `98483643`）。

## 逐个说明

### #9 主角 3D 模型固定 + 真人 Boss 换成全身插画 — 关闭（需要时小步重做）
- 2026-12-10 创建，base 为旧 main `9ce0ee749f`。文件清单首 100 个（分页上限，实际更多）：改 `CREDITS.md`/`LICENSE`/`PROGRESS.md`/`README.md`，删除 8 个旧角色 GLB 与贴图，新增 hero 模型与 5 个动作 GLB、整套 `art/hd/boss_*.png`、AI 娘 v2/v3 立绘与大量 `_reserve` 三视图。
- 与 main 重叠：main 现已有 `art/hd/`（`art/images.sha256` 登记 87 项）与按角色重排的 `人物虚拟形象资产/`（2026-12-16 归档），本 PR 的整包资产与现行归档结构大概率重复或冲突；且含 LICENSE/CREDITS 改动，风险高。
- 建议：关闭。若「主角 3D 模型固定」仍要做，在新 main 上拆小步重做并单独核对授权。

### #36 修复安卓点「跳过」后闪退 — 关闭或重做
- 2026-12-14 创建，base 旧 main `cc04114cb5`。仅 3 个文件、+118 行：新增 `.github/workflows/android-smoke.yml`、`tools/ci/apk_smoke.sh`、`tools/ci/check_apk_assets.py`——**只有模拟器冒烟 CI，没有闪退修复本身**（PR 正文亦写「排查中」）。
- main 现已有 build-apk 与 emulator-smoke (33)/(35) CI（#88 合并后两轮全绿），冒烟能力大概率已被覆盖；「跳过闪退」是否仍存在未在新 main 复现验证。
- 建议：先在新 main 真机/模拟器复现「点跳过」；不复现则关闭，复现则在新 main 上重做修复 PR。

### #63 文档：美术十倍量排产规格（T53–T71）— 暂留草稿
- 2026-12-17 创建。2 个文件：新增 `docs/ART_PRODUCTION_10X.md`（+117），改 `docs/ROADMAP.md`（+12，补 T53–T71）。
- 与 main 重叠：`docs/ART_PRODUCTION_10X.md` 未随 #88 进入 main；ROADMAP 部分与本次文档同步批同域，若合并需先与新 ROADMAP 对齐，避免重复行。
- 风险：规格本身是「十倍量」排产依据，与当前「不无谓生图、保 identity、等用户定范围」的约束直接相关；在用户定范围前合入会把未定方案写成既定规划。
- 建议：暂留草稿作参考；用户定美术范围后，按定案修订再合并或关闭。

### #64 美术扩充批次 01 试画（勿合）— 关闭
- 2026-12-18 创建，标题与正文均注明「请勿合并」。62 个文件、约 195 MB：MiniMax 三档 24 张动作图绿幕原稿+透明成图、8 张场景原画、审图与 SHA 清单。
- 与 main 无文件重叠（全在 `art/expansions/20261217/` 新目录），但体积巨大且为试画，合入会污染仓库历史。
- 建议：关闭；试画结论（MiniMax 样板）走 T53 验收流程，需要留档的图按归档规范小批量进 `人物虚拟形象资产/`，不要整包合并。

### #65 战斗演出：按形态和技能选取动作 — 重做（与 T65 无关）
- 2026-12-18 创建，base 旧 main `61fcd72345`。6 个文件 +87/−2：改 `AiTrainerGame.kt`、`ArtBook.kt`、`Staging.kt`、`StagingTest.kt`、`PROGRESS.md`，及 `android/build.gradle`（+3，涉及构建配置，需单独核对是否触及版本/签名）。
- 与 #88 重叠：同改 `AiTrainerGame.kt`（#88 +31/−5）；演出选取与 #88 的 BossShow/SpellStage 改动同域，旧 base 直接合并冲突与行为回归风险高。正文亦写「暂勿合并，待正式透明素材回归」。
- 建议：在新 main 上重做接入，逐项核对 `android/build.gradle` 改动，真机验证后再提 PR。注：本 PR 与 T65（胜利/失败/收服/占领横幅、结算底图、收服卡框，PR #67 已合并）无关，不占用 T65 编号。

### #66 T59 旧分支 — 关闭
- 2026-12-19 创建，base 旧 main `61fcd72345`。11 个文件：`energy4.png`/`energy4.keys.txt`、三张原图归档（旧路径 `人物虚拟形象资产/特效/老板战与升级/`）、索引规范化。
- 与 #88 重叠：同一批 energy4 资产与索引已随 #88 以新归档路径（`特效/原图归档/老板战与升级/`）合入 main；#82 正文已明确以本 PR 为旧草稿做差异核对。
- 建议：关闭，避免重复整合。

### #68 素材归档：MiniMax 场记板与五张分角色待审图 — 审图后可合并
- 2026-12-19 创建。6 个文件全为新增 PNG（场记板 + DeepSeek/GLM/千问/混元/阶跃星辰待审图），不改代码、不改游戏加载目录。
- 与 main 无重叠；风险仅在美术本身（正文注明千问帽型与持扇方向需校准、其余待核对透明处理）。
- 建议：美术审图通过（或标注待校准项）后可合并归档；未审前保持草稿。

### #71 T74 七种野怪待机候选归档 — 审图后可合并
- 2026-12-19 创建。8 个文件：`人物虚拟形象资产/野怪/README.md` + 7 张待机候选图（bug/flash/ghost/heat/leak/miner/spam），正文明确未切换运行时资源、不改程序绘制。
- 与 main 无重叠，低风险；候选图为色底，正式接入需另行处理。
- 建议：审图通过后可合并归档；运行时切换另开任务。

### #72 T67 夜景灯光接入 — 重做
- 2026-12-19 创建，base 旧 main `61fcd72345`。4 个文件 +233：新增 `NightLights.kt` 与测试，改 `AiTrainerGame.kt`（+5）、`WeatherOverlay.kt`（+54）。
- 与 #88 重叠：同改 `AiTrainerGame.kt`；功能本身（夜景灯光）未随 #88 进入 main，仍有价值，但旧 base 需 rebase 并复核与新演出/天气代码的交互。
- 建议：rebase 到新 main、跑 CI、真机看夜景效果后再议合并；不要直接合旧分支。

### #74 T66 老板机制状态图标接入 — 重做
- 2026-12-19 创建，base 旧 main `61fcd72345`。3 个文件 +367/−6：新增 `BossStatusIcons.kt` 与测试，改 `AiTrainerGame.kt`（+126/−6，改动面大）。
- 与 #88 重叠：同改 `AiTrainerGame.kt` 且幅度大，冲突与回归风险为本批最高之一；图标资产 `art/world/ui/status/` 是否齐全需在新 main 核对。
- 建议：在新 main 上重做接入（可参考原 PR 逻辑），真机验证点击说明与触发闪烁后再提 PR。

### #77 T63 粒子/法阵接入 — 重做
- 2026-12-19 创建，base 旧 main `61fcd72345`。4 个文件 +481/−5：新增 `VfxAtlas.kt`（+379）与测试，改 `AiTrainerGame.kt`、`SpellStage.kt`。
- 与 #88 重叠最深：#88 已改 `SpellStage.kt`（+230/−15）、`AiTrainerGame.kt`，且 main 已有 `VfxAtlas.kt`（#88 对其 +2）。本 PR 的 VfxAtlas 与 main 现有版本的关系需逐段比对，不能整包合并。
- 建议：先比对 #77 与 main 的 VfxAtlas/SpellStage 差异，只移植 main 缺失部分，在新 main 上重做。

### #82 T59 特效索引/归档 — 关闭
- 2026-12-24 创建，base `7f849483d1`。9 个文件：energy4 资产/键表、索引规范化、`docs/T59_DIFF_AND_PORT_NOTES.md`、原图归档元数据。
- 与 #88 重叠：#88 文件清单包含这 9 个文件的对应项（同一批资产与文档），内容已被吸收合并。
- 建议：关闭，注明已被 #88 取代；**不得再单独合并**。

### #83 T75 竖屏战斗和结算设计初稿 — 暂留草稿
- 2026-12-24 创建，base `7f849483d1`。1 个文件：新增 `docs/T75_UI_DESIGN.md`（+32），纯设计文档，未实现。
- 与 main 无重叠，低风险；正文注明待 Dot 审核。
- 建议：Dot 审核通过后合并文档（rebase 到新 main 即可）；实现与真机布局验收另开任务。

### #85 T61 60 个公司老板普通招接入 — 关闭（已被吸收）
- 2026-12-24 创建，base 不是 main 而是 `ai/ui-boss-ult-art` @ `f7e9ffeaa4`（草稿 PR #84，现已关闭）。4 个文件 +103/−3：改 `EnergyArt.kt`、`SpellStage.kt`、`EnergyMappingsTest.kt`，新增 `docs/T61_SELECTION_CHECKLIST.md`。
- 已核实被 main 吸收：`SpellStage.kt:361-363` 分发 Ultimate/BossMove/Generic，`503-521` 先解 AI/老板大招、敌方非 ult 时解 `EnergyMappings.bossMove`；`EnergyMappingsTest.kt:40-51、92-126` 覆盖 60 招全集、逐招解析与空槽。`docs/T61_SELECTION_CHECKLIST.md` 亦已随 #88 进入 main。
- 建议：关闭（已被吸收）；仅逐项核对缺失部分，如有缺失再在新 main 上小步补，不要基于已关闭的 #84 继续叠加。任务板 T61 卡仍 claimed 属陈旧认领，待 Dot 结卡/释放。

## 处置顺序建议（供用户/Dot 决策，本次不执行）

1. 先关已被取代的：#66、#82、#85（及标题注明勿合的 #64）。
2. 审图后可合的归档类：#68、#71；文档类 #83 待 Dot 审核。
3. 需在新 main 核对/重做的功能类：#77、#74、#72、#65（其中 T63/T66/T67 卡已结，#77/#74/#72 待核对差异后决定关闭/移植），按与 #88 重叠深度从深到浅逐个做，不要并行乱合。
4. 待用户定范围：#63（美术十倍量规格）；#9、#36 先确认需求/复现再决定关闭或重做。
