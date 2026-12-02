import apiClient from "@/core/api/client/apiClient";
export interface AirbnbImportEntry {
  uid: string;
  referenz: string;
  anreise: string;
  abreise: string;
  buchungId: number | null;
  hinweis: string;
  gesehen: string;
  geprueft: boolean;
}
export interface AirbnbImport {
  aktiv: boolean;
  linkVorhanden: boolean;
  version: number;
  importAb: string;
  letzterAbruf: string | null;
  fehler: string | null;
  ereignisse: AirbnbImportEntry[];
}
const url = (id: number) => `/vermietung/objekte/${id}/airbnb-import`;
export async function getAirbnbImport(id: number): Promise<AirbnbImport> {
  return (await apiClient.get<AirbnbImport>(url(id))).data;
}
export async function saveAirbnbImport(id: number, aktiv: boolean, feedUrl: string, version: number): Promise<AirbnbImport> {
  return (await apiClient.put<AirbnbImport>(url(id), { aktiv, feedUrl, version })).data;
}
export async function syncAirbnbImport(id: number): Promise<AirbnbImport> {
  return (await apiClient.post<AirbnbImport>(`${url(id)}/sync`)).data;
}
export async function linkAirbnbImport(id: number, uid: string, buchungId: number): Promise<AirbnbImport> {
  return (await apiClient.post<AirbnbImport>(`${url(id)}/zuordnung`, { uid, buchungId })).data;
}
export interface AirbnbAufgabe {
  objektId: number;
  uid: string;
  buchungId: number | null;
  buchungsnummer: string | null;
  gast: string;
  anreise: string;
  abreise: string;
  gruende: string[];
  pruefsumme: string;
}
export async function getAirbnbAufgaben(): Promise<AirbnbAufgabe[]> {
  return (await apiClient.get<AirbnbAufgabe[]>("/vermietung/airbnb-aufgaben")).data;
}
export async function reviewAirbnbAufgabe(task: AirbnbAufgabe): Promise<AirbnbAufgabe[]> {
  return (await apiClient.post<AirbnbAufgabe[]>("/vermietung/airbnb-aufgaben/geprueft", {
    objektId: task.objektId, uid: task.uid, pruefsumme: task.pruefsumme,
  })).data;
}
export function airbnbAufgabeUrl(task: AirbnbAufgabe): string {
  return task.buchungId ? `/vermietung/buchung?buchungId=${task.buchungId}&jahr=${task.anreise.slice(0, 4)}&airbnbAufgabe=1`
    : "/vermietung/verwaltung?bereich=airbnb";
}
