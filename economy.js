/* ============================================================
   消费 × 版本（剧情版用）
   - 出招按「这只 AI 娘当前版本的 API 价格 × 这招烧掉的 token」记进累计消费
   - 累计消费 = 进度：到老板的「现实身价 ÷ 1000 万」才能进楼挑战；也用来解锁新版本
   - 版本表：每家从最早的公开 API 版本排到 2026 年 12 月最新版；价格 = 美元 / 百万 token（输入 / 输出）
     人民币价按 1 美元 = 7.1 元折算。来源和核对状态见 docs/api-prices.md
   ============================================================ */
'use strict';
const ECON = (() => {
  const SCALE = 1e7;              /* 挑战门槛 = 身价 ÷ 1000 万 */
  const TOK_PER_PW = 4e5;         /* 每 1 点威力烧 40 万 token；辅助招按 300 万 */
  const OUT_SHARE = .75;          /* 一招里输出 token 占 3/4（混合单价 = 输入×1/4 + 输出×3/4） */

  /* 版本线：v = 名字，d = 发布年月，i / o = 输入 / 输出价，art = 这个版本的造型（没写就用原立绘） */
  const L = {
    claude: [
      { v: 'Claude 1', d: '2023-03', i: 8, o: 24 }, { v: 'Claude 2', d: '2023-07', i: 8, o: 24 }, { v: 'Claude 2.1', d: '2023-11', i: 8, o: 24 },
      { v: 'Claude 3 Haiku', d: '2024-03', i: .25, o: 1.25, art: 'claude_maid' }, { v: 'Claude 3 Sonnet', d: '2024-03', i: 3, o: 15, art: 'claude_maid' }, { v: 'Claude 3 Opus', d: '2024-03', i: 15, o: 75, art: 'claude_maid' },
      { v: 'Claude 3.5 Sonnet', d: '2024-06', i: 3, o: 15, art: 'claude_maid' }, { v: 'Claude 3.5 Haiku', d: '2024-10', i: .8, o: 4, art: 'claude_maid' }, { v: 'Claude 3.7 Sonnet', d: '2025-02', i: 3, o: 15, art: 'claude_maid' },
      { v: 'Claude Sonnet 4', d: '2025-05', i: 3, o: 15, art: 'claude_noble' }, { v: 'Claude Opus 4', d: '2025-05', i: 15, o: 75, art: 'claude_noble' }, { v: 'Claude Opus 4.1', d: '2025-08', i: 15, o: 75, art: 'claude_noble' },
      { v: 'Claude Sonnet 4.5', d: '2025-09', i: 3, o: 15, art: 'claude_noble' }, { v: 'Claude Haiku 4.5', d: '2025-10', i: 1, o: 5, art: 'claude_noble' }, { v: 'Claude Opus 4.5', d: '2025-11', i: 5, o: 25, art: 'claude_noble' },
      { v: 'Claude Opus 4.6', d: '2026-02', i: 5, o: 25, art: 'claude_noble' }, { v: 'Claude Sonnet 5', d: '2026-06', i: 2, o: 10, art: 'claude_noble' }, { v: 'Claude Opus 5', d: '2026-07', i: 5, o: 25, art: 'claude_noble' },
      { v: 'Claude Opus 5.5', d: '2026-09', i: 4, o: 20, art: 'claude_noble' }, { v: 'Claude Sonnet 5.5', d: '2026-09', i: 2, o: 10, art: 'claude_noble' }, { v: 'Claude Haiku 5.5', d: '2026-10', i: .1, o: .5, art: 'claude_noble' },
      { v: 'Claude Fable 5.2', d: '2026-11', i: 8, o: 40, art: 'claude_noble' } ],
    gpt: [
      { v: 'GPT-3.5 Turbo', d: '2022-11', i: .5, o: 1.5 }, { v: 'GPT-4', d: '2023-03', i: 30, o: 60 }, { v: 'GPT-4 Turbo', d: '2023-11', i: 10, o: 30 },
      { v: 'GPT-4o', d: '2024-05', i: 2.5, o: 10 }, { v: 'GPT-4o mini', d: '2024-07', i: .15, o: .6 }, { v: 'o1', d: '2024-12', i: 15, o: 60 },
      { v: 'o3-mini', d: '2025-01', i: 1.1, o: 4.4 }, { v: 'GPT-4.5', d: '2025-02', i: 75, o: 150 }, { v: 'GPT-4.1', d: '2025-04', i: 2, o: 8 }, { v: 'o3', d: '2025-04', i: 2, o: 8 },
      { v: 'GPT-5', d: '2025-08', i: 1.25, o: 10 }, { v: 'GPT-5.1', d: '2025-11', i: 1.25, o: 10 }, { v: 'GPT-5.2', d: '2025-12', i: 1.75, o: 14 },
      { v: 'GPT-6 Astra', d: '2026-09', i: 10, o: 50 }, { v: 'GPT-6 Luna', d: '2026-09', i: .1, o: .5 }, { v: 'GPT-6.2 Sol', d: '2026-11', i: 2, o: 10 }, { v: 'GPT-6.2 Astra', d: '2026-11', i: 8, o: 40 } ],
    gemini: [
      { v: 'Gemini 1.0 Pro', d: '2023-12', i: .5, o: 1.5 }, { v: 'Gemini 1.5 Flash', d: '2024-05', i: .075, o: .3 }, { v: 'Gemini 1.5 Pro', d: '2024-05', i: 1.25, o: 5 },
      { v: 'Gemini 2.0 Flash', d: '2025-02', i: .1, o: .4 }, { v: 'Gemini 2.5 Flash', d: '2025-06', i: .3, o: 2.5 }, { v: 'Gemini 2.5 Pro', d: '2025-06', i: 1.25, o: 10 },
      { v: 'Gemini 3 Pro', d: '2025-11', i: 2, o: 12 }, { v: 'Gemini 3 Flash', d: '2025-12', i: .5, o: 3 }, { v: 'Gemini 3.1 Flash-Lite', d: '2026-03', i: .25, o: 1.5 },
      { v: 'Gemini 3.8 Flash', d: '2026-10', i: .75, o: 3.75 }, { v: 'Gemini 4 Hydrogen', d: '2026-11', i: 1.5, o: 7.5 }, { v: 'Gemini 4 Neon', d: '2026-11', i: 3, o: 15 }, { v: 'Gemini 4 Carbon', d: '2026-11', i: 4, o: 20 } ],
    deepseek: [
      { v: 'DeepSeek V2', d: '2024-05', i: .14, o: .28 }, { v: 'DeepSeek V2.5', d: '2024-09', i: .14, o: .28 }, { v: 'DeepSeek V3', d: '2024-12', i: .27, o: 1.1 },
      { v: 'DeepSeek R1', d: '2025-01', i: .55, o: 2.19 }, { v: 'DeepSeek V3.1', d: '2025-08', i: .56, o: 1.68 }, { v: 'DeepSeek V3.2', d: '2025-12', i: .28, o: .42 },
      { v: 'DeepSeek V4.1 Flash', d: '2026-08', i: .3, o: 1.2 }, { v: 'DeepSeek V4 Pro', d: '2026-08', i: 1.32, o: 3.96 } ],
    kimi: [
      { v: 'moonshot-v1-8k', d: '2023-11', i: 1.69, o: 1.69 }, { v: 'moonshot-v1-128k', d: '2023-11', i: 8.45, o: 8.45 },
      { v: 'Kimi K2', d: '2025-07', i: .6, o: 2.5 }, { v: 'Kimi K2 Thinking', d: '2025-11', i: .6, o: 2.5 }, { v: 'Kimi K3', d: '2026-09', i: 2.82, o: 14.08 } ],
    qianwen: [
      { v: 'Qwen-Turbo', d: '2023-09', i: .05, o: .2 }, { v: 'Qwen-Plus', d: '2023-09', i: .4, o: 1.2 }, { v: 'Qwen-Max', d: '2024-09', i: 2.8, o: 8.45 },
      { v: 'Qwen2.5-Max', d: '2025-01', i: 1.6, o: 6.4 }, { v: 'Qwen3-Max', d: '2025-09', i: 1.2, o: 6 }, { v: 'Qwen3.8-Max', d: '2026-08', i: 1.69, o: 5.07 }, { v: 'Qwen4-Max', d: '2026-11', i: 1.5, o: 4.5 } ],
    doubao: [
      { v: 'Doubao Pro', d: '2024-05', i: .11, o: .28 }, { v: 'Doubao 1.5 Pro', d: '2025-01', i: .11, o: .28 }, { v: 'Doubao Seed 1.6', d: '2025-06', i: .11, o: 1.13 },
      { v: 'Doubao Seed 2.1 Turbo', d: '2026-10', i: .42, o: 2.11 }, { v: 'Doubao Seed 2.1 Pro', d: '2026-10', i: .85, o: 4.23 } ],
    grok: [
      { v: 'Grok Beta', d: '2024-11', i: 5, o: 15 }, { v: 'Grok 2', d: '2024-12', i: 2, o: 10 }, { v: 'Grok 3 mini', d: '2025-04', i: .3, o: .5 }, { v: 'Grok 3', d: '2025-04', i: 3, o: 15 },
      { v: 'Grok 4', d: '2025-07', i: 3, o: 15 }, { v: 'Grok 4 Fast', d: '2025-09', i: .2, o: .5 }, { v: 'Grok 4.3', d: '2026-06', i: 1.25, o: 2.5 }, { v: 'Grok 4.7', d: '2026-11', i: 2, o: 6 } ],
    minimax: [
      { v: 'abab6.5s', d: '2024-04', i: .14, o: .14 }, { v: 'abab6.5', d: '2024-04', i: 4.23, o: 4.23 }, { v: 'MiniMax-Text-01', d: '2025-01', i: .2, o: 1.1 },
      { v: 'MiniMax M1', d: '2025-06', i: .4, o: 2.2 }, { v: 'MiniMax M2', d: '2025-10', i: .3, o: 1.2 }, { v: 'MiniMax M3', d: '2026-06', i: .3, o: 1.2 } ],
    glm: [
      { v: 'ChatGLM-Turbo', d: '2023-06', i: .7, o: .7 }, { v: 'GLM-4', d: '2024-01', i: 14.08, o: 14.08 }, { v: 'GLM-4-Air', d: '2024-06', i: .14, o: .14 },
      { v: 'GLM-4-Plus', d: '2024-08', i: 7.04, o: 7.04 }, { v: 'GLM-4.5', d: '2025-07', i: .6, o: 2.2 }, { v: 'GLM-4.6', d: '2025-09', i: .6, o: 2.2 },
      { v: 'GLM-4.7', d: '2025-12', i: .6, o: 2.2 }, { v: 'GLM-5', d: '2026-02', i: 1, o: 3.2 } ],
  };
  L.qwen = L.qianwen; L.wolf = L.glm;   /* 游戏里的 GLM 是「Z 字眼罩」那张卡（id = wolf），素材包确认这个形象就是 Z.ai / GLM */

  /* 各版本造型（她给的「AI 娘形象对照图」素材包，2026-12-11）：
     早期版本 = Q 版（原立绘）；2025 年起 = 成年全身立绘（_v2）；
     GPT-6 照她给的视频「思考强度有了形象」：Luna = Q 版，Sol = 成年，Astra = 终极形态（_v3，展翅浮空） */
  const LOOK = {
    gpt: e => /Astra/.test(e.v) ? 'gpt_v3' : /Luna/.test(e.v) ? 'gpt' : e.d >= '2024-05' ? 'gpt_v2' : null,
    gemini: e => /Gemini 4|3\.8/.test(e.v) ? 'gemini_v3' : e.d >= '2025-01' ? 'gemini_v2' : null,
    deepseek: e => /V4/.test(e.v) ? 'deepseek_v3' : e.d >= '2025-01' ? 'deepseek_v2' : null,
    kimi: e => e.d >= '2025-01' ? 'kimi_v2' : null,
    qianwen: e => e.d >= '2025-01' ? 'qianwen_v2' : null,
    doubao: e => e.d >= '2025-06' ? 'doubao_v2' : null,
    grok: e => e.d >= '2025-01' ? 'grok_v2' : null,
    glm: e => e.d >= '2025-01' ? 'glm_v2' : null,
  };
  Object.keys(LOOK).forEach(k => L[k].forEach(e => { if (!e.art) { const a = LOOK[k](e); if (a) e.art = a; } }));

  /* 版本解锁额度：按发布时间（越新越贵）。和老板门槛放在同一把尺子上 */
  function unlockAt(e) {
    const y = +e.d.slice(0, 4), m = +e.d.slice(5, 7), t = y + (m - 1) / 12;
    if (t < 2024) return 0; if (t < 2024.5) return 300; if (t < 2025) return 800; if (t < 2025.5) return 2000;
    if (t < 2026) return 5000; if (t < 2026.5) return 12000; if (t < 2026.75) return 25000; return 40000;
  }
  /* 老板身价（美元，2026 年 12 月前后公开报道，见 docs/规划-2026-12-11.md）。Claude 那场按 Anthropic CEO 阿莫迪算 */
  const WORTH = {
    board2023: { who: '奥特曼', usd: 4e9 },
    deepseek2025: { who: '梁文锋', usd: 55e9 },
    distill2026: { who: '阿莫迪（Anthropic）', usd: 15.5e9 },
    musk2026: { who: '马斯克', usd: 890e9 },
    jensen2026: { who: '黄仁勋', usd: 133e9 },
  };

  const story = () => !!window.STORY && typeof FLAGS !== 'undefined';
  const spend = () => (typeof FLAGS !== 'undefined' && FLAGS.spend) || 0;
  function add(n) { if (!story() || !n) return; FLAGS.spend = Math.max(0, Math.round((spend() + n) * 100) / 100); if (typeof saveFlags === 'function') saveFlags(); }
  const line = key => L[key] || null;
  const verIdx = key => { const l = line(key); if (!l) return -1; const v = (FLAGS.ver || {})[key]; return v == null ? 0 : Math.min(v, l.length - 1); };
  const ver = key => { const l = line(key); return l ? l[verIdx(key)] : null; };
  const blend = e => e.i * (1 - OUT_SHARE) + e.o * OUT_SHARE;
  /* 一招：烧多少 token、花多少钱（按出招者当前版本） */
  /* 思考强度（对战里切换）：越高 伤害 越大、烧的 token 越多；Max 有 概率 想太久 超时
     计费 照 真实 API：回答 本身 按 混合价，额外 的「思考 token」按 这个 版本 的 输出价 算（推理 token 各家 都 按 输出 计费）
     ans = 回答 token 倍数，th = 思考 token 是 回答 的 几倍。所有 AI 娘 同一 规则，越 贵 的 模型 开 高 思考 越 烧钱 */
  const THINK = [
    { n: '低', dmg: .75, ans: .5, th: 0 }, { n: '中', dmg: 1, ans: 1, th: 0 }, { n: '高', dmg: 1.3, ans: 1, th: 2 }, { n: 'Max', dmg: 1.7, ans: 1, th: 6, timeout: .12 } ];
  /* 版本 决定 最高 能开 到 几档：2024-09 以前 没有 推理 模式 → 中；2026 年 以前 → 高；2026 年 起 → Max */
  const thinkCap = e => !e ? 1 : e.d < '2024-09' ? 1 : e.d < '2026-01' ? 2 : 3;
  /* 形态（从 傻乎乎 的 Q 版 到 终极）：本体 立绘 + 版本线 里 出现过 的 造型，按 出现 顺序 */
  function forms(m) { const f = [m.baseArt || m.art]; const l = line(m.key); if (l) l.forEach(e => { if (e.art && !f.includes(e.art)) f.push(e.art); }); return f; }
  /* 思考 强度 → 这一档 的 造型：低 = 变回 Q 版，中 = 当前 版本，高 = 往上 一档，Max = 最高 形态 */
  function thinkArt(m, t) {
    const f = forms(m); let i = f.indexOf(m.art); if (i < 0) i = 0;
    return t <= 0 ? f[0] : t === 1 ? f[i] : t === 2 ? f[Math.min(i + 1, f.length - 1)] : f[f.length - 1];
  }
  function cost(m, sk, t) {
    const e = m && m.verE; if (!e) return { tok: 0, usd: 0 };
    const T = THINK[t == null ? 1 : t], base = (sk.pw ? sk.pw * TOK_PER_PW : 3e6) * T.ans, th = base * T.th;
    const usd = base / 1e6 * blend(e) + th / 1e6 * e.o;
    return { tok: base + th, think: th, usd: Math.max(.01, Math.round(usd * 100) / 100) };
  }
  const tokTxt = t => t >= 1e8 ? (t / 1e8).toFixed(1).replace(/\.0$/, '') + ' 亿' : Math.round(t / 1e4) + ' 万';
  const usdTxt = n => '$' + (n >= 1000 ? Math.round(n).toLocaleString('en-US') : n >= 100 ? Math.round(n) : n.toFixed(2).replace(/\.00$/, ''));
  const bigTxt = n => n >= 1e12 ? (n / 1e12).toFixed(2) + ' 万亿' : n >= 1e8 ? Math.round(n / 1e8).toLocaleString('en-US') + ' 亿' : Math.round(n / 1e4) + ' 万';
  /* 给队伍里的 AI 娘穿上当前版本：名字后缀、造型、数值（越新越强，最新版 +60%） */
  function dress(m) {
    const l = line(m.key); if (!l) return m;
    const i = verIdx(m.key), e = l[i]; const k = 1 + .6 * i / Math.max(1, l.length - 1);
    m.baseArt = m.art; m.verE = e; m.verI = i; m.verName = e.v; if (e.art) m.art = e.art;
    m.hpMax = Math.round(m.hpMax * k); m.hp = Math.min(m.hpMax, Math.round(m.hp * k)); m.atk = Math.round(m.atk * k); m.df = Math.round(m.df * k);
    m.skills.forEach(s => { s.cost = 0; });
    return m;
  }
  function gate(id) { const w = WORTH[id]; return w ? { who: w.who, usd: w.usd, need: Math.round(w.usd / SCALE) } : null; }
  function setVer(key, i) { FLAGS.ver = FLAGS.ver || {}; FLAGS.ver[key] = i; if (typeof saveFlags === 'function') saveFlags(); }
  return { THINK, thinkCap, thinkArt, forms, L, line, ver, verIdx, setVer, unlockAt, cost, add, spend, dress, gate, WORTH, SCALE, tokTxt, usdTxt, bigTxt, blend, story };
})();
