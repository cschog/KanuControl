/** Zeitanteile auf der lokalen 00–24-Uhr-Achse; das Intervallende ist exklusiv. */
export function tagesanteil(von: string, bis: string, datum: string): { von: number; bis: number } | null {
  if (von.slice(0, 10) > datum || bis.slice(0, 10) < datum) return null;
  const minuten = (s: string) => Number(s.slice(11, 13)) * 60 + Number(s.slice(14, 16)) + Number(s.slice(17, 19) || 0) / 60;
  const start = von.slice(0, 10) < datum ? 0 : minuten(von);
  const ende = bis.slice(0, 10) > datum ? 1440 : minuten(bis);
  return Number.isFinite(start) && Number.isFinite(ende) && ende > start ? { von: start, bis: ende } : null;
}
export interface KalenderSperre { id: number; objektId: number; von: string; bis: string; grund: string }
export interface Sperrgruppe { objektId: number; von: number; bis: number; quellen: KalenderSperre[] }
/** Nur überlappende/angrenzende Sperren desselben Mietobjekts vereinigen; freie Lücken bleiben sichtbar. */
export function sperrenAmTag(sperren: KalenderSperre[], datum: string): Sperrgruppe[] {
  const teile = sperren.flatMap(s => { const zeit = tagesanteil(s.von, s.bis, datum); return zeit ? [{ ...zeit, objektId: s.objektId, quelle: s }] : []; })
    .sort((a, b) => a.objektId - b.objektId || a.von - b.von || a.bis - b.bis);
  const gruppen: Sperrgruppe[] = [];
  for (const teil of teile) {
    const letzte = gruppen[gruppen.length - 1];
    if (letzte && letzte.objektId === teil.objektId && teil.von <= letzte.bis) {
      letzte.bis = Math.max(letzte.bis, teil.bis);
      if (!letzte.quellen.some(q => q.id === teil.quelle.id)) letzte.quellen.push(teil.quelle);
    } else gruppen.push({ objektId: teil.objektId, von: teil.von, bis: teil.bis, quellen: [teil.quelle] });
  }
  return gruppen.sort((a, b) => a.von - b.von || a.objektId - b.objektId);
}
export const minutenLabel = (n: number) => `${String(Math.floor(n / 60)).padStart(2, '0')}:${String(Math.floor(n % 60)).padStart(2, '0')}`;
