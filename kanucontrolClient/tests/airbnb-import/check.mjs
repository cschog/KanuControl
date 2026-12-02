import assert from "node:assert/strict";
import { mkdir } from "node:fs/promises";
import { chromium } from "playwright";
const output = process.env.AIRBNB_ARTIFACTS || "/private/tmp/kc-airbnb-browser";
await mkdir(output, { recursive: true });
const base = process.env.TEST_URL || "http://127.0.0.1:5186/tests/airbnb-import/index.html";
const browser = await chromium.launch({ headless: true });
const booking = { id: 9, buchungsnummer: "2027-001", buchungsquelle: "AIRBNB", status: "BESTAETIGT", anreise: "2027-03-05T16:00:00", abreise: "2027-03-07T14:00:00", mietobjektId: 7, mietobjektBezeichnung: "Bootshaus", mietbereichIds: [10, 11], positionen: [], mieterId: 25, mieterVorname: "Airbnb", mieterName: "Gast TEST123", verbrauchskosten: [], verbrauchskostenVorschau: [], entschaedigungen: [], rabattart: "KEIN_RABATT", kautionBetrag: 0, anzahlungBetrag: 0, zahlungsvariante: "BEI_ABRECHNUNG" };
const object = { id: 7, bezeichnung: "Bootshaus", aktiv: true, mietbar: true, direktbuchungAktiv: true, airbnbAktiv: true, anreisezeit: "16:00:00", abreisezeit: "14:00:00" };
const entry = { uid: "test@airbnb.com", referenz: "TEST123", anreise: "2027-03-05", abreise: "2027-03-07", buchungId: 9, hinweis: "Gastdaten und Beträge bitte prüfen.", gesehen: "2026-12-02T12:00:00Z", geprueft: false };
const task = { objektId: 7, uid: entry.uid, buchungId: 9, buchungsnummer: booking.buchungsnummer, gast: "Airbnb Gast TEST123", anreise: entry.anreise, abreise: entry.abreise, gruende: ["Gastname ergänzen oder vorhandenen Mieter zuordnen.", "Personenzahl ergänzen.", "Airbnb-Beträge und übernommene Daten prüfen und als geprüft markieren."], pruefsumme: "a".repeat(64) };
try {
  for (const width of [390, 1280]) {
    const context = await browser.newContext({ viewport: { width, height: 900 } });
    const page = await context.newPage();
    const errors = [], writes = [], unknown = [];
    let tasks = [task], active = false, configured = false, entries = [];
    let currentBooking = structuredClone(booking);
    page.on("pageerror", e => errors.push(e.stack));
    await page.route("**/api/**", async route => {
      const request = route.request(), path = new URL(request.url()).pathname, method = request.method();
      if (!path.startsWith("/api/")) return route.continue();
      if (method !== "GET") writes.push({ path, method, body: request.postDataJSON() });
      const json = data => route.fulfill({ json: data });
      if (path === "/api/vermietung/airbnb-aufgaben") return json(tasks);
      if (path.endsWith("/airbnb-aufgaben/geprueft")) { tasks = []; return json(tasks); }
      if (path === "/api/vermietung/objekte") return json([object]);
      if (path === "/api/vermietung/buchungen") return json([currentBooking]);
      if (path === "/api/vermietung/buchungen/9") return json(currentBooking);
      if (path.endsWith("/jahresabrechnungen")) return json({ aktuellesJahr: 2026, dokumente: [] });
      if (path.endsWith("/bankverbindungen")) return json({ version: 0, bankverbindungPrimaer: null, bankverbindungAlternativ: null });
      if (path === "/api/person/vermietung/search/ref" || path.endsWith("/veranstalter") || path.endsWith("/verbrauchskosten") || path.includes("/vorlagen/archiv/") || path.endsWith("/nachrichten")) return json([]);
      if (path.endsWith("/airbnb-export")) return json({ aktiv: false, version: 0, linkVorhanden: false, mietbereichIds: [10, 11], feedPfad: null });
      if (path.endsWith("/airbnb-import") || path.endsWith("/airbnb-import/sync")) {
        if (method === "PUT") { active = request.postDataJSON().aktiv; configured = true; }
        if (path.endsWith("/sync")) entries = [entry];
        return json({ aktiv: active, version: configured ? 1 : 0, linkVorhanden: configured, importAb: "2027-01-01", letzterAbruf: entries.length ? "2026-12-02T12:00:00Z" : null, fehler: null, ereignisse: entries });
      }
      if (path.endsWith("/bereiche")) return json([10, 11].map((id, i) => ({ id, bezeichnung: i ? "Obergeschoss" : "Erdgeschoss mit Wiese", airbnbAktiv: true, direktbuchungAktiv: true, aktiv: true, sortierung: i })));
      if (path.endsWith("/buchungspuffer")) return json({ version: 0, vorStunden: 0, nachStunden: 0, automatisch: false, buchungen: [] });
      if (path.includes("/rabatte") || path.includes("/finanzbewegungen") || path.includes("/entschaedigungen") || path.includes("/anfragen") || path.endsWith("/altanfragen")) return json([]);
      unknown.push(`${method} ${path}`); return json([]);
    });
    await page.goto(base);
    await page.getByText("Für diese Airbnb-Buchung ist noch etwas zu tun", { exact: true }).waitFor().catch(async e => {
      console.log(JSON.stringify({ errors, unknown, body: (await page.locator("body").textContent()).slice(0, 3000) })); throw e;
    });
    assert.match(await page.getByTestId("location").textContent(), /buchung\?buchungId=9/);
    assert.equal(writes.length, 0, "Öffnen darf nichts ändern");
    await page.screenshot({ path: `${output}/aufgabe-${width}.png`, fullPage: true });
    assert.ok(await page.evaluate(() => document.documentElement.scrollWidth <= window.innerWidth), "Aufgabenansicht läuft horizontal über");
    await page.getByRole("button", { name: "Angaben ergänzen", exact: true }).click();
    assert.equal(await page.getByRole("button", { name: "Daten und Beträge geprüft", exact: true }).isDisabled(), true);
    await page.goto(`${base}?mode=overview`);
    await page.getByRole("button", { name: "Buchung öffnen", exact: true }).waitFor();
    assert.match(await page.getByTestId("location").textContent(), /uebersicht=1/);
    currentBooking = { ...currentBooking, mieterVorname: "Erika", mieterName: "Beispiel", anzahlErwachsene: 2 };
    tasks = [{ ...task, gast: "Erika Beispiel", gruende: [task.gruende[2]] }];
    await page.goto(base);
    await page.getByRole("button", { name: "Daten und Beträge geprüft", exact: true }).click();
    await page.getByText("Airbnb-Buchung geprüft. Sie wird beim Öffnen der Vermietung nicht mehr automatisch vorgelegt.", { exact: true }).waitFor();
    await page.goto(base);
    await page.getByRole("button", { name: "Mietobjekte", exact: true }).waitFor();
    assert.equal(await page.getByTestId("location").textContent(), "/vermietung");
    await page.goto(`${base}?mode=settings`);
    await page.getByRole("checkbox", { name: "Import von Airbnb aktivieren" }).check();
    await page.getByLabel("Airbnb-Kalenderlink", { exact: true }).fill("https://www.airbnb.com/calendar/ical/123.ics?t=example");
    await page.getByRole("button", { name: "Importeinstellungen speichern", exact: true }).click();
    await page.getByText("Importeinstellungen gespeichert.", { exact: true }).waitFor();
    assert.equal(await page.getByLabel("Airbnb-Kalenderlink ersetzen (optional)").inputValue(), "");
    await page.getByRole("button", { name: "Jetzt synchronisieren", exact: true }).click();
    await page.getByRole("link", { name: "Buchung öffnen und bearbeiten", exact: true }).waitFor();
    await page.screenshot({ path: `${output}/einstellungen-${width}.png`, fullPage: true });
    assert.ok(writes.some(w => w.method === "PUT" && w.path.endsWith("airbnb-import")));
    assert.ok(writes.some(w => w.method === "POST" && w.path.endsWith("/sync")));
    assert.deepEqual(errors, [], "JavaScript-Fehler");
    console.log(JSON.stringify({ width, passed: true, additionalReads: [...new Set(unknown)] }));
    await context.close();
  }
} finally { await browser.close(); }
