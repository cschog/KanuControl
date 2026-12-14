import apiClient from '@/core/api/client/apiClient';
import type {AxiosResponse,InternalAxiosRequestConfig} from 'axios';
export const repetitions=7;
export const scenarios=['TRANSPORT','AUTH','READ','UNCHANGED','NAME','DRAFT'];
export type Fixture={id:number;name:string;staff:number};
export type Status={environment:string;version:string;javaVersion:string;tenant:string;writesEnabled:boolean;fixture:Fixture|null;sources:{id:number;name:string}[]};
export type BackendSample={id:string;timestamp:string;scenario:string;backendMs:number;transactionMs:number;databaseMs:number|null;sqlAvailable:boolean;timings:Record<string,[number,number,number]>;fixtureId:number|null;staff:number};
export type HttpMeasurement={kind:string;requestId:string;totalMs:number;attempts:number;tokenMs:number|null;status:number;protocol:string|null;viaCloudflare:boolean;serverTimings:Record<string,[number,number,number]>;ttfbMs:number|null;dnsMs:number|null;connectMs:number|null;tlsMs:number|null};
export type Sample={scenario:string;iteration:number;httpMs:number;reloadMs:number;actionMs:number;responseJsonBytes:number;backend:BackendSample|null;httpMeasurements?:HttpMeasurement[]};
export type Entry={id:string;createdAt:string;outcome:string;sampleCount:number};
export type Report={id?:string;outcome?:string;format:'KC_ADMIN_PERF_V1'|'KC_ADMIN_PERF_V2';createdAt:string;origin:string;conditions:string;status:Status;samples:Sample[]};
export const getStatus=()=>apiClient.get<Status>('/admin/performance/status',{timeout:15000}).then(r=>r.data);
export const setupFixture=(sourceId:number)=>apiClient.post<Fixture>('/admin/performance/fixture',{sourceId},{timeout:60000}).then(r=>r.data);
function measurementId(){
 if(typeof crypto.randomUUID==='function')return crypto.randomUUID();
 const bytes=crypto.getRandomValues(new Uint8Array(16));bytes[6]=(bytes[6]&15)|64;bytes[8]=(bytes[8]&63)|128;
 const hex=Array.from(bytes,b=>b.toString(16).padStart(2,'0')).join('');return `${hex.slice(0,8)}-${hex.slice(8,12)}-${hex.slice(12,16)}-${hex.slice(16,20)}-${hex.slice(20)}`;
}
function parseTimings(text:unknown):Record<string,[number,number,number]>{
 if(typeof text!=='string')return {};
 try{const parsed=JSON.parse(text);return Object.fromEntries(Object.entries(parsed).filter(([key,value])=>/^[a-z-]{1,40}$/.test(key)&&Array.isArray(value)&&value.length===3&&value.every(n=>typeof n==='number'&&Number.isFinite(n)&&n>=0))) as Record<string,[number,number,number]>;}catch{return {};}
}
function resource(url:string,start:number){
 const entries=performance.getEntriesByName(new URL(url,location.href).href,'resource').filter(e=>e.startTime>=start);return entries[entries.length-1] as PerformanceResourceTiming|undefined;
}
function network(entry:PerformanceResourceTiming|undefined){return {
 protocol:entry?.nextHopProtocol||null,ttfbMs:entry&&entry.requestStart>0?Math.max(0,entry.responseStart-entry.requestStart):null,
 dnsMs:entry?Math.max(0,entry.domainLookupEnd-entry.domainLookupStart):null,
 connectMs:entry?Math.max(0,entry.connectEnd-entry.connectStart):null,
 tlsMs:entry&&entry.secureConnectionStart>0?Math.max(0,entry.connectEnd-entry.secureConnectionStart):null,
};}
export async function collectSample(scenario:string,iteration:number,signal:AbortSignal):Promise<Sample>{
 const start=performance.now(),httpMeasurements:HttpMeasurement[]=[];
 const call=async(kind:string,url:string,data?:unknown)=>{
  const requestId=measurementId(),begin=performance.now();
  const config={signal,timeout:30000,headers:{'X-KC-Measure':requestId}};
  const record=(response:AxiosResponse)=>{
   httpMeasurements.push({kind,requestId,totalMs:performance.now()-begin,status:response.status,attempts:(response.config as InternalAxiosRequestConfig&{kcAttempts?:number}).kcAttempts??1,
    tokenMs:(response.config as InternalAxiosRequestConfig&{kcTokenMs?:number}).kcTokenMs??null,
    serverTimings:parseTimings(response.headers['x-kc-request-metrics']),viaCloudflare:Boolean(response.headers['cf-ray']),
    ...network(resource(apiClient.getUri(response.config),begin))});
  };
  try{const response:AxiosResponse=data===undefined?await apiClient.get(url,config):await apiClient.post(url,data,config);record(response);return response;}
  catch(error){const response=(error as {response?:AxiosResponse}).response;if(response)record(response);throw error;}
 };
 let backend:BackendSample|null=null,responseJsonBytes=0;
 if(scenario==='TRANSPORT'){
  const requestId=measurementId(),url='/api/admin/performance/probe',begin=performance.now();
  const response=await fetch(url,{signal,credentials:'omit',cache:'no-store',headers:{'X-KC-Measure':requestId}});
  const body=await response.text();
  if(response.status!==401)throw new Error(`Transportprobe: HTTP ${response.status} statt erwarteter 401.`);
  responseJsonBytes=new TextEncoder().encode(body).byteLength;
  httpMeasurements.push({kind:'TRANSPORT',requestId,totalMs:performance.now()-begin,tokenMs:0,attempts:1,status:response.status,
   viaCloudflare:Boolean(response.headers.get('cf-ray')),serverTimings:parseTimings(response.headers.get('x-kc-request-metrics')),...network(resource(url,begin))});
 }else{
  const response=scenario==='AUTH'?await call('AUTH','/admin/performance/ping')
   :scenario==='READ'?await call('READ','/admin/performance/probe')
   :await call('SAVE','/admin/performance/save',{scenario});
  backend=response.data;responseJsonBytes=new TextEncoder().encode(JSON.stringify(response.data)).byteLength;
 }
 const httpMs=performance.now()-start,reloadStart=performance.now();
 if(!['TRANSPORT','AUTH','READ'].includes(scenario))await Promise.all([
  call('LIST','/veranstaltungen?page=0&size=1000&sort=beginnDatum,desc'),
  (async()=>{await call('SCHEMA','/active-schema');await call('ACTIVE','/veranstaltungen/aktiv').catch(e=>{if(e.response?.status!==404)throw e;});})(),
 ]);
 const reloadMs=['TRANSPORT','AUTH','READ'].includes(scenario)?0:performance.now()-reloadStart;
 return {scenario,iteration,httpMs,reloadMs,actionMs:performance.now()-start,responseJsonBytes,backend,httpMeasurements};
}
const median=(values:number[])=>{const sorted=[...values].sort((a,b)=>a-b);const mid=Math.floor(sorted.length/2);return sorted.length%2?sorted[mid]:(sorted[mid-1]+sorted[mid])/2;};
const available=(values:(number|null|undefined)[])=>{const valid=values.filter((n):n is number=>typeof n==='number'&&Number.isFinite(n));return valid.length?median(valid):undefined;};
export function summary(samples:Sample[],scenario:string){
 const matching=samples.filter(s=>s.scenario===scenario);if(!matching.length)return null;
 return {count:matching.length,action:available(matching.map(s=>s.actionMs)),http:available(matching.map(s=>s.httpMs)),reload:available(matching.map(s=>s.reloadMs)),
  backend:available(matching.map(s=>s.backend?.backendMs)),database:available(matching.map(s=>s.backend?.databaseMs)),
  sql:available(matching.map(s=>s.backend?.timings['jdbc-execute']?.[0])),commit:available(matching.map(s=>s.backend?.timings['jdbc-commit']?.[1]))};
}
export function httpSummary(samples:Sample[],scenario:string){
 const measurements=samples.filter(s=>s.scenario===scenario).flatMap(s=>s.httpMeasurements??[]);
 return [...new Set(measurements.map(m=>m.kind))].map(kind=>{
  const rows=measurements.filter(m=>m.kind===kind),phase=(name:string)=>available(rows.map(m=>m.serverTimings[name]?.[1]));
  return {kind,count:rows.length,attempts:Math.max(...rows.map(m=>m.attempts??1)),http:available(rows.map(m=>m.totalMs)),token:available(rows.map(m=>m.tokenMs)),server:phase('server-total'),jwt:phase('jwt-decode'),tenant:phase('tenant-initialize'),audit:phase('audit-register'),mvc:phase('mvc'),pool:phase('connection-acquire'),database:phase('jdbc-execute'),commit:phase('jdbc-commit'),sql:available(rows.map(m=>m.serverTimings['jdbc-execute']?.[0])),
   unassigned:available(rows.map(m=>m.serverTimings['server-total']?Math.max(0,m.serverTimings['server-total'][1]-['jwt-decode','tenant-initialize','audit-register','mvc'].reduce((sum,key)=>sum+(m.serverTimings[key]?.[1]??0),0)):null)),
   outside:available(rows.map(m=>m.serverTimings['server-total']?Math.max(0,m.totalMs-(m.tokenMs??0)-m.serverTimings['server-total'][1]):null)),
   protocol:[...new Set(rows.map(m=>m.protocol??'unbekannt'))].join(', '),cloudflare:rows.some(m=>m.viaCloudflare)};
 });
}
export function parseReport(text:string):Report{
 const report=JSON.parse(text);
 if(!['KC_ADMIN_PERF_V1','KC_ADMIN_PERF_V2'].includes(report?.format)||!report.status||typeof report.status.environment!=='string'||typeof report.createdAt!=='string'||!Array.isArray(report.samples)||report.samples.length>64)throw new Error('Keine gültige KC-Vergleichsdatei.');
 for(const row of report.samples)if(!scenarios.includes(row.scenario)||![row.actionMs,row.httpMs,row.reloadMs].every(n=>typeof n==='number'&&Number.isFinite(n)&&n>=0)||(row.scenario!=='TRANSPORT'&&!(typeof row.backend?.backendMs==='number'&&Number.isFinite(row.backend.backendMs))))throw new Error('Ungültige Messwerte in der Vergleichsdatei.');
 return report;
}
export const getHistory=(page=0)=>apiClient.get<Entry[]>('/admin/performance/runs',{params:{page},timeout:15000}).then(r=>r.data);
export const getRun=(id:string)=>apiClient.get<Report>(`/admin/performance/runs/${id}`,{timeout:15000}).then(r=>r.data);
export const saveRun=(expectedTenant:string,outcome:string,samples:Sample[])=>apiClient.post<Report>('/admin/performance/runs',{expectedTenant,outcome,samples},{timeout:15000}).then(r=>r.data);
export const prepareFixture=()=>apiClient.post('/admin/performance/prepare',{}, {timeout:30000});
