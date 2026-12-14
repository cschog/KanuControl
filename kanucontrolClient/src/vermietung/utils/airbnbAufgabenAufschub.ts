import keycloak from "@/core/auth/keycloak";

// Memory only: a full KC reload/start always reminds again. Scope to the authenticated session.
const verschobeneSitzungen = new Set<string>();
function sitzung(): string {
 const token = keycloak.tokenParsed;
 return JSON.stringify([token?.sub, token?.tenant, token?.groups, token?.sid, token?.session_state]);
}
export function airbnbAufgabenVerschoben(): boolean { return verschobeneSitzungen.has(sitzung()); }
export function verschiebeAirbnbAufgaben(): void { verschobeneSitzungen.add(sitzung()); }
