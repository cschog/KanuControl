import { useState } from "react";
import { createRoot } from "react-dom/client";
import { ThemeProvider, CssBaseline, Button, Container, Box } from "@mui/material";
import theme from "../../src/core/theme/theme";
import keycloak from "../../src/core/auth/keycloak";
import VeranstaltungProgrammPanel from "../../src/kjfp/components/veranstaltung/VeranstaltungProgrammPanel";
keycloak.updateToken = async () => false;
function Preview() {
  const [id, setId] = useState(42);
  return <ThemeProvider theme={theme}><CssBaseline /><Box component="main" sx={{ height: "100dvh", overflow: "auto" }}><Container sx={{ py: 2 }}><Button onClick={() => setId(id === 42 ? 43 : 42)}>Andere Veranstaltung</Button><Box sx={{ height: location.search.includes("scroll") ? 1100 : 0 }} /><VeranstaltungProgrammPanel key={id} veranstaltungId={id} disabled={location.search.includes("readonly")} /><Box sx={{ height: location.search.includes("scroll") ? 1200 : 0 }} /></Container></Box></ThemeProvider>;
}
createRoot(document.getElementById("root")!).render(<Preview />);
