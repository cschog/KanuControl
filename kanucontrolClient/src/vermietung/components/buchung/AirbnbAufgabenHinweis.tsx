import { verschiebeAirbnbAufgaben } from "@/vermietung/utils/airbnbAufgabenAufschub";
import { useEffect, useState } from "react";
import { Alert, Box, Button, Stack, Typography } from "@mui/material";
import { useNavigate } from "react-router-dom";
import { airbnbAufgabeUrl, getAirbnbAufgaben, reviewAirbnbAufgabe, type AirbnbAufgabe } from "@/vermietung/api/airbnbImportApi";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import type { Buchung } from "@/vermietung/types/Buchung";

export default function AirbnbAufgabenHinweis({ buchung, editMode, onEdit }: { buchung: Buchung; editMode: boolean; onEdit: () => void }) {
  const navigate = useNavigate();
  const [tasks, setTasks] = useState<AirbnbAufgabe[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);
  const [done, setDone] = useState(false);
  useEffect(() => {
    let cancelled = false;
    setError(null); setDone(false);
    getAirbnbAufgaben().then(items => { if (!cancelled) setTasks(items); })
      .catch(() => { if (!cancelled) setError("Offene Airbnb-Aufgaben konnten nicht geladen werden."); });
    return () => { cancelled = true; };
  }, [buchung]);
  const current = tasks.find(t => t.buchungId === buchung.id);
  const next = tasks.find(t => t.buchungId !== buchung.id);
  async function review() {
    if (!current || editMode || busy) return;
    setBusy(true); setError(null);
    try { setTasks(await reviewAirbnbAufgabe(current)); setDone(true); }
    catch (e: unknown) { setError(getApiErrorMessage(e, "Bitte offene Angaben ergänzen und speichern.")); }
    finally { setBusy(false); }
  }
  return <Stack spacing={1} sx={{ mb: 2 }}>
    {error && <Alert severity="warning">{error}</Alert>}
    {done && <Alert severity="success">Airbnb-Buchung geprüft. Sie wird beim Öffnen der Vermietung nicht mehr automatisch vorgelegt.</Alert>}
    {current && <Alert severity="warning"><Stack spacing={1}>
      <Typography fontWeight="bold">Für diese Airbnb-Buchung ist noch etwas zu tun</Typography>
      {current.gruende.map(reason => <Typography key={reason}>{reason}</Typography>)}
      <Typography variant="body2">Die Prüfung umfasst auch die Airbnb-Beträge. Der Kalender liefert diese nicht mit.</Typography>
      <Stack direction={{ xs: "column", sm: "row" }} spacing={1}>
        <Button variant="contained" disabled={editMode || busy} onClick={onEdit}>Angaben ergänzen</Button>
        <Button variant="outlined" disabled={editMode || busy} onClick={() => void review()}>Daten und Beträge geprüft</Button>
        <Button disabled={editMode || busy} onClick={() => { verschiebeAirbnbAufgaben(); navigate("/vermietung?uebersicht=1"); }}>Später bearbeiten</Button>
      </Stack>
      {editMode && <Typography variant="body2">Änderungen zuerst speichern, danach die Prüfung bestätigen.</Typography>}
    </Stack></Alert>}
    {(current || done) && <Box sx={{ display: "flex", flexWrap: "wrap", gap: 1 }}>
      {next && <Button disabled={editMode || busy} onClick={() => navigate(airbnbAufgabeUrl(next))}>Nächste offene Airbnb-Aufgabe ({tasks.filter(t => t.buchungId !== buchung.id).length})</Button>}
      <Button disabled={editMode || busy} onClick={() => navigate("/vermietung?uebersicht=1")}>Zur Vermietungsübersicht</Button>
    </Box>}
  </Stack>;
}
