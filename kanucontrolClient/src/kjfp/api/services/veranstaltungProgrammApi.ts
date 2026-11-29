import apiClient from "@/core/api/client/apiClient";

export interface ProgrammInfo { dateiname: string; dateigroesse: number; seiten: number; version: string }
const url = (id: number) => `/veranstaltungen/${id}/programm`;
export async function getProgramm(id: number, signal?: AbortSignal): Promise<ProgrammInfo | null> {
  return (await apiClient.get<ProgrammInfo | null>(url(id), { signal })).data || null;
}
export async function getProgrammPdf(id: number, version: string, signal?: AbortSignal): Promise<Blob> {
  return (await apiClient.get<Blob>(`${url(id)}/pdf`, { responseType: "blob", params: { version }, signal })).data;
}
export async function uploadProgramm(id: number, file: File, version?: string): Promise<ProgrammInfo> {
  const data = new FormData(); data.append("file", file);
  if (version) data.append("version", version);
  return (await apiClient.put<ProgrammInfo>(url(id), data)).data;
}
export async function deleteProgramm(id: number, version: string) {
  await apiClient.delete(url(id), { params: { version } });
}
