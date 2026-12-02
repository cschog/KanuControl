import React, { useState } from "react";
import { createRoot } from "react-dom/client";
import { Button, CssBaseline, ThemeProvider, createTheme } from "@mui/material";
import { MemberJsonImportDialog } from "../../src/core/components/person/import/MemberJsonImportDialog";
import keycloak from "../../src/core/auth/keycloak";
keycloak.updateToken = async () => false;
function Preview() {
  const [open, setOpen] = useState(false), [imports, setImports] = useState(0);
  return <ThemeProvider theme={createTheme()}><CssBaseline /><Button onClick={() => setOpen(true)}>Import öffnen</Button><div id="imports">{imports}</div><MemberJsonImportDialog open={open} eventId={5} kjfp onClose={() => setOpen(false)} onImported={() => setImports(v => v + 1)} /></ThemeProvider>;
}
createRoot(document.getElementById("root")!).render(<Preview />);
