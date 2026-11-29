import assert from 'node:assert/strict';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true});
try {
 for (const width of [375,768,1280]) {
  const page=await browser.newPage({viewport:{width,height:900}}),errors=[],unexpected=[];
  page.on('pageerror',e=>{errors.push(e.message);console.error(e.message);});
  let activeId=null,phone='',validationCalls=0,archived=false,deleted=false;
  const person={id:22,name:'Muster',vorname:'Max',sex:'M',aktiv:true,geburtsdatum:'1990-01-01',strasse:'Weg 1',plz:'12345',ort:'Ort',mitgliedschaften:[]};
  const events=[7,8].map(id=>({id,name:`Freizeit ${id}`,beginnDatum:'2027-07-01',endeDatum:'2027-07-05',typ:'JEM',aktiv:id===activeId,verein:{id:1,name:'Verein',abk:'V'},leiter:person}));
  await page.route('**/api/**',async route=>{
   const req=route.request(),u=new URL(req.url()),path=u.pathname,method=req.method();
   if(!path.startsWith('/api/'))return route.continue();
   const json=value=>route.fulfill({json:value});
   if(path==='/api/active-schema')return json('Testverein');
   if(path==='/api/version')return json({version:'2.6.1'});
   if(path==='/api/session/online-users')return json([]);
   if(path==='/api/veranstaltungen')return json({content:events,totalElements:2});
   if(path==='/api/veranstaltungen/aktiv')return json(events.find(v=>v.id===activeId)||null);
   if(/^\/api\/veranstaltungen\/\d+\/aktiv$/.test(path)){activeId=Number(path.split('/')[3]);return json(events.find(v=>v.id===activeId));}
   if(path==='/api/verein/search/ref')return json([]);
   if(path==='/api/verein')return json([{id:1,name:'Verein',abk:'V'}]);
   if(path==='/api/person/search')return json({content:[],totalElements:1});
   if(path==='/api/person/scroll')return json({content:[],total:0,hasMore:false});
   if(path==='/api/person/22'){
    if(method==='PUT')phone=req.postDataJSON().telefon;
    return json({...person,telefon:phone});
   }
   if(path.includes('/dokumente/')) {
    validationCalls++;
    const errors=phone?[]:[{severity:'ERROR',message:'Beim Leiter fehlt die Telefonnummer.',field:'telefon',code:'LEITER_TELEFON',editableInPdf:false,target:{type:'PERSON',entityId:22,contextId:activeId,field:'telefon'}}];
    return json({valid:errors.length===0,errors,warnings:[]});
   }
   if(path==='/api/beitragsstrukturen')return json(deleted?[]:[{id:9,name:'Struktur',aktiv:!archived,template:false,regeln:[]}]);
   if(path==='/api/beitragsstrukturen/9/aktiv'){archived=u.searchParams.get('aktiv')==='false';return json({});}
   if(path==='/api/beitragsstrukturen/9'&&method==='DELETE')return route.fulfill({status:409,json:{code:'BEITRAGSSTRUKTUR_IN_USE',message:'Die Beitragsstruktur wird von Freizeit 7 verwendet. Bitte archivieren.'}});
   unexpected.push(`${method} ${path}`);return route.fulfill({status:500,json:{message:'Unbekannter Test-Endpunkt'}});
  });
  await page.route('https://i.ibb.co/**',r=>r.fulfill({contentType:'image/svg+xml',body:'<svg xmlns="http://www.w3.org/2000/svg" width="60" height="60"/>'}));
  await page.goto(process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html');
  await page.getByRole('heading',{name:'Basisdaten',exact:true}).waitFor().catch(async e=>{console.error(errors,await page.locator('body').innerText());throw e;});
  await page.getByRole('heading',{name:'Konfiguration und erzeugte Dokumente',exact:true}).waitFor();
  await page.getByText('Keine aktive Veranstaltung ausgewählt.',{exact:false}).first().waitFor();
  let rejectNextDialog=false;
  page.on('dialog',d=>{if(rejectNextDialog){rejectNextDialog=false;return d.dismiss();}return d.accept();});
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 7');
  await page.getByRole('option',{name:'Freizeit 7 (2027-07-01)'}).click();
  await page.getByRole('heading',{name:'Finanzen',exact:true}).waitFor();
  await page.waitForFunction(()=>Array.from(document.querySelectorAll('button')).some(b=>b.textContent.trim().toLowerCase()==='vereine'&&!b.disabled));
  await page.screenshot({path:`/tmp/mkv-startmenu-${width}.png`,fullPage:true,animations:'disabled'});
  const menuLayout=await page.evaluate(()=>{
    const section=document.querySelector('section[aria-label="Basisdaten"]');
    const buttons=Array.from(section.querySelectorAll('button')).map(e=>e.getBoundingClientRect());
    const selector=document.querySelector('input[role="combobox"]').getBoundingClientRect();
    return {first:buttons[0].top,second:buttons[1].top,third:buttons[2].top,selectorTop:selector.top,selectorLeft:selector.left,
      overflow:document.documentElement.scrollWidth>innerWidth+1 || document.querySelector('main').scrollWidth>document.querySelector('main').clientWidth+1};
  });
  assert.equal(menuLayout.overflow,false);
  if(width>=600){assert.equal(menuLayout.first,menuLayout.second);assert.ok(menuLayout.third>menuLayout.first);}
  if(width>=900)assert.ok(menuLayout.selectorLeft>width/2,'Veranstaltungsauswahl rechts im Desktopkopf');

  await page.getByRole('button',{name:'Dokumente',exact:true}).click();
  await page.getByText('FM / JEM Antrag nicht möglich',{exact:false}).click();
  await page.getByRole('button',{name:'Fehler beheben',exact:true}).first().click();
  const telefon=page.locator('input[name="telefon"]');await telefon.waitFor();
  await page.waitForFunction(()=>document.activeElement?.getAttribute('name')==='telefon');
  await telefon.fill('0123456789');
  assert.equal(await telefon.inputValue(),'0123456789');
  rejectNextDialog=true;
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 8');
  await page.getByRole('option',{name:'Freizeit 8 (2027-07-01)'}).click();
  assert.equal(activeId,7,'Abgebrochener Wechsel behält Veranstaltung');
  assert.equal(await telefon.inputValue(),'0123456789','Abgebrochener Wechsel erhält Eingaben');
  await page.getByRole('button',{name:'Zurück zur Validierung',exact:true}).click();
  await page.getByRole('button',{name:'Fehler beheben',exact:true}).first().click();
  await telefon.waitFor();
  assert.equal(await telefon.inputValue(),'','Abbruch speichert keine Eingaben');
  await telefon.fill('0123456789');
  await page.getByRole('button',{name:'Speichern',exact:true}).click();
  await page.getByRole('button',{name:'Ändern',exact:true}).waitFor();
  const before=validationCalls;
  await page.getByRole('button',{name:'Zurück zur Validierung',exact:true}).click();
  await page.getByRole('button',{name:'Vorschau',exact:true}).first().waitFor();
  assert.ok(validationCalls>before,'Rückkehr muss neu validieren');assert.equal(phone,'0123456789');
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 8');
  await page.getByRole('option',{name:'Freizeit 8 (2027-07-01)'}).click();
  await page.getByText('Aktive Veranstaltung:').waitFor();
  assert.equal(activeId,8);
  const overflow=await page.evaluate(()=>Array.from(document.querySelectorAll('main')).some(e=>e.scrollWidth>e.clientWidth+1));
  assert.equal(overflow,false,`Kein horizontaler Overflow bei ${width}`);
  await page.getByRole('button',{name:'Zurück zum Startmenü',exact:true}).click();
  await page.getByRole('button',{name:'Verwaltung',exact:true}).click();
  await page.getByRole('button',{name:'Löschen',exact:true}).click();
  await page.getByText('Die Beitragsstruktur wird von Freizeit 7 verwendet. Bitte archivieren.').waitFor();
  await page.getByRole('button',{name:'Archivieren',exact:true}).click();
  await page.getByRole('checkbox',{name:'Archivierte Strukturen anzeigen'}).check();
  await page.getByRole('button',{name:'Reaktivieren',exact:true}).click();
  await page.getByRole('button',{name:'Archivieren',exact:true}).waitFor();
  assert.deepEqual(errors,[]);assert.deepEqual(unexpected,[]);
  const dimensions=await page.evaluate(()=>[document.documentElement,document.querySelector('main')].map(e=>({width:e.clientWidth,scroll:e.scrollWidth,viewport:innerWidth})));
  assert.ok(dimensions.every(e=>e.scroll<=e.width+1 && e.width<=e.viewport),JSON.stringify(dimensions));
  await page.screenshot({path:`/tmp/mkv-usability-${width}.png`,fullPage:true});
  await page.goto((process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html')+'?screen=financial');
  await page.getByRole('textbox',{name:'Planungsentwurf'}).fill('Ungespeichert');
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 7');
  await page.getByRole('option',{name:'Freizeit 7 (2027-07-01)'}).click();
  await page.waitForFunction(()=>document.querySelector('input[role="combobox"]')?.value.includes('Freizeit 7'));
  await page.getByRole('textbox',{name:'Planungsentwurf'}).waitFor();
  assert.equal(activeId,7);
  assert.equal(await page.getByRole('textbox',{name:'Planungsentwurf'}).inputValue(),'');
  await page.goto((process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html')+'?screen=permissions');
  await page.getByText('Altmeldung ohne Ziel',{exact:false}).waitFor();
  assert.equal(await page.getByRole('button',{name:'Fehler beheben',exact:true}).count(),1);
  await page.getByRole('button',{name:'Fehler beheben',exact:true}).click();
  await page.getByText('Für diese Eingabestelle fehlt Ihnen die Berechtigung.',{exact:false}).waitFor();
  assert.deepEqual(errors,[]);assert.deepEqual(unexpected,[]);
  await page.close();console.log(`MKV usability ${width}: OK`);
 }
}finally{await browser.close();}
