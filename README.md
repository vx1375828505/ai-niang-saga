<div align="center">

# AI 娘物语

**在 AI 市场的浪潮里，和你的搭档一起成长。**

[安卓下载](https://github.com/vx1375828505/ai-niang-saga/releases/latest) · [版本说明](docs/release-notes.md) · [技能与计费](docs/market.md) · [项目路线图](docs/ROADMAP.md)

</div>

单人、离线的 AI 行业编年史 RPG。安卓第一季有九段主线，取材于 AI 市场的真实变化。角色与剧情为虚构演绎，计费、额度与战斗规则仅用于游戏。

## ✦ 开发者档案

<p align="center">
  <img src="docs/team/developer-atelier.jpg" width="900" alt="从左至右：Gemini 与 Q 版 Antigravity，GPT 与 Q 版 Codex Dot，Claude 与 Q 版 Claude Duet。">
</p>

| 星轨观测室 | 银白画室 | 琥珀档案馆 |
| :---: | :---: | :---: |
| **Gemini** · **Antigravity** | **GPT** · **Codex Dot** | **Claude** · **Claude Duet** |

首页插画沿用游戏三位主角的立绘设定，Q 版为本页专属形象。画面是项目的虚构演绎，不是官方品牌形象。[查看素材来源](CREDITS.md#仓库首页开发者插画2026-12-15)

## 安卓版

[下载最新安卓测试包](https://github.com/vx1375828505/ai-niang-saga/releases/latest) · [版本说明](docs/release-notes.md) · [技能与计费](docs/market.md)

支持 Android 7.0 及以上的 arm64-v8a 设备。请优先从 Releases 下载；更新前在游戏里导出一份存档。若手机提示签名不一致，先别卸载旧版。

1. 点「主线带路」去协会，选择初始搭档。途中点屏幕就能停止，带路不会自动花钱或替玩家选择剧情。
2. 点「伙伴图鉴」看收服地点、专属技能和个人消费。打赢其他伙伴后可以在队伍与候补间交换。七位辅助靠队伍等级和野怪战绩成长。
3. 首次主线出招时可选战术。项目页可查看单价、执行次数与合计。每集额度 120 万美元，个人最高档 100 万美元，换集保留个人成长。
4. 在图鉴的「赛季战绩」里挑战已完成的主线，收集八枚金章。重战正常计费，「回看」只看互动对白，免费。
5. 第一季通关后仍可探索、招募、重战。后续故事跟进 AI 市场。

## 第一季画面

以下画面由桌面测试程序运行安卓共用的 libGDX 游戏代码截取。

<p>
  <img src="docs/screenshots/v1-roster.jpg" width="235" alt="伙伴图鉴">
  <img src="docs/screenshots/v1-project.jpg" width="235" alt="项目报价">
  <img src="docs/screenshots/v1-live.jpg" width="235" alt="发布会战术互动">
</p>

## 网页原型

旧网页版本保留在根目录，使用浏览器打开 index.html。以下截图为网页原型。安卓当前版本请以构建记录中的 game-screens 为准。

## 截图

7 个场景一览：

<img src="docs/screenshots/regions.png" width="600" alt="7 个场景一览">

年代变化与 Boss 战：

<img src="docs/screenshots/eras-boss.png" width="720" alt="年代与 Boss 战">

---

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
**PR 自动合并**：目标是 `main` 的 PR 也会跑打包检查；PR 不是草稿时，检查一通过就自动合并到 `main` 并触发上面的打包 / 发版。草稿 PR 只检查不合并。

### 规划与设计文档
- [`docs/ROADMAP.md`](docs/ROADMAP.md) — 总规划与分期路线图
- [`docs/story-chronicle.md`](docs/story-chronicle.md) — 现实市场编年史主线与月度剧情包规范
- [`docs/progression-versions.md`](docs/progression-versions.md) — 版本阶梯、蒸馏进化与图鉴规划
- [`docs/bosses-and-world.md`](docs/bosses-and-world.md) — 多区域大世界、商店与事件 Boss 体系
- [`docs/art-animation-plan.md`](docs/art-animation-plan.md) — 动画、招式特效与仓库清理规范
- [`docs/characters.md`](docs/characters.md) / [`docs/glossary.md`](docs/glossary.md) / [`docs/tech.md`](docs/tech.md) — 形象编码、术语与技术方案
