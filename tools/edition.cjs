// Offline atlas compiler. Original sheets, including unused takes, are never overwritten.
// npm install --no-save sharp && node tools/edition.cjs
const fs = require("node:fs")
const sharp = require("sharp")
const root = "art/edition/"
const out = root+"packed/"
const sources = [
  [
    "kimi_v3",
    "doubao_v2",
    "qianwen_v2"
  ],
  [
    "gpt_v2",
    "claude_noble",
    "deepseek_v2"
  ],
  [
    "gemini_v2",
    "grok_v2",
    "glm_v3"
  ],
  [
    "minimax",
    "stepfun",
    "ernie"
  ],
  [
    "hunyuan",
    "ling",
    "llama"
  ],
  [
    "longcat",
    "unisound",
    "cohere"
  ],
  [
    "mistral",
    "mimo_v2",
    "cursor"
  ],
  [
    "nemotron",
    "rwkv",
    "comfyui"
  ],
  [
    "ollama",
    "moss",
    "suno"
  ],
  [
    "stability",
    "ascend"
  ]
]
const names = sources.flat().map(s=>s.split("_")[0])
const actors = {}, frames = {}
fs.mkdirSync(out,{recursive:true})
// A pose can extend well outside the nominal grid (fan, staff, hair).
// Identify silhouettes by connected components, not by cropping at cell edges.
async function regions(file, cols, count) {
  const {data,info:{width:w,height:h}} = await sharp(root+file+".png").ensureAlpha().raw().toBuffer({resolveWithObject:true})
  const rows = Math.ceil(count/cols)
  const tags=new Int32Array(w*h), queue=new Int32Array(w*h)
  const components=[]
  for(let i=0;i<tags.length;i++){
    if(tags[i] || data[4*i+3]<148)continue
    let n=1, xmin=w, ymin=h, xmax=0,ymax=0
    const tag=components.length+1
    tags[i]=tag
    queue[0]=i
    for(let j=0;j<n;j++){
      const k=queue[j],x=k%w,y=k/w|0
      xmin=Math.min(xmin,x);xmax=Math.max(xmax,x)
      ymin=Math.min(ymin,y);ymax=Math.max(ymax,y)
      for(let p of [k-1,k+1,k-w,k+w]){
        if(!tags[p] && data[p*4+3]>=148){tags[p]=tag;queue[n++]=p}
      }
    }
    const cell=Math.floor((xmin+xmax)*cols/(2*w))+cols*Math.floor((ymin+ymax)*rows/(2*h))
    components.push({tag,n,xmin,xmax,ymin,ymax,cell})
  }
  const boxes=[]
  for(let i=0;i<count;i++){
    const group=components.filter(c=>c.cell===i && c.n>120)
    const big=group.filter(c=>c.n>19000)
    if(big.length!==1)throw Error(file+" cell "+i+" unexpected components "+JSON.stringify(big))
    const l=Math.max(0,Math.min(...group.map(c=>c.xmin))-2)
    const t=Math.max(0,Math.min(...group.map(c=>c.ymin))-2)
    const width=Math.min(w,Math.max(...group.map(c=>c.xmax))+3)-l
    const height=Math.min(h,Math.max(...group.map(c=>c.ymax))+3)-t
    const raw={width,height,channels:4}, pixels=Buffer.alloc(width*height*4)
    for(let y=0;y<height;y++)for(let x=0;x<width;x++){
      const p=(t+y)*w+l+x, a=data[p*4+3], b=(y*width+x)*4
      if(a<72)continue
      let label=tags[p]
      if(!label) for(let k of [p+1,p-1,p+w,p-w]) if(tags[k]){label=tags[k];break}
      if(!label || components[label-1].cell!==i)continue
      pixels.writeUInt32LE(data.readUInt32LE(p*4),b)
    }
    boxes.push(sharp(pixels,{raw}))
  }
  return boxes
}
async function pack(key,list,cols,size){
  const cells=[],rects=[]
  for(const [i,s] of list.entries()){
    const {data:input,info:{width:w,height:h}}=await s.resize(size-6,size-6,{fit:'inside',withoutEnlargement:true}).png().toBuffer({resolveWithObject:true})
    const left=i%cols*size+3,top=Math.floor(i/cols)*size+3
    cells.push({input,left,top})
    rects.push([left,top,w,h])
  }
  await sharp({create:{width:cols*size,height:Math.ceil(list.length/cols)*size,channels:4,background:'#00000000'}})
    .composite(cells).png().toFile(out+key+'.png')
  frames[key]=rects
}
async function build(){
  for (const [i,group] of sources.entries()) {
    const file=String(i).padStart(2,'0')
    group.forEach((image,row)=>actors[image.split('_')[0]]={image,file,row})
    await pack(file,await regions('actions/'+file,3,group.length*3),3,388)
  }
  for (const key of ["board","market"])
    await pack(key,await regions("actions/"+key,3,6),3,368)
  const pixels=[]
  for(let i=5;i<=10;i++) pixels.push(...await regions('pixel/'+i,2,4))
  pixels.push(...await regions('pixel/4',3,5))
  names.forEach((name,i)=>actors[name].pixel=i)
  await pack('field',pixels,6,172)
  await pack('landmarks',await regions('places/city',3,6),3,410)
  await pack('objects',await regions('places/cut',3,6),3,256)
  for(const [file,ids] of [['night',['plaza','launch','exchange','hq']],['west',['jungle','valley','datacenter','premiere']]]){
    const path=root+'places/'+file+'.png'
    const {width,height}=await sharp(path).metadata()
    for(const [i,id] of ids.entries())await sharp(path).extract({left:Math.floor(width/2)*(i%2)+3,top:Math.floor(height/2)*(i>>1)+3,width:Math.floor(width/2)-6,height:Math.floor(height/2)-6})
      .jpeg({quality:95}).toFile(out+id+'.jpg')
  }
  await sharp(root+'places/district.png').resize(800).jpeg({quality:92}).toFile(out+'district.jpg')
  fs.writeFileSync(out+'index.json',JSON.stringify({actors,frames},null,2)+'\n')
  console.log(names.length+' characters, '+names.length*3+' combat frames, 4 bosses, 7 regions')
}
build().catch(e=>{console.error(e);process.exitCode=1})
