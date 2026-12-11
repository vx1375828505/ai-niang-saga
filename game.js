/* ============================================================
   野生的 Claude 又出现了！ — AI 训练师像素 demo
   素材：缝合像素字体 (OFL) · 精灵图为程序化像素点阵
   ============================================================ */
'use strict';
let BUDGET = 800, DMG_F = 0.8;   // 运行时由 cards.json 覆盖
/* ?ship=1 ＝ 发行版命名：卡面/对话一律用架空名，真身只在说明文字里出现 */
const SHIP = location.search.indexOf('ship')>=0;
/* 发行模式下把所有真名换成架空名——一处兜住全部文本，含硬编码台词 */
const NAME_MAP = {};
function applyShipName(txt){
  if(!SHIP) return txt;
  let out = String(txt);
  Object.keys(NAME_MAP).sort((a,b)=>b.length-a.length).forEach(k=>{
    out = out.split(k).join(NAME_MAP[k]);
  });
  return out;
}

/* ---------- 调色板 ---------- */
const BASE = { s:'#ffdcc2', t:'#eaa98a', e:'#2a2030', k:'#241a2a', w:'#ffffff', m:'#c05a6a' };

function pal(c){ return Object.assign({}, BASE, c); }

/* ==================== 数据 ==================== */
/* 类型相克：流量→长文→代码→流量，多模态中立偏强 */
let CHART = { '流量':{'长文':2.0,'代码':0.5,'流量':1.0,'多模态':1.0},
                '长文':{'代码':2.0,'多模态':0.5,'流量':0.5,'长文':1.0},
                '代码':{'流量':2.0,'长文':0.5,'代码':1.0,'多模态':1.0},
                '多模态':{'代码':1.5,'流量':1.5,'长文':1.0,'多模态':1.0} };

let SPECIES = {
  doubao: { name:'豆包', art:'doubao', type:'流量', base:{hp:100,atk:100,df:80,spd:64},
    skills:[
      {n:'AI生成视频', pw:42, cost:0,  pp:99, line:'豆包 跳起了 抖舞'},
      {n:'甜妹语音',   pw:30, cost:0,  pp:99, eff:'spDn', line:'豆包 开始 撒娇'},
      {n:'全网推流',   pw:58, cost:3,  pp:99, eff:'acc', line:'豆包 买到了 一个热搜'},
      {n:'免费不限量', pw:78, cost:0,  pp:99, risk:'ban', line:'豆包 喊出 免费不限量'},
    ]},
  qianwen: { name:'千问', art:'qwen', type:'代码', base:{hp:235,atk:118,df:95,spd:48},
    skills:[
      {n:'超长上下文', pw:50, cost:0,  pp:99, eff:'heal', line:'千问 展开了 一百万字'},
      {n:'全网搜索',   pw:46, cost:0,  pp:99, eff:'acc', line:'千问 联网搜了 十个来源'},
      {n:'开源权重',   pw:70, cost:0,  pp:99, risk:'ghost', line:'千问 把 权重 挂上了 网盘'},
      {n:'流量压制',   pw:88, cost:5,  pp:99, line:'千问 把 价格 打到了 地板'},
    ]},
  gemini: { name:'Gemini', art:'gemini', type:'多模态', base:{hp:1000,atk:130,df:105,spd:52},
    skills:[
      {n:'多模态输入', pw:55, cost:2,  pp:99, eff:'acc', line:'Gemini 同时 吃了 图 文 视频'},
      {n:'视频生成',   pw:66, cost:8,  pp:99, line:'Gemini 开始 渲染 世界'},
      {n:'全家桶',     pw:74, cost:12, pp:99, eff:'spDn', line:'Gemini 打开了 订阅 全家桶'},
      {n:'账号封禁',   pw:20, cost:0,  pp:99, eff:'ban', line:'Gemini 触发了 风控'},
    ]},
  claude: { name:'Claude', art:'claude', type:'长文', base:{hp:1000,atk:132,df:120,spd:40},
    skills:[
      {n:'深度思考',   pw:80, cost:24, pp:99, eff:'acc', line:'Claude 想了 很久 很久'},
      {n:'长文写作',   pw:66, cost:12, pp:99, line:'Claude 写了 八千字 还 分了段'},
      {n:'账号封禁',   pw:30, cost:0,  pp:99, eff:'ban', line:'Claude 举报了 你的 账号'},
      {n:'对齐说教',   pw:18, cost:0,  pp:99, eff:'conf', line:'Claude 开始 讲 它 的 原则'},
    ]},
  deepseek: { name:'DeepSeek', art:'deepseek', type:'代码', base:{hp:420,atk:140,df:90,spd:70},
    skills:[
      {n:'推理蒸馏',   pw:72, cost:0,  pp:99, line:'DeepSeek 半夜 偷偷 上线'},
      {n:'显卡起火',   pw:90, cost:2,  pp:99, risk:'over', line:'DeepSeek 的 机房 冒烟了'},
      {n:'价格屠夫',   pw:60, cost:0,  pp:99, eff:'defDn', line:'DeepSeek 报了 一个 不可能的价'},
      {n:'服务器繁忙', pw:0,  cost:0,  pp:99, eff:'miss', line:'DeepSeek：服务器繁忙，请稍后再试'},
    ]},
};

let ITEMS = [
  {k:'free',  n:'免费球',     qty:7, cost:0,   rate:0.06, desc:'$0 一个。谁都有，就是抓不住。'},
  {k:'max',   n:'Max订阅球',  qty:1, cost:200, rate:0.72, desc:'$200 一个。大小姐 专用。'},
  {k:'refund',n:'仅退款',     qty:0, cost:-80, rate:0,    desc:'申请 仅退款，消费 倒扣 $80。'},
];

/* 剧情版背包：不再抓捕，只有回血和仅退款（cards.json 里的抓捕球留给安卓旧版） */
const STORY_ITEMS = [
  {k:'drink', n:'能量饮料', qty:3, cost:5,   desc:'$5 一罐。当前 搭档 回复 40% 体力。'},
  {k:'refund',n:'仅退款',   qty:0, cost:-80, desc:'申请 仅退款，消费 倒扣 $80。'},
];

/* ==================== 场景 ==================== */
let SCENE = 'map';                 /* 'map' | 'battle' */
function showMap(){
  SCENE = 'map';
  if (typeof bgmPlay === 'function') bgmPlay('map');
  $('mapScene').style.display = '';
  $('battleScene').style.display = 'none';
  $('overlay').classList.remove('show');
  MOT.ally.idle = true;
  if (typeof W !== 'undefined') W.show();      /* 剧情大地图（world.js） */
}
function showBattle(){
  SCENE = 'battle';
  if (typeof bgmPlay === 'function') bgmPlay('battle');
  $('mapScene').style.display = 'none';
  $('battleScene').style.display = '';
  HD.init(); HD.fit();
}

/* ==================== 状态 ==================== */
const S = {
  ep:1, money:0, total:0, budget:BUDGET, busy:false, over:false,
  party:[], ai:0, foe:null, items:JSON.parse(JSON.stringify(ITEMS)),
  turn:0, fled:0,
};
function mkMon(key, lv, sex){
  const sp = SPECIES[key], b = sp.base;
  /* 剧情版（world.js）：各家底子拉近一些，等级真正起作用（每级 +6%） */
  const g = window.STORY ? 1 + ((lv||1) - 1) * 0.06 : 1;
  const hp = window.STORY ? Math.round((b.hp*0.25 + 300) * g) : b.hp;
  const atk = window.STORY ? Math.round((b.atk*0.5 + 65) * g) : b.atk;
  const df = window.STORY ? Math.round((b.df*0.5 + 50) * g) : b.df;
  return { key, name:sp.name, ref:sp.ref, ship:sp.ship, art:sp.art, type:sp.type, lv, sex:sex||sp.sex||'♀',
    hpMax:hp, hp, atk, df, spd:b.spd,
    skills:sp.skills.map(s=>Object.assign({},s)), st:null, stTurn:0, acc:1 };
}

/* 每个单位一套变换状态；flip 由这里管，不再写进 canvas.style */
const MOT = { ally: mkMotion(false), foe: mkMotion(true) };
function el(who){ return $(who==='foe' ? 'eSpr' : 'aSpr'); }

/* ==================== 工具 ==================== */
const $ = id => document.getElementById(id);
const rnd = (a,b) => a + Math.random()*(b-a);
const pick = arr => arr[Math.floor(Math.random()*arr.length)];
const DEBUG = location.search.indexOf('debug')>=0;
const sleep = ms => DEBUG ? Promise.resolve() : new Promise(r=>setTimeout(r,ms));

let typing = false, skipReq = false;
/* 用真实经过时间推进打字机：即使 setTimeout 被后台限流也不会卡住 */
async function say(txt, cps){
  cps = cps || 30;
  txt = applyShipName(txt);
  const box = $('msg');
  if(DEBUG){ box.innerHTML = '<span></span>'; box.firstChild.textContent = txt; typing=false; return; }
  typing = true; skipReq = false;
  box.innerHTML = '<span></span>';
  const span = box.firstChild;
  const t0 = performance.now();
  let shown = 0;
  for(;;){
    if(skipReq){ span.textContent = txt; break; }
    const n = Math.min(txt.length, Math.floor((performance.now()-t0)/1000*cps));
    if(n !== shown){ span.textContent = txt.slice(0,n); shown = n; }
    if(n >= txt.length) break;
    await sleep(16);
  }
  typing = false;
  await sleep(180);
}
function stamp(word){
  const d = document.createElement('div');
  d.className='stamp'; d.textContent = word;
  $('field').appendChild(d);
  setTimeout(()=>d.remove(), 900);
}
function shake(){ const f=$('field'); f.classList.add('shake'); setTimeout(()=>f.classList.remove('shake'),600); }
function blink(el){ el.classList.add('flash'); setTimeout(()=>el.classList.remove('flash'),540); }

function hpColorCls(r){ return r>0.5?'':(r>0.2?'low':'crit'); }
function cardHTML(m, isFoe){
  const r = Math.max(0, m.hp/m.hpMax);
  let chip = '';
  if(m.st==='ban')   chip = '<span class="statchip ban">封禁</span>';
  if(m.st==='conf')  chip = '<span class="statchip conf">混乱</span>';
  if(m.st==='ghost') chip = '<span class="statchip ghost">隐身</span>';
  if(m.st==='over')  chip = '<span class="statchip ban">过载</span>';
  if(m.st==='mute')  chip = '<span class="statchip conf">静音</span>';
  return `<div class="row1"><span class="nm">${m.name} <span class="fem">${m.sex||"♀"}</span></span>`+
         (isFoe? `<span>Lv${m.lv}</span>` : chip) +
         (isFoe? chip : '') + `</div>`+
         `<div class="hprow"><span class="hplabel">HP</span><div class="hpbar"><div class="hpfill ${hpColorCls(r)}" style="width:${r*100}%"></div></div></div>`+
         (isFoe? '' : `<div class="hpnum">${Math.max(0,m.hp)}/${m.hpMax}</div>`)+
         (SHIP ? `<div class="refline">疑似真身：${m.ref}</div>` : '');
}
function render(){
  const a = S.party[S.ai], f = S.foe;
  if(!a || !f){ $('spend').textContent = '$'+(S.total+S.money); return; }
  HD.render(S, (typeof MAP !== 'undefined' && MAP.region) || 'plaza');
  const sp = $('spend');
  sp.textContent = '$'+(S.total+S.money);
  sp.classList.remove('bump'); void sp.offsetWidth; sp.classList.add('bump');
  if (!S.party.length) S.party = [mkMon('doubao', 2)];
  $('epbadge').textContent = '第 '+S.ep+' 集';
  if(SHIP){
    const t = document.querySelector('.title');
    if(t && S.foe) t.innerHTML = '野生的 '+S.foe.name+'<br>又出现了！';
    const b = document.querySelector('.subtitle');
    if(b) b.textContent = '—— 扇扇 · 奶蛙 · 双子 复仇战 ——';
  }
}
function pay(n){
  if(window.STORY && typeof ECON !== 'undefined'){   /* 剧情版：消费 = 进度，不会超预算 */
    ECON.add(n); S.total = ECON.spend(); S.money = 0; render(); return false; }
  if(n>0) S.money += n;
  else S.money = Math.max(0, S.money + n);
  render();
  if(S.money > S.budget) return true;
  return false;
}

/* ==================== 面板 ==================== */
function panelHTML(html){ $('panel').innerHTML = html; }

function menuMain(){
  if(S.over) return;
  if(S.party[S.ai] && S.party[S.ai].hp<=0){
    const ok = S.party.findIndex(m=>m.hp>0);
    if(ok>=0){ resetThink(); S.ai = ok; render(); }
  }
  const m = S.party[S.ai], f = S.foe;
  const TH = thinkOn(m);
  const EFF = {ban:'封禁对方', conf:'让对方混乱', heal:'回血 25%', acc:'精度提升', spDn:'降低攻击', defDn:'降低防御', miss:'可能卡住'};
  const sk = m.skills.map((s,i)=>{
    const sup = !s.pw || s.pw<=20;
    const mul = (!sup && f) ? typeMul(m.type, f.type) : 1;
    const badge = mul>1 ? `<span class="badge">克制 ×${mul}</span>` : (mul<1 ? '<span class="badge weak">被抵抗</span>' : '');
    const info = s.pw ? `威力 <span class="pw">${s.pw}</span>` + (s.eff&&EFF[s.eff] ? ' · '+EFF[s.eff] : '') : (EFF[s.eff]||'辅助');
    return `<button class="hdSk ${mul>1?'best':''}" data-i="${i}">${badge}<div class="n"><span class="tpc t-${sup?'辅':m.type}">${sup?'辅':m.type[0]}</span>${s.n}</div>`+
           `<div class="m">${info}<span class="cost">${(window.STORY && m.verE && typeof ECON!=='undefined') ? ECON.usdTxt(ECON.cost(m,s,S.think).usd) : s.cost?'$'+s.cost:'免费'}</span></div></button>`;
  }).join('');
  const party = S.party.map((p,i)=>{ const a = HD.artSrc(p.art);
    return `<button class="hdPt ${i===S.ai?'on':''} ${p.hp<=0?'down':''}" data-p="${i}" title="${p.name}"><img class="${a.px?'px':''}" src="${a.src}"></button>`; }).join('');
  const tb = TH ? `<div class="hdThink"><span>思考强度</span>${ECON.THINK.map((t,i)=>`<button class="t${i} ${i===S.think?'on':''} ${i>ECON.thinkCap(m.verE)?'lock':''}" data-t="${i}">${t.n}</button>`).join('')}</div>` : '';
  panelHTML(tb + `<div class="hdSkills">${sk}</div>`+
    `<div class="hdActs"><button class="hdAc" data-a="bag">🎒 背包</button><button class="hdAc" data-a="swap">⇄ 换人</button><button class="hdAc" data-a="run">↩ 逃跑</button></div>`+
    `<div class="hdParty">${party}<span class="sp">队伍 ${S.party.length}/6</span></div>`);
  $('panel').querySelectorAll('.hdSk').forEach(b=>{ b.onclick = () => { if(S.busy) return; useSkill(+b.dataset.i); }; });
  $('panel').querySelectorAll('.hdThink button').forEach(b=>{ b.onclick = () => { if(S.busy) return; setThink(+b.dataset.t); }; });
  $('panel').querySelectorAll('.hdAc').forEach(b=>{ b.onclick = () => { if(S.busy) return; act(b.dataset.a); }; });
  $('panel').querySelectorAll('.hdPt').forEach(b=>{ b.onclick = () => { if(S.busy) return; const i=+b.dataset.p; if(i!==S.ai) swapTo(i); }; });
}

function menuSkills(){ menuMain(); }

/* ==================== 思考强度（剧情版，有 版本 的 AI 娘 才有） ==================== */
function thinkOn(m){ return !!(window.STORY && typeof ECON!=='undefined' && m && m.verE); }
function resetThink(){ S.think = 1; S.party.forEach(p=>{ p.tArt = null; }); if (HD.aura) HD.aura(0); }
const THINK_SAY = [
  m => `${m.name} 把 思考 调到 低……眼神 逐渐 清澈 又 愚蠢。`,
  m => `${m.name} 恢复了 正常 思考。`,
  m => `${m.name} 开始 深度 思考！气场 变了！`,
  m => `${m.name} 思考 强度 拉满！！金光 炸裂，token 在 燃烧！`];
async function setThink(i){
  const m = S.party[S.ai]; if (!thinkOn(m) || i === S.think) return;
  if (i > ECON.thinkCap(m.verE)) { S.busy = true; await say(`${m.verName} 还 不 支持「${ECON.THINK[i].n}」思考。去 编队 里 升级 版本 才行。`); S.busy = false; return menuMain(); }
  S.busy = true; const prev = S.think; S.think = i;
  const art = ECON.thinkArt(m, i); m.tArt = art === m.art ? null : art;
  await HD.think(i, prev, art); render();
  await say(THINK_SAY[i](m)); S.busy = false; menuMain();
}

function menuBag(){
  panelHTML('<div class="hdList">' + S.items.map((it,i)=>
    `<button class="hdItem ${it.qty<=0?'dis':''}" data-i="${i}"><span>${it.n}<br><small>${it.desc||''}</small></span><span>×${it.qty}</span></button>`).join('') +
    `<button class="hdItem back" data-i="-1">返回</button></div>`);
  $('panel').querySelectorAll('.hdItem').forEach(b=>{
    b.onclick = () => { if(S.busy) return; const i=+b.dataset.i; if(i<0) return menuMain(); useItem(i); };
  });
}

function menuSwap(){
  panelHTML('<div class="hdList">' + S.party.map((m,i)=>
    `<button class="hdItem ${i===S.ai||m.hp<=0?'dis':''}" data-i="${i}"><span>${m.name} Lv${m.lv}<br><small>${m.type}${i===S.ai?' · 出战中':''}</small></span><span>${Math.max(0,m.hp)}/${m.hpMax}</span></button>`).join('') +
    `<button class="hdItem back" data-i="-1">返回</button></div>`);
  $('panel').querySelectorAll('.hdItem').forEach(b=>{
    b.onclick = () => { if(S.busy) return; const i=+b.dataset.i; if(i<0) return menuMain(); swapTo(i); };
  });
}

/* ==================== 战斗解算 ==================== */
function typeMul(a,b){ return (CHART[a] && CHART[a][b]) || 1.0; }

function calcDmg(u,t,sk){
  if(!sk.pw) return 0;
  let d = sk.pw * (u.atk / Math.max(10,t.df)) * DMG_F;
  d *= typeMul(u.type,t.type);
  d *= rnd(0.9,1.06);
  if(u.acc>1) d *= u.acc;
  if(window.STORY){ if(S.party.includes(u)) d *= 1.4; if(S.party.includes(t)) d *= 0.65; }   /* 训练师 指挥 加成 */
  return Math.max(1, Math.round(d));
}

async function applyEffect(sk, src, tgt, isPlayer){
  const tEl = isPlayer ? $('eSpr') : $('aSpr');
  switch(sk.eff){
    case 'ban':
      if(Math.random()<0.55){ tgt.st='ban'; tgt.stTurn=1; render();
        await say(`${tgt.name} 被 封禁了！ 下回合 无法行动。`); }
      else await say(`${tgt.name} 申诉 成功了，没有 被封。`);
      break;
    case 'conf':
      tgt.st='conf'; tgt.stTurn=3; HD.dizzy(!isPlayer); render();
      await say(`${tgt.name} 陷入 混乱，开始 自我对齐。`);
      break;
    case 'acc':
      src.acc = Math.min(2.2, src.acc*1.33);
      await say(`${src.name} 的 检索精度 提升了。`);
      break;
    case 'heal':
      { const h = Math.min(src.hpMax - src.hp, Math.round(src.hpMax*0.25)); src.hp += h; HD.heal(isPlayer, h); render(); }
      await say(`${src.name} 靠 超长上下文 回了一大口。`);
      break;
    case 'spDn':
      tgt.atk = Math.max(8, Math.round(tgt.atk*0.8));
      await say(`${tgt.name} 的 输出 变嗲了，攻击力 下降。`);
      break;
    case 'defDn':
      tgt.df = Math.max(6, Math.round(tgt.df*0.75));
      await say(`${tgt.name} 的 防线 被 价格 击穿了。`);
      break;
    case 'miss':
      await say(`${src.name} 卡住了，这回合 什么都没 输出。`);
      break;
    case 'mute':
      tgt.st='mute'; tgt.stTurn=1; render();
      await say(`${tgt.name} 被 嘘住了，下回合 不敢 说话。`);
      break;
    case 'dodge':
      src.dodge = true;
      await say(`${src.name} 进入了 排队 状态，下一次 攻击 打不中 它。`);
      break;
    case 'noop':
      await say(sk.after || '……什么 都 没 发生。');
      break;
    default: break;
  }
  void tEl;
}

async function attack(who, sk){
  const isPlayer = who==='me';
  const src = isPlayer ? S.party[S.ai] : S.foe;
  const tgt = isPlayer ? S.foe : S.party[S.ai];
  const tEl = isPlayer ? $('eSpr') : $('aSpr');

  await say(`${src.name} 使用了 ${sk.n}！`);
  if(isPlayer && window.STORY && src.verE && typeof ECON !== 'undefined'){   /* 按 当前 版本 的 API 价格 记账 */
    const c = ECON.cost(src, sk, S.think); pay(c.usd); HD.money(c.usd, `+${ECON.usdTxt(c.usd)} · ${ECON.tokTxt(c.tok)} token` + (c.think ? `（思考 ${ECON.tokTxt(c.think)}）` : '')); }
  if(isPlayer && thinkOn(src) && ECON.THINK[S.think].timeout && Math.random() < ECON.THINK[S.think].timeout){
    HD.tag(isPlayer, '思考 超时'); await say(`${src.name} 想 得 太 深 了…… 请求 超时，这一招 没 发 出去！（token 照 扣）`); return; }
  if(!isPlayer && S.boss && sk.line) await say(sk.line);
  if(sk.cost>0 && !window.STORY){
    const broke = pay(sk.cost); if (isPlayer) HD.money(sk.cost);
    await say(`扣费 $${sk.cost}。（累计消费 $${S.total+S.money}）`);
    if(broke) return endBudget();
  }
  if(src.st==='ghost'){ src.st=null; await say(`${tgt.name} 找不到 目标，打空了。`); return; }
  if(sk.eff==='miss' || (!sk.pw && sk.fx)){ await HD.cast(isPlayer, sk, src); return applyEffect(sk,src,tgt,isPlayer); }
  if(tgt.dodge && sk.pw){ tgt.dodge=false; await HD.cast(isPlayer, sk, src); HD.tag(isPlayer, '503 请求失败');
    await say(`${tgt.name}：服务器繁忙。这一招 排队 排丢了，没打中。`); return; }

  let d = calcDmg(src,tgt,sk);
  if (isPlayer && thinkOn(src) && d > 0) d = Math.max(1, Math.round(d * ECON.THINK[S.think].dmg));
  if (S.boss && S.boss.mech==='distill' && !isPlayer && ACCUSED.includes(tgt.key)) d = Math.round(d*1.5);
  const mul = typeMul(src.type,tgt.type);
  await HD.cast(isPlayer, sk, src);
  if (d > 0) { HD.hit(isPlayer, d, mul); tgt.hp -= d; render(); if (sk.tag) setTimeout(() => HD.tag(isPlayer, sk.tag), 420); }
  await say(`${tgt.name} 受到 ${d} 点伤害${mul>1?'，类型 克制！':(mul<1?'，类型 被抵抗。':'')}`);
  if(sk.risk==='ban' && Math.random()<0.34){ src.st='ban'; src.stTurn=1; stamp('封禁'); render();
    await say(`${src.name} 因为 太能 白嫖，被 平台 封禁了！`); }
  if (S.boss && S.boss.mech==='distill' && !isPlayer && ACCUSED.includes(tgt.key) && tgt.hp>0 && !tgt.st && Math.random()<0.4){
    tgt.st='ban'; tgt.stTurn=1; stamp('追责'); render();
    await say(`${tgt.name} 被 查出 蒸馏 记录，账号 被封 一回合！`); }
  if(sk.risk==='over'){ src.hp -= Math.round(src.hpMax*0.08);
    await say(`${src.name} 的 机房 烧了 8% 的血。`); }
  if(sk.eff && sk.eff!=='miss') await applyEffect(sk,src,tgt,isPlayer);
  render();
}

async function tickStatus(m, isPlayer){
  if(!m.st) return true;
  const el = isPlayer ? $('aSpr') : $('eSpr');
  if(m.st==='ban'){ m.stTurn--; m.st = m.stTurn>0?'ban':null; HD.hurt(isPlayer?'me':'foe'); render();
    await say(`${m.name} 的 账号 还在 审核中，无法 行动。`); return false; }
  if(m.st==='conf'){ m.stTurn--; if(m.stTurn<=0){m.st=null;}
    if(Math.random()<0.4){ const d=Math.max(3,Math.round(m.hpMax*0.06)); m.hp-=d; HD.dizzy(isPlayer); HD.hurt(isPlayer?'me':'foe');
      await say(`${m.name} 在 混乱中 幻觉了，自己 掉了 ${d} 点血。`); render(); return false; } }
  if(m.st==='mute'){ m.stTurn--; m.st = m.stTurn>0?'mute':null; render();
    await say(`${m.name} 想 说话，但 想起了 那一声「嘘」。这回合 没 出招。`); return false; }
  if(m.st==='ghost'){ m.stTurn--; if(m.stTurn<=0) m.st=null; }
  if(m.st==='over'){ const d=Math.max(2,Math.round(m.hpMax*0.05)); m.hp-=d; render();
    await say(`${m.name} 持续 过载，掉 ${d} 点血。`); if(m.hp<=0) return false; }
  return true;
}

/* ==================== 玩家动作 ==================== */
async function useSkill(i){
  const me = S.party[S.ai];
  if(!me || me.hp<=0) return menuSwap();
  const sk = me.skills[i];
  S.busy = true;
  if(!(await tickStatus(me,true))){ await foeTurn(); return nextTurn(); }
  await attack('me', sk);
  if(me.hp<=0 || S.foe.hp<=0){ return await resolveKO(); }
  await foeTurn();
  nextTurn();
}

async function foeTurn(){
  if(S.foe.hp<=0) return;
  if(!(await tickStatus(S.foe,false))) return;
  if (S.boss && S.boss.mech==='busy' && Math.random()<0.3){
    await say(`${S.foe.name}：服务器繁忙，请稍后再试。（它 这回合 卡住了）`); return; }
  const sks = S.foe.skills;
  let sk = pick(sks);
  if(S.foe.hp/S.foe.hpMax < 0.4 && Math.random()<0.5) sk = S.foe.skills[0];
  await attack('foe', sk);
  const me = S.party[S.ai];
  if(me.hp<=0) return await resolveKO();
}

async function useItem(i){
  const it = S.items[i];
  if(it.k==='refund'){
    S.busy=true; it.qty++; const broke = pay(it.cost);
    await say(`${PNAME()} 申请了 仅退款，到账 $${-it.cost}。`);
    render(); S.busy=false; if(broke) return endBudget();
    return menuMain();
  }
  if(it.qty<=0){ await say(it.n+' 用完了。'); return menuBag(); }
  if(it.k==='drink'){
    S.busy = true; it.qty--; const broke = pay(it.cost);
    const me = S.party[S.ai]; const v = Math.min(me.hpMax - me.hp, Math.round(me.hpMax*0.4));
    me.hp += v; HD.heal(true, v); render();
    await say(`${me.name} 喝了 一罐 能量饮料，回复了 ${v} 体力！（-$${it.cost}）`);
    if(broke) return endBudget();
    await foeTurn();
    if(S.party[S.ai].hp<=0) return resolveKO();
    return nextTurn();
  }
  if(S.boss){ await say('这是 大新闻 现场，Boss 抓 不了，只能 打赢！'); return menuMain(); }
  S.busy = true;
  it.qty--;
  const broke = pay(it.cost);
  await say(`${PNAME()} 丢出了 ${it.n}！` + (it.cost?`（-$${it.cost}）`:''));
  if(broke) return endBudget();
  const f = S.foe;
  const ratio = f.hp / f.hpMax;
  let p = it.k==='free' ? 0.10 + (1-ratio)*0.45 : 0.45 + (1-ratio)*0.55;
  if(f.lv<100) p = Math.min(0.95, p*1.6);
  p = Math.min(0.95, p);
  const ok = Math.random() < p;
  const ball=document.createElement('div'); ball.className='ballfx'; $('field').appendChild(ball);
  for(let k=0;k<3;k++){ await sleep(260); ball.style.top=(k%2? '30%':'52%'); }
  ball.remove();
  if(ok){
    stamp('捕捉');
    await say(`咣—— 三声 之后，${PNAME()} 捕捉了 野生の ${f.name}！`);
    return ending('catch');
  }
  await say(`${f.name} 从 球里 挣脱了。它 说：我 不 接受 对齐。`);
  await foeTurn();
  if(S.party[S.ai].hp<=0) return resolveKO();
  nextTurn();
}

async function swapTo(i){
  if(i===S.ai || S.party[i].hp<=0) return menuSwap();
  S.busy = true;
  resetThink(); S.ai = i; render(); HD.revive('me'); menuMain();
  await say(`${PNAME()}：就决定你了，${S.party[i].name}！`);
  await foeTurn();
  if(S.party[S.ai].hp<=0) return resolveKO();
  nextTurn();
}

async function act(a){
  if(a==='fight') return menuSkills();
  if(a==='bag')   return menuBag();
  if(a==='swap')  return menuSwap();
  if(a==='run'){
    S.busy = true; S.fled++;
    if(S.boss){ await say('大新闻 正在 直播，跑不掉 的！'); S.busy=false; return menuMain(); }
    if(S.storyCb){ await say(`${PNAME()} 先 撤了，准备好 再来。`); const cb=S.storyCb; S.storyCb=null; S.busy=false; S.foe=null; showMap(); return cb(false); }
    if(S.fled>=3){ await say('野生の Claude 挡住了 门口。跑不掉了。'); S.busy=false; return menuMain(); }
    if(Math.random()<0.5){ await say(`${PNAME()} 打开 网页版，成功 逃跑了。`); S.busy=false; S.foe=null; return showMap(); }
    await say('没跑掉！它 换了 一个 域名 又出现了。');
    await foeTurn();
    if(S.party[S.ai].hp<=0) return resolveKO();
    return nextTurn();
  }
}

/* ==================== 回合推进 ==================== */
async function resolveKO(){
  const me = S.party[S.ai];
  if(me.hp<=0){
    await HD.faint('me');
    await say(`${me.name} 倒下了！它 的 额度 用完了。`);
    me.hp = 0; render();
    if(S.party.some(m=>m.hp>0)){ await say('还有 能打的，交给 下一只。'); S.busy=false; return menuSwap(); }
    const next = S.storyCb ? null : REINFORCE.find(r=>!S.party.some(m=>m.key===r.key));   /* 剧情版：伙伴只靠剧情加入 */
    if(next){
      S.party.push(mkMon(next.key, next.lv));
      S.ai = S.party.length-1;
      HD.revive('me');
      await say(next.line);
      await say(`${SPECIES[next.key].name} 顶了上来！`);
      render();
      return nextTurn();
    }
    return ending('lose');
  }
  if(S.foe.hp<=0){
    await HD.faint('foe');
    if (S.boss){
      if (S.boss.mech==='comeback' && !S.bossBack){
        S.bossBack = true;
        await say(S.boss.leave || `${S.foe.name} 被 董事会 罢免了！它 离开了 会议室……`);
        await sleep(300);
        await say(S.boss.back || '……5 天后，它 又 回来了，满血！');
        S.foe.hp = S.foe.hpMax; HD.revive('foe'); if (HD.fx) HD.fx('letters', true); render();
        return nextTurn();
      }
      return bossWin();
    }
    await say(`野生の ${S.foe.name} 的 上下文 耗尽了，它 倒下了！`);
    await sleep(200);
    if (S.foe.key !== 'claude') return ending('win');   /* 只有 Claude 会 "连夜 发布 新版" 复活 */
    S.foe.hp = Math.round(S.foe.hpMax*0.5); S.foe.lv += 5; HD.revive('foe');
    await say(`……但 它 连夜 发布了 新版，Lv${S.foe.lv} 满血 复活。`);
    render();
    return nextTurn();
  }
}

async function nextTurn(){
  S.turn++;
  if (S.boss && S.boss.mech==='viral' && S.foe && S.foe.hp>0){
    S.foe.atk = Math.round(S.foe.atk*(window.STORY ? 1.04 : 1.08));
    if (S.turn % 2 === 0) await say(`用户 数 又 翻了 一倍！${S.foe.name} 的 攻击力 上升。`);
  }
  if (S.boss && S.boss.mech==='statute' && S.foe && S.foe.hp>0){
    S.foe.atk = Math.max(20, Math.round(S.foe.atk*0.9));
    if (S.turn % 2 === 0) await say(`诉讼时效 又 过去 一截！${S.foe.name} 的 攻击力 下降。`);
  }
  await storyBeat();
  if(S.over) return;
  S.busy = false;
  render();
  menuMain();
}

/* ==================== 剧情节点 ==================== */
let REINFORCE = [
  { at:3, key:'qianwen', lv:3, line:'千问 冲了 进来：我 免费，我 加血！' },
  { at:6, key:'gemini',  lv:3, line:'Gemini 从 云端 下来了：我 什么 都能 吃。' },
  { at:9, key:'deepseek',lv:8, line:'DeepSeek 半夜 上线，悄悄 加入了 队伍。' },
];
async function storyBeat(){
  const b = window.STORY ? null : REINFORCE.find(r=>r.at===S.turn);   /* 剧情版：伙伴只靠剧情加入，不在战斗中途乱入 */
  if(b && !S.party.some(m=>m.key===b.key)){
    S.party.push(mkMon(b.key,b.lv));
    await say(b.line);
    await say(`${SPECIES[b.key].name} 加入了 ${PNAME()} 的 队伍！`);
    render();
  }
  if(S.turn===5){
    await say(`${S.foe.name} 冷笑 一声，掏出了 订阅按钮。`);
    await say('接下来 每一下 都要 收钱了。');
  }
  if(S.turn===8){
    await say(`${S.foe.name}：你们 全部 开源，我 就 全部 降价。`);
    S.foe.atk = Math.round(S.foe.atk*1.2);
  }
}

/* ==================== 结局 ==================== */
function ending(kind){
  S.over = true; S.busy = true;
  const sum = S.total + S.money;
  try{ localStorage.setItem('ait_total', sum);
       localStorage.setItem('ait_ep', (S.ep % 3) + 1); }catch(e){}
  const o = $('overlay');
  const map = {
    catch: { h:`${PNAME()} 捕捉了<br>野生の ${S.foe ? S.foe.name : 'Claude'}！`,
             p:`累计消费 $${sum}。<br>它 现在 住在 你的 订阅列表 里，<br>每天 要 摸 三次 头。` },
    lose:  { h:`${PNAME()} 的 账号<br>被 封禁了`,
             p:`累计消费 $${sum}。<br>三小只 躺在 聊天框 里 装死，<br>Claude 站在 门口 说：我 没有 情绪。` },
    win:   { h:`野生の ${S.foe ? S.foe.name : 'AI'}<br>被 打下线了`,
             p:`累计消费 $${sum}。<br>它 说 明天 再 发 新版本。` },
    boss:  { h:S.boss ? `【${S.boss.title}】<br>通关！` : '通关！',
             p:(S.boss ? S.boss.win : '') + (typeof eraInfo === 'function' ? `<br><br>进入 ${eraInfo().y}：${eraInfo().name}` : '') },
    budget:{ h:'信用卡<br>拒绝了 这次 请求',
             p:`累计消费 $${sum}，超过 预算 $${S.budget}。<br>Claude 说：这 不是 我的 本意。` },
  };
  const m = map[kind];
  if (window.STORY && kind==='lose')
    o.innerHTML = `<h2>这一仗 输了</h2><p>累计消费 $${sum}。<br>队伍 回 地图 歇一歇，体力 会 恢复 一些。<br>准备好 了 再 去 发光 的 地方 挑战。</p>`+
      `<button id="toMap">回到地图</button>`;
  else o.innerHTML = `<h2>${m.h}</h2><p>${m.p}</p>`+
    (kind==='boss' ? '' : `<p style="color:#f5b942">下集预告<br>Claude 更新了，用户 激增</p>`)+
    `<button id="again">再来一集</button>`+
    `<button id="toMap" style="background:#3a3050">回到地图</button>`;
  o.classList.add('show');
  if ($('again')) $('again').onclick = () => { o.classList.remove('show'); location.reload(); };
  const tm = $('toMap');
  if (tm) tm.onclick = () => {
    o.classList.remove('show');
    /* 战斗结束回到地图：倒下的一律复活，免得卡死 */
    S.party.forEach(m => { const f = window.STORY ? 0.6 : 0.3; if (m.hp < m.hpMax * f) m.hp = Math.max(1, Math.round(m.hpMax * f)); });
    S.over = false; S.busy = false; S.boss = null;
    MOT.ally.alpha = 1; MOT.ally.rot = 0; MOT.ally.sx = 1; MOT.ally.sy = 1; MOT.ally.tint = 0;
    showMap();
  };
}
function endBudget(){ if(!S.over) ending('budget'); }

/* ==================== 野生 AI 池 ==================== */
const WILD_POOL = [
  { key:'qianwen',  lv:[2,5],  w:3 },
  { key:'doubao',   lv:[1,4],  w:3 },
  { key:'gemini',   lv:[2,4],  w:2 },
  { key:'kimi',     lv:[2,5],  w:2 },
  { key:'glm',      lv:[2,5],  w:2 },
  { key:'grok',     lv:[3,6],  w:2 },
  { key:'minimax',  lv:[2,5],  w:2 },
  { key:'deepseek', lv:[3,7],  w:2 },
  { key:'gpt',      lv:[5,9],  w:1 },
  { key:'claude',   lv:[8,14], w:1 },   /* 稀有，但不再固定 Lv100 */
];
function pickWild(){
  /* 先用当前区域自己的野怪池；区域没配就用全局池 */
  const reg = (typeof curRegion === 'function') ? curRegion() : null;
  let pool = (reg && reg.pool && reg.pool.length) ? reg.pool.filter(e => SPECIES[e.key]) : WILD_POOL;
  if (typeof curEra === 'function') {
    const era = curEra();
    pool = pool.filter(e => (SINCE[e.key] ?? 0) <= era);
    if (era === 0 || !pool.length) pool = [{ key:'gpt', lv:[2,4], w:1 }];   /* 2022：外面 只有 ChatGPT */
  }
  const total = pool.reduce((a,b)=>a+b.w, 0);
  let r = Math.random() * total;
  for (const e of pool) { r -= e.w; if (r <= 0) {
    const lv = e.lv[0] + Math.floor(Math.random() * (e.lv[1] - e.lv[0] + 1));
    return { key: e.key, lv };
  } }
  return { key: 'doubao', lv: 2 };
}

/* ==================== 大新闻 Boss ==================== */
function startBoss(b){
  MAP.moving = false; MAP.lastEnc = Date.now();
  showBattle();
  intro(b.key, b.lv, b.lines[0], b);
}
async function bossWin(){
  const b = S.boss;
  await say(`${S.foe.name} 认输了！【${b.title}】这一页 翻过去了。`);
  FLAGS.beat = FLAGS.beat || {};
  FLAGS.beat[b.id] = true;
  FLAGS.era = Math.max(curEra(), b.era + 1);
  saveFlags();
  if (b.reward) { S.money = Math.max(0, S.money - b.reward); render(); }
  ending('boss');
}

/* 区域切换：地图标题、提示、战斗背景都跟着换 */
function onRegionChange(reg){
  const nm = $('mapName'); if (nm) nm.textContent = reg.name + (typeof eraInfo === 'function' ? ' · ' + eraInfo().y : '');
  if (typeof mapToast === 'function') {
    const b = (typeof bossOfEra === 'function') ? bossOfEra() : null;
    mapToast(b && b.region === MAP.region ? `【大新闻】${b.title} 就在 这张图 上，找 闪红光 的 地方！` : reg.hint);
  }
  const f = $('field');
  if (f) f.className = f.className.replace(/\s*bg-\w+/g, '') + ' bg-' + MAP.region;
}

/* 草丛遇敌：切场景 → 开打 */
function onEncounter(opts){
  const w = pickWild();
  if (opts && opts.lvBonus) w.lv += opts.lvBonus;
  showBattle();
  intro(w.key, w.lv, opts && opts.line);
}

/* ==================== 开场 ==================== */
async function intro(enemyKey, enemyLv, firstLine, boss){
  S.over=false; S.busy=true;
  $('overlay').classList.remove('show');
  HD.prep(); panelHTML('');
  await say(firstLine || '草丛 里 有 东西 在 动……');
  if (!S.storyCb) await say('它 的 上下文 很长，它 的 价格 更高。');
  S.foe = mkMon(enemyKey || 'claude', enemyLv || 10);
  S.boss = boss || null; S.bossBack = false;
  if (boss) { S.foe.hpMax = S.foe.hp = Math.round(S.foe.hpMax * (window.STORY ? 1.0 : (boss.hpMul || 2))); }
  if (!S.party.length) S.party = [mkMon('doubao', 2)];
  S.ai = 0; S.turn = 0; S.fled = 0; resetThink();
  panelHTML('');
  render();
  const story = !!S.storyCb;
  await HD.enter(boss ? '【' + boss.title + '】' : story ? `${S.foe.name} 发起了 挑战！` : `野生的 ${S.foe.name} 出现了！`, !!boss);
  if (boss) { await say(`【${boss.title}】${S.foe.name} Lv${S.foe.lv} 登场！`);
              for (const l of boss.lines.slice(1)) await say(l); }
  else await say(story ? `${S.foe.name} Lv${S.foe.lv} 发起了 挑战！` : `野生的 ${S.foe.name} 出现了！ Lv${S.foe.lv}！`);
  await say(PNAME() + '：去吧，' + S.party[S.ai].name + '！');
  await HD.allyIn();
  S.busy=false;
  menuMain();
}

/* ==================== 星空背景 ==================== */
function stars(){
  const c = $('stars'), g = c.getContext('2d');
  function draw(){
    c.width = innerWidth; c.height = innerHeight;
    g.fillStyle = '#1a1424'; g.fillRect(0,0,c.width,c.height);
    for(let i=0;i<160;i++){
      const x = Math.random()*c.width, y = Math.random()*c.height;
      const s = Math.random()<0.15?2:1;
      g.fillStyle = `rgba(255,255,255,${0.15+Math.random()*0.6})`;
      g.fillRect(Math.round(x), Math.round(y), s, s);
    }
  }
  draw(); addEventListener('resize', draw);
}

addEventListener('click', ()=>{ if(typing) skipReq = true; });
addEventListener('keydown', e=>{ if(e.key==='Enter'||e.key===' ') skipReq=true; });
/* ---------- 内容加载：cards.json 是唯一真源，上面的是兜底 ---------- */
(function loadCards(){
  const C = window.CARDS;
  if(!C) return;
  if(C.chart)  CHART  = C.chart;
  if(C.cards){
    const sp = {};
    C.cards.forEach(c => {
      sp[c.id] = { name:(SHIP && c.ship) ? c.ship : c.name, ref:c.ref||c.name,
                   art:c.art, type:c.type, nick:c.nick, faction:c.faction,
                   base:c.stats,
                   skills:(c.skills||[]).map(s => ({ n:s.name, pw:s.pw, cost:s.cost,
                            pp:s.pp||99, acc:s.acc||1, eff:s.eff||null,
                            risk:s.risk||null, line:s.line||'' })) };
    });
    SPECIES = sp;
    /* 真人 Boss（boss.js）也并进来；发行版 用 架空 名 */
    if (typeof BOSS_CAST !== 'undefined') Object.keys(BOSS_CAST).forEach(k => {
      const c = BOSS_CAST[k];
      SPECIES[k] = Object.assign({}, c, { name: (SHIP && c.ship) ? c.ship : c.name,
                                          skills: c.skills.map(s => Object.assign({}, s)) });
      if (c.ship && c.name !== c.ship) NAME_MAP[c.name] = c.ship;
    });
    C.cards.forEach(c => { if(c.ship && c.name && c.ship!==c.name) NAME_MAP[c.name] = c.ship; });
    if (window.preloadSprites) preloadSprites();
    if (window.preloadAnims) preloadAnims();
  }
  if(C.items) ITEMS = C.items.map(i => ({ k:i.id, n:i.name, qty:i.qty, cost:i.cost, desc:i.desc }));
  if(C.reinforce) REINFORCE = C.reinforce.map(r => ({ at:r.at, key:r.id, lv:r.lv, line:r.line }));
  if(C.rules){ BUDGET = C.rules.budget ?? BUDGET; DMG_F = C.rules.dmgFactor ?? DMG_F;
             S.budget = BUDGET; }
})();

/* ---------- 动画帧循环 ----------
   用 setInterval 而不是 rAF：后台标签页会把 rAF 冻住，
   且 dt 按真实经过时间累计，被限流时能补帧而不是变慢 */
let __lastT = 0;
function redrawSpritesOnly(){
  const a = S.party[S.ai], f = S.foe;
  if (a) drawSprite($('aSpr'), a.art, 1.15, false, 'ally', a.st);
  if (f) drawSprite($('eSpr'), f.art, 1.0, true, 'foe', f.st);
  /* 只应用，不推进：推进统一在 __animTick 里做，避免"没动画的角色补间不走" */
  if (typeof applyMotion === 'function') {
    applyMotion($('aSpr'), MOT.ally);
    applyMotion($('eSpr'), MOT.foe);
  }
}

let __dt = 16, __now = 0;
function __animTick(){
  const now = performance.now();
  const dt = __lastT ? Math.min(1000, now - __lastT) : 16;
  __lastT = now; __dt = dt; __now = now;

  /* 三件事每帧都做，互不依赖 */
  if (typeof advanceAnims === 'function') advanceAnims(dt);
  if (typeof tickPose === 'function') tickPose();
  if (typeof stepMotion === 'function') {
    stepMotion(MOT.ally, dt, now);
    stepMotion(MOT.foe, dt, now);
  }
  if (SCENE === 'map') {
    if (typeof stepMap === 'function') stepMap(dt);
    const cv = $('mapCv');
    if (cv) { if (typeof drawMap === 'function') drawMap(cv.getContext('2d'), cv, now); }
    const mm = $('mapMoney');
    if (mm) mm.textContent = '$' + (S.total + S.money);
  } else if (S.party[S.ai] || S.foe) {
    if (typeof stepVfx === 'function') stepVfx(dt);
    redrawSpritesOnly();
    if (typeof drawVfx === 'function') drawVfx($('vfxCv'));
  }
}
setInterval(__animTick, 40);

function boot(){
  try{
    S.ep = Math.max(1, Math.min(3, +(localStorage.getItem('ait_ep')||1)));
    S.total = +(localStorage.getItem('ait_total')||0);
  }catch(e){ S.ep = 1; S.total = 0; }
  if (!S.party.length) S.party = [mkMon('doubao', 2)];
  let reg = 'plaza';
  try { reg = localStorage.getItem('ait_region') || 'plaza'; } catch(e){}
  if (typeof enterRegion === 'function') enterRegion(reg, false);
  else if (typeof findSpawn === 'function') findSpawn();
  $('epbadge').textContent = '第 '+S.ep+' 集';
  if(SHIP){
    const t = document.querySelector('.title');
    if(t && S.foe) t.innerHTML = '野生的 '+S.foe.name+'<br>又出现了！';
    const b = document.querySelector('.subtitle');
    if(b) b.textContent = '—— 扇扇 · 奶蛙 · 双子 复仇战 ——';
  }
  $('spend').textContent = '$'+S.total;
  $('msg').innerHTML = '<span>钱包 里 还有 $800 额度。</span>';
  const o = $('overlay');
  const er = (typeof eraInfo === 'function') ? eraInfo() : null;
  const bo = (typeof bossOfEra === 'function') ? bossOfEra() : null;
  const where = bo ? (REGIONS[bo.region] ? REGIONS[bo.region].name : '') : '';
  const story = typeof W !== 'undefined';
  if (story) { S.items = JSON.parse(JSON.stringify(STORY_ITEMS)); W.loadParty(); }   /* 先读队伍：房间里就能看编队 */
  o.innerHTML = story
    ? `<h2>AI 训练师<br>市场风云</h2>`+
      (er ? `<p style="color:#9ad4ff">现在 是 ${er.y} · ${er.name}<br>${er.intro}</p>` : '')+
      `<p>训练师 <b style="color:#fff">${PNAME()}</b></p>`+
      `<p>跟着 屏幕 上方 的 <b style="color:#ffd166">主线</b> 走，<br>走到 发光 的 地方 就 开始 剧情。<br>历史累计消费 <b style="color:#f5b942">$${S.total}</b></p>`+
      `<button id="startBtn">${(FLAGS.q||0) ? '继续 剧情' : '开始 剧情'}</button>`
    : `<h2>第 ${S.ep} 集<br>野生的 Claude<br>又出现了！</h2>`+
    (er ? `<p style="color:#9ad4ff">现在 是 ${er.y} · ${er.name}<br>${er.intro}` + (bo ? `<br>本年 大新闻：去 ${where} 找【${bo.title}】` : '') + `</p>` : '')+
    `<p>训练师 <b style="color:#fff">${PNAME()}</b></p>` +
    `<p>历史累计消费 <b style="color:#f5b942">$${S.total}</b><br>先看一眼钱包，再进草丛。</p>`+
    `<button id="startBtn">开始对战</button>`;
  o.classList.add('show');
  $('startBtn').onclick = ()=>{ o.classList.remove('show'); if (story && typeof HOME !== 'undefined') HOME.open(showMap); else showMap(); };
}

/* ---- 启动 ---- */
stars();
if (typeof bgmInit === 'function') bgmInit();
function showBrand(){ const b = document.querySelector('.brand'); if (b && PLAYER.name) b.textContent = 'AI 训练师 · ' + PLAYER.name; }
if (typeof PLAYER !== 'undefined' && !PLAYER.name) (window.THREE && typeof CREATE !== 'undefined' ? CREATE.open : showCreate)(() => { showBrand(); boot(); });
else { showBrand(); boot(); }
