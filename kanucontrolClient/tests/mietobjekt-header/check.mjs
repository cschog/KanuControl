import assert from "node:assert/strict";
import { fileURLToPath } from "node:url";
import { createServer, transformWithEsbuild } from "vite";
import { chromium } from "@playwright/test";
const root = fileURLToPath(new URL("../..", import.meta.url));
const entry = `import React,{useState} from 'react';import{createRoot}from'react-dom/client';import{BrowserRouter,Routes,Route,useLocation}from'react-router-dom';import{ThemeProvider,CssBaseline,TextField,Typography}from'@mui/material';import{QueryClient,QueryClientProvider}from'@tanstack/react-query';import{AppContext}from'@/core/components/context/AppContext';import AppLayout from '@/core/components/layout/AppLayout';import Page from '@/vermietung/pages/MietobjektePage';import{useVermietungContext}from'@/vermietung/context/VermietungContext';import{useUnsavedChanges}from'@/core/validation/unsavedChanges';import theme from '@/core/theme/theme';function Editor(){const{mietobjekt}=useVermietungContext();const[draft,setDraft]=useState('Neu');useUnsavedChanges(draft!=='Neu');return <><Typography>Objektkontext: {mietobjekt?.bezeichnung??'Kein Objekt'}</Typography><TextField label='Testentwurf' value={draft} onChange={e=>setDraft(e.target.value)}/><pre data-testid='route'>{useLocation().search}</pre></>}createRoot(document.getElementById('root')).render(<ThemeProvider theme={theme}><CssBaseline/><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}><AppContext.Provider value={{schema:'club_fixture',active:null,loading:false,reload:async()=>{}}}><BrowserRouter><Routes><Route element={<AppLayout/>}><Route path='/vermietung/mietobjekte' element={<Page/>}/><Route path='/vermietung/buchung' element={<Editor/>}/></Route></Routes></BrowserRouter></AppContext.Provider></QueryClientProvider></ThemeProvider>);`;
const server = await createServer({ configFile: false, root, cacheDir: "/tmp/kc-mietobjekt-header-vite",
 resolve: { alias: { "@": `${root}/src` } }, server: { host: "127.0.0.1", port: 18774, strictPort: true },
 plugins: [{ name: "rental-header-test", enforce: "pre",
  resolveId(id) { if (id.startsWith("virtual:")) return "\0" + id; },
  async load(id) { if (id === "\0virtual:entry") return (await transformWithEsbuild(entry, "entry.tsx", { loader: "tsx", jsx: "automatic" })).code;
   if (id === "\0virtual:keycloak") return "export default {authenticated:true,token:'fixture',updateToken:async()=>false,logout:async()=>{},tokenParsed:{sub:'fixture',tenant:'club_fixture',realm_access:{roles:['VERMIETUNG']}}}"; },
  transform(code, id) { if (id.includes('/src/')) return code.replaceAll('"@/core/auth/keycloak"', '"virtual:keycloak"'); },
  configureServer(s) { s.middlewares.use((req, res, next) => { if (req.url.startsWith('/vermietung/')) { res.setHeader('Content-Type','text/html');res.end('<html><head><meta name="viewport" content="width=device-width,initial-scale=1"></head><body><div id="root"></div><script type="module" src="/@id/virtual:entry"></script></body></html>'); } else next(); }); },
 }] });
let browser;
try {
 await server.listen(); browser = await chromium.launch({ channel: 'chrome', headless: true });
 const page = await browser.newPage({ viewport: { width: 1280, height: 900 } }); const errors = [], writes = [];let objectReads=0;
 page.on('pageerror', e => errors.push(e.message));
 let rows = [{id:1,bezeichnung:'Bootshaus',ort:'Kreuzau',aktiv:true},{id:2,bezeichnung:'Container Blausteinsee',ort:'Eschweiler',aktiv:false},{id:3,bezeichnung:'Bootsliegeplätze',ort:'Kreuzau',aktiv:false}].map(o=>({...o,sortierung:o.id,mietbar:true,direktbuchungAktiv:true,airbnbAktiv:false,airbnbInserat:false,anreisezeit:'00:00',abreisezeit:'00:00',verbrauchsarten:'',countryCode:'DE'}));
 let failWrite = false, failRead = false;
 await page.route(url => url.pathname.startsWith('/api/'), async route => {
  const req = route.request(), path = new URL(req.url()).pathname; let data = [];
  if(req.method()==='GET' && /\/objekte(?:\/\d+)?$/.test(path)) objectReads++;
  if (req.method() !== 'GET') writes.push({ path, method: req.method() });
  if (path === '/api/version') { await route.fulfill({ json: { version: '2.9.5' } }); return; }
  if (path === '/api/vermietung/objekte') {
   if (failRead) { await route.fulfill({ status: 500, json: { message: 'Objekte nicht verfügbar' } }); return; }
   data = rows;
  } else if (/\/objekte\/\d+\/aktiv$/.test(path)) {
   if (failWrite) { await route.fulfill({ status: 500, json: { message: 'Wechsel fehlgeschlagen' } }); return; }
   const id = Number(path.split('/').at(-2));rows = rows.map(o => ({...o,aktiv:o.id===id}));data=rows.find(o=>o.id===id);
  } else if (/\/objekte\/\d+$/.test(path)) {
   const id=Number(path.split('/').at(-1));if(req.method()==='PUT')rows=rows.map(o=>o.id===id?{...o,...req.postDataJSON()}:o);data=rows.find(o=>o.id===id);
  }
  await route.fulfill({ json: { data, warnings: [] } });
 });
 const selector = page.getByRole('combobox', { name: 'Aktives Mietobjekt', exact: true });
 const choose = async text => { await selector.fill(text);await page.getByRole('option').first().click();await page.getByRole('dialog',{name:'Aktives Mietobjekt wechseln',exact:true}).waitFor(); };
 await page.goto('http://127.0.0.1:18774/vermietung/buchung?buchungId=99&mietobjektId=1&jahr=2027');
 await page.getByText('Objektkontext: Bootshaus',{exact:true}).waitFor();assert.equal(await selector.inputValue(),'Bootshaus (Kreuzau)');
 const brand = await page.getByText('KanuControl',{exact:false}).first().boundingBox(), box = await selector.boundingBox();assert.ok(box.x>brand.x,'Desktop-Auswahl steht rechts im Header');assert.equal(writes.length,0);
 await page.getByLabel('Testentwurf').fill('Entwurf behalten');await choose('Container');
 await page.getByText(/Nicht gespeicherte Änderungen werden beim Wechsel verworfen/).waitFor();await page.getByRole('button',{name:'Abbrechen',exact:true}).click();
 assert.equal(writes.length,0);assert.equal(await page.getByLabel('Testentwurf').inputValue(),'Entwurf behalten');assert.equal(await selector.inputValue(),'Bootshaus (Kreuzau)');
 await choose('Container');await page.getByRole('button',{name:'Mietobjekt wechseln',exact:true}).click();
 await page.getByText('Objektkontext: Container Blausteinsee',{exact:true}).waitFor();assert.equal(await selector.inputValue(),'Container Blausteinsee (Eschweiler)');assert.equal(await page.getByLabel('Testentwurf').inputValue(),'Neu');
 assert.equal(writes.length,1);assert.equal(writes[0].path,'/api/vermietung/objekte/2/aktiv');assert.match(page.url(),/jahr=2027/);assert.doesNotMatch(page.url(),/buchungId|mietobjektId/);
 console.log('PASS Header-Suche, Bestätigung, Abbrechen ohne Schreiben, Entwurfsschutz, Kontextwechsel und Entfernen alter Buchungslinks.');
 await page.getByLabel('Testentwurf').fill('Bei Fehler behalten');failWrite=true;await choose('Boots');await page.getByRole('button',{name:'Mietobjekt wechseln',exact:true}).click();
 await page.getByRole('dialog').getByRole('alert').waitFor();assert.equal(await page.locator('header input[role="combobox"]').inputValue(),'Container Blausteinsee (Eschweiler)');
 assert.equal(await page.locator('input').evaluateAll(inputs=>inputs.some(i=>i.value==='Bei Fehler behalten')),true);
 failWrite=false;await page.getByRole('button',{name:'Mietobjekt wechseln',exact:true}).click();await page.getByText('Objektkontext: Bootshaus',{exact:true}).waitFor();
 console.log('PASS Fehler beim Wechsel lässt aktives Mietobjekt unverändert; erneuter Versuch funktioniert.');
 await page.goto('http://127.0.0.1:18774/vermietung/mietobjekte');await page.getByRole('button',{name:'Objekt',exact:true}).click();
 assert.equal(await page.getByRole('button',{name:/^(Aktiv|Aktiv setzen)$/}).count(),0);
 await page.getByRole('button',{name:'Ändern',exact:true}).click();await choose('Container');await page.getByText(/Nicht gespeicherte Änderungen werden beim Wechsel verworfen/).waitFor();await page.getByRole('button',{name:'Abbrechen',exact:true}).click();
 await page.getByRole('dialog').waitFor({state:'hidden'});await page.getByRole('button',{name:'Abbrechen',exact:true}).click();
 console.log('PASS alter Aktiv-Knopf entfernt; echtes Mietobjektformular schützt die laufende Bearbeitung.');
 await page.getByRole('button',{name:'Objekt',exact:true}).click();await page.getByRole('button',{name:'Ändern',exact:true}).click();await page.getByLabel('Bezeichnung',{exact:true}).fill('Bootshaus gespeichert');const before=objectReads;
 await page.getByRole('button',{name:'Speichern',exact:true}).click();await page.waitForFunction(()=>document.querySelector('header input[role="combobox"]')?.value.includes('Bootshaus gespeichert'));
 assert.equal(objectReads,before,'Gespeichertes Mietobjekt direkt ohne weitere Objekt-GETs übernehmen');
 console.log('PASS Speicherantwort aktualisiert Mietobjektformular, Liste und Header ohne zusätzliche Leseanfrage.');

 await page.setViewportSize({width:390,height:900});await selector.waitFor();assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth),true);
 await page.screenshot({path:'/tmp/kc-mietobjekt-header-mobile.png',fullPage:true});
 const mobile=await selector.boundingBox();assert.ok(mobile.width>220,'Mobile Auswahl bekommt eine eigene volle Zeile');
 rows=rows.map(o=>({...o,aktiv:false}));await page.reload();await selector.waitFor();assert.equal(await selector.inputValue(),'');
 await choose('Bootsliege');await page.getByRole('button',{name:'Mietobjekt wechseln',exact:true}).click();await page.waitForFunction(()=>document.querySelector('input[role="combobox"]')?.value.includes('Bootsliegeplätze'));
 console.log('PASS mobile Header-Auswahl und Auswahl bei fehlendem aktivem Mietobjekt.');
 failRead=true;await page.reload();await page.getByRole('button',{name:'Erneut laden',exact:true}).waitFor();failRead=false;await page.getByRole('button',{name:'Erneut laden',exact:true}).click();await page.waitForFunction(()=>document.querySelector('input[role="combobox"]')?.value.includes('Bootsliegeplätze'));
 assert.deepEqual(errors,[]);console.log('PASS Ladefehler mit Wiederholung; keine JavaScript-Fehler.');
} finally { await browser?.close(); await server.close(); }
