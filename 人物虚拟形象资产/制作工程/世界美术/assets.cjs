// 在带 sharp 0.35 的 Node.js 环境执行 node assets.cjs。所有坐标按原图左上角计算。
const path = require("node:path")
const fs = require("node:fs")
const sharp = require("sharp")
// 2026-12-16 素材包按类别重排后，base 指向「人物虚拟形象资产」根目录，各类原画见 dirs。
const base = path.resolve(__dirname, "../..")
const repo = path.resolve(base, "..")
const dirs = {interior:"场景/大厦内景", objects:"场景/地图物件", maps:"场景/地图原画", signs:"场景/大厦招牌", fx:"特效/战斗特效", weather:"特效/天气", ui:"界面/二次元界面底图", review:"审图校样/世界美术"}
const world = path.join(repo, "art/world")
const dest = file => { fs.mkdirSync(path.dirname(file), {recursive:true}); return file }
const clean = {r:0,g:0,b:0,alpha:0}
const png = {compressionLevel:9, adaptiveFiltering:true}
const nameSets = {
  "halls":["building/launch/outside","building/hq/outside","building/datacenter/outside","building/valley/outside"],
  "towers":["building/xhq/outside","building/exchange/outside","gate/gemini","gate/grok"],
  "utility":["gate/normal","props/camp","props/board","props/fountain"],
  "plaza-kit":["building/association/outside","props/landmark","props/pad","props/reserved"]
}
async function objects() {
  for (const [sheet,names] of Object.entries(nameSets)) {
    for (let i=0; i<names.length; i++) {
      const name=names[i], side=/^props\/(camp|pad|reserved)$/.test(name)?256:512
      const crop=await sharp(path.join(base,dirs.objects,sheet+".png"))
        .extract({left:(i%2)*627,top:Math.floor(i/2)*627,width:627,height:627})
        .png().toBuffer()
      // 保留少量透明安全边。透明素材单独提供，可在独立演出复用。
      await sharp(crop).trim({threshold:10}).resize(side-12,side-12,{fit:"contain",background:clean})
        .extend({top:6,bottom:6,left:6,right:6,background:clean}).png(png)
        .toFile(dest(path.join(world,name+".png")))
      if (name.includes("/outside") && !name.includes("association")) {
        const id=name.split("/")[1]
        await sharp(path.join(base,dirs.interior,id+".png")).resize(984,744,{fit:"cover",position:"centre"})
          .jpeg({quality:93,chromaSubsampling:"4:4:4",mozjpeg:true}).toFile(path.join(world,"building",id,"inside.jpg"))
      }
    }
  }
}
async function effects(){
  const sheets=["ult-a","ult-b","charge","hit"], cells=[]
  for (let i=0;i<16;i++){
    const sheet=sheets[Math.floor(i/4)], row=Math.floor(i/2)%2, s=sheet==="charge"?599:627
    const input=await sharp(path.join(base,dirs.fx,sheet+".png"))
      .extract({left:i%2*627,top:row*s,width:627,height:row?1254-s:s})
      .removeAlpha().resize(238,238,{fit:"contain",background:"#000"}).png().toBuffer()
    cells.push({input,left:i%4*256+9,top:Math.floor(i/4)*256+9})
  }
  await sharp({create:{width:1024,height:1024,channels:3,background:"#000"}})
    .composite(cells).removeAlpha().png(png).toFile(dest(path.join(repo,"art/vfx/energy.png")))
}
if(require.main===module) Promise.all([objects(),effects()]).catch(e=>{console.error(e);process.exitCode=1})
module.exports={repo,base,dirs,world,dest,clean,png}
