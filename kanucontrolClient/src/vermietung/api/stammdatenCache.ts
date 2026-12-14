import apiClient from "@/core/api/client/apiClient";
import keycloak from "@/core/auth/keycloak";

// Memory only, scoped to the current login/tenant. Financial and booking data are never cached here.
const entries = new Map<string, { until: number; value: unknown }>();
const pending = new Map<string, Promise<unknown>>();
let generation = 0;
let identity = "";
export function invalidateStammdaten() {
  generation++; entries.clear(); pending.clear();
}
if (typeof window !== "undefined") window.addEventListener("kc-stammdaten-changed", invalidateStammdaten);
export async function getStammdaten<T>(url: string): Promise<T> {
  const token = keycloak.tokenParsed;
  const scope = JSON.stringify([keycloak.authenticated, token?.sub, token?.tenant, token?.groups,
    token?.sid, token?.session_state, token?.realm_access, token?.sub ? null : keycloak.token]);
  if (identity !== scope) { invalidateStammdaten(); identity = scope; }
  const cached = entries.get(url);
  if (cached && cached.until > Date.now()) return structuredClone(cached.value) as T;
  const version = generation;
  let request = pending.get(url);
  if (!request) {
    request = apiClient.get<T>(url).then(response => {
      if (version === generation) {
        if (entries.size >= 128) entries.delete(entries.keys().next().value!);
        entries.set(url, { until: Date.now() + 30000, value: structuredClone(response.data) });
      }
      return response.data;
    }).finally(() => { if (pending.get(url) === request) pending.delete(url); });
    pending.set(url, request);
  }
  return structuredClone(await request) as T;
}
