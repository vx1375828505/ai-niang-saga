const {chromium}=require('playwright'),{parse}=require('marked'),fs=require('fs'),url=require('url'),assert=require('assert');
(async()=>{
let repo='ai-niang-saga/', html=parse(fs.readFileSync(repo+'README.md','utf8'));
for(let [,link] of html.matchAll(/(?:srcset|src|href)="([^"]+)"/g)){if(link.startsWith('https:')){assert.equal(link,'https://github.com/vx1375828505/ai-niang-saga/releases/latest');continue}
assert(fs.existsSync(repo+link.split('#')[0]),link)}
fs.writeFileSync('preview.html',`<!DOCTYPE html><html lang="zh-CN"><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>AI 娘物语 · README 本地预览</title><base href="./ai-niang-saga/"><style>
*{box-sizing:border-box}body{margin:0;background:#fff;color:#1f2328;font:16px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI","Microsoft YaHei",sans-serif;overflow-wrap:break-word}article{max-width:946px;padding:32px;margin:auto;border:1px solid #d1d9e0;border-radius:6px}img{max-width:100%;height:auto}p,ol,ul,pre{margin:0 0 16px}li+li{margin-top:4px}a{color:#0969da;text-decoration:underline}h2,h3{margin:24px 0 16px;font-weight:600;line-height:1.25}h2{font-size:1.5em;border-bottom:1px solid #d1d9e0;padding-bottom:.3em}code{padding:.2em .4em;font-size:85%;border-radius:6px;background:#818b981f}pre{background:#f6f8fa;overflow:auto;padding:16px}pre code{background:none;padding:0}summary{cursor:pointer}hr{border:0;height:4px;background:#d1d9e0;margin:24px 0}@media(max-width:767px){article{padding:16px;border:0}}
</style><article>${html}</article></html>`);
let b=await chromium.launch({channel:'msedge',headless:true})
try{
for(let width of [1440,768,641,640,390,360,320]){
let page=await b.newPage({viewport:{width,height:900}});
await page.goto(url.pathToFileURL(process.cwd()+'/preview.html').href);
let info=await page.evaluate(async()=>{
let pics=[...document.querySelectorAll('picture img')];
await Promise.all([...document.images].map(i=>i.decode()));
const imgs=[...document.images].map(i=>i.getBoundingClientRect());if(imgs.length!==11||imgs[6].y!==imgs[7].y||imgs[8].y!==imgs[9].y)throw Error("navigation wrapped");let gap=Math.max(...[1,2,3,4,5,6,8,10].map(i=>imgs[i].y-imgs[i-1].bottom));let a=document.querySelector('article'),rect=a.getBoundingClientRect();
return {gap,overflow:document.documentElement.scrollWidth>innerWidth,sources:pics.map(p=>p.currentSrc.split('/').pop()),button:pics[0].closest('a').href,clip:{x:rect.x,y:0,width:rect.width,height:Math.ceil(rect.height)}}})
console.log(width,info.gap,info.overflow,info.clip.height);assert(!info.overflow);assert(info.sources.length==7&&info.sources.every(x=>x.includes('mobile')===(width<=640)));assert(info.button.endsWith('/releases/latest'))
if([1440,360].includes(width))await page.screenshot({path:width==1440?'desktop.png':'mobile.png',clip:info.clip,fullPage:true})
await page.close()
}
}finally{await b.close()}
})()


