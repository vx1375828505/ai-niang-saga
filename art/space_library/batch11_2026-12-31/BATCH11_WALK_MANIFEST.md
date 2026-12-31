# AI娘 batch11 随行搭档四向行走清单（2026-12-31）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。生图空间 ainiang-sheng-tu-kong-jian 组 batch11_随行搭档四向行走，一人四张单向表。只美术，未合 main，未改生产代码，未发版。

## 交付：96/96 帧（mimo/cursor/nemotron/rwkv × down/up/left/right × 6）

| ID | down | up | left | right | 高度范围 |
|---|---|---|---|---|---|
| mimo | 6/6 | 6/6 | 6/6 | 6/6 | 656-682 |
| cursor | 6/6 | 6/6 | 6/6 | 6/6 | 656-681 |
| nemotron | 6/6 | 6/6 | 6/6 | 6/6 | 638-685 |
| rwkv | 6/6 | 6/6 | 6/6 | 6/6 | 639-694 |

## 原表实际人数（逐张目检）

- batch11_walk_mimo_down.webp: 6 人（seps=[0, 385, 712, 1046, 1374, 1702, 2048]）
- batch11_walk_mimo_up.webp: 6 人（seps=[0, 354, 668, 987, 1320, 1661, 2048]）
- batch11_walk_mimo_left.webp: 6 人（seps=[0, 380, 678, 1047, 1324, 1691, 2048]）
- batch11_walk_mimo_right.webp: 6 人（seps=[0, 385, 714, 1054, 1345, 1661, 2048]）
- batch11_walk_cursor_down.webp: 6 人（seps=[0, 384, 722, 1048, 1352, 1690, 2048]）
- batch11_walk_cursor_up.webp: 6 人（seps=[0, 326, 675, 1030, 1347, 1679, 2048]）
- batch11_walk_cursor_left.webp: 6 人（seps=[0, 376, 699, 1031, 1360, 1687, 2048]）
- batch11_walk_cursor_right.webp: 6 人（seps=[0, 385, 661, 1011, 1369, 1677, 2048]）
- batch11_walk_nemotron_down.webp: 6 人（seps=[0, 385, 715, 1058, 1385, 1663, 2048]）
- batch11_walk_nemotron_up.webp: 6 人（seps=[0, 385, 675, 1046, 1356, 1661, 2048]）
- batch11_walk_nemotron_left.webp: 6 人（seps=[0, 341, 652, 979, 1391, 1681, 2048]）
- batch11_walk_nemotron_right.webp: 6 人（seps=[0, 371, 684, 1029, 1362, 1691, 2048]）
- batch11_walk_rwkv_down.webp: 6 人（seps=[0, 368, 694, 1038, 1356, 1705, 2048]）
- batch11_walk_rwkv_up.webp: 6 人（seps=[0, 373, 637, 1026, 1356, 1661, 2048]）
- batch11_walk_rwkv_left.webp: 6 人（seps=[0, 371, 719, 1021, 1374, 1690, 2048]）
- batch11_walk_rwkv_right.webp: 6 人（seps=[0, 385, 694, 1061, 1363, 1681, 2048]）

## 加工与校验

- 单行表投影谷值分隔线切分，品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色，只保留最大连通域去邻格碎片。
- 每方向中位高归一 ~675px，512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中（中心≈256），锚点 (256,768)。
- 校验：96 张尺寸/模式、四角 alpha=0、bbox 底 764、sha256 96 个全不同无复制占位；相邻帧差（含05→00）与 left/right 镜像差见 JSON validation；up 纯背无脸、left 朝左、right 朝右、四人签名件逐格目检（接触表 contact_<id>.jpg）。

## 目检残余（交 Codex/Dot 判断）

- batch11 id311-326 16表96帧逐格目检：四人四向方向正确，up无脸，left朝左right朝右，签名件可辨（mimo VR眼镜机器人包、cursor单侧马尾、nemotron金耳机宽袖、rwkv青蓝发尾金角翼）。
- 残余：mimo right眼镜偏弱、nemotron right双马尾偏高、rwkv down上衣偏深。待Codex/Dot游戏内验收。

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（见下表）
- 原表+接触表+本清单：art/space_library/batch11_2026-12-31/

| path | src | out | bbox | height | foot | edge | bytes | sha256[:16] |
|---|---|---|---|---|---|---|---|---|
| art/world/hd2d/chars/mimo/walk_down_00.png | 385x917 | 283x674 | [114, 90, 397, 764] | 674 | 764 | LR | 272776 | e4f5bfa0cf42cc0a |
| art/world/hd2d/chars/mimo/walk_down_01.png | 327x924 | 240x679 | [136, 85, 376, 764] | 679 | 764 | LR | 251157 | 9e9e5290e56982a6 |
| art/world/hd2d/chars/mimo/walk_down_02.png | 334x902 | 246x663 | [133, 101, 379, 764] | 663 | 764 | LR | 264769 | 2207b077c654dee7 |
| art/world/hd2d/chars/mimo/walk_down_03.png | 328x913 | 241x671 | [135, 93, 376, 764] | 671 | 764 | LR | 264033 | bfaa1d34ea667ff7 |
| art/world/hd2d/chars/mimo/walk_down_04.png | 328x919 | 241x676 | [135, 88, 376, 764] | 676 | 764 | LR | 264679 | 659841527abcf81c |
| art/world/hd2d/chars/mimo/walk_down_05.png | 346x920 | 254x676 | [129, 88, 383, 764] | 676 | 764 | LR | 263647 | e8601968873fc454 |
| art/world/hd2d/chars/mimo/walk_up_00.png | 315x823 | 261x682 | [125, 82, 386, 764] | 682 | 764 | R | 234751 | faba27bf2102f316 |
| art/world/hd2d/chars/mimo/walk_up_01.png | 314x814 | 260x674 | [126, 90, 386, 764] | 674 | 764 | LR | 220040 | 328f4c4970c64f29 |
| art/world/hd2d/chars/mimo/walk_up_02.png | 319x806 | 264x668 | [124, 96, 388, 764] | 668 | 764 | LR | 236001 | 16451496f470a5cc |
| art/world/hd2d/chars/mimo/walk_up_03.png | 324x813 | 268x673 | [122, 91, 390, 764] | 673 | 764 | - | 239040 | a7095fb3ddf1d7d6 |
| art/world/hd2d/chars/mimo/walk_up_04.png | 332x817 | 275x677 | [118, 87, 393, 764] | 677 | 764 | L | 234567 | f9190c5b017f442c |
| art/world/hd2d/chars/mimo/walk_up_05.png | 376x816 | 311x676 | [100, 88, 411, 764] | 676 | 764 | L | 248879 | ff0b96b48ab0d24a |
| art/world/hd2d/chars/mimo/walk_left_00.png | 380x623 | 411x673 | [50, 91, 461, 764] | 673 | 764 | LR | 289223 | aed708337a2d9594 |
| art/world/hd2d/chars/mimo/walk_left_01.png | 298x627 | 322x678 | [95, 86, 417, 764] | 678 | 764 | LR | 265149 | 5c0bc8d746cfd7de |
| art/world/hd2d/chars/mimo/walk_left_02.png | 359x621 | 388x671 | [62, 93, 450, 764] | 671 | 764 | R | 274486 | 4b59f1eddce9a462 |
| art/world/hd2d/chars/mimo/walk_left_03.png | 277x626 | 299x677 | [106, 87, 405, 764] | 677 | 764 | LR | 259304 | acf3def91b2c442e |
| art/world/hd2d/chars/mimo/walk_left_04.png | 328x631 | 355x682 | [78, 82, 433, 764] | 682 | 764 | R | 277633 | 9ba6e32f2f9617e3 |
| art/world/hd2d/chars/mimo/walk_left_05.png | 354x621 | 383x671 | [64, 93, 447, 764] | 671 | 764 | L | 287724 | 0ffe614dae114044 |
| art/world/hd2d/chars/mimo/walk_right_00.png | 372x783 | 312x656 | [100, 108, 412, 764] | 656 | 764 | R | 237831 | 584abbedbbe3ea8a |
| art/world/hd2d/chars/mimo/walk_right_01.png | 321x810 | 269x678 | [121, 86, 390, 764] | 678 | 764 | L | 204580 | 1d63106673f85cef |
| art/world/hd2d/chars/mimo/walk_right_02.png | 340x808 | 285x677 | [113, 87, 398, 764] | 677 | 764 | LR | 221076 | 5f69e9db57b25934 |
| art/world/hd2d/chars/mimo/walk_right_03.png | 291x804 | 244x673 | [134, 91, 378, 764] | 673 | 764 | LR | 192127 | 429959fd99571f5d |
| art/world/hd2d/chars/mimo/walk_right_04.png | 316x804 | 265x673 | [123, 91, 388, 764] | 673 | 764 | LR | 205265 | ff9501b2c76325a7 |
| art/world/hd2d/chars/mimo/walk_right_05.png | 368x811 | 308x679 | [102, 85, 410, 764] | 679 | 764 | L | 230457 | fc366fa468b4eb49 |
| art/world/hd2d/chars/cursor/walk_down_00.png | 371x752 | 332x674 | [90, 90, 422, 764] | 674 | 764 | R | 251246 | 7a6dee0a3c2f89cb |
| art/world/hd2d/chars/cursor/walk_down_01.png | 338x751 | 303x673 | [104, 91, 407, 764] | 673 | 764 | LR | 251271 | 758d197a69976874 |
| art/world/hd2d/chars/cursor/walk_down_02.png | 326x753 | 292x675 | [110, 89, 402, 764] | 675 | 764 | LR | 248367 | 95d089b5ed23ad71 |
| art/world/hd2d/chars/cursor/walk_down_03.png | 304x754 | 272x675 | [120, 89, 392, 764] | 675 | 764 | LR | 240019 | a8e609c675219cb0 |
| art/world/hd2d/chars/cursor/walk_down_04.png | 338x754 | 303x675 | [104, 89, 407, 764] | 675 | 764 | LR | 255361 | 4a35256737faf481 |
| art/world/hd2d/chars/cursor/walk_down_05.png | 351x755 | 314x676 | [99, 88, 413, 764] | 676 | 764 | L | 258485 | 217165406da3c6e9 |
| art/world/hd2d/chars/cursor/walk_up_00.png | 295x716 | 280x680 | [116, 84, 396, 764] | 680 | 764 | R | 184019 | 4c1a07a9efaf7449 |
| art/world/hd2d/chars/cursor/walk_up_01.png | 336x706 | 319x671 | [96, 93, 415, 764] | 671 | 764 | R | 197195 | 71fc49ac9c23e103 |
| art/world/hd2d/chars/cursor/walk_up_02.png | 354x691 | 336x656 | [88, 108, 424, 764] | 656 | 764 | R | 195485 | 5792357c947ba519 |
| art/world/hd2d/chars/cursor/walk_up_03.png | 313x717 | 297x681 | [107, 83, 404, 764] | 681 | 764 | R | 197200 | 80c1d1823c96f1f5 |
| art/world/hd2d/chars/cursor/walk_up_04.png | 316x711 | 300x675 | [106, 89, 406, 764] | 675 | 764 | R | 195721 | 0f966072a186fbb6 |
| art/world/hd2d/chars/cursor/walk_up_05.png | 351x710 | 333x675 | [89, 89, 422, 764] | 675 | 764 | - | 195650 | c1e786f242a4f45a |
| art/world/hd2d/chars/cursor/walk_left_00.png | 360x795 | 306x675 | [103, 89, 409, 764] | 675 | 764 | R | 221973 | bd731c400c793e5d |
| art/world/hd2d/chars/cursor/walk_left_01.png | 323x789 | 274x670 | [119, 94, 393, 764] | 670 | 764 | LR | 211731 | 1562c238215501fd |
| art/world/hd2d/chars/cursor/walk_left_02.png | 332x791 | 282x672 | [115, 92, 397, 764] | 672 | 764 | LR | 220105 | 0754606cab53c8e0 |
| art/world/hd2d/chars/cursor/walk_left_03.png | 329x796 | 279x676 | [116, 88, 395, 764] | 676 | 764 | LR | 213341 | 6880e7b28d702b7a |
| art/world/hd2d/chars/cursor/walk_left_04.png | 327x796 | 278x676 | [117, 88, 395, 764] | 676 | 764 | LR | 213855 | 85b88023353e8fec |
| art/world/hd2d/chars/cursor/walk_left_05.png | 344x795 | 292x675 | [110, 89, 402, 764] | 675 | 764 | L | 221673 | 8064670b3a557f98 |
| art/world/hd2d/chars/cursor/walk_right_00.png | 379x883 | 287x669 | [112, 95, 399, 764] | 669 | 764 | R | 211600 | 4cdcb990333f8786 |
| art/world/hd2d/chars/cursor/walk_right_01.png | 276x897 | 209x679 | [151, 85, 360, 764] | 679 | 764 | LR | 187885 | 634ccc10c676ff53 |
| art/world/hd2d/chars/cursor/walk_right_02.png | 350x889 | 265x673 | [123, 91, 388, 764] | 673 | 764 | LR | 224233 | 24a6b766096965b4 |
| art/world/hd2d/chars/cursor/walk_right_03.png | 358x890 | 271x674 | [120, 90, 391, 764] | 674 | 764 | LR | 215926 | 9a1b04749f8931f4 |
| art/world/hd2d/chars/cursor/walk_right_04.png | 308x893 | 233x676 | [139, 88, 372, 764] | 676 | 764 | LR | 212552 | b638b8dd1b84f123 |
| art/world/hd2d/chars/cursor/walk_right_05.png | 362x895 | 274x678 | [119, 86, 393, 764] | 678 | 764 | L | 203868 | 2c8a64aab30bd439 |
| art/world/hd2d/chars/nemotron/walk_down_00.png | 385x1014 | 256x673 | [128, 91, 384, 764] | 673 | 764 | LR | 233894 | 19ef4bb7347d6999 |
| art/world/hd2d/chars/nemotron/walk_down_01.png | 330x1002 | 219x665 | [146, 99, 365, 764] | 665 | 764 | LR | 225173 | d2fde1d5bf7a16c9 |
| art/world/hd2d/chars/nemotron/walk_down_02.png | 343x1024 | 228x680 | [142, 84, 370, 764] | 680 | 764 | LR | 242455 | 96cef206a938a911 |
| art/world/hd2d/chars/nemotron/walk_down_03.png | 327x961 | 217x638 | [147, 126, 364, 764] | 638 | 764 | LR | 234288 | 21e5e1b23f5dda31 |
| art/world/hd2d/chars/nemotron/walk_down_04.png | 278x1020 | 185x677 | [163, 87, 348, 764] | 677 | 764 | LR | 211669 | d113a537ca9737b2 |
| art/world/hd2d/chars/nemotron/walk_down_05.png | 385x1019 | 256x677 | [128, 87, 384, 764] | 677 | 764 | LR | 241725 | 5185cabd1663f868 |
| art/world/hd2d/chars/nemotron/walk_up_00.png | 385x712 | 361x668 | [75, 96, 436, 764] | 668 | 764 | LR | 269371 | 56f52e88bb0a2587 |
| art/world/hd2d/chars/nemotron/walk_up_01.png | 290x720 | 272x675 | [120, 89, 392, 764] | 675 | 764 | LR | 224911 | 1d6db56ef99d2ff6 |
| art/world/hd2d/chars/nemotron/walk_up_02.png | 371x720 | 348x675 | [82, 89, 430, 764] | 675 | 764 | LR | 257596 | 05684f4b7e30913d |
| art/world/hd2d/chars/nemotron/walk_up_03.png | 310x720 | 291x675 | [110, 89, 401, 764] | 675 | 764 | LR | 221665 | 43a47a8b611dbefe |
| art/world/hd2d/chars/nemotron/walk_up_04.png | 305x724 | 286x679 | [113, 85, 399, 764] | 679 | 764 | LR | 226278 | 2c1be6f28b3830ca |
| art/world/hd2d/chars/nemotron/walk_up_05.png | 387x712 | 363x668 | [74, 96, 437, 764] | 668 | 764 | LR | 268299 | 7eae666bae30be4c |
| art/world/hd2d/chars/nemotron/walk_left_00.png | 334x917 | 246x675 | [133, 89, 379, 764] | 675 | 764 | R | 196040 | a19f2ae0c7aae995 |
| art/world/hd2d/chars/nemotron/walk_left_01.png | 311x918 | 229x675 | [141, 89, 370, 764] | 675 | 764 | LR | 206645 | 7f17b79fc0c0035c |
| art/world/hd2d/chars/nemotron/walk_left_02.png | 327x915 | 241x673 | [135, 91, 376, 764] | 673 | 764 | LR | 203480 | b54b1c31695b5001 |
| art/world/hd2d/chars/nemotron/walk_left_03.png | 412x921 | 303x678 | [104, 86, 407, 764] | 678 | 764 | LR | 197059 | 0a7e890808e2db10 |
| art/world/hd2d/chars/nemotron/walk_left_04.png | 290x908 | 213x668 | [149, 96, 362, 764] | 668 | 764 | LR | 200999 | 797a7e7a183dd41b |
| art/world/hd2d/chars/nemotron/walk_left_05.png | 362x918 | 266x675 | [123, 89, 389, 764] | 675 | 764 | L | 208145 | 336ec80f4f244c64 |
| art/world/hd2d/chars/nemotron/walk_right_00.png | 371x880 | 277x656 | [117, 108, 394, 764] | 656 | 764 | LR | 214707 | 7877a1bacf4ec6ed |
| art/world/hd2d/chars/nemotron/walk_right_01.png | 313x913 | 233x681 | [139, 83, 372, 764] | 681 | 764 | LR | 197325 | 6f1da8a403b22f0f |
| art/world/hd2d/chars/nemotron/walk_right_02.png | 345x897 | 257x669 | [127, 95, 384, 764] | 669 | 764 | LR | 190766 | e2b17cda5b5e3169 |
| art/world/hd2d/chars/nemotron/walk_right_03.png | 333x889 | 248x663 | [132, 101, 380, 764] | 663 | 764 | LR | 189360 | d1869f0658bf61f9 |
| art/world/hd2d/chars/nemotron/walk_right_04.png | 329x919 | 245x685 | [133, 79, 378, 764] | 685 | 764 | LR | 191078 | b12bff44d510497e |
| art/world/hd2d/chars/nemotron/walk_right_05.png | 357x919 | 266x685 | [123, 79, 389, 764] | 685 | 764 | LR | 198302 | 3e246f06e7c03a0b |
| art/world/hd2d/chars/rwkv/walk_down_00.png | 368x992 | 250x675 | [131, 89, 381, 764] | 675 | 764 | LR | 210434 | f0204696c844f70a |
| art/world/hd2d/chars/rwkv/walk_down_01.png | 326x992 | 222x675 | [145, 89, 367, 764] | 675 | 764 | LR | 203438 | 8e6bb915798853c8 |
| art/world/hd2d/chars/rwkv/walk_down_02.png | 344x992 | 234x675 | [139, 89, 373, 764] | 675 | 764 | LR | 209342 | 2443566013b5c53e |
| art/world/hd2d/chars/rwkv/walk_down_03.png | 318x992 | 216x675 | [148, 89, 364, 764] | 675 | 764 | LR | 202768 | 5e6b9d04e89ffc22 |
| art/world/hd2d/chars/rwkv/walk_down_04.png | 349x993 | 237x676 | [137, 88, 374, 764] | 676 | 764 | LR | 214672 | 4203f3db5be0ec86 |
| art/world/hd2d/chars/rwkv/walk_down_05.png | 343x993 | 233x676 | [139, 88, 372, 764] | 676 | 764 | LR | 208147 | 4edd4814875b9f5f |
| art/world/hd2d/chars/rwkv/walk_up_00.png | 352x664 | 368x694 | [72, 70, 440, 764] | 694 | 764 | R | 213443 | d278f7ca707e3979 |
| art/world/hd2d/chars/rwkv/walk_up_01.png | 251x640 | 262x669 | [125, 95, 387, 764] | 669 | 764 | - | 184426 | cf03eaca0515d648 |
| art/world/hd2d/chars/rwkv/walk_up_02.png | 383x651 | 400x680 | [56, 84, 456, 764] | 680 | 764 | R | 218939 | 5751c59ace5e6d4d |
| art/world/hd2d/chars/rwkv/walk_up_03.png | 330x623 | 345x651 | [83, 113, 428, 764] | 651 | 764 | LR | 208430 | 6591f1fb8ba2ea9b |
| art/world/hd2d/chars/rwkv/walk_up_04.png | 251x641 | 262x670 | [125, 94, 387, 764] | 670 | 764 | - | 185653 | 1e658a2a5a220bca |
| art/world/hd2d/chars/rwkv/walk_up_05.png | 349x651 | 365x680 | [73, 84, 438, 764] | 680 | 764 | - | 218825 | 25b872fa05eaff0e |
| art/world/hd2d/chars/rwkv/walk_left_00.png | 361x909 | 269x678 | [121, 86, 390, 764] | 678 | 764 | R | 207969 | 460042a4423a8529 |
| art/world/hd2d/chars/rwkv/walk_left_01.png | 348x857 | 259x639 | [126, 125, 385, 764] | 639 | 764 | LR | 191239 | 6946d17db965e2d3 |
| art/world/hd2d/chars/rwkv/walk_left_02.png | 301x911 | 224x679 | [144, 85, 368, 764] | 679 | 764 | R | 194648 | 97a8dee7972ba358 |
| art/world/hd2d/chars/rwkv/walk_left_03.png | 353x868 | 263x647 | [124, 117, 387, 764] | 647 | 764 | LR | 200049 | 3a54761ba4875d4b |
| art/world/hd2d/chars/rwkv/walk_left_04.png | 316x912 | 236x680 | [138, 84, 374, 764] | 680 | 764 | LR | 184814 | 82ad92d095fc3b2a |
| art/world/hd2d/chars/rwkv/walk_left_05.png | 340x902 | 253x672 | [129, 92, 382, 764] | 672 | 764 | L | 196733 | f330fdccc323e2db |
| art/world/hd2d/chars/rwkv/walk_right_00.png | 385x916 | 284x677 | [114, 87, 398, 764] | 677 | 764 | LR | 169178 | 12c2540c489326e7 |
| art/world/hd2d/chars/rwkv/walk_right_01.png | 309x915 | 228x676 | [142, 88, 370, 764] | 676 | 764 | LR | 161331 | cecd03db022ab48c |
| art/world/hd2d/chars/rwkv/walk_right_02.png | 367x908 | 271x671 | [120, 93, 391, 764] | 671 | 764 | LR | 161699 | 933e8a966c5d8a2b |
| art/world/hd2d/chars/rwkv/walk_right_03.png | 302x912 | 223x674 | [144, 90, 367, 764] | 674 | 764 | LR | 166716 | 60fb8a0f2e386b8a |
| art/world/hd2d/chars/rwkv/walk_right_04.png | 318x921 | 235x681 | [138, 83, 373, 764] | 681 | 764 | LR | 167579 | 87b182d84e797948 |
| art/world/hd2d/chars/rwkv/walk_right_05.png | 367x909 | 271x672 | [120, 92, 391, 764] | 672 | 764 | LR | 168519 | 085d46b9d27e6696 |
