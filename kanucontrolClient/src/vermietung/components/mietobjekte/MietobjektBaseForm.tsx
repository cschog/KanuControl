import React from "react";
import { Box, Checkbox, FormControlLabel, MenuItem, TextField, Typography } from "@mui/material";

import FormFeld from "@/core/components/common/FormFeld";
import PostalCodeAutocomplete from "@/core/components/common/PostalCodeAutocomplete";

import { COUNTRIES } from "@/kjfp/api/enums/CountryCode";

import type { MietobjektSave } from "@/vermietung/types/MietobjektSave";

interface Props {
  form: MietobjektSave;
  editMode: boolean;

  onChange: <K extends keyof MietobjektSave>(key: K, value: MietobjektSave[K]) => void;
}

export const MietobjektBaseForm: React.FC<Props> = ({ form, editMode, onChange }) => {
  return (
    <>
      <Box sx={{gridColumn:"1 / -1"}}>
        <Typography variant="h6">Abrechnungseinstellungen</Typography>
        <Typography variant="body2">Verbrauchsarten (Preise und Zähler werden separat zugeordnet)</Typography>
        {(["GAS","STROM","WASSER"] as const).map(art => <FormControlLabel key={art} label={{GAS:"Gas",STROM:"Strom",WASSER:"Wasser"}[art]}
          control={<Checkbox disabled={!editMode} checked={(form.verbrauchsarten ?? "").split(",").includes(art)} onChange={(_,aktiv)=>{
            const arten=new Set((form.verbrauchsarten ?? "").split(",").filter(Boolean));
            if(aktiv)arten.add(art);else arten.delete(art);onChange("verbrauchsarten",[...arten].sort().join(","));
          }}/>} />)}
        <Typography variant="body2">Verbrauchsabrechnung: {form.verbrauchsarten ? "aktiv" : "inaktiv"}</Typography>
        {([["hausregelnErforderlich","Hausregeln erforderlich"],["kautionAktiv","Kaution verwenden"],["anzahlungAktiv","Anzahlung verwenden"],["wiederkehrendErlaubt","Wiederkehrende Jahresvermietung zulassen"]] as const).map(([key,label])=>
          <FormControlLabel key={key} label={label} control={<Checkbox disabled={!editMode} checked={form[key] ?? key!=="wiederkehrendErlaubt"} onChange={(_,v)=>onChange(key,v)}/>}/>)}
      </Box>
      <FormFeld
        label="Bezeichnung"
        value={form.bezeichnung}
        disabled={!editMode}
        onChange={(v) => onChange("bezeichnung", v)}
      />

      <TextField label="Kurzfristige Buchung: weniger als Tage" type="number" size="small" fullWidth
        value={form.kurzfristgrenzeTage ?? 42} disabled={!editMode}
        helperText="Schlägt bei der Beantwortung die Gesamtmiete im Voraus vor. 0 deaktiviert den Vorschlag."
        slotProps={{ htmlInput: { min: 0, max: 365, step: 1 } }}
        onChange={e => onChange("kurzfristgrenzeTage", Math.min(365, Math.max(0, Math.trunc(Number(e.target.value) || 0))))} />
      <FormFeld
        label="Beschreibung"
        value={form.beschreibung}
        disabled={!editMode}
        onChange={(v) => onChange("beschreibung", v)}
      />

      <TextField
        label="Standard-Anreisezeit"
        type="time"
        value={form.anreisezeit ?? ""}
        disabled={!editMode}
        fullWidth
        size="small"
        slotProps={{
          inputLabel: { shrink: true },
          htmlInput: { step: 300 },
        }}
        onChange={(e) => onChange("anreisezeit", e.target.value || null)}
      />

      <TextField
        label="Standard-Abreisezeit"
        type="time"
        value={form.abreisezeit ?? ""}
        disabled={!editMode}
        fullWidth
        size="small"
        slotProps={{
          inputLabel: { shrink: true },
          htmlInput: { step: 300 },
        }}
        onChange={(e) => onChange("abreisezeit", e.target.value || null)}
      />

      <FormFeld
        label="Straße"
        value={form.strasse}
        disabled={!editMode}
        onChange={(v) => onChange("strasse", v)}
      />

      <TextField
        select
        fullWidth
        size="small"
        label="Land"
        value={form.countryCode}
        disabled={!editMode}
        onChange={(e) => onChange("countryCode", e.target.value)}
      >
        {COUNTRIES.map((country) => (
          <MenuItem key={country.code} value={country.code}>
            {country.label}
          </MenuItem>
        ))}
      </TextField>

      <PostalCodeAutocomplete
        countryCode={form.countryCode}
        postalCode={form.plz}
        disabled={!editMode}
        onSelect={(item) => {
          onChange("plz", item.postalCode);
          onChange("ort", item.city);
        }}
      />

      <FormFeld
        label="Ort"
        value={form.ort}
        disabled={!editMode}
        onChange={(v) => onChange("ort", v)}
      />

      <TextField
        select
        fullWidth
        size="small"
        label="Mietbar"
        value={form.mietbar ? "ja" : "nein"}
        disabled={!editMode}
        onChange={(e) => onChange("mietbar", e.target.value === "ja")}
      >
        <MenuItem value="ja">Ja</MenuItem>
        <MenuItem value="nein">Nein</MenuItem>
      </TextField>

      <TextField
        select
        fullWidth
        size="small"
        label="Direktbuchung erlaubt"
        value={form.direktbuchungAktiv ? "ja" : "nein"}
        disabled={!editMode}
        onChange={(e) => onChange("direktbuchungAktiv", e.target.value === "ja")}
      >
        <MenuItem value="ja">Ja</MenuItem>
        <MenuItem value="nein">Nein</MenuItem>
      </TextField>

      <TextField
        select
        fullWidth
        size="small"
        label="Airbnb erlaubt"
        value={form.airbnbAktiv ? "ja" : "nein"}
        disabled={!editMode}
        onChange={(e) => onChange("airbnbAktiv", e.target.value === "ja")}
      >
        <MenuItem value="ja">Ja</MenuItem>
        <MenuItem value="nein">Nein</MenuItem>
      </TextField>
      <Typography variant="body2" sx={{gridColumn:"1 / -1"}}>
        Primäre und sekundäre Bankverbindung werden für alle Mietobjekte gemeinsam unter Verwaltung → Bankverbindungen gepflegt.
      </Typography>
    </>
  );
};
