/* ==================== 像素招式特效层（VFX） ==================== */
/* 叠加在 #field 上的透明像素画布，按技能属性/效果播放高辨识度像素演出。
   零外部贴图依赖，所有粒子与几何效果均以整数像素绘制。 */

const VFX_LIST = [];

/* 将技能属性/效果映射到特效类型 */
function vfxKindFor(sk, srcType) {
  if (!sk) return 'code';
  if (sk.eff === 'ban' || sk.risk === 'ban') return 'ban';
  if (sk.eff === 'heal') return 'heal';
  if (sk.eff === 'distill') return 'distill';
  if (sk.eff === 'market') return 'market';
  if (srcType === '流量') return 'flow';
  if (srcType === '代码') return 'code';
  if (srcType === '长文') return 'doc';
  if (srcType === '多模态') return 'multi';
  return 'code';
}

/* 触发一段像素招式特效；isPlayer 表示是否由我方发出 */
function playVfx(kind, isPlayer) {
  const durMap = {
    flow: 480, code: 420, doc: 460, multi: 500,
    ban: 520, heal: 520, distill: 560, market: 600,
  };
  VFX_LIST.push({
    kind: kind || 'code',
    isPlayer: !!isPlayer,
    t: 0,
    dur: durMap[kind] || 440,
    seed: Math.floor(Math.random() * 1000),
  });
}

function stepVfx(dt) {
  for (let i = VFX_LIST.length - 1; i >= 0; i--) {
    VFX_LIST[i].t += dt;
    if (VFX_LIST[i].t >= VFX_LIST[i].dur) VFX_LIST.splice(i, 1);
  }
}

function drawVfx(cv) {
  if (!cv) return;
  const W = 240, H = 160;
  if (cv.width !== W || cv.height !== H) { cv.width = W; cv.height = H; }
  const g = cv.getContext('2d');
  g.imageSmoothingEnabled = false;
  g.clearRect(0, 0, W, H);
  if (!VFX_LIST.length) return;

  VFX_LIST.forEach(fx => {
    const p = Math.min(1, fx.t / fx.dur);
    /* 起点与终点坐标（像素空间：我方在左下，敌方在右上） */
    const ax = 66, ay = 114, ex = 178, ey = 58;
    const sx = fx.isPlayer ? ax : ex, sy = fx.isPlayer ? ay : ey;
    const tx = fx.isPlayer ? ex : ax, ty = fx.isPlayer ? ey : ay;

    if (fx.kind === 'flow') {
      /* 流量系：彩色弹幕条 + 点赞星粒扫过 */
      const cols = ['#ff5a8a', '#ffd24a', '#5ae0ff', '#ff8c3a'];
      for (let i = 0; i < 7; i++) {
        const lp = Math.max(0, Math.min(1, p * 1.4 - i * 0.08));
        const x = Math.round(sx + (tx - sx) * lp);
        const y = Math.round(sy + (ty - sy) * lp + (i - 3) * 8);
        g.fillStyle = cols[i % cols.length];
        g.fillRect(x - 8, y, 16, 3);
        g.fillStyle = '#ffffff';
        g.fillRect(x + (fx.isPlayer ? 5 : -8), y, 3, 2);
      }
      return;
    }

    if (fx.kind === 'code') {
      /* 代码系：青绿代码雨 + 斜向像素斩击 */
      g.fillStyle = '#42f5b3';
      for (let i = 0; i < 10; i++) {
        const ang = (i * 0.62 + fx.seed) % 6.28;
        const dist = 6 + p * 26;
        const x = Math.round(tx + Math.cos(ang) * dist);
        const y = Math.round(ty + Math.sin(ang) * dist * 0.7);
        g.fillRect(x, y, 3, 2);
      }
      const slashLen = Math.round(36 * Math.sin(p * Math.PI));
      g.fillStyle = '#b6ffea';
      for (let k = -slashLen; k <= slashLen; k += 2) {
        g.fillRect(tx + k, ty - k, 3, 3);
      }
      g.fillStyle = '#ffffff';
      for (let k = -slashLen + 4; k <= slashLen - 4; k += 3) {
        g.fillRect(tx + k, ty - k, 2, 2);
      }
      return;
    }

    if (fx.kind === 'doc') {
      /* 长文系：金色光束 + 飞散书页像素 */
      const bx = Math.round(sx + (tx - sx) * Math.min(1, p * 1.35));
      const by = Math.round(sy + (ty - sy) * Math.min(1, p * 1.35));
      g.strokeStyle = '#ffd24a';
      g.lineWidth = Math.max(2, Math.round(8 * (1 - p * 0.5)));
      g.beginPath(); g.moveTo(sx, sy); g.lineTo(bx, by); g.stroke();
      g.strokeStyle = '#fff9d6';
      g.lineWidth = 2;
      g.beginPath(); g.moveTo(sx, sy); g.lineTo(bx, by); g.stroke();
      for (let i = 0; i < 6; i++) {
        const px = Math.round(tx + Math.cos(i * 1.1 + p * 6) * (10 + p * 18));
        const py = Math.round(ty + Math.sin(i * 1.1 + p * 6) * (8 + p * 14));
        g.fillStyle = '#fff4c2';
        g.fillRect(px, py, 4, 5);
        g.fillStyle = '#c89428';
        g.fillRect(px + 1, py + 2, 2, 1);
      }
      return;
    }

    if (fx.kind === 'multi') {
      /* 多模态系：紫粉棱镜扩散环 */
      const r1 = Math.round(6 + p * 34);
      const r2 = Math.round(2 + p * 22);
      g.strokeStyle = '#d066ff';
      g.lineWidth = 3;
      g.strokeRect(tx - r1, ty - Math.round(r1 * 0.7), r1 * 2, Math.round(r1 * 1.4));
      g.strokeStyle = '#66e3ff';
      g.lineWidth = 2;
      g.strokeRect(tx - r2, ty - Math.round(r2 * 0.7), r2 * 2, Math.round(r2 * 1.4));
      return;
    }

    if (fx.kind === 'ban') {
      /* 封禁系：巨大红色像素叉从天砸下 */
      const drop = Math.round((1 - Math.min(1, p * 2.2)) * -28);
      const sz = 18;
      g.fillStyle = '#d8322a';
      for (let k = -sz; k <= sz; k += 2) {
        g.fillRect(tx + k - 2, ty + k + drop - 2, 5, 5);
        g.fillRect(tx + k - 2, ty - k + drop - 2, 5, 5);
      }
      g.fillStyle = '#ffffff';
      for (let k = -sz + 4; k <= sz - 4; k += 3) {
        g.fillRect(tx + k, ty + k + drop, 2, 2);
        g.fillRect(tx + k, ty - k + drop, 2, 2);
      }
      return;
    }

    if (fx.kind === 'heal') {
      /* 回复系：绿色像素十字上升 */
      const hx = sx, hy = sy;
      for (let i = 0; i < 6; i++) {
        const px = Math.round(hx + (i - 2.5) * 9);
        const py = Math.round(hy + 12 - p * 34 - (i % 2) * 8);
        g.fillStyle = '#4ce072';
        g.fillRect(px - 2, py, 5, 1);
        g.fillRect(px, py - 2, 1, 5);
      }
      return;
    }

    if (fx.kind === 'distill') {
      /* 蒸馏系：青金数据流从对手吸入己方 */
      for (let i = 0; i < 9; i++) {
        const lp = (p * 1.5 + i * 0.11) % 1;
        const x = Math.round(tx + (sx - tx) * lp);
        const y = Math.round(ty + (sy - ty) * lp + Math.sin(lp * Math.PI * 2 + i) * 10);
        g.fillStyle = i % 2 === 0 ? '#5af0ff' : '#ffd24a';
        g.fillRect(x - 2, y - 2, 4, 4);
      }
      return;
    }

    if (fx.kind === 'market') {
      /* 股市大事件：冲天绿红 K 线柱 */
      for (let i = 0; i < 8; i++) {
        const bx = 24 + i * 26;
        const bh = Math.round((16 + (i * 9) % 34) * Math.sin(p * Math.PI));
        g.fillStyle = i % 3 === 0 ? '#ff4a4a' : '#28e06c';
        g.fillRect(bx, H - 14 - bh, 10, bh);
        g.fillRect(bx + 4, H - 20 - bh, 2, bh + 8);
      }
    }
  });
}
