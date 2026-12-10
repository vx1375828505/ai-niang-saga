/* ============================================================
   高清战斗演出层（HD）：背景、立绘、信息面板、技能特效、施法动作、转场
   设计稿 docs/mockups/demo/ 。game.js 只管规则和文字，画面全部走这里。
   坐标：战斗区 390×560（CSS 像素），特效画布 780×1120（2 倍）。
   ============================================================ */
'use strict';
const HD = (() => {
  const $ = id => document.getElementById(id);
  const sleep = ms => (location.search.indexOf('debug') >= 0) ? Promise.resolve() : new Promise(r => setTimeout(r, ms));

  /* ---------- 素材 ---------- */
  const HD_ART = { claude:1, deepseek:1, doubao:1, gemini:1, glm:1, gpt:1, kimi:1, qianwen:1, qwen:'qianwen', wolf:1,
    /* 真人 Boss 全身立绘（用户提供的插画，tools/cutout.py 抠图） */
    altman:'boss_altman', liang:'boss_liang', musk:'boss_musk', jensen:'boss_jensen' };
  function artSrc(key) {
    const k = HD_ART[key] === 1 ? key : (HD_ART[key] || null);
    if (k) return { src: 'art/hd/' + k + '.png', px: false };
    if (key === 'grok' || key === 'minimax') return { src: 'art/poses/' + key + '/idle.png', px: true };   /* 这两只没有 sprites 图 */
    return { src: 'art/sprites/' + key + '.png', px: true };
  }
  const BG = { plaza:'plaza', jungle:'jungle', valley:'valley', exchange:'exchange', launch:'launch', hq:'hq', datacenter:'datacenter' };
  const REGION_NAME = { plaza:'流量广场', jungle:'开源丛林', valley:'硅谷高墙', exchange:'算力交易所', launch:'发布会现场', hq:'总部大楼', datacenter:'算力中心' };

  /* ---------- 缩放铺满 ---------- */
  function fit() { const a = $('hdApp'); if (!a) return; const s = Math.min(innerWidth / 390, innerHeight / 844); a.style.transform = `scale(${s})`; }
  addEventListener('resize', fit);

  /* ---------- 魔法阵 ---------- */
  function ring(id, col) {
    let h = `<defs><radialGradient id="${id}g"><stop offset="0" stop-color="${col}" stop-opacity=".6"/><stop offset="1" stop-color="${col}" stop-opacity="0"/></radialGradient></defs><ellipse cx="100" cy="30" rx="98" ry="28" fill="url(#${id}g)"/><g style="transform-origin:100px 30px;transform:scaleY(.28)"><g class="spin">`;
    for (const [r, w, d] of [[90, 1.6, ''], [74, 1, '5 4'], [56, 1.3, ''], [40, .9, '2 5']]) h += `<circle cx="100" cy="30" r="${r}" fill="none" stroke="${col}" stroke-width="${w * 2.4}" stroke-dasharray="${d}"/>`;
    for (let k = 0; k < 6; k++) { const a = k / 6 * Math.PI * 2, b = a + Math.PI * 2 / 3; h += `<line x1="${100 + Math.cos(a) * 74}" y1="${30 + Math.sin(a) * 74}" x2="${100 + Math.cos(b) * 74}" y2="${30 + Math.sin(b) * 74}" stroke="${col}" stroke-width="1.6" opacity=".7"/>`; }
    $(id).innerHTML = h + '</g></g>';
  }

  /* ---------- 粒子与特效引擎 ---------- */
  let g = null, P = [], OBJ = [];
  const ME = { x: 214, y: 840, hand: { x: 300, y: 800 } }, FOE = { x: 606, y: 390, hand: { x: 540, y: 380 }, feet: { x: 606, y: 580 } };
  const posOf = isPlayerSrc => isPlayerSrc ? { from: ME, to: FOE } : { from: FOE, to: ME };
  function add(p) { P.push(Object.assign({ life: 1, vx: 0, vy: 0, g: 0, size: 3, col: '#fff', drag: .98, kind: 'dot', decay: .02 }, p)); }
  function obj(o) { o.t = 0; OBJ.push(o); return o; }
  function glowDot(x, y, r, col, a = 1) { const gr = g.createRadialGradient(x, y, 0, x, y, Math.max(1, r)); gr.addColorStop(0, col); gr.addColorStop(1, col.slice(0, 7) + '00'); g.globalAlpha = a; g.fillStyle = gr; g.beginPath(); g.arc(x, y, Math.max(1, r), 0, 7); g.fill(); }
  function burst(x, y, c1, c2, n = 60, spd = 16) {
    for (let k = 0; k < n; k++) { const a = Math.random() * Math.PI * 2, s = 3 + Math.random() * spd; add({ x, y, vx: Math.cos(a) * s, vy: Math.sin(a) * s, size: 2 + Math.random() * 4, col: k % 2 ? c1 : c2, decay: .02 + Math.random() * .02, kind: 'streak', drag: .9 }); }
    for (let k = 0; k < 12; k++) { const a = Math.random() * Math.PI * 2, s = 1 + Math.random() * 3; add({ x, y, vx: Math.cos(a) * s, vy: Math.sin(a) * s - 1, size: 12 + Math.random() * 16, col: c2, decay: .025, kind: 'glow', drag: .95 }); }
    add({ x, y, size: 20, col: c1, decay: .05, kind: 'shock' });
  }
  function rise(x, y, col, n = 70, w = 120, h = 200) { for (let k = 0; k < n; k++) add({ x: x + (Math.random() - .5) * w, y: y + (Math.random() - .5) * h, vx: (Math.random() - .5) * .6, vy: -1 - Math.random() * 3, size: 2 + Math.random() * 4, col, decay: .008 + Math.random() * .01, kind: 'glow2', drag: 1 }); }
  function converge(x, y, col, n = 50) { for (let k = 0; k < n; k++) { const a = Math.random() * Math.PI * 2, r = 120 + Math.random() * 120; add({ x: x + Math.cos(a) * r, y: y + Math.sin(a) * r, vx: -Math.cos(a) * r / 40, vy: -Math.sin(a) * r / 40, size: 2 + Math.random() * 3, col, decay: .025, kind: 'streak', drag: 1, delay: Math.floor(Math.random() * 30) }); } }
  function starsFx(x, y) { for (let k = 0; k < 40; k++) { const a = Math.random() * Math.PI * 2, s = 3 + Math.random() * 9; add({ x, y, vx: Math.cos(a) * s, vy: Math.sin(a) * s, size: 4 + Math.random() * 6, col: k % 3 ? '#e8dcff' : '#ffd76a', decay: .015, kind: 'star', drag: .93 }); } }
  function tick() {
    if (!g) return;
    g.clearRect(0, 0, 780, 1120); g.globalCompositeOperation = 'lighter';
    P = P.filter(p => {
      if (p.delay) { p.delay--; return true; }
      if (p.kind === 'mote') { p.ph += .03; p.x += p.vx + Math.sin(p.ph) * .3; p.y += p.vy; if (p.y < -10) { p.y = 1130; p.x = Math.random() * 780; } g.globalAlpha = .35 + .3 * Math.sin(p.ph * 1.7); g.fillStyle = p.col; g.beginPath(); g.arc(p.x, p.y, p.size, 0, 7); g.fill(); return true; }
      p.x += p.vx; p.y += p.vy; p.vx *= p.drag; p.vy = p.vy * p.drag + p.g; p.life -= p.decay; if (p.life <= 0) return false; g.globalAlpha = Math.min(1, p.life * 1.4);
      if (p.kind === 'streak') { g.strokeStyle = p.col; g.lineWidth = p.size * p.life; g.beginPath(); g.moveTo(p.x, p.y); g.lineTo(p.x - p.vx * 3, p.y - p.vy * 3); g.stroke(); }
      else if (p.kind === 'glow' || p.kind === 'glow2') glowDot(p.x, p.y, p.size * (p.kind === 'glow' ? (1.5 - p.life) : 1), p.col, Math.min(1, p.life * 1.4));
      else if (p.kind === 'shock') { const r = (1 - p.life) * 240; g.strokeStyle = p.col; g.lineWidth = 14 * p.life; g.beginPath(); g.ellipse(p.x, p.y, r, r * .75, 0, 0, 7); g.stroke(); }
      else if (p.kind === 'star') { g.save(); g.translate(p.x, p.y); g.rotate(p.life * 6); g.fillStyle = p.col; g.beginPath(); for (let i = 0; i < 8; i++) { const r = i % 2 ? p.size * .35 : p.size; const a = i / 8 * Math.PI * 2; g.lineTo(Math.cos(a) * r, Math.sin(a) * r); } g.fill(); g.restore(); }
      else if (p.kind === 'paper') { p.rot += p.vr; g.save(); g.translate(p.x, p.y); g.rotate(p.rot); g.scale(1, Math.cos(p.rot * 2)); g.globalCompositeOperation = 'source-over'; g.fillStyle = '#fff8e8'; g.fillRect(-7, -9, 14, 18); g.fillStyle = '#e0b88a'; for (let i = 0; i < 4; i++) g.fillRect(-5, -6 + i * 4, 10, 1.5); g.restore(); }
      else if (p.kind === 'heart') { g.save(); g.translate(p.x, p.y); g.scale(p.size / 10, p.size / 10); g.fillStyle = p.col; g.beginPath(); g.moveTo(0, 3); g.bezierCurveTo(-10, -5, -5, -12, 0, -6); g.bezierCurveTo(5, -12, 10, -5, 0, 3); g.fill(); g.restore(); }
      else if (p.kind === 'plus') { g.fillStyle = p.col; g.fillRect(p.x - p.size, p.y - p.size / 3, p.size * 2, p.size * 2 / 3); g.fillRect(p.x - p.size / 3, p.y - p.size, p.size * 2 / 3, p.size * 2); }
      return true;
    });
    for (let i = OBJ.length - 1; i >= 0; i--) { const o = OBJ[i]; o.t++; g.save(); let done = true; try { done = o.draw(o); } catch (e) { done = true; } g.restore(); if (done) OBJ.splice(i, 1); }
    g.globalAlpha = 1; g.globalCompositeOperation = 'source-over'; requestAnimationFrame(tick);
  }
  const bez = (a, b, c, t) => (1 - t) * (1 - t) * a + 2 * (1 - t) * t * b + t * t * c;
  const FONT = 'system-ui,"PingFang SC","Noto Sans SC","WenQuanYi Zen Hei",sans-serif';

  /* ===== 各类技能特效：返回 Promise，在"命中那一刻" resolve ===== */
  const FX = {
    /* 长文：发光的字弧线飞出，炸成纸片 */
    text(from, to, col = '#ff9a3d') {
      const glyphs = '文字章段论稿言篇'.split(''); const N = 10;
      return new Promise(res => { let hits = 0;
        for (let k = 0; k < N; k++) { const cx = (from.x + to.x) / 2 + (Math.random() - .5) * 260, cy = Math.min(from.y, to.y) - 140 - Math.random() * 200; const ch = glyphs[k % glyphs.length]; const delay = k * 5, dur = 32; const trail = [];
          obj({ draw(o) { const t = (o.t - delay) / dur; if (t < 0) return false;
            if (t >= 1) { burst(to.x + (Math.random() - .5) * 60, to.y + (Math.random() - .5) * 80, '#ffd76a', '#ff7a3c', 10, 9); for (let i = 0; i < 3; i++) add({ x: to.x, y: to.y, vx: (Math.random() - .5) * 8, vy: -3 - Math.random() * 5, g: .25, drag: .97, kind: 'paper', rot: Math.random() * 6, vr: (Math.random() - .5) * .3, decay: .012 }); if (++hits === 1) res(); return true; }
            const e = t * t * (3 - 2 * t); const x = bez(from.x, cx, to.x, e), y = bez(from.y, cy, to.y, e); trail.push([x, y]); if (trail.length > 9) trail.shift();
            trail.forEach(([tx, ty], i) => glowDot(tx, ty, 6 + i * 1.6, col, .12 + i * .05)); glowDot(x, y, 34, '#ffb347', .9);
            g.globalCompositeOperation = 'source-over'; g.globalAlpha = 1; g.font = 'bold 34px ' + FONT; g.textAlign = 'center'; g.textBaseline = 'middle'; g.lineWidth = 5; g.strokeStyle = '#a33a00'; g.strokeText(ch, x, y); g.fillStyle = '#fff6d8'; g.fillText(ch, x, y); return false; } });
        } });
    },
    /* 代码：蓝色代码字符长带波浪卷过去 */
    code(from, to) {
      const chars = '{}<>01;=()[]/#'.split('');
      return new Promise(res => { let fired = false; obj({ draw(o) { const t = o.t / 56; if (t >= 1.3) return true; g.globalCompositeOperation = 'lighter';
        for (let s = 0; s < 3; s++) for (let i = 0; i < 40; i++) { const u = i / 40; const head = Math.min(1, t * 1.4); if (u > head) break; const tail = Math.max(0, t * 1.4 - .9); if (u < tail) continue;
          const x = from.x + (to.x - from.x) * u, y = from.y + (to.y - from.y) * u + Math.sin(u * 10 + o.t * .25 + s * 2) * (30 + s * 10) * (1 - u * .3);
          glowDot(x, y, 14, '#4a8aff', .35); g.globalAlpha = .95; g.fillStyle = s === 1 ? '#ffffff' : '#bfe0ff'; g.font = 'bold 18px monospace'; g.fillText(chars[(i + s * 3 + o.t) % chars.length], x - 5, y + 6); }
        if (!fired && t * 1.4 >= 1) { fired = true; res(); burst(to.x, to.y, '#bfe0ff', '#4a8aff', 60, 14); } return false; } }); });
    },
    /* 流量：粉色冲击波 + 点赞爱心 */
    flow(from, to) {
      return new Promise(res => { let f = false; obj({ draw(o) { const t = o.t / 38; if (t >= 1.4) return true; const tt = Math.min(1, t); const x = from.x + (to.x - from.x) * tt, y = from.y + (to.y - from.y) * tt; const ang = Math.atan2(to.y - from.y, to.x - from.x);
        if (o.t % 2 === 0) add({ x, y, vx: (Math.random() - .5) * 4, vy: -2 - Math.random() * 3, size: 8 + Math.random() * 8, col: Math.random() < .5 ? '#ff6fae' : '#ffd1e6', decay: .02, kind: 'heart', drag: .97 });
        g.translate(x, y); g.rotate(ang); g.globalAlpha = t > 1 ? (1.4 - t) / .4 : 1;
        const gr = g.createLinearGradient(-160, 0, 40, 0); gr.addColorStop(0, '#ff3d8a00'); gr.addColorStop(1, '#ffd1e6'); g.fillStyle = gr; g.beginPath(); g.moveTo(-160, -20); g.quadraticCurveTo(30, -90, 40, 0); g.quadraticCurveTo(30, 90, -160, 20); g.fill();
        if (!f && t >= 1) { f = true; res(); burst(to.x, to.y, '#ffd1e6', '#ff3d8a', 70, 16); for (let k = 0; k < 14; k++) add({ x: to.x, y: to.y, vx: (Math.random() - .5) * 12, vy: -4 - Math.random() * 6, g: .2, size: 10 + Math.random() * 10, col: '#ff6fae', decay: .015, kind: 'heart', drag: .97 }); } return false; } }); });
    },
    /* 多模态：三色光球（图/文/音）螺旋飞去合成一道彩虹 */
    multi(from, to) {
      const cols = ['#7af0c4', '#7ab8ff', '#ffb0e0'];
      return new Promise(res => { let f = false; obj({ draw(o) { const t = o.t / 44; if (t >= 1.25) return true; const tt = Math.min(1, t);
        for (let i = 0; i < 3; i++) { const a = o.t * .25 + i * 2.1, r = 40 * (1 - tt); const x = from.x + (to.x - from.x) * tt + Math.cos(a) * r, y = from.y + (to.y - from.y) * tt + Math.sin(a) * r * .6 - Math.sin(tt * Math.PI) * 120; glowDot(x, y, 26, cols[i], .95); glowDot(x, y, 8, '#ffffff', 1); add({ x, y, size: 10, col: cols[i], decay: .06, kind: 'glow2' }); }
        if (!f && t >= 1) { f = true; res(); for (const c of cols) burst(to.x, to.y, '#ffffff', c, 30, 15); } return false; } }); });
    },
    /* 搜索：从天而降的金色闪电 */
    bolt(from, to) {
      return new Promise(res => { let f = false; obj({ pts: null, draw(o) { if (o.t > 34) return true; if (!o.pts || o.t % 4 === 0) { o.pts = [[to.x + (Math.random() - .5) * 40, 0]]; let y = 0; while (y < to.y) { y += 50 + Math.random() * 40; o.pts.push([to.x + (Math.random() - .5) * 80, Math.min(y, to.y)]); } }
        g.strokeStyle = '#fff6c8'; g.shadowColor = '#ffc020'; g.shadowBlur = 24; g.lineWidth = o.t < 10 ? 10 : 5; g.globalAlpha = o.t > 26 ? (34 - o.t) / 8 : 1; g.beginPath(); o.pts.forEach(([x, y], i) => i ? g.lineTo(x, y) : g.moveTo(x, y)); g.stroke();
        glowDot(to.x, to.y, 140, '#ffe27a', .5 * g.globalAlpha);
        if (!f && o.t >= 3) { f = true; res(); burst(to.x, to.y, '#fff6c8', '#ffc020', 80, 18); } return false; } }); });
    },
    /* 深度思考/精度提升：蓄力思考环 → 天降光柱 */
    async beam(from, to, srcUnit) {
      const ringO = obj({ draw(o) { if (o.kill) return true; const t = o.t / 60; g.translate(from.x, from.y - 60); for (let i = 0; i < 3; i++) { g.save(); g.rotate(o.t * .04 * (i % 2 ? -1 : 1) + i); g.scale(1, .45 + i * .08); g.strokeStyle = i === 1 ? '#fff1b0' : '#ffd76a'; g.globalAlpha = Math.min(1, t) * .9; g.lineWidth = 3; g.setLineDash([18, 10]); g.beginPath(); g.arc(0, 0, 90 + i * 26, 0, 7); g.stroke(); g.restore(); } glowDot(0, 0, 120, '#ffe9a0', .35 * Math.min(1, t)); return false; } });
      converge(from.x, from.y - 60, '#fff1b0', 60); await sleep(1100); ringO.kill = true;
      const groundY = to === FOE ? FOE.feet.y : 1080;
      return new Promise(res => obj({ draw(o) { const t = o.t / 50; if (t >= 1) return true; const w = (t < .15 ? t / .15 : 1 - (t - .15) / .85) * 90 + 10 * Math.sin(o.t * .9);
        const gr = g.createLinearGradient(to.x - w, 0, to.x + w, 0); gr.addColorStop(0, '#ffd76a00'); gr.addColorStop(.35, '#ffd76acc'); gr.addColorStop(.5, '#ffffff'); gr.addColorStop(.65, '#ffd76acc'); gr.addColorStop(1, '#ffd76a00'); g.fillStyle = gr; g.globalAlpha = 1; g.fillRect(to.x - w, 0, w * 2, groundY);
        glowDot(to.x, groundY, w * 2.2, '#fff1b0', .8); if (o.t === 4) { res(); burst(to.x, groundY - 40, '#ffffff', '#ffd76a', 90, 20); } if (o.t % 6 === 0) burst(to.x, groundY - 20, '#fff1b0', '#ffd76a', 8, 10); return false; } }));
    },
    /* 说教/混乱：紫色声波一圈圈推过去 */
    preach(from, to) {
      return new Promise(res => { let n = 0; for (let k = 0; k < 5; k++) obj({ draw(o) { const t = (o.t - k * 9) / 38; if (t < 0) return false; if (t >= 1) { if (++n === 1) res(); return true; }
        const x = from.x + (to.x - from.x) * t, y = from.y - 40 + (to.y - from.y + 40) * t; const ang = Math.atan2(to.y - from.y, to.x - from.x); g.translate(x, y); g.rotate(ang); g.strokeStyle = '#c79bff'; g.lineWidth = 8 * (1 - t) + 2; g.globalAlpha = 1 - t * .5; g.shadowColor = '#a35bff'; g.shadowBlur = 16; g.beginPath(); g.arc(-40, 0, 60 + t * 40, -.7, .7); g.stroke();
        if (k === 0) { g.rotate(-ang); g.globalCompositeOperation = 'source-over'; g.shadowBlur = 0; g.font = 'bold 26px ' + FONT; g.fillStyle = '#f3e8ff'; g.textAlign = 'center'; g.fillText('规则原则'[Math.floor(o.t / 8) % 4], 0, -60); } return false; } }); });
    },
    /* 封禁：红色「封」字印章砸下 + 锁链 */
    ban(from, to) {
      return new Promise(res => obj({ draw(o) { const t = o.t / 80; if (t >= 1) return true; g.translate(to.x, to.y); const s = o.t < 12 ? 3 - 2 * (o.t / 12) : 1; if (o.t === 12) { res(); burst(to.x, to.y, '#ff4d4d', '#ff9a9a', 50, 14); }
        g.globalAlpha = o.t < 12 ? o.t / 12 : (t > .8 ? (1 - t) / .2 : 1);
        if (o.t > 12) { const L = Math.min(1, (o.t - 12) / 10) * 220; g.strokeStyle = '#ffb0b0'; g.lineWidth = 7; g.setLineDash([16, 8]); g.shadowColor = '#ff3030'; g.shadowBlur = 14; for (const r of [.7, -.7]) { g.save(); g.rotate(r); g.beginPath(); g.moveTo(-L, 0); g.lineTo(L, 0); g.stroke(); g.restore(); } g.setLineDash([]); }
        g.scale(s, s); g.shadowColor = '#ff2020'; g.shadowBlur = 24; g.strokeStyle = '#ff3b3b'; g.lineWidth = 8; g.beginPath(); g.arc(0, 0, 70, 0, 7); g.stroke(); g.lineWidth = 3; g.beginPath(); g.arc(0, 0, 58, 0, 7); g.stroke();
        g.globalCompositeOperation = 'source-over'; g.fillStyle = '#ff3b3bdd'; g.font = '900 70px ' + FONT; g.textAlign = 'center'; g.textBaseline = 'middle'; g.fillText('封', 0, 4); return false; } }));
    },
    /* 回血：自己脚下绿色光环升起 + 加号 */
    heal(from) {
      return new Promise(res => { const cx = from.x, cy = from === ME ? 1060 : FOE.feet.y; obj({ draw(o) { const t = o.t / 60; if (t >= 1) return true; for (let i = 0; i < 3; i++) { const r = 60 + i * 30 + t * 40; g.strokeStyle = '#7dffb0'; g.lineWidth = 4; g.globalAlpha = (1 - t) * (.9 - i * .2); g.beginPath(); g.ellipse(cx, cy - t * 220 - i * 30, r, r * .3, 0, 0, 7); g.stroke(); }
        if (o.t % 3 === 0) add({ x: cx + (Math.random() - .5) * 180, y: cy - Math.random() * 100, vy: -2 - Math.random() * 2, size: 6 + Math.random() * 6, col: '#a8ffcc', decay: .015, kind: 'plus', drag: 1 }); if (o.t === 20) res(); return false; } }); });
    },
    /* 降攻/降防：对手身上紫红色向下箭头 */
    debuff(from, to) {
      return new Promise(res => { obj({ draw(o) { const t = o.t / 50; if (t >= 1) return true; for (let i = 0; i < 4; i++) { const x = to.x - 90 + i * 60, y = to.y - 160 + ((o.t * 6 + i * 40) % 240); g.globalAlpha = .8 * (1 - t * .6); g.fillStyle = '#ff5a8a'; g.shadowColor = '#ff3d6e'; g.shadowBlur = 14; g.beginPath(); g.moveTo(x - 16, y - 20); g.lineTo(x + 16, y - 20); g.lineTo(x + 16, y); g.lineTo(x + 28, y); g.lineTo(x, y + 30); g.lineTo(x - 28, y); g.lineTo(x - 16, y); g.fill(); } if (o.t === 10) res(); return false; } }); });
    },
    /* 服务器繁忙：故障闪烁，什么都没打出去 */
    glitch(from) {
      return new Promise(res => obj({ draw(o) { if (o.t > 40) { res(); return true; } g.globalCompositeOperation = 'source-over'; g.globalAlpha = .8; for (let i = 0; i < 6; i++) { g.fillStyle = ['#ff3d6e', '#2affef', '#ffffff'][i % 3]; g.fillRect(from.x - 140 + Math.random() * 200, from.y - 200 + Math.random() * 260, 40 + Math.random() * 120, 4 + Math.random() * 10); }
        g.font = 'bold 28px ' + FONT; g.fillStyle = '#fff'; g.textAlign = 'center'; g.fillText('503 服务器繁忙', from.x, from.y - 230); return false; } }));
    },
  };
  function dizzy(at) { obj({ draw(o) { if (o.t > 150) return true; g.translate(at.x, at.y - 170); for (let i = 0; i < 3; i++) { const a = o.t * .08 + i * 2.1; g.save(); g.translate(Math.cos(a) * 50, Math.sin(a) * 14); g.rotate(o.t * .1); g.fillStyle = '#ffe066'; g.beginPath(); for (let j = 0; j < 10; j++) { const r = j % 2 ? 6 : 14, b = j / 10 * Math.PI * 2; g.lineTo(Math.cos(b) * r, Math.sin(b) * r); } g.fill(); g.restore(); } return false; } }); }

  /* ===== 施法动作 =====（dir=1 朝右边的敌人，-1 朝左边的我方） */
  function POSE(name, d) {
    const T = (x, y, r, sx = 1, sy = 1) => ({ transform: `translate(${x * d}px,${y}px) rotate(${r * d}deg) scale(${sx},${sy})` });
    const P0 = { transform: 'none' };
    switch (name) {
      case 'book': return [P0, { ...T(-6, 4, -6, 1.04, .95), offset: .3 }, { ...T(8, -16, 5, .98, 1.05), offset: .55 }, { ...T(6, -12, 4), offset: .85 }, P0];
      case 'charge': return [P0, { ...T(0, 0, 0, 1.06, .9), offset: .15 }, { ...T(-2, 0, 0, 1.06, .9), offset: .3 }, { ...T(2, 0, 0, 1.06, .9), offset: .45 }, { ...T(-2, 0, 0, 1.06, .9), offset: .6 }, { ...T(0, -46, 0, .96, 1.06), offset: .78 }, { ...T(0, -40, 0), offset: .9 }, P0];
      case 'preach': return [P0, { ...T(10, 0, 6), offset: .2 }, { ...T(0, 0, -2), offset: .4 }, { ...T(10, 0, 6), offset: .6 }, { ...T(0, 0, -2), offset: .8 }, P0];
      case 'point': return [P0, { ...T(-8, 0, -4), offset: .25 }, { ...T(22, -6, 8, 1.03, 1.03), offset: .45 }, { ...T(20, -6, 8), offset: .75 }, P0];
      case 'swipe': return [P0, { ...T(-8, 0, -8), offset: .3 }, { ...T(20, 4, 10, 1.04, 1.04), offset: .5 }, { ...T(16, 2, 8), offset: .8 }, P0];
      case 'hop': return [P0, { ...T(0, 0, 0, 1.05, .92), offset: .2 }, { ...T(0, -30, 0, .97, 1.05), offset: .5 }, { ...T(0, 0, 0, 1.04, .94), offset: .8 }, P0];
      case 'spin': return [P0, { ...T(0, -10, -12, 1, 1), offset: .3 }, { ...T(0, -18, 12, 1, 1), offset: .6 }, P0];
      case 'stagger': return [P0, { ...T(-6, 2, -10), offset: .3 }, { ...T(6, 2, 10), offset: .6 }, P0];
    }
    return [P0, P0];
  }
  function pose(side, name, ms, aura) {
    const u = side === 'me' ? $('hdMe') : $('hdFoe'); if (!u) return Promise.resolve();
    if (aura) u.classList.add(aura);
    const d = side === 'me' ? 1 : -1;
    return u.querySelector('.body').animate(POSE(name, d), { duration: ms, easing: 'ease-in-out' }).finished.then(() => aura && u.classList.remove(aura));
  }

  /* 技能 → 特效 + 动作 + 颜色 */
  function fxPlan(sk, srcType) {
    if (sk.eff === 'miss') return { fx: 'glitch', pose: 'stagger', aura: null, cut: null };
    if (sk.eff === 'ban' || sk.risk === 'ban' && sk.pw <= 30) return { fx: 'ban', pose: 'point', aura: 'aura-p', cut: '#e8243c' };
    if (sk.eff === 'conf') return { fx: 'preach', pose: 'preach', aura: 'aura-p', cut: '#8a3ffc' };
    if (sk.eff === 'heal') return { fx: 'heal', pose: 'hop', aura: 'aura-c', cut: '#1fae7e', self: true };
    if (sk.eff === 'acc' && sk.pw >= 70) return { fx: 'beam', pose: 'charge', aura: 'aura-g', cut: '#d99a00', ms: 1700 };
    if (sk.eff === 'spDn' || sk.eff === 'defDn') return { fx: 'debuff', pose: 'swipe', aura: 'aura-k', cut: '#e8357e' };
    const byType = {
      '长文': { fx: 'text', pose: 'book', aura: 'aura-o', cut: '#ff7a3c' },
      '代码': { fx: 'code', pose: 'swipe', aura: 'aura-b', cut: '#3a63e8' },
      '流量': { fx: 'flow', pose: 'hop', aura: 'aura-k', cut: '#e8357e' },
      '多模态': { fx: 'multi', pose: 'spin', aura: 'aura-c', cut: '#1fae7e' },
      '搜索': { fx: 'bolt', pose: 'point', aura: 'aura-g', cut: '#e8a10c' },
    };
    return byType[srcType] || byType['代码'];
  }

  /* ---------- 镜头/工具 ---------- */
  function shake(power = 10, ms = 380) { const c = $('hdCam'); if (!c) return; const t0 = performance.now(); (function f() { const t = (performance.now() - t0) / ms; if (t >= 1) { c.style.transform = ''; return; } const k = power * (1 - t); c.style.transform = `translate(${(Math.random() - .5) * 2 * k}px,${(Math.random() - .5) * 2 * k}px)`; requestAnimationFrame(f); })(); }
  function pop(cls, text, x, y) { const d = document.createElement('div'); d.className = cls; d.textContent = text; d.style.left = x + 'px'; d.style.top = y + 'px'; $('field').appendChild(d); setTimeout(() => d.remove(), 1400); }
  function unitEl(side) { return side === 'me' ? $('hdMe') : $('hdFoe'); }
  function hurtFx(side) { const u = unitEl(side); u.classList.add('flash', 'hurt'); setTimeout(() => u.classList.remove('flash'), 130); setTimeout(() => u.classList.remove('hurt'), 460); }
  async function cutin(isPlayer, name, who, img, col) {
    const c = $('hdCut'); c.className = isPlayer ? '' : 'foe';
    c.querySelector(".band").style.background = `linear-gradient(${isPlayer ? 90 : 270}deg,${col}55,${col} 45%,${col}ee)`;
    c.querySelector('.name').textContent = name; c.querySelector('.who').textContent = who; const im = c.querySelector('img'); const a = artSrc(img); im.src = a.src; im.style.imageRendering = a.px ? 'pixelated' : '';
    $('hdDim').style.opacity = .5; void c.offsetWidth; c.classList.add('go'); await sleep(950); c.classList.remove('go'); $('hdDim').style.opacity = 0;
  }

  /* ---------- 信息面板 ---------- */
  const PREV = { me: { key: null, r: 1 }, foe: { key: null, r: 1 } };
  const ST_NAME = { ban: '封禁', conf: '混乱', ghost: '隐身', over: '过载' };
  function plate(side, m, extra) {
    const el = side === 'me' ? $('aCard') : $('eCard'); if (!el || !m) return;
    const r = Math.max(0, m.hp / m.hpMax); const a = artSrc(m.art);
    const prev = PREV[side].key === m.key ? PREV[side].r : r;
    const cls = r <= .2 ? 'low' : (r <= .5 ? 'mid' : '');
    el.innerHTML = `<div class="av"><img class="${a.px ? 'px' : ''}" src="${a.src}"></div>` +
      `<div class="row">${m.name} <span class="sex ${m.sex === '♂' ? 'm' : ''}">${m.sex || '♀'}</span><span class="tpc t-${m.type}">${(m.type || '?')[0]}</span>` +
      (m.st ? `<span class="st ${m.st}">${ST_NAME[m.st] || m.st}</span>` : '') + `<span class="lv">Lv${m.lv}</span></div>` +
      `<div class="hp"><i class="gh" style="width:${Math.max(prev, r) * 100}%"></i><i class="v ${cls}" style="width:${r * 100}%"></i></div>` +
      (side === 'me' ? `<div class="sub"><span>HP ${Math.max(0, m.hp)}/${m.hpMax}</span><span>${m.type}</span></div>` : '') + (extra || '');
    const gh = el.querySelector('.gh'); requestAnimationFrame(() => requestAnimationFrame(() => { gh.style.width = r * 100 + '%'; }));
    PREV[side] = { key: m.key, r };
  }
  function setUnit(side, m) {
    const u = unitEl(side); if (!u || !m) return; const img = u.querySelector('img'); const a = artSrc(m.art);
    if (img.dataset.k !== m.art) { img.src = a.src; img.dataset.k = m.art; img.className = a.px ? 'px' : ''; }
    u.classList.toggle('tall', a.src.indexOf('boss_') >= 0);   /* 真人 Boss 是全身比例，站位框放大 */
  }
  function setBg(region) {
    const r = BG[region] || 'plaza'; const img = $('hdBg'); if (img && img.dataset.r !== r) { img.src = 'art/bg/' + r + '.jpg'; img.dataset.r = r; }
    const loc = $('hdLoc'); if (loc) { const era = (typeof eraInfo === 'function') ? eraInfo() : null; loc.innerHTML = (REGION_NAME[region] || '') + '<small>' + (era ? era.y + ' · ' + era.name : '') + '</small>'; }
  }

  /* ---------- 对外接口 ---------- */
  const api = {
    artSrc,
    init() {
      if (g) return; const cv = $('hdFx'); if (!cv) return; g = cv.getContext('2d');
      for (let k = 0; k < 36; k++) add({ x: Math.random() * 780, y: Math.random() * 1120, vx: (Math.random() - .5) * .3, vy: -.2 - Math.random() * .4, size: 1 + Math.random() * 2.5, col: '#fff7d6', life: 1e9, decay: 0, kind: 'mote', ph: Math.random() * 6 });
      ring('hdR1', '#7ab8ff'); ring('hdR2', '#ffd76a'); fit(); tick();
    },
    fit,
    render(S, region) {
      api.init(); setBg(region);
      const a = S.party[S.ai], f = S.foe;
      if (a) { setUnit('me', a); plate('me', a); }
      if (f) { setUnit('foe', f); plate('foe', f); }
      const ch = $('hdSpend'); if (ch) ch.textContent = '$' + (S.total + S.money);
    },
    /* 入场：斜条转场 + 横幅 + 双方滑入 */
    async enter(title, isBoss) {
      api.init();
      $('eCard').classList.add('plate', 'out-l'); $('aCard').classList.add('plate', 'out-r');
      const w = $('hdWipe'); w.innerHTML = ''; for (let i = 0; i < 8; i++) { const b = document.createElement('i'); b.style.top = (i * 14 - 8) + '%'; w.appendChild(b); }
      const bars = [...w.children]; const bn = $('hdBanner'); bn.className = isBoss ? 'boss' : ''; bn.firstElementChild.textContent = title; bn.style.opacity = 1;
      const foe = $('hdFoe'); foe.style.opacity = 1; foe.getAnimations().forEach(x => x.cancel()); const me = $('hdMe'); me.style.opacity = 0; me.getAnimations().forEach(x => x.cancel());
      await bn.animate([{ transform: 'scaleX(0)' }, { transform: 'scaleX(1)' }], { duration: 300, easing: 'cubic-bezier(.2,1.4,.4,1)' }).finished; await sleep(isBoss ? 1100 : 700);
      bn.animate([{ opacity: 1 }, { opacity: 0 }], { duration: 250, fill: 'forwards' }).finished.then(() => { bn.style.opacity = 0; bn.getAnimations().forEach(x => x.cancel()); });
      foe.animate([{ transform: 'translateX(200px)', filter: 'brightness(0)' }, { transform: 'translateX(0)', filter: 'brightness(0)', offset: .7 }, { transform: 'translateX(0)', filter: 'brightness(1)' }], { duration: 1300, easing: 'cubic-bezier(.2,.9,.3,1)' });
      await Promise.all(bars.map((b, i) => b.animate([{ transform: 'skewY(-12deg) translateX(0)' }, { transform: `skewY(-12deg) translateX(${i % 2 ? '' : '-'}110%)` }], { duration: 520, delay: i * 40, easing: 'cubic-bezier(.7,0,.3,1)', fill: 'forwards' }).finished));
      w.innerHTML = ''; $('eCard').classList.remove('out-l');
      if (isBoss) { shake(8, 500); burst(FOE.x, FOE.y, '#ff6a6a', '#ffd76a', 50, 14); }
    },
    prep() { api.init(); $('hdFoe').style.opacity = 0; $('hdMe').style.opacity = 0; $('eCard').classList.add('plate', 'out-l'); $('aCard').classList.add('plate', 'out-r'); },
    async allyIn() { const me = $('hdMe'); me.style.opacity = 1; await me.animate([{ transform: 'translateX(-220px)' }, { transform: 'translateX(0)' }], { duration: 700, easing: 'cubic-bezier(.2,.9,.3,1)' }).finished; $('aCard').classList.remove('out-r'); rise(ME.x, ME.y - 60, '#ffd76a', 30); },
    /* 出招：动作 + 特效；返回时就是命中那一刻 */
    async cast(isPlayer, sk, src) {
      api.init();
      const plan = fxPlan(sk, src.type); const side = isPlayer ? 'me' : 'foe'; const { from, to } = posOf(isPlayer);
      const big = sk.pw >= 60 || plan.fx === 'beam' || plan.fx === 'ban';
      if (big && plan.cut) await cutin(isPlayer, sk.n, (src.ref || src.name || '').toUpperCase(), src.art, plan.cut);
      const hand = from.hand || from;
      if (plan.fx === 'beam') { pose(side, plan.pose, plan.ms || 1700, plan.aura); await FX.beam({ x: from.x, y: from.y - 40 }, to); return plan; }
      const p = pose(side, plan.pose, 1000, plan.aura); await sleep(300);
      await FX[plan.fx](plan.self ? from : hand, to);
      p.then(() => {}); return plan;
    },
    /* 命中：闪白、抖动、震屏、伤害数字 */
    hit(isPlayerSrc, dmg, mul) {
      const side = isPlayerSrc ? 'foe' : 'me'; hurtFx(side); shake(mul > 1 ? 14 : 8, mul > 1 ? 440 : 320);
      if (mul > 1) $('hdWhite').animate([{ opacity: .45 }, { opacity: 0 }], { duration: 180 });
      if (isPlayerSrc) { pop('hdNum', '-' + dmg, 222, 150); if (mul > 1) setTimeout(() => pop('hdTag', '克制 ×' + mul + ' 效果拔群！', 200, 126), 90); else if (mul < 1) setTimeout(() => pop('hdTag weak', '被抵抗', 240, 126), 90); }
      else { pop('hdNum me', '-' + dmg, 70, 360); if (mul > 1) setTimeout(() => pop('hdTag', '被克制 ×' + mul, 60, 336), 90); }
    },
    heal(isPlayer, n) { pop('hdNum heal', '+' + n, isPlayer ? 80 : 240, isPlayer ? 360 : 150); },
    money(n) { pop('hdNum money', '-$' + n, 150, 500); },
    dizzy(isPlayerTarget) { dizzy(isPlayerTarget ? ME : FOE); },
    hurt(side) { hurtFx(side); shake(6, 260); },
    async faint(side) { const u = unitEl(side); const at = side === 'me' ? ME : FOE; rise(at.x, at.y, '#cfe3ff', 80); await u.animate([{ opacity: 1, filter: 'brightness(1)' }, { opacity: 1, filter: 'brightness(3)', offset: .3 }, { opacity: 0, filter: 'brightness(3)', transform: 'translateY(-30px) scaleY(1.1)' }], { duration: 900, fill: 'forwards' }).finished; },
    revive(side) { const u = unitEl(side); u.getAnimations().forEach(x => x.cancel()); u.style.opacity = 1; const at = side === 'me' ? ME : FOE; rise(at.x, at.y, '#ffd76a', 40); u.animate([{ filter: 'brightness(3)' }, { filter: 'brightness(1)' }], { duration: 600 }); },
    win() { pose('me', 'hop', 700, 'aura-g'); starsFx(ME.x, ME.y - 120); },
  };
  return api;
})();
