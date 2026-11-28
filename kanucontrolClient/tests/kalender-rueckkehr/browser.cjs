const assert=require('node:assert/strict');const{chromium}=require(process.env.KC_PLAYWRIGHT_MODULE||'playwright');
(async()=>{const browser=await chromium.launch({headless:true,channel:'chrome'});try{const page=await browser.newPage({viewport:{width:1280,height:800}});const errors=[];page.on('pageerror',e=>errors.push(e.message));
 async function status(label){await page.getByRole('combobox',{name:/^Status/}).click();await page.getByRole('option',{name:label,exact:true}).click();}
 for(const [width,internal]of [[1280,false],[390,true]]){
  await page.setViewportSize({width,height:800});await page.goto('http://127.0.0.1:18772/test'+(internal?'?intern':''));
  await page.getByTestId('liste').waitFor();assert.equal((await page.getByTestId('liste').innerText()).trim(),'ABRECHENBAR');await status('Bestätigt');
  await page.getByRole('tab',{name:'Kalender',exact:true}).click();assert.match(await page.getByRole('combobox',{name:/^Status/}).innerText(),/Alle Status/);
  for(let i=0;i<24&&!(await page.getByText('Juni 2027',{exact:true}).isVisible());i++)await page.getByRole('button',{name:'Nächster Monat',exact:true}).click();await page.getByText('Juni 2027',{exact:true}).waitFor();
  const buchung=page.locator('button[aria-label^="Buchung 2027-2"]:visible').first();await buchung.scrollIntoViewIfNeeded();
  const tag=page.locator('[data-kalendertag="2027-06-14"]:visible');const offset=await tag.evaluate(el=>el.getBoundingClientRect().top);
  await buchung.click();await page.getByRole('heading',{name:'Buchung 2027-2',exact:true}).waitFor();await page.getByRole('button',{name:'Zurück zum Kalender',exact:true}).click();
  await page.getByText('Juni 2027',{exact:true}).waitFor();await page.waitForTimeout(250);const restored=await tag.evaluate(el=>el.getBoundingClientRect().top);assert.ok(Math.abs(restored-offset)<3,`Scrollposition ${width}: ${offset} -> ${restored}`);
  await page.getByRole('tab',{name:'Liste',exact:true}).click();assert.equal((await page.getByTestId('liste').innerText()).trim(),'BESTAETIGT');assert.match(await page.getByRole('combobox',{name:/^Status/}).innerText(),/Bestätigt/);
  await page.getByRole('tab',{name:'Kalender',exact:true}).click();await status('Reserviert');await page.getByRole('tab',{name:'Liste',exact:true}).click();await page.getByRole('tab',{name:'Kalender',exact:true}).click();assert.match(await page.getByRole('combobox',{name:/^Status/}).innerText(),/Alle Status/);
  console.log('PASS KC',width,'px: Monat und Tagesposition bleiben; Kalender startet mit allen Status, Listenfilter bleibt erhalten.');
 }
 await page.setViewportSize({width:1100,height:900});await page.goto('http://127.0.0.1:18772/homepage');await page.getByText('Aktuelle Belegung aus KC.',{exact:true}).waitFor();const days=page.locator('.kc-calendar-day');assert.equal(await days.count(),3);
 for(let i=0;i<3;i++)assert.equal(await days.nth(i).locator('.kc-calendar-occupancy').filter({has:page.locator('small',{hasText:/^Gesperrt$/})}).count(),1);
 assert.equal(await days.nth(0).locator('[data-status="GESPERRT"]').count(),1);assert.equal(await days.nth(1).locator('[data-status="GESPERRT"]').count(),1);assert.equal(await days.nth(2).locator('.kc-calendar-track [data-status="GESPERRT"]').count(),2);
 await days.first().click();assert.equal(await page.locator('.kc-calendar-details li').count(),3);assert.match(await page.locator('.kc-calendar-details').innerText(),/2027-006/);
 await page.screenshot({path:'/private/tmp/kc-homepage-ein-sperrbalken.png',fullPage:true});assert.deepEqual(errors,[]);console.log('PASS Homepage: ein Sperrbalken je Tag, freie Lücken bleiben, Originaldetails sind erhalten.');
}finally{await browser.close();}})().catch(e=>{console.error(e);process.exitCode=1;});
