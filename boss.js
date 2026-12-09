/* ==================== 年代 + 大新闻 Boss ====================
   玩家从 2022 年 开始，每打赢 一个 年代 的 Boss，就 进入 下一个 年代：
   地图 会 变样，野外 出现 的 AI 也 跟着 变。
   Boss 战 全部 取材 docs/events-verified.md 里 已核实 的 真实事件。 */

const ERAS = [
  { y: '2022 年', name: 'ChatGPT 元年',      intro: '2022 年 底，一个 聊天框 上线了。外面 只有 一种 AI。' },
  { y: '2023 年', name: '百模大战',          intro: '2023 年，国内外 一口气 冒出 上百个 大模型，广告牌 铺满 了 广场。' },
  { y: '2025 年', name: '开源冲击',          intro: '2025 年 初，开源 丛林 里 有个 便宜 又 能打 的 家伙 火了，机房 开始 排队。' },
  { y: '2026 年', name: '蒸馏追责',          intro: '2026 年，谁 偷学了 谁？硅谷 开始 查账。' },
  { y: '2026 年底', name: '群魔乱舞',       intro: '2026 年 底，大事 一件 接 一件……（新篇章 制作中，交易所 大屏 有 最新 新闻）' },
];

/* 每个 AI 从 哪个 年代 开始 在 野外 出现（按 正式 走红 的 时间 粗分） */
const SINCE = { gpt: 0, claude: 1, doubao: 1, qianwen: 1, kimi: 1, minimax: 1, gemini: 1, grok: 1, glm: 1, deepseek: 2 };

/* 被 Anthropic 点名 指控 "蒸馏" 的 三家（2026-02-24，见 events-verified.md） */
const ACCUSED = ['deepseek', 'kimi', 'minimax'];

/* Boss 表：era = 在 哪个 年代 出现；region + 地图上 的 'X'（或 总部 的 锁门 'B'）是 位置 */
const BOSSES = [
  {
    id: 'launch2022', era: 0, region: 'launch', key: 'gpt', lv: 6, hpMul: 2.2,
    title: '发布会：ChatGPT 上线',
    lines: ['2022 年 11 月 30 日，聚光灯 下，一个 聊天框 上线了。',
            '它 每 回合 都在 涨 用户，越打 越强！'],
    mech: 'viral',
    win: '你 撑过了 上线 第一波 热潮。全世界 都 知道 AI 了——百模大战 要 开始了。',
  },
  {
    id: 'board2023', era: 1, region: 'hq', key: 'gpt', lv: 12, hpMul: 2.5,
    title: '董事会风波',
    lines: ['2023 年 11 月，总部 顶楼 会议室 的 门 开了。',
            '董事会 突然 宣布 罢免 CEO……但 故事 没有 这么 简单。'],
    mech: 'comeback',
    win: '风波 平息，CEO 回到了 位子上。可 远方 的 开源 丛林 里，有 新东西 在 长……',
  },
  {
    id: 'deepseek2025', era: 2, region: 'datacenter', key: 'deepseek', lv: 16, hpMul: 2.6,
    title: '开源冲击',
    lines: ['2025 年 1 月，一个 便宜 又 开源 的 模型 爆火。',
            '那 一天，英伟达 市值 蒸发 约 5890 亿 美元。',
            '它 经常 "服务器繁忙"，但 打中 一下 很疼！'],
    mech: 'busy',
    reward: 100,
    win: '打赢了！算力 价格 被 打下来，账单 退回 $100。可是 硅谷 那边 开始 查 "谁 偷学 了 谁"……',
  },
  {
    id: 'distill2026', era: 3, region: 'valley', key: 'claude', lv: 20, hpMul: 2.8,
    title: '蒸馏追责',
    lines: ['2026 年 2 月，Anthropic 公开 指控：有人 用 约 2.4 万个 账号 "蒸馏" Claude。',
            '队里 有 DeepSeek / Kimi / MiniMax 的，小心 被 重点 追责（伤害 ×1.5，还 可能 被封）！'],
    mech: 'distill',
    win: '追责 风暴 过去了。2026 年 底，更大 的 新闻 正在 路上……',
  },
];

function curEra() { return (typeof FLAGS !== 'undefined' && FLAGS.era) || 0; }
function eraInfo() { return ERAS[Math.min(curEra(), ERAS.length - 1)]; }

/* 当前 年代、这个 区域 有没有 没打过 的 Boss */
function bossHere(region) {
  const beat = (typeof FLAGS !== 'undefined' && FLAGS.beat) || {};
  return BOSSES.find(b => b.era === curEra() && b.region === region && !beat[b.id]) || null;
}
function bossOfEra() {
  const beat = (typeof FLAGS !== 'undefined' && FLAGS.beat) || {};
  return BOSSES.find(b => b.era === curEra() && !beat[b.id]) || null;
}
