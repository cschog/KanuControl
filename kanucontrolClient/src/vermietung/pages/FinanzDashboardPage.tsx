import { useEffect, useState } from "react";
import { useNavigate, useSearchParams } from "react-router-dom";
import { Alert, Box, Button, CircularProgress, MenuItem, Paper, Stack, Table, TableBody, TableCell, TableContainer, TableHead, TableRow, TextField, Typography } from "@mui/material";
import { getFinanzDashboard, saveFinanzDashboardGrenze } from "@/vermietung/api/finanzDashboardApi";
import type { FinanzDashboard, FinanzPosition } from "@/vermietung/types/FinanzDashboard";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { aktuellesUmsatzjahr, umsatzEuro as euro } from "@/vermietung/hooks/useUmsatz";
import { sumEuro, objektSchluessel, objektOptionen } from "@/vermietung/hooks/umsatzAuswahl";

const kennzahlen = [
 ["umsatz", "Tatsächlicher Umsatz", "Erbrachte Leistungen mit feststehendem Betrag"],
 ["zahlungen", "Zahlungseingänge", "Eingänge abzüglich Rückzahlungen nach Zahlungsdatum; ohne Kaution und Verrechnungen"],
 ["forderungen", "Offene Forderungen", "Abgerechnete Beträge abzüglich zugeordneter Zahlungen"],
 ["bestaetigt", "Bestätigte Buchungen", "Noch nicht als Umsatz erfasste bestätigte Vermietungen"],
 ["reservierungen", "Reservierungen", "Noch nicht als Umsatz erfasste reservierte Vermietungen"],
 ["jahresmieten", "Jahresmieten", "Erwartete und abgerechnete Dauermieten; bereits in der Jahresprognose enthalten"],
 ["prognose", "Jahresprognose", "Gesamter erwarteter Umsatz nach Leistungsjahr / Mietjahr; ohne Doppelzählungen"],
] as const;
type Kennzahl = typeof kennzahlen[number][0];
function Jahresverlauf({ rows, prior, grenze }: { rows: FinanzPosition[]; prior: FinanzPosition[]; grenze: number }) {
 const cumulative = (items: FinanzPosition[], field: "umsatz" | "prognose") => Array.from({ length: 12 }, (_, i) => sumEuro(items.filter(p => Number(p.datum.slice(5, 7)) <= i + 1).map(p => p[field])));
 const actual = cumulative(rows, "umsatz"), forecast = cumulative(rows, "prognose"), previous = cumulative(prior, "umsatz");
 const low = Math.min(0, ...actual, ...forecast, ...previous), high = Math.max(grenze, ...actual, ...forecast, ...previous, 1) * 1.12;
 const x = (i: number) => 80 + i * 55, y = (v: number) => 230 - (v - low) / (high - low) * 200;
 const points = (values: number[]) => values.map((v, i) => `${x(i)},${y(v)}`).join(" ");
 return <Box><svg viewBox="0 0 720 270" role="img" aria-label="Kumulierter tatsächlicher Umsatz, Vorjahr, Jahresprognose und Planungsgrenze" style={{ width: "100%", maxHeight: 320 }}>
  <line x1="80" x2="685" y1={y(0)} y2={y(0)} stroke="currentColor" opacity="0.3" />
  <line x1="80" x2="685" y1={y(grenze)} y2={y(grenze)} stroke="#b26a00" strokeDasharray="5 4" />
  <text x="6" y={y(grenze) - 6} fontSize="12" fill="currentColor">{euro(grenze)}</text>
  <polyline points={points(previous)} fill="none" stroke="#64748b" strokeWidth="2" />
  <polyline points={points(forecast)} fill="none" stroke="#7b1fa2" strokeWidth="2" strokeDasharray="5 4" />
  <polyline points={points(actual)} fill="none" stroke="#1976d2" strokeWidth="3" />
  {actual.map((_, i) => <text key={i} x={x(i)} y="254" textAnchor="middle" fontSize="12" fill="currentColor">{new Intl.DateTimeFormat("de-DE", { month: "short" }).format(new Date(2026, i, 1))}</text>)}
 </svg><Stack direction="row" spacing={2} useFlexGap flexWrap="wrap"><Typography variant="body2" sx={{ color: "#1976d2" }}>● Tatsächlicher Umsatz</Typography><Typography variant="body2" sx={{ color: "#64748b" }}>● Vorjahr</Typography><Typography variant="body2" sx={{ color: "#7b1fa2" }}>┄ Buchungsprognose</Typography><Typography variant="body2" sx={{ color: "#b26a00" }}>┄ Planungsgrenze</Typography></Stack></Box>;
}
export default function FinanzDashboardPage() {
 const [params, setParams] = useSearchParams(); const navigate = useNavigate();
 const raw = Number(params.get("jahr") ?? aktuellesUmsatzjahr());
 const jahr = Number.isInteger(raw) && raw >= 2000 && raw <= 2100 ? raw : aktuellesUmsatzjahr();
 const [data, setData] = useState<FinanzDashboard | null>(null);
 const [error, setError] = useState<string | null>(null); const [reload, setReload] = useState(0);
 const [objekt, setObjekt] = useState(""); const [metric, setMetric] = useState<Kennzahl>("prognose");
 const [grenze, setGrenze] = useState(""); const [saving, setSaving] = useState(false);
 useEffect(() => {
  const refresh = () => setReload(n => n + 1);
  window.addEventListener("kc-umsatz-changed", refresh); window.addEventListener("focus", refresh);
  return () => { window.removeEventListener("kc-umsatz-changed", refresh); window.removeEventListener("focus", refresh); };
 }, []);
 useEffect(() => {
  const controller = new AbortController(); setData(null); setError(null);
  getFinanzDashboard(jahr, controller.signal).then(d => { if (!controller.signal.aborted) { setData(d); setGrenze(String(d.umsatzgrenze)); } })
   .catch(e => { if (!controller.signal.aborted) setError(getApiErrorMessage(e)); });
  return () => controller.abort();
 }, [jahr, reload]);
 const rows = (data?.finanzen.positionen ?? []).filter(p => !objekt || objektSchluessel(p) === objekt);
 const sum = (field: Kennzahl) => sumEuro(rows.map(p => p[field]));
 const parsed = Number(grenze.replace(",", "."));
 const validLimit = /^\d{1,10}([.,]\d{1,2})?$/.test(grenze) && parsed > 0;
 const save = async () => {
  setSaving(true); setError(null);
  try { setData(await saveFinanzDashboardGrenze(jahr, parsed)); }
  catch (e) { setError(getApiErrorMessage(e)); } finally { setSaving(false); }
 };
 const open = (p: FinanzPosition) => {
  if (p.buchungId !== null) navigate(`/vermietung/abrechnung?buchungId=${p.buchungId}`, { state: { returnTo: `/vermietung/finanz-dashboard?jahr=${jahr}` } });

 };
 return <Box sx={{ p: { xs: 2, md: 3 } }}>
  <Stack direction={{ xs: "column", sm: "row" }} spacing={2} justifyContent="space-between" sx={{ mb: 2 }}>
   <Box><Typography variant="h4">Finanz-Dashboard</Typography><Typography color="text.secondary">Vermietungsleistungen nach Leistungsjahr / Mietjahr · Zahlungen nach Zahlungsdatum</Typography></Box>
   <Stack direction="row" spacing={1} flexWrap="wrap" useFlexGap>
    <TextField select label="Jahr" size="small" value={jahr} onChange={e => setParams({ jahr: e.target.value })} sx={{ minWidth: 100 }}>{Array.from({ length: 101 }, (_, i) => 2100 - i).map(y => <MenuItem key={y} value={y}>{y}</MenuItem>)}</TextField>
    <TextField select label="Mietobjekt" size="small" value={objekt || "ALLE"} onChange={e => setObjekt(e.target.value === "ALLE" ? "" : e.target.value)} sx={{ minWidth: 180 }}><MenuItem value="ALLE">Alle Mietobjekte</MenuItem>{objektOptionen(data?.finanzen.positionen ?? []).map(o => <MenuItem key={o.id} value={o.id}>{o.name}</MenuItem>)}</TextField>
   </Stack>
  </Stack>
  {error && <Alert severity="error" action={<Button onClick={() => setReload(n => n + 1)}>Erneut laden</Button>}>{error}</Alert>}
  {!data && !error && <CircularProgress aria-label="Finanz-Dashboard wird geladen" />}
  {data && <>
   <Box sx={{ display: "grid", gridTemplateColumns: { xs: "1fr", sm: "1fr 1fr", lg: "repeat(4, 1fr)" }, gap: 2, my: 2 }}>
    {kennzahlen.map(([field, label, detail]) => <Paper key={field} variant="outlined" sx={{ p: 2, borderColor: metric === field ? "primary.main" : "divider" }}>
     <Button onClick={() => setMetric(field)} aria-pressed={metric === field} sx={{ p: 0, textAlign: "left" }}>{label}</Button>
     <Typography variant="h5" sx={{ my: 1, fontVariantNumeric: "tabular-nums" }}>{euro(sum(field))}</Typography>
     <Typography variant="body2" color="text.secondary">{detail}</Typography>
    </Paper>)}
   </Box>
   <Alert severity="info" sx={{ mb: 2 }}>Die Kennzahlen überschneiden sich: Forderungen und Jahresmieten sind bereits in der Prognose enthalten. Zahlungen werden nicht zum Umsatz addiert. Die Ampel bewertet dieselbe Jahresprognose. Für jede Kennzahl zeigt ein Klick die zugehörigen Einzelpositionen.</Alert>
   <Paper variant="outlined" sx={{ p: 2, mb: 2 }}><Typography variant="h6">Planungsgrenze {jahr}</Typography>
    <Typography sx={{ mb: 2 }}>Prognose: {euro(sum("prognose"))} · Grenze für alle Mietobjekte: {euro(data.umsatzgrenze)}</Typography>
    <Stack direction={{ xs: "column", sm: "row" }} spacing={2}><TextField size="small" label="Umsatzgrenze in Euro" value={grenze} onChange={e => setGrenze(e.target.value)} inputProps={{ inputMode: "decimal" }} disabled={saving} /><Button disabled={saving || !validLimit} onClick={save}>Grenze speichern</Button></Stack>
    <Typography variant="body2" color="text.secondary" sx={{ mt: 1 }}>Die Dashboard-Planungsgrenze ist unabhängig von den zentralen Warnschwellen der Umsatzampel.</Typography>
   </Paper>
   <Paper variant="outlined" sx={{ p: 2, mb: 2 }}><Typography variant="h6">Jahresverlauf · tatsächlicher Umsatz nach Leistungszuordnung</Typography>
    <Jahresverlauf rows={rows} prior={(data.vorjahrFinanzen?.positionen ?? []).filter(p => !objekt || objektSchluessel(p) === objekt)} grenze={data.umsatzgrenze} />
    <Typography variant="body2">Vorjahr: {euro(sumEuro((data.vorjahrFinanzen?.positionen ?? []).filter(p => !objekt || objektSchluessel(p) === objekt).map(p => p.umsatz)))}</Typography>
    <TableContainer><Table size="small" aria-label="Monatliche Vermietungsumsätze"><TableHead><TableRow><TableCell>Monat</TableCell><TableCell align="right">Umsatz</TableCell><TableCell align="right">Prognose</TableCell></TableRow></TableHead><TableBody>{Array.from({ length: 12 }, (_, i) => <TableRow key={i}><TableCell>{new Intl.DateTimeFormat("de-DE", { month: "long" }).format(new Date(jahr, i, 1))}</TableCell><TableCell align="right">{euro(sumEuro(rows.filter(p => Number(p.datum.slice(5, 7)) === i + 1).map(p => p.umsatz)))}</TableCell><TableCell align="right">{euro(sumEuro(rows.filter(p => Number(p.datum.slice(5, 7)) === i + 1).map(p => p.prognose)))}</TableCell></TableRow>)}</TableBody></Table></TableContainer>
   </Paper>
   <Paper variant="outlined" sx={{ p: 2, mb: 2 }}><Typography variant="h6">Tatsächlicher Umsatz nach Buchungsquelle</Typography><Stack direction="row" spacing={2} useFlexGap flexWrap="wrap">{[...new Set(rows.map(p => p.quelle))].sort().map(q => <Typography key={q}>{q}: {euro(sumEuro(rows.filter(p => p.quelle === q).map(p => p.umsatz)))}</Typography>)}</Stack></Paper>
   <Paper variant="outlined" sx={{ mb: 2 }}><Typography variant="h6" sx={{ p: 2 }}>{kennzahlen.find(k => k[0] === metric)?.[1]} · Einzelpositionen {jahr}</Typography>
    <TableContainer sx={{ display: { xs: "none", md: "block" } }}><Table size="small" aria-label="Nachvollziehbare Finanzkennzahlen"><TableHead><TableRow><TableCell>Zuordnung</TableCell><TableCell>Buchung / Vertrag</TableCell><TableCell>Mietobjekt / Bereiche</TableCell><TableCell>Berechnungsgrund</TableCell><TableCell align="right">Betrag</TableCell></TableRow></TableHead><TableBody>
     {rows.filter(p => p[metric] !== 0).map((p, i) => <TableRow key={i}><TableCell>{new Intl.DateTimeFormat("de-DE").format(new Date(p.datum + "T12:00:00"))}</TableCell><TableCell>{p.buchungId !== null ? <Button onClick={() => open(p)}>{p.buchungsnummer ?? (p.buchungId !== null ? `#${p.buchungId}` : `Vertrag #${p.mietverhaeltnisId}`)}</Button> : p.mietverhaeltnisId !== null ? `Vertrag #${p.mietverhaeltnisId}` : "Sonstige Einnahme"}<Typography variant="caption" display="block">{p.status} · {p.quelle}</Typography></TableCell><TableCell>{p.mietobjekt}<Typography variant="caption" display="block">{p.mietbereiche.join(" + ")}</Typography></TableCell><TableCell>{p.grund}{p.geschaetzt && <Typography variant="caption" display="block">Betrag geschätzt / Prüffall</Typography>}</TableCell><TableCell align="right" sx={{ whiteSpace: "nowrap" }}>{euro(p[metric])}</TableCell></TableRow>)}
     {!rows.some(p => p[metric] !== 0) && <TableRow><TableCell colSpan={5}>Keine Positionen für diese Auswahl.</TableCell></TableRow>}
     <TableRow><TableCell colSpan={4}>Summe</TableCell><TableCell align="right">{euro(sum(metric))}</TableCell></TableRow>
    </TableBody></Table></TableContainer>
    <Stack spacing={2} sx={{ display: { xs: "flex", md: "none" }, p: 2 }} aria-label="Finanzpositionen mobil">
     {rows.filter(p => p[metric] !== 0).map((p, i) => <Paper key={i} variant="outlined" sx={{ p: 2 }}>
      <Stack direction="row" justifyContent="space-between" alignItems="center" spacing={1}><Typography>{p.buchungsnummer ?? (p.buchungId !== null ? `#${p.buchungId}` : p.mietverhaeltnisId !== null ? `Vertrag #${p.mietverhaeltnisId}` : "Sonstige Einnahme")}</Typography><Typography fontWeight={600} sx={{ whiteSpace: "nowrap" }}>{euro(p[metric])}</Typography></Stack>
      <Typography variant="body2" color="text.secondary">{p.mietobjekt} · {p.mietbereiche.join(" + ")}</Typography>
      <Typography variant="body2" sx={{ my: 1 }}>{p.grund}</Typography>
      <Typography variant="caption" display="block">{p.datum} · {p.status}{p.geschaetzt ? " · geschätzt / Prüffall" : ""}</Typography>
      {p.buchungId !== null && <Button size="small" onClick={() => open(p)}>Buchung öffnen</Button>}
     </Paper>)}
     {!rows.some(p => p[metric] !== 0) && <Typography>Keine Positionen für diese Auswahl.</Typography>}
     <Typography fontWeight={600}>Summe: {euro(sum(metric))}</Typography>
    </Stack>
   </Paper>
   {data.finanzen.hinweise.map(h => <Alert key={h} severity={/prüfen|unvollständig|fehlende/.test(h) ? "warning" : "info"} sx={{ mb: 1 }}>{h}</Alert>)}
  </>}
 </Box>;
}
