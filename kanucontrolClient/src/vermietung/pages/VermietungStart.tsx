// src/vermietung/pages/VermietungStart.tsx
import { Alert, Box, Button, CircularProgress, Grid } from "@mui/material";
import { useNavigate, useSearchParams } from "react-router-dom";
import { useEffect, useState } from "react";
import { getAirbnbAufgaben, airbnbAufgabeUrl, type AirbnbAufgabe } from "@/vermietung/api/airbnbImportApi";

import { ModuleButton } from "@/core/components/common/ModuleButton";
import { moduleTypeMap } from "@/core/theme/moduleMap";

const VermietungStart = () => {
  const navigate = useNavigate();
  const [params] = useSearchParams();
  const overview = params.get("uebersicht") === "1";
  const [checking, setChecking] = useState(!overview);
  const [tasks, setTasks] = useState<AirbnbAufgabe[]>([]);
  const [error, setError] = useState(false);
  useEffect(() => {
    let cancelled = false;
    setChecking(!overview); setError(false);
    getAirbnbAufgaben().then(items => {
      if (cancelled) return;
      setTasks(items);
      // Bei einem nicht importierbaren Ereignis gibt es noch keine Buchung zum Öffnen.
      const firstBooking = items.find(task => task.buchungId !== null);
      if (!overview && firstBooking) navigate(airbnbAufgabeUrl(firstBooking), { replace: true });
    }).catch(() => { if (!cancelled) setError(true); })
      .finally(() => { if (!cancelled) setChecking(false); });
    return () => { cancelled = true; };
  }, [navigate, overview]);

  if (checking) return <Box sx={{ p: 3 }}><CircularProgress aria-label="Offene Airbnb-Buchungen werden geprüft" /></Box>;

  return (
    <Box sx={{ p: 3 }}>
      {error && <Alert severity="warning" sx={{ mb: 2 }}>Offene Airbnb-Aufgaben konnten nicht geladen werden. Die Vermietung bleibt verfügbar.</Alert>}
      {tasks.map(task => <Alert key={`${task.objektId}-${task.uid}`} severity="warning" sx={{ mb: 2 }}
        action={<Button onClick={() => navigate(airbnbAufgabeUrl(task))}>{task.buchungId ? "Buchung öffnen" : "Import prüfen"}</Button>}>
        {task.gast}: {task.gruende.join(" ")}
      </Alert>)}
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
