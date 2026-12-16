// 地图在主游戏的数据上作画。只读取 MapLayouts.kt，不反写逻辑和路径。
// node maps.cjs [地图 id ...]     依赖 sharp 和 @napi-rs/canvas
const {createCanvas,loadImage}=require("@napi-rs/canvas")
const sharp=require("sharp")
const fs=require("node:fs"), path=require("node:path"), check=require("node:assert/strict")
const {base,dirs,repo,world,dest}=require("./assets.cjs")
const source=path.join(base,dirs.maps)
const layout=fs.readFileSync(path.join(repo,"core/src/main/kotlin/com/aitrainer/game/world/MapLayouts.kt"),"utf8")
const specs=fs.readFileSync(path.join(repo,"docs/WORLD_MAP_SPEC.md"),"utf8").replace(/\r/g,"")
const T=+layout.match(/TILE_PX = (\d+)/)[1]
check.equal(T,60)
const maps=layout.split(/\n\s*MapLayout\(\s+id = /).slice(1).map(s=>{
  const [,id,w,h]=s.match(/^"(\w+)", w = (\d+), h = (\d+)/)
  const rows=[...s.split("rows = listOf(")[1].split(")")[0].matchAll(/"([^"]+)"/g)].map(m=>m[1])
  const spec=specs.split("### "+id+"（")[1].split("✓")[0].split("### ")[0]
  check.equal(rows.length,+h)
  check.deepEqual(rows,[...spec.matchAll(/^ *\d+  ([.#BDFgGSH~Ro,P=]+)$/gm)].map(m=>m[1]))
  rows.forEach(row=>check.equal(row.length,+w))
  const portals=[...s.matchAll(/Portal\((\d+), (\d+), "(\w+)"/g)].map(([,x,y,to])=>({x:+x,y:+y,to}))
  const gates=[...s.matchAll(/DungeonGate\("(\w+)", Cell\((\d+), (\d+)\), big = (true|false)\)/g)]
    .map(([,name,x,y,b])=>({name,x:+x,y:+y,big:b==="true"}))
  const elite=s.match(/SpawnZone\("\w+_elite", Rect\((\d+), (\d+), (\d+), (\d+)\)/).slice(1).map(Number)
  return {id,w:+w,h:+h,rows,portals,gates,elite}
})
check.equal(maps.length,32)
check.equal(maps.flatMap(m=>m.portals).length,62)
check.equal(maps.flatMap(m=>m.gates).length,24)
// 地面材质、主色/副色/环境光、地面镶嵌、障碍与边饰清单。0–15 植物，16–31 城市，32–47 园区特产。
// 所有地标都在 F 上，顺序对应 land-a 到 land-c。图标与文字由前端多语言层决定。
const themes={
  plaza:     [1,"5ddfff","ffd693","123d75","star",[2,0,9,19,8,2,19,25],-1],
  launch:    [0,"ff66c7","ffd58a","551246","sound",[18,29,21,38,19,29]],
  hq:        [1,"79fce0","ffe4b2","073e43","cell",[8,0,9,19,8,21,25]],
  xhq:       [0,"ff6359","ffb475","411c34","orbit",[22,23,16,20,22],0],
  valley:    [2,"ffb454","fff1ad","663522","petal",[3,15,27,28,10,9,3]],
  exchange:  [0,"bcff55","ffcd54","22411e","chip",[17,16,23,24,30,42]],
  jungle:    [2,"54ffc4","fbe596","004d3e","petal",[0,0,6,14,1,11,12,6,10,14,13]],
  datacenter:[0,"50caff","bff4ff","103967","chip",[16,17,20,24,16,42]],
  bigtech:   [0,"6baaff","ffdb83","172568","city",[21,47,20,19,9,0],1],
  startup:   [2,"adff7d","fff2a5","336439","leaf",[0,8,14,31,9,19],2],
  studio:    [1,"ff85ee","8bfffc","521d70","ink",[4,37,38,29,2,25],3],
  google:    [2,"a9b9ff","ffdb70","264464","star",[32,2,8,9,0,32,3,32],4],
  cohere:    [1,"92ffe1","d3aaff","283966","cell",[25,19,4,20,47,8],5],
  cursor:    [0,"69dfff","dcefff","0d2040","cursor",[39,17,16,21,20,39],6],
  huawei:    [0,"ff5947","ffd469","681a27","chip",[42,23,22,17,42,15],7],
  meta:      [2,"4ee9ff","abffe3","004a61","wave",[6,0,14,10,11,6,12],8],
  mistral:   [1,"ffc78c","f6c8ff","673452","wind",[33,31,2,19,9,33],9],
  zhipu:     [2,"72ffed","ffcf6c","16423a","book",[46,10,3,28,7,34],10],
  workshop:  [0,"ffc264","ff9952","5c2f12","gear",[30,24,20,23,30,39],11],
  baidu:     [1,"94bbff","ff9090","1d3972","orbit",[21,20,19,8,47,25],12],
  tencent:   [0,"62fbff","9ecbff","04586a","wave",[47,21,6,25,21,6],13],
  alibaba:   [2,"ffb354","ffe590","624922","cloud",[28,3,7,46,10,14],14],
  bytedance: [0,"ff639a","54f1ff","491845","sound",[29,21,25,36,47,18],15],
  ant:       [1,"58e4ff","9bfaff","153e5d","cell",[20,0,8,46,10,17],16],
  meituan:   [1,"ffda56","ffb369","6e4315","leaf",[41,31,28,9,24,41],17],
  xiaomi:    [0,"ff8b45","ffdc85","573423","gear",[40,23,19,20,40,16],18],
  minimax:   [1,"ff86ad","f6bcff","551536","film",[38,18,29,25,38,15],19],
  stepfun:   [0,"79beff","e4b3ff","231a61","orbit",[35,25,5,4,13,35],20],
  moonshot:  [1,"9cabff","ffe496","151345","moon",[34,35,5,25,34,4],21],
  unisound:  [0,"72e4ff","e3affe","254279","sound",[43,36,25,19,39,43],22],
  stability: [1,"f29cff","93fbff","4c2c67","ink",[37,2,4,31,9,37],23],
  suno:      [1,"ff77c0","ffd39b","65144b","vinyl",[44,29,36,4,29,44],24]
}
check.deepEqual(Object.keys(themes).sort(),maps.map(m=>m.id).sort())
const tau=2*Math.PI
function prng(seed){
  let n=17
  for(const b of seed)n=(314159*n+b.charCodeAt(0))>>>0
  return ()=>((n=Math.imul(n,1664525)+1013904223>>>0)/4294967296)
}
const icon={}, tiles=[]
function imageAt(root,file){return loadImage(fs.readFileSync(path.join(root,file)))}
async function art(){
  // 手工分隔线沿着透明间隙切图，原图原样保存。
  const cuts={
    "land-a":[[0,418,834,1254],[0,391,787,1254]],
    "land-b":[[0,413,822,1254],[0,389,798,1254]],
    "land-c":[[0,418,836,1254],[0,392,796,1254]]
  }
  for(const [file,n,offset] of [["gardens",4,0],["city",4,16],["districts",4,32],["land-a",3,48],["land-b",3,57],["land-c",3,66]]){
    const buf=fs.readFileSync(path.join(source,file+".png"))
    let {width,height}=await sharp(buf).metadata()
    const div=a=>Array.from({length:n+1},(_,i)=>Math.round(i*a/n))
    let [xs,ys]=cuts[file]||[div(width),div(height)]
    for(let y=0;y<n;y++)for(let x=0;x<n;x++){
      let part=await sharp(buf).extract({left:xs[x],top:ys[y],width:xs[x+1]-xs[x],height:ys[y+1]-ys[y]}).png().toBuffer()
      icon[offset+y*n+x]=await loadImage(await sharp(part).trim({threshold:20}).resize(n===3?300:128,n===3?300:128,{fit:"inside"}).png().toBuffer())
    }
  }
  for(let name of ["props/camp","props/fountain","props/board","props/pad","props/reserved","gate/normal","gate/gemini","gate/grok",
    ...["launch","hq","xhq","exchange","datacenter","valley","association"].map(id=>"building/"+id+"/outside")]){
    icon[name]=await imageAt(world,name+".png")
  }
  for(let i=0;i<4;i++){
    const image=await loadImage(await sharp(path.join(source,"surfaces.png")).extract({left:i%2*627+4,top:Math.floor(i/2)*627+4,width:619,height:619})
      .resize(360,360).png().toBuffer())
    let p=createCanvas(720,720), ctx=p.getContext("2d")
    for(let ax of [1,-1]) for(let ay of [1,-1]){
      ctx.setTransform(ax,0,0,ay,360,360)
      ctx.drawImage(image,0,0)
    }
    tiles.push(p)
  }
}

function paint(m){
  const {w,h,rows,id}=m, W=w*T,H=h*T, canvas=createCanvas(W,H), c=canvas.getContext("2d")
  const [material,col,second,ambient,style,list,landmark]=themes[id]
  const tint="#"+col, gold="#"+second, dark="#"+ambient, sea="#4deeff", rng=prng(id)
  const at=(x,y)=>rows[y]?.[x]||" ", each=(letters,fn)=>{
    for(let y=0;y<h;y++)for(let x=0;x<w;x++)if(letters.includes(rows[y][x])) fn(x*T+30,y*T+30,x,y,rows[y][x])
  }
  const box=(x,y,w,h,color)=>{c.fillStyle=color;c.fillRect(x,y,w,h)}
  const dot=(x,y,r,color,sy=r)=>{c.fillStyle=color;c.beginPath();c.ellipse(x,y,r,sy,0,0,tau);c.fill()}
  const line=(p,color,width=1,closed=false,fill=false)=>{
    c.beginPath()
    for(let i=0;i<p.length;i+=2)i?c.lineTo(p[i],p[i+1]):c.moveTo(p[i],p[i+1])
    if(closed)c.closePath()
    if(fill){c.fillStyle=color;c.fill()}else{c.lineWidth=width;c.strokeStyle=color;c.stroke()}
  }
  const ring=(x,y,r,color,width=1,sy=r,start=0,end=tau)=>{
    c.strokeStyle=color;c.lineWidth=width;c.beginPath();c.ellipse(x,y,r,sy,0,start,end);c.stroke()
  }
  const light=(x,y,r,color,k=1,ry=r)=>{
    c.save();c.translate(x,y);c.scale(1,ry/r);c.globalCompositeOperation="screen";c.globalAlpha=k
    const g=c.createRadialGradient(0,0,.01,0,0,r)
    g.addColorStop(0,color);g.addColorStop(.45,color+"60");g.addColorStop(1,color+"00")
    box(-r,-r,r*2,r*2,g);c.restore()
  }
  const star=(x,y,r,color)=>{line([x,y-r,x+r*.2,y-r*.22,x+r*.8,y,x+r*.2,y+r*.22,x,y+r,x-r*.2,y+r*.22,x-r*.8,y,x-r*.2,y-r*.22],color,1,true,true)}
  const plate=(x,y,w,h,r,color,stroke=0)=>{
    line([x+r,y,x+w-r,y,x+w,y+r,x+w,y+h-r,x+w-r,y+h,x+r,y+h,x,y+h-r,x,y+r],color,stroke||1,true,!stroke)
  }
  const place=(key,x,bottom,bw,bh,stretch=0,opacity=1)=>{
    const img=icon[key],sc=Math.min(bw/img.width,bh/img.height)
    let width=Math.round(img.width*sc*(1-stretch)+bw*stretch),height=Math.round(img.height*sc*(1-stretch)+bh*stretch)
    c.save();c.globalAlpha=opacity;c.imageSmoothingQuality="high"
    c.drawImage(img,Math.round(x-width/2),Math.round(bottom-height),width,height);c.restore()
  }
  const dirs=[[0,-1],[1,0],[0,1],[-1,0]]
  const stamp=(x,y,r,angle,fn)=>{c.save();c.translate(x,y);c.rotate(angle);c.scale(r,r);fn();c.restore()}
  const pavement=(x,y,b,d,accent)=>{
    plate(x+1,y+1,b-2,d-2,5,"#060f20ae")
    plate(x+3,y+3,b-6,d-7,5,accent+"31")
    line([x+3,y+d-8,x+3,y+7,x+7,y+3,x+b-7,y+3],"#e2efff51",2)
    line([x+b-3,y+9,x+b-3,y+d-8,x+b-7,y+d-4,x+7,y+d-4],"#0309277c",2)
  }
  const fillTile=(index,x,y,b,d)=>box(x,y,b,d,c.createPattern(tiles[index],"repeat"))
  // 底色及两种材料的拼接。东方庭园、工业区与舞台使用不同的整片地面。
  box(0,0,W,H,"#0a1436")
  fillTile(material,0,0,W,H)
  box(0,0,W,H,material===1?"#050b28a0":material===2?"#04173067":"#050d2f61")
  box(0,0,W,H,dark+(material===2?"5f":"78"))
  if(id==="plaza"){
    c.save()
    c.beginPath()
    for(let [x,y,b,d] of [[60,60,720,390],[995,60,735,270],[60,590,216,516],[1470,540,150,530],[60,1290,263,620],[450,1710,335,580],[1000,1700,725,576]])c.roundRect(x,y,b,d,56)
    c.clip();fillTile(2,0,0,W,H);box(0,0,W,H,"#08173e48");c.restore()
  }
  // 一层漫射和投影，让人物脚下保持低对比。
  light(W*.75,H*.17,W*.64,tint,.21)
  light(W*.29,H*.72,W*.48,gold,.11)
  for(let i=0;i<24;i++)light(rng()*W,rng()*H,90+rng()*190,i%3?tint:gold,.025+rng()*.065)
  if(material===2){
    for(let i=0;i<W*H/900;i++){
      let x=rng()*W,y=rng()*H
      box(x,y,3,3,"#98f6a82a");box(x+3,y-3,2,3,tint+"3f")
      if(rng()<.12){dot(x+2,y-5,2.8,gold+"95",1.6);dot(x,y+4,2.1,"#ffeef477",1.3)}
    }
  }
  // 各公司的地面艺术。与传送点分离，纹样没有实体阴影和入口光环。
  function mosaic(x,y,r,alpha){
    c.save();c.translate(x,y);c.scale(r/150,r/150);c.globalAlpha=alpha
    switch(style){
      case "chip":case "cursor":case "city":
        for(let i=-5;i<=5;i++){
          let d=10*Math.floor(rng()*7)
          line([-153,i*27,-110+d,i*27,-74+d,i*27-36,50+d,i*27-36,89+d,i*27+3,153,i*27+3],i%2?tint:gold,i%2?2:4)
          dot(-110+d,i*27,5,gold);dot(89+d,i*27+3,3,tint)
        }
        if(style==="cursor")line([-33,-59,52,16,12,16,39,68,14,80,-12,25,-39,53],gold,6,true)
        break
      case "gear":case "cell":
        if(style==="gear")for(let a=0;a<12;a++) stamp(0,0,1,a*tau/12,()=>{line([-19,120,-14,147,14,147,19,120],gold,5);line([0,54,0,104],tint,12);ring(0,0,118,gold,4,118,.157,.366)})
        else for(let i=-2;i<=2;i++)for(let j=-1;j<=1;j++){
          let p=[];for(let n=0;n<6;n++)p.push(i*55+34*Math.cos(n*tau/6),j*64+(i%2)*32+34*Math.sin(n*tau/6))
          line(p,(j+i)%2?tint:gold,3,true)
        }
        if(style==="gear"){ring(0,0,104,tint,4);ring(0,0,54,tint,6)}
        break
      case "wave":case "cloud":case "wind":
        for(let i=0;i<5;i++)for(let n=0;n<3;n++){
          let p=[]
          for(let j=-150;j<=150;j+=2)p.push(j,Math.sin(j*.021+i*.85)*(13+3*n)+i*54-106+n*7)
          line(p,i%2?tint:gold,n===1?5:2)
        }
        break
      case "sound":case "vinyl":case "film":
        if(style==="vinyl")for(let a=0;a<14;a++)ring(0,0,79+a*5,gold,1.5)
        for(let i=-14;i<=14;i++){
          let d=style==="film"?50:7+100*Math.abs(Math.cos(i/3.4))*rng()
          if(style==="film"){box(i*10,-78,7,10,tint);box(i*10,68,7,10,tint);if(i%8===0)box(i*10,-d,4,2*d,gold)}
          else box(i*10,-d,5,2*d,i%2?tint:gold)
        }
        break
      case "ink":case "leaf":case "petal":case "book":
        for(let a=0;a<8;a++)stamp(0,0,1,a*tau/8,()=>{
          c.beginPath();c.moveTo(0,10);c.bezierCurveTo(-32,60,-60,89,0,143);c.bezierCurveTo(64,88,32,60,0,10)
          c.strokeStyle=a%2?tint:gold;c.lineWidth=3;c.stroke()
          line([0,43,0,114],gold,2);star(0,122,9,gold)
        })
        break
      default:
        for(let i=0;i<3;i++)stamp(0,0,1,.71+i*tau/3,()=>{ring(0,0,151,tint,3,69);star(151,0,17,gold)})
        if(style==="moon"){ring(0,0,88,gold,4,88,.6,5.1);ring(18,-12,82,gold,3,82,.86,4.85)}
        else star(0,0,51,gold)
    }
    c.restore()
  }
  if(id!=="plaza"){
    mosaic(275,603,174,.143)
    mosaic(791,915,190,.11)
    mosaic(351,1103,123,.115)
    if(id==="jungle")mosaic(1132,451,191,.135)
  }
  // 精英怪区只画猩红色发光裂隙，不画怪也不抬高地形。
  const [ex,ey,ew,eh]=m.elite
  let mx=(ex+ew/2)*60,my=(ey+eh/2)*60
  light(mx,my,ew*39,"#ff2246",.26,eh*44)
  for(let i=0;i<6;i++){
    const a=i*tau/6,p=[]
    for(let j=0;j<=5;j++){
      let t=(j+.2)/5.5
      p.push(mx+Math.cos(a)*ew*26*t+rng()*18-9,my+Math.sin(a)*eh*24*t+rng()*14-7)
    }
    line(p,"#150c24bd",6);line(p,"#ff4a647d",3);line(p.slice(0,6),"#ffbb8b9c",1.5)
  }
  for(let i=0;i<22;i++)dot(mx+(rng()-.5)*ew*48,my+(rng()-.5)*eh*53,rng()*2.4,"#ff877eae")
  // 水岸只落在不可行走的水格内。
  each("~",(u,v,x,y)=>{
    fillTile(3,u-30,v-30,60,60)
    for(let [a,b] of dirs)if(at(x+a,y+b)!=="~"){
      let p=[u+26*a-30*b,v+26*b-30*a,u+26*a+30*b,v+26*b+30*a]
      line(p,"#071733",9);line(p,"#68d4d8a4",3)
    }
    if(rng()<.25){ring(u,v,12,"#c9fbff88",1,4);ring(u,v,21,"#c9fbff65",1,8)}
  })

  // 道路网络先整体铺设外缘，再把相邻路段连成一片，交叉口不画横断线。
  const pathTile=(q,width,color)=>{
    c.save();c.lineJoin="round";c.lineCap="round";c.beginPath()
    each(q,(u,v,x,y)=>{
      c.moveTo(u-.01,v);c.lineTo(u+.01,v)
      for(let [a,b] of dirs)if("=,oPGDHSR".includes(at(x+a,y+b))){
        c.moveTo(u,v);c.lineTo(u+36*a,v+36*b)
      }
    })
    c.strokeStyle=color;c.lineWidth=width;c.stroke();c.restore()
  }
  const moss=material===2
  for(let [q,color] of [[43,"#080c2390"],[39,moss?"#816143":"#526382"],[36,moss?"#956e53":"#354369"],[31,moss?"#b49569":"#596583"]])pathTile(",",q,color)
  each(",",(u,v,x,y)=>{
    let flat=at(x-1,y)===","||at(x+1,y)===","
    for(let i=-1;i<=1;i++){
      let d=rng()*3-1.5
      plate(u+(flat?i*20:d)-(flat?8:14),v+(flat?d:i*20)-(flat?14:8),flat?16:28,flat?28:16,4,moss?"#f1cea560":gold+"3b")
    }
  })
  const avenue=id==="launch"?"#772753":moss?"#496664":id==="plaza"?"#355e8c":"#35436b"
  for(let [q,color] of [[61,"#060922"],[57,gold+"ac"],[53,"#14213d"],[48,avenue]])pathTile("=",q,color)
  each("=",(u,v,x,y)=>{
    const near=dirs.map(([a,b])=>"=,PoDHG".includes(at(x+a,y+b)))
    for(let k=0;k<4;k++){
      let [a,b]=dirs[k]
      if(near[k]&&at(x+a,y+b)==="=")line([u+30*a-23*b,v+30*b-23*a,u+30*a+23*b,v+30*b+23*a],"#1e214664",2)
      if(!near[k])line([u+a*20-15*b,v+b*20-15*a,u+a*20+15*b,v+b*20+15*a],tint+"7c",2)
    }
    if(near.filter(Boolean).length>2){
      stamp(u,v,1,Math.PI/4,()=>{plate(-13,-13,26,26,2,gold+"82",1.8);plate(-7,-7,14,14,1,tint+"a0")})
    }else if((x+y)%2)star(u,v,6,gold+"90")
    for(let s of [-1,1])dot(u+s*20,v+20,1.4,"#ffebb7a9")
  })
  if (id==="plaza"){
    // 流量广场。金边台阶、星轨罗盘、八方航线和中央喷泉同心。
    const a=900,b=1200
    fillTile(1,360,720,1080,960);box(360,720,1080,960,"#0b275d7e")
    for(let r=0;r<16;r++)for(let d=0;d<18;d++)pavement(360+d*60,720+r*60,60,60,(d+r)%2?"#609bcc":"#6692b8")
    for(let [pad,color,k] of [[1,"#040e2c",6],[7,"#e6ae67",4],[14,"#fff0b2",1.7],[26,"#80dcff",1.2],[35,"#375586",7],[40,"#52d9fe",1.2]])plate(360+pad,720+pad,1080-2*pad,960-2*pad,31,color,k)
    for(let u of [-1,1])for(let v of [-1,1]){
      let x=a+u*447,y=b+v*387
      ring(x,y,38,"#cfb682b2",3);ring(x,y,32,"#fffcd470",1.5);star(x,y,30,"#ffe3a3cc")
      star(x,y,19,"#def4ff");light(x,y,76,"#57cfff",.34)
    }
    dot(a,b,426,"#102e5b80")
    for(let [r,color,k] of [[424,"#978366",5],[417,"#ffe4a2",2],[398,"#768ebb",10],[392,"#c2ddff",1],[384,"#ead19d",1.8],[335,"#d3dfed9a",2],[253,"#9aabe2",1.2],[240,"#f3d7a2",2],[177,"#f4ce7a",4],[170,"#fff7ce",2],[142,"#2adcff",2]])ring(a,b,r,color,k)
    for(let i=0;i<96;i++)stamp(a,b,1,i*tau/96,()=>{
      line([0,403,0,i%4?412:416],i%4?"#eaf9ff":"#ffdf88",i%4?1.5:3.5)
      if(i%12)return
      let len=i%24?312:374
      line([0,125,-39,175,0,len,39,175],"#c6efff45",1,true,true)
      line([0,131,0,len,39,175],"#efc98086",1,true,true)
      line([0,125,-39,175,0,len,39,175],"#f4e19d",2,true)
      star(0,382,13,"#fff3c5");ring(0,382,14,"#fff3c5",1)
      line([-28,197,-104,272,-73,346],"#a7e9f9a7",2)
      line([28,197,104,272,73,346],"#a7e9f9a7",2)
      ring(0,0,353,"#c9e6f6",2,353,1.63,2.23)
    })
    light(a,b,317,sea,.35)
    for(let j=0;j<45;j++){
      let r=100+rng()*289,an=rng()*tau
      star(a+r*Math.cos(an),b+r*Math.sin(an),2+rng()*6,"#ffeabfce")
    }
  }
  // 外缘墙体和区域障碍，所有实体的脚都在 # 上。南边界的高物件向下收。
  function onEdge(x,y){return !x||!y||x===w-1||y===h-1}
  each("#",(u,v,x,y)=>{
    const edge=onEdge(x,y)
    if(!edge){dot(u+2,v+15,30,"#040b1f9c",13);return}
    let plant=moss||id==="plaza"
    box(u-30,v-30,60,60,plant?"#102c39":"#111831")
    if(!plant){
      pavement(u-30,v-30,60,60,tint)
      for(let z=-1;z<=1;z++)box(u-15,v-9+z*8,30,3,"#071123")
      box(u-20,v+16,40,3,tint+"a9");box(u-20,v-22,40,2,gold+"a1")
    }
    if(plant){dot(u,v,29,"#2a646152",26);dot(u-8,v-4,23,"#34566180",23)}
  })
  each("#",(u,v,x,y)=>{
    const edge=onEdge(x,y)
    let key=list[Math.floor(list.length*rng())]
    // 这里按游戏内可见线索布置，不在可通行的格子上添加箱子或树。
    if(edge && !moss && id!=="plaza" && (x+y)%4===2)return
    if(id==="plaza"&&edge)key=[0,2,8,19,9,0,8,19][(x+y)%8]
    if(id==="launch"&&(x===2||x===15)&&y>=9&&y<=19)key=18
    if(id==="datacenter"&&[17,19,21].includes(y)&&!edge)key=(x%4===0?16:17)
    if(id==="hq"&&((x===3||x===4)&&(y>=10&&y<13)||(x===13||x===14)&&(y>=12&&y<15)))key=8
    if(!edge&&id==="google"&&y>=8&&x>=6&&x<14)key=32
    const foliage=key<8||key===14||key===15
    let size=foliage?69:58
    if(edge&&foliage)size=71
    if(y===h-1)size=Math.min(size,59)
    const tall=foliage?74:64
    const shift=at(x,y-1)==="."?2:0
    if(edge)dot(u,v+16,30,"#000b2380",11)
    if([2,3,4,11,13,18,19,22,23,25,29,31,46].includes(key))light(u,v,60,key===19||key===18?"#ffb440":tint,.27)
    place(key,u,v+26+shift,size,y===0||y===h-1?57:tall,.59,edge?.88:1)
  })
  const bounds=ch=>{
    let a=[],b=[]
    each(ch,(u,v,x,y)=>{a.push(x);b.push(y)})
    if(!a.length)return null
    let x=Math.min(...a),y=Math.min(...b),w=Math.max(...a)-x+1,h=Math.max(...b)-y+1
    check.equal(a.length,w*h,id+" footprint "+ch)
    return [x*60,y*60,w*60,h*60]
  }
  const tower=bounds("B"), focal=bounds("F"), board=bounds("S")
  if(tower){
    let [x,y,b,d]=tower, mid=x+b/2, bottom=y+d, door=(rows[bottom/T].indexOf("D")+.5)*T
    plate(x,y+8,b,d-8,17,"#060b21");plate(x+3,y+8,b-6,d-12,17,gold+"99",3)
    for(let j of [12,18,24])plate(x+j,y+4+j,b-j*2,d-j*2,12,tint+"57",2)
    for(let n=0;n<4;n++)box(x+9+n*3,bottom-7-n*5,b-18-n*6,3,n? "#476486":"#e5d9b0")
    for(let n of [-1,1]){
      const u=mid+n*(b/2-35)
      for(let j=0;j<3;j++){
        let v=y+53+j*(d-80)/2
        place(id==="datacenter"?16:id==="exchange"?17:id==="valley"?3:id==="launch"?18:19,u,v,54,55,.5)
      }
    }
    light(mid,bottom-d*.48,b*.79,tint,.31)
    const name=id==="plaza"?"association":id
    // 偶数格大楼的门口在几何中心以右半格。使画上的门和 D 的中心重合。
    place("building/"+name+"/outside",door,bottom+1,b-(door-mid)*2-6,d+13,.85)
    light(door,bottom,81,gold,.25,38)
  }
  if(focal){
    const [x,y,b,d]=focal, u=x+b/2,v=y+d-9
    if(id!=="plaza"){
      check.notEqual(landmark,undefined)
      plate(x+1,y+1,b-2,d-2,28,"#0c1433b4");plate(x+4,y+4,b-8,d-8,23,gold+"8d",2)
      ring(u,v-d*.42,b*.47,tint+"92",2,d*.42)
    }
    dot(u,v-26,b*.49,"#080e2a8e",d*.21)
    light(u,y+d*.5,b*.86,tint,.31)
    if(id==="plaza")place("props/fountain",u,v+7,b+30,d+35,.8)
    else place(48+landmark,u,v+5,b-8,d+8,.55)
  }
  if(board){
    const [x,y,b,d]=board, u=x+b/2
    plate(x,y,b,d,17,"#0e2345");plate(x+2,y+2,b-4,d-4,17,gold,2)
    light(u,y+.48*d,b*.98,"#33a1ff",.38,135)
    place("props/board",u,y+d+6,b-18,d+12,1)
    for(let k of [-1,1])place(19,u+k*(b*.5-6),y+d-6,39,68,.64)
    star(u,y+19,13,"#fff3bb")
    for(let i=0;i<2;i++)line([u-37,y+d+17+i*8,u-30,y+d+12+i*8,u-23,y+d+17+i*8],"#fbe7a8",2.5)
  }

  for(const g of m.gates){
    let u=g.x*T+30,v=g.y*T+30
    let a=g.name==="gemini"?"#d9a0ff":g.name==="grok"?"#ff473d":"#46ffe9"
    for(let i=g.big?-1:0;i<=(g.big?1:0);i++)for(let j=1;j<=(g.big?2:1);j++)check.equal(at(g.x+i,g.y-j),"g")
    light(u,v-50,g.big?146:90,a,.34)
    dot(u,v-29,g.big?86:34,"#0912279e",12)
    place("gate/"+(g.big?g.name:"normal"),u,v-18,g.big?188:74,g.big?143:78,.96)
  }
  each("DG",(u,v,x,y,ch)=>{
    let a=ch==="D"?"#ffce70":at(x,y-2)==="g"?(id==="google"?"#d4a4ff":"#ff5858"):"#47fdea"
    light(u,v,58,a,.35,35)
    dot(u,v+3,29,"#081330c9",17);ring(u,v+3,28,a,2.4,16);ring(u,v+3,24,"#fcfffb95",1,12)
    for(let j of [-2,5])line([u-11,v+4+j,u,v-2+j,u+11,v+4+j],j>0?a:"#ffffff",3)
    for(let j=0;j<6;j++)dot(u+(rng()-.5)*41,v-rng()*29,1.2,a)
  })
  each("H",(u,v)=>{
    light(u,v,68,"#ffae50",.35);dot(u,v+14,28,"#1718259b",13)
    ring(u,v+13,27,"#ffe094",1.8,10)
    place("props/camp",u,v+22,66,65,.57)
    // 绿白的十字小灯帮助辨认补给点。
    dot(u+19,v-18,11,"#11304a");dot(u+19,v-18,9,"#148260")
    box(u+17,v-24,4,12,"#e1fff4");box(u+13,v-20,12,4,"#e1fff4")
  })
  each("PR",(u,v,x,y,ch)=>{
    const p=m.portals.find(o=>o.x===x&&o.y===y)
    if(ch==="R"){check(!p);place("props/reserved",u,v+27,60,57,.55);return}
    check(p)
    const color="#"+themes[p.to][1]
    box(u-30,v-30,60,60,"#0b2249");light(u,v,97,sea,.63)
    place("props/pad",u,v+29,61,62,.68);ring(u,v+8,26,"#bdffff",2,14)
    // 地图边界位置画指向箭头和下一站色标。目的地文字由前端按语言覆盖。
    stamp(u,v,1,x===0?-tau/4:x===w-1?tau/4:y===0?0:tau/2,()=>{
      for(let z of [38,46]){
        line([-10,z+5,0,z,10,z+5],"#101d41d0",7)
        line([-10,z+5,0,z,10,z+5],z===38?"#edffff":color,3.5)
      }
    })
    star(u,v-6,9,"#fffeda")
  })
  // 点光全部是地面细节，不覆盖 NPC 或真实标识。
  each(".o",(u,v)=>{
    if(rng()<.11){
      let x=u+rng()*42-21,y=v+rng()*42-21
      light(x,y,13,tint,.2)
      star(x,y,1+rng()*4,rng()>.55?tint+"a2":gold+"ae")
    }
  })
  return canvas
}
async function main(){
  await art()
  const ids=process.argv.slice(2)
  for(let id of ids)check(themes[id],"unknown map "+id)
  for(let m of maps){
    if(ids.length&&!ids.includes(m.id))continue
    const frame=paint(m)
    const f=dest(path.join(world,"map",m.id+".jpg"))
    await sharp(frame.toBuffer("image/png")).removeAlpha().jpeg({quality:91,mozjpeg:true,chromaSubsampling:"4:4:4"}).toFile(f)
    console.log(m.id,frame.width+"×"+frame.height,Math.round(fs.statSync(f).size/1024)+" KiB")
  }
}
if(require.main===module)main().catch(error=>{console.error(error);process.exitCode=1})
module.exports={maps,themes,art,paint}
