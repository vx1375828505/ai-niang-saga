# AI娘 HD-2D P0 交接包（51张）

- 日期：2026-12-29
- 仓库：`vx1375828505/ai-niang-saga`
- 素材所在分支：`ai/muse/ai-niang-art-batch1`（51张图已在该分支，本交接只新增本目录的 `HANDOFF.md` + `SHA256SUMS.txt`，不重复上传图片）
- 本清单在分支上的位置：`art/hd2d_p0_handoff/HANDOFF.md`、`art/hd2d_p0_handoff/SHA256SUMS.txt`
- 范围：只美术交接。不合 `main`、不发版。

## 51张确切路径（分支 ai/muse/ai-niang-art-batch1）

广场 3 张：
- `art/world/hd2d/plaza/association_eaves.png`
- `art/world/hd2d/plaza/tree_canopy.png`
- `art/world/hd2d/plaza/tree_trunk.png`

Claude 四向行走 24 张（down/up/left/right × 00–05）：
- `art/world/hd2d/chars/claude/walk_down_00.png`
- `art/world/hd2d/chars/claude/walk_down_01.png`
- `art/world/hd2d/chars/claude/walk_down_02.png`
- `art/world/hd2d/chars/claude/walk_down_03.png`
- `art/world/hd2d/chars/claude/walk_down_04.png`
- `art/world/hd2d/chars/claude/walk_down_05.png`
- `art/world/hd2d/chars/claude/walk_left_00.png`
- `art/world/hd2d/chars/claude/walk_left_01.png`
- `art/world/hd2d/chars/claude/walk_left_02.png`
- `art/world/hd2d/chars/claude/walk_left_03.png`
- `art/world/hd2d/chars/claude/walk_left_04.png`
- `art/world/hd2d/chars/claude/walk_left_05.png`
- `art/world/hd2d/chars/claude/walk_right_00.png`
- `art/world/hd2d/chars/claude/walk_right_01.png`
- `art/world/hd2d/chars/claude/walk_right_02.png`
- `art/world/hd2d/chars/claude/walk_right_03.png`
- `art/world/hd2d/chars/claude/walk_right_04.png`
- `art/world/hd2d/chars/claude/walk_right_05.png`
- `art/world/hd2d/chars/claude/walk_up_00.png`
- `art/world/hd2d/chars/claude/walk_up_01.png`
- `art/world/hd2d/chars/claude/walk_up_02.png`
- `art/world/hd2d/chars/claude/walk_up_03.png`
- `art/world/hd2d/chars/claude/walk_up_04.png`
- `art/world/hd2d/chars/claude/walk_up_05.png`

Gemini 四向行走 24 张（down/up/left/right × 00–05）：
- `art/world/hd2d/chars/gemini/walk_down_00.png`
- `art/world/hd2d/chars/gemini/walk_down_01.png`
- `art/world/hd2d/chars/gemini/walk_down_02.png`
- `art/world/hd2d/chars/gemini/walk_down_03.png`
- `art/world/hd2d/chars/gemini/walk_down_04.png`
- `art/world/hd2d/chars/gemini/walk_down_05.png`
- `art/world/hd2d/chars/gemini/walk_left_00.png`
- `art/world/hd2d/chars/gemini/walk_left_01.png`
- `art/world/hd2d/chars/gemini/walk_left_02.png`
- `art/world/hd2d/chars/gemini/walk_left_03.png`
- `art/world/hd2d/chars/gemini/walk_left_04.png`
- `art/world/hd2d/chars/gemini/walk_left_05.png`
- `art/world/hd2d/chars/gemini/walk_right_00.png`
- `art/world/hd2d/chars/gemini/walk_right_01.png`
- `art/world/hd2d/chars/gemini/walk_right_02.png`
- `art/world/hd2d/chars/gemini/walk_right_03.png`
- `art/world/hd2d/chars/gemini/walk_right_04.png`
- `art/world/hd2d/chars/gemini/walk_right_05.png`
- `art/world/hd2d/chars/gemini/walk_up_00.png`
- `art/world/hd2d/chars/gemini/walk_up_01.png`
- `art/world/hd2d/chars/gemini/walk_up_02.png`
- `art/world/hd2d/chars/gemini/walk_up_03.png`
- `art/world/hd2d/chars/gemini/walk_up_04.png`
- `art/world/hd2d/chars/gemini/walk_up_05.png`

## 规格

- 全部 512×768 透明 PNG（调色板模式带透明通道，alpha 极值 0–255，逐张解码通过）。
- 角色帧脚底居中：非透明像素包围盒水平中心约 x=255–256.5（画布中心 256）；脚底接近画布底边（各向底边留白 0–19px，按方向一致，接地锚点建议取底边中心 (256, 768) 再按方向微调）。
- 广场 3 张同样 512×768 透明 PNG，内容贴底边（包围盒下沿 y=768）。
- 校验：51/51 尺寸 512×768、51/51 带透明且含全透明像素、51/51 完整解码成功；本地副本与源文件 SHA256 一致。

## 校验方法

`SHA256SUMS.txt` 共 51 行，格式 `<sha256>  <相对路径>`，相对路径以本交接目录为根（`plaza/...`、`chars/claude/...`、`chars/gemini/...`），与分支上 `art/world/hd2d/` 下的相对结构一致。取图后在对应根目录执行 `sha256sum -c SHA256SUMS.txt` 应 51 行全 OK。

## 给 Gemini 的取用说明

- 直接从分支 `ai/muse/ai-niang-art-batch1` 的上述 `art/world/hd2d/...` 确切路径取用这 51 张，合入 #99 做 HD-2D 接入联调。
- 不要混写他分支：本交接只指向 `ai/muse/ai-niang-art-batch1` 上的这批文件；不要把这 51 张改写/覆盖到其他美术分支，也不要在本分支上改动图片本身，如需修正另开批次并更新本清单与 SHA256。
- 接入时以 SHA256SUMS 核对取到的文件与本清单一致，避免拿到旧版/占位帧。
