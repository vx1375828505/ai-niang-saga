// 分层 HUD 与透明天气 PNG。矢量路径在源文件内，数据由游戏按语言、状态动态叠加。
const {world,dest,png}=require("./assets.cjs")
const path=require("node:path"),sharp=require("sharp")
const defs = [
 ["metal","#fff6bc","#eeb856","#9d5121","#ffd580"],
 ["star","#ffffeb","#ffe779","#fc9925","#e47316"],
 ["off","#9fadc6","#647299","#38486a","#2b365e"],
 ["teal","#d6ffff","#43f4e2","#237886","#123153"],
 ["red","#ffba82","#f64a49","#7b142e","#440d25"],
 ["blue","#2b4677","#142e5a","#0a183c","#111731"],
 ["wine","#591029","#a11832","#710d2b","#390f25"],
 ["bright","#ffffff","#a5edff","#68b6ff","#7c8eff"]
].map(([id,...colors])=>'<linearGradient id="'+id+'" x2="0" y2="1">'+colors.map((s,i)=>'<stop offset="'+i/(colors.length-1)+'" stop-color="'+s+'"/>').join("")+"</linearGradient>").join("")
const paint=(s)=>s.startsWith("#")||s==="none"?s:"url(#"+s+")"
const pathD=(d,fill,stroke="none",b=0,extra="")=>'<path d="'+d+'" fill="'+paint(fill)+'" stroke="'+paint(stroke)+'" stroke-width="'+b+'" stroke-linejoin="round" stroke-linecap="round" '+extra+'/>'
const circle=(x,y,r,fill,s="none",b=0)=>'<circle cx="'+x+'" cy="'+y+'" r="'+r+'" fill="'+paint(fill)+'" stroke="'+paint(s)+'" stroke-width="'+b+'"/>'
const cut=(x,y,w,h,r,f,s="none",b=0)=>pathD("M"+[x+r,y]+"h"+(w-2*r)+"l"+[r,r]+"v"+(h-2*r)+"l"+[-r,r]+"h-"+(w-2*r)+"l"+[-r,-r]+"v-"+(h-2*r)+"Z",f,s,b)
const gem=(x,y,s,f="teal")=>pathD("M"+x+" "+(y-s)+"l"+[s*.7,s]+" "+[-s*.7,s]+" "+[-s*.7,-s]+"Z",f,"metal",Math.max(1,s*.13))
const rep=(n,fn)=>Array.from({length:n},(_,i)=>fn(i)).join("")
const mirror=(w,d)=>d+'<g transform="translate('+w+' 0) scale(-1 1)">'+d+'</g>'
const emit=async(name,w,h,d)=>sharp(Buffer.from('<svg xmlns="http://www.w3.org/2000/svg" width="'+w+'" height="'+h+'" viewBox="0 0 '+w+' '+h+'"><defs>'+defs+'</defs>'+d+'</svg>')).png(png).toFile(dest(path.join(world,name+".png")))
async function main(){
  const star="M48 5 61 32 91 36 69 57 74 88 48 73 21 88 26 57 5 36 35 32Z"
  for(let on of [true,false])await emit("ui/star-"+(on?"on":"off"),96,96,
    pathD(star,"none","#101b36",9)+pathD(star,on?"star":"off",on?"#ffedac":"#879bbf",4)+
    pathD("M48 5V48L35 32ZM5 36L48 48 26 57ZM21 88L48 48V73ZM74 88L48 48 69 57ZM91 36L48 48 61 32Z",on?"#ffffff65":"#ccccff26"))
  for(let k of ["locked","ready","cleared"]){
    let f=k==="locked"?"off":k==="ready"?"metal":"teal"
    const shackle=k==="locked"?"M29 44V32a19 19 0 0 1 38 0V44":"M26 45V30a18 18 0 0 1 36 -2"
    await emit("ui/"+k,96,96,k==="cleared"?
      pathD("M48 6 85 20V48Q83 74 48 90Q13 74 11 48V20Z","blue",f,7)+pathD("M26 47 42 62 70 32","none","#83ffcf",10):
      pathD(shackle,"none","#122245",14)+pathD(shackle,"none",f,8)+cut(16,39,64,46,8,f,"#1b2441",5)+circle(48,57,7,"#142243")+cut(44,59,8,14,2,"#142243"))
  }
  // 对应 270×480 的 4 倍底图，卡片锚点由 drawPlazaBoard 决定。
  let bg=cut(0,0,1080,1920,0,"blue")
  bg+=rep(100,i=>circle((107*i+72)%1060+10,(i*i*71+48)%1900+10,1+i%3,i%4?"#7ccaff77":"#ffde8d99"))
  bg+=rep(5,i=>circle(540,916,448+i*68,"none","#71b5f126",2))
  bg+=cut(20,36,1040,1848,52,"#061332a0","metal",5)+cut(33,49,1014,1822,45,"none","#8db4d2",2)
  bg+=mirror(1080,pathD("M49 246V91L91 49H411L445 83H488M40 161H65L105 121H180M63 190L102 151H132","none","metal",5)+gem(63,157,19)+gem(430,69,10))
  bg+=pathD("M451 47H629L600 76H572L540 108 508 76H480Z","blue","metal",5)+gem(540,62,33)
  bg+=cut(56,208,968,96,27,"#071b35","off",2)
  for(let i=0;i<6;i++){
    const y=384+192*i
    bg+=cut(56,y,968,168,20,"blue","off",3)+cut(62,y+6,956,156,16,"none","#688aba7a",1)
    bg+=cut(73,y+10,135,148,18,"#102343","metal",2)
    bg+=pathD("M220 "+(y+84)+"H752M762 "+(y+22)+"v124","none","#6f8dac69",2)
    bg+=mirror(1080,gem(54,y+84,11,i===5?"star":"teal"))
  }
  bg+=mirror(1080,pathD("M35 1710V1827L79 1871H368L394 1845H476","none","metal",4)+gem(52,1787,16))
  bg+=gem(540,1864,23)
  await emit("ui/leaderboard",1080,1920,bg)
  await emit("ui/hp-frame",496,140,cut(5,5,486,130,28,"none","metal",6)+cut(12,12,472,116,21,"none","#fff8c172",2)+
    cut(32,92,432,28,10,"none","metal",3)+rep(9,i=>pathD("M"+(36+42.4*(i+1))+" 96v20","none","#3f122784",2))+
    mirror(496,gem(19,105,14,"red")+pathD("M9 65V34L34 10H80","none","#ffeeca",4)))
  await emit("ui/hp-fill",424,20,cut(0,0,424,20,7,"red")+pathD("M6 3H416","none","#ffeaa99a",3))
  await emit("ui/warning",1000,104,cut(3,4,994,96,28,"wine","metal",5)+cut(12,12,976,80,21,"none","#ff9587",2)+
    mirror(1000,rep(8,i=>pathD("M"+(26+i*17)+" 86l38 -68","none","#ffb75e27",8))+gem(18,52,16,"star"))+
    pathD("M315 5H685M315 99H685","none","#ffebad",4))
  await emit("ui/valuation",640,124,cut(6,15,628,98,26,"blue","metal",6)+cut(16,24,608,80,18,"none","#739eca",2)+
    mirror(640,gem(25,64,22)+pathD("M48 9H142L156 22M48 119H142L156 106","none","metal",4))+gem(320,16,13))
  // 单独雨线、水花、风带、分叉电光。颜色保持浅色，供 T39 做着色与透明度插值。
  await emit("weather/rain",32,160,pathD("M16 2Q22 112 22 138Q16 160 10 138Z","bright"))
  await emit("weather/splash",128,64,pathD("M9 24Q30 26 42 46M108 14Q90 30 89 46M38 9L52 33","none","#cdedff",4)+pathD("M15 45Q17 26 109 41Q128 59 52 58Q8 56 15 45","none","#c3eaffac",3)+circle(72,18,4,"#effdff"))
  await emit("weather/wind",384,128,pathD("M6 87Q62 29 173 56T378 22Q329 101 174 64Q72 41 6 87","bright")+pathD("M56 105Q123 71 202 95C292 117 329 47 295 43Q262 40 275 61","none","#cff5ffb3",4)+pathD("M100 20Q161 7 243 33","none","#ddffffb0",3))
  let bolt="M188 7L99 175L155 158L64 297L113 281L33 504L164 246L106 263L206 117L141 137Z"
  await emit("weather/lightning",256,512,pathD(bolt,"none","#527fff40",23)+pathD(bolt,"none","#72ceff9c",9)+pathD(bolt,"#fcfeff")+pathD("M115 221L82 189L71 140L27 98M135 296L181 253L189 273L233 208","none","#ccfaff",4))
}
main().catch(e=>{console.error(e);process.exitCode=1})
