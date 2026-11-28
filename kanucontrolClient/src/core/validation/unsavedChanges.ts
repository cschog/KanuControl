import { useEffect, useId } from "react";

let confirmedNavigation = false;
export const isNavigationConfirmed = () => confirmedNavigation;
export function withConfirmedNavigation(action: () => void) {
  confirmedNavigation = true;
  try { action(); } finally { confirmedNavigation = false; }
}

const editors = new Set<string>();
export const hasUnsavedChanges = () => editors.size > 0;
export function confirmLeaveEditor() {
  return !hasUnsavedChanges() || window.confirm("Nicht gespeicherte Änderungen verwerfen und fortfahren?");
}
/** Conservatively protects the whole edit session, including open create dialogs. */
export function useUnsavedChanges(editing: boolean) {
  const id = useId();
  useEffect(() => {
    if (editing) editors.add(id);
    else editors.delete(id);
    const beforeUnload = (event: BeforeUnloadEvent) => { if (editing) { event.preventDefault(); event.returnValue = ""; } };
    window.addEventListener("beforeunload", beforeUnload);
    return () => { editors.delete(id); window.removeEventListener("beforeunload", beforeUnload); };
  }, [id, editing]);
}
