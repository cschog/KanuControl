import { useEffect, useState } from "react";

import type { Mietobjekt } from "@/vermietung/types/Mietobjekt";
import type { MietobjektSave } from "@/vermietung/types/MietobjektSave";

const emptyForm: MietobjektSave = {
  verbrauchsarten: "",
  hausregelnErforderlich: true,
  kautionAktiv: true,
  anzahlungAktiv: true,
  wiederkehrendErlaubt: false,
  kurzfristgrenzeTage: 42,
  bezeichnung: "",
  beschreibung: "",
  strasse: "",
  plz: "",
  ort: "",
  countryCode: "DE",
  anreisezeit: null,
  abreisezeit: null,
  aktiv: true,
  mietbar: true,
  direktbuchungAktiv: true,
  airbnbAktiv: false,
  airbnbInserat: false,
};

export function useMietobjektForm(mietobjekt: Mietobjekt | null) {
  const [form, setForm] = useState<MietobjektSave | null>(null);

  useEffect(() => {
    if (!mietobjekt) {
      setForm({ ...emptyForm });
      return;
    }

    setForm({
      verbrauchsarten: mietobjekt.verbrauchsarten ?? "",
      hausregelnErforderlich: mietobjekt.hausregelnErforderlich ?? true,
      kautionAktiv: mietobjekt.kautionAktiv ?? true,
      anzahlungAktiv: mietobjekt.anzahlungAktiv ?? true,
      wiederkehrendErlaubt: mietobjekt.wiederkehrendErlaubt ?? false,
      kurzfristgrenzeTage: mietobjekt.kurzfristgrenzeTage ?? 42,
      bezeichnung: mietobjekt.bezeichnung ?? "",
      beschreibung: mietobjekt.beschreibung ?? "",
      strasse: mietobjekt.strasse ?? "",
      plz: mietobjekt.plz ?? "",
      ort: mietobjekt.ort ?? "",
      countryCode: mietobjekt.countryCode ?? "DE",
      anreisezeit: mietobjekt.anreisezeit ?? null,
      abreisezeit: mietobjekt.abreisezeit ?? null,
      aktiv: mietobjekt.aktiv,
      mietbar: mietobjekt.mietbar,
      direktbuchungAktiv: mietobjekt.direktbuchungAktiv ?? true,
      airbnbAktiv: mietobjekt.airbnbAktiv ?? false,
      airbnbInserat: mietobjekt.airbnbInserat ?? false,
    });
  }, [mietobjekt]);

  function update<K extends keyof MietobjektSave>(key: K, value: MietobjektSave[K]) {
    setForm((current) =>
      current
        ? {
            ...current,
            [key]: value,
          }
        : current,
    );
  }

  function buildSavePayload(): MietobjektSave | null {
    if (!form) {
      return null;
    }

    if (!form.bezeichnung.trim()) {
      return null;
    }

    return {
      ...form,
      bezeichnung: form.bezeichnung.trim(),
    };
  }

  return {
    form,
    update,
    buildSavePayload,
  };
}
