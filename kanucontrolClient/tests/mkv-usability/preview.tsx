import { GlobalFormFeedback } from "../../src/core/components/common/FormFeedback";
import PostalCodeImportButton from "../../src/core/components/admin/PostalCodeImportButton";
import Veranstaltungen from "../../src/kjfp/components/veranstaltung/VeranstaltungenScreen";
import { LocalizationProvider } from "@mui/x-date-pickers";
import { AdapterDayjs } from "@mui/x-date-pickers/AdapterDayjs";
import { ValidationMessages } from "../../src/core/validation/ValidationMessages";
import React from "react";
import { createRoot } from "react-dom/client";
import { MemoryRouter, Routes, Route } from "react-router-dom";
import { ThemeProvider, CssBaseline, TextField } from "@mui/material";
import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import { AppProvider } from "../../src/core/components/context/AppProvider";
import AppLayout from "../../src/core/components/layout/AppLayout";
import StartMenu from "../../src/kjfp/components/startmenu/StartMenu";
import Dokumente from "../../src/kjfp/components/dokumente/DokumenteScreen";
import Personen from "../../src/core/components/person/PersonenScreen";
import Beitragsstrukturen from "../../src/kjfp/components/verwaltung/beitraege/BeitragsstrukturPage";
import theme from "../../src/core/theme/theme";
import keycloak from "../../src/core/auth/keycloak";
keycloak.updateToken = async () => false;
keycloak.authenticated = true;
keycloak.tokenParsed = { realm_access: { roles: ["KJFP"] } };
function Preview() {
 return <ThemeProvider theme={theme}><CssBaseline/><GlobalFormFeedback/><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
 <AppProvider><MemoryRouter initialEntries={[({ dialogs: "/dialogs", events: "/veranstaltungen", permissions: "/permissions", financial: "/veranstaltungen/8/finanzen/planung" } as Record<string, string>)[new URLSearchParams(location.search).get("screen") ?? ""] ?? "/startmenue"]}><Routes><Route element={<AppLayout/>}>
 <Route path="/dialogs" element={<PostalCodeImportButton/>}/>
 <Route path="/permissions" element={<ValidationMessages messages={[{severity:"ERROR",message:"Fördersatz fehlt",field:null,editableInPdf:false,code:"FOERDERSATZ_MISSING",target:{type:"CONFIGURATION",contextId:7}},{severity:"WARNING",message:"Altmeldung ohne Ziel",field:null,editableInPdf:false}]}/>}/>
 <Route path="/veranstaltungen/:veranstaltungId/finanzen/planung" element={<TextField label="Planungsentwurf"/>}/>
 <Route path="/veranstaltungen" element={<LocalizationProvider dateAdapter={AdapterDayjs}><Veranstaltungen/></LocalizationProvider>}/>
 <Route path="/startmenue" element={<StartMenu/>}/><Route path="/dokumente" element={<Dokumente/>}/>
 <Route path="/personen" element={<Personen/>}/><Route path="/verwaltung" element={<Beitragsstrukturen/>}/>
 </Route></Routes></MemoryRouter></AppProvider></QueryClientProvider></ThemeProvider>;
}
createRoot(document.getElementById("root")!).render(<Preview/>);
