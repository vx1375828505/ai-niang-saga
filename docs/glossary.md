# 术语表 glossary v0.1

> 规则：**一个概念一行，五种语言各怎么写，写死。**
> 20 张卡 × 4 技能 × 5 语言 ＝ 400 个词条。没有这张表，同一个梗一定会被写成五种不同译法。
> 标注 ⚠️ 的行＝**不许翻译，必须按语言独立创作**。

## 一、专名层（全语言一致，不译）

| 中文 | en | ja | ko | 备注 |
|---|---|---|---|---|
| Claude | Claude | Claude | Claude | 保留拉丁拼写，不转「克劳德」进 UI |
| DeepSeek | DeepSeek | DeepSeek | DeepSeek | |
| Gemini / Grok / Kimi / GPT | 原样 | 原样 | 原样 | |
| 通义千问 | Qwen | Qwen | Qwen | 界面统一用 Qwen，中文用「千问」 |
| 豆包 | Doubao | Doubao | Doubao | 不意译成 "Bean Bun" |
| token | token | トークン | 토큰 | ja 用片假名，这是行业惯例 |
| API / SDK / GPU | 原样 | 原样 | 原样 | 全语言不译 |

## 二、游戏机制词（要译，但必须统一）

| 中文 | en | ja | ko | 说明 |
|---|---|---|---|---|
| 累计消费 | Total Spend | 累計出費 | 누적 지출 | 全游戏第一关键词，定死不许改 |
| 额度 | Quota | 枠 | 한도 | |
| 训练师 | Trainer | トレーナー | 트레이너 | |
| 封禁 | Banned | アカウント停止 | 계정 정지 | ja 用官方常见说法，不直译 "ban" |
| 混乱 | Confused | 混乱 | 혼란 | |
| 过载 | Overload | オーバーヒート | 과부하 | ja 用"过热"更自然 |
| 捕捉 | Capture | 捕獲 | 포획 | |
| 蒸馏 | Distill | 蒸留 | 증류 | ⚠️ 见第四节 |
| 势力 | Faction | 陣営 | 진영 | |
| 相克 | Type Matchup | 相性 | 상성 | |

## 三、⚠️ 梗层：禁止翻译，每语言独立创作

| 中文梗 | 为什么不能直译 | en 该怎么处理 | ja | ko |
|---|---|---|---|---|
| **蓝色大肥鱼**（DeepSeek） | 英文圈没有这个梗，直译 "Big Fat Blue Fish" 不好笑 | 另起：英文圈的真实梗是 *GPU meltdown* / *the model that crashed Nvidia* / *You're in a queue* → 建议外号 **"Queue Lord"** 或 **"GPU Gremlin"** | 日文圈有「DeepSeek ちゃん」＋排队梗，可另起 | 韩文另起 |
| **克劳德大人**（Claude） | 中文敬称带讽刺，英文 "Lord Claude" 会变成直白而非讽刺 | 建议 **"Claude, Esq."** 或 **"The Aligner"**（讽刺说教） | 「クロード様」天然成立，**可直接用** | 另起 |
| **服务器繁忙，请稍后再试** | 英文有现成 meme，但不是这句话的翻译 | *"Too many requests — please try again later"*（英文用户看到会立刻懂） | 另起 |
| **用户快喂我 PDF** | 中文是投喂梗 | 英文圈对应 *"feed me your PDFs"*，可用，但要确认语气 | 另起 |
| **吃白饭的** | 英文无等价贬义组合 | 意译功能而非字面（*"freeloader"*） | 另起 |
| **连夜发布新版** | 直译失去节奏 | *"shipped a new version overnight"* — 可用 | 另起 |
| **纯属虚构的 AI 拟人恶搞** | 这是签名式免责声明，五语都要有 | *"AI personification parody. Any resemblance to actual vendors is intentional."* | 另起 | 另起 |

## 四、专门说明：「蒸馏」

这个词同时是**技术术语**和**本游戏最大的梗**（捕捉＝蒸馏＝把对手能力变成自己的）。
- 事实层（规则说明）：Distill / 蒸留 / 증류 —— 正常译
- 梗层（卡面 flavor text）：⚠️ 不许用 "distill"，太学术。英文要用行业真实说法：
  *"trained on your outputs"* / *"knowledge distillation, allegedly"*

→ 同一个概念在两层里是**两个不同的词**，这是本项目 i18n 的核心难点，CI 要按 namespace 分开检查。

## 五、待补

- [ ] zh-Hant 单独一列（简繁不是逐字转换，「账号→帳戶」「服务器→伺服器」「数据→資料」必须写死，机器转换会出错）
- [ ] 20 张卡的外号定稿后逐条录入
- [ ] 技能名 80 条（20×4）
