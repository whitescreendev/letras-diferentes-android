/* Mobile WebView-equivalent browser regression with the Android bridge mocked.
   Actual Android device startup is checked separately; this is not an emulator. */
const {chromium}=require('playwright');
const http=require('node:http'),fs=require('node:fs'),path=require('node:path'),assert=require('node:assert/strict');
const root=path.resolve(__dirname,'../app/src/main/assets');
const mime={'.html':'text/html; charset=utf-8','.js':'text/javascript; charset=utf-8','.css':'text/css; charset=utf-8','.webp':'image/webp','.svg':'image/svg+xml'};
const csp="default-src 'self'; script-src 'self' 'unsafe-inline'; style-src 'self' 'unsafe-inline' https://fonts.googleapis.com; img-src 'self' data: blob:; font-src 'self' https://fonts.gstatic.com data:; connect-src 'self' data: blob:; object-src 'none'; frame-src 'none'; base-uri 'none'; form-action 'none'";
const server=http.createServer((req,res)=>{
 try{
   let p=decodeURIComponent(new URL(req.url,'http://localhost').pathname);
   let f=path.resolve(root,'.'+p);
   if(!f.startsWith(root+path.sep)&&f!==root){res.writeHead(404);return res.end();}
   if(fs.existsSync(f)&&fs.statSync(f).isDirectory()) f=path.join(f,'index.html');
   if(!fs.existsSync(f)||!fs.statSync(f).isFile()){res.writeHead(404);return res.end();}
   res.setHeader('Content-Type',mime[path.extname(f)]||'application/octet-stream');
   if(f.endsWith('.html'))res.setHeader('Content-Security-Policy',csp);
   res.end(fs.readFileSync(f));
 }catch(e){res.writeHead(500);res.end();}
});
(async()=>{
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const url='http://127.0.0.1:'+server.address().port;
 const browser=await chromium.launch({headless:true,args:['--no-sandbox']});
 const page=await browser.newPage({viewport:{width:393,height:852},isMobile:true,hasTouch:true,deviceScaleFactor:1,userAgent:'Mozilla/5.0 (Linux; Android 15; Mobile) AppleWebKit/537.36 Chrome/135.0.0.0 Mobile Safari/537.36'});
 const errors=[];
 page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/*',route=>route.request().url().startsWith(url)||/^(data:|blob:)/.test(route.request().url())?route.continue():route.abort());
 await page.addInitScript(()=>{
   let i=0;window.__androidLogs=[];
   window.LDNative={
     copy:t=>(window.__androidLogs.push(['copy',t]),true),
     beginFile:(n,m,s)=>(window.__androidLogs.push(['begin',n,m,s]),'token-'+(++i)),
     writeChunk:()=>true,finishFile:()=>true,cancelFile:()=>{},
     saveFile:t=>(window.__androidLogs.push(['save',t]),true),
     shareFiles:(f,t)=>(window.__androidLogs.push(['share',f,t]),true),
     shareText:(t,n)=>(window.__androidLogs.push(['shareText',t,n]),true),
     openLink:u=>window.__androidLogs.push(['external',u]),speech:l=>(window.__androidLogs.push(['speech',l]),true),
     previewFile:t=>(window.__androidLogs.push(['preview',t]),true),notifyError:e=>window.__androidLogs.push(['error',e])
   };
 });
 try{
   for(const p of ['/','/us/','/mx/']){
     await page.goto(url+p,{waitUntil:'domcontentloaded'});
     await page.waitForFunction(()=>window.FSDMarketFonts?.getScope('quick').length===316&&window.FSD_SYMBOLS_3418?.length===3418);
     assert.equal(await page.locator('.lf-tab').count(),4,p);
     assert.equal(await page.evaluate(()=>window.FSDMarketFonts.getScope('game').length),300);
   }
   await page.goto(url+'/',{waitUntil:'domcontentloaded'});
   await page.waitForFunction(()=>window.FSDMarketFonts?.getScope('quick').length===316);
   await page.locator('#quick-input').fill('Ação Brasil');
   await page.waitForFunction(()=>document.getElementById('quick-grid')?.__fsdRawValue==='Ação Brasil');
   await page.locator('#quick-copy').click();
   await page.waitForFunction(()=>window.__androidLogs.some(e=>e[0]==='copy'&&e[1]==='Ação Brasil'));
   await page.locator('#fsd-aesthetic-generate').click();
   await page.waitForFunction(()=>!!document.getElementById('fsd-aesthetic-output')?.textContent.trim());
   fs.mkdirSync('qa/screenshots',{recursive:true});
   await page.screenshot({path:'qa/screenshots/quick.png'});
   await page.locator('.lf-tab[data-tab="writer"]').click();
   await page.locator('#tw-editor').fill('João — café');
   await page.locator('#tw-btn-copy').click();
   await page.waitForFunction(()=>window.__androidLogs.some(e=>e[0]==='copy'&&e[1]==='João — café'));
   await page.locator('#tw-file-input').setInputFiles({name:'fixture.txt',mimeType:'text/plain',buffer:Buffer.from('Olá, São Paulo!')});
   await page.waitForFunction(()=>document.getElementById('tw-editor')?.value==='Olá, São Paulo!');
   await page.screenshot({path:'qa/screenshots/writer.png'});
   await page.locator('.lf-tab[data-tab="bio"]').click();
   await page.locator('#bio-input').fill('Brasil\nCriador');
   await page.locator('#bio-copy').click();
   await page.waitForFunction(()=>window.__androidLogs.some(e=>e[0]==='copy'&&e[1]==='Brasil\nCriador'));
   await page.screenshot({path:'qa/screenshots/bio.png'});
   await page.locator('.lf-tab[data-tab="pro"]').click();
   await page.locator('#lf194-input').fill('Brasil');
   await page.locator('#lf194-btn-random').click();
   await page.waitForFunction(()=>!!document.getElementById('lf194-preview')?.textContent.trim());
   await page.locator('#lf194-btn-copy').click();
   await page.screenshot({path:'qa/screenshots/game.png'});
   assert.deepEqual(errors,[],'Uncaught page errors');
   console.log('PASS: three locales; quick/style, aesthetic, writer/import/copy, bio and game flows on mobile Chromium with network blocked.');
 }finally{await browser.close();server.close();}
})().catch(e=>{console.error(e);server.close();process.exitCode=1});
