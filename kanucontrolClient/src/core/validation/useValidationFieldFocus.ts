import { useEffect } from "react";
import { useLocation } from "react-router-dom";

export function useValidationFieldFocus(ready: boolean) {
  const { search } = useLocation();
  useEffect(() => {
    const field = new URLSearchParams(search).get("field");
    if (!ready || !field) return;
    const focus = () => {
      const element = document.querySelector<HTMLElement>(`main [name="${CSS.escape(field)}"]:not([disabled])`);
      if (!element) return false;
      element.scrollIntoView({ block: "center", behavior: "smooth" });
      element.focus();
      return true;
    };
    if (focus()) return;
    const observer = new MutationObserver(() => { if (focus()) observer.disconnect(); });
    observer.observe(document.querySelector("main") ?? document.body, { childList: true, subtree: true, attributes: true });
    return () => observer.disconnect();
  }, [ready, search]);
}
