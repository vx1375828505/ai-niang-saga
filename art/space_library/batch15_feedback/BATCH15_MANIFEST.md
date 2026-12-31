# AI娘 batch15 表情反馈连续组清单

仓库 vx1375828505/ai-niang-saga，分支 ai/muse/ai-niang-art-batch1，路径 art/space_library/batch15_feedback/。只美术，未合 main，未改生产代码。生图空间 slug ainiang-sheng-tu-kong-jian-san-hao 任务组；原表品红 #FF00FF 底 3×2/人，形象锁取 batch8 正面帧。

## 交付 24/24（每人6帧）

顺序：00 calm 平静微笑 → 01 surprised 惊讶捂脸 → 02 joy 开心大笑举臂 → 03 shy 害羞脸红 → 04 pout 生气鼓脸 → 05 wink 眨眼点赞。cohere/ernie/glm/grok 各6。

## 加工校验

- 连通域切分（每表恰6个大连通域，无邻格粘连）、品红抠图 alpha=clip(255-(m-40)*4)、半透明边缘去溢色、只保留本格连通域。
- 512×768 RGBA，人物高中位归一约670px（宽上限500），脚底 bbox 底=764，水平居中，四角 alpha=0，bbox 不贴边。
- 24/24 sha256 全不同，无复制占位；逐格目检表情顺序、形象锁（cohere 樱花宝石发夹+毛领粉衣、ernie 双马尾粉尾+天线球、glm 粉呆毛+Z徽+金袖口、grok 兜帽星空披风+蓝球法杖）均对，无文字/水印/多余人物。

## 残余（交 Dot/Codex 判断）

- grok 头身比略大于 batch8 行走帧（头更大、身更短），法杖球偏大；glm 05 眨眼侧与他人相反（右眼闭、左手点赞），不影响单帧使用，连续播放注意。
- cohere 斗篷内衬青色面积比 batch8 正面帧略大；ernie 天线球略大。其余无明显漂移。真机/游戏内效果未测。

## 文件

- raw/batch15_feedback_<id>.webp 原表4张；transparent/<id>_feedback_NN_<expr>.png 24张；contact_sheet.jpg；BATCH15_MANIFEST.md/.json。

| file | out_bbox | bytes | sha256[:16] |
|---|---|---|---|
| transparent/cohere_feedback_00_calm.png | [90, 91, 422, 764] | 270709 | 0d33ab9ea9a2f05f |
| transparent/cohere_feedback_01_surprised.png | [89, 90, 423, 764] | 275173 | 38ffeec5b3eb55fa |
| transparent/cohere_feedback_02_joy.png | [48, 94, 464, 764] | 287547 | b77fd947317a4932 |
| transparent/cohere_feedback_03_shy.png | [92, 91, 419, 764] | 269189 | a93f54047378996a |
| transparent/cohere_feedback_04_pout.png | [91, 94, 421, 764] | 280329 | 7cd62625c6d648c1 |
| transparent/cohere_feedback_05_wink.png | [92, 94, 420, 764] | 271633 | b18672360f1df5bb |
| transparent/ernie_feedback_00_calm.png | [40, 95, 472, 764] | 306909 | 951b125c07dfd185 |
| transparent/ernie_feedback_01_surprised.png | [41, 95, 471, 764] | 294928 | cd5d85ad92114ebb |
| transparent/ernie_feedback_02_joy.png | [41, 97, 471, 764] | 301246 | 4165b627d0a5f42a |
| transparent/ernie_feedback_03_shy.png | [44, 88, 467, 764] | 310865 | 139e80d7a2c83f78 |
| transparent/ernie_feedback_04_pout.png | [38, 91, 474, 764] | 324124 | 796f7ed1bf4cbfb1 |
| transparent/ernie_feedback_05_wink.png | [39, 89, 472, 764] | 315574 | dc8f01cf9f9989f3 |
| transparent/glm_feedback_00_calm.png | [19, 90, 493, 764] | 374306 | 883a7ee24fe02c73 |
| transparent/glm_feedback_01_surprised.png | [16, 88, 496, 764] | 379656 | 63dacc20425c2835 |
| transparent/glm_feedback_02_joy.png | [16, 91, 496, 764] | 368907 | 530c66a295237c29 |
| transparent/glm_feedback_03_shy.png | [23, 107, 488, 764] | 358246 | e9fc0aa151ec7cd3 |
| transparent/glm_feedback_04_pout.png | [17, 93, 494, 764] | 383813 | 211abee716934ae2 |
| transparent/glm_feedback_05_wink.png | [14, 95, 498, 764] | 379037 | d5dfab99b12a7232 |
| transparent/grok_feedback_00_calm.png | [49, 89, 463, 764] | 353104 | d5e2f30f4bb45677 |
| transparent/grok_feedback_01_surprised.png | [36, 89, 476, 764] | 360982 | ca1866e797fc38be |
| transparent/grok_feedback_02_joy.png | [7, 87, 505, 764] | 390428 | 06eddc341ea411f0 |
| transparent/grok_feedback_03_shy.png | [50, 94, 462, 764] | 360315 | a0ef36ae93aab8ef |
| transparent/grok_feedback_04_pout.png | [40, 95, 472, 764] | 372061 | d31768673ebcc35c |
| transparent/grok_feedback_05_wink.png | [19, 94, 493, 764] | 382550 | af19b4accbaa6f6c |
