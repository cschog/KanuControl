import { useState } from "react";
import { createRoot } from "react-dom/client";
import { Button, CssBaseline, ThemeProvider } from "@mui/material";
import theme from "../../src/core/theme/theme";
import { InfoMenuDialog } from "../../src/kjfp/components/info/InfoMenuDialog";
import { InfoDialog } from "../../src/kjfp/components/info/InfoDialog";
import type { InfoPage } from "../../src/kjfp/api/enums/InfoPage";

function Preview() {
  const [menuOpen, setMenuOpen] = useState(false);
  const [page, setPage] = useState<InfoPage | null>(null);
  return <ThemeProvider theme={theme}><CssBaseline />
    <Button onClick={() => setMenuOpen(true)}>Hilfe öffnen</Button>
    <InfoMenuDialog open={menuOpen} onClose={() => setMenuOpen(false)} onSelect={setPage} />
    {page && <InfoDialog open page={page} onClose={() => setPage(null)} />}
  </ThemeProvider>;
}
createRoot(document.getElementById("root")!).render(<Preview />);
