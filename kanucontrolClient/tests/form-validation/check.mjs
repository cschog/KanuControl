import assert from 'node:assert/strict';
import {chromium, webkit, expect} from '@playwright/test';
for (const [name, engine] of Object.entries({chromium, webkit})) {
 const browser=await engine.launch();
 try {
 for (const viewport of [{width:1280,height:900},{width:768,height:1024},{width:390,height:844},{width:844,height:390}]) {
  const page=await browser.newPage({viewport});
  page.setDefaultTimeout(10000);
  page.on("pageerror",e=>console.error(e.stack));
  let saved=false, reject=true, writes=0, sections=[];
  const parentNote='Bemerkung der gesamten Abrechnung';
  const note='Lange Fahrtabschnitt-Bemerkung mit mehreren Zeilen.\n'+'UngetrenntesWort'.repeat(18);
  await page.route('**/api/**', async route=>{
   const path=new URL(route.request().url()).pathname;
   if(!path.startsWith('/api/')) return route.continue();
   if(path==='/api/veranstaltungen') return route.fulfill({json:{content:[{id:7,name:'Test',beginnDatum:'2026-12-04'}]}});
   if(path==='/api/version') return route.fulfill({json:{version:'test'}});
   if(path==='/api/reisekosten/1') {
    if(route.request().method()==='PUT') {
     writes++;
     if(reject)return route.fulfill({status:400,json:{message:'Das gewählte Konto ist gesperrt.'}});
     saved=true;
     const body=route.request().postDataJSON();
     assert.equal(body.bemerkung,parentNote);
     sections=body.fahrtabschnitte.map((row,i)=>({...row,id:row.id<0?i+1:row.id,mitfahrer:[]}));
    }
    return route.fulfill({json:{id:1,veranstaltungId:7,veranstaltungName:'Test',fahrerName:'Testfahrer',finanzGruppeId:saved?1:null,belegnummer:saved?'FA-001':null,abrechnungsdatum:'2026-12-04',gesamtKilometer:0,gesamtBetrag:0,mitfahrer:[],bemerkung:parentNote,fahrtabschnitte:sections}});
   }
   if(path.endsWith('/finanzgruppen'))return route.fulfill({json:[{id:1,kuerzel:'Testkonto'}]});
   return route.fulfill({json:[]});
  });
  await page.goto('http://127.0.0.1:5177/tests/kjfp-mobile/index.html?screen=reisekosten');
  await page.getByRole('button',{name:'Fahrtabschnitt hinzufügen',exact:true}).click();
  const dialog=page.getByRole('dialog');
  await dialog.getByRole('button',{name:'Speichern',exact:true}).click();
  await dialog.getByRole('alert').waitFor();
  assert.equal(writes,0);
  await page.waitForTimeout(400);
  assert.ok(await dialog.getByRole('alert').evaluate(el=>{const r=el.getBoundingClientRect();return r.top>=0 && r.bottom<=innerHeight;}));
  assert.ok(await dialog.getByRole('combobox',{name:'Konto für Belegnummer'}).evaluate(el=>{const r=el.getBoundingClientRect();return r.left>=0 && r.right<=innerWidth;}));
  await dialog.getByRole('textbox',{name:'Von Ort'}).fill('Bonn');
  await dialog.getByRole('textbox',{name:'Nach Ort'}).fill('Köln');
  await dialog.getByRole('spinbutton',{name:'Kilometer'}).fill('30');
  await dialog.getByRole('textbox',{name:'Beschreibung'}).fill(note);
  await dialog.getByRole('combobox',{name:'Konto für Belegnummer'}).click();
  await page.getByRole('option',{name:'Testkonto'}).click();
  await dialog.getByRole('button',{name:'Speichern',exact:true}).click();
  await dialog.getByText('Das gewählte Konto ist gesperrt.').waitFor();
  assert.equal(await dialog.getByRole('textbox',{name:'Von Ort'}).inputValue(),'Bonn');
  assert.ok(await dialog.isVisible());
  reject=false;
  await dialog.getByRole('button',{name:'Speichern',exact:true}).click();
  await dialog.waitFor({state:'hidden'});
  assert.equal(saved,true);
  assert.equal(writes,2);
  await expect(page.getByRole("button",{name:"Konto speichern",exact:true})).toBeDisabled();
  const displayed=page.getByText(note,{exact:true});
  await displayed.waitFor();
  assert.ok(await displayed.evaluate(el=>el.scrollWidth<=el.clientWidth+1 && el.scrollHeight<=el.clientHeight+1 && getComputedStyle(el).whiteSpace==='pre-wrap'));
  if(viewport.width<600) {
   const content=await displayed.evaluate(el=>({previous:el.previousElementSibling?.textContent,count:el.parentElement.children.length}));
   assert.equal(content.previous,'Anhänger: Nein');
   assert.equal(content.count,4);
  } else { await page.getByRole('columnheader',{name:'Bemerkung',exact:true}).waitFor(); }
  await page.getByRole('button',{name:'Fahrtabschnitt bearbeiten',exact:true}).click();
  await expect(dialog.getByRole('textbox',{name:'Beschreibung'})).toHaveValue(note);
  await dialog.getByRole('textbox',{name:'Beschreibung'}).fill('Geänderte Bemerkung');
  await dialog.getByRole('button',{name:'Speichern',exact:true}).click();
  await dialog.waitFor({state:'hidden'});
  await page.getByText('Geänderte Bemerkung',{exact:true}).waitFor();
  assert.equal(await displayed.count(),0);
  await page.getByRole('button',{name:'Fahrtabschnitt bearbeiten',exact:true}).click();
  await dialog.getByRole('textbox',{name:'Beschreibung'}).fill('   ');
  await dialog.getByRole('button',{name:'Speichern',exact:true}).click();
  await dialog.waitFor({state:'hidden'});
  await page.getByText('Geänderte Bemerkung',{exact:true}).waitFor({state:'hidden'});
  if(viewport.width<600) assert.equal(await page.getByText('Anhänger: Nein',{exact:true}).evaluate(el=>el.parentElement.children.length),3);
  await page.getByRole('button',{name:'Fahrtabschnitt löschen',exact:true}).click();
  await page.getByRole('button',{name:'Fahrtabschnitt bearbeiten',exact:true}).waitFor({state:'hidden'});
  assert.equal(sections.length,0);
  await page.getByText(parentNote,{exact:true}).waitFor();
  console.log(`PASS ${name} ${viewport.width}x${viewport.height}: Pflichtfelder, Konto, Serverfehler, Datenerhalt, Korrektur, Bemerkung anlegen/ändern/leeren, Umbruch, Löschen`);
  await page.close();
 }
 } finally {await browser.close();}
}
