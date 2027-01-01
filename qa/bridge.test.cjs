const assert=require('node:assert/strict'),vm=require('node:vm'),fs=require('node:fs'),path=require('node:path');
const {test}=require('node:test');
const code=fs.readFileSync(path.resolve(__dirname,'../app/src/main/assets/android-bridge.js'),'utf8');
function setup(){const jobs=new Map(),logs=[],navigator={},handlers={};let id=0;
 const native={
  beginFile(name,type,size){const t='token-'+(++id);jobs.set(t,{name,type,size,chunks:[]});return t;},
  writeChunk(t,b64){jobs.get(t).chunks.push(Buffer.from(b64,'base64'));return true;},
  finishFile(t){const j=jobs.get(t);return Buffer.concat(j.chunks).length===j.size;},
  cancelFile(t){jobs.delete(t);logs.push(['cancel',t]);},
  saveFile(t){logs.push(['save',t]);return jobs.has(t);},
  shareFiles(json,title){logs.push(['shareFiles',JSON.parse(json),title]);return true;},
  shareText(text,title){logs.push(['shareText',text,title]);return true;},
  copy(text){logs.push(['copy',text]);return true;},
  notifyError(text){logs.push(['error',text]);},
  speech(lang){logs.push(['speech',lang]);return true;},
  openLink(link){logs.push(['open',link]);},
  previewFile(t){logs.push(['preview',t]);return true;}
 };
 const editor={value:'Olá',dispatchEvent:e=>logs.push(['input',e.type])};
 const document={documentElement:{lang:'pt-BR'},addEventListener:(e,fn)=>handlers[e]=fn,getElementById:id=>id==='tw-editor'?editor:null,querySelectorAll:()=>[]};
 class HTMLAnchorElement{click(){}}
 const window={LDNative:native,open(){}};
 const context=vm.createContext({window,navigator,document,HTMLAnchorElement,location:{href:'https://appassets.androidplatform.net/',origin:'https://appassets.androidplatform.net'},URL,Event,Blob,File,fetch,btoa,console});
 vm.runInContext(code,context);
 return {runtime:window.LDAndroidRuntime,native,logs,jobs,navigator,editor,handlers};
}
test('Unicode clipboard adapter preserves exact text',async()=>{
 const s=setup(); await s.navigator.clipboard.writeText('Ação 𝐀 👩‍💻');
 assert.deepEqual(s.logs,[['copy','Ação 𝐀 👩‍💻']]);
});
test('chunked file export preserves all bytes across multiple chunks',async()=>{
 const s=setup();const input=Buffer.from(Array.from({length:100001},(_,i)=>i%251));const blob=new Blob([input],{type:'image/png'});
 assert.equal(await s.runtime.saveBlob(blob,'sample.png'),true);
 const t=s.logs.find(x=>x[0]==='save')[1];const j=s.jobs.get(t);
 assert.ok(j.chunks.length>1);assert.deepEqual(Buffer.concat(j.chunks),input);
});
test('file export rejects unsupported extension and does not start native save',async()=>{
 const s=setup();assert.equal(await s.runtime.saveBlob(new Blob(['abc']),'unsafe.exe'),false);
 assert.equal(s.jobs.size,0);assert.equal(s.logs[0][0],'error');
});
test('multiple real files stage and share using native token list',async()=>{
 const s=setup();const files=[new File(['123'],'a.png',{type:'image/png'}),new File(['456'],'b.png',{type:'image/png'})];
 assert.equal(s.navigator.canShare({files}),true);
 await s.navigator.share({files,title:'Carrossel'});
 const e=s.logs[0];assert.equal(e[0],'shareFiles');assert.equal(e[1].length,2);
 assert.equal(s.jobs.size,2);
});
test('text share keeps original text and URL, no auto-post',async()=>{
 const s=setup();await s.navigator.share({text:'Olá 𝐀',url:'https://letrasdiferentes.co/'});
 assert.equal(s.logs[0][1],'Olá 𝐀\nhttps://letrasdiferentes.co/');
});
test('native cancellation on failed chunk leaves no staged file',async()=>{
 const s=setup();s.native.writeChunk=()=>false;
 assert.equal(await s.runtime.saveBlob(new Blob(['abc']),'file.txt'),false);
 assert.equal(s.jobs.size,0);assert.ok(s.logs.some(x=>x[0]==='cancel'));
});
test('speech result appends text and triggers original editor input handler',()=>{
 const s=setup();s.runtime.onSpeechResult('São Paulo');
 assert.equal(s.editor.value,'Olá São Paulo');assert.deepEqual(s.logs,[['input','input']]);
});
test('no open overlay returns false so native back can navigate',()=>{assert.equal(setup().runtime.closeOverlay(),false)});
