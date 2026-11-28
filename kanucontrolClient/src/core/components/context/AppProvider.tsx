import { hasUnsavedChanges } from "@/core/validation/unsavedChanges";
import { hasRole, isAdmin } from "@/core/auth/useTenant";
import React, { useCallback, useEffect, useState, useRef } from "react";
import apiClient from "@/core/api/client/apiClient";
import { getActiveVeranstaltung } from "@/kjfp/api/services/veranstaltungApi";
import type { VeranstaltungDetail } from "@/kjfp/types/veranstaltung/VeranstaltungDetail";
import { AppContext } from "./AppContext";
import keycloak from "@/core/auth/keycloak";

export const AppProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const generation = useRef(0);
  const [switching, setSwitching] = useState(false);
  const [schema, setSchema] = useState("");
  const [active, setActive] = useState<VeranstaltungDetail | null>(null);
  const [loading, setLoading] = useState(true);

  const loadContext = useCallback(async (force = false) => {
    const request = ++generation.current;
    setLoading(true);

    try {
      const schemaRes = await apiClient.get<string>("/active-schema");


      const v = isAdmin() || hasRole("KJFP") ? await getActiveVeranstaltung() : null;
      if (request !== generation.current) return;
      setSchema(schemaRes.data);
      if (force || !hasUnsavedChanges()) setActive(v);
    } catch {
      if (request === generation.current && (force || !hasUnsavedChanges())) setActive(null);
    } finally {
      if (request === generation.current) setLoading(false);
    }
  }, []);

  useEffect(() => {
    const waitForAuth = async () => {
      let tries = 0;

      while (!keycloak.authenticated && tries < 20) {
        await new Promise((r) => setTimeout(r, 100));
        tries++;
      }

      await loadContext();
    };

    void waitForAuth();
  }, [loadContext]);

  useEffect(() => {
    if (switching) return;
    const interval = setInterval(() => {
      if (!hasUnsavedChanges()) void loadContext();
    }, 60000);

    return () => clearInterval(interval);
  }, [loadContext, switching]);

  return (
    <AppContext.Provider
      value={{
        switching, setSwitching,
        schema,
        active,
        loading,
        reload: () => loadContext(true),
      }}
    >
      {children}
    </AppContext.Provider>
  );
};
