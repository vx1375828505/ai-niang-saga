/* ============================================================
   剧情大地图（2026-12-10 起，替换 map.js 的像素格子地图）
   - 一张连续的 2D 俯视大地图，上下左右自由走（不是一格一格）
   - 顶部显示当前「主线任务」，目标地点发光；走到那里就触发剧情 / 剧情战 / 大新闻 Boss
   - 主线按真实市场时间线推进（事件出处见 docs/events-verified.md）；没有草丛随机遇敌
   - 伙伴靠剧情加入，不再野外捕捉
   素材：art/world/（Kenney Racing Pack，CC0）；角色立绘 art/hd/；其余用代码画
   ============================================================ */
'use strict';
window.STORY = true;   /* 剧情版：game.js 据此换数值公式、关掉野外捕捉 */

/* ---------- 和旧代码兼容的全局 ---------- */
const MAP = { region: 'plaza', px: 1, py: 1, moving: false, lastEnc: 0 };
const FLAGS = (() => { try { return JSON.parse(localStorage.getItem('ait_flags') || '{}'); } catch (e) { return {}; } })();
function saveFlags() { try { localStorage.setItem('ait_flags', JSON.stringify(FLAGS)); } catch (e) {} }
const REGIONS = {
  plaza: { name: '流量广场', hint: '广场 是 大家 碰面 的 地方。' },
  jungle: { name: '开源丛林', hint: '树 很 密，模型 都是 开源 的。' },
  valley: { name: '硅谷高墙', hint: '墙 里面 是 大公司 的 园区。' },
  exchange: { name: '算力交易所', hint: '显卡 价格 一天 三变。' },
  launch: { name: '发布会现场', hint: '聚光灯 永远 对着 新模型。' },
  hq: { name: '总部大楼', hint: '顶楼 会议室 经常 出 大事。' },
  datacenter: { name: '算力中心', hint: '风扇 声 震耳欲聋。' },
};
function curRegion() { return REGIONS[MAP.region] || REGIONS.plaza; }
function findSpawn() { W.spawn(); }
function enterRegion() { W.spawn(); }
function mapToast(t) { W.toast(t); }
function stepMap() {}            /* 旧循环的钩子：新地图用自己的 requestAnimationFrame */
function drawMap() {}

const W = (() => {
  const $ = id => document.getElementById(id);
  const WW = 1400, WH = 2000;
  const IMG = {};
  ['tree_large', 'tree_small', 'tent_red', 'tent_blue', 'tribune_full', 'rock1', 'rock2', 'rock3', 'barrel_blue', 'barrel_red'].forEach(k => { const i = new Image(); i.src = 'art/world/' + k + '.png'; IMG[k] = i; });
  const ART = {}; function art(key) { if (!ART[key]) { const i = new Image(); const a = HD.artSrc(key); i.src = a.src; i.px = a.px; ART[key] = i; } return ART[key]; }

  /* 固定随机数，保证每次地图一样 */
  let seed = 7; const rnd = () => (seed = (seed * 16807) % 2147483647) / 2147483647;

  /* ===== 世界布局（单位：像素，世界 1400×2000） ===== */
  const ROADS = [
    { k: 'asphalt', w: 64, pts: [[700, 140], [700, 1520], [480, 1520], [480, 1800], [920, 1800], [920, 1520], [700, 1520]] },
    { k: 'asphalt', w: 64, pts: [[380, 1050], [1320, 1050]] },
    { k: 'asphalt', w: 56, pts: [[700, 600], [1160, 600], [1160, 660]] },
    { k: 'asphalt', w: 52, pts: [[1160, 1050], [1160, 1150], [1215, 1150], [1215, 1320]] },
    { k: 'dirt', w: 46, pts: [[380, 1050], [120, 1050], [120, 1440], [235, 1440], [235, 1340]] },
    { k: 'dirt', w: 40, pts: [[250, 1050], [250, 900]] },
  ];
  const BUILD = [
    { id: 'assoc', x: 610, y: 770, w: 180, h: 110, name: 'AI 训练师协会', roof: '#5b8def', wall: '#e9eef8', trim: '#2f5bc8' },
    { id: 'launch', x: 500, y: 170, w: 400, h: 210, name: '发布会现场', roof: '#2b2d42', wall: '#3d405b', trim: '#ffb703', glow: '#ffd166' },
    { id: 'hq', x: 1060, y: 400, w: 200, h: 250, name: '总部大楼', roof: '#8ecae6', wall: '#cfe8f3', trim: '#219ebc', tall: true },
    { id: 'valley', x: 1100, y: 1170, w: 230, h: 140, name: '硅谷园区', roof: '#f4a261', wall: '#fff3e0', trim: '#e76f51' },
    { id: 'datacenter', x: 140, y: 1210, w: 190, h: 120, name: '算力中心', roof: '#264653', wall: '#3a5a66', trim: '#2a9d8f', glow: '#6fffe9' },
    { id: 'exchange', x: 590, y: 1570, w: 220, h: 140, name: '算力交易所', roof: '#e63946', wall: '#fdf0d5', trim: '#9d0208', ticker: true },
  ];
  const DOOR = {}; BUILD.forEach(b => DOOR[b.id] = { x: b.x + b.w / 2, y: b.y + b.h + 8 });
  const WALL = { x: 1000, y1: 820, y2: 1520, gap: [1010, 1090] };   /* 硅谷高墙（竖墙，中间留门） */
  const LAKE = { x: 1180, y: 1780, rx: 170, ry: 110 };
  const FOUNTAIN = { x: 700, y: 1050, r: 46 };
  const TREES = [], PROPS = [], BLOCKS = [];   /* BLOCKS：3D 夜景里填空地的小楼（走不过去） */
  (function gen() {
    const onRoad = (x, y, pad) => ROADS.some(r => { for (let i = 1; i < r.pts.length; i++) { const [ax, ay] = r.pts[i - 1], [bx, by] = r.pts[i]; const l2 = (bx - ax) ** 2 + (by - ay) ** 2; let t = l2 ? ((x - ax) * (bx - ax) + (y - ay) * (by - ay)) / l2 : 0; t = Math.max(0, Math.min(1, t)); const dx = x - (ax + t * (bx - ax)), dy = y - (ay + t * (by - ay)); if (dx * dx + dy * dy < (r.w / 2 + pad) ** 2) return true; } return false; });
    const inB = (x, y, pad) => BUILD.some(b => x > b.x - pad && x < b.x + b.w + pad && y > b.y - pad - (b.tall ? 60 : 30) && y < b.y + b.h + pad + 30);
    const free = (x, y, pad) => !onRoad(x, y, pad) && !inB(x, y, pad) && Math.hypot(x - 700, y - 1050) > 230 && !(Math.abs(x - WALL.x) < 40 && y > WALL.y1 - 30 && y < WALL.y2 + 30) && ((x - LAKE.x) / (LAKE.rx + 40)) ** 2 + ((y - LAKE.y) / (LAKE.ry + 40)) ** 2 > 1;
    const tree = (x, y, big) => TREES.push({ x, y, s: big ? .5 + rnd() * .2 : .38 + rnd() * .15, img: big ? 'tree_large' : 'tree_small' });
    for (let x = 30; x < WW; x += 70) { tree(x, 40 + rnd() * 30, true); tree(x + 30, WH - 30 - rnd() * 20, true); }
    for (let y = 100; y < WH - 60; y += 70) { tree(30 + rnd() * 20, y, true); tree(WW - 30 - rnd() * 20, y, true); }
    for (let i = 0; i < 260; i++) { const x = 60 + rnd() * 380, y = 480 + rnd() * 1080; if (free(x, y, 26) && !(Math.hypot(x - 250, y - 880) < 90)) tree(x, y, rnd() < .6); }      /* 开源丛林 */
    for (let i = 0; i < 90; i++) { const x = 60 + rnd() * 1280, y = 120 + rnd() * 1800; if (free(x, y, 40) && !(y > 1520 && x > 260 && x < 1140)) tree(x, y, rnd() < .5); }
    for (let i = 0; i < 6; i++) PROPS.push({ img: i % 2 ? 'tent_blue' : 'tent_red', x: 880 + (i % 3) * 95, y: 1610 + Math.floor(i / 3) * 120, s: .62, solid: 34 });
    for (let i = 0; i < 4; i++) PROPS.push({ img: i % 2 ? 'tent_red' : 'tent_blue', x: 300 + (i % 2) * 80, y: 1640 + Math.floor(i / 2) * 110, s: .42, solid: 26 });
    PROPS.push({ img: 'tribune_full', x: 590, y: 455, s: .38, solid: 0 }, { img: 'tribune_full', x: 810, y: 455, s: .38, solid: 0 });
    [[180, 700], [330, 980], [90, 1500], [1290, 1450], [560, 1350], [860, 1360], [1300, 300]].forEach(([x, y], i) => PROPS.push({ img: 'rock' + (i % 3 + 1), x, y, s: .5, solid: 16 }));
    /* 空地上放一些小楼，让大地图像一座城（先放楼，后面的树就不会长在楼里） */
    for (let i = 0; i < 400 && BLOCKS.length < 34; i++) { const x = 90 + rnd() * 1220, y = 140 + rnd() * 1780; if (x < 450 && y > 460 && y < 1570) continue; if (free(x, y, 70) && !BLOCKS.some(b => Math.hypot(b.x - x, b.y - y) < 130) && !TREES.some(t => Math.hypot(t.x - x, t.y - y) < 60) && [[900, 1010], [250, 880], [560, 1180], [1240, 980], [330, 700], [1000, 1880], [700, 960]].every(([a, b]) => Math.hypot(x - a, y - b) > 120)) BLOCKS.push({ x, y, s: 70 + rnd() * 30, h: rnd() }); }
    [[640, 1500], [760, 1500], [1040, 1700], [1100, 1880]].forEach(([x, y], i) => PROPS.push({ img: i % 2 ? 'barrel_red' : 'barrel_blue', x, y, s: .5, solid: 12 }));
  })();
  /* 路灯（3D 夜景用）：沿着柏油路每隔一段放一盏，放在路边 */
  const LAMPS = [];
  ROADS.forEach(r => { if (r.k !== 'asphalt') return; for (let i = 1; i < r.pts.length; i++) { const [ax, ay] = r.pts[i - 1], [bx, by] = r.pts[i]; const L = Math.hypot(bx - ax, by - ay); const nx = -(by - ay) / L, ny = (bx - ax) / L; for (let d = 60; d < L - 30; d += 170) { const side = (LAMPS.length % 2 ? 1 : -1) * (r.w / 2 + 14); const x = ax + (bx - ax) * d / L + nx * side, y = ay + (by - ay) * d / L + ny * side; if (Math.hypot(x - 700, y - 1050) > 215 && !BUILD.some(b => x > b.x - 10 && x < b.x + b.w + 10 && y > b.y - 10 && y < b.y + b.h + 30)) LAMPS.push([x, y]); } } });
  const ZONES = [
    ['launch', (x, y) => y < 470 && x > 430 && x < 970], ['hq', (x, y) => x > 980 && y < 780], ['jungle', (x, y) => x < 440 && y > 470 && y < 1560],
    ['valley', (x, y) => x > WALL.x && y >= 780 && y < 1560], ['exchange', (x, y) => y >= 1520], ['plaza', () => true]];
  const regionAt = (x, y) => ZONES.find(z => z[1](x, y))[0];

  /* ===== 主线（按真实时间线） ===== */
  const Q = [
    { id: 'join', title: '去广场北边的「AI 训练师协会」报到', at: DOOR.assoc, run: qJoin },
    { id: 'launch2022', title: '去最北边的「发布会现场」：ChatGPT 要上线了', at: DOOR.launch, boss: 'launch2022', after: [['ChatGPT', 'gpt', '你 挺能打 的。带上 我 吧，我 什么 都会 一点。']], join: 'gpt' },
    { id: 'arena2023', title: '2023 百模大战：广场东边 有人 摆了 擂台', at: { x: 900, y: 1010 }, npc: 'rival', run: qArena },
    { id: 'board2023', title: '「总部大楼」顶楼 出事了：董事会 要 开会', at: DOOR.hq, boss: 'board2023' },
    { id: 'ds2025', title: '2025：去西边「开源丛林」，找 那个 又便宜 又能打 的 家伙', at: { x: 250, y: 900 }, npc: 'deepseek', run: qDeepseek },
    { id: 'deepseek2025', title: '丛林深处 的「算力中心」排起了 长队', at: DOOR.datacenter, boss: 'deepseek2025' },
    { id: 'distill2026', title: '2026：东边「硅谷高墙」开始 查账（蒸馏追责）', at: DOOR.valley, boss: 'distill2026', after: [['Claude', 'claude', '……好吧，你 赢了。我 跟 你 走，但 我 会 一直 讲 原则。']], join: 'claude' },
    { id: 'musk2026', title: '「总部大楼」开庭了：马斯克 诉 OpenAI', at: DOOR.hq, boss: 'musk2026', after: [['Grok', 'grok', '老板 输了 官司，我 出来 透透气。带我 一个？']], join: 'grok' },
    { id: 'jensen2026', title: '南边「算力交易所」炸了：英伟达 CEO 突然 辞任', at: DOOR.exchange, boss: 'jensen2026' },
  ];
  const qi = () => FLAGS.q || 0;
  const curQ = () => Q[qi()] || null;

  /* 路人（随年代换台词） */
  const NPCS = [
    { id: 'rival', art: null, x: 900, y: 1010, name: '擂台主' },
    { id: 'deepseek', art: 'deepseek', x: 250, y: 880, name: 'DeepSeek', hideAfter: 5 },
    { id: 'kimi', art: 'kimi', x: 560, y: 1180, name: 'Kimi', lines: ['我 能 一口气 读完 两百万字，你 呢？', '听说 北边 的 发布会，每次 都有 大新闻。', '我 被 点名 说 蒸馏？我 只是 读得 多！'] },
    { id: 'gemini', art: 'gemini', x: 1240, y: 980, name: 'Gemini', lines: ['墙 里面 是 我们 大厂 的 园区，闲人 免进……开玩笑 的。', '图 文 视频 我 都能 吃。', '你说的 完全正确。'] },
    { id: 'glm', art: 'glm', x: 330, y: 700, name: 'GLM', lines: ['丛林 里 的 模型 都是 开源 的，随便 拿。', 'Z…z…（她 睡着 了）', '算力中心 的 风扇 吵得 我 睡不着。'] },
    { id: 'minimax', art: 'minimax', x: 1000, y: 1880, name: 'MiniMax', lines: ['交易所 的 显卡 价格 一天 三变！', '我 在 海外 赚钱，你 懂 的。', '听说 皮衣 大佬 今天 来 交易所 了……'] },
  ];

  /* 野生 小怪：在 各区 游荡，碰到 就 打，打赢 了 过 一会儿 换个 地方 重生。打 的 时候 烧 token = 涨 消费 */
  const MOB_SPOTS = [[420, 980, 'plaza'], [1040, 860, 'plaza'], [300, 560, 'jungle'], [520, 420, 'jungle'], [1180, 600, 'valley'], [880, 1640, 'exchange'], [1200, 1500, 'exchange'], [380, 1500, 'datacenter']];
  const MOB_KEYS = ['doubao', 'qianwen', 'kimi', 'wolf', 'minimax', 'gemini', 'deepseek', 'gpt', 'grok', 'claude'];
  const MOBS = MOB_SPOTS.map(([x, y, r], i) => ({ i, hx: x, hy: y, x, y, r, key: MOB_KEYS[i % MOB_KEYS.length], away: 0, ph: i * 1.7 }));
  function mobKey() { const k = MOB_KEYS[Math.floor(Math.random() * MOB_KEYS.length)]; return SPECIES[k] ? k : 'doubao'; }
  function mobTick(dt, now) {
    for (const m of MOBS) {
      if (m.away && now > m.away) { m.away = 0; m.key = mobKey(); }
      if (m.away) continue;
      m.ph += dt * .6; const nx = m.hx + Math.cos(m.ph) * 40, ny = m.hy + Math.sin(m.ph * 1.3) * 26;
      if (!blocked(nx, ny)) { m.x = nx; m.y = ny; }
    }
  }
  const mobOn = m => !m.away && SPECIES[m.key];
  async function mobFight(m) {
    busy = true; P.moving = false; Object.keys(keys).forEach(k => keys[k] = false);
    const lv = Math.max(2, plv() - 2 + Math.floor(Math.random() * 3)); const nm = SPECIES[m.key].name;
    const ok = await fight(m.key, lv, m.r, `野生 的 ${nm} 扑了 过来！它 要 跟 你 抢 token！`);
    if (ok) { m.away = performance.now() + 20000; }
    P.x -= (m.x - P.x) > 0 ? 30 : -30; savePos(); busy = false; talkCool = performance.now() + 1500; questUI();
  }

  /* ===== 状态 ===== */
  const P = { x: 700, y: 960, dir: 'down', walk: 0, moving: false, trail: [] };
  let use2D = false, busy = false, cv = null, g = null, dpr = 1, last = 0, camX = 0, camY = 0, toastT = 0, lastRegion = '', talkCool = 0;
  const keys = {};

  function spawn() {
    if (FLAGS.pos) { P.x = FLAGS.pos[0]; P.y = FLAGS.pos[1]; }
    MAP.region = regionAt(P.x, P.y);
  }
  function savePos() { FLAGS.pos = [Math.round(P.x), Math.round(P.y)]; saveFlags(); }
  const mk = (k, lv) => (typeof ECON !== 'undefined' ? ECON.dress(mkMon(k, lv)) : mkMon(k, lv));
  function saveParty() { FLAGS.party = S.party.map(m => [m.key, m.lv]); saveFlags(); }
  function loadParty() {
    if (FLAGS.party && FLAGS.party.length) { S.party = FLAGS.party.filter(([k]) => SPECIES[k]).map(([k, lv]) => mk(k, lv)); S.ai = 0; }
    if (typeof ECON !== 'undefined') { S.total = ECON.spend(); S.money = 0; }
  }

  /* ===== 碰撞 ===== */
  function blocked(x, y) {
    const r = 12;
    if (x < 50 || y < 90 || x > WW - 50 || y > WH - 50) return true;
    for (const b of BUILD) if (x > b.x - r && x < b.x + b.w + r && y > b.y - r && y < b.y + b.h + r - 4) return true;
    if (Math.hypot(x - FOUNTAIN.x, y - FOUNTAIN.y) < FOUNTAIN.r + r) return true;
    if (Math.abs(x - WALL.x) < 14 + r && y > WALL.y1 && y < WALL.y2 && !(y > WALL.gap[0] && y < WALL.gap[1])) return true;
    if (((x - LAKE.x) / (LAKE.rx + r)) ** 2 + ((y - LAKE.y) / (LAKE.ry + r)) ** 2 < 1) return true;
    for (const t of TREES) if (Math.hypot(x - t.x, y - (t.y + 8)) < 14 + r * .6) return true;
    for (const p of PROPS) if (p.solid && Math.hypot(x - p.x, y - p.y) < p.solid + r * .5) return true;
    for (const b of BLOCKS) if (Math.abs(x - b.x) < b.s / 2 + r && Math.abs(y - b.y) < b.s / 2 + r) return true;
    return false;
  }

  /* ===== 输入 ===== */
  const KEY = { ArrowUp: 'up', ArrowDown: 'down', ArrowLeft: 'left', ArrowRight: 'right', w: 'up', s: 'down', a: 'left', d: 'right', W: 'up', S: 'down', A: 'left', D: 'right' };
  addEventListener('keydown', e => { const k = KEY[e.key]; if (k && SCENE === 'map') { keys[k] = true; e.preventDefault(); } if ((e.key === ' ' || e.key === 'Enter') && dlgNext) dlgNext(); });
  addEventListener('keyup', e => { const k = KEY[e.key]; if (k) keys[k] = false; });
  /* 浮动摇杆：平时停在左下角；手指按到屏幕哪里，摇杆就出现在哪里，拖动走路，松手回到左下角 */
  const stick = { id: null, x: 0, y: 0, dx: 0, dy: 0 };
  function wirePad() {
    const app = $('wApp'), pad = $('wPad'), knob = pad.querySelector('.knob'), R = 56;
    const toLocal = e => { const r = app.getBoundingClientRect(), k = r.width / 390; return [(e.clientX - r.left) / k, (e.clientY - r.top) / k]; };
    const place = (x, y) => { pad.style.left = (x - 75) + 'px'; pad.style.top = (y - 75) + 'px'; pad.style.bottom = 'auto'; };
    const home = () => { pad.style.left = ''; pad.style.top = ''; pad.style.bottom = ''; knob.style.transform = ''; pad.classList.remove('on'); };
    app.addEventListener('pointerdown', e => {
      if (stick.id !== null || SCENE !== 'map' || busy) return;
      if (e.target.closest('button, #wDlg, #wSide, #wParty, #wQuest, #wSpend')) return;
      e.preventDefault(); stick.id = e.pointerId; try { app.setPointerCapture(e.pointerId); } catch (er) {}
      [stick.x, stick.y] = toLocal(e); stick.dx = stick.dy = 0; place(stick.x, stick.y); pad.classList.add('on');
    });
    app.addEventListener('pointermove', e => {
      if (e.pointerId !== stick.id) return;
      const [x, y] = toLocal(e); let dx = x - stick.x, dy = y - stick.y; const l = Math.hypot(dx, dy);
      if (l > R) { dx *= R / l; dy *= R / l; }
      knob.style.transform = `translate(${dx}px,${dy}px)`;
      const m = Math.min(1, l / R); stick.dx = l > 8 ? dx / R : 0; stick.dy = l > 8 ? dy / R : 0; void m;
    });
    const end = e => { if (e.pointerId !== stick.id) return; stick.id = null; stick.dx = stick.dy = 0; home(); };
    app.addEventListener('pointerup', end); app.addEventListener('pointercancel', end);
  }

  /* 当前 跟在 身边 的 AI 娘（剧本里 写 {搭档}） */
  function palInfo() { const l = FLAGS.starter && S.party && S.party[0]; return l ? { name: l.name, key: l.art || l.key } : { name: '搭档', key: null }; }
  /* 剧本：一行 [名字, 立绘key, 台词]；选项 { ask: [名字, key, 台词], opts: ['A', 'B'], then: [[A 之后 的 台词…], [B 之后…]] } */
  async function runScript(script) {
    for (const it of script || []) {
      if (Array.isArray(it)) { await talk([it]); continue; }
      let [n, k, t] = it.ask; const pl = palInfo(); if (n === '{搭档}') { n = pl.name; k = pl.key; }
      const i = await choose(n === '我' ? PNAME() : n, k, t.replace(/\{名\}/g, PNAME()).replace(/\{搭档\}/g, pl.name), it.opts.map(o => o.replace(/\{搭档\}/g, pl.name)));
      if (it.then && it.then[i]) await talk(it.then[i]);
    }
  }

  /* ===== 对话框（视觉小说式：立绘 + 名字 + 打字） ===== */
  let dlgNext = null;
  function speakerArt(key) { if (!key) return ''; if (key === 'me') return ''; const a = HD.artSrc(key); return `<img class="${a.px ? 'px' : ''}" src="${a.src}">`; }
  async function talk(lines) {
    const box = $('wDlg'); box.classList.add('show');
    for (let [name, key, text0] of lines) {
      const pl = palInfo(); if (name === '{搭档}') { name = pl.name; key = pl.key; }
      const text = (typeof applyShipName === 'function' ? applyShipName(text0) : text0).replace(/\{名\}/g, PNAME()).replace(/\{搭档\}/g, pl.name);
      const nm = name === '我' ? PNAME() : name;
      box.innerHTML = `<div class="por ${key === 'me' ? 'me' : ''}">${speakerArt(key)}</div><div class="bx"><div class="nm">${nm}</div><div class="tx"></div><div class="nx">▼</div></div>`;
      const tx = box.querySelector('.tx'); let done = false, i = 0;
      await new Promise(res => {
        dlgNext = () => { if (!done) { done = true; tx.textContent = text; } else { dlgNext = null; res(); } };
        box.onclick = () => dlgNext && dlgNext();
        (function type() { if (done) return; i++; tx.textContent = text.slice(0, i); if (i >= text.length) { done = true; return; } setTimeout(type, 28); })();
      });
    }
    box.classList.remove('show'); box.onclick = null;
  }
  function choose(name, key, text, opts) {
    const box = $('wDlg'); box.classList.add('show');
    box.innerHTML = `<div class="por">${speakerArt(key)}</div><div class="bx"><div class="nm">${name}</div><div class="tx">${text}</div><div class="ch">${opts.map((o, i) => `<button data-i="${i}">${o}</button>`).join('')}</div></div>`;
    return new Promise(res => box.querySelectorAll('.ch button').forEach(b => b.onclick = e => { e.stopPropagation(); box.classList.remove('show'); res(+b.dataset.i); }));
  }
  function toast(text, big) { const t = $('wToast'); if (!t) return; t.innerHTML = text; t.className = big ? 'show big' : 'show'; toastT = performance.now() + (big ? 2600 : 2200); }
  function questUI() {
    const q = curQ(); const el = $('wQuest'); if (!el) return;
    const era = typeof eraInfo === 'function' ? eraInfo() : null;
    const gt = q && q.boss && typeof ECON !== 'undefined' && ECON.gate(q.boss);
    const gl = gt ? `<div class="gate ${ECON.spend() >= gt.need ? 'ok' : ''}">挑战 门槛 ${ECON.usdTxt(gt.need)} · 已 消费 ${ECON.usdTxt(ECON.spend())}<small>（${gt.who} 身价 $${ECON.bigTxt(gt.usd)} 的 千万分之一）</small></div>` : '';
    el.innerHTML = q ? `<div class="era">${era ? era.y + ' · ' + era.name : ''}</div><div class="qt"><b>主线</b>${q.title}</div>${gl}` : `<div class="era">第一季 完</div><div class="qt"><b>主线</b>2026 年底 的 故事，未完待续……到处 走走 吧</div>`;
    const sp = $('wSpend'); if (sp) sp.textContent = typeof ECON !== 'undefined' ? ECON.usdTxt(ECON.spend()) : '$' + (S.total + S.money);
    const pt = $('wParty'); if (pt) pt.innerHTML = S.party.slice(0, 6).map((m, i) => { const a = HD.artSrc(m.art); return `<div class="${i ? '' : 'lead'}"><img class="${a.px ? 'px' : ''}" src="${a.src}"><i style="width:${Math.round(m.hp / m.hpMax * 100)}%"></i></div>`; }).join('');
    if (pt) pt.style.top = (el.offsetTop + el.offsetHeight + 8) + 'px';
  }
  /* 顶栏右边：编队 / 回家（回房间，可以在床上休息） */
  function wireSide() {
    const bp = $('wBtnParty'), bh = $('wBtnHome'); if (!bp) return;
    bp.onclick = () => { if (busy || typeof PARTY === 'undefined') return; busy = true; PARTY.open().then(() => { busy = false; questUI(); }); };
    bh.onclick = () => { if (busy || typeof HOME === 'undefined') return; savePos(); $('mapScene').style.display = 'none'; SCENE = 'home'; HOME.open(() => showMap()); };
  }

  /* ===== 剧情脚本 ===== */
  async function qJoin() {
    await talk([['协会会长', null, '欢迎 来到 AI 训练师协会！现在 是 2022 年 底，外面 刚刚 冒出 第一批 AI。'],
                ['协会会长', null, '{名}，你 是 这一届 新 训练师。先 挑 一个 搭档 吧。']]);
    const pick = ['kimi', 'qianwen', 'doubao'];
    const i = await choose('协会会长', null, '选 一个 搭档：', ['Kimi（长文）', '千问（代码）', '豆包（流量）']);
    S.party = [mk(pick[i], plv())]; S.ai = 0; FLAGS.starter = pick[i]; saveParty();
    const sp = SPECIES[pick[i]];
    await talk([[sp.name, pick[i], ['我 能 一口气 读完 两百万字，交给 我！', '我 开源、免费、还会 写代码，冲！', '我 免费 不限量，跟着 我 准没错～'][i]],
                ['协会会长', null, '长文 克 代码，代码 克 流量，流量 克 长文。战斗 时 看准 属性！'],
                ['协会会长', null, '北边 的 发布会现场 今天 有 大新闻，快 去 看看！']]);
    return true;
  }
  async function qArena() {
    const foe = FLAGS.starter === 'doubao' ? 'qianwen' : 'doubao'; const sp = SPECIES[foe];
    await talk([['擂台主', null, '2023 年，百模大战 开打了！广告牌 铺满 了 广场，谁 都 说 自己 最强。'],
                [sp.name, foe, '我 才是 最火 的！不服 来 打！']]);
    const won = await fight(foe, 8, 'plaza', `${sp.name} 跳上了 擂台！`);
    if (!won) return false;
    await talk([[sp.name, foe, '……行，你 厉害。我 跟 你 混 了！']]);
    addPartner(foe); return true;
  }
  async function qDeepseek() {
    await talk([['DeepSeek', 'deepseek', '嘘……我 半夜 才 上线。我 很 便宜，但 很 能打。'],
                ['DeepSeek', 'deepseek', '想 让 我 加入？先 赢了 我 再说！']]);
    const won = await fight('deepseek', 14, 'jungle', 'DeepSeek 从 树后 冲了 出来！');
    if (!won) return false;
    await talk([['DeepSeek', 'deepseek', '服了。不过 我 的 服务器 经常 繁忙，别 嫌弃。'], ['DeepSeek', 'deepseek', '丛林 深处 的 算力中心，我 老板 在 那。']]);
    addPartner('deepseek'); return true;
  }
  /* 队伍等级：每过一段主线，全队一起升 2 级（伙伴加入时和大家同级） */
  const plv = () => FLAGS.lv || 6;
  function levelUp() {
    FLAGS.lv = plv() + 2;
    S.party = S.party.map(m => mk(m.key, FLAGS.lv)); saveParty();
    setTimeout(() => toast(`全队 升到 <b>Lv${FLAGS.lv}</b>，体力 回满！`, true), 2600);
  }
  function addPartner(key, lv) {
    lv = lv || plv();
    if (!SPECIES[key] || S.party.some(m => m.key === key)) return;
    if (S.party.length >= 6) S.party.pop();
    S.party.push(mk(key, lv)); saveParty();
    toast(`<b>${SPECIES[key].name}</b> 加入了 队伍！`, true);
  }
  /* 打一场：resolve(true) = 赢 */
  function fight(key, lv, region, line, boss) {
    return new Promise(res => {
      MAP.region = region || MAP.region; S.storyCb = res; S.party.forEach(m => { if (m.hp <= 0) m.hp = Math.round(m.hpMax * .5); });
      showBattle(); intro(key, lv, line, boss);
    });
  }
  /* 走到楼门口：镜头推近 + 场景卡（进去 / 先不去） */
  const PLACE = { assoc: '训练师 报到、领 搭档 的 地方。', launch: '聚光灯 永远 对着 新模型。', hq: '顶楼 会议室 经常 出 大事。', valley: '墙 里面 是 大公司 的 园区。', datacenter: '风扇 声 震耳欲聋，队 排到了 门外。', exchange: '显卡 价格 一天 三变。' };
  async function enterPlace(q) {
    const b = BUILD.find(b => DOOR[b.id] === q.at); if (!b || typeof SCN === 'undefined') return true;
    const era = typeof eraInfo === 'function' ? eraInfo() : null; const has3d = typeof W3D !== 'undefined' && W3D.ready;
    if (has3d) await W3D.focus(b.x + b.w / 2, b.y + b.h);
    const i = await SCN.card({ kicker: (era ? era.y + ' · ' : '') + REGIONS[regionAt(DOOR[b.id].x, DOOR[b.id].y)].name, title: b.name, desc: PLACE[b.id] || '', quest: q.title, options: [q.boss ? '走进去（Boss 战）' : '走进去', '先 不去'] });
    if (has3d) W3D.unfocus();
    return i === 0;
  }
  async function runQuest(q) {
    busy = true; P.moving = false; Object.keys(keys).forEach(k => keys[k] = false);
    const gt = q.boss && typeof ECON !== 'undefined' && ECON.gate(q.boss);
    if (gt && ECON.spend() < gt.need) {
      await talk([['保安', null, `站住。见 ${gt.who} 要 先 验资。`],
        ['保安', null, `${gt.who} 身价 $${ECON.bigTxt(gt.usd)}。你 的 累计 消费 至少 要 到 ${ECON.usdTxt(gt.need)}（身价 的 一千万 分之一）。`],
        ['保安', null, `你 现在 才 ${ECON.usdTxt(ECON.spend())}。去 外面 打 野生 AI 多 烧点 token 再 来。`],
        ['{搭档}', '{搭档}', '…… 他 说 我们 穷。']]);
      P.y += 34; savePos(); busy = false; talkCool = performance.now() + 1200; return;
    }
    if (!(await enterPlace(q))) { P.y += 34; savePos(); busy = false; talkCool = performance.now() + 900; return; }
    let ok = true;
    if (q.run) ok = await q.run();
    else if (q.boss) {
      const b = BOSSES.find(x => x.id === q.boss);
      const T = (typeof OFFICE_TALK !== 'undefined') && OFFICE_TALK[b.id];
      const inside = T && typeof OFFICE !== 'undefined' && typeof THREE !== 'undefined';
      if (inside) { await OFFICE.enter(b); await runScript(T.before); }
      ok = await fight(b.key, b.lv, b.region, b.lines[0], b);
      if (inside) { if (ok && T.win) await runScript(T.win); else if (!ok && T.lose) await runScript(T.lose); await OFFICE.exit(); }
      if (ok && b.win) await talk([['旁白', null, b.win]]);
    }
    if (ok) {
      if (q.after) await talk(q.after.map(([n, k, t]) => [n, k, t]));
      if (q.join) addPartner(q.join);
      levelUp();
      FLAGS.q = qi() + 1; saveFlags(); questUI();
      const nq = curQ(); if (nq) setTimeout(() => toast('新的主线：' + nq.title), 900);
    }
    P.y += 26; savePos(); busy = false; talkCool = performance.now() + 800;
  }

  /* 战斗结束：剧情战赢了回地图，不弹结算页 */
  function hookEnding() {
    if (window.__wHooked) return; window.__wHooked = true;
    const orig = ending;
    ending = function (kind) {
      const cb = S.storyCb;
      if (cb && kind === 'catch' && S.foe) { addPartner(S.foe.key, S.foe.lv); kind = 'win'; }
      if (cb && (kind === 'win' || kind === 'boss')) {
        S.storyCb = null; S.over = false; S.busy = false; S.boss = null;
        S.party.forEach(m => { if (m.hp <= 0) m.hp = Math.max(1, Math.round(m.hpMax * .3)); });
        showMap(); cb(true); return;
      }
      if (cb) { S.storyCb = null; setTimeout(() => cb(false), 0); }
      orig(kind);
    };
  }

  /* ===== 每帧 ===== */
  function step(dt) {
    if (busy || SCENE !== 'map' || $('wDlg').classList.contains('show')) { P.moving = false; return; }
    let dx = (keys.right ? 1 : 0) - (keys.left ? 1 : 0), dy = (keys.down ? 1 : 0) - (keys.up ? 1 : 0), mag = 1;
    if (!dx && !dy && (stick.dx || stick.dy)) { dx = stick.dx; dy = stick.dy; mag = Math.max(.45, Math.min(1, Math.hypot(dx, dy) * 1.15)); }
    P.moving = !!(dx || dy); P.dx = dx; P.dy = dy;
    if (P.moving) {
      const l = Math.hypot(dx, dy); dx /= l; dy /= l; const sp = 170 * dt * mag;
      P.dir = Math.abs(dx) > Math.abs(dy) ? (dx > 0 ? 'right' : 'left') : (dy > 0 ? 'down' : 'up');
      if (!blocked(P.x + dx * sp, P.y)) P.x += dx * sp;
      if (!blocked(P.x, P.y + dy * sp)) P.y += dy * sp;
      P.walk += dt * 10; P.trail.push([P.x, P.y]); if (P.trail.length > 40) P.trail.shift();
      if (Math.random() < .02) savePos();
    }
    const reg = regionAt(P.x, P.y);
    if (reg !== lastRegion) { lastRegion = reg; MAP.region = reg; const era = typeof eraInfo === 'function' ? eraInfo() : null; toast(`${REGIONS[reg].name}<small>${era ? era.y : ''}</small>`, true); }
    const now = performance.now(); if (now < talkCool) return;
    const q = curQ();
    if (q && Math.hypot(P.x - q.at.x, P.y - q.at.y) < 40) { runQuest(q); return; }
    for (const m of MOBS) if (mobOn(m) && Math.hypot(P.x - m.x, P.y - m.y) < 30) { mobFight(m); return; }
    for (const n of NPCS) {
      if (!n.lines || (n.hideAfter && qi() > n.hideAfter)) continue;
      if (S.party.some(m => m.key === n.art)) continue;
      if (Math.hypot(P.x - n.x, P.y - n.y) < 34) {
        busy = true; const era = typeof curEra === 'function' ? curEra() : 0;
        talk([[n.name, n.art, n.lines[Math.min(n.lines.length - 1, Math.floor(era / 2))]]]).then(() => { busy = false; talkCool = performance.now() + 1500; });
        return;
      }
    }
  }

  /* ===== 绘制 ===== */
  let grassPat = null, sandPat = null;
  function makePattern(base, dots, n, size) {
    const c = document.createElement('canvas'); c.width = c.height = size; const x = c.getContext('2d'); x.fillStyle = base; x.fillRect(0, 0, size, size);
    let s2 = 3; const r2 = () => (s2 = (s2 * 16807) % 2147483647) / 2147483647;
    for (let i = 0; i < n; i++) { const px = r2() * size, py = r2() * size; x.fillStyle = dots[i % dots.length]; x.beginPath(); if (base === '#4fbf6a') { x.moveTo(px, py); x.lineTo(px - 3, py - 9); x.lineTo(px + 1, py - 2); x.lineTo(px + 4, py - 8); x.lineTo(px + 3, py); } else { x.ellipse(px, py, 3 + r2() * 4, 2 + r2() * 2, r2() * 3, 0, 7); } x.fill(); }
    return g.createPattern(c, 'repeat');
  }
  function road(r) {
    g.lineJoin = 'round'; g.lineCap = 'round'; const path = () => { g.beginPath(); r.pts.forEach(([x, y], i) => i ? g.lineTo(x, y) : g.moveTo(x, y)); };
    if (r.k === 'asphalt') {
      path(); g.strokeStyle = '#c9d1d9'; g.lineWidth = r.w + 14; g.stroke();
      path(); g.strokeStyle = '#8d99ae'; g.lineWidth = r.w; g.stroke();
      path(); g.strokeStyle = '#ffffffaa'; g.lineWidth = 3; g.setLineDash([18, 18]); g.stroke(); g.setLineDash([]);
    } else { path(); g.strokeStyle = '#b07d4a'; g.lineWidth = r.w + 8; g.stroke(); path(); g.strokeStyle = '#d4a373'; g.lineWidth = r.w; g.stroke(); }
  }
  function building(b, t) {
    const roofH = b.tall ? 70 : 34;
    g.fillStyle = '#0003'; g.beginPath(); g.ellipse(b.x + b.w / 2, b.y + b.h + 4, b.w / 2 + 14, 16, 0, 0, 7); g.fill();
    // 墙面（正面）
    g.fillStyle = b.wall; rr(b.x, b.y + roofH * .5, b.w, b.h - roofH * .5, 8); g.fill();
    g.strokeStyle = '#0004'; g.lineWidth = 3; g.stroke();
    // 窗
    const rows = b.tall ? 4 : 1, cols = Math.max(2, Math.floor(b.w / 60));
    for (let r = 0; r < rows; r++) for (let c = 0; c < cols; c++) { const wx = b.x + 18 + c * ((b.w - 36) / cols), wy = b.y + roofH + 12 + r * 38; if (wy > b.y + b.h - 56) continue; g.fillStyle = b.glow ? (Math.sin(t / 400 + c + r) > 0 ? b.glow : '#9fb3c8') : '#a8dadc'; rr(wx, wy, (b.w - 36) / cols - 14, 22, 4); g.fill(); }
    // 门
    g.fillStyle = b.trim; rr(b.x + b.w / 2 - 22, b.y + b.h - 44, 44, 44, 6); g.fill(); g.fillStyle = '#ffffff55'; g.fillRect(b.x + b.w / 2 - 2, b.y + b.h - 40, 4, 40);
    // 屋顶
    g.fillStyle = b.roof; rr(b.x - 8, b.y - roofH * .3, b.w + 16, roofH, 10); g.fill(); g.strokeStyle = '#0005'; g.lineWidth = 3; g.stroke();
    g.fillStyle = '#ffffff22'; rr(b.x - 4, b.y - roofH * .3 + 4, b.w + 8, 8, 4); g.fill();
    // 招牌
    g.font = 'bold 17px system-ui,"PingFang SC","Noto Sans SC","WenQuanYi Zen Hei",sans-serif'; const tw = g.measureText(b.name).width + 24;
    g.fillStyle = b.trim; rr(b.x + b.w / 2 - tw / 2, b.y + roofH * .5 - 6, tw, 28, 8); g.fill(); g.fillStyle = '#fff'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText(b.name, b.x + b.w / 2, b.y + roofH * .5 + 8);
    if (b.ticker) { g.font = 'bold 13px monospace'; g.fillStyle = Math.floor(t / 600) % 2 ? '#2a9d8f' : '#e63946'; g.fillText(Math.floor(t / 600) % 2 ? 'GPU ▲ +12.4%' : 'GPU ▼ -8.7%', b.x + b.w / 2, b.y + roofH + 50); }
  }
  function rr(x, y, w, h, r) { g.beginPath(); g.moveTo(x + r, y); g.arcTo(x + w, y, x + w, y + h, r); g.arcTo(x + w, y + h, x, y + h, r); g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + w, y, r); g.closePath(); }
  function sprite(img, x, y, s, anchorY = .5) { if (!img.complete || !img.naturalWidth) return; const w = img.naturalWidth * s, h = img.naturalHeight * s; g.drawImage(img, x - w / 2, y - h * anchorY, w, h); }
  function chibi(key, x, y, h, bob, t) {
    const im = art(key); if (!im.complete || !im.naturalWidth) return; const s = h / im.naturalHeight; const w = im.naturalWidth * s;
    g.fillStyle = '#0004'; g.beginPath(); g.ellipse(x, y, w * .32, 6, 0, 0, 7); g.fill();
    g.imageSmoothingEnabled = !im.px; g.drawImage(im, x - w / 2, y - h - (bob ? Math.abs(Math.sin(t / 300)) * 3 : 0), w, h); g.imageSmoothingEnabled = true;
  }
  function drawPlayer(x, y, t) {
    const hair = PLOOK.hair[PLAYER.hair] ? PLOOK.hair[PLAYER.hair][1] : '#2a2433', cloth = PLOOK.cloth[PLAYER.cloth] ? PLOOK.cloth[PLAYER.cloth][1] : '#d0413a';
    const wk = P.moving ? Math.sin(P.walk) : 0, by = P.moving ? Math.abs(Math.sin(P.walk)) * 2 : 0;
    g.fillStyle = '#0005'; g.beginPath(); g.ellipse(x, y, 15, 6, 0, 0, 7); g.fill();
    g.lineWidth = 2.5; g.strokeStyle = '#1d1a24';
    // 腿
    g.fillStyle = '#3d3a4b'; rr(x - 9, y - 16 + wk * 3, 7, 14, 3); g.fill(); g.stroke(); rr(x + 2, y - 16 - wk * 3, 7, 14, 3); g.fill(); g.stroke();
    // 身体
    g.fillStyle = cloth; rr(x - 13, y - 36 - by, 26, 24, 9); g.fill(); g.stroke();
    // 头
    const hy = y - 52 - by;
    if (PLAYER.style === 1 && P.dir !== 'up') { g.fillStyle = hair; rr(x - 17, hy - 4, 34, 30, 10); g.fill(); g.stroke(); }
    g.fillStyle = '#ffdcc2'; g.beginPath(); g.arc(x, hy, 16, 0, 7); g.fill(); g.stroke();
    g.fillStyle = hair; g.beginPath();
    if (P.dir === 'up') { g.arc(x, hy, 16.5, 0, 7); g.fill(); g.stroke(); }
    else { g.arc(x, hy - 2, 16.5, Math.PI * 1.05, Math.PI * 1.95); g.closePath(); g.fill(); g.stroke(); }
    if (P.dir !== 'up') {
      const ex = P.dir === 'left' ? -5 : P.dir === 'right' ? 5 : 0; g.fillStyle = '#2a2030';
      if (P.dir !== 'right') { g.beginPath(); g.ellipse(x - 6 + ex, hy + 3, 2.2, 3.2, 0, 0, 7); g.fill(); }
      if (P.dir !== 'left') { g.beginPath(); g.ellipse(x + 6 + ex, hy + 3, 2.2, 3.2, 0, 0, 7); g.fill(); }
      g.fillStyle = '#f6a0a888'; g.beginPath(); g.arc(x - 10 + ex, hy + 8, 3, 0, 7); g.arc(x + 10 + ex, hy + 8, 3, 0, 7); g.fill();
    }
    g.font = 'bold 12px system-ui,"PingFang SC","WenQuanYi Zen Hei",sans-serif'; g.textAlign = 'center'; g.fillStyle = '#fff'; g.strokeStyle = '#0008'; g.lineWidth = 3; g.strokeText(PNAME(), x, y - 76); g.fillText(PNAME(), x, y - 76);
  }
  function beacon(x, y, t) {
    const p = (t % 1400) / 1400;
    g.strokeStyle = '#ffd166'; g.lineWidth = 4; g.globalAlpha = 1 - p; g.beginPath(); g.ellipse(x, y, 20 + p * 40, (20 + p * 40) * .4, 0, 0, 7); g.stroke(); g.globalAlpha = 1;
    const gr = g.createLinearGradient(0, y - 160, 0, y); gr.addColorStop(0, '#ffd16600'); gr.addColorStop(1, '#ffd16688'); g.fillStyle = gr; g.fillRect(x - 14, y - 160, 28, 160);
    const yy = y - 110 - Math.abs(Math.sin(t / 260)) * 12;
    g.fillStyle = '#ffd166'; g.strokeStyle = '#7a4a00'; g.lineWidth = 3; g.beginPath(); g.moveTo(x, yy + 26); g.lineTo(x - 14, yy + 6); g.lineTo(x + 14, yy + 6); g.closePath(); g.fill(); g.stroke();
    g.beginPath(); g.arc(x, yy - 6, 15, 0, 7); g.fill(); g.stroke(); g.fillStyle = '#7a4a00'; g.font = '900 20px system-ui,sans-serif'; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('!', x, yy - 5);
  }
  function arrowToward(tx, ty, vw, vh) {
    const sx = tx - camX, sy = ty - camY; if (sx > 30 && sx < vw - 30 && sy > 120 && sy < vh - 200) return;
    const cx = vw / 2, cy = vh / 2 - 40, a = Math.atan2(sy - cy, sx - cx); const R = Math.min(vw / 2 - 34, vh / 2 - 160);
    const x = cx + Math.cos(a) * R, y = cy + Math.sin(a) * R; g.save(); g.translate(x, y); g.rotate(a);
    g.fillStyle = '#ffd166'; g.strokeStyle = '#7a4a00'; g.lineWidth = 3; g.beginPath(); g.moveTo(18, 0); g.lineTo(-10, -14); g.lineTo(-4, 0); g.lineTo(-10, 14); g.closePath(); g.fill(); g.stroke(); g.restore();
  }
  function draw(t) {
    const vw = 390, vh = 844; if (!g) return;
    /* 有 3D（world3d.js）就画夜景城市；2D 画布只用来画指路箭头 */
    if (typeof W3D !== 'undefined' && window.THREE && !use2D) {
      if (!W3D.ready) { W3D.init(WORLD, $('map3d'), Math.min(innerWidth / vw, innerHeight / vh)).catch(e => { console.error(e); use2D = true; }); g.setTransform(dpr, 0, 0, dpr, 0, 0); g.fillStyle = '#070814'; g.fillRect(0, 0, vw, vh); return; }
      W3D.render(t, P); g.setTransform(dpr, 0, 0, dpr, 0, 0); g.clearRect(0, 0, vw, vh);
      const q = curQ(); if (q && !$('wApp').classList.contains('focus')) { const [sx, sy, sz] = W3D.toScreen(q.at.x, q.at.y); camX = 0; camY = 0; arrowToward(sz > 1 ? vw - sx : sx, sz > 1 ? vh * 2 : sy, vw, vh); }
      return;
    }
    g.setTransform(dpr, 0, 0, dpr, 0, 0);
    camX += (Math.max(0, Math.min(WW - vw, P.x - vw / 2)) - camX) * .15; camY += (Math.max(0, Math.min(WH - vh + 200, P.y - vh / 2 + 60)) - camY) * .15;
    g.save(); g.translate(-Math.round(camX), -Math.round(camY));
    if (!grassPat) { grassPat = makePattern('#4fbf6a', ['#45ad5e', '#5fd07a'], 60, 160); sandPat = makePattern('#f2d7a0', ['#e6c588', '#f8e6bf'], 40, 140); }
    g.fillStyle = grassPat; g.fillRect(camX - 10, camY - 10, vw + 20, vh + 20);
    // 区域地面
    g.fillStyle = '#2d8a4a55'; g.fillRect(0, 470, 440, 1090);                     // 丛林更暗
    g.fillStyle = '#ffffff1a'; g.fillRect(WALL.x, 780, WW - WALL.x, 780);         // 园区草坪
    g.fillStyle = sandPat; rr(250, 1530, 900, 440, 40); g.fill();                 // 交易所沙地
    g.fillStyle = '#5b8def22'; rr(440, 120, 520, 360, 30); g.fill();              // 发布会前场
    // 湖
    g.fillStyle = '#3d9be9'; g.beginPath(); g.ellipse(LAKE.x, LAKE.y, LAKE.rx, LAKE.ry, 0, 0, 7); g.fill(); g.strokeStyle = '#bde0fe'; g.lineWidth = 8; g.stroke();
    g.strokeStyle = '#ffffff55'; g.lineWidth = 3; for (let i = 0; i < 3; i++) { g.beginPath(); g.arc(LAKE.x - 60 + i * 50, LAKE.y - 20 + i * 20 + Math.sin(t / 700 + i) * 4, 18, Math.PI * 1.1, Math.PI * 1.9); g.stroke(); }
    ROADS.forEach(road);
    // 广场
    g.fillStyle = '#e9ecef'; g.beginPath(); g.arc(700, 1050, 200, 0, 7); g.fill(); g.strokeStyle = '#ced4da'; g.lineWidth = 10; g.stroke();
    g.strokeStyle = '#dee2e6'; g.lineWidth = 2; for (let r = 60; r < 200; r += 34) { g.beginPath(); g.arc(700, 1050, r, 0, 7); g.stroke(); }
    g.fillStyle = '#90e0ef'; g.beginPath(); g.arc(FOUNTAIN.x, FOUNTAIN.y, FOUNTAIN.r, 0, 7); g.fill(); g.strokeStyle = '#adb5bd'; g.lineWidth = 8; g.stroke();
    for (let i = 0; i < 8; i++) { const a = i / 8 * Math.PI * 2 + t / 900; g.fillStyle = '#ffffffaa'; g.beginPath(); g.arc(FOUNTAIN.x + Math.cos(a) * 18, FOUNTAIN.y + Math.sin(a) * 18 - 6, 4, 0, 7); g.fill(); }
    // 硅谷高墙
    const wallPart = (y1, y2) => { g.fillStyle = '#6c757d'; g.fillRect(WALL.x - 14, y1, 28, y2 - y1); g.fillStyle = '#adb5bd'; g.fillRect(WALL.x - 14, y1, 28, 8); };
    wallPart(WALL.y1, WALL.gap[0]); wallPart(WALL.gap[1], WALL.y2);
    // 需要按 y 排序的东西
    const items = [];
    TREES.forEach(tr => items.push([tr.y + 20, () => sprite(IMG[tr.img], tr.x, tr.y, tr.s)]));
    PROPS.forEach(p => items.push([p.y + 10, () => sprite(IMG[p.img], p.x, p.y, p.s)]));
    BUILD.forEach(b => items.push([b.y + b.h, () => building(b, t)]));
    const q = curQ(); const qn = q && q.npc;
    NPCS.forEach(n => {
      if (n.hideAfter && qi() > n.hideAfter) return; if (n.art && S.party.some(m => m.key === n.art)) return;
      if (n.id === 'rival') { if (qn === 'rival') { const foe = FLAGS.starter === 'doubao' ? 'qianwen' : 'doubao'; items.push([n.y, () => chibi(foe, n.x, n.y, 70, true, t)]); } return; }
      if (n.id === 'deepseek' && qn !== 'deepseek') return;
      items.push([n.y, () => { chibi(n.art, n.x, n.y, 62, true, t); if (n.lines) { g.fillStyle = '#fff'; g.strokeStyle = '#0006'; g.lineWidth = 2; rr(n.x - 14, n.y - 92, 28, 18, 9); g.fill(); g.stroke(); g.fillStyle = '#555'; g.font = 'bold 12px sans-serif'; g.textAlign = 'center'; g.fillText('…', n.x, n.y - 82); } }]);
    });
    MOBS.forEach(m => { if (mobOn(m)) items.push([m.y, () => chibi(m.key, m.x, m.y, 48, true, t)]); });
    // Boss 站在门口
    if (q && q.boss) { const b = BOSSES.find(x => x.id === q.boss); if (b) items.push([q.at.y + 30, () => chibi(b.key, q.at.x + 46, q.at.y + 30, 64, true, t)]); }
    // 跟随伙伴
    const lead = FLAGS.starter && S.party[0]; if (lead && P.trail.length > 12) { const [fx, fy] = P.trail[P.trail.length - 12]; items.push([fy, () => chibi(lead.art, fx - 4, fy, 46, P.moving, t)]); }
    else if (lead) items.push([P.y - 1, () => chibi(lead.art, P.x - 34, P.y - 4, 46, false, t)]);
    items.push([P.y, () => drawPlayer(P.x, P.y, t)]);
    items.sort((a, b) => a[0] - b[0]).forEach(i => i[1]());
    if (q) beacon(q.at.x, q.at.y, t);
    g.restore();
    if (q) arrowToward(q.at.x, q.at.y, vw, vh);
  }
  function loop(now) {
    const dt = Math.min(.05, (now - last) / 1000 || 0); last = now;
    if (SCENE === 'map' && cv) { mobTick(dt, now); step(dt); draw(now); }
    const tt = $('wToast'); if (tt && toastT && now > toastT) { tt.className = ''; toastT = 0; }
    requestAnimationFrame(loop);
  }
  function fit() { const a = $('wApp'); if (!a) return; const s = Math.min(innerWidth / 390, innerHeight / 844); a.style.transform = `scale(${s})`; dpr = Math.min(3, (window.devicePixelRatio || 1) * s); if (cv) { cv.width = 390 * dpr; cv.height = 844 * dpr; } }
  function init() {
    if (cv) return; cv = $('mapCv'); g = cv.getContext('2d'); addEventListener('resize', fit); fit(); wirePad(); hookEnding(); loadParty(); questUI(); wireSide(); requestAnimationFrame(loop);
  }
  const WORLD = { WW, WH, ROADS, BUILD, BLOCKS, DOOR, WALL, LAKE, FOUNTAIN, TREES, PROPS, NPCS, LAMPS, MOBS, mobOn, curQ, qi };
  return {
    spawn, toast, init, questUI, saveParty, loadParty, _world: WORLD,
    show() { init(); fit(); questUI(); lastRegion = ''; },
    /* 调试/测试用 */ _P: P, _Q: Q, _mobs: MOBS, _run: runQuest, _talk: talk,
  };
})();
