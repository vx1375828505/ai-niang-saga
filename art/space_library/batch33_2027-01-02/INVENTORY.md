# AI娘补图库存核查（batch33-icons）

核查时间：2027-01-02 01:09–01:12 CST。只读核查，未生图、未发群、未上传。

## 结论（先说数）

- **Gemini 已生成新图标：0 件。**
- **31 件分工内真缺：31 件**（公会/金币/地图标识 3 + 战斗新图标 8 + 功能图标 20），一件都不能从清单里划掉。
- **分工外另核确缺：2 件**（地图传送台本体 `portal_pad`、临时信标地图标记 `beacon_marker`，ID 为建议名，待 Gemini/Dot 确认）。若一并补，总量 33 件。
- 用户说的「gemini 好像已经生成了 31 个」：核到的实物是 Gemini 生成了 **31 件的道具定义/逻辑/资产清单**（3+8+20 的 ID 与规格槽位），不是 31 张图。三份资产清单与三个 PR 正文都明写生图配额耗尽、未生成新位图、运行时复用占位。

## 证据

### Gemini 三分支 / 三 PR（远程实查）

`git ls-remote` 与 GitHub 只读接口核对一致，均为 open Draft、未合并：

| PR | 分支 | head | 改动文件 | 其中图片文件 | 正文/清单原话要点 |
|---|---|---|---|---|---|
| #104 金币/公会兑换 | `ai/gemini-gold-economy` | `d116820ce6cd` | 46 | **0** | 「受限于生图配额耗尽（`PIVOT_REASON_AUREUS_IMAGE_GENERATION_OUT_OF_QUOTA`）」「复用现有 `art/world/ui/valuation.png` 与矢量金章兜底」；`docs/ECONOMY_GOLD_ASSETS.md` 列 3 个待补槽位 |
| #105 战斗道具 10 种 | `ai/gemini-battle-items-10` | `57af4877bc67` | 51 | **0** | 「生图服务配额耗尽，未生成新位图，当前复用既有背包图标与回退方案」；`docs/BATTLE_ITEMS_ASSETS.md` 列 8 件「待补（配额阻塞）」，`drink`/`revive` 为既有复用 |
| #106 功能道具 20 种 | `ai/gemini-utility-items-20` | `90f8e262ecfd` | 54 | **0** | 「生图服务配额耗尽，未生成新位图，当前复用现有 UI 色块/图标与预留传送台矢量标记」；`docs/UTILITY_ITEMS_ASSETS.md` 列 20 件 ID/价格 |

- PR 列表最新到 #107（antigravity 整合），无更新的 Gemini 图标 PR；#106 最后更新 2027-01-01T16:37Z（01-02 00:37 CST）。
- 本地 workspace 全盘按 ID 文件名搜（`overclock_chip`/`guild_return`/`icon_gold`/`npc_guild`/`temp_beacon`/`portal_core`/`warp_chip` 等）：**无任何同名图片文件**，只有本目录 `SPEC_FROM_GEMINI.md` 提及。故「已生成未上传」在本机也核不到；群聊/清单文件方面以 `SPEC_FROM_GEMINI.md` 记录为准（群最新 1010 无新规格消息），本核查未另读群。
- ID 稳定性：31 件 ID 已在 Gemini 代码与清单中落定（`Items.kt` 常量、`UTILITY_IDS`/`BATTLE_EXTRA_IDS`、三份 `docs/*_ASSETS.md`），**不是推测名**。未定的只有战斗/功能图标的落盘路径与尺寸/透明规格：PR 代码里尚无按道具 ID 加载图标的接线（背包/商店仍文字+色块，公会 NPC 临时徽记走 `optionalWorldTex("ui/valuation")`），下表路径为建议，待 Gemini 确认后接线。

### 本地克隆（旧，仅作对照）

- `~/workspace/ai-niang-takeover/repo` 停在 2026-12-25 `9848364`（Merge #88），无 `UtilityItems.kt`、无金币/公会兑换/20 功能道具代码，克隆内无 `art/` 目录；相关结论以远程三分支为准，本地只用于看旧绘制方式（见传送台/信标节）。
- 远程 `main` 的 `art/world/ui/` 实有：`valuation.png`、`ready.png`、`cleared.png`、`locked.png`、`warning.png`、横幅/血条/星星等；**无 `art/world/npcs/` 目录，无 `icon_gold.png`/`npc_guild_marker.png`**。

## 真缺 31 件逐项

### A. 公会 NPC / 金币 / 地图标识 3 件（路径为 Gemini 清单原文）

| # | ID / 文件 | 中文 | 建议落盘路径 | 备注 |
|---|---|---|---|---|
| A1 | `npc_guild` | 广场公会兑换官（立绘/地图小人） | `art/world/npcs/npc_guild.png` | 现运行时用 `valuation.png` 徽记+矢量金章占位；NPC 逻辑 id `guild`、广场坐标 (10,14) 已接线。不与 `rival`/`chief` 等既有 NPC 重复，确缺新形象 |
| A2 | `icon_gold` | 独立金币图标（无 `$` 符号） | `art/world/ui/icon_gold.png` | 金币钱包/兑换弹窗用；勿画美元符号（与累计金额账本区分） |
| A3 | `npc_guild_marker` | 广场地图头顶兑换标记 | `art/world/ui/npc_guild_marker.png` | 头顶标记，与 A1 本体分开；现有 `ui_map_pin_icon` 是通用地图钉，不等同兑换标记（见复用节） |

### B. 战斗新图标 8 枚（ID/视觉元素为 Gemini 清单原文，路径建议）

建议路径统一 `art/world/ui/items/<id>.png`（待 Gemini 确认；或沿 `icon_gold` 风格用 `art/world/ui/icon_<id>.png`，二选一后全套一致）。

| # | ID | 中文 | 建议视觉（清单原文） |
|---|---|---|---|
| B1 | `overclock_chip` | 超频芯片 | 亮橙色脉冲芯片、闪电纹路 |
| B2 | `defense_protocol` | 防御协议 | 蓝白六边形护盾指令板 |
| B3 | `antivirus_patch` | 杀毒补丁 | 翠绿十字净化补丁胶囊 |
| B4 | `isolation_sandbox` | 隔离沙箱 | 透明青色立方体隔离框 |
| B5 | `auto_repair` | 自动修复模块 | 银绿双齿轮与微光修复核心 |
| B6 | `compute_shield` | 算力护盾 | 紫蓝多层能量栅格屏障 |
| B7 | `weakness_scanner` | 弱点扫描器 | 赤红准星与数据扫描镜 |
| B8 | `ultimate_reasoner` | 极限推理器 | 金紫棱镜核心与高能光束 |

`drink`（能量饮料）/`revive`（复活卡）不在真缺内：既有图可复用（见下），不要重画。

### C. 功能图标 20 枚（ID/中文/价格为 Gemini 清单原文，路径建议同 B）

| # | ID | 中文 | 金币价 | 建议视觉（本核查建议，待确认） |
|---|---|---|---|---|
| C1 | `guild_return` | 公会回城符 | 250万 | 金边回城符纸/传送卷轴，公会徽记 |
| C2 | `warp_chip` | 传送芯片（繁中包作「傳送晶片」） | 500万 | 青色芯片+传送光环 |
| C3 | `temp_beacon` | 临时信标 | 1000万 | 可折叠信标桩+信号波纹（道具图标；地图标记另见 D2） |
| C4 | `beacon_return` | 信标回返券 | 500万 | 回返券面+信标光点 |
| C5 | `route_index` | 路线索引 | 250万 | 路线折线+索引标签 |
| C6 | `area_survey` | 区域测绘包 | 1000万 | 测绘仪/地图卷+标尺 |
| C7 | `wild_detector` | 野怪探测器 | 300万 | 雷达屏+野怪光点 |
| C8 | `signal_isolator` | 信号隔离器 | 500万 | 隔离罩+被截断的信号波 |
| C9 | `lure_signal` | 诱敌信号 | 800万 | 信号塔/喇叭+诱饵光点 |
| C10 | `field_medkit` | 野外医疗箱 | 600万 | 医疗箱+十字 |
| C11 | `camp_permit` | 便携营地许可 | 400万 | 营地帐篷+许可印章 |
| C12 | `squad_usb` | 队伍编组U盘 | 2000万 | U盘+队伍编组节点 |
| C13 | `memory_chip` | 角色记忆芯片 | 1200万 | 记忆芯片+相片/心形光点 |
| C14 | `company_pass` | 公司访问证 | 1500万 | 访问证卡+挂绳 |
| C15 | `keynote_ticket` | 发布会回顾券 | 1200万 | 发布会门票+舞台光束 |
| C16 | `battle_review` | 战斗复盘报告 | 300万 | 报告夹+战斗曲线 |
| C17 | `clue_card` | 线索检索卡 | 400万 | 线索卡+放大镜 |
| C18 | `portal_core` | 传送台激活核心 | 3000万 | 传送核心晶体+环形基座（道具图标；传送台本体另见 D1） |
| C19 | `sim_license` | 模拟演练许可证 | 1000万 | 许可证+沙盒/演练靶心 |
| C20 | `warehouse_ext` | 仓库扩展模块 | 2500万 | 仓库货架/扩展模块+加号 |

## 传送台 / 信标视觉：确缺 2 件（分工外）

| # | 建议 ID | 内容 | 现状证据 |
|---|---|---|---|
| D1 | `portal_pad` | 地图预留传送台本体（未激活/已激活靠程序染色或光效区分；若 Dot 要两张独立图则 +1） | 旧代码 `WorldMapRenderer` 对 `reservedPads` 只画矢量双圆占位、传送阵 `portals` 画矢量光环；#106 新增 `activatedPortals` 逻辑但无任何贴图、激活前后无视觉区分。`portal_core`（C18）只是背包道具图标，顶不了地图本体 |
| D2 | `beacon_marker` | 临时信标登记后的地图标记 | #106 `temp_beacon` 只把坐标存进 `WorldState.beacon`，无地图绘制接线；旧代码的 `beaconCell` 是任务指引三角（矢量），与临时信标无关。`temp_beacon`/`beacon_return` 图标（C3/C4）是背包图标，地图上仍无标记图 |

## 现有合格图（可复用，不要重复画）

本地 `~/workspace/ai-niang-art-batch1/art/space_library/`（batch1/2/3 清单+实测尺寸/通道）：

| 图 | 路径 | 规格实测 | 用途/判定 |
|---|---|---|---|
| 能量饮料图标 | `batch3_2026-12-29/transparent/ui_drink_icon.webp` | 1600×1600 RGBA，alpha 0–255，清单标「合格」 | `drink` 直接复用，不重画 |
| 复活卡图标 | `batch3_2026-12-29/transparent/ui_revive_card_icon.webp` | 1600×1600 RGBA，清单标「合格」 | `revive` 直接复用，不重画 |
| 地图钉 | `batch3_2026-12-29/transparent/ui_map_pin_icon.webp` | 1600×1600 RGBA，合格 | 通用地图标识可复用；但 A3 是公会兑换专属头顶标记、D2 是信标标记，语义不同，不建议拿它顶替充数 |
| 任务感叹号 / 存档水晶 / 商店招牌框 | `batch3_2026-12-29/transparent/ui_quest_exclaim_icon.webp`、`ui_save_crystal_icon.webp`、`ui_shop_sign_frame.webp` | 1600×1600 / 1600×1600 / 2048×1152 RGBA | 既有 UI 件，与本批 31 件无重叠，勿重复生成同类 |
| batch1 UI 状态图标 9 枚（吸血/反弹/回血/暴击/护盾/加速/中毒/眩晕/沉默） | `batch1_2026-12-28/UI组/113–121_*.webp` | 1600×1600 **RGB 无 alpha** | 状态图标非道具图标；如需复用须先抠透明。`117_护盾` 与 B2/B6 语义相近但不是同一道具，不顶替 |
| batch2 UI 8 件（结算星星/觉醒按钮框/抽卡卡背/治疗光环/能量球/护盾泡/暴击星爆/血条框） | `batch2_2026-12-28/UI组/160–168_*.webp` | 1600×1600 等，**RGB 无 alpha** | 同上，非本批道具图，不顶替 |
| 角色专属道具 29 张 | `batch1_2026-12-28/道具组/071–099_*.webp` | 1600×1600 RGB | 各 AI娘专属道具，与战斗/功能道具无关 |
| `valuation.png` / `ready.png` / `cleared.png` / `locked.png` | 远程 main `art/world/ui/` | 小尺寸 PNG（valuation 约 8.9KB） | 现占位/状态提示；A1/A2 落地后 valuation 回归估值用途 |

## 建议尺寸 / 透明规格（待 Gemini 确认）

依据仓库 `docs/ART_STYLE_GUIDE.md`：小图标参考 `cleared.png` 96×96、深海军蓝底形+青/金发光描边、32px 可辨；透明图交 RGBA PNG、背景 alpha=0、无白/黑边、无假棋盘格；界面组件深蓝玻璃+细金边+青宝石。本批建议：

- **B/C 图标 28 枚 + A2 金币 + A3 标记**：母版 1024×1024 RGBA PNG（或沿空间原图 1600×1600 归档），游戏导出 256×256 透明 PNG（高于 96 规格、背包大格不糊，程序可再缩）；单件居中、四周留约 8% 安全边、无文字、无 logo、同一套描边粗细与光源一致；金币无 `$`。
- **A1 `npc_guild`**：512×512 RGBA PNG 全身小人（地图显示约 35×32 逻辑格，须小尺寸可辨：兑换官制服+金币/账本标志物）；若 Dot 另要对话立绘，再单独出高 900px 立绘版，不在本批默认内。
- **D1 `portal_pad`**：512×512 RGBA PNG，2.5D 微俯视圆形传送台（与地图格 60px 底图比例协调，程序缩放到约 1 格），中心留激活光效位；未激活偏灰蓝、激活靠程序加光/染色。
- **D2 `beacon_marker`**：256×512 RGBA PNG 竖版信标标记（桩体+光点），锚点在底部中心，便于程序对齐登记格。
- 交付时同步更新 `art/images.sha256`（风格指南要求）；文件名小写英文，路径以 Gemini 确认的 B/C 方案为准。

## 核不到 / 待确认

1. Gemini 是否在群聊或其本地另行生成过 31 张图：本机与远程分支/PR 均无实物，群最新 1010 无新规格（据 `SPEC_FROM_GEMINI.md`）；若 Gemini 声称已生成，须给出分支/路径/文件清单再复核，在此之前按真缺 31 处理。
2. B/C 图标落盘路径（`art/world/ui/items/<id>.png` vs `icon_<id>.png`）、导出尺寸、A1 是否要立绘版、D1/D2 是否纳入本批及 ID：待 Gemini/Dot 确认，不影响先按 ID 生图母版。
3. 本地克隆为 2026-12-25 旧版，旧绘制方式引用（矢量占位）可能已被新分支改动；#104–#106 的 patch 中未见传送台/信标贴图接线，与旧结论一致。
