import React,{useState} from "react";
import {createRoot} from "react-dom/client";
import {Box,CssBaseline,ThemeProvider,Button} from "@mui/material";
import theme from "../../src/core/theme/theme";
import keycloak from "../../src/core/auth/keycloak";
import MieterBuchungsauswahl from "../../src/vermietung/components/mieter/MieterBuchungsauswahl";
import type {PersonRef} from "../../src/core/api/types/person/PersonRef";
keycloak.updateToken=async()=>false;
function Preview(){
 const [value,setValue]=useState<PersonRef|undefined>({id:99,vorname:"Airbnb",name:"Gast TEST"});
 const [disabled,setDisabled]=useState(false);
 return <Box sx={{p:3,maxWidth:760}}><MieterBuchungsauswahl value={value} onChange={setValue} disabled={disabled} airbnb/>
 <output data-testid="selected">{value?.id??"keiner"}</output><Button onClick={()=>setDisabled(v=>!v)}>Bearbeitung umschalten</Button></Box>;
}
createRoot(document.getElementById("root")!).render(<ThemeProvider theme={theme}><CssBaseline/><Preview/></ThemeProvider>);
