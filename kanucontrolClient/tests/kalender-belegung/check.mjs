import assert from 'node:assert/strict';
import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import ts from 'typescript';
const source=readFileSync(new URL('../../src/vermietung/utils/kalenderBelegung.ts',import.meta.url),'utf8');
const {outputText}=ts.transpileModule(source,{compilerOptions:{target:ts.ScriptTarget.ES2022,module:ts.ModuleKind.ESNext}});
const {tagesanteil,sperrenAmTag}=await import(`data:text/javascript;base64,${Buffer.from(outputText).toString('base64')}`);
const sperren=[{id:1,objektId:7,von:'2027-06-13T14:00:00',bis:'2027-06-14T14:00:00',grund:'Nachlauf 2027-006'},{id:2,objektId:7,von:'2027-06-13T16:00:00',bis:'2027-06-14T16:00:00',grund:'Vorlauf 2027-007'}];
test('Anreise, voller Tag und Abreise zeigen genaue Zeitanteile',()=>{
 assert.deepEqual(tagesanteil('2027-06-11T16:00:00','2027-06-13T14:00:00','2027-06-11'),{von:960,bis:1440});
 assert.deepEqual(tagesanteil('2027-06-11T16:00:00','2027-06-13T14:00:00','2027-06-12'),{von:0,bis:1440});
 assert.deepEqual(tagesanteil('2027-06-11T16:00:00','2027-06-13T14:00:00','2027-06-13'),{von:0,bis:840});
});
test('Mitternacht bleibt exklusive Grenze, keine Phantom-Belegung am Folgetag',()=>{assert.equal(tagesanteil('2027-06-11T16:00:00','2027-06-13T00:00:00','2027-06-13'),null);});
test('13. und 14. Juni: Vor- und Nachlauf vereinigen sich mit beiden Gründen',()=>{
 for(const [datum,von,bis]of [['2027-06-13',840,1440],['2027-06-14',0,960]]){const gruppen=sperrenAmTag(sperren,datum);assert.equal(gruppen.length,1);assert.equal(gruppen[0].von,von);assert.equal(gruppen[0].bis,bis);assert.equal(gruppen[0].quellen.length,2);}
 assert.equal(sperren.length,2);
});
test('Freie Lücken und verschiedene Mietobjekte bleiben getrennt',()=>{
 const frei=[...sperren,{id:3,objektId:7,von:'2027-06-13T10:00:00',bis:'2027-06-13T11:00:00',grund:'Wartung'},{...sperren[0],id:4,objektId:8}];
 assert.equal(sperrenAmTag(frei,'2027-06-13').length,3);
 assert.equal(sperrenAmTag(sperren,'2027-06-15').length,0);
});
test('Angrenzende Sperren verschmelzen, auch bei umgekehrter Eingabereihenfolge',()=>{
 const liste=[{...sperren[0],von:'2027-06-13T10:00:00',bis:'2027-06-13T12:00:00'},{...sperren[1],von:'2027-06-13T12:00:00',bis:'2027-06-13T14:00:00'}];assert.equal(sperrenAmTag(liste.reverse(),'2027-06-13').length,1);
});
