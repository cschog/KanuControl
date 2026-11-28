const assert=require('node:assert/strict');const {chromium}=require(process.env.KC_PLAYWRIGHT_MODULE||'playwright');
(async()=>{const browser=await chromium.launch({headless:true,channel:'chrome'});try{const page=await browser.newPage({viewport:{width:1280,height:1100}});const errors=[];page.on('pageerror',e=>errors.push(e.message));await page.goto('http://127.0.0.1:18771/test');
 for(let i=0;i<24&&!(await page.getByText('Juni 2027',{exact:true}).isVisible());i++)await page.getByRole('button',{name:'Nächster Monat',exact:true}).click();
 await page.getByText('Juni 2027',{exact:true}).waitFor();
 const sperren=page.locator('button[aria-label^="Bootshaus: Gesperrt"]:visible');await sperren.first().waitFor();assert.equal(await sperren.count(),2);
 assert.match(await sperren.first().getAttribute('aria-label'),/14:00–24:00/);assert.match(await sperren.nth(1).getAttribute('aria-label'),/00:00–16:00/);
 await sperren.first().click();const dialog=page.getByRole('dialog');assert.match(await dialog.innerText(),/nach 2027-006/);assert.match(await dialog.innerText(),/vor 2027-007/);assert.match(await dialog.innerText(),/2 zusammengefasste Sperrzeiten/);await page.getByRole('button',{name:'Schließen',exact:true}).click();
 assert.equal(await page.getByText('Ausgewählter Zeitraum:',{exact:false}).count(),0);
 const buchung=page.getByRole('button',{name:/^Buchung 2027-006/}).first();await buchung.focus();await page.keyboard.press('Enter');assert.deepEqual(await page.evaluate(()=>window.__selected),[6]);assert.equal(await page.getByText('Beginn:',{exact:false}).count(),0);
 assert.equal(await page.getByRole('button',{name:/^Buchung 2027-008/}).count(),1);
 for(const width of [1280,390]){await page.setViewportSize({width,height:1100});assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);await page.screenshot({path:`/private/tmp/kc-kalender-balken-${width}.png`,fullPage:true});}
 await page.setViewportSize({width:1280,height:1100});await page.getByRole('button',{name:'22',exact:true}).click();await page.getByRole('button',{name:'23',exact:true}).click();await page.getByRole('button',{name:'Buchung für Zeitraum anlegen',exact:true}).click();assert.deepEqual(await page.evaluate(()=>window.__ranges),[['2027-06-22','2027-06-23']]);
 assert.deepEqual(errors,[]);console.log('PASS Tagesanteile, vereinigte Sperren mit beiden Gründen, Buchung per Tastatur, Mitternachtsgrenze und Darstellung bei 1280/390 Pixel.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
