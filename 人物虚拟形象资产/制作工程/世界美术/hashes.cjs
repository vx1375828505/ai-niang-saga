const {repo,base,dirs}=require("./assets.cjs")
const path=require("node:path"),fs=require("node:fs"),crypto=require("node:crypto")
const file=path.join(repo,"art/images.sha256")
const existing=fs.readFileSync(file,"utf8").trim().split(/\r?\n/)
const lines=new Map(existing.map(line=>[line.slice(66),line]))
const hashes=[]
function collect(dir){
  for (let ent of fs.readdirSync(path.join(repo,dir),{withFileTypes:true})){
    const name=dir+"/"+ent.name
    if (ent.isDirectory())collect(name)
    else if (/\.(jpg|png)$/i.test(name)){
      const hash=crypto.createHash("sha256").update(fs.readFileSync(path.join(repo,name))).digest("hex")
      if(name.startsWith("art/"))lines.set(name,hash+"  "+name)
      else hashes.push(hash+"  "+name.slice(path.relative(repo,base).length+1))
    }
  }
}
for(let d of Object.values(dirs))collect(path.relative(repo,path.join(base,d)).split(path.sep).join("/"))
for(let dir of ["art/world/map","art/world/building","art/world/gate","art/world/ui","art/world/props","art/world/weather"])collect(dir)
lines.set("art/vfx/energy.png",crypto.createHash("sha256").update(fs.readFileSync(path.join(repo,"art/vfx/energy.png"))).digest("hex")+"  art/vfx/energy.png")
const sorter=(a,b)=>Buffer.compare(Buffer.from(a.slice(66)),Buffer.from(b.slice(66)))
fs.writeFileSync(file,[...lines.values()].sort(sorter).join("\n")+"\n")
fs.writeFileSync(path.join(__dirname,"images.sha256"),hashes.sort(sorter).join("\n")+"\n")
