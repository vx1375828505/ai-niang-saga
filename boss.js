/* ==================== 年代 + 大新闻 Boss ====================
   玩家从 2022 年 开始，每打赢 一个 年代 的 Boss，就 进入 下一个 年代：
   地图 会 变样，野外 出现 的 AI 也 跟着 变。
   Boss 战 全部 取材 docs/events-verified.md 里 已核实 的 真实事件。 */

const ERAS = [
  { y: '2022 年', name: 'ChatGPT 元年',      intro: '2022 年 底，一个 聊天框 上线了。外面 只有 一种 AI。' },
  { y: '2023 年', name: '百模大战',          intro: '2023 年，国内外 一口气 冒出 上百个 大模型，广告牌 铺满 了 广场。' },
  { y: '2025 年', name: '开源冲击',          intro: '2025 年 初，开源 丛林 里 有个 便宜 又 能打 的 家伙 火了，机房 开始 排队。' },
  { y: '2026 年', name: '蒸馏追责',          intro: '2026 年，谁 偷学了 谁？硅谷 开始 查账。' },
  { y: '2026 年中', name: '世纪官司',       intro: '2026 年 春，马斯克 起诉 OpenAI 的 案子 开庭 了。去 总部 顶楼 看看。' },
  { y: '2026 年底', name: '皮衣风暴',       intro: '2026 年 11 月，算力 交易所 炸了：英伟达 的 CEO 突然 辞任……' },
];

/* 每个 AI 从 哪个 年代 开始 在 野外 出现（按 正式 走红 的 时间 粗分） */
const SINCE = { gpt: 0, claude: 1, doubao: 1, qianwen: 1, kimi: 1, minimax: 1, gemini: 1, grok: 1, glm: 1, deepseek: 2 };

/* 被 Anthropic 点名 指控 "蒸馏" 的 三家（2026-02-24，见 events-verified.md） */
const ACCUSED = ['deepseek', 'kimi', 'minimax'];

/* ==================== 真人 Boss（只在 大新闻 Boss 战 出场，野外 不会 遇到） ====================
   形象：tools/make_people.py 用代码画的 Q 版像素小人，只取 公开 场合 的 标志性 穿着。
   台词 只写 公开 的 事情 本身（见 docs/events-verified.md），不写 个人 私事。
   ship = 发行版（?ship=1）用 的 架空 名。 */
const BOSS_CAST = {
  jensen: { name: '黄仁勋', ship: '皮衣教主', ref: '黄仁勋', art: 'jensen', type: '代码', sex: '♂',
    base: { hp: 1000, atk: 160, df: 120, spd: 50 },
    skills: [
      { n: '皮衣护体',   pw: 0,  cost: 0, pp: 99, acc: 1,   eff: 'acc',   line: '黄仁勋 拉紧了 黑皮夹克，闪闪 发亮' },
      { n: '显卡涨价',   pw: 70, cost: 0, pp: 99, acc: 1,   eff: 'defDn', line: '新一代 显卡 又 涨价 了' },
      { n: '主题演讲',   pw: 50, cost: 0, pp: 99, acc: 1,   eff: 'conf',  line: '黄仁勋 讲了 两个 小时，你 听晕了' },
      { n: '算力碾压',   pw: 90, cost: 0, pp: 99, acc: 0.9, eff: null,    line: '一整柜 GPU 压了 过来' } ] },
  altman: { name: '奥特曼', ship: '回归CEO', ref: '奥特曼', art: 'altman', type: '多模态', sex: '♂',
    base: { hp: 900, atk: 150, df: 110, spd: 60 },
    skills: [
      { n: '发布新模型', pw: 70, cost: 0, pp: 99, acc: 1,   eff: null,    line: '奥特曼：下周 发布，敬请 期待' },
      { n: '融资千亿',   pw: 0,  cost: 0, pp: 99, acc: 1,   eff: 'acc',   line: '又 一轮 融资 到账 了' },
      { n: '画大饼',     pw: 40, cost: 0, pp: 99, acc: 1,   eff: 'conf',  line: '奥特曼 说 AGI 就在 眼前' },
      { n: '员工联名信', pw: 82, cost: 0, pp: 99, acc: 0.9, eff: null,    line: '几百名 员工 签名 要 他 回来' } ] },
  musk:   { name: '马斯克', ship: '火箭老板', ref: '马斯克', art: 'musk', type: '搜索', sex: '♂',
    base: { hp: 900, atk: 155, df: 100, spd: 80 },
    skills: [
      { n: '深夜发推',   pw: 50, cost: 0, pp: 99, acc: 1,   eff: 'conf',  line: '马斯克 凌晨 三点 连发 二十条 推文' },
      { n: '一纸诉状',   pw: 72, cost: 0, pp: 99, acc: 1,   eff: 'defDn', line: '马斯克 的 律师 递上了 起诉书' },
      { n: 'Grok上线',   pw: 0,  cost: 0, pp: 99, acc: 1,   eff: 'acc',   line: '马斯克 把 Grok 放了 出来' },
      { n: '火箭升空',   pw: 88, cost: 0, pp: 99, acc: 0.9, eff: null,    line: '一枚 火箭 从 背后 升空' } ] },
  liang:  { name: '梁文锋', ship: '量化眼镜', ref: '梁文锋', art: 'liang', type: '代码', sex: '♂',
    base: { hp: 420, atk: 140, df: 90, spd: 70 },
    skills: [
      { n: '权重开源',   pw: 72, cost: 0, pp: 99, acc: 1,   eff: null,    line: '梁文锋 把 模型 权重 全部 开源 了' },
      { n: '价格屠夫',   pw: 60, cost: 0, pp: 99, acc: 1,   eff: 'defDn', line: 'API 价格 打到了 一折' },
      { n: '低调回血',   pw: 0,  cost: 0, pp: 99, acc: 1,   eff: 'heal',  line: '梁文锋 不接受 采访，安静 地 回血' },
      { n: '服务器繁忙', pw: 0,  cost: 0, pp: 99, acc: 0.5, eff: 'miss',  line: 'DeepSeek：服务器繁忙，请稍后再试' } ] },
};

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
    id: 'board2023', era: 1, region: 'hq', key: 'altman', lv: 12, hpMul: 2.5,
    title: '董事会风波',
    lines: ['2023 年 11 月，总部 顶楼 会议室 的 门 开了。',
            '董事会 突然 宣布 罢免 CEO 奥特曼……但 故事 没有 这么 简单。'],
    mech: 'comeback',
    leave: '奥特曼 被 董事会 罢免了！他 离开了 会议室……',
    back: '……5 天后，他 又 回来了，满血！',
    win: '风波 平息，CEO 回到了 位子上。可 远方 的 开源 丛林 里，有 新东西 在 长……',
  },
  {
    id: 'deepseek2025', era: 2, region: 'datacenter', key: 'liang', lv: 16, hpMul: 2.6,
    title: '开源冲击',
    lines: ['2025 年 1 月，一个 便宜 又 开源 的 模型 爆火。',
            'DeepSeek 创始人 梁文锋 带着 R1 来了。那 一天，英伟达 市值 蒸发 约 5890 亿 美元。',
            '他 的 服务器 经常 "繁忙"，但 打中 一下 很疼！'],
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
    win: '追责 风暴 过去了。可 总部 那边，一场 世纪 官司 要 开庭 了……',
  },
  {
    id: 'musk2026', era: 4, region: 'hq', key: 'musk', lv: 22, hpMul: 2.6,
    title: '马斯克诉 OpenAI',
    lines: ['2026 年 春，马斯克 起诉 OpenAI 的 案子 在 加州 开庭。',
            '时间 每过 一回合，诉讼时效 就 流逝 一点，他 的 攻击 会 越来越 弱！'],
    mech: 'statute',
    win: '2026 年 5 月 18 日，陪审团 认定：起诉 太晚，超过了 诉讼时效。OpenAI 赢了 这场 官司。',
  },
  {
    id: 'jensen2026', era: 5, region: 'exchange', key: 'jensen', lv: 24, hpMul: 2.8,
    title: '11 天闪电复职',
    lines: ['2026 年 11 月 12 日，黄仁勋 宣布 辞任 英伟达 CEO，算力 交易所 一片 混乱。',
            '打倒 他 一次 还 不算 完——他 可能 会 回来！'],
    mech: 'comeback',
    leave: '黄仁勋 辞任了 CEO，离开了 交易所……',
    back: '……11 天后，董事会 一致 投票 把 他 请了 回来，满血！',
    win: '皮衣 风暴 平息 了。2026 年 底 的 故事，未完待续……',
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
