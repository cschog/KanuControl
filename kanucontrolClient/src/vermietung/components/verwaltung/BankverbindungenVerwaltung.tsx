import { formatIban } from "@/core/utils/iban";
import { useEffect, useState } from "react";
import { Alert, Box, Button, Checkbox, FormControlLabel, MenuItem, Stack, TextField, Typography } from "@mui/material";
import { getBankverbindungen, saveBankverbindungen, type Bankverbindungen } from "@/vermietung/api/bankverbindungenApi";
import type { Bankverbindung } from "@/vermietung/types/Bankverbindung";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";

export default function BankverbindungenVerwaltung(){
 const [daten,setDaten]=useState<Bankverbindungen|null>(null),[fehler,setFehler]=useState("");
 const [busy,setBusy]=useState(false),[bestaetigt,setBestaetigt]=useState(false),[erfolg,setErfolg]=useState(false);
 useEffect(()=>{let live=true;getBankverbindungen().then(d=>{if(live)setDaten(d);}).catch(e=>{if(live)setFehler(getApiErrorMessage(e));});return()=>{live=false;};},[]);
 const konflikt=!!daten && (daten.primaerKonflikt||daten.alternativKonflikt);
 function bankAendern(key:"bankverbindungPrimaer"|"bankverbindungAlternativ",value:Bankverbindung|null){setDaten(d=>d?{...d,[key]:value}:d);setBestaetigt(false);setErfolg(false);}
 async function laden(){if(busy)return;setBusy(true);setFehler("");try{setDaten(await getBankverbindungen());setBestaetigt(false);setErfolg(false);}catch(e){setFehler(getApiErrorMessage(e));}finally{setBusy(false);}}
 async function speichern(){if(!daten||busy)return;setBusy(true);setFehler("");setErfolg(false);try{setDaten(await saveBankverbindungen({version:daten.version,bankverbindungPrimaer:daten.bankverbindungPrimaer,bankverbindungAlternativ:daten.bankverbindungAlternativ,konflikteBestaetigt:bestaetigt}));setBestaetigt(false);setErfolg(true);}catch(e){setFehler(getApiErrorMessage(e));}finally{setBusy(false);}}
 return <Stack spacing={2} sx={{maxWidth:1100}}>
 <Typography variant="h6">Bankverbindungen</Typography>
 <Typography>Diese Bankverbindungen gelten für alle Mietobjekte dieses Mandanten. Die primäre oder sekundäre Bankverbindung wird weiterhin je Buchung ausgewählt. Bereits ausgestellte PDF-Dokumente bleiben unverändert.</Typography>
 {fehler&&<Alert severity="error">{fehler}</Alert>}{erfolg&&<Alert severity="success">Zentrale Bankverbindungen gespeichert.</Alert>}
 {!daten&&!fehler&&<Typography role="status">Bankverbindungen werden geladen …</Typography>}
 {konflikt&&<Alert severity="warning">In den bisherigen Mietobjekten sind unterschiedliche Bankverbindungen hinterlegt. Bitte die bisherigen Konten prüfen und für jede betroffene Rolle ein gemeinsames Konto festlegen. Die bisherigen Daten bleiben erhalten.</Alert>}
 {daten&&<Box component="form" onSubmit={e=>{e.preventDefault();void speichern();}} sx={{display:"grid",gridTemplateColumns:{xs:"1fr",md:"1fr 1fr"},gap:3}}>
 {([["bankverbindungPrimaer","Primäre Bankverbindung","primaerKonflikt"],["bankverbindungAlternativ","Sekundäre Bankverbindung","alternativKonflikt"]] as const).map(([key,label,flag])=><Stack key={key} spacing={2}>
 <Typography variant="subtitle1">{label}</Typography>
 {daten[flag]&&<TextField select label="Bisheriges Konto übernehmen" value="" disabled={busy} onChange={e=>{const alt=daten.altbestand.find(o=>o.mietobjektId===Number(e.target.value));if(alt)bankAendern(key,alt[key]);}}>
 <MenuItem value="">Bisherige Konten prüfen …</MenuItem>
 {daten.altbestand.filter(o=>o[key]).map(o=><MenuItem key={o.mietobjektId} value={o.mietobjektId}>{o.bezeichnung} · {o[key]?.bankName} · {formatIban(o[key]?.iban)}</MenuItem>)}
 </TextField>}
 {([["kontoinhaber","Kontoinhaber",255],["bankName","Bankname",255],["iban","IBAN",64],["bic","BIC",11]] as const).map(([field,text,maxLength])=><TextField key={field} label={`${label}: ${text}`} value={field === "iban" ? formatIban(daten[key]?.[field]) : daten[key]?.[field]??""} disabled={busy} fullWidth size="small" slotProps={{htmlInput:{maxLength}}} onChange={e=>bankAendern(key,{...daten[key],[field]:e.target.value})}/>)}
 </Stack>)}
 {konflikt&&<FormControlLabel sx={{gridColumn:"1 / -1"}} label="Ich habe die abweichenden bisherigen Konten geprüft und bestätige die hier eingetragenen gemeinsamen Bankverbindungen für alle Mietobjekte." control={<Checkbox checked={bestaetigt} disabled={busy} onChange={(_,v)=>setBestaetigt(v)}/>}/>}
 <Button sx={{justifySelf:"start"}} type="submit" variant="contained" disabled={busy||(konflikt&&!bestaetigt)}>Für alle Mietobjekte speichern</Button>
 </Box>}
 <Button sx={{alignSelf:"flex-start"}} disabled={busy} onClick={()=>void laden()}>Gespeicherten Stand neu laden</Button>
 </Stack>;
}
