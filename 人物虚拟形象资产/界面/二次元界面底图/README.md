# 二次元界面场景底图

本目录保存世界界面场景底图的 1536×2752 原始生成 PNG。游戏内使用居中等比裁切后的 1080×1920 JPG，位于 [art/world/ui](../../../art/world/ui/)。原始 PNG 不打包进 APK，方便后续重新裁切、调色或生成其他比例。

| 原始原画（1536×2752） | 游戏资源（1080×1920） | 使用界面 |
| --- | --- | --- |
| `world-tree-bg-raw.png` | `art/world/ui/world-tree-bg.jpg` | 世界星图（星轨魔法学院观景台） |
| `plaza-board-bg-raw.png` | `art/world/ui/plaza-board-bg.jpg` | 室外老板排行榜（晚霞樱花魔法学院广场） |
| `world-hall-bg-raw.png` | `art/world/ui/world-hall-bg.jpg` | 副本入口、学院回廊、26 位老板大厅 |

## 视觉约定

- 画面四周布置樱花、金藤、水晶灯和彩窗，中心保留大面积低细节留白，供星图节点、排行榜卡片和标题带叠加。
- 游戏运行时会按屏幕比例居中裁切铺满，界面文字放在半透明深紫玻璃板上，玻璃板使用细金边与顶部高光。
- 1080×1920 JPG 是实际加载的版本，由原始 PNG 居中裁切并压缩导出。原始 PNG 保留全幅画面和更高细节。

## 提示词与校验

- 三条生成提示词见 [prompts.md](prompts.md)。
- 原画校验值见 [images.sha256](../../制作工程/世界美术/images.sha256)，游戏资源校验值见 [art/images.sha256](../../../art/images.sha256)。
