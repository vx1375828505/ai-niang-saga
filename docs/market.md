# 安卓版计费与技能 · 2026-12-12

这是单人离线游戏，没有网络推理、实际扣款或多人倍率。数据在 `content/market.json`。卡表的旧 cost 不参与安卓计费。每个角色有独立美元账本，营地、饮料、退款、换人和下一集都不改变它。旧存档只保留原有总账，没有可还原的分角色记录。

## 如何看账单

预演中的箭头左边是输入 token，右边是计费输出 token，含模拟的推理消耗。按（输入量 × 输入单价 + 输出量 × 输出单价）÷ 1,000,000 计算美元。每次技能结算一次，精确到十亿美元分之一。游戏假定未命中缓存，使用标准短上下文价格。项目技能是同一玩家多阶段任务的合计，不能当作一次请求的上下文上限。技能用量、思考档、伤害和角色强弱均为游戏设定。

- GPT 前端开发在 6.3 Astra 标准档用 8,000 输入与 2,000 输出，费用 $0.144。3D 建模模拟生成场景、网格和代码，4,000 万输入、1,000 万输出，费用 $720。
- Claude Fable 5.2 超长项目管理标准档用 4 亿输入和 1 亿输出，费用 $7,200。
- 快速、标准、深度、极限的输出量通常是基准的 0.5、1、2、3 倍。超长项目管理保留至少 5 亿总量。图像按独立接口计价。
- 每集信用额度调整为 $1,200,000。个人累计门槛依次为 $0、$10,000、$100,000，随后每 $100,000 一档，直到 $1,000,000。本次出招按原档计费，达到门槛后下次自动升档。每档替换专属招式，基础招保留。实际型号少于 12 个的产品线会在连续档位复用同一个 API，T 表示游戏档位。
- 单位价格与模型来自 [OpenRouter 模型接口](https://openrouter.ai/api/v1/models) 的公开市场快照。models 每行保存名称、每百万输入和输出价格，顺序为游戏解锁顺序。聚合路由价会变动，与厂商直销、地区、缓存、实时折扣可能不同。部分历史型号仅用于游戏。
- [OpenAI](https://developers.openai.com/api/docs/pricing) 与 [Claude Fable 5.2](https://www.anthropic.com/claude/fable) 的标准价为每百万 $8 / $40。GPT 图像生成用 [GPT-Image-2.5](https://developers.openai.com/api/docs/guides/image-generation) 的文本输入 $5 和图像输出 $30。 [Stable Image Ultra](https://platform.stability.ai/pricing) 按每张 $0.08。
- [豆包 Seed 2.1 Pro](https://www.volcengine.com/product/doubao) 采用人民币 6 / 30，游戏固定按 7 元兑 1 美元。[Cursor 2](https://cursor.com/en-US/blog/composer-2)、[2.5](https://cursor.com/en-US/composer) 使用标准价。[LongCat 2.0](https://openrouter.ai/models)、[2.5](https://dbggr.dev/models/longcat-2-5/) 使用公开参考价。
- 云知声、RWKV、ComfyUI、Ollama、MOSS、Suno、昇腾未匹配到可核实的通用文本 token 价格。自 v0.6.1 起为免费辅助，按队伍等级自动升档。GLM 仅为地图角色，保留型号资料。视频、音乐等招式除专门列出的图像接口外，模拟的是脚本或控制指令文本。
