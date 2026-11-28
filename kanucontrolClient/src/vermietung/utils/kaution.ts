import type { BuchungFinanzen } from "@/vermietung/types/Finanzen";

/** Stored agreements and actual postings remain relevant, including refunded deposits.
 * A configuration flag alone must not create empty deposit positions. */
export function hatKautionsdaten(daten: Pick<BuchungFinanzen, "kautionSoll" | "bewegungen">): boolean {
  return daten.kautionSoll !== 0 || daten.bewegungen.some(b => b.kategorie === "KAUTION" && b.betrag !== 0);
}
