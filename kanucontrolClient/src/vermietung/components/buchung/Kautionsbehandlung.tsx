import { useState } from "react";
import { Alert, Button, MenuItem, Stack, TextField, Typography } from "@mui/material";
import type { BuchungFinanzen, KautionBehandlung } from "@/vermietung/types/Finanzen";
import { speichereKautionBehandlung } from "@/vermietung/api/finanzenApi";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
const euro = (n: number) => n.toLocaleString("de-DE", { style: "currency", currency: "EUR" });
export default function Kautionsbehandlung({ row, onChanged, disabled = false }: { row: BuchungFinanzen; onChanged: () => void | Promise<void>; disabled?: boolean }) {
 const [behandlung, setBehandlung] = useState<KautionBehandlung>(row.kautionsabrechnung?.behandlung ?? "VERRECHNEN");
 const [betrag, setBetrag] = useState(String(row.kautionEinbehalt ?? 0));
 const [grund, setGrund] = useState(row.kautionsabrechnung?.grund ?? "");
 const [saving, setSaving] = useState(false);
 const [error, setError] = useState("");
 const paid = row.kautionGeleistet ?? row.bewegungen.filter(m => m.kategorie === "KAUTION" && m.art === "EINGANG").reduce((s,m) => s+m.betrag,0);
 const hold = behandlung === "VOLLSTAENDIG_EINBEHALTEN" || behandlung === "TEILWEISE_EINBEHALTEN";
 const amount = behandlung === "VOLLSTAENDIG_EINBEHALTEN" ? paid : behandlung === "TEILWEISE_EINBEHALTEN" ? Number(betrag) : 0;
 const valid = !!behandlung && Number.isFinite(amount) && amount >= 0 && amount <= paid && (!hold || !!grund.trim()) && (behandlung !== "TEILWEISE_EINBEHALTEN" || amount > 0 && amount < paid) && Math.abs(Math.round(amount*100)-amount*100)<0.00001;
 const saldo = Math.round(((row.zahlungssaldo ?? row.saldo) - (row.kautionEinbehalt ?? 0) + amount)*100)/100;
 const save = async () => {
  if (!valid || !behandlung || row.kautionsabrechnung == null) return;
  setSaving(true); setError("");
  try { await speichereKautionBehandlung(row.buchungId, { behandlung, einbehaltBetrag: amount, grund: hold ? grund.trim() : "", revision: row.kautionsabrechnung.revision }); await onChanged(); }
  catch(e) { setError(getApiErrorMessage(e)); }
  finally { setSaving(false); }
 };
 return <Stack spacing={2} sx={{ my: 2 }}>
  <Typography variant="h6">Kautionsbehandlung</Typography>
  <Typography>Geleistete Kaution: {euro(paid)}</Typography>
  <TextField select label="Kaution behandeln" value={behandlung} disabled={disabled || saving} onChange={e => setBehandlung(e.target.value as KautionBehandlung)}>
   <MenuItem value="VERRECHNEN">Mit Nebenkosten verrechnen</MenuItem>
   <MenuItem value="VOLLSTAENDIG_ZURUECKZAHLEN">Vollständig zurückzahlen</MenuItem>
   <MenuItem value="VOLLSTAENDIG_EINBEHALTEN">Vollständig einbehalten</MenuItem>
   <MenuItem value="TEILWEISE_EINBEHALTEN">Teilweise einbehalten</MenuItem>
  </TextField>
  {hold && <>
   <TextField required label="Einbehaltbetrag (€)" type="number" value={behandlung === "VOLLSTAENDIG_EINBEHALTEN" ? paid : betrag} disabled={disabled || saving || behandlung === "VOLLSTAENDIG_EINBEHALTEN"} onChange={e => setBetrag(e.target.value)} inputProps={{ min: 0, max: paid, step: "0.01" }} />
   <TextField required label="Grund für den Einbehalt" value={grund} disabled={disabled || saving} onChange={e => setGrund(e.target.value)} multiline minRows={2} inputProps={{ maxLength: 10000 }} />
  </>}
  {behandlung && Number.isFinite(saldo) && <Typography fontWeight={700}>{saldo > 0 ? "Restzahlung" : "Rückzahlung an Mieter"}: {euro(Math.abs(saldo))}</Typography>}
  <Typography variant="body2" color="text.secondary">Die Behandlung ändert die Abrechnung. Tatsächlich ausgeführte Rückzahlungen bitte separat erfassen. Eine Verrechnung mit Nebenkosten wird weiterhin ausdrücklich gebucht. Bereits erfasste Zahlungen bleiben erhalten.</Typography>
  {error && <Alert severity="error">{error}</Alert>}
  <Button variant="outlined" sx={{ alignSelf: "flex-start" }} disabled={disabled || saving || !valid} onClick={() => void save()}>Kautionsbehandlung speichern</Button>
 </Stack>;
}
