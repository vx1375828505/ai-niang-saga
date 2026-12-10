{
const $=id=>document.getElementById(id);
const sleep=ms=>new Promise(r=>setTimeout(r,ms));
function fit(){const s=Math.min(innerWidth/390,innerHeight/844);$('app').style.transform=`scale(${s})`}addEventListener('resize',fit);fit();

/* ---------- scenes ---------- */
const SCENES=[['开源丛林','2025 · 开源冲击','bb_forest.jpg','丛林'],['流量草原','2023 · 百模大战','bb_meadow.jpg','草原'],['枫叶谷','2024 · 价格战','bb_autumn.jpg','枫叶'],['Boss 擂台','2026 · 世纪官司','bb_arena.jpg','擂台']];
SCENES.forEach((s,i)=>{const b=document.createElement('button');b.textContent=s[3];b.onclick=()=>scene(i);$('pick').appendChild(b)});
function scene(i){const s=SCENES[i];$('bg').src=s[2];$('loc').innerHTML=s[0]+'<small>'+s[1]+'</small>';[...$('pick').children].forEach((b,k)=>b.classList.toggle('on',k===i))}
scene(0);

/* ---------- magic rings ---------- */
function ring(id,col){let h=`<defs><radialGradient id="${id}g"><stop offset="0" stop-color="${col}" stop-opacity=".6"/><stop offset="1" stop-color="${col}" stop-opacity="0"/></radialGradient></defs><ellipse cx="100" cy="30" rx="98" ry="28" fill="url(#${id}g)"/><g style="transform-origin:100px 30px;transform:scaleY(.28)"><g class="spin" style="transform-origin:100px 30px">`;
 for(const [r,w,d] of [[90,1.6,''],[74,1,'5 4'],[56,1.3,''],[40,.9,'2 5']])h+=`<circle cx="100" cy="30" r="${r}" fill="none" stroke="${col}" stroke-width="${w*2.4}" stroke-dasharray="${d}"/>`;
 for(let k=0;k<6;k++){const a=k/6*Math.PI*2,b=a+Math.PI*2/3;h+=`<line x1="${100+Math.cos(a)*74}" y1="${30+Math.sin(a)*74}" x2="${100+Math.cos(b)*74}" y2="${30+Math.sin(b)*74}" stroke="${col}" stroke-width="1.6" opacity=".7"/>`}
 $(id).innerHTML=h+'</g></g>'}
ring('r1','#7ab8ff');ring('r2','#ffd76a');

/* ---------- particle / effect engine (canvas is 2x field) ---------- */
const cv=$('fx'),g=cv.getContext('2d');let P=[];
const ME={x:214,y:840,hand:{x:300,y:800}},FOE={x:606,y:390,feet:{x:606,y:580}};
function add(p){P.push(Object.assign({life:1,vx:0,vy:0,g:0,size:3,col:'#fff',drag:.98,kind:'dot',decay:.02},p))}
const fxObjs=[];function obj(o){o.t=0;fxObjs.push(o);return o}
for(let k=0;k<40;k++)add({x:Math.random()*780,y:Math.random()*1120,vx:(Math.random()-.5)*.3,vy:-.2-Math.random()*.4,size:1+Math.random()*2.5,col:'#fff7d6',life:1e9,decay:0,kind:'mote',ph:Math.random()*6});
function burst(x,y,c1,c2,n=60,spd=16){for(let k=0;k<n;k++){const a=Math.random()*Math.PI*2,s=3+Math.random()*spd;add({x,y,vx:Math.cos(a)*s,vy:Math.sin(a)*s,size:2+Math.random()*4,col:k%2?c1:c2,decay:.02+Math.random()*.02,kind:'streak',drag:.9})}
 for(let k=0;k<12;k++){const a=Math.random()*Math.PI*2,s=1+Math.random()*3;add({x,y,vx:Math.cos(a)*s,vy:Math.sin(a)*s-1,size:12+Math.random()*16,col:c2,decay:.025,kind:'glow',drag:.95})}
 add({x,y,size:20,col:c1,decay:.05,kind:'shock'})}
function rise(x,y,col,n=70,w=120,h=200){for(let k=0;k<n;k++)add({x:x+(Math.random()-.5)*w,y:y+(Math.random()-.5)*h,vx:(Math.random()-.5)*.6,vy:-1-Math.random()*3,size:2+Math.random()*4,col,decay:.008+Math.random()*.01,kind:'glow2',drag:1})}
function converge(x,y,col,n=50){for(let k=0;k<n;k++){const a=Math.random()*Math.PI*2,r=120+Math.random()*120;add({x:x+Math.cos(a)*r,y:y+Math.sin(a)*r,vx:-Math.cos(a)*r/40,vy:-Math.sin(a)*r/40,size:2+Math.random()*3,col,decay:.025,kind:'streak',drag:1,delay:Math.floor(Math.random()*30)})}}
function stars(x,y){for(let k=0;k<40;k++){const a=Math.random()*Math.PI*2,s=3+Math.random()*9;add({x,y,vx:Math.cos(a)*s,vy:Math.sin(a)*s,size:4+Math.random()*6,col:k%3?'#e8dcff':'#ffd76a',decay:.015,kind:'star',drag:.93})}}
function glowDot(x,y,r,col,a=1){const gr=g.createRadialGradient(x,y,0,x,y,r);gr.addColorStop(0,col);gr.addColorStop(1,col.slice(0,7)+'00');g.globalAlpha=a;g.fillStyle=gr;g.beginPath();g.arc(x,y,r,0,7);g.fill()}
function tick(){g.clearRect(0,0,780,1120);g.globalCompositeOperation='lighter';
 P=P.filter(p=>{if(p.delay){p.delay--;return true}
  if(p.kind==='mote'){p.ph+=.03;p.x+=p.vx+Math.sin(p.ph)*.3;p.y+=p.vy;if(p.y<-10){p.y=1130;p.x=Math.random()*780}g.globalAlpha=.35+.3*Math.sin(p.ph*1.7);g.fillStyle=p.col;g.beginPath();g.arc(p.x,p.y,p.size,0,7);g.fill();return true}
  p.x+=p.vx;p.y+=p.vy;p.vx*=p.drag;p.vy=p.vy*p.drag+p.g;p.life-=p.decay;if(p.life<=0)return false;g.globalAlpha=Math.min(1,p.life*1.4);
  if(p.kind==='streak'){g.strokeStyle=p.col;g.lineWidth=p.size*p.life;g.beginPath();g.moveTo(p.x,p.y);g.lineTo(p.x-p.vx*3,p.y-p.vy*3);g.stroke()}
  else if(p.kind==='glow'||p.kind==='glow2'){glowDot(p.x,p.y,p.size*(p.kind==='glow'?(1.5-p.life):1),p.col,Math.min(1,p.life*1.4))}
  else if(p.kind==='shock'){const r=(1-p.life)*240;g.strokeStyle=p.col;g.lineWidth=14*p.life;g.beginPath();g.ellipse(p.x,p.y,r,r*.75,0,0,7);g.stroke()}
  else if(p.kind==='star'){g.save();g.translate(p.x,p.y);g.rotate(p.life*6);g.fillStyle=p.col;g.beginPath();for(let i=0;i<8;i++){const r=i%2?p.size*.35:p.size;const a=i/8*Math.PI*2;g.lineTo(Math.cos(a)*r,Math.sin(a)*r)}g.fill();g.restore()}
  else if(p.kind==='paper'){p.rot+=p.vr;g.save();g.translate(p.x,p.y);g.rotate(p.rot);g.scale(1,Math.cos(p.rot*2));g.globalCompositeOperation='source-over';g.fillStyle='#fff8e8';g.fillRect(-7,-9,14,18);g.fillStyle='#e0b88a';for(let i=0;i<4;i++)g.fillRect(-5,-6+i*4,10,1.5);g.restore()}
  return true});
 for(let i=fxObjs.length-1;i>=0;i--){const o=fxObjs[i];o.t++;g.save();const done=o.draw(o);g.restore();if(done)fxObjs.splice(i,1)}
 g.globalAlpha=1;g.globalCompositeOperation='source-over';requestAnimationFrame(tick)}
tick();
const bez=(a,b,c,t)=>(1-t)*(1-t)*a+2*(1-t)*t*b+t*t*c;

/* ===== skill effects (each returns a promise resolving at impact) ===== */
// 长文写作：一串发光的字从书里飞出，弧线砸向对手，炸成纸片
function fxTextBarrage(from,to){const glyphs='文字章段论稿言篇'.split('');return new Promise(res=>{let hits=0;const N=12;
 for(let k=0;k<N;k++){const cx=(from.x+to.x)/2+(Math.random()-.5)*260,cy=Math.min(from.y,to.y)-140-Math.random()*200;const ch=glyphs[k%glyphs.length];const delay=k*5;const dur=34;const trail=[];
  obj({draw(o){const t=(o.t-delay)/dur;if(t<0)return false;if(t>=1){burst(to.x+(Math.random()-.5)*60,to.y+(Math.random()-.5)*80,'#ffd76a','#ff7a3c',10,9);for(let i=0;i<3;i++)add({x:to.x,y:to.y,vx:(Math.random()-.5)*8,vy:-3-Math.random()*5,g:.25,drag:.97,kind:'paper',rot:Math.random()*6,vr:(Math.random()-.5)*.3,decay:.012});if(++hits===N)res();if(hits===1)res.first&&res.first();return true}
   const e=t*t*(3-2*t);const x=bez(from.x,cx,to.x,e),y=bez(from.y,cy,to.y,e);trail.push([x,y]);if(trail.length>9)trail.shift();
   trail.forEach(([tx,ty],i)=>glowDot(tx,ty,6+i*1.6,'#ff9a3d',.12+i*.05));glowDot(x,y,34,'#ffb347',.9);
   g.globalCompositeOperation='source-over';g.globalAlpha=1;g.font='bold 34px system-ui,"PingFang SC","WenQuanYi Zen Hei"';g.textAlign='center';g.textBaseline='middle';g.lineWidth=5;g.strokeStyle='#a33a00';g.strokeText(ch,x,y);g.fillStyle='#fff6d8';g.fillText(ch,x,y);return false}})}})}
// 深度思考：蓄力（思考环 + 聚光）→ 天降光柱
async function fxDeepThink(from,to){const ringO=obj({life:1,draw(o){const t=o.t/70;if(o.kill)return true;g.translate(from.x,from.y-60);for(let i=0;i<3;i++){g.save();g.rotate(o.t*.04*(i%2?-1:1)+i);g.scale(1,.45+i*.08);g.strokeStyle=i===1?'#fff1b0':'#ffd76a';g.globalAlpha=Math.min(1,t)*.9;g.lineWidth=3;g.setLineDash([18,10]);g.beginPath();g.arc(0,0,90+i*26,0,7);g.stroke();g.restore()}glowDot(0,0,120,'#ffe9a0',.35*Math.min(1,t));return false}});
 converge(from.x,from.y-60,'#fff1b0',70);await sleep(1300);ringO.kill=true;
 // beam
 let hit=null;const p=new Promise(r=>hit=r);
 obj({draw(o){const t=o.t/56;if(t>=1)return true;const w=(t<.15?t/.15:1-(t-.15)/.85)*90+10*Math.sin(o.t*.9);
  const gr=g.createLinearGradient(to.x-w,0,to.x+w,0);gr.addColorStop(0,'#ffd76a00');gr.addColorStop(.35,'#ffd76acc');gr.addColorStop(.5,'#ffffff');gr.addColorStop(.65,'#ffd76acc');gr.addColorStop(1,'#ffd76a00');g.fillStyle=gr;g.globalAlpha=1;g.fillRect(to.x-w,0,w*2,FOE.feet.y);
  glowDot(to.x,FOE.feet.y,w*2.2,'#fff1b0',.8);if(o.t===4){hit();burst(to.x,FOE.feet.y-40,'#ffffff','#ffd76a',90,20)}if(o.t%6===0)burst(to.x,FOE.feet.y-20,'#fff1b0','#ffd76a',8,10);return false}});
 return p}
// 对齐说教：紫色声波一圈圈推过去，对手头上转圈圈（混乱）
function fxPreach(from,to){return new Promise(res=>{let n=0;for(let k=0;k<5;k++)obj({draw(o){const t=(o.t-k*9)/40;if(t<0)return false;if(t>=1){if(++n===1)res();return true}
  const x=from.x+(to.x-from.x)*t,y=from.y-40+(to.y-from.y+40)*t;g.translate(x,y);g.rotate(Math.atan2(to.y-from.y,to.x-from.x));g.strokeStyle='#c79bff';g.lineWidth=8*(1-t)+2;g.globalAlpha=1-t*.5;g.shadowColor='#a35bff';g.shadowBlur=16;g.beginPath();g.arc(-40,0,60+t*40,-.7,.7);g.stroke();
  if(k===0){g.rotate(-Math.atan2(to.y-from.y,to.x-from.x));g.globalCompositeOperation='source-over';g.font='bold 26px system-ui,"PingFang SC","WenQuanYi Zen Hei"';g.fillStyle='#f3e8ff';g.textAlign='center';g.fillText(['规','则','原','则'][Math.floor(o.t/8)%4],0,-60)}return false}})})}
function fxDizzy(at){obj({draw(o){if(o.t>160)return true;g.translate(at.x,at.y-170);for(let i=0;i<3;i++){const a=o.t*.08+i*2.1;const x=Math.cos(a)*50,y=Math.sin(a)*14;g.save();g.translate(x,y);g.rotate(o.t*.1);g.fillStyle='#ffe066';g.beginPath();for(let j=0;j<10;j++){const r=j%2?6:14,b=j/10*Math.PI*2;g.lineTo(Math.cos(b)*r,Math.sin(b)*r)}g.fill();g.restore()}return false}})}
// 账号封禁：红色封印章从天砸下 + 锁链交叉
function fxBan(to){return new Promise(res=>{obj({draw(o){const t=o.t/90;if(t>=1)return true;g.translate(to.x,to.y);
  const s=o.t<12?3-2*(o.t/12):1;if(o.t===12){res();burst(to.x,to.y,'#ff4d4d','#ff9a9a',50,14)}
  const a=o.t<12?o.t/12:(t>.8?(1-t)/.2:1);g.globalAlpha=a;
  // chains
  if(o.t>12){const L=Math.min(1,(o.t-12)/10)*220;g.strokeStyle='#ffb0b0';g.lineWidth=7;g.setLineDash([16,8]);g.shadowColor='#ff3030';g.shadowBlur=14;for(const r of [.7,-.7]){g.save();g.rotate(r);g.beginPath();g.moveTo(-L,0);g.lineTo(L,0);g.stroke();g.restore()}g.setLineDash([])}
  g.scale(s,s);g.shadowColor='#ff2020';g.shadowBlur=24;g.strokeStyle='#ff3b3b';g.lineWidth=8;g.beginPath();g.arc(0,0,70,0,7);g.stroke();g.lineWidth=3;g.beginPath();g.arc(0,0,58,0,7);g.stroke();
  g.globalCompositeOperation='source-over';g.fillStyle='#ff3b3bdd';g.font='900 70px system-ui,"PingFang SC","WenQuanYi Zen Hei"';g.textAlign='center';g.textBaseline='middle';g.fillText('封',0,4);return false}})})}
// 千问·超长上下文：蓝色数据长带（代码字符）波浪状卷过去
function fxDataRibbon(from,to){const chars='{}<>01;=()[]/#'.split('');return new Promise(res=>{let fired=false;obj({draw(o){const t=o.t/60;if(t>=1.3)return true;g.globalCompositeOperation='lighter';
  for(let strand=0;strand<3;strand++){for(let i=0;i<40;i++){const u=i/40;const head=Math.min(1,t*1.4);if(u>head)break;const tail=Math.max(0,t*1.4-.9);if(u<tail)continue;
   const x=from.x+(to.x-from.x)*u,y=from.y+(to.y-from.y)*u+Math.sin(u*10+o.t*.25+strand*2)*(30+strand*10)*(1-u*.3);
   glowDot(x,y,14,'#4a8aff',.35);g.globalAlpha=.95;g.fillStyle=strand===1?'#ffffff':'#bfe0ff';g.font='bold 18px monospace';g.fillText(chars[(i+strand*3+o.t)%chars.length],x-5,y+6)}}
  if(!fired&&t*1.4>=1){fired=true;res();burst(to.x,to.y,'#bfe0ff','#4a8aff',60,14)}return false}})})}
// 千问·流量压制：一道蓝色冲击波从地面推过来
function fxWave(from,to){return new Promise(res=>{let f=false;obj({draw(o){const t=o.t/40;if(t>=1.4)return true;const x=from.x+(to.x-from.x)*Math.min(1,t),y=from.y+(to.y-from.y)*Math.min(1,t);g.translate(x,y);g.rotate(Math.atan2(to.y-from.y,to.x-from.x));g.globalAlpha=t>1?(1.4-t)/.4:1;
  const gr=g.createLinearGradient(-160,0,40,0);gr.addColorStop(0,'#4a8aff00');gr.addColorStop(1,'#bfe0ff');g.fillStyle=gr;g.beginPath();g.moveTo(-160,-20);g.quadraticCurveTo(30,-90,40,0);g.quadraticCurveTo(30,90,-160,20);g.fill();
  if(!f&&t>=1){f=true;res();burst(to.x,to.y,'#bfe0ff','#4a8aff',70,16)}return false}})})}

/* ===== casting poses (Web Animations on the .body) ===== */
const body=u=>$(u).querySelector('.body');
const POSE={
 book:[{transform:'none'},{transform:'translate(-6px,4px) rotate(-6deg) scale(1.04,.95)',offset:.3},{transform:'translate(8px,-16px) rotate(5deg) scale(.98,1.05)',offset:.55},{transform:'translate(6px,-12px) rotate(4deg)',offset:.85},{transform:'none'}],
 charge:[{transform:'none'},{transform:'scale(1.06,.9)',offset:.15},{transform:'translate(-2px,0) scale(1.06,.9)',offset:.3},{transform:'translate(2px,0) scale(1.06,.9)',offset:.45},{transform:'translate(-2px,0) scale(1.06,.9)',offset:.6},{transform:'translateY(-46px) scale(.96,1.06)',offset:.78},{transform:'translateY(-40px)',offset:.9},{transform:'none'}],
 preach:[{transform:'none'},{transform:'translateX(10px) rotate(6deg)',offset:.2},{transform:'translateX(0) rotate(-2deg)',offset:.4},{transform:'translateX(10px) rotate(6deg)',offset:.6},{transform:'translateX(0) rotate(-2deg)',offset:.8},{transform:'none'}],
 point:[{transform:'none'},{transform:'translate(-8px,0) rotate(-4deg)',offset:.25},{transform:'translate(22px,-6px) rotate(8deg) scale(1.03)',offset:.45},{transform:'translate(20px,-6px) rotate(8deg)',offset:.75},{transform:'none'}],
 fan:[{transform:'none'},{transform:'translate(8px,0) rotate(8deg)',offset:.3},{transform:'translate(-20px,4px) rotate(-10deg) scale(1.04)',offset:.5},{transform:'translate(-16px,2px) rotate(-8deg)',offset:.8},{transform:'none'}],
 hop:[{transform:'none'},{transform:'scale(1.05,.92)',offset:.2},{transform:'translateY(-30px) scale(.97,1.05)',offset:.5},{transform:'scale(1.04,.94)',offset:.8},{transform:'none'}]};
function pose(unit,name,ms,aura){const u=$(unit);if(aura)u.classList.add(aura);return body(unit).animate(POSE[name],{duration:ms,easing:'ease-in-out'}).finished.then(()=>aura&&u.classList.remove(aura))}

/* ---------- helpers ---------- */
function shake(power=10,ms=380){const c=$('cam');const t0=performance.now();(function f(){const t=(performance.now()-t0)/ms;if(t>=1){c.style.transform='';return}const k=power*(1-t);c.style.transform=`translate(${(Math.random()-.5)*2*k}px,${(Math.random()-.5)*2*k}px)`;requestAnimationFrame(f)})()}
function tween(el,from,to,ms,fmt){const t0=performance.now();(function f(){const t=Math.min(1,(performance.now()-t0)/ms);const e=1-Math.pow(1-t,3);el.textContent=fmt(Math.round(from+(to-from)*e));if(t<1)requestAnimationFrame(f)})()}
function pop(cls,text,x,y){const d=document.createElement('div');d.className=cls;d.textContent=text;d.style.left=x+'px';d.style.top=y+'px';$('field').appendChild(d);setTimeout(()=>d.remove(),1400)}
function setHp(v,gh,pct){v.style.width=pct+'%';v.classList.toggle('mid',pct<=50&&pct>20);v.classList.toggle('low',pct<=20);setTimeout(()=>gh.style.width=pct+'%',10)}
function hurt(unit){const u=$(unit);u.classList.add('flash','hurt');setTimeout(()=>u.classList.remove('flash'),130);setTimeout(()=>u.classList.remove('hurt'),460)}
let typing=0;
async function say(html,hint){const id=++typing;const el=$('say');const plain=html.replace(/<[^>]+>/g,'');
 for(let i=1;i<=plain.length;i++){if(id!==typing)return;el.textContent=plain.slice(0,i);await sleep(26)}
 el.innerHTML=html+(hint?`<span class="hint">💡 ${hint}</span>`:'')}
function anim(el,frames,opt){return el.animate(frames,opt).finished}
const CUTCOL={wen:'linear-gradient(90deg,#ff5a3c,#ff9f43 60%,#ffd76a)',fu:'linear-gradient(90deg,#6b2fd0,#a35bff 60%,#e2c8ff)',gold:'linear-gradient(90deg,#d99a00,#ffd76a 60%,#fff4c8)',foe:'linear-gradient(90deg,#3a63e8,#6fb6ff 60%,#b8e0ff)'};
async function cutin(kind,name,who,img){const c=$('cut');c.className=kind==='foe'?'foeCut':'';c.querySelector('.band').style.background=CUTCOL[kind];c.querySelector('.name').textContent=name;c.querySelector('.who').textContent=who;c.querySelector('img').src=img;
 $('dim').style.opacity=.5;void c.offsetWidth;c.classList.add('go');await sleep(1000);c.classList.remove('go');$('dim').style.opacity=0}
async function press(id){const el=$(id),r=el.getBoundingClientRect(),a=$('app').getBoundingClientRect(),s=a.width/390;const f=$('finger');
 f.style.left=((r.left-a.left)/s+r.width/s/2-22)+'px';f.style.top=((r.top-a.top)/s+r.height/s/2-22)+'px';f.style.opacity=1;await sleep(450);el.classList.add('press');await sleep(160);el.classList.remove('press');f.style.opacity=0}
async function wipeIn(){const w=$('wipe');w.innerHTML='';for(let i=0;i<8;i++){const b=document.createElement('i');b.style.top=(i*14-8)+'%';w.appendChild(b)}
 const bars=[...w.children];$('banner').style.opacity=1;await anim($('banner'),[{transform:'scaleX(0)'},{transform:'scaleX(1)'}],{duration:300,easing:'cubic-bezier(.2,1.4,.4,1)'});await sleep(700);
 anim($('banner'),[{opacity:1},{opacity:0}],{duration:250,fill:'forwards'}).then(()=>$('banner').style.opacity=0);
 await Promise.all(bars.map((b,i)=>anim(b,[{transform:'skewY(-12deg) translateX(0)'},{transform:`skewY(-12deg) translateX(${i%2?'':'-'}110%)`}],{duration:520,delay:i*40,easing:'cubic-bezier(.7,0,.3,1)',fill:'forwards'})))}

/* ---------- battle state ---------- */
let eHp=100,mHp=842,sealed=false,dizzy=false;
const SK=[
 {name:'长文写作',kind:'wen',dmg:34,tag:'克制 ×2 效果拔群！',async run(){const p=pose('me','book',1100,'aura-o');await sleep(380);await fxTextBarrage(ME.hand,FOE);await p}},
 {name:'深度思考',kind:'gold',dmg:42,tag:'必中 · 暴击！',async run(){pose('me','charge',1900,'aura-g');await fxDeepThink({x:ME.x,y:ME.y-40},FOE)}},
 {name:'对齐说教',kind:'fu',dmg:6,tag:'混乱！',async run(){const p=pose('me','preach',1300,'aura-p');await sleep(200);await fxPreach(ME.hand,FOE);await p;fxDizzy(FOE);dizzy=true}},
 {name:'账号封禁',kind:'fu',dmg:8,tag:'封印 1 招！',async run(){await pose('me','point',700,'aura-p');await fxBan(FOE);sealed=true}}];
async function playerTurn(i){const s=SK[i];await cutin(s.kind,s.name,'CLAUDE','claude.png');await say(`<em>Claude</em> 使用了 ${s.name}！`);
 await s.run();hurt('foe');shake(s.dmg>30?14:7,s.dmg>30?440:300);$('whiteout').animate([{opacity:s.dmg>30?.5:.2},{opacity:0}],{duration:180});
 eHp=Math.max(0,eHp-s.dmg);pop('num','-'+Math.round(s.dmg*5),226,150);setTimeout(()=>pop('tag',s.tag,214,126),90);setHp($('eHp'),$('eGh'),eHp);
 if(i===0||i===2){$('intent').style.opacity=0}
 const st=$('conf');if(sealed){st.textContent='封印';st.style.background='#e8243c';st.style.boxShadow='0 0 8px #ff3050';st.style.opacity=1}else if(dizzy){st.textContent='混乱';st.style.background='#a35bff';st.style.opacity=1}
 await sleep(800)}
async function foeTurn(n){
 if(sealed){sealed=false;await say('千问 的招式被 <em>封印</em> 了，什么也做不了！');$('conf').style.opacity=0;await sleep(1100);return}
 if(dizzy&&Math.random()<.5){dizzy=false;await say('千问 晕头转向，打到了自己！');hurt('foe');eHp=Math.max(1,eHp-5);setHp($('eHp'),$('eGh'),eHp);$('conf').style.opacity=0;await sleep(1000);return}
 dizzy=false;$('conf').style.opacity=0;
 const big=n%2===1;const name=big?'流量压制':'超长上下文';
 await cutin('foe',name,'QWEN','qianwen.png');await say(`<em>千问</em> 使用了 ${name}！`);
 const p=pose('foe','fan',900,'aura-b');await sleep(300);await (big?fxWave(FOE,ME):fxDataRibbon(FOE,ME));await p;
 hurt('me');shake(10,340);const d=big?128:94;pop('num small','-'+d,80,360);const before=mHp;mHp=Math.max(1,mHp-d);setHp($('mHp'),$('mGh'),mHp/10);tween($('mNum'),before,mHp,700,v=>'HP '+v+'/1000');
 await sleep(900)}
async function enter(){
 eHp=100;mHp=842;sealed=dizzy=false;const foe=$('foe'),me=$('me');
 $('pe').className='plate out-l';$('pm').className='plate out-r';$('intent').style.opacity=0;const st=$('conf');st.textContent='混乱';st.style.opacity=0;
 setHp($('eHp'),$('eGh'),100);setHp($('mHp'),$('mGh'),84.2);$('mNum').textContent='HP 842/1000';$('xp').style.width='64%';$('mXp').textContent='EXP 64%';$('mLv').textContent='Lv12';
 foe.style.opacity=1;foe.getAnimations().forEach(a=>a.cancel());
 const wipe=wipeIn();
 anim(foe,[{transform:'translateX(200px)',filter:'brightness(0)'},{transform:'translateX(0)',filter:'brightness(0)',offset:.7},{transform:'translateX(0)',filter:'brightness(1)'}],{duration:1500,easing:'cubic-bezier(.2,.9,.3,1)'});
 anim(me,[{transform:'translateX(-220px)'},{transform:'translateX(0)'}],{duration:1300,delay:300,easing:'cubic-bezier(.2,.9,.3,1)'});
 await wipe;$('pe').className='plate';await sleep(150);$('pm').className='plate';
 await say('野生的 <em>千问</em> 出现了！');await sleep(500);$('intent').style.opacity=1;await say('<em>千问</em> 开始蓄力了……','长文 克制 代码 · 选【长文写作】伤害 ×2')}
async function victory(){const foe=$('foe');await sleep(300);rise(FOE.x,FOE.y,'#cfe3ff',90);
 await anim(foe,[{opacity:1,filter:'brightness(1)'},{opacity:1,filter:'brightness(3)',offset:.3},{opacity:0,filter:'brightness(3)',transform:'translateY(-30px) scaleY(1.1)'}],{duration:900,fill:'forwards'});
 await say('千问 倒下了！获得 <em>+120 EXP</em>　融资 <em>+$60</em>');$('xp').style.width='100%';tween($('mXp'),64,100,900,v=>'EXP '+v+'%');await sleep(1000);
 pose('me','hop',700,'aura-g');stars(ME.x,ME.y-120);rise(ME.x,ME.y-40,'#ffd76a',60);$('mLv').textContent='Lv13';$('xp').style.transition='none';$('xp').style.width='0%';void $('xp').offsetWidth;$('xp').style.transition='';$('xp').style.width='8%';$('mXp').textContent='EXP 8%';
 $('lvup').style.opacity=1;await anim($('lvup'),[{transform:'scale(2.5)',opacity:0},{transform:'scale(1)',opacity:1,offset:.2},{transform:'scale(1)',opacity:1,offset:.8},{transform:'translateY(-20px)',opacity:0}],{duration:2200,easing:'cubic-bezier(.2,1.4,.4,1)',fill:'forwards'});
 $('lvup').style.opacity=0;await say('Claude 升到了 <em>Lv13</em>，学会了新招【引用溯源】！');await sleep(1600)}
let pick=null;document.querySelectorAll('.sk').forEach((el,i)=>el.addEventListener('click',()=>pick&&pick(i)));
async function choose(auto){await sleep(500);const r=await Promise.race([sleep(1500).then(()=>auto),new Promise(res=>pick=res)]);pick=null;await press('sk'+r);return r}
const ORDER=[0,3,2,1,0,1];
(async function loop(){for(;;){await enter();await sleep(700);let turn=0;
  while(eHp>0){const i=await choose(ORDER[turn%ORDER.length]);await playerTurn(i);if(eHp<=0)break;await foeTurn(turn);turn++;await say('轮到你了。',turn===1?'对手蓄力被打断了，试试【账号封禁】封它一招':'');}
  await victory();await sleep(500)}})();
Promise.all([...document.images].map(i=>i.complete?1:new Promise(r=>i.onload=i.onerror=r))).then(()=>window.READY=1);
}
