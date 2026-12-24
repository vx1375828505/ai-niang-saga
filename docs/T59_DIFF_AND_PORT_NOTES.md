# T59 差异核对与移植说明（基准：`main@7f84948`）

对比来源：
- 当前主线：`main@7f849483d11c7aec12ba7c5c4feb2ebae9680ce8`（已合入 #62、#78、#81）
- 旧草稿 PR #66：`ai/t59-energy4@b4e7993b0c4fdb754d16b46525c0260b731b7214`

## 一、已在 `main`（不重画、不重复归档）

PR #81 已将 #66 中 3 张原始生成图与打包图归档至 `人物虚拟形象资产/特效/原图归档/老板战与升级/`：
- `boss-coin-rain.png`（6,326,155 B）
- `boss-name-sweep.png`（1,959,909 B）
- `team-levelup.png`（6,595,357 B）
- `packed/energy4.png`（235,750 B，git blob SHA `a7e20176be919963d88272ecd04612d5dcfad5f1`，与 #66 `art/vfx/energy4.png` 完全一致；本地校验 SHA-256 `5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045`）

## 二、本草稿 PR 已移植的差异项

1. `art/vfx/energy-ai1.keys.txt`：去掉 `00 `–`15 ` 序号前缀，保持 16 行。
2. `art/vfx/energy-ai2.keys.txt`：去掉 `00 `–`15 ` 序号前缀，`(empty)` 统一为 `empty`，保持 16 行。
3. `art/vfx/energy-boss4.keys.txt`：从 12 行补齐到 16 行（末 4 行补 `empty`）。
4. `人物虚拟形象资产/特效/原图归档/老板战与升级/images.sha256`：补齐 3 张已归档原图校验清单。
5. `人物虚拟形象资产/特效/原图归档/老板战与升级/prompts.md`：补齐 3 张已归档原图溯源提示词。

## 三、待补单一步骤（二进制图集复制）

本轮通过总线中转提交时，服务端 `from_url` 拉取外部链接失败（`fetch failed`），且 `energy4.png` 为 231 KB 二进制文件，未通过工具参数内联 base64，也未写入悬空的 `energy4.keys.txt` 与 `art/images.sha256` 行。

请有本地 git 通道的成员在当前分支执行一次复制提交即可收口：
1. 复制 `人物虚拟形象资产/特效/原图归档/老板战与升级/packed/energy4.png` → `art/vfx/energy4.png`
2. 写入 `art/vfx/energy4.keys.txt`（16 行：`boss-name-sweep`、`boss-coin-rain`、`team-levelup` + 13 行 `empty`）
3. 在 `art/images.sha256` 的 `energy3.png` 后追加：
   `5a2d177c59185f9826fab0453096436b6904c7d75e6f73b14470c5edc9724045  art/vfx/energy4.png`

## 四、历史归档边界说明

`main` 当前 `人物虚拟形象资产/特效/` 仅含 `原图归档/老板战与升级/`、`天气/`、`战斗特效/`；`#62` 其余历史原画与提示词（如 `particles`、`dust`、`energy2/3`、`energy-boss1–4`、`energy-ai1/2`、`runes`）仍未在仓库找回（与旧 #66 描述一致）。本任务不重画、不伪造历史原画。
