import { useEffect, useState } from "react";
import { Alert, Autocomplete, Box, TextField, Tooltip, Typography } from "@mui/material";
import { useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { useAppContext } from "@/core/components/context/AppContext";
import { getVeranstaltungenPage, setActiveVeranstaltung } from "@/kjfp/api/services/veranstaltungApi";
import type { VeranstaltungList } from "@/kjfp/types/veranstaltung/VeranstaltungList";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { confirmLeaveEditor, withConfirmedNavigation } from "@/core/validation/unsavedChanges";

export function ActiveEventSelector() {
  const { schema, active, reload, setSwitching } = useAppContext();
  const [options, setOptions] = useState<VeranstaltungList[]>([]);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const location = useLocation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  useEffect(() => {
    let current = true;
    getVeranstaltungenPage().then(rows => { if (current) setOptions(rows); })
      .catch(err => { if (current) setError(getApiErrorMessage(err)); });
    return () => { current = false; };
  }, [schema, active?.id]);
  const selected = options.find(v => v.id === active?.id) ?? null;
  return <Box sx={{ py: 0.5, width: { xs: "100%", sm: 460 }, maxWidth: "100%" }}>
    <Typography variant="caption">{schema}</Typography>
    <Tooltip title="Veranstaltungsbezogene Funktionen beziehen sich auf die aktuell ausgewählte Veranstaltung.">
      <Box sx={{ bgcolor: "background.paper", color: "text.primary", borderRadius: 1, p: 1 }}>
        <Autocomplete options={options} value={selected} size="small" disableClearable={!!selected}
          disabled={busy} loading={busy} getOptionLabel={v => `${v.name} (${v.beginnDatum})`}
          isOptionEqualToValue={(a, b) => a.id === b.id}
          noOptionsText="Keine Veranstaltungen verfügbar"
          renderInput={params => <TextField {...params} label="Aktive Veranstaltung"
            placeholder={active?.name ?? "Keine aktive Veranstaltung ausgewählt"} />}
          onChange={async (_, next) => {
            if (!next || next.id === active?.id || !confirmLeaveEditor()) return;
            if (!window.confirm("Die aktive Veranstaltung wird für alle Benutzer dieses Mandanten gewechselt. Fortfahren?")) return;
            setBusy(true); setSwitching?.(true); setError(null);
            try {
              await queryClient.cancelQueries();
              await setActiveVeranstaltung(next.id);
              queryClient.clear();
              await reload();
              const path = location.pathname.includes("/reisekosten/")
                ? `/veranstaltungen/${next.id}/finanzen/fahrkosten`
                : location.pathname.replace(/^\/veranstaltungen\/\d+(?=\/)/, `/veranstaltungen/${next.id}`);
              withConfirmedNavigation(() => navigate(path, { replace: true, state: null }));
            } catch (err) { setError(getApiErrorMessage(err)); }
            finally { setSwitching?.(false); setBusy(false); }
          }} />
        {!active && <Typography variant="caption">Keine aktive Veranstaltung ausgewählt</Typography>}
      </Box>
    </Tooltip>
    {error && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}
  </Box>;
}
