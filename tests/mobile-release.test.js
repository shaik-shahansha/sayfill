const test=require('node:test'),assert=require('node:assert/strict'),fs=require('node:fs'),path=require('node:path');
const root=path.join(__dirname,'..');
const read=f=>fs.readFileSync(path.join(root,f),'utf8');
const pngSize=file=>{const b=fs.readFileSync(path.join(root,file));assert.equal(b.toString('hex',0,8),'89504e470d0a1a0a',file+' must be PNG');return [b.readUInt32BE(16),b.readUInt32BE(20)]};

test('mobile landing page has SEO metadata, structured data and working assets',()=>{
  const html=read('mobile.html');
  assert.ok(html.includes('<link rel="canonical" href="https://sayfill.com/mobile.html">'));
  assert.ok(html.includes('<meta property="og:url" content="https://sayfill.com/mobile.html">'));
  assert.ok(html.includes('<meta property="og:image" content="https://sayfill.com/assets/og-mobile.jpg?v=2">'));
  assert.ok(html.includes('<meta property="og:image:width" content="1200">')&&html.includes('<meta property="og:image:height" content="630">'));
  assert.ok(!/name="robots"[^>]*noindex/i.test(html));
  const title=html.match(/<title>([^<]+)<\/title>/)[1],desc=html.match(/<meta name="description" content="([^"]+)"/)[1];
  assert.ok(title.length<=65,'title is '+title.length+' chars');
  assert.ok(desc.length>=80&&desc.length<=160,'meta description is '+desc.length+' chars');
  const blocks=[...html.matchAll(/<script type="application\/ld\+json">([\s\S]*?)<\/script>/g)];
  assert.equal(blocks.length,1);
  const graph=JSON.parse(blocks[0][1])['@graph'];
  const app=graph.find(x=>x['@type']==='SoftwareApplication');
  assert.equal(app.operatingSystem,'Android 8.0+');
  assert.equal(app.offers.price,'0');
  assert.equal(app.softwareVersion,'1.0.0');
  assert.equal(app.downloadUrl,'https://github.com/shaik-shahansha/sayfill/releases/download/android-v1.0.0/sayfill-keyboard-1.0.0.apk');
  assert.equal(app.installUrl,'https://github.com/shaik-shahansha/sayfill/releases/tag/android-v1.0.0');
  const faq=graph.find(x=>x['@type']==='FAQPage');
  assert.ok(faq.mainEntity.length>=5);
  for(const [,src] of html.matchAll(/<img[^>]+src="([^"]+)"/g)){
    const file=src.split('?')[0];
    assert.ok(fs.existsSync(path.join(root,file)),'missing image '+file);
  }
  assert.ok(html.includes('Built-in QWERTY, English swipe dictionary'));
  assert.ok(html.includes('sayfill-keyboard-dictate.png'));
  assert.ok(html.includes('sayfill-keyboard-qwerty.png'));
  assert.ok(html.includes('sayfill-keyboard-notes.png'));
  assert.ok(html.includes('sayfill-keyboard-dark.png'));
  assert.ok(html.includes('Dark') && html.includes('Light') && html.includes('System'));
  assert.ok(html.includes('id="install"'));
  assert.ok(html.includes('Download testing APK'));
  assert.ok(html.includes('https://github.com/shaik-shahansha/sayfill/releases/download/android-v1.0.0/sayfill-keyboard-1.0.0.apk'));
  assert.ok(html.includes('cbc91fa916227d06938c10d179598f1e8a1021510270f2b59d511a4e3deaf26b'));
  assert.ok(html.includes('Install in 4 steps'));
});

test('homepage promotes the Android testing build with screenshots and instructions',()=>{
  const html=read('index.html');
  assert.ok(html.includes('id="android"'));
  assert.ok(html.includes('Download testing APK'));
  assert.ok(html.includes('https://github.com/shaik-shahansha/sayfill/releases/download/android-v1.0.0/sayfill-keyboard-1.0.0.apk'));
  assert.ok(html.includes('Set Sayfill as default keyboard'));
  for(const img of ['sayfill-keyboard-setup.png','sayfill-keyboard-preview.png','sayfill-keyboard-qwerty.png','sayfill-keyboard-dark.png']){
    assert.ok(html.includes('assets/'+img),'homepage missing Android screenshot '+img);
    assert.ok(fs.existsSync(path.join(root,'assets',img)),'missing asset '+img);
  }
  assert.ok(html.includes('mobile.html'));
});

test('privacy policy is public, complete and linked from every page',()=>{
  const html=read('privacy.html');
  for(const s of ['https://sayfill.com/privacy.html','On-device recognition','No audio recordings','Hugging Face','GitHub','allowBackup=false','Effective date','Contact','CC BY-SA 4.0','swipe dictionary','theme choice']){
    assert.ok(html.toLowerCase().includes(s.toLowerCase()),'privacy policy missing '+s);
  }
  assert.ok(html.includes('<link rel="canonical" href="https://sayfill.com/privacy.html">'));
  assert.ok(html.includes('<meta property="og:url" content="https://sayfill.com/privacy.html">'));
  assert.ok(!/name="robots"[^>]*noindex/i.test(html));
  for(const page of ['index.html','demo.html','playground.html','docs.html','roadmap.html','privacy.html','terms.html','ai-disclaimer.html','cookies.html','mobile.html','windows.html']){
    const nav=read(page).match(/<nav class="links">[\s\S]*?<\/nav>/);
    assert.ok(nav,page+' must have a nav');
    assert.ok(nav[0].includes('Platforms'),page+' must show the Platforms menu');
    assert.ok(nav[0].includes('href="mobile.html"'),page+' must link to the Android page');
    assert.ok(nav[0].includes('href="windows.html"'),page+' must link to the Windows page');
  }
  const sitemap=read('sitemap.xml');
  for(const url of ['https://sayfill.com/mobile.html','https://sayfill.com/windows.html','https://sayfill.com/privacy.html'])assert.ok(sitemap.includes('<loc>'+url+'</loc>'));
  const deploy=read('scripts/deploy-hostinger.py');
  for(const f of ['mobile.html','windows.html','privacy.html','assets/og-mobile.jpg','assets/og-windows.jpg','assets/sayfill-windows-general.png','assets/sayfill-windows-dictate.png','assets/sayfill-windows-languages.png','assets/sayfill-windows-notes.png','assets/sayfill-windows-floating.png','assets/sayfill-keyboard-preview.png','assets/sayfill-keyboard-setup.png','assets/sayfill-keyboard-languages.png','assets/sayfill-keyboard-picker.png','assets/sayfill-keyboard-qwerty.png','assets/sayfill-keyboard-notes.png','assets/sayfill-keyboard-dictate.png','assets/sayfill-keyboard-dark.png']){
    assert.ok(deploy.includes(f),'deploy script missing '+f);
  }
});

test('android release metadata keeps privacy and language promises honest',()=>{
  const manifest=read('android/app/src/main/AndroidManifest.xml');
  const perms=[...manifest.matchAll(/<uses-permission android:name="([^"]+)"/g)].map(m=>m[1]).sort();
  assert.deepEqual(perms,['android.permission.INTERNET','android.permission.RECORD_AUDIO']);
  assert.ok(manifest.includes('android:allowBackup="false"')&&manifest.includes('android:usesCleartextTraffic="false"'));
  const gradle=read('android/app/build.gradle.kts');
  for(const s of ['applicationId = "com.sayfill.keyboard"','minSdk = 26','targetSdk = 36','versionCode = 1','versionName = "1.0.0"'])assert.ok(gradle.includes(s),s);
  const prefs=read('android/app/src/main/java/com/sayfill/keyboard/data/Prefs.kt');
  assert.match(prefs,/getBoolean\("save_dictations", false\)/);
  assert.match(prefs,/KEYBOARD_MODE_VOICE\s*=\s*"voice"/);
  assert.match(prefs,/KEYBOARD_MODE_QWERTY\s*=\s*"qwerty"/);
  assert.match(prefs,/THEME_SYSTEM\s*=\s*"system"/);
  assert.match(prefs,/THEME_LIGHT\s*=\s*"light"/);
  assert.match(prefs,/THEME_DARK\s*=\s*"dark"/);
  const mainActivity=read('android/app/src/main/java/com/sayfill/keyboard/MainActivity.kt');
  assert.ok(mainActivity.includes('private enum class Tab { GENERAL, DICTATE, LANGUAGES, NOTES }'),'Dictate tab missing');
  assert.ok(mainActivity.includes('buildDictateTab()'),'Dictate tab builder missing');
  assert.ok(mainActivity.includes('buildThemeCard()'),'Theme selector missing');
  const catalog=JSON.parse(read('android/app/src/main/assets/models.json'));
  assert.equal(catalog.locales.length,76);
  assert.equal(catalog.packs.length,37);
  assert.deepEqual(Object.keys(catalog.helpers).sort(),['lid','para','vad']);
  const notices=read('android/app/src/main/assets/THIRD_PARTY_NOTICES.txt');
  assert.ok(notices.includes('TinyASR'));
  assert.ok(notices.includes('Voice Keyboard')&&notices.includes('CC BY-SA 4.0'));
  assert.ok(fs.existsSync(path.join(root,'android/app/src/main/assets/glide/qwerty_en.tsv')));
  assert.ok(fs.existsSync(path.join(root,'android/app/src/main/assets/glide/CC-BY-SA-4.0.txt')));
  const ime=read('android/app/src/main/java/com/sayfill/keyboard/ime/SayfillImeService.kt');
  assert.ok(ime.includes('selectAllText'));
  assert.ok(ime.includes('toggleTheme'));
  assert.ok(read('android/app/src/main/java/com/sayfill/keyboard/ime/QwertyView.kt').includes('finishSwipe'));
  assert.ok(read('android/app/src/main/java/com/sayfill/keyboard/ime/QwertyView.kt').includes('setDarkTheme'));
});

test('store assets meet Play dimensions and are ready to upload',()=>{
  assert.deepEqual(pngSize('store/android/assets/icon-512.png'),[512,512]);
  assert.deepEqual(pngSize('assets/sayfill-keyboard-preview.png'),[540,960]);
  for(const f of ['sayfill-keyboard-setup.png','sayfill-keyboard-dictate.png','sayfill-keyboard-languages.png','sayfill-keyboard-picker.png','sayfill-keyboard-qwerty.png','sayfill-keyboard-notes.png','sayfill-keyboard-dark.png'])assert.deepEqual(pngSize('assets/'+f),[540,960],f);
  const shots=fs.readdirSync(path.join(root,'store/android/assets/screenshots')).filter(f=>f.endsWith('.png')).sort();
  assert.ok(shots.length>=5,'need at least 5 Play screenshots');
  for(const f of shots)assert.deepEqual(pngSize('store/android/assets/screenshots/'+f),[1080,1920],f);
  const feature=path.join(root,'store/android/assets/feature-graphic-1024x500.jpg');
  assert.ok(fs.statSync(feature).size>20000);
  const fb=fs.readFileSync(feature);
  assert.equal(fb[0],0xff);assert.equal(fb[1],0xd8);
  for(const f of ['store/android/listing/play-store-listing.md','store/android/listing/play-console-submission.md','store/android/listing/seo.md','store/android/listing/release-checklist.md','store/android/listing/github-release-notes.md','store/android/listing/fdroid-metadata.yml','android/README.md','android/CHANGELOG.md']){
    assert.ok(fs.statSync(path.join(root,f)).size>400,f+' must be filled in');
  }
});
