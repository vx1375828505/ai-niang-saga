/* ==================== 角色配件动画（把降级丢掉的特征重新编码成像素母题） ==================== */
/* 思路：口水、围巾飘动这类细节，原图缩到像素就没了；
   与其硬堆分辨率，不如把它们做成"引擎画的活元件"——更省体积，也更好笑。 */

const ACCESSORY = {
  /* anchor 是相对立绘的比例坐标；len/drop 单位是像素 */
  doubao: {
    kind: 'drool',
    anchor: [0.53, 0.325],       // 实测：脸部肤色 y 0.15-0.35，嘴≈0.32，x 中心 0.53
    thread: '#c8ecff',
    drop:   '#9fdcff',
    maxLen: 10,
    period: 2600,                // 一次滴落的周期 ms
  },
  claude: {
    kind: 'sparkle',             // 太阳花发饰偶尔闪一下
    anchor: [0.80, 0.10],
    color:  '#fff2c8',
    period: 3200,
  },
  glm: {
    kind: 'swing',               // Z 字眼罩上的铃铛轻摆
    anchor: [0.72, 0.22],
    color:  '#c8d0dc',
    period: 1800,
  },
};

/* 在已画好立绘的画布上追加配件。t 是毫秒时间轴 */
function drawAccessory(g, key, dx, dy, dw, dh, t) {
  if (typeof t === 'undefined') { t = dw; dh = dy; dw = dx; dx = 0; dy = 0; }
  const a = ACCESSORY[key];
  if (!a) return;
  const fw = dw, fh = dh;
  const ax = Math.round(dx + fw * a.anchor[0]), ay = Math.round(dy + fh * a.anchor[1]);

  if (a.kind === 'drool') {
    const ph = (t % a.period) / a.period;            // 0..1
    const len = Math.max(1, Math.round(a.maxLen * Math.min(1, ph * 1.6)));
    g.fillStyle = a.thread;
    for (let i = 0; i < len; i++) g.fillRect(ax, ay + i, 1, 1);
    /* 滴下来的那颗：到周期后段脱离，往下掉并淡出 */
    if (ph > 0.62) {
      const p = (ph - 0.62) / 0.38;
      const dy = Math.round(ay + len + p * (fh * 0.42));
      if (p < 0.92) {
        g.fillStyle = a.drop;
        g.fillRect(ax, dy, 1, 2);
        if (p < 0.5) g.fillRect(ax, dy - 2, 1, 1);
      }
      /* 收线：下一轮重新攒 */
      if (ph > 0.9) {
        /* 收线：只擦掉中段，嘴角始终留 2 格，不然看着像"没口水" */
        g.clearRect(ax, ay + 2, 1, Math.max(0, len - 2));
      }
    }
    return;
  }

  if (a.kind === 'sparkle') {
    const ph = (t % a.period) / a.period;
    if (ph < 0.12) {
      const on = Math.floor(ph * 40) % 2 === 0;
      g.fillStyle = on ? a.color : '#ffffff';
      g.fillRect(ax - 1, ay, 3, 1); g.fillRect(ax, ay - 1, 1, 3);
    }
    return;
  }

  if (a.kind === 'swing') {
    const off = Math.round(Math.sin(t / a.period * Math.PI * 2) * 1.5);
    g.fillStyle = a.color;
    g.fillRect(ax + off, ay, 1, 1);
    g.fillRect(ax - off, ay + 2, 1, 1);
  }
}
