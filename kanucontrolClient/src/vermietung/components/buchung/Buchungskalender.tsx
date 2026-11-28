import { tagesanteil, sperrenAmTag, minutenLabel, type Sperrgruppe } from "@/vermietung/utils/kalenderBelegung";
import { getPufferKalender } from "@/vermietung/api/buchungspufferApi";
import { formatPersonName } from "@/core/utils/personName";
import { getSperrzeiten, type Sperrzeit } from "@/vermietung/api/sperrzeitApi";
import { getApiErrorMessage } from "@/kjfp/api/utils/apiError";
import { useEffect, useMemo, useRef, useState } from "react";
import {
  Alert,
  Box,
  Button,
  ButtonBase,
  Dialog, DialogTitle, DialogContent, DialogActions,
  Paper,
  Stack,
  Tooltip,
  Typography,
} from "@mui/material";
import ChevronLeftIcon from "@mui/icons-material/ChevronLeft";
import ChevronRightIcon from "@mui/icons-material/ChevronRight";
import TodayIcon from "@mui/icons-material/Today";
import dayjs, { type Dayjs } from "dayjs";
import "dayjs/locale/de";

import type { Buchung } from "@/vermietung/types/Buchung";

export interface KalenderZustand {
  monat: string;
  zeitraum: { start: string; ende: string | null } | null;
  position?: { scrollY: number; tag?: string; offset?: number };
}
interface Props {
  zustand?: KalenderZustand;
  onZustandChange?: (zustand: KalenderZustand) => void;
  objekte: { id: number; bezeichnung: string }[];
  buchungen: Buchung[];
  onSelect: (buchung: Buchung) => void;
  canCreateRange: boolean;
  onCreateRange: (anreiseDatum: string, abreiseDatum: string) => void;
}

const wochentage = ["Mo", "Di", "Mi", "Do", "Fr", "Sa", "So"];

type KalenderBuchung = Buchung & { status: Exclude<Buchung["status"], "ANFRAGE"> };

const statusLabel: Record<KalenderBuchung["status"], string> = {
  RESERVIERT: "Reserviert",
  BESTAETIGT: "Bestätigt",
  ABRECHENBAR: "Abrechenbar",
  ABGESCHLOSSEN: "Abgeschlossen",
  ABGELEHNT: "Abgelehnt",
  STORNIERT: "Storniert",
};

const belegungsFarbe = (status: KalenderBuchung["status"]) => status === "RESERVIERT" ? "#d9a51c" : "#bd4933";
function Belegungsbalken({ label, detail, von, bis, farbe, gesperrt, inaktiv, titel, onClick }: {
  label: string; detail?: string; von: number; bis: number; farbe: string; gesperrt?: boolean; inaktiv?: boolean; titel: string; onClick: () => void;
}) {
  return <Tooltip title={titel} arrow>
    <ButtonBase aria-label={titel} onKeyDown={event=>event.stopPropagation()} onClick={event => { event.stopPropagation(); onClick(); }}
      sx={{ display:'flex', flexDirection:'column', alignItems:'stretch', width:'100%', minWidth:0, textAlign:'left', borderRadius:0.5, py:0.25,
        '&:hover':{bgcolor:'action.hover'}, '&.Mui-focusVisible':{outline:'2px solid',outlineColor:'primary.main'} }}>
      <Typography variant="caption" component="span" sx={{fontWeight:600, overflow:'hidden', textOverflow:'ellipsis', whiteSpace:'nowrap', color:inaktiv?'text.disabled':'text.primary', textDecoration:inaktiv?'line-through':undefined}}>{label}</Typography>
      <Box aria-hidden="true" sx={{position:'relative',height:10,borderRadius:0.5,overflow:'hidden',border:'1px solid',borderColor:inaktiv?'divider':'#b8ccc3',bgcolor:inaktiv?'action.hover':'#e6f3ec'}}>
        {!inaktiv && <Box sx={{position:'absolute',top:0,bottom:0,left:`${von/1440*100}%`,width:`${(bis-von)/1440*100}%`,bgcolor:farbe,
          backgroundImage:gesperrt?'repeating-linear-gradient(135deg, #666 0 5px, #999 5px 10px)':undefined}}/>}
      </Box>
      <Typography variant="caption" component="span" sx={{color:'text.secondary',fontSize:'0.65rem',lineHeight:1.4,fontVariantNumeric:'tabular-nums'}}>
        {inaktiv ? `${detail} · keine Belegung` : `${minutenLabel(von)}–${minutenLabel(bis)}${detail?` · ${detail}`:''}`}
      </Typography>
    </ButtonBase>
  </Tooltip>;
}

export default function Buchungskalender({ objekte, buchungen, onSelect, canCreateRange, onCreateRange, zustand, onZustandChange }: Props) {
  const sichtbareBuchungen = useMemo(() => buchungen.filter((b): b is KalenderBuchung => b.status !== "ANFRAGE"), [buchungen]);
  const [sperren, setSperren] = useState<(Sperrzeit & { objektId: number })[]>([]);
  const [sperrenGeladen,setSperrenGeladen] = useState(false);
  const [sperrfehler, setSperrfehler] = useState<string | null>(null);
  const objektKey = objekte.map(o => o.id).sort((a, b) => a - b).join(",");
  useEffect(() => {
    let cancelled = false;
    setSperren([]); setSperrfehler(null); setSperrenGeladen(false);
    const ids = objektKey ? objektKey.split(",").map(Number) : [];
    Promise.all(ids.map(async id => (await Promise.all([getSperrzeiten(id),getPufferKalender(id)])).flat().map(s => ({ ...s, objektId: id }))))
      .then(data => { if (!cancelled) setSperren(data.flat()); })
      .catch((err: unknown) => { if (!cancelled) setSperrfehler(getApiErrorMessage(err, "Sperrzeiten konnten nicht geladen werden.")); })
      .finally(()=>{if(!cancelled)setSperrenGeladen(true);});
    return () => { cancelled = true; };
  }, [objektKey, buchungen]);
  const [sperrDetails,setSperrDetails] = useState<Sperrgruppe|null>(null);
  const tagesInhalt = (tag: Dayjs, tagBuchungen: KalenderBuchung[]) => {
    const datum=tag.format('YYYY-MM-DD');
    const gruppen=sperrenAmTag(sperren,datum);
    const buchungsZeilen=tagBuchungen.flatMap(buchung=>{
      const zeit=tagesanteil(buchung.anreise,buchung.unbefristet?'3000-12-31T00:00:00':buchung.abreise,datum);
      if(!zeit)return [];
      const name=formatPersonName(buchung.mieterName,buchung.mieterVorname,'first').trim();
      const inaktiv=buchung.status==='STORNIERT'||buchung.status==='ABGELEHNT';
      const titel=`Buchung ${buchung.buchungsnummer} · ${name} · ${statusLabel[buchung.status]} · ${buchung.mietobjektBezeichnung} · ${dayjs(buchung.anreise).format('DD.MM.YYYY HH:mm')} bis ${buchung.unbefristet?'unbefristet':dayjs(buchung.abreise).format('DD.MM.YYYY HH:mm')}`;
      return [{key:`buchung-${buchung.id}`,von:zeit.von,inhalt:<Belegungsbalken label={`${buchung.buchungsnummer} · ${name}${objekte.length>1?` · ${buchung.mietobjektBezeichnung}`:''}`} detail={inaktiv?statusLabel[buchung.status]:undefined} {...zeit} farbe={belegungsFarbe(buchung.status)} inaktiv={inaktiv} titel={titel} onClick={()=>{merkeZustand(tag);onSelect(buchung);}}/>}];
    });
    const sperrZeilen=gruppen.map((g,index)=>{
      const objekt=objekte.find(o=>o.id===g.objektId)?.bezeichnung??'Mietobjekt';
      const grund=g.quellen.length>1?`${g.quellen.length} Gründe`:g.quellen[0].grund;
      const titel=`${objekt}: Gesperrt ${minutenLabel(g.von)}–${minutenLabel(g.bis)} · ${g.quellen.map(q=>`${q.grund} (${dayjs(q.von).format('DD.MM. HH:mm')}–${dayjs(q.bis).format('DD.MM. HH:mm')})`).join(' · ')}`;
      return {key:`sperre-${g.objektId}-${index}`,von:g.von,inhalt:<Belegungsbalken label={objekte.length>1?`Gesperrt · ${objekt}`:'Gesperrt'} detail={grund} von={g.von} bis={g.bis} farbe="#777" gesperrt titel={titel} onClick={()=>setSperrDetails(g)}/>};
    });
    const zeilen=[...buchungsZeilen,...sperrZeilen].sort((a,b)=>a.von-b.von);
    return zeilen.length?zeilen.map(z=><Box key={z.key} sx={{minWidth:0}}>{z.inhalt}</Box>):<Typography variant="caption" color="text.disabled">Keine Belegung</Typography>;
  };
  const [monat, setMonat] = useState<Dayjs>(() => (zustand?.monat ? dayjs(zustand.monat+"-01") : dayjs()).locale("de").startOf("month"));
  const [zeitraum, setZeitraum] = useState<{ start: Dayjs; ende: Dayjs | null } | null>(()=>zustand?.zeitraum?{start:dayjs(zustand.zeitraum.start),ende:zustand.zeitraum.ende?dayjs(zustand.zeitraum.ende):null}:null);

  const kalenderRef=useRef<HTMLDivElement>(null);
  function scrollBereich(){
    let element=kalenderRef.current?.parentElement;
    while(element && element!==document.body){
      if(/auto|scroll/.test(getComputedStyle(element).overflowY))return element;
      element=element.parentElement;
    }
    return null;
  }
  const [rueckkehr] = useState(()=>zustand?.position);
  const wiederhergestellt = useRef(false);
  useEffect(()=>{
    if(!rueckkehr || !sperrenGeladen || wiederhergestellt.current)return;
    const frame=requestAnimationFrame(()=>{
      const tag=rueckkehr.tag ? Array.from(kalenderRef.current?.querySelectorAll<HTMLElement>('[data-kalendertag]')??[]).find(el=>el.dataset.kalendertag===rueckkehr.tag && el.getClientRects().length>0) : undefined;
      const bereich=scrollBereich();
      const top=tag && rueckkehr.offset!==undefined ? (bereich?.scrollTop??window.scrollY)+tag.getBoundingClientRect().top-rueckkehr.offset : rueckkehr.scrollY;
      (bereich??window).scrollTo({top,behavior:'instant'});wiederhergestellt.current=true;
    });
    return ()=>cancelAnimationFrame(frame);
  },[rueckkehr,sperrenGeladen]);
  function merkeZustand(tag?:Dayjs, neuerMonat=monat, neueAuswahl=zeitraum){
    const datum=tag?.format('YYYY-MM-DD');
    const element=datum ? Array.from(kalenderRef.current?.querySelectorAll<HTMLElement>('[data-kalendertag]')??[]).find(el=>el.dataset.kalendertag===datum && el.getClientRects().length>0) : undefined;
    onZustandChange?.({monat:neuerMonat.format('YYYY-MM'),zeitraum:neueAuswahl?{start:neueAuswahl.start.format('YYYY-MM-DD'),ende:neueAuswahl.ende?.format('YYYY-MM-DD')??null}:null,
      position:{scrollY:scrollBereich()?.scrollTop??window.scrollY,tag:datum,offset:element?.getBoundingClientRect().top}});
  }
  function wechselMonat(neuerMonat:Dayjs){setMonat(neuerMonat);merkeZustand(undefined,neuerMonat);}

  const waehleTag = (tag: Dayjs) => {
    const ausgewaehlterTag = tag.startOf("day");
    const auswahl = !zeitraum || zeitraum.ende ? {start:ausgewaehlterTag,ende:null}
      : ausgewaehlterTag.isBefore(zeitraum.start,'day') ? {start:ausgewaehlterTag,ende:zeitraum.start}
      : {...zeitraum,ende:ausgewaehlterTag};
    setZeitraum(auswahl);merkeZustand(tag,monat,auswahl);
  };

  const rangeIncludesDay = (tag: Dayjs) => Boolean(
    zeitraum && (
      tag.isSame(zeitraum.start, "day")
      || zeitraum.ende?.isSame(tag, "day")
      || (zeitraum.ende && tag.isAfter(zeitraum.start, "day") && tag.isBefore(zeitraum.ende, "day"))
    ),
  );

  const tage = useMemo(() => {
    const monatsanfang = monat.startOf("month");
    const versatz = (monatsanfang.day() + 6) % 7;
    const kalenderanfang = monatsanfang.subtract(versatz, "day");
    return Array.from({ length: Math.ceil((versatz + monat.daysInMonth()) / 7) * 7 }, (_, index) => kalenderanfang.add(index, "day"));
  }, [monat]);

  const mobileTage = useMemo(
    () => Array.from({ length: monat.daysInMonth() }, (_, index) => monat.date(index + 1)),
    [monat],
  );

  const buchungenNachTag = useMemo(() => {
    const ergebnis = new Map<string, KalenderBuchung[]>();

    for (const tag of tage) {
      const tagBuchungen = sichtbareBuchungen.filter((buchung) => {
        const anreise = dayjs(buchung.anreise);
        const abreise = dayjs(buchung.abreise);
        return (
          anreise.isBefore(tag.add(1,"day").startOf("day")) &&
          (buchung.unbefristet || abreise.isAfter(tag.startOf("day")))
        );
      });

      tagBuchungen.sort((a, b) => a.anreise.localeCompare(b.anreise));
      ergebnis.set(tag.format("YYYY-MM-DD"), tagBuchungen);
    }

    return ergebnis;
  }, [sichtbareBuchungen, tage]);


  return (
    <Box ref={kalenderRef}>
      {sperrfehler && <Alert severity="error" sx={{ mb: 2 }}>{sperrfehler}</Alert>}
      <Box
        sx={{
          display: "flex",
          flexDirection: { xs: "column", sm: "row" },
          alignItems: { xs: "stretch", sm: "center" },
          justifyContent: "space-between",
          gap: 2,
          flexWrap: "wrap",
          mb: 2,
        }}
      >
        <Typography variant="h6" textTransform="capitalize" fontWeight={600}>
          {monat.format("MMMM YYYY")}
        </Typography>

        <Stack direction={{ xs: "column", sm: "row" }} spacing={1}>
          <Button
            size="small"
            variant="contained"
            fullWidth
            disabled={!zeitraum?.ende || !canCreateRange}
            onClick={() => {
              if (zeitraum?.ende) {
                merkeZustand(zeitraum.start);
                onCreateRange(zeitraum.start.format("YYYY-MM-DD"), zeitraum.ende.format("YYYY-MM-DD"));
              }
            }}
          >
            <Box component="span" sx={{ display: { xs: "none", sm: "inline" } }}>Buchung für Zeitraum anlegen</Box>
            <Box component="span" sx={{ display: { xs: "inline", sm: "none" } }}>Buchung anlegen</Box>
          </Button>
          <Stack direction="row" spacing={1} justifyContent={{ xs: "space-between", sm: "flex-start" }}>
            <Button
              size="small"
              variant="outlined"
              startIcon={<TodayIcon />}
              onClick={() => wechselMonat(dayjs().locale("de").startOf("month"))}
            >
              Heute
            </Button>
            <Button
              size="small"
              variant="outlined"
              aria-label="Vorheriger Monat"
              onClick={() => wechselMonat(monat.subtract(1, "month"))}
            >
              <ChevronLeftIcon />
            </Button>
            <Button
              size="small"
              variant="outlined"
              aria-label="Nächster Monat"
              onClick={() => wechselMonat(monat.add(1, "month"))}
            >
              <ChevronRightIcon />
            </Button>
          </Stack>
        </Stack>
      </Box>

      <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
        {!zeitraum
          ? "Markiere den Beginn und das Ende durch zwei Klicks auf Kalendertage."
          : !zeitraum.ende
            ? `Beginn: ${zeitraum.start.format("DD.MM.YYYY")} – wähle jetzt den Endtag.`
            : `Ausgewählter Zeitraum: ${zeitraum.start.format("DD.MM.YYYY")} bis ${zeitraum.ende.format("DD.MM.YYYY")}.`}
        {!canCreateRange && " Für das Anlegen muss das aktive Mietobjekt im Filter ausgewählt sein."}
      </Typography>

      <Box sx={{ display: "flex", flexWrap: "wrap", gap: 1, mb: 1.5 }}>
        {[['Frei','#e6f3ec'],['Reserviert','#d9a51c'],['Belegt','#bd4933'],['Gesperrt','#777']].map(([label,farbe])=><Box key={label} sx={{display:'inline-flex',alignItems:'center',gap:0.5}}>
          <Box sx={{width:18,height:10,borderRadius:0.5,bgcolor:farbe,backgroundImage:label==='Gesperrt'?'repeating-linear-gradient(135deg, #666 0 5px, #999 5px 10px)':undefined}}/><Typography variant="caption">{label}</Typography>
        </Box>)}
      </Box>


      <Typography variant="body2" color="text.secondary" sx={{ mb: 1.5 }}>
        Balken zeigen die belegten Uhrzeiten von 00 bis 24 Uhr. Buchungen öffnen sich per Klick. Überlappende Sperren desselben Mietobjekts sind zusammengefasst; ein Klick zeigt alle Gründe. Stornierte und abgelehnte Buchungen belegen nicht.
      </Typography>

      <Stack spacing={1} sx={{ display: { xs: "flex", sm: "none" } }}>
        {mobileTage.map((tag) => {
          const tagBuchungen = buchungenNachTag.get(tag.format("YYYY-MM-DD")) ?? [];
          const ausgewaehlt = rangeIncludesDay(tag);
          const heute = tag.isSame(dayjs(), "day");

          return (
            <Paper
              key={tag.format("YYYY-MM-DD")}
              data-kalendertag={tag.format("YYYY-MM-DD")}
              variant="outlined"
              role="button"
              tabIndex={0}
              onClick={() => waehleTag(tag)}
              onKeyDown={(event) => {
                if (event.key === "Enter" || event.key === " ") {
                  event.preventDefault();
                  waehleTag(tag);
                }
              }}
              sx={{
                display: "flex",
                alignItems: "flex-start",
                gap: 1.5,
                p: 1,
                minHeight: 56,
                bgcolor: ausgewaehlt ? "action.selected" : "background.paper",
                borderColor: heute || ausgewaehlt ? "primary.main" : "divider",
                borderWidth: heute ? 2 : 1,
                cursor: "pointer",
              }}
            >
              <ButtonBase
                onClick={(event) => {
                  event.stopPropagation();
                  waehleTag(tag);
                }}
                sx={{
                  flex: "0 0 76px",
                  minHeight: 40,
                  borderRadius: 1,
                  justifyContent: "flex-start",
                  textAlign: "left",
                  fontWeight: heute ? 700 : 500,
                  color: heute ? "primary.main" : "text.primary",
                }}
              >
                <Typography variant="body2" fontWeight={heute ? 700 : 500}>
                  {tag.format("dd, D. MMM")}
                </Typography>
              </ButtonBase>
              <Stack spacing={0.5} sx={{ flex: 1, minWidth: 0 }}>
                {tagesInhalt(tag,tagBuchungen)}
              </Stack>
            </Paper>
          );
        })}
      </Stack>

      <Box sx={{ display: { xs: "none", sm: "block" }, overflowX: "auto" }}>
        <Box sx={{ minWidth: 700 }}>
          <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, minmax(0, 1fr))", gap: 0.5, mb: 0.5 }}>
            {wochentage.map((tag) => (
              <Typography key={tag} variant="subtitle2" color="text.secondary" textAlign="center" sx={{ py: 1 }}>
                {tag}
              </Typography>
            ))}
          </Box>

          <Box sx={{ display: "grid", gridTemplateColumns: "repeat(7, minmax(0, 1fr))", gap: 0.5 }}>
            {tage.map((tag) => {
              const tagBuchungen = buchungenNachTag.get(tag.format("YYYY-MM-DD")) ?? [];
              const imMonat = tag.month() === monat.month();
              const heute = tag.isSame(dayjs(), "day");

              return (
                <Paper
                  key={tag.format("YYYY-MM-DD")}
                  data-kalendertag={tag.format("YYYY-MM-DD")}
                  variant="outlined"
                  role="button"
                  tabIndex={0}
                  onClick={() => waehleTag(tag)}
                  onKeyDown={(event) => {
                    if (event.key === "Enter" || event.key === " ") {
                      event.preventDefault();
                      waehleTag(tag);
                    }
                  }}
                  sx={{
                    minHeight: 148,
                    minWidth: 0,
                    p: 0.75,
                    bgcolor: rangeIncludesDay(tag) ? "action.selected" : imMonat ? "background.paper" : "action.hover",
                    borderColor: heute || rangeIncludesDay(tag) ? "primary.main" : "divider",
                    borderWidth: heute ? 2 : 1,
                    cursor: "pointer",
                    "&:hover": { borderColor: "primary.main" },
                  }}
                >
                  <ButtonBase
                    onClick={(event) => {
                      event.stopPropagation();
                      waehleTag(tag);
                    }}
                    sx={{
                      display: "block",
                      textAlign: "left",
                      borderRadius: 1,
                      mb: 0.5,
                      px: 0.25,
                      width: "100%",
                    }}
                  >
                    <Typography
                      variant="body2"
                      fontWeight={heute ? 700 : 500}
                      color={imMonat ? "text.primary" : "text.disabled"}
                    >
                      {tag.date()}
                    </Typography>
                  </ButtonBase>

                  <Stack spacing={0.5}>
                    {tagesInhalt(tag,tagBuchungen)}
                  </Stack>
                </Paper>
              );
            })}
          </Box>
        </Box>
      </Box>
      <Dialog open={!!sperrDetails} onClose={()=>setSperrDetails(null)} fullWidth maxWidth="sm">
        <DialogTitle>Gründe der Kalendersperre</DialogTitle>
        <DialogContent><Stack spacing={2}>
          {sperrDetails && <Typography>{objekte.find(o=>o.id===sperrDetails.objektId)?.bezeichnung} · {sperrDetails.quellen.length} {sperrDetails.quellen.length===1?'Sperrzeit':'zusammengefasste Sperrzeiten'}</Typography>}
          {sperrDetails?.quellen.map(q=><Box key={q.id}><Typography fontWeight={600}>{q.grund}</Typography><Typography variant="body2">{dayjs(q.von).format('DD.MM.YYYY HH:mm')} bis {dayjs(q.bis).format('DD.MM.YYYY HH:mm')} Uhr</Typography></Box>)}
        </Stack></DialogContent>
        <DialogActions><Button onClick={()=>setSperrDetails(null)}>Schließen</Button></DialogActions>
      </Dialog>
    </Box>
  );
}
