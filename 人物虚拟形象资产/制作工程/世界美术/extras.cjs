// 透明原画按各自的间隔切分，输出项目方可直接加载的独立 PNG。
const {base,dirs,world,dest,clean,png}=require("./assets.cjs")
const sharp=require("sharp")
const path=require("node:path")
const fs=require("node:fs")
async function main(){
  const source=name=>path.join(base,name==="signs"?dirs.signs:dirs.weather,name+".png")
  const sheet=[]
  async function write(name,part,file,width,height,x,y){
    const buf=await sharp(source(name)).extract(part).png().toBuffer()
    const sign=name==="signs"
    const cell=await sharp(buf).trim({threshold:16}).resize(width-8,height-8,{fit:sign?"fill":"contain",background:clean})
      .extend({top:4,left:4,bottom:4,right:4,background:clean}).png(png).toBuffer()
    fs.writeFileSync(dest(path.join(world,file+".png")),cell)
    sheet.push({input:cell,left:x,top:y})
  }
  const rows=[0,209,419,627,836,1038,1254]
  const ids=["launch","hq","datacenter","valley","xhq","exchange"]
  for(let [i,id] of ids.entries()){
    await write("signs",{left:0,top:rows[i],width:1254,height:rows[i+1]-rows[i]},"building/"+id+"/sign",768,136,24,24+i*148)
  }
  const art=[["shower",272,272,830,50],["ripple",324,164,1120,106],["fork",264,528,835,354],["gust",344,216,1110,498]]
  for(let [i,[id,w,h,x,y]] of art.entries()){
    const left=i%2*627,top=Math.floor(i/2)*627
    await write("weather",{left,top,width:627,height:627},"weather/"+id,w,h,x,y)
  }
  await sharp({create:{width:1480,height:924,channels:3,background:"#081936"}}).composite(sheet)
    .jpeg({quality:92,chromaSubsampling:"4:4:4",mozjpeg:true}).toFile(dest(path.join(base,dirs.review,"extras.jpg")))
}
main().catch(e=>{console.error(e);process.exitCode=1})
