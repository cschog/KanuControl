export interface FinanzPosition {
 buchungId: number | null; buchungsnummer: string | null; mietverhaeltnisId: number | null; mietobjektId: number | null;
 mietobjekt: string; mietbereiche: string[]; quelle: string; status: string; datum: string;
 umsatz: number; zahlungen: number; forderungen: number; bestaetigt: number; reservierungen: number;
 jahresmieten: number; prognose: number; geschaetzt: boolean; grund: string;
}
export interface FinanzDashboard {
  vorjahrFinanzen: { jahr: number; stand: string; positionen: FinanzPosition[]; hinweise: string[] };
  finanzen: { jahr: number; stand: string; positionen: FinanzPosition[]; hinweise: string[] };
  jahr: number; stand: string; umsatzgrenze: number; umsatz: number; vorjahresumsatz: number;
  verbleibend: number; geplantOffen: number; buchungsprognose: number;
  trendprognose: number | null; prognose: number; unbefristeteBuchungen: number;
  monate: { monat: number; umsatz: number; kumuliert: number; vorjahrKumuliert: number }[];
  buchungen: { id: number; nummer: string | null; mieter: string; mietobjekt: string; quelle: string; status: string; umsatz: number; geplantOffen: number }[];
  quellen: { quelle: string; umsatz: number }[];
}
