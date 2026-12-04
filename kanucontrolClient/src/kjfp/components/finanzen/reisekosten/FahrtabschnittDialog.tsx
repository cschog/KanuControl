import { useRef } from "react";
import ReisekostenKontoSelect from "./ReisekostenKontoSelect";
import { FormFeedback } from "@/core/components/common/FormFeedback";
import { useFormFeedback } from "@/core/validation/useFormFeedback";
import { errorMessage, revealField } from "@/core/validation/formValidation";
import { formatPersonName } from "@/core/utils/personName";
// src/components/finanzen/reisekosten/FahrtabschnittDialog.tsx

import { useEffect, useState } from "react";

import {
  Button,
  Checkbox,
  Dialog,
  DialogActions,
  DialogContent,
  DialogTitle,
  FormControlLabel,
  Paper,
  Stack,
  TextField,
} from "@mui/material";

import { PersonRef } from "@/core/api/types/person/PersonRef";

import { FahrtabschnittRequest } from "@/kjfp/types/Reisekostenabrechnung";

interface Props {
  open: boolean;
  veranstaltungId: number;
  mitfahrerPool: PersonRef[];
  initialData?: FahrtabschnittRequest | null;
  onClose: () => void;
  kontoId?: number | null;
  onKontoChange?: (id: number) => void;
  onSave: (dto: FahrtabschnittRequest) => void | Promise<void>;
}

export default function FahrtabschnittDialog({
  open,
  veranstaltungId,
  kontoId,
  onKontoChange,
  mitfahrerPool,
  initialData,
  onClose,
  onSave,
}: Props) {
  const feedback = useFormFeedback();
  const clearFeedback = feedback.clear;
  const formRef = useRef<HTMLDivElement>(null);
  const [submitted, setSubmitted] = useState(false);
  const [beschreibung, setBeschreibung] = useState("");

  const [vonOrt, setVonOrt] = useState("");
  const [nachOrt, setNachOrt] = useState("");
  const [kilometer, setKilometer] = useState<number | "">("");
  const [anhaenger, setAnhaenger] = useState(false);

  const [mitfahrerIds, setMitfahrerIds] = useState<number[]>([]);

  useEffect(() => {
    clearFeedback();
    setSubmitted(false);
    if (!initialData) {
      setBeschreibung("");
      setVonOrt("");
      setNachOrt("");
      setKilometer("");
      setAnhaenger(false);

      setMitfahrerIds([]);

      return;
    }

    setBeschreibung(initialData.beschreibung ?? "");
    setVonOrt(initialData.vonOrt ?? "");
    setNachOrt(initialData.nachOrt ?? "");
    setKilometer(initialData.kilometer ?? "");
    setAnhaenger(initialData.anhaenger);

    setMitfahrerIds(initialData.mitfahrerIds ?? []);
  }, [initialData, open, clearFeedback]);

  const handleSave = async () => {
    setSubmitted(true);
    if ((onKontoChange && kontoId == null) || !vonOrt.trim() || !nachOrt.trim() || kilometer === "" || !Number.isFinite(Number(kilometer)) || Number(kilometer) <= 0 || !Number.isInteger(Number(kilometer))) {
      feedback.fail("Bitte wählen Sie ein Konto und ergänzen Sie Start, Ziel und eine positive Kilometerzahl.", formRef.current);
      requestAnimationFrame(() => revealField(formRef.current?.querySelector<HTMLElement>('[aria-invalid="true"], .Mui-error') ?? null));
      return;
    }
    feedback.clear();
    feedback.setSaving(true);
    try {
    await onSave({
      id: initialData?.id ?? -Date.now(),
      reihenfolge: initialData?.reihenfolge ?? 1,
      beschreibung,
      vonPlz: "",
      vonOrt,
      vonCountryCode: null,
      nachPlz: "",
      nachOrt,
      nachCountryCode: null,
      kilometer: Number(kilometer),
      anhaenger,
      mitfahrerIds,
    });

    onClose();
    } catch (error) {
      feedback.fail(errorMessage(error));
    } finally {
      feedback.setSaving(false);
    }
  };

  return (
    <Dialog open={open} onClose={feedback.saving ? undefined : onClose} fullWidth maxWidth="md">
      <DialogTitle>Fahrtabschnitt</DialogTitle>

      <DialogContent ref={formRef}>
        <FormFeedback message={feedback.message} />
        {onKontoChange && <ReisekostenKontoSelect veranstaltungId={veranstaltungId} value={kontoId ?? null} onChange={onKontoChange} />}
        <Stack spacing={2} sx={{ mt: 1 }}>
          <TextField
            label="Beschreibung"
            multiline
            minRows={2}
            value={beschreibung}
            onChange={(e) => setBeschreibung(e.target.value)}
          />

          <TextField required error={submitted && !vonOrt.trim()} label="Von Ort" value={vonOrt} onChange={(e) => setVonOrt(e.target.value)} />

          <TextField
            required error={submitted && !nachOrt.trim()}
            label="Nach Ort"
            value={nachOrt}
            onChange={(e) => setNachOrt(e.target.value)}
          />

          <TextField
            required error={submitted && (kilometer === "" || !Number.isFinite(Number(kilometer)) || Number(kilometer) <= 0 || !Number.isInteger(Number(kilometer)))}
            inputProps={{ min: 1, step: 1 }}
            label="Kilometer"
            type="number"
            value={kilometer}
            onChange={(e) => setKilometer(e.target.value === "" ? "" : Number(e.target.value))}
          />

          <FormControlLabel
            control={
              <Checkbox checked={anhaenger} onChange={(e) => setAnhaenger(e.target.checked)} />
            }
            label="Anhänger mitgeführt"
          />

          <Paper sx={{ p: 2 }}>
            <Stack spacing={1}>
              {mitfahrerPool.map((person) => (
                <FormControlLabel
                  key={person.id}
                  control={
                    <Checkbox
                      checked={mitfahrerIds.includes(person.id)}
                      onChange={(e) => {
                        if (e.target.checked) {
                          setMitfahrerIds((current) => [...current, person.id]);
                        } else {
                          setMitfahrerIds((current) => current.filter((id) => id !== person.id));
                        }
                      }}
                    />
                  }
                  label={`${formatPersonName(person.name, person.vorname, "first")}`}
                />
              ))}
            </Stack>
          </Paper>
        </Stack>
      </DialogContent>

      <DialogActions>
        <Button disabled={feedback.saving} onClick={onClose}>Abbrechen</Button>

        <Button
          variant="contained"
          onClick={handleSave}
          disabled={feedback.saving}
        >
          Speichern
        </Button>
      </DialogActions>
    </Dialog>
  );
}
