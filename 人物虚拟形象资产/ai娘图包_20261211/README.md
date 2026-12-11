# 人物虚拟形象资产 · AI 娘图包 20261211

- 收录 105 个文件（jpg/png/webp/jpeg/mp4），共 85.4 MB
- 原始来源：本机 `Ai/ai 娘图包`，2026-12-11 整理
- 打包原件（zip 84.0MB）走 Release 资产，不在 git 树内 —— GitHub blobs API 请求体上限 100MB，84MB 文件 base64 后 112MB 会被拒
- 重打包：`cd ai娘图包_20261211 && zip -r ../ai娘图包.zip .`

## 看过后的结论（2026-12-11，已核对）

共 104 张图 + 1 段视频。大部分是游戏里**已经用过的原图**，真正新的只有 7 张，已经抠图放进 `art/hd/`（出处见 `CREDITS.md` 开头一节）。

### 新的，已放进仓库（7 张，都是 Agnes 用 Gemini 生成的）
| 角色 | 图包里的原图 | 放到 |
|---|---|---|
| Kimi | `1796980194212.jpeg`（银发、白蓝长袍、抱书） | `art/hd/kimi_v3.png` |
| Kimi | 长截图里的水手服、月亮法杖 | `art/hd/kimi_v4.png` |
| 千问 | 长截图里的紫发科技夹克（没有礼帽和折扇） | `art/hd/qianwen_v3.png` |
| Grok | 长截图里的朋克皮夹克、X 字斧 | `art/hd/grok_v3.png` |
| GLM | 长截图里的狼耳书卷长外套 | `art/hd/glm_v3.png` |
| MiniMax | 长截图里的 Q 版（贝雷帽、黄外套） | `art/hd/minimax_v2.png` |
| MiniMax | 长截图里的牛仔外套 | `art/hd/minimax_v3.png` |

「长截图」= `Screenshot_2026-12-11-17-13-10-272_com.google.android.googlequicksearchbox-edit.jpg`（Gemini 对话截图，6 张新造型从里面裁出来）。

放进去后每个 AI 娘的造型数（基础形象 + `_v2`/`_v3` 等，`_v2` 那批在草稿 PR 9 的 `claude/hero-model` 分支上）：Claude / GPT / Gemini / DeepSeek / 千问 / Grok / GLM / MiniMax 各 3 套，Kimi 4 套，**豆包 2 套，还缺 1 套**（图包里没有新的豆包图）。

### 已经用过的（重复）
- `gpt.webp`、`gemini.webp`、`deepseek.webp`、`kimi.webp`、`qwen.webp`、`grok.webp`、`glm.webp`、`doubao.webp`、`minimax.webp`：就是各自 `_v2`（或 MiniMax 基础形象）的原图
- `mmexport17969517*.jpg`（28 张三视图）、`mmexport17969520461*.jpg` 等（Q 版设定集）：上一次素材包里的，已存进 `art/hd/src/girls/`（PR 9）
- `困困GLM.png`：GLM Q 版（`glm.png` / `wolf.png`）的原图
- `17969408*.png` 到 `17969414*.png` 共 11 张真人全身像：就是已经做成 Boss 的 `art/hd/boss_*.png`
- `下载.mp4`：GPT「思考强度」变身视频，已用过
- Claude 的几张（`17969506*`、`17969507*`）、`1040g3k0…`（6 人对照图）、两张抖音截图（GPT 三视图、Kimi 设定）：已用过；`.jpg` 和 `.jpeg` 同名的 5 对完全一样

### 别的画师的图（要用得先补出处）
- `MiniMax娘 · *`（章鱼触手红发，科技 / 奇幻、小中大形态、Q 版）、`MiMo娘 · *`、`MiMo兔娘三视图设定稿.png`、`3d67a2bd…webp`（阶跃 Q 版）：右下角水印 pixiv 72492206，画师名被截掉。是另一套设计，要用得记上画师、裁掉水印
- `Qwen 人偶师全设定图.png`、`53a97057…webp`：出处不明，设定图里的全身小图分辨率低，只能当参考
- `千问大小姐被点名…png`：推特 Orange Orca（@OrangeOrcaDraws）的推文截图，只能当参考
- `f0f603c7…webp`（Kimi）、`6c8aa1ad…webp`（千问）：粗描边贴纸风 Q 版，出处不明

### 游戏里还没有的角色（以后剧情可用）
- MiMo（小米）兔娘一整套、阶跃星辰 `stepfun.webp`，以及三视图里的 Mistral、Meta Llama、Cursor、RWKV 等

### 用不上
- `Screenshot_2026-12-11-09-12-34-306_…-edit.jpg`：GPT Q 版带 App 界面的截图
- 梗图：`四份爱的回答.png`、`17e7514f…webp`、`这棵树我给你留着…jpg`
