import { useUnsavedChanges } from '@/core/validation/unsavedChanges';
import {useEffect,useRef,useState} from 'react';
import {Accordion,AccordionDetails,AccordionSummary,Alert,Box,Button,Checkbox,FormControlLabel,LinearProgress,MenuItem,Stack,Table,TableBody,TableCell,TableContainer,TableHead,TableRow,TextField,Typography} from '@mui/material';
import {errorMessage} from '@/core/validation/formValidation';
import {collectSample,prepareFixture,getHistory,getRun,saveRun,Entry,getStatus,parseReport,setupFixture,summary,httpSummary,repetitions,scenarios,Report,Sample,Status} from './performanceComparison';
const cases=scenarios;
const labels:Record<string,string>={TRANSPORT:'Transport ohne Anmeldung',AUTH:'Anmeldung / Filter',READ:'Lesen / Datenbank',UNCHANGED:'Unverändert speichern',NAME:'Name ändern',DRAFT:'Programmentwurf ändern'};
const ms=(n:number|undefined)=>n===undefined?'–':`${n.toFixed(1)} ms`;
export default function PerformanceComparisonPage(){
 const [status,setStatus]=useState<Status|null>(null),[error,setError]=useState(''),[running,setRunning]=useState(false),[progress,setProgress]=useState('');
 const [sourceId,setSourceId]=useState(''),[writes,setWrites]=useState(false),[ack,setAck]=useState(false),[samples,setSamples]=useState<Sample[]>([]),[baseline,setBaseline]=useState<Report|null>(null),[createdAt,setCreatedAt]=useState('');
 const [view,setView]=useState<Report|null>(null),[comparisonRun,setComparisonRun]=useState('');
 const shownSamples=view?.samples??samples;
 const shownStatus=view?.status??status;
 const [history,setHistory]=useState<Entry[]>([]),[historyPage,setHistoryPage]=useState(0),[selectedRun,setSelectedRun]=useState(''),[persisted,setPersisted]=useState(false);
 useUnsavedChanges(running);
 const control=useRef<AbortController|null>(null),stop=useRef(false),busy=useRef(false);
 useEffect(()=>{let mounted=true;getHistory().then(rows=>{if(mounted)setHistory(rows);}).catch(()=>{if(mounted)setError('Die Ergebnishistorie konnte nicht geladen werden.');});getStatus().then(s=>{if(mounted){setStatus(s);if(s.sources.length===1)setSourceId(String(s.sources[0].id));}}).catch(e=>{if(mounted)setError(errorMessage(e));});return()=>{mounted=false;stop.current=true;control.current?.abort();};},[]);
 const start=async()=>{
  if(busy.current||!status||(writes&&(!ack||!status.writesEnabled||!status.fixture)))return;
  busy.current=true;stop.current=false;setView(null);setSelectedRun('');setRunning(true);setError('');setSamples([]);setCreatedAt(new Date().toISOString());setPersisted(false);const measured:Sample[]=[];let outcome='COMPLETE';
  try{
   if(writes){setProgress('Ausgangszustand der Testkopie vorbereiten');await prepareFixture();}
   for(const scenario of writes?cases:['TRANSPORT','AUTH','READ']){
    // One warm-up, then seven measured requests; no parallel load generation.
    for(let i=0;i<=repetitions;i++){
     if(stop.current){outcome='STOPPED';return;}
     setProgress(`${labels[scenario]}: ${i===0?'Aufwärmen':`${i}/${repetitions}`}`);
     control.current=new AbortController();
     const sample=await collectSample(scenario,i,control.current.signal);
     if(i>0){measured.push(sample);setSamples([...measured]);}
    }
   }
   setProgress('Abgeschlossen');setStatus(await getStatus());
  }catch(e){outcome='ERROR';setError(errorMessage(e));setProgress('Mit Fehler beendet. Teilmessungen bleiben sichtbar.');}
  finally{
   if(stop.current&&outcome==='COMPLETE')outcome='STOPPED';
   try{const saved=await saveRun(status.tenant,outcome,measured);setCreatedAt(saved.createdAt);setPersisted(true);try{setHistory(await getHistory());setHistoryPage(0);}catch{setError(previous=>`${previous} Messlauf gespeichert; die Historie konnte nicht aktualisiert werden.`.trim());}}
   catch{setError(previous=>`${previous} Die dauerhafte Speicherung konnte nicht bestätigt werden. Bitte das Ergebnis herunterladen.`.trim());}
   setRunning(false);busy.current=false;control.current=null;if(stop.current)setProgress('Beendet nach dem laufenden Vorgang.');
  }
 };
 const setup=async()=>{
  if(busy.current||!sourceId)return;busy.current=true;setRunning(true);setError('');
  try{await setupFixture(Number(sourceId));setStatus(await getStatus());setProgress('Testkopie eingerichtet.');}catch(e){setError(errorMessage(e));}finally{busy.current=false;setRunning(false);}
 };
 const download=()=>{
  if(!status||!shownSamples.length)return;
  const report:Report=view??{format:'KC_ADMIN_PERF_V2',createdAt,origin:location.origin,
   conditions:'ADMIN-Test V2: 1 Aufwärmung + 7 Messungen je Fall, sequenziell, Browser ohne künstliche Drosselung. Backend-Speicherpfad mit Sicherheitsprüfungen, danach drei GET-Reloads. Kein vollständiger Formular-/Paint-Test.',status,samples};
  const url=URL.createObjectURL(new Blob([JSON.stringify(report,null,2)],{type:'application/json'}));const a=document.createElement('a');a.href=url;a.download=`kc-performance-${report.status.environment}-${report.createdAt.replace(/[:.]/g,'-')}.json`;a.click();URL.revokeObjectURL(url);
 };
 return <Box sx={{maxWidth:1100,mx:'auto',p:2}}>
  <Typography variant="h5" gutterBottom>Performance-Vergleich</Typography>
  <Typography paragraph>Wiederholbarer Vergleich auf DEV, TEST und PROD. Ein Aufwärmlauf und sieben Messungen je Fall laufen nacheinander. Vor Speichertests werden Name und Programmentwurf der Testkopie auf feste Ausgangswerte gesetzt. Ergebnisse lassen sich als Datei vergleichen.</Typography>
  {error&&<Alert severity="error" sx={{mb:2}}>{error}</Alert>}
  {status?<Alert severity="info" sx={{mb:2}}>Umgebung: {status.environment} · KC {status.version} · Java {status.javaVersion} · Mandant: {status.tenant}</Alert>:<Typography>Status wird geladen …</Typography>}
  <Typography variant="h6">Testveranstaltung</Typography>
  {status?.fixture?<Typography sx={{mb:2}}>{status.fixture.name} (ID {status.fixture.id}), inaktiv, Hauptleitung plus {status.fixture.staff} Mitarbeiter.</Typography>:<>
   <Typography paragraph>Für Speichertests wird einmalig eine inaktive Kopie von Ardeche 2026 im EKC-Mandanten angelegt. Übernommen werden Veranstaltungsdaten, Programmentwurf, Planung und Leitung/Mitarbeiter-Zuordnungen. Zahlungen und Abrechnungen werden nicht kopiert.</Typography>
   <Stack direction={{xs:'column',sm:'row'}} gap={2} sx={{mb:2}}>
    <TextField select label="Quelle der Testkopie" value={sourceId} onChange={e=>setSourceId(e.target.value)} disabled={running} sx={{minWidth:240}}>{status?.sources.map(s=><MenuItem key={s.id} value={String(s.id)}>{s.name} (ID {s.id})</MenuItem>)}</TextField>
    <Button variant="outlined" onClick={setup} disabled={running||!status?.writesEnabled||!sourceId}>Testkopie anlegen</Button>
   </Stack>
  </>}
  {status&&!status.writesEnabled&&<Alert severity="info" sx={{mb:2}}>Speichertests sind für diese Umgebung oder diesen Mandanten noch nicht freigegeben. Der Lesetest ist verfügbar.</Alert>}
  <FormControlLabel control={<Checkbox checked={writes} onChange={e=>{setWrites(e.target.checked);setAck(false);}} disabled={running||!status?.fixture||!status?.writesEnabled}/>} label="Echte Speichertests einschließen"/>
  {writes&&<Alert severity="warning" sx={{mb:2}}><FormControlLabel control={<Checkbox checked={ack} onChange={e=>setAck(e.target.checked)} disabled={running}/>} label={`Namen und Programmentwurf der Testkopie ${status?.fixture?.name} dürfen für diesen Lauf geändert werden. Die Testkopie wird ausschließlich für Tests verwendet.`}/></Alert>}
  <Stack direction="row" flexWrap="wrap" gap={1} sx={{my:2}}>
   <Button variant="contained" onClick={start} disabled={running||!status||(writes&&!ack)}>Vergleich starten</Button>
   <Button onClick={()=>{stop.current=true;setProgress('Der laufende Vorgang wird noch beendet.');}} disabled={!running}>Nach diesem Vorgang beenden</Button>
   <Button onClick={download} disabled={running||!shownSamples.length}>Ergebnis herunterladen</Button>
   <Button component="label" disabled={running}>Vergleichsdatei laden<input hidden type="file" accept="application/json,.json" onChange={async e=>{const file=e.target.files?.[0];e.target.value='';if(!file)return;try{if(file.size>500000)throw new Error('Die Datei ist zu groß.');setBaseline(parseReport(await file.text()));setError('');}catch(err){setError(errorMessage(err));}}}/></Button>
  </Stack>
  {running&&<LinearProgress/>}<Typography role="status" sx={{my:1}}>{progress}</Typography>
  <Typography variant="h6" sx={{mt:2}}>Gespeicherte Messläufe</Typography>
  <Stack direction={{xs:'column',sm:'row'}} gap={1} sx={{my:1}}>
   <TextField select label="Messlauf anzeigen" value={selectedRun} onChange={async e=>{setSelectedRun(e.target.value);try{setView(await getRun(e.target.value));}catch(err){setError(errorMessage(err));}}} disabled={running} sx={{minWidth:260}}>{history.map(h=><MenuItem key={h.id} value={h.id}>{new Date(h.createdAt).toLocaleString('de-DE')} · {h.outcome} · {h.sampleCount} Messungen</MenuItem>)}</TextField>
   <TextField select label="Mit Messlauf vergleichen" value={history.some(h=>h.id===comparisonRun)?comparisonRun:''} onChange={async e=>{setComparisonRun(e.target.value);try{setBaseline(e.target.value?await getRun(e.target.value):null);}catch(err){setError(errorMessage(err));}}} disabled={running} sx={{minWidth:260}}><MenuItem value="">Kein Vergleich</MenuItem>{history.map(h=><MenuItem key={h.id} value={h.id}>{new Date(h.createdAt).toLocaleString('de-DE')} · {h.outcome} · {h.sampleCount} Messungen</MenuItem>)}</TextField>
   <Button disabled={running||historyPage===0} onClick={async()=>{try{const page=historyPage-1;setHistory(await getHistory(page));setHistoryPage(page);setSelectedRun('');}catch(err){setError(errorMessage(err));}}}>Neuere</Button>
   <Button disabled={running||history.length<20} onClick={async()=>{try{const page=historyPage+1;setHistory(await getHistory(page));setHistoryPage(page);setSelectedRun('');}catch(err){setError(errorMessage(err));}}}>Ältere</Button>
  </Stack>
  {persisted&&<Alert severity="success">Messlauf dauerhaft gespeichert.</Alert>}
  <Typography variant="body2">Die Historie liegt im aktuellen Mandanten und in dieser Umgebung. Dateien aus DEV, TEST oder PROD können zusätzlich als Vergleich geladen werden.</Typography>
  {view&&<Typography>Anzeige: {view.status.environment}, KC {view.status.version}, Java {view.status.javaVersion}, {new Date(view.createdAt).toLocaleString('de-DE')}</Typography>}
  {baseline&&<Typography>Vergleich: {baseline.status.environment}, KC {baseline.status.version}, Java {baseline.status.javaVersion}, {new Date(baseline.createdAt).toLocaleString('de-DE')}</Typography>}
  {baseline&&shownStatus&&(baseline.status.version!==shownStatus.version||baseline.status.javaVersion!==shownStatus.javaVersion)&&<Alert severity="info">Versionen unterscheiden sich. Unterschiede sind keine isolierte Messung der Umgebungsgeschwindigkeit.</Alert>}
  <TableContainer><Table size="small" aria-label="Performance-Ergebnisse"><TableHead><TableRow><TableCell>Fall</TableCell><TableCell>Messungen</TableCell><TableCell>Gesamt, Median</TableCell><TableCell>HTTP, Median</TableCell><TableCell>Test-Service, Median</TableCell><TableCell>Reloads, Median</TableCell><TableCell>DB, Median</TableCell><TableCell>SQL-Anzahl</TableCell><TableCell>Commit, Median</TableCell><TableCell>Vergleich gesamt</TableCell></TableRow></TableHead><TableBody>{cases.map(c=>{const s=summary(shownSamples,c),b=baseline?summary(baseline.samples,c):null;return <TableRow key={c}><TableCell>{labels[c]}</TableCell><TableCell>{s?.count??0}</TableCell><TableCell>{ms(s?.action)}</TableCell><TableCell>{ms(s?.http)}</TableCell><TableCell>{ms(s?.backend)}</TableCell><TableCell>{ms(s?.reload)}</TableCell><TableCell>{ms(s?.database)}</TableCell><TableCell>{s?.sql??'–'}</TableCell><TableCell>{ms(s?.commit)}</TableCell><TableCell>{ms(b?.action)}</TableCell></TableRow>;})}</TableBody></Table></TableContainer>
  <Accordion sx={{mt:2}}><AccordionSummary expandIcon={<span>▾</span>}>HTTP- und Serverphasen</AccordionSummary><AccordionDetails>
   <Typography variant="body2" paragraph>Jede Anfrage wird einzeln erfasst. Server-Gesamtzeit umfasst die Filter und die MVC-Verarbeitung bis zur vorbereiteten Antwort. Token ist die clientseitige Tokenprüfung/-erneuerung. SQL und Commit liegen innerhalb der Serverphasen und dürfen nicht dazuaddiert werden. „Außerhalb Server“ enthält Transport, Proxy, Clientverarbeitung und Wartezeiten vor dem Filter; es ist keine reine Netzwerklatenz. Server-Rest ist die verbleibende Zeit außerhalb der getrennten JWT-, Tenant-, Audit- und MVC-Abschnitte. Bei wiederholten HTTP-Versuchen enthält die HTTP-Zeit alle Versuche; Serverheader beschreiben den letzten Versuch.</Typography>
   {!shownSamples.some(s=>s.httpMeasurements?.length)&&<Alert severity="info">Dieser ältere Lauf enthält noch keine HTTP- und Filterphasen. Seine vorhandenen Messwerte bleiben oben vollständig sichtbar.</Alert>}
   <TableContainer><Table size="small" aria-label="HTTP-Serverphasen"><TableHead><TableRow>{['Fall / Anfrage','Versuche max.','HTTP','Token','Server gesamt','JWT','Tenant','Audit','MVC','Pool/Verbindung','SQL-Anzahl','JDBC','Commit','Server-Rest','Außerhalb Server','Protokoll','Cloudflare','Vergleich HTTP','Vergleich Server'].map(h=><TableCell key={h}>{h}</TableCell>)}</TableRow></TableHead><TableBody>{cases.flatMap(c=>httpSummary(shownSamples,c).map(row=>{const b=baseline?httpSummary(baseline.samples,c).find(x=>x.kind===row.kind):undefined;return <TableRow key={`${c}-${row.kind}`}><TableCell>{labels[c]} / {row.kind} ({row.count})</TableCell><TableCell>{row.attempts}</TableCell><TableCell>{ms(row.http)}</TableCell><TableCell>{ms(row.token)}</TableCell><TableCell>{ms(row.server)}</TableCell><TableCell>{ms(row.jwt)}</TableCell><TableCell>{ms(row.tenant)}</TableCell><TableCell>{ms(row.audit)}</TableCell><TableCell>{ms(row.mvc)}</TableCell><TableCell>{ms(row.pool)}</TableCell><TableCell>{row.sql??'–'}</TableCell><TableCell>{ms(row.database)}</TableCell><TableCell>{ms(row.commit)}</TableCell><TableCell>{ms(row.unassigned)}</TableCell><TableCell>{ms(row.outside)}</TableCell><TableCell>{row.protocol}</TableCell><TableCell>{row.cloudflare?'ja':'nein'}</TableCell><TableCell>{ms(b?.http)}</TableCell><TableCell>{ms(b?.server)}</TableCell></TableRow>;}))}</TableBody></Table></TableContainer>
  </AccordionDetails></Accordion>
  <Typography variant="body2" sx={{mt:2}}>Die Speicherfälle verwenden den echten KJFP-Update-Service einschließlich Commit. Die ADMIN-Anfrage enthält zusätzliche Schutzprüfungen. Drei nachfolgende GETs bilden die expliziten Listen-/Kontext-Reloads nach. Formularvalidierung und vollständige Bildschirmdarstellung werden damit nicht gemessen. Kleine Stichproben zeigen Schwankungen; ein langsamer Lauf beweist noch keine Ursache.</Typography>
  <Typography variant="body2" sx={{mt:1}}>Die Test-Service-Spalte misst den inneren Testabschnitt nach den vorgeschalteten Filtern. HTTP minus Backend ist deshalb keine reine Netzwerkzeit; Anmeldung, Audit und weitere Anfrageverarbeitung sind darin ebenfalls enthalten.</Typography>
  <Typography variant="body2" sx={{mt:1}}>Die obere SQL-Anzahl gehört zum inneren Testabschnitt; die HTTP-Serverphasen enthalten auch vorgeschaltete SQLs. SQL-Anzahl und -Zeiten stehen zusätzlich in der Ergebnisdatei, wenn die Backend-Diagnose aktiviert ist. Fehlende Werte werden nicht als null Millisekunden gewertet. Die angegebene JSON-Größe beschreibt die Diagnoseantwort, nicht die fachliche Veranstaltungs-Payload oder komprimierte Netzwerkbytes.</Typography>
 </Box>;
}
