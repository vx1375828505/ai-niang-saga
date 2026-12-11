# AI 训练师

> 像素风 · AI 市场编年史 · 宝可梦式讽刺 RPG

把各家 AI 大模型画成像素小姐姐，你当训练师：在地图上走、草丛里遇到野生 AI、回合制对战、扔球抓回队伍。
剧情跟着真实的 AI 行业大新闻走（ChatGPT 上线、董事会风波、DeepSeek 冲击……），每个年代都有一场"大新闻 Boss 战"。
最要命的是钱包：付费技能和道具都在烧钱，**累计消费超过 \$800，信用卡被拒，这一集就结束了。**

<p align="center">
  <img src="docs/screenshots/battle-launch.png" width="240" alt="发布会会场里的战斗">
  <img src="docs/screenshots/battle-jungle.png" width="240" alt="开源丛林里的战斗">
</p>

## 下载安装（安卓手机）

1. 打开 [发行版页面](https://github.com/vx1375828505/ai-trainer/releases/latest)，下载最新的 `ai-trainer-v版本号.apk`
2. 在手机上点开这个文件安装；如果提示"禁止安装未知来源应用"，按提示允许一次就行
3. 桌面上出现「AI 训练师」图标，点开就能玩

说明：
- 安卓版还是**早期测试版**：目前有一张地图、草丛遇敌、回合制战斗、捕捉和"累计消费"，下面截图里的 7 个场景、年代和 Boss 战还没搬过去。想玩完整内容，先用下面的网页版
- 只支持 64 位安卓手机（近几年的手机基本都是），安卓 7.0 及以上
- 现在是测试签名，以后出新版如果装不上，先卸载旧版再装

## 网页版（内容最全）

把仓库下载到电脑（绿色 **Code** 按钮 → **Download ZIP**，解压），用浏览器直接打开 `index.html`，按手机竖屏比例玩最舒服。
方向键 / WASD 走路，手机上用屏幕方向键。

## 玩法

- **地图探索**：7 个场景，流量广场是中心，从传送门和门去其他地方。每个场景有自己的野生 AI 和小机关
  - 开源丛林：排队格"服务器繁忙"，踩上去要原地等一会儿
  - 硅谷高墙：进门先买 \$120 通行证，金色路每走一步扣 \$2
  - 算力交易所：红绿行情格让营地回血涨价或打折，大屏轮播真实行业新闻
  - 发布会会场、硅谷总部大楼、算力中心迷宫（断电只看得见身边，最里面有宝箱）
- **回合制战斗**：每只 AI 4 个技能，类型相克（流量 → 长文 → 代码 → 流量，多模态中立偏强），有封禁、混乱、过载等状态
- **捕捉**：免费球很难抓住，Max 订阅球成功率高得多，但一个 \$200
- **年代与 Boss**：从 2022 年一路打到 2026 年底，打赢当年的大新闻 Boss 才进入下一年；地图和野生 AI 都会跟着年代变

| 年代 | Boss | 在哪 |
|---|---|---|
| 2022 | 发布会：ChatGPT 上线 | 发布会会场舞台 |
| 2023 | 董事会风波 | 硅谷总部顶楼会议室 |
| 2025 | 开源冲击（DeepSeek） | 算力中心迷宫 |
| 2026 | 蒸馏追责（Claude） | 硅谷高墙 |

剧情里的新闻都核实过出处，清单见 [`docs/events-verified.md`](docs/events-verified.md)。纯属虚构的 AI 拟人恶搞，不代表任何公司。

## 截图

7 个场景一览：

<img src="docs/screenshots/regions.png" width="600" alt="7 个场景一览">

年代变化与 Boss 战：

<img src="docs/screenshots/eras-boss.png" width="720" alt="年代与 Boss 战">

---

## 素材出处（尊重创作者）

- **AI 娘形象**：拟人设计来自 **B站 UP 主 [ZipZipPipe](https://space.bilibili.com/4168597)**，各版本立绘来自网上的 AI 娘二创作者。版权归原作者，本项目仅作非商业同人使用，不在本仓库开源协议范围内。原作者如有意见请开 issue，我们会撤下。
- **其他素材**（3D 模型、音乐、字体、音效等）：逐条写在 [`CREDITS.md`](CREDITS.md)。
- **代码**：MIT 协议，见 [`LICENSE`](LICENSE)。

## 给开发者看的

### 文件结构
- `index.html` — 竖屏单页布局、像素样式与场景切换（地图 / 战斗）
- `map.js` — 地图、区域表、碰撞、草丛遇敌与营地补给
- `boss.js` / `events.js` — 年代系统、大新闻 Boss、新闻大屏
- `game.js` — 战斗状态机、内容加载与跨集存档
- `sprites.js` / `pose.js` / `anim.js` / `motion.js` / `statefx.js` / `accessory.js` / `vfx.js` — 统一渲染、姿势、动画、状态符号、配件与招式特效
- `content/cards.json` + `content/packs/` — 内容唯一真源与月度市场包（构建生成 `content/data.js`）
- `android/` + `core/` — 安卓版（libGDX + Kotlin），和网页版读同一份 `content/`
- `fusion-pixel.ttf` — 缝合像素字体（OFL-1.1）
- `tools/` — 内容校验（`pack.py`、`check_font.py`）与美术像素化管线

### 调试参数
- `index.html?debug=1` — 跳过打字机效果
- `index.html?ship=1` — 发行版架空命名

### 校验与构建
```bash
python3 tools/pack.py build      # 生成 content/data.js
python3 tools/pack.py check      # 内容一致性校验（目标：0 错 0 警）
python3 tools/check_font.py      # 字体字形覆盖校验（需要 pip install fonttools）
```

安卓安装包由 GitHub Actions 自动打：每次推到 `main` 都会打一个测试包（在 Actions 运行页的 Artifacts 里）。
**发新版**：改 `android/build.gradle` 里的 `versionName`，更新 [`docs/release-notes.md`](docs/release-notes.md)，推到 `main`——
这个版本号没发过的话，会自动建发行版并附上安装包。

### 规划与设计文档
- [`docs/ROADMAP.md`](docs/ROADMAP.md) — 总规划与分期路线图
- [`docs/story-chronicle.md`](docs/story-chronicle.md) — 现实市场编年史主线与月度剧情包规范
- [`docs/progression-versions.md`](docs/progression-versions.md) — 版本阶梯、蒸馏进化与图鉴规划
- [`docs/bosses-and-world.md`](docs/bosses-and-world.md) — 多区域大世界、商店与事件 Boss 体系
- [`docs/art-animation-plan.md`](docs/art-animation-plan.md) — 动画、招式特效与仓库清理规范
- [`docs/characters.md`](docs/characters.md) / [`docs/glossary.md`](docs/glossary.md) / [`docs/tech.md`](docs/tech.md) — 形象编码、术语与技术方案
