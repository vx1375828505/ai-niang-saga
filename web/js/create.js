/* ============================================================
   新建角色（新版）：深色背景 + 发光底座 + 3D 人物慢慢转，选造型、起名字
   造型 = Kenney Blocky Characters（CC0）里挑的 8 个；名字最多 8 个字
   旧的像素版 showCreate（player.js）留给没有 3D 的情况
   ============================================================ */
'use strict';
const CREATE = (() => {
  const $ = id => document.getElementById(id);
  function open(done) {
    const el = $('homeScene'); el.style.display = '';
    let idx = Math.max(0, PMODELS.findIndex(m => m[1] === playerModel()));
    el.innerHTML = `<div class="uiApp cApp">
      <canvas id="cCv"></canvas>
      <div class="cHead"><small>NEW TRAINER</small><b>新建角色</b><span>你 就是 这一届 的 训练师</span></div>
      <div class="cPick"><button class="cArr" data-d="-1">‹</button><div class="cName"><small>造型</small><b id="cLook"></b><i id="cDots"></i></div><button class="cArr" data-d="1">›</button></div>
      <div class="cForm">
        <label>训练师 名字</label>
        <input id="cNameIn" maxlength="8" placeholder="点这里 输入名字（最多 8 个字）" value="${(PLAYER.name || '').replace(/"/g, '')}">
        <div id="cMsg">先 给 自己 起 个 名字。</div>
        <button class="uiBtn gold" id="cOk">确定，出发</button>
      </div></div>`;
    const app = el.querySelector('.cApp'); const fit = () => app.style.transform = `scale(${Math.min(innerWidth / 390, innerHeight / 844)})`; fit(); addEventListener('resize', fit);
    /* 3D：底座 + 人物 */
    const s = Math.min(innerWidth / 390, innerHeight / 844), dpr = Math.min(2, (devicePixelRatio || 1) * s);
    const cv = $('cCv'); const R = G3D.renderer(cv, 390 * dpr, 844 * dpr); cv.style.width = '390px'; cv.style.height = '844px';
    const scene = new THREE.Scene(); scene.background = new THREE.Color('#070814');
    const cam = new THREE.PerspectiveCamera(30, 390 / 844, .1, 50); cam.position.set(0, 1.5, 8); cam.lookAt(0, .5, 0);
    const comp = G3D.composer(R, scene, cam, 390 * dpr / 2, 844 * dpr / 2, .9, .5, .6);
    scene.add(new THREE.HemisphereLight('#6a7ad0', '#140f20', .7));
    const key = new THREE.DirectionalLight('#ffffff', 1.1); key.position.set(2, 4, 3); key.castShadow = true; key.shadow.mapSize.set(1024, 1024); scene.add(key);
    const rim = new THREE.PointLight('#8f6bff', 3, 6, 2); rim.position.set(-1.5, 1.6, -1.5); scene.add(rim);
    const rim2 = new THREE.PointLight('#3dd6ff', 2, 6, 2); rim2.position.set(1.6, .6, -1.2); scene.add(rim2);
    const ped = new THREE.Mesh(new THREE.CylinderGeometry(.6, .66, .14, 48), new THREE.MeshStandardMaterial({ color: '#1a1d30', metalness: .6, roughness: .35 })); ped.position.y = -.07; ped.receiveShadow = true; scene.add(ped);
    const ringM = new THREE.MeshBasicMaterial({ color: '#8fb0ff', toneMapped: false });
    const ring = new THREE.Mesh(new THREE.TorusGeometry(.63, .01, 8, 96), ringM); ring.rotation.x = Math.PI / 2; ring.position.y = .005; scene.add(ring);
    const ring2 = new THREE.Mesh(new THREE.RingGeometry(.78, .795, 96), new THREE.MeshBasicMaterial({ color: '#ffd88a', toneMapped: false, transparent: true, opacity: .7 })); ring2.rotation.x = -Math.PI / 2; ring2.position.y = -.14; scene.add(ring2);
    const beam = new THREE.Mesh(new THREE.CylinderGeometry(.56, .62, 3, 48, 1, true), new THREE.MeshBasicMaterial({ map: G3D.canvasTex(16, 128, (g, w, h) => { const gr = g.createLinearGradient(0, 0, 0, h); gr.addColorStop(0, 'rgba(143,176,255,0)'); gr.addColorStop(1, 'rgba(143,176,255,.14)'); g.fillStyle = gr; g.fillRect(0, 0, w, h); }), transparent: true, blending: THREE.AdditiveBlending, depthWrite: false, side: THREE.DoubleSide })); beam.position.y = 1.5; scene.add(beam);
    const n = 160, pos = new Float32Array(n * 3); for (let i = 0; i < n; i++) { const a = Math.random() * 7, r = 1 + Math.random() * 3; pos[i * 3] = Math.cos(a) * r; pos[i * 3 + 1] = Math.random() * 3.5; pos[i * 3 + 2] = Math.sin(a) * r - 1; }
    const pg = new THREE.BufferGeometry(); pg.setAttribute('position', new THREE.BufferAttribute(pos, 3));
    const pts = new THREE.Points(pg, new THREE.PointsMaterial({ size: .035, color: '#9fb4ff', transparent: true, opacity: .8, blending: THREE.AdditiveBlending, depthWrite: false })); scene.add(pts);
    let ch = null, alive = true, spin = 0; const clock = new THREE.Clock();
    async function load() {
      const m = PMODELS[idx]; $('cLook').textContent = m[0]; $('cDots').innerHTML = PMODELS.map((_, i) => `<em class="${i === idx ? 'on' : ''}"></em>`).join('');
      const c = await G3D.character(m[1], 1.1); if (ch) scene.remove(ch.obj); ch = c; scene.add(ch.obj); ch.play('emote-yes', 0, true); setTimeout(() => ch === c && c.play('idle', .4), 1000);
    }
    el.querySelectorAll('.cArr').forEach(b => b.onclick = () => { idx = (idx + (+b.dataset.d) + PMODELS.length) % PMODELS.length; load(); });
    (function loop() { if (!alive) return; const dt = Math.min(.05, clock.getDelta()); spin += dt * .5; if (ch) { ch.obj.rotation.y = Math.sin(spin) * .7; ch.update(dt); } ring.rotation.z += dt * .4; pts.rotation.y += dt * .05; comp.render(); requestAnimationFrame(loop); })();
    load();
    const inp = $('cNameIn');
    inp.oninput = () => { const t = inp.value.trim(); $('cMsg').textContent = t ? `${t}，好名字！挑好 造型，点「确定」出发。` : '先 给 自己 起 个 名字。'; };
    $('cOk').onclick = () => {
      const t = inp.value.trim().slice(0, 8);
      if (!t) { $('cMsg').textContent = '名字 还 空着 呢。'; inp.focus(); return; }
      PLAYER.name = t; PLAYER.model = PMODELS[idx][1]; savePlayer(); rebuildPlayer();
      alive = false; removeEventListener('resize', fit); R.dispose(); el.innerHTML = ''; el.style.display = 'none';
      done && done();
    };
  }
  return { open };
})();
