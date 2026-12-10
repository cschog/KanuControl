const assert=require('node:assert/strict');
const {chromium}=require(process.env.KC_PLAYWRIGHT_MODULE||'playwright');
(async()=>{const browser=await chromium.launch({headless:true,channel:'chrome'});try{
 const page=await browser.newPage({viewport:{width:1280,height:1000}});const errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.goto('http://127.0.0.1:18769/test?pufferkonflikt');await page.getByRole('button',{name:'Ändern',exact:true}).click();
 // Den Beginn über den echten MUI-DatePicker verschieben; die Dauer bleibt zwei Nächte.
 await page.getByRole('button',{name:/Choose date/}).first().click();
 await page.getByRole('gridcell',{name:'17',exact:true}).click();
 assert.equal(await page.evaluate(()=>window.__saveCalls.length),0);
 await page.getByLabel('Sperre vor Anreise',{exact:true}).fill('12');await page.getByRole('button',{name:'Speichern',exact:true}).click();
 await page.getByRole('dialog').waitFor();assert.equal(await page.evaluate(()=>window.__saveCalls.length),0);
 await page.getByRole('button',{name:'Abbrechen',exact:true}).last().click();assert.equal(await page.evaluate(()=>window.__saveCalls.length),0);
 await page.getByRole('button',{name:'Speichern',exact:true}).click();await page.getByRole('button',{name:'Sperre überschreiben und speichern'}).click();
 await page.waitForFunction(()=>window.__saveCalls.length===1);const payload=await page.evaluate(()=>window.__saveCalls[0]);assert.equal(payload.pufferFreigabe,'bestaetigt');assert.equal(payload.pufferVorStunden,12);assert.equal(payload.anreise,'2027-06-17T16:00:00');assert.equal(payload.abreise,'2027-06-19T14:00:00');
 console.log('PASS manuelle Buchung: Abbrechen schreibt nichts, ausdrückliche Bestätigung sendet Freigabe.');
 await page.goto('http://127.0.0.1:18769/test?verwaltung');await page.getByLabel('Vor der Buchung',{exact:true}).waitFor();
 assert.equal(await page.getByLabel('Vor der Buchung',{exact:true}).inputValue(),'1');assert.equal(await page.getByLabel('Nach der Buchung',{exact:true}).inputValue(),'2');
 await page.getByLabel('Vorhandene zukünftige Buchungen',{exact:true}).click();await page.getByRole('option',{name:'Auf ausgewählte zukünftige Buchungen anwenden'}).click();
 await page.getByLabel(/2027-001 ·/).check();await page.getByRole('button',{name:'Änderungen prüfen'}).click();await page.getByRole('dialog').waitFor();
 assert.equal(await page.evaluate(()=>window.__pufferSaves.length),0);assert.deepEqual(await page.evaluate(()=>window.__pufferPreview.buchungIds),[1]);
 await page.getByRole('button',{name:'Abbrechen',exact:true}).click();assert.equal(await page.evaluate(()=>window.__pufferSaves.length),0);
 await page.getByRole('button',{name:'Änderungen prüfen'}).click();await page.getByRole('button',{name:'Trotz Konflikten übernehmen'}).click();await page.waitForFunction(()=>window.__pufferSaves.length===1);
 const saved=await page.evaluate(()=>window.__pufferSaves[0]);assert.equal(saved.pruefsumme,'puffer-plan');assert.equal(saved.vorStunden,24);assert.equal(saved.nachStunden,48);assert.equal(saved.auswahl,'AUSWAHL');
 console.log('PASS Stunden-/Tage-Vorgaben, gezielte Auswahl, Konfliktvorschau und bestätigte Übernahme.');
 for(const width of [390,1280]){await page.setViewportSize({width,height:1000});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:`/private/tmp/kc-buchungspuffer-${width}.png`,fullPage:true});}
 assert.deepEqual(errors,[]);console.log('PASS mobile und Desktopdarstellung ohne horizontales Scrollen oder Browserfehler.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
