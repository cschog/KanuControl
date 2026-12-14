import assert from 'node:assert/strict';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true,...(process.env.CHROME_PATH?{executablePath:process.env.CHROME_PATH}:{})});
try{
 const page=await browser.newPage({viewport:{width:1280,height:1000}});const errors=[],saves=[],stored=[],setup=[];
 page.on('pageerror',e=>errors.push(e.message));
 let fixture=null,failSave=false,prepares=0,slowRead=false;
 const state=()=>({environment:'test',version:'2.9.9',javaVersion:'21',tenant:'ekc_eschweilerkanuclub',writesEnabled:true,fixture,sources:[{id:4,name:'Ardèche 2026'}]});
 await page.route('**/api/**',async route=>{
  const req=route.request(),path=new URL(req.url()).pathname;if(!path.startsWith('/api/'))return route.continue();
  if(path==='/api/admin/performance/status')return route.fulfill({json:state()});
  if(path==='/api/admin/performance/fixture'){setup.push(req.postDataJSON());fixture={id:77,name:'[PERF-TEST] Ardeche 2026',staff:4};return route.fulfill({json:fixture});}
  if(path==='/api/admin/performance/prepare'){prepares++;return route.fulfill({json:{}});}
  if(path==='/api/admin/performance/runs'&&req.method()==='POST'){
   const body=req.postDataJSON();stored.push({id:`00000000-0000-0000-0000-${String(stored.length+1).padStart(12,'0')}`,format:'KC_ADMIN_PERF_V1',createdAt:new Date().toISOString(),origin:'test',conditions:'fixture',status:state(),...body});return route.fulfill({json:stored.at(-1)});
  }
  if(path==='/api/admin/performance/runs')return route.fulfill({json:stored.map(r=>({id:r.id,createdAt:r.createdAt,outcome:r.outcome,sampleCount:r.samples.length}))});
  if(path.startsWith('/api/admin/performance/runs/'))return route.fulfill({json:stored.find(r=>r.id===path.split('/').at(-1))});
  if(path==='/api/admin/performance/probe'&&!req.headers()['authorization'])return route.fulfill({status:401,body:'Unauthorized'});
  if(path==='/api/admin/performance/probe'||path==='/api/admin/performance/ping'||path==='/api/admin/performance/save'){
   const scenario=path.endsWith('/probe')?'READ':path.endsWith('/ping')?'AUTH':req.postDataJSON().scenario;
   if(scenario==='READ'&&slowRead)await new Promise(r=>setTimeout(r,300));
   if(!['READ','AUTH'].includes(scenario)){saves.push(scenario);if(failSave)return route.fulfill({status:409,json:{message:'Testkopie ist aktiv'}});}
   return route.fulfill({headers:{'x-kc-request-metrics':JSON.stringify({'server-total':[1,20,20],'jwt-decode':[1,1,1],'audit-register':[1,5,5],'mvc':[1,3,3]})},json:{id:crypto.randomUUID(),timestamp:new Date().toISOString(),scenario,backendMs:2,transactionMs:1,databaseMs:scenario==='AUTH'?null:0.2,sqlAvailable:!['READ','AUTH'].includes(scenario),timings:['READ','AUTH'].includes(scenario)?{}:{'jdbc-execute':[scenario==='UNCHANGED'?13:14,0.2,0.1],'jdbc-commit':[1,1.3,1.3]},fixtureId:scenario==='READ'?null:77,staff:4}});
  }
  if(path==='/api/veranstaltungen/aktiv')return route.fulfill({status:404,json:{}});
  return route.fulfill({json:[]});
 });
 await page.goto(process.env.TEST_URL||'http://127.0.0.1:5177/tests/admin-performance/index.html');
 await page.getByRole('button',{name:'Vergleich starten',exact:true}).click();
 await page.getByText('Messlauf dauerhaft gespeichert.',{exact:true}).waitFor();
 assert.equal(stored.length,1);assert.equal(stored[0].samples.length,21);assert.equal(stored[0].expectedTenant,'ekc_eschweilerkanuclub');assert.equal(stored[0].outcome,'COMPLETE');assert.equal(saves.length,0);
 await page.getByRole('button',{name:'Testkopie anlegen',exact:true}).click();
 await page.getByText(/Hauptleitung plus 4 Mitarbeiter/).waitFor();assert.deepEqual(setup,[{sourceId:4}]);
 await page.getByRole('checkbox',{name:'Echte Speichertests einschließen',exact:true}).check();
 assert.equal(await page.getByRole('button',{name:'Vergleich starten',exact:true}).isEnabled(),false);
 await page.getByRole('checkbox',{name:/Namen und Programmentwurf/}).check();
 await page.getByRole('button',{name:'Vergleich starten',exact:true}).click();
 await page.waitForFunction(()=>document.querySelector('[role="status"]')?.textContent==='Abgeschlossen');
 await page.getByText('Messlauf dauerhaft gespeichert.',{exact:true}).waitFor();
 assert.equal(stored.length,2);assert.equal(stored[1].samples.length,42);assert.equal(saves.length,24);assert.equal(prepares,1);
 assert.deepEqual([...new Set(saves)],['UNCHANGED','NAME','DRAFT']);
 // The persisted history is reloaded and can be compared after a fresh page visit.
 await page.reload();await page.getByRole('combobox',{name:'Messlauf anzeigen'}).click();await page.getByRole('option').last().click();await page.getByText(/Anzeige: test/).waitFor();
 const table=page.getByRole('table',{name:'Performance-Ergebnisse'});
 const historicRow=table.getByRole('row').filter({hasText:'Unverändert speichern'});
 assert.equal((await historicRow.getByRole('cell').allTextContents())[1],'7');
 assert.equal((await historicRow.getByRole('cell').allTextContents())[4],'2.0 ms');
 assert.equal((await historicRow.getByRole('cell').allTextContents())[6],'0.2 ms');
 assert.equal((await historicRow.getByRole('cell').allTextContents())[7],'13');
 assert.equal((await historicRow.getByRole('cell').allTextContents())[8],'1.3 ms');
 assert.equal(await page.getByRole('button',{name:'Ergebnis herunterladen'}).isEnabled(),true);
 await page.getByRole('combobox',{name:'Mit Messlauf vergleichen'}).click();await page.getByRole('option').last().click();await page.getByText(/Vergleich: test/).waitFor();
 await page.getByText('HTTP- und Serverphasen',{exact:true}).click();
 const phases=page.getByRole('table',{name:'HTTP-Serverphasen'});await phases.getByText('20.0 ms',{exact:true}).first().waitFor();
 assert.ok(stored[1].samples.some(s=>s.httpMeasurements.some(h=>h.serverTimings['audit-register']?.[1]===5)));
 assert.equal(stored[1].samples.find(s=>s.scenario==='TRANSPORT').backend,null);
 const download=page.waitForEvent('download');
 // Imported comparisons survive as a displayed baseline; local history needs no download.
 await page.getByRole('button',{name:'Vergleich starten',exact:true}).click();await page.getByText('Messlauf dauerhaft gespeichert.',{exact:true}).waitFor();await page.getByRole('button',{name:'Ergebnis herunterladen'}).click();
 const file=await download;assert.match(file.suggestedFilename(),/^kc-performance-test-/);
 const fs=await import('node:fs/promises');const imported=JSON.parse(await fs.readFile(await file.path(),'utf8'));imported.status.environment='dev';
 await page.locator('input[type=file]').setInputFiles({name:'dev-comparison.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify(imported))});
 await page.getByText(/Vergleich: dev/).waitFor();
 for(const width of [1280,375]){await page.setViewportSize({width,height:1000});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);}
 // Failed write phase persists the successful read subset as ERROR.
 failSave=true;await page.getByRole('checkbox',{name:'Echte Speichertests einschließen',exact:true}).check();await page.getByRole('checkbox',{name:/Namen und Programmentwurf/}).check();await page.getByRole('button',{name:'Vergleich starten',exact:true}).click();
 await page.getByText('Testkopie ist aktiv',{exact:true}).waitFor();await page.getByText('Messlauf dauerhaft gespeichert.',{exact:true}).waitFor();assert.equal(stored.at(-1).outcome,'ERROR');assert.equal(stored.at(-1).samples.length,21);
 slowRead=true;failSave=false;await page.getByRole('checkbox',{name:'Echte Speichertests einschließen',exact:true}).uncheck();
 await page.getByRole('button',{name:'Vergleich starten',exact:true}).click();await page.getByRole('button',{name:'Nach diesem Vorgang beenden',exact:true}).click();
 await page.getByText('Beendet nach dem laufenden Vorgang.',{exact:true}).waitFor();await page.getByText('Messlauf dauerhaft gespeichert.',{exact:true}).waitFor();assert.equal(stored.at(-1).outcome,'STOPPED');
 assert.deepEqual(errors,[]);console.log('PASS ADMIN performance: read-only default; explicit fixture copy; write acknowledgement; 7 measured samples/case; real reload calls; persistent history after refresh; export; partial error persistence; 375/1280px');
}finally{await browser.close();}
