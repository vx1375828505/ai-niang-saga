# 原画、像素伙伴与战斗图集

原画位于 [../hd](../hd)。新动作和日常造型使用原立绘作为参考，由图像生成工具创作。没有从外部网站补图。生成 PNG 原样保留。早期封面原稿、光效预览和未采用的方案归档于 [../archive](../archive)，这些存档不打入安装包。

| 文件 | 角色或区域顺序 |
|---|---|
| actions/00 | Kimi、豆包、千问 |
| actions/01 | GPT、Claude、DeepSeek |
| actions/02 | Gemini、Grok、GLM |
| actions/03 | MiniMax、阶跃、文心 |
| actions/04 | 混元、Ling、Llama |
| actions/05 | LongCat、云知声、Cohere |
| actions/06 | Mistral、MiMo、Cursor |
| actions/07 | Nemotron、RWKV、ComfyUI |
| actions/08 | Ollama、MOSS、Suno |
| actions/09 | Stability、昇腾 |
| actions/board、market | 董事会、开源、诉讼、算力四种原创机械化身 |
| pixel/5 至 10、pixel/4 | 按上面伙伴顺序，每张四位，最后一张五位 |
| places/city | 协会、发布会、总部、园区、算力中心、交易所 |
| places/night、west | 广场、发布会、交易所、总部、丛林、园区、算力中心、封面 |
| places/district、props、cut | 街面、地标初稿、地标透明图 |

动作整图由上到下每行一位，三列为蓄力、出招和受击。机械化身三列为待机、出招和受击。像素图和场景图均按从左到右、从上到下读取。每位伙伴使用的原画文件名、图集文件和位置见 [packed/index.json](packed/index.json)。

## Kimi 过渡帧

[packed/kimi-cast.png](packed/kimi-cast.png) 来自已验收的「百卷精读」对比样片，以原版 Kimi 动作图为参考生成，依次为抬手、前伸与收势。透明裁剪坐标见同行的 [kimi-cast.json](packed/kimi-cast.json)。这两份额外文件独立于通用图集打包脚本，重打其他角色图集时保留。

## 打包与核验

在仓库根目录执行 `sha256sum -c art/images.sha256` 校验图片。图集已随仓库提交，构建游戏无需另装图集工具。需要重打图集时使用 Node.js、sharp 0.35.6 和 `node tools/edition.cjs`，再核对轮廓与更新校验值。脚本按透明通道识别每个角色的范围，避免按等宽网格裁掉手指和飘带。Android 仅读取 packed、所选原立绘和玩家分层素材。原图与打包结果分开保存。
