/* ============================================================
   科幻风：公司招牌 + 战斗背景（全部用代码现画，不用图片）
   - BRAND：公司名招牌用的字和颜色。只写公司名字，不照搬官方 logo 图形（商标）
   - SCIFI.bg(region, brand)：画一张战斗背景，返回图片地址（缓存）
   ============================================================ */
'use strict';
const BRAND = {
  openai:    { text: 'OpenAI',     sub: '总部',     col: '#ffffff', glow: '#7fd8ff', plate: '#0b0d14' },
  nvidia:    { text: 'NVIDIA',     sub: '英伟达',   col: '#76b900', glow: '#9dff3a', plate: '#050805' },
  deepseek:  { text: 'DeepSeek',   sub: '深度求索', col: '#6f8bff', glow: '#4d6bfe', plate: '#060a1e' },
  anthropic: { text: 'Anthropic',  sub: '',         col: '#f0a582', glow: '#d97757', plate: '#1a0f0a' },
  xai:       { text: 'xAI',        sub: '',         col: '#ffffff', glow: '#c8c8ff', plate: '#000000' },
  google:    { text: 'Google',     sub: 'DeepMind', col: '#8ab4f8', glow: '#4285f4', plate: '#081020' },
  alibaba:   { text: '阿里云',     sub: '通义千问', col: '#ff8a3d', glow: '#ff6a00', plate: '#1a0c02' },
  zhipu:     { text: '智谱',       sub: 'GLM',      col: '#7aa2ff', glow: '#3a6bff', plate: '#050a1c' },
  minimax:   { text: 'MiniMax',    sub: '',         col: '#ff5a7a', glow: '#ff2d55', plate: '#1a0408' },
  moonshot:  { text: '月之暗面',   sub: 'Kimi',     col: '#e8e8ff', glow: '#9a8cff', plate: '#0a0818' },
  bytedance: { text: '字节跳动',   sub: '豆包',     col: '#5ad1ff', glow: '#1e90ff', plate: '#04101c' },
  meta:      { text: 'Meta',       sub: '',         col: '#4aa3ff', glow: '#0866ff', plate: '#03081a' },
};
/* 谁是哪家公司的 */
const BRAND_OF = { altman: 'openai', gpt: 'openai', musk: 'xai', grok: 'xai', liang: 'deepseek', deepseek: 'deepseek', jensen: 'nvidia',
  claude: 'anthropic', amodei: 'anthropic', gemini: 'google', pichai: 'google', qianwen: 'alibaba', qwen: 'alibaba', wu: 'alibaba',
  glm: 'zhipu', tang: 'zhipu', minimax: 'minimax', yan: 'minimax', kimi: 'moonshot', yang: 'moonshot', doubao: 'bytedance' };
/* 区域默认的公司（野外遇敌时背景用） */
const REGION_BRAND = { hq: 'openai', launch: 'openai', datacenter: 'deepseek', exchange: 'nvidia', valley: 'anthropic' };

const SCIFI = (() => {
  /* 战斗场景：太空竞技场。每个区域换一种主色和点缀（和地图上的大楼无关） */
  const THEME = {
    plaza:      { neb: ['#2a1a6a', '#6a2a9a'], line: '#8f7bff', acc: '#ff6fd8', name: '星港 竞技场' },
    jungle:     { neb: ['#06402a', '#1a7a4a'], line: '#3dffb0', acc: '#c6ff4a', name: '生态 舱' },
    valley:     { neb: ['#4a1a10', '#9a4a1a'], line: '#ff9a5a', acc: '#ffd166', name: '轨道 关卡' },
    exchange:   { neb: ['#4a0818', '#8a1a3a'], line: '#ff3d6a', acc: '#76ff5a', name: '算力 交易舱' },
    launch:     { neb: ['#3a2a08', '#8a6a1a'], line: '#ffd166', acc: '#fff1b0', name: '发射 平台' },
    hq:         { neb: ['#08304a', '#1a6a9a'], line: '#7fd8ff', acc: '#ffffff', name: '指挥 舰桥' },
    datacenter: { neb: ['#06303a', '#0a6a7a'], line: '#5dffe8', acc: '#6f8bff', name: '冷却 核心' },
  };
  const W = 860, H = 1200, HOR = 500;           /* 画布 = 战斗视野 430×600 的 2 倍；地平线在 y=250 */
  const cache = {};
  let seed = 1; const rnd = () => (seed = seed * 16807 % 2147483647) / 2147483647;
  const FONT = 'system-ui,"PingFang SC","Noto Sans SC","WenQuanYi Zen Hei",sans-serif';

  /* 舷窗外：星空 + 星云 + 行星 + 远处空间站 */
  function space(g, T) {
    g.fillStyle = '#02030a'; g.fillRect(0, 0, W, HOR);
    for (let i = 0; i < 7; i++) { const x = rnd() * W, y = rnd() * HOR * .8, r = 160 + rnd() * 220; const gr = g.createRadialGradient(x, y, 0, x, y, r); gr.addColorStop(0, T.neb[i % 2] + 'aa'); gr.addColorStop(1, T.neb[i % 2] + '00'); g.fillStyle = gr; g.fillRect(x - r, y - r, r * 2, r * 2); }
    for (let i = 0; i < 260; i++) { g.globalAlpha = .3 + rnd() * .7; g.fillStyle = rnd() < .15 ? T.acc : '#fff'; const s = rnd() < .08 ? 2.6 : 1.2; g.fillRect(rnd() * W, rnd() * HOR, s, s); }
    g.globalAlpha = 1;
    const px = 600, py = 330, pr = 190;     /* 大行星，下半截在窗框下 */
    const pg = g.createRadialGradient(px - 70, py - 90, 20, px, py, pr); pg.addColorStop(0, T.acc); pg.addColorStop(.35, T.neb[1]); pg.addColorStop(1, '#05060c');
    g.fillStyle = pg; g.beginPath(); g.arc(px, py, pr, 0, 7); g.fill();
    g.save(); g.beginPath(); g.arc(px, py, pr, 0, 7); g.clip(); g.globalAlpha = .18; g.strokeStyle = '#fff'; g.lineWidth = 6; for (let k = -4; k < 5; k++) { g.beginPath(); g.ellipse(px, py + k * 34, pr, 14, -.15, 0, 7); g.stroke(); } g.restore(); g.globalAlpha = 1;
    g.strokeStyle = T.line + '99'; g.lineWidth = 4; g.beginPath(); g.ellipse(px, py, pr * 1.7, pr * .28, -.15, Math.PI * .9, Math.PI * 2.1); g.stroke();
    /* 远处空间站：一个环 + 辐条 */
    const sx = 170, sy = 150; g.strokeStyle = '#8890b0'; g.lineWidth = 5; g.beginPath(); g.ellipse(sx, sy, 70, 22, 0, 0, 7); g.stroke();
    g.lineWidth = 2; for (let k = 0; k < 6; k++) { const a = k / 6 * Math.PI * 2; g.beginPath(); g.moveTo(sx, sy); g.lineTo(sx + Math.cos(a) * 70, sy + Math.sin(a) * 22); g.stroke(); }
    g.fillStyle = T.acc; for (let k = 0; k < 8; k++) { const a = k / 8 * Math.PI * 2; g.fillRect(sx + Math.cos(a) * 70 - 2, sy + Math.sin(a) * 22 - 2, 4, 4); }
    /* 飞船尾迹 */
    for (let i = 0; i < 4; i++) { const y = 60 + rnd() * 300, x = rnd() * W; const gr = g.createLinearGradient(x, y, x + 160, y - 20); gr.addColorStop(0, T.line + '00'); gr.addColorStop(1, T.line); g.strokeStyle = gr; g.lineWidth = 2; g.beginPath(); g.moveTo(x, y); g.lineTo(x + 160, y - 20); g.stroke(); g.fillStyle = '#fff'; g.fillRect(x + 158, y - 22, 4, 4); }
  }
  /* 舷窗框：上方的拱形钢梁 + 竖梁，边上发光 */
  function frame(g, T) {
    g.fillStyle = '#0c0f1c';
    g.beginPath(); g.moveTo(0, 0); g.lineTo(W, 0); g.lineTo(W, 90); g.quadraticCurveTo(W / 2, -10, 0, 90); g.closePath(); g.fill();
    g.strokeStyle = T.line; g.shadowColor = T.line; g.shadowBlur = 14; g.lineWidth = 3; g.beginPath(); g.moveTo(W, 90); g.quadraticCurveTo(W / 2, -10, 0, 90); g.stroke();
    for (const x of [200, 430, 660]) { g.shadowBlur = 0; g.fillStyle = '#0c0f1c'; g.beginPath(); g.moveTo(x - 9, 40); g.lineTo(x + 9, 40); g.lineTo(x + 5, HOR); g.lineTo(x - 5, HOR); g.fill(); g.shadowBlur = 10; g.strokeStyle = T.line + '88'; g.lineWidth = 1.5; g.beginPath(); g.moveTo(x - 9, 40); g.lineTo(x - 5, HOR); g.stroke(); }
    g.shadowBlur = 0;
    /* 窗台：一条金属台 + 发光线 */
    g.fillStyle = '#101426'; g.fillRect(0, HOR - 40, W, 40); g.fillStyle = T.line; g.shadowColor = T.line; g.shadowBlur = 16; g.fillRect(0, HOR - 40, W, 3); g.shadowBlur = 0;
    for (let x = 20; x < W; x += 60) { g.fillStyle = rnd() < .5 ? T.acc : T.line; g.globalAlpha = .7; g.fillRect(x, HOR - 24, 24, 4); } g.globalAlpha = 1;
  }
  /* 两侧能量柱（左边一根，右边一根，核心发光） */
  function pylon(g, x, T) {
    g.fillStyle = '#0b0e1a'; g.beginPath(); g.moveTo(x - 34, HOR + 40); g.lineTo(x - 22, 110); g.lineTo(x + 22, 110); g.lineTo(x + 34, HOR + 40); g.fill();
    g.strokeStyle = T.line + 'aa'; g.lineWidth = 2; g.stroke();
    const gr = g.createLinearGradient(0, 140, 0, HOR); gr.addColorStop(0, T.acc); gr.addColorStop(.5, T.line); gr.addColorStop(1, T.acc);
    g.fillStyle = gr; g.shadowColor = T.line; g.shadowBlur = 30; g.fillRect(x - 6, 140, 12, HOR - 150); g.shadowBlur = 0;
    for (let y = 160; y < HOR; y += 46) { g.fillStyle = '#0b0e1a'; g.fillRect(x - 26, y, 52, 8); }
  }
  /* 全息面板：一块半透明屏，上面是假的数据 */
  function holo(g, x, y, w, h, T, region) {
    g.fillStyle = T.line + '1a'; g.strokeStyle = T.line + 'cc'; g.lineWidth = 2; g.fillRect(x, y, w, h); g.strokeRect(x, y, w, h);
    g.fillStyle = T.line; g.fillRect(x, y, w, 4);
    g.font = `800 15px ${FONT}`; g.textAlign = 'left'; g.textBaseline = 'top';
    const T1 = { exchange: ['算力 指数 ▲ 300%', 'GPU 期货 ▲ 售罄'], launch: ['发射 倒计时 T-10', '参数量 ??? B'], datacenter: ['核心 温度 99℃', '排队 人数 1,000,000'], hq: ['AGI 进度 99.9%', '* 以官方 公告 为准'], jungle: ['开源 权重 下载中', '███████░ 87%'], valley: ['蒸馏 检测 开启', '可疑 流量 ▲'], plaza: ['训练师 联赛', '在线 观众 114,514'] }[region] || ['', ''];
    g.fillStyle = '#ffffffdd'; g.fillText(T1[0], x + 10, y + 14); g.fillStyle = T.acc; g.fillText(T1[1], x + 10, y + 36);
    g.strokeStyle = T.acc; g.lineWidth = 2; g.beginPath(); for (let i = 0; i <= 10; i++) { const xx = x + 10 + i * (w - 20) / 10, yy = y + h - 18 - rnd() * (h - 80); i ? g.lineTo(xx, yy) : g.moveTo(xx, yy); } g.stroke();
  }
  /* 地面：发光六边形地板（透视） */
  let HEX = null;
  function hexTile(T) {
    const c = document.createElement('canvas'); c.width = 1200; c.height = 1200; const g = c.getContext('2d');
    g.fillStyle = '#0a0c18'; g.fillRect(0, 0, 1200, 1200); const r = 46, hw = r * Math.sqrt(3);
    for (let row = -1; row < 1200 / (r * 1.5) + 1; row++) for (let col = -1; col < 1200 / hw + 1; col++) {
      const cx = col * hw + (row % 2 ? hw / 2 : 0), cy = row * r * 1.5; g.beginPath(); for (let k = 0; k < 6; k++) { const a = Math.PI / 6 + k * Math.PI / 3; g.lineTo(cx + Math.cos(a) * r, cy + Math.sin(a) * r); } g.closePath();
      g.fillStyle = rnd() < .08 ? T.line + '55' : (rnd() < .5 ? '#11142a' : '#0d1022'); g.fill(); g.strokeStyle = T.line + 'aa'; g.lineWidth = 2.5; g.stroke(); }
    return c;
  }
  function floor(g, T) {
    const tex = hexTile(T);
    for (let y = HOR; y < H; y++) {
      const t = (y - HOR) / (H - HOR), z = 1 / (t * .97 + .03);           /* 越远 z 越大 */
      const v = ((z * 140) % 1200 + 1200) % 1200, span = Math.min(1200, 320 * z);
      g.drawImage(tex, (1200 - span) / 2, v, span, 1, 0, y, W, 1);
    }
    const fade = g.createLinearGradient(0, HOR, 0, HOR + 160); fade.addColorStop(0, '#05060cee'); fade.addColorStop(1, '#05060c00'); g.fillStyle = fade; g.fillRect(0, HOR, W, 160);
    const hg = g.createLinearGradient(0, HOR - 10, 0, HOR + 40); hg.addColorStop(0, T.line + '00'); hg.addColorStop(.4, T.line + '88'); hg.addColorStop(1, T.line + '00'); g.fillStyle = hg; g.fillRect(0, HOR - 10, W, 50);
    /* 中间一圈竞技场光环 */
    g.strokeStyle = T.line; g.shadowColor = T.line; g.shadowBlur = 20; g.lineWidth = 4; g.globalAlpha = .55; g.beginPath(); g.ellipse(W / 2, 820, 420, 150, 0, 0, 7); g.stroke(); g.lineWidth = 2; g.beginPath(); g.ellipse(W / 2, 820, 330, 110, 0, 0, 7); g.stroke(); g.globalAlpha = 1; g.shadowBlur = 0;
    /* 两侧光束 */
    const vg = g.createLinearGradient(0, 0, 160, 0); vg.addColorStop(0, '#000000cc'); vg.addColorStop(1, '#00000000'); g.fillStyle = vg; g.fillRect(0, 0, 160, H);
    const vg2 = g.createLinearGradient(W, 0, W - 160, 0); vg2.addColorStop(0, '#000000cc'); vg2.addColorStop(1, '#00000000'); g.fillStyle = vg2; g.fillRect(W - 160, 0, 160, H);
  }
  function bg(region) {
    const key = region; if (cache[key]) return cache[key];
    const T = THEME[region] || THEME.plaza;
    seed = 7 + region.length * 131;
    const c = document.createElement('canvas'); c.width = W; c.height = H; const g = c.getContext('2d');
    space(g, T); frame(g, T); pylon(g, 60, T); pylon(g, W - 60, T); holo(g, 110, 200, 210, 130, T, region); floor(g, T);
    return (cache[key] = c.toDataURL('image/jpeg', .9));
  }
  return { bg, THEME };
})();
