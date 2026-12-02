import assert from "node:assert/strict";
import {mkdir} from "node:fs/promises";
import {chromium} from "playwright";
const browser=await chromium.launch({headless:true});
await mkdir("/private/tmp/kc-mieter-browser",{recursive:true});
try{
 for(const width of [390,1280]){
  const page=await browser.newPage({viewport:{width,height:900}}),errors=[],writes=[];
  page.on("pageerror",e=>errors.push(e.message));
  await page.route("**/api/**",async route=>{
   const req=route.request(),u=new URL(req.url());if(!u.pathname.startsWith("/api/"))return route.continue();
   if(req.method()==="GET"&&u.pathname==="/api/person/vermietung/search/ref")return route.fulfill({json:(u.searchParams.get("search")??"").toLowerCase().includes("imme")?[{id:25,vorname:"Imme",name:"Arink"}]:[]});
   if(req.method()==="POST"&&u.pathname.endsWith("/mieter/schnellanlage")){
    const body=req.postDataJSON();writes.push(body);
    if(body.name==="Doppelt")return route.fulfill({status:409,json:{message:"Mehrere Mieter mit diesem Namen vorhanden."}});
    return route.fulfill({json:{personId:body.name.toLowerCase()==="arink"?25:26,...body,angelegt:body.name.toLowerCase()!=="arink"}});
   }
   throw Error(`Unbekannte Anfrage: ${req.method()} ${u.pathname}`);
  });
  await page.goto("http://127.0.0.1:5188/tests/mieter-schnellanlage/index.html");
  const input=page.getByRole("combobox",{name:"Mieter"});
  await input.fill("Imme Arink");
  await page.getByRole("option",{name:"Arink, Imme",exact:true}).click();
  assert.equal(await page.getByTestId("selected").textContent(),"25");assert.equal(writes.length,0);
  await input.fill("Anna van der Berg");
  assert.equal(await page.getByTestId("selected").textContent(),"keiner","Neue Eingabe muss die vorherige Mieterauswahl aufheben");
  const create=page.getByRole("option",{name:/als Mieter anlegen oder zuordnen/});
  await create.click();
  await page.getByLabel("Vorname",{exact:true}).fill("Anna");await page.getByLabel("Nachname",{exact:true}).fill("van der Berg");
  await page.getByRole("button",{name:"Prüfen und übernehmen"}).click();
  await page.getByText(/Mieter angelegt und ausgewählt/).waitFor();
  await page.getByRole("dialog").waitFor({state:"hidden"});
  assert.equal(await page.getByTestId("selected").textContent(),"26");assert.deepEqual(writes.at(-1),{vorname:"Anna",name:"van der Berg",airbnb:true});
  await page.screenshot({path:`/private/tmp/kc-mieter-browser/auswahl-${width}.png`,fullPage:true});
  await input.fill("IMME ARINK");await create.click();await page.getByRole("button",{name:"Prüfen und übernehmen"}).click();
  await page.getByText(/Vorhandener Mieter ausgewählt/).waitFor();assert.equal(await page.getByTestId("selected").textContent(),"25");
  await input.fill("Alex Doppelt");await create.click();await page.getByRole("button",{name:"Prüfen und übernehmen"}).click();
  await page.getByText("Mehrere Mieter mit diesem Namen vorhanden.",{exact:true}).waitFor();assert.equal(await page.getByTestId("selected").textContent(),"keiner");
  await page.getByRole("button",{name:"Abbrechen",exact:true}).click();
  await page.getByRole("button",{name:"Bearbeitung umschalten"}).click();assert.equal(await input.isDisabled(),true);
  assert.deepEqual(errors,[]);assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth));
  console.log(JSON.stringify({width,passed:true,writes:writes.length}));await page.close();
 }
}finally{await browser.close();}
