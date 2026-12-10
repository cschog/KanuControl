import { formatIban } from "@/core/utils/iban";
import React from "react";
import FormFeld from "@/core/components/common/FormFeld";
import { FormFeldDate } from "@/core/components/common/FormFeldDate";
import { FormControl, InputLabel, Select, MenuItem } from "@mui/material";
import Verein from "@/core/api/types/verein/VereinFormModel";
import { COUNTRIES, CountryCode } from "@/kjfp/api/enums/CountryCode";
import { PersonAutocomplete } from "@/core/components/person/PersonAutocomplete";
import PostalCodeAutocomplete from "@/core/components/common/PostalCodeAutocomplete";
import type { DataFieldStatus } from "@/kjfp/types/common/DataStatus";

interface Props {
  form: Verein;
  editMode: boolean;
  mode: "create" | "edit";
  onChange: <K extends keyof Verein>(key: K, value: Verein[K]) => void;
  fieldStatus?: Record<string, DataFieldStatus>;
  veranstalter?: boolean;
}

export const VereinBaseForm: React.FC<Props> = ({
  form,
  editMode,
  mode,
  onChange,
  fieldStatus,
  veranstalter = false,
}) => {
  const showExtended = veranstalter || mode === "edit";
  const getStatus = (field: string) => {
    const status = fieldStatus?.[field];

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
      {/* CREATE */}
      <FormFeld
        name="abk"
        label="Abkürzung"
        value={form.abk}
        onChange={(v) => onChange("abk", v)}
        disabled={!editMode}
      />

      <FormFeld
        name="name"
        label={veranstalter ? "Veranstaltername" : "Vereinsname"}
        value={form.name}
        onChange={(v) => onChange("name", v)}
        disabled={!editMode}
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
        value={form.ort ?? ""}
        onChange={(v) => onChange("ort", v)}
        disabled={!editMode}
        {...getStatus("ort")}
      />

      <FormControl fullWidth size="small">
        <InputLabel>Land</InputLabel>

        <Select
          value={form.countryCode ?? "DE"}
          label="Land"
          size="small"
          disabled={!editMode}
          onChange={(e) => onChange("countryCode", e.target.value as CountryCode)}
        >
          {COUNTRIES.map((c) => (
            <MenuItem key={c.code} value={c.code}>
              {c.label}
            </MenuItem>
          ))}
        </Select>
      </FormControl>

      {/* NUR EDIT */}
      {showExtended && (
        <>
          <FormFeld
        name="strasse"
            label="Straße"
            value={form.strasse ?? ""}
            onChange={(v) => onChange("strasse", v)}
            disabled={!editMode}
            {...getStatus("strasse")}
            dataStatusMessage={fieldStatus?.["strasse"]?.message}
          />

          <FormFeld
        name="telefon"
            label="Telefon"
            value={form.telefon ?? ""}
            onChange={(v) => onChange("telefon", v)}
            disabled={!editMode}
            type="tel"
            {...getStatus("telefon")}
          />
          {veranstalter && <FormFeld
            name="email"
            label="E-Mail"
            type="email"
            value={form.email ?? ""}
            onChange={(v) => onChange("email", v)}
            disabled={!editMode}
            maxLength={254}
            helperText="Für Buchungen dieses Veranstalters. Ohne E-Mail wird die Adresse des Mieters verwendet."
          />}

          <FormFeld
        name="bankName"
            label="Bank"
            value={form.bankName ?? ""}
            onChange={(v) => onChange("bankName", v)}
            disabled={!editMode}
            {...getStatus("bankName")}
            dataStatusMessage={fieldStatus?.["bankName"]?.message}
          />

          <FormFeld
        name="iban"
            label="IBAN"
            value={formatIban(form.iban)}
            onChange={(v) => onChange("iban", v)}
            disabled={!editMode}
            {...getStatus("iban")}
            dataStatusMessage={fieldStatus?.["iban"]?.message}
          />

          <FormFeld
        name="bic"
            label="BIC"
            value={form.bic ?? ""}
            onChange={(v) => onChange("bic", v)}
            disabled={!editMode}
            {...getStatus("bic")}
            dataStatusMessage={fieldStatus?.["bic"]?.message}
          />

          <PersonAutocomplete
            label="Kontoinhaber"
            vermietung={veranstalter}
            value={form.kontoinhaber}
            disabled={!editMode}
            {...getStatus("kontoinhaber")}
            onChange={(person) => onChange("kontoinhaber", person)}
          />

          {!veranstalter && <>
          <FormFeldDate
        name="schutzkonzept"
            label="Schutzkonzept"
            value={form.schutzkonzept ?? ""}
            onChange={(v) => onChange("schutzkonzept", v || undefined)}
            disabled={!editMode}
            {...getStatus("schutzkonzept")}
          />

          <FormFeldDate
        name="kikZertifiziertSeit"
            label="KiK zertifiziert seit"
            value={form.kikZertifiziertSeit ?? ""}
            onChange={(v) => onChange("kikZertifiziertSeit", v || undefined)}
            disabled={!editMode}
          />

          <FormFeldDate
        name="kikZertifiziertBis"
            label="KiK zertifiziert bis"
            value={form.kikZertifiziertBis ?? ""}
            onChange={(v) => onChange("kikZertifiziertBis", v || undefined)}
            disabled={!editMode}
          />
          </>}
        </>
      )}
    </>
  );
};
