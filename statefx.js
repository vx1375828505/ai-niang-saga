/* ==================== 状态演出与分体动作层 ==================== */
/* ① 无姿势素材的角色（如豆包）：分体变形（按脖子切成头/身两段）
   ② 全部角色通用的头顶状态符号：眩晕/混乱转圈星、封禁红章、过载火花 */

const FX_ANCHOR = {
  /* 实测：眉/眼深色像素中心 (0.39,0.24)/(0.63,0.24)；头发顶边 y≈0.094 */
  doubao: { cut: 0.42, headTop: [0.50, 0.12], bodyCenter: [0.50, 0.58] },
  _default: { cut: 0.42, headTop: [0.50, 0.11], bodyCenter: [0.50, 0.58] },
};
function fxAnchor(key) { return FX_ANCHOR[key] || FX_ANCHOR._default; }

/* 每个状态给头和身各自的偏移/缩放 */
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

/* 分体绘制：把立绘按 cut 线切成头和身，按目标矩形 (dx,dy,dw,dh) 绘制 */
function drawSplitPose(g, img, dx, dy, dw, dh, key, state, t) {
  const a = fxAnchor(key);
  const sw = img.naturalWidth, sh = img.naturalHeight;
  const sCut = Math.round(sh * a.cut);
  const dCut = Math.round(dh * a.cut);
  const sp = poseSpec(state, t);

  const part = (sy0, sy1, dy0, dy1, tr) => {
    const [ox, oy, sx, sy] = tr;
    const shPart = sy1 - sy0, dhPart = dy1 - dy0;
    if (shPart <= 0 || dhPart <= 0) return;
    g.save();
    const cx = dx + dw / 2, cy = dy + dy0 + dhPart / 2;
    g.translate(cx + ox, cy + oy);
    g.scale(sx, sy);
    g.translate(-cx, -cy);
    g.drawImage(img, 0, sy0, sw, shPart, dx, dy + dy0, dw, dhPart);
    g.restore();
  };

  const sOV = Math.round(sh * 0.05);
  const dOV = Math.round(dh * 0.05);
  part(0, Math.min(sh, sCut + sOV), 0, Math.min(dh, dCut + dOV), sp.head);
  part(Math.max(0, sCut - sOV), sh, Math.max(0, dCut - dOV), dh, sp.body);
}

/* 绕头转的三颗星（眩晕/混乱/封禁） */
function drawOrbitStars(g, a, dx, dy, dw, dh, t, color) {
  const cx = dx + dw * a.headTop[0], cy = Math.max(8, dy + dh * a.headTop[1]);
  const rx = dw * 0.24, ry = Math.max(4, dh * 0.05);
  for (let k = 0; k < 3; k++) {
    const ang = t / 340 + k * 2.094;
    const x = Math.round(cx + Math.cos(ang) * rx);
    const y = Math.round(cy + Math.sin(ang) * ry);
    g.fillStyle = color || '#ffd24a';
    g.fillRect(x - 2, y, 5, 1);
    g.fillRect(x, y - 2, 1, 5);
    g.fillStyle = '#ffffff';
    g.fillRect(x, y, 1, 1);
  }
}

/* 封禁章：头顶红方块 + 白色三横杠 */
function drawBanMark(g, a, dx, dy, dw, dh) {
  const s = Math.max(11, Math.round(dw * 0.14));
  const x = Math.round(dx + dw * (a.headTop[0] + 0.14));
  const y = Math.max(4, Math.round(dy + dh * (a.headTop[1] - 0.03)));
  g.fillStyle = '#d8322a';
  g.fillRect(x, y, s, s);
  g.fillStyle = '#ffffff';
  g.fillRect(x + 2, y + 2, s - 4, 1);
  g.fillRect(x + 2, y + (s >> 1), s - 4, 1);
  g.fillRect(x + 2, y + s - 3, s - 4, 1);
}

/* 过载火花：机房过热冒像素火星 */
function drawOverheatSparks(g, dx, dy, dw, dh, t) {
  for (let i = 0; i < 4; i++) {
    const ph = ((t / 650) + i * 0.27) % 1;
    const sx = Math.round(dx + dw * (0.22 + (i * 0.19) % 0.6) + Math.sin(t / 180 + i) * 3);
    const sy = Math.round(dy + dh * (0.35 - ph * 0.32));
    g.fillStyle = ph < 0.5 ? '#ff9b26' : '#ff4433';
    g.fillRect(sx, sy, 2, 2);
    if (ph < 0.35) {
      g.fillStyle = '#fff2a6';
      g.fillRect(sx, sy, 1, 1);
    }
  }
}

/* 统一入口：全角色通用的状态符号叠加（兼容 pose 状态 + 持续战斗异常 status） */
function drawStateFx(g, key, dx, dy, dw, dh, state, t, dir, status) {
  const a = fxAnchor(key);
  const effective = (status === 'ban' || state === 'ban') ? 'ban'
    : (status === 'conf' || state === 'dizzy') ? 'dizzy'
    : (status === 'over') ? 'over'
    : state;

  if (effective === 'dizzy') { drawOrbitStars(g, a, dx, dy, dw, dh, t, '#ffd24a'); return; }
  if (effective === 'ban')   { drawOrbitStars(g, a, dx, dy, dw, dh, t, '#ff6a5a'); drawBanMark(g, a, dx, dy, dw, dh); return; }
  if (effective === 'over')  { drawOverheatSparks(g, dx, dy, dw, dh, t); return; }
}