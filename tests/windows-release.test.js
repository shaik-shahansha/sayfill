const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const root=path.join(__dirname,'..');
const read=f=>fs.readFileSync(path.join(root,f),'utf8');
const pngSize=file=>{const b=fs.readFileSync(path.join(root,file));assert.equal(b.toString('hex',0,8),'89504e470d0a1a0a',file+' must be PNG');return [b.readUInt32BE(16),b.readUInt32BE(20)]};
const ZIP_URL='https://github.com/shaik-shahansha/sayfill/releases/download/windows-v1.0.0/Sayfill-Windows-1.0.0.zip';
const ZIP_SHA='d4561694a30d8a472b3c1e255ec66585cba81a42bbcc8ddcd8eb9d3cd5815636';

test('windows landing page has SEO metadata, structured data and working assets',()=>{
  const html=read('windows.html');
  assert.ok(html.includes('<link rel="canonical" href="https://sayfill.com/windows.html">'));
  assert.ok(html.includes('<meta property="og:url" content="https://sayfill.com/windows.html">'));
  assert.ok(html.includes('<meta property="og:image" content="https://sayfill.com/assets/og-windows.jpg?v=1">'));
  assert.ok(html.includes('<meta property="og:image:width" content="1200">')&&html.includes('<meta property="og:image:height" content="630">'));
  assert.ok(!/name="robots"[^>]*noindex/i.test(html));
  const title=html.match(/<title>([^<]+)<\/title>/)[1],desc=html.match(/<meta name="description" content="([^"]+)"/)[1];
  assert.ok(title.length<=65,'title is '+title.length+' chars');
  assert.ok(desc.length>=80&&desc.length<=160,'meta description is '+desc.length+' chars');
  const blocks=[...html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)];
  assert.equal(blocks.length,1);
  const graph=JSON.parse(blocks[0][1])['@graph'];
  const app=graph.find(x=>x['@type']==='SoftwareApplication');
  assert.ok(app.operatingSystem.includes('Windows 10')&&app.operatingSystem.includes('Windows 11'));
  assert.equal(app.offers.price,'0');
  assert.equal(app.softwareVersion,'1.0.0');
  assert.equal(app.downloadUrl,ZIP_URL);
  assert.equal(app.installUrl,'https://github.com/shaik-shahansha/sayfill/releases/tag/windows-v1.0.0');
  const faq=graph.find(x=>x['@type']==='FAQPage');
  assert.ok(faq.mainEntity.length>=8);
  for(const [,src] of html.matchAll(/<img[^>]+src="([^"]+)"/g)){
    const file=src.split('?')[0];
    assert.ok(fs.existsSync(path.join(root,file)),'missing image '+file);
  }
  for(const s of [ZIP_URL,ZIP_SHA,'Sayfill-Windows-1.0.0.zip','Sayfill.exe','sayfill_core.dll','models.json','Install in 4 steps','Ctrl+Alt+Space','Ctrl+Alt+D','Ctrl+Shift+Space','Ctrl+Alt+R','Auto-stop after a long pause','2, 3 or 5 seconds','75+ languages','37 shared packs','76 locales','Microsoft Store','no installer','no admin rights','no registry changes','%LOCALAPPDATA%\\Sayfill','SendInput','clipboard','SmartScreen','floating microphone','Dictation behaviour','Windows 10/11 64-bit','Extract All']){
    assert.ok(html.includes(s),'Windows page missing '+s);
  }
  const clouds=[...html.matchAll(/<div class="lang-cloud">([\s\S]*?)<\/div>/g)];
  assert.ok(clouds.length>=1);
  for(const [,cloud] of clouds){
    const names=[...cloud.matchAll(/<span>([^<]+)<\/span>/g)].map(m=>m[1]);
    assert.equal(names.length,76,'language list must contain 76 locales');
    assert.equal(new Set(names).size,76,'language list must not have duplicates');
  }
  assert.ok(html.includes('id="install"')&&html.includes('id="languages"')&&html.includes('id="faq"'));
  assert.ok(html.includes('href="mobile.html"')&&html.includes('href="windows.html" aria-current="page"'));
  assert.ok(html.includes('Microsoft Store submission planned in future'));
});

test('homepage promotes the Windows portable build with screenshots and instructions',()=>{
  const html=read('index.html');
  assert.ok(html.includes('id="windows"'));
  assert.ok(html.includes(ZIP_URL));
  assert.ok(html.includes('windows.html'));
  assert.ok(html.includes('Ctrl+Alt+Space'));
  assert.ok(html.includes('Auto-stop')||html.includes('auto-stop'));
  assert.ok(html.includes('Microsoft Store submission planned in future'));
  for(const img of ['sayfill-windows-general.png','sayfill-windows-dictate.png']){
    assert.ok(html.includes('assets/'+img),'homepage missing Windows screenshot '+img);
    assert.ok(fs.existsSync(path.join(root,'assets',img)),'missing asset '+img);
  }
  assert.ok(html.includes('<a href="windows.html">Windows app</a>'));
});

test('windows screenshots and OG assets are release captures with expected dimensions',()=>{
  assert.deepEqual(pngSize('assets/sayfill-windows-general.png'),[566,789]);
  assert.deepEqual(pngSize('assets/sayfill-windows-dictate.png'),[566,789]);
  assert.deepEqual(pngSize('assets/sayfill-windows-languages.png'),[566,788]);
  assert.deepEqual(pngSize('assets/sayfill-windows-notes.png'),[566,789]);
  assert.deepEqual(pngSize('assets/sayfill-windows-floating.png'),[156,54]);
  const og=fs.readFileSync(path.join(root,'assets/og-windows.jpg'));
  assert.ok(og.length>20000,'og-windows.jpg must be a real image');
  assert.equal(og[0],0xff);assert.equal(og[1],0xd8);
  const floating=fs.readFileSync(path.join(root,'assets/sayfill-windows-floating.png'));
  assert.equal(floating[25],6,'floating pill should be RGBA');
});

test('windows source, portable build and release docs stay consistent',()=>{
  const files=['windows/build.ps1','windows/src/Program.cs','windows/src/AppController.cs','windows/src/MainForm.cs','windows/src/FloatingWidget.cs','windows/src/Dictation.cs','windows/src/Native.cs','windows/src/Catalog.cs','windows/src/Store.cs','windows/src/UiHelpers.cs','windows/native/src/lib.rs','windows/native/Cargo.toml','windows/README.md','windows/RELEASE-NOTES.md'];
  for(const f of files)assert.ok(fs.statSync(path.join(root,f)).size>200,f+' must exist');
  const build=read('windows/build.ps1');
  assert.ok(build.includes('dist\\Sayfill'));
  assert.ok(!/Sayfill-Setup|Setup\.exe/i.test(build),'portable build must not create a custom installer');
  assert.ok(!fs.existsSync(path.join(root,'windows/installer')),'custom installer folder must stay removed');
  const store=read('windows/src/Store.cs');
  for(const s of ['AutoStopEnabled','AutoStopSeconds','HotkeyPreset','LocalApplicationData'])assert.ok(store.includes(s),'Store.cs missing '+s);
  const main=read('windows/src/MainForm.cs');
  for(const s of ['Dictation behaviour','Auto-stop after a long pause','Silence before stopping','Start/stop shortcut'])assert.ok(main.includes(s),'MainForm.cs missing '+s);
  const controller=read('windows/src/AppController.cs');
  for(const s of ['Ctrl+Alt+Space','Ctrl+Alt+D','Ctrl+Shift+Space','Ctrl+Alt+R','RegisterHotKey','HideFloatingForSession'])assert.ok(controller.includes(s),'AppController.cs missing '+s);
  assert.ok(!controller.includes('RegistryKey'),'Windows app must not write registry startup keys');
  const dictation=read('windows/src/Dictation.cs');
  assert.ok(dictation.includes('AutoStopPauseMs')&&dictation.includes('SpeechRmsThreshold'));
  const native=read('windows/src/Native.cs');
  assert.ok(native.includes('WimData')&&native.includes('WaveMapper')&&native.includes('SendInput'));
  const readme=read('windows/README.md'),notes=read('windows/RELEASE-NOTES.md'),page=read('windows.html');
  for(const doc of [readme,notes,page])assert.ok(doc.includes(ZIP_SHA),'zip SHA-256 must match release docs and page');
  assert.ok(notes.includes('612,355')&&readme.includes('612,355'));
  assert.ok(notes.includes('windows-v1.0.0'));
  const rootReadme=read('README.md');
  assert.ok(rootReadme.includes(ZIP_URL)&&rootReadme.includes('windows.html')&&rootReadme.includes('windows/README.md'));
  const workflow=read('.github/workflows/hostinger.yml');
  assert.ok(workflow.includes('"windows.html"')&&workflow.includes('https://sayfill.com/windows.html')&&workflow.includes('assets/og-windows.jpg'));
  const privacy=read('privacy.html');
  for(const s of ['Sayfill for Windows','%LOCALAPPDATA%\\Sayfill','floating microphone bar','Let desktop apps access your microphone']){
    assert.ok(privacy.includes(s),'privacy policy missing '+s);
  }
});
