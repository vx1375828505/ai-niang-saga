# AI 娘物语 · 第二阶段 HD-2D 全地图程序接口、资源缺件与交接清单

> 对应任务卡：`AI娘-HD2D-01`（程序与接口：Gemini）、`AI娘-ART-02`（美术备齐：Muse）、最终拼接与实测（Codex，待额度恢复与思程放行）。
> 程序分支：`ai/gemini-hd2d-stage2`（Draft PR `#99`，未合 `main`，未发版）。

## 1. 程序侧已完成的全地图 HD-2D 接口

1. **全地图启用与可扩展拓扑（`Hd2dSceneRules.kt`）**
   - `isHd2dEnabled(mapId)` 已从仅广场样板扩展至 `WorldTree.WORLD` 全部 32 张地图，并自动兼容后续沿无根径向树新增的任何地图节点。
   - 保留 `isHd2dSampleMap(mapId)` 标识中央广场样板枢纽（中心大喷泉接触阴影与专属暖光）。
   - 为全部 9 个阵营分支（`hub` / `openai` / `opensource` / `frontier` / `compute` / `cn_bigtech` / `cn_startup` / `creative` / `devtools` + 默认兜底）提供独立的 `BranchVisualProfile`（斜俯视主光、门口暖/冷辉光、接触阴影透明度、有机/科技树冠兜底类型）。

2. **分层资源按需加载与自动回退链（`WorldMapRenderer.kt`）**
   - **角色四向 Q 版行走序列帧**：
     - 稳定路径：`art/world/hd2d/chars/<actorId>/walk_<down|up|left|right>_<00..05>.png`
     - 规格：透明 RGBA PNG，推荐 `512 × 768`（纵横比 2:3），**脚底居中贴底边对齐锚点**（程序以 `footCenterX - drawW * 0.5f, footY` 绘制，不裁切不偏移）。
     - 帧序：`00` 为待机/起步帧，`00..05` 共 6 帧循环；单帧缺失时回退同向 `00`，整向缺失时无缝回退既有绘制。
     - 显存治理：采用有界 LRU（默认容量 `96` 张 = 4 名活跃角色 × 24 帧），超限时自动释放最久未用纹理。
   - **全地图树干与前景树冠（Y 排序 + 120ms 淡出至 30% + 100ms 延迟恢复）**：
     - 树干解析链：`art/world/hd2d/maps/<mapId>/tree_trunk.png` → `art/world/hd2d/branches/<branch>/tree_trunk.png` → `art/world/hd2d/plaza/tree_trunk.png`
     - 树冠解析链：`art/world/hd2d/maps/<mapId>/tree_canopy.png` → `art/world/hd2d/branches/<branch>/tree_canopy.png` → `art/world/hd2d/plaza/tree_canopy.png`
     - 规格：透明 RGBA PNG，推荐 `512 × 512`（树干底边居中对齐格子，树冠居中覆盖树冠区）。
   - **全地图建筑/协会前景屋檐（门口及屋檐后方 120ms 淡出至 30%）**：
     - 训练师协会：`art/world/hd2d/plaza/association_eaves.png` → `art/world/hd2d/buildings/association/eaves.png` → `art/world/hd2d/maps/plaza/eaves.png` → `art/world/hd2d/branches/hub/eaves.png`
     - 其余大厦：`art/world/hd2d/buildings/<buildingId>/eaves.png` → `art/world/hd2d/maps/<mapId>/eaves.png` → `art/world/hd2d/branches/<branch>/eaves.png`
     - 规格：透明 RGBA PNG，推荐 `1024 × 512`（宽高比 2:1，底边与建筑门廊对齐）。
   - **切图显存清理**：`maps/<id>/...` 与 `buildings/<id>/...` 归类为单图局部资产（`isMapScopedAsset`），切换地图时立即 `dispose()` 并清空旧地图遮挡状态机，避免 32 张地图常驻堆叠。

3. **镜头、画质档位与性能采样**
   - 死区平滑镜头（`CAMERA_DEADZONE_TILES = 0.35f`、`CAMERA_FOLLOW_TAU_SEC = 0.18f`）已通过全部 32 张 `MapLayouts.ALL` 边界钳制回归测试。
   - 保留 `QualityTier`（`LOW` 720p/30fps、`MID` 900p/60fps、`HIGH` 1080p/60fps）与零每帧堆分配的 `FramePerfSampler(120)`。

## 2. 资源现状与实际缺件清单（供 Muse 备图与 Dot 核对）

| 批次 | 资产范围 | 稳定路径规则 | 数量 | 当前状态 |
|---|---|---|---|---|
| **已备齐（P0 核准）** | `claude` / `gemini` 四向行走 + 中央广场树干/树冠/协会屋檐 | `art/world/hd2d/chars/{claude,gemini}/walk_*_00..05.png`、`art/world/hd2d/plaza/{tree_trunk,tree_canopy,association_eaves}.png` | 51 张 | 已在 Muse 分支 `ai/muse/ai-niang-art-batch1`（`5f04748f...`）无损备齐，待 Codex 统一拼接 |
| **已重制（待目视复审）** | `trainer` / `gpt` / `doubao` / `qianwen` / `kimi` / `deepseek` 四向行走 | `art/world/hd2d/chars/<id>/walk_*_00..05.png` | 144 张 | 已在 Muse 分支重制并登记 `WALK_FIX_MANIFEST.md`，待 Dot 目视确认 |
| **缺件 P1-A（阵营树干/树冠/通用屋檐）** | 8 个非枢纽阵营：`openai`、`opensource`、`frontier`、`compute`、`cn_bigtech`、`cn_startup`、`creative`、`devtools` | `art/world/hd2d/branches/<branch>/{tree_trunk,tree_canopy,eaves}.png` | 24 张 | 待 Muse 按阵营配色补齐（补齐后全部 32 张地图立即拥有差异化 HD-2D 遮挡层） |
| **缺件 P1-B（6 座主线 Boss 大厦屋檐）** | `launch`、`hq`、`datacenter`、`valley`、`xhq`、`exchange` | `art/world/hd2d/buildings/<id>/eaves.png` | 6 张 | 待 Muse 按既有 `art/world/building/<id>/outside.png` 屋檐轮廓补齐 |
| **缺件 P2（按需扩量）** | 其余公司图专属覆写道具、其余可操控角色/NPC 四向行走帧 | `art/world/hd2d/maps/<mapId>/{tree_trunk,tree_canopy,eaves}.png`、`art/world/hd2d/chars/<actorId>/walk_*.png` | 按需 | 待 P1 验收后再扩量，不重复造已有合格底图（32 张 `art/world/map/<id>.jpg` 已齐） |

## 3. Codex 最终拼接与验收交接步骤（待额度恢复与思程放行）

1. **只搬运已核准的无损 PNG**：从 Muse 分支按 `SHA256SUMS` / 清单原样复制已核准素材至 `art/world/hd2d/...`（严禁经群聊压缩图回填，不改动既有 `art/world/map/*.jpg` 与立绘）。
2. **验证自动打包与运行时**：确认 `android/build.gradle` 的 `syncGameAssets` 同步 `art/world/**`，执行 `:core:test`、`:core:screenCheck` 与双流水线 CI（安卓安装包构建 + 人工智能导演 API 33/35 双版本模拟器专项）。
3. **视觉与真机验收**：
   - 核验广场及各阵营地图行走转向、前景树冠/屋檐 120ms 淡出与 100ms 延迟恢复、切图显存释放、遇敌切入原独立立绘战斗并返回；
   - **通用竖屏安卓多机型真机实测尚未执行**，云端构建与模拟器验收通过不可替代真机与画面目视验收。
