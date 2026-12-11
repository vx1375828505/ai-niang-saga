/* ============================================================
   剧情大地图的 3D 夜景画面（参考视频里的夜景城市地图）
   - 只负责“画”：走路、碰撞、主线、对话都还在 world.js，这里读它的数据（W._world）
   - 地面（马路、广场、湖、区域底色、路灯光斑）先画在两张大画布上：一张颜色、一张发光
   - 楼：Kenney City Kit Commercial（CC0）；主角：Kenney Blocky Characters（CC0）
   - AI 伙伴 / 路人 / Boss 用高清立绘做成立牌（永远朝向镜头）
   ============================================================ */
'use strict';
const W3D = (() => {
  const U = 40;                     /* 世界 40 像素 = 3D 1 单位 */
  const VW = 390, VH = 844;
  let R, comp, scene, cam, me, wd, ready = false, clock, follower, sun, lampP, beacon, foxes = [], bills = {}, signs = [], fog;
  const v3 = (x, y, h = 0) => new THREE.Vector3(x / U, h, y / U);

  /* ---------- 地面：颜色图 + 发光图 ---------- */
  function groundTextures() {
    const { WW, WH, ROADS, LAKE, FOUNTAIN, WALL, BUILD } = wd; const K = 1.4;   /* 画布像素 / 世界像素 */
    const mk = () => { const c = document.createElement('canvas'); c.width = WW * K; c.height = WH * K; const g = c.getContext('2d'); g.scale(K, K); return [c, g]; };
    const [cc, g] = mk(), [ec, e] = mk();
    /* 底色：深蓝灰地砖 + 细格子 */
    g.fillStyle = '#1a1d2e'; g.fillRect(0, 0, WW, WH);
    g.strokeStyle = '#ffffff08'; g.lineWidth = 1; for (let x = 0; x < WW; x += 40) { g.beginPath(); g.moveTo(x, 0); g.lineTo(x, WH); g.stroke(); } for (let y = 0; y < WH; y += 40) { g.beginPath(); g.moveTo(0, y); g.lineTo(WW, y); g.stroke(); }
    e.fillStyle = '#000'; e.fillRect(0, 0, WW, WH);
    /* 区域底色 */
    g.fillStyle = '#0f2a26'; g.fillRect(0, 470, 440, 1090);                          /* 开源丛林：墨绿 */
    g.fillStyle = '#1d2140'; g.fillRect(WALL.x, 780, WW - WALL.x, 780);              /* 硅谷园区 */
    g.fillStyle = '#2a1a22'; rr(g, 250, 1530, 900, 440, 40); g.fill();             /* 交易所：暗红 */
    g.fillStyle = '#1c1838'; rr(g, 440, 120, 520, 360, 30); g.fill();              /* 发布会前场 */
    e.strokeStyle = '#ff3d6a55'; e.lineWidth = 3; rr(e, 250, 1530, 900, 440, 40); e.stroke();
    e.strokeStyle = '#7b6bff55'; rr(e, 440, 120, 520, 360, 30); e.stroke();
    /* 湖 */
    g.fillStyle = '#081a33'; g.beginPath(); g.ellipse(LAKE.x, LAKE.y, LAKE.rx, LAKE.ry, 0, 0, 7); g.fill();
    e.strokeStyle = '#3db8ff88'; e.lineWidth = 3; e.beginPath(); e.ellipse(LAKE.x, LAKE.y, LAKE.rx, LAKE.ry, 0, 0, 7); e.stroke();
    /* 马路：深色路面 + 路肩 + 发光车道线 */
    ROADS.forEach(r => {
      const path = c => { c.beginPath(); r.pts.forEach(([x, y], i) => i ? c.lineTo(x, y) : c.moveTo(x, y)); };
      g.lineJoin = g.lineCap = e.lineJoin = e.lineCap = 'round';
      path(g); g.strokeStyle = r.k === 'asphalt' ? '#3a3f58' : '#3b3224'; g.lineWidth = r.w + 12; g.stroke();
      path(g); g.strokeStyle = r.k === 'asphalt' ? '#10121c' : '#231d16'; g.lineWidth = r.w; g.stroke();
      if (r.k === 'asphalt') { path(e); e.setLineDash([16, 20]); e.strokeStyle = '#ffd88a'; e.lineWidth = 2.2; e.stroke(); e.setLineDash([]); path(e); e.strokeStyle = '#6f7cff33'; e.lineWidth = r.w + 12; e.stroke(); path(e); e.strokeStyle = '#000'; e.lineWidth = r.w + 6; e.stroke(); }
    });
    /* 广场：同心圆发光地纹 */
    g.fillStyle = '#23263c'; g.beginPath(); g.arc(700, 1050, 200, 0, 7); g.fill();
    for (let r = 60; r <= 200; r += 34) { e.strokeStyle = r === 196 ? '#8fb0ffaa' : '#8fb0ff33'; e.lineWidth = r === 196 ? 3 : 1.5; e.beginPath(); e.arc(700, 1050, r, 0, 7); e.stroke(); }
    for (let i = 0; i < 12; i++) { const a = i / 12 * Math.PI * 2; e.strokeStyle = '#8fb0ff22'; e.beginPath(); e.moveTo(700 + Math.cos(a) * 60, 1050 + Math.sin(a) * 60); e.lineTo(700 + Math.cos(a) * 200, 1050 + Math.sin(a) * 200); e.stroke(); }
    /* 楼前地面光：门口暖光 */
    BUILD.forEach(b => { const d = wd.DOOR[b.id]; const gr = e.createRadialGradient(d.x, d.y, 0, d.x, d.y, 90); gr.addColorStop(0, '#ffc47a66'); gr.addColorStop(1, '#ffc47a00'); e.fillStyle = gr; e.fillRect(d.x - 90, d.y - 90, 180, 180); });
    /* 路灯光斑 */
    wd.LAMPS.forEach(([x, y]) => { const gr = e.createRadialGradient(x, y, 0, x, y, 70); gr.addColorStop(0, '#ffd9a055'); gr.addColorStop(1, '#ffd9a000'); e.fillStyle = gr; e.fillRect(x - 70, y - 70, 140, 140); });
    const t1 = new THREE.CanvasTexture(cc), t2 = new THREE.CanvasTexture(ec); t1.encoding = t2.encoding = THREE.sRGBEncoding; t1.anisotropy = t2.anisotropy = 8;
    return [t1, t2];
  }
  function rr(g, x, y, w, h, r) { g.beginPath(); g.moveTo(x + r, y); g.arcTo(x + w, y, x + w, y + h, r); g.arcTo(x + w, y + h, x, y + h, r); g.arcTo(x, y + h, x, y, r); g.arcTo(x, y, x + w, y, r); g.closePath(); }

  /* ---------- 霓虹招牌（画布文字做成立牌） ---------- */
  function signTex(text, color) {
    return G3D.canvasTex(512, 128, (g, w, h) => {
      g.font = '900 64px system-ui,"PingFang SC","Noto Sans SC","WenQuanYi Zen Hei",sans-serif'; g.textAlign = 'center'; g.textBaseline = 'middle';
      const tw = Math.min(w - 20, g.measureText(text).width + 60);
      g.fillStyle = '#05060ccc'; g.strokeStyle = color; g.lineWidth = 5; rr(g, (w - tw) / 2, 14, tw, h - 28, 14); g.fill(); g.stroke();
      g.shadowColor = color; g.shadowBlur = 18; g.fillStyle = '#fff'; g.fillText(text, w / 2, h / 2 + 3);
    });
  }
  function sign(text, color, x, y, h, scale = 1) {
    const m = new THREE.SpriteMaterial({ map: signTex(text, color), transparent: true, depthWrite: false, toneMapped: false });
    const s = new THREE.Sprite(m); s.scale.set(4 * scale, 1 * scale, 1); s.position.copy(v3(x, y, h)); s.center.set(.5, 0); scene.add(s); signs.push(s); return s;
  }

  /* ---------- 立牌：高清立绘（用 HTML 图片叠在 3D 上面）----------
     双击 index.html（file://）时浏览器不让 WebGL 读本地图片，所以立绘不进 3D，
     而是算出脚下的屏幕位置，把 <img> 放过去；脚下的影子和光环还是 3D 的 */
  function billboard(key, h) {
    const grp = new THREE.Group();
    const sh = new THREE.Mesh(new THREE.CircleGeometry(.4, 20), new THREE.MeshBasicMaterial({ color: '#000', transparent: true, opacity: .45, depthWrite: false })); sh.rotation.x = -Math.PI / 2; sh.position.y = .02;
    const ring = new THREE.Mesh(new THREE.RingGeometry(.42, .5, 32), new THREE.MeshBasicMaterial({ color: '#8fb0ff', transparent: true, opacity: .7, toneMapped: false, depthWrite: false })); ring.rotation.x = -Math.PI / 2; ring.position.y = .03;
    grp.add(sh, ring);
    const a = HD.artSrc(key); const im = document.createElement('img'); im.src = a.src; im.className = 'w3bill' + (a.px ? ' px' : ''); document.getElementById('w3bills').appendChild(im);
    grp.userData = { img: im, ring, h, bob: 0 }; scene.add(grp); return grp;
  }
  const _v = new THREE.Vector3();
  function placeBill(b) {
    const im = b.userData.img; if (!b.visible) { im.style.display = 'none'; return; }
    _v.copy(b.position).project(cam); const x = (_v.x + 1) / 2 * VW, y = (1 - _v.y) / 2 * VH;
    if (_v.z > 1 || x < -120 || x > VW + 120 || y < -60 || y > VH + 400) { im.style.display = 'none'; return; }   /* 在镜头后面或离屏太远 */
    _v.copy(b.position); _v.y += b.userData.h; _v.project(cam); const hpx = Math.min(400, Math.max(0, y - (1 - _v.y) / 2 * VH));
    im.style.display = ''; im.style.height = hpx + 'px'; im.style.transform = `translate(${x}px,${y - b.userData.bob * hpx}px) translate(-50%,-100%)`; im.style.zIndex = Math.round(y);
  }

  /* ---------- 树（丛林里的低多边形树，带一点青色发光） ---------- */
  function trees() {
    const n = wd.TREES.length; const top = new THREE.ConeGeometry(.55, 1.5, 6), trunk = new THREE.CylinderGeometry(.08, .1, .5, 5);
    const mt = new THREE.MeshStandardMaterial({ color: '#0f2b2a', roughness: .9, flatShading: true, emissive: '#06201c', emissiveIntensity: .5 });
    const mk = new THREE.MeshStandardMaterial({ color: '#2a1d18', roughness: 1 });
    const T = new THREE.InstancedMesh(top, mt, n), K = new THREE.InstancedMesh(trunk, mk, n); T.castShadow = K.castShadow = true; T.receiveShadow = true;
    const o = new THREE.Object3D();
    wd.TREES.forEach((t, i) => {
      const s = t.s * 1.7; o.position.copy(v3(t.x, t.y + 8, .5 * s + .45 * s)); o.scale.setScalar(s); o.rotation.y = i; o.updateMatrix(); T.setMatrixAt(i, o.matrix);
      o.position.copy(v3(t.x, t.y + 8, .25 * s)); o.updateMatrix(); K.setMatrixAt(i, o.matrix);
    });
    scene.add(T, K);
    /* 丛林里飘的萤火（开源丛林的“代码光点”） */
    const fc = 120, pos = new Float32Array(fc * 3); for (let i = 0; i < fc; i++) { pos[i * 3] = (60 + Math.random() * 380) / U; pos[i * 3 + 1] = .3 + Math.random() * 2; pos[i * 3 + 2] = (480 + Math.random() * 1070) / U; }
    const gg = new THREE.BufferGeometry(); gg.setAttribute('position', new THREE.BufferAttribute(pos, 3));
    const pts = new THREE.Points(gg, new THREE.PointsMaterial({ size: .12, color: '#5dffc8', transparent: true, opacity: .9, blending: THREE.AdditiveBlending, depthWrite: false, toneMapped: false }));
    scene.add(pts); foxes.push(pts);
  }
  /* ---------- 小道具：帐篷、看台、石头、油桶 ---------- */
  function props() {
    wd.PROPS.forEach(p => {
      let m;
      if (p.img.startsWith('tent')) { m = new THREE.Mesh(new THREE.ConeGeometry(.9 * p.s / .62, 1.1 * p.s / .62, 4), new THREE.MeshStandardMaterial({ color: p.img === 'tent_red' ? '#8a1f35' : '#1f3f8a', roughness: .7, flatShading: true, emissive: p.img === 'tent_red' ? '#ff2d55' : '#2d6bff', emissiveIntensity: .25 })); m.position.copy(v3(p.x, p.y, .55 * p.s / .62)); m.rotation.y = Math.PI / 4;
        const lamp = G3D.glowSprite(p.img === 'tent_red' ? '#ff6a8a' : '#6aa0ff', 1.4, .7); lamp.position.copy(v3(p.x, p.y, 1.3 * p.s / .62)); scene.add(lamp); }
      else if (p.img.startsWith('tribune')) { m = new THREE.Mesh(new THREE.BoxGeometry(3.2, .5, 1.2), new THREE.MeshStandardMaterial({ color: '#2a2d44', roughness: .8 })); m.position.copy(v3(p.x, p.y, .25)); }
      else if (p.img.startsWith('rock')) { m = new THREE.Mesh(new THREE.DodecahedronGeometry(.45, 0), new THREE.MeshStandardMaterial({ color: '#3a3d4c', flatShading: true })); m.position.copy(v3(p.x, p.y, .25)); m.rotation.set(1, 2, 3); }
      else { m = new THREE.Mesh(new THREE.CylinderGeometry(.22, .22, .6, 10), new THREE.MeshStandardMaterial({ color: p.img === 'barrel_red' ? '#7a1d2a' : '#1d3a7a', metalness: .4, roughness: .5 })); m.position.copy(v3(p.x, p.y, .3)); }
      m.castShadow = m.receiveShadow = true; scene.add(m);
    });
  }
  /* ---------- 公司大楼：每家一种造型（代码搭的），顶上挂公司招牌 ---------- */
  function facadeTex(glow, body) {
    return G3D.canvasTex(128, 256, (c, w, h) => {
      c.fillStyle = body; c.fillRect(0, 0, w, h);
      for (let y = 6; y < h; y += 16) for (let x = 6; x < w; x += 14) { const r = Math.random(); c.fillStyle = r < .45 ? glow : (r < .6 ? '#ffd9a0' : '#0a0c16'); c.globalAlpha = r < .6 ? .55 + Math.random() * .45 : 1; c.fillRect(x, y, 8, 10); }
      c.globalAlpha = 1;
    });
  }
  function brandTex(b) {
    return G3D.canvasTex(512, 160, (g, w, h) => {
      g.fillStyle = b.plate; g.strokeStyle = b.glow; g.lineWidth = 8; rr(g, 6, 6, w - 12, h - 12, 18); g.fill(); g.stroke();
      g.textAlign = 'center'; g.textBaseline = 'middle'; let fs = 84; const F = 'system-ui,"PingFang SC","Noto Sans SC","WenQuanYi Zen Hei",sans-serif';
      g.font = `900 ${fs}px ${F}`; while (g.measureText(b.text).width > w - 50 && fs > 30) { fs -= 4; g.font = `900 ${fs}px ${F}`; }
      g.shadowColor = b.glow; g.shadowBlur = 22; g.fillStyle = b.col; g.fillText(b.text, w / 2, b.sub ? h / 2 - 14 : h / 2 + 4);
      if (b.sub) { g.shadowBlur = 0; g.font = `700 30px ${F}`; g.fillStyle = '#ffffffcc'; g.fillText(b.sub, w / 2, h - 34); }
    });
  }
  function brandSign(b, x, z, h, k = 1) {
    const s = new THREE.Sprite(new THREE.SpriteMaterial({ map: brandTex(b), transparent: true, depthWrite: false, depthTest: false, toneMapped: false })); s.renderOrder = 5;
    s.scale.set(4.2 * k, 1.3 * k, 1); s.center.set(.5, 0); s.position.set(x, h, z); scene.add(s); signs.push(s); return s;
  }
  /* kind：glass 玻璃塔+光环 / round 圆柱+光带 / hex 六棱柱+绿边 / stepped 阶梯塔 / spire 细高塔+天线 / twist 错层旋转 */
  function brandTower(brand, kind, w, d, h, podium = 0) {
    const b = BRAND[brand], grp = new THREE.Group(), glow = new THREE.Color(b.glow);
    const body = { glass: '#1b2a44', round: '#141c3a', hex: '#0b0d0b', stepped: '#3a2218', spire: '#1a1d2e', twist: '#151428' }[kind] || '#1a1d2e';
    const mat = (rw, rh) => { const t = facadeTex(b.glow, body); t.wrapS = t.wrapT = THREE.RepeatWrapping; t.repeat.set(Math.max(1, rw), Math.max(1, rh));
      return new THREE.MeshStandardMaterial({ color: '#8a93b0', map: t, emissive: '#ffffff', emissiveMap: t, emissiveIntensity: .75, metalness: kind === 'glass' ? .7 : .3, roughness: kind === 'glass' ? .2 : .6 }); };
    const edge = (geo, m) => { const l = new THREE.LineSegments(new THREE.EdgesGeometry(geo, 25), new THREE.LineBasicMaterial({ color: glow, toneMapped: false })); l.position.copy(m.position); l.rotation.copy(m.rotation); grp.add(l); };
    const add = (geo, y, rw, rh, withEdge = true, rot = 0) => { const m = new THREE.Mesh(geo, mat(rw, rh)); m.position.y = y; m.rotation.y = rot; m.castShadow = m.receiveShadow = true; grp.add(m); if (withEdge) edge(geo, m); return m; };
    const glowMat = new THREE.MeshBasicMaterial({ color: glow, toneMapped: false });
    let top = h;
    if (podium) { add(new THREE.BoxGeometry(w, podium, d), podium / 2, w / 1.5, podium / 1.2); }
    const y0 = podium, H = h - podium, sw = podium ? Math.min(w, d) * .55 : w, sd = podium ? Math.min(w, d) * .55 : d;
    if (kind === 'glass') {
      add(new THREE.BoxGeometry(sw, H * .82, sd), y0 + H * .41, sw / 1.2, H / 1.4);
      add(new THREE.BoxGeometry(sw * .8, H * .18, sd * .8), y0 + H * .91, sw / 1.4, 1);
      const ring = new THREE.Mesh(new THREE.TorusGeometry(Math.max(sw, sd) * .55, .08, 8, 48), glowMat); ring.rotation.x = Math.PI / 2; ring.position.y = y0 + H + .2; grp.add(ring); foxes.push(ring);
    } else if (kind === 'round') {
      const r = Math.min(sw, sd) / 2; add(new THREE.CylinderGeometry(r * .9, r, H, 28, 1), y0 + H / 2, 6, H / 1.4, false);
      for (let i = 1; i < 6; i++) { const t = new THREE.Mesh(new THREE.TorusGeometry(r * .97, .05, 6, 40), glowMat); t.rotation.x = Math.PI / 2; t.position.y = y0 + H * i / 6; grp.add(t); }
      const dome = new THREE.Mesh(new THREE.SphereGeometry(r * .8, 24, 12, 0, Math.PI * 2, 0, Math.PI / 2), new THREE.MeshStandardMaterial({ color: '#2a3a7a', emissive: glow, emissiveIntensity: .35, metalness: .6, roughness: .3 })); dome.position.y = y0 + H; grp.add(dome);
      top = h + r * .8;
    } else if (kind === 'hex') {
      const r = Math.min(sw, sd) / 2; add(new THREE.CylinderGeometry(r * .85, r, H, 6, 1), y0 + H / 2, 5, H / 1.4);
      add(new THREE.ConeGeometry(r * .85, 1.4, 6), y0 + H + .7, 1, 1); top = h + 1.4;
    } else if (kind === 'stepped') {
      [[1, .45], [.78, .3], [.56, .25]].reduce((yy, [k, f]) => { add(new THREE.BoxGeometry(sw * k, H * f, sd * k), yy + H * f / 2, sw * k / 1.2, H * f / 1.4); return yy + H * f; }, y0);
    } else if (kind === 'spire') {
      add(new THREE.BoxGeometry(sw * .7, H, sd * .7), y0 + H / 2, sw / 1.6, H / 1.4, true, Math.PI / 4);
      const ant = new THREE.Mesh(new THREE.CylinderGeometry(.03, .06, 2.4, 6), new THREE.MeshStandardMaterial({ color: '#9aa0c0', metalness: .8 })); ant.position.y = h + 1.2; grp.add(ant);
      const tip = G3D.glowSprite('#ff3b3b', .7, .9); tip.position.y = h + 2.4; grp.add(tip); top = h + .3;
    } else {   /* twist */
      const n = 6; for (let i = 0; i < n; i++) add(new THREE.BoxGeometry(sw * .8, H / n * .92, sd * .8), y0 + H / n * (i + .5), sw / 1.4, 1, true, i * .14);
    }
    grp.userData.top = top; return grp;
  }
  /* 有 Boss 的地点 → 哪家公司、什么造型、多高 */
  const TOWER = {
    hq: { brand: 'openai', kind: 'glass', hgt: 9 },
    launch: { brand: 'openai', kind: 'spire', hgt: 6.5, podium: 1.6 },
    datacenter: { brand: 'deepseek', kind: 'round', hgt: 6 },
    exchange: { brand: 'nvidia', kind: 'hex', hgt: 7 },
    valley: { brand: 'anthropic', kind: 'stepped', hgt: 6.5 },
  };
  /* ---------- 楼 ---------- */
  const STYLE = {
    assoc: { glb: ['building-a', 'building-c'], color: '#8fb0ff', hgt: 3.2 },
    launch: { glb: ['building-f', 'building-g', 'building-f'], color: '#ffd166', hgt: 3.4 },
    hq: { glb: ['building-skyscraper-b'], color: '#7fd8ff', hgt: 9 },
    valley: { glb: ['building-skyscraper-e', 'building-h'], color: '#ff9a5a', hgt: 5 },
    datacenter: { glb: ['building-d', 'building-e'], color: '#5dffc8', hgt: 3 },
    exchange: { glb: ['building-i', 'building-b'], color: '#ff3d6a', hgt: 3.2 },
  };
  async function buildings() {
    for (const b of wd.BUILD) {
      const st = STYLE[b.id] || STYLE.assoc; const n = st.glb.length; const w = b.w / U, d = b.h / U;
      const tw = (typeof BRAND !== 'undefined') && TOWER[b.id];
      if (tw) {
        const t = brandTower(tw.brand, tw.kind, w * .96, d * .96, tw.hgt, tw.podium || 0); t.position.set(b.x / U + w / 2, 0, b.y / U + d / 2); scene.add(t);
        brandSign(BRAND[tw.brand], b.x / U + w / 2, b.y / U + d + .3, Math.min(tw.hgt * .55, 4.6), tw.hgt > 8 ? 1.15 : 1);
      }
      for (let i = 0; i < (tw ? 0 : n); i++) {
        const o = await G3D.building(st.glb[i]); const bb = new THREE.Box3().setFromObject(o); const sz = bb.getSize(new THREE.Vector3());
        const k = Math.min((w / n) / sz.x, d / sz.z) * .98; const ky = Math.max(k, st.hgt / sz.y);
        o.scale.set(k, ky, k); const c = bb.getCenter(new THREE.Vector3());
        o.position.set(b.x / U + (i + .5) * w / n - c.x * k, -bb.min.y * ky, b.y / U + d / 2 - c.z * k); scene.add(o);
        winGlow(o, st.color);
      }
      /* 门口一圈地面光环 + 门上的招牌 */
      const dd = wd.DOOR[b.id];
      sign(b.name, st.color, dd.x, b.y + b.h + 4, Math.min(st.hgt, 4) + .4, .9);
      const pl = new THREE.PointLight(st.color, .55, 6, 2); pl.position.copy(v3(dd.x, dd.y - 10, 1.6)); scene.add(pl);
    }
    /* 城里的小楼（world.js 的 BLOCKS，走不过去） */
    const small = ['building-a', 'building-b', 'building-c', 'building-d', 'building-e', 'building-h', 'building-skyscraper-a', 'building-skyscraper-c'];
    for (const bl of wd.BLOCKS) {
      const o = await G3D.building(small[Math.floor(bl.h * 997) % small.length]); const bb = new THREE.Box3().setFromObject(o); const sz = bb.getSize(new THREE.Vector3());
      const k = (bl.s / U) / Math.max(sz.x, sz.z), ky = k * (1 + bl.h * .8); o.scale.set(k, ky, k); o.rotation.y = Math.floor(bl.h * 4) * Math.PI / 2;
      const c = bb.getCenter(new THREE.Vector3()); o.position.set(bl.x / U - c.x * k, -bb.min.y * ky, bl.y / U - c.z * k); scene.add(o); winGlow(o, bl.h < .5 ? '#ffc47a' : '#a78bff');
    }
    /* 地图外面一圈楼：做远处的城市天际线（走不到） */
    const ring = []; const { WW, WH } = wd;
    for (let x = -60; x < WW + 100; x += 120) { ring.push([x, -90], [x, WH + 90]); }
    for (let y = 60; y < WH; y += 120) { ring.push([-90, y], [WW + 90, y]); }
    const pool = ['building-skyscraper-a', 'building-skyscraper-c', 'building-skyscraper-d', 'building-skyscraper-e', 'building-b', 'building-e', 'building-h'];
    let s = 3; const rnd = () => (s = s * 16807 % 2147483647) / 2147483647;
    const RB = ['google', 'alibaba', 'zhipu', 'minimax', 'moonshot', 'bytedance', 'xai', 'meta'], KINDS = ['twist', 'round', 'hex', 'stepped', 'glass', 'spire'];
    let bi = 0;
    for (let i = 0; i < ring.length; i++) {
      const [x, y] = ring[i];
      if (typeof BRAND !== 'undefined' && y < WH && i % 3 === 0 && bi < RB.length) {   /* 南边那排在镜头前面，不放高楼 */
        const h = 6 + rnd() * 3, t = brandTower(RB[bi], KINDS[bi % KINDS.length], 2.8, 2.8, h); t.position.set(x / U, 0, y / U); scene.add(t);
        brandSign(BRAND[RB[bi]], x / U, y / U + 1.7, h * .55, 1); bi++; continue;
      }
      const o = await G3D.building(pool[Math.floor(rnd() * pool.length)]); const bb = new THREE.Box3().setFromObject(o); const sz = bb.getSize(new THREE.Vector3());
      const k = 2.8 / Math.max(sz.x, sz.z), ky = y > WH ? Math.min(k * .5, 1.2 / sz.y) : k * (1 + rnd() * 1.6);   /* 南边那排在镜头前，压矮 */ o.scale.set(k, ky, k); o.rotation.y = Math.floor(rnd() * 4) * Math.PI / 2;
      o.position.set(x / U, -bb.min.y * ky, y / U); scene.add(o); winGlow(o, rnd() < .5 ? '#ffc47a' : '#7fd8ff');
    }
  }
  /* 楼的窗户：把模型里亮色的面做成自发光，晚上看起来窗户亮着灯 */
  function winGlow(o, color) {
    o.traverse(m => {
      if (!m.isMesh) return; const mats = Array.isArray(m.material) ? m.material : [m.material];
      m.material = mats.map(mm => { const n = mm.clone(); n.color.multiplyScalar(.32); n.emissive = new THREE.Color(color); n.emissiveIntensity = .05; if (n.map) n.emissiveMap = n.map; return n; });
      if (m.material.length === 1) m.material = m.material[0];
    });
  }
  /* ---------- 其他：高墙、喷泉、路灯 ---------- */
  function misc() {
    const { WALL, FOUNTAIN, LAKE } = wd;
    const wm = new THREE.MeshStandardMaterial({ color: '#2a2e44', roughness: .6, metalness: .3 });
    const neon = new THREE.MeshBasicMaterial({ color: '#ff9a5a', toneMapped: false });
    [[WALL.y1, WALL.gap[0]], [WALL.gap[1], WALL.y2]].forEach(([a, b]) => {
      const m = new THREE.Mesh(new THREE.BoxGeometry(28 / U, 2.2, (b - a) / U), wm); m.position.set(WALL.x / U, 1.1, (a + b) / 2 / U); m.castShadow = m.receiveShadow = true; scene.add(m);
      const t = new THREE.Mesh(new THREE.BoxGeometry(32 / U, .06, (b - a) / U), neon); t.position.set(WALL.x / U, 2.22, (a + b) / 2 / U); scene.add(t);
    });
    /* 喷泉 */
    const f = new THREE.Mesh(new THREE.CylinderGeometry(FOUNTAIN.r / U, FOUNTAIN.r / U * 1.05, .35, 32), new THREE.MeshStandardMaterial({ color: '#3a3f58', roughness: .5 })); f.position.copy(v3(FOUNTAIN.x, FOUNTAIN.y, .17)); f.castShadow = f.receiveShadow = true; scene.add(f);
    const water = new THREE.Mesh(new THREE.CircleGeometry(FOUNTAIN.r / U * .9, 32), new THREE.MeshBasicMaterial({ color: '#1d5f9a', transparent: true, opacity: .75 })); water.rotation.x = -Math.PI / 2; water.position.copy(v3(FOUNTAIN.x, FOUNTAIN.y, .36)); scene.add(water);
    const jet = G3D.glowSprite('#3d8fff', 1.2, .35); jet.position.copy(v3(FOUNTAIN.x, FOUNTAIN.y, 1.1)); scene.add(jet); foxes.push(jet);
    /* 广场中心的全息投影：旋转的 AI 字样 */
    const holo = new THREE.Mesh(new THREE.TorusGeometry(.9, .03, 8, 48), new THREE.MeshBasicMaterial({ color: '#8fb0ff', toneMapped: false })); holo.position.copy(v3(FOUNTAIN.x, FOUNTAIN.y, 2.2)); holo.rotation.x = Math.PI / 2; scene.add(holo); foxes.push(holo);
    /* 湖面 */
    const lake = new THREE.Mesh(new THREE.CircleGeometry(1, 48), new THREE.MeshStandardMaterial({ color: '#0a2244', roughness: .1, metalness: .6, transparent: true, opacity: .9 }));
    lake.scale.set(LAKE.rx / U, LAKE.ry / U, 1); lake.rotation.x = -Math.PI / 2; lake.position.copy(v3(LAKE.x, LAKE.y, .02)); scene.add(lake);
    /* 路灯：细杆 + 发光灯头 */
    const pole = new THREE.CylinderGeometry(.04, .05, 2.4, 6), pm = new THREE.MeshStandardMaterial({ color: '#30344a', metalness: .6, roughness: .4 });
    const P = new THREE.InstancedMesh(pole, pm, wd.LAMPS.length); const o = new THREE.Object3D();
    wd.LAMPS.forEach(([x, y], i) => { o.position.copy(v3(x, y, 1.2)); o.updateMatrix(); P.setMatrixAt(i, o.matrix); const gl = G3D.glowSprite('#ffc98a', .75, .8); gl.position.copy(v3(x, y, 2.45)); scene.add(gl); });
    P.castShadow = true; scene.add(P);
  }
  /* ---------- 主线目标：金色光柱 + 光环 + 「!」 ---------- */
  function makeBeacon() {
    const g = new THREE.Group();
    const col = new THREE.Mesh(new THREE.CylinderGeometry(.55, .55, 14, 24, 1, true), new THREE.MeshBasicMaterial({ map: G3D.canvasTex(32, 256, (c, w, h) => { const gr = c.createLinearGradient(0, 0, 0, h); gr.addColorStop(0, 'rgba(255,216,138,0)'); gr.addColorStop(1, 'rgba(255,216,138,.85)'); c.fillStyle = gr; c.fillRect(0, 0, w, h); }), transparent: true, blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide, toneMapped: false }));
    col.position.y = 7; g.add(col);
    const ring = new THREE.Mesh(new THREE.RingGeometry(.7, .85, 48), new THREE.MeshBasicMaterial({ color: '#ffd88a', transparent: true, blending: THREE.AdditiveBlending, depthWrite: false, toneMapped: false })); ring.rotation.x = -Math.PI / 2; ring.position.y = .05; g.add(ring);
    const ex = new THREE.Sprite(new THREE.SpriteMaterial({ map: G3D.canvasTex(128, 128, (c, w) => { c.fillStyle = '#ffd88a'; c.shadowColor = '#ffb347'; c.shadowBlur = 20; c.beginPath(); c.moveTo(w / 2, 10); c.lineTo(w - 20, w / 2); c.lineTo(w / 2, w - 10); c.lineTo(20, w / 2); c.closePath(); c.fill(); c.shadowBlur = 0; c.fillStyle = '#2a1a00'; c.font = '900 64px sans-serif'; c.textAlign = 'center'; c.textBaseline = 'middle'; c.fillText('!', w / 2, w / 2 + 4); }), transparent: true, depthWrite: false, toneMapped: false }));
    ex.scale.setScalar(1.1); ex.position.y = 3.4; g.add(ex);
    g.userData = { ring, ex }; scene.add(g); return g;
  }

  /* ---------- 搭场景 ---------- */
  async function build(world) {
    wd = world;
    scene = new THREE.Scene(); scene.background = new THREE.Color('#070814'); scene.fog = fog = new THREE.FogExp2('#0a0b1c', .016);
    const [gc, ge] = groundTextures();
    const ground = new THREE.Mesh(new THREE.PlaneGeometry(wd.WW / U, wd.WH / U), new THREE.MeshStandardMaterial({ map: gc, emissiveMap: ge, emissive: '#ffffff', emissiveIntensity: 1.1, roughness: .85, metalness: .1 }));
    ground.rotation.x = -Math.PI / 2; ground.position.set(wd.WW / U / 2, 0, wd.WH / U / 2); ground.receiveShadow = true; scene.add(ground);
    const outer = new THREE.Mesh(new THREE.PlaneGeometry(200, 200), new THREE.MeshStandardMaterial({ color: '#0d0f1a', roughness: 1 })); outer.rotation.x = -Math.PI / 2; outer.position.set(wd.WW / U / 2, -.02, wd.WH / U / 2); scene.add(outer);
    scene.add(new THREE.HemisphereLight('#4a5aa8', '#0b0812', .55));
    sun = new THREE.DirectionalLight('#9fb4ff', .7); sun.castShadow = true; sun.shadow.mapSize.set(1024, 1024); Object.assign(sun.shadow.camera, { left: -22, right: 22, top: 22, bottom: -22, near: 1, far: 80 }); sun.shadow.bias = -.0006; scene.add(sun, sun.target);
    lampP = new THREE.PointLight('#ffd9b0', .9, 6, 2); scene.add(lampP);   /* 跟着主角的一点暖光，人物不会黑成一团 */
    trees(); props(); misc(); await buildings();
    me = await G3D.character(playerModel(), 1.15); scene.add(me.obj);
    beacon = makeBeacon();
    cam = new THREE.PerspectiveCamera(40, VW / VH, .5, 160);
  }
  function setup(canvas, scale) {
    const dpr = Math.min(2, (devicePixelRatio || 1) * scale);
    R = G3D.renderer(canvas, VW * dpr, VH * dpr); canvas.style.width = VW + 'px'; canvas.style.height = VH + 'px';
    comp = G3D.composer(R, scene, cam, VW * dpr / 2, VH * dpr / 2, .9, .45, .62);
  }

  /* ---------- 每帧 ---------- */
  const camPos = new THREE.Vector3(), camLook = new THREE.Vector3(); let first = true;
  /* 走到地点时镜头推近（参考视频：地图上点地点 → 镜头拉近 → 出场景卡） */
  let focusT = null, focusK = 0;
  function focus(x, y) { focusT = v3(x, y, 0); document.getElementById('wApp').classList.add('focus'); return new Promise(r => setTimeout(r, 900)); }
  function unfocus() { focusT = null; document.getElementById('wApp').classList.remove('focus'); return new Promise(r => setTimeout(r, 500)); }
  function render(t, P) {
    if (!ready) return;
    const dt = Math.min(.05, clock.getDelta());
    /* 主角 */
    me.obj.position.copy(v3(P.x, P.y, 0));
    const ang = { down: 0, up: Math.PI, left: -Math.PI / 2, right: Math.PI / 2 }[P.dir]; if (P.dx !== undefined && (P.dx || P.dy)) { const a = Math.atan2(P.dx, P.dy); let cur = me.obj.rotation.y; const d = ((a - cur + Math.PI * 3) % (Math.PI * 2)) - Math.PI; me.obj.rotation.y = cur + d * Math.min(1, dt * 14); } else if (ang !== undefined && !P.moving && first) me.obj.rotation.y = ang;
    me.play(P.moving ? 'walk' : 'idle', .15); me.update(dt * (P.moving ? 1.25 : 1));
    /* 镜头：在主角南边上方，斜着往下看 */
    const tgt = v3(P.x, P.y, 0);
    focusK += ((focusT ? 1 : 0) - focusK) * Math.min(1, dt * 3.2);
    const look = focusT ? new THREE.Vector3(focusT.x - 1.6, 0, focusT.z) : tgt;
    camLook.lerp(look, first ? 1 : .12); camPos.copy(camLook).add(new THREE.Vector3(0, 24 - 17 * focusK, 15 - 1.5 * focusK)); if (first) { cam.position.copy(camPos); first = false; } else cam.position.lerp(camPos, .2);
    cam.lookAt(camLook.x, camLook.y + .6 + 1.6 * focusK, camLook.z - 1.2 * focusK);
    sun.position.set(tgt.x - 8, 22, tgt.z - 10); sun.target.position.copy(tgt); lampP.position.set(tgt.x, 2.2, tgt.z + .8);
    /* 立牌：伙伴、路人、Boss */
    syncBills(P, t);
    /* 主线光柱 */
    const q = wd.curQ(); beacon.visible = !!q && focusK < .2 && !document.getElementById('wDlg').classList.contains('show');
    if (q) { beacon.position.copy(v3(q.at.x, q.at.y, 0)); const p = (t % 1400) / 1400; beacon.userData.ring.scale.setScalar(1 + p * 1.6); beacon.userData.ring.material.opacity = 1 - p; beacon.userData.ex.position.y = 3.4 + Math.abs(Math.sin(t / 260)) * .35; }
    foxes.forEach((f, i) => { if (f.isPoints) { const a = f.geometry.attributes.position; for (let j = 0; j < a.count; j += 3) a.setY(j, .3 + ((a.getY(j) + .004) % 2)); a.needsUpdate = true; f.material.opacity = .6 + Math.sin(t / 300) * .3; } else if (f.geometry && f.geometry.type === 'TorusGeometry') { f.rotation.z = t / 1200; f.rotation.y = Math.sin(t / 900) * .4; } else f.material.opacity = .6 + Math.sin(t / 200) * .2; });
    comp.render();
  }
  function bill(id, key, h) { if (!bills[id] || bills[id].userData.key !== key) { if (bills[id]) { scene.remove(bills[id]); bills[id].userData.img.remove(); } bills[id] = billboard(key, h); bills[id].userData.key = key; } return bills[id]; }
  function syncBills(P, t) {
    const seen = {}; const q = wd.curQ(); const qn = q && q.npc;
    const put = (id, key, h, x, y, bob, ring = '#8fb0ff') => { const b = bill(id, key, h); b.visible = true; b.position.copy(v3(x, y, 0)); b.userData.bob = bob ? Math.abs(Math.sin(t / 300 + x)) * .05 : 0; b.userData.ring.material.color.set(ring); seen[id] = 1; };
    wd.NPCS.forEach(n => {
      if (n.hideAfter && wd.qi() > n.hideAfter) return; if (n.art && S.party.some(m => m.key === n.art)) return;
      if (n.id === 'rival') { if (qn === 'rival') put('rival', FLAGS.starter === 'doubao' ? 'qianwen' : 'doubao', 2.1, n.x, n.y, true, '#ff6fae'); return; }
      if (n.id === 'deepseek' && qn !== 'deepseek') return;
      put(n.id, n.art, 1.9, n.x, n.y, true);
    });
    if (wd.MOBS) wd.MOBS.forEach(m => { if (wd.mobOn(m)) put('mob' + m.i, m.key, 1.35, m.x, m.y, true, '#ff9a3d'); });
    if (q && q.boss) { const b = BOSSES.find(x => x.id === q.boss); if (b) put('boss', b.key, 2.2, q.at.x + 46, q.at.y + 30, true, '#ff3d6a'); }
    const lead = FLAGS.starter && S.party[0];
    if (lead) { const [fx, fy] = P.trail.length > 12 ? P.trail[P.trail.length - 12] : [P.x - 34, P.y - 4]; put('lead', lead.art, 1.45, fx - 4, fy, P.moving, '#ffd88a'); }
    Object.keys(bills).forEach(k => { if (!seen[k] || focusK > .2) bills[k].visible = false; placeBill(bills[k]); });
  }
  /* 屏幕坐标（给 2D 箭头用） */
  function toScreen(x, y) { const v = v3(x, y, 0).project(cam); return [(v.x + 1) / 2 * VW, (1 - v.y) / 2 * VH, v.z]; }

  let building = null;
  async function init(world, canvas, scale) {
    if (building) return building;
    building = (async () => { await build(world); setup(canvas, scale); clock = new THREE.Clock(); ready = true; })();
    return building;
  }
  return { init, render, toScreen, focus, unfocus, get ready() { return ready; } };
})();
