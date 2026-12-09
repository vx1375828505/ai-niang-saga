/* ==================== 动画立绘（桌宠动作包降级而来） ==================== */
/* 同规格降级：所有帧共用裁切框 + 共用调色板 + 脚底锚点。
   注意：绝不在此处改写 cv.style.transform，所有翻转/呼吸/位移统一由 motion.js 管理。 */
const ANIM = {};

function artAlias(key) {
  return key === 'qianwen' ? 'qwen' : key;
}

function preloadAnims() {
  const metas = (window.CARDS && window.CARDS.animMeta) || {};
  Object.keys(metas).forEach(k => {
    const ak = artAlias(k);
    if (ANIM[ak]) return;
    const img = new Image();
    img.onload = () => { if (window.__animTick) window.__animTick(); };
    img.src = metas[k].src;
    ANIM[ak] = { img, meta: metas[k], frame: 0, t: 0 };
  });
}

/* 获取当前动画帧源区域，供 sprites.js 统一按脚底锚点绘制 */
function getAnimFrame(key) {
  const a = ANIM[artAlias(key)];
  if (!a || !a.meta || !a.img.complete || !a.img.naturalWidth) return null;
  const m = a.meta, fw = m.frameWidth, fh = m.frameHeight;
  const f = a.frame % m.frames;
  const c = f % m.cols, r = (f / m.cols) | 0;
  return { img: a.img, sx: c * fw, sy: r * fh, sw: fw, sh: fh };
}

/* 兼容旧调用：画当前帧，不再覆写 transform */
function drawAnimFrame(cv, key, scale) {
  const fr = getAnimFrame(key);
  if (!fr) return false;
  cv.width = fr.sw; cv.height = fr.sh;
  cv.style.width  = Math.round(fr.sw * scale) + 'px';
  cv.style.height = Math.round(fr.sh * scale) + 'px';
  const g = cv.getContext('2d');
  g.imageSmoothingEnabled = false;
  g.clearRect(0, 0, fr.sw, fr.sh);
  g.drawImage(fr.img, fr.sx, fr.sy, fr.sw, fr.sh, 0, 0, fr.sw, fr.sh);
  return true;
}

function advanceAnims(dt) {
  let moved = false;
  Object.keys(ANIM).forEach(k => {
    const a = ANIM[k];
    if (!a || !a.meta) return;
    a.t += dt;
    const dur = 1000 / (a.meta.fps || 12);
    while (a.t >= dur) { a.t -= dur; a.frame++; moved = true; }
  });
  return moved;
}
