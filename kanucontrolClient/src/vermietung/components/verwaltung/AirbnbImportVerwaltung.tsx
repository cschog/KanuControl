import { useEffect, useState } from "react";
import { Alert, Box, Button, Checkbox, CircularProgress, FormControlLabel, MenuItem, Paper, Stack, TextField, Typography } from "@mui/material";
import { Link } from "react-router-dom";
import { getAirbnbImport, saveAirbnbImport, syncAirbnbImport, linkAirbnbImport, type AirbnbImport, type AirbnbImportEntry } from "@/vermietung/api/airbnbImportApi";
import { getBuchungen } from "@/vermietung/api/buchungApi";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import type { Buchung } from "@/vermietung/types/Buchung";

const datum = (value: string) => new Date(`${value}T12:00:00`).toLocaleDateString("de-DE");
export default function AirbnbImportVerwaltung({ objektId }: { objektId: number }) {
  const [config, setConfig] = useState<AirbnbImport | null>(null);
  const [aktiv, setAktiv] = useState(false);
  const [feedUrl, setFeedUrl] = useState("");
  const [busy, setBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [success, setSuccess] = useState<string | null>(null);
  const [reload, setReload] = useState(0);
  const [buchungen, setBuchungen] = useState<Buchung[]>([]);
  const [zuordnung, setZuordnung] = useState<Record<string, number | "">>({});
  const dirty = config !== null && (aktiv !== config.aktiv || feedUrl.trim().length > 0);
  useEffect(() => {
    let cancelled = false;
    setLoading(true); setError(null);
    Promise.all([getAirbnbImport(objektId), getBuchungen()]).then(([value, items]) => {
      if (!cancelled) { setConfig(value); setAktiv(value.aktiv); setFeedUrl(""); setBuchungen(items); }
    }).catch((e: unknown) => { if (!cancelled) setError(getApiErrorMessage(e, "Airbnb-Import konnte nicht geladen werden.")); })
      .finally(() => { if (!cancelled) setLoading(false); });
    return () => { cancelled = true; };
  }, [objektId, reload]);
  async function run(action: "save" | "sync", entry?: AirbnbImportEntry) {
    if (!config || busy) return;
    setBusy(true); setError(null); setSuccess(null);
    try {
      const selected = entry ? zuordnung[entry.uid] : undefined;
      const value = entry && selected ? await linkAirbnbImport(objektId, entry.uid, Number(selected))
        : action === "save" ? await saveAirbnbImport(objektId, aktiv, feedUrl, config.version) : await syncAirbnbImport(objektId);
      setConfig(value); setAktiv(value.aktiv); setFeedUrl("");
      setSuccess(entry ? "Bestehende Buchung zugeordnet." : action === "save" ? "Importeinstellungen gespeichert."
        : value.fehler ? null : "Kalender abgerufen. Bitte die Hinweise zu den Buchungen prüfen.");
    } catch (e: unknown) { setError(getApiErrorMessage(e, "Airbnb-Import fehlgeschlagen.")); }
    finally { setBusy(false); }
  }
  function kandidaten(e: AirbnbImportEntry) {
    return buchungen.filter(b => b.mietobjektId === objektId && b.buchungsquelle === "AIRBNB"
      && b.anreise.slice(0, 10) === e.anreise && b.abreise?.slice(0, 10) === e.abreise
      && !config?.ereignisse.some(v => v.buchungId === b.id));
  }
  return <Paper variant="outlined" sx={{ p: 2 }}><Stack spacing={2}>
    <Typography variant="h6">Airbnb → KC: Bootshaus importieren</Typography>
    <Typography>Bestätigte Airbnb-Buchungen mit Anreise ab 01.01.2027 werden immer für den Mietbereich „Bootshaus komplett“ übernommen. Dieser umfasst EG mit Wiese und OG; einzelne Etagen können über Airbnb nicht gewählt werden. Der automatische Abruf erfolgt alle 15 Minuten, sobald der Import aktiviert ist.</Typography>
    <Alert severity="info">Der Kalender liefert keine vollständigen Gast- oder Preisdaten. Nach der Übernahme bitte den Gast zuordnen und Personenzahl sowie Airbnb-Beträge in der Buchung ergänzen. Allgemeine Kalendersperren werden nicht als Buchungen angelegt. Stornierungen müssen in KC geprüft werden.</Alert>
    {error && <Alert severity="error">{error}</Alert>}
    {success && <Alert severity="success">{success}</Alert>}
    <Box><Button disabled={busy || loading} onClick={() => setReload(n => n + 1)}>Import neu laden</Button></Box>
    {loading ? <CircularProgress aria-label="Airbnb-Import wird geladen" /> : config && <>
      {config.fehler && <Alert severity="error">{config.fehler}</Alert>}
      <FormControlLabel label="Import von Airbnb aktivieren" control={<Checkbox checked={aktiv} disabled={busy} onChange={(_, v) => setAktiv(v)} />} />
      <TextField label={config.linkVorhanden ? "Airbnb-Kalenderlink ersetzen (optional)" : "Airbnb-Kalenderlink"}
        type="password" autoComplete="off" value={feedUrl} onChange={e => setFeedUrl(e.target.value)} disabled={busy}
        helperText={config.linkVorhanden ? "Ein Link ist gespeichert und wird aus Sicherheitsgründen nicht angezeigt. Leer lassen, um ihn beizubehalten."
          : "Den Exportlink direkt aus Airbnb einfügen. Der KC-Exportlink ist für diese Richtung ungeeignet."} />
      <Stack direction={{ xs: "column", sm: "row" }} spacing={1}>
        <Button variant="contained" disabled={busy || !dirty || (!config.linkVorhanden && !feedUrl.trim())} onClick={() => void run("save")}>Importeinstellungen speichern</Button>
        <Button variant="outlined" disabled={busy || dirty || !config.aktiv} onClick={() => void run("sync")}>Jetzt synchronisieren</Button>
      </Stack>
      {config.letzterAbruf && <Typography variant="body2">Letzter Abrufversuch: {new Date(config.letzterAbruf).toLocaleString("de-DE")}</Typography>}
      {config.ereignisse.length === 0 && <Typography>Noch keine Airbnb-Buchungen übernommen.</Typography>}
      {config.ereignisse.map(e => <Paper key={e.uid} variant="outlined" sx={{ p: 2 }}><Stack spacing={1}>
        <Typography fontWeight="bold">Airbnb {e.referenz} · {datum(e.anreise)} – {datum(e.abreise)}</Typography>
        <Typography>{e.hinweis}</Typography>
        {e.buchungId ? <Box><Button component={Link} to={`/vermietung/buchung?buchungId=${e.buchungId}&jahr=${e.anreise.slice(0, 4)}`}>Buchung öffnen und bearbeiten</Button></Box>
          : kandidaten(e).length > 0 && <Stack direction={{ xs: "column", sm: "row" }} spacing={1}>
            <TextField select label="Bestehende Airbnb-Buchung" value={zuordnung[e.uid] ?? ""} disabled={busy}
              onChange={v => setZuordnung(current => ({ ...current, [e.uid]: Number(v.target.value) }))} sx={{ minWidth: 240 }}>
              {kandidaten(e).map(b => <MenuItem key={b.id} value={b.id}>{b.buchungsnummer} · {b.mieterVorname} {b.mieterName}</MenuItem>)}
            </TextField>
            <Button disabled={busy || !zuordnung[e.uid] || dirty || !config.aktiv} onClick={() => void run("sync", e)}>Buchung zuordnen</Button>
          </Stack>}
      </Stack></Paper>)}
    </>}
  </Stack></Paper>;
}
