const { chromium } = require('playwright'); const fs=require('fs');
(async()=>{const b=await chromium.launch();const p=await b.newPage();
for (const f of process.argv.slice(3)){ const svg=fs.readFileSync(f,'utf8');
 for (const s of [1024,512,256,128,64,32,16]){ await p.setViewportSize({width:s,height:s});
  await p.setContent(`<html><body style="margin:0;background:transparent">${svg.replace('width="1024" height="1024"',`width="${s}" height="${s}"`)}</body></html>`);
  const name=f.split('/').pop().replace('.svg','');
  await p.screenshot({path:`${process.argv[2]}/${name}-${s}.png`,omitBackground:true,clip:{x:0,y:0,width:s,height:s}});}}
await b.close();})();
