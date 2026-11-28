import { useEffect, useState } from "react";
import { Alert, Button, Checkbox, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel, MenuItem, Paper, Stack, TextField, Typography } from "@mui/material";
import dayjs from "dayjs";
import { PufferDauer } from "../buchung/PufferDauer";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { getBuchungspuffer, pruefePufferAuftrag, savePufferAuftrag, type PufferAnsicht, type PufferAuftrag, type PufferVorschau } from "@/vermietung/api/buchungspufferApi";
export default function BuchungspufferVerwaltung({objektId}:{objektId:number}) {
 const [daten,setDaten]=useState<PufferAnsicht|null>(null);
 const [vor,setVor]=useState(0),[nach,setNach]=useState(0),[automatisch,setAutomatisch]=useState(false);
 const [auswahl,setAuswahl]=useState<PufferAuftrag['auswahl']>('KEINE'),[ids,setIds]=useState<number[]>([]);
 const [error,setError]=useState(''),[success,setSuccess]=useState(''),[busy,setBusy]=useState(false),[reload,setReload]=useState(0);
 const [plan,setPlan]=useState<{auftrag:PufferAuftrag;vorschau:PufferVorschau}|null>(null);
 function uebernehmen(d:PufferAnsicht){setDaten(d);setVor(d.vorStunden);setNach(d.nachStunden);setAutomatisch(d.automatisch);setIds([]);}
 useEffect(()=>{let aktiv=true;setDaten(null);setError('');getBuchungspuffer(objektId).then(d=>{if(aktiv)uebernehmen(d);}).catch(e=>{if(aktiv)setError(getApiErrorMessage(e));});return()=>{aktiv=false;};},[objektId,reload]);
 const gueltig=Number.isInteger(vor)&&Number.isInteger(nach)&&vor>=0&&nach>=0&&vor<=8760&&nach<=8760;
 async function vorschau(){if(!daten)return;setBusy(true);setError('');setSuccess('');try{const auftrag={version:daten.version,vorStunden:vor,nachStunden:nach,automatisch,auswahl,buchungIds:ids};setPlan({auftrag,vorschau:await pruefePufferAuftrag(objektId,auftrag)});}catch(e){setError(getApiErrorMessage(e));}finally{setBusy(false);}}
 async function speichern(){if(!plan)return;setBusy(true);setError('');try{uebernehmen(await savePufferAuftrag(objektId,{...plan.auftrag,pruefsumme:plan.vorschau.pruefsumme}));setPlan(null);setAuswahl('KEINE');setSuccess('Buchungssperren gespeichert.');}catch(e){setError(getApiErrorMessage(e));setPlan(null);}finally{setBusy(false);}}
 return <Paper variant="outlined" sx={{p:2}}><Stack spacing={2}>
  <Typography variant="h6">Sperre vor und nach Buchungen</Typography>
  <Typography>Die Sperre blockiert alle Mietbereiche dieses Mietobjekts. Stunden werden ab Anreise bzw. Abreise gerechnet; ein Tag entspricht 24 Stunden. Bei Terminänderungen wandern die Sperren mit. Stornierte oder abgelehnte Buchungen sperren nicht mehr.</Typography>
  {error&&<Alert severity="error">{error}</Alert>}{success&&<Alert severity="success">{success}</Alert>}
  <Button disabled={busy} onClick={()=>setReload(x=>x+1)}>Einstellungen neu laden</Button>
  {!daten?<Typography>Einstellungen werden geladen …</Typography>:<>
   <Stack direction={{xs:'column',md:'row'}} spacing={2}><PufferDauer label="Vor der Buchung" stunden={vor} disabled={busy} onChange={setVor}/><PufferDauer label="Nach der Buchung" stunden={nach} disabled={busy} onChange={setNach}/></Stack>
   <FormControlLabel label="Diese Zeiten automatisch für alle neu erfassten Buchungen verwenden" control={<Checkbox checked={automatisch} disabled={busy} onChange={(_,v)=>setAutomatisch(v)}/>}/>
   <TextField select label="Vorhandene zukünftige Buchungen" value={auswahl} disabled={busy} onChange={e=>setAuswahl(e.target.value as PufferAuftrag['auswahl'])}>
    <MenuItem value="KEINE">Unverändert lassen · nur Vorgaben speichern</MenuItem><MenuItem value="ALLE">Auf alle zukünftigen Buchungen anwenden</MenuItem><MenuItem value="AUSWAHL">Auf ausgewählte zukünftige Buchungen anwenden</MenuItem>
   </TextField>
   {auswahl==='AUSWAHL'&&daten.buchungen.map(b=><FormControlLabel key={b.id} label={`${b.nummer} · ${dayjs(b.anreise).format('DD.MM.YYYY HH:mm')} bis ${dayjs(b.abreise).format('DD.MM.YYYY HH:mm')} · bisher ${b.vorStunden} h vor / ${b.nachStunden} h nach`} control={<Checkbox checked={ids.includes(b.id)} disabled={busy} onChange={(_,v)=>setIds(old=>v?[...old,b.id]:old.filter(id=>id!==b.id))}/>}/>)}
   {auswahl!=='KEINE'&&<Alert severity="info">Die gewählten Zeiten ersetzen die bisherigen Vor- und Nachlaufzeiten der betroffenen Buchungen. Mit 0 Stunden können vorhandene Buchungssperren entfernt werden.</Alert>}
   <Button variant="contained" disabled={busy||!gueltig||(auswahl==='AUSWAHL'&&!ids.length)} onClick={()=>void vorschau()}>Änderungen prüfen</Button>
  </>}
  <Dialog open={!!plan} onClose={()=>{if(!busy)setPlan(null);}} fullWidth maxWidth="md">
   <DialogTitle>{plan?.vorschau.konflikte.length?'Konflikte der Buchungssperren bestätigen':'Buchungssperren übernehmen?'}</DialogTitle>
   <DialogContent><Stack spacing={2}>
    <Typography>{plan?.vorschau.buchungen.length??0} vorhandene zukünftige Buchungen werden geändert. Neue Buchungen: {plan?.auftrag.automatisch?'automatische Sperren aktiviert':'Sperren individuell auswählen'}.</Typography>
    {plan&&<Typography>Vor Anreise: {plan.auftrag.vorStunden} Stunden · Nach Abreise: {plan.auftrag.nachStunden} Stunden</Typography>}
    {plan?.vorschau.buchungen.map(b=><Typography key={b.id}>{b.nummer} · {dayjs(b.anreise).format('DD.MM.YYYY HH:mm')} · {b.vorStunden} h vor / {b.nachStunden} h nach</Typography>)}
    {!!plan?.vorschau.konflikte.length&&<Alert severity="warning">Vorhandene Buchungen bleiben bestehen. Mit der Bestätigung erlaubst du die folgenden Überschneidungen ausdrücklich.</Alert>}
    {plan?.vorschau.konflikte.map(k=><Typography key={k}>{k}</Typography>)}
   </Stack></DialogContent>
   <DialogActions><Button disabled={busy} onClick={()=>setPlan(null)}>Abbrechen</Button><Button variant="contained" color={plan?.vorschau.konflikte.length?'warning':'primary'} disabled={busy} onClick={()=>void speichern()}>{plan?.vorschau.konflikte.length?'Trotz Konflikten übernehmen':'Übernehmen'}</Button></DialogActions>
  </Dialog>
 </Stack></Paper>;
}
