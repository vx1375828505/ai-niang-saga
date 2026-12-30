# ART-02 GPT 发梢切边定点修复（2026-12-31）

来源：ART-02 卡 bp_01a2b1c1-6344-72d5-879d-2c3e0efdd123 Codex 第三/四轮回执 + PR #100 坐标表。
缺陷：batch6 GPT walk_left_00 (x434/126)、walk_left_01 (x435/118)、walk_right_04 (x68/107)、walk_right_05 (x78/108)、walk_down_05 (x36/86) 发束垂直切边（上方400行 alpha>=96）。
根因：batch6 slice.py 按格界 clip 裁剪，发梢越格被切。修复：从 batch6 原始品红源表按连通域 bbox 重切（不 clip 格界），同品红抠图/去溢色、同 660px 中位高归一、512x768 RGBA、四角 alpha=0。未重画、形象/姿势不变，发梢自然收尖找回。
路径：同路径覆盖 art/space_library/batch6_2026-12-29/walk/art/world/hd2d/chars/gpt/walk_{left_00,left_01,right_04,right_05,down_05}.png（Codex #100 接入的 batch6 靛紫双马尾套）。
注意：分支 art/world/hd2d/chars/gpt/ 是另一套薄荷青版（WALK_FIX），本次未动，避免混套；两套 GPT 设计并存待 Dot/Codex 定版。
残余：GPT 右行步幅接近、Claude 背向斗篷纹样、Gemini 正向袖口跳变仍待复核/游戏内验收；ART-02 其余三形态/Boss/场景/道具UI 真实缺件未完，不结卡。未合 main、未发版、真机未测。
校验：5 张逐张解码、尺寸/模式/四角/alpha_bbox 见 GPT_HAIR_FIX_MANIFEST.json；前后对比 contact_gpt_hair_fix_before_after.jpg。
