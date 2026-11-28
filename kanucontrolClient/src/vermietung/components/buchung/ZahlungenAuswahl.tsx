import { zahlungsanzeige, verrechnungsnotiz, type Zahlungsanzeige } from "@/vermietung/utils/zahlungsanzeige";
import { useEffect, useState } from "react";
import { Alert, Button, Checkbox, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel, Stack, Typography } from "@mui/material";
import apiClient from "@/core/api/client/apiClient";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import type { BuchungFinanzen } from "@/vermietung/types/Finanzen";
const geld=(v:number)=>v.toLocaleString("de-DE",{style:"currency",currency:"EUR"});
const kategorie:Record<string,string>={ANZAHLUNG:"Anzahlung",MIETE:"Miete",KAUTION:"Kaution",VERBRAUCHSKOSTEN:"Nebenkosten",ENTSCHAEDIGUNG:"Entschädigung"};
const art:Record<string,string>={EINGANG:"Eingang",RUECKZAHLUNG:"Rückzahlung",VERRECHNUNG:"Verrechnung"};
export default function ZahlungenAuswahl({row,onChanged}:{row:BuchungFinanzen;onChanged:()=>Promise<void>}){
 const [ids,setIds]=useState<number[]>([]),[confirm,setConfirm]=useState(false),[busy,setBusy]=useState(false),[error,setError]=useState("");
 useEffect(()=>{setIds([]);},[row]);
 const zeilen=zahlungsanzeige(row.bewegungen);
 const selected=zeilen.filter(z=>z.ids.every(id=>ids.includes(id)));
 async function remove(){if(busy)return;setBusy(true);setError("");try{await apiClient.post(`/vermietung/finanzen/${row.buchungId}/bewegungen/entfernen`,{ids});await onChanged();setIds([]);setConfirm(false);}catch(e){setError(getApiErrorMessage(e));}finally{setBusy(false);}}
 const label=(z:Zahlungsanzeige)=>{
  const datum=new Date(z.datum).toLocaleDateString("de-DE");
  if(z.kautionsverrechnung){const notiz=verrechnungsnotiz(z);return `${datum} · Kaution mit Nebenkosten verrechnet: ${geld(z.betrag)}${notiz?` · ${notiz}`:''}`;}
  const m=z.bewegungen[0];
  return `${datum} · ${kategorie[m.kategorie]??m.kategorie} · ${art[m.art]} ${geld(m.betrag)}${m.bemerkung?` · ${m.bemerkung}`:""}`;
 };
 return <Stack spacing={1} sx={{mt:2}}><Typography variant="subtitle2">Erfolgte Zahlungen{row.abrechnungsjahr ? " · vollständige Historie aller Jahre" : ""}</Typography>{error&&<Alert severity="error">{error}</Alert>}
 <FormControlLabel control={<Checkbox disabled={busy} checked={ids.length===row.bewegungen.length&&ids.length>0} indeterminate={ids.length>0&&ids.length<row.bewegungen.length} onChange={e=>setIds(e.target.checked?row.bewegungen.map(m=>m.id):[])}/>} label="Alle auswählen"/>
 {zeilen.map(z=><FormControlLabel key={z.ids.join('-')} control={<Checkbox disabled={busy} checked={z.ids.every(id=>ids.includes(id))} onChange={e=>setIds(old=>e.target.checked?[...new Set([...old,...z.ids])]:old.filter(id=>!z.ids.includes(id)))}/>} label={label(z)}/>)}
 <Button color="error" disabled={busy||ids.length===0} onClick={()=>setConfirm(true)}>Ausgewählte Zahlungen löschen ({selected.length})</Button>
 <Dialog open={confirm} onClose={()=>{if(!busy)setConfirm(false);}} fullWidth maxWidth="sm"><DialogTitle>Ausgewählte Zahlungen löschen?</DialogTitle><DialogContent><Stack spacing={1}>{selected.map(z=><Typography key={z.ids.join('-')}>{label(z)}</Typography>)}<Typography>Summe der angezeigten Beträge: {geld(selected.reduce((s,m)=>s+m.betrag,0))}</Typography>{selected.some(z=>z.kautionsverrechnung)&&<Typography>Bei einer Kautionsverrechnung werden beide zugehörigen Buchungen gemeinsam entfernt.</Typography>}<Typography>Die Zahlungen werden aus der Aufstellung entfernt und die Beträge neu berechnet. Bei Jahresmieten wird der Status aus dem neuen Jahressaldo erneut ermittelt. Bei anderen Buchungen bleibt er erhalten.</Typography></Stack></DialogContent><DialogActions><Button disabled={busy} onClick={()=>setConfirm(false)}>Abbrechen</Button><Button color="error" disabled={busy} onClick={()=>void remove()}>{busy?"Wird gelöscht …":"Zahlungen löschen"}</Button></DialogActions></Dialog>
 </Stack>;
}
