# 像素版 AI 拟人形象调研（研究进行中）

任务：只找像素画（pixel art）版本的 AI 大模型拟人形象；附像素角色规格调研与免费素材包清单。


> 方向修正（委托方指令）：社区中"纯像素版 AI 拟人"极少，改为以 **Q版／chibi／デフォルメ** 为主调研对象——Q 版是社区对"哪些特征承重"的实践答案，我们的流水线是「Q版 → 量化降采样 → 像素」。像素规格调研保留，"同一角色多分辨率对照"降级。

## 一、找到的 Q 版 / 像素版 AI 拟人形象清单（边查边补）

### 1. Grok娘 · 像素画（真·像素版，重要样本）★
- 出处：萌娘百科 Grok娘 条目首图，文件名「Grok像素画.webp」
- URL：https://zh.moegirl.org.cn/Grok娘 （原图 https://storage.moegirl.org.cn/moegirl/commons/f/f9/Grok%E5%83%8F%E7%B4%A0%E7%94%BB.webp ，1000×1000 展示尺寸）
- 形式：chibi 二头身全身像，像素网格清晰，**估计逻辑网格约 60×70 格**（按 1000px 展示宽 ÷ 颗粒 ~14px 推算），处于"48×48 不足、64×64 起"区间
- 色板：约 12–16 色（金发 3 阶 + 肤色 2 阶 + 黑衣 3 阶 + 金饰 2 阶 + 蓝眼 + 红内衬 + 白描边 + 米黄底）
- 描边：**白色 1px 外描边**（贴纸式），非深色描边
- 保留的承重特征：金色双马尾（超大块剪影）、头顶黑色尖角状发饰（Grok 的"角"，对应 xAI 标志意象）、黑金配色服装、白描边轮廓
- 可疑点：边缘有轻微不齐整，不排除 AI 生成伪像素图（杂散像素），做规格参照仍成立
- 许可证：萌百页面未标注作者与许可，**按粉丝二创对待，不可直接商用**，仅作特征参照

### 2. ChatGPT娘 · Q版龙娘（ジンさん）★
- 出处：萌娘百科 ChatGPT娘 条目头图，文件名「Jinsan_GPT.png」，画师 ジンさん
- URL：https://zh.moegirl.org.cn/ChatGPT娘 （原图 https://storage.moegirl.org.cn/moegirl/commons/e/e7/Jinsan_GPT.png ，1200×1600）
- 形式：**标准 Q 版（约 2.5 头身）赛璐璐线稿风**，非像素画，但这是委托方提到的「Q版ChatGPT龙娘」
- 保留的承重特征（相对高清龙娘立绘）：
  1. 淡紫长发 + 龙角（白色小翼状角）+ 龙尾 + 蝙蝠翼（三件套标志物全保留）
  2. 头发上别 **OpenAI 六瓣花 logo 发饰**——角色识别的第一承重件
  3. 白色旗袍式连衣裙 + 腰间挂坠流苏（服装主块=白+淡紫两色）
  4. 尖耳
- 被砍掉的：渐变、布料褶皱、高光层次、背景——证实"Q 版先砍渲染细节、保标志物"的假设
- 许可证：萌百未标注，粉丝二创，仅作参照

- 高清对照：同条目另一张「ChatGPT娘（龙娘）.jpg」（2286×4096，约 7 头身，疑似 AI 生成高清立绘）：全白配色、白色大弯羊角、龙翼、鳞尾、白旗袍、多处 OpenAI 花纹
- **同一角色 Q版 vs 高清 的特征保留对照**（这是最关键的判断材料）：
  | 特征 | 高清版 | Q版（ジンさん） | 判定 |
  |---|---|---|---|
  | 淡紫发色 | 白紫渐变 | 平涂淡紫 | 保留（主色块） |
  | OpenAI 花形发饰 | 头侧+裙摆多处 | 头侧 1 处，放大 | **保留并放大（第一承重件）** |
  | 龙角 | 大弯羊角 | 缩为翼状小耳角 | 改形但保留"头上有角"轮廓 |
  | 蝙蝠翼/龙尾 | 有 | 有 | 保留（剪影承重） |
  | 旗袍剪影+腰饰流苏 | 有 | 有，简化成 2-3 个块 | 保留主块，砍细节 |
  | 布褶/高光/渐变 | 大量 | 全砍 | 非承重 |

### 3. DeepSeek娘 · 官方社区主流设定图（高清，非Q版，作对照用）
- 出处：萌娘百科 DeepSeek娘 条目「DeepSeek娘设定图.jpg」，画师 Pixiv@康壳火火火（UID56521010）
- URL：https://zh.moegirl.org.cn/DeepSeek娘
- 特征：约 7 头身高清；白发+深蓝挑染短发、蓝鲸发饰、蓝眼、白外套+鲸尾披风、黑短裤、deepseek 挂绳工牌
- 若降 Q 版，承重特征应为：①白发蓝挑染的短发色块 ②鲸鱼元素（发饰或披风剪影）③蓝白黑三色主块 ④工牌。萌百该条目还有「女仆装鲸鱼娘.png」「DeepSeek摇晃尾巴.gif」等，社区共识=鲸鱼>短发是第一识别物

## 三、免费可商用像素/Q版女性角色素材包（已核实许可证）

| 素材 | 出处 | 规格 | 许可证（原文/核实摘录） | 改造适配度 |
|---|---|---|---|---|
| chibi girl(animated) | opengameart.org/content/chibi-girlanimated（作者 ruberboy） | chibi 动画帧 | CC0（页面许可区 4 处 CC0 标记） | 高：Q版少女现成，可改色改发 |
| Anime Girl (Michona) | opengameart.org/content/anime-girl（作者 hordana） | 像素角色 | CC0（页面含 CC0 + Attribution 字样，下载包内以 LICENSE 为准） | 中：战士系少女 |
| [1/5] Pixel Art - Magic girl - Idle, Walk | opengameart.org/content/15-pixel-art-magic-girl-idle-walk（作者 catonkeyboard） | **64×64 原始尺寸**（页面原文："The original size is 64x64."） | CC-BY 4.0（须署名） | 高：64px 魔法少女 idle/walk，正好验证我们的目标规格 |
| Tiny 16: Expanded Character Sprites | opengameart.org/content/tiny-16-expanded-character-sprites（作者 withthelove） | 16×16 基准，配饰/发型分件 | CC-BY 3.0 / OGA-BY 3.0（须署名） | 高：分件换装结构，适合做"职业+标志物"体系 |
| Sara - Steps in the Right Direction | opengameart.org/content/sara-steps-in-the-right-direction（作者 Redshrike，LPC 项目角色） | LPC 标准 64×64（每帧 32×64 视口，可换装换发） | CC-BY-SA 3.0 / GPL（页面许可区核实） | 高：最完整的换装/换发色系统，但 SA 传染需注意 |
| Kenney 全站素材 | kenney.nl/assets | 各类（含像素角色、UI） | 官方原文（kenney.nl/support）：“…are public domain licensed (CC0). You're free to use them, even in commercial projects.” | 中：Kenney 角色偏中性，主要用于 UI/图标/背景 |

未找到项：
- itch.io 上的「AI 大模型拟人 pixel/gijinka 素材包」：未找到（itch.io 从沙盒与浏览器均无法稳定访问；Bing 站内索引也未检索到）
- Spriters Resource 上 AI 拟人题材：未找到（站点拒绝沙盒访问 403，无法核实）
