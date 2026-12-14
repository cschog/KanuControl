import assert from 'node:assert/strict';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright');
const browser=await chromium.launch({headless:true,...(process.env.CHROME_PATH?{executablePath:process.env.CHROME_PATH}:{})});
try {
 const page=await browser.newPage();const headers=[];const errors=[];
 page.on('pageerror',e=>errors.push(e.message));
 await page.route('**/api/**',async route=>{if(!new URL(route.request().url()).pathname.startsWith('/api/'))return route.continue();headers.push(route.request().headers()['x-kc-action-id']);await route.fulfill({json:{data:{id:42},warnings:[]}});});
 await page.goto(process.env.TEST_URL||'http://127.0.0.1:5177/tests/save-measurement/index.html');
 await page.getByRole('button',{name:'Measure save'}).click();await page.getByText('done',{exact:true}).waitFor();
 const enabled=await page.evaluate(()=>window.perfEnabled);
 if(enabled){
  await page.waitForFunction(()=>performance.getEntriesByName('kc-kjfp-save').length===1);
  assert.equal(headers.length,3); assert.ok(headers[0]);assert.equal(new Set(headers).size,1);
  const detail=await page.evaluate(()=>performance.getEntriesByName('kc-kjfp-save')[0].detail);
  assert.equal(detail.id,headers[0]);assert.equal(detail.handlerCompleted,true);assert.equal(detail.paintObserved,true);
  assert.ok(detail.phases.update>=0);assert.ok(detail.phases.reloads>=0);assert.ok(detail.durationMs>=detail.phases.update);
  assert.doesNotMatch(JSON.stringify(detail),/SYNTHETIC|Authorization|Bearer/);
 }else{assert.deepEqual(headers,[undefined,undefined,undefined]);assert.equal(await page.evaluate(()=>performance.getEntriesByName('kc-kjfp-save').length),0);}
 assert.equal(await page.evaluate(()=>window.activePerf()),undefined);assert.deepEqual(errors,[]);
 console.log(`PASS save diagnostics ${enabled?'enabled: correlated PUT/GETs, phase/paint metrics, no payload':'disabled: no headers or metrics'}`);
}finally{await browser.close();}
