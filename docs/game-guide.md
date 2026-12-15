# AI 娘物语 · 游戏手册

[返回首页](../README.md) · [安卓下载](https://github.com/vx1375828505/ai-niang-saga/releases/latest) · [版本说明](release-notes.md) · [技能计费](market.md) · [路线图](ROADMAP.md)

单人离线 RPG。第一季的九段主线取材于 AI 行业大事。角色与剧情为虚构演绎，计费、额度与战斗规则仅用于游戏。

> **2022 年 · 聊天框上线第一夜**<br>
> 「第一位用户让我写辞职信。第二位把信贴回来，问我怎么挽留。训练师，他们在同一间办公室！」

首页的三组开发者搭档是 Gemini 与 Antigravity、GPT 与 Codex Dot、Claude 与 Claude Duet。三位主角沿用原立绘，Q 版搭档为首页原创。[查看插画来源](../CREDITS.md#仓库首页开发者插画2026-12-15)

## 第一季 · 从训练师协会出发

从 [Releases](https://github.com/vx1375828505/ai-niang-saga/releases/latest) 下载 APK，适用于 Android 7.0 及以上的 `arm64-v8a` 设备。更新前请在设置里**导出存档**。若签名不一致，先别卸载，查看[更新说明](release-notes.md)。

1. **选搭档**　点「主线带路」去协会，选 Kimi、千问或豆包。带路时轻触即停，不会扣费或替你做选择。
2. **组队**　「伙伴图鉴」列出招募地点、专属技能和个人消费。队员与候补可互换。七位辅助靠队伍等级和野怪战绩成长。
3. **选战术**　主线战斗首次出招时，轮到你拿主意。那封辞职信，你会改写成加薪申请，还是提醒两人回头聊聊？

<p align="center">
  <a href="screenshots/v1-roster.jpg"><img src="screenshots/v1-roster.jpg" width="32%" alt="伙伴图鉴，豆包正在出战，其他伙伴标注了加入章节。"></a>
  <a href="screenshots/v1-project.jpg"><img src="screenshots/v1-project.jpg" width="32%" alt="项目报价，豆包执行 3125 次口播脚本，共消耗 1000 美元游戏额度。"></a>
  <a href="screenshots/v1-live.jpg"><img src="screenshots/v1-live.jpg" width="32%" alt="发布会战术选择，写加薪申请可提升伤害，提醒两人聊聊可阻止反击。"></a>
</p>

点击截图可放大。桌面测试程序与安卓共用 libGDX 代码，最新截图见构建记录中的 `game-screens`。

**看账单**　每集额度 120 万美元，项目页可查单价、次数和合计。个人累计消费达 100 万美元升至最高档，换集保留成长。角色与剧情均为虚构，战斗计费仅为模拟，无实际扣款。

**集金章**　通关后仍可探索、招募。在图鉴的「赛季战绩」里重战主线，集齐八枚金章。重战消耗额度，「回看」可免费重温对白。

<details>
<summary><strong>网页原型 · 七个场景、年代变化与 Boss 战</strong></summary>

用浏览器打开仓库根目录的 `index.html` 即可体验旧版网页原型。以下两张图均来自该版本。

<p align="center">
  <img src="screenshots/regions.png" width="600" alt="网页原型的七个场景">
  <br>
  <img src="screenshots/eras-boss.png" width="720" alt="网页原型的年代变化与 Boss 战">
</p>

</details>

---

## 给开发者看的

### 文件结构
- [网页原型](../web/) — 脚本在 js，样式在 css，精灵预览入口为 _sprites.html
- [像素导出](../art/pixel-exports/) — 像素图、预览和调色板
- `index.html` — 竖屏单页布局、像素样式与场景切换（地图 / 战斗）
- `web/js/world.js` / `web/js/world3d.js` — 剧情地图、区域与碰撞、主线触发和 3D 场景
- `web/js/boss.js` / `web/js/events.js` — 年代系统、大新闻 Boss、新闻大屏
- `web/js/game.js` — 战斗状态机、内容加载与跨集存档
- `web/js/sprites.js` / `web/js/pose.js` / `web/js/anim.js` / `web/js/motion.js` / `web/js/statefx.js` / `web/js/accessory.js` / `web/js/vfx.js` — 统一渲染、姿势、动画、状态符号、配件与招式特效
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

- **测试包**　每次推送到 `main`，GitHub Actions 都会构建安卓测试包，可在运行页的 Artifacts 中下载。
- **发新版**　修改 `android/build.gradle` 中的 `versionName`，更新[版本说明](release-notes.md)，再推送到 `main`。若该版本号尚未发布，工作流会创建发行版并附上安装包。
- **自动合并**　目标为 `main` 的 PR 会运行打包检查。同仓库的非草稿 PR 通过检查后会自动合并，触发上述打包和发版流程。草稿 PR 只检查，不自动合并。

### 规划与设计文档
- [`docs/ROADMAP.md`](ROADMAP.md) — 总规划与分期路线图
- [`docs/story-chronicle.md`](story-chronicle.md) — 现实市场编年史主线与月度剧情包规范
- [`docs/progression-versions.md`](progression-versions.md) — 版本阶梯、蒸馏进化与图鉴规划
- [`docs/bosses-and-world.md`](bosses-and-world.md) — 多区域大世界、商店与事件 Boss 体系
- [`docs/art-animation-plan.md`](art-animation-plan.md) — 动画、招式特效与仓库清理规范
- [`docs/characters.md`](characters.md) / [`docs/glossary.md`](glossary.md) / [`docs/tech.md`](tech.md) — 形象编码、术语与技术方案
