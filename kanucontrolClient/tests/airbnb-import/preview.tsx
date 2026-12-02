import React from "react";
import { createRoot } from "react-dom/client";
import { MemoryRouter, Routes, Route, useLocation } from "react-router-dom";
import { ThemeProvider, CssBaseline } from "@mui/material";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { LocalizationProvider } from "@mui/x-date-pickers/LocalizationProvider";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import VermietungStart from "../../src/vermietung/pages/VermietungStart";
import BuchungenView from "../../src/vermietung/pages/BuchungenView";
import AirbnbExportVerwaltung from "../../src/vermietung/components/verwaltung/AirbnbExportVerwaltung";
import { VermietungContext } from "../../src/vermietung/context/VermietungContext";
import { BackNavigationContext } from "../../src/core/context/BackNavigationContext";
import theme from "../../src/core/theme/theme";
import keycloak from "../../src/core/auth/keycloak";
keycloak.updateToken = async () => false;
keycloak.authenticated = true;
keycloak.tokenParsed = { realm_access: { roles: ["VERMIETUNG"] }, tenant: "club_test" };
const objekt = { id: 7, bezeichnung: "Bootshaus", sortierung: 1, anreisezeit: "16:00", abreisezeit: "14:00", aktiv: true, mietbar: true, direktbuchungAktiv: true, airbnbAktiv: true, airbnbInserat: true };
const back = { registerBackHandler: () => {}, handleBack: (fallback: () => void) => fallback(), detailViewOpen: false, setDetailViewOpen: () => {} };
const mode = new URLSearchParams(location.search).get("mode");
const path = mode === "settings" ? "/vermietung/verwaltung?bereich=airbnb" : mode === "overview" ? "/vermietung?uebersicht=1" : "/vermietung";
function Location() { const l = useLocation(); return <output data-testid="location">{l.pathname}{l.search}</output>; }
createRoot(document.getElementById("root")!).render(<ThemeProvider theme={theme}><CssBaseline /><LocalizationProvider dateAdapter={AdapterDayjs}>
  <QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false } } })}>
    <VermietungContext.Provider value={{ mietobjekt: objekt, loading: false, reload: async () => {} }}>
      <BackNavigationContext.Provider value={back}><MemoryRouter initialEntries={[path]}><Location /><Routes>
        <Route path="/vermietung" element={<VermietungStart />} />
        <Route path="/vermietung/buchung" element={<BuchungenView />} />
        <Route path="/vermietung/verwaltung" element={<AirbnbExportVerwaltung />} />
      </Routes></MemoryRouter></BackNavigationContext.Provider>
    </VermietungContext.Provider>
  </QueryClientProvider>
</LocalizationProvider></ThemeProvider>);
