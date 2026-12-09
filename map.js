/* ==================== 地图探索层 ==================== */
/* 宝可梦式主体：走路 → 草丛遇敌 → 战斗 → 回到原位继续走。
   瓦片用代码画，不依赖素材；角色走动用手上已有的立绘缩到 22px。 */

const TILE = 16;            /* 每格 16px（逻辑像素） */
const MAP_LEGEND = {
  '.': { walk: true,  enc: 0    },   /* 地面 */
  '=': { walk: true,  enc: 0    },   /* 小路 */
  '*': { walk: true,  enc: 0.16 },   /* 草丛：遇敌 */
  '#': { walk: false, enc: 0    },   /* 树/墙/机柜 */
  '~': { walk: false, enc: 0    },   /* 水/冷却液 */
  'H': { walk: true,  enc: 0, shop: true },   /* 营地：休息/补给 */
  'P': { walk: true,  enc: 0, portal: true }, /* 传送门：去另一个区域 */
  'Q': { walk: true,  enc: 0, queue: true },  /* 排队格：服务器繁忙，要等一下 */
};

/* ==================== 区域表 ====================
   每个区域 = 一张地图 + 一套配色 + 一个野怪池 + 一个战斗背景。
   加新区域：在这里加一项，再给它画 palette 即可。
   传送门 'P'：踩上去就去 portal.to；到了对面，站在对面那扇门旁边。 */
const REGIONS = {
  plaza: {
    name: '流量广场',
    hint: '新手村。草丛 里 全是 免费 AI，往北 的 门 通 开源丛林',
    rows: [
      '######PP######',
      '#....=..=....#',
      '#.**.=..=.**.#',
      '#.**.=..=.**.#',
      '#....=..=....#',
      '##.#.====.#.##',
      '#....=..=....#',
      '#.**.=..=.**.#',
      '#.**.=H.=.**.#',
      '#....=..=....#',
      '#....====....#',
      '#.**.=..=.**.#',
      '#.**.=..=.**.#',
      '#....=..=....#',
      '##.#.====.#.##',
      '#....=..=....#',
      '#..***..***..#',
      '#............#',
      '#...~~~~~~...#',
      '##############',
    ],
    portal: { to: 'jungle' },
    pool: [
      { key:'doubao',  lv:[1,4], w:4 },
      { key:'qianwen', lv:[2,5], w:3 },
      { key:'kimi',    lv:[2,5], w:2 },
      { key:'glm',     lv:[2,5], w:2 },
      { key:'minimax', lv:[2,5], w:2 },
      { key:'gemini',  lv:[3,6], w:1 },
    ],
  },
  jungle: {
    name: '开源丛林·量化机房',
    hint: '机柜 之间 的 线缆堆 里 藏着 开源 猛将；灰格 要 排队',
    rows: [
      '##############',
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
      '######PP######',
    ],
    portal: { to: 'plaza' },
    pool: [
      { key:'deepseek', lv:[3,7],  w:4 },
      { key:'qianwen',  lv:[3,6],  w:2 },
      { key:'glm',      lv:[3,6],  w:2 },
      { key:'kimi',     lv:[3,6],  w:2 },
      { key:'minimax',  lv:[3,6],  w:2 },
      { key:'grok',     lv:[4,7],  w:2 },
      { key:'gpt',      lv:[6,10], w:1 },
      { key:'claude',   lv:[8,14], w:1 },
    ],
  },
};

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
};

const DIRS = { up: [0,-1], down: [0,1], left: [-1,0], right: [1,0] };

function curRegion() { return REGIONS[MAP.region] || REGIONS.plaza; }
function regionRows() { return curRegion().rows; }

function tileAt(x, y) {
  const rows = regionRows();
  if (x < 0 || y < 0 || x >= MAP.w || y >= MAP.h) return '#';
  return rows[y][x];
}
function canWalk(x, y) {
  const t = MAP_LEGEND[tileAt(x, y)];
  return t && t.walk;
}
function tileEnc(x, y) {
  const t = MAP_LEGEND[tileAt(x, y)];
  return t ? t.enc : 0;
}

/* 找出生点：营地下方的小路 */
function findSpawn() {
  const rows = regionRows();
  for (let y = 0; y < MAP.h; y++) {
    const i = rows[y].indexOf('H');
    if (i >= 0) { MAP.px = i; MAP.py = y + 1; return; }
  }
  MAP.px = 7; MAP.py = 1;
}

/* 换区域：站到对面那扇门旁边（离门一步的可走格） */
function enterRegion(id, fromPortal) {
  if (!REGIONS[id]) id = 'plaza';
  MAP.region = id;
  const rows = regionRows();
  MAP.w = rows[0].length; MAP.h = rows.length;
  let placed = false;
  if (fromPortal) {
    for (let y = 0; y < MAP.h && !placed; y++) {
      for (let x = 0; x < MAP.w && !placed; x++) {
        if (rows[y][x] !== 'P') continue;
        for (const d of [[0,1],[0,-1],[1,0],[-1,0]]) {
          const nx = x + d[0], ny = y + d[1];
          if (canWalk(nx, ny) && tileAt(nx, ny) !== 'P') { MAP.px = nx; MAP.py = ny; placed = true; break; }
        }
      }
    }
  }
  if (!placed) findSpawn();
  MAP.moving = false; MAP.waitT = 0; MAP.lastShop = '';
  MAP.fadeT = fromPortal ? 360 : 0;
  try { localStorage.setItem('ait_region', id); } catch (e) {}
  if (typeof onRegionChange === 'function') onRegionChange(curRegion());
}

/* ---------- 绘制 ---------- */
/* 每个区域一套配色：同一种瓦片在不同区域画法不同 */
const PALETTE = {
  plaza: {   /* 流量广场：亮色地砖、霓虹店面、粉色"流量草丛" */
    ground: ['#f0d9b5', '#e3c89e'], path: ['#b9b3c9', '#a59fb8'],
    bush: ['#ef7fb0', '#c9558c', '#ffc2de'], water: ['#4ac8e8', '#a8ecff'],
  },
  jungle: {  /* 开源丛林·量化机房：深色地板、机柜、绿色线缆 */
    ground: ['#3a4048', '#323840'], path: ['#5a6470', '#4c5560'],
    bush: ['#2f7a4a', '#1f5a34', '#6ee08a'], water: ['#2aa8c8', '#8ae8ff'],
  },
};

function drawTile(g, ch, X, Y, S, t, region, x, y) {
  const P = PALETTE[region] || PALETTE.plaza;
  const r = (c) => { g.fillStyle = c; };
  const ground = () => { r(P.ground[0]); g.fillRect(X, Y, S, S); r(P.ground[1]); g.fillRect(X, Y + S - 2, S, 2); };
  if (ch === '.') { ground(); return; }
  if (ch === '=') { r(P.path[0]); g.fillRect(X, Y, S, S); r(P.path[1]); g.fillRect(X, Y + S - 2, S, 2); return; }
  if (ch === '*') {
    r(P.bush[0]); g.fillRect(X, Y, S, S);
    r(P.bush[1]); g.fillRect(X, Y + S - 3, S, 3);
    r(P.bush[2]);
    if (region === 'jungle') {           /* 线缆堆：横向几根线 */
      g.fillRect(X + 1, Y + 4, S - 2, 1); g.fillRect(X + 3, Y + 8, S - 5, 1);
      r('#e8c84a'); g.fillRect(X + 2, Y + 11, S - 6, 1);
    } else {
      for (let i = 0; i < 3; i++) g.fillRect(X + 2 + i * 4, Y + 4 + (i % 2) * 2, 2, 4);
    }
    return;
  }
  if (ch === '#') {
    if (region === 'jungle') {           /* 机柜：黑盒子 + 闪烁的红绿灯 */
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
    if (y === 0 || y === MAP.h - 1 || x === 0 || x === MAP.w - 1) {   /* 外圈：一排小店 */
      r('#6a4a8a'); g.fillRect(X, Y, S, S);
      r('#8a6aaa'); g.fillRect(X + 1, Y + 6, S - 2, S - 7);
      r((x + y) % 2 ? '#ffd84a' : '#4ae0ff'); g.fillRect(X + 2, Y + 1, S - 4, 4);   /* 招牌 */
      r('#2a1a3a'); g.fillRect(X + 5, Y + 9, 6, S - 9);
      return;
    }
    /* 里面：广告牌 */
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
  if (ch === 'P') {                      /* 传送门：紫色光圈，一闪一闪 */
    ground();
    const ph = Math.floor(t / 200) % 3;
    r(['#7a4ae0', '#9a6aff', '#b48aff'][ph]); g.fillRect(X + 1, Y + 1, S - 2, S - 2);
    r('#e8dcff'); g.fillRect(X + 4, Y + 4, S - 8, S - 8);
    return;
  }
  if (ch === 'Q') {                      /* 排队格：灰地 + 沙漏 */
    r('#7a7f88'); g.fillRect(X, Y, S, S);
    r('#5a5f68'); g.fillRect(X, Y + S - 2, S, 2);
    r('#f0e0a0'); g.fillRect(X + 5, Y + 3, 6, 2); g.fillRect(X + 5, Y + 11, 6, 2);
    g.fillRect(X + 7, Y + 5, 2, 6);
    return;
  }
  ground();
}

function drawMap(ctx, cv, t) {
  const W = MAP.w * TILE, H = MAP.h * TILE;
  if (cv.width !== W) { cv.width = W; cv.height = H; }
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

  /* 换区域：先黑一下再亮起来 */
  if (MAP.fadeT > 0) {
    g.fillStyle = `rgba(10,6,20,${Math.min(1, MAP.fadeT / 240)})`;
    g.fillRect(0, 0, W, H);
  }
}

/* ---------- 移动 ---------- */
function tryMove(dir) {
  if (MAP.moving || MAP.fadeT > 0) return;
  if (MAP.waitT > 0) { MAP.shakeT = 60; return; }
  MAP.dir = dir;
  const d = DIRS[dir];
  const nx = MAP.px + d[0], ny = MAP.py + d[1];
  if (!canWalk(nx, ny)) { MAP.shakeT = 120; return; }
  MAP.px = nx; MAP.py = ny;
  MAP.moving = true; MAP.stepT = 0;
  const tile = MAP_LEGEND[tileAt(nx, ny)] || {};

  /* 传送门：去另一个区域 */
  if (tile.portal && curRegion().portal) {
    enterRegion(curRegion().portal.to, true);
    return;
  }
  /* 排队格：服务器繁忙，原地等一会儿 */
  if (tile.queue) {
    MAP.waitT = 900;
    if (typeof mapToast === 'function') mapToast('服务器繁忙，请稍后再试……（排队中）');
    return;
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
    const p = tileEnc(nx, ny);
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
    if (!MAP.waitT && typeof mapToast === 'function') mapToast(curRegion().hint);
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

/* 营地里恢复：花 30 块回满 */
function restAtCamp() {
  if (typeof S === 'undefined') return;
  const need = S.party.filter(m => m.hp < m.hpMax);
  if (!need.length) { mapToast('营地：队伍 全员 满血，不需要 休息。'); return; }
  const cost = 30 * need.length;
  if (typeof pay === 'function' && pay(cost)) { mapToast('营地：钱包 透支，信用卡 被拒了！'); if (typeof endBudget === 'function') endBudget(); return; }
  need.forEach(m => { m.hp = m.hpMax; });
  mapToast(`在 营地 花了 $${cost}，全员 回满。`);
  if (typeof render === 'function') render();
}
/* 地图下方的提示条：区域说明 / 排队 / 营地 等一句话提示 */
function mapToast(text) {
  const h = document.getElementById('mapHint');
  if (h) h.textContent = text;
}
