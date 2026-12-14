export type Finanzkategorie = "ANZAHLUNG" | "KAUTION" | "MIETE" | "VERBRAUCHSKOSTEN";
export type Finanzbewegungsart = "EINGANG" | "RUECKZAHLUNG" | "VERRECHNUNG";
export interface Finanzbewegung {
  id: number;
  kategorie: Finanzkategorie;
  art: Finanzbewegungsart;
  betrag: number;
  datum: string;
  bemerkung?: string | null;
}
export interface BuchungFinanzen {
 entschaedigungen: import('./EntschaedigungPosition').EntschaedigungPosition[];
 extraReinigungBetrag?: number | null;
 entschaedigungSoll: number;
 nebenkostenSoll: number;
 abrechnungGesamt: number;
  saldo: number;
  zahlungssaldo?: number;
  zahlungsstatus?: string;
  kautionGeleistet?: number;
  kautionEinbehalt?: number;
  kautionsabrechnung?: Kautionsabrechnung | null;
  stornoEinbehalt?: number;
  buchungId: number;
  buchungsnummer: string;
  mieter: string;
  mietobjekt: string;
  mietobjektId?: number | null;
  buchungsquelle: "DIREKT" | "AIRBNB";
  buchungsstatus: string;
  anreise: string | null;
  abreise: string | null;
  unbefristet: boolean;
  anzahlungSoll: number;
  kautionSoll: number;
  mietkosten: { bezeichnung: string; anzahl: number; einzelpreis: number; gesamtbetrag: number; abrechnungseinheiten?: number; berechnungsart?: string }[];
  mietrabatt: number;
  mieteSoll: number;
  verbrauchSoll: number;
  verbrauchVorschauVollstaendig: boolean;
  bewegungen: Finanzbewegung[];
  abrechnungsjahr?: number | null;
  offeneJahressalden?: { jahr: number; saldo: number }[];
  zahlungshistorie?: Finanzbewegung[] | null;
}

export type KautionBehandlung = "VERRECHNEN" | "VOLLSTAENDIG_ZURUECKZAHLEN" | "VOLLSTAENDIG_EINBEHALTEN" | "TEILWEISE_EINBEHALTEN";
export interface Kautionsabrechnung {
 behandlung: KautionBehandlung | null;
 einbehaltBetrag: number;
 grund: string | null;
 revision: number;
}
