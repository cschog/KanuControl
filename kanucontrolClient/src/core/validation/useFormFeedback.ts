import { useState, useCallback } from "react";
import { revealField } from "./formValidation";

export function useFormFeedback() {
  const [message, setMessage] = useState("");
  const [saving, setSaving] = useState(false);
  const fail = (message: string, field?: HTMLElement | null) => {
    setMessage(message);
    if (field) revealField(field);
  };
  return { message, saving, setSaving, fail, clear: useCallback(() => setMessage(""), []) };
}
