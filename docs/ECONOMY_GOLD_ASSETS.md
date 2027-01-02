# 金币经济与公会兑换资产清单

## 可直接复用的现有资产
- `art/world/ui/valuation.png`：用于广场公会兑换 NPC 临时徽记，清晰区分对手 `rival`。
- `art/world/ui/ready.png` / `cleared.png` / `locked.png`：保留用于世界树与弹窗状态提示。

## 待补齐的新生图槽位（受限于生图配额耗尽）
当前会话生图工具返回配额耗尽（`PIVOT_REASON_AUREUS_IMAGE_GENERATION_OUT_OF_QUOTA`），未强行使用脚本拼绘伪美术图，已在运行时使用 `valuation.png` 与矢量金章兜底，后续配额恢复或美术交付后按以下槽位替换：
1. `art/world/npcs/npc_guild.png`：广场公会兑换官立绘 / 地图小人。
2. `art/world/ui/icon_gold.png`：独立金币图标（无 `$` 符号）。
3. `art/world/ui/npc_guild_marker.png`：广场地图头顶兑换标记。
