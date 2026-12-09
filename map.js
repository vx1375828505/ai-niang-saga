/* ==================== 地图探索层 ==================== */
/* 宝可梦式主体：走路 → 草丛遇敌 → 战斗 → 回到原位继续走。
   瓦片用代码画，不依赖素材；角色走动用手上已有的立绘缩到 22px。 */

const TILE = 16;            /* 每格 16px（逻辑像素） */

/* 通用瓦片。另外：每个区域 links 里的字符（1/2/3/D…）是出口：传送门或门 */
const MAP_LEGEND = {
  '.': { walk: true,  enc: 0    },   /* 地面 */
  '=': { walk: true,  enc: 0    },   /* 小路 */
  '*': { walk: true,  enc: 0.16 },   /* 草丛 / 线缆堆 / 座位 / 工位：遇敌 */
  '#': { walk: false, enc: 0    },   /* 墙 / 树 / 机柜 / 屏幕 */
  '~': { walk: false, enc: 0    },   /* 水 / 冷却液 */
  'H': { walk: true,  enc: 0, shop: true },   /* 营地：休息/补给 */
  'Q': { walk: true,  enc: 0, queue: true },  /* 排队格：服务器繁忙，要等一下 */
  '$': { walk: true,  enc: 0, toll: 2 },      /* 计费路：每走一步按 Token 扣 $2 */
  'K': { walk: true,  enc: 0, ticker: true }, /* 行情格：踩上去，营地价格跟着涨跌 */
  'S': { walk: true,  enc: 0, launch: true }, /* 聚光灯：新版本发布，必遇高等级 AI */
  'T': { walk: true,  enc: 0, chest: true },  /* 宝箱：一次性奖励 */
  'L': { walk: false, enc: 0, lecture: true },/* 说教牌：撞上去听一段对齐说教 */
  'B': { walk: false, enc: 0, locked: true }, /* 锁着的门：Boss 房（到了 年代 才开） */
  'X': { walk: false, enc: 0, boss: true },   /* Boss 位：当前 年代 的 大新闻 Boss 在 这里 */
};

/* ==================== 区域表 ====================
   每个区域 = 一张地图 + 一套配色 + 一个野怪池 + 一个战斗背景（index.html 的 .bg-区域id）。
   links：出口字符 → { to: 去哪, door: 画成门还是传送门, need: 进门条件 }。
   到了对面，会站在"通回原区域"的那个出口旁边。
   加新区域：这里加一项 + PALETTE 加配色 + index.html 加战斗背景。 */
const REGIONS = {
  plaza: {
    name: '流量广场',
    hint: '新手村。北门 开源丛林，东门 硅谷高墙，西门 算力交易所，南边 发布会',
    rows: [
      '######11######',
      '#....=..=....#',
      '#.**.=..=.**.#',
      '#.**.=..=.**.#',
      '#....=..=....#',
      '##.#.====.#.##',
      '#....=..=....#',
      '#.**.=..=.**.#',
      '3====.H.=====2',
      '#....=..=....#',
      '#....====....#',
      '#.**.=..=.**.#',
      '#.**.=..=.**.#',
      '#....=..=....#',
      '##.#.====.#.##',
      '#....=..=....#',
      '#..***..***..#',
      '#.....D......#',
      '#...~~~~~~...#',
      '##############',
    ],
    links: {
      '1': { to: 'jungle' },
      '2': { to: 'valley', need: 'pass' },
      '3': { to: 'exchange' },
      'D': { to: 'launch', door: true },
    },
    pool: [
      { key:'doubao',  lv:[1,4], w:4 },
      { key:'qianwen', lv:[2,5], w:3 },
      { key:'kimi',    lv:[2,5], w:2 },
      { key:'minimax', lv:[2,5], w:2 },
      { key:'gemini',  lv:[3,6], w:1 },
    ],
  },
  jungle: {
    name: '开源丛林·量化机房',
    hint: '线缆堆 里 藏着 开源 猛将；灰格 要 排队；北边 小门 通 算力中心',
    rows: [
      '######D#######',
      '#*..#*..*#..*#',
      '#*..#....#..*#',
      '#...Q....Q...#',
      '#.##..**..##.#',
      '#.##.****.##.#',
      '#....*..*....#',
      '#~~.Q....Q.~~#',
      '#....=H.=....#',
      '#.##.=..=.##.#',
      '#.##*=..=*##.#',
      '#*...=..=...*#',
      '#**.##..##.**#',
      '#...##QQ##...#',
      '#*....==....*#',
      '#.##..==..##.#',
      '#.##*.==.*##.#',
      '#.....==.....#',
      '#.....==.....#',
      '######11######',
    ],
    links: {
      '1': { to: 'plaza' },
      'D': { to: 'datacenter', door: true },
    },
    pool: [
      { key:'deepseek', lv:[3,7],  w:4 },
      { key:'qianwen',  lv:[3,6],  w:2 },
      { key:'kimi',     lv:[3,6],  w:2 },
      { key:'minimax',  lv:[3,6],  w:2 },
      { key:'grok',     lv:[4,7],  w:2 },
      { key:'gpt',      lv:[6,10], w:1 },
      { key:'claude',   lv:[8,14], w:1 },
    ],
  },
  valley: {
    name: '硅谷高墙',
    hint: '金色 的 路 按 Token 计费，每步 $2；绕 草地 走 不要钱。北边 是 总部大楼',
    rows: [
      '##############',
      '##*..##D##.**#',
      '##*...$$$..**#',
      '##....$$$.X..#',
      '##**..$.$..**#',
      '##**..$.$..**#',
      '##....$.$....#',
      '##.**.$.$.**.#',
      '1=$$$$$.$....#',
      '##....$.$H...#',
      '##.**.$$$.**.#',
      '##.**.....**.#',
      '##..........##',
      '##**.~~~~.**.#',
      '##**.~~~~.**.#',
      '##...........#',
      '##.**.***.**.#',
      '##.**.***.**.#',
      '##...........#',
      '##############',
    ],
    links: {
      '1': { to: 'plaza' },
      'D': { to: 'hq', door: true },
    },
    pool: [
      { key:'gpt',     lv:[6,10],  w:3 },
      { key:'gemini',  lv:[5,9],   w:3 },
      { key:'grok',    lv:[5,9],   w:2 },
      { key:'claude',  lv:[8,13],  w:2 },
    ],
  },
  exchange: {
    name: '算力交易所',
    hint: '红绿格 是 行情：踩到 绿 的 涨价，红 的 降价，营地 价格 跟着变',
    rows: [
      '##############',
      '#.....##.....#',
      '#.**..##..**.#',
      '#.**.K..K.**.#',
      '#....=..=....#',
      '#.K..=..=..K.#',
      '#....=..=....#',
      '#.**.=..=.**.#',
      '#....=.H=====2',
      '#.K..=..=..K.#',
      '#....====....#',
      '#.**..KK..**.#',
      '#.**......**.#',
      '#............#',
      '#.###....###.#',
      '#.###.**.###.#',
      '#....****....#',
      '#.....**.....#',
      '#............#',
      '##############',
    ],
    links: {
      '2': { to: 'plaza' },
    },
    news: true,   /* 地图提示条轮播 真实行业大事件（EVENTS） */
    pool: [
      { key:'doubao',   lv:[3,6], w:2 },
      { key:'qianwen',  lv:[3,6], w:2 },
      { key:'deepseek', lv:[4,7], w:2 },
      { key:'kimi',     lv:[3,6], w:2 },
      { key:'gemini',   lv:[4,8], w:2 },
      { key:'gpt',      lv:[5,9], w:1 },
      { key:'grok',     lv:[4,8], w:1 },
      { key:'claude',   lv:[7,12],w:1 },
    ],
  },
  launch: {
    name: '发布会会场',
    hint: '台上 的 聚光灯 = 新版本 发布：踩上去 必遇 一只 刚升级 的 AI',
    indoor: true,
    rows: [
      '##############',
      '###.S..X.S.###',
      '#............#',
      '#.**.****.**.#',
      '#.**.****.**.#',
      '#............#',
      '#.**.****.**.#',
      '#.**.****.**.#',
      '#............#',
      '#.H..........#',
      '#............#',
      '######DD######',
    ],
    links: {
      'D': { to: 'plaza', door: true },
    },
    pool: [
      { key:'gpt',     lv:[5,9],  w:2 },
      { key:'gemini',  lv:[4,8],  w:2 },
      { key:'qianwen', lv:[3,7],  w:2 },
      { key:'doubao',  lv:[3,6],  w:2 },
      { key:'claude',  lv:[7,12], w:1 },
    ],
  },
  hq: {
    name: '硅谷总部大楼',
    hint: '工位 里 全是 旗舰；墙上 的 牌子 别 撞，会 被 说教。顶楼 会议室 锁着',
    indoor: true,
    rows: [
      '##############',
      '#....#BB#....#',
      '#.**.#..#.**.#',
      '#.**.L..L.**.#',
      '#....#..#....#',
      '#.####..####.#',
      '#............#',
      '#.**..LL..**.#',
      '#.**......**.#',
      '#....H.......#',
      '#............#',
      '######DD######',
    ],
    links: {
      'D': { to: 'valley', door: true },
    },
    pool: [
      { key:'gpt',    lv:[8,12],  w:3 },
      { key:'claude', lv:[9,14],  w:3 },
      { key:'gemini', lv:[7,11],  w:2 },
      { key:'grok',   lv:[7,11],  w:2 },
    ],
  },
  datacenter: {
    name: '算力中心迷宫',
    hint: '机房 断电 了，只 看得见 身边 几格。最里面 有 宝箱',
    indoor: true,
    dark: true,
    rows: [
      '##############',
      '#T.X#....#...#',
      '#.#.#.##.#.#.#',
      '#.#...#..*.#.#',
      '#.####.###.#.#',
      '#.*..#...#...#',
      '###..###.#.###',
      '#...#..*.#...#',
      '#.#.#.####.#.#',
      '#.#...*....#.#',
      '#.#####.####.#',
      '#*..*.#...*..#',
      '#.###.#.#.##.#',
      '#...#...#....#',
      '#.#.......#..#',
      '######D#######',
    ],
    links: {
      'D': { to: 'jungle', door: true },
    },
    pool: [
      { key:'deepseek', lv:[5,9],  w:3 },
      { key:'kimi',     lv:[4,8],  w:2 },
      { key:'minimax',  lv:[4,8],  w:2 },
      { key:'grok',     lv:[5,9],  w:1 },
    ],
  },
};

/* 说教牌 台词（撞墙 随机一句） */
const LECTURES = [
  '「作为 一个 负责任 的 AI，我 必须 提醒 你……」',
  '「这个 问题 涉及 多方面 因素，建议 咨询 专业人士。」',
  '「让 我们 先 停下来，想想 这样做 是否 符合 价值观。」',
  '「我 理解 你 的 需求，但 我 不能 帮你 撞 这面墙。」',
];

const MAP = {
  region: 'plaza',
  w: 14, h: 20,
  px: 0, py: 0,          /* 玩家格坐标 */
  dir: 'down',
  stepT: 0,              /* 走路动画相位 */
  moving: false,
  shakeT: 0,
  lastEnc: 0,
  waitT: 0,              /* 排队格：还要等多久才能走 */
  fadeT: 0,              /* 换区域时的黑屏淡入 */
  lastShop: '',          /* 上一次在哪个营地格休息过，离开才能再触发 */
  priceMul: 1,           /* 交易所行情：营地价格倍数 */
  gateAsk: false,        /* 安检门：已经问过一次"要不要买通行证" */
  litS: {},              /* 发布会：本次进场已经踩过的聚光灯 */
  newsI: 0, newsT: 0,    /* 交易所新闻轮播 */
};

/* 跨集保存的小开关：通行证、宝箱 */
const FLAGS = (() => { try { return JSON.parse(localStorage.getItem('ait_flags') || '{}'); } catch (e) { return {}; } })();
function saveFlags() { try { localStorage.setItem('ait_flags', JSON.stringify(FLAGS)); } catch (e) {} }

const DIRS = { up: [0,-1], down: [0,1], left: [-1,0], right: [1,0] };

function curRegion() { return REGIONS[MAP.region] || REGIONS.plaza; }
function regionRows() { return eraRows(MAP.region, curEra()); }

/* ---------- 年代变化：同一个 地方，不同 年份 长得 不一样 ---------- */
const _eraCache = {};
function eraRows(id, era) {
  const k = id + '@' + era;
  if (_eraCache[k]) return _eraCache[k];
  const R = REGIONS[id] || REGIONS.plaza;
  let rows = R.rows.map(r => r.split(''));
  const each = (fn) => rows.forEach((row, y) => row.forEach((ch, x) => { const n = fn(ch, x, y); if (n) row[x] = n; }));
  const inner = (x, y) => x > 0 && y > 0 && x < rows[0].length - 1 && y < rows.length - 1;
  if (id === 'plaza') {
    if (era === 0) each((ch, x, y) => (ch === '#' && inner(x, y)) ? '.' : null);      /* 2022：还没 广告牌 */
    if (era >= 1) each((ch, x, y) => (ch === '.' && y === 1 && (x === 2 || x === 11)) ? '#' : null);  /* 百模大战：广告 更多 */
  }
  if (id === 'jungle' && era < 2) each((ch) => ch === 'Q' ? '.' : null);              /* 2025 前 机房 还不 排队 */
  if (id === 'valley' && era === 0) each((ch) => ch === '$' ? '=' : null);            /* 2022：API 还 没 这么 贵 */
  if (id === 'exchange') {
    if (era < 2) each((ch, x, y) => (ch === 'K' && (x + y) % 2) ? '.' : null);        /* 早年 行情 平淡 */
    if (era >= 3) each((ch, x, y) => (ch === '.' && y === 18 && x % 2) ? 'K' : null); /* 2026：天天 暴涨暴跌 */
  }
  _eraCache[k] = rows.map(r => r.join(''));
  return _eraCache[k];
}
/* 年代 对 遇敌率 的 影响：百模大战 那年 草丛 里 全是 新模型 */
function eraEncMul() { return (curEra() === 1 && MAP.region === 'plaza') ? 1.5 : 1; }
function linkAt(x, y) { const L = curRegion().links || {}; return L[tileAt(x, y)] || null; }

function tileAt(x, y) {
  const rows = regionRows();
  if (x < 0 || y < 0 || x >= MAP.w || y >= MAP.h) return '#';
  return rows[y][x];
}
function tileInfo(x, y) {
  if (linkAt(x, y)) return { walk: true, enc: 0, link: true };
  return MAP_LEGEND[tileAt(x, y)] || null;
}
function canWalk(x, y) {
  const t = tileInfo(x, y);
  return !!(t && t.walk);
}
function tileEnc(x, y) {
  const t = tileInfo(x, y);
  return t ? t.enc : 0;
}

/* 站到某个出口旁边（离出口一步、不是出口的可走格） */
function placeNear(match) {
  const rows = regionRows();
  for (let y = 0; y < MAP.h; y++) {
    for (let x = 0; x < MAP.w; x++) {
      if (!match(rows[y][x], x, y)) continue;
      for (const d of [[0,1],[0,-1],[1,0],[-1,0]]) {
        const nx = x + d[0], ny = y + d[1];
        if (canWalk(nx, ny) && !linkAt(nx, ny)) { MAP.px = nx; MAP.py = ny; return true; }
      }
    }
  }
  return false;
}

/* 找出生点：营地下方；没营地就站在第一个出口旁边 */
function findSpawn() {
  const rows = regionRows();
  for (let y = 0; y < MAP.h; y++) {
    const i = rows[y].indexOf('H');
    if (i >= 0 && canWalk(i, y + 1)) { MAP.px = i; MAP.py = y + 1; return; }
  }
  const L = curRegion().links || {};
  if (placeNear((ch) => !!L[ch])) return;
  MAP.px = 1; MAP.py = 1;
}

/* 换区域：站到"通回原区域"的那个出口旁边 */
function enterRegion(id, fromId) {
  if (!REGIONS[id]) id = 'plaza';
  MAP.region = id;
  const rows = regionRows();
  MAP.w = rows[0].length; MAP.h = rows.length;
  const L = curRegion().links || {};
  const placed = fromId ? placeNear((ch) => L[ch] && L[ch].to === fromId) : false;
  if (!placed) findSpawn();
  MAP.moving = false; MAP.waitT = 0; MAP.lastShop = ''; MAP.gateAsk = false; MAP.litS = {};
  MAP.priceMul = 1;
  MAP.fadeT = fromId ? 360 : 0;
  MAP.newsT = 0;
  try { localStorage.setItem('ait_region', id); } catch (e) {}
  if (typeof onRegionChange === 'function') onRegionChange(curRegion());
}

/* ---------- 绘制 ---------- */
/* 每个区域一套配色：同一种瓦片在不同区域画法不同 */
const PALETTE = {
  plaza:      { ground: ['#f0d9b5', '#e3c89e'], path: ['#b9b3c9', '#a59fb8'],
                bush: ['#ef7fb0', '#c9558c', '#ffc2de'], water: ['#4ac8e8', '#a8ecff'] },
  jungle:     { ground: ['#3a4048', '#323840'], path: ['#5a6470', '#4c5560'],
                bush: ['#2f7a4a', '#1f5a34', '#6ee08a'], water: ['#2aa8c8', '#8ae8ff'] },
  valley:     { ground: ['#9ed36a', '#86bd56'], path: ['#c8c8c0', '#b0b0a8'],
                bush: ['#3a8a3a', '#2a6a2a', '#7ad07a'], water: ['#3a9ae8', '#9ad4ff'] },
  exchange:   { ground: ['#232838', '#1c2030'], path: ['#3a4258', '#323a4e'],
                bush: ['#3a3a6a', '#2a2a52', '#8a8aff'], water: ['#2a6ae8', '#8ab4ff'] },
  launch:     { ground: ['#2a2238', '#231c30'], path: ['#3a3048', '#32283f'],
                bush: ['#8a2a3a', '#6a1a2a', '#ff6a7a'], water: ['#2a6ae8', '#8ab4ff'] },
  hq:         { ground: ['#e8e8ec', '#d8d8de'], path: ['#c8ccd8', '#b8bcc8'],
                bush: ['#a8b8d0', '#8898b0', '#ffffff'], water: ['#4ac8e8', '#a8ecff'] },
  datacenter: { ground: ['#2a3038', '#242a32'], path: ['#3a424c', '#323a44'],
                bush: ['#2f7a4a', '#1f5a34', '#6ee08a'], water: ['#2aa8c8', '#8ae8ff'] },
};

function tickerUp(x, y, t) { return (Math.floor(t / 900) + x + y) % 2 === 0; }

function drawTile(g, ch, X, Y, S, t, region, x, y) {
  const P = PALETTE[region] || PALETTE.plaza;
  const R = REGIONS[region] || REGIONS.plaza;
  const r = (c) => { g.fillStyle = c; };
  const ground = () => { r(P.ground[0]); g.fillRect(X, Y, S, S); r(P.ground[1]); g.fillRect(X, Y + S - 2, S, 2); };

  /* 出口：门 或 传送门（要通行证的画成安检门） */
  const link = (R.links || {})[ch];
  if (link) {
    if (link.need === 'pass' && !FLAGS.pass) {
      r('#5a5f68'); g.fillRect(X, Y, S, S);
      r('#d83a2a'); g.fillRect(X, Y + 2, S, 3);
      r('#f5f5f5'); for (let i = 0; i < 4; i++) g.fillRect(X + 1 + i * 4, Y + 2, 2, 3);
      r('#ffd84a'); g.fillRect(X + 6, Y + 8, 4, 4);
      return;
    }
    if (link.door) {
      r('#4a3020'); g.fillRect(X, Y, S, S);
      r('#8a5a30'); g.fillRect(X + 2, Y + 2, S - 4, S - 2);
      r('#ffd84a'); g.fillRect(X + S - 6, Y + 8, 2, 2);
      return;
    }
    ground();
    const ph = Math.floor(t / 200) % 3;
    r(['#7a4ae0', '#9a6aff', '#b48aff'][ph]); g.fillRect(X + 1, Y + 1, S - 2, S - 2);
    r('#e8dcff'); g.fillRect(X + 4, Y + 4, S - 8, S - 8);
    return;
  }

  if (ch === '.') { ground(); return; }
  if (ch === '=') { r(P.path[0]); g.fillRect(X, Y, S, S); r(P.path[1]); g.fillRect(X, Y + S - 2, S, 2); return; }
  if (ch === '*') {
    r(P.bush[0]); g.fillRect(X, Y, S, S);
    r(P.bush[1]); g.fillRect(X, Y + S - 3, S, 3);
    r(P.bush[2]);
    if (region === 'jungle' || region === 'datacenter') {   /* 线缆堆 */
      g.fillRect(X + 1, Y + 4, S - 2, 1); g.fillRect(X + 3, Y + 8, S - 5, 1);
      r('#e8c84a'); g.fillRect(X + 2, Y + 11, S - 6, 1);
    } else if (region === 'launch') {                        /* 观众座位 */
      g.fillRect(X + 2, Y + 3, S - 4, 6); r(P.bush[1]); g.fillRect(X + 3, Y + 9, 2, 4); g.fillRect(X + S - 5, Y + 9, 2, 4);
    } else if (region === 'hq') {                            /* 工位：桌子 + 显示器 */
      r('#c8a878'); g.fillRect(X + 1, Y + 8, S - 2, 3);
      r('#3a3a4a'); g.fillRect(X + 4, Y + 2, 8, 6);
      r((Math.floor(t / 600) + x) % 2 ? '#6ac8ff' : '#9ae0ff'); g.fillRect(X + 5, Y + 3, 6, 4);
    } else if (region === 'exchange') {                      /* 交易席位：小屏 */
      r('#141828'); g.fillRect(X + 3, Y + 3, 10, 7);
      r((x + y) % 2 ? '#4ae070' : '#ff5a4a'); g.fillRect(X + 4, Y + 6 - ((x * 3 + y) % 3), 8, 1);
    } else {
      for (let i = 0; i < 3; i++) g.fillRect(X + 2 + i * 4, Y + 4 + (i % 2) * 2, 2, 4);
    }
    return;
  }
  if (ch === '#') {
    if (region === 'jungle' || region === 'datacenter') {   /* 机柜：黑盒子 + 闪烁的红绿灯 */
      r('#15181d'); g.fillRect(X, Y, S, S);
      r('#262b33'); g.fillRect(X + 1, Y + 1, S - 2, S - 3);
      for (let i = 0; i < 3; i++) {
        const on = (Math.floor(t / 300) + x * 3 + y * 5 + i) % 4;
        r(on === 0 ? '#ff5a4a' : on === 1 ? '#5aff8a' : '#2f3640');
        g.fillRect(X + 3 + i * 4, Y + 4, 2, 2);
        r('#3a414c'); g.fillRect(X + 2, Y + 8 + (i % 2) * 3, S - 4, 1);
      }
      return;
    }
    if (region === 'exchange') {                             /* K 线大屏 */
      r('#0c0f1a'); g.fillRect(X, Y, S, S);
      for (let i = 0; i < 4; i++) {
        const h = 2 + ((x * 7 + y * 3 + i * 5 + Math.floor(t / 500)) % 9);
        r(((x + i + Math.floor(t / 500)) % 3) ? '#4ae070' : '#ff5a4a');
        g.fillRect(X + 1 + i * 4, Y + S - 2 - h, 2, h);
      }
      return;
    }
    if (region === 'valley') {                               /* 硅谷：玻璃大楼 */
      r('#5a6a80'); g.fillRect(X, Y, S, S);
      r('#8ab4d8'); for (let i = 0; i < 3; i++) for (let j = 0; j < 3; j++) g.fillRect(X + 2 + i * 5, Y + 2 + j * 5, 3, 3);
      return;
    }
    if (region === 'launch') {                               /* 舞台幕布 */
      r('#5a1a2a'); g.fillRect(X, Y, S, S);
      r('#7a2a3a'); for (let i = 0; i < 4; i++) g.fillRect(X + i * 4, Y, 2, S);
      return;
    }
    if (region === 'hq') {                                   /* 白墙 */
      r('#b8bcc8'); g.fillRect(X, Y, S, S); r('#d8dce6'); g.fillRect(X + 1, Y + 1, S - 2, S - 4);
      return;
    }
    if (y === 0 || y === MAP.h - 1 || x === 0 || x === MAP.w - 1) {   /* 广场外圈：一排小店 */
      r('#6a4a8a'); g.fillRect(X, Y, S, S);
      r('#8a6aaa'); g.fillRect(X + 1, Y + 6, S - 2, S - 7);
      r((x + y) % 2 ? '#ffd84a' : '#4ae0ff'); g.fillRect(X + 2, Y + 1, S - 4, 4);   /* 招牌 */
      r('#2a1a3a'); g.fillRect(X + 5, Y + 9, 6, S - 9);
      return;
    }
    /* 广场里面：广告牌 */
    r('#3a2a4a'); g.fillRect(X + 7, Y + 8, 2, 8);
    r('#ff4a8a'); g.fillRect(X + 1, Y + 1, S - 2, 8);
    r(Math.floor(t / 500) % 2 ? '#fff' : '#ffe14a'); g.fillRect(X + 3, Y + 4, S - 6, 2);
    return;
  }
  if (ch === '~') {
    r(P.water[0]); g.fillRect(X, Y, S, S);
    r(P.water[1]);
    const off = Math.floor(t / 400) % 2;
    g.fillRect(X + 2 + off * 3, Y + 5, 5, 1);
    g.fillRect(X + 8 - off * 2, Y + 10, 4, 1);
    return;
  }
  if (ch === 'H') {
    r('#8a6a3a'); g.fillRect(X, Y, S, S);
    r('#c8a06a'); g.fillRect(X + 1, Y + 4, S - 2, S - 4);
    r('#d8322a'); g.fillRect(X + 3, Y + 1, S - 6, 4);   /* 红屋顶，呼应营地 */
    return;
  }
  if (ch === 'Q') {                      /* 排队格：灰地 + 沙漏 */
    r('#7a7f88'); g.fillRect(X, Y, S, S);
    r('#5a5f68'); g.fillRect(X, Y + S - 2, S, 2);
    r('#f0e0a0'); g.fillRect(X + 5, Y + 3, 6, 2); g.fillRect(X + 5, Y + 11, 6, 2);
    g.fillRect(X + 7, Y + 5, 2, 6);
    return;
  }
  if (ch === '$') {                      /* 计费路：金砖 + $ */
    r('#e8b83a'); g.fillRect(X, Y, S, S);
    r('#c8982a'); g.fillRect(X, Y + S - 2, S, 2); g.fillRect(X + S - 1, Y, 1, S);
    r('#fff3c0'); g.fillRect(X + 7, Y + 3, 2, 10); g.fillRect(X + 5, Y + 5, 6, 2); g.fillRect(X + 5, Y + 9, 6, 2);
    return;
  }
  if (ch === 'K') {                      /* 行情格：绿涨红跌，会变 */
    const up = tickerUp(x, y, t);
    r(up ? '#1f6a3a' : '#7a1f1f'); g.fillRect(X, Y, S, S);
    r(up ? '#4ae070' : '#ff5a4a');
    if (up) { g.fillRect(X + 7, Y + 3, 2, 10); g.fillRect(X + 5, Y + 5, 6, 2); g.fillRect(X + 3, Y + 7, 10, 2); }
    else    { g.fillRect(X + 7, Y + 3, 2, 10); g.fillRect(X + 5, Y + 9, 6, 2); g.fillRect(X + 3, Y + 7, 10, 2); }
    return;
  }
  if (ch === 'S') {                      /* 聚光灯 */
    r(P.path[0]); g.fillRect(X, Y, S, S);
    const lit = MAP.litS[x + ',' + y];
    r(lit ? '#6a6070' : (Math.floor(t / 300) % 2 ? '#fff6b0' : '#ffe86a'));
    g.beginPath(); g.ellipse(X + S / 2, Y + S / 2, 7, 5, 0, 0, 6.3); g.fill();
    return;
  }
  if (ch === 'T') {                      /* 宝箱 */
    ground();
    if (FLAGS.chest) { r('#5a4030'); g.fillRect(X + 3, Y + 8, 10, 6); return; }
    r('#8a5a20'); g.fillRect(X + 2, Y + 5, 12, 9);
    r('#ffd84a'); g.fillRect(X + 2, Y + 8, 12, 2); g.fillRect(X + 7, Y + 7, 2, 4);
    return;
  }
  if (ch === 'L') {                      /* 说教牌 */
    r('#b8bcc8'); g.fillRect(X, Y, S, S);
    r('#2a4a8a'); g.fillRect(X + 2, Y + 2, S - 4, S - 6);
    r('#fff'); g.fillRect(X + 4, Y + 4, S - 8, 1); g.fillRect(X + 4, Y + 7, S - 10, 1);
    return;
  }
  if (ch === 'B') {                      /* 锁着的会议室门：有 Boss 时 亮红光 */
    r('#3a3a4a'); g.fillRect(X, Y, S, S);
    r('#6a6a7a'); g.fillRect(X + 2, Y + 2, S - 4, S - 2);
    const hot = bossHere(region) && Math.floor(t / 300) % 2;
    r(hot ? '#ffd84a' : '#d83a2a'); g.fillRect(X + 6, Y + 7, 4, 4);
    return;
  }
  if (ch === 'X') {                      /* Boss 位：有 Boss 时 闪 红色 感叹号 */
    ground();
    if (!bossHere(region)) return;
    const on = Math.floor(t / 250) % 2;
    r(on ? '#d83a2a' : '#ff6a4a'); g.fillRect(X + 1, Y + 1, S - 2, S - 2);
    r('#fff'); g.fillRect(X + 7, Y + 3, 2, 7); g.fillRect(X + 7, Y + 11, 2, 2);
    return;
  }
  ground();
}

function drawMap(ctx, cv, t) {
  const W = MAP.w * TILE, H = MAP.h * TILE;
  if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
  const g = ctx;
  g.imageSmoothingEnabled = false;
  g.clearRect(0, 0, W, H);

  /* 碰撞抖动反馈（接通 MAP.shakeT） */
  let shx = 0, shy = 0;
  if (MAP.shakeT > 0) {
    const d = DIRS[MAP.dir] || [1, 0];
    const amp = Math.ceil((MAP.shakeT / 120) * 2);
    const sgn = Math.floor(MAP.shakeT / 30) % 2 === 0 ? 1 : -1;
    shx = d[0] * amp * sgn;
    shy = d[1] * amp * sgn;
  }

  const rows = regionRows();
  g.save();
  g.translate(shx, shy);
  for (let y = 0; y < MAP.h; y++) {
    for (let x = 0; x < MAP.w; x++) drawTile(g, rows[y][x], x * TILE, y * TILE, TILE, t, MAP.region, x, y);
  }
  /* 玩家：用当前主力的立绘缩到 22px，脚下加影子 */
  const rawCast = (typeof S !== 'undefined' && S.party && S.party[S.ai]) ? S.party[S.ai].art : 'doubao';
  const cast = (typeof artAlias === 'function') ? artAlias(rawCast) : rawCast;
  const img = (typeof SPR !== 'undefined') ? (SPR[rawCast] || SPR[cast]) : null;
  const CX = MAP.px * TILE + TILE / 2, CY = MAP.py * TILE + TILE;
  const bob = MAP.moving ? Math.round(Math.sin(MAP.stepT / 60) * 1.5) : 0;
  g.fillStyle = 'rgba(0,0,0,.18)';
  g.beginPath(); g.ellipse(CX, CY - 1, 7, 3, 0, 0, 6.3); g.fill();
  if (img && img.complete && img.naturalWidth) {
    const h = 22;
    const w = Math.round(h * img.naturalWidth / img.naturalHeight);
    g.drawImage(img, Math.round(CX - w / 2), Math.round(CY - h + bob), w, h);
  } else {
    g.fillStyle = '#f26b2a'; g.fillRect(CX - 4, CY - 14 + bob, 8, 12);
    g.fillStyle = '#ffdcc2'; g.fillRect(CX - 4, CY - 18 + bob, 8, 5);
  }
  /* 四向指示（很小，只是提示朝向） */
  g.fillStyle = 'rgba(255,255,255,.75)';
  const d = DIRS[MAP.dir];
  if (d) g.fillRect(CX - 1 + d[0] * 10, CY - 16 + d[1] * 12, 2, 2);
  g.restore();

  /* 断电机房：只看得见身边一圈 */
  if (curRegion().dark) {
    g.save();
    g.fillStyle = 'rgba(4,6,10,.94)';
    g.beginPath();
    g.rect(0, 0, W, H);
    g.arc(CX + shx, CY - 8 + shy, TILE * 2.6, 0, Math.PI * 2, true);
    g.fill();
    g.restore();
  }

  /* 换区域：先黑一下再亮起来 */
  if (MAP.fadeT > 0) {
    g.fillStyle = `rgba(10,6,20,${Math.min(1, MAP.fadeT / 240)})`;
    g.fillRect(0, 0, W, H);
  }
}

/* ---------- 移动 ---------- */
function mapPay(n) {
  if (typeof pay === 'function' && pay(n)) {
    mapToast('钱包 透支，信用卡 被拒了！');
    if (typeof endBudget === 'function') endBudget();
    return false;
  }
  return true;
}

/* 撞到 不能走 的东西：看看是不是有说法的 */
function bump(nx, ny) {
  MAP.shakeT = 120;
  const link = linkAt(nx, ny);
  const t = MAP_LEGEND[tileAt(nx, ny)] || {};
  if (t.lecture) { mapToast(LECTURES[Math.floor(Math.random() * LECTURES.length)]); return; }
  if (t.boss || t.locked) {
    const b = bossHere(MAP.region);
    if (b) { if (typeof startBoss === 'function') startBoss(b); return; }
    if (t.locked) { mapToast('董事会 会议室：门 锁着。（这里 的 故事 发生 在 2023 年）'); return; }
    const past = BOSSES.find(x => x.region === MAP.region);
    mapToast(past && FLAGS.beat && FLAGS.beat[past.id] ? `这里 发生过：${past.title}。` : '这里 空荡荡 的……也许 别的 年代 会 有 大事。');
    return;
  }
  if (link && link.need === 'pass') {
    if (!MAP.gateAsk) { MAP.gateAsk = true; mapToast('跨境 安检门：需要 通行证 $120。再撞 一次 = 掏钱 买'); return; }
    if (!mapPay(120)) return;
    FLAGS.pass = true; saveFlags();
    mapToast('买了 跨境通行证（-$120），以后 随便 进出。');
  }
}

function tryMove(dir) {
  if (MAP.moving || MAP.fadeT > 0) return;
  if (MAP.waitT > 0) { MAP.shakeT = 60; return; }
  MAP.dir = dir;
  const d = DIRS[dir];
  const nx = MAP.px + d[0], ny = MAP.py + d[1];
  const link = linkAt(nx, ny);
  if (link && link.need === 'pass' && !FLAGS.pass) { bump(nx, ny); return; }
  if (!canWalk(nx, ny)) { bump(nx, ny); return; }
  MAP.px = nx; MAP.py = ny;
  MAP.moving = true; MAP.stepT = 0;
  const tile = MAP_LEGEND[tileAt(nx, ny)] || {};

  /* 出口：去另一个区域 */
  if (link) { enterRegion(link.to, MAP.region); return; }

  /* 排队格：服务器繁忙，原地等一会儿 */
  if (tile.queue) {
    MAP.waitT = 900;
    mapToast('服务器繁忙，请稍后再试……（排队中）');
    return;
  }
  /* 计费路：每步扣钱 */
  if (tile.toll) {
    if (!mapPay(tile.toll)) return;
    mapToast(`按 Token 计费：这一步 -$${tile.toll}`);
  }
  /* 行情格：营地价格跟着涨跌 */
  if (tile.ticker) {
    const up = tickerUp(nx, ny, performance.now());
    MAP.priceMul = up ? 2 : 0.5;
    mapToast(up ? '算力 涨价！营地 回血 价格 ×2' : '降价潮！营地 回血 打 五折');
  }
  /* 宝箱：一次性送 1 个 Max订阅球 */
  if (tile.chest) {
    if (FLAGS.chest) { mapToast('宝箱 是 空的。'); return; }
    FLAGS.chest = true; saveFlags();
    if (typeof S !== 'undefined') {
      const it = S.items.find(i => i.k === 'max');
      if (it) it.qty += 1;
    }
    mapToast('在 断电 机房 深处 捡到 一个 Max订阅球！');
    return;
  }
  /* 聚光灯：新版本发布会，必遇一只升级过的 AI（每盏灯每次进场一次） */
  if (tile.launch) {
    const k = nx + ',' + ny;
    if (!MAP.litS[k]) {
      MAP.litS[k] = true;
      MAP.moving = false;
      MAP.lastEnc = Date.now();
      if (typeof onEncounter === 'function') onEncounter({ lvBonus: 3, line: '聚光灯 亮了，台上 正在 发布 新版本……' });
      return;
    }
  }
  /* 营地：踩上去休息一次，离开再回来才会再问 */
  const key = MAP.region + ':' + nx + ',' + ny;
  if (tile.shop) {
    if (MAP.lastShop !== key) { MAP.lastShop = key; restAtCamp(); }
    return;
  }
  MAP.lastShop = '';

  /* 遇敌判定：排除刚打完回来的那一步 */
  const now = Date.now();
  if (now - MAP.lastEnc > 900) {
    const p = tileEnc(nx, ny) * eraEncMul();
    if (p > 0 && Math.random() < p) {
      MAP.moving = false;
      MAP.lastEnc = now;
      if (typeof onEncounter === 'function') onEncounter();
    }
  }
}

function stepMap(dt) {
  if (MAP.moving) {
    MAP.stepT += dt;
    if (MAP.stepT > 130) MAP.moving = false;
  }
  if (MAP.shakeT > 0) MAP.shakeT = Math.max(0, MAP.shakeT - dt);
  if (MAP.fadeT > 0) MAP.fadeT = Math.max(0, MAP.fadeT - dt);
  if (MAP.waitT > 0) {
    MAP.waitT = Math.max(0, MAP.waitT - dt);
    if (!MAP.waitT) mapToast(curRegion().hint);
  }
  /* 交易所：提示条轮播真实行业大事件 */
  if (curRegion().news && typeof EVENTS !== 'undefined' && EVENTS.length) {
    MAP.newsT -= dt;
    if (MAP.newsT <= 0) {
      MAP.newsT = 5200;
      const e = EVENTS[MAP.newsI % EVENTS.length];
      MAP.newsI++;
      mapToast('【大屏】' + e.date + ' ' + e.text);
    }
  }
}

/* ---------- 输入：方向键 / WASD / 屏幕方向键 ---------- */
const KEY_DIR = { ArrowUp:'up', ArrowDown:'down', ArrowLeft:'left', ArrowRight:'right',
                  w:'up', s:'down', a:'left', d:'right', W:'up', S:'down', A:'left', D:'right' };
function mapInputOk() {
  if (typeof SCENE !== 'undefined' && SCENE !== 'map') return false;
  const o = document.getElementById('overlay');
  return !(o && o.classList.contains('show'));
}
addEventListener('keydown', (e) => {
  const dir = KEY_DIR[e.key];
  if (!dir || !mapInputOk()) return;
  e.preventDefault();
  tryMove(dir);
});
(function wireDpad() {
  let holdT = null;
  const stop = () => { if (holdT) { clearInterval(holdT); holdT = null; } };
  document.querySelectorAll('.dbtn').forEach((b) => {
    b.addEventListener('pointerdown', (e) => {
      e.preventDefault();
      if (!mapInputOk()) return;
      const dir = b.dataset.dir;
      tryMove(dir);
      stop();
      holdT = setInterval(() => { if (mapInputOk()) tryMove(dir); }, 170);   /* 按住连走 */
    });
  });
  addEventListener('pointerup', stop);
  addEventListener('pointercancel', stop);
})();

/* 营地里恢复：基础 $30/只，交易所里跟行情涨跌 */
function restAtCamp() {
  if (typeof S === 'undefined') return;
  const need = S.party.filter(m => m.hp < m.hpMax);
  if (!need.length) { mapToast('营地：队伍 全员 满血，不需要 休息。'); return; }
  const cost = Math.round(30 * MAP.priceMul) * need.length;
  if (!mapPay(cost)) return;
  need.forEach(m => { m.hp = m.hpMax; });
  mapToast(`在 营地 花了 $${cost}，全员 回满。`);
  if (typeof render === 'function') render();
}
/* 地图下方的提示条：区域说明 / 排队 / 营地 等一句话提示 */
function mapToast(text) {
  const h = document.getElementById('mapHint');
  if (h) h.textContent = text;
}
