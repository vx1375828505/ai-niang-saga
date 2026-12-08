/* ==================== 单张立绘的动作设计（无姿势素材的角色） ==================== */
/* 豆包只有一张 3D 渲染缩下来的静态图，没有姿势素材。
   两个办法，都在这里：
    ① 分体变形：把图按脖子切成【头】【身】两段，分别位移/缩放/错切——
       一张图就能演出点头、仰头、侧倒、缩脑袋这些"姿势"
    ② 大号符号：头顶转圈星星、“封”字章、胜利星（脸上不放 1px 小点，那是脏点不是演出） */

const FX_ANCHOR = {
  /* 实测：眉/眼深色像素中心 (0.39,0.24)/(0.63,0.24)；头发顶边 y≈0.094 */
  doubao: { cut: 0.42, headTop: [0.50, 0.12], bodyCenter: [0.50, 0.58] },
  _default: { cut: 0.42, headTop: [0.50, 0.12], bodyCenter: [0.50, 0.58] },
};
function fxAnchor(key) { return FX_ANCHOR[key] || FX_ANCHOR._default; }

/* 每个状态给头和身各自的偏移/缩放/错切 */
function poseSpec(state, t) {
  const s = Math.sin(t / 520), c = Math.cos(t / 520);
  switch (state) {
    case 'charge': return { head: [0, 2, 1.02, 1.02], body: [0, 1, 1.03, 0.97] };
    case 'attack': return { head: [4, -1, 1.02, 1], body: [3, 0, 1.01, 1] };
    case 'hit':    return { head: [-4, 2, 1, 0.98], body: [-3, 1, 0.99, 1] };
    case 'dizzy':  return { head: [Math.round(s * 5), 1, 1, 1], body: [Math.round(s * 2), 1, 1, 1] };
    case 'ban':    return { head: [0, 5, 0.97, 0.97], body: [0, 3, 0.98, 0.98] };
    case 'win':    return { head: [0, -3, 1.03, 1.03], body: [0, -2, 1.02, 1.02] };
    default:       return { head: [0, Math.round(c * 1), 1, 1], body: [0, 0, 1, 1] };
  }
}

/* 分体绘制：把立绘按 cut 线切成头和身，分别套变换 */
function drawSplitPose(g, img, fw, fh, key, state, t) {
  const a = fxAnchor(key);
  const cut = Math.round(fh * a.cut);
  const sp = poseSpec(state, t);

  const part = (y0, y1, tr) => {
    const [dx, dy, sx, sy] = tr;
    const h = y1 - y0;
    if (h <= 0) return;
    g.save();
    /* 以该段中心为锚点缩放 */
    const cx = fw / 2, cy = y0 + h / 2;
    g.translate(cx + dx, cy + dy);
    g.scale(sx, sy);
    g.translate(-cx, -cy);
    g.drawImage(img, 0, y0, fw, h, 0, y0, fw, h);
    g.restore();
  };

  const OV = 6;                 /* 重叠像素：位移后不露底 */
  part(0, Math.min(fh, cut + OV), sp.head);
  part(Math.max(0, cut - OV), fh, sp.body);
}

/* 绕头转的三颗星（眩晕/封禁） */
function drawOrbitStars(g, a, fw, fh, t, color) {
  const cx = fw * a.headTop[0], cy = fh * a.headTop[1];
  const rx = fw * 0.23, ry = fh * 0.05;
  for (let k = 0; k < 3; k++) {
    const ang = t / 380 + k * 2.094;
    const x = Math.round(cx + Math.cos(ang) * rx);
    const y = Math.round(cy + Math.sin(ang) * ry);
    g.fillStyle = color || '#ffd24a';
    g.fillRect(x - 2, y, 5, 1);
    g.fillRect(x, y - 2, 1, 5);
    g.fillStyle = '#ffffff';
    g.fillRect(x, y, 1, 1);
  }
}

/* 封禁章：头顶一个红方块，里面三道白杠（不依赖字形） */
function drawBanMark(g, a, fw, fh) {
  const s = Math.max(9, Math.round(fw * 0.13));
  const x = Math.round(fw * (a.headTop[0] + 0.13));
  const y = Math.round(fh * (a.headTop[1] - 0.02));
  g.fillStyle = '#d8322a';
  g.fillRect(x, y, s, s);
  g.fillStyle = '#ffffff';
  g.fillRect(x + 2, y + 2, s - 4, 1);
  g.fillRect(x + 2, y + (s >> 1), s - 4, 1);
  g.fillRect(x + 2, y + s - 3, s - 4, 1);
}

/* 胜利：头顶闪烁四芒星 */
function drawWinStar(g, a, fw, fh, t) {
  const cx = Math.round(fw * a.headTop[0]);
  const cy = Math.round(fh * (a.headTop[1] - 0.055));
  const r = Math.max(5, Math.round(fw * 0.08));
  const on = Math.floor(t / 180) % 2 === 0;
  g.fillStyle = on ? '#fff6c0' : '#ffd24a';
  g.fillRect(cx - r, cy, r * 2 + 1, 1);
  g.fillRect(cx, cy - r, 1, r * 2 + 1);
}

/* 统一入口：在画布上画完分体姿势后叠符号 */
function drawStateFx(g, key, fw, fh, state, t, dir) {
  const a = fxAnchor(key);
  if (state === 'dizzy') { drawOrbitStars(g, a, fw, fh, t, '#ffd24a'); return; }
  if (state === 'ban')   { drawOrbitStars(g, a, fw, fh, t, '#ff6a5a'); drawBanMark(g, a, fw, fh); return; }
  /* win 交给 motion.js 的连跳，不叠星章（叠了会压在脸上） */
}