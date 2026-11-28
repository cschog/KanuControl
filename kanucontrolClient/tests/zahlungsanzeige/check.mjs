import assert from 'node:assert/strict';
import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import ts from 'typescript';
const source=readFileSync(new URL('../../src/vermietung/utils/zahlungsanzeige.ts',import.meta.url),'utf8');
const {outputText}=ts.transpileModule(source,{compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ESNext}});
const {zahlungsanzeige,verrechnungsnotiz}=await import(`data:text/javascript;base64,${Buffer.from(outputText).toString('base64')}`);
const m=(id,kategorie,art,betrag=107.60,datum='2026-11-24',bemerkung='')=>({id,kategorie,art,betrag,datum,bemerkung});
test('Screenshot: eine Verrechnung, beide IDs, Betrag nur einmal',()=>{
 const liste=[m(1,'MIETE','EINGANG',300),m(2,'KAUTION','EINGANG',250),m(3,'KAUTION','VERRECHNUNG'),m(4,'VERBRAUCHSKOSTEN','VERRECHNUNG')];
 const zeilen=zahlungsanzeige(liste);assert.equal(zeilen.length,3);assert.deepEqual(zeilen[2].ids,[3,4]);assert.equal(zeilen[2].betrag,107.60);assert.equal(zeilen[2].kautionsverrechnung,true);assert.equal(liste.length,4);
});
test('Mehrere Verrechnungen am selben Tag bleiben eigenständige Paare',()=>{
 const zeilen=zahlungsanzeige([m(1,'KAUTION','VERRECHNUNG'),m(2,'VERBRAUCHSKOSTEN','VERRECHNUNG'),m(3,'KAUTION','VERRECHNUNG'),m(4,'VERBRAUCHSKOSTEN','VERRECHNUNG')]);
 assert.equal(zeilen.length,2);assert.deepEqual(zeilen.flatMap(z=>z.ids),[1,2,3,4]);
});
test('Nur gleicher Tag, Betrag und passende Kategorien werden gepaart',()=>{
 assert.equal(zahlungsanzeige([m(1,'KAUTION','VERRECHNUNG'),m(2,'VERBRAUCHSKOSTEN','VERRECHNUNG',100)]).length,2);
 assert.equal(zahlungsanzeige([m(1,'KAUTION','VERRECHNUNG'),m(2,'VERBRAUCHSKOSTEN','VERRECHNUNG',107.60,'2026-11-25')]).length,2);
 assert.equal(zahlungsanzeige([m(1,'KAUTION','VERRECHNUNG'),m(2,'MIETE','VERRECHNUNG')]).length,2);
 assert.equal(zahlungsanzeige([m(1,'KAUTION','EINGANG'),m(2,'VERBRAUCHSKOSTEN','EINGANG')]).length,2);
});
test('Umgekehrte Reihenfolge und unvollständige Altbestände bleiben sichtbar',()=>{
 const zeilen=zahlungsanzeige([m(2,'VERBRAUCHSKOSTEN','VERRECHNUNG'),m(1,'KAUTION','VERRECHNUNG'),m(3,'KAUTION','VERRECHNUNG')]);assert.deepEqual(zeilen[0].ids,[2,1]);assert.equal(zeilen[1].kautionsverrechnung,false);assert.deepEqual(zeilen[1].ids,[3]);
});
test('Automatische Texte entfallen, eigene Notizen bleiben erhalten',()=>{
 const a=zahlungsanzeige([m(1,'KAUTION','VERRECHNUNG',107.60,'2026-11-24','Verrechnung beim Buchungsabschluss'),m(2,'VERBRAUCHSKOSTEN','VERRECHNUNG',107.60,'2026-11-24','Verrechnung aus Kaution beim Buchungsabschluss')])[0];assert.equal(verrechnungsnotiz(a),'');
 const b=zahlungsanzeige([m(1,'KAUTION','VERRECHNUNG',107.60,'2026-11-24','Reinigung'),m(2,'VERBRAUCHSKOSTEN','VERRECHNUNG',107.60,'2026-11-24','Verrechnung aus Kaution: Reinigung')])[0];assert.equal(verrechnungsnotiz(b),'Reinigung');
});
