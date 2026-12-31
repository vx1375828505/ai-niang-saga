# AI娘 batch13 表情反馈连续组清单 (trainer/claude/gemini/gpt x6=24)

2026-12-31。生图空间2 `ainiang-sheng-tu-kong-jian-1`，组 `batch13_表情反馈连续组`，每人1张单行6帧表 hurt/stumble/fly/land_flat/getup_dizzy/victory_taunt，正常比例6.5-7头身帅/美但破功搞笑，品红底。切分抠品红成768x768 RGBA透明PNG，hurt高归一680、宽上限720、底锚764（fly垂直居中）、水平居中384。分支 `ai/muse/ai-niang-art-batch1` 路径 `art/space_library/batch13_feedback/`，只美术不拼装不合main不发版。

## 自审残余

- 通用：四表各恰6人、顺序hurt→stumble→fly→land_flat→getup_dizzy→victory_taunt、品红底、无文字、正常比例非Q版、破功表情（咬牙/张口/螺旋眼/吐舌/眨眼吐舌）到位；形象锁逐项核对无串脸（trainer棕乱短发+藏青金边兜帽+青手机+纸签包；claude直长藏青发粉青发尾+樱花饰+粉内衬宽袖+青宝石腰坠+百褶裙，无双马尾无金冠；gemini双马尾粉发尾+金星夹+粉短上衣+斗篷+星纹过膝袜+金靴；gpt波浪长发粉发尾+金冠樱花+青内衬宽袖袍+樱花裙，无双马尾）。
- 切分方式修正：原投影谷值竖切会截断重叠人物（claude全表连通、trainer stumble/fly相连，claude_fly/land_flat被切碎），已改手检姿态框+邻帧排除矩形（trainer/claude）与连通域提取（gemini/gpt），逐格复核接触表24帧人物完整可辨；个别帧边缘仍有少量邻帧碎片/发丝残留（trainer_hurt/stumble/fly/victory边缘纸签碎片、claude_hurt右上粉发丝、claude_stumble左右邻帧袖/发、claude_getup左下小碎片），待Codex接入时裁切或Dot判断是否重生。
- trainer_fly非横向横飞，为双手上举屈膝下坠；trainer_land_flat为头下脚上倒栽而非拍扁躺平。
- claude_land_flat为坐地劈叉螺旋眼而非躺平；claude_getup_dizzy右脚被victory人物遮挡截断（原图重叠）；claude_fly腿部被宽袖遮挡、横飞感靠发丝/姿态。
- gemini/gpt原表为面板式硬裁：gemini_fly双腿在原图已被面板截断、gemini_land_flat身体两侧被裁且为倒置非躺平、gemini_getup_dizzy闭眼咬牙无螺旋眼、gemini_stumble白色速度线较粗；gpt_fly下身长袍被面板裁边、gpt_land_flat倒栽头下脚上非躺平、gpt_victory_taunt闭眼微笑嘲讽感弱于眨眼吐舌。
- land_flat四人均未真正拍扁躺平（倒栽/劈叉/倒置），fly仅claude/gemini/gpt接近横向；如需严格姿态须重生对应表，本批按原图回收不复制镜像凑数。

## 帧清单

| 文件 | bbox | 尺寸 | sha256前12 |
|---|---|---|---|
| trainer_hurt.png | [225, 84, 543, 764] | 318x680 | a78294ef635e |
| trainer_stumble.png | [204, 87, 563, 764] | 359x677 | 825a27b920e6 |
| trainer_fly.png | [235, 146, 533, 622] | 298x476 | c6f62af9889f |
| trainer_land_flat.png | [206, 258, 562, 764] | 356x506 | 602b6c546cf3 |
| trainer_getup_dizzy.png | [227, 214, 541, 764] | 314x550 | abd414d1df80 |
| trainer_victory_taunt.png | [258, 24, 510, 764] | 252x740 | e08f08925729 |
| claude_hurt.png | [220, 84, 548, 764] | 328x680 | efbc432edfa3 |
| claude_stumble.png | [123, 187, 645, 764] | 522x577 | 0804ac180e42 |
| claude_fly.png | [100, 216, 668, 552] | 568x336 | 00d9d531e964 |
| claude_land_flat.png | [134, 363, 634, 764] | 500x401 | 2cb99df2b55e |
| claude_getup_dizzy.png | [231, 247, 536, 764] | 305x517 | 3d2359862697 |
| claude_victory_taunt.png | [232, 47, 535, 764] | 303x717 | 489bc46ef4ee |
| gemini_hurt.png | [269, 84, 498, 764] | 229x680 | 8b915c1cbcad |
| gemini_stumble.png | [272, 113, 496, 764] | 224x651 | 24b8ad9c4926 |
| gemini_fly.png | [271, 180, 497, 587] | 226x407 | 1502b89e5f27 |
| gemini_land_flat.png | [271, 418, 497, 764] | 226x346 | d8b7daae7961 |
| gemini_getup_dizzy.png | [271, 251, 496, 764] | 225x513 | 17f1cd882460 |
| gemini_victory_taunt.png | [269, 50, 498, 764] | 229x714 | 8da3c3c5dbdc |
| gpt_hurt.png | [253, 84, 515, 764] | 262x680 | 82e7f6b64e8c |
| gpt_stumble.png | [256, 39, 511, 764] | 255x725 | 2d3ec53aaf35 |
| gpt_fly.png | [253, 156, 515, 612] | 262x456 | d404bfc61add |
| gpt_land_flat.png | [253, 317, 515, 764] | 262x447 | ce5e62e94e6b |
| gpt_getup_dizzy.png | [256, 171, 512, 764] | 256x593 | 5b0a91f24c0c |
| gpt_victory_taunt.png | [257, 24, 510, 764] | 253x740 | 9171ae330e57 |

原表 sheets/4 + contact_all.jpg 同目录。接入/终审归 Codex/Dot。
