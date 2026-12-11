/* ============================================================
   大厦内部：走进公司大楼 → 老板办公室（3D 斜俯视）→ 剧情对话 → Boss 战 → 回到办公室收尾
   - 场景用代码搭（three.js 方块/圆柱 + Kenney 家具 CC0），每家公司道具不一样
   - 老板、AI 娘用高清立绘：HTML 图片叠在 3D 上（file:// 下 WebGL 读不了本地图片）
   - 只负责画面；对话由 world.js 的 talk/choose 来跑（剧本在 boss.js 的 OFFICE_TALK）
   ============================================================ */
'use strict';
const OFFICE = (() => {
  const VW = 390, VH = 844, N = 6;
  let R, comp, scene, cam, me, clock, raf = 0, el = null, boss = null, pal = null, spin = [], walk = null;
  const $ = id => document.getElementById(id);

  /* 每个 Boss 事件 → 哪家公司、房间叫什么 */
  const INFO = {
    launch2022: { brand: 'openai', room: '发布会 后台' },
    board2023: { brand: 'openai', room: 'OpenAI 顶楼 会议室' },
    deepseek2025: { brand: 'deepseek', room: 'DeepSeek 算力 大厅' },
    distill2026: { brand: 'anthropic', room: 'Anthropic 图书室' },
    musk2026: { brand: 'openai', room: 'OpenAI 大堂（临时 法庭）' },
    jensen2026: { brand: 'nvidia', room: 'NVIDIA 顶层 展厅' },
  };

  function cityTex(glow) {
    return G3D.canvasTex(1024, 256, (g, w, h) => {
      const gr = g.createLinearGradient(0, 0, 0, h); gr.addColorStop(0, '#02030c'); gr.addColorStop(1, '#141a3a'); g.fillStyle = gr; g.fillRect(0, 0, w, h);
      for (let i = 0; i < 120; i++) { g.fillStyle = '#fff'; g.globalAlpha = Math.random(); g.fillRect(Math.random() * w, Math.random() * h * .5, 1.5, 1.5); }
      for (let x = 0; x < w; x += 30 + Math.random() * 40) { const bh = 60 + Math.random() * 170, bw = 26 + Math.random() * 40; g.globalAlpha = 1; g.fillStyle = '#0a0d1e'; g.fillRect(x, h - bh, bw, bh);
        for (let yy = h - bh + 6; yy < h - 4; yy += 9) for (let xx = x + 4; xx < x + bw - 4; xx += 7) if (Math.random() < .45) { g.globalAlpha = .5 + Math.random() * .5; g.fillStyle = Math.random() < .3 ? glow : '#ffd9a0'; g.fillRect(xx, yy, 4, 5); } }
      g.globalAlpha = 1;
    });
  }
  function floorTex(b) {
    return G3D.canvasTex(512, 512, (g, w) => {
      g.fillStyle = '#10131f'; g.fillRect(0, 0, w, w); const s = w / 6;
      for (let i = 0; i < 6; i++) for (let j = 0; j < 6; j++) { g.fillStyle = (i + j) % 2 ? '#141828' : '#0f1220'; g.fillRect(i * s + 2, j * s + 2, s - 4, s - 4); }
      g.strokeStyle = b.glow + '66'; g.lineWidth = 2; for (let i = 0; i <= 6; i++) { g.beginPath(); g.moveTo(i * s, 0); g.lineTo(i * s, w); g.stroke(); g.beginPath(); g.moveTo(0, i * s); g.lineTo(w, i * s); g.stroke(); }
      g.strokeStyle = b.glow; g.lineWidth = 6; g.beginPath(); g.ellipse(w * .45, w * .42, w * .28, w * .2, 0, 0, 7); g.stroke();
    });
  }
  function logoTex(b, sub) {
    return G3D.canvasTex(512, 256, (g, w, h) => {
      g.fillStyle = b.plate; g.fillRect(0, 0, w, h); g.strokeStyle = b.glow; g.lineWidth = 10; g.strokeRect(8, 8, w - 16, h - 16);
      g.textAlign = 'center'; g.textBaseline = 'middle'; let fs = 110; const F = 'system-ui,"PingFang SC","Noto Sans SC",sans-serif'; g.font = `900 ${fs}px ${F}`;
      while (g.measureText(b.text).width > w - 60) { fs -= 6; g.font = `900 ${fs}px ${F}`; }
      g.shadowColor = b.glow; g.shadowBlur = 30; g.fillStyle = b.col; g.fillText(b.text, w / 2, h / 2 - 18);
      g.shadowBlur = 0; g.font = `700 34px ${F}`; g.fillStyle = '#ffffffbb'; g.fillText(sub, w / 2, h - 46);
    });
  }
  function boardTex(lines, bg = '#e8ecf4', fg = '#1a2040') {
    return G3D.canvasTex(512, 320, (g, w, h) => {
      g.fillStyle = bg; g.fillRect(0, 0, w, h); g.fillStyle = fg; g.textAlign = 'center'; g.textBaseline = 'middle';
      lines.forEach(([t, sz, col], i) => { g.font = `900 ${sz}px system-ui,"PingFang SC","Noto Sans SC",sans-serif`; g.fillStyle = col || fg; g.fillText(t, w / 2, 70 + i * 90); });
    });
  }
  const glowM = c => new THREE.MeshBasicMaterial({ color: c, toneMapped: false });
  const std = (c, o = {}) => new THREE.MeshStandardMaterial(Object.assign({ color: c, roughness: .5, metalness: .3 }, o));
  function box(w, h, d, m, x, y, z, parent) { const o = new THREE.Mesh(new THREE.BoxGeometry(w, h, d), m); o.position.set(x, y, z); o.castShadow = o.receiveShadow = true; (parent || scene).add(o); return o; }

  /* 每家公司的道具 */
  function props(brand, b) {
    const G = new THREE.Color(b.glow);
    if (brand === 'openai') {
      const knot = new THREE.Mesh(new THREE.TorusKnotGeometry(.32, .07, 120, 12, 2, 3), new THREE.MeshStandardMaterial({ color: '#ffffff', emissive: '#bfe8ff', emissiveIntensity: 1.2 }));
      knot.position.set(4.6, 1.2, 1.2); scene.add(knot); spin.push(knot); box(.5, .7, .5, std('#1a1d2a'), 4.6, .35, 1.2);
      const pl = new THREE.PointLight('#bfe8ff', 2, 3, 1.5); pl.position.set(4.6, 1.4, 1.4); scene.add(pl);
      const wb = new THREE.Mesh(new THREE.PlaneGeometry(1.6, 1), new THREE.MeshStandardMaterial({ map: boardTex([['AGI 倒计时', 54], ['下周', 96, '#d0301a'], ['（以 官方 公告 为准）', 30, '#667']]), roughness: .6 }));
      wb.position.set(3.3, 1.2, .04); scene.add(wb);
    } else if (brand === 'nvidia') {
      for (let i = 0; i < 3; i++) { const r = box(.6, 1.8, .6, std('#0b0d0b', { metalness: .6 }), 3.6 + i * .75, .9, .45);
        for (let k = 0; k < 8; k++) box(.5, .03, .02, glowM(G), 3.6 + i * .75, .25 + k * .2, .76); }
      G3D.place(scene, 'coatRackStanding', 5.2, 2.6);
      box(.36, .5, .12, std('#050505', { roughness: .15, metalness: .5 }), 5.38, 1.35, 2.78);   /* 挂着的 黑皮衣 */
      const sc = new THREE.Mesh(new THREE.PlaneGeometry(1.8, .9), new THREE.MeshBasicMaterial({ map: boardTex([['THE MORE YOU BUY', 46, '#76b900'], ['THE MORE YOU SAVE', 46, '#76b900'], ['* 价格 另议', 30, '#aaa']], '#050805'), toneMapped: false }));
      sc.position.set(1.6, 1.5, .04); scene.add(sc);
    } else if (brand === 'deepseek') {
      for (let i = 0; i < 4; i++) { box(.55, 1.6, .55, std('#0a1030', { metalness: .6 }), 3.4 + i * .66, .8, .45); for (let k = 0; k < 6; k++) box(.04, .04, .02, glowM(k % 2 ? '#5dffe8' : G), 3.25 + i * .66 + (k % 3) * .14, .4 + k * .2, .73); }
      const whale = new THREE.Group(); const wm = new THREE.MeshBasicMaterial({ color: G, transparent: true, opacity: .55, toneMapped: false });
      const bd = new THREE.Mesh(new THREE.SphereGeometry(.5, 20, 12), wm); bd.scale.set(1.6, .7, .7); whale.add(bd);
      const tl = new THREE.Mesh(new THREE.ConeGeometry(.25, .5, 4), wm); tl.rotation.z = Math.PI / 2; tl.position.x = -.9; whale.add(tl);
      whale.position.set(4.4, 2.1, 2.2); scene.add(whale); spin.push(whale);
      for (let i = 0; i < 4; i++) { box(.06, .7, .06, std('#c0a060', { metalness: .8 }), 1 + i * .7, .35, 4.6); }
      box(2.1, .04, .04, std('#c03040'), 2.05, .62, 4.6);
      const q = new THREE.Mesh(new THREE.PlaneGeometry(1.1, .45), new THREE.MeshBasicMaterial({ map: boardTex([['服务器 繁忙', 70, '#fff'], ['请 稍后 再试', 50, '#9fb0ff']], '#101a50'), toneMapped: false }));
      q.position.set(2.05, 1.05, 4.62); scene.add(q);
    } else if (brand === 'anthropic') {
      G3D.place(scene, 'bookcaseOpen', 3.2, .08); G3D.place(scene, 'bookcaseOpen', 4.2, .08);
      G3D.place(scene, 'books', 3.3, .1, 0, .45); G3D.place(scene, 'books', 4.3, .1, 0, .9);
      G3D.place(scene, 'lampRoundFloor', 5.3, .3);
      const sc = new THREE.Mesh(new THREE.PlaneGeometry(.7, 1.7), new THREE.MeshStandardMaterial({ map: boardTex([['宪', 90, '#5a2a10'], ['法', 90, '#5a2a10'], ['（第 1/∞ 卷）', 26, '#8a6040']], '#f4e8d0'), roughness: .8 }));
      sc.position.set(.04, 1.2, 3.6); sc.rotation.y = Math.PI / 2; scene.add(sc);
      const lamp = new THREE.PointLight('#ffb070', 2, 3.5, 1.5); lamp.position.set(5.3, 1.3, .6); scene.add(lamp);
    }
  }

  async function build(info) {
    const b = BRAND[info.brand]; scene = new THREE.Scene(); scene.background = new THREE.Color('#05060c'); spin = [];
    /* 地板 + 墙 */
    const fl = new THREE.Mesh(new THREE.PlaneGeometry(N, N), new THREE.MeshStandardMaterial({ map: floorTex(b), roughness: .25, metalness: .5 })); fl.rotation.x = -Math.PI / 2; fl.position.set(N / 2, 0, N / 2); fl.receiveShadow = true; scene.add(fl);
    const wallM = std('#161a2c', { roughness: .7 });
    box(N, 2.6, .1, wallM, N / 2, 1.3, -.05).material = wallM;
    box(.1, 2.6, N, wallM, -.05, 1.3, N / 2);
    /* 后墙：落地玻璃 + 夜景 */
    const city = new THREE.Mesh(new THREE.PlaneGeometry(N - .4, 2), new THREE.MeshBasicMaterial({ map: cityTex(b.glow), toneMapped: false })); city.position.set(N / 2, 1.25, .02); scene.add(city);
    for (let x = .2; x <= N - .2; x += 1.1) box(.06, 2.1, .06, std('#2a3048', { metalness: .8 }), x, 1.25, .06);
    box(N, .05, .1, glowM(b.glow), N / 2, 2.55, .08); box(.1, .05, N, glowM(b.glow), .08, 2.55, N / 2);
    /* 侧墙：公司招牌 */
    const logo = new THREE.Mesh(new THREE.PlaneGeometry(2.2, 1.1), new THREE.MeshBasicMaterial({ map: logoTex(b, info.room), toneMapped: false })); logo.rotation.y = Math.PI / 2; logo.position.set(.03, 1.5, 1.9); scene.add(logo);
    /* 老板桌 + 椅子 + 盆栽 */
    G3D.place(scene, 'desk', 1.2, 2.6, Math.PI / 2); G3D.place(scene, 'computerScreen', 1.3, 2.9, Math.PI / 2, .385); G3D.place(scene, 'chairDesk', .5, 2.9, Math.PI / 2);
    G3D.place(scene, 'pottedPlant', .2, .2); G3D.place(scene, 'pottedPlant', .2, 5.2);
    props(info.brand, b);
    /* 光 */
    scene.add(new THREE.HemisphereLight('#7a8ad8', '#120e20', .9));
    const key = new THREE.DirectionalLight('#c8d4ff', 1.4); key.position.set(6, 9, 7); key.target.position.set(3, 0, 3); key.castShadow = true; key.shadow.mapSize.set(1024, 1024); Object.assign(key.shadow.camera, { left: -6, right: 6, top: 6, bottom: -6 }); scene.add(key, key.target);
    const bl = new THREE.PointLight(b.glow, 2.2, 5, 1.5); bl.position.set(1.4, 1.6, 2.4); scene.add(bl);
    /* 镜头：斜俯视正交 */
    cam = new THREE.OrthographicCamera(-1, 1, 1, -1, .1, 80); cam.position.set(13.6, 11.2, 13.6); cam.lookAt(3.7, .3, 3.7);
    const half = 2.75; cam.left = -half; cam.right = half; cam.top = half * VH / VW; cam.bottom = -half * VH / VW; cam.updateProjectionMatrix();
    me = await G3D.character(playerModel(), 1.05); scene.add(me.obj); me.obj.position.set(5.6, 0, 5.6); me.obj.rotation.y = -2.4;
  }

  /* 立绘：老板站在桌边，AI 娘跟在主角后面 */
  function stand(key, h, cls) { const a = HD.artSrc(key); const im = document.createElement('img'); im.src = a.src; im.className = 'oStand ' + (cls || '') + (a.px ? ' px' : ''); im.dataset.h = h; el.appendChild(im); return im; }
  const _v = new THREE.Vector3();
  function placeImg(im, x, z, h) { _v.set(x, 0, z).project(cam); const sx = (_v.x + 1) / 2 * VW, sy = (1 - _v.y) / 2 * VH; _v.set(x, h, z).project(cam); const top = (1 - _v.y) / 2 * VH; const hh = sy - top; im.style.height = hh + 'px'; im.style.left = sx + 'px'; im.style.top = top + 'px'; im.style.zIndex = Math.round(z * 10); }
  const BOSSPOS = [2.3, 2.0], PALPOS = () => { const p = me.obj.position; return [p.x + .7, p.z - .55]; };

  function loop() {
    raf = requestAnimationFrame(loop); const dt = Math.min(.05, clock.getDelta());
    if (walk) { const p = me.obj.position, [tx, tz] = walk.to; const dx = tx - p.x, dz = tz - p.z, d = Math.hypot(dx, dz);
      if (d < .05) { me.play('idle', .2); me.obj.rotation.y = Math.atan2(BOSSPOS[0] - p.x, BOSSPOS[1] - p.z); const r = walk.res; walk = null; r(); }
      else { const s = Math.min(d, 1.5 * dt); p.x += dx / d * s; p.z += dz / d * s; me.obj.rotation.y = Math.atan2(dx, dz); me.play('walk', .15); } }
    me.update(dt); spin.forEach((o, i) => { o.rotation.y += dt * (i % 2 ? .6 : 1.1); if (i % 2) o.position.y = 2.1 + Math.sin(performance.now() / 600) * .08; });
    if (boss) placeImg(boss, BOSSPOS[0], BOSSPOS[1], 2.3);
    if (pal) { const [x, z] = PALPOS(); placeImg(pal, x, z, 1.25); }
    comp.render();
  }
  async function enter(b) {
    const info = INFO[b.id] || { brand: 'openai', room: b.title }; if (typeof BRAND === 'undefined') return;
    const app = $('wApp'); el = document.createElement('div'); el.id = 'office'; el.innerHTML = '<canvas id="oCv"></canvas><div class="oRoom"></div><div id="oFade"></div>'; app.insertBefore(el, $('wDlg'));
    el.querySelector('.oRoom').innerHTML = '<i></i>' + info.room;
    app.classList.add('focus', 'inOffice');
    await build(info);
    const cv = $('oCv'); const s = app.getBoundingClientRect().width / VW, dpr = Math.min(2, (devicePixelRatio || 1) * s);
    R = G3D.renderer(cv, VW * dpr, VH * dpr); cv.style.width = VW + 'px'; cv.style.height = VH + 'px';
    comp = G3D.composer(R, scene, cam, VW * dpr, VH * dpr, .6, .4, .85); clock = new THREE.Clock();
    boss = stand(b.key, 2.3, 'boss');
    const lead = FLAGS.starter && S.party[0]; if (lead) pal = stand(lead.art || lead.key, 1.25, 'pal');
    loop();
    requestAnimationFrame(() => $('oFade').classList.add('out'));
    await new Promise(r => walk = { to: [3.6, 3.4], res: r });
  }
  async function exit() {
    if (!el) return; const f = $('oFade'); f.classList.remove('out'); await new Promise(r => setTimeout(r, 450));
    cancelAnimationFrame(raf); try { R.dispose(); } catch (e) {} el.remove(); el = boss = pal = null; $('wApp').classList.remove('focus', 'inOffice');
  }
  return { enter, exit, INFO, get on() { return !!el; } };
})();
