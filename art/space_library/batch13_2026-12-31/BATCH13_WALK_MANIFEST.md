# AI娘 batch13 随行搭档四向行走清单（2026-12-31）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。生图空间 id待填。只美术，未合 main，未改生产代码。

## 交付：48/48 帧（stability/ascend × down/up/left/right × 6）

| ID | down | up | left | right | 高度范围 |
|---|---|---|---|---|---|
| stability | 6/6 | 6/6 | 6/6 | 6/6 | 662-687 |
| ascend | 6/6 | 6/6 | 6/6 | 6/6 | 665-685 |

## 原表实际人数（逐张目检）

- batch13_walk_stability_down.webp: 6 人（seps=[0, 383, 699, 1022, 1338, 1686, 2048]）
- batch13_walk_stability_up.webp: 6 人（seps=[0, 350, 685, 1019, 1350, 1685, 2048]）
- batch13_walk_stability_left.webp: 6 人（seps=[0, 385, 724, 1033, 1360, 1678, 2048]）
- batch13_walk_stability_right.webp: 6 人（seps=[0, 346, 667, 998, 1327, 1661, 2048]）
- batch13_walk_ascend_down.webp: 6 人（seps=[0, 363, 726, 1017, 1358, 1679, 2048]）
- batch13_walk_ascend_up.webp: 6 人（seps=[0, 359, 694, 1002, 1349, 1685, 2048]）
- batch13_walk_ascend_left.webp: 6 人（seps=[0, 374, 691, 1021, 1352, 1681, 2048]）
- batch13_walk_ascend_right.webp: 6 人（seps=[0, 372, 694, 1018, 1349, 1687, 2048]）

## 加工与校验

- 单行表投影谷值分隔线切分（人数≠6 的表按实际列数，见上），品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色，只保留最大连通域去邻格碎片。
- 每方向中位高归一 ~675px（实际范围见上表），512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中（中心 255.5-256）。
- 校验：48/48 尺寸/模式、四角 alpha=0、bbox 底 764、sha256 48 个全不同无复制占位；相邻帧差（含05→00）与 left 镜像差见 JSON validation；up 纯背无脸、left 朝左、right 朝右逐格目检（接触表 contact_<id>.jpg）。

## 目检残余（交 Codex/Dot 判断）

- PENDING VISUAL AUDIT - fill residuals before upload

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（见下表）
- 原表+接触表+本清单：art/space_library/batch13_2026-12-31/

| path | src | out | bbox | height | foot | edge | bytes | sha256[:16] |
|---|---|---|---|---|---|---|---|---|
| art/world/hd2d/chars/stability/walk_down_00.png | 383x861 | 300x674 | [106, 90, 406, 764] | 674 | 764 | LR | 255061 | 9d497969e1ffd777 |
| art/world/hd2d/chars/stability/walk_down_01.png | 316x846 | 247x662 | [132, 102, 379, 764] | 662 | 764 | LR | 229464 | 2c3b6bc5318708cd |
| art/world/hd2d/chars/stability/walk_down_02.png | 323x864 | 253x676 | [129, 88, 382, 764] | 676 | 764 | LR | 239436 | 5e23c7c0ef299804 |
| art/world/hd2d/chars/stability/walk_down_03.png | 316x859 | 247x672 | [132, 92, 379, 764] | 672 | 764 | LR | 236977 | 75ef6fe521a8e6f9 |
| art/world/hd2d/chars/stability/walk_down_04.png | 348x865 | 272x677 | [120, 87, 392, 764] | 677 | 764 | LR | 249110 | d9f2d5371e166814 |
| art/world/hd2d/chars/stability/walk_down_05.png | 362x868 | 283x679 | [114, 85, 397, 764] | 679 | 764 | LR | 240336 | da6f10c57a8acee8 |
| art/world/hd2d/chars/stability/walk_up_00.png | 335x768 | 294x675 | [109, 89, 403, 764] | 675 | 764 | R | 229197 | 928923062fda69f6 |
| art/world/hd2d/chars/stability/walk_up_01.png | 335x767 | 294x674 | [109, 90, 403, 764] | 674 | 764 | LR | 219861 | bf1628b984ed4616 |
| art/world/hd2d/chars/stability/walk_up_02.png | 334x768 | 294x675 | [109, 89, 403, 764] | 675 | 764 | LR | 221265 | d2e6c5ce806b5752 |
| art/world/hd2d/chars/stability/walk_up_03.png | 331x781 | 291x686 | [110, 78, 401, 764] | 686 | 764 | LR | 206047 | d88fe66250fb9433 |
| art/world/hd2d/chars/stability/walk_up_04.png | 334x782 | 294x687 | [109, 77, 403, 764] | 687 | 764 | R | 209426 | 56d4dd71ff1219f1 |
| art/world/hd2d/chars/stability/walk_up_05.png | 363x768 | 319x675 | [96, 89, 415, 764] | 675 | 764 | LR | 221757 | bf2360c172866f97 |
| art/world/hd2d/chars/stability/walk_left_00.png | 364x838 | 293x675 | [109, 89, 402, 764] | 675 | 764 | R | 184563 | 5baab89c8b0d181a |
| art/world/hd2d/chars/stability/walk_left_01.png | 339x838 | 273x675 | [119, 89, 392, 764] | 675 | 764 | LR | 188139 | 7eb833a02c8d2dc3 |
| art/world/hd2d/chars/stability/walk_left_02.png | 305x842 | 246x678 | [133, 86, 379, 764] | 678 | 764 | R | 175468 | 8f47d143f192bd7e |
| art/world/hd2d/chars/stability/walk_left_03.png | 327x839 | 263x675 | [124, 89, 387, 764] | 675 | 764 | LR | 180993 | 46b8c8d940828461 |
| art/world/hd2d/chars/stability/walk_left_04.png | 318x841 | 256x677 | [128, 87, 384, 764] | 677 | 764 | LR | 182877 | b965225bb6313163 |
| art/world/hd2d/chars/stability/walk_left_05.png | 326x838 | 262x675 | [125, 89, 387, 764] | 675 | 764 | L | 187437 | cadb59057a297edb |
| art/world/hd2d/chars/stability/walk_right_00.png | 328x955 | 235x684 | [138, 80, 373, 764] | 684 | 764 | R | 196024 | 628969879d3cd1b3 |
| art/world/hd2d/chars/stability/walk_right_01.png | 321x941 | 230x674 | [141, 90, 371, 764] | 674 | 764 | LR | 191784 | f354fcd689f5896d |
| art/world/hd2d/chars/stability/walk_right_02.png | 330x940 | 236x674 | [138, 90, 374, 764] | 674 | 764 | R | 189570 | 467cf56d3ef68850 |
| art/world/hd2d/chars/stability/walk_right_03.png | 329x940 | 236x674 | [138, 90, 374, 764] | 674 | 764 | LR | 197807 | 5fea2c6ca2182be4 |
| art/world/hd2d/chars/stability/walk_right_04.png | 334x943 | 239x676 | [136, 88, 375, 764] | 676 | 764 | LR | 199609 | e61181a1d237cb68 |
| art/world/hd2d/chars/stability/walk_right_05.png | 372x944 | 267x676 | [122, 88, 389, 764] | 676 | 764 | L | 202770 | f935492facf056e3 |
| art/world/hd2d/chars/ascend/walk_down_00.png | 358x695 | 348x675 | [82, 89, 430, 764] | 675 | 764 | R | 238584 | aba7d9510d7828c6 |
| art/world/hd2d/chars/ascend/walk_down_01.png | 363x695 | 353x675 | [79, 89, 432, 764] | 675 | 764 | LR | 247460 | 6e443afa85c39467 |
| art/world/hd2d/chars/ascend/walk_down_02.png | 290x685 | 282x665 | [115, 99, 397, 764] | 665 | 764 | R | 232399 | 3d2c014ba37c692c |
| art/world/hd2d/chars/ascend/walk_down_03.png | 307x694 | 298x674 | [107, 90, 405, 764] | 674 | 764 | R | 240221 | 48cc465fc4424866 |
| art/world/hd2d/chars/ascend/walk_down_04.png | 313x695 | 304x675 | [104, 89, 408, 764] | 675 | 764 | R | 242966 | 9260b375aa5d7c5c |
| art/world/hd2d/chars/ascend/walk_down_05.png | 345x695 | 335x675 | [88, 89, 423, 764] | 675 | 764 | - | 243606 | 58842972dc8748c0 |
| art/world/hd2d/chars/ascend/walk_up_00.png | 335x839 | 269x673 | [121, 91, 390, 764] | 673 | 764 | R | 191177 | 9174d38d5194b79d |
| art/world/hd2d/chars/ascend/walk_up_01.png | 335x849 | 269x681 | [121, 83, 390, 764] | 681 | 764 | LR | 206016 | 17d5d02dd8c7d99a |
| art/world/hd2d/chars/ascend/walk_up_02.png | 299x843 | 240x676 | [136, 88, 376, 764] | 676 | 764 | R | 178666 | 16e3751e3f85acb1 |
| art/world/hd2d/chars/ascend/walk_up_03.png | 322x841 | 258x674 | [127, 90, 385, 764] | 674 | 764 | R | 197553 | b44488e4ff244121 |
| art/world/hd2d/chars/ascend/walk_up_04.png | 336x855 | 269x685 | [121, 79, 390, 764] | 685 | 764 | LR | 207757 | e5f010412fad28a8 |
| art/world/hd2d/chars/ascend/walk_up_05.png | 363x841 | 291x674 | [110, 90, 401, 764] | 674 | 764 | LR | 202642 | 209a9dbe9bf11e84 |
| art/world/hd2d/chars/ascend/walk_left_00.png | 345x988 | 237x678 | [137, 86, 374, 764] | 678 | 764 | R | 182363 | abc29b291d5a734c |
| art/world/hd2d/chars/ascend/walk_left_01.png | 316x982 | 217x674 | [147, 90, 364, 764] | 674 | 764 | R | 169464 | c3795212dd973af5 |
| art/world/hd2d/chars/ascend/walk_left_02.png | 330x984 | 226x675 | [143, 89, 369, 764] | 675 | 764 | LR | 187671 | 9037d856b291d6bc |
| art/world/hd2d/chars/ascend/walk_left_03.png | 321x978 | 220x671 | [146, 93, 366, 764] | 671 | 764 | R | 180668 | 5af826b1f5361a4d |
| art/world/hd2d/chars/ascend/walk_left_04.png | 329x984 | 226x675 | [143, 89, 369, 764] | 675 | 764 | LR | 188642 | 1a991e4879c468e4 |
| art/world/hd2d/chars/ascend/walk_left_05.png | 348x989 | 239x678 | [136, 86, 375, 764] | 678 | 764 | L | 190809 | e5837644163644c4 |
| art/world/hd2d/chars/ascend/walk_right_00.png | 346x825 | 283x675 | [114, 89, 397, 764] | 675 | 764 | R | 214298 | 8850dd0998c8930f |
| art/world/hd2d/chars/ascend/walk_right_01.png | 321x825 | 263x675 | [124, 89, 387, 764] | 675 | 764 | R | 213219 | b65cd40ae4c94acf |
| art/world/hd2d/chars/ascend/walk_right_02.png | 313x825 | 256x675 | [128, 89, 384, 764] | 675 | 764 | R | 198350 | d9e4c5a40fcf5dcc |
| art/world/hd2d/chars/ascend/walk_right_03.png | 312x831 | 255x680 | [128, 84, 383, 764] | 680 | 764 | R | 207376 | 620b142104721834 |
| art/world/hd2d/chars/ascend/walk_right_04.png | 320x825 | 262x675 | [125, 89, 387, 764] | 675 | 764 | R | 212422 | 0c8d8ae463d0d61c |
| art/world/hd2d/chars/ascend/walk_right_05.png | 338x825 | 277x675 | [117, 89, 394, 764] | 675 | 764 | - | 214515 | c812f2666243b9be |
