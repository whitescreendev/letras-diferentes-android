const assert=require('node:assert/strict');
const {test}=require('node:test');
const fs=require('node:fs'),path=require('node:path'),crypto=require('node:crypto');
const {report}=require('./engine-audit.cjs');
const base=path.resolve(__dirname,'..');
const assetDir=path.join(base,'app/src/main/assets');
const manifest=new Map(JSON.parse(fs.readFileSync(path.join(base,'GIT_TREE_MANIFEST.json'),'utf8')).map(e=>[e.path,e]));
const referenceFiles=['index.html','us/index.html','mx/index.html','sobre/index.html','privacidade/index.html','localizacao-ptbr.js','favicon.svg',
  'assets/aesthetic-engine.js','assets/font-converter.js','assets/generator-engine.js','assets/jszip-3.10.1.js','assets/letras-diferentes-logo.webp','assets/locale-library-nav.css','assets/localizacao-esmx.js','assets/text-writer.js'];
function gitSha(buf){return crypto.createHash('sha1').update('blob '+buf.length+'\0').update(buf).digest('hex');}
test('all 15 reused files match the frozen Git blobs; HTML only contains documented app-specific edits',()=>{
 for(const file of referenceFiles){
   let b=fs.readFileSync(path.join(assetDir,file));
   if(file.endsWith('index.html')){
     const s=b.toString('utf8');
     assert.ok(s.includes('<script src="/android-bridge.js"></script>'),file);
     b=Buffer.from(s.replace('<script src="/android-bridge.js"></script>','').replaceAll('href="/privacy-app/"','href="/privacidade/"'));
   }
   assert.equal(gitSha(b),manifest.get(file).sha,file);
 }
});
test('both original symbol tables contain the same 3418 distinct entries',()=>{
 const r=report().symbolTables;
 for(const table of [r.generator,r.writer]){assert.equal(table.entries,3418);assert.equal(table.unique,3418);}
 assert.equal(r.identical,true);
});
test('market enhancement retains 300 core mappings and 316 Brazilian quick/bio/writer styles',()=>{
 const pt=report().locales[0];
 assert.equal(pt.market,'pt-BR');
 for(const v of Object.values(pt.groups))assert.equal(v.sourceEntries,300);
 for(const group of ['quick','bio','writer']){assert.equal(pt.groups[group].marketEntries,316);assert.equal(pt.groups[group].uniqueNames,316);}
 assert.equal(pt.groups.game.marketEntries,300);
});
test('all three source locales keep their actual mapping sizes and four market scopes',()=>{
 for(const l of report().locales){
   assert.deepEqual(Object.keys(l.groups),['quick','bio','game','writer']);
   for(const v of Object.values(l.groups)){assert.equal(v.sourceEntries,300);assert.equal(v.uniqueNames,v.marketEntries);assert.ok(v.marketEntries>=300);}
 }
});
test('Portuguese sample output preserves canonical accent information in the original market engine',()=>{
 const pt=report().locales[0].groups.quick;
 assert.equal(pt.samples.Brasil,'ℬ𝓇𝒶𝓈𝒾𝓁');
 assert.equal(pt.samples.Ação,'𝒜𝒸̧𝒶̃ℴ');
 assert.equal(pt.samples.João,'𝒥ℴ𝒶̃ℴ');
});
test('all three bundled locale pages expose four original tabs and required adapter script',()=>{
 for(const file of ['index.html','us/index.html','mx/index.html']){
   const html=fs.readFileSync(path.join(assetDir,file),'utf8');
   for(const t of ['writer','quick','bio','pro'])assert.ok(html.includes('data-tab="'+t+'"'),file+':'+t);
   for(const engine of ['font-converter.js','generator-engine.js','aesthetic-engine.js','text-writer.js','jszip-3.10.1.js'])assert.ok(html.includes('/assets/'+engine),file+':'+engine);
 }
});
test('APK source explicitly removes direct internet and requests no storage, microphone, location or advertising identifier permissions',()=>{
 const m=fs.readFileSync(path.join(base,'app/src/main/AndroidManifest.xml'),'utf8');
 assert.match(m,/android:name="android.permission.INTERNET" tools:node="remove"/);
 assert.doesNotMatch(m,/android.permission.(RECORD_AUDIO|READ_EXTERNAL_STORAGE|WRITE_EXTERNAL_STORAGE|MANAGE_EXTERNAL_STORAGE|ACCESS_FINE_LOCATION|CAMERA|AD_ID)/);
 assert.match(m,/android:exported="false"/);
 assert.match(m,/android:allowBackup="false"/);
});

test('nine existing handwritten fonts are pinned and routed locally without editing the frozen HTML',()=>{
 const c=JSON.parse(fs.readFileSync(path.join(base,'scripts/handwriting-fonts.json'),'utf8'));
 assert.equal(c.families.length,9);
 const css=fs.readFileSync(path.join(assetDir,'assets/handwriting-fonts.css'),'utf8');
 const java=fs.readFileSync(path.join(base,'app/src/main/java/co/letrasdiferentes/android/MainActivity.java'),'utf8');
 for(const f of c.families){assert.ok(css.includes('font-family: "'+f.family+'"'));assert.ok(css.includes('/assets/fonts/'+f.folder+'/font.ttf'));assert.match(f.font.sha,/^[a-f0-9]{40}$/);assert.match(f.licenseFile.sha,/^[a-f0-9]{40}$/);}
 assert.ok(java.includes('.replace(FONT_CSS, "/assets/handwriting-fonts.css")'));
 assert.doesNotMatch(java,/return null;\s*\/\/.*Google Fonts/);
});
