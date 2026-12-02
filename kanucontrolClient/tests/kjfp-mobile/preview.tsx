import React from "react";
import {createRoot} from "react-dom/client";
import {MemoryRouter, Routes, Route} from "react-router-dom";
import {ThemeProvider, CssBaseline} from "@mui/material";
import {QueryClient, QueryClientProvider} from "@tanstack/react-query";
import {AppContext} from "../../src/core/components/context/AppContext";
import type {VeranstaltungDetail} from "../../src/kjfp/types/veranstaltung/VeranstaltungDetail";
import {VeranstaltungTyp} from "../../src/kjfp/api/enums/VeranstaltungTyp";
import AppLayout from "../../src/core/components/layout/AppLayout";
import PersonenScreen from "../../src/core/components/person/PersonenScreen";
import TeilnehmerScreen from "../../src/kjfp/components/teilnehmer/TeilnehmerScreen";
import KontoPage from "../../src/kjfp/components/finanzen/konto/KontoPage";
import ReisekostenDetailPage from "../../src/kjfp/components/finanzen/reisekosten/ReisekostenDetailPage";
import theme from "../../src/core/theme/theme";
import keycloak from "../../src/core/auth/keycloak";
keycloak.updateToken=async()=>false;
const active: VeranstaltungDetail={id:7,name:"Sommerfreizeit am Bodensee 2027",typ:VeranstaltungTyp.JEM,kjfpAktiv:true,fahrtenAktiv:false,beginnDatum:"2027-07-01",beginnZeit:"10:00",endeDatum:"2027-07-05",endeZeit:"18:00",verein:{id:1,name:"Kanuverein",abk:"KV"},aktiv:true};
const context={schema:"Kanuverein Musterstadt",active,loading:false,reload:async()=>{}};
const screen=new URLSearchParams(location.search).get("screen")||"teilnehmer";
const paths: Record<string,string>={personen:"/personen",teilnehmer:"/teilnehmer",konto:"/veranstaltungen/7/finanzen/finanzgruppen",reisekosten:"/veranstaltungen/7/reisekosten/1"};
createRoot(document.getElementById("root")!).render(
 <ThemeProvider theme={theme}><CssBaseline/><QueryClientProvider client={new QueryClient({defaultOptions:{queries:{retry:false}}})}>
 <AppContext.Provider value={context}><MemoryRouter initialEntries={[paths[screen]]}><Routes><Route element={<AppLayout/>}>
 <Route path="/personen" element={<PersonenScreen/>}/>
 <Route path="/teilnehmer" element={<TeilnehmerScreen/>}/>
 <Route path="/veranstaltungen/7/finanzen/finanzgruppen" element={<KontoPage veranstaltungId={7}/>}/>
 <Route path="/veranstaltungen/7/reisekosten/:id" element={<ReisekostenDetailPage/>}/>
 </Route></Routes></MemoryRouter></AppContext.Provider></QueryClientProvider></ThemeProvider>
);
