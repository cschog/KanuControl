export function errorMessage(error: unknown): string {
  const body = (error as { response?: { data?: { message?: unknown; detail?: unknown; fieldErrors?: Record<string, string> } } })?.response?.data;
  const fields = body?.fieldErrors ? Object.values(body.fieldErrors).filter(value => typeof value === "string").join("; ") : "";
  const message = fields || body?.detail || body?.message;
  if (!message && error instanceof Error && !("response" in error) && !("request" in error)) return error.message;
  return typeof message === "string" && message.trim()
    ? message
    : "Speichern fehlgeschlagen. Bitte prüfen Sie Ihre Eingaben und die Verbindung und versuchen Sie es erneut.";
}

// Expand outer accordions first; wait for MUI's transition before focusing.
export function revealField(field: HTMLElement | null) {
  if (!field) return;
  const parents: HTMLElement[] = [];
  for (let parent = field.parentElement; parent; parent = parent.parentElement) {
    if (parent.classList.contains("MuiAccordion-root")) parents.unshift(parent);
  }
  parents.forEach(parent => {
    parent.querySelector<HTMLElement>('[aria-expanded="false"]')?.click();
  });
  window.setTimeout(() => {
    field.scrollIntoView({ block: "center", behavior: "smooth" });
    const input = field.matches('input,button,[role="combobox"],textarea') ? field
      : field.querySelector<HTMLElement>('input:not([type="hidden"]),[role="combobox"],textarea,button');
    input?.focus({ preventScroll: true });
  }, parents.length ? 350 : 0);
}
