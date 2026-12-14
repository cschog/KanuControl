import { airbnbAufgabenVerschoben, verschiebeAirbnbAufgaben } from "@/vermietung/utils/airbnbAufgabenAufschub";
import UmsatzAmpel from "@/vermietung/components/UmsatzAmpel";
// src/vermietung/pages/VermietungStart.tsx
import { Alert, Box, Button, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, Grid, Typography } from "@mui/material";
import { useNavigate } from "react-router-dom";
import { useEffect, useState } from "react";
import { getAirbnbAufgaben, airbnbAufgabeUrl, type AirbnbAufgabe } from "@/vermietung/api/airbnbImportApi";

import { ModuleButton } from "@/core/components/common/ModuleButton";
import { moduleTypeMap } from "@/core/theme/moduleMap";

const VermietungStart = () => {
  const navigate = useNavigate();
  const [checking, setChecking] = useState(true);
  const [aufforderung, setAufforderung] = useState(false);
  const [tasks, setTasks] = useState<AirbnbAufgabe[]>([]);
  const [error, setError] = useState(false);
  useEffect(() => {
    let cancelled = false;
    setChecking(true); setError(false);
    getAirbnbAufgaben().then(items => {
      if (cancelled) return;
      setTasks(items);
      setAufforderung(items.length > 0 && !airbnbAufgabenVerschoben());
    }).catch(() => { if (!cancelled) setError(true); })
      .finally(() => { if (!cancelled) setChecking(false); });
    return () => { cancelled = true; };
  }, []);

  const verschieben = () => { verschiebeAirbnbAufgaben(); setAufforderung(false); };
  const zuerstBearbeiten = tasks.find(task => task.buchungId !== null) ?? tasks[0];

  if (checking) return <Box sx={{ p: 3 }}><CircularProgress aria-label="Offene Airbnb-Buchungen werden geprüft" /></Box>;

  return (
    <Box sx={{ p: 3 }}>
      <Dialog open={aufforderung} onClose={verschieben} fullWidth maxWidth="sm" aria-labelledby="airbnb-aufforderung">
        <DialogTitle id="airbnb-aufforderung">Offene Airbnb-Buchungen prüfen</DialogTitle>
        <DialogContent>
          <Typography sx={{ mb: 2 }}>Bei {tasks.length === 1 ? "einer Airbnb-Buchung fehlen noch Angaben oder die Prüfung der Beträge" : `${tasks.length} Airbnb-Buchungen sind noch Angaben oder Beträge zu prüfen`}.</Typography>
          {zuerstBearbeiten && <Alert severity="warning">{zuerstBearbeiten.gast}: {zuerstBearbeiten.gruende.join(" ")}</Alert>}
          <Typography sx={{ mt: 2 }}>Du kannst die Bearbeitung verschieben und die Vermietung weiter nutzen. Die Aufgaben bleiben offen. Beim nächsten Start von KC erscheint diese Aufforderung erneut.</Typography>
        </DialogContent>
        <DialogActions>
          <Button onClick={verschieben}>Später bearbeiten</Button>
          <Button variant="contained" onClick={() => { if (zuerstBearbeiten) { setAufforderung(false); navigate(airbnbAufgabeUrl(zuerstBearbeiten)); } }}>Jetzt bearbeiten</Button>
        </DialogActions>
      </Dialog>
      {error && <Alert severity="warning" sx={{ mb: 2 }}>Offene Airbnb-Aufgaben konnten nicht geladen werden. Die Vermietung bleibt verfügbar.</Alert>}
      {tasks.map(task => <Alert key={`${task.objektId}-${task.uid}`} severity="warning" sx={{ mb: 2 }}
        action={<Button onClick={() => navigate(airbnbAufgabeUrl(task))}>{task.buchungId ? "Buchung öffnen" : "Import prüfen"}</Button>}>
        {task.gast}: {task.gruende.join(" ")}
      </Alert>)}
      <UmsatzAmpel />
      <Grid container spacing={2}>
        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton label="Veranstalter" moduleType={moduleTypeMap.mieter} onClick={() => navigate("/vermietung/veranstalter")} />
        </Grid>
        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton
            label="Mieter"
            moduleType={moduleTypeMap.mieter}
            onClick={() => navigate("/vermietung/mieter")}
          />
        </Grid>

        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton
            label="Mietobjekte"
            moduleType={moduleTypeMap.mietobjekte}
            onClick={() => navigate("/vermietung/mietobjekte")}
          />
        </Grid>

        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton
            label="Buchung"
            moduleType={moduleTypeMap.buchung}
            onClick={() => navigate("/vermietung/buchung")}
          />
        </Grid>

        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton
            label="Abrechnung"
            moduleType={moduleTypeMap.abrechnung}
            onClick={() => navigate("/vermietung/abrechnung?status=ABRECHENBAR")}
          />
        </Grid>

        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton label="Finanz-Dashboard" moduleType={moduleTypeMap.abrechnung}
            onClick={() => navigate("/vermietung/finanz-dashboard")} />
        </Grid>

        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton label="Verbrauch & Belegung" moduleType={moduleTypeMap.abrechnung}
            onClick={() => navigate("/vermietung/verbrauch-dashboard")} />
        </Grid>

        <Grid size={{ xs: 12, sm: 6, md: 4 }}>
          <ModuleButton
            label="Verwaltung"
            moduleType={moduleTypeMap.vermietungVerwaltung}
            onClick={() => navigate("/vermietung/verwaltung")}
          />
        </Grid>
      </Grid>
    </Box>
  );
};

export default VermietungStart;
