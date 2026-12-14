import Kautionsbehandlung from "@/vermietung/components/buchung/Kautionsbehandlung";
import { hatKautionsdaten } from "@/vermietung/utils/kaution";
import { getMietobjekte } from "@/vermietung/api/mietobjektApi";
import type { Mietobjekt } from "@/vermietung/types/Mietobjekt";
import { BUCHUNGSSTATUS_LABELS, type Buchungsstatus } from "@/vermietung/enums/Buchungsstatus";
import ZahlungenAuswahl from "@/vermietung/components/buchung/ZahlungenAuswahl";
import { useEffect, useMemo, useState } from "react";
import { Accordion, AccordionDetails, AccordionSummary, Alert, Box, Button, Chip, Dialog, DialogActions, DialogContent, DialogTitle, Stack, TextField, Typography, Checkbox, FormControlLabel, MenuItem } from "@mui/material";
import AddIcon from "@mui/icons-material/Add";
import ArrowBackIcon from "@mui/icons-material/ArrowBack";
import ExpandMoreIcon from "@mui/icons-material/ExpandMore";
import { useLocation, useNavigate, useSearchParams } from "react-router-dom";
import { getBuchungFinanzen, erfasseFinanzbewegung } from "@/vermietung/api/finanzenApi";
import type { BuchungFinanzen, Finanzbewegungsart, Finanzkategorie } from "@/vermietung/types/Finanzen";
import { ErrorDialog } from "@/core/components/common/ErrorDialog";
import { mietpositionsDauerLabel } from "@/vermietung/utils/mietpreis";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";

const kategorien: { key: Finanzkategorie; label: string }[] = [
  { key: "ANZAHLUNG", label: "Anzahlung" }, { key: "KAUTION", label: "Kaution" },
  { key: "MIETE", label: "Miete" }, { key: "VERBRAUCHSKOSTEN", label: "Nebenkosten" },
];
const betragLabel = (v: number) => new Intl.NumberFormat("de-DE", { style: "currency", currency: "EUR" }).format(v || 0);
const zahlungssaldo = (row: BuchungFinanzen) => row.zahlungssaldo ?? row.saldo;
const datumLabel = (v?: string | null) => v ? new Intl.DateTimeFormat("de-DE").format(new Date(v)) : "–";
const offenNachBestaetigung = (status: string) => !["ANFRAGE", "ABGELEHNT", "STORNIERT"].includes(status);

function paidFor(row: BuchungFinanzen, category: Finanzkategorie) {
  return row.bewegungen.filter((b) => b.kategorie === category).reduce((total, b) => {
    if (b.art === "EINGANG") return total + b.betrag;
    if (b.art === "RUECKZAHLUNG") return total - b.betrag;
    return total + (category === "KAUTION" ? -b.betrag : b.betrag);
  }, 0);
}
function mietbewegungen(row: BuchungFinanzen) {
  return row.bewegungen.filter((b) => b.kategorie === "ANZAHLUNG" || b.kategorie === "MIETE");
}
function mietRueckzahlung(row: BuchungFinanzen) {
  return mietbewegungen(row)
    .filter((b) => b.art === "RUECKZAHLUNG")
    .reduce((sum, b) => sum + b.betrag, 0);
}
function mietUeberzahlungVorRueckzahlung(row: BuchungFinanzen) {
  const eingegangen = mietbewegungen(row)
    .filter((b) => b.art === "EINGANG")
    .reduce((sum, b) => sum + b.betrag, 0);
  const mietSollGesamt = soll(row, "ANZAHLUNG") + soll(row, "MIETE");
  return Math.max(0, eingegangen - mietSollGesamt);
}
function kautionAusMietRueckzahlung(row: BuchungFinanzen) {
  return row.abrechnungsjahr ? 0 : Math.max(0, mietRueckzahlung(row) - mietUeberzahlungVorRueckzahlung(row));
}
function rentPaid(row: BuchungFinanzen) {
  const eingegangen = mietbewegungen(row)
    .filter((b) => b.art === "EINGANG")
    .reduce((sum, b) => sum + b.betrag, 0);
  return Math.max(0, eingegangen - (row.abrechnungsjahr ? mietRueckzahlung(row) : Math.min(mietRueckzahlung(row), mietUeberzahlungVorRueckzahlung(row))));
}
function kautionEingegangen(row: BuchungFinanzen) {
  return row.bewegungen
    .filter((b) => b.kategorie === "KAUTION" && b.art === "EINGANG")
    .reduce((sum, b) => sum + b.betrag, 0);
}
function kautionVerrechnet(row: BuchungFinanzen) {
  return row.bewegungen
    .filter((b) => b.kategorie === "KAUTION" && b.art === "VERRECHNUNG")
    .reduce((sum, b) => sum + b.betrag, 0);
}
function stornoKautionVerfuegbar(row: BuchungFinanzen) {
  const cash=row.bewegungen.reduce((s,m)=>s+(m.art==="EINGANG"?m.betrag:m.art==="RUECKZAHLUNG"?-m.betrag:0),0);
  const kaution=row.bewegungen.filter(m=>m.kategorie==="KAUTION").reduce((s,m)=>s+(m.art==="EINGANG"?m.betrag:m.art==="RUECKZAHLUNG"?-m.betrag:0),0);
  return Math.max(0,Math.min(cash,kaution));
}
function kautionZurueckzuzahlen(row: BuchungFinanzen) {
  const rueckgezahlt = row.bewegungen
    .filter((b) => b.kategorie === "KAUTION" && b.art === "RUECKZAHLUNG")
    .reduce((sum, b) => sum + b.betrag, 0);
  return Math.max(0, kautionEingegangen(row) - (row.kautionEinbehalt ?? 0) - kautionVerrechnet(row) - rueckgezahlt - kautionAusMietRueckzahlung(row));
}
function advanceSoll(row: BuchungFinanzen) {
  return soll(row, "ANZAHLUNG");
}
function soll(row: BuchungFinanzen, category: Finanzkategorie) {
  if (!offenNachBestaetigung(row.buchungsstatus)) return 0;
  if (row.buchungsquelle === "AIRBNB" && (category === "KAUTION" || category === "ANZAHLUNG")) return 0;
  if (category === "ANZAHLUNG") return Math.min(row.anzahlungSoll, row.mieteSoll);
  if (category === "MIETE") return Math.max(0, row.mieteSoll - Math.min(row.anzahlungSoll, row.mieteSoll));
  return ({ KAUTION: row.kautionSoll, VERBRAUCHSKOSTEN: row.nebenkostenSoll })[category] || 0;
}
function erfasst(row: BuchungFinanzen, category: Finanzkategorie) {
  if (category === "ANZAHLUNG") return Math.min(advanceSoll(row), rentPaid(row));
  if (category === "MIETE") return Math.max(0, rentPaid(row) - advanceSoll(row));
  if (category === "KAUTION") return kautionEingegangen(row);
  return paidFor(row, category);
}
function offeneSumme(row: BuchungFinanzen, category: Finanzkategorie) {
  if (category === "ANZAHLUNG") return Math.max(0, soll(row, category) - rentPaid(row));
  if (category === "MIETE") return Math.max(0, soll(row, category) - Math.max(0, rentPaid(row) - advanceSoll(row)));
  const credited = category === "KAUTION"
    ? kautionEingegangen(row)
    : paidFor(row, category);
  return Math.max(0, soll(row, category) - credited);
}
function statusText(row: BuchungFinanzen) {
  if (row.buchungsstatus === "STORNIERT") return "Storniert";
  if ((row.offeneJahressalden?.length ?? 0) > 0 && Math.abs(row.saldo) < 0.005) return "Mietjahre offen";
  if (row.buchungsstatus === "ABRECHENBAR") return "Abrechenbar";
  if (row.buchungsstatus === "ABGESCHLOSSEN") return row.saldo > 0.005 ? "Abgerechnet · Betrag offen" : row.saldo < -0.005 ? "Abgerechnet · Erstattung offen" : "Abgerechnet · Ausgeglichen";
  const targets = kategorien.map((k) => soll(row, k.key)).filter((x) => x > 0);
  if (targets.length === 0) return row.buchungsstatus === "ANFRAGE" ? "Anfrage" : "Offen";
  const totalDue = targets.reduce((a, b) => a + b, 0);
  const totalPaid = kategorien.reduce((a, k) => a + Math.min(soll(row, k.key), Math.max(0, erfasst(row, k.key))), 0);
  if (totalPaid <= 0) return "Offen";
  if (totalPaid + 0.005 < totalDue) return "Angezahlt";
  return "Bezahlt";
}
const aktuellesJahr = () => new Intl.DateTimeFormat("de-DE", { year: "numeric", timeZone: "Europe/Berlin" }).format(new Date());
const buchungsjahr = (row: BuchungFinanzen) => row.abrechnungsjahr ? String(row.abrechnungsjahr) : row.anreise?.match(/^(\d{4})-/)?.[1];

const AbrechnungPage = () => {
  const [rows, setRows] = useState<BuchungFinanzen[]>([]);
  const location = useLocation();
  const navigate = useNavigate();
  const [searchParams, setSearchParams] = useSearchParams();
  const jahrParameter = searchParams.get("jahr");
  const jahr = jahrParameter === "ALLE" || /^\d{4}$/.test(jahrParameter ?? "") ? jahrParameter! : aktuellesJahr();
  const offeneZahlungen = searchParams.get("zahlungen") === "offen";
  const [suche, setSuche] = useState("");
  const [sortierung, setSortierung] = useState("anreiseAb");
  const nurOffenerSaldo = searchParams.get("saldo") === "offen";
  const objektParameter = searchParams.get("mietobjektId");
  const mietobjektId = /^\d+$/.test(objektParameter ?? "") && Number.isSafeInteger(Number(objektParameter)) && Number(objektParameter)>0 ? Number(objektParameter) : null;
  const statusParameter = searchParams.get("status");
  const status: Buchungsstatus | "ALLE" = Object.keys(BUCHUNGSSTATUS_LABELS).includes(statusParameter ?? "") && statusParameter!=="ANFRAGE" ? statusParameter as Buchungsstatus : "ALLE";
  const [mietobjekte, setMietobjekte] = useState<Mietobjekt[]>([]);
  const setFilter = (key: string, value: string | null) => {
    setSearchParams(current => {
      const next = new URLSearchParams(current);
      if (value === null) next.delete(key); else next.set(key, value);
      return next;
    }, { replace: true });
  };
  const markierteBuchungId = Number(searchParams.get("buchungId"));
  const navigationState = location.state as { returnTo?: string; returnToState?: unknown } | null;
  const [dialog, setDialog] = useState<{ row: BuchungFinanzen; category: Finanzkategorie } | null>(null);
  const [art, setArt] = useState<Finanzbewegungsart>("EINGANG");
  const [betrag, setBetrag] = useState("");
  const [datum, setDatum] = useState(new Date().toLocaleDateString("sv-SE"));
  const [bemerkung, setBemerkung] = useState("");
  const [error, setError] = useState<string | null>(null);
  const [saveError, setSaveError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [loading, setLoading] = useState(true);
  const laden = async () => setRows(await getBuchungFinanzen(offeneZahlungen));
  useEffect(() => {
    let aktiv = true;
    setLoading(true); setError(null);
    void Promise.all([getBuchungFinanzen(offeneZahlungen), getMietobjekte()]).then(([daten, objekte]) => {
      if (aktiv) { setRows(daten); setMietobjekte(objekte); }
    }).catch((e: unknown) => { if (aktiv) setError(getApiErrorMessage(e)); }).finally(() => { if (aktiv) setLoading(false); });
    return () => { aktiv = false; };
  }, [offeneZahlungen]);
  const jahre = useMemo(() => [...new Set([aktuellesJahr(), ...(jahr !== "ALLE" ? [jahr] : []),
    ...rows.map(buchungsjahr).filter((value): value is string => !!value)])].sort((a,b) => b.localeCompare(a)), [rows, jahr]);
  const sortiert = useMemo(() => rows.filter(row =>
    (jahr === "ALLE" || buchungsjahr(row) === jahr) &&
    (!suche || `${row.buchungsnummer} ${row.mieter} ${row.mietobjekt}`.toLocaleLowerCase("de-DE").includes(suche.toLocaleLowerCase("de-DE"))) &&
    (!nurOffenerSaldo || Math.round(Math.abs(offeneZahlungen ? zahlungssaldo(row) : row.saldo) * 100) > 0 || (row.offeneJahressalden?.length ?? 0) > 0) &&
    (mietobjektId === null || row.mietobjektId === mietobjektId) &&
    (status === "ALLE" || row.buchungsstatus === status)
  ).sort((a,b) => sortierung === "betragAuf" ? Math.abs(zahlungssaldo(a))-Math.abs(zahlungssaldo(b)) : sortierung === "betragAb" ? Math.abs(zahlungssaldo(b))-Math.abs(zahlungssaldo(a)) : sortierung === "abreiseAuf" ? (a.abreise ?? "").localeCompare(b.abreise ?? "") : sortierung === "abreiseAb" ? (b.abreise ?? "").localeCompare(a.abreise ?? "") : (b.anreise ?? "").localeCompare(a.anreise ?? "")), [rows, jahr, nurOffenerSaldo, mietobjektId, status, suche, sortierung, offeneZahlungen]);
  const markierteBuchungAusgeblendet = rows.some(row => row.buchungId === markierteBuchungId) &&
    !sortiert.some(row => row.buchungId === markierteBuchungId);
  useEffect(() => {
    if (!Number.isFinite(markierteBuchungId) || markierteBuchungId <= 0 || sortiert.length === 0) return;
    document.getElementById(`finanz-buchung-${markierteBuchungId}`)?.scrollIntoView({ behavior: "smooth", block: "center" });
  }, [markierteBuchungId, sortiert]);
  const openDialog = (row: BuchungFinanzen, category: Finanzkategorie, type: Finanzbewegungsart) => {
    const vorschlag = type === "VERRECHNUNG" && row.verbrauchVorschauVollstaendig
      ? Math.min(Math.max(0, paidFor(row, "KAUTION")), Math.max(0, offeneSumme(row, "VERBRAUCHSKOSTEN")))
      : type === "RUECKZAHLUNG" && category === "KAUTION"
        ? row.buchungsstatus === "STORNIERT" ? stornoKautionVerfuegbar(row) : kautionZurueckzuzahlen(row)
        : 0;
    setDialog({row,category}); setArt(type); setBetrag(vorschlag > 0 ? vorschlag.toFixed(2) : ""); setBemerkung(""); setDatum(new Date().toLocaleDateString("sv-SE")); setSaveError(null);
  };
  const save = async () => {
    if (!dialog) return;
    setSaving(true); setSaveError(null);
    try {
      const saved = await erfasseFinanzbewegung(dialog.row.buchungId, { kategorie: dialog.category, art, betrag: Number(betrag), datum, bemerkung });
      setRows(current => current.flatMap(row => row.buchungId !== saved.buchungId ? [row] : offeneZahlungen && zahlungssaldo(saved) === 0 ? [] : [saved]));
      setDialog(null);
    } catch (e: unknown) { setSaveError(getApiErrorMessage(e)); }
    finally { setSaving(false); }
  };
  return <Box sx={{ p: 3 }}>
    <Stack direction={{ xs: "column", sm: "row" }} justifyContent="space-between" alignItems={{ xs: "stretch", sm: "center" }} spacing={1} sx={{ mb: 1 }}>
      <Typography variant="h4">Abrechnung Vermietung</Typography>
      {navigationState?.returnTo && (
        <Button
          variant="outlined"
          startIcon={<ArrowBackIcon />}
          onClick={() => navigate(navigationState.returnTo!, { state: navigationState.returnToState ?? null })}
        >
          {navigationState.returnTo?.includes("finanz-dashboard") ? "Zurück zum Finanz-Dashboard" : "Zurück zur Buchung"}
        </Button>
      )}
    </Stack>
    <Typography color="text.secondary" sx={{ mb: 2 }}>Zahlungseingänge, Rückzahlungen und offene Beträge je Buchung. Anzahlung und Kaution werden bei bestätigten Direktbuchungen als angefragt ausgewiesen.</Typography>
    <Box sx={{ display:"flex", flexWrap:"wrap", gap:2, alignItems:"center", mb:2 }}>
      <TextField select size="small" label="Mietobjekt" slotProps={{select:{displayEmpty:true},inputLabel:{shrink:true}}} value={mietobjektId === null ? "" : String(mietobjektId)}
        onChange={event => setFilter("mietobjektId", event.target.value || null)} sx={{ width:{xs:"100%",sm:240} }}>
        <MenuItem value="">Alle Mietobjekte</MenuItem>
        {mietobjektId!==null && !mietobjekte.some(o=>o.id===mietobjektId) && <MenuItem value={String(mietobjektId)}>Mietobjekt #{mietobjektId}</MenuItem>}
        {mietobjekte.map(objekt=><MenuItem key={objekt.id} value={String(objekt.id)}>{objekt.bezeichnung}</MenuItem>)}
      </TextField>
      <TextField select size="small" label="Jahr" value={jahr}
        onChange={event => setFilter("jahr", event.target.value)} sx={{ width:{xs:"100%",sm:150} }}>
        <MenuItem value="ALLE">Alle Jahre</MenuItem>
        {jahre.map(value => <MenuItem key={value} value={value}>{value}</MenuItem>)}
      </TextField>
      <TextField select size="small" label="Status" value={status}
        onChange={event => setFilter("status", event.target.value === "ALLE" ? null : event.target.value)} sx={{width:{xs:"100%",sm:230}}}>
        <MenuItem value="ALLE">Alle Buchungen</MenuItem>
        {Object.entries(BUCHUNGSSTATUS_LABELS).filter(([value])=>value!=="ANFRAGE").map(([value,label])=><MenuItem key={value} value={value}>{label}</MenuItem>)}
      </TextField>
      <FormControlLabel control={<Checkbox checked={offeneZahlungen} onChange={(_, checked) => {
        setSearchParams(current => { const next = new URLSearchParams(current); if(checked){next.set("zahlungen","offen");next.set("jahr","ALLE");next.delete("status");}else next.delete("zahlungen");return next; }, { replace:true });
      }}/>} label="Offene Zahlungen" />
      <TextField size="small" label="Buchung oder Mieter suchen" value={suche} onChange={e => setSuche(e.target.value)} sx={{width:{xs:"100%",sm:240}}}/>
      <TextField select size="small" label="Sortieren" value={sortierung} onChange={e => setSortierung(e.target.value)} sx={{width:{xs:"100%",sm:240}}}>
        <MenuItem value="anreiseAb">Anreise absteigend</MenuItem><MenuItem value="abreiseAuf">Mietende aufsteigend</MenuItem><MenuItem value="abreiseAb">Mietende absteigend</MenuItem><MenuItem value="betragAuf">Offener Betrag aufsteigend</MenuItem><MenuItem value="betragAb">Offener Betrag absteigend</MenuItem>
      </TextField>
      <FormControlLabel control={<Checkbox checked={nurOffenerSaldo}
        onChange={(_, checked) => setFilter("saldo", checked ? "offen" : null)} />} label="Nur nicht ausgeglichener Saldo" />
    </Box>
    <Typography variant="body2" color="text.secondary" sx={{ mb: 2 }}>
      {loading ? "Abrechnungen werden geladen …" : `${sortiert.length} von ${rows.length} Buchungen`}
      {offeneZahlungen && " · Nur Buchungen nach Mietende mit noch auszugleichendem Betrag."}
      {nurOffenerSaldo && " · Einschließlich offener Rückzahlungen (negativer Saldo)."}
    </Typography>
    {markierteBuchungAusgeblendet && <Alert severity="info" sx={{ mb: 2 }} action={<Button onClick={() => {
      setSearchParams(current => {
        const next = new URLSearchParams(current);
        next.set("jahr", buchungsjahr(rows.find(row => row.buchungId === markierteBuchungId)!) ?? "ALLE");
        next.delete("zahlungen"); next.delete("saldo"); next.delete("status"); next.delete("mietobjektId");
        return next;
      }, { replace: true });
    }}>Buchung anzeigen</Button>}>Die aufgerufene Buchung ist durch die aktuellen Filter ausgeblendet.</Alert>}
    <Stack spacing={2}>
      {sortiert.map((row) => <Accordion id={`finanz-buchung-${row.buchungId}`} key={row.buchungId} defaultExpanded={row.buchungId === markierteBuchungId} sx={{backgroundColor: row.buchungsquelle === "AIRBNB" ? "#FFF3E0" : undefined,
        ...(row.buchungsquelle === "AIRBNB" ? {
          "& .MuiAccordionSummary-root, & .MuiAccordionSummary-root:hover, & .MuiAccordionSummary-root.Mui-expanded": {
            backgroundColor: "#FFF3E0",
          },
        } : {}), border: 1, borderColor: row.buchungId === markierteBuchungId ? "primary.main" : "divider", borderWidth: row.buchungId === markierteBuchungId ? 2 : 1, borderRadius: "4px !important", "&:before": {display: "none"}}}>
        <AccordionSummary expandIcon={<ExpandMoreIcon />} sx={{ "& .MuiAccordionSummary-content": { minWidth: 0 } }}>
          <Stack direction={{xs:"column",md:"row"}} justifyContent="space-between" alignItems={{xs:"flex-start",md:"center"}} spacing={1} sx={{width:"100%",pr:1,minWidth:0,overflowWrap:"anywhere"}}>
            <Box>
              <Typography variant="h6">{row.buchungsnummer} · {datumLabel(row.anreise)} bis {row.unbefristet ? "unbegrenzt" : datumLabel(row.abreise)}</Typography>
              {(row.offeneJahressalden?.length ?? 0) > 0 && <Typography variant="body2" color="warning.main">Nicht ausgeglichene Mietjahre: {row.offeneJahressalden!.map(j => j.jahr).join(", ")}</Typography>}
              <Typography color="text.secondary">{row.mieter || "ohne Mieter"} · {row.mietobjekt} · {row.buchungsquelle === "AIRBNB" ? "Airbnb" : "Direkt"}</Typography>
            </Box>
            <Stack direction={{xs:"column",sm:"row"}} alignItems={{xs:"flex-start",sm:"center"}} spacing={1} sx={{minWidth:0,maxWidth:"100%"}}>
              <Box sx={{textAlign:{xs:"left",md:"right"}}}>
                <Typography variant="caption" color="text.secondary">{row.buchungsstatus === "STORNIERT" ? "Einbehalt" : `Umsatz${row.abrechnungsjahr ? ` ${row.abrechnungsjahr}` : ""}`}</Typography>
                <Typography fontWeight={700}>{betragLabel(row.buchungsstatus === "STORNIERT" ? row.stornoEinbehalt ?? 0 : row.abrechnungGesamt)}</Typography>
              </Box>
              {offeneZahlungen && <Box><Typography fontWeight={700}>{zahlungssaldo(row)<0?"Rückzahlung":"Restzahlung"}: {betragLabel(Math.abs(zahlungssaldo(row)))}</Typography><Typography variant="body2">{row.zahlungsstatus ?? "Offen"}</Typography></Box>}
              <Chip label={statusText(row)} color={statusText(row) === "Abgerechnet · Ausgeglichen" ? "success" : statusText(row).includes("offen") ? "warning" : statusText(row) === "Angezahlt" ? "info" : "default"} />
            </Stack>
          </Stack>
        </AccordionSummary>
        <AccordionDetails>
        {row.abrechnungsjahr && <Alert severity="info" sx={{mb:2}}>Jahresmiete {row.abrechnungsjahr}: Bei ausgeglichenem Saldo wird die Jahresperiode automatisch abgeschlossen. Bei unbefristeten Jahresmieten beginnt im nächsten Kalenderjahr ein neuer offener Jahressaldo.</Alert>}
          <Stack direction="row" justifyContent="flex-end" sx={{mb:1}}>
            <Button size="small" onClick={() => {
              const params = new URLSearchParams(location.search);
              params.set("buchungId", String(row.buchungId));
              navigate(`/vermietung/buchung?buchungId=${row.buchungId}`, { state: { returnTo: `${location.pathname}?${params.toString()}` } });
            }}>Buchung öffnen</Button>
          </Stack>
        {(() => {
          const saldo = offeneZahlungen ? zahlungssaldo(row) : row.saldo;
          const abgerechnet = row.buchungsstatus === "ABGESCHLOSSEN";
          const saldoText = saldo > 0
            ? `Der Mieter muss noch ${betragLabel(saldo)} nachzahlen.`
            : saldo < 0
              ? `An den Mieter sind ${betragLabel(Math.abs(saldo))} zurückzuzahlen.`
              : "Ausgeglichen.";
          return (
            <Alert severity={saldo > 0 ? "warning" : "success"} sx={{mb:2}}>
              <Typography fontWeight={700}>{row.buchungsstatus === "STORNIERT" ? "Stornosaldo" : abgerechnet ? "Endsaldo" : "Vorläufiger Saldo"}{row.abrechnungsjahr ? ` · ${row.abrechnungsjahr}` : ""}</Typography>
              <Typography>{saldoText}</Typography>
              {!abgerechnet && row.buchungsstatus !== "STORNIERT" && <Typography variant="body2" color="text.secondary">Der Betrag kann sich bis zum Abschluss der Buchung noch ändern.</Typography>}
            </Alert>
          );
        })()}
        {(row.offeneJahressalden?.length ?? 0) > 0 && <Alert severity="warning" sx={{ mb: 2 }}>
          <Typography fontWeight={700}>Nicht ausgeglichene Mietjahre</Typography>
          {row.offeneJahressalden!.map(j => <Typography key={j.jahr}>{j.jahr}: {betragLabel(Math.abs(j.saldo))} {j.saldo > 0 ? "offen" : "zurückzuzahlen"}</Typography>)}
          <Typography variant="body2" color="text.secondary">Jedes Jahr wird separat verrechnet. Die Beträge werden nicht in den aktuellen Jahressaldo übertragen.</Typography>
        </Alert>}
        {row.buchungsstatus === "STORNIERT" ? <Stack spacing={1}>
          <Alert severity="info">Einbehalt ohne erstattbare Kaution: {betragLabel(row.stornoEinbehalt ?? 0)}. Eine gezahlte Kaution wird auch bei kurzfristiger Stornierung erstattet. Die Stornierungsnachricht bucht keine Überweisung. Tatsächlich ausgeführte Erstattungen hier erfassen.</Alert>
          {kategorien.map(category => { const verfuegbar = category.key === "KAUTION" ? stornoKautionVerfuegbar(row) : paidFor(row, category.key); return verfuegbar > 0 ? <Stack key={category.key} direction="row" spacing={1} alignItems="center"><Typography>{category.label}: {betragLabel(verfuegbar)} verbleibend</Typography>{(!(row.stornoEinbehalt ?? 0) || category.key === "KAUTION") && <Button onClick={() => openDialog(row, category.key, "RUECKZAHLUNG")}>Ausgeführte Rückzahlung erfassen</Button>}</Stack> : null; })}
        </Stack> : <Stack spacing={1}>
          {kategorien.map((category) => {
            const due=soll(row,category.key);
            const paid=category.key === "KAUTION" ? kautionEingegangen(row) : erfasst(row,category.key);
            const balance=category.key === "KAUTION" ? kautionZurueckzuzahlen(row) : offeneSumme(row,category.key);
            if (due===0 && paid===0 && !(category.key === "MIETE" && row.mietkosten.length > 0)) return null;
            return <Box key={category.key} sx={{display:"grid",gridTemplateColumns:{xs:"minmax(0,1fr) minmax(0,1fr)",md:"minmax(0,1.2fr) minmax(0,1fr) minmax(0,1fr) minmax(0,1fr) 280px"},alignItems:"center",gap:1,borderTop:1,borderColor:"divider",pt:1}}>
              <Typography>{category.key === "MIETE" && advanceSoll(row) > 0 ? "Restmiete" : category.label}{(category.key==="ANZAHLUNG" || category.key==="KAUTION") && due>0 ? " · angefragt" : ""}</Typography>
              <Box sx={{display:"flex",justifyContent:"flex-start",alignItems:"baseline",flexWrap:"wrap",columnGap:1,rowGap:0,minWidth:0}}>
                <Typography variant="body2">Soll:</Typography>
                <Typography variant="body2" sx={{textAlign:"right",whiteSpace:"nowrap",fontVariantNumeric:"tabular-nums"}}>{betragLabel(due)}</Typography>
              </Box>
              <Box sx={{display:"flex",justifyContent:"flex-start",alignItems:"baseline",flexWrap:"wrap",columnGap:1,rowGap:0,minWidth:0}}>
                <Typography variant="body2">Eingang:</Typography>
                <Typography variant="body2" sx={{textAlign:"right",whiteSpace:"nowrap",fontVariantNumeric:"tabular-nums"}}>{betragLabel(paid)}</Typography>
              </Box>
              <Box sx={{display:"flex",justifyContent:"flex-start",alignItems:"baseline",flexWrap:"wrap",columnGap:1,rowGap:0,minWidth:0}}>
                <Typography variant="body2" fontWeight={600}>{category.key === "KAUTION" ? "Zurückzuzahlen:" : "Offen:"}</Typography>
                <Typography variant="body2" fontWeight={600} sx={{textAlign:"right",whiteSpace:"nowrap",fontVariantNumeric:"tabular-nums"}}>{betragLabel(balance)}</Typography>
              </Box>
              <Stack direction="row" spacing={.5} sx={{gridColumn:{xs:"1 / -1",md:"auto"}}}>
                <Button size="small" startIcon={<AddIcon/>} onClick={()=>openDialog(row,category.key,"EINGANG")}>Eingang</Button>
                {category.key === "KAUTION" && <>
                  {kautionZurueckzuzahlen(row) > 0 && <Button size="small" onClick={()=>openDialog(row,category.key,"RUECKZAHLUNG")}>Rückzahlen</Button>}
                  {! ["VOLLSTAENDIG_ZURUECKZAHLEN","VOLLSTAENDIG_EINBEHALTEN"].includes(row.kautionsabrechnung?.behandlung ?? "") && paidFor(row, "KAUTION") - (row.kautionEinbehalt ?? 0) > 0 && offeneSumme(row, "VERBRAUCHSKOSTEN") > 0 && <Button size="small" onClick={()=>openDialog(row,category.key,"VERRECHNUNG")}>Verrechnen</Button>}
                </>}
                {category.key !== "KAUTION" && paid > 0 && <Button size="small" onClick={()=>openDialog(row,category.key,"RUECKZAHLUNG")}>Rückzahlen</Button>}
              </Stack>
              {category.key === "KAUTION" && <Typography variant="body2" color="text.secondary" sx={{gridColumn:"1 / -1"}}>
                Noch vom Mieter offen: {betragLabel(offeneSumme(row, "KAUTION"))} · Mit Nebenkosten verrechnet: {betragLabel(kautionVerrechnet(row))}{kautionAusMietRueckzahlung(row) > 0 ? ` · Durch Mietrückzahlung erledigt: ${betragLabel(kautionAusMietRueckzahlung(row))}` : ""}
              </Typography>}
              {category.key === "MIETE" && row.mietkosten.length > 0 && <Box sx={{gridColumn:"1 / -1",pl:1,borderLeft:2,borderColor:"divider"}}>
                {row.mietkosten.map((item,index)=><Typography key={index} variant="body2" color="text.secondary">
                  {item.bezeichnung}: {item.anzahl} × {mietpositionsDauerLabel(item.berechnungsart, item.abrechnungseinheiten ?? 1, row.anreise, row.abreise, row.unbefristet) ? `${mietpositionsDauerLabel(item.berechnungsart, item.abrechnungseinheiten ?? 1, row.anreise, row.abreise, row.unbefristet)} × ` : ""}{betragLabel(item.einzelpreis)} = {betragLabel(item.gesamtbetrag)}
                </Typography>)}
                {row.mietrabatt > 0 && <Typography variant="body2" color="text.secondary">Buchungsrabatt: −{betragLabel(row.mietrabatt)}</Typography>}
                <Typography variant="body2" color="text.secondary">Mietkosten gesamt: {betragLabel(row.mieteSoll)} · Anzahlung {betragLabel(advanceSoll(row))} wird angerechnet.</Typography>
              </Box>}
            </Box>;
          })}
        </Stack>}
        {row.buchungsquelle === "DIREKT" && ["ABRECHENBAR","ABGESCHLOSSEN"].includes(row.buchungsstatus) && hatKautionsdaten(row) && <Kautionsbehandlung key={`${row.buchungId}-${row.kautionsabrechnung?.revision}`} row={row} onChanged={laden}/>}
        {row.buchungsstatus !== "STORNIERT" && row.extraReinigungBetrag != null && <Box sx={{mt:2}}>
          <Typography fontWeight={600}>Extra-Reinigung: {betragLabel(row.extraReinigungBetrag)}</Typography>
          <Typography variant="body2">Für Zahlung und Kautionsverrechnung im Soll der Nebenkosten enthalten.</Typography>
        </Box>}
        {row.buchungsstatus !== "STORNIERT" && row.entschaedigungen.length > 0 && <Box sx={{mt:2}}>
          <Typography variant="h6">Entschädigung</Typography>
          {row.entschaedigungen.map((p,i)=><Typography key={p.id??i} sx={{overflowWrap:'anywhere'}}>{p.anzahl} × {p.bezeichnung} · {p.anlass==='VERLUST'?'Verlust':'Beschädigung'} · {betragLabel(p.einzelpreis)} = {betragLabel(p.gesamtbetrag??0)}</Typography>)}
          <Typography fontWeight={600}>Entschädigung gesamt: {betragLabel(row.entschaedigungSoll)}</Typography>
          <Typography variant="body2">Für Zahlung und Kautionsverrechnung im Soll der Nebenkosten enthalten.</Typography>
        </Box>}
        {(row.zahlungshistorie ?? row.bewegungen).length > 0 && <ZahlungenAuswahl row={{...row, bewegungen: row.zahlungshistorie ?? row.bewegungen}} onChanged={laden}/>}
        </AccordionDetails></Accordion>)}
      {!loading && !error && sortiert.length === 0 && <Alert severity="info">{rows.length === 0 ? "Es gibt noch keine Buchungen." : "Keine Buchungen für die gewählten Filter gefunden."}</Alert>}
    </Stack>
    <Dialog open={!!dialog} onClose={()=>!saving&&setDialog(null)} fullWidth maxWidth="sm">
      <DialogTitle>{art==="EINGANG"?"Zahlungseingang erfassen":art==="RUECKZAHLUNG"?"Rückzahlung erfassen":"Kaution mit Nebenkosten verrechnen"}</DialogTitle>
      <DialogContent><Stack spacing={2} sx={{pt:1}}>
        <Typography>{dialog?.row.buchungsnummer} · {dialog?.row.mieter} · {kategorien.find(k=>k.key===dialog?.category)?.label}</Typography>
        <TextField select label="Zahlungsposition" value={dialog?.category??"MIETE"} disabled={saving} onChange={e=>setDialog(current=>current?{...current,category:e.target.value as Finanzkategorie}:null)}>{kategorien.filter(k=>k.key!=="KAUTION" || !!dialog && hatKautionsdaten(dialog.row)).map(k=><MenuItem key={k.key} value={k.key}>{k.label}</MenuItem>)}</TextField>
        <TextField select label="Bewegung" value={art} disabled={saving} onChange={e=>setArt(e.target.value as Finanzbewegungsart)}><MenuItem value="EINGANG">Zahlungseingang</MenuItem><MenuItem value="RUECKZAHLUNG">Ausgeführte Rückzahlung</MenuItem><MenuItem value="VERRECHNUNG">Kautionsverrechnung</MenuItem></TextField>
        {art === "EINGANG" && dialog && ["MIETE", "VERBRAUCHSKOSTEN"].includes(dialog.category) && !["STORNIERT", "ABGELEHNT"].includes(dialog.row.buchungsstatus) &&
          <Alert severity="info">Der Eingang deckt zuerst die offene Miete, danach offene Nebenkosten. Der Betrag wird bei Bedarf in zwei Zahlungspositionen aufgeteilt. Ein Überschuss bleibt als Mietguthaben erhalten.</Alert>}
        <TextField
          label="Betrag (€)"
          type="number"
          value={betrag}
          onChange={(e)=>setBetrag(e.target.value)}
          inputProps={{min:0.01,step:"0.01"}}
          helperText={art === "VERRECHNUNG" && dialog?.row.verbrauchVorschauVollstaendig
            ? `Vorschlag: ${betragLabel(Math.min(Math.max(0, paidFor(dialog.row, "KAUTION")), Math.max(0, offeneSumme(dialog.row, "VERBRAUCHSKOSTEN"))))} (offene Nebenkosten einschließlich Extra-Reinigung und Entschädigungen, höchstens Kautionssaldo)`
            : undefined}
          required
        />
        {art === "VERRECHNUNG" && dialog && !dialog.row.verbrauchVorschauVollstaendig && (
          <Alert severity="warning">Die Verbrauchskosten-Vorschau ist noch unvollständig. Bitte prüfe die Verbrauchskosten, bevor du einen Verrechnungsbetrag einträgst.</Alert>
        )}
        <TextField label="Datum" type="date" value={datum} onChange={(e)=>setDatum(e.target.value)} InputLabelProps={{shrink:true}} required />
        <TextField label="Bemerkung" value={bemerkung} onChange={(e)=>setBemerkung(e.target.value)} multiline minRows={2} />
        {saveError && <Alert severity="error">{saveError}</Alert>}
      </Stack></DialogContent>
      <DialogActions><Button onClick={()=>setDialog(null)} disabled={saving}>Abbrechen</Button><Button onClick={()=>void save()} disabled={saving || Number(betrag)<=0 || !datum} variant="contained">Speichern</Button></DialogActions>
    </Dialog>
    <ErrorDialog open={!!error} message={error ?? ""} onClose={()=>setError(null)} />
  </Box>;
};
export default AbrechnungPage;
