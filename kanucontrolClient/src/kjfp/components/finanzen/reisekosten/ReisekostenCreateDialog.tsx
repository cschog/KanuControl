import { useRef } from "react";
import { FormFeedback } from "@/core/components/common/FormFeedback";
import { useFormFeedback } from "@/core/validation/useFormFeedback";
import { errorMessage, revealField } from "@/core/validation/formValidation";
import ReisekostenKontoSelect from "./ReisekostenKontoSelect";
// src/components/finanzen/reisekosten/ReisekostenCreateDialog.tsx

import { useState } from "react";
import { ReisekostenPersonAutocomplete } from "@/kjfp/components/finanzen/reisekosten/ReisekostenPersonAutocomplete";
import { PersonRef } from "@/core/api/types/person/PersonRef";

import {
  Button,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  Stack,
  TextField,
} from "@mui/material";

import { DatePicker } from "@mui/x-date-pickers";

import dayjs, { Dayjs } from "dayjs";

interface Props {
  open: boolean;

  veranstaltungId: number;

  onClose: () => void;

  onSave: (fahrerId: number, abrechnungsdatum: string, bemerkung: string, finanzGruppeId: number) => void | Promise<void>;
}

export default function ReisekostenCreateDialog({ open, veranstaltungId, onClose, onSave }: Props) {
  const feedback = useFormFeedback();
  const formRef = useRef<HTMLDivElement>(null);
  const [submitted, setSubmitted] = useState(false);
  const [kontoId, setKontoId] = useState<number | null>(null);
  const [fahrer, setFahrer] = useState<PersonRef | undefined>();

  const [abrechnungsdatum, setAbrechnungsdatum] = useState<Dayjs | null>(dayjs());

  const [bemerkung, setBemerkung] = useState("");

  const handleSave = async () => {
    setSubmitted(true);
    if (!fahrer || !abrechnungsdatum?.isValid() || kontoId === null) {
      feedback.fail("Bitte wählen Sie Fahrer und Konto und geben Sie ein gültiges Abrechnungsdatum ein.");
      requestAnimationFrame(() => revealField(formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"], .Mui-error') ?? null));
      return;
    }

    feedback.clear();
    feedback.setSaving(true);
    try {
      await onSave(fahrer!.id, abrechnungsdatum!.format("YYYY-MM-DD"), bemerkung, kontoId!);
    } catch (error) {
      feedback.fail(errorMessage(error));
    } finally { feedback.setSaving(false); }
  };

  return (
    <Dialog open={open} onClose={feedback.saving ? undefined : onClose} fullWidth maxWidth="sm">
      <DialogTitle>Neue Fahrkostenabrechnung</DialogTitle>

      <DialogContent ref={formRef}>
        <FormFeedback message={feedback.message} />
        <Stack spacing={2} sx={{ mt: 1 }}>
          <ReisekostenPersonAutocomplete
            veranstaltungId={veranstaltungId}
            label="Fahrer"
            required error={submitted && !fahrer}
            value={fahrer}
            onChange={setFahrer}
          />

          <ReisekostenKontoSelect veranstaltungId={veranstaltungId} value={kontoId} onChange={setKontoId} />

          <DatePicker
            label="Abrechnungsdatum"
            slotProps={{ textField: { required: true, error: submitted && !abrechnungsdatum?.isValid() } }}
            value={abrechnungsdatum}
            onChange={setAbrechnungsdatum}
          />

          <TextField
            label="Bemerkung"
            multiline
            minRows={3}
            value={bemerkung}
            onChange={(e) => setBemerkung(e.target.value)}
          />
        </Stack>
      </DialogContent>

      <DialogActions>
        <Button disabled={feedback.saving} onClick={onClose}>Abbrechen</Button>

        <Button variant="contained" disabled={feedback.saving} onClick={handleSave}>
          Anlegen
        </Button>
      </DialogActions>
    </Dialog>
  );
}
