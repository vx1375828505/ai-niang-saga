# 进度日志

## 2026-12-09 · 同步本地开发包（ai-trainer-android-github.zip）

**做了什么**：把 Agnes 上传的本地开发包内容同步进仓库（只增改，不删任何已有文件）。

**新增**
- 安卓版骨架（libGDX + Kotlin）：`android/`、`core/`、`build.gradle`、`settings.gradle`、`gradle.properties`，版本号 0.4.0
- 自动打包安卓安装包的流程：`.github/workflows/android-build.yml`（只在推到 main 时运行）
- 招式特效层 `vfx.js`
- 4 份新规划文档：`docs/story-chronicle.md`、`docs/progression-versions.md`、`docs/bosses-and-world.md`、`docs/art-animation-plan.md`

**修改**
- 网页版脚本：`game.js`、`map.js`、`motion.js`、`pose.js`、`anim.js`、`sprites.js`、`statefx.js`、`accessory.js`、`index.html`（地图碰撞抖动、小人缩到 22px、动画修复等）
- `README.md`、`.gitignore`（忽略预览图/调色板等中间产物）
- `docs/ROADMAP.md`：**整份换成开发包里的 v2.0 总规划**（改成文档索引）。仓库原来那版「现状清单」在提交 1e5ea09 里，需要可以找回。

**为什么**：开发包是在 `dbda877` 基础上继续做的，比仓库新；唯一两边都改过的是 ROADMAP，采用开发包的新版。

**检查结果**
- 所有 JS 语法检查通过；`tools/pack.py check` 0 错 0 警
- 浏览器打开 `index.html` 能进游戏、能走路，无新报错（`grok.png`、`minimax.png` 缺图是原来就有的问题）
- 安卓版没有在本地编译验证

**留着没动**：根目录一堆 `*_preview.png`、`*_palette.txt`、`*_px*.png` 中间产物，以及 `art/pets`、`art/raw`、`img`。开发包里没有它们（新 .gitignore 也打算忽略），但删除要 Agnes 点头。

## 2026-12-09 · 多区域地图：传送门 + 流量广场 + 开源丛林

**做了什么**
- `map.js` 新增区域表 `REGIONS`：每个区域 = 地图 + 配色 + 野怪池。加新区域只要在表里加一项、给 `PALETTE` 配色
- 新瓦片：`P` 传送门（踩上去去另一个区域，站在对面门旁边，带黑屏淡入）、`Q` 排队格（"服务器繁忙"，原地等约 1 秒）
- 两张图：**流量广场**（新手村，亮色地砖、霓虹小店、粉色草丛，遇到的多是豆包/千问/Kimi 等）、**开源丛林·量化机房**（机柜带闪烁指示灯、线缆堆、排队格，DeepSeek 最常见，GPT/Claude 稀有，等级更高）
- 战斗背景跟着区域换（`index.html` 的 `.field.bg-plaza` / `.bg-jungle`）
- 地图标题显示区域名，下方提示条显示区域说明/排队/营地提示；所在区域存进 localStorage，下次打开还在原区域

**顺手修的老问题**
- 地图其实**一直走不了**：方向键、WASD、屏幕方向键都没接上（上次同步时我只看了没报错，没发现，这里更正）。现在都接上了，屏幕方向键按住能连走
- 营地 `H` 之前也没接上。现在踩上去自动花钱回血；提示改到地图提示条（原来写进战斗对话框，在地图上看不到）

**为什么这么做**：Agnes 觉得只有一张地图太单薄；规划文档 `docs/bosses-and-world.md` 本来就规划了 4 个区域，这次先把"换地图"的底子和前两个区域做出来。

**检查结果**：浏览器实测——广场走到北门进丛林、踩排队格会卡住约 1 秒、屏幕方向键能走、丛林里打架背景变成机房、丛林野怪池抽样符合设定；无报错。
