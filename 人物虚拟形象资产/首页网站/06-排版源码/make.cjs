const {chromium}=require('playwright'),sharp=require('sharp'),fs=require('fs');
(async()=>{
const b=await chromium.launch({channel:'msedge',headless:true});
try{
const page=await b.newPage();await page.goto(require('url').pathToFileURL(process.cwd()+'/art.html').href);
for(let name of ['prologue','prologue-mobile','team','team-mobile']){
if(process.argv[2]&&!name.includes(process.argv[2]))continue;
const data=await page.evaluate(name=>draw(name),name)
let f='ai-niang-saga/docs/team/'+name+'.jpg';
await sharp(await page.locator('canvas').screenshot()).jpeg({quality:93,mozjpeg:true,chromaSubsampling:'4:4:4'}).toFile(f)
await sharp(f).resize(name.endsWith('mobile')?365:850).toFile(name+'.png')
}
}finally{await b.close()}
})()

