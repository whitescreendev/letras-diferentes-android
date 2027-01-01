/* Android-only adapters. Original text engines are intentionally unchanged. */
(function () {
  'use strict';
  const native = window.LDNative;
  if (!native || window.LDAndroidRuntime) return;
  const MAX = 64 * 1024 * 1024;
  const CHUNK = 32760;
  const messages = {
    'pt-br': ['Não foi possível exportar o arquivo.', 'Compartilhar', 'Arquivo muito grande ou formato não suportado.'],
    'en-us': ['Could not export the file.', 'Share', 'File too large or unsupported format.'],
    'es-mx': ['No se pudo exportar el archivo.', 'Compartir', 'Archivo demasiado grande o formato no compatible.']
  };
  const language = () => (document.documentElement.lang || 'pt-BR');
  const message = i => (messages[language().toLowerCase()] || messages['pt-br'])[i];
  function notify(text){ try { native.notifyError(String(text)); } catch (_) {} }
  function accepted(name) { return /\.(png|pdf|docx|zip|txt|md)$/i.test(String(name || '')); }
  function asBase64(bytes) {
    let binary = '';
    for (let i=0;i<bytes.length;i++) binary += String.fromCharCode(bytes[i]);
    return btoa(binary);
  }
  async function getBuffer(blob) {
    if (typeof blob.arrayBuffer === 'function') return blob.arrayBuffer();
    return new Promise((resolve,reject)=>{
      const reader = new FileReader();
      reader.onload = () => resolve(reader.result);
      reader.onerror = () => reject(reader.error || new Error('Read failed'));
      reader.readAsArrayBuffer(blob);
    });
  }
  async function stage(blob, name) {
    if (!blob || !Number.isFinite(blob.size) || blob.size < 0 || blob.size > MAX || !accepted(name))
      throw new Error(message(2));
    const token = native.beginFile(String(name), String(blob.type || ''), blob.size);
    if (!token) throw new Error(message(0));
    try {
      for(let offset=0;offset<blob.size;offset+=CHUNK) {
        const bytes=new Uint8Array(await getBuffer(blob.slice(offset,offset+CHUNK)));
        if (!native.writeChunk(token, asBase64(bytes))) throw new Error(message(0));
      }
      if(!native.finishFile(token))throw new Error(message(0));
      return token;
    } catch (error) {
      native.cancelFile(token);
      throw error;
    }
  }
  async function saveBlob(blob,name) {
    let token;
    try {
      token=await stage(blob,name);
      if(!native.saveFile(token))throw new Error(message(0));
      return true; // queued for system picker; native result confirms actual persistence
    } catch(error) {
      if(token)native.cancelFile(token);
      notify(error.message || message(0));
      return false;
    }
  }
  async function share(data) {
    data=data||{};
    const files=Array.from(data.files||[]);
    const title=String(data.title || message(1));
    if(files.length) {
      if(files.length>12) throw new Error(message(2));
      const tokens=[];
      try{
        for(const file of files) tokens.push(await stage(file,file.name));
        if(!native.shareFiles(JSON.stringify(tokens),title))throw new Error(message(0));
        return;
      }catch(error){for(const t of tokens)native.cancelFile(t);throw error;}
    }
    const text=[data.text,data.url].filter(Boolean).join('\n');
    if(!text||!native.shareText(text,title))throw new Error(message(0));
  }
  function canShare(data) {
    const files=Array.from((data && data.files)||[]);
    return files.length ? files.length<=12 && files.every(f=>f.size<=MAX && accepted(f.name)) :
      !!(data && (data.text || data.url));
  }
  try {
    Object.defineProperty(navigator,'clipboard', { configurable:true, value:Object.freeze({
      writeText: text => native.copy(String(text)) ? Promise.resolve() : Promise.reject(new Error('Clipboard unavailable'))
    }) });
  } catch (_) {}
  try { Object.defineProperty(navigator,'share',{configurable:true,value:share}); } catch (_) {}
  try { Object.defineProperty(navigator,'canShare',{configurable:true,value:canShare}); } catch (_) {}

  function downloadAnchor(anchor) {
    if(!anchor||!anchor.hasAttribute('download'))return false;
    const href=anchor.href || '';
    if(!/^(blob:|data:)/i.test(href))return false;
    const name=anchor.getAttribute('download') || 'letras-diferentes.txt';
    // Read before the engine revokes its object URL.
    fetch(href).then(r=>r.blob()).then(b=>saveBlob(b,name)).catch(()=>notify(message(0)));
    return true;
  }
  const originalClick=HTMLAnchorElement.prototype.click;
  HTMLAnchorElement.prototype.click=function(){if(!downloadAnchor(this))return originalClick.call(this);};
  document.addEventListener('click',function(event){
    const target=event.target && event.target.closest ? event.target : null;
    if(!target)return;
    const voice=target.closest('#tw-btn-voice');
    if(voice){
      event.preventDefault();event.stopImmediatePropagation();
      if(!native.speech(language()))notify(message(0));
      return;
    }
    const anchor=target.closest('a');
    if(!anchor)return;
    if(downloadAnchor(anchor)){event.preventDefault();event.stopImmediatePropagation();return;}
    const href=anchor.href || '';
    try{
      const url=new URL(href, location.href);
      if(url.protocol==='https:' && url.origin!==location.origin) {
        event.preventDefault();event.stopImmediatePropagation();native.openLink(url.href);
      } else if(url.origin===location.origin && url.pathname.startsWith('/us/library/')) {
        event.preventDefault();event.stopImmediatePropagation();
        native.openLink('https://letrasdiferentes.co'+url.pathname+url.hash);
      }
    }catch(_){}
  },true);
  const originalOpen=window.open;
  window.open=function(url,target,features){
    const raw=String(url||'');
    if(/^(blob:|data:)/i.test(raw)){
      fetch(raw).then(r=>r.blob()).then(async blob=>{
        const ext=blob.type==='application/pdf'?'pdf':'png';
        const token=await stage(blob,'letras-diferentes-preview.'+ext);
        if(!native.previewFile(token)){native.cancelFile(token);throw new Error(message(0));}
      }).catch(()=>notify(message(0)));
      return {}; 
    }
    try{const u=new URL(raw,location.href);if(u.protocol==='https:'&&u.origin!==location.origin){native.openLink(u.href);return {};}}catch(_){}
    return originalOpen.call(window,url,target,features);
  };
  function onSpeechResult(text){
    const editor=document.getElementById('tw-editor');
    if(!editor||!text)return;
    editor.value += (editor.value && !/\s$/.test(editor.value) ? ' ' : '')+String(text).trim();
    editor.dispatchEvent(new Event('input',{bubbles:true}));
  }
  function closeOverlay(){
    const modals=[...document.querySelectorAll('.tw-modal.open,.lf-modal.open,.lf-modal.lf-open')];
    if(modals.length) {
      const m=modals[modals.length-1];
      const close=m.querySelector('.tw-modal-close,.lf-modal-close,#lf194-cert-close,[data-close]');
      if(close)close.click();else {m.classList.remove('open','lf-open');m.style.display='none';}
      return true;
    }
    return false;
  }
  window.LDAndroidRuntime=Object.freeze({saveBlob,share,canShare,onSpeechResult,closeOverlay});
})();
