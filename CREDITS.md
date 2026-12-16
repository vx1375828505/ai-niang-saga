# 素材来源（CREDITS）

本游戏用到的第三方素材。只用 CC0 或明确允许商用的素材，每一项都写清来源和许可。

## 仓库首页开发者插画（2026-12-15）

- 首页图片位于 `docs/team/`，横版与 `-mobile` 竖版分别为桌面和窄屏排版。仅用于仓库展示，未加入安卓包。开发者形象是项目的虚构演绎，与官方无关。
- 开场 `prologue` 根据游戏原立绘 `art/hd/gemini_v2.png` 改绘；结尾 `download` 还参照 `art/hd/gpt_v2.png`、`art/hd/claude_noble.png`。这三张原图的来源见下文「素材包」。
- `team` 直接采用以上三张游戏原立绘，分别与首页原创 Q 版 Antigravity、Codex Dot、Claude Duet 同框。`live` 也使用了 GPT 原立绘。
- `story`、`roster`、`live`、`project` 是剧情与玩法介绍。三张游戏截图来自 `docs/screenshots/v1-*.jpg`，由运行安卓共用 libGDX 代码的桌面测试程序截取。背景插画并非游戏实机画面。
- 使用 OpenAI 内置图像生成工具创作开场与结尾插画、标题标志、Q 版、场景和花藤装饰，随后在本地排版合成，包括 `release`、`market`、`roadmap`、`guide` 四个图形入口。旧稿 `developer-atelier.jpg` 由 GPT（Dot）使用 OpenAI 图像生成工具参照上述立绘创作。

## 安卓版发布会封面（2026-12-13）

`art/bg/premiere.jpg` 使用 OpenAI 图像生成工具为本作创作。画面为虚构的 AI 产品发布会，三名会场人物仅用于封面。

## AI 娘新造型（2026-12-11，来自「AI 娘图包 20261211」）

都是 Agnes 用 Google Gemini 生成的，基于 B站 UP 主 ZipZipPipe 的 AI娘设定（二创）。原图在 `art/hd/src/girls/<名字>/gemini_*.jpg`，抠成透明立绘后放 `art/hd/`。Kimi 长袍那张的原件是图包里的 `1796980194212.jpeg`（12-16 起在 `人物虚拟形象资产/AI娘/Kimi/长袍抱书立绘.jpeg`），其余 6 张是从 Gemini 对话长截图里裁出来的（长截图 12-11 已从图包删掉，裁好的原图在 `art/hd/src/girls/`）。

`art/hd_android/` 是安卓版用的缩小版（`tools/make_android_hd.py` 从 `art/hd/` 自动生成：裁边、缩到 420 像素高、256 色），来源和 `art/hd/` 同名文件一样。

| 角色 | 文件 | 造型 | 来源 |
|---|---|---|---|
| Kimi | `art/hd/kimi_v3.png` | 银发、白蓝长袍、抱书 | Google Gemini 生成，基于 ZipZipPipe 的 AI娘设定 |
| Kimi | `art/hd/kimi_v4.png` | 水手服、月亮法杖 | 同上 |
| 千问 | `art/hd/qianwen_v3.png` | 紫发、白色科技夹克、拿平板（没有礼帽和折扇） | 同上 |
| Grok | `art/hd/grok_v3.png` | 金发双马尾、皮夹克、X 字大斧 | 同上 |
| GLM | `art/hd/glm_v3.png` | 狼耳狼尾、书卷长外套、拿书 | 同上 |
| MiniMax | `art/hd/minimax_v2.png` | Q 版：贝雷帽、黄外套、放大镜 | 同上 |
| MiniMax | `art/hd/minimax_v3.png` | 贝雷帽、牛仔外套、挎包 | 同上 |

这批图非商用同人使用、不随 MIT 开放；原作者有意见就撤下。

## 豆包第 3 个造型（2026-12-11）

| 角色 | 文件 | 造型 | 来源 |
|---|---|---|---|
| 豆包 | `art/hd/doubao_v3.png` | 黄色 3D 圆滚滚、白肚皮、黑色短发、捧着肚子大笑 | 抖音视频截图，原作者未知（Agnes 12-11 提供）；原图 `art/hd/src/girls/doubao/douyin_yellow.jpg`，去掉楼梯背景后抠成透明图 |

原图只有 463×679，抠出来 297×577，比其他立绘小，放大会糊。同样非商用同人使用、不随 MIT 开放；找到原作者后补上署名，原作者有意见就撤下。

## AI 娘图包全部角色（2026-12-11）

Agnes 12-11 定：图包（原 `人物虚拟形象资产/ai娘图包_20261211/`，12-16 起按角色分在 `人物虚拟形象资产/AI娘/<角色名>/` 和 `人物虚拟形象资产/AI老板/<名字>/`）全部作为游戏角色资产。原图和立绘的对照见 `人物虚拟形象资产/AI娘/图包来源说明.md`。都是非商用同人使用、不随 MIT 开放，原作者有意见就撤下；正式发行前要找作者授权。

| 立绘 | 角色 | 原设计 / 作者 |
|---|---|---|
| `art/hd/{gpt,gemini,deepseek,kimi,qianwen,grok,glm,doubao}_v2.png`、`gpt_v3.png`、`grok.png`、`minimax.png`、`claude_noble.png`、`claude_maid.png` | 现有 AI 娘 | B站 UP 主 ZipZipPipe 的 AI 娘设定及二创，具体画图的人没记录 |
| `art/hd/{stepfun,ernie,hunyuan,ling,llama,longcat,unisound,cohere,mistral,mimo_v2,cursor,nemotron,rwkv,comfyui,ollama,moss,suno,stability,ascend}.png` | 19 个新角色（阶跃星辰、文心、混元、百灵、Llama、LongCat、云知声 U2、Cohere、Mistral、MiMo、Cursor、Nemotron、RWKV、ComfyUI、Ollama、MOSS、Suno、Stability AI、昇腾） | 和现有 AI 娘同一批三视图，多半是 ZipZipPipe 的 AI 娘设定或其二创，具体画图的人没记录；取最左边正面 |
| `art/hd/mimo.png`、`mimo_tech_{s,m,l}.png`、`mimo_fantasy_{s,m,l}.png`、`mimo_bunny.png`、`stepfun_q.png`、`minimax_tech_{q,s,m,l}.png`、`minimax_fantasy_s.png` | MiMo、阶跃 Q 版、章鱼 MiniMax | 图上水印 pixiv 72492206（画师名被截掉），抠图时去掉了水印。`mimo.png`、`mimo_bunny.png` 原图没有水印，出处没记录，设计和这套一样 |
| `art/hd/stepfun_v2.png` | 阶跃星辰 | 出处没记录 |
| `art/hd/qianwen_puppeteer.png` | 千问 人偶师 | 出处没记录（设定图英文标「Qwen The Young Lady Dollmaker & Puppet Master」） |
| `art/hd/qianwen_sticker.png`、`kimi_sticker.png` | 千问、Kimi 贴纸 Q 版 | 出处没记录 |
| `art/hd/boss_*.png`（11 张） | 真人 Boss | 用户 12-10 提供的插画，画的是真人：只当新闻 Boss 用，正式上架前要确认肖像权 |

## 素材包

| 素材包 | 作者 | 许可 | 下载地址 | 用在哪 |
|---|---|---|---|---|
| Tiny Town 1.1 | Kenney (kenney.nl) | CC0 | https://opengameart.org/content/tiny-town （原站 https://kenney.nl/assets/tiny-town ） | 样图 A 的草地和树（`docs/mockups/a/field.png`）；计划用于地图瓦片 |
| UI Pack - Pixel Adventure 2.0 | Kenney | CC0 | https://opengameart.org/content/ui-pack-pixel-adventure | 样图 A 的面板边框（`docs/mockups/a/panel*.png`） |
| UI Pack 2.0（含 Kenney Future 字体） | Kenney | CC0 | https://opengameart.org/content/ui-pack | 战斗数字字体（`art/fonts/KenneyFuture.ttf`） |
| UI Pack: Sci-fi 2.0 | Kenney | CC0 | https://opengameart.org/content/ui-pack-sci-fi | 备用（选 B 风格时用） |
| Tiny Dungeon 1.0 | Kenney | CC0 | https://opengameart.org/content/tiny-dungeon | 备用（室内/机房场景） |
| Tiny Battle 1.0 | Kenney | CC0 | https://opengameart.org/content/tiny-battle | 备用 |
| RPG Urban Pack 1.0 | Kenney | CC0 | https://opengameart.org/content/rpg-urban-pack | 备用（城市/公司场景） |
| Interface Sounds 1.0 | Kenney | CC0 | https://opengameart.org/content/interface-sounds | 备用（按钮音效） |
| Sci-fi Sounds | Kenney | CC0 | https://opengameart.org/content/sci-fi-sounds | 备用（招式音效） |
| Warped City 2（cyberpunk city 2） | Luis Zuno (ansimuz) | CC0 / 公共领域 | https://opengameart.org/content/warped-city-2 | 高清样图 1 的城市背景（`docs/mockups/hd/n_*.png`） |
| Warped City | Luis Zuno (ansimuz) | CC0 / 公共领域 | https://opengameart.org/content/warped-city | 备用 |
| Magic Cliffs Environment | Luis Zuno (ansimuz) | CC0 / 公共领域 | https://opengameart.org/content/magic-cliffs-environment | 高清样图 2 的天空/云/海/远山（`docs/mockups/hd/f_*.png`） |
| Mountain at Dusk / Parallax Forest | Luis Zuno (ansimuz) | CC0 | https://opengameart.org/content/mountain-at-dusk-background ， https://opengameart.org/content/forest-background | 备用 |
| Backgrounds（10 张手绘战斗背景） | Nidhoggn | CC0 | https://opengameart.org/content/backgrounds-3 | 战斗背景（`art/bg/*.jpg`）和演示（`docs/mockups/demo/bb_*.jpg`） |
| Fantasy Background | titi_son | CC0 | https://opengameart.org/node/13568 | 算力中心战斗背景（`art/bg/datacenter.jpg`） |
| Racing Pack | Kenney | CC0 | https://opengameart.org/content/racing-pack （原站 https://kenney.nl/assets/racing-pack ） | 剧情大地图上的树、帐篷、看台、石头、油桶（`art/world/*.png`） |
| Fantasy RPG Background | AliHamieh | CC0 | https://opengameart.org/node/156320 | 备用 |
| Furniture Kit | Kenney | CC0 | https://opengameart.org/content/furniture-kit （原站 https://kenney.nl/assets/furniture-kit ） | 主角房间的 3D 家具、墙、地板（`art/3d/src/furniture/`，打包进 `art/3d/models-room.js`） |
| City Kit (Commercial) 2.1 | Kenney | CC0 | https://opengameart.org/content/city-kit-commercial （原站 https://kenney.nl/assets/city-kit-commercial ） | 3D 夜景地图的楼（`art/3d/src/city/`，打包进 `art/3d/models-city.js`） |
| Blocky Characters 2.0 | Kenney | CC0 | https://opengameart.org/content/blocky-characters （原站 https://kenney.nl/assets/blocky-characters ） | 主角的 3D 形象和走路/待机等动作（`art/3d/src/chars/`，打包进 `art/3d/models-room.js`） |
| three.js r147 | three.js authors | MIT | https://github.com/mrdoob/three.js （npm `three@0.147.0`） | 3D 渲染（`lib/three.min.js`、`lib/three-extras.js`：GLTF/OBJ/MTL 加载、骨骼动画克隆、辉光后期） |

CC0 = 作者放弃全部权利，个人/商业都能用，不需要署名（这里仍然写上，方便查）。每个包里的 `License.txt` 原文写的是：
"License: (Creative Commons Zero, CC0) … This content is free to use in personal, educational and commercial projects."

项目自己的素材：AI 角色立绘、真人 Q 版像素形象（`tools/make_people.py`）、背景音乐（`tools/make_bgm.py`）、玩家小人（`PlayerLook.kt` / `player.js`）都是本项目原创。
字体 `fusion-pixel.ttf`：缝合像素字体，SIL OFL 1.1（可商用）。

**角色高清立绘**：高清样图里的 AI 娘用的是仓库里 `art/raw/*.png` 的原图（之前像素版就是从这些图缩出来的），用 `tools/cutout_raw.py` 去掉白底。这批原图来自参考视频截图（`art/raw/dy/`），原作者没有记录。本项目免费开源、不收费；如果原作者有异议就换成自己画的。
**许可放宽（Agnes 12-10）**：游戏免费开源，除 CC0 外也可以用 CC-BY、CC-BY-SA 等允许开源使用的素材，必须在本文件写清作者和许可；不用从别人商业游戏里提取的资源。

### 安卓训练师与擂台主（v0.5.9）

`art/trainer/` 为本项目原创分层矢量角色的 PNG 导出，源代码见 `tools/trainer.py`，使用 Inkscape 渲染，无外部图包。

### 安卓 v0.6.1 野怪

七种区域野怪均由本项目通过 Wild.kt 实时绘制，无外部图包。

### 安卓界面字体（v0.6.2）

`art/fonts/Hud.otf` 是 [Noto Sans CJK SC Bold](https://github.com/notofonts/noto-cjk) 的游戏文字子集。采用 SIL Open Font License 1.1，版权及全文随 APK 放在 `art/fonts/Hud-LICENSE.txt`。重新生成可运行 `python tools/ui_font.py /path/to/NotoSansCJK-Bold.ttc`。

## 战斗音效（2026-12-13）

`art/audio/cue_*.ogg` 为本作合成的电子音，包含点击、蓄力、命中、防御、胜利。生成脚本为 `tools/make_cues.py`，使用 Python 标准库生成波形，由 ffmpeg 转码。没有使用第三方采样。

## 片头与主题曲（2026-12-13）

游戏作者提供 mmexport1797112213156.mp4 作为开场及音乐来源。使用 FFmpeg 转为 720p H.264 / AAC 片头，另从原音轨转出 128 kbps MP3。原视频及音乐的权利归各自权利人。

### 1.2.0
战斗小人和气焰由 BattleRig、AiTrainerGame 和 SkillFx 在游戏内绘制。112 段战斗短音由 tools/battle_audio.py 在构建时按角色乐句合成，未采样第三方录音。

### 1.3.0
城市、人物、野怪的立体网格，表情与光照着色器由项目本地程序生成。未引入外部游戏的模型、素材或源代码。

### 战斗混音重制
`tools/battle_audio.py` 使用 Python 标准库合成了 112 段材质声与 43 段动作声。摩擦、纸张、水花、共鸣等均由波形与噪声生成，无外部录音采样。音效构建时生成，依照 `art/vfx/score.txt` 编排。`docs/battle-mix.mp3` 为前端离线试听，前 12 秒使用原游戏主题曲，后 12 秒仅保留技能音效。依次为 GPT、Kimi、千问、Claude、豆包、Gemini、DeepSeek、Grok、Suno 的 T11 专属技。

## 世界地图与战斗演出 · 2026-12-15

GPT 使用 OpenAI 内置图像生成工具制作大厦内景、建筑和设施、地表与园区地标、战斗光效、天气与六座大厦的市值招牌。原始图像、提示词和导出工程见[世界美术资产](人物虚拟形象资产/制作工程/世界美术/README.md)。地图依据项目 MapLayouts 数据排列，UI 矢量图形由项目绘制。
