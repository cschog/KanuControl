import { useState } from "react";
import { Stack, TextField, MenuItem } from "@mui/material";
export function PufferDauer({ label, stunden, disabled, onChange }: { label: string; stunden: number; disabled?: boolean; onChange: (n: number) => void }) {
 const [einheit,setEinheit]=useState(stunden>0 && stunden%24===0?24:1);
 return <Stack direction="row" spacing={1}>
  <TextField label={label} type="number" size="small" value={Number.isFinite(stunden)?stunden/einheit:''} disabled={disabled}
   onChange={e=>onChange(e.target.value===''?NaN:Number(e.target.value)*einheit)}
   error={!Number.isInteger(stunden)||stunden<0||stunden>8760}
   inputProps={{min:0,max:8760/einheit,step:1/einheit}} helperText="0 = keine Sperre" />
  <TextField select label="Einheit" size="small" value={einheit} disabled={disabled} onChange={e=>setEinheit(Number(e.target.value))} sx={{minWidth:110}}>
   <MenuItem value={1}>Stunden</MenuItem><MenuItem value={24}>Tage</MenuItem>
  </TextField>
 </Stack>;
}
