/* ==================== 地图探索层 ==================== */
/* 宝可梦式主体：走路 → 草丛遇敌 → 战斗 → 回到原位继续走。
   瓦片用代码画，不依赖素材；角色走动用手上已有的立绘缩到 22px。 */

const TILE = 16;            /* 每格 16px（逻辑像素） */
const MAP_LEGEND = {
  '.': { walk: true,  enc: 0    },   /* 草地 */
  '=': { walk: true,  enc: 0    },   /* 小路 */
  '*': { walk: true,  enc: 0.16 },   /* 草丛：遇敌 */
  '#': { walk: false, enc: 0    },   /* 树/墙 */
  '~': { walk: false, enc: 0    },   /* 水 */
  'H': { walk: true,  enc: 0, shop: true },   /* 营地：休息/补给 */
};

/* 地图：14 列 × 20 行 */
const MAP_ROWS = [
  '##############',
  '#....**......#',
  '#..**..*.....#',
  '#....=.=.....#',
  '#.**..=..**..#',
  '#....=.=.....#',
  '#..**=.=..*..#',
  '#....=.=.....#',
  '#....=H=.....#',
  '#....=.=.....#',
  '#..**=.=..*..#',
  '#....=.=.....#',
  '#.**..=..**..#',
  '#....=.=.....#',
  '#..**=.=..*..#',
  '#....=.=.....#',
  '#....**......#',
  '#............#',
  '#....~~~~....#',
  '##############',
];

const MAP = {
  w: MAP_ROWS[0].length,
  h: MAP_ROWS.length,
  px: 0, py: 0,          /* 玩家格坐标 */
  dir: 'down',
  stepT: 0,              /* 走路动画相位 */
  moving: false,
  shakeT: 0,
  lastEnc: 0,
};

const DIRS = { up: [0,-1], down: [0,1], left: [-1,0], right: [1,0] };

function tileAt(x, y) {
  if (x < 0 || y < 0 || x >= MAP.w || y >= MAP.h) return '#';
  return MAP_ROWS[y][x];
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
  for (let y = 0; y < MAP.h; y++) {
    const i = MAP_ROWS[y].indexOf('H');
    if (i >= 0) { MAP.px = i; MAP.py = y + 1; return; }
  }
  MAP.px = 7; MAP.py = 1;
}

/* ---------- 绘制 ---------- */
function drawTile(g, ch, X, Y, S, t) {
  const r = (c) => { g.fillStyle = c; };
  if (ch === '.') { r('#7ec850'); g.fillRect(X, Y, S, S); r('#6fbb46'); g.fillRect(X, Y + S - 2, S, 2); return; }
  if (ch === '=') { r('#d8c48a'); g.fillRect(X, Y, S, S); r('#c8b478'); g.fillRect(X, Y + S - 2, S, 2); return; }
  if (ch === '*') {
    r('#5aa83c'); g.fillRect(X, Y, S, S);
    r('#3e8a28'); g.fillRect(X, Y + S - 3, S, 3);
    r('#8fe06a');
    for (let i = 0; i < 3; i++) g.fillRect(X + 2 + i * 4, Y + 4 + (i % 2) * 2, 2, 4);
    return;
  }
  if (ch === '#') {
    r('#2f6b28'); g.fillRect(X, Y, S, S);
    r('#3f8434'); g.fillRect(X + 2, Y + 2, S - 4, S - 6);
    r('#5aa83c'); g.fillRect(X + 4, Y + 3, S - 8, 3);
    return;
  }
  if (ch === '~') {
    r('#4aa8e0'); g.fillRect(X, Y, S, S);
    r('#7fcaf0');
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
  r('#7ec850'); g.fillRect(X, Y, S, S);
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

  g.save();
  g.translate(shx, shy);
  for (let y = 0; y < MAP.h; y++) {
    for (let x = 0; x < MAP.w; x++) drawTile(g, MAP_ROWS[y][x], x * TILE, y * TILE, TILE, t);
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
}

/* ---------- 移动 ---------- */
function tryMove(dir) {
  if (MAP.moving) return;
  MAP.dir = dir;
  const d = DIRS[dir];
  const nx = MAP.px + d[0], ny = MAP.py + d[1];
  if (!canWalk(nx, ny)) { MAP.shakeT = 120; return; }
  MAP.px = nx; MAP.py = ny;
  MAP.moving = true; MAP.stepT = 0;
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
}

/* 营地里恢复：花 30 块回满 */
function restAtCamp() {
  if (typeof S === 'undefined') return;
  const need = S.party.filter(m => m.hp < m.hpMax);
  if (!need.length) { if (typeof say === 'function') say('队伍 全员 满血，不需要 休息。'); return; }
  const cost = 30 * need.length;
  if (typeof pay === 'function' && pay(cost)) return;
  need.forEach(m => { m.hp = m.hpMax; });
  if (typeof say === 'function') say(`在 营地 花了 $${cost}，全员 回满。`);
  if (typeof render === 'function') render();
}