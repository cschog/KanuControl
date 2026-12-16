import Fahrten from "../../src/kjfp/components/fahrten/FahrtenPage";
import Veranstaltungen from "../../src/kjfp/components/veranstaltung/VeranstaltungenScreen";
import { LocalizationProvider } from "@mui/x-date-pickers";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import Mietobjekte from "../../src/vermietung/pages/MietobjektePage";
import { MietbereicheView } from "../../src/vermietung/components/mietobjekte/mietbereiche/MietbereicheView";
import { MietbereichEigenschaften } from "../../src/vermietung/components/mietobjekte/mietbereiche/mietbereichEigenschaft/MietbereichEigenschaften";
import { PersonMembershipsCard } from "../../src/core/components/person/PersonMembershipsCard";
import type { PersonDetail } from "../../src/core/api/types/person/Person";
import React from "react";
import { createRoot } from "react-dom/client";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import { ThemeProvider, CssBaseline } from "@mui/material";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AppProvider } from "../../src/core/components/context/AppProvider";
import AppLayout from "../../src/core/components/layout/AppLayout";
import Teilnehmer from "../../src/kjfp/components/teilnehmer/TeilnehmerScreen";
import theme from "../../src/core/theme/theme";
import keycloak from "../../src/core/auth/keycloak";
keycloak.updateToken = async () => false;
keycloak.authenticated = true;
keycloak.tokenParsed = { realm_access: { roles: ["KJFP"] } };
createRoot(document.getElementById("root")!).render(
 <ThemeProvider theme={theme}><CssBaseline/><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
 <AppProvider><MemoryRouter initialEntries={[new URLSearchParams(location.search).get("route") ?? "/teilnehmer"]}><Routes><Route element={<AppLayout/>}>
 <Route path="/crew" element={<Fahrten/>}/>
 <Route path="/events" element={<LocalizationProvider dateAdapter={AdapterDayjs}><Veranstaltungen/></LocalizationProvider>}/>
 <Route path="/objects" element={<Mietobjekte/>}/>
 <Route path="/areas" element={<MietbereicheView mietobjektId={1} mietobjektBezeichnung="Testobjekt"/>}/>
 <Route path="/properties" element={<MietbereichEigenschaften mietobjektId={1} mietbereichId={2}/>}/>
 <Route path="/membership" element={<PersonMembershipsCard person={{mitgliedschaften:[{id:3,verein:{id:1,name:"Testverein"},hauptVerein:false}]} as PersonDetail} editMode onSetHauptverein={()=>{}} onChangeFunktion={()=>{}} onDeleteMitglied={()=>{document.body.dataset.membershipDeleted="true";}}/>}/>
 <Route path="/teilnehmer" element={<Teilnehmer/>}/>
 </Route></Routes></MemoryRouter></AppProvider></QueryClientProvider></ThemeProvider>
);
