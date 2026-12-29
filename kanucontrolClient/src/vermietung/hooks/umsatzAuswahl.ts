import type { Umsatz } from "@/vermietung/api/umsatzApi";
/** Add money in cents; both views must show the exact same forecast. */
export const sumEuro = (values: number[]) => values.reduce((sum, n) => sum + Math.round(n * 100), 0) / 100;
export const objektSchluessel = (p: { mietobjekt: string; mietobjektId?: number | null }) => p.mietobjektId == null ? `name:${p.mietobjekt}` : String(p.mietobjektId);
export function objektOptionen(rows: { mietobjekt: string; mietobjektId?: number | null }[]) {
 const options = [...new Map(rows.map(p => [objektSchluessel(p), { id: objektSchluessel(p), name: p.mietobjekt }])).values()];
 return options.map(o => ({ ...o, name: options.filter(other => other.name === o.name).length > 1 ? `${o.name} (${o.id.startsWith("name:") ? "ohne eindeutige Zuordnung" : `#${o.id}`})` : o.name })).sort((a, b) => a.name.localeCompare(b.name, "de"));
}
export function umsatzAuswahl(data: Umsatz | null, objekt: string): Umsatz | null {
 if (!data || !objekt) return data;
 const positionen = data.positionen.filter(p => objektSchluessel(p) === objekt);
 const vereinnahmt = sumEuro(positionen.filter(p => p.vereinnahmt).map(p => p.betrag));
 const erwartet = sumEuro(positionen.filter(p => !p.vereinnahmt).map(p => p.betrag));
 const prognose = sumEuro([vereinnahmt, erwartet]);
 const gruppen: Umsatz["gruppen"] = [];
 for (const dimension of ["Mietobjekt", "Mietbereich", "Buchungsquelle", "Buchungsstatus", "Monat"]) {
  const sums = new Map<string, { vereinnahmt: number; erwartet: number }>();
  for (const row of positionen) {
   const labels = dimension === "Mietbereich" ? row.mietbereiche : [dimension === "Mietobjekt" ? row.mietobjekt : dimension === "Buchungsquelle" ? row.quelle : dimension === "Buchungsstatus" ? row.buchungsstatus : row.datum.slice(5, 7)];
   const weights = labels.map(label => dimension === "Mietbereich" ? row.mietbereichGewichte?.[label] ?? 1 : 1);
   let totalWeight = weights.reduce((sum, weight) => sum + weight, 0);
   if (totalWeight === 0) { weights.fill(1); totalWeight = labels.length; }
   let rest = Math.round(row.betrag * 100);
   labels.forEach((label, i) => { const cents = i === labels.length - 1 ? rest : Math.sign(row.betrag) * Math.round(Math.abs(row.betrag * 100) * weights[i] / totalWeight); rest -= cents; const sum = sums.get(label) ?? { vereinnahmt: 0, erwartet: 0 }; sum[row.vereinnahmt ? "vereinnahmt" : "erwartet"] += cents; sums.set(label, sum); });
  }
  sums.forEach((v, bezeichnung) => gruppen.push({ dimension, bezeichnung, vereinnahmt: v.vereinnahmt / 100, erwartet: v.erwartet / 100 }));
 }
 return { ...data, gruppen, positionen, vereinnahmt, erwartet, prognose,
  status: prognose >= data.rot ? "ROT" : prognose >= data.gelb ? "GELB" : "GRUEN",
  grenzwarnung: prognose >= data.maximum, spielraum: sumEuro([data.maximum, -prognose]), ausschoepfung: prognose / data.maximum * 100 };
}
