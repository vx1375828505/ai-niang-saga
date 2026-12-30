# AI娘 batch8 随行搭档四向行走清单 V2（2026-12-31 补帧）

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1。原表生图空间 id267 ernie / 268 glm / 269 grok / 270 cohere；补生单行表 id271 grok_left / 272 ernie_up / 273 ernie_left / 274 glm_right / 275 cohere_left / 276 ernie_right / 277 glm_left / 278 cohere_right。只美术，未合 main，未改生产代码。

## 交付：96/96 帧（原 72 + 本轮补 24，缺 0）

| ID | down | up | left | right | 合计 |
|---|---|---|---|---|---|
| ernie | 6/6 | 6/6 | 6/6 | 6/6 | 24/24 |
| glm | 6/6 | 6/6 | 6/6 | 6/6 | 24/24 |
| grok | 6/6 | 6/6 | 6/6 | 6/6 | 24/24 |
| cohere | 6/6 | 6/6 | 6/6 | 6/6 | 24/24 |

本轮只补缺失索引（补表第 N 列 → walk_<dir>_0N，未覆盖任何既有帧）：cohere left_03/04/05+right_05，ernie up_00-05+left_04/05+right_04/05，glm left_03/04/05+right_03/04/05，grok left_02/03/04/05。

## 加工与校验

- 沿用 batch8 口径：投影谷值切分（±45）、品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色、只保留最大连通域；每表 6 帧中位高归一到既有帧高（670px；grok 侧向既有 626–628，新帧归一 627 目标、实测 624–631），宽上限 500，512×768 RGBA，脚底底边距 4px（bbox 底=764），水平居中。
- 邻格碎片人工擦除：cohere left_03/04/05 前一格披风碎片、grok left_04 邻格杖球（残小月牙）、ernie up_00 邻格发束。
- 校验：96/96 尺寸/模式、四角 alpha=0、bbox 底 764、sha256 96 个全不同无复制占位；新帧序列内相邻差 min 4.94，left 与镜像 right 差 19.9–47.9 非镜像凑数；up 纯背无脸、left 朝左、right 朝右逐格目检（contact_v2_<id>.jpg，绿框=本轮新帧；contact_fix_new24.jpg 为 24 新帧合表）。
- 旧→新交界相邻差 26–47（原序列内 1.6–4.8）：补表人物更修长，混排会跳变，详见残余第一条。

## 目检残余（交 Codex/Dot 判断）

- PROPORTION POP (main residual): fix sheets draw slimmer/taller figures (smaller head, longer legs, narrower cape/coat) than the original batch8 sheets. Heights are normalized to existing frames (670, grok side 624-631 vs existing 626-628), but widths shrink a lot (e.g. cohere right_05 out_w 246 vs right_00-04 404; glm side new 260-311 vs existing 451-454; grok left new 251-276 vs existing 422-500). Old->new boundary adjacent-frame mean|diff| is 26-47 (vs 1.6-4.8 within original sequences), so mixed sequences will visibly pop at the boundary and on wrap. If Codex/Dot judge the pop unacceptable, replace the WHOLE side direction from the archived fix sheet (all 6 cols are in space_library) instead of mixing; only missing indices were written here, existing frames untouched.
- Fix sheets are single-row 6-frame processions with overlapping figures (cape/coat of each figure occluded by the next). Valley-cut slicing therefore truncates cape/coat with straight-ish edges: grok left_02-05 teal cape is a truncated rectangle on both sides of the body (left segment is the previous figure's cape), glm left_03-05 coat right edge straight-cut, ernie left_04/05 coat right edge straight-cut, ernie up coat tails truncated (up_00 right side most).
- Neighbor fragments manually erased after slicing: cohere left_03/04/05 previous-cape shards, grok left_04 neighbor staff orb (small crescent remains on cape corner), ernie up_00 neighbor hair shard. cohere left_04 still has a small neighbor fist at the cape right edge (reads as a back hand, left as-is).
- grok left new: staff pose jumps (left_02 orb at waist, left_03/04 staff upright, left_05 staff mostly hidden/clipped at front edge); hood loses its point, sakura sits on hood side. Height 624-631 matches existing grok side 626-628, not down/up 670 (existing width-cap口径).
- ernie up new: full-body back view, no face (good), but 3/4-back rather than straight back, antenna orb missing, twin-tails asymmetric, up_00 height 655 vs 669-674 for up_01-05. ernie left_04/05 antenna tiny, sakura small; right_04/05 cleaner.
- glm left new: sakura clip tiny/missing, gold Z small, wide gold sleeve cuff of existing frames absent, boots gold-trimmed instead of teal-glow. glm right new keeps sakura+Z but slimmer.
- cohere right_05 now shows sakura/gem clip, while existing right_00-04 have none (far side) - clip pops in on the last frame. cohere left new sakura smaller than existing left_00-02.
- Original batch8 residuals still apply to the 72 original frames (grok up cape lining drift, glm Z charm on back up_02-05 only, cohere up near-static diff 1.2-1.5, ernie left/right near-mirror diff ~2.5, clipped orb/cape in grok side originals).
- Not merged to main, no production code changed; in-game check by Codex/Dot pending.

## 文件

- 帧：art/world/hd2d/chars/<id>/walk_<dir>_NN.png（96 张，见下表，NEW=本轮补）
- 原表+补表+接触表+清单：art/space_library/batch8_2026-12-31/（batch8_fix_*.webp 8 张、contact_v2_*.jpg、contact_fix_new24.jpg、BATCH8_WALK_MANIFEST_V2.md/.json；V1 清单与原接触表保留不动）

| path | src | out | bytes | sha256[:16] | |
|---|---|---|---|---|---|
| art/world/hd2d/chars/cohere/walk_down_00.png | 197x375 | 351x667 | 263716 | 29684d14d7341bee |  |
| art/world/hd2d/chars/cohere/walk_down_01.png | 196x376 | 349x669 | 265303 | a798a123bfc7f91d |  |
| art/world/hd2d/chars/cohere/walk_down_02.png | 197x380 | 351x676 | 268486 | 5000809e698f7a99 |  |
| art/world/hd2d/chars/cohere/walk_down_03.png | 196x378 | 349x673 | 267050 | 8192a34ef92967e2 |  |
| art/world/hd2d/chars/cohere/walk_down_04.png | 196x377 | 349x671 | 265512 | 8b71a3d163f06d1c |  |
| art/world/hd2d/chars/cohere/walk_down_05.png | 197x376 | 351x669 | 264668 | 89bdf8cc240e13fc |  |
| art/world/hd2d/chars/cohere/walk_left_00.png | 224x370 | 406x670 | 244893 | 0fc5765a16ed8ba7 |  |
| art/world/hd2d/chars/cohere/walk_left_01.png | 223x370 | 404x670 | 244440 | d48714baa9145bd9 |  |
| art/world/hd2d/chars/cohere/walk_left_02.png | 185x370 | 335x670 | 231775 | ffe7e303d813e4fc |  |
| art/world/hd2d/chars/cohere/walk_left_03.png | 346x782 | 296x670 | 212590 | cc805346bfb64150 | NEW |
| art/world/hd2d/chars/cohere/walk_left_04.png | 323x787 | 277x674 | 196519 | cf392f6da724407d | NEW |
| art/world/hd2d/chars/cohere/walk_left_05.png | 384x778 | 329x667 | 221278 | ba4649c21bf9c034 | NEW |
| art/world/hd2d/chars/cohere/walk_right_00.png | 223x370 | 404x670 | 219775 | 0046fcd7bcb684cb |  |
| art/world/hd2d/chars/cohere/walk_right_01.png | 223x370 | 404x670 | 220120 | b3585c5d58447bab |  |
| art/world/hd2d/chars/cohere/walk_right_02.png | 223x370 | 404x670 | 220322 | c66319db51a5048c |  |
| art/world/hd2d/chars/cohere/walk_right_03.png | 223x370 | 404x670 | 221590 | cd1e2195717bc50e |  |
| art/world/hd2d/chars/cohere/walk_right_04.png | 223x370 | 404x670 | 220602 | 41adde716b5ce035 |  |
| art/world/hd2d/chars/cohere/walk_right_05.png | 345x939 | 246x670 | 203279 | 4db528ccb5b5fa5f | NEW |
| art/world/hd2d/chars/cohere/walk_up_00.png | 197x371 | 356x670 | 163212 | e94565120e419b8f |  |
| art/world/hd2d/chars/cohere/walk_up_01.png | 198x371 | 358x670 | 163529 | c479beffa8c747d5 |  |
| art/world/hd2d/chars/cohere/walk_up_02.png | 198x371 | 358x670 | 162780 | c93394b316f6af20 |  |
| art/world/hd2d/chars/cohere/walk_up_03.png | 198x371 | 358x670 | 163930 | 72c3852a645246ad |  |
| art/world/hd2d/chars/cohere/walk_up_04.png | 197x371 | 356x670 | 161935 | da7c78ef3bf481a6 |  |
| art/world/hd2d/chars/cohere/walk_up_05.png | 197x371 | 356x670 | 162220 | 98da87480d69c232 |  |
| art/world/hd2d/chars/ernie/walk_down_00.png | 240x351 | 454x664 | 308172 | 43ed752452ba3b56 |  |
| art/world/hd2d/chars/ernie/walk_down_01.png | 240x354 | 454x670 | 313233 | d0d15ec557af644d |  |
| art/world/hd2d/chars/ernie/walk_down_02.png | 240x351 | 454x664 | 309748 | fcca09c73b9f55a0 |  |
| art/world/hd2d/chars/ernie/walk_down_03.png | 241x354 | 456x670 | 312187 | 2ff19ae01342d73b |  |
| art/world/hd2d/chars/ernie/walk_down_04.png | 240x355 | 454x672 | 312724 | 71cdafe3c7e73b34 |  |
| art/world/hd2d/chars/ernie/walk_down_05.png | 240x355 | 454x672 | 316490 | 84ca04fb04e96064 |  |
| art/world/hd2d/chars/ernie/walk_left_00.png | 163x350 | 312x670 | 237371 | ac1ba3b1bab85409 |  |
| art/world/hd2d/chars/ernie/walk_left_01.png | 163x350 | 312x670 | 237080 | fbc53a343a6fc417 |  |
| art/world/hd2d/chars/ernie/walk_left_02.png | 162x349 | 310x668 | 235923 | 291c7bd21d1dd250 |  |
| art/world/hd2d/chars/ernie/walk_left_03.png | 163x350 | 312x670 | 236792 | ab288e5980ccdf7c |  |
| art/world/hd2d/chars/ernie/walk_left_04.png | 328x921 | 242x678 | 187393 | 481003b37edba3c5 | NEW |
| art/world/hd2d/chars/ernie/walk_left_05.png | 342x908 | 252x669 | 194466 | e2b3e50a242f671d | NEW |
| art/world/hd2d/chars/ernie/walk_right_00.png | 162x350 | 310x670 | 235057 | 1316d4d97952ac37 |  |
| art/world/hd2d/chars/ernie/walk_right_01.png | 162x350 | 310x670 | 236195 | 3417eb6de200caa2 |  |
| art/world/hd2d/chars/ernie/walk_right_02.png | 162x349 | 310x668 | 236615 | 39e5ab9d9329e8d6 |  |
| art/world/hd2d/chars/ernie/walk_right_03.png | 162x350 | 310x670 | 236315 | 4f9477e0d01e8fc2 |  |
| art/world/hd2d/chars/ernie/walk_right_04.png | 343x754 | 302x664 | 230470 | 01bcc8fabd343204 | NEW |
| art/world/hd2d/chars/ernie/walk_right_05.png | 337x761 | 297x670 | 247072 | 16d91155585dd8c8 | NEW |
| art/world/hd2d/chars/ernie/walk_up_00.png | 366x879 | 273x655 | 227365 | 547ab1b151fdf5e6 | NEW |
| art/world/hd2d/chars/ernie/walk_up_01.png | 303x903 | 226x673 | 217042 | 164c62bd7c237e78 | NEW |
| art/world/hd2d/chars/ernie/walk_up_02.png | 316x901 | 235x671 | 224015 | 42f5f32fdbae06fd | NEW |
| art/world/hd2d/chars/ernie/walk_up_03.png | 335x898 | 250x669 | 227753 | c8e02fbd9a303a5b | NEW |
| art/world/hd2d/chars/ernie/walk_up_04.png | 341x905 | 254x674 | 237232 | 5b34f549e8560eae | NEW |
| art/world/hd2d/chars/ernie/walk_up_05.png | 385x898 | 287x669 | 235412 | 2ee7daf86c286cd9 | NEW |
| art/world/hd2d/chars/glm/walk_down_00.png | 264x379 | 467x670 | 362818 | f1cee62916259cb1 |  |
| art/world/hd2d/chars/glm/walk_down_01.png | 265x379 | 468x670 | 363314 | eeb8a1dc97e23018 |  |
| art/world/hd2d/chars/glm/walk_down_02.png | 264x379 | 467x670 | 364636 | dc2666ae1a8029fc |  |
| art/world/hd2d/chars/glm/walk_down_03.png | 265x379 | 468x670 | 364250 | 25b900bf6e3535e5 |  |
| art/world/hd2d/chars/glm/walk_down_04.png | 265x379 | 468x670 | 365080 | e7d9b3eaecc31395 |  |
| art/world/hd2d/chars/glm/walk_down_05.png | 264x379 | 467x670 | 365443 | dbdada9c6a20537e |  |
| art/world/hd2d/chars/glm/walk_left_00.png | 258x382 | 453x670 | 292043 | 1763556fdc76410b |  |
| art/world/hd2d/chars/glm/walk_left_01.png | 259x382 | 454x670 | 293295 | c9aeaf43584d37b1 |  |
| art/world/hd2d/chars/glm/walk_left_02.png | 259x383 | 454x672 | 293968 | a77646d2c22330b5 |  |
| art/world/hd2d/chars/glm/walk_left_03.png | 338x833 | 271x668 | 212929 | dd8aeb78e718e1da | NEW |
| art/world/hd2d/chars/glm/walk_left_04.png | 324x838 | 260x672 | 211300 | 1d245e1cd5a4c567 | NEW |
| art/world/hd2d/chars/glm/walk_left_05.png | 337x839 | 270x673 | 214413 | f97be0ce21e73653 | NEW |
| art/world/hd2d/chars/glm/walk_right_00.png | 258x382 | 453x670 | 291551 | b11e2d1340219125 |  |
| art/world/hd2d/chars/glm/walk_right_01.png | 257x381 | 451x668 | 292593 | 1702fba4d9f0e524 |  |
| art/world/hd2d/chars/glm/walk_right_02.png | 258x382 | 453x670 | 293813 | 02de74353b12da72 |  |
| art/world/hd2d/chars/glm/walk_right_03.png | 322x743 | 290x669 | 208012 | 8c7dba57b0c6ff3b | NEW |
| art/world/hd2d/chars/glm/walk_right_04.png | 314x753 | 283x678 | 200781 | ee88d952acdc8c72 | NEW |
| art/world/hd2d/chars/glm/walk_right_05.png | 346x739 | 311x665 | 215185 | 2890f0de2222a227 | NEW |
| art/world/hd2d/chars/glm/walk_up_00.png | 256x379 | 453x670 | 261663 | 20aeed214f4dc812 |  |
| art/world/hd2d/chars/glm/walk_up_01.png | 256x379 | 453x670 | 262198 | 54268e6f4cd0a176 |  |
| art/world/hd2d/chars/glm/walk_up_02.png | 256x379 | 453x670 | 269543 | b1621837f78a38af |  |
| art/world/hd2d/chars/glm/walk_up_03.png | 257x379 | 454x670 | 270099 | f09e7947b7dc436b |  |
| art/world/hd2d/chars/glm/walk_up_04.png | 257x379 | 454x670 | 268815 | 915b0a9899871fbe |  |
| art/world/hd2d/chars/glm/walk_up_05.png | 256x379 | 453x670 | 269830 | 92bcfa0d12f79597 |  |
| art/world/hd2d/chars/grok/walk_down_00.png | 228x356 | 432x675 | 326490 | 99dc6432c4fb7d5d |  |
| art/world/hd2d/chars/grok/walk_down_01.png | 228x356 | 432x675 | 326000 | afae165d0f3233ae |  |
| art/world/hd2d/chars/grok/walk_down_02.png | 228x355 | 432x673 | 325274 | a471b9701479ffdf |  |
| art/world/hd2d/chars/grok/walk_down_03.png | 227x352 | 430x667 | 328299 | 79ba48335412d40f |  |
| art/world/hd2d/chars/grok/walk_down_04.png | 227x352 | 430x667 | 328043 | a6706cde42808192 |  |
| art/world/hd2d/chars/grok/walk_down_05.png | 228x349 | 432x661 | 331385 | 830ef55ada6b704e |  |
| art/world/hd2d/chars/grok/walk_left_00.png | 274x344 | 500x628 | 252037 | 3176c2cf788bfed3 |  |
| art/world/hd2d/chars/grok/walk_left_01.png | 231x343 | 422x626 | 239936 | 36a1db0e5b6e3fce |  |
| art/world/hd2d/chars/grok/walk_left_02.png | 334x827 | 253x626 | 194680 | 233c9e9a3d54cc4b | NEW |
| art/world/hd2d/chars/grok/walk_left_03.png | 332x834 | 251x631 | 188807 | 91a27a2ff3c3b3b1 | NEW |
| art/world/hd2d/chars/grok/walk_left_04.png | 365x830 | 276x628 | 208581 | a162351d0c7f5392 | NEW |
| art/world/hd2d/chars/grok/walk_left_05.png | 334x824 | 253x624 | 190561 | 8d46b9e52e01e7dd | NEW |
| art/world/hd2d/chars/grok/walk_right_00.png | 228x343 | 416x626 | 232708 | efeee12d7fdf8042 |  |
| art/world/hd2d/chars/grok/walk_right_01.png | 250x343 | 456x626 | 241157 | 4534f63784e0955e |  |
| art/world/hd2d/chars/grok/walk_right_02.png | 252x343 | 460x626 | 243444 | 51f8d11eec2367ef |  |
| art/world/hd2d/chars/grok/walk_right_03.png | 250x343 | 456x626 | 242929 | 8a62595253c0a58f |  |
| art/world/hd2d/chars/grok/walk_right_04.png | 250x343 | 456x626 | 242192 | db86ba235a6cb143 |  |
| art/world/hd2d/chars/grok/walk_right_05.png | 274x343 | 500x626 | 251370 | e7f41e94d4ff4f89 |  |
| art/world/hd2d/chars/grok/walk_up_00.png | 245x382 | 430x670 | 174809 | 5332275fd4bb5056 |  |
| art/world/hd2d/chars/grok/walk_up_01.png | 245x383 | 430x672 | 175727 | 92eb7f69ac8b85ff |  |
| art/world/hd2d/chars/grok/walk_up_02.png | 247x380 | 433x666 | 159828 | beb3f2f007fb4286 |  |
| art/world/hd2d/chars/grok/walk_up_03.png | 245x382 | 430x670 | 150998 | 9ab49abfb0e4f22a |  |
| art/world/hd2d/chars/grok/walk_up_04.png | 245x382 | 430x670 | 136196 | 6837f01a42250818 |  |
| art/world/hd2d/chars/grok/walk_up_05.png | 246x381 | 431x668 | 136690 | 97b099bda491a8c6 |  |
