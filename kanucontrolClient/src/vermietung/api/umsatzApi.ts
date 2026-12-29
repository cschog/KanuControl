import apiClient from "@/core/api/client/apiClient";
export interface UmsatzPosition {
 mietbereichGewichte?: Record<string, number>;
 mietobjektId?: number | null;
 buchungId: number | null; buchungsnummer: string | null; zusatzId: number | null;
 mietobjekt: string; mietbereiche: string[]; quelle: string; buchungsstatus: string;
 datum: string; betrag: number; vereinnahmt: boolean; geschaetzt: boolean; terminGeschaetzt: boolean; grund: string;
}
export interface Umsatz {
 jahr: number; stand: string; status: "GRUEN" | "GELB" | "ROT"; grenzwarnung: boolean;
 vereinnahmt: number; erwartet: number; prognose: number; maximum: number; gelb: number; rot: number;
 spielraum: number; ausschoepfung: number; positionen: UmsatzPosition[];
 gruppen: { dimension: string; bezeichnung: string; vereinnahmt: number; erwartet: number }[]; hinweise: string[];
}
export interface UmsatzEinstellung { gelb: number; rot: number; maximum: number; warnmails: boolean; empfaenger: string; cc: string; version: number }
export interface UmsatzPlanung { anzahlung: string | null; miete: string | null; nebenkosten: string | null; verbrauchSchaetzung: number | null; hinweis: string | null }
export interface UmsatzZusatz { id?: number; bezeichnung: string; datum: string; betrag: number; vereinnahmt: boolean; geschaetzt: boolean; quelle: string; mietobjekt: string | null; mietbereich: string | null }
const base = "/vermietung/umsatz";
export const getUmsatz = async (jahr: number, signal?: AbortSignal) => (await apiClient.get<Umsatz>(`${base}/${jahr}`, { signal })).data;
export const getUmsatzEinstellung = async () => (await apiClient.get<UmsatzEinstellung>(`${base}/einstellungen`)).data;
export const saveUmsatzEinstellung = async (d: UmsatzEinstellung) => (await apiClient.put<UmsatzEinstellung>(`${base}/einstellungen`, d)).data;
export const getUmsatzPlanung = async (id: number, jahr: number) => (await apiClient.get<UmsatzPlanung>(`${base}/planung/${id}/${jahr}`)).data;
export const saveUmsatzPlanung = async (id: number, jahr: number, d: UmsatzPlanung) => (await apiClient.put<UmsatzPlanung>(`${base}/planung/${id}/${jahr}`, d)).data;
export const getUmsatzZusatz = async () => (await apiClient.get<UmsatzZusatz[]>(`${base}/sonstige`)).data;
export const saveUmsatzZusatz = async (d: UmsatzZusatz) => d.id ? (await apiClient.put<UmsatzZusatz>(`${base}/sonstige/${d.id}`, d)).data : (await apiClient.post<UmsatzZusatz>(`${base}/sonstige`, d)).data;
export const deleteUmsatzZusatz = async (id: number) => { await apiClient.delete(`${base}/sonstige/${id}`); };
