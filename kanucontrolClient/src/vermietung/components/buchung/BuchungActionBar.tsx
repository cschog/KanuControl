import { useEffect, useState } from "react";
import { Alert, Box, Button, Dialog, DialogActions, DialogContent, DialogTitle, Menu, MenuItem, Stack, Typography } from "@mui/material";
import type { Buchungsstatus } from "@/vermietung/enums/Buchungsstatus";
import apiClient from "@/core/api/client/apiClient";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import BuchungsnachrichtDialog from "./BuchungsnachrichtDialog";
import BuchungsVorschauDialog from "./BuchungsVorschauDialog";
import VisibilityOutlinedIcon from "@mui/icons-material/VisibilityOutlined";
interface Props {
  saving?: boolean;
  buchung?: import("@/vermietung/types/Buchung").Buchung;
  buchungId?: number;
  direktbuchung?: boolean;
  reservierungMailGesendetAm?: string | null;
  reservierungMailFehler?: string | null;
  onRefresh?: () => Promise<void>;
  onDokumentVersandt?: () => void;
  status: Buchungsstatus;
  editMode: boolean;
  notifyByEmail?: boolean;
  abschlussErforderlich?: boolean;

  onOpenFinanzen?: () => void;
  onEdit: () => void;
  onCancelEdit: () => void;
  onReopen: (sendEmail: boolean, fingerprint?: string) => Promise<void>;
  onSave: () => void;

  onReserve: (sendEmail: boolean, fingerprint?: string) => Promise<void> | void;
  onConfirm: (sendEmail: boolean, fingerprint?: string) => Promise<void> | void;
  onReject: (sendEmail: boolean, fingerprint?: string) => Promise<void> | void;
  onCancelBooking: (sendEmail: boolean, fingerprint?: string) => Promise<void> | void;
  onComplete: (sendEmail: boolean, fingerprint?: string) => Promise<void> | void;

  onDelete: () => void;

  disableDelete: boolean;
}

const nachrichtNamen: Record<string,string> = { RESERVIERT: "Reservierung", BESTAETIGT: "Bestätigung", ABGELEHNT: "Ablehnung", STORNIERT: "Stornierung", ABGESCHLOSSEN: "Abrechnung / Rechnung" };
interface Kurz {id:string;ziel:Buchungsstatus;ausgefuehrt:boolean;ergebnis:string|null;}
export const BuchungActionBar: React.FC<Props> = ({saving=false,buchung,status,editMode,abschlussErforderlich=false,onEdit,onCancelEdit,onSave,onDelete,disableDelete,onReopen,onRefresh,onDokumentVersandt,onOpenFinanzen}) => {
 const [weitereAnchor,setWeitereAnchor]=useState<HTMLElement|null>(null);
 const [vorschauAnchor,setVorschauAnchor]=useState<HTMLElement|null>(null),[vorschauZiel,setVorschauZiel]=useState<Buchungsstatus|null>(null);
 const [restore,setRestore]=useState(false),[restoring,setRestoring]=useState(false);
 const [spaetereAbschlussmail,setSpaetereAbschlussmail]=useState(false);
 const kostenlos=buchung?.zahlungsvariante==="OHNE_ABRECHNUNG";
 const vorschauZiele: Buchungsstatus[] = ["RESERVIERT","BESTAETIGT","ABGELEHNT","STORNIERT",...(buchung?.unbefristet?[]:["ABGESCHLOSSEN" as Buchungsstatus])];
 const [target,setTarget]=useState<Buchungsstatus|null>(null),[draftId,setDraftId]=useState<string|undefined>();
 const [rows,setRows]=useState<Kurz[]>([]),[revision,setRevision]=useState(0),[error,setError]=useState(""),[reopen,setReopen]=useState(false),[deleting,setDeleting]=useState(false);
 useEffect(()=>{if(!buchung)return;let active=true;apiClient.get<Kurz[]>(`/vermietung/buchungen/${buchung.id}/nachrichten`).then(r=>{if(active)setRows(r.data.filter((row,index,all)=>all.findIndex(other=>other.ziel===row.ziel)===index));}).catch(e=>{if(active)setError(getApiErrorMessage(e));});return()=>{active=false;};},[buchung,revision]);
 async function refresh(){setRevision(v=>v+1);await onRefresh?.();}
 function open(ziel:Buchungsstatus){setDraftId(undefined);setTarget(ziel);}
 return <Box sx={{mt:3,display:"contents"}}>
  {error&&<Alert severity="error">{error}</Alert>}
  <Menu anchorEl={weitereAnchor} open={!!weitereAnchor} onClose={()=>setWeitereAnchor(null)}><MenuItem disabled={disableDelete} onClick={()=>{setWeitereAnchor(null);setDeleting(true);}}>Löschen</MenuItem></Menu>
  <Menu anchorEl={vorschauAnchor} open={!!vorschauAnchor} onClose={()=>setVorschauAnchor(null)}>{vorschauZiele.map(z=><MenuItem key={z} onClick={()=>{setVorschauAnchor(null);setSpaetereAbschlussmail(false);setVorschauZiel(z);}}>{nachrichtNamen[z]} – E-Mail und PDF</MenuItem>)}</Menu>
  {buchung&&buchung.buchungsquelle!=="AIRBNB"&&vorschauZiel&&<BuchungsVorschauDialog key={vorschauZiel} buchung={buchung} ziel={vorschauZiel} abschlussmail={spaetereAbschlussmail} ungespeichert={editMode} onVersandt={onDokumentVersandt} onClose={()=>setVorschauZiel(null)}/>}
  {!editMode&&rows.length>0&&<Stack spacing={1}><Typography variant="subtitle1">Nachrichtenentwürfe und Versandwiederholung</Typography>{rows.map(row=><Button key={row.id} sx={{justifyContent:"flex-start"}} onClick={()=>{setDraftId(row.id);setTarget(null);}}>{kostenlos&&row.ziel==="ABGESCHLOSSEN"?"Verbrauchswerte / Abschluss":nachrichtNamen[row.ziel]} · {row.ausgefuehrt?row.ergebnis==="SMTP_BESTAETIGT"?"an SMTP übergeben":row.ergebnis?"Versand prüfen / wiederholen":"ohne Mail abgeschlossen":"Entwurf öffnen"}</Button>)}</Stack>}
  {buchung&&(target||draftId)&&<BuchungsnachrichtDialog key={draftId??target} buchung={buchung} ziel={target??undefined} entwurfId={draftId} onClose={()=>{setTarget(null);setDraftId(undefined);setRevision(v=>v+1);}} onApplied={refresh}/>}
  <Dialog open={restore} onClose={()=>{if(!restoring)setRestore(false);}}><DialogTitle>Stornierung zurücknehmen?</DialogTitle><DialogContent>Nach erfolgreicher Verfügbarkeitsprüfung wird die Buchung bestätigt und der Zeitraum erneut belegt. Es wird keine E-Mail versendet.</DialogContent><DialogActions><Button disabled={restoring} onClick={()=>setRestore(false)}>Abbrechen</Button><Button disabled={restoring} onClick={()=>{if(!buchung)return;setRestoring(true);setError("");void apiClient.post(`/vermietung/buchungen/${buchung.id}/stornierung-zuruecknehmen`).then(async()=>{setRestore(false);await refresh();}).catch(e=>setError(getApiErrorMessage(e))).finally(()=>setRestoring(false));}}>Stornierung zurücknehmen</Button></DialogActions></Dialog>
  <Dialog open={reopen} onClose={()=>setReopen(false)}><DialogTitle>Buchung wieder öffnen?</DialogTitle><DialogContent>Für eine Korrektur werden anschließend Verbrauch und Schlussrechnung erneut geprüft. Es wird keine Nachricht versandt.</DialogContent><DialogActions><Button onClick={()=>setReopen(false)}>Abbrechen</Button><Button onClick={()=>{void onReopen(false).then(()=>setReopen(false)).catch(e=>setError(getApiErrorMessage(e)));}}>{kostenlos?"Verbrauchswerte ergänzen":"Wieder öffnen"}</Button></DialogActions></Dialog>
  <Dialog open={deleting} onClose={()=>setDeleting(false)}><DialogTitle>Buchung dauerhaft löschen?</DialogTitle><DialogActions><Button onClick={()=>setDeleting(false)}>Abbrechen</Button><Button color="error" onClick={()=>{setDeleting(false);onDelete();}}>Endgültig löschen</Button></DialogActions></Dialog>
  <Box sx={{display:"flex",gap:1,flexWrap:"wrap",position:"sticky",bottom:0,zIndex:10,bgcolor:"background.paper",borderTop:1,borderColor:"divider",p:1,pb:"max(8px, env(safe-area-inset-bottom))",boxShadow:2,mt:2}}>
   {editMode?<><Button disabled={saving} onClick={onCancelEdit}>Abbrechen</Button><Button disabled={saving} variant="contained" onClick={onSave}>{saving?"Wird gespeichert …":"Speichern"}</Button></>:<>
    {status==="ANFRAGE"&&<Alert severity="warning">Diese Altanfrage bitte in der Buchungsübersicht prüfen und reservieren oder ablehnen.</Alert>}
    {status==="STORNIERT"&&<Button variant="contained" onClick={()=>setRestore(true)}>Stornierung zurücknehmen</Button>}
    {status==="RESERVIERT"&&<Button variant="contained" onClick={()=>open("BESTAETIGT")}>Buchungsbestätigung prüfen</Button>}
    {["RESERVIERT","BESTAETIGT","ABRECHENBAR"].includes(status)&&<Button color="error" onClick={()=>open("STORNIERT")}>Stornierung prüfen</Button>}
    {!buchung?.unbefristet&&(status==="ABRECHENBAR" || status==="ABGESCHLOSSEN"&&abschlussErforderlich)&&<Button variant="contained" onClick={()=>open("ABGESCHLOSSEN")}>{kostenlos?"Verbrauchswerte prüfen und abschließen":"Abschluss und Nachricht prüfen"}</Button>}
    {status==="ABGESCHLOSSEN"&&<Button onClick={()=>setReopen(true)}>{kostenlos?"Verbrauchswerte ergänzen":"Wieder öffnen"}</Button>}
    {buchung&&!buchung.unbefristet&&buchung.buchungsquelle!=="AIRBNB"&&!kostenlos&&status==="ABGESCHLOSSEN"&&<Button onClick={()=>{setSpaetereAbschlussmail(true);setVorschauZiel("ABGESCHLOSSEN");}}>Abschlussmail senden</Button>}
    {buchung&&onOpenFinanzen&&<Button variant="outlined" onClick={onOpenFinanzen}>Zur Abrechnung</Button>}
    <Button onClick={onEdit}>Ändern</Button>
   </>}
   {buchung&&!kostenlos&&buchung.buchungsquelle!=="AIRBNB"&&<Button startIcon={<VisibilityOutlinedIcon/>} aria-haspopup="menu" aria-expanded={!!vorschauAnchor} onClick={e=>setVorschauAnchor(e.currentTarget)}>Vorschau</Button>}
   <Button aria-haspopup="menu" aria-expanded={!!weitereAnchor} onClick={e=>setWeitereAnchor(e.currentTarget)}>Weitere Aktionen</Button>
  </Box>
 </Box>;
};
