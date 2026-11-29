import assert from 'node:assert/strict';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true});
try {
 const page=await browser.newPage({viewport:{width:1100,height:950}}), errors=[]; page.on('pageerror',e=>errors.push(e.message));
 let meta=null, uploads=0, deletes=0, fail=false, conflict=false;
 // A small valid one-page PDF; server tests separately verify parsing and multi-page append.
 const pdf=Buffer.from('%PDF-1.4\n1 0 obj<</Type/Catalog/Pages 2 0 R>>endobj\n2 0 obj<</Type/Pages/Kids[3 0 R]/Count 1>>endobj\n3 0 obj<</Type/Page/Parent 2 0 R/MediaBox[0 0 300 400]>>endobj\ntrailer<</Root 1 0 R>>\n%%EOF');
 await page.route('**/api/**',async r=>{
  const req=r.request(),url=new URL(req.url()),method=req.method();
  if(!url.pathname.startsWith("/api/"))return r.continue();
  if(url.pathname.endsWith('/pdf'))return r.fulfill({contentType:'application/pdf',body:pdf});
  if(url.pathname==='/api/veranstaltungen/43/programm')return r.fulfill({json:null});
  if(url.pathname!='/api/veranstaltungen/42/programm')throw new Error('Unexpected '+url.pathname);
  if(method==='PUT'){
   uploads++;const data=req.postDataBuffer().toString();assert.match(data,/name="file"; filename="(Programm|Neu|Fehler)\.pdf"/);
   if(meta)assert.ok(data.includes(meta.version));
   if(fail){fail=false;return r.fulfill({status:400,json:{message:'Die Datei ist keine lesbare, unverschlüsselte PDF.'}});}
   if(conflict){conflict=false;return r.fulfill({status:409,json:{message:'Das Programm wurde zwischenzeitlich geändert. Bitte neu laden.'}});}
   const name=data.match(/filename="([^"]+)"/)[1];meta={dateiname:name,dateigroesse:pdf.length,seiten:1,version:'v'+uploads};
  }
  if(method==='DELETE'){assert.equal(url.searchParams.get('version'),meta.version);deletes++;meta=null;return r.fulfill({status:204});}
  return r.fulfill({json:meta});
 });
 const url=process.env.TEST_URL||'http://127.0.0.1:5182/tests/veranstaltung-programm/index.html';
 const open=()=>page.getByRole('button',{name:'Abschlussbericht / Programm (PDF)',exact:true}).click();
 const choose=name=>page.getByLabel('Programm-PDF auswählen').setInputFiles({name,mimeType:'application/pdf',buffer:pdf});
 await page.goto(url);await open();await page.getByText('Noch kein Programm-PDF vorhanden.',{exact:true}).waitFor();
 await choose('falsch.txt');await page.getByRole('alert').filter({hasText:'Bitte eine PDF-Datei'}).waitFor();assert.equal(uploads,0);
 fail=true;await choose('Fehler.pdf');await page.getByText('Die Datei ist keine lesbare, unverschlüsselte PDF.',{exact:true}).waitFor();assert.equal(meta,null);
 await choose('Programm.pdf');await page.getByTitle('Programm-PDF: Programm.pdf').waitFor();
 let firstUrl=await page.getByTitle('Programm-PDF: Programm.pdf').getAttribute('src');assert.ok(firstUrl.startsWith('blob:'));
 const download=page.waitForEvent('download');await page.getByRole('link',{name:'PDF herunterladen',exact:true}).click();assert.equal((await download).suggestedFilename(),'Programm.pdf');
 await choose('Neu.pdf');let dialog=page.getByRole('dialog',{name:'Programm-PDF ersetzen'});await dialog.getByRole('button',{name:'Abbrechen',exact:true}).click();assert.equal(uploads,2);assert.equal(meta.dateiname,'Programm.pdf');
 conflict=true;await choose('Neu.pdf');await dialog.getByRole('button',{name:'Ersetzen',exact:true}).click();await page.getByRole('alert').filter({hasText:'zwischenzeitlich geändert'}).waitFor();assert.equal(meta.dateiname,'Programm.pdf');
 await page.getByRole('button',{name:'Neu laden',exact:true}).click();await page.getByTitle('Programm-PDF: Programm.pdf').waitFor();
 await choose('Neu.pdf');await dialog.getByRole('button',{name:'Ersetzen',exact:true}).click();await page.getByTitle('Programm-PDF: Neu.pdf').waitFor();assert.equal(meta.dateiname,'Neu.pdf');
 await page.getByRole('button',{name:'Programm entfernen',exact:true}).click();dialog=page.getByRole('dialog',{name:'Programm-PDF entfernen'});await dialog.getByRole('button',{name:'Abbrechen',exact:true}).click();assert.equal(deletes,0);
 for(const width of [1100,375]){await page.setViewportSize({width,height:950});await page.waitForTimeout(300);assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:`/tmp/kc-veranstaltung-programm-${width}.png`,fullPage:true});}
 await page.getByRole('button',{name:'Andere Veranstaltung',exact:true}).click();await open();await page.getByText('Noch kein Programm-PDF vorhanden.',{exact:true}).waitFor();assert.equal(await page.locator('iframe').count(),0);
 assert.equal(await page.evaluate(async url=>{try{await fetch(url);return false;}catch{return true;}},firstUrl),true);
 await page.goto(url+'?readonly');await open();await page.getByTitle('Programm-PDF: Neu.pdf').waitFor();assert.equal(await page.getByRole('button',{name:'Programm ersetzen',exact:true}).isDisabled(),true);
 await page.goto(url);await open();await page.getByTitle('Programm-PDF: Neu.pdf').waitFor();await page.getByRole('button',{name:'Programm entfernen',exact:true}).click();await page.getByRole('dialog',{name:'Programm-PDF entfernen'}).getByRole('button',{name:'Entfernen',exact:true}).click();await page.getByText('Noch kein Programm-PDF vorhanden.',{exact:true}).waitFor();assert.equal(deletes,1);assert.equal(await page.locator('iframe').count(),0);
 for (const width of [375,1100]) {
  await page.setViewportSize({width,height:667}); await page.emulateMedia({reducedMotion:'reduce'});
  await page.goto(url+'?scroll'); await open();
  await page.getByText('Noch kein Programm-PDF vorhanden.',{exact:true}).waitFor();
  await page.waitForFunction(()=>{const heading=[...document.querySelectorAll('button')].find(e=>e.textContent==='Abschlussbericht / Programm (PDF)');const top=heading?.getBoundingClientRect().top;return top>=0&&top<80;});
  const box=await page.getByRole('button',{name:'Programm hochladen',exact:true}).boundingBox();
  assert.ok(box.y>=0&&box.y+box.height<=667,`Upload nach Öffnen sichtbar bei ${width}px`);
 }
 assert.deepEqual(errors,[]);console.log('PASS Programm-PDF: Upload/Fehler/409, Vorschau/Download, Ersetzen/Entfernen mit MUI-Abbruch, Eventwechsel, URL-Freigabe, Nur-Lesen, automatisches Scrollen im Inhaltsbereich, 375/1100px.');
}finally{await browser.close();}
