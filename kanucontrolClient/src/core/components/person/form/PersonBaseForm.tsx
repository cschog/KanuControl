import { formatIban } from "@/core/utils/iban";
import React from "react";
import { TextField, MenuItem, Checkbox, FormControlLabel } from "@mui/material";
import FormFeld from "@/core/components/common/FormFeld";
import { FormFeldDate } from "@/core/components/common/FormFeldDate";
import { Sex } from "@/kjfp/api/enums/Sex";
import { COUNTRIES } from "@/kjfp/api/enums/CountryCode";
import PostalCodeAutocomplete from "@/core/components/common/PostalCodeAutocomplete";

import { PersonSave } from "@/core/api/types/person/Person";
import type { DataFieldStatus } from "@/kjfp/types/common/DataStatus";

interface Props {
  form: PersonSave;
  editMode: boolean;
  mode: "create" | "edit";
  onChange: <K extends keyof PersonSave>(key: K, value: PersonSave[K]) => void;

  fieldStatus?: Record<string, DataFieldStatus>;
}
export const PersonBaseForm: React.FC<Props> = ({
  form,
  editMode,
  mode,
  onChange,
  fieldStatus = {},
}) => {
  const showExtended = mode === "edit";

  const getStatus = (field: string) => {
    const status = fieldStatus[field];

    if (!status || status.status === "OK") {
      return {};
    }

    return {
      dataStatus: status.status,
      dataStatusMessage: status.message,
    };
  };

  return (
    <>
      {/* ================= CREATE + EDIT ================= */}

      <FormFeld
        name="vorname"
        label="Vorname"
        value={form.vorname}
        onChange={(v) => onChange("vorname", v)}
        disabled={!editMode}
      />

      <FormFeld
        name="name"
        label="Name"
        value={form.name}
        onChange={(v) => onChange("name", v)}
        disabled={!editMode}
      />

      <TextField
        select
        fullWidth
        size="small"
        label="Geschlecht"
        value={form.sex}
        onChange={(e) => onChange("sex", e.target.value as Sex)}
        disabled={!editMode}
      >
        <MenuItem value="M">Männlich</MenuItem>
        <MenuItem value="W">Weiblich</MenuItem>
        <MenuItem value="D">Divers</MenuItem>
      </TextField>

      <FormFeldDate
        name="geburtsdatum"
        label="Geburtsdatum"
        value={form.geburtsdatum ?? ""}
        onChange={(v) => onChange("geburtsdatum", v || undefined)}
        disabled={!editMode}
        {...getStatus("geburtsdatum")}
      />

      <FormFeld
        name="strasse"
        label="Straße"
        value={form.strasse}
        onChange={(v) => onChange("strasse", v || undefined)}
        disabled={!editMode}
        {...getStatus("strasse")}
      />

      <PostalCodeAutocomplete
        countryCode={form.countryCode ?? "DE"}
        postalCode={form.plz}
        disabled={!editMode}
        {...getStatus("plz")}
        onSelect={(item) => {
          onChange("plz", item.postalCode);
          onChange("ort", item.city);
        }}
      />

      <FormFeld
        name="ort"
        label="Ort"
        value={form.ort}
        onChange={(v) => onChange("ort", v || undefined)}
        disabled={!editMode}
        {...getStatus("ort")}
      />

      {/* ================= NUR EDIT ================= */}
      {showExtended && (
        <>
          <FormFeld
        name="email"
            label="E-Mail"
            value={form.email}
            onChange={(v) => onChange("email", v || undefined)}
            disabled={!editMode}
            {...getStatus("email")}
          />

          <FormFeldDate
        name="efz"
            label="eFZ"
            value={form.efz ?? ""}
            onChange={(v) => onChange("efz", v || undefined)}
            disabled={!editMode}
            {...getStatus("efz")}
          />

          <FormFeld
        name="telefon"
            label="Telefon"
            value={form.telefon}
            onChange={(v) => onChange("telefon", v || undefined)}
            disabled={!editMode}
            {...getStatus("telefon")}
          />

          <FormFeld
        name="telefonFestnetz"
            label="Telefon (Festnetz)"
            value={form.telefonFestnetz}
            onChange={(v) => onChange("telefonFestnetz", v || undefined)}
            disabled={!editMode}
          />

          <TextField
            select
            fullWidth
            size="small"
            label="Land"
            value={form.countryCode ?? ""}
            disabled={!editMode}
            onChange={(e) => {
              const value = (e.target.value || undefined) as PersonSave["countryCode"];
              onChange("countryCode", value);
            }}
          >
            {COUNTRIES.map((c) => (
              <MenuItem key={c.code} value={c.code}>
                {c.label}
              </MenuItem>
            ))}
          </TextField>

          <FormFeld
        name="bankName"
            label="Bank"
            value={form.bankName}
            onChange={(v) => onChange("bankName", v || undefined)}
            disabled={!editMode}
            {...getStatus("bankName")}
          />

          <FormFeld
        name="iban"
            label="IBAN"
            value={formatIban(form.iban)}
            onChange={(v) => onChange("iban", v || undefined)}
            disabled={!editMode}
            {...getStatus("iban")}
          />

          <FormFeld
        name="bic"
            label="BIC"
            value={form.bic}
            onChange={(v) => onChange("bic", v || undefined)}
            disabled={!editMode}
            {...getStatus("bic")}
          />

          <FormControlLabel
            label="Aktiv"
            control={
              <Checkbox
                checked={form.aktiv ?? true}
                onChange={(e) => onChange("aktiv", e.target.checked)}
                disabled={!editMode}
              />
            }
          />
        </>
      )}
    </>
  );
};
