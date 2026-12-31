# AI娘 batch9 随行搭档四向行走清单（2026-12-31）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。生图空间 id279-294。只美术，未合 main，未改生产代码。

## 交付：96/96 帧（minimax/stepfun/hunyuan/ling × down/up/left/right × 6）

| ID | down | up | left | right | 高度范围 |
|---|---|---|---|---|---|
| minimax | 6/6 | 6/6 | 6/6 | 6/6 | 661-682 |
| stepfun | 6/6 | 6/6 | 6/6 | 6/6 | 663-684 |
| hunyuan | 6/6 | 6/6 | 6/6 | 6/6 | 663-690 |
| ling | 6/6 | 6/6 | 6/6 | 6/6 | 659-686 |

## 原表实际人数（逐张目检）

- batch9_walk_minimax_down.webp: 6 人（seps=[0, 351, 682, 1015, 1346, 1676, 2048]）
- batch9_walk_minimax_up.webp: 6 人（seps=[0, 360, 699, 1028, 1362, 1694, 2048]）
- batch9_walk_minimax_left.webp: 6 人（seps=[0, 385, 708, 1034, 1355, 1673, 2048]）
- batch9_walk_minimax_right.webp: 7 人 ← 7人，取前6，余1未切（seps=[0, 318, 600, 881, 1173, 1450, 1732, 2048]）
- batch9_walk_stepfun_down.webp: 6 人（seps=[0, 352, 679, 1012, 1345, 1675, 2048]）
- batch9_walk_stepfun_up.webp: 6 人（seps=[0, 385, 721, 1026, 1337, 1671, 2048]）
- batch9_walk_stepfun_left.webp: 6 人（seps=[0, 383, 725, 1067, 1387, 1718, 2048]）
- batch9_walk_stepfun_right.webp: 6 人（seps=[0, 339, 682, 1030, 1356, 1694, 2048]）
- batch9_walk_hunyuan_down.webp: 6 人（seps=[0, 373, 697, 1024, 1354, 1683, 2048]）
- batch9_walk_hunyuan_up.webp: 6 人（seps=[0, 353, 722, 1048, 1356, 1661, 2048]）
- batch9_walk_hunyuan_left.webp: 6 人（seps=[0, 385, 718, 1057, 1353, 1678, 2048]）
- batch9_walk_hunyuan_right.webp: 6 人（seps=[0, 379, 717, 1024, 1331, 1674, 2048]）
- batch9_walk_ling_down.webp: 6 人（seps=[0, 359, 690, 1016, 1342, 1673, 2048]）
- batch9_walk_ling_up.webp: 6 人（seps=[0, 362, 680, 1009, 1344, 1674, 2048]）
- batch9_walk_ling_left.webp: 6 人（seps=[0, 369, 688, 1013, 1320, 1672, 2048]）
- batch9_walk_ling_right.webp: 6 人（seps=[0, 385, 712, 1033, 1360, 1680, 2048]）

## 加工与校验

- 单行表投影谷值分隔线切分（minimax right 按7列），品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色，只保留最大连通域去邻格碎片。
- 每方向中位高归一 ~675px（实际 659-690），512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中（中心 255.5-256）。
- 校验：96/96 尺寸/模式、四角 alpha=0、bbox 底 764、sha256 96 个全不同无复制占位；相邻帧差（含05→00）全 >3；left 非 right 镜像（镜像差 19.1-39.5）；up 纯背无脸、left 朝左、right 朝右逐格目检（接触表 contact_<id>.jpg）。

## 目检残余（交 Codex/Dot 判断）

- COUNT: minimax right sheet has 7 figures (not 6); first 6 sliced as walk_right_00..05, 7th surplus figure not sliced (original sheet in space_library). All other 15 sheets have exactly 6 figures. No copy/mirror placeholder anywhere; 96/96 sha256 unique.
- TOUCHING FIGURES: most sheets have figures touching/overlapping neighbours (hands, sleeves, hair) with no clean gutter, esp. stepfun down (separator column projection 300-379px), hunyuan down/left, ling left/right, minimax up/left. Vertical separator + largest-component cleanup leaves some flat-cut sleeves/arms and small neighbour sleeve fragments (e.g. hunyuan left_01/02/04, stepfun left_04, ling left_04/right_00, hunyuan up_01/02, minimax up_02/03 hand fragment). Edge-touch flags per frame in JSON.
- minimax: side views collapse twin-tails to a single ponytail; up coat is longer/wider than down top; left_00/02/05 rear foot slightly cut at separator; down/up/left/right identity (gold bows, laurel-moon chain, balance-scale belt, pink skirt) consistent, up faceless, left faces left, right faces right.
- stepfun: right view eyes closed all 6 frames (left view eyes open/hidden); down arms/sleeves flat-cut where neighbours overlap; star clip + staircase clips + pink fur trim + oversized diamond belt gem consistent; up faceless.
- hunyuan: pink streak viewer-right in down (correct), but also viewer-right in up (spec: viewer-left) and large pink panel visible in right profile (spec: mostly navy); left chest bow renders as pink flower with gem; right eyes closed; double buns + big pink bow consistent; up faceless.
- ling: down/up/left/right bell+bow+shorts identity consistent; left ear device gains cyan blade-like part; some hand/sleeve cuts at separators (left_04, right_00); up faceless.
- Gait: adjacent-frame diffs all >3 (min minimax up_04->05 = 3.01, near-static passing pair); left is not a mirror of right (mirror diff 19.1-39.5). In-game gait/frame-rate not tested; Codex assembly + Dot review pending. Not merged to main, no production code changed.

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（见下表）
- 原表+接触表+本清单：art/space_library/batch9_2026-12-31/

| path | src | out | bbox | height | foot | edge | bytes | sha256[:16] |
|---|---|---|---|---|---|---|---|---|
| art/world/hd2d/chars/minimax/walk_down_00.png | 332x788 | 284x675 | [114, 89, 398, 764] | 675 | 764 | R | 253227 | bd934eafc5963540 |
| art/world/hd2d/chars/minimax/walk_down_01.png | 328x789 | 281x676 | [115, 88, 396, 764] | 676 | 764 | R | 232629 | 4adb205095d782ad |
| art/world/hd2d/chars/minimax/walk_down_02.png | 330x791 | 283x678 | [114, 86, 397, 764] | 678 | 764 | R | 253648 | 562987e63316c281 |
| art/world/hd2d/chars/minimax/walk_down_03.png | 331x788 | 284x675 | [114, 89, 398, 764] | 675 | 764 | LR | 239555 | f9b0c70a6402da6b |
| art/world/hd2d/chars/minimax/walk_down_04.png | 330x781 | 283x669 | [114, 95, 397, 764] | 669 | 764 | LR | 248455 | fa18aeb8b962b538 |
| art/world/hd2d/chars/minimax/walk_down_05.png | 370x788 | 317x675 | [97, 89, 414, 764] | 675 | 764 | R | 256413 | 15b60c4cc5de0a5b |
| art/world/hd2d/chars/minimax/walk_up_00.png | 351x912 | 256x665 | [128, 99, 384, 764] | 665 | 764 | R | 211046 | 8ce276d4801c5fcc |
| art/world/hd2d/chars/minimax/walk_up_01.png | 339x912 | 247x665 | [132, 99, 379, 764] | 665 | 764 | LR | 201838 | 7a9fe4c7b1c1ecad |
| art/world/hd2d/chars/minimax/walk_up_02.png | 329x925 | 240x675 | [136, 89, 376, 764] | 675 | 764 | LR | 210662 | eaca59dbf4387eb7 |
| art/world/hd2d/chars/minimax/walk_up_03.png | 334x926 | 244x675 | [134, 89, 378, 764] | 675 | 764 | LR | 210220 | 1bb24616d340f9d4 |
| art/world/hd2d/chars/minimax/walk_up_04.png | 331x935 | 241x682 | [135, 82, 376, 764] | 682 | 764 | R | 198463 | 1094cbaa12c1ca8e |
| art/world/hd2d/chars/minimax/walk_up_05.png | 332x935 | 242x682 | [135, 82, 377, 764] | 682 | 764 | - | 199471 | e0e40e0d262aa761 |
| art/world/hd2d/chars/minimax/walk_left_00.png | 380x847 | 297x661 | [107, 103, 404, 764] | 661 | 764 | R | 237567 | d210bfb1ff2fadc5 |
| art/world/hd2d/chars/minimax/walk_left_01.png | 322x872 | 251x680 | [130, 84, 381, 764] | 680 | 764 | R | 213091 | bf2a0bcde88b26d1 |
| art/world/hd2d/chars/minimax/walk_left_02.png | 326x868 | 254x677 | [129, 87, 383, 764] | 677 | 764 | LR | 237040 | e4eefb30e7f540cd |
| art/world/hd2d/chars/minimax/walk_left_03.png | 320x862 | 250x673 | [131, 91, 381, 764] | 673 | 764 | R | 216786 | 47b18649b66a4a6b |
| art/world/hd2d/chars/minimax/walk_left_04.png | 317x874 | 247x682 | [132, 82, 379, 764] | 682 | 764 | R | 207888 | a1067a5c51d0edff |
| art/world/hd2d/chars/minimax/walk_left_05.png | 375x858 | 293x670 | [109, 94, 402, 764] | 670 | 764 | LR | 239629 | 63103caef1ea9e3b |
| art/world/hd2d/chars/minimax/walk_right_00.png | 302x746 | 273x673 | [119, 91, 392, 764] | 673 | 764 | R | 224651 | 617eb47d4ccbb880 |
| art/world/hd2d/chars/minimax/walk_right_01.png | 282x751 | 254x678 | [129, 86, 383, 764] | 678 | 764 | LR | 210903 | b5484a7e20dc12b1 |
| art/world/hd2d/chars/minimax/walk_right_02.png | 281x750 | 254x677 | [129, 87, 383, 764] | 677 | 764 | LR | 222727 | 0b3f63ce708cbf67 |
| art/world/hd2d/chars/minimax/walk_right_03.png | 292x746 | 264x673 | [124, 91, 388, 764] | 673 | 764 | LR | 223823 | ef785aeb0f64710c |
| art/world/hd2d/chars/minimax/walk_right_04.png | 277x755 | 250x681 | [131, 83, 381, 764] | 681 | 764 | LR | 213785 | 90294f5c6553571a |
| art/world/hd2d/chars/minimax/walk_right_05.png | 282x742 | 254x670 | [129, 94, 383, 764] | 670 | 764 | LR | 212656 | 7d8927f0bd8af240 |
| art/world/hd2d/chars/stepfun/walk_down_00.png | 352x933 | 255x675 | [128, 89, 383, 764] | 675 | 764 | LR | 247462 | 8a3701c28dba2315 |
| art/world/hd2d/chars/stepfun/walk_down_01.png | 327x923 | 237x668 | [137, 96, 374, 764] | 668 | 764 | LR | 244560 | 2a880dfe2636044f |
| art/world/hd2d/chars/stepfun/walk_down_02.png | 333x932 | 241x675 | [135, 89, 376, 764] | 675 | 764 | LR | 253903 | 85d03f13a82e6951 |
| art/world/hd2d/chars/stepfun/walk_down_03.png | 333x934 | 241x676 | [135, 88, 376, 764] | 676 | 764 | LR | 250630 | 9d28e20012bb9a37 |
| art/world/hd2d/chars/stepfun/walk_down_04.png | 330x925 | 239x670 | [136, 94, 375, 764] | 670 | 764 | LR | 248610 | 57b576e6d947299a |
| art/world/hd2d/chars/stepfun/walk_down_05.png | 373x934 | 270x676 | [121, 88, 391, 764] | 676 | 764 | LR | 252780 | f91bd56319e5416d |
| art/world/hd2d/chars/stepfun/walk_up_00.png | 385x838 | 310x675 | [101, 89, 411, 764] | 675 | 764 | LR | 213451 | 49313cd5c829481a |
| art/world/hd2d/chars/stepfun/walk_up_01.png | 336x832 | 271x670 | [120, 94, 391, 764] | 670 | 764 | LR | 198330 | ecbc5946f9538f7a |
| art/world/hd2d/chars/stepfun/walk_up_02.png | 305x823 | 246x663 | [133, 101, 379, 764] | 663 | 764 | LR | 191147 | 207d3307295460cd |
| art/world/hd2d/chars/stepfun/walk_up_03.png | 310x838 | 250x675 | [131, 89, 381, 764] | 675 | 764 | R | 197648 | 4a1fec0a88a4c2d9 |
| art/world/hd2d/chars/stepfun/walk_up_04.png | 334x841 | 269x677 | [121, 87, 390, 764] | 677 | 764 | LR | 211349 | 1cd6861121e2598f |
| art/world/hd2d/chars/stepfun/walk_up_05.png | 354x847 | 285x682 | [113, 82, 398, 764] | 682 | 764 | - | 220659 | 1d63855aa2a5f610 |
| art/world/hd2d/chars/stepfun/walk_left_00.png | 379x1016 | 252x675 | [130, 89, 382, 764] | 675 | 764 | R | 180643 | 59246a9e909a38e3 |
| art/world/hd2d/chars/stepfun/walk_left_01.png | 342x1019 | 227x677 | [142, 87, 369, 764] | 677 | 764 | LR | 183284 | b7843aa2737c0aa7 |
| art/world/hd2d/chars/stepfun/walk_left_02.png | 342x1006 | 227x669 | [142, 95, 369, 764] | 669 | 764 | LR | 181142 | 3ef93e5ecc34b822 |
| art/world/hd2d/chars/stepfun/walk_left_03.png | 320x1006 | 213x669 | [149, 95, 362, 764] | 669 | 764 | LR | 172463 | 49a1dbd53fb3ffef |
| art/world/hd2d/chars/stepfun/walk_left_04.png | 331x1024 | 220x681 | [146, 83, 366, 764] | 681 | 764 | LR | 177677 | 891c2382d0ba452c |
| art/world/hd2d/chars/stepfun/walk_left_05.png | 330x1015 | 219x675 | [146, 89, 365, 764] | 675 | 764 | LR | 176851 | a95b067571028242 |
| art/world/hd2d/chars/stepfun/walk_right_00.png | 335x849 | 269x682 | [121, 82, 390, 764] | 682 | 764 | R | 192906 | d88a7665f15856e1 |
| art/world/hd2d/chars/stepfun/walk_right_01.png | 342x844 | 275x678 | [118, 86, 393, 764] | 678 | 764 | R | 191923 | 68ad5db36af81ec1 |
| art/world/hd2d/chars/stepfun/walk_right_02.png | 348x825 | 280x663 | [116, 101, 396, 764] | 663 | 764 | LR | 194453 | 77eed64d08feb512 |
| art/world/hd2d/chars/stepfun/walk_right_03.png | 326x851 | 262x684 | [125, 80, 387, 764] | 684 | 764 | LR | 191778 | 24e659e38fd59b2d |
| art/world/hd2d/chars/stepfun/walk_right_04.png | 338x836 | 272x672 | [120, 92, 392, 764] | 672 | 764 | LR | 189113 | dc95cd0d8644194a |
| art/world/hd2d/chars/stepfun/walk_right_05.png | 354x835 | 284x671 | [114, 93, 398, 764] | 671 | 764 | LR | 196307 | fc46d984fdc28ebe |
| art/world/hd2d/chars/hunyuan/walk_down_00.png | 367x870 | 285x676 | [113, 88, 398, 764] | 676 | 764 | R | 247733 | 62fc527e85e54406 |
| art/world/hd2d/chars/hunyuan/walk_down_01.png | 324x860 | 252x668 | [130, 96, 382, 764] | 668 | 764 | LR | 248212 | 6a8ab02a5ebbf55e |
| art/world/hd2d/chars/hunyuan/walk_down_02.png | 327x867 | 254x674 | [129, 90, 383, 764] | 674 | 764 | LR | 249131 | 004b0e58a63228cd |
| art/world/hd2d/chars/hunyuan/walk_down_03.png | 328x871 | 255x677 | [128, 87, 383, 764] | 677 | 764 | R | 248618 | aa28ca0375e78ce4 |
| art/world/hd2d/chars/hunyuan/walk_down_04.png | 329x871 | 256x677 | [128, 87, 384, 764] | 677 | 764 | LR | 256592 | e9928acc838cde03 |
| art/world/hd2d/chars/hunyuan/walk_down_05.png | 357x867 | 277x674 | [117, 90, 394, 764] | 674 | 764 | L | 256511 | fa4c548916ff872b |
| art/world/hd2d/chars/hunyuan/walk_up_00.png | 351x734 | 317x663 | [97, 101, 414, 764] | 663 | 764 | R | 231314 | 4097ea0cf12beb8c |
| art/world/hd2d/chars/hunyuan/walk_up_01.png | 369x755 | 333x682 | [89, 82, 422, 764] | 682 | 764 | LR | 242471 | dfad0899f94e22bf |
| art/world/hd2d/chars/hunyuan/walk_up_02.png | 326x741 | 294x669 | [109, 95, 403, 764] | 669 | 764 | LR | 231581 | 2c4ad520594cece7 |
| art/world/hd2d/chars/hunyuan/walk_up_03.png | 308x741 | 278x669 | [117, 95, 395, 764] | 669 | 764 | LR | 222104 | 8006ab1fc42e4f34 |
| art/world/hd2d/chars/hunyuan/walk_up_04.png | 303x754 | 274x681 | [119, 83, 393, 764] | 681 | 764 | L | 219480 | bf918caa2036dc66 |
| art/world/hd2d/chars/hunyuan/walk_up_05.png | 376x764 | 340x690 | [86, 74, 426, 764] | 690 | 764 | R | 244392 | 3495ef4e61cd777c |
| art/world/hd2d/chars/hunyuan/walk_left_00.png | 382x952 | 271x675 | [120, 89, 391, 764] | 675 | 764 | R | 212350 | ebd6b6d5d170233b |
| art/world/hd2d/chars/hunyuan/walk_left_01.png | 333x953 | 236x676 | [138, 88, 374, 764] | 676 | 764 | LR | 200523 | e62a2f128c981fc2 |
| art/world/hd2d/chars/hunyuan/walk_left_02.png | 339x939 | 240x666 | [136, 98, 376, 764] | 666 | 764 | LR | 195115 | e29bd8094bbcca6b |
| art/world/hd2d/chars/hunyuan/walk_left_03.png | 296x952 | 210x675 | [151, 89, 361, 764] | 675 | 764 | LR | 193062 | 261229daac74b40d |
| art/world/hd2d/chars/hunyuan/walk_left_04.png | 325x956 | 230x678 | [141, 86, 371, 764] | 678 | 764 | LR | 206869 | 03d411446ffc4133 |
| art/world/hd2d/chars/hunyuan/walk_left_05.png | 370x950 | 262x674 | [125, 90, 387, 764] | 674 | 764 | LR | 211425 | 842f063729d3385a |
| art/world/hd2d/chars/hunyuan/walk_right_00.png | 379x858 | 298x674 | [107, 90, 405, 764] | 674 | 764 | LR | 255006 | fd0a9b510b475d02 |
| art/world/hd2d/chars/hunyuan/walk_right_01.png | 323x861 | 254x677 | [129, 87, 383, 764] | 677 | 764 | R | 219734 | 13d84cb046469a1f |
| art/world/hd2d/chars/hunyuan/walk_right_02.png | 306x858 | 240x674 | [136, 90, 376, 764] | 674 | 764 | R | 208961 | d9ba82677bd029f8 |
| art/world/hd2d/chars/hunyuan/walk_right_03.png | 304x858 | 239x674 | [136, 90, 375, 764] | 674 | 764 | R | 223518 | 67d5dee170b1bd00 |
| art/world/hd2d/chars/hunyuan/walk_right_04.png | 342x860 | 269x676 | [121, 88, 390, 764] | 676 | 764 | R | 249256 | f392901f73e3e4ea |
| art/world/hd2d/chars/hunyuan/walk_right_05.png | 374x861 | 294x677 | [109, 87, 403, 764] | 677 | 764 | LR | 256861 | 97491ee80852098b |
| art/world/hd2d/chars/ling/walk_down_00.png | 346x967 | 246x686 | [133, 78, 379, 764] | 686 | 764 | R | 260915 | caa663e6673ff340 |
| art/world/hd2d/chars/ling/walk_down_01.png | 331x952 | 235x676 | [138, 88, 373, 764] | 676 | 764 | LR | 250531 | 2dda042ec5b092bf |
| art/world/hd2d/chars/ling/walk_down_02.png | 326x950 | 231x674 | [140, 90, 371, 764] | 674 | 764 | LR | 247359 | 3721ce34ab1f1e38 |
| art/world/hd2d/chars/ling/walk_down_03.png | 326x945 | 231x671 | [140, 93, 371, 764] | 671 | 764 | LR | 248399 | 7792363812af30e3 |
| art/world/hd2d/chars/ling/walk_down_04.png | 331x944 | 235x670 | [138, 94, 373, 764] | 670 | 764 | LR | 253178 | 281b7bb43953bbdf |
| art/world/hd2d/chars/ling/walk_down_05.png | 375x967 | 266x686 | [123, 78, 389, 764] | 686 | 764 | LR | 265542 | 73b02ff77608867e |
| art/world/hd2d/chars/ling/walk_up_00.png | 331x749 | 297x671 | [107, 93, 404, 764] | 671 | 764 | R | 252751 | 873d0ed873a1b00a |
| art/world/hd2d/chars/ling/walk_up_01.png | 317x754 | 284x676 | [114, 88, 398, 764] | 676 | 764 | R | 232559 | ffd52f6981162e64 |
| art/world/hd2d/chars/ling/walk_up_02.png | 317x758 | 284x679 | [114, 85, 398, 764] | 679 | 764 | R | 241140 | c392b202e8c6c248 |
| art/world/hd2d/chars/ling/walk_up_03.png | 317x755 | 284x677 | [114, 87, 398, 764] | 677 | 764 | R | 231995 | a9d8a6920179d33b |
| art/world/hd2d/chars/ling/walk_up_04.png | 316x752 | 283x674 | [114, 90, 397, 764] | 674 | 764 | R | 239354 | ad8393eceee9476f |
| art/world/hd2d/chars/ling/walk_up_05.png | 336x749 | 301x671 | [105, 93, 406, 764] | 671 | 764 | - | 251590 | d77181b159649876 |
| art/world/hd2d/chars/ling/walk_left_00.png | 349x827 | 283x670 | [114, 94, 397, 764] | 670 | 764 | R | 226082 | 64f9a9bfaddc48d2 |
| art/world/hd2d/chars/ling/walk_left_01.png | 319x834 | 258x675 | [127, 89, 385, 764] | 675 | 764 | LR | 223430 | cc2734e2bbca935f |
| art/world/hd2d/chars/ling/walk_left_02.png | 325x833 | 263x675 | [124, 89, 387, 764] | 675 | 764 | LR | 221424 | b86dbde4341d4a5d |
| art/world/hd2d/chars/ling/walk_left_03.png | 300x838 | 243x679 | [134, 85, 377, 764] | 679 | 764 | L | 220189 | d3d92979f9194508 |
| art/world/hd2d/chars/ling/walk_left_04.png | 339x835 | 275x676 | [118, 88, 393, 764] | 676 | 764 | R | 223109 | f2f446663305e933 |
| art/world/hd2d/chars/ling/walk_left_05.png | 374x828 | 303x671 | [104, 93, 407, 764] | 671 | 764 | L | 226134 | 5d58442f4d625180 |
| art/world/hd2d/chars/ling/walk_right_00.png | 363x812 | 295x659 | [108, 105, 403, 764] | 659 | 764 | R | 231137 | d794de3b3b6fce6a |
| art/world/hd2d/chars/ling/walk_right_01.png | 327x833 | 265x676 | [123, 88, 388, 764] | 676 | 764 | LR | 212584 | 38dd893d3f5b2736 |
| art/world/hd2d/chars/ling/walk_right_02.png | 321x831 | 260x674 | [126, 90, 386, 764] | 674 | 764 | LR | 207738 | 725cc0e697dd9928 |
| art/world/hd2d/chars/ling/walk_right_03.png | 327x831 | 265x674 | [123, 90, 388, 764] | 674 | 764 | LR | 232598 | 73d0a563f7a47b6e |
| art/world/hd2d/chars/ling/walk_right_04.png | 320x834 | 260x677 | [126, 87, 386, 764] | 677 | 764 | LR | 233709 | a1bdb46c18fd7777 |
| art/world/hd2d/chars/ling/walk_right_05.png | 355x833 | 288x676 | [112, 88, 400, 764] | 676 | 764 | L | 235293 | f7205034b26cfbb2 |
