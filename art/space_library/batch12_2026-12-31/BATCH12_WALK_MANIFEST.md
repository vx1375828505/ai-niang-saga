# AI娘 batch12 随行搭档四向行走清单（2026-12-31）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。生图空间 ainiang-sheng-tu-kong-jian 组 batch12_随行搭档四向行走，一人四张单向表。只美术，未合 main，未改生产代码，未发版。

## 交付：96/96 帧（comfyui/ollama/moss/suno × down/up/left/right × 6）

| ID | down | up | left | right | 高度范围 |
|---|---|---|---|---|---|
| comfyui | 6/6 | 6/6 | 6/6 | 6/6 | 653-688 |
| ollama | 6/6 | 6/6 | 6/6 | 6/6 | 663-691 |
| moss | 6/6 | 6/6 | 6/6 | 6/6 | 651-686 |
| suno | 6/6 | 6/6 | 6/6 | 6/6 | 659-681 |

## 原表实际人数（逐张目检）

- batch12_walk_comfyui_down.webp: 6 人（seps=[0, 370, 680, 1001, 1320, 1661, 2048]）
- batch12_walk_comfyui_up.webp: 6 人（seps=[0, 373, 696, 1002, 1335, 1661, 2048]）
- batch12_walk_comfyui_left.webp: 6 人（seps=[0, 385, 720, 1046, 1356, 1682, 2048]）
- batch12_walk_comfyui_right.webp: 6 人（seps=[0, 385, 711, 1016, 1332, 1661, 2048]）
- batch12_walk_ollama_down.webp: 6 人（seps=[0, 362, 693, 1027, 1356, 1681, 2048]）
- batch12_walk_ollama_up.webp: 6 人（seps=[0, 375, 707, 1029, 1354, 1697, 2048]）
- batch12_walk_ollama_left.webp: 6 人（seps=[0, 384, 702, 1031, 1350, 1672, 2048]）
- batch12_walk_ollama_right.webp: 6 人（seps=[0, 359, 684, 1028, 1347, 1666, 2048]）
- batch12_walk_moss_down.webp: 6 人（seps=[0, 368, 698, 1022, 1348, 1673, 2048]）
- batch12_walk_moss_up.webp: 6 人（seps=[0, 356, 673, 1000, 1326, 1683, 2048]）
- batch12_walk_moss_left.webp: 6 人（seps=[0, 369, 702, 1027, 1355, 1682, 2048]）
- batch12_walk_moss_right.webp: 6 人（seps=[0, 331, 666, 1002, 1338, 1674, 2048]）
- batch12_walk_suno_down.webp: 6 人（seps=[0, 374, 700, 1024, 1348, 1668, 2048]）
- batch12_walk_suno_up.webp: 6 人（seps=[0, 343, 719, 986, 1374, 1661, 2048]）
- batch12_walk_suno_left.webp: 6 人（seps=[0, 363, 684, 1044, 1355, 1671, 2048]）
- batch12_walk_suno_right.webp: 6 人（seps=[0, 340, 670, 1004, 1357, 1674, 2048]）

## 加工与校验

- 单行表投影谷值分隔线切分（人数≠6 的表按实际列数，见上），品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色，只保留最大连通域去邻格碎片。
- 每方向中位高归一 ~675px（实际范围见上表），512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中（中心≈256），锚点 (256,768)。
- 校验：96 张尺寸 512×768/RGBA、四角 alpha=0、bbox 底 764、sha256 96 个全不同无复制占位；相邻帧差（含05→00）与 left/right 镜像差见 JSON validation；up 纯背无脸、left 朝左、right 朝右、四人签名件逐格目检（接触表 contact_<id>.jpg）。

## 目检残余（交 Codex/Dot 判断）

- 空间 ainiang-sheng-tu-kong-jian id327-342，16表全done；suno_right首生7人已重生为6人版（id342重生），其余15表逐张6人。
- 逐格目检：四人签名件对版（comfyui猫耳兜帽节点外套/ollama羊驼脸兜帽青绒斗篷/moss苔藓蘑菇花环精灵耳/suno亮蓝短发耳机波形裙），up纯背无脸、left朝左、right朝右。
- 残余：ollama left/right多帧前伸手臂在格界平切（left_02/04/05、right_00/02/03等），suno up/left披风边缘平切，comfyui/moss侧向个别袖口贴边；步态相位以腿交替为主、摆臂弱，待Codex/Dot游戏内验收，必要时单向整表重生。
- suno up源高偏小（608px）放大1.11倍归一，锐度待游戏内查。
- 未合main、未改生产代码、未发版、真机未测。

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（见下表）
- 原表+接触表+本清单：art/space_library/batch12_2026-12-31/

| path | src | out | bbox | height | foot | edge | bytes | sha256[:16] |
|---|---|---|---|---|---|---|---|---|
| art/world/hd2d/chars/comfyui/walk_down_00.png | 364x818 | 301x675 | [105, 89, 406, 764] | 675 | 764 | R | 247122 | fea3d258716e86f3 |
| art/world/hd2d/chars/comfyui/walk_down_01.png | 310x791 | 256x653 | [128, 111, 384, 764] | 653 | 764 | LR | 217502 | 4fb9f444fb70158c |
| art/world/hd2d/chars/comfyui/walk_down_02.png | 321x804 | 265x664 | [123, 100, 388, 764] | 664 | 764 | LR | 235167 | 6a83863d1e8fa078 |
| art/world/hd2d/chars/comfyui/walk_down_03.png | 319x817 | 263x675 | [124, 89, 387, 764] | 675 | 764 | LR | 228548 | a15a3292be1449c2 |
| art/world/hd2d/chars/comfyui/walk_down_04.png | 341x819 | 282x676 | [115, 88, 397, 764] | 676 | 764 | LR | 234269 | dd82dfadbd98a2c1 |
| art/world/hd2d/chars/comfyui/walk_down_05.png | 385x822 | 318x679 | [97, 85, 415, 764] | 679 | 764 | L | 256775 | 45ecb91e32b930eb |
| art/world/hd2d/chars/comfyui/walk_up_00.png | 364x768 | 322x679 | [95, 85, 417, 764] | 679 | 764 | R | 203064 | 4b72c69cbc2a587a |
| art/world/hd2d/chars/comfyui/walk_up_01.png | 322x755 | 285x668 | [113, 96, 398, 764] | 668 | 764 | R | 187150 | 1f8decd314fd292e |
| art/world/hd2d/chars/comfyui/walk_up_02.png | 271x755 | 240x668 | [136, 96, 376, 764] | 668 | 764 | R | 190245 | 37c262911d6128db |
| art/world/hd2d/chars/comfyui/walk_up_03.png | 332x758 | 294x671 | [109, 93, 403, 764] | 671 | 764 | R | 197439 | 2807c69f9564ba4b |
| art/world/hd2d/chars/comfyui/walk_up_04.png | 326x772 | 288x683 | [112, 81, 400, 764] | 683 | 764 | LR | 207452 | ff8ba32b74a43f11 |
| art/world/hd2d/chars/comfyui/walk_up_05.png | 358x778 | 317x688 | [97, 76, 414, 764] | 688 | 764 | - | 215315 | 68417643c2fdce0b |
| art/world/hd2d/chars/comfyui/walk_left_00.png | 344x883 | 263x674 | [124, 90, 387, 764] | 674 | 764 | R | 196502 | b0bb4e4d07619427 |
| art/world/hd2d/chars/comfyui/walk_left_01.png | 320x886 | 244x676 | [134, 88, 378, 764] | 676 | 764 | R | 193084 | 0473f249f16cd7b0 |
| art/world/hd2d/chars/comfyui/walk_left_02.png | 326x879 | 249x671 | [131, 93, 380, 764] | 671 | 764 | LR | 194315 | 51ef2ab7e4bf7486 |
| art/world/hd2d/chars/comfyui/walk_left_03.png | 310x881 | 237x672 | [137, 92, 374, 764] | 672 | 764 | LR | 191445 | c6d1e632a888a7a6 |
| art/world/hd2d/chars/comfyui/walk_left_04.png | 325x887 | 248x677 | [132, 87, 380, 764] | 677 | 764 | R | 194997 | 331be66f767f4608 |
| art/world/hd2d/chars/comfyui/walk_left_05.png | 341x886 | 260x676 | [126, 88, 386, 764] | 676 | 764 | L | 196446 | c72f983ce92eb6fd |
| art/world/hd2d/chars/comfyui/walk_right_00.png | 364x921 | 262x662 | [125, 102, 387, 764] | 662 | 764 | R | 195724 | e162cc4f8125709f |
| art/world/hd2d/chars/comfyui/walk_right_01.png | 326x934 | 234x671 | [139, 93, 373, 764] | 671 | 764 | LR | 180541 | f61f5de4a2bdbe41 |
| art/world/hd2d/chars/comfyui/walk_right_02.png | 305x939 | 219x675 | [146, 89, 365, 764] | 675 | 764 | LR | 180611 | a4c51336f8a2d2e2 |
| art/world/hd2d/chars/comfyui/walk_right_03.png | 310x942 | 223x677 | [144, 87, 367, 764] | 677 | 764 | R | 186557 | 589e5b6ce0b06d83 |
| art/world/hd2d/chars/comfyui/walk_right_04.png | 320x940 | 230x675 | [141, 89, 371, 764] | 675 | 764 | - | 186056 | ca46d6673c4fbadb |
| art/world/hd2d/chars/comfyui/walk_right_05.png | 358x952 | 257x684 | [127, 80, 384, 764] | 684 | 764 | L | 193035 | a77acc894af4e686 |
| art/world/hd2d/chars/ollama/walk_down_00.png | 336x866 | 264x682 | [124, 82, 388, 764] | 682 | 764 | R | 225849 | 1957086a1ebb6722 |
| art/world/hd2d/chars/ollama/walk_down_01.png | 331x852 | 261x671 | [125, 93, 386, 764] | 671 | 764 | LR | 234439 | 2ba66a3085ee2a34 |
| art/world/hd2d/chars/ollama/walk_down_02.png | 334x856 | 263x674 | [124, 90, 387, 764] | 674 | 764 | LR | 234069 | 4a431b1a0c715408 |
| art/world/hd2d/chars/ollama/walk_down_03.png | 328x861 | 258x678 | [127, 86, 385, 764] | 678 | 764 | R | 233805 | 035a03cf012183a1 |
| art/world/hd2d/chars/ollama/walk_down_04.png | 325x856 | 256x674 | [128, 90, 384, 764] | 674 | 764 | LR | 225191 | 1de08a6970fa04a5 |
| art/world/hd2d/chars/ollama/walk_down_05.png | 350x859 | 276x676 | [118, 88, 394, 764] | 676 | 764 | L | 237101 | 8d67954961d35445 |
| art/world/hd2d/chars/ollama/walk_up_00.png | 338x922 | 243x663 | [134, 101, 377, 764] | 663 | 764 | R | 164592 | daf6177f3072e501 |
| art/world/hd2d/chars/ollama/walk_up_01.png | 332x928 | 239x667 | [136, 97, 375, 764] | 667 | 764 | LR | 164808 | 7179281c2146204b |
| art/world/hd2d/chars/ollama/walk_up_02.png | 322x932 | 232x670 | [140, 94, 372, 764] | 670 | 764 | LR | 157966 | 1975cb86b090686d |
| art/world/hd2d/chars/ollama/walk_up_03.png | 324x948 | 233x682 | [139, 82, 372, 764] | 682 | 764 | R | 167656 | 27cc95cd902663e9 |
| art/world/hd2d/chars/ollama/walk_up_04.png | 343x945 | 247x680 | [132, 84, 379, 764] | 680 | 764 | LR | 167663 | 4e19c6e377b28747 |
| art/world/hd2d/chars/ollama/walk_up_05.png | 311x961 | 224x691 | [144, 73, 368, 764] | 691 | 764 | L | 161881 | da9a827105fb5acc |
| art/world/hd2d/chars/ollama/walk_left_00.png | 372x1012 | 248x675 | [132, 89, 380, 764] | 675 | 764 | R | 179978 | a64b3872978a016d |
| art/world/hd2d/chars/ollama/walk_left_01.png | 318x1012 | 212x675 | [150, 89, 362, 764] | 675 | 764 | LR | 176485 | 11d365e94e97f0b6 |
| art/world/hd2d/chars/ollama/walk_left_02.png | 329x1000 | 219x667 | [146, 97, 365, 764] | 667 | 764 | LR | 178283 | 050e62357b2d68e2 |
| art/world/hd2d/chars/ollama/walk_left_03.png | 319x1012 | 213x675 | [149, 89, 362, 764] | 675 | 764 | LR | 170209 | c50d5fa903a2d587 |
| art/world/hd2d/chars/ollama/walk_left_04.png | 322x1023 | 215x682 | [148, 82, 363, 764] | 682 | 764 | LR | 175440 | c119cf631dab79cd |
| art/world/hd2d/chars/ollama/walk_left_05.png | 371x1012 | 247x675 | [132, 89, 379, 764] | 675 | 764 | L | 184385 | a1d14bf43618d2e2 |
| art/world/hd2d/chars/ollama/walk_right_00.png | 351x925 | 257x678 | [127, 86, 384, 764] | 678 | 764 | R | 195007 | ff59372eb3508538 |
| art/world/hd2d/chars/ollama/walk_right_01.png | 325x926 | 238x678 | [137, 86, 375, 764] | 678 | 764 | LR | 196456 | 0ba5d341ff9fc1ed |
| art/world/hd2d/chars/ollama/walk_right_02.png | 344x917 | 252x672 | [130, 92, 382, 764] | 672 | 764 | LR | 200836 | 3df105527a036c2a |
| art/world/hd2d/chars/ollama/walk_right_03.png | 319x921 | 234x675 | [139, 89, 373, 764] | 675 | 764 | LR | 195186 | 97bc561881eb5203 |
| art/world/hd2d/chars/ollama/walk_right_04.png | 319x922 | 234x675 | [139, 89, 373, 764] | 675 | 764 | LR | 199593 | 6e9e40fee246d943 |
| art/world/hd2d/chars/ollama/walk_right_05.png | 382x916 | 280x671 | [116, 93, 396, 764] | 671 | 764 | LR | 200160 | d76aa7f1e2413cbc |
| art/world/hd2d/chars/moss/walk_down_00.png | 368x821 | 306x682 | [103, 82, 409, 764] | 682 | 764 | LR | 256179 | 81434ddae9d1455c |
| art/world/hd2d/chars/moss/walk_down_01.png | 330x821 | 274x682 | [119, 82, 393, 764] | 682 | 764 | LR | 255924 | 71bc11287396b6cc |
| art/world/hd2d/chars/moss/walk_down_02.png | 324x807 | 269x671 | [121, 93, 390, 764] | 671 | 764 | LR | 251597 | 756b7a10f129437f |
| art/world/hd2d/chars/moss/walk_down_03.png | 326x802 | 271x667 | [120, 97, 391, 764] | 667 | 764 | LR | 250175 | dd73ea21ae751c7f |
| art/world/hd2d/chars/moss/walk_down_04.png | 325x810 | 270x673 | [121, 91, 391, 764] | 673 | 764 | LR | 253823 | 6ab518d25930d704 |
| art/world/hd2d/chars/moss/walk_down_05.png | 375x814 | 312x677 | [100, 87, 412, 764] | 677 | 764 | LR | 258502 | c30fd27f4166e473 |
| art/world/hd2d/chars/moss/walk_up_00.png | 342x878 | 259x666 | [126, 98, 385, 764] | 666 | 764 | R | 195634 | bd853dce77772448 |
| art/world/hd2d/chars/moss/walk_up_01.png | 317x859 | 240x651 | [136, 113, 376, 764] | 651 | 764 | LR | 187528 | 5886acedb0b547db |
| art/world/hd2d/chars/moss/walk_up_02.png | 327x888 | 248x673 | [132, 91, 380, 764] | 673 | 764 | LR | 181117 | 3d43b0bcaf366d80 |
| art/world/hd2d/chars/moss/walk_up_03.png | 326x898 | 247x681 | [132, 83, 379, 764] | 681 | 764 | LR | 186854 | 1bc2b9a554458e66 |
| art/world/hd2d/chars/moss/walk_up_04.png | 357x905 | 271x686 | [120, 78, 391, 764] | 686 | 764 | LR | 195918 | fe2f1731ce0a54e7 |
| art/world/hd2d/chars/moss/walk_up_05.png | 365x892 | 277x677 | [117, 87, 394, 764] | 677 | 764 | LR | 198252 | 72d3fc7d64f1d711 |
| art/world/hd2d/chars/moss/walk_left_00.png | 336x838 | 271x675 | [120, 89, 391, 764] | 675 | 764 | R | 213158 | 2948313f72702a51 |
| art/world/hd2d/chars/moss/walk_left_01.png | 333x838 | 268x675 | [122, 89, 390, 764] | 675 | 764 | LR | 216812 | 2bf4296aff2c5d66 |
| art/world/hd2d/chars/moss/walk_left_02.png | 325x835 | 262x673 | [125, 91, 387, 764] | 673 | 764 | LR | 215577 | d9d5c76cc0a6b1fc |
| art/world/hd2d/chars/moss/walk_left_03.png | 328x837 | 264x675 | [124, 89, 388, 764] | 675 | 764 | LR | 212247 | f53cce8dd0a4f74a |
| art/world/hd2d/chars/moss/walk_left_04.png | 327x838 | 264x675 | [124, 89, 388, 764] | 675 | 764 | LR | 217202 | 1341d11552b0feef |
| art/world/hd2d/chars/moss/walk_left_05.png | 364x835 | 293x673 | [109, 91, 402, 764] | 673 | 764 | L | 219407 | d40e61eb6f283e8d |
| art/world/hd2d/chars/moss/walk_right_00.png | 331x860 | 260x677 | [126, 87, 386, 764] | 677 | 764 | LR | 231565 | 1f8afd55adf90e7a |
| art/world/hd2d/chars/moss/walk_right_01.png | 335x856 | 264x673 | [124, 91, 388, 764] | 673 | 764 | LR | 222851 | 033d75c6b31d36bb |
| art/world/hd2d/chars/moss/walk_right_02.png | 336x854 | 264x672 | [124, 92, 388, 764] | 672 | 764 | LR | 220662 | 4bb1368ebdf8839e |
| art/world/hd2d/chars/moss/walk_right_03.png | 336x854 | 264x672 | [124, 92, 388, 764] | 672 | 764 | LR | 220115 | 2ce792cddc148151 |
| art/world/hd2d/chars/moss/walk_right_04.png | 336x860 | 264x677 | [124, 87, 388, 764] | 677 | 764 | LR | 234374 | 6672280e37c18de6 |
| art/world/hd2d/chars/moss/walk_right_05.png | 374x860 | 294x677 | [109, 87, 403, 764] | 677 | 764 | LR | 239697 | 8f686d836cc1b600 |
| art/world/hd2d/chars/suno/walk_down_00.png | 362x783 | 313x678 | [99, 86, 412, 764] | 678 | 764 | R | 273553 | a7b43ee7de33edb2 |
| art/world/hd2d/chars/suno/walk_down_01.png | 326x776 | 282x672 | [115, 92, 397, 764] | 672 | 764 | LR | 244976 | 130ad6bc3d935864 |
| art/world/hd2d/chars/suno/walk_down_02.png | 324x779 | 280x674 | [116, 90, 396, 764] | 674 | 764 | LR | 256243 | e48868030e7e1558 |
| art/world/hd2d/chars/suno/walk_down_03.png | 323x782 | 280x677 | [116, 87, 396, 764] | 677 | 764 | R | 239772 | e0bbfcac086f553c |
| art/world/hd2d/chars/suno/walk_down_04.png | 320x774 | 277x670 | [117, 94, 394, 764] | 670 | 764 | LR | 263718 | 0a1e521f9d70d9c3 |
| art/world/hd2d/chars/suno/walk_down_05.png | 372x781 | 322x676 | [95, 88, 417, 764] | 676 | 764 | L | 276743 | 85ae622a1522b00d |
| art/world/hd2d/chars/suno/walk_up_00.png | 343x609 | 381x676 | [65, 88, 446, 764] | 676 | 764 | LR | 252520 | bef259fe2b4cbefe |
| art/world/hd2d/chars/suno/walk_up_01.png | 376x608 | 417x675 | [47, 89, 464, 764] | 675 | 764 | LR | 259665 | f0ac3d436c48555d |
| art/world/hd2d/chars/suno/walk_up_02.png | 267x601 | 296x667 | [108, 97, 404, 764] | 667 | 764 | LR | 242068 | 76ec144fd4bb8a13 |
| art/world/hd2d/chars/suno/walk_up_03.png | 388x594 | 431x659 | [40, 105, 471, 764] | 659 | 764 | LR | 260658 | 7a0b4d66fd272993 |
| art/world/hd2d/chars/suno/walk_up_04.png | 287x609 | 319x676 | [96, 88, 415, 764] | 676 | 764 | LR | 243096 | be535df93d168c4e |
| art/world/hd2d/chars/suno/walk_up_05.png | 352x608 | 391x675 | [60, 89, 451, 764] | 675 | 764 | L | 254114 | d1b887e54bad15ee |
| art/world/hd2d/chars/suno/walk_left_00.png | 363x785 | 312x674 | [100, 90, 412, 764] | 674 | 764 | LR | 246983 | 11e6eec108f9846f |
| art/world/hd2d/chars/suno/walk_left_01.png | 321x786 | 276x675 | [118, 89, 394, 764] | 675 | 764 | LR | 256086 | 91b1631781753fff |
| art/world/hd2d/chars/suno/walk_left_02.png | 360x790 | 309x678 | [101, 86, 410, 764] | 678 | 764 | LR | 253536 | 5852c888851794df |
| art/world/hd2d/chars/suno/walk_left_03.png | 311x785 | 267x674 | [122, 90, 389, 764] | 674 | 764 | LR | 247431 | 6b7a6e053ed6ae49 |
| art/world/hd2d/chars/suno/walk_left_04.png | 316x793 | 271x681 | [120, 83, 391, 764] | 681 | 764 | LR | 247843 | f582d0466ad7b288 |
| art/world/hd2d/chars/suno/walk_left_05.png | 377x786 | 324x675 | [94, 89, 418, 764] | 675 | 764 | LR | 256429 | 1c1032a5ef8fb6e8 |
| art/world/hd2d/chars/suno/walk_right_00.png | 331x759 | 296x678 | [108, 86, 404, 764] | 678 | 764 | R | 232746 | 3aecaf84321b9b19 |
| art/world/hd2d/chars/suno/walk_right_01.png | 330x753 | 295x673 | [108, 91, 403, 764] | 673 | 764 | LR | 230757 | b287df2d3aee3b0f |
| art/world/hd2d/chars/suno/walk_right_02.png | 334x754 | 298x674 | [107, 90, 405, 764] | 674 | 764 | LR | 225915 | c6547987e71cd256 |
| art/world/hd2d/chars/suno/walk_right_03.png | 351x747 | 314x667 | [99, 97, 413, 764] | 667 | 764 | R | 224906 | 2ddc475a7f8122d1 |
| art/world/hd2d/chars/suno/walk_right_04.png | 316x757 | 282x676 | [115, 88, 397, 764] | 676 | 764 | R | 223155 | a7216c7c0ff2e519 |
| art/world/hd2d/chars/suno/walk_right_05.png | 342x759 | 306x678 | [103, 86, 409, 764] | 678 | 764 | - | 232131 | 5c943b4a58bcf774 |
