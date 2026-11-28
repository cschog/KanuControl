import type { ValidationTarget } from "./validationNavigation";

export interface ValidationMessage {
  severity: "ERROR" | "WARNING" | "INFO";
  message: string;
  field: string | null;
  editableInPdf: boolean;
  code?: string | null;
  target?: ValidationTarget | null;
}
