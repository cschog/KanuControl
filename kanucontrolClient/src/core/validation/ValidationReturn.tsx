import { Alert, Button } from "@mui/material";
import { useLocation, useNavigate } from "react-router-dom";
import { useAppContext } from "@/core/components/context/AppContext";
import { confirmLeaveEditor, withConfirmedNavigation } from "./unsavedChanges";

export function ValidationReturn() {
  const location = useLocation();
  const navigate = useNavigate();
  const { active } = useAppContext();
  const origin = location.state?.validationReturn as { path: string; contextId?: number; scrollTop: number } | undefined;
  if (!origin || !origin.path.startsWith("/") || origin.path.startsWith("//")) return null;
  const changed = !!origin.contextId && origin.contextId !== active?.id;
  return <Alert severity="info" sx={{ mb: 2 }} action={<Button color="inherit" disabled={changed} onClick={async () => {
    if (await confirmLeaveEditor()) withConfirmedNavigation(() => navigate(origin.path, { state: { validationRestore: origin } }));
  }}>Zurück zur Validierung</Button>}>
    {changed ? "Die aktive Veranstaltung wurde geändert. Bitte stellen Sie den ursprünglichen Veranstaltungskontext wieder her." : "Korrigieren und speichern Sie die Angaben. Bei der Rückkehr wird erneut geprüft. Auch ein Abbruch ist möglich."}
  </Alert>;
}
