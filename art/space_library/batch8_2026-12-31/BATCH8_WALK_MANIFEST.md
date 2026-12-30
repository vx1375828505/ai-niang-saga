# AI娘 batch8 随行搭档四向行走清单（2026-12-31）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。生图空间 id267 ernie / 268 glm / 269 grok / 270 cohere。只美术，未合 main，未改生产代码。

## 交付：72/96 帧（缺 24，如实标注，不凑数）

| ID | down | up | left | right | 合计 |
|---|---|---|---|---|---|
| ernie | 6/6 | 0/6 | 4/6 | 4/6 | 14/24 |
| glm | 6/6 | 6/6 | 3/6 | 3/6 | 18/24 |
| grok | 6/6 | 6/6 | 2/6 | 6/6 | 20/24 |
| cohere | 6/6 | 6/6 | 3/6 | 5/6 | 20/24 |

## 原表实际版式（与 4行×6列 规格不符）

- cohere: 3 rows x 8 cols (down8/up8/side L3+R5), not 4x6
- ernie: down8 / up8 truncated bust only (rejected) / small faceless left8 (rejected) / side L4+R4, not 4x6
- glm: 3 rows x 6 cols (down6/up6/side L3+R3), not 4x6
- grok: 3 rows x 8 cols (down8/up8/side L2+R6), not 4x6

## 缺帧清单

- cohere: walk_left_03, walk_left_04, walk_left_05, walk_right_05
- ernie: walk_up_00, walk_up_01, walk_up_02, walk_up_03, walk_up_04, walk_up_05, walk_left_04, walk_left_05, walk_right_04, walk_right_05
- glm: walk_left_03, walk_left_04, walk_left_05, walk_right_03, walk_right_04, walk_right_05
- grok: walk_left_02, walk_left_03, walk_left_04, walk_left_05

## 加工与校验

- 连通域+投影谷值切分（实际版式），品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色，只保留最大连通域去邻格碎片。
- 每方向中位高归一 670px（grok 侧向宽披风+杖宽上限 500，高 626–628），512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中。
- 校验：72/72 尺寸/模式、四角 alpha=0、bbox 底 764、sha256 72 个全不同无复制占位；up 纯背无脸、left 朝左、right 朝右逐格目检（接触表 contact_<id>.jpg，红叉=缺帧）。

## 目检残余（交 Codex/Dot 判断，建议补生侧向/ernie 背视）

- GENERATION LAYOUT MISS: none of the 4 sheets is 4 rows x 6 cols; side rows split left/right within one row, so left/right frames are short. 72/96 delivered, 24 missing listed, no copy/mirror fill. Recommend regenerating side directions (or full sheets) before Codex assembly.
- ernie up row is head+bust only (no body/legs) - all 6 up frames missing; middle small left row is faceless and ~2/3 scale - rejected, not used.
- grok up cape lining drifts: up_00/01 teal starry, up_02 partial, up_03-05 plain navy.
- grok side staff orb / cape tip slightly clipped at cell edge in left_01, right_00 (cape), right_01-04 (orb); side height 626-628 vs front/back ~670 (wide cape+staff width-capped at 500).
- glm gold Z charm appears on back in up_02-05 but not up_00/01; down gait weak (legs mostly together).
- cohere left_02 cape shorter than left_00/01 (source); right side has no sakura/gem clip (far side of head).
- cohere up adjacent-frame diff only 1.2-1.5 (cape hides legs, near-static); ernie left/right near-mirror (mirror diff 2.49, not exact).
- down/up surplus frames (cols 6-7 of 8-col sheets) not sliced; originals in space_library.
- Not merged to main, no production code changed; in-game check by Codex/Dot pending.

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（见下表）
- 原表+接触表+本清单：art/space_library/batch8_2026-12-31/

| path | src | out | bytes | sha256[:16] |
|---|---|---|---|---|
| art/world/hd2d/chars/cohere/walk_down_00.png | 197x375 | 351x667 | 263716 | 29684d14d7341bee |
| art/world/hd2d/chars/cohere/walk_down_01.png | 196x376 | 349x669 | 265303 | a798a123bfc7f91d |
| art/world/hd2d/chars/cohere/walk_down_02.png | 197x380 | 351x676 | 268486 | 5000809e698f7a99 |
| art/world/hd2d/chars/cohere/walk_down_03.png | 196x378 | 349x673 | 267050 | 8192a34ef92967e2 |
| art/world/hd2d/chars/cohere/walk_down_04.png | 196x377 | 349x671 | 265512 | 8b71a3d163f06d1c |
| art/world/hd2d/chars/cohere/walk_down_05.png | 197x376 | 351x669 | 264668 | 89bdf8cc240e13fc |
| art/world/hd2d/chars/cohere/walk_left_00.png | 224x370 | 406x670 | 244893 | 0fc5765a16ed8ba7 |
| art/world/hd2d/chars/cohere/walk_left_01.png | 223x370 | 404x670 | 244440 | d48714baa9145bd9 |
| art/world/hd2d/chars/cohere/walk_left_02.png | 185x370 | 335x670 | 231775 | ffe7e303d813e4fc |
| art/world/hd2d/chars/cohere/walk_right_00.png | 223x370 | 404x670 | 219775 | 0046fcd7bcb684cb |
| art/world/hd2d/chars/cohere/walk_right_01.png | 223x370 | 404x670 | 220120 | b3585c5d58447bab |
| art/world/hd2d/chars/cohere/walk_right_02.png | 223x370 | 404x670 | 220322 | c66319db51a5048c |
| art/world/hd2d/chars/cohere/walk_right_03.png | 223x370 | 404x670 | 221590 | cd1e2195717bc50e |
| art/world/hd2d/chars/cohere/walk_right_04.png | 223x370 | 404x670 | 220602 | 41adde716b5ce035 |
| art/world/hd2d/chars/cohere/walk_up_00.png | 197x371 | 356x670 | 163212 | e94565120e419b8f |
| art/world/hd2d/chars/cohere/walk_up_01.png | 198x371 | 358x670 | 163529 | c479beffa8c747d5 |
| art/world/hd2d/chars/cohere/walk_up_02.png | 198x371 | 358x670 | 162780 | c93394b316f6af20 |
| art/world/hd2d/chars/cohere/walk_up_03.png | 198x371 | 358x670 | 163930 | 72c3852a645246ad |
| art/world/hd2d/chars/cohere/walk_up_04.png | 197x371 | 356x670 | 161935 | da7c78ef3bf481a6 |
| art/world/hd2d/chars/cohere/walk_up_05.png | 197x371 | 356x670 | 162220 | 98da87480d69c232 |
| art/world/hd2d/chars/ernie/walk_down_00.png | 240x351 | 454x664 | 308172 | 43ed752452ba3b56 |
| art/world/hd2d/chars/ernie/walk_down_01.png | 240x354 | 454x670 | 313233 | d0d15ec557af644d |
| art/world/hd2d/chars/ernie/walk_down_02.png | 240x351 | 454x664 | 309748 | fcca09c73b9f55a0 |
| art/world/hd2d/chars/ernie/walk_down_03.png | 241x354 | 456x670 | 312187 | 2ff19ae01342d73b |
| art/world/hd2d/chars/ernie/walk_down_04.png | 240x355 | 454x672 | 312724 | 71cdafe3c7e73b34 |
| art/world/hd2d/chars/ernie/walk_down_05.png | 240x355 | 454x672 | 316490 | 84ca04fb04e96064 |
| art/world/hd2d/chars/ernie/walk_left_00.png | 163x350 | 312x670 | 237371 | ac1ba3b1bab85409 |
| art/world/hd2d/chars/ernie/walk_left_01.png | 163x350 | 312x670 | 237080 | fbc53a343a6fc417 |
| art/world/hd2d/chars/ernie/walk_left_02.png | 162x349 | 310x668 | 235923 | 291c7bd21d1dd250 |
| art/world/hd2d/chars/ernie/walk_left_03.png | 163x350 | 312x670 | 236792 | ab288e5980ccdf7c |
| art/world/hd2d/chars/ernie/walk_right_00.png | 162x350 | 310x670 | 235057 | 1316d4d97952ac37 |
| art/world/hd2d/chars/ernie/walk_right_01.png | 162x350 | 310x670 | 236195 | 3417eb6de200caa2 |
| art/world/hd2d/chars/ernie/walk_right_02.png | 162x349 | 310x668 | 236615 | 39e5ab9d9329e8d6 |
| art/world/hd2d/chars/ernie/walk_right_03.png | 162x350 | 310x670 | 236315 | 4f9477e0d01e8fc2 |
| art/world/hd2d/chars/glm/walk_down_00.png | 264x379 | 467x670 | 362818 | f1cee62916259cb1 |
| art/world/hd2d/chars/glm/walk_down_01.png | 265x379 | 468x670 | 363314 | eeb8a1dc97e23018 |
| art/world/hd2d/chars/glm/walk_down_02.png | 264x379 | 467x670 | 364636 | dc2666ae1a8029fc |
| art/world/hd2d/chars/glm/walk_down_03.png | 265x379 | 468x670 | 364250 | 25b900bf6e3535e5 |
| art/world/hd2d/chars/glm/walk_down_04.png | 265x379 | 468x670 | 365080 | e7d9b3eaecc31395 |
| art/world/hd2d/chars/glm/walk_down_05.png | 264x379 | 467x670 | 365443 | dbdada9c6a20537e |
| art/world/hd2d/chars/glm/walk_left_00.png | 258x382 | 453x670 | 292043 | 1763556fdc76410b |
| art/world/hd2d/chars/glm/walk_left_01.png | 259x382 | 454x670 | 293295 | c9aeaf43584d37b1 |
| art/world/hd2d/chars/glm/walk_left_02.png | 259x383 | 454x672 | 293968 | a77646d2c22330b5 |
| art/world/hd2d/chars/glm/walk_right_00.png | 258x382 | 453x670 | 291551 | b11e2d1340219125 |
| art/world/hd2d/chars/glm/walk_right_01.png | 257x381 | 451x668 | 292593 | 1702fba4d9f0e524 |
| art/world/hd2d/chars/glm/walk_right_02.png | 258x382 | 453x670 | 293813 | 02de74353b12da72 |
| art/world/hd2d/chars/glm/walk_up_00.png | 256x379 | 453x670 | 261663 | 20aeed214f4dc812 |
| art/world/hd2d/chars/glm/walk_up_01.png | 256x379 | 453x670 | 262198 | 54268e6f4cd0a176 |
| art/world/hd2d/chars/glm/walk_up_02.png | 256x379 | 453x670 | 269543 | b1621837f78a38af |
| art/world/hd2d/chars/glm/walk_up_03.png | 257x379 | 454x670 | 270099 | f09e7947b7dc436b |
| art/world/hd2d/chars/glm/walk_up_04.png | 257x379 | 454x670 | 268815 | 915b0a9899871fbe |
| art/world/hd2d/chars/glm/walk_up_05.png | 256x379 | 453x670 | 269830 | 92bcfa0d12f79597 |
| art/world/hd2d/chars/grok/walk_down_00.png | 228x356 | 432x675 | 326490 | 99dc6432c4fb7d5d |
| art/world/hd2d/chars/grok/walk_down_01.png | 228x356 | 432x675 | 326000 | afae165d0f3233ae |
| art/world/hd2d/chars/grok/walk_down_02.png | 228x355 | 432x673 | 325274 | a471b9701479ffdf |
| art/world/hd2d/chars/grok/walk_down_03.png | 227x352 | 430x667 | 328299 | 79ba48335412d40f |
| art/world/hd2d/chars/grok/walk_down_04.png | 227x352 | 430x667 | 328043 | a6706cde42808192 |
| art/world/hd2d/chars/grok/walk_down_05.png | 228x349 | 432x661 | 331385 | 830ef55ada6b704e |
| art/world/hd2d/chars/grok/walk_left_00.png | 274x344 | 500x628 | 252037 | 3176c2cf788bfed3 |
| art/world/hd2d/chars/grok/walk_left_01.png | 231x343 | 422x626 | 239936 | 36a1db0e5b6e3fce |
| art/world/hd2d/chars/grok/walk_right_00.png | 228x343 | 416x626 | 232708 | efeee12d7fdf8042 |
| art/world/hd2d/chars/grok/walk_right_01.png | 250x343 | 456x626 | 241157 | 4534f63784e0955e |
| art/world/hd2d/chars/grok/walk_right_02.png | 252x343 | 460x626 | 243444 | 51f8d11eec2367ef |
| art/world/hd2d/chars/grok/walk_right_03.png | 250x343 | 456x626 | 242929 | 8a62595253c0a58f |
| art/world/hd2d/chars/grok/walk_right_04.png | 250x343 | 456x626 | 242192 | db86ba235a6cb143 |
| art/world/hd2d/chars/grok/walk_right_05.png | 274x343 | 500x626 | 251370 | e7f41e94d4ff4f89 |
| art/world/hd2d/chars/grok/walk_up_00.png | 245x382 | 430x670 | 174809 | 5332275fd4bb5056 |
| art/world/hd2d/chars/grok/walk_up_01.png | 245x383 | 430x672 | 175727 | 92eb7f69ac8b85ff |
| art/world/hd2d/chars/grok/walk_up_02.png | 247x380 | 433x666 | 159828 | beb3f2f007fb4286 |
| art/world/hd2d/chars/grok/walk_up_03.png | 245x382 | 430x670 | 150998 | 9ab49abfb0e4f22a |
| art/world/hd2d/chars/grok/walk_up_04.png | 245x382 | 430x670 | 136196 | 6837f01a42250818 |
| art/world/hd2d/chars/grok/walk_up_05.png | 246x381 | 431x668 | 136690 | 97b099bda491a8c6 |
