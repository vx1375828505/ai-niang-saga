/* ============================================================
   主角的房间（开场 + 「家」）：斜俯视 3D 小房间，参考视频开头那段
   - 深夜，窗外下雨的夜景城市，月光从窗户斜照进来，台灯和显示器发光
   - 第一次进游戏：主角躺在地毯上 → 手机震动 → 爬起来 → 点门出发（穿越转场）进大地图
   - 房间里可以点：电脑（出击编队）、床（休息、回满体力）、门（出门）
   素材：Kenney Furniture Kit / Blocky Characters（CC0），见 CREDITS.md；光影、窗外夜景用代码画
   ============================================================ */
'use strict';
const HOME = (() => {
  const $ = id => document.getElementById(id);
  const VW = 390, VH = 844;
  let R = null, comp = null, scene = null, cam = null, me = null, clock = null, running = false, onExit = null, busy = false;
  let door = null, rainTex = null, dust = null, labels = [], monitorLight = null, lampLight = null;
  const walkTo = []; let target = null;

  /* ---------- 窗外：雨夜城市 ---------- */
  function cityTex() {
    return G3D.canvasTex(512, 512, (g, w, h) => {
      const sky = g.createLinearGradient(0, 0, 0, h); sky.addColorStop(0, '#060818'); sky.addColorStop(.55, '#1b1840'); sky.addColorStop(1, '#3a2a5a');
      g.fillStyle = sky; g.fillRect(0, 0, w, h);
      let s = 9; const r = () => (s = s * 16807 % 2147483647) / 2147483647;
      for (let i = 0; i < 60; i++) { g.fillStyle = `rgba(255,255,255,${r() * .6})`; g.fillRect(r() * w, r() * h * .4, 1.5, 1.5); }
      for (let layer = 0; layer < 3; layer++) {
        let x = -10;
        while (x < w) {
          const bw = 24 + r() * 60, bh = (.25 + r() * .45 - layer * .08) * h, y = h - bh;
          g.fillStyle = ['#151530', '#0f0f24', '#09091a'][layer]; g.fillRect(x, y, bw, bh);
          for (let wy = y + 8; wy < h - 6; wy += 9) for (let wx = x + 4; wx < x + bw - 6; wx += 8) if (r() < .32) { g.fillStyle = r() < .7 ? `rgba(255,${190 + r() * 50 | 0},120,${.5 + r() * .5})` : `rgba(120,200,255,${.6})`; g.fillRect(wx, wy, 4, 5); }
          if (r() < .25) { g.fillStyle = r() < .5 ? '#ff3d8a' : '#3dd6ff'; g.fillRect(x + bw * .2, y + 10, bw * .6, 4); }
          x += bw + 2;
        }
      }
    });
  }
  function rainTexture() {
    const t = G3D.canvasTex(256, 256, (g, w, h) => {
      g.clearRect(0, 0, w, h); g.strokeStyle = 'rgba(200,220,255,.55)'; g.lineWidth = 1.2;
      for (let i = 0; i < 90; i++) { const x = Math.random() * w, y = Math.random() * h, l = 8 + Math.random() * 14; g.beginPath(); g.moveTo(x, y); g.lineTo(x - 2, y + l); g.stroke(); }
    });
    t.wrapS = t.wrapT = THREE.RepeatWrapping; return t;
  }
  /* 月光光束：从窗户斜照到地板上的一块亮斑 + 一片加色的半透明光柱 */
  function moonBeam(x0, x1) {
    const grp = new THREE.Group();
    const tex = G3D.canvasTex(64, 256, (g, w, h) => { const gr = g.createLinearGradient(0, 0, 0, h); gr.addColorStop(0, 'rgba(160,190,255,.55)'); gr.addColorStop(1, 'rgba(160,190,255,0)'); g.fillStyle = gr; g.fillRect(0, 0, w, h); });
    const mat = new THREE.MeshBasicMaterial({ map: tex, transparent: true, blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide, opacity: .55 });
    const geo = new THREE.BufferGeometry();
    /* 四个角：窗户上沿 → 地板（往屋里斜） */
    const top = .98, bot = .42, zf = 1.55;
    const v = new Float32Array([x0, top, .05, x1, top, .05, x1 + .25, 0.01, zf, x0 + .25, 0.01, zf]);
    geo.setAttribute('position', new THREE.BufferAttribute(v, 3)); geo.setAttribute('uv', new THREE.BufferAttribute(new Float32Array([0, 1, 1, 1, 1, 0, 0, 0]), 2)); geo.setIndex([0, 1, 2, 0, 2, 3]);
    grp.add(new THREE.Mesh(geo, mat));
    const geo2 = geo.clone(); const v2 = new Float32Array([x0, bot, .05, x1, bot, .05, x1 + .25, 0.01, zf * .62, x0 + .25, 0.01, zf * .62]); geo2.setAttribute('position', new THREE.BufferAttribute(v2, 3));
    grp.add(new THREE.Mesh(geo2, mat.clone()));
    const spot = new THREE.Mesh(new THREE.PlaneGeometry(1.05, .85), new THREE.MeshBasicMaterial({ map: G3D.glowTex('#9fb8ff'), transparent: true, opacity: .45, blending: THREE.AdditiveBlending, depthWrite: false }));
    spot.rotation.x = -Math.PI / 2; spot.position.set((x0 + x1) / 2 + .2, .012, 1.15); grp.add(spot);
    return grp;
  }
  /* 空气里飘的灰尘（在光里才看得见） */
  function dustMotes() {
    const n = 70, pos = new Float32Array(n * 3);
    for (let i = 0; i < n; i++) { pos[i * 3] = .9 + Math.random() * 1.6; pos[i * 3 + 1] = Math.random() * 1.1; pos[i * 3 + 2] = .1 + Math.random() * 1.6; }
    const geo = new THREE.BufferGeometry(); geo.setAttribute('position', new THREE.BufferAttribute(pos, 3));
    const p = new THREE.Points(geo, new THREE.PointsMaterial({ size: .022, color: 0xbfd0ff, transparent: true, opacity: .8, blending: THREE.AdditiveBlending, depthWrite: false }));
    return p;
  }

  /* ---------- 搭房间 ---------- */
  const WALL = '#4a5276', WALL_D = '#3a4062', FLOOR = '#5a4a5e';
  function paint(o, color) { o.traverse(m => { if (m.isMesh) (Array.isArray(m.material) ? m.material : [m.material]).forEach(mm => mm.color = new THREE.Color(color)); }); }
  async function build() {
    scene = new THREE.Scene(); scene.background = new THREE.Color('#0b0b1a');
    scene.fog = new THREE.Fog('#0a0a16', 18, 30);
    const room = new THREE.Group(); scene.add(room);
    const N = 4;
    for (let x = 0; x < N; x++) for (let z = 0; z < N; z++) { const f = G3D.place(room, 'floorFull', x, z, 0, -.05); paint(f, (x + z) % 2 ? '#4a4258' : '#524a62'); }
    /* 地板边缘一圈薄厚度（像视频里的“模型展台”） */
    const base = new THREE.Mesh(new THREE.BoxGeometry(N + .1, .22, N + .1), new THREE.MeshStandardMaterial({ color: '#1c1a2a', roughness: .9 }));
    base.position.set(N / 2 - .05, -.16, N / 2 - .05); base.receiveShadow = true; room.add(base);
    /* 后墙（窗户 × 2 + 门）和左墙 */
    [['wall', 0], ['wallWindow', 1], ['wallWindow', 2], ['wallDoorway', 3]].forEach(([n, x]) => paint(G3D.place(room, n, x, -.06), WALL));
    for (let z = 0; z < N; z++) paint(G3D.place(room, z === 2 ? 'wallWindow' : 'wall', -.06, z, Math.PI / 2), WALL_D);
    /* 墙脚线（发一点冷光，勾出轮廓） */
    const trim = new THREE.MeshBasicMaterial({ color: '#6f7cff' });
    const t1 = new THREE.Mesh(new THREE.BoxGeometry(N, .012, .012), trim); t1.position.set(N / 2, 1.29, .0); room.add(t1);
    const t2 = new THREE.Mesh(new THREE.BoxGeometry(.012, .012, N), trim); t2.position.set(0, 1.29, N / 2); room.add(t2);
    /* 门：门洞里放一扇能转开的门板 */
    door = new THREE.Group(); door.position.set(3.22, 0, .02);
    const leaf = new THREE.Mesh(new THREE.BoxGeometry(.56, 1.0, .04), new THREE.MeshStandardMaterial({ color: '#3a2b2b', roughness: .6 }));
    leaf.position.set(.28, .5, 0); leaf.castShadow = true; door.add(leaf);
    const knob = new THREE.Mesh(new THREE.SphereGeometry(.025, 10, 8), new THREE.MeshStandardMaterial({ color: '#d6b46a', metalness: .8, roughness: .3 })); knob.position.set(.5, .5, .04); door.add(knob);
    const doorGlow = new THREE.Mesh(new THREE.PlaneGeometry(.56, 1.0), new THREE.MeshBasicMaterial({ color: '#ffe6b0' })); doorGlow.position.set(3.5, .5, -.08); room.add(doorGlow);  /* 门后走廊的光 */
    room.add(door);

    /* 家具 */
    G3D.place(room, 'bookcaseOpen', .12, .06);
    G3D.place(room, 'books', .18, .08, 0, .45); G3D.place(room, 'books', .2, .08, 0, .03);
    G3D.place(room, 'lampRoundFloor', .62, .08);
    const desk = G3D.place(room, 'desk', 1.05, .08);
    G3D.place(room, 'computerScreen', 1.3, .12, 0, .385);
    G3D.place(room, 'computerKeyboard', 1.33, .36, 0, .385);
    G3D.place(room, 'computerMouse', 1.62, .38, 0, .385);
    G3D.place(room, 'lampSquareTable', 1.7, .1, 0, .385);
    G3D.place(room, 'speakerSmall', 1.1, .12, 0, .385);
    G3D.place(room, 'chairDesk', 1.27, .55, Math.PI);
    G3D.place(room, 'trashcan', 1.92, .12);
    G3D.place(room, 'pottedPlant', 2.62, .08);
    G3D.place(room, 'bedSingle', .06, 2.05);
    G3D.place(room, 'pillow', .14, 2.12, 0, .3);
    G3D.place(room, 'sideTableDrawers', .06, 1.45, Math.PI / 2);
    G3D.place(room, 'radio', .1, 1.5, Math.PI / 2, .385);
    const rug = G3D.place(room, 'rugRound', 1.2, 1.3); paint(rug, '#3c4fa0');
    G3D.place(room, 'loungeChair', 3.0, 1.6, -Math.PI / 2);
    G3D.place(room, 'cardboardBoxOpen', 3.25, 3.0, .3); G3D.place(room, 'cardboardBoxClosed', 2.75, 3.25, -.2);
    G3D.place(room, 'laptop', 1.85, 1.95, .6);
    G3D.place(room, 'bear', 0.75, 3.35, .5, .0);
    G3D.place(room, 'coatRackStanding', 3.65, .55);

    /* 窗外：夜景 + 雨 */
    /* 只放在窗洞后面一点点，墙外面看不到 */
    const ct = cityTex();
    const city = new THREE.Mesh(new THREE.PlaneGeometry(2.1, 1.05), new THREE.MeshBasicMaterial({ map: ct, fog: false, toneMapped: false }));
    city.position.set(2, .62, -.12); room.add(city);
    rainTex = rainTexture(); rainTex.repeat.set(2, 1);
    const rain = new THREE.Mesh(new THREE.PlaneGeometry(2.1, 1.05), new THREE.MeshBasicMaterial({ map: rainTex, transparent: true, opacity: .6, depthWrite: false, blending: THREE.AdditiveBlending }));
    rain.position.set(2, .62, -.1); room.add(rain);
    const cityL = new THREE.Mesh(new THREE.PlaneGeometry(1.05, 1.05), new THREE.MeshBasicMaterial({ map: ct, fog: false, toneMapped: false })); cityL.rotation.y = Math.PI / 2; cityL.position.set(-.12, .62, 2.5); room.add(cityL);
    const rainL = rain.clone(); rainL.geometry = new THREE.PlaneGeometry(1.05, 1.05); rainL.rotation.y = Math.PI / 2; rainL.position.set(-.1, .62, 2.5); room.add(rainL);
    /* 天花板边一圈紫色灯带 + 墙上海报、挂钟 */
    const led = new THREE.MeshBasicMaterial({ color: '#b06bff', toneMapped: false });
    const l1 = new THREE.Mesh(new THREE.BoxGeometry(N, .02, .02), led); l1.position.set(N / 2, 1.24, .08); room.add(l1);
    const l2 = new THREE.Mesh(new THREE.BoxGeometry(.02, .02, N), led); l2.position.set(.08, 1.24, N / 2); room.add(l2);
    const ledL = new THREE.PointLight('#a35bff', 1.4, 3.2, 1.6); ledL.position.set(.4, 1.15, .4); scene.add(ledL);
    const poster = new THREE.Mesh(new THREE.PlaneGeometry(.42, .58), new THREE.MeshStandardMaterial({ map: posterTex(), roughness: .8 }));
    poster.rotation.y = Math.PI / 2; poster.position.set(.0, .78, 1.15); room.add(poster);
    const poster2 = new THREE.Mesh(new THREE.PlaneGeometry(.5, .32), new THREE.MeshStandardMaterial({ map: poster2Tex(), roughness: .8 }));
    poster2.position.set(.55, .95, .0); room.add(poster2);

    /* 光 */
    scene.add(new THREE.HemisphereLight('#6a7ad0', '#1a1428', 1.1));
    const moon = new THREE.DirectionalLight('#8fa8ff', 1.8); moon.position.set(1.2, 6, -6); moon.target.position.set(2, 0, 2); moon.castShadow = true;
    moon.shadow.mapSize.set(2048, 2048); Object.assign(moon.shadow.camera, { left: -4, right: 4, top: 4, bottom: -4, near: .5, far: 20 }); moon.shadow.bias = -.0008; moon.shadow.normalBias = .02;
    scene.add(moon, moon.target);
    lampLight = new THREE.PointLight('#ffb35a', 3.2, 3.2, 1.4); lampLight.position.set(1.78, .62, .25); lampLight.castShadow = true; lampLight.shadow.mapSize.set(512, 512); scene.add(lampLight);
    const lampGlow = G3D.glowSprite('#ffc070', .55, .9); lampGlow.position.copy(lampLight.position); scene.add(lampGlow);
    const floorLamp = new THREE.PointLight('#ffd2a0', 1.8, 2.6, 1.6); floorLamp.position.set(.8, 1.05, .25); scene.add(floorLamp);
    const fGlow = G3D.glowSprite('#ffd9a8', .45, .8); fGlow.position.copy(floorLamp.position); scene.add(fGlow);
    monitorLight = new THREE.PointLight('#5ad1ff', 2.2, 2.4, 1.5); monitorLight.position.set(1.48, .55, .45); scene.add(monitorLight);
    const scr = new THREE.Mesh(new THREE.PlaneGeometry(.33, .2), new THREE.MeshBasicMaterial({ map: screenTex(), toneMapped: false })); scr.position.set(1.497, .55, .195); room.add(scr);
    const doorLight = new THREE.PointLight('#ffdca0', 1.6, 2.2, 1.8); doorLight.position.set(3.5, .8, .2); scene.add(doorLight);
    room.add(moonBeam(1.1, 1.9)); room.add(moonBeam(2.1, 2.9));
    dust = dustMotes(); room.add(dust);

    /* 镜头：正交斜俯视（像视频里的立体小房间） */
    cam = new THREE.OrthographicCamera(-1, 1, 1, -1, .1, 60);
    cam.position.set(9.2, 7.6, 9.2); cam.lookAt(1.85, .15, 1.85);
    const half = 2.98; cam.left = -half; cam.right = half; cam.top = half * VH / VW; cam.bottom = -half * VH / VW; cam.updateProjectionMatrix();
    cam.position.y += 0; cam.zoom = 1; cam.updateProjectionMatrix();
    /* 主角 */
    me = await G3D.character(playerModel(), .86); scene.add(me.obj);
  }
  function posterTex() {
    return G3D.canvasTex(210, 290, (g, w, h) => {
      const gr = g.createLinearGradient(0, 0, w, h); gr.addColorStop(0, '#2a1458'); gr.addColorStop(1, '#0b2a5a'); g.fillStyle = gr; g.fillRect(0, 0, w, h);
      g.strokeStyle = '#ff6fae'; g.lineWidth = 3; g.beginPath(); g.arc(w / 2, 115, 62, 0, 7); g.stroke(); g.strokeStyle = '#7fd8ff'; g.beginPath(); g.arc(w / 2, 115, 44, 0, 7); g.stroke();
      g.fillStyle = '#fff'; g.font = '900 44px sans-serif'; g.textAlign = 'center'; g.fillText('AI', w / 2, 131);
      g.font = 'bold 20px sans-serif'; g.fillText('TRAINER', w / 2, 220); g.fillStyle = '#ffd88a'; g.font = '14px sans-serif'; g.fillText('2022 · SEASON 1', w / 2, 248);
    });
  }
  function poster2Tex() {
    return G3D.canvasTex(250, 160, (g, w, h) => { g.fillStyle = '#e9e4d8'; g.fillRect(0, 0, w, h); g.fillStyle = '#1c2030'; g.font = 'bold 22px sans-serif'; g.fillText('TODO', 14, 32); g.font = '15px sans-serif'; ['□ 训练 第一个 AI', '□ 看 发布会', '■ 交 房租'].forEach((t, i) => g.fillText(t, 14, 62 + i * 28)); });
  }
  function screenTex() {
    return G3D.canvasTex(256, 160, (g, w, h) => {
      const gr = g.createLinearGradient(0, 0, w, h); gr.addColorStop(0, '#0d2a4a'); gr.addColorStop(1, '#09152c'); g.fillStyle = gr; g.fillRect(0, 0, w, h);
      g.fillStyle = '#5ad1ff'; g.font = 'bold 22px sans-serif'; g.fillText('ChatGPT', 18, 40);
      g.fillStyle = '#9fe6ff'; g.font = '14px sans-serif'; g.fillText('Research preview · 2022.11.30', 18, 64);
      for (let i = 0; i < 5; i++) { g.fillStyle = `rgba(160,220,255,${.5 - i * .07})`; g.fillRect(18, 82 + i * 14, 120 + Math.random() * 100, 6); }
    });
  }

  /* ---------- HTML 界面 ---------- */
  function ui() {
    const el = $('homeScene');
    el.innerHTML = `<div id="hApp"><canvas id="hCv"></canvas>
      <div class="hTop"><div class="hWhere"><i></i><span id="hWhen"></span><b id="hPlace">${PNAME()} 的 房间</b></div><div class="hRight"><span class="hChip">累计消费 <b id="hSpend">$0</b></span></div></div>
      <div id="hLabels"></div>
      <div id="hCaption"></div>
      <div class="hBottom"><div id="hHint"></div></div>
      <div id="hWarp"><canvas id="hWarpCv" width="390" height="844"></canvas></div>
      <div id="hFade"></div></div>`;
    const cv = $('hCv');
    const s = fitScale(); const dpr = Math.min(2.5, (devicePixelRatio || 1) * s);
    R = G3D.renderer(cv, VW * dpr, VH * dpr); cv.style.width = VW + 'px'; cv.style.height = VH + 'px';
    comp = G3D.composer(R, scene, cam, VW * dpr, VH * dpr, .7, .35, .8);
    cv.addEventListener('pointerdown', onTap);
    addEventListener('resize', () => { if (running) fitScale(); });
  }
  function fitScale() { const a = $('hApp'); const s = Math.min(innerWidth / VW, innerHeight / VH); if (a) a.style.transform = `scale(${s})`; return s; }

  /* 可以点的东西：浮在空中的线框标签（参考视频地图上的图标样式） */
  const SPOTS = [
    { id: 'pc', at: [1.48, .95, .3], stand: [1.45, .95], face: Math.PI, icon: '▣', name: '电脑', sub: '出击编队', fn: () => PARTY.open() },
    { id: 'bed', at: [.35, .75, 2.6], stand: [.95, 2.6], face: -Math.PI / 2, icon: '☾', name: '床', sub: '休息 · 体力回满', fn: rest },
    { id: 'door', at: [3.5, 1.3, .05], stand: [3.5, .45], face: Math.PI, icon: '➜', name: '门', sub: '出门', fn: exit, main: true },
  ];
  function makeLabels() {
    const box = $('hLabels'); box.innerHTML = '';
    labels = SPOTS.map(s => { const d = document.createElement('div'); d.className = 'hSpot' + (s.main ? ' main' : ''); d.innerHTML = `<div class="ic">${s.icon}</div><div class="tx"><b>${s.name}</b><small>${s.sub}</small></div>`; d.onclick = e => { e.stopPropagation(); go(s); }; box.appendChild(d); return [s, d]; });
  }
  function placeLabels() {
    const v = new THREE.Vector3();
    labels.forEach(([s, d]) => { v.set(...s.at).project(cam); const px = (v.x + 1) / 2 * VW; d.style.left = px + 'px'; d.style.top = ((1 - v.y) / 2 * VH) + 'px'; d.classList.toggle('flip', px > VW * .62); });
  }

  /* ---------- 走路（房间中间是空的，先走到中间再拐过去，免得穿家具） ---------- */
  function go(s) {
    if (busy) return; busy = true;
    const p = me.obj.position; walkTo.length = 0;
    if (Math.hypot(p.x - s.stand[0], p.z - s.stand[1]) > .3) { walkTo.push([2.05, 1.25]); }
    walkTo.push(s.stand); target = s;
  }
  function onTap(e) {
    if (busy) return;
    const r = e.target.getBoundingClientRect(); const x = (e.clientX - r.left) / r.width * 2 - 1, y = -((e.clientY - r.top) / r.height) * 2 + 1;
    const ray = new THREE.Raycaster(); ray.setFromCamera({ x, y }, cam);
    const hit = new THREE.Vector3(); ray.ray.intersectPlane(new THREE.Plane(new THREE.Vector3(0, 1, 0), 0), hit);
    /* 点到某个可交互物附近就当点了它 */
    let best = null, bd = .7; SPOTS.forEach(s => { const d = Math.hypot(hit.x - s.stand[0], hit.z - s.stand[1]); if (d < bd) { bd = d; best = s; } });
    if (best) return go(best);
    if (hit.x > .7 && hit.x < 3.6 && hit.z > .9 && hit.z < 3.6) { walkTo.length = 0; walkTo.push([hit.x, hit.z]); target = null; }
  }
  function stepWalk(dt) {
    if (!walkTo.length) return;
    const p = me.obj.position, [tx, tz] = walkTo[0]; const dx = tx - p.x, dz = tz - p.z, d = Math.hypot(dx, dz);
    if (d < .03) {
      walkTo.shift();
      if (!walkTo.length) {
        me.play('idle', .2);
        if (target) { const t = target; target = null; me.obj.rotation.y = t.face; Promise.resolve(t.fn()).finally(() => { if (t.id !== 'door') busy = false; }); }
      }
      return;
    }
    me.play('walk', .15);
    const sp = 1.25 * dt, k = Math.min(1, sp / d); p.x += dx * k; p.z += dz * k;
    const ang = Math.atan2(dx, dz); let a = me.obj.rotation.y; let diff = ((ang - a + Math.PI * 3) % (Math.PI * 2)) - Math.PI; me.obj.rotation.y = a + diff * Math.min(1, dt * 12);
  }

  /* ---------- 剧情：开场字幕 ---------- */
  function caption(text, ms = 2200) {
    const c = $('hCaption'); c.innerHTML = `<div>${text}</div>`; c.classList.add('show');
    return new Promise(r => setTimeout(() => { c.classList.remove('show'); setTimeout(r, 400); }, ms));
  }
  function hint(t) { const h = $('hHint'); if (h) h.innerHTML = t || ''; }
  async function intro() {
    busy = true; $('hLabels').style.opacity = 0;
    me.obj.position.set(2.05, 0, 1.75); me.obj.rotation.y = .6;
    me.play('die', 0, true); me.mixer.update(5);   /* 直接到“躺平”的最后一帧 */
    await wait(600);
    await caption('2022 年 11 月 30 日 · 凌晨', 2000);
    await caption('电脑 屏幕 还亮着。<br>新闻 说：<b>ChatGPT</b> 上线了。', 2600);
    me.play('idle', 1.4); await wait(1500);
    me.play('emote-yes', .3, true); await wait(1100); me.play('idle', .3);
    await caption(`${PNAME()}：……该 出门 了。`, 1800);
    FLAGS.homeSeen = 1; saveFlags();
    $('hLabels').style.opacity = 1; busy = false;
    hint('点 <b>门</b> 出门　·　点 <b>电脑</b> 编队　·　点地板 走动');
  }
  function rest() {
    return (async () => {
      const f = $('hFade'); f.className = 'dark'; await wait(700);
      S.party.forEach(m => m.hp = m.hpMax); if (typeof W !== 'undefined') W.saveParty();
      await wait(500); f.className = ''; await caption('睡了 一觉，全队 体力 回满。', 1600);
    })();
  }
  async function exit() {
    hint(''); $('hLabels').style.opacity = 0;
    /* 开门 */
    const t0 = performance.now(); await new Promise(r => { (function o() { const k = Math.min(1, (performance.now() - t0) / 500); door.rotation.y = -k * 1.6; k < 1 ? requestAnimationFrame(o) : r(); })(); });
    walkTo.push([3.5, -.2]); target = null; busy = true;
    await wait(650);
    await warp();
    running = false; $('homeScene').style.display = 'none'; door.rotation.y = 0;
    const cb = onExit; onExit = null; cb && cb();
  }
  /* 穿越转场：一束束光线从中心往外飞（参考视频里进地图前的那一下） */
  function warp() {
    const box = $('hWarp'), cv = $('hWarpCv'), g = cv.getContext('2d'); box.classList.add('show');
    const lines = Array.from({ length: 140 }, () => ({ a: Math.random() * Math.PI * 2, r: Math.random() * 40, v: 200 + Math.random() * 900, w: .6 + Math.random() * 2.4, hue: Math.random() < .2 ? 280 : 220 }));
    const t0 = performance.now();
    return new Promise(res => {
      (function f() {
        const t = (performance.now() - t0) / 1000; g.fillStyle = `rgba(3,4,12,${t < .2 ? .5 : .28})`; g.fillRect(0, 0, 390, 844);
        lines.forEach(l => { const r0 = l.r + l.v * t * t * 1.6, r1 = r0 + 30 + l.v * t * .5; g.strokeStyle = `hsla(${l.hue},90%,${70 + Math.random() * 25}%,${Math.min(1, t * 3)})`; g.lineWidth = l.w; g.beginPath(); g.moveTo(195 + Math.cos(l.a) * r0, 422 + Math.sin(l.a) * r0); g.lineTo(195 + Math.cos(l.a) * r1, 422 + Math.sin(l.a) * r1); g.stroke(); });
        if (t > .9) { g.fillStyle = `rgba(255,255,255,${Math.min(1, (t - .9) * 4)})`; g.fillRect(0, 0, 390, 844); }
        if (t < 1.25) requestAnimationFrame(f); else { box.classList.remove('show'); g.clearRect(0, 0, 390, 844); res(); }
      })();
    });
  }
  const wait = ms => new Promise(r => setTimeout(r, ms));

  /* ---------- 每帧 ---------- */
  function loop() {
    if (!running) return;
    const dt = Math.min(.05, clock.getDelta()), t = clock.elapsedTime;
    stepWalk(dt); me.update(dt);
    rainTex.offset.y = (rainTex.offset.y + dt * 1.8) % 1; rainTex.offset.x = (rainTex.offset.x + dt * .25) % 1;
    const pos = dust.geometry.attributes.position; for (let i = 0; i < pos.count; i++) { let y = pos.getY(i) + Math.sin(t * .7 + i) * .0009 + .0006; if (y > 1.15) y = 0; pos.setY(i, y); } pos.needsUpdate = true;
    monitorLight.intensity = 2.1 + Math.sin(t * 7) * .06 + (Math.random() < .02 ? -.4 : 0);
    lampLight.intensity = 3.2 + Math.sin(t * 2.1) * .05;
    placeLabels(); comp.render();
    const sp = $('hSpend'); if (sp && typeof S !== 'undefined') sp.textContent = '$' + (S.total + S.money);
    requestAnimationFrame(loop);
  }

  let built = null;
  async function open(cb) {
    onExit = cb; const el = $('homeScene'); el.style.display = '';
    if (!built) built = (async () => { await build(); ui(); makeLabels(); clock = new THREE.Clock(); })();
    await built;
    fitScale();
    const er = typeof eraInfo === 'function' ? eraInfo() : null; $('hWhen').textContent = er ? er.y : '2022';
    running = true; busy = false; walkTo.length = 0; loop();
    if (!FLAGS.homeSeen) intro();
    else { me.obj.position.set(3.4, 0, .9); me.obj.rotation.y = -2.2; me.play('idle', 0); $('hLabels').style.opacity = 1; hint('点 <b>门</b> 出门　·　点 <b>电脑</b> 编队　·　点 <b>床</b> 休息'); }
  }
  return { open, get running() { return running; } };
})();
