import { useEffect, useMemo, useRef, useState } from "react";
import { Alert, Box, Button, Checkbox, Chip, Dialog, DialogActions, DialogContent, DialogTitle, FormControlLabel, LinearProgress, MenuItem, Stack, Step, StepLabel, Stepper, Table, TableBody, TableCell, TableContainer, TableHead, TablePagination, TableRow, TableSortLabel, TextField, Typography, useMediaQuery, useTheme } from "@mui/material";
import { VereinAutocomplete } from "@/core/components/verein/VereinAutocomplete";
import type { VereinRef } from "@/core/api/types/verein/VereinRef";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { actionNames, downloadBlob, executeImport, importEvents, importFields, previewImport, resultCsv, summaryNames } from "@/core/api/services/memberTransfer";
import type { ImportAction, ImportDecision, ImportEvent, ImportPreview, ImportRequest, ImportResult, ImportRow, PersonDocument, Role } from "@/core/api/services/memberTransfer";

interface Props { open: boolean; onClose: () => void; onImported: () => void | Promise<void>; eventId?: number; kjfp?: boolean; verein?: VereinRef }
const steps = ["JSON-Datei", "Analyse", "Importaktionen", "Veranstaltungszuordnung", "Zusammenfassung"];
const statuses: Record<string, string> = { NEU: "Neu", IDENTISCH: "Identisch", ABWEICHEND: "Abweichend", MEHRDEUTIG: "Mehrdeutig", UNVOLLSTAENDIG: "Unvollständig", FEHLERHAFT: "Fehlerhaft" };
const fieldNames: Record<string, string> = { name: "Nachname", vorname: "Vorname", geburtsdatum: "Geburtsdatum", sex: "Geschlecht", strasse: "Straße", plz: "PLZ", ort: "Ort", email: "E-Mail", telefon: "Telefon", telefonFestnetz: "Festnetz", countryCode: "Land", bankName: "Bank", iban: "IBAN", bic: "BIC", efz: "Erweitertes Führungszeugnis", aktiv: "Aktiv" };
const text = (v: unknown) => v === null || v === undefined || v === "" ? "Nicht vorhanden" : typeof v === "boolean" ? v ? "Ja" : "Nein" : String(v);

export function MemberJsonImportDialog({ open, onClose, onImported, eventId, kjfp = false, verein }: Props) {
  const mobile = useMediaQuery(useTheme().breakpoints.down("sm"));
  const [step, setStep] = useState(0), [busy, setBusy] = useState(false), [error, setError] = useState("");
  const running = useRef(false);
  const [doc, setDoc] = useState<PersonDocument | null>(null), [filename, setFilename] = useState("");
  const [preview, setPreview] = useState<ImportPreview | null>(null), [result, setResult] = useState<ImportResult | null>(null);
  const [decisions, setDecisions] = useState<ImportDecision[]>([]), [strategy, setStrategy] = useState<ImportAction>("USE");
  const [memberships, setMemberships] = useState(!eventId), [club, setClub] = useState<VereinRef | undefined>(verein);
  const [events, setEvents] = useState<ImportEvent[]>([]), [selectedEvent, setSelectedEvent] = useState<number | null>(eventId ?? null);
  const [useKjfp, setUseKjfp] = useState(kjfp), [role, setRole] = useState<Role>(null);
  const [search, setSearch] = useState(""), [filter, setFilter] = useState("ALL"), [page, setPage] = useState(0);
  const [sortField, setSortField] = useState("name"), [descending, setDescending] = useState(false), [detail, setDetail] = useState<number | null>(null);
  const [stale, setStale] = useState(false);
  useEffect(() => {
    if (!open) return;
    setStep(0); setDoc(null); setFilename(""); setPreview(null); setResult(null); setDecisions([]); setStrategy("USE");
    setMemberships(!eventId); setClub(verein); setSelectedEvent(eventId ?? null); setUseKjfp(kjfp); setRole(null); setError(""); setDetail(null); setPage(0); setFilter("ALL"); setSearch(""); setStale(false);
    let active = true;
    importEvents().then(v => { if (active) setEvents(v); }).catch(e => { if (active) setError(getApiErrorMessage(e, "Veranstaltungen konnten nicht geladen werden.")); });
    return () => { active = false; };
  }, [open, eventId, kjfp, verein]);
  const request = (): ImportRequest => ({ document: doc!, decisions, strategy, memberships, vereinId: club?.id ?? null, eventId: selectedEvent, kjfp: useKjfp, defaultRole: role });
  const changeDecision = (index: number, change: Partial<ImportDecision>) => {
    setDecisions(v => v.map(d => d.index === index ? { ...d, ...change } : d)); setStale(true);
  };
  const decisionMap = useMemo(() => new Map(decisions.map(d => [d.index, d])), [decisions]);
  const withDecision = (r: ImportRow): ImportRow => ({ ...r, decision: decisionMap.get(r.index) ?? r.decision });
  const rows = (preview?.rows ?? []).map(withDecision);
  const visible = useMemo(() => rows.filter(r => {
    const found = `${Object.values(r.input?.person ?? {}).join(" ")} ${(r.input?.vereine ?? []).map(c => c.name + " " + c.abk).join(" ")} ${r.input?.mitgliedsnummer ?? ""}`.toLowerCase().includes(search.toLowerCase());
    return found && (filter === "ALL" || filter === "EXISTING" && r.candidates.length > 0 || filter === "SKIP" && r.decision.action === "SKIP" || filter === "ERROR" && (r.errors.length > 0 || r.status === "FEHLERHAFT") || r.status === filter);
  }).sort((a, b) => {
    const value = (r: ImportRow) => sortField === "status" ? r.status : sortField === "action" ? r.decision.action ?? "" : sortField === "verein" ? (r.input?.vereine ?? []).map(c => c.abk).join(", ") : sortField === "nummer" ? r.input?.mitgliedsnummer ?? "" : sortField === "person" ? String(r.decision.personId ?? "") : sortField === "event" ? String(r.existingParticipant || r.decision.assignEvent) : sortField === "role" ? r.decision.role ?? "" : sortField === "info" ? [...r.errors, ...r.warnings].join(" ") : String(r.input?.person?.[sortField] ?? "");
    return value(a).localeCompare(value(b), "de", { numeric: true }) * (descending ? -1 : 1);
  }), [rows, search, filter, sortField, descending]);
  const detailRow = rows.find(r => r.index === detail);
  const check = async () => {
    const value = await previewImport(request()); setPreview(value); setDecisions(value.rows.map(r => r.decision)); setStale(false); return value;
  };
  const next = async () => {
    if (running.current) return; running.current = true; setBusy(true); setError("");
    try { if (step === 0 || step === 2 || step === 3) await check(); setStep(v => Math.min(v + 1, 4)); }
    catch (e) { setError(getApiErrorMessage(e, "Die JSON-Datei konnte nicht geprüft werden.")); }
    finally { running.current = false; setBusy(false); }
  };
  const execute = async () => {
    if (running.current || !preview || stale || !preview.executable) return;
    running.current = true; setBusy(true); setError("");
    try {
      const value = await executeImport(preview.previewId); setResult(value);
      try { await onImported(); } catch { setError("Import erfolgreich. Die Liste konnte nicht aktualisiert werden; bitte neu laden."); }
    } catch (e) { setStale(true); setError(getApiErrorMessage(e, "Import nicht durchgeführt. Bitte die Vorschau erneut prüfen.")); }
    finally { running.current = false; setBusy(false); }
  };
  const applyStrategy = (action: ImportAction) => {
    setStrategy(action); setDecisions(v => v.map(d => {
      const row = preview?.rows.find(r => r.index === d.index);
      return row && (row.status === "IDENTISCH" || row.status === "ABWEICHEND") && row.candidates.length === 1
        ? { ...d, action, personId: row.candidates[0].id } : d;
    })); setStale(true);
  };
  const summary = (value: ImportResult | ImportPreview) => <Stack spacing={0.5}>
    <Typography>Veranstaltung: {preview?.event?.name ?? "Keine"}</Typography>
    {Object.entries(summaryNames).map(([key, label]) => <Typography key={key}>{label}: <strong>{value.summary[key as keyof typeof value.summary]}</strong></Typography>)}
  </Stack>;
  return <Dialog open={open} onClose={() => { if (!busy) onClose(); }} fullScreen={mobile} fullWidth maxWidth="xl">
    <DialogTitle>{result ? "Importergebnis" : eventId ? "Teilnehmer aus JSON importieren" : "Personen und Mitglieder aus JSON importieren"}</DialogTitle>
    {busy && <LinearProgress aria-label="Import wird bearbeitet" />}
    <DialogContent>
      {error && <Alert severity="error" sx={{ mb: 2 }}>{error}</Alert>}
      {result ? <><Alert severity="success" sx={{ mb: 2 }}>Import erfolgreich abgeschlossen.</Alert>{summary(result)}<Button sx={{ mt: 2 }} onClick={() => downloadBlob(resultCsv(result), "importergebnis.csv")}>Ergebnis als CSV exportieren</Button></> : <>
        {mobile ? <Box sx={{ mb: 2 }}><Typography sx={{ mb: 1 }}>Schritt {step + 1} von 5: {steps[step]}</Typography><LinearProgress variant="determinate" value={(step + 1) * 20} /></Box> : <Stepper activeStep={step} alternativeLabel sx={{ mb: 3 }}>{steps.map(label => <Step key={label}><StepLabel>{label}</StepLabel></Step>)}</Stepper>}
        <Box component="fieldset" disabled={busy} sx={{ border: 0, m: 0, p: 0, minWidth: 0 }}>
          {step === 0 && <Stack spacing={2}>
            <Alert severity="info">Wähle eine mit „JSON exportieren“ erstellte Datei. Bis „Import durchführen“ werden keine Daten gespeichert.</Alert>
            <Button component="label" variant="outlined">JSON-Datei auswählen<input aria-label="JSON-Datei auswählen" type="file" accept=".json,application/json" hidden onChange={async e => {
              const file = e.target.files?.[0]; e.target.value = ""; if (!file) return;
              setError(""); setDoc(null); setPreview(null); setDecisions([]);
              try {
                if (file.size > 10 * 1024 * 1024) throw new Error("Die Datei darf höchstens 10 MB groß sein.");
                const data = JSON.parse((await file.text()).replace(/^\uFEFF/, ""));
                if (data?.format !== "KanuControl-Personen" || data?.version !== 1 || !Array.isArray(data.personen) || !data.personen.length) throw new Error("Erwartet wird eine KanuControl-Personen-Datei, Version 1, mit Personen.");
                setDoc(data); setFilename(file.name);
              } catch (e) { setError(e instanceof Error ? e.message : "Ungültige JSON-Datei."); }
            }} /></Button>
            {doc && <Typography>{filename}: {doc.personen.length} Datensätze</Typography>}
            <FormControlLabel control={<Checkbox checked={memberships} onChange={(_, v) => setMemberships(v)} />} label="Fehlende Vereinsmitgliedschaften anlegen" />
            {memberships && <VereinAutocomplete label="Zielverein (optional; sonst Vereine aus Datei)" value={club} onChange={setClub} />}
          </Stack>}
          {step === 1 && <Alert severity="info" sx={{ mb: 2 }}>Analyse abgeschlossen. {preview?.summary.total} Datensätze geprüft. Mehrdeutige Treffer und unvollständige Angaben müssen im nächsten Schritt ausdrücklich entschieden werden.</Alert>}
          {step === 2 && <Stack direction={{ xs: "column", md: "row" }} spacing={2} sx={{ mb: 2 }}>
            <TextField select label="Globale Strategie für eindeutige Treffer" value={strategy} onChange={e => applyStrategy(e.target.value as ImportAction)} sx={{ minWidth: 280 }}>{(["USE", "UPDATE", "COMPLETE", "SKIP"] as ImportAction[]).map(a => <MenuItem key={a} value={a}>{actionNames[a]}</MenuItem>)}</TextField>
            <FormControlLabel control={<Checkbox checked={memberships} onChange={(_, v) => { setMemberships(v); setStale(true); }} />} label="Fehlende Mitgliedschaften anlegen" />
            {memberships && <VereinAutocomplete label="Zielverein (optional)" value={club} onChange={v => { setClub(v); setStale(true); }} />}
          </Stack>}
          {step === 3 && <Stack spacing={2} sx={{ mb: 2 }}>
            <TextField select label="Veranstaltung" value={selectedEvent ?? ""} onChange={e => { const id = Number(e.target.value) || null; setSelectedEvent(id); setUseKjfp(events.find(v => v.id === id)?.kjfpAktiv ?? false); setStale(true); }}><MenuItem value="">Keine Veranstaltung</MenuItem>{events.map(v => <MenuItem key={v.id} value={v.id}>{v.name}</MenuItem>)}</TextField>
            {selectedEvent && <>
              {events.find(v => v.id === selectedEvent)?.kjfpAktiv && <FormControlLabel control={<Checkbox checked={useKjfp} onChange={(_, v) => { setUseKjfp(v); setStale(true); }} />} label="In die KJFP-Teilnehmerverwaltung aufnehmen (Förderfähigkeit wird gesondert geprüft)" />}
              <TextField select label="Standardrolle" value={role ?? ""} onChange={e => { const value = (e.target.value || null) as Role; setRole(value); setDecisions(v => v.map(d => ({ ...d, role: value }))); setStale(true); }}><MenuItem value="">Teilnehmer</MenuItem><MenuItem value="M">Mitarbeiter</MenuItem></TextField>
              <Alert severity="info">Bestehende Teilnahmen, Rollen und Zahlungen bleiben unverändert. Die Veranstaltungsleitung wird über die bestehende Leiterauswahl festgelegt.</Alert>
            </>}
          </Stack>}
          {step > 0 && step < 4 && <>
            <Stack direction={{ xs: "column", sm: "row" }} spacing={2} sx={{ mb: 1 }}>
              <TextField label="Personen durchsuchen" value={search} onChange={e => { setSearch(e.target.value); setPage(0); }} />
              <TextField select label="Filter" value={filter} onChange={e => { setFilter(e.target.value); setPage(0); }} sx={{ minWidth: 220 }}>{Object.entries({ ALL: "Alle Personen", NEU: "Neue Personen", EXISTING: "Vorhandene Personen", ABWEICHEND: "Datenabweichungen", MEHRDEUTIG: "Mehrdeutige Treffer", UNVOLLSTAENDIG: "Unvollständige Datensätze", ERROR: "Fehler / ungeklärte Konflikte", SKIP: "Übersprungene Personen" }).map(([v, label]) => <MenuItem key={v} value={v}>{label}</MenuItem>)}</TextField>
            </Stack>
            {stale && <Alert severity="info" sx={{ mb: 1 }}>Entscheidungen geändert. Mit „Weiter“ wird die Vorschau neu geprüft.</Alert>}
            <Typography variant="body2" sx={{ mb: 1 }}>{rows.filter(r => r.decision.action !== null).length} von {rows.length} Importaktionen festgelegt</Typography>
            {mobile && <Typography variant="caption">Die Tabelle lässt sich horizontal scrollen.</Typography>}
            <TableContainer sx={{ maxHeight: "50vh" }}><Table size="small" stickyHeader><TableHead><TableRow>
              {[["vorname", "Vorname"], ["name", "Nachname"], ["geburtsdatum", "Geburtsdatum"], ["verein", "Verein"], ["nummer", "Mitgliedsnummer"], ["status", "Status"], ["person", "Vorhandene Person"], ["action", "Importaktion"], ["event", "Veranstaltung"], ["role", "Rolle"], ["info", "Hinweise / Fehler"]].map(([id, label]) => <TableCell key={id}><TableSortLabel active={sortField === id} direction={descending ? "desc" : "asc"} onClick={() => { setSortField(id); setDescending(sortField === id ? !descending : false); }}>{label}</TableSortLabel></TableCell>)}
            </TableRow></TableHead><TableBody>{visible.slice(page * 25, page * 25 + 25).map(r => <TableRow key={r.index} sx={{ opacity: r.decision.action === "SKIP" ? 0.6 : 1 }}>
              <TableCell>{text(r.input?.person?.vorname)}</TableCell><TableCell>{text(r.input?.person?.name)}</TableCell><TableCell>{text(r.input?.person?.geburtsdatum)}</TableCell><TableCell>{club?.abk ?? (r.input?.vereine ?? []).map(c => c.abk).join(", ")}</TableCell><TableCell>{r.input?.mitgliedsnummer ?? "–"}</TableCell>
              <TableCell><Chip size="small" label={statuses[r.status] ?? r.status} color={r.status === "FEHLERHAFT" ? "error" : r.status === "MEHRDEUTIG" || r.status === "ABWEICHEND" ? "warning" : "default"} /></TableCell>
              <TableCell><TextField select size="small" aria-label={`Vorhandene Person Zeile ${r.index + 1}`} value={r.decision.personId ?? ""} disabled={step !== 2 || !r.candidates.length} sx={{ minWidth: 180 }} onChange={e => changeDecision(r.index, { personId: Number(e.target.value) || null, fields: null })}><MenuItem value="">Bitte auswählen</MenuItem>{r.candidates.map(c => <MenuItem key={c.id} value={c.id}>{text(c.person.name)}, {text(c.person.vorname)} · {text(c.person.geburtsdatum)} · {c.vereine} (#{c.id})</MenuItem>)}</TextField></TableCell>
              <TableCell><TextField select size="small" aria-label={`Importaktion Zeile ${r.index + 1}`} value={r.decision.action ?? ""} disabled={step !== 2} sx={{ minWidth: 200 }} onChange={e => changeDecision(r.index, { action: e.target.value as ImportAction })}><MenuItem value="">Bitte entscheiden</MenuItem>{Object.entries(actionNames).map(([v, label]) => <MenuItem key={v} value={v} disabled={(v === "USE" || v === "UPDATE" || v === "COMPLETE") && !r.candidates.length}>{label}</MenuItem>)}</TextField>
                {step === 2 && r.decision.action === "CREATE" && (r.candidates.length > 0 || r.duplicateInFile || r.status === "MEHRDEUTIG") && <FormControlLabel control={<Checkbox checked={r.decision.confirmDuplicate} onChange={(_, value) => changeDecision(r.index, { confirmDuplicate: value })} />} label="Dublette bewusst neu anlegen" />}
                {r.candidates.length > 0 && <Button size="small" onClick={() => setDetail(r.index)}>Feldvergleich</Button>}
              </TableCell>
              <TableCell>{r.existingParticipant ? <Chip label="Bereits zugeordnet" size="small" /> : <FormControlLabel control={<Checkbox disabled={step !== 3 || !selectedEvent || r.decision.action === "SKIP"} checked={r.decision.action !== "SKIP" && r.decision.assignEvent && !!selectedEvent} onChange={(_, value) => changeDecision(r.index, { assignEvent: value })} />} label="Zuordnen" />}</TableCell>
              <TableCell>{r.existingParticipant ? <Typography>{r.existingRole === "M" ? "Mitarbeiter" : r.existingRole === "L" ? "Leiter" : "Teilnehmer"} (unverändert)</Typography> : <TextField select size="small" aria-label={`Rolle Zeile ${r.index + 1}`} disabled={step !== 3 || !selectedEvent || r.existingParticipant || r.decision.action === "SKIP"} value={r.decision.role ?? ""} sx={{ minWidth: 135 }} onChange={e => changeDecision(r.index, { role: (e.target.value || null) as Role })}><MenuItem value="">Teilnehmer</MenuItem><MenuItem value="M">Mitarbeiter</MenuItem><MenuItem value="L" disabled>Leiter (Leiterauswahl)</MenuItem></TextField>}</TableCell>
              <TableCell sx={{ minWidth: 230 }}>{r.errors.map((v, i) => <Typography key={`e${i}`} color="error" variant="body2">{v}</Typography>)}{r.warnings.map((v, i) => <Typography key={`w${i}`} color="warning.main" variant="body2">{v}</Typography>)}</TableCell>
            </TableRow>)}</TableBody></Table></TableContainer>
            <TablePagination component="div" count={visible.length} page={Math.min(page, Math.max(0, Math.ceil(visible.length / 25) - 1))} onPageChange={(_, value) => setPage(value)} rowsPerPage={25} rowsPerPageOptions={[25]} labelDisplayedRows={({ from, to, count }) => `${from}–${to} von ${count}`} />
          </>}
          {step === 4 && preview && <><Alert severity={preview.executable && !stale ? "info" : "warning"} sx={{ mb: 2 }}>{preview.executable && !stale ? "Bitte die Zusammenfassung prüfen. Erst „Import durchführen“ speichert die Änderungen." : "Konflikte sind offen oder die Vorschau muss erneuert werden. Zurückgehen, Entscheidungen prüfen oder betroffene Zeilen ausdrücklich überspringen."}</Alert>{summary(preview)}</>}
        </Box>
      </>}
    </DialogContent>
    <DialogActions>
      <Button disabled={busy} onClick={onClose}>{result ? "Schließen" : "Abbrechen"}</Button>
      {!result && <><Button disabled={busy || step === 0} onClick={() => setStep(v => v - 1)}>Zurück</Button>{step < 4 ? <Button variant="contained" disabled={busy || !doc} onClick={next}>Weiter</Button> : <Button variant="contained" disabled={busy || !preview?.executable || stale} onClick={execute}>Import durchführen</Button>}</>}
    </DialogActions>
    <Dialog open={detail !== null} onClose={() => setDetail(null)} fullWidth maxWidth="md"><DialogTitle>Personendaten vergleichen</DialogTitle><DialogContent>
      {!detailRow?.decision.personId ? <Alert severity="info">Zuerst eine vorhandene Person auswählen.</Alert> : <Table size="small"><TableHead><TableRow><TableCell>Feld</TableCell><TableCell>Vorhandener Wert</TableCell><TableCell>Importwert</TableCell><TableCell>Übernehmen</TableCell></TableRow></TableHead><TableBody>{importFields.map(field => {
        const old = detailRow.candidates.find(c => c.id === detailRow.decision.personId)?.person[field], value = detailRow.input?.person?.[field];
        const differs = old !== value, nonempty = value !== null && value !== undefined && value !== "";
        const enabled = step === 2 && nonempty && differs && (detailRow.decision.action === "UPDATE" || detailRow.decision.action === "COMPLETE" && (old === null || old === undefined || old === ""));
        return <TableRow key={field} sx={{ bgcolor: differs ? "action.hover" : undefined }}><TableCell>{fieldNames[field]}</TableCell><TableCell>{text(old)}</TableCell><TableCell>{text(value)}</TableCell><TableCell><Checkbox inputProps={{ "aria-label": `${fieldNames[field]} übernehmen` }} disabled={!enabled} checked={enabled && (detailRow.decision.fields === null || detailRow.decision.fields.includes(field))} onChange={(_, checked) => changeDecision(detailRow.index, { fields: checked ? [...(detailRow.decision.fields ?? importFields), field] : (detailRow.decision.fields ?? importFields).filter(f => f !== field) })} /></TableCell></TableRow>;
      })}</TableBody></Table>}
      <Alert severity="info" sx={{ mt: 2 }}>Leere Importwerte löschen keine vorhandenen Werte. „Ergänzen“ füllt ausschließlich leere Felder.</Alert>
    </DialogContent><DialogActions><Button onClick={() => setDetail(null)}>Schließen</Button></DialogActions></Dialog>
  </Dialog>;
}
