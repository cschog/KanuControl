import type { ValidationMessage } from "@/core/validation/types";
export type { ValidationMessage } from "@/core/validation/types";

export interface ValidationResult {
  valid: boolean;
  errors: ValidationMessage[];
  warnings: ValidationMessage[];
}
