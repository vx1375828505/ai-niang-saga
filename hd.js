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
  const HD_ART = { claude:1, deepseek:1, doubao:1, gemini:1, glm:1, gpt:1, kimi:1, qianwen:1, qwen:'qianwen', wolf:1, claude_maid:1, claude_noble:1, grok:1, minimax:1,
    gpt_v2:1, gpt_v3:1, gemini_v2:1, deepseek_v2:1, kimi_v2:1, qianwen_v2:1, doubao_v2:1, grok_v2:1, glm_v2:1, gemini_v3:1, deepseek_v3:1,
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
  const txt = (str, x, y, size, fill = '#fff', stroke = '#000', w = 6) => { g.globalCompositeOperation = 'source-over'; g.font = `900 ${size}px ${FONT}`; g.textAlign = 'center'; g.textBaseline = 'middle'; if (w) { g.lineWidth = w; g.strokeStyle = stroke; g.strokeText(str, x, y); } g.fillStyle = fill; g.fillText(str, x, y); };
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

    /* ===== 真人 Boss 专属（抽象）招式 ===== */
    /* 梁文锋「嘘」：巨大的「嘘——」压屏 + 对手头上静音喇叭 + 全屏变灰 */
    shush(from, to) {
      return new Promise(res => obj({ draw(o) { const t = o.t / 100; if (t >= 1) return true; const a = t < .1 ? t / .1 : (t > .8 ? (1 - t) / .2 : 1);
        g.globalCompositeOperation = 'source-over'; g.globalAlpha = .35 * a; g.fillStyle = '#20242c'; g.fillRect(0, 0, 780, 1120);
        g.globalAlpha = a; const k = o.t < 14 ? 2.4 - 1.4 * (o.t / 14) : 1; g.save(); g.translate(390, 560); g.scale(k, k); txt('嘘——', 0, 0, 120, '#ffffff', '#1c3e9c', 14); g.restore();
        g.save(); g.translate(to.x, to.y - 190); g.fillStyle = '#ffffff'; g.strokeStyle = '#1c3e9c'; g.lineWidth = 6; g.beginPath(); g.moveTo(-40, -16); g.lineTo(-16, -16); g.lineTo(12, -40); g.lineTo(12, 40); g.lineTo(-16, 16); g.lineTo(-40, 16); g.closePath(); g.fill(); g.stroke();
        g.strokeStyle = '#ff3b3b'; g.lineWidth = 9; g.beginPath(); g.moveTo(-52, -48); g.lineTo(52, 48); g.stroke(); g.restore();
        if (o.t === 16) { res(); burst(to.x, to.y, '#ffffff', '#4a8aff', 30, 10); } return false; } }));
    },
    /* 服务器繁忙：满屏弹窗，越弹越多 */
    popups(from) {
      const W = []; for (let i = 0; i < 16; i++) W.push({ x: 40 + Math.random() * 470, y: 80 + Math.random() * 760, d: i * 5 });
      return new Promise(res => obj({ draw(o) { if (o.t > 130) return true; const fade = o.t > 110 ? (130 - o.t) / 20 : 1; g.globalCompositeOperation = 'source-over';
        W.forEach(w => { if (o.t < w.d) return; g.globalAlpha = fade; g.fillStyle = '#00000055'; g.fillRect(w.x + 6, w.y + 6, 270, 110); g.fillStyle = '#f4f6fb'; g.fillRect(w.x, w.y, 270, 110); g.fillStyle = '#3a63e8'; g.fillRect(w.x, w.y, 270, 26); g.fillStyle = '#fff'; g.font = 'bold 16px ' + FONT; g.textAlign = 'left'; g.textBaseline = 'middle'; g.fillText('DeepSeek', w.x + 10, w.y + 13); g.fillText('×', w.x + 250, w.y + 13);
          g.fillStyle = '#222'; g.font = 'bold 20px ' + FONT; g.fillText('服务器繁忙，', w.x + 18, w.y + 56); g.fillText('请稍后再试。', w.x + 18, w.y + 86); });
        if (o.t === 30) res(); return false; } }));
    },
    /* 价格屠夫 / 显卡涨价：价签从天上砸下来 */
    prices(from, to, sk) {
      const L = (sk && sk.labels) || ['¥1', '¥0.1', '白送']; const up = sk && sk.up;
      return new Promise(res => { let hit = false; L.forEach((lab, i) => obj({ draw(o) { const t = (o.t - i * 9) / 26; if (t < 0) return false; if (t > 2.2) return true;
        const x = to.x - 120 + i * (240 / Math.max(1, L.length - 1)), y = t < 1 ? -60 + (to.y - 40 + 60) * t * t : to.y - 40 - Math.abs(Math.sin((t - 1) * 6)) * 30 * (2.2 - t);
        if (t >= 1 && !o.l) { o.l = 1; burst(x, to.y - 20, '#fff6c8', up ? '#ff5a5a' : '#ffd76a', 18, 10); shake(5, 160); if (!hit) { hit = true; res(); } }
        g.globalAlpha = t > 1.8 ? (2.2 - t) / .4 : 1; g.save(); g.translate(x, y); g.rotate(Math.sin(o.t * .2 + i) * .2); g.globalCompositeOperation = 'source-over';
        g.fillStyle = up ? '#ff4d4d' : '#ffd54a'; g.strokeStyle = '#3a2a10'; g.lineWidth = 4; g.beginPath(); g.moveTo(-60, -30); g.lineTo(44, -30); g.lineTo(66, 0); g.lineTo(44, 30); g.lineTo(-60, 30); g.closePath(); g.fill(); g.stroke();
        g.fillStyle = '#3a2a10'; g.beginPath(); g.arc(46, 0, 6, 0, 7); g.fill(); txt(lab, -8, 2, 30, '#fff', '#3a2a10', 5); g.restore(); return false; } })); });
    },
    /* 开源一拳：蓝色大鲸鱼背着「权重.zip」冲过去 */
    whale(from, to) {
      return new Promise(res => { let f = false; obj({ draw(o) { const t = o.t / 44; if (t >= 1.3) return true; const e = Math.min(1, t); const x = from.x + (to.x - from.x) * e, y = from.y + (to.y - from.y) * e - Math.sin(e * Math.PI) * 160;
        if (o.t % 2 === 0) for (let k = 0; k < 3; k++) add({ x: x - 60, y: y + (Math.random() - .5) * 60, vx: -2 - Math.random() * 3, vy: (Math.random() - .5) * 2, size: 6 + Math.random() * 8, col: '#7ab8ff', decay: .03, kind: 'glow2', drag: .96 });
        if (t < 1) { g.save(); g.translate(x, y); g.rotate(Math.atan2(to.y - from.y, to.x - from.x) * (from.x < to.x ? 1 : -1) * .5); if (from.x > to.x) g.scale(-1, 1); g.globalCompositeOperation = 'source-over'; g.shadowColor = '#4a8aff'; g.shadowBlur = 30;
          g.fillStyle = '#3d7bff'; g.strokeStyle = '#dff0ff'; g.lineWidth = 5; g.beginPath(); g.ellipse(0, 0, 110, 52, 0, 0, 7); g.fill(); g.stroke(); g.beginPath(); g.moveTo(-100, 0); g.lineTo(-170, -50); g.lineTo(-150, 0); g.lineTo(-170, 50); g.closePath(); g.fill(); g.stroke();
          g.shadowBlur = 0; g.fillStyle = '#fff'; g.beginPath(); g.arc(70, -14, 8, 0, 7); g.fill(); txt('权重.zip', -10, 12, 28, '#fff', '#1c3e9c', 5); g.restore(); }
        if (!f && t >= 1) { f = true; res(); burst(to.x, to.y, '#dff0ff', '#3d7bff', 110, 22); shake(18, 500); } return false; } }); });
    },
    /* 奥特曼「尝尝这个！」：头顶举起发光的绳结 → 一道闪电劈下来 */
    async trytaste(from, to) {
      const top = { x: from.x - 30, y: from.y - 170 };
      await new Promise(r => obj({ draw(o) { if (o.t > 40) { r(); return true; } const k = Math.min(1, o.t / 12); g.translate(top.x, top.y); g.rotate(o.t * .05); g.globalAlpha = k; g.shadowColor = '#bfe8ff'; g.shadowBlur = 30; g.strokeStyle = '#f2fbff'; g.lineWidth = 7;
        for (let i = 0; i < 6; i++) { g.save(); g.rotate(i * Math.PI / 3); g.beginPath(); g.ellipse(0, -26, 18, 36, 0, 0, 7); g.stroke(); g.restore(); } g.rotate(-o.t * .05); glowDot(0, 0, 120, '#9fd8ff', .4 * k);
        g.shadowBlur = 0; g.globalAlpha = k; txt('尝尝这个！', 0, 120, 54, '#ffffff', '#0d5c8a', 9); return false; } }));
      return new Promise(res => { let f = false; obj({ pts: null, draw(o) { if (o.t > 30) return true; if (!o.pts || o.t % 3 === 0) { o.pts = [[top.x, top.y]]; for (let i = 1; i <= 8; i++) { const u = i / 8; o.pts.push([top.x + (to.x - top.x) * u + (Math.random() - .5) * 70, top.y + (to.y - top.y) * u]); } }
        g.strokeStyle = '#f2fbff'; g.shadowColor = '#4ab8ff'; g.shadowBlur = 28; g.lineWidth = o.t < 8 ? 12 : 6; g.globalAlpha = o.t > 22 ? (30 - o.t) / 8 : 1; g.beginPath(); o.pts.forEach(([x, y], i) => i ? g.lineTo(x, y) : g.moveTo(x, y)); g.stroke();
        if (!f && o.t >= 2) { f = true; res(); burst(to.x, to.y, '#f2fbff', '#4ab8ff', 100, 20); $('hdWhite').animate([{ opacity: .6 }, { opacity: 0 }], { duration: 260 }); } return false; } }); });
    },
    /* 下周发布：倒计时 7→1，然后「延期」又变回 7 天 */
    countdown(from) {
      return new Promise(res => obj({ draw(o) { if (o.t > 150) { res(); return true; } const n = o.t < 105 ? 7 - Math.floor(o.t / 15) : 7; g.globalCompositeOperation = 'source-over'; const y = 330;
        g.globalAlpha = o.t > 135 ? (150 - o.t) / 15 : 1; g.fillStyle = '#0b1020cc'; g.fillRect(190, y - 110, 400, 230); g.strokeStyle = '#7ab8ff'; g.lineWidth = 4; g.strokeRect(190, y - 110, 400, 230);
        txt('距离 新模型 发布', 390, y - 68, 30, '#bfe0ff', '#0b1020', 4); txt(n + ' 天', 390, y + 20, 100, o.t >= 105 ? '#ffd76a' : '#ffffff', '#0b1020', 8);
        if (o.t >= 105) { g.save(); g.translate(500, y + 70); g.rotate(-.25); g.strokeStyle = '#ff3b3b'; g.lineWidth = 6; g.strokeRect(-80, -30, 160, 60); txt('延期', 0, 2, 44, '#ff3b3b', '#00000000', 0); g.restore(); }
        return false; } }));
    },
    /* 画大饼：一张写着 AGI 的大饼从天而降 */
    pie(from, to) {
      return new Promise(res => { let f = false; obj({ draw(o) { const t = o.t / 34; if (t > 2.2) return true; const land = to.y - 120; const y = t < 1 ? -200 + (land + 200) * t * t : land; const sq = t < 1 ? 1 : 1 + Math.max(0, .3 - (t - 1)) ;
        if (!f && t >= 1) { f = true; res(); shake(14, 400); for (let k = 0; k < 30; k++) add({ x: to.x, y: land + 40, vx: (Math.random() - .5) * 16, vy: -4 - Math.random() * 6, g: .4, size: 4 + Math.random() * 5, col: '#e0a24a', decay: .02, kind: 'glow2', drag: .97 }); }
        g.globalAlpha = t > 1.8 ? (2.2 - t) / .4 : 1; g.globalCompositeOperation = 'source-over'; g.save(); g.translate(to.x, y); g.scale(sq, 1 / sq);
        g.fillStyle = '#c97a2a'; g.strokeStyle = '#5a3210'; g.lineWidth = 6; g.beginPath(); g.ellipse(0, 0, 190, 80, 0, 0, 7); g.fill(); g.stroke(); g.fillStyle = '#f0c070'; g.beginPath(); g.ellipse(0, -8, 160, 60, 0, 0, 7); g.fill();
        for (let i = 0; i < 9; i++) { g.fillStyle = '#7a4a1a'; g.beginPath(); g.arc(-120 + i * 30, -8 + Math.sin(i * 2) * 26, 5, 0, 7); g.fill(); } txt('AGI', 0, -6, 64, '#fff6d8', '#8a4a10', 8); g.restore(); return false; } }); });
    },
    /* 员工联名信：漫天信纸糊过去 */
    letters(from, to) {
      return new Promise(res => { obj({ draw(o) { if (o.t > 70) return true; if (o.t < 40) for (let k = 0; k < 3; k++) { const sx = Math.random() < .5 ? -20 : 800, sy = Math.random() * 1100; add({ x: sx, y: sy, vx: (to.x - sx) / 30, vy: (to.y - sy) / 30, drag: 1, kind: 'paper', rot: Math.random() * 6, vr: (Math.random() - .5) * .4, decay: .03 }); }
        g.globalAlpha = o.t > 55 ? (70 - o.t) / 15 : 1; txt('联名信 ×700', to.x, to.y - 240, 46, '#fff8e8', '#5a3210', 7); if (o.t === 30) { res(); burst(to.x, to.y, '#fff8e8', '#e0b88a', 50, 14); } return false; } }); });
    },
    /* 深夜发推：一串推文气泡飞过去 */
    tweets(from, to) {
      const T = ['3:00 AM', '哈哈哈', '真的吗？', '!!', '马上', '重要', '……', '有意思'];
      return new Promise(res => { let hit = false; for (let i = 0; i < 9; i++) obj({ draw(o) { const t = (o.t - i * 6) / 30; if (t < 0) return false; if (t >= 1) { if (!hit) { hit = true; res(); } burst(to.x + (Math.random() - .5) * 80, to.y, '#ffffff', '#4ab8ff', 10, 8); return true; }
        const x = from.x + (to.x - from.x) * t, y = from.y - 60 + (to.y - from.y + 60) * t - Math.sin(t * Math.PI) * (80 + i * 14); g.globalCompositeOperation = 'source-over'; g.fillStyle = '#ffffff'; g.strokeStyle = '#1d1d24'; g.lineWidth = 3;
        g.beginPath(); g.roundRect ? g.roundRect(x - 64, y - 24, 128, 48, 16) : g.rect(x - 64, y - 24, 128, 48); g.fill(); g.stroke(); txt(T[i % T.length], x, y + 2, 22, '#1d1d24', '#00000000', 0); return false; } }); });
    },
    /* 火箭升空 …… 然后掉下来砸中 */
    rocket(from, to) {
      return new Promise(res => { let f = false; obj({ draw(o) { const T1 = 34, T2 = 64; if (o.t > T2 + 20) return true; let x, y, ang;
        if (o.t < T1) { const t = o.t / T1; x = from.x + 40; y = from.y - t * t * (from.y + 200); ang = 0; } else { const t = Math.min(1, (o.t - T1) / (T2 - T1)); x = to.x + (1 - t) * 160; y = -200 + (to.y + 200) * t * t; ang = Math.PI + .5; }
        if (o.t < T2) { for (let k = 0; k < 3; k++) add({ x: x - Math.sin(ang) * -60, y: y + Math.cos(ang) * 60, vx: (Math.random() - .5) * 3, vy: (o.t < T1 ? 4 : -4) + Math.random() * 2, size: 10 + Math.random() * 10, col: Math.random() < .5 ? '#ffb347' : '#ff5a1f', decay: .04, kind: 'glow', drag: .95 });
          g.globalCompositeOperation = 'source-over'; g.save(); g.translate(x, y); g.rotate(ang); g.fillStyle = '#eceef6'; g.strokeStyle = '#1d1d24'; g.lineWidth = 4; g.beginPath(); g.moveTo(0, -70); g.quadraticCurveTo(26, -30, 22, 50); g.lineTo(-22, 50); g.quadraticCurveTo(-26, -30, 0, -70); g.fill(); g.stroke();
          g.fillStyle = '#4ab8ff'; g.beginPath(); g.arc(0, -16, 10, 0, 7); g.fill(); g.stroke(); g.fillStyle = '#c83a3a'; g.beginPath(); g.moveTo(-22, 30); g.lineTo(-40, 64); g.lineTo(-22, 54); g.fill(); g.stroke(); g.beginPath(); g.moveTo(22, 30); g.lineTo(40, 64); g.lineTo(22, 54); g.fill(); g.stroke(); g.restore(); }
        if (!f && o.t >= T2) { f = true; res(); burst(to.x, to.y, '#fff1b0', '#ff5a1f', 130, 24); shake(22, 600); $('hdWhite').animate([{ opacity: .7 }, { opacity: 0 }], { duration: 300 }); }
        if (o.t >= T2) { g.globalAlpha = (T2 + 20 - o.t) / 20; txt('软着陆（并没有）', to.x, to.y - 220, 40, '#ffd76a', '#5a1a00', 7); } return false; } }); });
    },
    /* 加成：自己身上闪光 + 一行字（皮衣反光 / Grok 上线） */
    sparkle(from, to, sk) {
      const label = (sk && sk.fxText) || '状态 提升';
      return new Promise(res => { obj({ draw(o) { if (o.t > 80) return true; if (o.t % 3 === 0) add({ x: from.x + (Math.random() - .5) * 160, y: from.y - Math.random() * 260, vx: 0, vy: -.5, size: 8 + Math.random() * 10, col: Math.random() < .5 ? '#ffffff' : '#ffd76a', decay: .03, kind: 'star', drag: 1 });
        g.globalAlpha = o.t < 10 ? o.t / 10 : (o.t > 64 ? (80 - o.t) / 16 : 1); txt(label, from.x, from.y - 300, 40, '#fff6c8', '#5a3a00', 7); if (o.t === 20) res(); return false; } }); });
    },
    /* 两小时演讲：屏幕中间「两小时后……」，然后声波 */
    async slides(from, to) {
      obj({ draw(o) { if (o.t > 90) return true; g.globalCompositeOperation = 'source-over'; g.globalAlpha = (o.t < 15 ? o.t / 15 : (o.t > 70 ? (90 - o.t) / 20 : 1)) * .85; g.fillStyle = '#000'; g.fillRect(0, 440, 780, 160); g.globalAlpha *= 1.15; txt('—— 两小时后 ——', 390, 520, 52, '#ffffff', '#000000', 4); return false; } });
      await sleep(700); return FX.preach(from, to);
    },
    /* 算力碾压：一柜一柜的 GPU 从天上砸下来 */
    gpus(from, to) {
      return new Promise(res => { let hit = false; for (let i = 0; i < 7; i++) obj({ draw(o) { const t = (o.t - i * 6) / 22; if (t < 0) return false; if (t > 1.6) return true; const x = to.x - 150 + (i * 53) % 300, land = to.y - 30 - (i % 3) * 40, y = t < 1 ? -120 + (land + 120) * t * t : land;
        if (t >= 1 && !o.l) { o.l = 1; burst(x, land, '#d8ff9a', '#76b900', 20, 12); shake(8, 200); if (!hit) { hit = true; res(); } }
        g.globalAlpha = t > 1.3 ? (1.6 - t) / .3 : 1; g.globalCompositeOperation = 'source-over'; g.save(); g.translate(x, y); g.rotate((i % 2 ? .12 : -.1)); g.scale(1.5, 1.5); g.fillStyle = '#2a2d34'; g.strokeStyle = '#111'; g.lineWidth = 4; g.fillRect(-70, -30, 140, 60); g.strokeRect(-70, -30, 140, 60);
        g.fillStyle = '#3a3e48'; g.strokeStyle = '#76b900'; g.lineWidth = 3; for (const fx of [-34, 30]) { g.beginPath(); g.arc(fx, 0, 20, 0, 7); g.fill(); g.stroke(); } g.fillStyle = '#76b900'; g.fillRect(-70, 24, 140, 6); g.restore(); return false; } }); });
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
      case 'leap': return [P0, { ...T(0, 0, 0, 1.08, .88), offset: .15 }, { ...T(0, -110, -4, .95, 1.08), offset: .45 }, { ...T(0, -100, 4), offset: .7 }, { ...T(0, 0, 0, 1.06, .92), offset: .88 }, P0];
      case 'dash': return [P0, { ...T(-14, 0, -6, 1.04, .96), offset: .2 }, { ...T(130, -30, 8, 1.06, 1.02), offset: .45 }, { ...T(120, -26, 6), offset: .65 }, P0];
      case 'shush': return [P0, { ...T(0, 30, 0, 1.3, 1.3), offset: .25 }, { ...T(0, 30, 0, 1.3, 1.3), offset: .75 }, P0];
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
    if (sk.fx && FX[sk.fx]) return { fx: sk.fx, pose: sk.pose || 'point', aura: sk.aura || null, cut: sk.cut || null, self: !!sk.self, ms: sk.ms };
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
  const ST_NAME = { ban: '封禁', conf: '混乱', ghost: '隐身', over: '过载', mute: '静音' };
  function plate(side, m, extra) {
    const el = side === 'me' ? $('aCard') : $('eCard'); if (!el || !m) return;
    const r = Math.max(0, m.hp / m.hpMax); const a = artSrc(m.tArt || m.art);
    const prev = PREV[side].key === m.key ? PREV[side].r : r;
    const cls = r <= .2 ? 'low' : (r <= .5 ? 'mid' : '');
    el.innerHTML = `<div class="av"><img class="${a.px ? 'px' : ''}" src="${a.src}"></div>` +
      `<div class="row">${m.name} <span class="sex ${m.sex === '♂' ? 'm' : ''}">${m.sex || '♀'}</span><span class="tpc t-${m.type}">${(m.type || '?')[0]}</span>` +
      (m.st ? `<span class="st ${m.st}">${ST_NAME[m.st] || m.st}</span>` : '') + `<span class="lv">Lv${m.lv}</span></div>` +
      `<div class="hp"><i class="gh" style="width:${Math.max(prev, r) * 100}%"></i><i class="v ${cls}" style="width:${r * 100}%"></i></div>` +
      (side === 'me' ? `<div class="sub"><span>HP ${Math.max(0, m.hp)}/${m.hpMax}</span><span class="ver">${m.verName || m.type}</span></div>` : '') + (extra || '');
    const gh = el.querySelector('.gh'); requestAnimationFrame(() => requestAnimationFrame(() => { gh.style.width = r * 100 + '%'; }));
    PREV[side] = { key: m.key, r };
  }
  function setUnit(side, m) {
    const u = unitEl(side); if (!u || !m) return; const img = u.querySelector('img'); const k = m.tArt || m.art; const a = artSrc(k);
    if (img.dataset.k !== k) { img.src = a.src; img.dataset.k = k; img.className = a.px ? 'px' : ''; }
    u.classList.toggle('tall', a.src.indexOf('boss_') >= 0);   /* 真人 Boss 是全身比例，站位框放大 */
  }
  function setBg(region) {
    const r = BG[region] || 'plaza'; const img = $('hdBg');
    if (img && img.dataset.r !== r) { img.src = (typeof SCIFI !== 'undefined') ? SCIFI.bg(r) : 'art/bg/' + r + '.jpg'; img.dataset.r = r; }
    const loc = $('hdLoc'); if (loc) { const era = (typeof eraInfo === 'function') ? eraInfo() : null; loc.innerHTML = (REGION_NAME[region] || '') + '<small>' + (era ? era.y + ' · ' + era.name : '') + '</small>'; }
  }

  /* ---------- 思考强度：赛亚人 式 气场 + 变身 ---------- */
  /* 我方 立绘 在 特效 画布 上 大约 占 x 48–382、y 636–1076 */
  const BODY = { x: 214, top: 650, feet: 1070 };
  let AURA = 0, auraOn = false;
  const AURA_C = { 2: ['#ffd84a', '#fff3a0'], 3: ['#ffc21a', '#b27bff'] };
  function bolt(x, y, len, col) {
    g.strokeStyle = col; g.lineWidth = 2.5; g.shadowColor = col; g.shadowBlur = 14; g.beginPath(); g.moveTo(x, y);
    let px = x, py = y; for (let i = 0; i < 6; i++) { px += (Math.random() - .5) * 46; py += len / 6; g.lineTo(px, py); } g.stroke(); g.shadowBlur = 0;
  }
  function auraDraw(o) {
    if (!AURA) { auraOn = false; return true; }
    const me = $('hdMe'); if (!me || me.style.opacity === '0') return false;
    const L = AURA, [c1, c2] = AURA_C[L], k = L === 3 ? 1.32 : 1, cy = (BODY.top + BODY.feet) / 2, rx = 150 * k, ry = 250 * k;
    const pulse = .22 + .1 * Math.sin(o.t * .25) + (L === 3 ? .1 : 0);
    g.save(); g.translate(BODY.x, cy + 20); g.scale(1, ry / rx);
    const gr = g.createRadialGradient(0, 0, rx * .25, 0, 0, rx); gr.addColorStop(0, c1 + '00'); gr.addColorStop(.6, c1 + '55'); gr.addColorStop(.85, c2 + '33'); gr.addColorStop(1, c1 + '00');
    g.globalAlpha = pulse * 1.6; g.fillStyle = gr; g.beginPath(); g.arc(0, 0, rx, 0, 7); g.fill(); g.restore();
    /* 火焰 往上 窜：沿 身体 外圈 冒，越 往上 越 细 */
    const n = L === 3 ? 6 : 3;
    for (let i = 0; i < n; i++) {
      const a = Math.random() * Math.PI, side = Math.random() < .5 ? -1 : 1;
      const x = BODY.x + side * Math.sin(a) * rx * (.55 + Math.random() * .4), y = BODY.feet - 20 - Math.random() * (BODY.feet - BODY.top) * .85;
      add({ x, y, vx: -side * .3, vy: -(5 + Math.random() * 6) * k, size: (4 + Math.random() * 7) * k, col: Math.random() < .3 ? c2 : c1, decay: .05 + Math.random() * .03, kind: 'glow2', drag: .99 });
      if (Math.random() < .5) add({ x, y, vx: 0, vy: -(10 + Math.random() * 8) * k, size: 2 + Math.random() * 2, col: '#fff8d0', decay: .06, kind: 'streak', drag: 1 });
    }
    if (L === 3) {
      if (Math.random() < .14) bolt(BODY.x + (Math.random() - .5) * rx * 1.4, BODY.top - 40 + Math.random() * 120, 220 + Math.random() * 180, Math.random() < .5 ? '#cfe8ff' : '#e6c8ff');
      if (o.t % 46 === 0) add({ x: BODY.x, y: BODY.feet - 10, col: c1, kind: 'shock', decay: .035, size: 1 });
      if (Math.random() < .2) add({ x: BODY.x + (Math.random() - .5) * 260, y: BODY.feet, vx: (Math.random() - .5) * 2, vy: -2 - Math.random() * 4, size: 3 + Math.random() * 3, col: '#c8b8a0', decay: .02, kind: 'glow2', drag: .99 });
    }
    return false;
  }
  function setAura(L) {
    AURA = L >= 2 ? L : 0; const me = $('hdMe');
    if (me) { me.classList.toggle('aura2', AURA === 2); me.classList.toggle('aura3', AURA === 3); }
    if (AURA && !auraOn) { auraOn = true; obj({ draw: auraDraw }); }
  }
  function pillar(col, w) {
    obj({ draw(o) { if (o.t > 46) return true; const t = o.t / 46, ww = w * Math.sin(t * Math.PI);
      const gr = g.createLinearGradient(BODY.x - ww, 0, BODY.x + ww, 0); gr.addColorStop(0, col + '00'); gr.addColorStop(.5, '#ffffff'); gr.addColorStop(1, col + '00');
      g.globalAlpha = 1 - t * .5; g.fillStyle = gr; g.fillRect(BODY.x - ww, 0, ww * 2, BODY.feet); return false; } });
  }
  const THINK_TXT = ['思考：低…… 变回 Q 版', '思考：中', '思考：高！ 气 场 觉醒', '思考：MAX！！ 全力 推理'];
  /* 切换 思考 强度：往上 = 聚气 → 发白 → 光柱 → 换 造型 → 炸开；往下 = 噗 的 一声 泄气 */
  async function think(lv, prev, art) {
    api.init(); const me = $('hdMe'); if (!me) return; const img = me.querySelector('img'); const up = lv > prev;
    const col = lv >= 3 ? '#ffc21a' : lv === 2 ? '#ffd84a' : '#9fd0ff';
    let wh = null;
    if (up) {
      converge(BODY.x, BODY.top + 200, col, 30 + lv * 25); if (lv === 3) converge(BODY.x, BODY.top + 200, '#b27bff', 40);
      await sleep(380);
      wh = me.animate([{ filter: 'brightness(1)' }, { filter: 'brightness(5) saturate(0)' }], { duration: 260, fill: 'forwards' });
      pillar(col, lv === 3 ? 200 : 130); shake(5 + lv * 4, 520); await sleep(280);
    } else {
      rise(BODY.x, BODY.top + 220, '#cfd6e6', 26, 160, 260);
      wh = me.animate([{ transform: 'scale(1)' }, { transform: 'scale(.92,1.06)' }, { transform: 'scale(1)' }], { duration: 300 });
    }
    if (art && img.dataset.k !== art) { const a = artSrc(art); img.src = a.src; img.dataset.k = art; img.className = a.px ? 'px' : ''; }
    setAura(lv);
    if (up) {
      $('hdWhite').animate([{ opacity: lv === 3 ? .85 : .55 }, { opacity: 0 }], { duration: 450 });
      if (wh) wh.cancel(); me.animate([{ filter: 'brightness(2.4)' }, { filter: 'brightness(1)' }], { duration: 500 });
      burst(BODY.x, BODY.top + 180, col, '#ffffff', 40 + lv * 30, 12 + lv * 4); add({ x: BODY.x, y: BODY.feet - 10, col, kind: 'shock', decay: .03, size: 1 });
      if (lv === 3) { starsFx(BODY.x, BODY.top + 120); shake(16, 600); }
    }
    pop('hdTag' + (up ? '' : ' weak'), THINK_TXT[lv], 30, 296);
    await sleep(up ? 520 : 360);
  }

  /* ---------- 对外接口 ---------- */
  const api = {
    artSrc, think, aura: setAura,
    init() {
      if (g) return; const cv = $('hdFx'); if (!cv) return; g = cv.getContext('2d');
      for (let k = 0; k < 36; k++) add({ x: Math.random() * 780, y: Math.random() * 1120, vx: (Math.random() - .5) * .3, vy: -.2 - Math.random() * .4, size: 1 + Math.random() * 2.5, col: '#fff7d6', life: 1e9, decay: 0, kind: 'mote', ph: Math.random() * 6 });
      ring('hdR1', '#7ab8ff'); ring('hdR2', '#ffd76a'); fit(); tick();
    },
    fit,
    render(S, region) {
      api.init();
      const a = S.party[S.ai], f = S.foe;
      setBg(region);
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
      const big = sk.pw >= 60 || plan.fx === 'beam' || plan.fx === 'ban' || !!sk.cut;
      if (big && plan.cut) await cutin(isPlayer, sk.n, (src.ref || src.name || '').toUpperCase(), src.art, plan.cut);
      const hand = from.hand || from;
      if (plan.fx === 'beam') { pose(side, plan.pose, plan.ms || 1700, plan.aura); await FX.beam({ x: from.x, y: from.y - 40 }, to); return plan; }
      const p = pose(side, plan.pose, plan.ms || 1000, plan.aura); await sleep(300);
      await FX[plan.fx](plan.self ? from : hand, to, sk);
      p.then(() => {}); return plan;
    },
    /* 命中：闪白、抖动、震屏、伤害数字 */
    hit(isPlayerSrc, dmg, mul) {
      const side = isPlayerSrc ? 'foe' : 'me'; hurtFx(side); shake(mul > 1 ? 14 : 8, mul > 1 ? 440 : 320);
      if (mul > 1) $('hdWhite').animate([{ opacity: .45 }, { opacity: 0 }], { duration: 180 });
      if (isPlayerSrc) { pop('hdNum', '-' + dmg, 222, 150); if (mul > 1) setTimeout(() => pop('hdTag', '克制 ×' + mul + ' 效果拔群！', 200, 126), 90); else if (mul < 1) setTimeout(() => pop('hdTag weak', '被抵抗', 240, 126), 90); }
      else { pop('hdNum me', '-' + dmg, 70, 360); if (mul > 1) setTimeout(() => pop('hdTag', '被克制 ×' + mul, 60, 336), 90); }
    },
    fx(name, isPlayerSrc, sk) { api.init(); const { from, to } = posOf(isPlayerSrc); return FX[name] ? FX[name](from, to, sk) : Promise.resolve(); },
    tag(isPlayerSrc, text) { pop('hdTag', text, isPlayerSrc ? 200 : 60, isPlayerSrc ? 126 : 336); },
    heal(isPlayer, n) { pop('hdNum heal', '+' + n, isPlayer ? 80 : 240, isPlayer ? 360 : 150); },
    money(n, txt) { pop('hdNum money', txt || ('-$' + n), 150, 500); },
    dizzy(isPlayerTarget) { dizzy(isPlayerTarget ? ME : FOE); },
    hurt(side) { hurtFx(side); shake(6, 260); },
    async faint(side) { const u = unitEl(side); const at = side === 'me' ? ME : FOE; rise(at.x, at.y, '#cfe3ff', 80); await u.animate([{ opacity: 1, filter: 'brightness(1)' }, { opacity: 1, filter: 'brightness(3)', offset: .3 }, { opacity: 0, filter: 'brightness(3)', transform: 'translateY(-30px) scaleY(1.1)' }], { duration: 900, fill: 'forwards' }).finished; },
    revive(side) { const u = unitEl(side); u.getAnimations().forEach(x => x.cancel()); u.style.opacity = 1; const at = side === 'me' ? ME : FOE; rise(at.x, at.y, '#ffd76a', 40); u.animate([{ filter: 'brightness(3)' }, { filter: 'brightness(1)' }], { duration: 600 }); },
    win() { pose('me', 'hop', 700, 'aura-g'); starsFx(ME.x, ME.y - 120); },
  };
  return api;
})();
