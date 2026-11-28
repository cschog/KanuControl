import type { Finanzbewegung } from "../types/Finanzen";
export interface Zahlungsanzeige {
  ids: number[];
  datum: string;
  betrag: number;
  kautionsverrechnung: boolean;
  bewegungen: Finanzbewegung[];
}
/** Eine interne Umbuchung als eine Anzeigezeile; die zugrunde liegenden IDs bleiben erhalten. */
export function zahlungsanzeige(bewegungen: Finanzbewegung[]): Zahlungsanzeige[] {
  const verwendet = new Set<number>();
  const zeilen: Zahlungsanzeige[] = [];
  for (const m of bewegungen) {
    if (verwendet.has(m.id)) continue;
    const gegenkategorie = m.kategorie === 'KAUTION' ? 'VERBRAUCHSKOSTEN' : m.kategorie === 'VERBRAUCHSKOSTEN' ? 'KAUTION' : null;
    const gegenbuchung = m.art === 'VERRECHNUNG' && gegenkategorie
      ? bewegungen.find(g => !verwendet.has(g.id) && g.id !== m.id && g.art === 'VERRECHNUNG' && g.kategorie === gegenkategorie
        && g.datum === m.datum && Math.round(g.betrag * 100) === Math.round(m.betrag * 100)) : undefined;
    const gruppe = gegenbuchung ? [m, gegenbuchung] : [m];
    gruppe.forEach(g => verwendet.add(g.id));
    zeilen.push({ ids: gruppe.map(g => g.id), datum: m.datum, betrag: m.betrag, kautionsverrechnung: !!gegenbuchung, bewegungen: gruppe });
  }
  return zeilen;
}
/** Automatische Buchungstexte entfallen; individuell erfasste Hinweise bleiben sichtbar. */
export function verrechnungsnotiz(zeile: Zahlungsanzeige): string {
  const notizen = zeile.bewegungen.map(m => (m.bemerkung ?? '').trim())
    .map(t => t === 'Verrechnung beim Buchungsabschluss' || t === 'Verrechnung aus Kaution beim Buchungsabschluss' ? '' : t.replace(/^Verrechnung aus Kaution(?::\s*)?/, '').trim())
    .filter(Boolean);
  return [...new Set(notizen)].join(' · ');
}
