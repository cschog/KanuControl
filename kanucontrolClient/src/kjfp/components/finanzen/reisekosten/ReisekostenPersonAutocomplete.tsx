import { formatPersonName } from "@/core/utils/personName";
import { EntityAutocomplete } from "@/core/components/common/reference/EntityAutocomplete";
import { PersonRef } from "@/core/api/types/person/PersonRef";

import { searchVerfuegbareReisekostenPersonen } from "@/kjfp/api/services/reisekostenApi";

interface Props {
  veranstaltungId: number;

  value?: PersonRef;

  disabled?: boolean;
  required?: boolean;
  error?: boolean;

  label?: string;

  onChange: (value?: PersonRef) => void;
}

export function ReisekostenPersonAutocomplete({
  veranstaltungId,
  value,
  disabled,
  required,
  error,
  label = "Person",
  onChange,
}: Props) {
  return (
    <EntityAutocomplete<PersonRef>
      label={label}
      value={value}
      disabled={disabled}
      required={required}
      dataStatus={error ? "ERROR" : undefined}
      fetch={(search) => searchVerfuegbareReisekostenPersonen(veranstaltungId, search)}
      getLabel={(p) => `${formatPersonName(p.name, p.vorname)}${p.hauptvereinAbk ? ` (${p.hauptvereinAbk})` : ""}`}
      onChange={onChange}
    />
  );
}
