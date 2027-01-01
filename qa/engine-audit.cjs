const fs=require('node:fs'),path=require('node:path'),vm=require('node:vm');
const root=path.resolve(__dirname,'../app/src/main/assets');
const text=f=>fs.readFileSync(path.join(root,f),'utf8');
function arrayCode(source,name){
  const match=source.match(new RegExp('(?:const|let|var)\\s+'+name+'\\s*=\\s*(\\[[\\s\\S]*?^\\s*\\]);','m'));
  if(!match)throw new Error('Missing array: '+name);
  return match[1];
}
function symbolArray(source){
  const match=source.match(/function av3450\(\)\{return\s*(\[[\s\S]*?\])\s*;?\}/);
  if(!match)throw new Error('Missing source symbol table');
  return vm.runInNewContext(match[1]);
}
function marketAudit(page,lang){
  let html=text(page);
  let market=html.match(/<script id="fsd-market-font-engine-v1">([\s\S]*?)<\/script>/);
  if(!market)throw new Error('No market engine in '+page);
  const window={};
  const context=vm.createContext({window,document:{documentElement:{lang,dataset:{}},getElementById:()=>null},location:{search:''},URLSearchParams,console,Intl});
  vm.runInContext(market[1],context);
  const api=window.FSDMarketFonts;
  const specs=[['quick','assets/font-converter.js','Fr'],['bio','assets/font-converter.js','FrPure'],['game','assets/generator-engine.js','Fr'],['writer','assets/text-writer.js','TW_FONTS']];
  const groups={};
  for(const [scope,source,name] of specs){
    let array=vm.runInContext(arrayCode(text(source),name),context);
    const before=array.length;
    api.apply(array,{scope,additions:scope!=='game'});
    // Validate the actual market engine's counts, and representative output where the array's helpers are available.
    let samples={};
    for(const s of ['Brasil','Ação','João','ABCabc123']){
      try{samples[s]=array[0].fn(s)}catch(e){samples[s]=null;}
    }
    groups[scope]={sourceEntries:before,marketEntries:array.length,uniqueNames:new Set(array.map(f=>f.name)).size,firstStyle:array[0]?.name,samples};
  }
  return {page,lang,market:api.market,groups};
}
function report(){
 const generator=symbolArray(text('assets/generator-engine.js'));
 const writer=symbolArray(text('assets/text-writer.js'));
 return {symbolTables:{generator:{entries:generator.length,unique:new Set(generator).size},writer:{entries:writer.length,unique:new Set(writer).size},identical:JSON.stringify(generator)===JSON.stringify(writer)},locales:[marketAudit('index.html','pt-BR'),marketAudit('us/index.html','en-US'),marketAudit('mx/index.html','es-MX')],method:'Executed original market engine and mapping definitions in isolated Node VM; not a full browser/WebView flow.'};
}
if(require.main===module)console.log(JSON.stringify(report(),null,2));
module.exports={report};
