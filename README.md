# AI 训练师

> 像素风 · AI 市场编年史 · 宝可梦式讽刺 RPG（引擎 v0.3+ / M1）

把中国用户与 AI 大模型的真实关系做成无限连载的像素 RPG：没有固定“最终 Boss”，剧情、模型版本号与热点事件跟着现实 AI 市场持续追更。

## 现在能玩的
直接用浏览器打开 `index.html`（手机竖屏 9:16）：
- 调试跳过打字机：`index.html?debug=1`
- 发行版架空命名：`index.html?ship=1`

核心闭环：
- **地图探索**：14×20 瓦片地图（方向键 / WASD / 触屏方向键）、草丛遇敌、营地补给（\$30/只）、碰撞微震反馈
- **回合制战斗**：4 技能、类型相克（流量 → 长文 → 代码 → 流量，多模态中立偏强）、状态异常（封禁 / 混乱 / 过载）、捕捉与援军换人
- **累计消费**：付费技能持续烧钱，超过 \$800 触发「信用卡拒绝」结局
- **统一像素演出**：全角色 128×128 脚底锚点统一渲染、切姿势果冻弹性、全员状态符号、像素招式特效层（`vfx.js`）
- **DLC 内容包**：`content/cards.json` 为唯一真源，`content/packs/mkt-YYYY-MM/` 按月扩展新卡与市场剧情

## 核心文件结构
- `index.html` — 竖屏单页布局、像素样式与场景切换（地图 / 战斗）
- `map.js` — 地图探索、碰撞反馈、草丛遇敌与营地补给
- `game.js` — 战斗状态机、内容加载与跨集存档
- `sprites.js` / `pose.js` / `anim.js` / `motion.js` / `statefx.js` / `accessory.js` / `vfx.js` — 统一渲染、姿势、逐帧动画、变换补间、状态符号、配件与招式特效层
- `content/cards.json` + `content/packs/` — 内容唯一真源与月度市场包（构建生成 `content/data.js`）
- `fusion-pixel.ttf` — 缝合像素字体（OFL-1.1）
- `tools/` — 构建校验（`pack.py`、`check_font.py`）与美术像素化管线（`chibi2pixel.py`、`pet2pixel.py`）

## 规划与设计文档
- [`docs/ROADMAP.md`](docs/ROADMAP.md) — 总规划与 M1–M4 分期路线图
- [`docs/story-chronicle.md`](docs/story-chronicle.md) — 现实市场编年史主线与月度剧情包规范
- [`docs/progression-versions.md`](docs/progression-versions.md) — 真实版本阶梯、蒸馏进化与图鉴规划
- [`docs/bosses-and-world.md`](docs/bosses-and-world.md) — 多区域大世界、商店与科技大佬事件 Boss 体系
- [`docs/art-animation-plan.md`](docs/art-animation-plan.md) — 动画底层修复、招式特效与仓库清理规范
- [`docs/characters.md`](docs/characters.md) / [`docs/glossary.md`](docs/glossary.md) / [`docs/tech.md`](docs/tech.md) — 形象编码、五语术语与双轨技术方案

## 校验与构建
```bash
python3 tools/pack.py build      # 生成 content/data.js
python3 tools/pack.py check      # 内容一致性校验（目标：0 错 0 警）
python3 tools/check_font.py      # 字体字形覆盖校验（目标：缺字 0）
```