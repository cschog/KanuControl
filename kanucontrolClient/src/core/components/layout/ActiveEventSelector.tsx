import BaseDialog from "@/core/components/common/BaseDialog";
import InfoOutlinedIcon from "@mui/icons-material/InfoOutlined";
import { useEffect, useState } from "react";
import { Alert, Autocomplete, Box, Button, IconButton, TextField, Tooltip, Typography } from "@mui/material";
import { useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { useAppContext } from "@/core/components/context/AppContext";
import { getVeranstaltungenPage, setActiveVeranstaltung } from "@/kjfp/api/services/veranstaltungApi";
import type { VeranstaltungList } from "@/kjfp/types/veranstaltung/VeranstaltungList";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { hasUnsavedChanges, withConfirmedNavigation } from "@/core/validation/unsavedChanges";

export function ActiveEventSelector() {
  const { schema, active, reload, setSwitching } = useAppContext();
  const [options, setOptions] = useState<VeranstaltungList[]>([]);
  const [selectionOpen, setSelectionOpen] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);
  const [pending, setPending] = useState<VeranstaltungList | null>(null);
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
  }, [schema, active]);
  const handleSwitch = async () => {
    if (!pending || busy) return;
    const next = pending;
    setBusy(true);
    setSwitching?.(true);
    setError(null);
    try {
      await queryClient.cancelQueries();
      await setActiveVeranstaltung(next.id);
      queryClient.clear();
      await reload();
      const path = location.pathname.includes("/reisekosten/")
        ? `/veranstaltungen/${next.id}/finanzen/fahrkosten`
        : location.pathname.replace(/^\/veranstaltungen\/\d+(?=\/)/, `/veranstaltungen/${next.id}`);
      withConfirmedNavigation(() => navigate(path, { replace: true, state: null }));
      setPending(null);
    } catch (err) {
      setError(getApiErrorMessage(err));
    } finally {
      setSwitching?.(false);
      setBusy(false);
    }
  };
  const closeConfirmation = () => { if (!busy) setPending(null); };
  // The context is authoritative for the current name and date, even while the list reloads.
  const displayOptions = options.map(v => v.id === active?.id
    ? { ...v, name: active.name, beginnDatum: active.beginnDatum }
    : v);
  const selected = displayOptions.find(v => v.id === active?.id) ?? null;
  return <Box sx={{ py: 0.5, width: "100%", maxWidth: "100%" }}>
      <Box sx={{ bgcolor: "#EAF2FB", color: "text.primary", borderRadius: 1, p: 1.25, border: "1px solid", borderColor: "#8CAFD6" }}>
        <Box sx={{ display: "flex", alignItems: "center", gap: 0.5 }}>
        <Autocomplete sx={{ flex: 1, minWidth: 0 }}
          onOpen={() => { setSelectionOpen(true); setHelpOpen(false); }}
          onClose={() => setSelectionOpen(false)}
          options={displayOptions} value={selected} size="small" disableClearable={!!selected}
          disabled={busy} loading={busy} getOptionLabel={v => `${v.name} (${v.beginnDatum})`}
          isOptionEqualToValue={(a, b) => a.id === b.id}
          noOptionsText="Keine Veranstaltungen verfügbar"
          renderInput={params => <TextField {...params} label="Aktive Veranstaltung"
            sx={{ "& .MuiOutlinedInput-root": { bgcolor: "#FFFFFF" }, "& .MuiInputLabel-root": { color: "#24578A" } }}
            placeholder={active?.name ?? "Keine aktive Veranstaltung ausgewählt"} />}
          onChange={(_, next) => {
            if (!next || next.id === active?.id) return;
            setError(null);
            setHelpOpen(false);
            setPending(next);
          }} />
        <Tooltip title="Veranstaltungsbezogene Funktionen beziehen sich auf die aktuell ausgewählte Veranstaltung."
          placement="left" disableInteractive open={helpOpen && !selectionOpen}
          onOpen={() => setHelpOpen(true)} onClose={() => setHelpOpen(false)}>
          <IconButton size="small" aria-label="Information zur aktiven Veranstaltung" sx={{ color: "#24578A" }}>
            <InfoOutlinedIcon fontSize="small" />
          </IconButton>
        </Tooltip>
        </Box>
        {!active && <Typography variant="caption">Keine aktive Veranstaltung ausgewählt</Typography>}
      </Box>
    {error && !pending && <Alert severity="error" onClose={() => setError(null)}>{error}</Alert>}
    <BaseDialog open={pending !== null} title="Aktive Veranstaltung wechseln"
      onClose={closeConfirmation} loading={busy} maxWidth="sm"
      actions={<>
        <Button onClick={closeConfirmation} disabled={busy}>Abbrechen</Button>
        <Button variant="contained" onClick={() => void handleSwitch()} disabled={busy}>
          {busy ? "Veranstaltung wird gewechselt…" : "Veranstaltung wechseln"}
        </Button>
      </>}>
      <Typography>Die aktive Veranstaltung wird für alle Benutzer dieses Mandanten gewechselt.</Typography>
      <Typography sx={{ mt: 2 }}>Neue Veranstaltung: <strong>{pending?.name}</strong></Typography>
      {hasUnsavedChanges() && <Alert severity="warning" sx={{ mt: 2 }}>
        Nicht gespeicherte Änderungen werden beim Wechsel verworfen. Brechen Sie ab, um diese zunächst zu speichern.
      </Alert>}
      {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
    </BaseDialog>
  </Box>;
}
