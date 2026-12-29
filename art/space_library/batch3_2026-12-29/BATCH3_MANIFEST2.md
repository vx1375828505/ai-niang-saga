# AI娘生图 batch3 残余34张清单（id183-216，2026-12-29）

行走20（deepseek/gemini/qianwen/gpt/claude × down/up/left/right 关键姿势 _00）+ 地图分层8 + UI缺件6。原图 `original/`（生图空间回收，原尺寸未改），透明版 `transparent/`（同名同尺寸 WebP q95/alpha100）。
抠图：品红底=色距候选(min(R,B)-G>45)边界连通域 + 强品红(min(R,B)-G>130)封闭口袋清除 + 边缘羽化/去品红溢色；193/202 白底、214 黑底按对应底色连通域抠。校验：34/34 四角 alpha=0。接触表 `contact_batch3_transparent.jpg`（浅底逐格）。

| id | 文件 | 组 | 尺寸 | 原底 | 原图字节 | 透明字节 | 主体覆盖% | 目检 |
|---|---|---|---|---|---|---|---|---|
| 183 | deepseek_walk_down_00.webp | 行走组 | 1152x2048 | magenta | 389488 | 382036 | 53.6 | 合格 |
| 184 | deepseek_walk_up_00.webp | 行走组 | 1152x2048 | magenta | 266158 | 257158 | 50.1 | 斗篷左右贴边裁切;粉发 |
| 185 | deepseek_walk_left_00.webp | 行走组 | 1152x2048 | magenta | 308374 | 289938 | 43.2 | 合格 |
| 186 | deepseek_walk_right_00.webp | 行走组 | 1152x2048 | magenta | 369502 | 356226 | 47.5 | 合格 |
| 187 | gemini_walk_down_00.webp | 行走组 | 1152x2048 | magenta | 368936 | 351422 | 41.6 | 合格 |
| 188 | gemini_walk_up_00.webp | 行走组 | 1152x2048 | magenta | 271436 | 254960 | 47.6 | 合格 |
| 189 | gemini_walk_left_00.webp | 行走组 | 1152x2048 | magenta | 295518 | 290290 | 40.8 | 发色偏深藏青,与187/188/190蓝发不一致 |
| 190 | gemini_walk_right_00.webp | 行走组 | 1152x2048 | magenta | 339690 | 321806 | 39.5 | 合格 |
| 191 | qianwen_walk_down_00.webp | 行走组 | 1152x2048 | magenta | 458134 | 456308 | 54.3 | 合格 |
| 192 | qianwen_walk_up_00.webp | 行走组 | 1152x2048 | magenta | 311456 | 297126 | 40.7 | 合格 |
| 193 | qianwen_walk_left_00.webp | 行走组 | 1152x2048 | white | 304660 | 290688 | 47.8 | 原图白底(非品红),按白底连通域抠;无帽造型与其余三向略异 |
| 194 | qianwen_walk_right_00.webp | 行走组 | 1152x2048 | magenta | 417852 | 403388 | 49.1 | 左缘衣摆贴边裁切 |
| 195 | gpt_walk_down_00.webp | 行走组 | 1152x2048 | magenta | 448368 | 438946 | 46.1 | 合格 |
| 196 | gpt_walk_up_00.webp | 行走组 | 1152x2048 | magenta | 413868 | 405616 | 51.4 | 合格 |
| 197 | gpt_walk_left_00.webp | 行走组 | 1152x2048 | magenta | 308432 | 296722 | 47.0 | 深蓝发,与195/196/198青发不一致(形象漂移) |
| 198 | gpt_walk_right_00.webp | 行走组 | 1152x2048 | magenta | 375006 | 358890 | 40.0 | 合格 |
| 199 | claude_walk_down_00.webp | 行走组 | 1152x2048 | magenta | 347166 | 325524 | 43.0 | 合格 |
| 200 | claude_walk_up_00.webp | 行走组 | 1152x2048 | magenta | 347888 | 321698 | 42.6 | 合格 |
| 201 | claude_walk_left_00.webp | 行走组 | 1152x2048 | magenta | 320356 | 301824 | 48.1 | 合格 |
| 202 | claude_walk_right_00.webp | 行走组 | 1152x2048 | white | 366420 | 345924 | 54.3 | 原图白底(非品红),按白底连通域抠 |
| 203 | plaza_sakura_trunk.webp | 地图分层组 | 1152x2048 | magenta | 384214 | 427056 | 33.6 | 合格单件树干 |
| 204 | plaza_green_canopy.webp | 地图分层组 | 2048x1152 | magenta | 828280 | 792914 | 80.3 | ⚠非单件树冠,是整幅夜广场场景 |
| 205 | plaza_eaves_left.webp | 地图分层组 | 2048x1152 | magenta | 762520 | 699258 | 67.9 | ⚠非单件屋檐,是整幅夜广场场景 |
| 206 | plaza_eaves_right.webp | 地图分层组 | 2048x1152 | magenta | 675598 | 632748 | 72.3 | ⚠非单件屋檐,是整幅夜广场场景 |
| 207 | plaza_stone_fountain.webp | 地图分层组 | 1600x1600 | magenta | 673032 | 616284 | 58.9 | ⚠非单件喷泉,是整幅广场场景 |
| 208 | plaza_bench_flowerbed.webp | 地图分层组 | 2048x1152 | magenta | 869454 | 807910 | 76.8 | ⚠非单件长椅花坛,是整幅夜广场场景 |
| 209 | plaza_stall_canopy.webp | 地图分层组 | 2048x1152 | magenta | 602246 | 561204 | 65.3 | 摊位棚顶在下半,上半为整幅夜景 |
| 210 | plaza_gate_top.webp | 地图分层组 | 2048x1152 | magenta | 624432 | 584150 | 54.8 | 牌坊在上半,下半为整幅夜景街道 |
| 211 | ui_drink_icon.webp | UI缺件组 | 1600x1600 | magenta | 306954 | 262470 | 29.8 | 合格 |
| 212 | ui_revive_card_icon.webp | UI缺件组 | 1600x1600 | magenta | 468128 | 422042 | 56.2 | 合格 |
| 213 | ui_map_pin_icon.webp | UI缺件组 | 1600x1600 | magenta | 324752 | 268038 | 36.3 | 合格 |
| 214 | ui_quest_exclaim_icon.webp | UI缺件组 | 1600x1600 | black | 365890 | 316920 | 42.1 | 原图黑底(非品红),按黑底连通域抠 |
| 215 | ui_shop_sign_frame.webp | UI缺件组 | 2048x1152 | magenta | 249808 | 213076 | 39.3 | 合格 |
| 216 | ui_save_crystal_icon.webp | UI缺件组 | 1600x1600 | magenta | 443602 | 404410 | 53.2 | 合格 |

## 目检结论
- 透明质量：34/34 背景清净、无品红残留口袋、无主体破洞（粉发/粉袖/樱花保留），边缘羽化正常。
- 行走：四向齐。形象漂移：197 gpt_left 深蓝发 vs 其余青发；189 gemini_left 深藏青发 vs 其余蓝发；193 qianwen_left 无帽。贴边裁切：184 斗篷、194 左衣摆。
- 地图分层：仅 203 树干是合格单件；204-208 为整幅夜广场场景图（非分层单件），209/210 半幅场景——建议按单件规格重生，本批原样存档待 Dot 判定。
- UI 6 件合格（深蓝玻璃+金边+青宝石，单件居中）。
- 后续：每人每向补 walk_01..05 中间帧另批；本批为每向 1 张关键姿势。
