import apiClient from "@/core/api/client/apiClient";

export type ImportAction = "USE" | "UPDATE" | "COMPLETE" | "CREATE" | "SKIP";
export type Role = "M" | "L" | null;
export type PersonValues = Record<string, string | boolean | null>;
export interface ImportInput {
  person: PersonValues;
  vereine?: { name: string; abk: string; funktion?: string; hauptVerein?: boolean }[];
  geburtsdatumGeschaetzt?: boolean;
  mitgliedsnummer?: string;
}
export interface PersonDocument { format: string; version: number; personen: ImportInput[] }
export interface ImportDecision { index: number; action: ImportAction | null; personId: number | null; fields: string[] | null; confirmDuplicate: boolean; assignEvent: boolean; role: Role }
export interface ImportRequest { document: PersonDocument; decisions: ImportDecision[]; strategy: ImportAction; memberships: boolean; vereinId: number | null; eventId: number | null; kjfp: boolean; defaultRole: Role }
export interface ImportEvent { id: number; name: string; kjfpAktiv: boolean; fahrtenAktiv: boolean }
export interface ImportRow {
  index: number; input: ImportInput | null; status: string;
  candidates: { id: number; person: PersonValues; vereine: string }[];
  decision: ImportDecision;
  differences: { field: string; existing: unknown; imported: unknown }[];
  newMemberships: number; existingMemberships: number; existingParticipant: boolean; existingRole?: Role; duplicateInFile?: boolean;
  warnings: string[]; errors: string[];
}
export interface ImportSummary { total: number; created: number; used: number; updated: number; completed: number; newMemberships: number; existingMemberships: number; skipped: number; errors: number; unresolved: number; newParticipants: number; existingParticipants: number; excludedParticipants: number; warnings: number }
export interface ImportPreview { previewId: string; rows: ImportRow[]; event: ImportEvent | null; summary: ImportSummary; executable: boolean }
export interface ImportResult { summary: ImportSummary; rows: ImportRow[] }
export const importFields = ["name", "vorname", "geburtsdatum", "sex", "email", "telefon", "telefonFestnetz", "strasse", "plz", "ort", "countryCode", "bankName", "iban", "bic", "efz", "aktiv"];
export const actionNames: Record<ImportAction, string> = { USE: "Unverändert verwenden", UPDATE: "Aktualisieren", COMPLETE: "Fehlende Felder ergänzen", CREATE: "Neue Person anlegen", SKIP: "Überspringen" };
export const summaryNames: Record<keyof ImportSummary, string> = { total: "Datensätze", created: "Neue Personen", used: "Unverändert verwendet", updated: "Aktualisierte Personen", completed: "Ergänzte Personen", newMemberships: "Neue Mitgliedschaften", existingMemberships: "Vorhandene Mitgliedschaften", skipped: "Übersprungene Personen", errors: "Fehlerhafte Datensätze", unresolved: "Ungeklärte Konflikte", newParticipants: "Neue Veranstaltungsteilnehmer", existingParticipants: "Vorhandene Veranstaltungsteilnehmer", excludedParticipants: "Von Veranstaltung ausgeschlossene Personen", warnings: "Fachliche Hinweise und Warnungen" };
export type ExportScope = "BASIC" | "FULL";
export async function exportPersonsJson(ids: number[], scope: ExportScope = "BASIC"): Promise<Blob> {
  return (await apiClient.post("/mitglieder-json/export", ids, { responseType: "blob", params: { scope } })).data;
}
export async function previewImport(request: ImportRequest): Promise<ImportPreview> { return (await apiClient.post("/mitglieder-json/preview", request)).data; }
export async function executeImport(previewId: string): Promise<ImportResult> { return (await apiClient.post("/mitglieder-json/execute", { previewId })).data; }
export async function importEvents(): Promise<ImportEvent[]> { return (await apiClient.get("/mitglieder-json/veranstaltungen")).data; }
export function downloadBlob(blob: Blob, filename: string) {
  const url = URL.createObjectURL(blob);
  const a = document.createElement("a"); a.href = url; a.download = filename;
  document.body.appendChild(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 1000);
}
export function resultCsv(result: ImportResult): Blob {
  const cell = (v: unknown) => `"${String(v ?? "").replace(/^[\s=+@-]/, "'$&").replaceAll('"', '""')}"`;
  const lines = [["Zeile", "Vorname", "Nachname", "Status", "Aktion", "Hinweise"], ...result.rows.map(r => [r.index + 1, r.input?.person?.vorname, r.input?.person?.name, r.status, r.decision.action ? actionNames[r.decision.action] : "", [...r.warnings, ...r.errors].join("; ")])];
  return new Blob(["\uFEFF" + lines.map(row => row.map(cell).join(";")).join("\r\n")], { type: "text/csv;charset=utf-8" });
}
