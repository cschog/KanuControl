import assert from "node:assert/strict";
const { chromium } = await import(process.env.PLAYWRIGHT_MODULE || "playwright");
const browser = await chromium.launch({headless:true,...(process.env.CHROME_PATH ? {executablePath:process.env.CHROME_PATH} : {})});
const people = ["Anna", "Berta", "Clara"].map((vorname,index) => ({id:index+1,vorname,name:"Auswahltest",aktiv:true,alter:26,sex:"W",ort:"Aachen",hauptvereinAbk:"TV",mitgliedschaftenCount:1,dataStatus:"OK"}));
try {
 for (const width of [1280,375]) {
  const page = await browser.newPage({viewport:{width,height:900}});
  const exports=[];
  const errors=[]; page.on("pageerror",e=>errors.push(e.message));
  await page.route("**/api/**",route=>{
   const path=new URL(route.request().url()).pathname;
   if(!path.startsWith("/api/"))return route.continue();
   if(path === "/api/veranstaltungen")return route.fulfill({json:{content:[]}});
   if(path === "/api/mitglieder-json/export") {
    const scope=new URL(route.request().url()).searchParams.get("scope");
    exports.push({scope,ids:route.request().postDataJSON()});
    const person={vorname:"Anna",name:"Auswahltest",efz:"2026-01-02",telefon:"0123456789",telefonFestnetz:"02403123456",bankName:"Testbank",iban:"DE02120300000000202051",bic:"BYLADEM1001"};
    if(scope === "BASIC") {delete person.bankName;delete person.iban;delete person.bic;delete person.telefon;delete person.telefonFestnetz;}
    return route.fulfill({json:{format:"KanuControl-Personen",version:1,personen:[{person,vereine:[]}]}});
   }
   if(path === "/api/version")return route.fulfill({json:{version:"test"}});
   const search=new URL(route.request().url()).searchParams.get("search")?.toLowerCase() ?? "";
   const filtered=people.filter(p=>`${p.name} ${p.vorname}`.toLowerCase().includes(search));
   return route.fulfill({json:path.endsWith("/person/scroll") ? {content:filtered,total:filtered.length,hasMore:false} : []});
  });
  await page.goto((process.env.TEST_URL || "http://127.0.0.1:5177/tests/person-selection/index.html")+"?screen=personen");
  const first=page.getByText(/Auswahltest.*Anna/).first(), second=page.getByText(/Auswahltest.*Berta/).first();
  await first.waitFor();
  for(let attempt=0;attempt<3;attempt++) {
   await page.getByRole("button",{name:"Auswahl",exact:true}).click();
   await page.getByRole("button",{name:"JSON exportieren (0)",exact:true}).waitFor();
   const checked=await page.evaluate(async()=>{
    const counts=[];
    for(let frame=0;frame<20;frame++) {
     await new Promise(resolve=>requestAnimationFrame(resolve));
     counts.push(document.querySelectorAll('input[type="checkbox"]:checked').length);
    }
    return counts;
   });
   assert.deepEqual([...new Set(checked)],[0],"Alte Auswahl darf nach Wiederöffnen nicht zurückkehren oder blinken");
   await first.click(); await second.click();
   await page.getByRole("button",{name:"JSON exportieren (2)",exact:true}).waitFor();
   await page.getByRole("button",{name:"Auswahl beenden",exact:true}).click();
  }
  await page.getByRole("button",{name:"Auswahl",exact:true}).click();
  await page.getByRole("button",{name:"Alle sichtbaren auswählen (3)",exact:true}).click();
  await page.getByRole("button",{name:"JSON exportieren (3)",exact:true}).waitFor();
  await page.getByRole("button",{name:"Auswahl beenden",exact:true}).click();
  await page.getByRole("button",{name:"Auswahl",exact:true}).click();
  await page.getByRole("button",{name:"JSON exportieren (0)",exact:true}).waitFor();
  assert.equal(await page.locator('input[type="checkbox"]:checked').count(),0);
  // Select across separate filtered result sets, then deselect only a visible row.
  await first.click();
  const search=page.getByRole("textbox",{name:"Suche",exact:true});
  await search.fill("Berta");await first.waitFor({state:"hidden"});await second.waitFor();
  await page.getByRole("button",{name:"JSON exportieren (1)",exact:true}).waitFor();
  await second.click();await page.getByRole("button",{name:"JSON exportieren (2)",exact:true}).waitFor();
  await search.fill("Clara");await second.waitFor({state:"hidden"});
  await page.getByText(/Auswahltest.*Clara/).first().waitFor();
  await page.getByRole("button",{name:"Alle sichtbaren auswählen (1)",exact:true}).click();
  await page.getByRole("button",{name:"JSON exportieren (3)",exact:true}).waitFor();
  await search.fill("Berta");await second.waitFor();await second.click();
  await page.getByRole("button",{name:"JSON exportieren (2)",exact:true}).waitFor();
  await search.fill("");await first.waitFor();
  await page.getByRole("button",{name:"Alle sichtbaren auswählen (3)",exact:true}).waitFor();
  const checkedNames=await page.locator('input[type="checkbox"]:checked').count();
  assert.equal(checkedNames,2,"Anna und Clara bleiben ausgewählt, Berta wurde abgewählt");
  assert.equal(await page.getByRole("button",{name:/Auswahl löschen/}).count(),0);
  await page.getByRole("button",{name:"Auswahl beenden",exact:true}).click();
  await page.getByRole("button",{name:"Auswahl",exact:true}).click();
  await page.getByRole("button",{name:"JSON exportieren (0)",exact:true}).waitFor();
  assert.equal(await page.locator('input[type="checkbox"]:checked').count(),0);
  await first.click();
  const exportButton=page.getByRole("button",{name:"JSON exportieren (1)",exact:true});
  await exportButton.click();
  assert.equal(await page.getByRole("radio",{name:"Basisdaten ohne Bankverbindung und Telefonnummern, mit eFZ",exact:true}).isChecked(),true);
  await page.getByRole("button",{name:"Abbrechen",exact:true}).click();assert.equal(exports.length,0);
  for(const scope of ["BASIC","FULL"]) {
   await exportButton.click();
   if(scope === "FULL")await page.getByRole("radio",{name:"Alle Personendaten einschließlich Bankverbindung und eFZ",exact:true}).check();
   const downloadPromise=page.waitForEvent("download");
   await page.getByRole("button",{name:"Exportieren",exact:true}).click();
   const download=await downloadPromise;
   const chunks=[];for await(const chunk of await download.createReadStream())chunks.push(chunk);
   const file=JSON.parse(Buffer.concat(chunks).toString("utf8"));
   assert.equal(file.personen[0].person.efz,"2026-01-02");
   assert.equal("iban" in file.personen[0].person,scope === "FULL");
   assert.equal("telefon" in file.personen[0].person,scope === "FULL");
   assert.equal("telefonFestnetz" in file.personen[0].person,scope === "FULL");
   assert.equal(exports.at(-1).scope,scope);assert.deepEqual(exports.at(-1).ids,[1]);
   await page.getByRole("dialog").waitFor({state:"hidden"});
  }
  assert.deepEqual(errors,[]);
  await page.close();
  console.log(`PASS Personenauswahl ${width}px: dreimal auswählen/abbrechen/neu öffnen ohne alte Auswahl, sichtbare Auswahl ergänzen, Filterwechsel ohne Verlust, sichtbare Abwahl, Zurücksetzen nur mit Auswahl beenden, Exportauswahl Basis/Vollständig mit eFZ, Abbruch ohne Export`);
 }
} finally {await browser.close();}
