import { confirmDialog } from "@/core/components/common/applicationDialogs";
import { isNavigationConfirmed, withConfirmedNavigation } from "@/core/validation/unsavedChanges";
import { useContext, useEffect } from "react";
import { UNSAFE_NavigationContext } from "react-router-dom";

/** BrowserRouter unterstützt useBlocker nicht. Seine Navigation während einer Bearbeitung schützen. */
export function useVeranstaltungNavigationGuard(dirty: boolean) {
  const context = useContext(UNSAFE_NavigationContext);
  useEffect(() => {
    const unload = (event: BeforeUnloadEvent) => { if (dirty) { event.preventDefault(); event.returnValue = ""; } };
    window.addEventListener("beforeunload", unload);
    const navigator = context?.navigator;
    if (!dirty || !navigator) return () => window.removeEventListener("beforeunload", unload);
    const push = navigator.push.bind(navigator), replace = navigator.replace.bind(navigator), go = navigator.go.bind(navigator);
    let current = true;
    let asking = false;
    const guarded = (action: () => void) => {
      if (isNavigationConfirmed()) { action(); return; }
      if (asking) return;
      asking = true;
      void confirmDialog("Ungespeicherte Änderungen verwerfen?", {
        title: "Ungespeicherte Änderungen", confirmLabel: "Verwerfen", destructive: true,
      }).then(allowed => {
        asking = false;
        if (current && allowed) withConfirmedNavigation(action);
      });
    };
    navigator.push = (...args) => guarded(() => push(...args));
    navigator.replace = (...args) => guarded(() => replace(...args));
    navigator.go = (...args) => guarded(() => go(...args));
    return () => { current = false; navigator.push = push; navigator.replace = replace; navigator.go = go; window.removeEventListener("beforeunload", unload); };
  }, [dirty, context?.navigator]);
}
