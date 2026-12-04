import assert from 'node:assert/strict';
import {chromium,webkit,expect} from '@playwright/test';
for(const [name,engine] of Object.entries({chromium,webkit})) {
 const browser=await engine.launch();
 try {
  for(const viewport of [{width:1280,height:900},{width:768,height:1024},{width:390,height:844}]) {
   const page=await browser.newPage({viewport});page.setDefaultTimeout(10000);
   const errors=[];page.on('pageerror',e=>errors.push(e.message));
   let saved=null,writes=0;
   await page.route('**/api/**',async route=>{
    const path=new URL(route.request().url()).pathname;
    if(!path.startsWith('/api/'))return route.continue();
    if(path==='/api/vermietung/veranstalter' && route.request().method()==='POST' || path==='/api/vermietung/veranstalter/7' && route.request().method()==='PUT') {
     writes++;saved={...route.request().postDataJSON(),id:7,buchungen:0};
     return route.fulfill({json:saved});
    }
    return route.fulfill({json:path==='/api/vermietung/veranstalter'&&saved?[saved]:[]});
   });
   await page.goto('http://127.0.0.1:5177/tests/veranstalter-kontakt/index.html');
   await page.getByRole('button',{name:'Neuer Veranstalter',exact:true}).click();
   await page.getByRole('textbox',{name:'Veranstaltername',exact:true}).fill('Schule Musterstadt');
   await page.getByRole('textbox',{name:'Abkürzung',exact:true}).fill('SM');
   const email=page.getByRole('textbox',{name:'E-Mail',exact:true}),phone=page.getByRole('textbox',{name:'Telefon',exact:true});
   await email.fill('  schule@example.org  ');await phone.fill('  +49 123 456  ');
   await page.getByRole('button',{name:'Speichern',exact:true}).click();
   await expect(page.getByRole('button',{name:'Ändern',exact:true})).toBeVisible();
   assert.equal(saved.email,'schule@example.org');assert.equal(saved.telefon,'+49 123 456');
   await expect(email).toHaveValue('schule@example.org');await expect(phone).toHaveValue('+49 123 456');
   await page.getByRole('button',{name:'Ändern',exact:true}).click();
   await email.fill('');await phone.fill('');
   await page.getByRole('button',{name:'Speichern',exact:true}).click();
   await expect(page.getByRole('button',{name:'Ändern',exact:true})).toBeVisible();
   assert.equal(saved.email,'');assert.equal(saved.telefon,'');assert.equal(writes,2);
   assert.ok(await page.evaluate(()=>document.documentElement.scrollWidth<=innerWidth+1));
   assert.deepEqual(errors,[]);
   console.log(`PASS ${name} ${viewport.width}x${viewport.height}: Kontakt anlegen, bearbeiten, leeren, Umbruch`);
   await page.close();
  }
 } finally {await browser.close();}
}
