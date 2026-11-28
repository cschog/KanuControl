import apiClient from "@/core/api/client/apiClient";
import type { BuchungSave } from "../types/BuchungSave";
import type { Sperrzeit } from "./sperrzeitApi";
export interface PufferBuchung { id: number; nummer: string; anreise: string; abreise: string; vorStunden: number; nachStunden: number }
export interface PufferAnsicht { version: number; vorStunden: number; nachStunden: number; automatisch: boolean; buchungen: PufferBuchung[] }
export interface PufferAuftrag { version: number; vorStunden: number; nachStunden: number; automatisch: boolean; auswahl: 'KEINE' | 'ALLE' | 'AUSWAHL'; buchungIds: number[]; pruefsumme?: string }
export interface PufferVorschau { buchungen: PufferBuchung[]; konflikte: string[]; pruefsumme: string }
export interface PufferPruefung { konflikte: string[]; pruefsumme: string }
const url = (id: number) => `/vermietung/objekte/${id}/buchungspuffer`;
export async function getBuchungspuffer(id: number) { return (await apiClient.get<PufferAnsicht>(url(id))).data; }
export async function getPufferKalender(id: number) { return (await apiClient.get<Sperrzeit[]>(`${url(id)}/kalender`)).data; }
export async function pruefePufferAuftrag(id: number, a: PufferAuftrag) { return (await apiClient.post<PufferVorschau>(`${url(id)}/vorschau`,a)).data; }
export async function savePufferAuftrag(id: number, a: PufferAuftrag) { return (await apiClient.put<PufferAnsicht>(url(id),a)).data; }
export async function pruefeBuchungspuffer(id: number, buchungId: number | undefined, a: BuchungSave) {
 return (await apiClient.post<PufferPruefung>(`${url(id)}/buchung-pruefen`,a,{params:{buchungId}})).data;
}
