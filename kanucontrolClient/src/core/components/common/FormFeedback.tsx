import { useEffect, useState } from "react";
import { Alert, Snackbar } from "@mui/material";

import { revealField } from "@/core/validation/formValidation";

export function FormFeedback({ message }: { message: string }) {
  return message ? <Alert severity="error" role="alert" sx={{ mb: 2, position: "sticky", top: 0, zIndex: 1 }}>{message}</Alert> : null;
}

// A viewport notification remains visible even when the invalid field is off screen.
export function GlobalFormFeedback() {
  const [message, setMessage] = useState("");
  // Installed in an effect by the component below.
  return <FeedbackEvents message={message} setMessage={setMessage} />;
}

function FeedbackEvents({ message, setMessage }: { message: string; setMessage: (value: string) => void }) {
  useEffect(() => {
    let pending = false;
    const invalid = (event: Event) => {
      event.preventDefault();
      const field = event.target as HTMLInputElement;
      field.setAttribute("aria-invalid", "true");
      if (pending) return;
      pending = true;
      setMessage("Bitte korrigieren Sie die rot markierten Pflichtfelder.");
      revealField(field);
      window.setTimeout(() => { pending = false; }, 0);
    };
    const input = (event: Event) => {
      const field = event.target as HTMLInputElement;
      if (field.validity?.valid) field.removeAttribute("aria-invalid");
    };
    const failure = (event: Event) => setMessage((event as CustomEvent<string>).detail);
    document.addEventListener("invalid", invalid, true);
    document.addEventListener("input", input, true);
    window.addEventListener("kc-save-error", failure);
    return () => {
      document.removeEventListener("invalid", invalid, true);
      document.removeEventListener("input", input, true);
      window.removeEventListener("kc-save-error", failure);
    };
  }, [setMessage]);
  return <Snackbar open={!!message} anchorOrigin={{ vertical: "top", horizontal: "center" }} sx={{ zIndex: 1600 }}>
    <Alert severity="error" role="alert" onClose={() => setMessage("")}>{message}</Alert>
  </Snackbar>;
}
