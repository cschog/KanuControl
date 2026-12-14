import BaseDialog from "@/core/components/common/BaseDialog";
import InfoOutlinedIcon from "@mui/icons-material/InfoOutlined";
import { useState } from "react";
import { Alert, Autocomplete, Box, Button, IconButton, TextField, Tooltip, Typography } from "@mui/material";
import { useLocation, useNavigate } from "react-router-dom";
import { useQueryClient } from "@tanstack/react-query";
import { useVermietungContext } from "@/vermietung/context/VermietungContext";
import { setMietobjektAktiv } from "@/vermietung/api/mietobjektApi";
import type { Mietobjekt } from "@/vermietung/types/Mietobjekt";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { hasUnsavedChanges, withConfirmedNavigation } from "@/core/validation/unsavedChanges";

export function ActiveRentalSelector() {
  const { mietobjekt, mietobjekte = [], loading, error: loadError, reload, setSwitching } = useVermietungContext();
  const [selectionOpen, setSelectionOpen] = useState(false);
  const [helpOpen, setHelpOpen] = useState(false);
  const [pending, setPending] = useState<Mietobjekt | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const location = useLocation();
  const navigate = useNavigate();
  const queryClient = useQueryClient();
  const closeConfirmation = () => { if (!busy) setPending(null); };
  const handleSwitch = async () => {
    if (!pending || busy) return;
    setBusy(true); setError(null); setSwitching?.(true);
    try {
      await queryClient.cancelQueries();
      await setMietobjektAktiv(pending.id);
      queryClient.clear();
      await reload();
      // A deep link into the previous object's booking must not reopen after changing context.
      const params = new URLSearchParams(location.search);
      for (const key of ["buchungId", "mietobjektId", "mietbereichId", "airbnbAufgabe"]) params.delete(key);
      withConfirmedNavigation(() => navigate({ pathname: location.pathname, search: params.toString() }, { replace: true, state: null }));
      setPending(null);
    } catch (err) { setError(getApiErrorMessage(err)); }
    finally { setSwitching?.(false); setBusy(false); }
  };
  const options = mietobjekte.map(o => o.id === mietobjekt?.id ? mietobjekt : o);
  return <Box sx={{ py: 0.5, width: "100%", maxWidth: "100%" }}>
    <Box sx={{ bgcolor: "#EAF2FB", color: "text.primary", borderRadius: 1, p: 1.25, border: "1px solid", borderColor: "#8CAFD6" }}>
      <Box sx={{ display: "flex", alignItems: "center", gap: 0.5 }}>
        <Autocomplete sx={{ flex: 1, minWidth: 0 }} options={options} value={mietobjekt}
          size="small" disableClearable={!!mietobjekt} disabled={busy || loading} loading={busy || loading}
          onOpen={() => { setSelectionOpen(true); setHelpOpen(false); }} onClose={() => setSelectionOpen(false)}
          getOptionLabel={o => `${o.bezeichnung}${o.ort ? ` (${o.ort})` : ""}`}
          isOptionEqualToValue={(a, b) => a.id === b.id} noOptionsText="Keine Mietobjekte verfügbar"
          renderInput={params => <TextField {...params} label="Aktives Mietobjekt"
            placeholder={loading ? "Mietobjekte werden geladen…" : "Kein aktives Mietobjekt ausgewählt"}
            sx={{ "& .MuiOutlinedInput-root": { bgcolor: "#FFFFFF" }, "& .MuiInputLabel-root": { color: "#24578A" } }} />}
          onChange={(_, next) => {
            if (!next || next.id === mietobjekt?.id) return;
            setError(null); setHelpOpen(false); setPending(next);
          }} />
        <Tooltip title="Objektbezogene Funktionen verwenden das hier ausgewählte Mietobjekt." placement="left"
          disableInteractive open={helpOpen && !selectionOpen} onOpen={() => setHelpOpen(true)} onClose={() => setHelpOpen(false)}>
          <IconButton size="small" aria-label="Information zum aktiven Mietobjekt" sx={{ color: "#24578A" }}><InfoOutlinedIcon fontSize="small" /></IconButton>
        </Tooltip>
      </Box>
      {!loading && !mietobjekt && <Typography variant="caption">Kein aktives Mietobjekt ausgewählt</Typography>}
    </Box>
    {(error || loadError) && !pending && <Alert severity="error" action={<Button disabled={busy || loading} onClick={() => { setError(null); void reload().catch(err => setError(getApiErrorMessage(err))); }}>Erneut laden</Button>}>{error || loadError}</Alert>}
    <BaseDialog open={pending !== null} title="Aktives Mietobjekt wechseln" onClose={closeConfirmation} loading={busy} maxWidth="sm"
      actions={<><Button onClick={closeConfirmation} disabled={busy}>Abbrechen</Button><Button variant="contained" onClick={() => void handleSwitch()} disabled={busy}>{busy ? "Mietobjekt wird gewechselt…" : "Mietobjekt wechseln"}</Button></>}>
      <Typography>Das aktive Mietobjekt wird für alle Benutzer dieses Mandanten gewechselt.</Typography>
      <Typography sx={{ mt: 2 }}>Neues Mietobjekt: <strong>{pending?.bezeichnung}</strong></Typography>
      {hasUnsavedChanges() && <Alert severity="warning" sx={{ mt: 2 }}>Nicht gespeicherte Änderungen werden beim Wechsel verworfen. Brechen Sie ab, um diese zunächst zu speichern.</Alert>}
      {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
    </BaseDialog>
  </Box>;
}
