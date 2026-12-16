// 审图页只使用本仓库中的图像，不进入 APK。
const {world,base,dirs,repo,dest}=require("./assets.cjs")
const {maps}=require("./maps.cjs")
const {createCanvas,loadImage}=require("@napi-rs/canvas")
const path=require("node:path"),sharp=require("sharp"),fs=require("node:fs")
const img=file=>loadImage(fs.readFileSync(path.resolve(world,file)))
const colors=["#64dceb","#f7d797","#bed4ef"]
function make(w,h){
  const canvas=createCanvas(w,h),c=canvas.getContext("2d")
  c.fillStyle="#09152c";c.fillRect(0,0,w,h)
  function label(s,x,y,size=20,i=2){
    c.font="bold "+size+"px sans-serif";c.fillStyle=colors[i];c.fillText(s,x,y)
  }
  async function save(name){
    await sharp(canvas.toBuffer("image/png")).jpeg({quality:91,chromaSubsampling:"4:4:4",mozjpeg:true})
      .toFile(dest(path.join(base,dirs.review,name+".jpg")))
  }
  return {c,label,save}
}
async function mapPages(){
  for(let n=0;n<4;n++){
    const {c,label,save}=make(1600,1176)
    label("WORLD    /    "+String(n+1).padStart(2,"0")+"      ·      60 PX",24,46,26,1)
    for(const [i,m] of maps.slice(8*n,8*n+8).entries()){
      let x=24+i%4*394,y=68+Math.floor(i/4)*551
      const image=await img("map/"+m.id+".jpg")
      let b=366,d=b*m.h/m.w
      c.drawImage(image,x,y+(488-d)/2,b,d)
      label(m.id.toUpperCase(),x,y+518,22,0)
      label(image.width+" × "+image.height,x+236,y+516,17)
    }
    await save("maps-"+(n+1))
  }
}
async function rooms(){
  const {c,label,save}=make(1560,938)
  const names=["launch","hq","datacenter","valley","xhq","exchange"],portraits=["gpt_v2","boss_altman","boss_liang","claude_noble","boss_musk","boss_jensen"]
  label("INTERIORS     /     984 × 744",24,46,25,1)
  for(let [i,k] of names.entries()){
    let x=24+i%3*512,y=74+Math.floor(i/3)*427
    const bg=await img("building/"+k+"/inside.jpg")
    c.drawImage(bg,x,y,488,369)
    const out=await img("building/"+k+"/outside.png")
    c.drawImage(out,x+339,y+218,145,145)
    label(k.toUpperCase(),x,y+400,21,0)
  }
  await save("buildings")
  const stage=make(1560,938)
  stage.label("STAGE    /    PORTRAIT PLACEMENT STUDY",24,46,25,1)
  for(let [i,k] of names.entries()){
    let x=24+i%3*512,y=74+Math.floor(i/3)*427
    let ctx=stage.c,role=await img("../hd/"+portraits[i]+".png")
    ctx.drawImage(await img("building/"+k+"/inside.jpg"),x,y,488,369)
    ctx.fillStyle="rgba(8,13,31,.56)";ctx.fillRect(x,y,488,369)
    ctx.fillStyle="rgba(107,199,224,.22)";ctx.beginPath();ctx.ellipse(x+244,y+315,165,34,0,0,Math.PI*2);ctx.fill()
    let r=Math.min(294/role.height,238/role.width)
    ctx.drawImage(role,x+244-r*role.width/2,y+329-r*role.height,r*role.width,r*role.height)
    stage.label(k.toUpperCase(),x,y+400,21,0)
  }
  await stage.save("stage")
}
async function ui(){
  const {c,label,save}=make(1540,1050)
  label("WORLD UI     /     01",30,47,25,1)
  c.drawImage(await img("ui/leaderboard.png"),24,63,540,960)
  const off=await img("ui/star-off.png"),on=await img("ui/star-on.png")
  for(let i=0;i<6;i++){
    let y=255+96*i
    for(let j=0;j<5;j++)c.drawImage(j<[1,2,3,3,4,5][i]?on:off,300+j*19.6,y+52,18.8,18.8)
    c.drawImage(await img("ui/"+["cleared","ready","locked"][Math.min(i,2)]+".png"),452,y+14,32,32)
  }
  label("BOSS     /     STATUS    •    WARNING    •    VALUATION",614,86,22,0)
  c.drawImage(await img("ui/hp-fill.png"),650,232,330,20)
  c.drawImage(await img("ui/hp-frame.png"),614,136,496,140)
  for(let [i,id] of ["locked","ready","cleared"].entries()) c.drawImage(await img("ui/"+id+".png"),1168+i*112,155,96,96)
  c.drawImage(await img("ui/warning.png"),614,311,852,89)
  c.drawImage(await img("ui/valuation.png"),614,450,640,124)
  label("WEATHER     /     RAIN    •    SPLASH    •    WIND    •    LIGHTNING",614,665,22,0)
  for(let [key,x,y,b,h] of [["rain",655,770,32,160],["splash",740,860,128,64],["wind",914,800,320,107],["lightning",1295,696,160,320]])
    c.drawImage(await img("weather/"+key+".png"),x,y,b,h)
  await save("interface")
}
async function main(){await ui();await rooms();await mapPages()}
main().catch(e=>{console.error(e);process.exitCode=1})
