/* ==========================================================
   玩家（训练师）本人：新建角色 + 起名 + 像素形象 + 背景音乐
   - 形象全部用代码画，不用任何现成角色图（和安卓版 PlayerLook.kt 同一套图样）
   - 名字存在 localStorage 'ait_name'，游戏里凡是"你"的地方都换成这个名字
   ========================================================== */
const PLOOK = {
  styles: ['短发', '长发'],
  hair:  [['黑','#2a2433'],['棕','#6b4226'],['金','#e8c050'],['蓝','#3d6fd1'],['粉','#e58fb5'],['白','#e4e4ee']],
  cloth: [['黑','#35313f'],['红','#d0413a'],['蓝','#3a6fd0'],['绿','#3f9a4a'],['紫','#7a4ad0'],['橙','#e07a2a']],
  FRONT: [
    ['...HHHHHH...','..HHHHHHHH..','.HHHHHHHHHH.','.HHhHHHHhHH.','.HhSSHHSShH.','.HSSSSSSSSH.',
     '.HSEWSSEWSH.','..SKSSSSKS..','...SSMMSS...','..CCCCCCCC..','.CCCCccCCCC.','.SCCCCCCCCS.',
     '.SCCCCCCCCS.','..PPPPPPPP..','..PPP..PPP..','..BBB..BBB..'],
    ['...HHHHHH...','..HHHHHHHH..','.HHHHHHHHHH.','HHHhHHHHhHHH','HHhSSHHSShHH','HHSSSSSSSSHH',
     'HHSEWSSEWSHH','HHSKSSSSKSHH','HH.SSMMSS.HH','HHCCCCCCCCHH','HCCCCccCCCCH','.SCCCCCCCCS.',
     '.SCCCCCCCCS.','..PPPPPPPP..','..PPP..PPP..','..BBB..BBB..']
  ],
  BACK: [
    ['...HHHHHH...','..HHHHHHHH..','.HHHHHHHHHH.','.HHHHhHHHHH.','.HHHHHHHHHH.','.SHHHHHHHHS.',
     '.hHHHHHHHHh.','..hHHHHHHh..','...SSSSSS...','..CCCCCCCC..','.CCCCccCCCC.','.SCCCccCCCS.',
     '.SCCCCCCCCS.','..PPPPPPPP..','..PPP..PPP..','..BBB..BBB..'],
    ['...HHHHHH...','..HHHHHHHH..','.HHHHHHHHHH.','HHHHHhHHHHHH','HHHHHHHHHHHH','HHHHHHHHHHHH',
     'HHHHHHHHHHHH','HHHHHHHHHHHH','HHhHHHHHHhHH','HCHHHHHHHHCH','HCChHHHHhCCH','.SCCCccCCCS.',
     '.SCCCCCCCCS.','..PPPPPPPP..','..PPP..PPP..','..BBB..BBB..']
  ]
};

const PLAYER = { name: '', style: 0, hair: 0, cloth: 1, model: '', front: null, back: null };
/* 3D 形象（房间、夜景地图用；Kenney Blocky Characters，CC0）。没选过的按衣服颜色给一个 */
const PMODELS = [['休闲', 'character-e'], ['夹克', 'character-b'], ['西装', 'character-q'], ['制服', 'character-j'], ['和服', 'character-n'], ['夜行', 'character-r'], ['运动', 'character-f'], ['工装', 'character-k']];
function playerModel() { return PLAYER.model || ['character-r', 'character-b', 'character-j', 'character-f', 'character-e', 'character-k'][PLAYER.cloth] || 'character-e'; }

function darkHex(hex, k) {
  const n = parseInt(hex.slice(1), 16);
  const r = Math.round(((n >> 16) & 255) * k), g = Math.round(((n >> 8) & 255) * k), b = Math.round((n & 255) * k);
  return `rgb(${r},${g},${b})`;
}

/* 画成一张小画布（带自动黑色描边），地图/预览直接 drawImage */
function buildPlayerCanvas(back) {
  const rows = (back ? PLOOK.BACK : PLOOK.FRONT)[PLAYER.style % 2];
  const H = PLOOK.hair[PLAYER.hair][1], C = PLOOK.cloth[PLAYER.cloth][1];
  const pal = { H, h: darkHex(H, 0.68), S: '#f5d0b0', E: '#2a2030', W: '#ffffff', K: '#f2a8a0', M: '#c05050',
                C, c: darkHex(C, 0.68), P: '#3a3f5a', B: '#2a2028' };
  const w = rows[0].length + 2, h = rows.length + 2;
  const cv = document.createElement('canvas'); cv.width = w; cv.height = h;
  const g = cv.getContext('2d');
  const solid = [];
  for (let y = 0; y < h; y++) solid.push(new Array(w).fill(false));
  rows.forEach((row, y) => [...row].forEach((ch, x) => {
    if (!pal[ch]) return;
    g.fillStyle = pal[ch]; g.fillRect(x + 1, y + 1, 1, 1); solid[y + 1][x + 1] = true;
  }));
  g.fillStyle = '#1a1420';
  for (let y = 0; y < h; y++) for (let x = 0; x < w; x++) {
    if (solid[y][x]) continue;
    if ((y > 0 && solid[y - 1][x]) || (y < h - 1 && solid[y + 1][x]) || (x > 0 && solid[y][x - 1]) || (x < w - 1 && solid[y][x + 1]))
      g.fillRect(x, y, 1, 1);
  }
  return cv;
}
function rebuildPlayer() { PLAYER.front = buildPlayerCanvas(false); PLAYER.back = buildPlayerCanvas(true); }

function loadPlayer() {
  try {
    PLAYER.name = localStorage.getItem('ait_name') || '';
    const look = JSON.parse(localStorage.getItem('ait_look') || 'null');
    if (look) { PLAYER.style = look.s | 0; PLAYER.hair = look.h | 0; PLAYER.cloth = look.c | 0; PLAYER.model = look.m || ''; }
  } catch (e) {}
  rebuildPlayer();
}
function savePlayer() {
  try {
    localStorage.setItem('ait_name', PLAYER.name);
    localStorage.setItem('ait_look', JSON.stringify({ s: PLAYER.style, h: PLAYER.hair, c: PLAYER.cloth, m: PLAYER.model }));
  } catch (e) {}
}
/* 游戏里所有"你"都用它 */
function PNAME() { return PLAYER.name || '你'; }

/* ---------- 新建角色界面（照参考视频：金色标题 + 像素边框 + 青色对话框） ---------- */
function showCreate(done) {
  const o = document.getElementById('overlay');
  o.innerHTML = `
    <h2>新建角色</h2>
    <p style="margin-top:-8px">—— 你就是这次的训练师 ——</p>
    <div class="cc-frame"><div class="cc-sky">
      <canvas id="ccFront" class="cc-front"></canvas><canvas id="ccBack" class="cc-back"></canvas>
      <div class="cc-msg" id="ccMsg">你好！新的训练师。先给自己起个名字吧。</div>
    </div></div>
    <input id="ccName" class="cc-name" maxlength="8" placeholder="点这里 输入名字（最多 8 个字）" value="${PLAYER.name.replace(/"/g, '')}">
    <div class="cc-row"><span>发型</span><button data-k="style" data-d="-1">◀</button><b id="ccStyle"></b><button data-k="style" data-d="1">▶</button></div>
    <div class="cc-row"><span>发色</span><button data-k="hair" data-d="-1">◀</button><b id="ccHair"></b><button data-k="hair" data-d="1">▶</button></div>
    <div class="cc-row"><span>衣服</span><button data-k="cloth" data-d="-1">◀</button><b id="ccCloth"></b><button data-k="cloth" data-d="1">▶</button></div>
    <button id="ccOk">确定</button>`;
  const N = { style: 2, hair: PLOOK.hair.length, cloth: PLOOK.cloth.length };
  function paint() {
    rebuildPlayer();
    [['ccFront', PLAYER.front, 6], ['ccBack', PLAYER.back, 3]].forEach(([id, src, k]) => {
      const c = document.getElementById(id); c.width = src.width * k; c.height = src.height * k;
      const g = c.getContext('2d'); g.imageSmoothingEnabled = false; g.drawImage(src, 0, 0, c.width, c.height);
    });
    const sw = hex => `<i style="display:inline-block;width:12px;height:12px;background:${hex};margin-right:6px;vertical-align:-1px"></i>`;
    document.getElementById('ccStyle').textContent = PLOOK.styles[PLAYER.style];
    document.getElementById('ccHair').innerHTML = sw(PLOOK.hair[PLAYER.hair][1]) + PLOOK.hair[PLAYER.hair][0];
    document.getElementById('ccCloth').innerHTML = sw(PLOOK.cloth[PLAYER.cloth][1]) + PLOOK.cloth[PLAYER.cloth][0];
  }
  o.querySelectorAll('.cc-row button').forEach(b => b.onclick = e => {
    e.stopPropagation();
    const k = b.dataset.k; PLAYER[k] = (PLAYER[k] + (+b.dataset.d) + N[k]) % N[k]; paint();
  });
  const inp = document.getElementById('ccName');
  inp.oninput = () => {
    const t = inp.value.trim();
    document.getElementById('ccMsg').textContent = t ? `${t}，好名字！选好样子后，点「确定」出发。` : '你好！新的训练师。先给自己起个名字吧。';
  };
  document.getElementById('ccOk').onclick = e => {
    e.stopPropagation();
    const t = inp.value.trim().slice(0, 8);
    if (!t) { document.getElementById('ccMsg').textContent = '先在下面的名字框里，给自己起个名字吧！'; inp.focus(); return; }
    PLAYER.name = t; savePlayer(); rebuildPlayer();
    o.classList.remove('show');
    done && done();
  };
  paint();
  o.classList.add('show');
}

/* ---------- 背景音乐（tools/make_bgm.py 自己合成的电子风，无版权问题） ---------- */
const BGM = { map: null, battle: null, on: true, cur: null };
function bgmInit() {
  try { BGM.on = localStorage.getItem('ait_music') !== '0'; } catch (e) {}
  ['map', 'battle'].forEach(k => { const a = new Audio(`art/audio/bgm_${k}.ogg`); a.loop = true; a.volume = 0.45; BGM[k] = a; });
  const btn = document.createElement('button');
  btn.id = 'musicBtn'; btn.className = 'music-btn'; btn.textContent = BGM.on ? '♪' : '×';
  btn.onclick = e => {
    e.stopPropagation(); BGM.on = !BGM.on; btn.textContent = BGM.on ? '♪' : '×';
    try { localStorage.setItem('ait_music', BGM.on ? '1' : '0'); } catch (err) {}
    bgmPlay(BGM.cur || 'map');
  };
  document.body.appendChild(btn);
  /* 浏览器规定：要先点一下页面才能出声 */
  addEventListener('pointerdown', () => { if (BGM.on && BGM.cur && BGM[BGM.cur].paused) bgmPlay(BGM.cur); }, { once: false });
}
function bgmPlay(k) {
  BGM.cur = k;
  ['map', 'battle'].forEach(x => { if (BGM[x] && (x !== k || !BGM.on)) BGM[x].pause(); });
  if (BGM.on && BGM[k] && BGM[k].paused) { const p = BGM[k].play(); if (p && p.catch) p.catch(() => {}); }
}

loadPlayer();
