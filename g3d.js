/* ============================================================
   3D 公共工具（房间 home.js、夜景城市 world.js 共用）
   - three.js r147（lib/three.min.js + lib/three-extras.js），用普通 <script>，双击 index.html 也能跑
   - 模型都是 Kenney CC0：家具（OBJ 文本）、城市楼和小人（GLB，base64 打包在 art/3d/models-*.js）
   ============================================================ */
'use strict';
if (window.THREE && THREE.ColorManagement) THREE.ColorManagement.legacyMode = false;   /* 颜色按 sRGB 写，画面不发灰 */
const G3D = (() => {
  const objCache = {}, glbCache = {};
  const b64buf = s => { const bin = atob(s); const u = new Uint8Array(bin.length); for (let i = 0; i < bin.length; i++) u[i] = bin.charCodeAt(i); return u.buffer; };

  /* 家具：OBJ + MTL 文本 → Group。Kenney 家具 10 单位 = 1 格，这里缩成 1 格 = 1 */
  function furn(name) {
    if (!objCache[name]) {
      const d = M3D.furn[name]; if (!d) { console.warn('no furn', name); return new THREE.Group(); }
      const mats = new THREE.MTLLoader().parse(d.mtl, ''); mats.preload();
      const o = new THREE.OBJLoader().setMaterials(mats).parse(d.obj);
      o.traverse(m => {
        if (!m.isMesh) return;
        m.castShadow = m.receiveShadow = true;
        const fix = mm => { const n = new THREE.MeshStandardMaterial({ color: mm.color, roughness: .78, metalness: .05, flatShading: true }); n.name = mm.name; return n; };
        m.material = Array.isArray(m.material) ? m.material.map(fix) : fix(m.material);
      });
      o.scale.setScalar(.1); objCache[name] = o;
    }
    return objCache[name].clone(true);
  }
  /* 放家具：让模型（转完方向后）的包围盒最小角落在 (x, z)，底贴地 */
  function place(parent, name, x, z, rot = 0, y = 0, tint) {
    const inner = furn(name); inner.rotation.y = rot;
    const wrap = new THREE.Group(); wrap.add(inner); wrap.updateMatrixWorld(true);
    const bb = new THREE.Box3().setFromObject(wrap);
    inner.position.set(-bb.min.x, -bb.min.y, -bb.min.z);
    wrap.position.set(x, y, z); parent.add(wrap);
    if (tint) wrap.traverse(m => { if (m.isMesh) (Array.isArray(m.material) ? m.material : [m.material]).forEach(mm => { if (tint[mm.name]) mm.color = new THREE.Color(tint[mm.name]); }); });
    wrap.userData.size = new THREE.Vector3().subVectors(bb.max, bb.min); wrap.name = name;
    return wrap;
  }

  /* GLB（城市楼 / 小人）：同步拿到解析结果要等回调，统一包成 Promise */
  function glb(name) {
    if (!glbCache[name]) glbCache[name] = new Promise((res, rej) => new THREE.GLTFLoader().parse(b64buf(M3D.glb[name]), '', res, rej));
    return glbCache[name];
  }
  /* 小人：带动画（idle / walk / sprint / sit / die / pick-up / interact-right …） */
  async function character(name, height = .9) {
    const gl = await glb(name);
    const root = THREE.SkeletonUtils.clone(gl.scene);
    root.traverse(m => { if (m.isMesh) { m.castShadow = true; m.receiveShadow = true; m.material = m.material.clone(); m.material.roughness = .7; } });
    const bb = new THREE.Box3().setFromObject(root); const k = height / (bb.max.y - bb.min.y); root.scale.setScalar(k);
    const holder = new THREE.Group(); holder.add(root);
    const mixer = new THREE.AnimationMixer(root); const acts = {};
    gl.animations.forEach(a => acts[a.name] = mixer.clipAction(a));
    let cur = null;
    const ch = {
      obj: holder, mixer, acts,
      play(n, fade = .25, once = false) {
        const a = acts[n]; if (!a || a === cur) return a;
        a.reset(); a.setLoop(once ? THREE.LoopOnce : THREE.LoopRepeat); a.clampWhenFinished = once; a.enabled = true; a.setEffectiveWeight(1);
        if (cur) a.crossFadeFrom(cur, fade, false); a.play(); cur = a; return a;
      },
      update(dt) { mixer.update(dt); },
    };
    ch.play('idle', 0); return ch;
  }
  async function building(name) { const gl = await glb(name); const o = gl.scene.clone(true); o.traverse(m => { if (m.isMesh) { m.castShadow = m.receiveShadow = true; } }); return o; }

  /* 渲染器 + 辉光（bloom） */
  function renderer(canvas, w, h) {
    const r = new THREE.WebGLRenderer({ canvas, antialias: true, alpha: false, powerPreference: 'high-performance' });
    r.outputEncoding = THREE.sRGBEncoding; r.toneMapping = THREE.ACESFilmicToneMapping; r.toneMappingExposure = 1.05;
    r.shadowMap.enabled = true; r.shadowMap.type = THREE.PCFSoftShadowMap; r.setSize(w, h, false);
    return r;
  }
  /* 软件渲染（没有显卡加速）时不开辉光：慢，而且会出花斑 */
  function soft(r) { try { const gl = r.getContext(), ext = gl.getExtension('WEBGL_debug_renderer_info'); return /swiftshader|llvmpipe|software/i.test(ext ? gl.getParameter(ext.UNMASKED_RENDERER_WEBGL) : ''); } catch (e) { return false; } }
  function composer(r, scene, cam, w, h, strength = .7, radius = .55, threshold = .82) {
    const c = new THREE.EffectComposer(r); c.addPass(new THREE.RenderPass(scene, cam));
    const bloom = new THREE.UnrealBloomPass(new THREE.Vector2(w, h), strength, radius, threshold); if (!/nobloom/.test(location.search) && !soft(r)) c.addPass(bloom);
    /* 后期处理是在线性空间里做的，最后补一次 sRGB 转换 */
    const gamma = new THREE.ShaderPass({ uniforms: { tDiffuse: { value: null } }, vertexShader: 'varying vec2 vUv;void main(){vUv=uv;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.0);}',
      fragmentShader: 'uniform sampler2D tDiffuse;varying vec2 vUv;void main(){vec4 c=texture2D(tDiffuse,vUv);gl_FragColor=vec4(mix(pow(c.rgb,vec3(0.41666))*1.055-vec3(0.055),c.rgb*12.92,vec3(lessThanEqual(c.rgb,vec3(0.0031308)))),c.a);}' });
    c.addPass(gamma); c.bloom = bloom; return c;
  }
  /* 画布纹理：做窗外夜景、招牌、光柱等 */
  function canvasTex(w, h, draw) { const c = document.createElement('canvas'); c.width = w; c.height = h; draw(c.getContext('2d'), w, h); const t = new THREE.CanvasTexture(c); t.encoding = THREE.sRGBEncoding; t.anisotropy = 4; return t; }
  /* 发光的径向渐变贴图（光晕、灯泡、地面光斑） */
  function glowTex(color = '#ffffff') { return canvasTex(128, 128, (g, w) => { const gr = g.createRadialGradient(w / 2, w / 2, 0, w / 2, w / 2, w / 2); gr.addColorStop(0, color); gr.addColorStop(.25, color + 'aa'); gr.addColorStop(1, color + '00'); g.fillStyle = gr; g.fillRect(0, 0, w, w); }); }
  function glowSprite(color, size, opacity = 1) { const m = new THREE.SpriteMaterial({ map: glowTex(color), color: 0xffffff, transparent: true, opacity, depthWrite: false, blending: THREE.AdditiveBlending }); const s = new THREE.Sprite(m); s.scale.setScalar(size); return s; }
  return { furn, place, glb, character, building, renderer, composer, canvasTex, glowTex, glowSprite };
})();
