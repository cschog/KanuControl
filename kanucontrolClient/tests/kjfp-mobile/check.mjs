import assert from 'node:assert/strict';
import {mkdir} from 'node:fs/promises';
const {chromium,webkit}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const base=process.env.TEST_URL||'http://127.0.0.1:5177/tests/kjfp-mobile/index.html';
const output=process.env.MOBILE_ARTIFACTS||'/tmp/kjfp-mobile-artifacts';
await mkdir(output,{recursive:true});
const sizes=[{width:320,height:568},{width:375,height:667},{width:390,height:844},{width:430,height:932},{width:844,height:390},{width:1280,height:900}];
for(const [engine,type] of Object.entries({chromium,webkit})) {
 const browser=await type.launch({headless:true});
 try {
  for(const viewport of sizes) {
   const mobile=viewport.width<600;
   const context=await browser.newContext({viewport,hasTouch:true,isMobile:viewport.width<1000,deviceScaleFactor:1});
   const page=await context.newPage(),errors=[],unexpected=[],writes=[];
   page.on('pageerror',error=>errors.push(error.message));
   const people=Array.from({length:18},(_,i)=>({id:i+1,personId:i+1,vorname:i===0?'Alexandra':'Person',name:i===0?'SehrLangerFamiliennameOhneTrennzeichenMustermann':`Mustermann ${i}`,hauptvereinAbk:'Kanuverein Musterstadt',alter:17}));
   let role=null;
   let added=false,groups=[{id:1,kuerzel:'Familienkonto Musterfamilie',belegCount:0,einnahmen:0,ausgaben:0,saldo:0,system:false,teilnehmer:[]}];
   await page.route('**/api/**',async route=>{
    const req=route.request(),path=new URL(req.url()).pathname,method=req.method();
    if(!path.startsWith('/api/'))return route.continue();
    if(method!=='GET')writes.push({path,method,body:req.postDataJSON()});
    const json=value=>route.fulfill({json:value});
    if(path==='/api/veranstaltungen')return json({content:[{id:7,name:'Sommerfreizeit am Bodensee 2027',beginnDatum:'2027-07-01'}]});
    if(path==='/api/version')return json({version:'test'});
    if(path==='/api/session/online-users')return json([]);
    if(path.endsWith('/teilnehmer/available/paged'))return json({content:added?people.slice(1):people,totalElements:added?17:18});
    if(path.endsWith('/teilnehmer/paged'))return json({content:added?[{id:101,personId:1,person:people[0],rolle:role,alterBeiBeginn:17}]:[],totalElements:added?1:0});
    if(path.endsWith('/teilnehmer/1/rolle')){role=req.postDataJSON().rolle;return json({});}
    if(path.endsWith('/teilnehmer/bulk')){added=method==='POST';return json({});}
    if(path.endsWith('/teilnehmer/count'))return json(18);
    if(path.endsWith('/teilnehmer/search/ohne-finanzgruppe'))return json(people.slice(0,2));
    if(path.endsWith('/finanzgruppen')){
     if(method==='POST'){const group={...groups[0],id:2,kuerzel:req.postDataJSON().kuerzel};groups.push(group);return json(group);}
     return json(groups);
    }
    if(path==='/api/reisekosten/veranstaltung/7/mitfahrer')return json([]);
    if(path==='/api/reisekosten/1')return json({id:1,veranstaltungId:7,veranstaltungName:'Sommerfreizeit am Bodensee 2027',fahrerName:'Alexandra SehrLangerFamiliennameOhneTrennzeichenMustermann',finanzGruppeId:1,belegnummer:'FA-2027-001',abrechnungsdatum:'2027-07-06',gesamtKilometer:125,gesamtBetrag:37.5,mitfahrer:[],fahrtabschnitte:[],bemerkung:'Anreise zur Sommerfreizeit'});
    unexpected.push(`${method} ${path}`);return route.fulfill({status:500,json:{message:'Unbekannter Test-Endpunkt'}});
   });
   // Kein echter Backendzugriff, auch externe Logos werden lokal ersetzt.
   await page.route('https://i.ibb.co/**',route=>route.fulfill({contentType:'image/svg+xml',body:'<svg xmlns="http://www.w3.org/2000/svg" width="60" height="60"/>'}));
   const noOverflow=async(label)=>{
    const result=await page.evaluate(()=>{
     const main=document.querySelector('main'),dialog=document.querySelector('[role="dialog"]');
     return [document.documentElement,main,dialog].filter(Boolean).map(el=>({tag:el.tagName,width:el.clientWidth,scroll:el.scrollWidth}));
    });
    if(result.some(el=>el.scroll>el.width+1)) { await page.screenshot({path:`${output}/${engine}-${viewport.width}-failure.png`}); console.error(await page.evaluate(()=>Array.from(document.querySelectorAll('main *')).filter(el=>el.getBoundingClientRect().right>innerWidth).slice(0,12).map(el=>({tag:el.tagName,class:el.className,text:el.textContent?.slice(0,80),width:el.getBoundingClientRect().width})))); }
    for(const el of result)assert.ok(el.scroll<=el.width+1,`${engine} ${viewport.width} ${label}: ${JSON.stringify(el)}`);
   };
   const touch=async(locator)=>{const box=await locator.boundingBox();assert.ok(box&&box.height>=44,`Touch-Ziel kleiner als 44px: ${await locator.textContent()}`);};
   await page.goto(`${base}?screen=teilnehmer`);
   await page.getByText('SehrLangerFamiliennameOhneTrennzeichenMustermann, Alexandra',{exact:true}).waitFor({timeout:10000}).catch(async error=>{ console.error({errors,unexpected,body:await page.locator('body').innerText()});await page.screenshot({path:`${output}/failure.png`});throw error;});
   await noOverflow('Teilnehmer');
   if(mobile){
    const add=page.getByRole('button',{name:'0 Personen hinzufügen',exact:true});
    await touch(add);assert.ok(await add.evaluate(el=>{const r=el.getBoundingClientRect();return r.top>=0&&r.bottom<=innerHeight;}));
    await page.getByRole('checkbox').first().check();
    await page.getByRole('button',{name:'1 Personen hinzufügen',exact:true}).click();
    assert.deepEqual(writes.at(-1).body,{personIds:[1]});
    await page.getByRole('button',{name:'Zugeordnete Teilnehmer anzeigen',exact:true}).click();
    await page.getByText('SehrLangerFamiliennameOhneTrennzeichenMustermann, Alexandra',{exact:true}).waitFor();
    await noOverflow('Zugeordnete Teilnehmer');
    const changeRole=page.getByRole('button',{name:'Als Mitarbeiter setzen',exact:true});
    await touch(changeRole);await changeRole.click();
    const warning=page.getByRole('dialog');await warning.waitFor();
    await noOverflow('Mitarbeiterwarnung');
    await warning.getByRole('button',{name:'Abbrechen',exact:true}).click();
    assert.equal(await page.getByRole('checkbox').isChecked(),false);
    await changeRole.click();
    await warning.getByRole('button',{name:'Trotzdem Mitarbeiter',exact:true}).click();
    await page.getByRole('button',{name:'Mitarbeiterrolle entfernen',exact:true}).waitFor();
    assert.deepEqual(writes.at(-1).body,{rolle:'M'});
    assert.equal(await page.getByRole('checkbox').isChecked(),false);
    await page.getByRole('checkbox').check();
    await page.getByRole('button',{name:'1 Teilnehmer entfernen',exact:true}).click();
    assert.equal(writes.at(-1).method,'DELETE');
    assert.deepEqual(writes.at(-1).body,{personIds:[1]});
    await page.getByRole('button',{name:'Verfügbare Personen anzeigen',exact:true}).click();
    // Niedrige Ansicht prüft Erreichbarkeit bei stark reduzierter Bildschirmhöhe.
    await page.setViewportSize({width:viewport.width,height:400});
    await page.getByRole('textbox',{name:'Suche',exact:true}).fill('Alex');
    await noOverflow('Reduzierte Höhe');
    await page.setViewportSize(viewport);
   }
   await page.screenshot({path:`${output}/${engine}-${viewport.width}-teilnehmer.png`});
   await page.goto(`${base}?screen=konto`);
   const konto=page.getByRole('textbox',{name:'Neues Konto',exact:true});await konto.waitFor();
   await noOverflow('Konten');
   await konto.fill('Mobiles Testkonto');
   const create=page.getByRole('button',{name:'Hinzufügen',exact:true});if(mobile)await touch(create);await create.click();
   await page.getByText('Mobiles Testkonto',{exact:true}).waitFor();
   assert.deepEqual(writes.at(-1).body,{kuerzel:'Mobiles Testkonto'});
   await page.getByRole('button',{name:'+ Teilnehmer',exact:true}).last().click();
   const dialog=page.getByRole('dialog');await dialog.waitFor();await noOverflow('Kontenzuordnung Dialog');
   await dialog.getByRole('button',{name:'Abbrechen',exact:true}).click();
   await page.screenshot({path:`${output}/${engine}-${viewport.width}-konto.png`});
   await page.goto(`${base}?screen=reisekosten`);
   await page.getByText('2027-07-06',{exact:true}).waitFor();await noOverflow('Fahrkosten');
   const section=page.getByRole('button',{name:'Fahrtabschnitt hinzufügen',exact:true});await section.click();
   await page.getByRole('textbox',{name:'Von Ort',exact:true}).fill('Musterstadt');
   await page.getByRole('textbox',{name:'Nach Ort',exact:true}).fill('Bodensee');
   await page.getByRole('spinbutton',{name:'Kilometer',exact:true}).fill('125');
   assert.ok(await page.getByRole('button',{name:'Speichern',exact:true}).isEnabled());
   await noOverflow('Fahrtabschnitt Dialog');
   await page.getByRole('button',{name:'Abbrechen',exact:true}).click();
   await page.screenshot({path:`${output}/${engine}-${viewport.width}-reisekosten.png`});
   assert.deepEqual(unexpected,[]);assert.deepEqual(errors,[]);
   console.log(`PASS: ${engine} ${viewport.width}x${viewport.height}: Layout, Kontenanlage, Dialoge, Fahrkostendatum${mobile?', Teilnehmer hinzufügen/entfernen, Rollenwarnung, niedrige Ansicht':''}`);
   await context.close();
  }
 }finally{await browser.close();}
}
