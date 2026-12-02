import { useEffect, useRef, useState } from "react";
import { Alert, Autocomplete, Box, Button, CircularProgress, Dialog, DialogActions, DialogContent, DialogTitle, Stack, TextField, Typography } from "@mui/material";
import type { PersonRef } from "@/core/api/types/person/PersonRef";
import { searchVermietungPersonen, schnellanlageMieter } from "@/vermietung/api/mieterApi";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { formatPersonName } from "@/core/utils/personName";

interface Props { value?: PersonRef; disabled?: boolean; airbnb: boolean; onChange: (value?: PersonRef) => void; }
const label = (p: PersonRef) => formatPersonName(p.name,p.vorname);
function nameParts(value: string) {
  if (value.includes(",")) { const [name,...rest]=value.split(",");return {vorname:rest.join(",").trim(),name:name.trim()}; }
  const parts=value.trim().split(/\s+/);return {vorname:parts.length>1?parts.slice(0,-1).join(" "):"",name:parts.at(-1)??""};
}
export default function MieterBuchungsauswahl({value,disabled,airbnb,onChange}:Props) {
  const [input,setInput]=useState(value?label(value):"");
  const [options,setOptions]=useState<PersonRef[]>([]);
  const [loading,setLoading]=useState(false);
  const [error,setError]=useState<string|null>(null);
  const [message,setMessage]=useState<string|null>(null);
  const [open,setOpen]=useState(false);
  const [popup,setPopup]=useState(false);
  const [busy,setBusy]=useState(false);
  const [name,setName]=useState({vorname:"",name:""});
  const typing=useRef(false);
  useEffect(()=>{
    if(value){typing.current=false;setInput(label(value));}
    else if(!typing.current)setInput("");
  },[value?.id,value?.name,value?.vorname]);
  useEffect(()=>{
    let active=true;
    if(disabled){setLoading(false);return;}
    setLoading(true);
    const timer=setTimeout(()=>{
      searchVermietungPersonen(input).then(items=>{if(active){setOptions(items);setError(null);}})
        .catch(()=>{if(active){setOptions([]);setError("Mietersuche fehlgeschlagen. Bitte erneut versuchen.");}})
        .finally(()=>{if(active)setLoading(false);});
    },300);
    return ()=>{active=false;clearTimeout(timer);};
  },[input,disabled]);
  function begin(){setName(nameParts(input));setPopup(false);setOpen(true);setError(null);}
  const choices = !loading&&!error&&input.trim() ? [...options,{id:-1,vorname:"",name:input}] : options;
  async function save(){
    if(busy||disabled||!name.vorname.trim()||!name.name.trim())return;
    setBusy(true);setError(null);
    try{
      const result=await schnellanlageMieter({...name,airbnb});
      const person={id:result.personId,vorname:result.vorname,name:result.name};
      onChange(person);setInput(label(person));setOpen(false);
      setMessage(result.angelegt?"Mieter angelegt und ausgewählt. Weitere Angaben kannst du unter Mieter ergänzen. Bitte die Buchung noch speichern.":"Vorhandener Mieter ausgewählt. Bitte die Buchung noch speichern.");
    }catch(e:unknown){setError(getApiErrorMessage(e,"Mieter konnte nicht angelegt werden."));}
    finally{setBusy(false);}
  }
  return <Stack spacing={1}>
    <Autocomplete options={choices} value={value??null} inputValue={input} disabled={disabled||busy} clearOnBlur={false}
      open={popup&&!disabled&&!open} onOpen={()=>setPopup(true)} onClose={()=>setPopup(false)}
      loading={loading} getOptionLabel={p=>p.id===-1?input:label(p)} filterOptions={items=>items}
      renderOption={(props,p)=>{const {key,...rest}=props;return <li key={key} {...rest}>{p.id===-1?`„${input}“ als Mieter anlegen oder zuordnen`:label(p)}</li>;}}
      isOptionEqualToValue={(a,b)=>a.id===b.id}
      onInputChange={(_,text,reason)=>{if(reason!=="reset"){
        typing.current=reason==="input";setInput(text);setMessage(null);
        if(reason==="input"&&value)onChange(undefined);
      }}}
      onChange={(_,person)=>{
        if(person?.id===-1){begin();return;}
        typing.current=false;onChange(person??undefined);setInput(person?label(person):"");setMessage(null);
      }}
      noOptionsText={loading?"Mieter werden gesucht …":"Kein passender Mieter gefunden. Du kannst einen Mieter mit Namen anlegen."}
      renderInput={params=><TextField {...params} size="small" label="Mieter" helperText="Vorhandenen Mieter suchen und auswählen oder mit Namen anlegen."
        slotProps={{input:{...params.InputProps,endAdornment:<>{loading&&<CircularProgress size={18}/>} {params.InputProps.endAdornment}</>}}}/>}/>
    {!disabled&&!popup&&<Box><Button disabled={busy||loading||!!error||!input.trim()} onClick={begin}>Mieter mit diesem Namen anlegen oder zuordnen</Button></Box>}
    {message&&<Alert severity="success">{message}</Alert>}
    {error&&!open&&<Alert severity="error">{error}</Alert>}
    <Dialog open={open} onClose={()=>{if(!busy)setOpen(false);}} fullWidth maxWidth="sm">
      <DialogTitle>Mieter anlegen oder zuordnen</DialogTitle>
      <DialogContent><Stack spacing={2} sx={{pt:1}}>
        <Typography>KC prüft Vor- und Nachnamen erneut. Ein vorhandener Mieter wird übernommen; andernfalls wird er mit diesen Angaben angelegt.</Typography>
        <TextField autoFocus label="Vorname" value={name.vorname} disabled={busy} onChange={e=>setName(v=>({...v,vorname:e.target.value}))} slotProps={{htmlInput:{maxLength:100}}}/>
        <TextField label="Nachname" value={name.name} disabled={busy} onChange={e=>setName(v=>({...v,name:e.target.value}))} slotProps={{htmlInput:{maxLength:100}}}/>
        <Typography variant="body2">Bei mehrteiligen Namen die Aufteilung bitte prüfen. Adresse und Kontaktdaten kannst du später unter Mieter ergänzen.</Typography>
        {error&&<Alert severity="error">{error}</Alert>}
      </Stack></DialogContent>
      <DialogActions><Button disabled={busy} onClick={()=>setOpen(false)}>Abbrechen</Button><Button variant="contained" disabled={busy||!name.vorname.trim()||!name.name.trim()} onClick={()=>void save()}>Prüfen und übernehmen</Button></DialogActions>
    </Dialog>
  </Stack>;
}
