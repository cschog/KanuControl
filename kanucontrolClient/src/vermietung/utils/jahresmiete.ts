import type { Buchung } from "@/vermietung/types/Buchung";
export function istJahresmiete(b: Buchung): boolean {
  return b.buchungsquelle === "DIREKT" && b.zahlungsvariante !== "OHNE_ABRECHNUNG" && (b.unbefristet || b.mietjahr != null) && b.positionen.length > 0 && b.positionen.every(p => p.berechnungsart === "GANZJAEHRIG");
}
export function buchungsjahr(b: Buchung): number {
  if (b.mietjahr != null) return b.mietjahr;
  if (b.unbefristet && istJahresmiete(b)) return Number(new Intl.DateTimeFormat("de-DE", { year: "numeric", timeZone: "Europe/Berlin" }).format(new Date()));
  return Number(b.anreise.slice(0, 4));
}
