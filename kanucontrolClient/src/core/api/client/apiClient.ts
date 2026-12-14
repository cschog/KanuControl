import { activeSaveMeasurementId } from "@/core/diagnostics/saveMeasurement";
import { errorMessage } from "@/core/validation/formValidation";
// src/core/api/client/apiClient.ts

import axios, { InternalAxiosRequestConfig } from "axios";
import keycloak from "@/core/auth/keycloak";

const baseURL = "/api";

const apiClient = axios.create({
  baseURL,
});

/* =========================
   REQUEST INTERCEPTOR
========================= */
apiClient.interceptors.request.use(
  async (config: InternalAxiosRequestConfig) => {
    const actionId = activeSaveMeasurementId();
    if (actionId) config.headers.set("X-KC-Action-Id", actionId);
    // Token aktualisieren
    const tokenStart = performance.now();
    const measured = config as InternalAxiosRequestConfig & { kcTokenMs?: number; kcAttempts?: number };
    if(config.headers.get("X-KC-Measure")) measured.kcAttempts=(measured.kcAttempts??0)+1;
    try { await keycloak.updateToken(30); }
    finally { if (config.headers.get("X-KC-Measure")) measured.kcTokenMs = (measured.kcTokenMs??0)+performance.now()-tokenStart; }

    config.headers = config.headers ?? {};
    config.headers.Authorization = `Bearer ${keycloak.token}`;

    return config;
  },
  (error) => Promise.reject(error),
);

/* =========================
   RESPONSE INTERCEPTOR
========================= */
apiClient.interceptors.response.use(
  (response) => {
    const body = response.data;

    if (body && typeof body === "object" && "data" in body && "warnings" in body) {
      response.headers["x-api-warnings"] = JSON.stringify(body.warnings);
      response.data = body.data;
    }

    if (["post", "put", "patch", "delete"].includes(response.config.method?.toLowerCase() ?? "")
        && response.config.url?.includes("/vermietung/")) {
      if (/^\/vermietung\/(objekte|verbrauchskosten|zaehler)(\/|$)/.test(response.config.url ?? ""))
        window.dispatchEvent(new Event("kc-stammdaten-changed"));
      window.dispatchEvent(new Event("kc-umsatz-changed"));
    }
    return response;
  },
  async (error) => {
    if (error.response?.status === 401) {
      try {
        const started=performance.now();
        try{await keycloak.updateToken(0);}finally{
          if(error.config?.headers?.get?.("X-KC-Measure"))error.config.kcTokenMs=(error.config.kcTokenMs??0)+performance.now()-started;
        }
        return apiClient(error.config);
      } catch {
        keycloak.login();
      }
    }

    if (["post", "put", "patch", "delete"].includes(error.config?.method?.toLowerCase())) {
      window.dispatchEvent(new CustomEvent("kc-save-error", { detail: errorMessage(error) }));
    }
    return Promise.reject(error);
  },
);

export default apiClient;
