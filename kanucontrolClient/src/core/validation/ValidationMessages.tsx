import { Alert, Box, Button, Stack, Typography } from "@mui/material";
import { useLocation, useNavigate } from "react-router-dom";
import { useState } from "react";
import { hasRole, isAdmin } from "@/core/auth/useTenant";
import type { ValidationMessage } from "./types";
import { resolveValidationTarget } from "./validationNavigation";
import { confirmLeaveEditor, withConfirmedNavigation } from "./unsavedChanges";

export function ValidationMessages({ messages, documentKey }: { messages: ValidationMessage[]; documentKey?: string }) {
  const navigate = useNavigate();
  const location = useLocation();
  const [denied, setDenied] = useState(false);
  return <Stack spacing={1}>
    {denied && <Alert severity="info">Für diese Eingabestelle fehlt Ihnen die Berechtigung. Bitte wenden Sie sich an die Verwaltung.</Alert>}
    {messages.map((item, index) => {
      const path = item.target ? resolveValidationTarget(item.target) : null;
      return <Box key={`${item.code ?? "legacy"}-${index}`}>
        <Typography component="span">{item.severity === "ERROR" ? "Fehler: " : item.severity === "INFO" ? "Hinweis: " : "Warnung: "}{item.message}</Typography>
        {path && <Button size="small" onClick={async () => {
          if (!(isAdmin() || (hasRole("KJFP") && item.target?.type !== "CONFIGURATION"))) { setDenied(true); return; }
          if (!(await confirmLeaveEditor())) return;
          const scroller = document.querySelector("main");
          withConfirmedNavigation(() => navigate(path, { state: { validationReturn: {
            path: location.pathname + location.search,
            contextId: item.target?.contextId,
            documentKey,
            scrollTop: scroller?.scrollTop ?? 0,
          } } }));
        }}>Fehler beheben</Button>}
      </Box>;
    })}
  </Stack>;
}
