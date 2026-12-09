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
