# ART-02 第二批遮挡图

来源为 Muse 素材提交 1baff7e4b8ce82f083f1f6290f389afa276ece44。保留原始 PNG 字节。下列清单来自该提交，描述制作时状态。此候选按地图、阵营、广场顺序读取树木，建筑专属屋檐优先于阵营通用图。桌面测试覆盖 30 张纹理选取、淡出及恢复，实景遮挡与真机性能单独验收。

# batch7 阵营遮挡 P1-A 24 + Boss 屋檐 P1-B 6 清单

规格源：Gemini #99 docs/HD2D_FULL_MAP_HANDOFF.md §2（trunk/canopy 512x512、eaves 1024x512，透明 RGBA PNG）。
生成：生图空间 action 子代理不可用，改 media 生图 4 张分组拼版（树干/树冠/阵营屋檐/Boss屋檐）品红底逐格切分抠透明；原图在 art/space_library/batch7_2026-12-30/raw/。launch/datacenter 屋檐已 -7°/-6° 校正倾斜。
未合 main、未改生产代码、未发版。运行时路径即下表 path（同文件另存 space_library 批次目录）。

| path | size | alpha | coverage | edge_margin | bytes | sha256 |
|---|---|---|---|---|---|---|
| art/world/hd2d/branches/openai/tree_trunk.png | 512x512 | 0-255 | 0.1686 | 12 | 144752 | dbc12193a459666df674d5712fbe9e4d5f0bd162ffd9ddc2af0ec41dc3ebaa0c |
| art/world/hd2d/branches/opensource/tree_trunk.png | 512x512 | 0-255 | 0.2739 | 12 | 219032 | 64fc4e40f12b3423c2bfae11c1db97e959a431553383c8ebaefd159de99f2821 |
| art/world/hd2d/branches/frontier/tree_trunk.png | 512x512 | 0-255 | 0.2732 | 12 | 220607 | e256f47ee1690bd065f023b14f1eeab2cb9e11206dc1f72866833ff1a927943e |
| art/world/hd2d/branches/compute/tree_trunk.png | 512x512 | 0-255 | 0.2338 | 12 | 174290 | 8cee018b8e38cd4982a17e01a0670ae718cb6255df2ad900138d8a74c6a29fbb |
| art/world/hd2d/branches/cn_bigtech/tree_trunk.png | 512x512 | 0-255 | 0.269 | 12 | 210190 | cd5476c6fa1b86d83ccadf0ed3ba33a2a66ff0f7d5fbf83d6e1a28303051b6ea |
| art/world/hd2d/branches/cn_startup/tree_trunk.png | 512x512 | 0-255 | 0.2583 | 12 | 211820 | ffc1d2b9bfd6d5e3ea17388f0eb6e991119177112a7b28c3e3f326dbd5e0de68 |
| art/world/hd2d/branches/creative/tree_trunk.png | 512x512 | 0-255 | 0.2357 | 12 | 181704 | 189afbe9d84bbd90183622a4a832a17c51058194d723f9b0e439013d1a731d39 |
| art/world/hd2d/branches/devtools/tree_trunk.png | 512x512 | 0-255 | 0.267 | 12 | 188244 | ad2ce16f17f1a48df743235dc7c688087c3a9f1e68cff0ea7ca39e8ba721ca72 |
| art/world/hd2d/branches/openai/tree_canopy.png | 512x512 | 0-255 | 0.5436 | 28 | 386818 | fe59a58719c5f875338f4388f819959744ce4a46b64e4753d521d20dd8e97353 |
| art/world/hd2d/branches/opensource/tree_canopy.png | 512x512 | 0-255 | 0.5707 | 28 | 383272 | bea6cf4602f92a65c25bd47ac75e87b982ce086c522f07e1cde2b03f1cdbb287 |
| art/world/hd2d/branches/frontier/tree_canopy.png | 512x512 | 0-255 | 0.561 | 28 | 426232 | 9e90cfd5d9adf205f4475e41b853faa47768c31bbf9b56efa75da9ff583b68e5 |
| art/world/hd2d/branches/compute/tree_canopy.png | 512x512 | 0-255 | 0.5474 | 28 | 375793 | 5d7d43b3cf952c573713ae5db06778fac2f3b9fccc374334d22488139c3981be |
| art/world/hd2d/branches/cn_bigtech/tree_canopy.png | 512x512 | 0-255 | 0.5347 | 28 | 358422 | c2406251296f9e0888762e46b29093ed0aed8890dbed4e647ae29d61fe1a9d74 |
| art/world/hd2d/branches/cn_startup/tree_canopy.png | 512x512 | 0-255 | 0.5482 | 28 | 386989 | fdbcfd966e20a465650656a908e7e039fefe09996531ef8736edaeb718c00f82 |
| art/world/hd2d/branches/creative/tree_canopy.png | 512x512 | 0-255 | 0.5382 | 28 | 381541 | 53453869538cbf13b3ff1c367edd5c70716e0603bbf8deabb6c18025f8045868 |
| art/world/hd2d/branches/devtools/tree_canopy.png | 512x512 | 0-255 | 0.5605 | 28 | 383345 | aee95db2075b2595215c25391c671fb6259f66d58d877f1a5aa667344ee1b38b |
| art/world/hd2d/branches/openai/eaves.png | 1024x512 | 0-255 | 0.3394 | 13 | 408651 | 9b36a0d3613235ada5ef666cdb3c4d850884031cf08645b05955e46da15d680e |
| art/world/hd2d/branches/opensource/eaves.png | 1024x512 | 0-255 | 0.3794 | 12 | 466611 | fd8b96cfacadf580b73cb1d760664ee7b997a4d0c378917415b4990d11c7348b |
| art/world/hd2d/branches/frontier/eaves.png | 1024x512 | 0-255 | 0.3129 | 12 | 492730 | 33840661fd62d090f418ba79356728f3ced07860bd259bb9f79d131e927bd163 |
| art/world/hd2d/branches/compute/eaves.png | 1024x512 | 0-255 | 0.3619 | 12 | 473130 | cc29c3efc1ca2d357f7a34adca4fc550f58a5d594ef4f6461213f7c9319903df |
| art/world/hd2d/branches/cn_bigtech/eaves.png | 1024x512 | 0-255 | 0.3198 | 12 | 435627 | a63458182048be8d5e99fe8c5467d5972c21f63d2559e1509c22b5b1be3fc2ca |
| art/world/hd2d/branches/cn_startup/eaves.png | 1024x512 | 0-255 | 0.3847 | 12 | 377478 | e7367867b9a9859314ee7d38aa926308c10f9fbdd7d1b0f4457a52805a493e22 |
| art/world/hd2d/branches/creative/eaves.png | 1024x512 | 0-255 | 0.3799 | 12 | 482568 | 64e2872c5fa185aa5c367fce7ac4ace3337166f7a8148c5a1cd4c6768102f66f |
| art/world/hd2d/branches/devtools/eaves.png | 1024x512 | 0-255 | 0.4218 | 12 | 500030 | b8f73ad104ad7bcb0f46c33ddc2776d4e3449fd0d958ffaf26dc6c1d177a7cee |
| art/world/hd2d/buildings/launch/eaves.png | 1024x512 | 0-255 | 0.3503 | 12 | 450121 | 8be1d07b61ed0e55899efa0930829dfaf398839c1290eca76ca48c58a3fb50fb |
| art/world/hd2d/buildings/hq/eaves.png | 1024x512 | 0-255 | 0.4042 | 12 | 558779 | 1b42506f78c59d68d9ab6096008e4bccb494741276e2dd2a5ef0da5e3a4fabc3 |
| art/world/hd2d/buildings/datacenter/eaves.png | 1024x512 | 0-255 | 0.356 | 12 | 447380 | c53756524e56f124c8835f289fd14ae6db973d7fa3d58f1ab065e01382dfc367 |
| art/world/hd2d/buildings/valley/eaves.png | 1024x512 | 0-255 | 0.343 | 12 | 472802 | de855dcd109e0cb32b425ac41e1437bb55b053ee384411b08507ade4b27bc190 |
| art/world/hd2d/buildings/xhq/eaves.png | 1024x512 | 0-255 | 0.3839 | 12 | 534396 | 459785fb551959587e1cdc043fa571503eb9bd2db6711776587f5652acbc2086 |
| art/world/hd2d/buildings/exchange/eaves.png | 1024x512 | 0-255 | 0.4718 | 12 | 613314 | 920e9b419772e0fff4affb9330c2d4e695016e4de303e16df7a1771b3edbc4a2 |
