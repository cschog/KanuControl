import { useEffect, useRef, useState } from "react";
import axios from "axios";
import { Accordion, AccordionDetails, AccordionSummary, Alert, Button, CircularProgress, Stack, Typography } from "@mui/material";
import ExpandMoreIcon from "@mui/icons-material/ExpandMore";
import UploadFileIcon from "@mui/icons-material/UploadFile";
import BlobPdfVorschau from "@/core/components/common/BlobPdfVorschau";
import { confirmDialog } from "@/core/components/common/applicationDialogs";
import { deleteProgramm, getProgramm, getProgrammPdf, uploadProgramm, ProgrammInfo } from "@/kjfp/api/services/veranstaltungProgrammApi";

async function errorMessage(error: unknown): Promise<string> {
  if (axios.isAxiosError(error)) {
    let data = error.response?.data;
    if (data instanceof Blob) { try { data = JSON.parse(await data.text()); } catch { /* generic message below */ } }
    if (typeof data?.message === "string") return data.message;
  }
  return "Das Programm-PDF konnte nicht verarbeitet werden. Bitte erneut versuchen.";
}

export default function VeranstaltungProgrammPanel({ veranstaltungId, disabled = false }: { veranstaltungId: number; disabled?: boolean }) {
  const [open, setOpen] = useState(false);
  const [info, setInfo] = useState<ProgrammInfo | null>(null);
  const [pdf, setPdf] = useState<Blob | null>(null);
  const [loaded, setLoaded] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");
  const [refresh, setRefresh] = useState(0);
  const input = useRef<HTMLInputElement>(null);
  const panel = useRef<HTMLDivElement>(null);
  // The parent keys this panel by event ID. No preview/file selection leaks to another event.
  useEffect(() => {
    if (!open) return;
    const controller = new AbortController();
    setBusy(true); setLoaded(false); setError(""); setPdf(null); setInfo(null);
    (async () => {
      try {
        const meta = await getProgramm(veranstaltungId, controller.signal);
        if (controller.signal.aborted) return;
        setInfo(meta); setLoaded(true);
        if (meta) {
          const blob = await getProgrammPdf(veranstaltungId, meta.version, controller.signal);
          if (!controller.signal.aborted) setPdf(blob);
        }
      } catch (e) { if (!controller.signal.aborted) setError(await errorMessage(e)); }
      finally { if (!controller.signal.aborted) setBusy(false); }
    })();
    return () => controller.abort();
  }, [open, refresh, veranstaltungId]);

  const upload = async (file?: File) => {
    if (!file || busy || disabled || !loaded) return;
    if (file.size === 0 || file.size > 10 * 1024 * 1024 || !file.name.toLowerCase().endsWith(".pdf")) {
      setError("Bitte eine PDF-Datei mit höchstens 10 MB und mindestens einer Seite auswählen."); return;
    }
    setBusy(true); setError("");
    try {
      if (info && !await confirmDialog(`Soll „${info.dateiname}“ durch „${file.name}“ ersetzt werden?`, { title: "Programm-PDF ersetzen", confirmLabel: "Ersetzen" })) return;
      await uploadProgramm(veranstaltungId, file, info?.version);
      setRefresh(n => n + 1);
    } catch (e) { setError(await errorMessage(e)); }
    finally { setBusy(false); }
  };
  const remove = async () => {
    if (!info || busy || disabled) return;
    setBusy(true); setError("");
    try {
      if (!await confirmDialog(`Soll „${info.dateiname}“ entfernt werden? Die PDF wird dann nicht mehr an die Abrechnung angehängt.`, { title: "Programm-PDF entfernen", confirmLabel: "Entfernen", destructive: true })) return;
      await deleteProgramm(veranstaltungId, info.version);
      setPdf(null); setInfo(null);
    } catch (e) { setError(await errorMessage(e)); }
    finally { setBusy(false); }
  };
  return <Accordion ref={panel} sx={{ scrollMarginTop: 16 }} slotProps={{ transition: { onEntered: () => panel.current?.scrollIntoView({ block: "start", behavior: window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "instant" : "smooth" }) } }} expanded={open} onChange={(_, expanded) => { if (!busy) setOpen(expanded); }}>
    <AccordionSummary expandIcon={<ExpandMoreIcon />}><Typography>Abschlussbericht / Programm (PDF)</Typography></AccordionSummary>
    <AccordionDetails><Stack spacing={2} sx={{ minWidth: 0 }}>
      <Typography variant="body2">Das endgültige Programm bzw. der Abschlussbericht wird als PDF gespeichert und automatisch hinten an die PDF-Abrechnung angehängt. Der Programmentwurf für die Anmeldung bleibt separat.</Typography>
      {disabled && <Alert severity="info">Die Programm-PDF ist in dieser Ansicht schreibgeschützt.</Alert>}
      {error && <Alert severity="error">{error}</Alert>}
      {busy && <Stack direction="row" spacing={1} alignItems="center" role="status"><CircularProgress size={20} /><Typography>Programm-PDF wird verarbeitet …</Typography></Stack>}
      {loaded && !info && !busy && <Typography color="text.secondary">Noch kein Programm-PDF vorhanden.</Typography>}
      {info && <Typography sx={{ overflowWrap: "anywhere" }}>{info.dateiname} · {info.seiten} {info.seiten === 1 ? "Seite" : "Seiten"} · {info.dateigroesse < 1024 * 1024 ? `${Math.max(1, Math.ceil(info.dateigroesse / 1024))} KB` : `${(info.dateigroesse / 1024 / 1024).toLocaleString("de-DE", { maximumFractionDigits: 2 })} MB`}</Typography>}
      <Stack direction="row" spacing={1} useFlexGap flexWrap="wrap">
        <input ref={input} type="file" accept=".pdf,application/pdf" hidden aria-label="Programm-PDF auswählen" onChange={e => { const file = e.target.files?.[0]; e.target.value = ""; void upload(file); }} />
        <Button variant="contained" startIcon={<UploadFileIcon />} disabled={busy || disabled || !loaded} onClick={() => input.current?.click()}>{info ? "Programm ersetzen" : "Programm hochladen"}</Button>
        {info && <Button color="error" disabled={busy || disabled} onClick={() => void remove()}>Programm entfernen</Button>}
        <Button disabled={busy} onClick={() => setRefresh(n => n + 1)}>Neu laden</Button>
      </Stack>
      <Typography variant="caption" color="text.secondary">Eine PDF pro Veranstaltung, höchstens 10 MB, ohne Passwortschutz. Änderungen an der PDF werden sofort gespeichert.</Typography>
      {pdf && info && <BlobPdfVorschau pdf={pdf} dateiname={info.dateiname} />}
    </Stack></AccordionDetails>
  </Accordion>;
}
