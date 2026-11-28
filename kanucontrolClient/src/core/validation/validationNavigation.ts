export interface ValidationTarget {
  type: string;
  entityId?: number | null;
  contextId?: number | null;
  field?: string | null;
  section?: string | null;
}
/** Allow-listed semantic destinations only; never execute server-provided URLs. */
export function resolveValidationTarget(target: ValidationTarget): string | null {
  const id = target.entityId;
  const context = target.contextId;
  const query = new URLSearchParams();
  if (id) query.set("editId", String(id));
  if (target.field) query.set("field", target.field);
  if (target.section) query.set("section", target.section);
  let path: string;
  switch (target.type) {
    case "PERSON": if (!id) return null; path = "/personen"; break;
    case "CLUB": if (!id) return null; path = "/vereine"; break;
    case "EVENT": if (!id) return null; path = "/veranstaltungen"; break;
    case "PARTICIPANTS": path = "/teilnehmer"; break;
    case "CONFIGURATION": return "/admin/foerdersaetze";
    default: {
      const routes: Record<string, string> = { PLANNING: "planung", ACCOUNTING: "abrechnung", TRAVEL_COSTS: "fahrkosten", CONTRIBUTIONS: "beitraege" };
      if (!context || !routes[target.type]) return null;
      path = `/veranstaltungen/${context}/finanzen/${routes[target.type]}`;
    }
  }
  return `${path}?${query}`;
}
