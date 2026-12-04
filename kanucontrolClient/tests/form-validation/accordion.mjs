import assert from 'node:assert/strict';
import {chromium,webkit} from '@playwright/test';
for(const [name,engine] of Object.entries({chromium,webkit})) {
 const browser=await engine.launch();
 try {
  const page=await browser.newPage({viewport:{width:390,height:844}});
  await page.goto('http://127.0.0.1:5177/tests/form-validation/index.html');
  await page.getByRole('button',{name:'Speichern'}).click();
  await page.waitForTimeout(700);
  assert.equal(await page.getByRole('button',{name:'Weitere Angaben'}).getAttribute('aria-expanded'),'true');
  assert.equal(await page.getByRole('textbox',{name:'Pflichtangabe'}).getAttribute('aria-invalid'),'true');
  assert.ok(await page.getByRole('textbox',{name:'Pflichtangabe'}).evaluate(el=>{const r=el.getBoundingClientRect();return r.top>=0&&r.bottom<=innerHeight&&document.activeElement===el;}));
  assert.ok(await page.getByRole('alert').isVisible());
  await page.getByRole('textbox',{name:'Pflichtangabe'}).fill('Korrigiert');
  assert.notEqual(await page.getByRole('textbox',{name:'Pflichtangabe'}).getAttribute('aria-invalid'),'true');
  console.log(`PASS ${name}: geschlossenes Accordion, Fehler außerhalb Sichtbereich, Fokus, Korrektur`);
 } finally {await browser.close();}
}
