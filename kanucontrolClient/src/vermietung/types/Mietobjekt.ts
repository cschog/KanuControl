
export interface Mietobjekt {
  verbrauchsarten?: string;
  hausregelnErforderlich?: boolean;
  kautionAktiv?: boolean;
  anzahlungAktiv?: boolean;
  wiederkehrendErlaubt?: boolean;

  id: number;

  kurzfristgrenzeTage?: number;
  bezeichnung: string;
  sortierung: number;
  beschreibung?: string;

  strasse?: string;
  plz?: string;
  ort?: string;
  countryCode?: string;

  anreisezeit: string | null;
  abreisezeit: string | null;

  aktiv: boolean;
  mietbar: boolean;

  direktbuchungAktiv: boolean;
  airbnbAktiv: boolean;
  airbnbInserat: boolean;
}
