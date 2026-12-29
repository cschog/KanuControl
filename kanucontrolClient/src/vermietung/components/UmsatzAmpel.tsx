import { Alert, Box, Button, ButtonBase, Chip, CircularProgress, Collapse, LinearProgress, MenuItem, Paper, Stack, TextField, Tooltip, Typography } from "@mui/material";
import { umsatzAuswahl, objektOptionen } from "@/vermietung/hooks/umsatzAuswahl";
import ExpandMoreIcon from "@mui/icons-material/ExpandMore";
import WarningAmberIcon from "@mui/icons-material/WarningAmber";
import { useId, useState } from "react";
import { useNavigate } from "react-router-dom";
import type { Umsatz } from "@/vermietung/api/umsatzApi";
import { aktuellesUmsatzjahr, umsatzEuro as euro, useUmsatz } from "@/vermietung/hooks/useUmsatz";
export function UmsatzJahr({ jahr, onChange, compact = false }: { jahr: number; onChange: (jahr: number) => void; compact?: boolean }) {
 return <TextField select size="small" label="Kalenderjahr" value={jahr} onChange={e => onChange(Number(e.target.value))} sx={{ minWidth: compact ? 96 : 140, flexShrink: 0 }}>
  {Array.from({ length: 101 }, (_, i) => 2100 - i).map(y => <MenuItem key={y} value={y}>{y}</MenuItem>)}
 </TextField>;
}
export function UmsatzKennzahlen({ data, kopfAnzeigen = true, objekt = "" }: { data: Umsatz; kopfAnzeigen?: boolean; objekt?: string }) {
 const navigate = useNavigate();
 const color = data.status === "GRUEN" ? "success" : data.status === "GELB" ? "warning" : "error";
 return <>
  {kopfAnzeigen && <Stack direction="row" spacing={2} alignItems="center" sx={{ my: 2 }}><Chip color={color} label={data.status === "GRUEN" ? "GRÜN" : data.status} /><Typography variant="h6">{euro(data.prognose)} Jahresprognose</Typography></Stack>}
  {data.grenzwarnung && <Alert severity="error" sx={{ mb: 2 }}>{data.spielraum < 0 ? "Maximale Jahresumsatzgrenze überschritten." : "Maximale Jahresumsatzgrenze erreicht."} Verbleibender Spielraum: {euro(data.spielraum)}.</Alert>}
  <Box sx={{ display: "grid", gridTemplateColumns: { xs: "1fr", sm: "1fr 1fr", md: "repeat(4, 1fr)" }, gap: 2 }}>
   {[["Tatsächlicher Umsatz", data.vereinnahmt], ["Zusätzlich erwarteter Umsatz", data.erwartet], ["Maximale Jahresumsatzgrenze", data.maximum], ["Verbleibender Spielraum", data.spielraum]].map(([label, amount]) => <Box key={String(label)}>{label === "Zusätzlich erwarteter Umsatz" ? <ButtonBase
    aria-label="Zusätzlich erwarteten Umsatz anzeigen"
    onClick={() => navigate(`/vermietung/umsatz?jahr=${data.jahr}&einordnung=erwartet${objekt ? `&mietobjekt=${encodeURIComponent(objekt)}` : ""}`)}
    sx={{ display: "block", textAlign: "left", borderRadius: 1, color: "primary.main", "&:hover": { bgcolor: "action.hover" }, "&.Mui-focusVisible": { outline: "2px solid", outlineColor: "primary.main", outlineOffset: 3 } }}>
    <Typography variant="body2" sx={{ textDecoration: "underline" }}>{label}</Typography><Typography variant="h6">{euro(Number(amount))}</Typography>
   </ButtonBase> : <><Typography color="text.secondary" variant="body2">{label}</Typography><Typography variant="h6">{euro(Number(amount))}</Typography></>}</Box>)}
  </Box>
  <LinearProgress variant="determinate" value={Math.min(100, Math.max(0, data.ausschoepfung))} color={color} aria-label={`Ausschöpfung der Jahresumsatzgrenze: ${data.ausschoepfung} Prozent`} sx={{ height: 12, borderRadius: 1, mt: 2 }} />
  <Typography variant="body2" sx={{ mt: 1 }}>{data.ausschoepfung.toLocaleString("de-DE")} % ausgeschöpft · GELB ab {euro(data.gelb)} · ROT ab {euro(data.rot)}</Typography>
  {data.hinweise.some(h => /unvollständig|fehlen|nicht vollständig bestimmbar/.test(h)) && <Alert severity="warning" sx={{ mt: 2 }}>Die Prognose enthält Datenlücken. Fehlende Beträge können den Jahresumsatz erhöhen. Bitte die Hinweise in der Detailansicht prüfen.</Alert>}
  <Alert severity="info" sx={{ mt: 2 }}>Die Ampelfarbe bewertet die Jahresprognose nach Leistungsjahr / Mietjahr. Zahlungseingänge werden im Finanz-Dashboard separat ausgewiesen. Geschätzte Beträge und fehlende Angaben stehen in den Details. Es werden keine Buchungskanäle gesperrt.</Alert>
 </>;
}
export default function UmsatzAmpel() {
 const [jahr, setJahr] = useState(aktuellesUmsatzjahr);
 const [offen, setOffen] = useState(false);
 const detailsId = useId();
 const { data: alleDaten, error, loading, refresh } = useUmsatz(jahr);
 const [objekt, setObjekt] = useState("");
 const data = umsatzAuswahl(alleDaten, objekt);
 const navigate = useNavigate();
 const color = data?.status === "GRUEN" ? "success" : data?.status === "GELB" ? "warning" : "error";
 const datenluecken = data?.hinweise.some(h => /unvollständig|fehlen|nicht vollständig bestimmbar/.test(h));
 return <Paper variant="outlined" sx={{ mb: 3, overflow: "hidden" }}>
  <Box sx={{ display: "flex", flexWrap: "wrap", alignItems: "center", gap: 1, px: { xs: 1, sm: 2 }, py: 1 }}>
   <ButtonBase onClick={() => setOffen(v => !v)} aria-expanded={offen} aria-controls={detailsId}
    aria-label={`Umsatzampel Details ${offen ? "ausblenden" : "anzeigen"}`}
    sx={{ flex: 1, flexBasis: { xs: "100%", md: "auto" }, minWidth: 0, minHeight: 40, display: "flex", justifyContent: "flex-start", gap: { xs: 0.75, sm: 1.5 }, borderRadius: 1,
     "&.Mui-focusVisible": { outline: "2px solid", outlineColor: "primary.main", outlineOffset: 2 } }}>
    <Typography fontWeight={600} sx={{ display: { xs: "none", sm: "block" }, whiteSpace: "nowrap" }}>Umsatzampel</Typography>
    {loading && <CircularProgress size={18} aria-label="Umsatzampel wird geladen" />}
    {error && <Typography color="error" noWrap>Laden fehlgeschlagen</Typography>}
    {data && <>
     <Chip size="small" color={color} label={data.status === "GRUEN" ? "GRÜN" : data.status} />
     <Typography fontWeight={600} sx={{ whiteSpace: { xs: "normal", md: "nowrap" } }}>{euro(data.prognose)}<Box component="span"> Jahresprognose</Box></Typography>
     {(data.grenzwarnung || datenluecken) && <Tooltip title={data.grenzwarnung ? "Jahresumsatzgrenze erreicht oder überschritten" : "Prognose enthält Datenlücken"}>
      <WarningAmberIcon fontSize="small" color={data.grenzwarnung ? "error" : "warning"} titleAccess={data.grenzwarnung ? "Grenzwarnung" : "Datenlücken"} />
     </Tooltip>}
    </>}
    <ExpandMoreIcon sx={{ ml: "auto", flexShrink: 0, transform: offen ? "rotate(180deg)" : "none", transition: "transform 150ms" }} />
   </ButtonBase>
   {error && <Button size="small" onClick={refresh}>Erneut laden</Button>}
   <TextField select size="small" label="Mietobjekt" value={objekt || "ALLE"} onChange={e => setObjekt(e.target.value === "ALLE" ? "" : e.target.value)} sx={{ minWidth: 150, maxWidth: 240 }}><MenuItem value="ALLE">Alle Mietobjekte</MenuItem>{objektOptionen(alleDaten?.positionen ?? []).map(o => <MenuItem key={o.id} value={o.id}>{o.name}</MenuItem>)}</TextField>
   <UmsatzJahr jahr={jahr} onChange={setJahr} compact />
  </Box>
  <Collapse in={offen} id={detailsId} mountOnEnter unmountOnExit>
   <Box sx={{ px: 2, pb: 2, pt: 1, borderTop: "1px solid", borderColor: "divider" }}>
    {error && <Alert severity="error">{error}</Alert>}
    {data && <UmsatzKennzahlen data={data} kopfAnzeigen={false} objekt={objekt} />}
    <Button sx={{ mt: 2 }} onClick={() => navigate(`/vermietung/umsatz?jahr=${jahr}${objekt ? `&mietobjekt=${encodeURIComponent(objekt)}` : ""}`)}>Berechnung und Einnahmen im Detail</Button>
   </Box>
  </Collapse>
 </Paper>;
}
