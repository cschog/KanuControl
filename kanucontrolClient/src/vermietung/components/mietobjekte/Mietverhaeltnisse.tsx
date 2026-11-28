import { useEffect, useState } from "react";
import { Alert, Box, Button, Checkbox, FormControlLabel, MenuItem, Stack, Table, TableBody, TableCell, TableHead, TableRow, TextField, Typography } from "@mui/material";
import { useNavigate } from "react-router-dom";
import apiClient from "@/core/api/client/apiClient";
import { PersonAutocomplete } from "@/core/components/person/PersonAutocomplete";
import { VereinAutocomplete } from "@/core/components/verein/VereinAutocomplete";
import type { PersonRef } from "@/core/api/types/person/PersonRef";
import type { VereinRef } from "@/core/api/types/verein/VereinRef";
import { getMietbereiche } from "@/vermietung/api/mietbereichApi";
import type { Mietbereich } from "@/vermietung/types/Mietbereich";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
interface Vertrag {id:number;mietobjektId:number;mieterId:number;beginn:string;ende:string|null;status:string;wiederkehrend:boolean;}
interface Periode {buchungId:number;jahr:number;betrag:number;saldo:number;status:string;}
const base="/vermietung/mietverhaeltnisse";
const euro=(n:number)=>Number(n).toLocaleString("de-DE",{style:"currency",currency:"EUR"});
export default function Mietverhaeltnisse({mietobjektId,wiederkehrendErlaubt}:{mietobjektId:number;wiederkehrendErlaubt:boolean}) {
 const navigate=useNavigate();
 const [vertraege,setVertraege]=useState<Vertrag[]>([]),[bereiche,setBereiche]=useState<Mietbereich[]>([]),[perioden,setPerioden]=useState<Periode[]>([]);
 const [id,setId]=useState<number|"">(""),[mieter,setMieter]=useState<PersonRef>(),[veranstalter,setVeranstalter]=useState<VereinRef>();
 const [beginn,setBeginn]=useState(""),[ende,setEnde]=useState(""),[wiederkehrend,setWiederkehrend]=useState(wiederkehrendErlaubt);
 const [auswahl,setAuswahl]=useState<Record<number,number>>({}),[bemerkung,setBemerkung]=useState("");
 const [jahr,setJahr]=useState(Number(new Intl.DateTimeFormat("sv-SE",{timeZone:"Europe/Berlin",year:"numeric"}).format(new Date()))+1);
 const [fehler,setFehler]=useState(""),[busy,setBusy]=useState(false),[neu,setNeu]=useState(false);
 async function laden(){const r=await apiClient.get<Vertrag[]>(base);setVertraege(r.data.filter(v=>v.mietobjektId===mietobjektId));}
 async function ladenPerioden(n:number){const r=await apiClient.get<Periode[]>(`${base}/${n}/perioden`);setPerioden(r.data);}
 useEffect(()=>{let aktiv=true;setId("");setPerioden([]);Promise.all([apiClient.get<Vertrag[]>(base),getMietbereiche(mietobjektId)]).then(([v,b])=>{if(aktiv){setVertraege(v.data.filter(x=>x.mietobjektId===mietobjektId));setBereiche(b.filter(x=>x.berechnungsart==="GANZJAEHRIG"));}}).catch(e=>{if(aktiv)setFehler(getApiErrorMessage(e));});return()=>{aktiv=false;};},[mietobjektId]);
 useEffect(()=>{let aktiv=true;setPerioden([]);if(id)apiClient.get<Periode[]>(`${base}/${id}/perioden`).then(r=>{if(aktiv)setPerioden(r.data);}).catch(e=>{if(aktiv)setFehler(getApiErrorMessage(e));});return()=>{aktiv=false;};},[id]);
 async function aktion(fn:()=>Promise<void>){if(busy)return;setBusy(true);setFehler("");try{await fn();}catch(e){setFehler(getApiErrorMessage(e));}finally{setBusy(false);}}
 const vertrag=vertraege.find(v=>v.id===id);
 return <Stack spacing={2} sx={{mt:2}}><Typography variant="h6">Mietverhältnisse und Jahresperioden</Typography>
 {fehler&&<Alert severity="error">{fehler}</Alert>}
 <TextField select label="Mietverhältnis" value={id} disabled={busy} onChange={e=>setId(Number(e.target.value))}><MenuItem value="">Bitte auswählen</MenuItem>{vertraege.map(v=><MenuItem key={v.id} value={v.id}>Vertrag {v.id} · Mieter {v.mieterId} · ab {v.beginn} · {v.status}</MenuItem>)}</TextField>
 <Button disabled={busy} onClick={()=>setNeu(v=>!v)}>Neues Mietverhältnis</Button>
 {neu&&<Box component="form" onSubmit={e=>{e.preventDefault();void aktion(async()=>{
  const r=await apiClient.post<Vertrag>(base,{mietobjektId,mieterId:mieter?.id,veranstalterVereinId:veranstalter?.id,beginn,ende:ende||null,wiederkehrend:wiederkehrend&&wiederkehrendErlaubt,bereiche:auswahl,bemerkung});
  await laden();setId(r.data.id);setNeu(false);
 });}} sx={{display:"grid",gridTemplateColumns:{xs:"1fr",md:"1fr 1fr"},gap:2}}>
 <PersonAutocomplete label="Mieter" value={mieter} onChange={v=>setMieter(v??undefined)} disabled={busy}/>
 <VereinAutocomplete label="Veranstalter (optional)" value={veranstalter} onChange={v=>setVeranstalter(v??undefined)} disabled={busy}/>
 <TextField required type="date" label="Vertragsbeginn" value={beginn} onChange={e=>setBeginn(e.target.value)} slotProps={{inputLabel:{shrink:true}}}/>
 <TextField type="date" label="Vertragsende (optional)" value={ende} onChange={e=>setEnde(e.target.value)} slotProps={{inputLabel:{shrink:true}}}/>
 <FormControlLabel label="Jährlich wiederkehrend" control={<Checkbox checked={wiederkehrend&&wiederkehrendErlaubt} disabled={!wiederkehrendErlaubt||busy} onChange={(_,v)=>setWiederkehrend(v)}/>}/>
 <TextField label="Bemerkungen" value={bemerkung} onChange={e=>setBemerkung(e.target.value)} slotProps={{htmlInput:{maxLength:4000}}}/>
 {bereiche.map(b=><Stack key={b.id} direction="row" spacing={1}><FormControlLabel label={b.bezeichnung} control={<Checkbox checked={!!auswahl[b.id]} onChange={(_,v)=>setAuswahl(a=>{const n={...a};if(v)n[b.id]=1;else delete n[b.id];return n;})}/>}/>{!!auswahl[b.id]&&<TextField label="Anzahl" type="number" value={auswahl[b.id]} slotProps={{htmlInput:{min:1,step:1}}} onChange={e=>setAuswahl(a=>({...a,[b.id]:Math.max(1,Math.trunc(Number(e.target.value)))}))}/>}</Stack>)}
 {!bereiche.length&&<Alert severity="info">Bitte zunächst Mietbereiche mit Berechnungsart „Ganzjährig“ und gültigen Jahrespreisen anlegen.</Alert>}
 <Button type="submit" variant="contained" disabled={busy||!mieter?.id||!Object.keys(auswahl).length}>Vertrag und erste Jahresperiode anlegen</Button>
 </Box>}
 {vertrag&&<><Typography>Vertragsbeginn: {vertrag.beginn} · Ende: {vertrag.ende??"offen"} · {vertrag.status}</Typography>
 {vertrag.status==="AKTIV"&&<Stack direction={{xs:"column",sm:"row"}} spacing={1}>
 <TextField label="Mietjahr" type="number" value={jahr} onChange={e=>setJahr(Number(e.target.value))} slotProps={{htmlInput:{min:1900,max:2998}}}/>
 <Button disabled={busy} onClick={()=>void aktion(async()=>{await apiClient.post(`${base}/${id}/perioden/${jahr}`);await ladenPerioden(Number(id));})}>Jahresperiode vorbereiten</Button>
 <TextField type="date" label="Vertragsende" value={ende} onChange={e=>setEnde(e.target.value)} slotProps={{inputLabel:{shrink:true}}}/>
 <Button disabled={busy||!ende} onClick={()=>void aktion(async()=>{await apiClient.post(`${base}/${id}/beenden`,{ende});await laden();})}>Vertrag beenden</Button>
 </Stack>}
 <Box sx={{overflowX:"auto"}}><Table size="small"><TableHead><TableRow>{["Jahr","Miete","Offen / Guthaben (−)","Status","Abrechnung"].map(x=><TableCell key={x}>{x}</TableCell>)}</TableRow></TableHead><TableBody>{perioden.map(p=><TableRow key={p.buchungId}><TableCell>{p.jahr}</TableCell><TableCell>{euro(p.betrag)}</TableCell><TableCell>{euro(p.saldo)}</TableCell><TableCell>{p.status}</TableCell><TableCell><Button onClick={()=>navigate(`/vermietung/buchungen?buchungId=${p.buchungId}`)}>Öffnen</Button></TableCell></TableRow>)}</TableBody></Table></Box>
 </>}
 </Stack>;
}
