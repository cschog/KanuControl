import { useEffect, useState } from "react";
import { getUmsatz, type Umsatz } from "@/vermietung/api/umsatzApi";
import { errorMessage } from "@/core/validation/formValidation";
export const aktuellesUmsatzjahr = () => Number(new Intl.DateTimeFormat("en", { year: "numeric", timeZone: "Europe/Berlin" }).format(new Date()));
export const umsatzEuro = (value: number) => new Intl.NumberFormat("de-DE", { style: "currency", currency: "EUR" }).format(value);
/** Refresh after every successful rental mutation and whenever the user returns to the view. */
export function useUmsatz(jahr: number) {
 const [data, setData] = useState<Umsatz | null>(null);
 const [error, setError] = useState<string | null>(null);
 const [loading, setLoading] = useState(true);
 const [revision, setRevision] = useState(0);
 useEffect(() => {
  const refresh = () => setRevision(x => x + 1);
  window.addEventListener("kc-umsatz-changed", refresh); window.addEventListener("focus", refresh);
  return () => { window.removeEventListener("kc-umsatz-changed", refresh); window.removeEventListener("focus", refresh); };
 }, []);
 useEffect(() => {
  const controller = new AbortController(); setLoading(true); setData(null); setError(null);
  getUmsatz(jahr, controller.signal).then(result => { if (!controller.signal.aborted) setData(result); })
   .catch(err => { if (!controller.signal.aborted) setError(errorMessage(err)); })
   .finally(() => { if (!controller.signal.aborted) setLoading(false); });
  return () => controller.abort();
 }, [jahr, revision]);
 return { data, error, loading, refresh: () => setRevision(x => x + 1) };
}
