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
    // Token aktualisieren
    await keycloak.updateToken(30);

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

    return response;
  },
  async (error) => {
    if (error.response?.status === 401) {
      try {
        await keycloak.updateToken(0);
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
