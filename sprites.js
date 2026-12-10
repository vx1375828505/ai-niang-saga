/* ==================== 像素立绘 v3 ==================== */
const GW = 20, GH = 20;
const INK='#241a2a', SKIN='#ffdcc2', SKIN_SH='#eaa98a';
const EYE='#232030', BLUSH='#f6a0a8', MOUTH='#c05a6a', GLINT='#9fe8ff';

const LOOK = {
  doubao:   { hair:'#f26b2a', hi:'#ffb06a', dk:'#b8481a',
              cloth:'#f7e3c2', clothHi:'#ffffff', clothDk:'#a05e28',
              acc:'#d8322a', style:'long', deco:'scarf' },   // 红针织围巾＝豆包官方图标标志物
  qianwen:  { hair:'#6e63c8', hi:'#a49cf0', dk:'#3e3680',
              cloth:'#2b2450', clothHi:'#e8d27a', clothDk:'#171230',
              acc:'#ffd24a', style:'long', deco:'fan' },
  gemini:   { hair:'#9aa0b0', hi:'#d8dce6', dk:'#6a7080',      // 萌百 canon：灰发
              cloth:'#eaf2fb', clothHi:'#bcd8f2', clothDk:'#5a7a9a',
              acc:'#3fa8d8', style:'mecha', deco:'solar' },    // 太阳能板披风＋机械翼
  claude:   { hair:'#2f2838', hi:'#4c4458', dk:'#161020',
              cloth:'#241f2c', clothHi:'#3e3748', clothDk:'#0f0b14',
              acc:'#d97757', style:'short', deco:'scarf', badge:'sun' },  // 赭珊瑚围巾＋太阳花（Anthropic logo 本体）
  grok:     { hair:'#f2d24a', hi:'#fff0a0', dk:'#b8901a',
              cloth:'#2a2a34', clothHi:'#4a4a58', clothDk:'#16161c',
              acc:'#c0392b', style:'twin', deco:'axe' },
  gpt:      { hair:'#f2f4f8', hi:'#ffffff', dk:'#c8ccd8',
              cloth:'#2a3a34', clothHi:'#3fae7a', clothDk:'#16221c',
              acc:'#3fae7a', style:'long', deco:'tint' },
  kimi:       { hair:'#2a2a3a', hi:'#4a4a60', dk:'#16161e',
              cloth:'#f0e8d8', clothHi:'#ffffff', clothDk:'#b0a888',
              acc:'#f5b942', style:'long', deco:'scroll' },
  deepseek: { hair:'#e6eaf6', hi:'#ffffff', dk:'#98a2c0',
              cloth:'#3a6fd8', clothHi:'#7fdcff', clothDk:'#1c3474',
              acc:'#7fdcff', style:'long', deco:'glasses' },
};

function drawSpriteProcedural(cv, key, scale, flip){
  const L = LOOK[key] || LOOK.doubao;
  const col = document.createElement('canvas'); col.width=GW; col.height=GH;
  const msk = document.createElement('canvas'); msk.width=GW; msk.height=GH;
  const c = col.getContext('2d'), m = msk.getContext('2d');
  const px = (x,y,w,h,k) => { w=w||1;h=h||1;
    c.fillStyle=k; c.fillRect(x,y,w,h);
    m.fillStyle='#fff'; m.fillRect(x,y,w,h); };
  const row = (y,x1,x2,k) => px(x1,y,x2-x1+1,1,k);

  /* ① 后发 / 双马尾 */
  if(L.style==='long'){
    px(3,6,1,8,L.dk); px(16,6,1,8,L.dk);
    px(4,9,2,5,L.hair); px(14,9,2,5,L.hair);
    row(14,4,5,L.dk); row(14,14,15,L.dk);
  }
  if(L.style==='twin'){
    for(let y=6;y<=13;y++){
      const t = Math.round(1.4*Math.sin((y-6)/7.5*Math.PI));
      px(1-t,y,3+t,1,L.hair); px(16,y,3+t,1,L.hair);
    }
    pad(); function pad(){}
    px(1,13,3,1,L.dk); px(16,13,3,1,L.dk);
    px(2,7,1,2,L.hi); px(17,7,1,2,L.hi);
    px(3,9,1,1,L.acc); px(16,9,1,1,L.acc);
  }
  if(L.style==='mecha'){        /* 机械翼＋太阳能板披风 */
    for(let y=5;y<=13;y++){ const w=Math.round(2+2*Math.sin((y-5)/8*Math.PI));
      px(18-w,y,w,1,L.clothDk); px(0,y,w,1,L.clothDk); }
    px(0,6,4,1,L.acc); px(16,6,4,1,L.acc);
    px(1,11,2,2,L.clothHi); px(17,11,2,2,L.clothHi);
  }
  if(L.style==='short'){
    px(4,4,12,7,L.hair);
  }

  /* ② 头部皮肤 */
  row(5, 7,12, SKIN);
  px(6,6,8,4,SKIN);
  row(10, 7,12, SKIN);
  row(11, 8,11, SKIN);

  /* ③ 头发 */
  row(1, 6,13, L.hair);
  row(2, 5,14, L.hair);
  row(3, 4,15, L.hair);
  row(4, 4,15, L.hair);
  px(4,5,2,5,L.hair); px(14,5,2,5,L.hair);
  /* 刘海 */
  px(6,5,2,1,L.hair); px(12,5,2,1,L.hair);
  px(6,6,1,1,L.hair); px(13,6,1,1,L.hair);
  row(1,7,10,L.hi); px(5,2,1,1,L.hi);

  /* ④ 五官 */
  px(8,7,1,2,EYE); px(11,7,1,2,EYE);
  px(9,8,1,1,SKIN_SH);
  px(6,9,1,1,BLUSH); px(13,9,1,1,BLUSH);
  px(10,10,1,1,MOUTH);

  /* ⑤ 颈 / 围巾 */
  px(9,11,2,1,SKIN_SH);
  let top = 12;
  if(L.deco==='scarf'){
    row(11, 5,14, L.acc);
    row(12, 6,13, '#b8281f');
    px(13,12,1,3,L.acc);
    top = 13;
  }

  /* ⑥ 身体 */
  row(top,   6,13, L.cloth);
  row(top+1, 5,14, L.cloth);
  row(top+1, 8,11, L.clothHi);
  row(top+2, 5,14, L.cloth);
  row(top+3, 4,15, L.acc);

  px(4,top+1,1,2,L.cloth); px(15,top+1,1,2,L.cloth);
  px(4,top+3,1,1,SKIN);    px(15,top+3,1,1,SKIN);

  /* ⑦ 腿脚 */
  const ly = top+4;
  px(7,ly,2,2,SKIN); px(11,ly,2,2,SKIN);
  px(6,ly+2,3,1,INK);     px(10,ly+2,3,1,INK);

  /* ⑧ 装饰 */
  if(L.deco==='flower'){ px(15,2,2,2,L.acc); px(16,1,1,1,'#fff'); }
  if(L.badge==='sun'){           /* Anthropic 太阳花：中心＋八向射线 */
    px(17,2,1,1,'#f6c9a8');                       /* 花心 */
    px(16,2,1,1,L.acc); px(18,2,1,1,L.acc);       /* 左右射线 */
    px(17,1,1,1,L.acc); px(17,3,1,1,L.acc);       /* 上下射线 */
    px(16,1,1,1,L.acc); px(18,1,1,1,L.acc);       /* 四角射线 */
    px(16,3,1,1,L.acc); px(18,3,1,1,L.acc);
  }
  if(L.deco==='fan'){
    px(17,11,1,4,L.clothHi); px(16,15,3,1,L.clothDk);
    px(17,10,1,1,L.acc); px(18,12,1,1,L.acc);
  }
  if(L.deco==='ears'){ px(5,0,2,2,L.hair); px(4,0,1,1,L.hair);
                       px(13,0,2,2,L.hair); px(14,0,2,1,L.hair);
                       px(5,0,1,1,L.acc); px(14,0,1,1,L.acc); }
  if(L.deco==='solar'){ px(16,1,2,2,L.acc); px(6,0,2,1,L.dk); px(12,0,2,1,L.dk); }
  if(L.deco==='axe'){ px(17,10,1,6,L.clothDk); px(16,9,3,2,L.acc); px(16,16,3,1,L.dk); }
  if(L.deco==='tint'){ px(6,4,1,6,L.acc); px(13,4,1,6,L.acc); }   /* 绿色挑染 */
  if(L.deco==='scroll'){ px(16,12,2,5,L.clothHi); px(16,11,2,1,L.cloth); px(17,16,1,1,L.clothDk); }
  if(L.deco==='glasses'){ row(7,6,13,L.acc); px(7,8,1,1,'#3a3050'); px(12,8,1,1,'#3a3050'); }

  /* ⑨ 描边 */
  const out = document.createElement('canvas'); out.width=GW; out.height=GH;
  const o = out.getContext('2d');
  const md = m.getImageData(0,0,GW,GH).data;
  const F = (x,y)=> x>=0&&y>=0&&x<GW&&y<GH&&md[(y*GW+x)*4+3]>0;
  o.drawImage(col,0,0);
  o.fillStyle = INK;
  for(let y=0;y<GH;y++) for(let x=0;x<GW;x++){
    if(F(x,y)) continue;
    if(F(x-1,y)||F(x+1,y)||F(x,y-1)||F(x,y+1)||F(x-1,y-1)||F(x+1,y-1)||F(x-1,y+1)||F(x+1,y+1))
      o.fillRect(x,y,1,1);
  }

  cv.width=GW; cv.height=GH;
  cv.style.width=(GW*scale)+'px'; cv.style.height=(GH*scale)+'px';
  /* 翻转由 motion 层统一负责 */
  const g = cv.getContext('2d');
  g.clearRect(0,0,GW,GH);
  g.drawImage(out,0,0);
}
/* ==================== 主路径：统一逻辑框 + 脚底锚点渲染 ==================== */
/* 无论源图是 96px 静态图、128px 姿势图还是逐帧动画图集，全部等比落到 128×128 统一画布的脚底居中锚点，
   彻底消灭切换姿势时忽大忽小的跳变，同时保留程序化立绘作兜底。 */
const SPR_BOX = 128;
const SPR = {};

function sprAlias(k) {
  return (typeof artAlias === 'function') ? artAlias(k) : (k === 'qianwen' ? 'qwen' : k);
}

function getStaticSprite(key) {
  const ak = sprAlias(key);
  const a = SPR[key], b = SPR[ak];
  if (a && a.complete && a.naturalWidth) return a;
  if (b && b.complete && b.naturalWidth) return b;
  return a || b || null;
}

/* 立绘清单来自合并后的内容（基础卡 + 已装 DLC 包），加卡不用改这段代码 */
function preloadSprites(){
  const paths = (window.CARDS && window.CARDS.artPaths) || {};
  Object.keys(paths).forEach(k => {
    const ak = sprAlias(k);
    if (SPR[k] || SPR[ak]) return;
    const img = new Image();
    img.onload = () => { if (window.render) window.render(); };
    img.src = paths[k];
    SPR[k] = img;
    if (ak !== k) SPR[ak] = img;
  });
}

['claude','deepseek','gemini','gpt','kimi','qianwen','wolf','doubao','grok','glm','minimax','jensen','altman','musk','liang'].forEach(k => {
  const img = new Image();
  img.onload = () => { if (window.render) window.render(); };
  img.src = 'art/sprites/' + k + '.png';
  SPR[k] = img;
  const ak = sprAlias(k);
  if (ak !== k && !SPR[ak]) SPR[ak] = img;
});

/* 计算脚底居中对齐的目标绘制矩形 */
function fitBottomRect(sw, sh, charScale) {
  const targetH = Math.round(SPR_BOX * 0.90 * (charScale || 1));
  const sc = Math.min(targetH / sh, (SPR_BOX * 0.94) / sw);
  const dw = Math.max(1, Math.round(sw * sc));
  const dh = Math.max(1, Math.round(sh * sc));
  const dx = Math.round((SPR_BOX - dw) / 2);
  const dy = SPR_BOX - dh - 2;
  return { dx, dy, dw, dh };
}

/* 无逐帧动画角色的待机微闪（像素高光/眨眼提示） */
function drawIdleGlint(g, rect, t, key) {
  const seed = (key || '').split('').reduce((s, c) => s + c.charCodeAt(0), 0);
  const period = 2800 + (seed % 5) * 320;
  const ph = ((t + seed * 137) % period) / period;
  if (ph < 0.055) {
    const gx = Math.round(rect.dx + rect.dw * 0.66);
    const gy = Math.round(rect.dy + rect.dh * 0.16);
    g.fillStyle = '#ffffff';
    g.fillRect(gx - 2, gy, 5, 1);
    g.fillRect(gx, gy - 2, 1, 5);
  }
}

/* 统一入口：画布尺寸锁定为 SPR_BOX×SPR_BOX，脚底锚点绝不跳动 */
function drawSprite(cv, key, scale, flip, side, status) {
  if (!cv) return;
  const now = performance.now();
  const cScale = (typeof CHAR_SCALE !== 'undefined' && CHAR_SCALE[key]) ? CHAR_SCALE[key] : 1;
  const state = (typeof POSE_NOW !== 'undefined' && side) ? POSE_NOW[side] : 'idle';
  const dir = (side === 'foe') ? -1 : 1;

  cv.width = SPR_BOX;
  cv.height = SPR_BOX;
  cv.style.width  = Math.round(SPR_BOX * scale) + 'px';
  cv.style.height = Math.round(SPR_BOX * scale) + 'px';

  const g = cv.getContext('2d');
  g.imageSmoothingEnabled = false;
  g.clearRect(0, 0, SPR_BOX, SPR_BOX);

  let rect = { dx: 12, dy: 12, dw: SPR_BOX - 24, dh: SPR_BOX - 14 };
  let drawn = false;
  let usedAnim = false;

  /* 1) 无姿势库角色（豆包）：静态图 → 分体变形演出姿势 */
  if (typeof NO_POSE !== 'undefined' && NO_POSE.has(key) && typeof drawSplitPose === 'function') {
    const im = getStaticSprite(key);
    if (im && im.complete && im.naturalWidth) {
      rect = fitBottomRect(im.naturalWidth, im.naturalHeight, cScale);
      drawSplitPose(g, im, rect.dx, rect.dy, rect.dw, rect.dh, key, state, now);
      drawn = true;
    }
  }

  /* 2) 有姿势库角色：idle 优先用逐帧动画，其次姿势图；非 idle 直接用姿势图 */
  if (!drawn) {
    const animFr = (state === 'idle' && typeof getAnimFrame === 'function') ? getAnimFrame(key) : null;
    if (animFr) {
      rect = fitBottomRect(animFr.sw, animFr.sh, cScale);
      g.drawImage(animFr.img, animFr.sx, animFr.sy, animFr.sw, animFr.sh, rect.dx, rect.dy, rect.dw, rect.dh);
      drawn = true;
      usedAnim = true;
    } else if (typeof currentPoseImage === 'function') {
      const pim = currentPoseImage(key, side || 'ally');
      if (pim && pim.complete && pim.naturalWidth) {
        rect = fitBottomRect(pim.naturalWidth, pim.naturalHeight, cScale);
        g.drawImage(pim, 0, 0, pim.naturalWidth, pim.naturalHeight, rect.dx, rect.dy, rect.dw, rect.dh);
        drawn = true;
      }
    }
  }

  /* 3) 静态 PNG 兜底 */
  if (!drawn) {
    const im = getStaticSprite(key);
    if (im && im.complete && im.naturalWidth) {
      rect = fitBottomRect(im.naturalWidth, im.naturalHeight, cScale);
      g.drawImage(im, 0, 0, im.naturalWidth, im.naturalHeight, rect.dx, rect.dy, rect.dw, rect.dh);
      drawn = true;
    }
  }

  /* 4) 程序化 20×20 像素兜底（先画到临时画布再等比落进统一框） */
  if (!drawn) {
    const tmp = document.createElement('canvas');
    drawSpriteProcedural(tmp, key, 1, false);
    rect = fitBottomRect(tmp.width, tmp.height, cScale);
    g.drawImage(tmp, 0, 0, tmp.width, tmp.height, rect.dx, rect.dy, rect.dw, rect.dh);
  }

  /* 无逐帧动画的角色在 idle 时叠加轻微像素高光微闪 */
  if (!usedAnim && state === 'idle') {
    drawIdleGlint(g, rect, now, key);
  }

  /* 叠加角色配件动画（豆包口水/Claude发饰/GLM铃铛） */
  if (typeof drawAccessory === 'function') {
    try { drawAccessory(g, key, rect.dx, rect.dy, rect.dw, rect.dh, now); } catch (e) {}
  }

  /* 全角色统一叠加状态特效（眩晕/混乱/封禁/过载） */
  if (typeof drawStateFx === 'function') {
    try { drawStateFx(g, key, rect.dx, rect.dy, rect.dw, rect.dh, state, now, dir, status); } catch (e) {}
  }
}
