import { useEffect, useState } from "react";
import { Alert, Button, MenuItem, Stack, TextField, Typography } from "@mui/material";
import { getHausregeln, saveHausregeln, type Hausregeln } from "@/vermietung/api/hausregelnApi";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
export default function HausregelnVerwaltung() {
  const [daten, setDaten] = useState<Hausregeln | null>(null);
  const [fehler, setFehler] = useState("");
  const [busy, setBusy] = useState(false);
  const [erfolg, setErfolg] = useState(false);
  useEffect(() => { let live = true; getHausregeln().then(d => { if (live) setDaten(d); }).catch(e => { if (live) setFehler(getApiErrorMessage(e)); }); return () => { live = false; }; }, []);
  async function laden() { setBusy(true); setFehler(""); setErfolg(false); try { setDaten(await getHausregeln()); } catch (e) { setFehler(getApiErrorMessage(e)); } finally { setBusy(false); } }
  async function speichern() { if (!daten || busy) return; setBusy(true); setFehler(""); setErfolg(false); try { setDaten(await saveHausregeln({ version: daten.version, hausregelnUrl: daten.hausregelnUrl })); setErfolg(true); } catch (e) { setFehler(getApiErrorMessage(e)); } finally { setBusy(false); } }
  return <Stack spacing={2} sx={{ maxWidth: 850 }}>
    <Typography variant="h6">Hausregeln</Typography>
    <Typography>Diese URL gilt zentral für alle Mietobjekte dieses Mandanten. Ob Hausregeln in neuen PDFs und E-Mails erscheinen, bestimmt die Einstellung „Hausregeln erforderlich“ am Mietobjekt. Bereits gespeicherte Dokumente und Zustimmungen bleiben erhalten.</Typography>
    {fehler && <Alert severity="error">{fehler}</Alert>}
    {erfolg && <Alert severity="success">Hausregel-URL gespeichert.</Alert>}
    {!daten && !fehler && <Typography role="status">Hausregeln werden geladen …</Typography>}
    {daten && <Stack component="form" spacing={2} onSubmit={e => { e.preventDefault(); void speichern(); }}>
      {daten.konflikt && <><Alert severity="warning">Bisher sind unterschiedliche Hausregel-URLs hinterlegt. Bitte eine gemeinsame Adresse auswählen und speichern.</Alert>
      <TextField select label="Bisherige URL übernehmen" value="" disabled={busy} onChange={e => { setDaten({ ...daten, hausregelnUrl: e.target.value }); setErfolg(false); }}>
        <MenuItem value="">Adresse auswählen …</MenuItem>{Array.from(new Set(daten.altbestand.map(a => a.url))).map(url => <MenuItem key={url} value={url}>{url}</MenuItem>)}
      </TextField></>}
      <TextField label="Hausregel-URL" type="url" value={daten.hausregelnUrl ?? ""} disabled={busy} fullWidth placeholder="https://…" slotProps={{ htmlInput: { maxLength: 2048 } }} helperText="Vollständige HTTP- oder HTTPS-Adresse ohne Zugangsdaten. Nur für Mietobjekte mit aktivierten Hausregeln erforderlich." onChange={e => { setDaten({ ...daten, hausregelnUrl: e.target.value || null }); setErfolg(false); }} />
      <Button type="submit" variant="contained" disabled={busy}>Für alle Mietobjekte speichern</Button>
    </Stack>}
    <Button disabled={busy} onClick={() => void laden()}>Gespeicherten Stand neu laden</Button>
  </Stack>;
}
