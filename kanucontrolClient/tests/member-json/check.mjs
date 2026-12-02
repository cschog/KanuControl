import assert from 'node:assert/strict';
import { chromium } from 'playwright';
const browser=await chromium.launch({headless:true,...(process.env.CHROME_PATH?{executablePath:process.env.CHROME_PATH}:{})});
let previews=[],executions=0;
const input={format:'KanuControl-Personen',version:1,personen:[{person:{name:'Muster',vorname:'Anna',geburtsdatum:'2000-01-02',sex:'W',email:'neu@example.org',strasse:'Neue Straße 2'},vereine:[{name:'Testverein',abk:'TV'}]},{person:{name:'Test',vorname:'Berta',geburtsdatum:'2001-03-04',sex:'W'},vereine:[]}]};
function preview(req){
 const rows=req.document.personen.map((input,index)=>({index,input,status:index?'NEU':'ABWEICHEND',candidates:index?[]:[{id:10,person:{...input.person,email:'alt@example.org',strasse:'Alte Straße 1'},vereine:'TV'}],decision:req.decisions.find(d=>d.index===index)??{index,action:index?'CREATE':'USE',personId:index?null:10,fields:null,confirmDuplicate:false,assignEvent:true,role:null},differences:[],newMemberships:0,existingMemberships:0,existingParticipant:false,warnings:[],errors:[]}));
 const summary={total:rows.length,created:rows.filter(r=>r.decision.action==='CREATE').length,used:rows.filter(r=>r.decision.action==='USE').length,updated:rows.filter(r=>r.decision.action==='UPDATE').length,completed:0,newMemberships:0,existingMemberships:0,skipped:rows.filter(r=>r.decision.action==='SKIP').length,errors:0,unresolved:0,newParticipants:rows.filter(r=>r.decision.assignEvent&&r.decision.action!=='SKIP').length,existingParticipants:0,excludedParticipants:rows.filter(r=>!r.decision.assignEvent).length,warnings:0};
 return {previewId:`p${previews.length}`,rows,event:req.eventId?{id:5,name:'Testfahrt',kjfpAktiv:true,fahrtenAktiv:true}:null,summary,executable:true};
}
try{
 const page=await browser.newPage({viewport:{width:1500,height:1000}});const errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/api/**',async route=>{
  const path=new URL(route.request().url()).pathname;
  if(!path.startsWith('/api/'))return route.continue();
  if(path.endsWith('/veranstaltungen'))return route.fulfill({json:[{id:5,name:'Testfahrt',kjfpAktiv:true,fahrtenAktiv:true}]});
  if(path.endsWith('/preview')){const req=route.request().postDataJSON();previews.push(req);return route.fulfill({json:preview(req)});}
  if(path.endsWith('/execute')){executions++;await new Promise(r=>setTimeout(r,200));const p=preview(previews.at(-1));return route.fulfill({json:{summary:p.summary,rows:p.rows}});}
  return route.fulfill({json:[]});
 });
 await page.goto(process.env.TEST_URL||'http://127.0.0.1:5177/tests/member-json/index.html');
 const open=async()=>{await page.getByRole('button',{name:'Import öffnen'}).click();};
 const file=async value=>page.locator('input[type=file]').setInputFiles({name:'personen.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify(value))});
 const next=async()=>{await page.getByRole('button',{name:'Weiter',exact:true}).click();};
 const action=async row=>page.locator(`[aria-label="Importaktion Zeile ${row}"]`).getByRole('combobox');
 await open();await file({format:'other',version:2,personen:[]});await page.getByText(/Erwartet wird eine KanuControl-Personen-Datei/).waitFor();assert.equal(executions,0);
 await file(input);await next();await page.getByText('Analyse abgeschlossen.',{exact:false}).waitFor();await page.getByRole('button',{name:'Abbrechen',exact:true}).click();assert.equal(executions,0);
 await open();await file(input);await next();await next();
 await (await action(1)).click();await page.getByRole('option',{name:'Aktualisieren',exact:true}).click();
 await page.getByRole('button',{name:'Feldvergleich',exact:true}).click();
 await page.getByRole('checkbox',{name:'E-Mail übernehmen',exact:true}).uncheck();
 await page.getByRole('button',{name:'Schließen',exact:true}).click();
 await page.getByRole('button',{name:'Zurück',exact:true}).click();await next();assert.equal(await (await action(1)).innerText(),'Aktualisieren');
 await next();
 const last=previews.at(-1);assert.equal(last.decisions[0].action,'UPDATE');assert.equal(last.decisions[0].fields.includes('email'),false);assert.equal(last.memberships,false);
 await page.getByRole('combobox',{name:'Standardrolle'}).click();await page.getByRole('option',{name:'Mitarbeiter',exact:true}).click();
 await page.locator('tbody tr').nth(1).getByRole('checkbox',{name:'Zuordnen'}).uncheck();
 await next();await page.getByRole('button',{name:'Import durchführen',exact:true}).waitFor();
 assert.equal(previews.at(-1).decisions[1].assignEvent,false);assert.equal(previews.at(-1).decisions[0].role,'M');assert.equal(executions,0);
 await page.getByRole('button',{name:'Import durchführen',exact:true}).dblclick();await page.getByText('Import erfolgreich abgeschlossen.').waitFor();assert.equal(executions,1);assert.equal(await page.locator('#imports').textContent(),'1');
 const download=page.waitForEvent('download');await page.getByRole('button',{name:'Ergebnis als CSV exportieren'}).click();assert.equal((await download).suggestedFilename(),'importergebnis.csv');
 await page.getByRole('button',{name:'Schließen',exact:true}).click();
 await page.setViewportSize({width:375,height:850});await open();await file(input);await next();await next();
 assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await page.screenshot({path:'/tmp/kc-json-import-mobile.png',fullPage:true});
 await page.getByRole('button',{name:'Abbrechen',exact:true}).click();
 await page.setViewportSize({width:1500,height:1000});await open();await file({...input,personen:Array.from({length:60},(_,i)=>({person:{name:`Test ${i}`,vorname:'Person',geburtsdatum:'2000-01-02',sex:'W'},vereine:[]}))});await next();
 await page.locator('tbody tr').nth(24).waitFor();assert.equal(await page.locator('tbody tr').count(),25);await page.getByRole('textbox',{name:'Personen durchsuchen'}).fill('Test 59');await page.getByText('Test 59',{exact:true}).waitFor();assert.equal(await page.locator('tbody tr').count(),1);
 assert.deepEqual(errors,[]);console.log('PASS: invalid JSON version, analysis without writes, cancellation, field selection, retained back navigation decisions, participant-only default, per-person event exclusion, roles, execute once, CSV result download, pagination/search, 375px layout');
}finally{await browser.close();}
