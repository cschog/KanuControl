import { Alert, Box, Button, CircularProgress, FormControlLabel, Stack, Switch, TextField, Typography } from "@mui/material";
import { useEffect, useState } from "react";
import { getUmsatzEinstellung, saveUmsatzEinstellung, type UmsatzEinstellung } from "@/vermietung/api/umsatzApi";
import { errorMessage } from "@/core/validation/formValidation";
export default function UmsatzEinstellungenPage() {
 const [data, setData] = useState<UmsatzEinstellung | null>(null);
 const [amounts, setAmounts] = useState({ gelb: "", rot: "", maximum: "" });
 const [error, setError] = useState<string | null>(null); const [saved, setSaved] = useState(false); const [saving, setSaving] = useState(false);
 useEffect(() => { let active = true; getUmsatzEinstellung().then(d => { if (active) { setData(d); setAmounts({ gelb: String(d.gelb), rot: String(d.rot), maximum: String(d.maximum) }); } }).catch(e => { if (active) setError(errorMessage(e)); }); return () => { active = false; }; }, []);
 const numeric = (value: string) => Number(value.replace(",", "."));
 const validAmounts = Object.values(amounts).every(v => /^\d+([.,]\d{1,2})?$/.test(v) && numeric(v) > 0) && numeric(amounts.gelb) < numeric(amounts.rot) && numeric(amounts.rot) < numeric(amounts.maximum);
 const save = async () => { if (!data) return; setSaving(true); setError(null); setSaved(false); try { setData(await saveUmsatzEinstellung({ ...data, gelb: numeric(amounts.gelb), rot: numeric(amounts.rot), maximum: numeric(amounts.maximum) })); setSaved(true); } catch (e) { setError(errorMessage(e)); } finally { setSaving(false); } };
 return <Box sx={{ p: 3, maxWidth: 800 }}><Typography variant="h4" gutterBottom>Umsatzüberwachung Vermietung</Typography>
  <Typography sx={{ mb: 2 }}>Diese Einstellungen gelten für alle Mietobjekte, Mietbereiche und Kalenderjahre des aktuellen Mandanten.</Typography>
  {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}{saved && <Alert severity="success" sx={{ mb: 2 }}>Einstellungen gespeichert. Die Umsatzampel wird neu berechnet.</Alert>}
  {!data && !error && <CircularProgress />}
  {data && <Stack spacing={2}>
   {([['gelb', 'Umsatzgrenze GELB'], ['rot', 'Umsatzgrenze ROT'], ['maximum', 'Maximale Jahresumsatzgrenze']] as const).map(([field, label]) => <TextField key={field} label={`${label} in Euro`} value={amounts[field]} disabled={saving} onChange={e => { setSaved(false); setAmounts(d => ({ ...d, [field]: e.target.value })); }} inputProps={{ inputMode: "decimal" }} />)}
   {!validAmounts && <Alert severity="warning">Es muss 0 &lt; GELB &lt; ROT &lt; maximale Jahresumsatzgrenze gelten. Höchstens zwei Nachkommastellen.</Alert>}
   <FormControlLabel control={<Switch disabled={saving} checked={data.warnmails} onChange={(_, checked) => { setSaved(false); setData({ ...data, warnmails: checked }); }} />} label="Automatische Warnmails aktiv" />
   <TextField label="Empfänger" helperText="E-Mail-Adressen durch Komma oder Semikolon trennen" value={data.empfaenger} disabled={saving} onChange={e => { setSaved(false); setData({ ...data, empfaenger: e.target.value }); }} />
   <TextField label="CC-Empfänger (optional)" value={data.cc} disabled={saving} onChange={e => { setSaved(false); setData({ ...data, cc: e.target.value }); }} />
   <Alert severity="info">Produktive automatische Warnmails werden ausschließlich aus PROD versendet. Im SMTP-Testmodus werden alle Empfänger durch den konfigurierten Testempfänger ersetzt; CC entfällt.</Alert>
   <Button variant="contained" disabled={saving || !validAmounts || data.warnmails && !data.empfaenger.trim()} onClick={save}>{saving ? "Speichert …" : "Speichern"}</Button>
  </Stack>}
 </Box>;
}
