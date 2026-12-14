import assert from 'node:assert/strict';
import {fileURLToPath} from 'node:url';
import {createServer} from 'vite';
import {chromium} from '@playwright/test';
const root=fileURLToPath(new URL('../..',import.meta.url));
const entry=`import keycloak from 'virtual:keycloak';import api from '@/core/api/client/apiClient';import {getMietbereiche} from '@/vermietung/api/mietbereichApi';import {getMietbereichRabatte} from '@/vermietung/api/mietbereichRabattApi';import {getMietobjekte} from '@/vermietung/api/mietobjektApi';import {getBuchungen} from '@/vermietung/api/buchungApi';window.test={keycloak,api,getMietbereiche,getMietbereichRabatte,getMietobjekte,getBuchungen};`;
const server=await createServer({configFile:false,root,cacheDir:'/tmp/kc-stamm-cache-vite',resolve:{alias:{'@':root+'/src'}},server:{host:'127.0.0.1',port:18777,strictPort:true},plugins:[{name:'fixture',enforce:'pre',resolveId(id){if(id.startsWith('virtual:'))return '\0'+id;},load(id){if(id==='\0virtual:entry')return entry;if(id==='\0virtual:keycloak')return `export default {authenticated:true,token:'fixture',tokenParsed:{sub:'user',tenant:'club_a',sid:'session1'},updateToken:async()=>false};`;},transform(code,id){if(id.includes('/src/'))return code.replaceAll('"@/core/auth/keycloak"','"virtual:keycloak"').replaceAll("'@/core/auth/keycloak'","'virtual:keycloak'");},configureServer(s){s.middlewares.use((req,res,next)=>{if(req.url==='/test'){res.setHeader('Content-Type','text/html');res.end('<div></div><script type="module" src="/@id/virtual:entry"></script>');}else next();});}}]});
let browser;
try{
 await server.listen();browser=await chromium.launch({channel:'chrome'});const page=await browser.newPage();const calls=new Map();let fail=false,held,hold=false;const errors=[];page.on('pageerror',e=>errors.push(e.message));
 await page.route(url=>url.pathname.startsWith('/api/'),async route=>{const req=route.request(),key=req.method()+' '+new URL(req.url()).pathname;calls.set(key,(calls.get(key)||0)+1);if(hold&&req.method()==='GET'){held=route;return;}await route.fulfill({status:fail?500:200,contentType:'application/json',body:JSON.stringify(fail?{message:'Testfehler'}:{data:[{id:1,bezeichnung:'Original'}],warnings:[]})});});
 await page.goto('http://127.0.0.1:18777/test');await page.waitForFunction(()=>window.test);
 const count=()=>calls.get('GET /api/vermietung/objekte/1/bereiche')||0;
 await page.evaluate(async()=>{const t=window.test;const [a,b]=await Promise.all([t.getMietbereiche(1),t.getMietbereiche(1)]);a[0].bezeichnung='lokal';if(b[0].bezeichnung!=='Original')throw Error('Referenz geteilt');await t.getMietbereiche(1);});assert.equal(count(),1);
 await page.evaluate(()=>window.test.api.put('/vermietung/objekte/1/bereiche/1',{}));await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),2);
 await page.evaluate(()=>window.test.api.put('/vermietung/buchungen/1',{}));await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),2,'Buchungen leeren keine Stammdaten');
 await page.evaluate(async()=>{await window.test.getBuchungen();await window.test.getBuchungen();});assert.equal(calls.get('GET /api/vermietung/buchungen'),2);
 await page.evaluate(()=>{window.test.keycloak.tokenParsed.tenant='club_b';});await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),3);
 await page.evaluate(()=>{window.test.keycloak.tokenParsed.sid='session2';});await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),4);
 await page.evaluate(()=>{const original=Date.now;Date.now=()=>original()+31000;});await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),5);
 await page.evaluate(()=>window.test.api.put('/vermietung/objekte/1/bereiche/1',{}));fail=true;await page.evaluate(()=>window.test.getMietbereiche(1).catch(()=>null));fail=false;await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),7,'Fehler werden nicht gecacht');
 await page.evaluate(()=>window.test.api.put('/vermietung/objekte/1/bereiche/1',{}));hold=true;await page.evaluate(()=>{window.waiting=window.test.getMietbereiche(1);});
 await page.waitForTimeout(100);assert.ok(held);await page.evaluate(()=>window.test.api.put('/vermietung/objekte/1/bereiche/1',{}));hold=false;await held.fulfill({contentType:'application/json',body:JSON.stringify({data:[{id:1,bezeichnung:'Veraltet'}],warnings:[]})});await page.evaluate(()=>window.waiting);await page.evaluate(()=>window.test.getMietbereiche(1));assert.equal(count(),9,'Antwort vor Änderung darf Cache nicht wieder füllen');
 assert.deepEqual(errors,[]);console.log('PASS Cache: parallele Anfragen, Kopien, Invalidierung, getrennte Mandanten/Sitzungen, Ablauf, Fehler und veraltete Antworten. Buchungen bleiben ungecacht.');
}finally{await browser?.close();await server.close();}
