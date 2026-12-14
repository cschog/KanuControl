import { hasRole, isAdmin } from "@/core/auth/useTenant";
import React, { useCallback, useEffect, useRef, useState } from "react";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { hasUnsavedChanges } from "@/core/validation/unsavedChanges";
import { getMietobjekte } from "@/vermietung/api/mietobjektApi";
import type { Mietobjekt } from "@/vermietung/types/Mietobjekt";
import { VermietungContext } from "./VermietungContext";

export const VermietungProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [mietobjekt, setMietobjekt] = useState<Mietobjekt | null>(null);
  const [mietobjekte, setMietobjekte] = useState<Mietobjekt[]>([]);
  const [loading, setLoading] = useState(true);
  const [switching, setSwitching] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const generation = useRef(0);
  const darfLesen = isAdmin() || hasRole("VERMIETUNG");
  const uebernehmen = useCallback((saved: Mietobjekt) => {
    generation.current++;
    setMietobjekte(current => {
      const rows = saved.aktiv ? current.map(o => ({ ...o, aktiv: false })) : current;
      return rows.some(o => o.id === saved.id) ? rows.map(o => o.id === saved.id ? saved : o) : [...rows, saved];
    });
    setMietobjekt(current => saved.aktiv ? saved : current?.id === saved.id ? null : current);
    setLoading(false);setError(null);
  }, []);
  const reload = useCallback(async () => {
    const request = ++generation.current;
    if (!darfLesen) { setMietobjekt(null); setMietobjekte([]); setLoading(false); return; }
    setLoading(true);
    try {
      const rows = await getMietobjekte();
      if (request !== generation.current) return;
      setMietobjekte(rows); setMietobjekt(rows.find(o => o.aktiv) ?? null); setError(null);
    } catch (err) {
      if (request === generation.current) { setError(getApiErrorMessage(err)); setMietobjekt(null); }
      throw err;
    } finally { if (request === generation.current) setLoading(false); }
  }, [darfLesen]);
  useEffect(() => {
    void reload().catch(() => {});
    return () => { generation.current++; };
  }, [reload]);
  useEffect(() => {
    if (!darfLesen || switching) return;
    const interval = setInterval(() => {
      if (!hasUnsavedChanges()) void reload().catch(() => {});
    }, 60000);
    return () => clearInterval(interval);
  }, [darfLesen, switching, reload]);
  return <VermietungContext.Provider value={{ mietobjekt, mietobjekte, loading, switching, setSwitching, error, reload, uebernehmen }}>
    {children}
  </VermietungContext.Provider>;
};
