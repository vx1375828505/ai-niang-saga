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
/* ==================== 主路径：PNG 立绘（Q 版像素化产物） ==================== */
/* 上面那套程序化画法保留作兜底：没有对应 PNG 的角色（如豆包、Grok）才走它 */
const SPR_SIZE = 96;
const SPR = {};
/* 立绘清单来自合并后的内容（基础卡 + 已装 DLC 包），加卡不用改这段代码 */
function preloadSprites(){
  const paths = (window.CARDS && window.CARDS.artPaths) || {};
  Object.keys(paths).forEach(k => {
    if (SPR[k]) return;
    const img = new Image();
    img.onload = () => { if (window.render) window.render(); };
    img.src = paths[k];
    SPR[k] = img;
  });
}
['claude','deepseek','gemini','gpt','kimi','qianwen','wolf','doubao','grok'].forEach(k => {
  const img = new Image();
  img.onload = () => { if (window.render) window.render(); };
  img.src = 'art/sprites/' + k + '.png';
  SPR[k] = img;
});

function drawSpriteCore(cv, key, scale, flip) {
  if (typeof drawAnimFrame === 'function' && drawAnimFrame(cv, key, scale, flip)) return;
  const img = SPR[key];
  /* 没有 PNG 的角色走程序化画法，但按 96 格等比放大，保证和 PNG 一样大 */
  if (!(img && img.complete && img.naturalWidth)) {
    drawSpriteProcedural(cv, key, (SPR_SIZE * scale) / GW, flip);
    return;
  }
  if (img && img.complete && img.naturalWidth) {
    cv.width = SPR_SIZE; cv.height = SPR_SIZE;
    cv.style.width  = Math.round(SPR_SIZE * scale) + 'px';
    cv.style.height = Math.round(SPR_SIZE * scale) + 'px';
    /* 翻转由 motion 层统一负责 */
    const g = cv.getContext('2d');
    g.clearRect(0, 0, SPR_SIZE, SPR_SIZE);
    g.drawImage(img, 0, 0);
    return;
  }
  drawSpriteProcedural(cv, key, scale, flip);
}

/* 统一入口：先画立绘，再叠配件动画（口水/闪光/铃铛） */
function drawSprite(cv, key, scale, flip, side) {
  if (typeof CHAR_SCALE !== 'undefined' && CHAR_SCALE[key]) scale *= CHAR_SCALE[key];
  /* 没有姿势库的角色（豆包）：单张立绘 → 分体变形演出姿势 + 头顶符号 */
  if (typeof NO_POSE !== 'undefined' && NO_POSE.has(key) && typeof drawSplitPose === 'function') {
    const im = SPR[key];
    if (im && im.complete && im.naturalWidth) {
      const st = (typeof POSE_NOW !== 'undefined' && side) ? POSE_NOW[side] : 'idle';
      cv.width = im.naturalWidth; cv.height = im.naturalHeight;
      cv.style.width  = Math.round(im.naturalWidth * scale) + 'px';
      cv.style.height = Math.round(im.naturalHeight * scale) + 'px';
      const gg = cv.getContext('2d');
      gg.clearRect(0, 0, cv.width, cv.height);
      drawSplitPose(gg, im, cv.width, cv.height, key, st, performance.now());
      if (typeof drawAccessory === 'function') { try { drawAccessory(gg, key, cv.width, cv.height, performance.now()); } catch (e) {} }
      if (typeof drawStateFx === 'function') { try { drawStateFx(gg, key, cv.width, cv.height, st, performance.now(), side === 'foe' ? -1 : 1); } catch (e) {} }
      return;
    }
  }
  /* 优先级：非 idle 状态 → 姿势图；idle → 有动画帧就用动画，否则 idle 姿势，再否则静态图 */
  if (typeof currentPoseImage === 'function') {
    const state = (typeof POSE_NOW !== 'undefined' && side) ? POSE_NOW[side] : 'idle';
    const pim = currentPoseImage(key, side || 'ally');
    const ready = pim && pim.complete && pim.naturalWidth;
    const wantAnim = (state === 'idle') && typeof drawAnimFrame === 'function';
    if (ready && (!wantAnim || !(ANIM[key] && ANIM[key].img.complete))) {
      cv.width = pim.naturalWidth; cv.height = pim.naturalHeight;
      cv.style.width  = Math.round(pim.naturalWidth * scale) + 'px';
      cv.style.height = Math.round(pim.naturalHeight * scale) + 'px';
      const g0 = cv.getContext('2d');
      g0.clearRect(0, 0, cv.width, cv.height);
      g0.drawImage(pim, 0, 0);
      if (typeof drawAccessory === 'function') {
        try { drawAccessory(g0, key, cv.width, cv.height, performance.now()); } catch (e) {}
      }
      return;
    }
  }
  drawSpriteCore(cv, key, scale, flip);
  const g = cv.getContext('2d');
  if (typeof drawAccessory === 'function') {
    try { drawAccessory(g, key, cv.width, cv.height, performance.now()); } catch (e) {}
  }
  /* 没有姿势库的角色（豆包）：用元件演出状态 */
  if (typeof drawStateFx === 'function' && typeof NO_POSE !== 'undefined' && NO_POSE.has(key)) {
    try {
      const st = (typeof POSE_NOW !== 'undefined' && side) ? POSE_NOW[side] : 'idle';
      const dir = (side === 'foe') ? -1 : 1;
      drawStateFx(g, key, cv.width, cv.height, st, performance.now(), dir);
    } catch (e) {}
  }
}
