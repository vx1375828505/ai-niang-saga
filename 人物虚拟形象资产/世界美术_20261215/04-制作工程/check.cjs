// node check.cjs — verify outputs against the runtime grid and check all 16 additive cells
const fs = require("node:fs")
const path = require("node:path")
const assert = require("node:assert/strict")
const crypto = require("node:crypto")
const sharp = require("sharp")
const {maps} = require("./maps.cjs")
const {world,repo} = require("./assets.cjs")
const seen = new Set(), totals = {}
async function read(name,w,h,alpha=false) {
  const b=fs.readFileSync(path.resolve(world,name)), key=crypto.createHash("sha256").update(b).digest("hex")
  assert(!seen.has(key),name+" repeated");seen.add(key)
  const img=sharp(b), meta=await img.metadata()
  assert.equal(meta.width,w,name);assert.equal(meta.height,h,name)
  if(alpha)assert(meta.hasAlpha,name+" transparency")
  const raw=await img.ensureAlpha().raw().toBuffer()
  if(alpha){assert(raw[3]<5,name+" corner");assert(raw.some((v,i)=>i%4===3&&v>190),name+" empty")}
  return raw
}
async function check(){
  assert.equal(fs.readdirSync(path.join(world,"map")).filter(s=>s.endsWith(".jpg")).length,32)
  for(let m of maps){
    let w=m.w*60,p=await read("map/"+m.id+".jpg",w,m.h*60)
    for(let [j,row] of m.rows.entries())for(let [i,k] of [...row].entries()){
      totals[k]=(totals[k]||0)+1
      if(!"PDGH".includes(k))continue
      let bright=0,cyan=0,green=0
      for(let y=j*60+2;y<j*60+58;y++)for(let x=i*60+2;x<i*60+58;x++){
        let t=(y*w+x)*4,r=p[t],g=p[t+1],b=p[t+2]
        if(Math.max(r,g,b)>206)bright++
        if(g>169&&b>186&&b-r>44)cyan++
        if(g-r>43&&g>80&&g-b>12)green++
      }
      const label=m.id+" "+k+" "+i+","+j
      assert(bright>45,label+" too dim")
      if(k==="P")assert(cyan>110,label+" missing portal")
      if(k==="H")assert(green>25,label+" missing camp")
      if(k==="D")assert.equal(m.rows[j-1][i],"B",label)
      if(k==="G")assert.equal(m.rows[j-1][i],"g",label)
    }
    for(let p of m.portals)assert.equal(m.rows[p.y][p.x],"P")
    for(let g of m.gates)assert.equal(m.rows[g.y][g.x],"G")
  }
  console.log("Maps",maps.length,totals)
  for(let [k,v] of Object.entries({P:62,D:7,G:24,H:32,S:8,R:3}))assert.equal(totals[k],v)
  for(let name of ["launch","hq","xhq","datacenter","exchange","valley"]){
    await read("building/"+name+"/inside.jpg",984,744)
    await read("building/"+name+"/outside.png",512,512,true)
  }
  for(let key of ["building/association/outside","gate/gemini","gate/grok","gate/normal","props/board","props/fountain","props/landmark"])await read(key+".png",512,512,true)
  for(let key of ["pad","reserved","camp"])await read("props/"+key+".png",256,256,true)
  const e=await read("../vfx/energy.png",1024,1024)
  let counts=[]
  for(let i=0;i<16;i++){
    let lit=0
    for(let y=0;y<256;y++)for(let x=0;x<256;x++){
      const j=4*((Math.floor(i/4)*256+y)*1024+256*(i%4)+x),v=Math.max(e[j],e[j+1],e[j+2])
      if(x<8||y<8||x>247||y>247)assert.equal(v,0,"bleed in tile "+i)
      if(v>55)lit++
    }
    assert(lit>900,"missing VFX "+i);counts.push(lit)
  }
  console.log("16 VFX cells",counts.join(", "),"OK")
  for(let id of ["launch","hq","datacenter","valley","xhq","exchange"]){
    const sign=await read("building/"+id+"/sign.png",768,136,true)
    for(let y=54;y<88;y++)for(let x=182;x<586;x++){
      const p=(y*768+x)*4
      assert(sign[p+3]>235 && sign[p]+sign[p+1]+sign[p+2]<250,"sign writing area "+id+" "+x+","+y)
    }
  }
  for(let [key,w,h] of [["rain",32,160],["splash",128,64],["wind",384,128],["lightning",256,512],
    ["shower",272,272],["ripple",324,164],["gust",344,216],["fork",264,528]])await read("weather/"+key+".png",w,h,true)
  for(let key of ["star-on","star-off","locked","ready","cleared"])await read("ui/"+key+".png",96,96,true)
  for(let [key,w,h] of [["valuation",640,124],["warning",1000,104],["hp-frame",496,140],["hp-fill",424,20]])await read("ui/"+key+".png",w,h,true)
  await read("ui/leaderboard.png",1080,1920)
  console.log("All",seen.size,"game images unique; signs, UI and weather OK")
}
check().catch(e=>{console.error(e);process.exitCode=1})
