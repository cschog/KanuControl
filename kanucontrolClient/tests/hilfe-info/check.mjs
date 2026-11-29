import assert from 'node:assert/strict';
import { readFileSync, mkdirSync, existsSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || 'playwright');
const pages = [
 ['📢 Was ist neu?', 'Was ist neu?', 'releases/releases.md'],
 ['Hilfeübersicht','Hilfeübersicht','bedienungsanleitung.md'],
 ['Bedienungsanleitung KJFP','Bedienungsanleitung KJFP','bedienungsanleitung-kjfp.md'],
 ['Bedienungsanleitung Vermietung','Bedienungsanleitung Vermietung','bedienungsanleitung-vermietung.md'],
 ['Bedienungsanleitung Fahrten','Bedienungsanleitung Fahrten','bedienungsanleitung-fahrten.md'],
 ['Homepage-Anbindung','Homepage-Anbindung','homepage-anbindung.md'],
 ['🔒 Datenschutz','Datenschutz','datenschutz.md'],
 ['⚖️ Impressum','Impressum','impressum.md'],
 ['ℹ️ Über KanuControl','Über KanuControl','about.md'],
];
const projectRoot=fileURLToPath(new URL('../../../',import.meta.url));
const publicRoot=resolve(projectRoot,'kanucontrolClient/public');
const sourceFiles=[resolve(projectRoot,'README.md'),...pages.map(([, ,file])=>resolve(publicRoot,'info',file))];
const headingIds=file=>{
 let fenced=false;const result=new Set();
 for(const line of readFileSync(file,'utf8').split('\n')){
  if(line.trimStart().startsWith('```')){fenced=!fenced;continue;}
  if(fenced||!/^#{1,6} /.test(line))continue;
  result.add(line.replace(/^#+\s+/,'').replace(/ß/g,'ss').normalize('NFKD').replace(/\p{M}/gu,'').toLowerCase().replace(/[^a-z0-9]+/g,'-').replace(/^-|-$/g,''));
 }
 return result;
};
let linkCount=0;
for(const file of sourceFiles){
 for(const [,href] of readFileSync(file,'utf8').matchAll(/(?<!!)\[[^\]]*\]\(([^\s)]+)\)/g)){
  if(/^[a-z][a-z0-9+.-]*:/i.test(href))continue;
  const [path,fragment]=href.split('#');
  const target=path.startsWith('/info/')?resolve(publicRoot,decodeURIComponent(path.slice(1))):path?resolve(dirname(file),decodeURIComponent(path)):file;
  assert.ok(existsSync(target),`${file}: fehlendes Ziel ${href}`);
  if(fragment&&target.endsWith('.md'))assert.ok(headingIds(target).has(decodeURIComponent(fragment)),`${file}: fehlender Anker ${href}`);
  linkCount++;
 }
}
console.log(`PASS Hilfe: ${linkCount} interne Links und Überschriftsanker`);
const browser = await chromium.launch({ headless: true });
const output='/tmp/kanucontrol-hilfe-info';mkdirSync(output,{recursive:true});
try {
 for(const width of [375,1280]) {
  const page=await browser.newPage({viewport:{width,height:900}}), errors=[];
  page.on('pageerror',e=>errors.push(e.message));
  await page.goto(process.env.TEST_URL||'http://127.0.0.1:5181/tests/hilfe-info/index.html');
  for(const [menu,title,file] of pages) {
   await page.getByRole('button',{name:'Hilfe öffnen',exact:true}).click();
   await page.getByText(menu,{exact:true}).click();
   const dialog=page.getByRole('dialog',{name:title,exact:true});
   await dialog.locator('h1').first().waitFor();
   const text=readFileSync(new URL(`../../public/info/${file}`,import.meta.url),'utf8');
   assert.equal(await dialog.locator('h1').first().innerText(),text.match(/^# (.+)$/m)[1]);
   assert.ok((await dialog.innerText()).includes(text.match(/\b\d{1,2}\. [A-Za-zÄÖÜäöüß]+ \d{4}/)[0]));
   assert.equal(await dialog.getByText('Die Hilfe konnte nicht geladen werden.',{exact:false}).count(),0);
   const sizes=await dialog.evaluate(el=>({width:el.clientWidth,scroll:el.scrollWidth,viewport:innerWidth}));
   assert.ok(sizes.scroll<=sizes.width+1&&sizes.width<=sizes.viewport,`${width}: ${title} ${JSON.stringify(sizes)}`);
   await page.screenshot({path:`${output}/${width}-${file.replaceAll('/','-')}.png`,animations:'disabled'});
   await dialog.getByRole('button',{name:'Hilfe schließen'}).click();
  }
  // Follow a real link between the help files, including the heading fragment.
  await page.getByRole('button',{name:'Hilfe öffnen',exact:true}).click();
  await page.getByText('Hilfeübersicht',{exact:true}).click();
  await page.getByRole('dialog',{name:'Hilfeübersicht',exact:true}).getByRole('link',{name:'KJFP-Anleitung',exact:true}).click();
  const kjfp=page.getByRole('dialog',{name:'Bedienungsanleitung KJFP',exact:true});
  await kjfp.getByRole('heading',{name:'Fehler beheben und zurückkehren',exact:true}).waitFor();
  await page.waitForFunction(()=>document.getElementById('fehler-beheben-und-zuruckkehren')?.getBoundingClientRect().top<300);
  assert.deepEqual(errors,[]);await page.close();
  console.log(`PASS Hilfe & Info ${width}px: alle neun Seiten, Menü, interne Navigation und Layout`);
 }
} finally { await browser.close(); }
