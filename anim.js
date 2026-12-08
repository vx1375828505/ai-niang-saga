
/* ==================== 动画立绘（桌宠动作包降级而来） ==================== */
/* 同规格降级：所有帧共用裁切框 + 共用调色板 + 脚底锚点，所以逐帧播不会抖、不会跳色 */
const ANIM = {};

function preloadAnims() {
  const metas = (window.CARDS && window.CARDS.animMeta) || {};
  Object.keys(metas).forEach(k => {
    if (ANIM[k]) return;
    const img = new Image();
    img.onload = () => { if (window.__animTick) window.__animTick(); };
    img.src = metas[k].src;
    ANIM[k] = { img, meta: metas[k], frame: 0, t: 0 };
  });
}

/* 画当前帧；返回 false 表示这个角色没有动画，调用方退回静态图 */
function drawAnimFrame(cv, key, scale, flip) {
  const a = ANIM[key];
  if (!a || !a.meta || !a.img.complete || !a.img.naturalWidth) return false;
  const m = a.meta, fw = m.frameWidth, fh = m.frameHeight;
  const f = a.frame % m.frames;
  const c = f % m.cols, r = (f / m.cols) | 0;
  cv.width = fw; cv.height = fh;
  cv.style.width  = Math.round(fw * scale) + 'px';
  cv.style.height = Math.round(fh * scale) + 'px';
  cv.style.transform = flip ? 'scaleX(-1)' : '';
  const g = cv.getContext('2d');
  g.clearRect(0, 0, fw, fh);
  g.drawImage(a.img, c * fw, r * fh, fw, fh, 0, 0, fw, fh);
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
