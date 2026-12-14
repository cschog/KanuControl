import {readFileSync} from 'node:fs';
import vm from 'node:vm';
import assert from 'node:assert/strict';
const source=readFileSync(new URL('./kc-maintenance.js',import.meta.url),'utf8').replace('export default','globalThis.worker =');
async function execute(path,maintenance,method='GET',broken=false,headers={}){
 const calls=[];
 const request=new Request('https://kc.kanucontrol.de'+path,{method,headers:{Authorization:'Bearer test-only', 'X-KC-Measure':'test-only',...headers},...(method==='POST'?{body:'{"scenario":"NAME"}'}:{})});
 const original=new Response('unchanged',{status:200});
 const ctx=vm.createContext({URL,Response,console:{log(){}},fetch:async(input,options)=>{
  calls.push({input,options});
  if(typeof input==='string'){
   if(broken)throw new Error('status unavailable');
   return new Response(JSON.stringify({maintenance}),{headers:{'Content-Type':'application/json'}});
  }
  assert.equal(input,request);return original;
 }});
 vm.runInContext(source,ctx);const result=await ctx.worker.fetch(request);return{calls,result,original,request};
}
let count=0;
for(const path of ['/api/admin/performance/save','/api/veranstaltungen','/api/active-schema','/realms/kc/protocol/openid-connect/token','/resources/keycloak.js']){
 for(const maintenance of [true,false]){
  const r=await execute(path,maintenance,'POST');assert.equal(r.calls.length,1);assert.equal(r.calls[0].input,r.request);assert.equal(r.result,r.original);count++;
 }
}
for(const path of ['/','/admin/performance','/api','/api-lookalike/','/realms-other/']){
 for(const maintenance of [true,false]){
  const r=await execute(path,maintenance,'GET',false,{'Accept':'text/html','Sec-Fetch-Dest':'document','Sec-Fetch-Mode':'navigate'});assert.equal(r.calls[0].input,'https://zwergpiraten.net/kc/status.json');
  assert.equal(r.result.status,maintenance?302:200);assert.equal(r.calls.length,maintenance?1:2);
  if(maintenance)assert.equal(r.result.headers.get('Location'),'https://zwergpiraten.net/kanucontrol-wartungshinweis/');count++;
 }
}
const r=await execute('/',false,'GET',true,{'Accept':'text/html'});assert.equal(r.result,r.original);count++;
for(const path of ['/assets/main.js','/assets/main.css','/sw.js','/manifest.webmanifest','/favicon.ico','/admin/performance']){
 for(const maintenance of [true,false]){
  const r=await execute(path,maintenance,'GET',false,{'Accept':'text/html','Sec-Fetch-Dest':'empty','Sec-Fetch-Mode':'cors'});
  assert.equal(r.calls.length,1);assert.equal(r.result,r.original);count++;
 }
}
for(const headers of [{'Sec-Fetch-Dest':'document'},{'Sec-Fetch-Mode':'navigate'},{'Accept':'text/html,application/xhtml+xml'},{'Accept':'TEXT/HTML; q=1'}]){
 const r=await execute('/admin/performance',true,'GET',false,headers);assert.equal(r.result.status,302);count++;
}
for(const method of ['GET','HEAD','POST']){
 const r=await execute('/',true,method,false,{'Sec-Fetch-Dest':'document'});
 assert.equal(r.result.status,method==='POST'?200:302);count++;
}
const plain=await execute('/assets/main.js',true);assert.equal(plain.calls.length,1);count++;
console.log(`PASS ${count} worker cases: startup-only HTML checks; assets/XHR/API bypass; identical Request/Response; maintenance on/off, deep links, methods and status failure.`);
