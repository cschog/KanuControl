import assert from 'node:assert/strict';
import {readFile} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
import {createServer} from 'vite';
import {chromium} from '@playwright/test';

const root=fileURLToPath(new URL('../..',import.meta.url));
const mocks={
 context:`export const useVermietungContext=()=>({mietobjekt:null});`,
 puffer:`export const getBuchungspuffer=async()=>({automatisch:false,vorStunden:0,nachStunden:0});`,
 bereiche:`export const getMietbereiche=async()=>[];`,
 rabatte:`export const getMietbereichRabatte=async()=>[];`,
};
const replacements={
 '@/vermietung/context/VermietungContext':'context',
 '@/vermietung/api/buchungspufferApi':'puffer',
 '@/vermietung/api/mietbereichApi':'bereiche',
 '@/vermietung/api/mietbereichRabattApi':'rabatte',
};
const entry=`import React from 'react';
import {createRoot} from 'react-dom/client';
import {useBuchungForm} from '@/vermietung/hooks/useBuchungForm';
import {verschiebeMietende} from '@/core/utils/dateUtils';
const buchung={id:1,mietobjektId:7,mieterId:1,anreise:'2027-07-10T16:00:00',abreise:'2027-07-15T14:00:00',unbefristet:false,buchungsquelle:'DIREKT',status:'RESERVIERT',positionen:[],mietbereichIds:[],pufferVorStunden:0,pufferNachStunden:0};
window.shift=verschiebeMietende;
function App(){const model=useBuchungForm(location.search.includes('neu')?null:buchung);window.model=model;return React.createElement('pre',null,JSON.stringify(model.form));}
createRoot(document.getElementById('root')).render(React.createElement(React.StrictMode,null,React.createElement(App)));`;
const server=await createServer({configFile:false,root,cacheDir:'/private/tmp/kc-buchungszeitraum-vite',
 resolve:{alias:{'@':`${root}/src`}},server:{host:'127.0.0.1',port:18771,strictPort:true},
 plugins:[{name:'buchungszeitraum-test',enforce:'pre',
 resolveId(id){if(id.startsWith('virtual:'))return '\0'+id;},
 load(id){if(id==='\0virtual:entry')return entry;if(id.startsWith('\0virtual:'))return mocks[id.slice(9)];},
 transform(code,id){if(id.endsWith('/useBuchungForm.ts')){for(const [from,to] of Object.entries(replacements))code=code.replaceAll('"'+from+'"','"virtual:'+to+'"');return code;}},
 configureServer(server){server.middlewares.use((req,res,next)=>{if(req.url.startsWith('/test')){res.setHeader('Content-Type','text/html');res.end('<div id="root"></div><script type="module" src="/@id/virtual:entry"></script>');}else next();});},
 }],
});
let browser;
try {
 await server.listen();browser=await chromium.launch({channel:'chrome'});
 for(const timezoneId of ['Europe/Berlin','UTC','America/New_York']) {
  const page=await browser.newPage({timezoneId});const errors=[],writes=[];
  page.on('pageerror',e=>errors.push(e.message));
  page.on('request',req=>{if(['POST','PUT','PATCH','DELETE'].includes(req.method()))writes.push(req.url());});
  await page.goto('http://127.0.0.1:18771/test');
  await page.waitForFunction(()=>window.model?.form.anreise==='2027-07-10T16:00:00');
  const state=()=>page.evaluate(()=>({anreise:window.model.form.anreise,abreise:window.model.form.abreise}));
  const update=async(key,value)=>{await page.evaluate(([k,v])=>window.model.update(k,v),[key,value]);await page.waitForFunction(([k,v])=>window.model.form[k]===v,[key,value]);};
  assert.equal((await state()).abreise,'2027-07-15T14:00:00','Bestehende Buchung bleibt beim Laden unverändert');
  await update('anreise','2027-07-10T16:00:00');assert.equal((await state()).abreise,'2027-07-15T14:00:00');
  await update('anreise','2027-07-17T16:00:00');assert.equal((await state()).abreise,'2027-07-22T14:00:00');
  await update('abreise','2027-07-25T12:30:00');
  await update('bemerkung','manuell');assert.equal((await state()).abreise,'2027-07-25T12:30:00');
  await update('zahlungsvariante','ANZAHLUNG');assert.equal((await state()).abreise,'2027-07-25T12:30:00');
  await update('anreise','2027-07-19T16:00:00');assert.equal((await state()).abreise,'2027-07-27T12:30:00');
  await update('anreise','2027-07-12T16:00:00');assert.equal((await state()).abreise,'2027-07-20T12:30:00');
  await update('anreise','2027-07-12T18:00:00');assert.equal((await state()).abreise,'2027-07-20T12:30:00');
  const payload=await page.evaluate(()=>window.model.buildSavePayload());assert.equal(payload.abreise,'2027-07-20T12:30:00');
  await page.evaluate(()=>window.model.resetForm());await page.waitForFunction(()=>window.model.form.anreise==='2027-07-10T16:00:00');assert.equal((await state()).abreise,'2027-07-15T14:00:00');
  await update('verbrauchskostenErlassen',true);assert.equal((await page.evaluate(()=>window.model.buildSavePayload())).verbrauchskostenErlassen,true);
  await page.evaluate(()=>window.model.resetForm());await page.waitForFunction(()=>window.model.form.verbrauchskostenErlassen===false);
  await update('unbefristet',true);await update('anreise','2027-07-17T16:00:00');assert.equal((await state()).abreise,'2027-07-15T14:00:00');
  for(const [alt,neu,ende,expected] of [
   ['2027-03-27','2027-03-29','2027-03-30T14:00:00','2027-04-01T14:00:00'],
   ['2027-10-30','2027-11-01','2027-11-02T14:00:00','2027-11-04T14:00:00'],
   ['2028-02-28','2028-03-01','2028-02-29T14:00:00','2028-03-02T14:00:00'],
   ['2027-12-30','2028-01-02','2028-01-03T14:00:00','2028-01-06T14:00:00'],
   ['2027-07-10','2027-07-17','2027-07-10T18:00:00','2027-07-17T18:00:00'],
   ['', '2027-07-17','2027-07-20T14:00:00','2027-07-20T14:00:00'],
   ['2027-07-10','','2027-07-20T14:00:00','2027-07-20T14:00:00'],
   ['2027-07-10','2027-02-30','2027-07-20T14:00:00','2027-07-20T14:00:00'],
   ['2027-07-10','2027-07-17','',''],
  ]) assert.equal(await page.evaluate(args=>window.shift(...args),[alt,neu,ende]),expected);
  await page.goto('http://127.0.0.1:18771/test?neu');await page.waitForFunction(()=>window.model?.form.anreise==='');
  await update('anreise','2027-07-10T16:00:00');await update('abreise','2027-07-15T14:00:00');await update('anreise','2027-07-17T16:00:00');assert.equal((await state()).abreise,'2027-07-22T14:00:00');
  assert.deepEqual(errors,[]);assert.deepEqual(writes,[],'Änderungen dürfen nicht vor dem Speichern persistiert werden');
  await page.close();console.log(`PASS Buchungsformular und Kalenderverschiebung (${timezoneId})`);
 }
 // Guard the existing list filter wiring alongside the hook regression tests.
 const list=await readFile(`${root}/src/vermietung/pages/BuchungenView.tsx`,'utf8');
 assert.match(list,/\[filterStatus, setFilterStatus\] = useState<Buchungsstatus \| "ALLE">\("ALLE"\)/);
 assert.match(list,/<MenuItem value="ALLE">Alle Buchungen<\/MenuItem>/);
 assert.ok(!list.includes('Alle Status'));
 console.log('PASS Standardfilter und Beschriftung der Buchungsliste');
} finally {await browser?.close();await server.close();}
