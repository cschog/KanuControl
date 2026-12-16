import assert from 'node:assert/strict';
import {chromium} from 'playwright';
const browser=await chromium.launch({headless:true});
try {
 for(const screen of ['objects','areas','properties','membership','crew','events']) {
  const page=await browser.newPage({viewport:{width:1280,height:900}}),errors=[];
  page.on('pageerror',e=>{errors.push(e.message);console.error(e.message);});
  const object={id:1,bezeichnung:'Testobjekt',sortierung:1,aktiv:false,mietbar:true,anreisezeit:null,abreisezeit:null};
  const area={id:2,mietobjektId:1,bezeichnung:'Testbereich',sortierung:1,mietbar:true,bestand:1,berechnungsart:'PAUSCHAL',zaehlerIds:[]};
  const property={id:3,mietbereichId:2,bezeichnung:'Testeigenschaft',sortierung:1,typ:'TEXT',wert:'Test'};
  const event={id:7,name:'Testveranstaltung',beginnDatum:'2027-07-01',endeDatum:'2027-07-05',typ:'JEM',kjfpAktiv:true,fahrtenAktiv:true,beginnZeit:'10:00',endeZeit:'18:00',countryCode:'DE',plz:'12345',ort:'Ort',verein:{id:1,name:'Verein',abk:'V'},leiter:{id:22,name:'Muster',vorname:'Max'}};
  let deletes=0;
  await page.route('**/api/**',r=>{
   const path=new URL(r.request().url()).pathname;
   if(!path.startsWith('/api/'))return r.continue();
   let data=[];
   if(path==='/api/active-schema')data='Testverein';
   if(path==='/api/veranstaltungen/aktiv')data=['crew','events'].includes(screen)?event:null;
   if(path==='/api/veranstaltungen')data={content:deletes?[]:[event],totalElements:deletes?0:1};
   if(path==='/api/veranstaltungen/7')data=event;
   if(path==='/api/veranstaltungen/7/fahrten')data=[{id:9,datum:'2027-07-01',gewaesser:{id:1,name:'Testrur'},kilometer:10,kanus:[{fahrtKanuId:1,kanu:{id:1,kennzeichnung:'K1',bezeichnung:'Testboot',platzanzahl:2},besatzung:deletes?[]:[{id:3,name:'Muster',vorname:'Max'}]}]}];
   if(path==='/api/version')data={version:'2.11.1'};
   if(path==='/api/vermietung/objekte')data=deletes?[]:[object];
   if(path==='/api/vermietung/objekte/1')data=object;
   if(path==='/api/vermietung/objekte/1/bereiche')data=deletes?[]:[area];
   if(path==='/api/vermietung/objekte/1/bereiche/2')data=area;
   if(path.endsWith('/eigenschaften'))data=deletes?[]:[property];
   if(r.request().method()==='DELETE')deletes++;
   return r.fulfill({json:data});
  });
  await page.route('https://i.ibb.co/**',r=>r.abort());
  await page.goto(`http://127.0.0.1:5186/tests/teilnehmer-layout/index.html?route=/${screen}`);
  if(!['membership','crew'].includes(screen)) await page.getByText({objects:'Testobjekt',areas:'Testbereich',properties:'Testeigenschaft',events:'Testveranstaltung'}[screen],{exact:true}).first().click();
  if(screen==='objects')await page.getByRole('button',{name:'Objekt',exact:true}).click();
  if(screen==='crew')await page.getByText('2027-07-01 · Testrur',{exact:false}).click();
  const trigger=page.getByRole('button',{name:screen==='crew'?'Max Muster ×':screen==='membership'?'Entfernen':'Löschen',exact:true});
  await trigger.click();
  let dialog=page.getByRole('dialog',{name:screen==='crew'?'Besatzung entfernen':screen==='membership'?'Mitgliedschaft entfernen':'Löschen bestätigen',exact:true});
  await dialog.getByRole('button',{name:'Abbrechen',exact:true}).click();
  await dialog.waitFor({state:'hidden'});
  assert.equal(deletes,0);assert.equal(await page.locator('body').getAttribute('data-membership-deleted'),null);
  await trigger.click();
  await dialog.waitFor();
  await page.screenshot({path:`/tmp/kc-delete-${screen}.png`,animations:"disabled"});
  const accept=dialog.getByRole('button',{name:['crew','membership'].includes(screen)?'Entfernen':'Löschen',exact:true});
  if(screen==='membership') {await accept.click();assert.equal(await page.locator('body').getAttribute('data-membership-deleted'),'true');}
  else {await Promise.all([page.waitForResponse(r=>r.request().method()==='DELETE'),accept.click()]);assert.equal(deletes,1);}
  assert.deepEqual(errors,[]);await page.close();console.log(`${screen}: Abbruch und Bestätigung OK`);
 }
}finally{await browser.close();}
