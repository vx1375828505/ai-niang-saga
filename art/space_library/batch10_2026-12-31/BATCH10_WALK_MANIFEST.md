# AI娘 batch10 随行搭档四向行走清单（2026-12-31）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。生图空间 ainiang-sheng-tu-kong-jian，一人四张单向表。只美术，未合 main，未改生产代码。

## 交付：96/96 帧（llama/longcat/unisound/mistral × down/up/left/right × 6）

| ID | down | up | left | right | 高度范围 |
|---|---|---|---|---|---|
| llama | 6/6 | 6/6 | 6/6 | 6/6 | 662-682 |
| longcat | 6/6 | 6/6 | 6/6 | 6/6 | 664-685 |
| unisound | 6/6 | 6/6 | 6/6 | 6/6 | 663-690 |
| mistral | 6/6 | 6/6 | 6/6 | 6/6 | 636-688 |

## 原表实际人数（逐张目检）

- batch10_walk_llama_down.webp: 6 人（seps=[0, 350, 678, 1010, 1324, 1695, 2048]）
- batch10_walk_llama_up.webp: 6 人（seps=[0, 362, 722, 1047, 1366, 1701, 2048]）
- batch10_walk_llama_left.webp: 6 人（seps=[0, 385, 713, 1025, 1320, 1661, 2048]）
- batch10_walk_llama_right.webp: 6 人（seps=[0, 366, 726, 1068, 1358, 1729, 2048]）
- batch10_walk_longcat_down.webp: 6 人（seps=[0, 385, 725, 1060, 1383, 1714, 2048]）
- batch10_walk_longcat_up.webp: 6 人（seps=[0, 385, 708, 1008, 1336, 1666, 2048]）
- batch10_walk_longcat_left.webp: 6 人（seps=[0, 385, 722, 1046, 1362, 1673, 2048]）
- batch10_walk_longcat_right.webp: 6 人（seps=[0, 385, 672, 1004, 1353, 1675, 2048]）
- batch10_walk_unisound_down.webp: 6 人（seps=[0, 353, 682, 1018, 1359, 1693, 2048]）
- batch10_walk_unisound_up.webp: 6 人（seps=[0, 353, 684, 1023, 1356, 1686, 2048]）
- batch10_walk_unisound_left.webp: 6 人（seps=[0, 360, 692, 1020, 1357, 1686, 2048]）
- batch10_walk_unisound_right.webp: 6 人（seps=[0, 364, 697, 1034, 1356, 1678, 2048]）
- batch10_walk_mistral_down.webp: 6 人（seps=[0, 360, 698, 1013, 1349, 1683, 2048]）
- batch10_walk_mistral_up.webp: 6 人（seps=[0, 370, 709, 1023, 1326, 1661, 2048]）
- batch10_walk_mistral_left.webp: 6 人（seps=[0, 375, 704, 1027, 1343, 1667, 2048]）
- batch10_walk_mistral_right.webp: 6 人（seps=[0, 337, 663, 991, 1320, 1661, 2048]）

## 加工与校验

- 单行表投影谷值分隔线切分，品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色，只保留最大连通域去邻格碎片。
- 每方向中位高归一 ~675px，512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中（中心≈256）。
- 校验：96/96 尺寸/模式、四角 alpha=0、bbox 底 764、sha256 96 个全不同无复制占位；相邻帧差（含05→00）与 left 非 right 镜像差见 JSON validation；up 纯背无脸、left 朝左、right 朝右逐格目检（接触表 contact_<id>.jpg）。

## 目检残余（交 Codex/Dot 判断）

- batch10 id295-310 16表96帧逐格目检：四人四向方向正确，up无脸，left朝左right朝右，签名件可辨（llama长耳、longcat猫耳卷尾、unisound蓬松双马尾、mistral浅蓝发金月牙）。
- 残余：unisound up双马尾偏丸子状；llama down步幅偏小；longcat尾巴个别帧贴近格边但未并格；mistral down斗篷偏单侧。待Codex/Dot游戏内验收，不报已验收。

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（见下表）
- 原表+接触表+本清单：art/space_library/batch10_2026-12-31/

| path | src | out | bbox | height | foot | edge | bytes | sha256[:16] |
|---|---|---|---|---|---|---|---|---|
| art/world/hd2d/chars/llama/walk_down_00.png | 350x1033 | 229x676 | [141, 88, 370, 764] | 676 | 764 | LR | 195636 | 69fdfedf80471926 |
| art/world/hd2d/chars/llama/walk_down_01.png | 328x1033 | 215x676 | [148, 88, 363, 764] | 676 | 764 | LR | 192560 | c38f9d69a5f6232e |
| art/world/hd2d/chars/llama/walk_down_02.png | 332x1033 | 217x676 | [147, 88, 364, 764] | 676 | 764 | LR | 198910 | 3993ebf5c7e8e481 |
| art/world/hd2d/chars/llama/walk_down_03.png | 314x1029 | 206x674 | [153, 90, 359, 764] | 674 | 764 | LR | 199945 | 32ab3df542737622 |
| art/world/hd2d/chars/llama/walk_down_04.png | 371x1018 | 243x666 | [134, 98, 377, 764] | 666 | 764 | LR | 229488 | 0f5ebe8a062d91e8 |
| art/world/hd2d/chars/llama/walk_down_05.png | 353x1028 | 231x673 | [140, 91, 371, 764] | 673 | 764 | LR | 209404 | 0fb36c2c6e778e11 |
| art/world/hd2d/chars/llama/walk_up_00.png | 362x872 | 278x671 | [117, 93, 395, 764] | 671 | 764 | LR | 194324 | f15ad48f5518e1df |
| art/world/hd2d/chars/llama/walk_up_01.png | 360x877 | 277x675 | [117, 89, 394, 764] | 675 | 764 | LR | 190185 | 7c14f34bd393029c |
| art/world/hd2d/chars/llama/walk_up_02.png | 325x873 | 250x672 | [131, 92, 381, 764] | 672 | 764 | LR | 190341 | adcde17ca78b7e94 |
| art/world/hd2d/chars/llama/walk_up_03.png | 319x878 | 245x675 | [133, 89, 378, 764] | 675 | 764 | LR | 191332 | 762be5ae7a4f5bbd |
| art/world/hd2d/chars/llama/walk_up_04.png | 335x887 | 258x682 | [127, 82, 385, 764] | 682 | 764 | LR | 191659 | dfbd7388d2c8bacd |
| art/world/hd2d/chars/llama/walk_up_05.png | 347x878 | 267x675 | [122, 89, 389, 764] | 675 | 764 | LR | 179987 | 43043f0e52f66ca3 |
| art/world/hd2d/chars/llama/walk_left_00.png | 362x836 | 287x663 | [112, 101, 399, 764] | 663 | 764 | R | 192545 | d41564c4b79002d0 |
| art/world/hd2d/chars/llama/walk_left_01.png | 328x858 | 260x681 | [126, 83, 386, 764] | 681 | 764 | LR | 185730 | aa81d1e8ca19834b |
| art/world/hd2d/chars/llama/walk_left_02.png | 312x834 | 248x662 | [132, 102, 380, 764] | 662 | 764 | LR | 192081 | c452e00481a24585 |
| art/world/hd2d/chars/llama/walk_left_03.png | 295x845 | 234x671 | [139, 93, 373, 764] | 671 | 764 | LR | 190881 | b3ab1647b2b5a138 |
| art/world/hd2d/chars/llama/walk_left_04.png | 341x856 | 271x679 | [120, 85, 391, 764] | 679 | 764 | LR | 213512 | 8e7af0362aa1798b |
| art/world/hd2d/chars/llama/walk_left_05.png | 362x858 | 287x681 | [112, 83, 399, 764] | 681 | 764 | L | 211898 | 1e91239d611a2566 |
| art/world/hd2d/chars/llama/walk_right_00.png | 366x977 | 254x679 | [129, 85, 383, 764] | 679 | 764 | LR | 203863 | bda9233440aa1739 |
| art/world/hd2d/chars/llama/walk_right_01.png | 360x974 | 250x677 | [131, 87, 381, 764] | 677 | 764 | LR | 207995 | e5dbab748a3f158b |
| art/world/hd2d/chars/llama/walk_right_02.png | 342x971 | 238x675 | [137, 89, 375, 764] | 675 | 764 | LR | 200877 | 5d569f9feac9d4b4 |
| art/world/hd2d/chars/llama/walk_right_03.png | 290x972 | 201x675 | [155, 89, 356, 764] | 675 | 764 | LR | 179645 | 85be43642bda73f8 |
| art/world/hd2d/chars/llama/walk_right_04.png | 371x959 | 258x666 | [127, 98, 385, 764] | 666 | 764 | LR | 220862 | fc31f533b314df71 |
| art/world/hd2d/chars/llama/walk_right_05.png | 319x961 | 222x668 | [145, 96, 367, 764] | 668 | 764 | LR | 165970 | 2682620d42f8e601 |
| art/world/hd2d/chars/longcat/walk_down_00.png | 385x790 | 328x674 | [92, 90, 420, 764] | 674 | 764 | LR | 283543 | 9b29cff7d6587483 |
| art/world/hd2d/chars/longcat/walk_down_01.png | 340x802 | 290x684 | [111, 80, 401, 764] | 684 | 764 | LR | 253898 | 8b0a2723bc568409 |
| art/world/hd2d/chars/longcat/walk_down_02.png | 335x793 | 286x676 | [113, 88, 399, 764] | 676 | 764 | LR | 257149 | 7a87a8f9e6c94a59 |
| art/world/hd2d/chars/longcat/walk_down_03.png | 323x782 | 275x667 | [118, 97, 393, 764] | 667 | 764 | LR | 260781 | 2c0fbcd48f09a722 |
| art/world/hd2d/chars/longcat/walk_down_04.png | 331x801 | 282x683 | [115, 81, 397, 764] | 683 | 764 | LR | 252533 | 115fdb57d7fa3b39 |
| art/world/hd2d/chars/longcat/walk_down_05.png | 301x787 | 257x671 | [127, 93, 384, 764] | 671 | 764 | L | 245622 | b4b6b785ec6d4860 |
| art/world/hd2d/chars/longcat/walk_up_00.png | 352x926 | 257x675 | [127, 89, 384, 764] | 675 | 764 | R | 199258 | d584c39341865bbf |
| art/world/hd2d/chars/longcat/walk_up_01.png | 323x931 | 235x679 | [138, 85, 373, 764] | 679 | 764 | LR | 177525 | f22ece83ca021e4f |
| art/world/hd2d/chars/longcat/walk_up_02.png | 300x924 | 219x674 | [146, 90, 365, 764] | 674 | 764 | LR | 188416 | edae7bb00055e485 |
| art/world/hd2d/chars/longcat/walk_up_03.png | 327x925 | 238x674 | [137, 90, 375, 764] | 674 | 764 | R | 190768 | 3f4237fb196a0b16 |
| art/world/hd2d/chars/longcat/walk_up_04.png | 329x926 | 240x675 | [136, 89, 376, 764] | 675 | 764 | R | 197719 | dbf62075211f9942 |
| art/world/hd2d/chars/longcat/walk_up_05.png | 362x935 | 264x682 | [124, 82, 388, 764] | 682 | 764 | L | 176711 | ad07b1e3a3646384 |
| art/world/hd2d/chars/longcat/walk_left_00.png | 384x856 | 303x676 | [104, 88, 407, 764] | 676 | 764 | R | 217130 | 750c9a12b796f4bd |
| art/world/hd2d/chars/longcat/walk_left_01.png | 337x853 | 266x673 | [123, 91, 389, 764] | 673 | 764 | LR | 199965 | 4e38fcde99a7d46d |
| art/world/hd2d/chars/longcat/walk_left_02.png | 324x853 | 256x673 | [128, 91, 384, 764] | 673 | 764 | LR | 197797 | 93884744dc502e8f |
| art/world/hd2d/chars/longcat/walk_left_03.png | 316x857 | 249x677 | [131, 87, 380, 764] | 677 | 764 | LR | 199697 | 72ace5973fa8f866 |
| art/world/hd2d/chars/longcat/walk_left_04.png | 311x858 | 246x677 | [133, 87, 379, 764] | 677 | 764 | LR | 200249 | f218292c3c2e6381 |
| art/world/hd2d/chars/longcat/walk_left_05.png | 372x854 | 294x674 | [109, 90, 403, 764] | 674 | 764 | L | 210312 | e7af39440950bc9c |
| art/world/hd2d/chars/longcat/walk_right_00.png | 378x842 | 301x669 | [105, 95, 406, 764] | 669 | 764 | R | 228202 | 8691192ff5d7f645 |
| art/world/hd2d/chars/longcat/walk_right_01.png | 287x835 | 228x664 | [142, 100, 370, 764] | 664 | 764 | LR | 198307 | a54c05be0919d0aa |
| art/world/hd2d/chars/longcat/walk_right_02.png | 332x846 | 264x673 | [124, 91, 388, 764] | 673 | 764 | LR | 220741 | 85b68bdc1129e88c |
| art/world/hd2d/chars/longcat/walk_right_03.png | 349x852 | 277x677 | [117, 87, 394, 764] | 677 | 764 | LR | 213697 | 4ab6dd6a9ac9596e |
| art/world/hd2d/chars/longcat/walk_right_04.png | 322x858 | 256x682 | [128, 82, 384, 764] | 682 | 764 | LR | 213611 | 692e5d278772af99 |
| art/world/hd2d/chars/longcat/walk_right_05.png | 352x862 | 280x685 | [116, 79, 396, 764] | 685 | 764 | L | 223821 | c76153c52bae05be |
| art/world/hd2d/chars/unisound/walk_down_00.png | 348x705 | 333x675 | [89, 89, 422, 764] | 675 | 764 | R | 266433 | bbaf251da53e728e |
| art/world/hd2d/chars/unisound/walk_down_01.png | 329x704 | 315x675 | [98, 89, 413, 764] | 675 | 764 | LR | 236910 | 201d66ae916aecb6 |
| art/world/hd2d/chars/unisound/walk_down_02.png | 336x711 | 322x681 | [95, 83, 417, 764] | 681 | 764 | LR | 235518 | d1a31dfdb714a5a8 |
| art/world/hd2d/chars/unisound/walk_down_03.png | 341x699 | 327x670 | [92, 94, 419, 764] | 670 | 764 | LR | 265495 | 0767c1806e2a004d |
| art/world/hd2d/chars/unisound/walk_down_04.png | 334x706 | 320x676 | [96, 88, 416, 764] | 676 | 764 | LR | 254687 | 72df1244a10214e1 |
| art/world/hd2d/chars/unisound/walk_down_05.png | 351x704 | 336x675 | [88, 89, 424, 764] | 675 | 764 | L | 268445 | de5706ddaea95fb0 |
| art/world/hd2d/chars/unisound/walk_up_00.png | 350x717 | 323x663 | [94, 101, 417, 764] | 663 | 764 | R | 211246 | 0b525958574cefe3 |
| art/world/hd2d/chars/unisound/walk_up_01.png | 328x747 | 303x690 | [104, 74, 407, 764] | 690 | 764 | R | 202642 | f038d3347361f871 |
| art/world/hd2d/chars/unisound/walk_up_02.png | 338x725 | 312x670 | [100, 94, 412, 764] | 670 | 764 | R | 210959 | ffd01b23b7e1d23a |
| art/world/hd2d/chars/unisound/walk_up_03.png | 333x730 | 308x675 | [102, 89, 410, 764] | 675 | 764 | LR | 209335 | 6d209ac94f21b4f7 |
| art/world/hd2d/chars/unisound/walk_up_04.png | 329x731 | 304x675 | [104, 89, 408, 764] | 675 | 764 | R | 206187 | 015e468158e14b64 |
| art/world/hd2d/chars/unisound/walk_up_05.png | 357x731 | 330x675 | [91, 89, 421, 764] | 675 | 764 | R | 214553 | c70c1c3cdd4dbe01 |
| art/world/hd2d/chars/unisound/walk_left_00.png | 327x948 | 232x674 | [140, 90, 372, 764] | 674 | 764 | R | 180030 | 2bc333fb810ba17c |
| art/world/hd2d/chars/unisound/walk_left_01.png | 332x952 | 236x677 | [138, 87, 374, 764] | 677 | 764 | LR | 180685 | f1b5e0848bf7b20e |
| art/world/hd2d/chars/unisound/walk_left_02.png | 328x950 | 233x675 | [139, 89, 372, 764] | 675 | 764 | LR | 177472 | ee8ff957d0dda95e |
| art/world/hd2d/chars/unisound/walk_left_03.png | 337x948 | 240x674 | [136, 90, 376, 764] | 674 | 764 | LR | 181023 | 861c493f2309a871 |
| art/world/hd2d/chars/unisound/walk_left_04.png | 329x949 | 234x675 | [139, 89, 373, 764] | 675 | 764 | LR | 179972 | 067f229d48fdc10e |
| art/world/hd2d/chars/unisound/walk_left_05.png | 333x953 | 237x677 | [137, 87, 374, 764] | 677 | 764 | - | 181342 | 74e40515ef237b8a |
| art/world/hd2d/chars/unisound/walk_right_00.png | 342x866 | 267x677 | [122, 87, 389, 764] | 677 | 764 | R | 230084 | dcd1d69e63dfa1af |
| art/world/hd2d/chars/unisound/walk_right_01.png | 332x869 | 259x679 | [126, 85, 385, 764] | 679 | 764 | R | 213706 | 8dfb12f05fdb00f7 |
| art/world/hd2d/chars/unisound/walk_right_02.png | 337x850 | 263x664 | [124, 100, 387, 764] | 664 | 764 | LR | 214117 | 9ec9c136181b381f |
| art/world/hd2d/chars/unisound/walk_right_03.png | 322x859 | 252x671 | [130, 93, 382, 764] | 671 | 764 | LR | 220172 | d073a74df2fccdcb |
| art/world/hd2d/chars/unisound/walk_right_04.png | 322x871 | 252x680 | [130, 84, 382, 764] | 680 | 764 | LR | 214375 | e6e8585e9a42eeff |
| art/world/hd2d/chars/unisound/walk_right_05.png | 363x862 | 284x673 | [114, 91, 398, 764] | 673 | 764 | - | 234767 | 190e17e41b07fe7f |
| art/world/hd2d/chars/mistral/walk_down_00.png | 360x674 | 361x676 | [75, 88, 436, 764] | 676 | 764 | LR | 314329 | ae6aef2117a5aa47 |
| art/world/hd2d/chars/mistral/walk_down_01.png | 338x670 | 339x672 | [86, 92, 425, 764] | 672 | 764 | LR | 301327 | 6af458e8a99a1ae0 |
| art/world/hd2d/chars/mistral/walk_down_02.png | 315x672 | 316x674 | [98, 90, 414, 764] | 674 | 764 | LR | 294721 | 06d3eac86697239d |
| art/world/hd2d/chars/mistral/walk_down_03.png | 336x665 | 337x667 | [87, 97, 424, 764] | 667 | 764 | LR | 297682 | ecbed5ff5c3f4ef9 |
| art/world/hd2d/chars/mistral/walk_down_04.png | 334x674 | 335x676 | [88, 88, 423, 764] | 676 | 764 | LR | 301937 | 184aa9c254a824e5 |
| art/world/hd2d/chars/mistral/walk_down_05.png | 340x675 | 341x677 | [85, 87, 426, 764] | 677 | 764 | L | 302562 | 670d59b0b6cb9ea1 |
| art/world/hd2d/chars/mistral/walk_up_00.png | 370x796 | 304x654 | [104, 110, 408, 764] | 654 | 764 | LR | 230783 | d3ce7ec5c8db88f5 |
| art/world/hd2d/chars/mistral/walk_up_01.png | 339x819 | 278x673 | [117, 91, 395, 764] | 673 | 764 | LR | 221514 | cb0d3616b89e8ab1 |
| art/world/hd2d/chars/mistral/walk_up_02.png | 314x774 | 258x636 | [127, 128, 385, 764] | 636 | 764 | LR | 204606 | 4ffaef2b696118e6 |
| art/world/hd2d/chars/mistral/walk_up_03.png | 303x828 | 249x680 | [131, 84, 380, 764] | 680 | 764 | LR | 211745 | 5a0b2ed78492ff6d |
| art/world/hd2d/chars/mistral/walk_up_04.png | 335x825 | 275x677 | [118, 87, 393, 764] | 677 | 764 | LR | 224328 | 21f9ab7884a2218e |
| art/world/hd2d/chars/mistral/walk_up_05.png | 361x828 | 296x680 | [108, 84, 404, 764] | 680 | 764 | L | 228446 | 6e7e622c8da9446c |
| art/world/hd2d/chars/mistral/walk_left_00.png | 370x774 | 313x656 | [99, 108, 412, 764] | 656 | 764 | R | 218587 | 6070e8af44733195 |
| art/world/hd2d/chars/mistral/walk_left_01.png | 329x805 | 279x682 | [116, 82, 395, 764] | 682 | 764 | LR | 237947 | 3e68057bdd83fd04 |
| art/world/hd2d/chars/mistral/walk_left_02.png | 323x792 | 274x671 | [119, 93, 393, 764] | 671 | 764 | LR | 231650 | 50c1b85c8f1cbc46 |
| art/world/hd2d/chars/mistral/walk_left_03.png | 316x795 | 268x673 | [122, 91, 390, 764] | 673 | 764 | LR | 228039 | 701c4066a44357a2 |
| art/world/hd2d/chars/mistral/walk_left_04.png | 324x799 | 274x677 | [119, 87, 393, 764] | 677 | 764 | LR | 229538 | 5d157ab9026df56f |
| art/world/hd2d/chars/mistral/walk_left_05.png | 381x812 | 323x688 | [94, 76, 417, 764] | 688 | 764 | LR | 245136 | 274ba7aeefba0d84 |
| art/world/hd2d/chars/mistral/walk_right_00.png | 337x765 | 295x670 | [108, 94, 403, 764] | 670 | 764 | LR | 254646 | 0880740f22971aad |
| art/world/hd2d/chars/mistral/walk_right_01.png | 326x777 | 285x680 | [113, 84, 398, 764] | 680 | 764 | LR | 251765 | 296b74739dc31152 |
| art/world/hd2d/chars/mistral/walk_right_02.png | 328x767 | 287x671 | [112, 93, 399, 764] | 671 | 764 | LR | 246148 | 7b7decbb888d3dff |
| art/world/hd2d/chars/mistral/walk_right_03.png | 329x769 | 288x673 | [112, 91, 400, 764] | 673 | 764 | LR | 246967 | f0ffac5bde83c063 |
| art/world/hd2d/chars/mistral/walk_right_04.png | 341x773 | 299x677 | [106, 87, 405, 764] | 677 | 764 | LR | 260125 | 106a23124858fca9 |
| art/world/hd2d/chars/mistral/walk_right_05.png | 363x773 | 318x677 | [97, 87, 415, 764] | 677 | 764 | L | 258613 | 760fdf6606f4926c |
