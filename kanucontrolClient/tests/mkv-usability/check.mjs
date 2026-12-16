import assert from 'node:assert/strict';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true});
try {
 for (const width of [375,768,1280]) {
  const page=await browser.newPage({viewport:{width,height:900}}),errors=[],unexpected=[];
  page.on('pageerror',e=>{errors.push(e.message);console.error(e.message);});
  let activeId=null,phone='',validationCalls=0,archived=false,deleted=false,renameAttempts=0,copiedName='',deleteAttempts=0;
  const person={id:22,name:'Muster',vorname:'Max',sex:'M',aktiv:true,geburtsdatum:'1990-01-01',strasse:'Weg 1',plz:'12345',ort:'Ort',mitgliedschaften:[]};
  const events=[7,8].map(id=>({id,name:`Freizeit ${id}`,beginnDatum:'2027-07-01',endeDatum:'2027-07-05',typ:'JEM',kjfpAktiv:true,fahrtenAktiv:false,beginnZeit:'10:00',endeZeit:'18:00',countryCode:'DE',plz:'12345',ort:'Ort',aktiv:id===activeId,verein:{id:1,name:'Verein',abk:'V'},leiter:person}));
  await page.route('**/api/**',async route=>{
   const req=route.request(),u=new URL(req.url()),path=u.pathname,method=req.method();
   if(!path.startsWith('/api/'))return route.continue();
   const json=value=>route.fulfill({json:value});
   if(path==='/api/admin/postal-codes/import/DE')return json({});
   if(path==='/api/postal-codes/suggest')return json([]);
   if(path==='/api/active-schema')return json('Testverein');
   if(path==='/api/version')return json({version:'2.6.1'});
   if(path==='/api/session/online-users')return json([]);
   if(path==='/api/veranstaltungen')return json({content:events,totalElements:2});
   if(path==='/api/veranstaltungen/aktiv')return json(events.find(v=>v.id===activeId)||null);
   if(/^\/api\/veranstaltungen\/\d+\/aktiv$/.test(path)){activeId=Number(path.split('/')[3]);return json(events.find(v=>v.id===activeId));}
   if(/^\/api\/veranstaltungen\/\d+$/.test(path)){
    const event=events.find(v=>v.id===Number(path.split('/')[3]));
    if(method==='PUT'){
     renameAttempts++;
     if(renameAttempts===1)return route.fulfill({status:500,json:{message:'Test: Umbenennen fehlgeschlagen'}});
     Object.assign(event,req.postDataJSON());
     return json({data:event,warnings:[]});
    }
    return json(event);
   }
   if(path==='/api/unterkunftsarten/refs'||path==='/api/verpflegungsmodelle/refs'||path==='/api/person/search/ref')return json([]);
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
   if(path==='/api/beitragsstrukturen/9/copy'){copiedName=u.searchParams.get('name');return json({});}
   if(path==='/api/beitragsstrukturen/9/aktiv'){archived=u.searchParams.get('aktiv')==='false';return json({});}
   if(path==='/api/beitragsstrukturen/9'&&method==='DELETE'){deleteAttempts++;return route.fulfill({status:409,json:{code:'BEITRAGSSTRUKTUR_IN_USE',message:'Die Beitragsstruktur wird von Freizeit 7 verwendet. Bitte ändern Sie zunächst die Zuordnung der Beitragsstruktur in dieser Veranstaltung.'}});}
   unexpected.push(`${method} ${path}`);return route.fulfill({status:500,json:{message:'Unbekannter Test-Endpunkt'}});
  });
  await page.route('https://i.ibb.co/**',r=>r.fulfill({contentType:'image/svg+xml',body:'<svg xmlns="http://www.w3.org/2000/svg" width="60" height="60"/>'}));
  await page.goto(process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html');
  await page.getByRole('heading',{name:'Basisdaten',exact:true}).waitFor().catch(async e=>{console.error(errors,await page.locator('body').innerText());throw e;});
  await page.getByRole('heading',{name:'Konfiguration und erzeugte Dokumente',exact:true}).waitFor();
  await page.getByText('Keine aktive Veranstaltung ausgewählt.',{exact:false}).first().waitFor();
  page.on('dialog',d=>{if(d.type()==='beforeunload'){void d.accept();return;}errors.push(`Unerwarteter nativer Dialog: ${d.message()}`);void d.dismiss();});
  await page.getByRole('button',{name:'Information zur aktiven Veranstaltung'}).hover();
  await page.getByRole('tooltip').waitFor({state:'visible'});
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).click();
  await page.getByRole('listbox').waitFor();
  await page.getByRole('tooltip').waitFor({state:'hidden'});
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 7');
  await page.getByRole('option',{name:'Freizeit 7 (2027-07-01)'}).click();
  await page.getByRole('dialog',{name:'Aktive Veranstaltung wechseln'}).waitFor();
  assert.ok(await page.getByRole('dialog',{name:'Aktive Veranstaltung wechseln'}).getByRole('button',{name:'Abbrechen',exact:true}).evaluate(el=>{
    const r=el.getBoundingClientRect();return el.contains(document.elementFromPoint(r.right-16,r.top+r.height/2));
  }),'Dialogaktionen werden nicht vom Feedback-Knopf überdeckt');
  await page.screenshot({path:`/tmp/mkv-event-dialog-${width}.png`,animations:'disabled'});
  await page.getByRole('dialog',{name:'Aktive Veranstaltung wechseln'}).getByRole('button',{name:'Veranstaltung wechseln',exact:true}).click();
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
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 8');
  await page.getByRole('option',{name:'Freizeit 8 (2027-07-01)'}).click();
  const confirmation=page.getByRole('dialog',{name:'Aktive Veranstaltung wechseln'});
  await confirmation.getByText('Nicht gespeicherte Änderungen werden beim Wechsel verworfen.',{exact:false}).waitFor();
  await confirmation.getByRole('button',{name:'Abbrechen',exact:true}).click();
  assert.equal(activeId,7,'Abgebrochener Wechsel behält Veranstaltung');
  assert.equal(await telefon.inputValue(),'0123456789','Abgebrochener Wechsel erhält Eingaben');
  await page.getByRole('button',{name:'Zurück zur Validierung',exact:true}).click();
  await page.getByRole('dialog',{name:'Ungespeicherte Änderungen'}).getByRole('button',{name:'Verwerfen und fortfahren',exact:true}).click();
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
  await page.getByRole('dialog',{name:'Aktive Veranstaltung wechseln'}).getByRole('button',{name:'Veranstaltung wechseln',exact:true}).click();
  await page.getByText('Aktive Veranstaltung:').waitFor();
  assert.equal(activeId,8);
  const overflow=await page.evaluate(()=>Array.from(document.querySelectorAll('main')).some(e=>e.scrollWidth>e.clientWidth+1));
  assert.equal(overflow,false,`Kein horizontaler Overflow bei ${width}`);
  await page.getByRole('button',{name:'Zurück zum Startmenü',exact:true}).click();
  await page.getByRole('button',{name:'Verwaltung',exact:true}).click();
  await page.getByRole('button',{name:'Löschen',exact:true}).click();
  const deletion=page.getByRole('dialog',{name:'Löschen bestätigen'});
  await deletion.getByRole('button',{name:'Abbrechen',exact:true}).click();
  await deletion.waitFor({state:'hidden'});
  assert.equal(deleteAttempts,0,'Abbrechen löscht nichts');
  await page.getByRole('button',{name:'Löschen',exact:true}).click();
  await page.screenshot({path:`/tmp/kc-mui-delete-${width}.png`,animations:'disabled'});
  await page.getByRole('dialog',{name:'Löschen bestätigen'}).getByRole('button',{name:'Löschen',exact:true}).click();
  await page.getByText('Die Beitragsstruktur wird von Freizeit 7 verwendet. Bitte ändern Sie zunächst die Zuordnung der Beitragsstruktur in dieser Veranstaltung.').waitFor();
  assert.equal(deleteAttempts,1,'Bestätigung führt genau eine Löschanfrage aus');
  assert.equal(await page.locator('.MuiSnackbar-root').count(),0,'Löschfehler ohne zusätzliche globale Meldung');
  await page.getByRole('button',{name:'Archivieren',exact:true}).click();
  await page.getByRole('checkbox',{name:'Archivierte Strukturen anzeigen'}).check();
  await page.getByRole('button',{name:'Reaktivieren',exact:true}).click();
  await page.getByRole('button',{name:'Archivieren',exact:true}).waitFor();
  await page.getByRole('button',{name:'Kopieren',exact:true}).click();
  const copyDialog=page.getByRole('dialog',{name:'Beitragsstruktur kopieren'});
  await copyDialog.getByRole('button',{name:'Abbrechen',exact:true}).click();
  assert.equal(copiedName,'');
  await page.getByRole('button',{name:'Kopieren',exact:true}).click();
  assert.equal(await copyDialog.getByRole('textbox',{name:'Name',exact:true}).inputValue(),'Struktur Kopie');
  await copyDialog.getByRole('textbox',{name:'Name',exact:true}).fill('MUI-Kopie');
  await copyDialog.getByRole('textbox',{name:'Name',exact:true}).press('Enter');
  await page.getByRole('button',{name:'Kopieren',exact:true}).waitFor();
  assert.equal(copiedName,'MUI-Kopie');
  assert.deepEqual(errors,[]);assert.deepEqual(unexpected,[]);
  const dimensions=await page.evaluate(()=>[document.documentElement,document.querySelector('main')].map(e=>({width:e.clientWidth,scroll:e.scrollWidth,viewport:innerWidth})));
  assert.ok(dimensions.every(e=>e.scroll<=e.width+1 && e.width<=e.viewport),JSON.stringify(dimensions));
  await page.screenshot({path:`/tmp/mkv-usability-${width}.png`,fullPage:true});
  await page.goto((process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html')+'?screen=financial');
  await page.getByRole('textbox',{name:'Planungsentwurf'}).fill('Ungespeichert');
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).fill('Freizeit 7');
  await page.getByRole('option',{name:'Freizeit 7 (2027-07-01)'}).click();
  await page.getByRole('dialog',{name:'Aktive Veranstaltung wechseln'}).getByRole('button',{name:'Veranstaltung wechseln',exact:true}).click();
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
  await page.goto((process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html')+'?screen=events');
  await page.getByText('Freizeit 7',{exact:true}).click();
  await page.getByRole('button',{name:'Ändern',exact:true}).click();
  const eventName=page.getByRole('textbox',{name:'Bezeichnung',exact:true});
  await eventName.fill('Freizeit 7 umbenannt');
  assert.equal(await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).inputValue(),'Freizeit 7 (2027-07-01)');
  await page.getByRole('button',{name:'Speichern',exact:true}).click();
  await page.getByText('Test: Umbenennen fehlgeschlagen',{exact:true}).waitFor();
  assert.equal(await page.getByText('Test: Umbenennen fehlgeschlagen',{exact:true}).count(),1,'API-Fehler erscheint genau einmal');
  assert.equal(await page.locator('.MuiSnackbar-root').count(),0,'Keine zusätzliche globale API-Fehlermeldung');
  await page.screenshot({path:`/tmp/kc-single-error-${width}.png`,animations:'disabled'});
  await page.getByRole('button',{name:'OK',exact:true}).click();
  await page.getByText('Test: Umbenennen fehlgeschlagen',{exact:true}).waitFor({state:'hidden'});
  assert.equal(await page.locator('.MuiSnackbar-root').count(),0,'Nach OK bleibt keine zweite Meldung zurück');
  assert.equal(await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).inputValue(),'Freizeit 7 (2027-07-01)');
  await page.getByRole('button',{name:'Speichern',exact:true}).click();
  await page.waitForFunction(()=>document.querySelector('input[role="combobox"]')?.value==='Freizeit 7 umbenannt (2027-07-01)');
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).click();
  await page.getByRole('option',{name:'Freizeit 7 umbenannt (2027-07-01)',exact:true}).waitFor();
  assert.equal(activeId,7);assert.equal(renameAttempts,2);
  await page.getByRole('combobox',{name:'Aktive Veranstaltung'}).press('Escape');
  if(await page.getByRole('button',{name:'Ändern',exact:true}).count()===0)await page.getByText('Freizeit 7 umbenannt',{exact:true}).click();
  await page.getByRole('button',{name:'Ändern',exact:true}).click();
  await eventName.fill('Nicht speichern');
  await page.getByRole('button',{name:'Zurück zum Startmenü',exact:true}).click();
  const discard=page.getByRole('dialog',{name:'Ungespeicherte Änderungen'});
  await discard.getByRole('button',{name:'Abbrechen',exact:true}).click();
  assert.equal(await eventName.inputValue(),'Nicht speichern');
  await page.getByRole('button',{name:'Zurück zum Startmenü',exact:true}).click();
  await discard.getByRole('button',{name:'Verwerfen',exact:true}).click();
  await page.getByRole('heading',{name:'Basisdaten',exact:true}).waitFor();
  await page.goto((process.env.TEST_URL||'http://127.0.0.1:5177/tests/mkv-usability/index.html')+'?screen=dialogs');
  await page.getByRole('button',{name:'Deutschland PLZ importieren',exact:true}).click();
  const notice=page.getByRole('dialog',{name:'Hinweis',exact:true});
  await notice.getByText('PLZ-Import erfolgreich gestartet',{exact:true}).waitFor();
  await notice.getByRole('button',{name:'OK',exact:true}).click();
  await notice.waitFor({state:'hidden'});

  assert.deepEqual(errors,[]);assert.deepEqual(unexpected,[]);
  await page.evaluate(()=>{
   const form=document.createElement('form');
   const input=document.createElement('input');input.required=true;
   form.append(input);document.body.append(form);form.requestSubmit();form.remove();
  });
  await page.locator('.MuiSnackbar-root').getByText('Bitte korrigieren Sie die rot markierten Pflichtfelder.',{exact:true}).waitFor();
  await page.locator('.MuiSnackbar-root').getByRole('button').click();
  await page.locator('.MuiSnackbar-root').waitFor({state:'hidden'});
  await page.close();console.log(`MKV usability ${width}: OK`);
 }
}finally{await browser.close();}
