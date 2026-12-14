// Run from kanucontrolClient so its installed Playwright package is available.
// This collector never writes payloads, tokens, cookies, full URLs or auth state.
import { createRequire } from 'node:module';
import { createInterface } from 'node:readline/promises';
import { writeFile } from 'node:fs/promises';
import { resolve } from 'node:path';
const require = createRequire(resolve(process.cwd(), 'package.json'));
const { chromium } = require('@playwright/test');
const url = new URL(process.argv[2] || '');
if (!['test.kanucontrol.de', 'localhost', '127.0.0.1'].includes(url.hostname)) throw new Error('Only TEST or localhost allowed');
const output = resolve(process.argv[3] || '/tmp/kc-save-measurements.json');
const browser = await chromium.launch({headless:false,...(process.env.CHROME_PATH ? {executablePath:process.env.CHROME_PATH} : {})});
const context = await browser.newContext();
const page = await context.newPage();
const input = createInterface({input:process.stdin,output:process.stdout});
const samples=[];
let active=null;
const pending=new Set();
await page.route('**/api/**', route => {
  if (active && new URL(route.request().url()).origin === url.origin)
    return route.continue({headers:{...route.request().headers(),'X-KC-Action-Id':route.request().headers()['x-kc-action-id'] || active.id}});
  return route.continue();
});
page.on('requestfinished', request => {
  const sample=active;
  if(!sample || new URL(request.url()).origin!==url.origin) return;
  const task=(async()=>{
    const response=await request.response();
    const timing=request.timing();
    const sizes=await request.sizes().catch(()=>null);
    sample.requests.push({method:request.method(),route:new URL(request.url()).pathname.replace(/\/\d+(?=\/|$)/g,'/:id'),
      status:response?.status(),actionId:request.headers()['x-kc-action-id'],id:await response?.headerValue('x-kc-perf-id'),
      offsetMs:timing.startTime-sample.epochStart,durationMs:timing.responseEnd,
      ttfbMs:timing.responseStart>=0 && timing.requestStart>=0 ? timing.responseStart-timing.requestStart : null,sizes});
  })();
  pending.add(task);task.finally(()=>pending.delete(task));
});
page.on('requestfailed', request => {if(active) active.failedRequests++;});
try {
  await page.goto(url.href);
  console.log('In TEST anmelden und synthetische Veranstaltung öffnen. Keine echten Geschäftsdaten verwenden.');
  for (;;) {
    const label=(await input.question('Fall/Iteration eingeben (unchanged, name, draft, leader-plus-four-staff), leer = Ende. Vorher Bearbeiten und Änderung vorbereiten: ')).trim();
    if(!label)break;
    if(!/^(unchanged|name|draft|leader-plus-four-staff)(-\d+)?$/.test(label))continue;
    const save=page.getByRole('button',{name:'Speichern',exact:true});
    await save.waitFor({state:'visible'});
    active={id:crypto.randomUUID(),case:label,epochStart:Date.now(),requests:[],failedRequests:0,uiComplete:false};
    const sample=active;
    const start=performance.now();
    try {
      await save.click();
      await save.waitFor({state:'hidden',timeout:30000});
      await page.getByRole('button',{name:'Ändern',exact:true}).waitFor({state:'visible',timeout:30000});
      await page.evaluate(()=>new Promise(resolve=>requestAnimationFrame(()=>requestAnimationFrame(resolve))));
      sample.uiComplete=true;
    } catch {sample.failure='UI completion condition not reached within timeout';}
    sample.actionMs=performance.now()-start;
    // Drain already completed request callbacks; no arbitrary network-idle assumption.
    await Promise.allSettled([...pending]);
    active=null;
    sample.requests.sort((a,b)=>a.offsetMs-b.offsetMs);
    samples.push(sample);
    await writeFile(output,JSON.stringify({conditions:'manual TEST UI, headed Chrome, fresh context, no throttling',samples},null,2));
    console.log(JSON.stringify({case:sample.case,actionMs:sample.actionMs,uiComplete:sample.uiComplete,requests:sample.requests.length,output}));
  }
} finally {input.close();await browser.close();}
