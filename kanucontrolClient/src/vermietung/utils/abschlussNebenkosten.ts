import type { BuchungFinanzen } from "../types/Finanzen";
/** Aktuelle Verbrauchsvorschau plus gespeicherte Zusatzpositionen, abzüglich bereits angerechneter Beträge. */
export function offeneAbschlussNebenkosten(verbrauch: number, finanzen: BuchungFinanzen | null): number {
  const gesamt = verbrauch + (finanzen?.extraReinigungBetrag ?? 0) + (finanzen?.entschaedigungSoll ?? 0);
  const angerechnet = (finanzen?.bewegungen ?? []).filter(m => m.kategorie === 'VERBRAUCHSKOSTEN')
    .reduce((sum, m) => sum + (m.art === 'RUECKZAHLUNG' ? -m.betrag : m.betrag), 0);
  return Math.max(0, Math.round((gesamt - angerechnet + Number.EPSILON) * 100) / 100);
}
