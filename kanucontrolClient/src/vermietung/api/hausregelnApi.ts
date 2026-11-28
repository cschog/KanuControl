import apiClient from "@/core/api/client/apiClient";
export interface Hausregeln { version: number; hausregelnUrl: string | null; konflikt: boolean; altbestand: { mietobjektId: number; url: string }[] }
export async function getHausregeln(): Promise<Hausregeln> { return (await apiClient.get<Hausregeln>("/vermietung/hausregeln")).data; }
export async function saveHausregeln(a: Pick<Hausregeln, "version" | "hausregelnUrl">): Promise<Hausregeln> { return (await apiClient.put<Hausregeln>("/vermietung/hausregeln", a)).data; }
