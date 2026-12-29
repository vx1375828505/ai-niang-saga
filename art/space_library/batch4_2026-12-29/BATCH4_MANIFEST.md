# AI娘 batch4 美术清单 (2026-12-29)

- 仓库/分支: vx1375828505/ai-niang-saga @ ai/muse/ai-niang-art-batch1,路径 art/space_library/batch4_2026-12-29/
- 只美术,不改生产代码,不合 main。
- 原图 11 张(id172-182)逐张解码校验通过;行走表并非统一 4行x5列,按实际格数切分共 **152 帧**(若4x5应为160,未硬凑)。
- 帧画布 512x768,脚底对齐底边、水平居中、原尺寸粘贴(gpt walk_up_04 放大版已缩至 h=350)。品红底抠透明+去溢色。
- raw/ 下另有 kimi_walk_01-05.webp、deepseek_walk_01-05.webp 与 175/176 同 sha256 的重复文件,未上传。

## 原图
| id | 内容 | 文件 | 尺寸 | 字节 | sha256 |
|---|---|---|---|---|---|
| 172 | plaza tree_canopy | raw/172_plaza.webp | 2048x1152 | 643782 | 05ebf384b6fc2148… |
| 173 | plaza tree_trunk | raw/173_plaza.webp | 1152x2048 | 750066 | 780e251ff885e432… |
| 174 | plaza association_eaves | raw/174_plaza.webp | 2048x1152 | 679066 | 46a14844e1d0dd76… |
| 175 | kimi | raw/175_kimi.webp | 2048x1152 | 420670 | 5bcb8edb42c01dca… |
| 176 | deepseek | raw/176_deepseek.webp | 2048x1152 | 380466 | 848ae202c5ce16cb… |
| 177 | claude | raw/177_claude.webp | 2048x1152 | 486266 | c40d442a758b9a77… |
| 178 | doubao | raw/178_doubao.webp | 2048x1152 | 452702 | 537d925e9853f278… |
| 179 | gpt | raw/179_gpt.webp | 2048x1152 | 564358 | 181b4e17d0878594… |
| 180 | trainer | raw/180_trainer.webp | 2048x1152 | 431490 | 38ede03998dcaf56… |
| 181 | gemini | raw/181_gemini.webp | 2048x1152 | 514314 | 2fe4ee6004de2660… |
| 182 | qianwen | raw/182_qianwen.webp | 2048x1152 | 358242 | d0728c94267d88fc… |

## 广场透明图(目标路径 art/world/hd2d/plaza/)
| id | 文件 | 目标路径 | 尺寸 | 字节 | sha256 |
|---|---|---|---|---|---|
| 172 | plaza/tree_canopy.png | art/world/hd2d/plaza/tree_canopy.png | 1612x1118 | 2959170 | bf6508abcf36172b… |
| 173 | plaza/tree_trunk.png | art/world/hd2d/plaza/tree_trunk.png | 1152x1855 | 3581134 | 14edf78b452a2af2… |
| 174 | plaza/association_eaves.png | art/world/hd2d/plaza/association_eaves.png | 1897x1054 | 3267209 | 47c3398a47074d0c… |

## 行走表实际格数
| 角色 | 源id | 行 | 每行帧数 | 总帧 | 异常/备注 |
|---|---|---|---|---|---|
| kimi | 175 | down,up,left | 5,5,5 | 15 | 3行x5列(非4x5,无right行);up_01实际朝左,left_03..05实际朝右 |
| deepseek | 176 | down,up,left | 5,5,5 | 15 | 3行x5列(非4x5,无right行);up_05实际朝右,left行实际朝右 |
| claude | 177 | down,up,left | 7,7,7 | 21 | 3行x7列(非4x5,无right行);up_05..07实际朝右,left行实际朝右 |
| doubao | 178 | down,up,left,right | 7,5,5,5 | 22 | 4行,down7帧/up5/left5/right5;right_01..02实际朝左 |
| gpt | 179 | down,up,left,right | 7,7,7,7 | 27 | 4行x7列但left_04缺失(up_04放大版占位,已缩至h=350);源图行间重叠:up行腿部被left行遮挡,up帧止于斗篷下摆,left_03/05/06/07混入up行下半身,建议重生该表 |
| trainer | 180 | down,up,left | 6,5,5 | 16 | down6帧/up5/left5(非4x5,无right行);up行与left行方向混杂(up_01朝左,up_03/05朝右,left_04为背面,其余朝右) |
| gemini | 181 | down,up,left | 7,7,7 | 21 | 3行x7列(非4x5,无right行);left行实际朝右 |
| qianwen | 182 | down,up,left | 5,5,5 | 15 | 3行x5列(非4x5,无right行);up_01..02实际朝左,left_02..05实际朝右 |

## 帧序
每角色 chars/<id>/walk_<dir>_NN.png,NN 从01起按源表列序;逐帧 cell 坐标/精灵尺寸/字节/sha256 见 batch4_manifest.json。
- kimi: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png
- deepseek: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png
- claude: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_down_06.png, walk_down_07.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_up_06.png, walk_up_07.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png, walk_left_06.png, walk_left_07.png
- doubao: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_down_06.png, walk_down_07.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png, walk_right_01.png, walk_right_02.png, walk_right_03.png, walk_right_04.png, walk_right_05.png
- gpt: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_down_06.png, walk_down_07.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_up_06.png, walk_up_07.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_05.png, walk_left_06.png, walk_left_07.png, walk_right_01.png, walk_right_02.png, walk_right_03.png, walk_right_04.png, walk_right_05.png, walk_right_06.png, walk_right_07.png
- trainer: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_down_06.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png
- gemini: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_down_06.png, walk_down_07.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_up_06.png, walk_up_07.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png, walk_left_06.png, walk_left_07.png
- qianwen: walk_down_01.png, walk_down_02.png, walk_down_03.png, walk_down_04.png, walk_down_05.png, walk_up_01.png, walk_up_02.png, walk_up_03.png, walk_up_04.png, walk_up_05.png, walk_left_01.png, walk_left_02.png, walk_left_03.png, walk_left_04.png, walk_left_05.png

## 接触表
- contact_batch4.jpg (882940 bytes, sha256 03df9a991e528a77…)
