/* Sayfill v0.4.0 | Speak it, it fills. Default engine: browser Web Speech API. Optional offline engine: TinyASR (Apache-2.0, https://github.com/dkaraush/tinyasr). */
(function(root){'use strict';if(root.Sayfill)return;
// code: default speech locale, native name. Mirrors the languages listed by TinyASR; browser support varies.
const LOCALES=Object.fromEntries(`en:en-US:English|zh:zh-CN:中文（简体）|zh-TW:zh-TW:中文（繁體）|yue:yue-Hant-HK:粵語|es:es-ES:Español|hi:hi-IN:हिन्दी|ar:ar-SA:العربية|pt:pt-BR:Português|bn:bn-IN:বাংলা|ru:ru-RU:Русский|ja:ja-JP:日本語|fr:fr-FR:Français|de:de-DE:Deutsch|ur:ur-IN:اردو|id:id-ID:Bahasa Indonesia|ms:ms-MY:Bahasa Melayu|pa:pa-IN:ਪੰਜਾਬੀ|mr:mr-IN:मराठी|te:te-IN:తెలుగు|ta:ta-IN:தமிழ்|kn:kn-IN:ಕನ್ನಡ|ml:ml-IN:മലയാളം|gu:gu-IN:ગુજરાતી|or:or-IN:ଓଡ଼ିଆ|as:as-IN:অসমীয়া|si:si-LK:සිංහල|tr:tr-TR:Türkçe|az:az-AZ:Azərbaycan|ko:ko-KR:한국어|vi:vi-VN:Tiếng Việt|it:it-IT:Italiano|fa:fa-IR:فارسی|th:th-TH:ไทย|lo:lo-LA:ລາວ|my:my-MM:မြန်မာ|km:km-KH:ខ្មែរ|am:am-ET:አማርኛ|pl:pl-PL:Polski|uk:uk-UA:Українська|cs:cs-CZ:Čeština|sk:sk-SK:Slovenčina|ro:ro-RO:Română|sq:sq-AL:Shqip|nl:nl-NL:Nederlands|af:af-ZA:Afrikaans|sv:sv-SE:Svenska|da:da-DK:Dansk|nb:nb-NO:Norsk bokmål|nn:nn-NO:Norsk nynorsk|is:is-IS:Íslenska|fi:fi-FI:Suomi|et:et-EE:Eesti|lv:lv-LV:Latviešu|lt:lt-LT:Lietuvių|hu:hu-HU:Magyar|el:el-GR:Ελληνικά|bg:bg-BG:Български|sr:sr-RS:Српски|hr:hr-HR:Hrvatski|bs:bs-BA:Bosanski|sl:sl-SI:Slovenščina|mk:mk-MK:Македонски|be:be-BY:Беларуская|he:he-IL:עברית|hy:hy-AM:Հայերեն|ka:ka-GE:ქართული|kk:kk-KZ:Қазақша|ky:ky-KG:Кыргызча|uz:uz-UZ:Oʻzbekcha|tg:tg-TJ:Тоҷикӣ|tk:tk-TM:Türkmençe|tt:tt-RU:Татарча|ba:ba-RU:Башҡортса|mn:mn-MN:Монгол|ku:ku-TR:Kurdî|ckb:ckb-IQ:کوردی`.split('|').map(row=>{const [code,id,name]=row.split(':');return [code,[id,name]]}));
function locale(code){if(LOCALES[code])return {id:LOCALES[code][0],base:code,name:LOCALES[code][1]};const base=code.split('-')[0];return LOCALES[base]?{id:code,base,name:LOCALES[base][1]}:null}
// Picks the enabled list and the starting language: explicit option, then browser language, then first enabled.
function choose(){const codes=[].concat(cfg.languages||Object.keys(LOCALES)).join(',').split(',').map(c=>c.trim()).filter(Boolean);enabled=codes.map(locale).filter(Boolean);if(!enabled.length)enabled=[locale('en')];
const want=cfg.language||root.navigator?.language||'';const base=want.split('-')[0];let found=enabled.find(l=>l.id===want);if(!found){found=enabled.find(l=>l.base===base);if(found&&(cfg.language||found.id===LOCALES[base][0]))found.id=want;if(!found&&cfg.language&&locale(want))enabled.unshift(found=locale(want))}cfg.language=(found||enabled[0]).id}
const FIELD_TYPES={text:'Text',search:'Search',email:'Email',tel:'Phone',url:'URL',textarea:'Textarea',contenteditable:'Editable text'};
const TEXT_INPUT_TYPES=new Set(['text','search','email','tel','url']);
const DEFAULT={selector:'input:not([type]),input[type="text"],input[type="search"],input[type="email"],input[type="tel"],input[type="url"],textarea,[contenteditable="true"]',types:null,exclude:null,language:null,languages:null,position:'right',showLanguagePicker:true,observe:true,includePasswords:false,ignore:'[data-sayfill-ignore], [readonly], [disabled], [aria-disabled="true"]',fillMode:'field',pauseMs:2000,keywords:{},engine:'browser',tinyasrBase:null,tinyasrModelBase:null,tinyasrCache:true,onStart:null,onStop:null,onResult:null,onError:null};
// Spoken field names for labels mode. Each list is: email;phone;name;city;subject;message;address.
const PATTERNS=[/e-?mail/i,/phone|mobile|\btel\b/i,/(?<!user)name/i,/city|village|town/i,/subject/i,/message|\bmsg\b|comment/i,/address/i];
const WORDS={en:'email,e-mail;phone,mobile;name;city,village,town;subject;message;address',es:'correo;teléfono;nombre;ciudad,pueblo;asunto;mensaje;dirección',fr:'e-mail,courriel;téléphone;nom;ville;sujet,objet;message;adresse',de:'e-mail;telefon,handy;name;stadt;betreff;nachricht;adresse',pt:'e-mail;telefone,celular;nome;cidade;assunto;mensagem;endereço',ru:'почта;телефон;имя;город;тема;сообщение;адрес',ar:'البريد,الإيميل;الهاتف;الاسم,اسمي;المدينة;الموضوع;الرسالة;العنوان',zh:'邮箱,邮件;电话,手机;姓名,名字;城市;主题;留言,消息;地址',ja:'メール;電話;名前;都市,市;件名;メッセージ;住所',
hi:'ईमेल;फोन,फ़ोन,मोबाइल;नाम;शहर,गांव,गाँव;विषय;संदेश,मैसेज;पता',te:'ఈమెయిల్,ఇమెయిల్;ఫోన్,మొబైల్;పేరు;ఊరు,నగరం,గ్రామం,సిటీ;విషయం,సబ్జెక్ట్;సందేశం,మెసేజ్;చిరునామా,పత్తా',kn:'ಇಮೇಲ್;ಫೋನ್,ಮೊಬೈಲ್;ಹೆಸರು;ಊರು,ನಗರ,ಗ್ರಾಮ;ವಿಷಯ;ಸಂದೇಶ;ವಿಳಾಸ',ta:'மின்னஞ்சல்;போன்;பெயர்;ஊர்,நகரம்,கிராமம்;தலைப்பு;செய்தி;முகவரி',mr:'ईमेल;फोन,मोबाइल;नाव;शहर,गाव;विषय;संदेश;पत्ता',bn:'ইমেইল;ফোন;নাম;শহর,গ্রাম;বিষয়;বার্তা;ঠিকানা'};
// Scripts written without spaces (or with attached particles) cannot use word boundaries.
const UNSPACED=/[\p{Script=Han}\p{Script=Hiragana}\p{Script=Katakana}\p{Script=Thai}]/u;
// TinyASR offline engine (optional). Worker glue adapted from TinyASR's web demo (Apache-2.0).
const TINY_COMMIT='c2e03f26442ab2e4b9e14c3919a85eede2f86d84';
const TINY_BASE='https://raw.githubusercontent.com/dkaraush/tinyasr/'+TINY_COMMIT+'/';
const TINY_CACHE='sayfill-tinyasr-v1';
const TINY_MODELS=[['en-ru-uk.tzf','en,ru,uk'],['en-es-it-pt.tzf','es,it,pt'],['uz.tzf','uz-Latn,uz-Latin-Russian,uz-Cyrl'],['fa.tzf','fa'],['en-km.tzf','km'],['ar.tzf','ar'],['id-ms.tzf','id,ms'],['fr-de.tzf','fr,de'],['zh.tzf','zh-Hans,zh-Hant'],['tr-az.tzf','tr,az'],['hi-mr-ur.tzf','hi,hi-Deva,mr,mr-Deva,ur'],['pl-cs-sk.tzf','pl,cs,sk'],['bg-sr-hr-bs-sl-mk.tzf','bg,sr,sr_latn,hr,bs,sl,mk'],['ko.tzf','ko'],['vi.tzf','vi'],['nl-sv-no-da-is-af.tzf','nl,sv,no-Bokmål,no-Nynorsk,da,is,af'],['ja.tzf','ja,ja-Hira,ja-Kana'],['he.tzf','he'],['kk-ky.tzf','kk,ky'],['th-lo.tzf','th,lo'],['my.tzf','my'],['gu-bn-pa-si-or-as.tzf','gu,bn,pa,si,or,as'],['ta-te-kn-ml.tzf','ta,te,kn,ml'],['hu-fi-et.tzf','hu,fi,et'],['ro-sq.tzf','ro,sq'],['el.tzf','el'],['ka-hy.tzf','ka,hy'],['yue.tzf','yue'],['lt-lv.tzf','lt,lv'],['ku.tzf','ku-Kurmanji,ku-Sorani'],['tt-ba.tzf','tt,ba'],['mn.tzf','mn'],['tg.tzf','tg'],['tk.tzf','tk'],['am.tzf','am'],['be.tzf','be']];
const TINY_LANGS={};for(const [file,langs] of TINY_MODELS)for(const lang of langs.split(',')){const b=lang.toLowerCase().split('-')[0];if(!TINY_LANGS[b])TINY_LANGS[b]=[file,lang]}
const TINY_SPECIAL={'zh-tw':['zh.tzf','zh-Hant'],'zh-hant':['zh.tzf','zh-Hant'],'zh-hans':['zh.tzf','zh-Hans'],'nb':['nl-sv-no-da-is-af.tzf','no-Bokmål'],'nn':['nl-sv-no-da-is-af.tzf','no-Nynorsk'],'no':['nl-sv-no-da-is-af.tzf','no-Bokmål'],'sr-latn':['bg-sr-hr-bs-sl-mk.tzf','sr_latn'],'ckb':['ku.tzf','ku-Sorani'],'kmr':['ku.tzf','ku-Kurmanji'],'ku':['ku.tzf','ku-Kurmanji'],'uz':['uz.tzf','uz-Latn']};
function tinyTarget(locale){const code=String(locale||'en').toLowerCase();return TINY_SPECIAL[code]||TINY_SPECIAL[code.split('-')[0]]||TINY_LANGS[code.split('-')[0]]||null}
function tinyAvailable(){return !!(root.WebAssembly&&root.DecompressionStream&&root.Worker&&root.AudioContext&&root.AudioWorkletNode&&root.navigator?.mediaDevices?.getUserMedia)}
function tinyBase(){return (cfg.tinyasrBase||TINY_BASE).replace(/\/?$/,'/')}
function tinyModelBase(){return (cfg.tinyasrModelBase||tinyBase()).replace(/\/?$/,'/')}
let tiny=null,tinySeq=0,tinyStarting=false,beginSeq=0;
const TINY_WORKER=`let x=null,MEM,vad=null,para=null;const models={};let S=0,M=0,SID=0;const BEAM=1;
const mem=()=>new Uint8Array(MEM.buffer);
function str(p){if(!p)return null;const m=mem();let e=p;while(m[e])e++;return new TextDecoder().decode(m.slice(p,e))}
function put(b){const p=x.tinyasr_alloc(b.length);mem().set(b,p);return [p,b.length]}
function free([p,n]){x.tinyasr_dealloc(p,n)}
function cstr(s){return put(new TextEncoder().encode(s+"\\0"))}
function withPcm(a,f){const p=x.tinyasr_alloc(a.length*4);new Float32Array(MEM.buffer,p,a.length).set(a);try{return f(p)}finally{x.tinyasr_dealloc(p,a.length*4)}}
function load(file,buf){if(models[file])return;const a=put(new Uint8Array(buf)),v=put(vad),err=x.tinyasr_alloc(256);const m=x.tinyasr_load(a[0],a[1],v[0],v[1],err,256);free(a);free(v);const e=str(err);x.tinyasr_dealloc(err,256);if(!m)throw new Error(e||"could not load "+file);if(para){const pb=put(para),pe=x.tinyasr_alloc(256);x.tinyasr_set_para(m,pb[0],pb[1],pe,256);free(pb);x.tinyasr_dealloc(pe,256)}models[file]=m}
function create(make,lang){const l=cstr(lang||""),err=x.tinyasr_alloc(512);mem()[err]=0;const p=make(l[0],err,512),e=str(err);free(l);x.tinyasr_dealloc(err,512);if(!p)throw new Error(e||"could not start recognition");return p}
function stop(){if(!S)return;postMessage({type:"events",id:SID,ev:JSON.parse(str(x.tinyasr_session_finish(S)))});x.tinyasr_session_free(S);S=0}
onmessage=async ev=>{const m=ev.data;try{
 if(m.type==="init"){vad=new Uint8Array(m.vad);para=m.para?new Uint8Array(m.para):null;const now=()=>performance.now()/1000;const ex=new WebAssembly.Instance(new WebAssembly.Module(m.wasm),{env:{now}}).exports;x=ex;MEM=ex.memory;postMessage({type:"ready"})}
 else if(m.type==="model"){load(m.file,m.buf);postMessage({type:"loaded",file:m.file})}
 else if(m.type==="start"){stop();SID=m.id;M=models[m.file];if(!M)throw new Error("model not loaded");S=create((l,err,n)=>x.tinyasr_session_new(M,l,x.tinyasr_clock(),BEAM,0,err,n),m.lang)}
 else if(m.type==="audio"){if(S&&m.id===SID)postMessage({type:"events",id:SID,ev:JSON.parse(str(withPcm(m.x,p=>x.tinyasr_session_push(S,p,m.x.length))))})}
 else if(m.type==="stop"){if(S&&(!m.id||m.id===SID))stop();postMessage({type:"stopped",id:m.id||SID})}
}catch(err){postMessage({type:"error",id:SID,text:String(err&&err.message||err)})}};`;
async function tinyFetch(url,onProgress){
 let cache=null;
 if(cfg.tinyasrCache!==false&&root.caches){try{cache=await root.caches.open(TINY_CACHE);const hit=await cache.match(url);if(hit)return await hit.arrayBuffer()}catch(e){}}
 const res=await fetch(url);if(!res.ok)throw new Error('Could not download offline assets ('+res.status+')');
 const total=+(res.headers.get('content-length')||0);let buf;
 if(res.body&&onProgress&&total){const reader=res.body.getReader(),chunks=[];let got=0;for(;;){const {done,value}=await reader.read();if(done)break;chunks.push(value);got+=value.length;onProgress(got,total)}const out=new Uint8Array(got);let off=0;for(const c of chunks){out.set(c,off);off+=c.length}buf=out.buffer}
 else buf=await res.arrayBuffer();
 if(cache&&cfg.tinyasrCache!==false){try{await cache.put(url,new Response(buf.slice(0),{headers:{'Content-Type':'application/octet-stream'}}))}catch(e){}}
 return buf;
}
async function tinyGunzip(buf){const b=new Uint8Array(buf);if(b[0]!==0x1f||b[1]!==0x8b)return buf;return new Response(new Blob([buf]).stream().pipeThrough(new DecompressionStream('gzip'))).arrayBuffer()}
async function tinyWasm(){const base=tinyBase();let last;for(const [path,relaxed] of [['web/tinyasr-relaxed.wasm',true],['web/tinyasr.wasm',false]]){try{const buf=await tinyFetch(base+path);if(relaxed&&!WebAssembly.validate(buf))continue;return buf}catch(e){last=e}}throw last||new Error('Could not load TinyASR WebAssembly runtime')}
function tinyWait(state,type){return new Promise((resolve,reject)=>{state.waiters.set(type,{resolve,reject})})}
function onTinyMessage(state,m){
 if(m.type==='events'){const s=state.sessions.get(m.id);if(s&&!s.ignore)applyTinyEvents(s,m.ev);return}
 if(m.type==='stopped'){const s=state.sessions.get(m.id);if(s){if(s.capture)closeCapture(s.capture);state.sessions.delete(m.id)}return}
 if(m.type==='error'){const err=new Error(m.text||'Offline speech error');for(const w of state.waiters.values())w.reject(err);state.waiters.clear();const s=m.id&&state.sessions.get(m.id);if(s){if(s.capture)closeCapture(s.capture);state.sessions.delete(m.id);cfg.onError?.(m.text,s.el)}message(err.message,'error');return}
 const w=state.waiters.get(m.type);if(w){state.waiters.delete(m.type);w.resolve(m)}
}
function ensureTiny(){
 if(tiny?.ready)return tiny.ready;
 if(!tinyAvailable())return Promise.reject(new Error('Offline engine unavailable in this browser'));
 const state={waiters:new Map(),sessions:new Map(),loaded:new Set(),pending:new Map(),session:null,url:null,worker:null};
 state.url=URL.createObjectURL(new Blob([TINY_WORKER],{type:'text/javascript'}));
 const w=new Worker(state.url);state.worker=w;tiny=state;
 w.onmessage=ev=>onTinyMessage(state,ev.data);
 w.onerror=e=>{const err=new Error(e.message||'Offline engine failed');for(const x of state.waiters.values())x.reject(err);state.waiters.clear();if(tiny===state){try{w.terminate()}catch(_){}if(state.url)URL.revokeObjectURL(state.url);tiny=null}};
 state.ready=(async()=>{
  const wasm=await tinyWasm();
  const vad=await tinyGunzip(await tinyFetch(tinyBase()+'models/silero_vad.onnx.gz'));
  let para=null;try{para=await tinyGunzip(await tinyFetch(tinyBase()+'models/tinypar.tpar.gz'))}catch(e){}
  const ready=tinyWait(state,'ready');
  w.postMessage({type:'init',wasm,vad,para},[wasm,vad].concat(para?[para]:[]));
  await ready;
 })();
 state.ready.catch(()=>{if(tiny===state){try{w.terminate()}catch(_){}if(state.url)URL.revokeObjectURL(state.url);tiny=null}});
 return state.ready;
}
async function tinyModel(file,onProgress){
 const state=tiny;
 if(state.loaded.has(file))return;
 if(state.pending.has(file))return state.pending.get(file);
 const p=(async()=>{
  const gz=await tinyFetch(tinyModelBase()+'models/'+file+'.gz',onProgress);
  const buf=await tinyGunzip(gz);
  const loaded=tinyWait(state,'loaded');
  state.worker.postMessage({type:'model',file,buf},[buf]);
  await loaded;state.loaded.add(file);
 })();
 state.pending.set(file,p);
 try{await p}finally{state.pending.delete(file)}
}
function closeCapture(cap){try{cap.node.port.onmessage=null;cap.stream.getTracks().forEach(t=>t.stop());cap.ctx.close()}catch(e){}}
async function openTinyMic(s){
 const stream=await root.navigator.mediaDevices.getUserMedia({audio:{echoCancellation:false,noiseSuppression:false,autoGainControl:false}});
 const ctx=new (root.AudioContext||root.webkitAudioContext)();
 let cap=null;
 try{
  const proc=`class P extends AudioWorkletProcessor{constructor(){super();this.r=sampleRate/16000;this.t=0;this.p=0;this.q=0;this.o=[]}process(i){const c=i[0][0];if(!c)return true;const r=this.r,n=c.length,x=new Float32Array(n);for(let j=0;j<n;j++){const a=j>0?c[j-1]:this.p,b=c[j],d=j+1<n?c[j+1]:c[j];x[j]=r>=2?(a+b+d)/3:b}let t=this.t;while(t<n-1){const k=Math.floor(t),f=t-k,a=k<0?this.q:x[k];this.o.push(a+(x[k+1]-a)*f);t+=r}this.t=t-n;this.p=c[n-1];this.q=x[n-1];if(this.o.length>=640){const o=Float32Array.from(this.o);this.o=[];this.port.postMessage(o,[o.buffer])}return true}}registerProcessor("sayfill-tiny",P)`;
  const mod=URL.createObjectURL(new Blob([proc],{type:'text/javascript'}));
  try{await ctx.audioWorklet.addModule(mod)}finally{URL.revokeObjectURL(mod)}
  const src=ctx.createMediaStreamSource(stream),node=new AudioWorkletNode(ctx,'sayfill-tiny');
  cap={stream,ctx,src,node,session:s};
  node.port.onmessage=ev=>{if(!s.started){s.pending.push(ev.data);return}if(tiny?.sessions.get(s.id)===s&&!s.ignore){try{tiny.worker.postMessage({type:'audio',id:s.id,x:ev.data},[ev.data.buffer])}catch(e){}}};
  src.connect(node);
  if(ctx.state==='suspended')await ctx.resume();
  return cap;
 }catch(err){try{stream.getTracks().forEach(t=>t.stop());ctx.close()}catch(e){}throw err}
}
function tinyWords(ws){let out='';for(let i=0;i<ws.length;i++){const w=ws[i];if(w.text==='\n'||w.text==='\n\n'){out+=' ';continue}if(i&&!w.join&&out&&!/\s$/.test(out))out+=' ';out+=w.text}return out.trim()}
function applyTinyEvents(s,evs){
 for(const e of evs){if(e.type==='commit')s.words.push(...e.words);else if(e.type==='replace')s.words.splice(0,s.words.length,...e.words);else if(e.type==='partial'){s.open=e.open||[];s.tail=e.tail||[]}}
 const speech=tinyWords([...s.words,...s.open,...s.tail]);
 if(speech===s.last)return;s.last=speech;
 if(s.fields)fill(s.fields,s.el,speech,s.own);
 else{write(s.el,join(s.own,speech));if(speech)cfg.onResult?.(speech,s.el)}
 if(cfg.fillMode==='guided'&&speech&&tiny?.session===s){clearTimeout(timer);timer=setTimeout(advance,cfg.pauseMs)}
}
function tinyEnd(s,abort){
 if(!tiny||!s)return;
 if(tiny.session===s)tiny.session=null;
 if(s.capture){closeCapture(s.capture);s.capture=null}
 if(abort){s.ignore=true;tiny.sessions.delete(s.id)}
 try{tiny.worker.postMessage({type:'stop',id:s.id})}catch(e){}
}
async function beginTiny(el){
 if(!tinyAvailable()){message('Offline speech is not supported in this browser','error');cfg.onError?.('unsupported',el);return}
 if(active!==el||recognition||tiny?.session||tinyStarting)stop(true);
 const seq=++beginSeq;tinyStarting=true;message('Loading offline engine…','info');
 if(button){button.textContent='…';button.setAttribute('aria-label','Cancel offline dictation')}
 active=el;
 const sel=selection(el),value=read(el),own={before:value.slice(0,sel.start),after:value.slice(sel.end)};
 const fields=cfg.fillMode==='labels'?collect(el):null;
 const loc=picker?.value||cfg.language,target=tinyTarget(loc);
 if(!target){tinyStarting=false;if(button){button.textContent='🎙';button.setAttribute('aria-label','Start voice dictation')}message('No offline model for this language','error');cfg.onError?.('language-not-supported',el);return}
 const [file,lang]=target;
 try{
  await ensureTiny();
  if(seq!==beginSeq)return;
  if(!tiny.loaded.has(file)){
   message('Preparing offline model…','info');
   await tinyModel(file,(got,total)=>{if(seq!==beginSeq)return;const name=picker?.selectedOptions?.[0]?.textContent||loc;message(total?'Downloading '+name+' model… '+(got/1e6).toFixed(1)+' / '+(total/1e6).toFixed(1)+' MB':'Downloading '+name+' model… '+(got/1e6).toFixed(1)+' MB','info')});
   if(seq!==beginSeq)return;
  }
  const id=++tinySeq,s={id,el,own,fields,file,lang,words:[],open:[],tail:[],last:null,ignore:false,capture:null,started:false,pending:[]};
  tiny.sessions.set(id,s);
  let cap;try{cap=await openTinyMic(s)}catch(err){tiny.sessions.delete(id);throw err}
  if(seq!==beginSeq){closeCapture(cap);tiny.sessions.delete(id);try{tiny.worker.postMessage({type:'stop',id})}catch(e){}return}
  s.capture=cap;tiny.session=s;tiny.worker.postMessage({type:'start',id,file,lang});s.started=true;
  for(const chunk of s.pending){try{tiny.worker.postMessage({type:'audio',id,x:chunk},[chunk.buffer])}catch(e){}}s.pending=[];
  tinyStarting=false;listening=true;
  if(button){button.textContent='■';button.setAttribute('aria-label','Stop voice dictation');button.classList.add('recording')}
  message('Listening…');cfg.onStart?.(el);
 }catch(err){if(seq===beginSeq){tinyStarting=false;if(button){button.textContent='🎙';button.setAttribute('aria-label','Start voice dictation');button.classList.remove('recording')}message(err?.message||'Offline speech failed','error');cfg.onError?.(err?.message||'offline',el)}}
}
let enabled=[],cfg={...DEFAULT},recognition=null,active=null,observer=null,host=null,shadow=null,button=null,picker=null,status=null,base='',finals={},listening=false,timer=null;const Recognition=root.SpeechRecognition||root.webkitSpeechRecognition;const attached=new Map();
function currentEngine(){if(cfg.engine==='tinyasr')return'tinyasr';if(cfg.engine==='auto')return Recognition?'browser':'tinyasr';return'browser'}
function inputKind(el){const t=(el.getAttribute?.('type')||el.type||'text').toLowerCase();return t===''?'text':t}
function fieldKind(el){if(el.isContentEditable)return'contenteditable';if(el.tagName==='TEXTAREA'||(!el.tagName&&el.type==='textarea'))return'textarea';if(el.tagName==='INPUT'||(!el.tagName&&el.matches?.('input')))return inputKind(el);return''}
function normalizeTypes(v){if(v==null||v==='')return null;const a=(Array.isArray(v)?v:String(v).split(',')).map(x=>String(x).trim().toLowerCase()).filter(Boolean);if(!a.length||a.includes('all')||a.includes('*'))return null;return[...new Set(a)]}
function isExcluded(el){if(!cfg.exclude)return false;try{return!!el.closest(cfg.exclude)}catch(e){return false}}
function editable(el){if(!(el instanceof Element)||el.matches(cfg.ignore)||el.closest('[data-sayfill-ignore]')||isExcluded(el))return false;if(el.matches('input')){if(!TEXT_INPUT_TYPES.has(inputKind(el)))return false}return !el.isContentEditable||el.getAttribute('contenteditable')==='true'}
function typesAllowed(el){return!cfg.types||cfg.types.includes(fieldKind(el))}
function selection(el){if(el.isContentEditable)return {start:el.textContent.length,end:el.textContent.length};return {start:typeof el.selectionStart==='number'?el.selectionStart:el.value.length,end:typeof el.selectionEnd==='number'?el.selectionEnd:el.value.length}}
function read(el){return el.isContentEditable?el.textContent:el.value}function write(el,text){if(el.isContentEditable){el.textContent=text}else{const proto=el instanceof HTMLTextAreaElement?HTMLTextAreaElement.prototype:HTMLInputElement.prototype;const setter=Object.getOwnPropertyDescriptor(proto,'value')?.set;if(setter)setter.call(el,text);else el.value=text}el.dispatchEvent(new Event('input',{bubbles:true}));}
function join(own,speech){const spacer=own.before&&!/\s$/.test(own.before)?' ':'';const suffix=own.after&&!/^\s/.test(own.after)?' ':'';return own.before+spacer+speech+suffix+own.after}
function peers(el){return [...(el.closest('form')||document).querySelectorAll(cfg.selector)].filter(n=>{if(!eligible(n))return false;const rect=n.getBoundingClientRect();return rect.width>0&&rect.height>0})}
function collect(el){const taken=new Set(),spoken=[...new Set([(picker?.value||cfg.language).split('-')[0],'en'])];const concepts=PATTERNS.map((_,i)=>spoken.flatMap(l=>WORDS[l]?.split(';')[i].split(',')||[]));return peers(el).map(n=>{const label=(n.labels?.[0]?.textContent||'').replace(/\(.*?\)|[*:]/g,'').trim();const keys=[label,n.getAttribute('aria-label'),...(n.getAttribute('data-sayfill-keywords')||'').split(',')];for(const [selector,words]of Object.entries(cfg.keywords))if(n.matches(selector))keys.push(...[].concat(words));
const hint=[n.getAttribute('name'),n.id,label,n.getAttribute('aria-label'),n.getAttribute('autocomplete'),n.type].join(' ');const concept=concepts.findIndex((words,i)=>PATTERNS[i].test(hint)||words.some(w=>label.toLowerCase().includes(w)));if(concept>=0&&!taken.has(concept)){taken.add(concept);keys.push(...concepts[concept])}
const was=read(n);return {el:n,keys:keys.map(k=>(k||'').trim()).filter(Boolean),was,now:was}})}
function clean(text){return text.replace(/^(?:[\s,.:;，。、：-]|is(?=\s|$)|是|は)+/i,'').replace(/(?:[\s,.:;，。、：-]|(?<![\p{L}\p{M}])(?:and|my|y|mi|et|mon|und|mein|meine|meu|minha|и|मेरा|मेरी|నా|మా))+$/iu,'')}
// Splits one sentence at spoken field names. Each field is matched once, so later repeats stay as text.
function split(text,fields){const hits=[];for(const f of fields)for(const key of f.keys){const word=key.replace(/[.*+?^${}()|[\]\\]/g,'\\$&');const re=new RegExp(UNSPACED.test(key)?word:'(?<![\\p{L}\\p{M}\\p{N}])'+word+'(?![\\p{L}\\p{M}\\p{N}])','giu');let m;while((m=re.exec(text)))hits.push({el:f.el,start:m.index,end:re.lastIndex})}
hits.sort((a,b)=>a.start-b.start||b.end-a.end);const used=new Set(),marks=[];let last=0;for(const hit of hits){if(hit.start<last||used.has(hit.el))continue;used.add(hit.el);marks.push(hit);last=hit.end}
return {lead:clean(text.slice(0,marks[0]?.start)),values:new Map(marks.map((m,i)=>[m.el,clean(text.slice(m.end,marks[i+1]?.start))]))}}
function format(el,text){if(el.type==='email'){const email=text.replace(/\s+at\s+/i,'@').replace(/\s+dot\s+/gi,'.');return email.includes('@')?email.replace(/\s/g,''):text}return el.type==='tel'&&/^[\d\s+()-]+$/.test(text)?text.replace(/\s/g,''):text}
function fill(fields,current,speech,own){const {lead,values}=split(speech,fields);for(const f of fields){let next=f.was;if(values.has(f.el)){if(values.get(f.el))next=format(f.el,values.get(f.el))}else if(f.el===current&&lead)next=join(own,lead);if(next!==f.now){f.now=next;write(f.el,next);cfg.onResult?.(next,f.el)}}}
function discard(){stop(true)}
function advance(){const from=active,list=peers(from),next=list.slice(list.indexOf(from)+1).find(n=>!read(n).trim());const s=tiny?.session;if(s)tinyEnd(s,false);stop();if(!next){message('Form complete');return}next.focus();active=next;reposition();begin(next)}
function message(text,kind){if(status){status.textContent=text;status.className=kind==='error'?'note':kind==='info'?'tip':'sr'}}
function stop(abort){beginSeq++;tinyStarting=false;clearTimeout(timer);timer=null;if(recognition){const r=recognition;recognition=null;if(abort){r.onstart=r.onresult=r.onerror=r.onend=null}try{abort?r.abort():r.stop()}catch(e){}}if(tiny&&tiny.session)tinyEnd(tiny.session,!!abort);if(listening){listening=false;cfg.onStop?.(active)}if(button){button.textContent='🎙';button.setAttribute('aria-label','Start voice dictation');button.classList.remove('recording')}if(status?.className!=='note')message('Ready')}
function begin(el){if(currentEngine()==='tinyasr')return beginTiny(el);beginSeq++;tinyStarting=false;beginBrowser(el)}
function beginBrowser(el){if(!Recognition){message('Speech not supported in this browser','error');cfg.onError?.('unsupported',el);return}if(active!==el||!listening)stop();message('Starting…');active=el;const sel=selection(el),value=read(el);base={before:value.slice(0,sel.start),after:value.slice(sel.end)};finals={};
// Each session keeps its own insertion point, so late results cannot use another field's text.
const own=base,heard=finals,fields=cfg.fillMode==='labels'?collect(el):null;const r=new Recognition();recognition=r;r.lang=picker?.value||cfg.language;r.interimResults=true;r.continuous=true;r.onstart=()=>{listening=true;button.textContent='■';button.setAttribute('aria-label','Stop voice dictation');button.classList.add('recording');message('Listening…');cfg.onStart?.(el)};r.onresult=e=>{let interim='';for(let i=e.resultIndex;i<e.results.length;i++){const t=e.results[i][0].transcript;if(e.results[i].isFinal)heard[i]=t;else interim+=t}const phrase=Object.keys(heard).sort((a,b)=>a-b).map(i=>heard[i]).join(' ').trim();const speech=[phrase,interim].filter(Boolean).join(' ');if(fields)fill(fields,el,speech,own);else{write(el,join(own,speech));cfg.onResult?.(speech,el)}if(cfg.fillMode==='guided'&&speech&&recognition===r){clearTimeout(timer);timer=setTimeout(advance,cfg.pauseMs)}};r.onerror=e=>{message(e.error==='language-not-supported'?'This browser does not support this language':'Speech error: '+e.error,'error');cfg.onError?.(e.error,el)};r.onend=()=>{if(recognition===r){if(timer)advance();else stop()}};try{r.start()}catch(e){message(e.message,'error');cfg.onError?.(e.message,el);stop()}}
function reposition(){if(!host||!active||!document.contains(active)){if(host)host.style.display='none';return}const rect=active.getBoundingClientRect();if(rect.width===0||rect.height===0){host.style.display='none';return}host.style.display='block';const top=Math.max(5,Math.min(root.innerHeight-52,rect.top+Math.min(rect.height,45)/2-17));const left=Math.max(5,Math.min(root.innerWidth-125,rect.right-118));host.style.top=top+'px';host.style.left=left+'px'}
function eligible(el){return editable(el)&&el.matches(cfg.selector)&&typesAllowed(el)}
// Moves a running dictation to the newly focused field; unfinished speech is not carried over.
function activate(el){if(!eligible(el))return;const move=(recognition||tiny?.session||tinyStarting)&&el!==active;if(move)discard();active=el;reposition();if(move)begin(el)}
function scan(){document.querySelectorAll(cfg.selector).forEach(el=>{if(!eligible(el)||attached.has(el))return;const focus=()=>activate(el),click=()=>activate(el);attached.set(el,{focus,click});el.addEventListener('focus',focus);el.addEventListener('click',click)})}
function create(){host=document.createElement('div');host.id='sayfill-widget';host.style.cssText='position:fixed;z-index:2147483646;display:none;';shadow=host.attachShadow({mode:'open'});const style=document.createElement('style');style.textContent=':host{all:initial}.wrap{display:flex;align-items:center;gap:3px;padding:3px;border:1px solid #c8dfd3;border-radius:11px;background:#fff;box-shadow:0 4px 16px #102c2026;font:12px system-ui,sans-serif}.mic{border:0;background:#0d715b;color:#fff;width:32px;height:32px;border-radius:8px;cursor:pointer;font-size:15px}.mic.recording{background:#bd3434}.lang{max-width:80px;border:0;background:white;color:#163e35;font:12px system-ui,sans-serif;cursor:pointer}.note{max-width:150px;padding:0 4px;color:#bd3434}.tip{max-width:190px;padding:0 4px;color:#295747}.sr{position:absolute;clip:rect(0,0,0,0);width:1px;height:1px;overflow:hidden}';const wrap=document.createElement('div');wrap.className='wrap';button=document.createElement('button');button.className='mic';button.type='button';button.textContent='🎙';button.setAttribute('aria-label','Start voice dictation');button.addEventListener('pointerdown',e=>e.preventDefault());button.addEventListener('click',()=>{if(listening||tinyStarting)stop();else if(active)begin(active)});wrap.append(button);picker=document.createElement('select');picker.className='lang';picker.setAttribute('aria-label','Dictation language');for(const {id,base,name}of enabled){const o=document.createElement('option');o.value=id;o.textContent=enabled.filter(l=>l.base===base).length>1?name+' ('+id+')':name;picker.append(o)}picker.value=cfg.language;picker.hidden=!cfg.showLanguagePicker;picker.addEventListener('change',()=>{cfg.language=picker.value;if(listening||tinyStarting)stop()});wrap.append(picker);status=document.createElement('span');status.className='sr';status.setAttribute('role','status');status.setAttribute('aria-live','polite');status.textContent='Ready';wrap.append(status);shadow.append(style,wrap);document.body.append(host)}
function init(options={}){destroy();cfg={...DEFAULT,...options};cfg.types=normalizeTypes(cfg.types);choose();if(!document.body){document.addEventListener('DOMContentLoaded',()=>init(options),{once:true});return api}create();scan();document.addEventListener('scroll',reposition,true);root.addEventListener('resize',reposition);document.addEventListener('focusin',focusHandler);const focused=document.activeElement;if(focused instanceof Element&&eligible(focused))activate(focused);if(cfg.observe){observer=new MutationObserver(()=>{scan();reposition()});observer.observe(document.body,{subtree:true,childList:true})}const eng=currentEngine();message(eng==='tinyasr'?(tinyAvailable()?'Ready':'Offline engine unavailable'):Recognition?'Ready':'Browser speech unavailable',eng==='tinyasr'&&!tinyAvailable()?'error':undefined);return api}
function focusHandler(e){if(e.target instanceof Element&&eligible(e.target))activate(e.target);else if(!host?.contains(e.target)&&!shadow?.contains(e.target)){const busy=recognition||tiny?.session||tinyStarting;if(busy&&e.target.matches?.('input,textarea,select,[contenteditable]'))stop();if(!busy&&host)host.style.display='none'}}
function destroy(){stop(true);observer?.disconnect();observer=null;document.removeEventListener('scroll',reposition,true);root.removeEventListener('resize',reposition);document.removeEventListener('focusin',focusHandler);for(const [el,handlers] of attached){el.removeEventListener('focus',handlers.focus);el.removeEventListener('click',handlers.click)}attached.clear();if(tiny){for(const s of tiny.sessions.values()){if(s.capture)closeCapture(s.capture);try{tiny.worker.postMessage({type:'stop',id:s.id})}catch(e){}}try{tiny.worker.terminate()}catch(e){}if(tiny.url)URL.revokeObjectURL(tiny.url);tiny=null}tinySeq=0;host?.remove();host=null;shadow=null;button=null;picker=null;status=null;active=null}
const api={init,destroy,stop,scan,version:'0.4.0',get fieldTypes(){return Object.entries(FIELD_TYPES).map(([id,name])=>[id,name])},get supported(){return!!Recognition},get tinyasrSupported(){return tinyAvailable()},get engine(){return currentEngine()},get tinyasrLanguages(){return Object.keys(LOCALES).filter(c=>tinyTarget(c))},get language(){return picker?.value||cfg.language},get languages(){return enabled.map(l=>[l.id,l.name])},get allLanguages(){return Object.values(LOCALES).map(l=>[...l])}};root.Sayfill=api;
if(!root.__sayfillNoAuto&&document.currentScript?.dataset?.sayfillAuto!=='false'){const data=document.currentScript?.dataset||{};const options={language:data.sayfillLang||null,languages:data.sayfillLanguages||null,fillMode:data.sayfillMode||'field',engine:data.sayfillEngine||'browser',tinyasrBase:data.sayfillTinyasrBase||null,tinyasrModelBase:data.sayfillTinyasrModelBase||null,tinyasrCache:data.sayfillTinyasrCache!=='false',showLanguagePicker:data.sayfillPicker!=='false',pauseMs:data.sayfillPauseMs&&+data.sayfillPauseMs>0?+data.sayfillPauseMs:2000,observe:data.sayfillObserve!=='false'};if(data.sayfillSelector)options.selector=data.sayfillSelector;if(data.sayfillTypes)options.types=data.sayfillTypes;if(data.sayfillExclude)options.exclude=data.sayfillExclude;if(document.readyState==='loading')document.addEventListener('DOMContentLoaded',()=>init(options),{once:true});else init(options)}
})(window);
