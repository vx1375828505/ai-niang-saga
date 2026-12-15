/* ==================== 动作层（宝可梦味道的来源） ==================== */
/* 全部用变换驱动，不依赖逐帧素材：没有动画包的角色一样能突进、挨打、倒下。
   每个单位维护一个 transform 状态，补间队列按 ease 插值，渲染时写进 CSS transform。 */

const EASE = {
  linear: t => t,
  outQuad: t => 1 - (1 - t) * (1 - t),
  inQuad: t => t * t,
  outBack: t => { const c = 1.7; return 1 + (c + 1) * Math.pow(t - 1, 3) + c * Math.pow(t - 1, 2); },
  outElastic: t => t === 0 ? 0 : t === 1 ? 1 : Math.pow(2, -10 * t) * Math.sin((t * 10 - 0.75) * (2 * Math.PI) / 0.75) + 1,
};

function mkMotion(flip) {
  return {
    flip: !!flip,
    x: 0, y: 0, sx: 1, sy: 1, rot: 0, alpha: 1, tint: 0,
    tweens: [],
    idle: true,          // 是否叠加待机呼吸
    bobPhase: Math.random() * Math.PI * 2,
    bobY: 0, bobSX: 1, bobSY: 1,
  };
}

/* 入队一个补间：tween(m, props, dur, ease, onDone) */
function tween(m, props, dur, ease, onDone) {
  const from = {};
  Object.keys(props).forEach(k => { from[k] = m[k]; });
  m.tweens.push({ from, to: props, t: 0, dur, ease: EASE[ease || 'outQuad'], onDone });
}

/* 每帧推进；dt 毫秒 */
function stepMotion(m, dt, now) {
  for (let i = m.tweens.length - 1; i >= 0; i--) {
    const tw = m.tweens[i];
    tw.t += dt;
    const p = Math.min(1, tw.t / tw.dur), e = tw.ease(p);
    Object.keys(tw.to).forEach(k => { m[k] = tw.from[k] + (tw.to[k] - tw.from[k]) * e; });
    if (p >= 1) { m.tweens.splice(i, 1); if (tw.onDone) tw.onDone(); }
  }
  /* 保险：没有补间时把闪白收回 0，任何异常都不会卡成白块 */
  if (!m.tweens.length && m.tint > 0) {
    m.tint = Math.max(0, m.tint - dt / 220);
  }
  if (m.idle && !m.tweens.length) {
    const s = Math.sin(now / 480 + m.bobPhase);
    m.bobY = Math.round(s * 2);
    m.bobSY = 1 + s * 0.018;
    m.bobSX = 1 - s * 0.012;
  } else {
    m.bobY = 0; m.bobSX = 1; m.bobSY = 1;
  }
}

function applyMotion(el, m) {
  if (!el || !m) return;
  const fx = m.flip ? -1 : 1;
  el.style.transformOrigin = '50% 100%';
  el.style.transform =
    `translate(${Math.round(m.x)}px, ${Math.round(m.y + (m.bobY || 0))}px) ` +
    `rotate(${m.rot.toFixed(2)}deg) ` +
    `scale(${(m.sx * (m.bobSX || 1) * fx).toFixed(3)}, ${(m.sy * (m.bobSY || 1)).toFixed(3)})`;
  el.style.opacity = m.alpha.toFixed(2);
  el.style.filter = m.tint > 0 ? `brightness(${1 + m.tint * 1.6}) saturate(${1 - m.tint * 0.6})` : '';
}

/* ---------- 招式：都是"动作"，不是"图片" ---------- */
const ACT = {
  /* 入场：从屏幕外砸下来 */
  enter(m, dir) {
    m.alpha = 0; m.x = (dir === 'left' ? -260 : 260); m.y = -40; m.rot = dir === 'left' ? -8 : 8;
    tween(m, { alpha: 1 }, 120, 'linear');
    tween(m, { x: 0, y: 0, rot: 0 }, 380, 'outBack');
  },
  /* 切姿势时的轻微果冻弹性，消除硬切僵硬感 */
  posePop(m) {
    if (!m || m.tweens.length) return;
    tween(m, { sx: 1.08, sy: 0.93 }, 70, 'outQuad',
      () => tween(m, { sx: 1, sy: 1 }, 140, 'outBack'));
  },
  /* 突进：向对手冲一下再回位 */
  lunge(m, dir) {
    tween(m, { x: dir * 34, y: -10, rot: dir * -6 }, 130, 'inQuad',
      () => tween(m, { x: 0, y: 0, rot: 0 }, 260, 'outBack'));
  },
  /* 受击：后退＋闪白＋抽搐 */
  hurt(m, dir) {
    m.tint = 1;
    tween(m, { x: dir * 22, y: 6 }, 90, 'outQuad', () => {
      tween(m, { x: 0, y: 0 }, 300, 'outElastic');
      tween(m, { tint: 0 }, 220, 'linear');
    });
  },
  /* 放技能时的蓄力鼓胀 */
  charge(m) {
    tween(m, { sx: 1.14, sy: 0.9 }, 110, 'outQuad',
      () => tween(m, { sx: 1, sy: 1 }, 240, 'outElastic'));
  },
  /* 倒下：转圈歪倒＋下沉＋淡出 */
  faint(m, dir) {
    m.idle = false;
    tween(m, { rot: dir * 78, y: 26, alpha: 0.15, sx: 1, sy: 1 }, 620, 'outQuad');
  },
  /* 复活/换人上场 */
  revive(m) {
    m.idle = true;
    m.rot = 0; m.alpha = 0; m.y = 18; m.sx = 0.8; m.sy = 0.8;
    tween(m, { alpha: 1 }, 160, 'linear');
    tween(m, { y: 0, sx: 1, sy: 1 }, 420, 'outBack');
  },
  /* 胜利：连续弹跳 */
  victory(m) {
    const jump = () => {
      tween(m, { y: -26, sy: 1.06, sx: 0.95 }, 190, 'outQuad',
        () => tween(m, { y: 0, sy: 1, sx: 1 }, 150, 'inQuad'));
    };
    jump(); setTimeout(jump, 400); setTimeout(jump, 800);
  },
  /* 被封禁：猛地一沉＋变暗 */
  banned(m) {
    tween(m, { sy: 0.86, sx: 1.08, y: 8 }, 140, 'outQuad',
      () => tween(m, { sy: 1, sx: 1, y: 0 }, 320, 'outElastic'));
  },
};

/* ---------- 伤害飘字 ---------- */
function popNumber(field, text, x, y, cls) {
  const el = document.createElement('div');
  el.className = 'popnum ' + (cls || '');
  el.textContent = text;
  el.style.left = x + 'px'; el.style.top = y + 'px';
  field.appendChild(el);
  setTimeout(() => el.remove(), 900);
}
