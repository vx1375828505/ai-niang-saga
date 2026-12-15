# 背包、道具、商店和两套金额（系统规则）

老板 2026-12-15 定的规则，代码在 `core/src/main/kotlin/com/aitrainer/game/world/`（`Items.kt`、`Economy.kt`、`WorldState.kt`）。
界面（背包、商店、面板、战斗里用道具的按钮）归反重力，这里只写规则和接口。数值等老板确认。

## 1. 两套金额（老板原话「两套体系」「没有钱包余额这个，累计消费金额就是基本货币」）

| | 是什么 | 怎么涨 | 会不会减 | 用来做什么 |
|---|---|---|---|---|
| ① AI 娘个人累计消费 | 每位 AI 娘自己的数 | 只有她**在场出战、出招**才累计（`Market.charge`） | 永远不减 | 到门槛直接升版本 / 解锁形态（`Market.tier`），不要材料 |
| ② 玩家累计消费总金额 | 所有 AI 娘个人消费之和（`Market.total()`） | 跟着①涨 | 买东西、买门票时扣 | 唯一的货币：商店、AI 老板门票 |

- 扣钱只记在 `WorldState.paidNano`，**不碰任何 AI 娘的个人记录**，已解锁的版本永远不掉。
- 界面上的「玩家总金额」显示可用余额 `Economy.balance(market, world)` = 总金额 − 已花。
- 野怪、副本只掉道具，不加总金额（要不要加，老板还没定）。
- 市值觉醒后打败老板得到的「玩家资产」（公司市值）**只显示、不能花**，见 BOSS_TABLE.md。

## 2. 真实量级（老板：「真实数字，没有挑战难度谁玩」）

内部金额仍是 `Market` 的纳美元 `Long`，显示时一律乘 `Economy.SCALE = 2,500,000`：

| 内部（游戏美元） | 显示（真实美元） |
|---|---|
| $1 | $250 万 |
| 版本门槛 $10k | $250 亿 |
| 账单上限 $1.2M | $3 万亿 |
| 马斯克门票 $36.65 万 | $9163 亿（他本人身价） |

接口：
- `Economy.toNano(realUsd)` / `Economy.realUsd(nano)`：真实美元 ↔ 内部纳美元（1 真实美元 = 400 纳游戏美元，Long 最大能表示约 2.3 京真实美元，不会溢出）
- `Economy.fmtReal(nano)` → `$916.3B`（英文）；`Economy.fmtRealZh(nano)` → `$9163 亿`（中文）
- `Economy.fmtUsd(usd)` / `fmtUsdZh(usd)`：已经是真实美元时用

**所有**显示金额的地方（HUD 账单、AI 娘面板、玩家总金额、门票、商店价格、账单上限结局）都要换成真实量级。

## 3. 道具（数据驱动，`Items.DEFS`）

| id | 名字 | 效果 | 叠加上限 | 每场限用 | 来源 |
|---|---|---|---|---|---|
| `drink` | 能量饮料 | 回 40% 体力 | 99 | 不限 | 开局 3 罐、野怪 / 精英怪、副本和 Boss 奖励、商店 |
| `revive` | 复活卡 | 倒下的 AI 娘复活，回 50% 体力 | 99 | **不限**（老板原话「没有使用上线」） | 野怪 / 精英怪、副本、AI 老板奖励、商店 |

以后老板说新的特殊道具，往 `Items.DEFS` 加一行、`Loot.TABLE` 加掉落、`Economy.SHOP` 加价格即可，存档不用改。

## 4. 掉落（`Loot.TABLE`）

| 来源 | 能量饮料 | 复活卡 |
|---|---|---|
| 野怪 `WILD` | 30% 1 罐 | 4% |
| 精英怪 `ELITE` | 70% 1–2 罐 | 25% |
| 副本首胜 `DUNGEON_FIRST` | 2 罐 | 1 张 |
| 副本重刷 `DUNGEON_REPLAY` | 1 罐 | 35% |
| AI 老板首胜 `BOSS_FIRST` | 3 罐 | 2 张 |
| AI 老板重打 `BOSS_REPLAY` | 1 罐 | 60% |

副本收服 AI 娘以后还能一直刷（老板：能继续刷特殊道具）。`Loot.roll(source, random)` 出掉落，`bag.addAll(drops)` 放进背包（满了的部分返回）。

## 5. 商店（`Economy.SHOP`，价格是内部游戏美元）

| 道具 | 内部价 | 显示价 |
|---|---|---|
| 能量饮料 | $50 | $1.25 亿 |
| 复活卡 | $2,000 | $50 亿 |

`Economy.buy(itemId, n, market.total(), world)` → `Buy(world, bought, costNano, fail)`；失败原因 `NOT_SOLD / BAD_COUNT / NO_MONEY / BAG_FULL`。背包放不下时只买放得下的。

## 6. AI 娘个人面板（老板：「每个 ai 娘要单独有一个记录数值面板」）

`Economy.panel(market, id, world)` → `Panel(id, spentNano, version, nextGateUsd, gapNano, record)`：
- `spentNano` 她自己的累计消费（显示用 `fmtRealZh`）
- `version` 当前版本档；`nextGateUsd` 下一档门槛（内部游戏美元，`null` = 已满）；`gapNano` 还差多少
- `record` = `Record(battles, wins, losses, damage, kos)`：每场打完调 `world.recordFight(fielded, won, damage, kos)` 记一笔，只记上过场的

## 7. 战斗里用道具

- `BattleItems.targets(itemId, party, active)`：能对谁用（饮料：活着且没满血；复活卡：倒下的）
- `BattleItems.use(itemId, party, target, bag, used)` → `Result(party, bag, used, healed, fail)`；用完一样要 `engine.settleReply(state)` 让老板出手（用道具占一回合）
- 只有**出战 AI 娘全部阵亡**才算输；玩家本人不上场、没有血条

## 8. 存档

`WorldState.encode()` 新增键：`|cb=`（打败过的老板）`|bl=`（连输层数）`|bag=`（背包）`|paid=`（已花）`|pass=`（老存档一次免票）`|cap=`（记进资产的老板）`|rec=`（AI 娘战斗记录）。
v1.5.0 老存档：没有 `bag` 时用老的能量饮料数补（`WorldState.decode(..., legacyDrinks)`）；没有 `paid` = 0；迁移时正站在门口的主线 Boss 免票一次（`passes`）。
