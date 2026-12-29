import assert from "node:assert/strict";
import path from "node:path";
import { createRequire } from "node:module";
import { fileURLToPath } from "node:url";
const require = createRequire(import.meta.url);
const { chromium } = require(process.env.KC_PLAYWRIGHT_MODULE || "playwright");
const client = path.resolve(path.dirname(fileURLToPath(import.meta.url)), "../..");
const { createServer, transformWithEsbuild } = await import(path.join(client, "node_modules/vite/dist/node/index.js"));
const entry = `import React from 'react';import{createRoot}from'react-dom/client';import{BrowserRouter,Routes,Route,useLocation,useNavigate}from'react-router-dom';import VermietungStart from '@/vermietung/pages/VermietungStart';import UmsatzAmpel from '@/vermietung/components/UmsatzAmpel';import FinanzDashboardPage from '@/vermietung/pages/FinanzDashboardPage';import AbrechnungPage from '@/vermietung/pages/AbrechnungPage';import UmsatzPage from '@/vermietung/pages/UmsatzPage';import UmsatzEinstellungenPage from '@/vermietung/pages/UmsatzEinstellungenPage';function Target(){const nav=useNavigate();const loc=useLocation();return <div>Buchung geöffnet: {loc.search}<button onClick={()=>nav('/vermietung')}>Zurück zur Übersicht</button>{loc.state?.returnTo?.includes('finanz-dashboard')&&<button onClick={()=>nav(loc.state.returnTo)}>Zurück zu den Finanzdetails</button>}</div>}createRoot(document.getElementById('root')).render(<BrowserRouter><Routes><Route path='/vermietung' element={<VermietungStart/>}/><Route path='/vermietung/mieter' element={<Target/>}/><Route path='/test' element={<UmsatzAmpel/>}/><Route path='/vermietung/finanz-dashboard' element={<FinanzDashboardPage/>}/><Route path='/vermietung/abrechnung' element={<AbrechnungPage/>}/><Route path='/vermietung/umsatz' element={<UmsatzPage/>}/><Route path='/admin/umsatz-vermietung' element={<UmsatzEinstellungenPage/>}/><Route path='/vermietung/buchung' element={<Target/>}/></Routes></BrowserRouter>);`;
const server = await createServer({ root: client, configFile: false, cacheDir: "/tmp/kc-umsatz-vite", resolve: { alias: { "@": path.join(client, "src") } }, server: { host: "127.0.0.1", port: 18772, strictPort: true }, plugins: [{ name: "umsatz-fixture", enforce: "pre",
 resolveId(id) { if (id.startsWith("virtual:")) return "\0" + id; },
 async load(id) { if (id === "\0virtual:entry") return (await transformWithEsbuild(entry, "entry.tsx", { loader: "tsx", jsx: "automatic" })).code; if (id === "\0virtual:keycloak") return "export default {updateToken:async()=>true,token:'fixture'}"; },
 transform(code, id) { if (id.endsWith("/apiClient.ts") || id.endsWith("/airbnbAufgabenAufschub.ts")) return code.replace('"@/core/auth/keycloak"', '"virtual:keycloak"'); },
 configureServer(s) { s.middlewares.use((req, res, next) => { if (["/test", "/vermietung/abrechnung", "/vermietung/finanz-dashboard", "/vermietung", "/vermietung/mieter", "/vermietung/umsatz", "/admin/umsatz-vermietung", "/vermietung/buchung"].some(p => req.url.split("?")[0] === p)) { res.setHeader("Content-Type", "text/html"); res.end('<div id="root"></div><script type="module" src="/@id/virtual:entry"></script>'); } else next(); }); },
}] });
let browser, page;
try {
 await server.listen(); browser = await chromium.launch({ channel: "chrome", headless: true });
 page = await browser.newPage({ timezoneId: "Europe/Berlin" }); const errors = [], writes = [];
 page.on("pageerror", e => { errors.push(e.message); console.error("PAGEERROR", e.message); });
 let config = { gelb: 19000, rot: 22000, maximum: 25000, warnmails: false, empfaenger: "", cc: "", version: 0 };
 let plan = { anzahlung: null, miete: null, nebenkosten: null, verbrauchSchaetzung: null, hinweis: null }; let extras = []; let fail = false;
 let currentForecast = 20000; let financeMode = false;
 let airbnbTasks = [{ objektId: 7, uid: "fixture", buchungId: 1, buchungsnummer: "2026-001", gast: "Gast Beispiel", anreise: "2027-01-02", abreise: "2027-01-04", gruende: ["Mietpreis fehlt"], pruefsumme: "fixture" }];
 const originalFixture = year => {
  const forecast = year === 2027 ? 26000 : currentForecast;
  return { jahr: year, stand: "2026-12-10", status: forecast >= config.rot ? "ROT" : forecast >= config.gelb ? "GELB" : "GRUEN", grenzwarnung: forecast >= config.maximum,
   vereinnahmt: 18000, erwartet: forecast - 18000, prognose: forecast, ...config, spielraum: config.maximum - forecast, ausschoepfung: forecast / config.maximum * 100,
   positionen: [{ mietobjektId: 1, buchungId: 2, buchungsnummer: "2026-010", zusatzId: null, mietobjekt: "Bootshaus", mietbereiche: ["EG"], quelle: "HOMEPAGE", buchungsstatus: "BESTAETIGT", datum: `${year}-06-01`, betrag: 18000, vereinnahmt: true, geschaetzt: false, terminGeschaetzt: false, grund: "Zahlungsbewegung 1" }, { mietobjektId: 1, buchungId: 1, buchungsnummer: "2026-001", zusatzId: null, mietobjekt: "Bootshaus", mietbereiche: ["EG"], quelle: "HOMEPAGE", buchungsstatus: "BESTAETIGT", datum: `${year}-12-20`, betrag: forecast - 18000, vereinnahmt: false, geschaetzt: true, terminGeschaetzt: true, grund: "Geschätzte Nebenkosten" }],
   gruppen: ["Mietobjekt", "Mietbereich", "Buchungsquelle", "Buchungsstatus", "Monat"].map(dimension => ({ dimension, bezeichnung: dimension === "Mietobjekt" ? "Bootshaus" : "Testgruppe", vereinnahmt: 18000, erwartet: forecast - 18000 })), hinweise: ["Verbrauchskosten fehlen teilweise. Prognose ist unvollständig."] };
 };
 const fixture = year => {
  const d = originalFixture(year);
  if (!financeMode) return d;
  const annual = { ...d.positionen[1], mietobjektId: 2, buchungId: null, buchungsnummer: null, mietobjekt: "Container", betrag: 320.69, geschaetzt: true, grund: "Jahresmiete aus letzter Periode" };
  const prognose = Math.round((d.prognose + annual.betrag) * 100) / 100;
  return { ...d, positionen: [...d.positionen, annual], prognose, erwartet: d.erwartet + annual.betrag, spielraum: d.maximum - prognose, ausschoepfung: prognose / d.maximum * 100 };
 };
 const financeFixture = year => {
  const d = fixture(year);
  const positions = d.positionen.map(p => ({ buchungId: p.buchungId, buchungsnummer: p.buchungsnummer, mietverhaeltnisId: p.buchungId === null ? 7 : null, mietobjektId: p.mietobjekt === "Container" ? 2 : 1, mietobjekt: p.mietobjekt, mietbereiche: p.mietbereiche, quelle: p.quelle, status: p.buchungsstatus, datum: p.datum, umsatz: p.vereinnahmt ? p.betrag : 0, zahlungen: 0, forderungen: 0, bestaetigt: p.vereinnahmt ? 0 : p.betrag, reservierungen: 0, jahresmieten: p.mietobjekt === "Container" ? p.betrag : 0, prognose: p.betrag, geschaetzt: p.geschaetzt, grund: p.grund }));
  positions.push({ ...positions[0], datum: `${year}-01-01`, umsatz: 0, zahlungen: 350, forderungen: 0, bestaetigt: 0, reservierungen: 0, jahresmieten: 0, prognose: 0, grund: "Zahlungsbewegung ausschließlich Zahlungseingang" });
  return { jahr: year, stand: d.stand, umsatzgrenze: 25000, umsatz: d.vereinnahmt, vorjahresumsatz: 0, prognose: d.prognose, finanzen: { jahr: year, stand: d.stand, positionen: positions, hinweise: d.hinweise }, vorjahrFinanzen: { jahr: year - 1, stand: d.stand, positionen: [], hinweise: [] } };
 };
 const financialBookings = [1, 2].map(id => ({ buchungId: id, buchungsnummer: id === 1 ? "2026-001" : "2026-010", mieter: "Testperson", mietobjekt: "Bootshaus", mietobjektId: 1, buchungsquelle: "DIREKT", buchungsstatus: "BESTAETIGT", anreise: id === 2 ? "2025-01-01" : "2027-06-01", abreise: id === 2 ? "3000-12-31" : "2027-06-03", unbefristet: id === 2, abrechnungsjahr: id === 2 ? 2027 : null, anzahlungSoll: 0, kautionSoll: 0, mieteSoll: 100, mietkosten: [], mietrabatt: 0, verbrauchSoll: 0, verbrauchVorschauVollstaendig: true, bewegungen: [], entschaedigungen: [], entschaedigungSoll: 0, nebenkostenSoll: 0, abrechnungGesamt: 100, saldo: 100 }));
 await page.route("**/api/vermietung/**", async route => {
  const r = route.request(), url = new URL(r.url()).pathname, method = r.method(); let data;
  if (method !== "GET") writes.push({ url, method, data: r.postDataJSON() });
  if (url.endsWith("/einstellungen")) { if (method === "PUT") config = { ...r.postDataJSON(), version: config.version + 1 }; data = config; }
  else if (url.includes("/planung/")) { if (method === "PUT") { plan = r.postDataJSON(); currentForecast = 20250; } data = plan; }
  else if (url.includes("/sonstige")) { if (method === "POST") { extras.push({ ...r.postDataJSON(), id: 1 }); data = extras[0]; } else if (method === "DELETE") { extras = []; data = null; } else data = extras; }
  else if (url.includes("/finanz-dashboard/")) data = financeFixture(Number(url.split("/").at(-1)));
  else if (url.endsWith("/finanzen")) data = financialBookings;
  else if (url.endsWith("/objekte")) data = [{ id: 1, bezeichnung: "Bootshaus" }, { id: 2, bezeichnung: "Container" }];
  else if (url.endsWith("/airbnb-aufgaben")) data = airbnbTasks;
  else if (url.endsWith("/buchungen")) data = [{ id: 2, buchungsnummer: "2026-010", status: "BESTAETIGT" }, { id: 1, buchungsnummer: "2026-001", status: "BESTAETIGT" }];
  else { if (fail) { await route.fulfill({ status: 500, json: { message: "Berechnung fehlgeschlagen" } }); return; } data = fixture(Number(url.split("/").at(-1))); }
  await route.fulfill({ json: { data, warnings: [] } });
 });
 await page.goto("http://127.0.0.1:18772/test");
 await page.getByText("20.000,00 € Jahresprognose", { exact: true }).waitFor();
 assert.equal(await page.getByText("GELB", { exact: true }).count(), 1);
 assert.equal(await page.getByRole("progressbar").count(), 0);
 await page.getByRole("button", { name: "Umsatzampel Details anzeigen", exact: true }).click();
 assert.equal(await page.getByRole("progressbar").getAttribute("aria-valuenow"), "80"); assert.equal(writes.length, 0);
 await page.getByRole("combobox", { name: /Kalenderjahr/ }).click(); await page.getByRole("option", { name: "2027", exact: true }).click();
 await page.getByText("26.000,00 € Jahresprognose", { exact: true }).waitFor(); await page.getByText(/Maximale Jahresumsatzgrenze überschritten/).waitFor();
 assert.match(await page.locator("body").textContent(), /-1.000,00/);
 await page.getByRole("button", { name: "Zusätzlich erwarteten Umsatz anzeigen", exact: true }).click();
 await page.getByRole("heading",{name:"Zusätzlich erwartete Einnahmen im Leistungsjahr 2027",exact:true}).waitFor();
 assert.match(page.url(),/einordnung=erwartet/);
 const einzel=page.getByRole("table",{name:"Nachvollziehbare Umsatzberechnung"});
 assert.deepEqual(await einzel.getByRole("button",{name:/2026-/}).allTextContents(),["2026-001"]);
 assert.equal(await einzel.getByText("Vereinnahmt",{exact:true}).count(),0);
 await page.reload();await page.getByRole("heading",{name:"Zusätzlich erwartete Einnahmen im Leistungsjahr 2027",exact:true}).waitFor();
 await page.getByRole("combobox", { name: /Kalenderjahr/ }).click();await page.getByRole("option",{name:"2026",exact:true}).click();
 await page.getByRole("heading",{name:"Zusätzlich erwartete Einnahmen im Leistungsjahr 2026",exact:true}).waitFor();assert.match(page.url(),/einordnung=erwartet/);
 await page.getByRole("combobox", { name: /Kalenderjahr/ }).click();await page.getByRole("option",{name:"2027",exact:true}).click();
 await page.getByRole("button",{name:"Alle Einnahmen",exact:true}).click();assert.doesNotMatch(page.url(),/einordnung=erwartet/);
 console.log('PASS Klick auf zusätzlich erwartet, nur erwartete Positionen, URL/Neustart, Jahreswechsel und Filter aufheben.');
 await page.getByRole("heading", { name: "Umsatzüberwachung", exact: true }).waitFor(); assert.match(page.url(), /jahr=2027/);
 await page.getByText("Termin geschätzt", { exact: true }).waitFor(); await page.getByText("Betrag geschätzt", { exact: true }).waitFor();
 assert.deepEqual(await page.getByRole("table",{name:"Nachvollziehbare Umsatzberechnung"}).getByRole("button",{name:/2026-/}).allTextContents(),["2026-001","2026-010"]);
 await page.getByRole("button",{name:"Zusätzlich erwarteten Umsatz anzeigen",exact:true}).click();await page.getByRole("heading",{name:"Zusätzlich erwartete Einnahmen im Leistungsjahr 2027",exact:true}).waitFor();assert.equal(await einzel.getByRole("button",{name:"2026-010",exact:true}).count(),0);await page.getByRole("button",{name:"Alle Einnahmen",exact:true}).click();
 await page.getByLabel("Buchung auswählen").click(); await page.getByRole("option", { name: "2026-001 · BESTAETIGT" }).click();
 await page.getByRole("button", { name: "Planung bearbeiten", exact: true }).click();
 await page.getByLabel("Verbrauchsschätzung gesamt in Euro (optional)").fill("250");
 await page.getByRole("button", { name: "Speichern", exact: true }).click(); await page.getByRole("dialog").waitFor({ state: "hidden" });
 assert.equal(writes.at(-1).data.verbrauchSchaetzung, 250); assert.match(writes.at(-1).url, /planung\/1\/2027$/);
 await page.getByRole("button", { name: "Einnahme / Korrektur erfassen" }).click();
 await page.getByLabel("Bezeichnung und fachlicher Grund").fill("Sonstige Vermietung");
 await page.getByLabel("Betrag in Euro (negativ für Rückzahlung / Korrektur)").fill("150,50");
 await page.getByRole("button", { name: "Speichern", exact: true }).click(); await page.getByRole("dialog").waitFor({ state: "hidden" });
 assert.equal(writes.at(-1).data.betrag, 150.5);
 await page.getByRole("button", { name: "2026-001", exact: true }).first().click(); await page.getByText("Buchung geöffnet: ?buchungId=1").waitFor();
 await page.goto("http://127.0.0.1:18772/admin/umsatz-vermietung");
 await page.getByLabel("Umsatzgrenze GELB in Euro").fill("23000"); assert.equal(await page.getByRole("button", { name: "Speichern", exact: true }).isEnabled(), false);
 await page.getByLabel("Umsatzgrenze GELB in Euro").fill("18000"); await page.getByLabel("Automatische Warnmails aktiv").check();
 await page.getByLabel("Empfänger", { exact: true }).fill("warn@example.org"); await page.getByRole("button", { name: "Speichern", exact: true }).click(); await page.getByText(/Einstellungen gespeichert/).waitFor();
 assert.equal(writes.at(-1).data.gelb, 18000); assert.equal(writes.at(-1).data.warnmails, true);
 fail = true; await page.goto("http://127.0.0.1:18772/test"); await page.getByRole("button", { name: "Erneut laden", exact: true }).waitFor(); assert.equal(await page.getByText("GRÜN", { exact: true }).count(), 0);
 fail = false; await page.getByRole("button", { name: "Erneut laden", exact: true }).click(); await page.getByText("20.250,00 € Jahresprognose", { exact: true }).waitFor();
 await page.setViewportSize({ width: 390, height: 844 }); assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
 await page.screenshot({ path: "/tmp/kc-umsatzampel-mobile.png", fullPage: true });

 // The same scope must produce the exact forecast in both real React components.
 await page.setViewportSize({ width: 1440, height: 1100 });
 financeMode = true;
 await page.goto("http://127.0.0.1:18772/test");
 await page.getByRole("combobox", { name: /Kalenderjahr/ }).click(); await page.getByRole("option", { name: "2027", exact: true }).click();
 await page.getByText("26.320,69 € Jahresprognose", { exact: true }).waitFor();
 await page.getByRole("combobox", { name: /Mietobjekt/ }).click(); await page.getByRole("option", { name: "Container", exact: true }).click();
 await page.getByText("320,69 € Jahresprognose", { exact: true }).waitFor();
 await page.getByRole("combobox", { name: /Mietobjekt/ }).click(); await page.getByRole("option", { name: "Bootshaus", exact: true }).click();
 await page.getByText("26.000,00 € Jahresprognose", { exact: true }).waitFor();
 await page.goto("http://127.0.0.1:18772/vermietung/finanz-dashboard?jahr=2027");
 const forecastCard = page.getByRole("button", { name: "Jahresprognose", exact: true }).locator("..");
 await forecastCard.getByText("26.320,69 €", { exact: true }).waitFor();
 const financeWrites = writes.length;
 const details = () => page.getByRole("dialog", { name: /Einzelpositionen 2027/ });
 const closeDetails = async () => { await details().getByRole("button", { name: "Schließen", exact: true }).click(); await details().waitFor({ state: "hidden" }); };
 // Clicking the amount (not only the title) opens an immediately visible drilldown.
 await forecastCard.getByText("26.320,69 €", { exact: true }).click();
 await details().waitFor();
 assert.equal(await details().getByRole("button", { name: /^Abrechnung .* öffnen$/ }).count(), 2);
 assert.equal(await details().getByRole("button", { name: /^Buchung .* öffnen$/ }).count(), 2);
 await details().getByRole("button", { name: "Abrechnung 2026-010 öffnen", exact: true }).click();
 assert.equal(new URL(page.url()).searchParams.get("buchungId"), "2");
 assert.equal(new URL(page.url()).searchParams.get("jahr"), "ALLE");
 await page.getByRole("heading", { name: "Abrechnung Vermietung", exact: true }).waitFor();
 await page.locator("#finanz-buchung-2 .MuiAccordionSummary-root[aria-expanded=true]").waitFor();
 assert.equal(await page.getByText("Die aufgerufene Buchung ist durch die aktuellen Filter ausgeblendet.", { exact: true }).count(), 0);
 await page.getByRole("button", { name: "Zurück zum Finanz-Dashboard", exact: true }).click();
 await details().waitFor();
 assert.match(page.url(), /kennzahl=prognose/);
 await closeDetails();
 await page.getByRole("combobox", { name: /Mietobjekt/ }).click(); await page.getByRole("option", { name: "Container", exact: true }).click();
 await forecastCard.getByText("320,69 €", { exact: true }).waitFor();
 await page.getByRole("button", { name: "Jahresmieten", exact: true }).click();
 await details().getByRole("table", { name: "Nachvollziehbare Finanzkennzahlen" }).getByRole("cell", { name: /Vertrag #7/ }).waitFor();
 await details().getByRole("table", { name: "Nachvollziehbare Finanzkennzahlen" }).getByText("Für dieses Mietjahr wurde noch keine Buchung oder Abrechnung erstellt.", { exact: true }).waitFor();
 assert.equal(await details().getByRole("button", { name: /^Abrechnung .* öffnen$/ }).count(), 0);
 assert.equal(await details().getByRole("table", { name: "Nachvollziehbare Finanzkennzahlen" }).getByText("320,69 €", { exact: true }).count(), 2);
 await page.reload(); await details().waitFor();
 assert.equal(new URL(page.url()).searchParams.get("mietobjekt"), "2");
 assert.equal(new URL(page.url()).searchParams.get("kennzahl"), "jahresmieten");
 await closeDetails();
 await page.getByRole("combobox", { name: /Mietobjekt/ }).click(); await page.getByRole("option", { name: "Bootshaus", exact: true }).click();
 await forecastCard.getByText("26.000,00 €", { exact: true }).waitFor();
 await page.getByRole("button", { name: "Zahlungseingänge", exact: true }).click();
 await details().getByRole("table", { name: "Nachvollziehbare Finanzkennzahlen" }).getByText("Zahlungsbewegung ausschließlich Zahlungseingang", { exact: true }).waitFor();
 assert.equal(await details().getByRole("table", { name: "Nachvollziehbare Finanzkennzahlen" }).getByText("350,00 €", { exact: true }).count(), 2);
 await details().getByRole("button", { name: "Buchung 2026-010 öffnen", exact: true }).click();
 await page.getByText("Buchung geöffnet: ?buchungId=2", { exact: false }).waitFor();
 await page.getByRole("button", { name: "Zurück zu den Finanzdetails", exact: true }).click();
 await details().waitFor();
 assert.equal(new URL(page.url()).searchParams.get("mietobjekt"), "1");
 assert.equal(new URL(page.url()).searchParams.get("kennzahl"), "zahlungen");
 await page.setViewportSize({ width: 390, height: 844 });
 await details().getByRole("button", { name: "Abrechnung 2026-010 öffnen", exact: true }).waitFor();
 assert.equal(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth), true);
 await page.waitForFunction(() => { const dialog = document.querySelector(".MuiDialog-container"); return dialog && getComputedStyle(dialog).opacity === "1"; });
 await page.screenshot({ path: "/tmp/kc-finanz-details-mobile.png", fullPage: false, animations: "disabled" });
 await closeDetails();
 await page.screenshot({ path: "/tmp/kc-finanz-dashboard-mobile.png", fullPage: true });
 // All seven cards and keyboard activation open a named, usable dialog; empty categories stay explicit.
 for (const label of ["Tatsächlicher Umsatz", "Zahlungseingänge", "Offene Forderungen", "Bestätigte Buchungen", "Reservierungen", "Jahresmieten", "Jahresprognose"]) {
  await page.getByRole("button", { name: label, exact: true }).focus();
  await page.keyboard.press("Enter");
  await page.getByRole("dialog", { name: `${label} · Einzelpositionen 2027`, exact: true }).waitFor();
  if (["Offene Forderungen", "Reservierungen", "Jahresmieten"].includes(label)) await details().getByLabel("Finanzpositionen mobil").getByText("Keine Positionen für diese Auswahl.", { exact: true }).waitFor();
  await closeDetails();
 }
 await page.setViewportSize({ width: 1440, height: 1100 });
 await page.getByRole("combobox", { name: /Mietobjekt/ }).click(); await page.getByRole("option", { name: "Alle Mietobjekte", exact: true }).click();
 await page.getByRole("button", { name: "Jahresprognose", exact: true }).click();
 await page.waitForFunction(() => { const dialog = document.querySelector(".MuiDialog-container"); return dialog && getComputedStyle(dialog).opacity === "1"; });
 await page.screenshot({ path: "/tmp/kc-finanz-details-desktop.png", fullPage: false, animations: "disabled" });
 await closeDetails();
 await page.screenshot({ path: "/tmp/kc-finanz-dashboard-desktop.png", fullPage: true });
 assert.equal(writes.length, financeWrites, "Detailnavigation ist rein lesend");
 console.log("PASS Finanzdetails: ganze Kachel und Betrag anklickbar, alle sieben Kennzahlen, direkte Abrechnung und Buchung, ältere Dauermiete sichtbar, Rückkehr und Neuladen erhalten Auswahl, leere Kategorien, Tastatur und mobiler Dialog, keine Schreibzugriffe.");
 financeMode = false;
 console.log("PASS Gemeinsame Jahresprognose in Ampel und Dashboard: alle Objekte, Bootshaus, Container; Jahresmieten, getrennte Zahlungseingänge, Detailsummen und mobiles Layout.");

 // Airbnb reminder can be postponed without changing or reviewing a booking.
 const beforePostpone = writes.length;
 await page.goto("http://127.0.0.1:18772/vermietung");
 await page.getByRole("dialog", { name: "Offene Airbnb-Buchungen prüfen" }).waitFor();
 await page.getByRole("button", { name: "Später bearbeiten", exact: true }).click();
 await page.getByRole("dialog").waitFor({ state: "hidden" });
 await page.getByRole("button", { name: "Mieter", exact: true }).click();
 await page.getByRole("button", { name: "Zurück zur Übersicht", exact: true }).click();
 await page.getByRole("button", { name: "Mieter", exact: true }).waitFor();
 assert.equal(await page.getByRole("dialog").count(), 0, "Aufschub bleibt bei Modulwechsel bestehen");
 await page.getByRole("button", { name: "Buchung öffnen", exact: true }).waitFor();
 assert.equal(writes.length, beforePostpone, "Verschieben speichert und quittiert keine Aufgabe");
 await page.reload();
 await page.getByRole("dialog", { name: "Offene Airbnb-Buchungen prüfen" }).waitFor();
 await page.getByRole("button", { name: "Jetzt bearbeiten", exact: true }).click();
 await page.getByText(/Buchung geöffnet:.*buchungId=1.*airbnbAufgabe=1/).waitFor();
 airbnbTasks = [];
 await page.goto("http://127.0.0.1:18772/vermietung");
 await page.getByRole("button", { name: "Mieter", exact: true }).waitFor();
 assert.equal(await page.getByRole("dialog").count(), 0, "Keine Aufforderung bei erledigten Aufgaben");
 console.log("PASS Airbnb-Aufschub: Aufforderung beim Start, freie Navigation nach Aufschub, offener Hinweis bleibt, erneute Aufforderung nach Neustart, direkte Bearbeitung, keine Schreibzugriffe.");
 assert.deepEqual(errors, []); console.log("PASS Umsatzampel: Kennzahlen, Jahreswechsel, Warnung, Details, Planung, sonstige Einnahmen, Buchungslink, Administration, Fehleranzeige und mobile Ansicht.");
} catch (e) { console.error("DOM", await page?.locator("body").textContent()); throw e; } finally { await browser?.close(); await server.close(); }
