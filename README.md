# AI 训练师

> 像素风 · AI 市场拟人 · 卡牌对战 demo v0.2

参考：抖音像素短剧《野生的 Claude 又出现了！》第 2/3 集。

## 现在能玩的
打开 `index.html` 即可（手机竖屏 9:16）。

- **回合制对战**：战斗 / 背包 / 交换 / 逃跑
- **4 技能**：名字全部是真实产品话术（AI生成视频、甜妹语音、全网推流、免费不限量 / 超长上下文、全网搜索、开源权重、流量压制 / 多模态输入、视频生成、全家桶、账号封禁 / 深度思考、长文写作、对齐说教）
- **类型相克**：流量 → 长文 → 代码 → 流量，多模态中立偏强
- **状态**：封禁（跳过一回合）、混乱（自己掉血）、过载（持续掉血）
- **道具**：免费球 ×7（$0，抓不住）、Max订阅球 ×1（$200，大小姐专用）、仅退款（倒扣 $80）
- **累计消费** = 分数 + 倒计时：Claude 每出一招都在烧你的钱，超过 $800 信用卡拒绝 → 结局
- **三只援军**：第 3 回合千问、第 6 回合 Gemini、第 9 回合 DeepSeek；豆包倒下也会有下一只顶上
- **四个结局**：捕捉成功 / 全员封禁 / 信用卡拒绝 / 跑掉
- 打光 Claude 的 1000 血它会"连夜发布新版"满血复活（打不死的梗）

## 文件
- `index.html` — 布局 + 全部样式（像素字体、信息卡、对话框、菜单）
- `sprites.js` — 五个角色立绘（程序化点阵 + 统一描边，20×20）
- `game.js` — 数据表（SPECIES / ITEMS / CHART）+ 战斗引擎 + 剧情
- `fusion-pixel.ttf` — 缝合像素字体（OFL-1.1，可商用，需保留许可证）
- `_sprites.html` — 立绘预览页（改 art 时开这个）

## 调参入口
- 数值：`game.js` 里 `SPECIES` 的 `base`（hp/atk/df）和 `pw`
- 伤害：`calcDmg()` 的 `0.8` 系数
- 捕捉率：`useItem()` 里 `p`
- 剧情节点：`REINFORCE`（第几回合谁来）与 `storyBeat()`

## 内容架构（M0 已完成）

`content/cards.json` 是唯一真源 → `python3 tools/build_content.py build` 生成 `content/data.js` 供 Web 版读；Android 版直接读同一份 JSON。
校验：`build_content.py check`（引用自洽＋相克表完整＋locale key 一致）＝ **0 错**；`check_font.py`（字体覆盖）＝ **缺字 0**。

## 文档
- [`docs/characters.md`](docs/characters.md) — 形象编码表 ＋ 20 张卡（发色＝阵营、瞳色＝能力、鞋＝分发距离、价签＝定价、现金＝血量）
- [`docs/tech.md`](docs/tech.md) — 技术方案：双轨（Web 验证 ＋ Android/libGDX）、minSdk 24、五语 i18n、字体实测、发行合规
- [`docs/glossary.md`](docs/glossary.md) — 术语表（专名层不译／事实层直译／**梗层禁止翻译，每语言重写**）
- [`tools/check_font.py`](tools/check_font.py) — 字体覆盖检查：当前 1,027 字形全覆盖，子集化 **170KB**

## 下一步（待拍板）
1. 平台：网页（现状）/ 打包安卓 / 微信小游戏
2. 素材：继续程序化像素 / 找 AI 生成立绘 / 请画师
3. 深度：只做一集演出 / 做成可养成收集（多角色、关卡、图鉴）