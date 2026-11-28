import apiClient from "@/core/api/client/apiClient";
import type { Bankverbindung } from "../types/Bankverbindung";
export interface Bankverbindungen {
  version: number;
  bankverbindungPrimaer: Bankverbindung | null;
  bankverbindungAlternativ: Bankverbindung | null;
  primaerKonflikt: boolean;
  alternativKonflikt: boolean;
  altbestand: {mietobjektId:number;bezeichnung:string;bankverbindungPrimaer:Bankverbindung|null;bankverbindungAlternativ:Bankverbindung|null}[];
}
export async function getBankverbindungen():Promise<Bankverbindungen>{return (await apiClient.get<Bankverbindungen>("/vermietung/bankverbindungen")).data;}
export async function saveBankverbindungen(a:Pick<Bankverbindungen,"version"|"bankverbindungPrimaer"|"bankverbindungAlternativ"> & {konflikteBestaetigt:boolean}):Promise<Bankverbindungen>{
  return (await apiClient.put<Bankverbindungen>("/vermietung/bankverbindungen",a)).data;
}
