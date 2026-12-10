/** IBAN mit Großbuchstaben und Leerzeichen nach jeweils vier Zeichen. */
export const formatIban = (value: string | null | undefined): string =>
  (value ?? "").replace(/[\s\u00a0]+/g, "").toUpperCase().match(/.{1,4}/g)?.join(" ") ?? "";
