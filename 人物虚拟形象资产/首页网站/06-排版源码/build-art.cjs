const {chromium}=require('playwright'),sharp=require('sharp'),fs=require('fs');
(async()=>{
const b=await chromium.launch({channel:'msedge',headless:true});
try{
const page=await b.newPage();await page.goto(require('url').pathToFileURL(process.cwd()+'/visual.html').href);
for(let name of ['prologue','team','story','roster','live','project','download'].flatMap(x=>[x,x+'-mobile']).concat(['release','market','roadmap','guide'])){
if(process.argv[2]&&!process.argv.slice(2).includes(name.split('-')[0]))continue;
const data=await page.evaluate(name=>draw(name),name)
let f='ai-niang-saga/docs/team/'+name+'.jpg';
await sharp(await page.locator('canvas').screenshot()).jpeg({quality:89,mozjpeg:true,chromaSubsampling:'4:4:4'}).toFile(f)
await sharp(f).resize(name.endsWith('mobile')?360:Math.min(850, name.match(/guide|release|roadmap|market/)?415:850)).toFile(name+'.png')
}
}finally{await b.close()}
})()




