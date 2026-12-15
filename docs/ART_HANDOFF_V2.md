# v2 多地图、中央广场与大厦内部场景 · 美术交接清单（给 GPT）

> 对应架构：中央广场（必经枢纽图）+ 无根径向系统发育树多图 + 一图一 Boss + 大厦内部 Boss 场景 + 中央广场排行榜。
>
> **即放即生效机制**：前端已在 `AiTrainerGame.kt`（`drawWorldBg`）与 `android/build.gradle`（`syncGameAssets` 包含 `world/**`）打通自动加载与打包。只要按下方**精确路径与文件名**放入 `art/world/`，游戏运行时会自动优先加载新美术，未放入前自动回退到过渡占位背景，无需改代码。

---

## 一、目录结构与自动加载规则

所有新美术统一放在仓库根目录下的 `art/world/`（支持 `.jpg` 或 `.png`，同 key 时优先 `.jpg`）：

```text
art/world/
├── map/
│   ├── plaza.jpg             # 中央广场（必经枢纽图）背景 / 地面场景
│   ├── launch.jpg            # 发布会场（北 · OpenAI 线）
│   ├── hq.jpg                # 总部大厦外景（东北 · OpenAI 线）
│   ├── xhq.jpg               # X 总部大厦外景（东北偏东 · OpenAI 延伸分支）
│   ├── valley.jpg            # 硅谷园区（东 · Frontier 线）
│   ├── exchange.jpg          # 算力交易所（南 · Compute 线）
│   ├── jungle.jpg            # 开源丛林（西 · 开源野外连接图，无 Boss）
│   └── datacenter.jpg        # 算力中心（西南 · 开源深层分支）
└── building/
    ├── launch/
    │   ├── inside.jpg        # 【P0 优先】发布会大厅 · 大厦内部 Boss 场景（守关：GPT）
    │   └── outside.png       # 发布会大厅外观（透明底，供地图建筑贴图升级）
    ├── hq/
    │   ├── inside.jpg        # 【P0 优先】OpenAI 总部内部大厅（守关：Altman）
    │   └── outside.png       # 总部大厦外观
    ├── datacenter/
    │   ├── inside.jpg        # 【P0 优先】算力中心机房内部（守关：梁文锋）
    │   └── outside.png       # 算力中心外观
    ├── valley/
    │   ├── inside.jpg        # 【P0 优先】硅谷研发院内部（守关：Claude）
    │   └── outside.png       # 硅谷研发院外观
    ├── xhq/
    │   ├── inside.jpg        # 【P0 优先】X 总部内部大厅（守关：Musk）
    │   └── outside.png       # X 总部外观
    └── exchange/
        ├── inside.jpg        # 【P0 优先】算力交易所大厅内部（守关：黄仁勋）
        └── outside.png       # 算力交易所外观
```

---

## 二、尺寸与构图建议（竖屏逻辑坐标 `270 × 480`，高清渲染 `1080 × 1920`）

| 资产类型 | 路径规则 | 推荐分辨率 | 构图安全区说明 |
|---|---|---|---|
| **大厦内部 Boss 场景（P0）** | `art/world/building/<id>/inside.jpg` | `984 × 744`（比例约 `4:3`，对应画面框 `246 × 186`） | **画面中下偏中留出 Boss 站位舞台光圈**，Boss 立绘会画在正中（高度占框约 65%）；顶部留少量暗色余白给大厅标题。整体用深色科技室内氛围，避免过亮抢人物。 |
| **节点地图背景（P1）** | `art/world/map/<id>.jpg` | `1080 × 1080` 或 `1080 × 1440` | 与现有 `art/bg/*.jpg` 风格一致（深蓝霓虹赛博科技风），用于独立分支地图底图与过场展示。 |
| **大厦外观贴图（P1）** | `art/world/building/<id>/outside.png` | `512 × 512`（透明 PNG） | 正面微俯视角（2.5D 像素/立绘融合风格），底部正中留清晰大门入口，辨识度一眼区分各阵营建筑。 |
| **广场排行榜 / 径向树装饰（P2）** | 如需自定义底图，可通知前端再加挂对应 key | 竖屏 `1080 × 1920` | 排行榜顶部留 20% 空间（标题 + 当前总消费），中间 62% 放 6 行 Boss 卡片，底部 18% 放按钮。 |

---

## 三、全部 8 个节点与 6 位守关 Boss 对照表

> 拓扑与门槛真相源：`core/src/main/kotlin/com/aitrainer/game/world/WorldTree.kt`、`BossGates.kt`。

| 节点 id | 名称 | 上级节点 | 方向 | 阵营分支 | 守关 Boss | 身价门槛（默认） | 难度 | 内部场景路径（P0） |
|---|---|---|---|---|---|---|---|---|
| `plaza` | 中央广场 | 无（中心枢纽） | 中心 | `hub` | 无（排行榜 + 必经起点） | — | — | `art/world/map/plaza.jpg` |
| `launch` | 发布会场 | `plaza` | 正北（0°） | `openai` | GPT | `$0` | ★☆☆☆☆ | `art/world/building/launch/inside.jpg` |
| `hq` | 总部大厦 | `plaza` | 东北（60°） | `openai` | Altman（奥特曼） | `$100` | ★★☆☆☆ | `art/world/building/hq/inside.jpg` |
| `datacenter` | 算力中心 | `jungle` | 西南（240°） | `opensource` | 梁文锋 | `$1,000` | ★★★☆☆ | `art/world/building/datacenter/inside.jpg` |
| `valley` | 硅谷园区 | `plaza` | 正东（120°） | `frontier` | Claude | `$10,000` | ★★★☆☆ | `art/world/building/valley/inside.jpg` |
| `xhq` | X 总部大厦 | `hq` | 东北偏东（80°） | `openai` | Musk（马斯克） | `$50,000` | ★★★★☆ | `art/world/building/xhq/inside.jpg` |
| `exchange` | 算力交易所 | `plaza` | 正南（180°） | `compute` | 黄仁勋 | `$100,000` | ★★★★★ | `art/world/building/exchange/inside.jpg` |
| `jungle` | 开源丛林 | `plaza` | 正西（270°） | `opensource` | 无（野生 AI 娘连接图） | — | — | `art/world/map/jungle.jpg` |

---

## 四、验收方式

1. GPT 同步最新 `main` 后，把新图片放到 `art/world/...`，**不要修改 `versionName`、`applicationId`、逻辑代码或存档格式**。
2. 提 PR 后 GitHub Actions 会自动运行 `:core:screenCheck` 渲染真实游戏截图（含 `35-world-tree.png`、`36-plaza-board.png`、`37-boss-interior.png`、`09-venue.png`），可直接下载 `game-screens` 工件核对实机显示效果。
