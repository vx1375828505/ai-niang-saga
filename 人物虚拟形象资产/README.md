# 人物虚拟形象资产

项目所有原图、设定稿和美术工程都在这里，**按角色分文件夹**。这里的文件不进安卓包；游戏实际加载的图在仓库根目录的 `art/`，每个角色在游戏里用了哪些图见 [游戏内文件索引](游戏内文件索引.md)。

## 文件夹

| 文件夹 | 放什么 |
|---|---|
| [AI娘/](AI娘/) | 29 位 AI 娘，一人一个文件夹，文件夹名就是角色名。图包来源见 [AI娘/图包来源说明.md](AI娘/图包来源说明.md) |
| [AI老板/](AI老板/) | 10 位真人公司老板立绘，一人一个文件夹 |
| [多角色合集/](多角色合集/) | 一张图里有好几个角色的对照图、Q 版设定集封面 |
| [开发团队形象/](开发团队形象/) | 首页用的开发者 Q 版：Antigravity、Claude Duet、Codex Dot 和合图 `q.png`（不是游戏角色） |
| [场景/](场景/) | 大厦内景、地图物件、地图原画、大厦招牌、首页背景（星空城市、工作室、站台） |
| [特效/](特效/) | 战斗特效原画（蓄力、命中、大招）、天气（雨雪雷风） |
| [界面/](界面/) | 二次元界面底图（大厅、广场看板、世界树）、首页标题与花藤 |
| [审图校样/](审图校样/) | 拼好的审图校样图，只用来看效果 |
| [制作工程/](制作工程/) | 出图提示词以外的脚本和说明：[世界美术](制作工程/世界美术/README.md)（GPT 12-15 那批的总说明、制图脚本、`images.sha256`） |
| [网络参考图/](网络参考图/) | 网上找的同人参考图，按角色分（不是我们画的，不进游戏），来源见 [README](网络参考图/README.md) |
| [首页网站/](首页网站/) | 仓库首页用的主视觉、设计规划、排版源码和两版成图（不进游戏）；首页的背景和标题花藤已分到 `场景/`、`界面/` |

## 新图放哪里（给画图和前端的约定）

1. 某一个角色的图：放进 `AI娘/<角色名>/` 或 `AI老板/<名字>/`，文件名写清是什么，比如 `Q版.png`、`中形态立绘.png`、`三视图.jpg`。不要再建按日期命名的大包。
2. 新角色：照游戏里的显示名新建文件夹，并在下面的表里加一行。
3. 不属于某个角色的图：放进上面对应的分类文件夹：场景进 `场景/`，特效进 `特效/`，界面进 `界面/`，审图拼图进 `审图校样/`，脚本进 `制作工程/`。分类里再按主题建子文件夹，比如 `特效/粒子/`。
4. 游戏要加载的成品图仍然放 `art/`（立绘 `art/hd/`，特效 `art/vfx/`，世界和界面 `art/world/`），并更新 `art/images.sha256`。

## AI 娘

| 文件夹 | 游戏 id | 原图 |
|---|---|---|
| [Claude](AI娘/Claude/) | `claude` | Q版抱书.jpeg、Q版设定集.jpg、女仆设定.jpeg、贵族长裙三视图.jpeg、贵族长裙立绘.jpeg、贵族长裙立绘_抠图.png |
| [GPT](AI娘/GPT/) | `gpt` | Q版设定集.jpg、三视图.jpg、三视图_Q版_截图.jpg、三视图_截图.jpg、主立绘.webp、主立绘_抠图.png |
| [Gemini](AI娘/Gemini/) | `gemini` | Q版设定集.jpg、三视图.jpg、主立绘.webp、主立绘_抠图.png |
| [DeepSeek](AI娘/DeepSeek/) | `deepseek` | Q版设定集.jpg、三视图.jpg、主立绘.webp |
| [Kimi](AI娘/Kimi/) | `kimi` | Q版设定集.jpg、三视图.jpg、主立绘.webp、设定图_截图.jpg、贴纸Q版.webp、长袍抱书立绘.jpeg |
| [千问](AI娘/%E5%8D%83%E9%97%AE/) | `qianwen / qwen` | Q版设定集.jpg、三视图.jpg、主立绘.webp、人偶师全设定图.png、贴纸Q版.webp |
| [豆包](AI娘/%E8%B1%86%E5%8C%85/) | `doubao` | 三视图_字节Seed.jpg、主立绘.webp |
| [Grok](AI娘/Grok/) | `grok` | Q版设定集.jpg、三视图.jpg、主立绘.webp |
| [GLM](AI娘/GLM/) | `glm / wolf` | Q版_困困.png、Q版设定集.jpg、三视图.jpg、主立绘.webp |
| [MiniMax](AI娘/MiniMax/) | `minimax` | MiniMax娘 · 奇幻三视图.png、MiniMax娘 · 奇幻侧 · 小形态立绘.png、MiniMax娘 · 科技三视图.png、MiniMax娘 · 科技侧 · Q版.png、MiniMax娘 · 科技侧 · 中形态立绘.png、MiniMax娘 · 科技侧 · 大形态立绘.png、MiniMax娘 · 科技侧 · 小形态立绘.png、三视图.jpg、主立绘.webp |
| [MiMo](AI娘/MiMo/) | `mimo` | MiMo兔娘三视图设定稿.png、MiMo娘 · 奇幻三视图.png、MiMo娘 · 奇幻侧 · 中形态立绘.png、MiMo娘 · 奇幻侧 · 大形态立绘.png、MiMo娘 · 奇幻侧 · 小形态立绘.png、MiMo娘 · 科技三视图.png、MiMo娘 · 科技侧 · 中形态立绘.png、MiMo娘 · 科技侧 · 大形态立绘.png、MiMo娘 · 科技侧 · 小形态立绘.png、MiMo娘橙黑魔女三视图.png、三视图.jpg、主立绘.webp |
| [阶跃星辰](AI娘/%E9%98%B6%E8%B7%83%E6%98%9F%E8%BE%B0/) | `stepfun` | Q版.webp、三视图.jpg、主立绘.webp |
| [文心](AI娘/%E6%96%87%E5%BF%83/) | `ernie / wenxin` | 三视图.jpg |
| [混元](AI娘/%E6%B7%B7%E5%85%83/) | `hunyuan / yuanbao` | 三视图.jpg |
| [百灵](AI娘/%E7%99%BE%E7%81%B5/) | `ling` | 三视图.jpg |
| [Llama](AI娘/Llama/) | `llama` | 三视图.jpg |
| [LongCat](AI娘/LongCat/) | `longcat` | 三视图.jpg |
| [云知声](AI娘/%E4%BA%91%E7%9F%A5%E5%A3%B0/) | `unisound` | 三视图.jpg |
| [Cohere](AI娘/Cohere/) | `cohere` | 三视图.jpg |
| [Mistral](AI娘/Mistral/) | `mistral` | Q版设定集.jpg、三视图.jpg |
| [Cursor](AI娘/Cursor/) | `cursor` | 三视图.jpg |
| [Nemotron](AI娘/Nemotron/) | `nemotron` | 三视图.jpg |
| [RWKV](AI娘/RWKV/) | `rwkv` | 三视图.jpg |
| [ComfyUI](AI娘/ComfyUI/) | `comfyui` | 三视图.jpg |
| [Ollama](AI娘/Ollama/) | `ollama` | 三视图.jpg |
| [MOSS](AI娘/MOSS/) | `moss` | 三视图.jpg |
| [Suno](AI娘/Suno/) | `suno` | 三视图.jpg |
| [Stability](AI娘/Stability/) | `stability` | 三视图.jpg |
| [昇腾](AI娘/%E6%98%87%E8%85%BE/) | `ascend` | 三视图.jpg |

## AI 老板

| 文件夹 | 游戏 id | 公司 | 原图 |
|---|---|---|---|
| [黄仁勋](AI老板/%E9%BB%84%E4%BB%81%E5%8B%8B/) | `jensen` | 英伟达 | 立绘.png |
| [桑达尔·皮查伊](AI老板/%E6%A1%91%E8%BE%BE%E5%B0%94%C2%B7%E7%9A%AE%E6%9F%A5%E4%BC%8A/) | `pichai` | Google | 侧身立绘.png、立绘.png |
| [埃隆·马斯克](AI老板/%E5%9F%83%E9%9A%86%C2%B7%E9%A9%AC%E6%96%AF%E5%85%8B/) | `musk` | xAI / SpaceX | 立绘.png |
| [萨姆·奥特曼](AI老板/%E8%90%A8%E5%A7%86%C2%B7%E5%A5%A5%E7%89%B9%E6%9B%BC/) | `altman` | OpenAI | 立绘.png |
| [达里奥·阿莫迪](AI老板/%E8%BE%BE%E9%87%8C%E5%A5%A5%C2%B7%E9%98%BF%E8%8E%AB%E8%BF%AA/) | `amodei` | Anthropic | 立绘.png |
| [梁文锋](AI老板/%E6%A2%81%E6%96%87%E9%94%8B/) | `liang` | DeepSeek | 立绘.png |
| [tang（待确认）](AI老板/tang%EF%BC%88%E5%BE%85%E7%A1%AE%E8%AE%A4%EF%BC%89/) | `tang` | 待确认 | 立绘.png |
| [wu（待确认）](AI老板/wu%EF%BC%88%E5%BE%85%E7%A1%AE%E8%AE%A4%EF%BC%89/) | `wu` | 待确认 | 立绘.png |
| [yan（待确认）](AI老板/yan%EF%BC%88%E5%BE%85%E7%A1%AE%E8%AE%A4%EF%BC%89/) | `yan` | 待确认 | 立绘.png |
| [yang（待确认）](AI老板/yang%EF%BC%88%E5%BE%85%E7%A1%AE%E8%AE%A4%EF%BC%89/) | `yang` | 待确认 | 立绘.png |

标「待确认」的 4 位（`boss_tang`、`boss_wu`、`boss_yan`、`boss_yang`）仓库里没有写是谁，先用游戏文件名命名，确认后改成真名。真人肖像只当新闻 Boss 用，正式上架前要确认肖像权（见 `CREDITS.md`）。

## 未筛选的原图和备用动作

- [备用动作索引](备用动作索引.md) 按角色、形态和野怪种类查找动作，记录原始编号、生成目标、尺寸和模型。
- [历史原图与制作稿索引](原图归档索引.md) 保留初稿、重画、道具、场景、特效和审图校样的来源。标记为已废弃或待返工的文件只供追溯。

以上目录仅存放候选素材。挑选后再按现有流程处理透明背景、检查动作连贯性并单独接入游戏。
