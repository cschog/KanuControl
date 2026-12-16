import assert from 'node:assert/strict';
import { chromium } from 'playwright';
const browser=await chromium.launch({headless:true});
try {
 for(const width of [375,599,600,768,999,1000,1050,1100,1152,1280,1399,1400,1600]) {
  const page=await browser.newPage({viewport:{width,height:800}}),errors=[];
  page.on('pageerror',e=>{errors.push(e.message);console.error(e.message);});
  const person={id:22,name:'SehrlangerNachnameOhneTrennzeichenMitZusatz',vorname:'Christoph Hildegard',alter:70,hauptvereinAbk:'EKC',aktiv:true};
  const people=Array.from({length:35},(_,i)=>({...person,id:22+i,...(i%9?{name:'Muster',vorname:`Person ${i}`}:{})}));
  const assigned=people.slice(0,17).map((person,i)=>({id:i+1,personId:person.id,person,alterBeiBeginn:70,rolle:null,kjfpZugeordnet:true}));
  const event={id:7,name:'Bootshaus-Service',beginnDatum:'2026-08-18',kjfpAktiv:true,fahrtenAktiv:true,verein:{id:1,name:'Verein',abk:'EKC'}};
  let removals=0;
  await page.route('**/api/**',r=>{
   const path=new URL(r.request().url()).pathname;
   if(!path.startsWith('/api/'))return r.continue();
   let data=[];
   if(path==='/api/active-schema')data='Testverein';
   if(path==='/api/version')data={version:'2.11.1'};
   if(path==='/api/veranstaltungen/aktiv')data=event;
   if(path==='/api/veranstaltungen')data={content:[event],totalElements:1};
   if(path.endsWith('/available/paged'))data={content:people,totalElements:35};
   if(path.endsWith('/teilnehmer/paged'))data={content:assigned,totalElements:17};
   if(path.endsWith('/teilnehmer/allgemein'))data=assigned;
   if(r.request().method()==='DELETE')removals++;
   return r.fulfill({json:data});
  });
  await page.route('https://i.ibb.co/**',r=>r.abort());
  await page.goto('http://127.0.0.1:5186/tests/teilnehmer-layout/index.html?screen=participants');
  await page.getByText('Teilnehmer — Bootshaus-Service',{exact:true}).waitFor({timeout:15000}).catch(async e=>{console.error(await page.locator('body').innerText());throw e;});
  await page.getByText('35 Personen',{exact:false}).first().waitFor();
  if(width<1000) {
   const switchButton=page.getByRole('button',{name:'Zugeordnete Teilnehmer anzeigen'});
   const rect=await switchButton.boundingBox();
   assert.ok(rect.y>=0&&rect.y+rect.height<740,'Listenwechsel ohne Seitenscrollen erreichbar');
   await switchButton.click();
   await page.getByText('17 Teilnehmer',{exact:true}).waitFor();
  }
  else {
   const tables=page.locator('table');
   assert.equal(await tables.count(),2);
   const rects=await tables.evaluateAll(els=>els.map(el=>el.getBoundingClientRect().toJSON()));
   assert.ok(Math.abs(rects[0].top-rects[1].top)<2,'Beide Listen stehen nebeneinander');
   assert.ok(rects.every(r=>r.top<700),'Beide Listen sind sofort im sichtbaren Bereich');
   const action=await page.getByRole('button',{name:'Ausgewählte Teilnehmer entfernen'}).boundingBox();
   assert.ok(action.y+action.height<740,'Zuordnungsaktionen sofort sichtbar');
   for(const table of await tables.all()) {
    assert.ok(await table.evaluate(el=>el.scrollWidth<=el.parentElement.clientWidth+1),'Alle Spalten passen in die Tabelle');
    const cells=table.locator('tbody tr').first().locator('td');
    for(const cell of await cells.all()) assert.ok(await cell.evaluate(el=>el.scrollWidth<=el.clientWidth+1),'Zelleninhalt wird nicht abgeschnitten');
   }
  }
  await page.screenshot({path:`/tmp/teilnehmer-layout-${width}.png`,fullPage:true});
  const checks=page.getByRole('checkbox');
  await checks.last().check();
  const remove=page.getByRole('button',{name:width<1000?'1 Teilnehmer entfernen':'Ausgewählte Teilnehmer entfernen',exact:true});
  await remove.click();
  const dialog=page.getByRole('dialog',{name:'Teilnehmer entfernen'});
  await dialog.getByRole('button',{name:'Abbrechen'}).click();
  await dialog.waitFor({state:'hidden'});
  assert.equal(removals,0);
  await remove.click();
  await Promise.all([page.waitForResponse(r=>r.request().method()==='DELETE'),dialog.getByRole('button',{name:'Entfernen',exact:true}).click()]);
  assert.equal(removals,1);
  if(width>=1000){
   await page.getByRole('button',{name:'Alle Veranstaltungsteilnehmer anzeigen'}).click();
   await page.getByRole('columnheader',{name:'Förderbereich'}).waitFor();
   for(const table of await page.locator('table').all())assert.ok(await table.evaluate(el=>el.scrollWidth<=el.parentElement.clientWidth+1));
  }
  assert.ok(await page.locator('main').evaluate(el=>el.scrollWidth<=el.clientWidth+1),'Kein horizontaler Seitenüberlauf');
  assert.deepEqual(errors,[]);
  await page.close();console.log(`${width}px: OK`);
 }
}finally{await browser.close();}
