package com.kcserver.vermietung.service;

import com.kcserver.vermietung.dto.JahresfinanzenDTO;
import com.kcserver.vermietung.dto.UmsatzAbrechnungDTO;
import com.kcserver.vermietung.dto.JahresfinanzenDTO.Position;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import java.math.*;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/** Read-only accrual forecast shared by the dashboard and the traffic light. */
public final class VermietungJahresberechnung {
 private VermietungJahresberechnung() {}
 private static final BigDecimal ZERO=BigDecimal.ZERO.setScale(2);
 private static BigDecimal z(BigDecimal b){return b==null?ZERO:b;}
 private static boolean aktiv(Buchung b){return b.getStatus()!=null && Set.of(Buchungsstatus.RESERVIERT,Buchungsstatus.BESTAETIGT,Buchungsstatus.ABRECHENBAR,Buchungsstatus.ABGESCHLOSSEN).contains(b.getStatus());}
 private static boolean jahresmiete(Buchung b){return !Zahlungsplan.ohneAbrechnung(b)&&!b.getMietbereiche().isEmpty()&&b.getMietbereiche().stream().allMatch(p->p.getBerechnungsart()==Berechnungsart.GANZJAEHRIG);}
 private static BigDecimal saldo(BuchungFinanzbewegung m){return m.getArt()==Finanzbewegungsart.RUECKZAHLUNG?m.getBetrag().negate():m.getBetrag();}
 private static int mietjahr(Buchung b){return b.getMietjahr()!=null?b.getMietjahr():b.getAnreise().getYear();}
 private static String key(Buchung b,int jahr){return b.getId()+":"+jahr;}

 public static JahresfinanzenDTO calculate(int jahr,LocalDate heute,List<Buchung> buchungen,
   List<BuchungFinanzbewegung> bewegungen,Map<Long,UmsatzBerechnung.Verbrauch> verbrauch,
   List<UmsatzPlanung> planungen,List<UmsatzZusatz> zusatz,List<UmsatzAbrechnungDTO> dokumente,
   List<Mietverhaeltnis> vertraege) {
  var rows=new ArrayList<Position>();var hints=new LinkedHashSet<String>();
  hints.add("Prognose nach Leistungszeitraum / Mietjahr. Zahlungseingänge nach Zahlungsdatum; keine zusätzliche Umsatzbuchung durch Zahlungen oder Rechnungen. Kautionen sind ausgeschlossen.");
  var moves=bewegungen.stream().collect(Collectors.groupingBy(m->m.getBuchung().getId()));
  Map<String,UmsatzAbrechnungDTO> annual=new HashMap<>();Map<Long,UmsatzAbrechnungDTO> finals=new HashMap<>();
  for(var d:dokumente){
   if(d.erstellt()!=null && d.erstellt().atZone(ZoneId.of("Europe/Berlin")).toLocalDate().isAfter(heute))continue;
   if(d.jahr()!=null)annual.merge(d.buchungId()+":"+d.jahr(),d,(a,b)->a.revision()>b.revision()?a:b);
   else finals.merge(d.buchungId(),d,(a,b)->a.revision()>b.revision()?a:b);
  }
  // Actual cash is independent of status, service year and rental type. Transfers are not receipts.
  for(var m:bewegungen){
   if(m.getDatum().getYear()!=jahr || m.getDatum().isAfter(heute) || m.getKategorie()==Finanzkategorie.KAUTION || m.getArt()==Finanzbewegungsart.VERRECHNUNG)continue;
   rows.add(row(m.getBuchung(),m.getDatum(),ZERO,saldo(m),ZERO,ZERO,ZERO,ZERO,ZERO,false,
    "Zahlungsbewegung "+m.getId()+" · "+m.getKategorie()+" · "+m.getArt()+" · ausschließlich Zahlungseingang"));
  }
  for(var b:buchungen){
   if(b.getAnreise()==null)continue;
   if(b.getStatus()==Buchungsstatus.STORNIERT){
    var date=b.getStornoDatum()==null?b.getAnreise().toLocalDate():b.getStornoDatum();
    if(date.getYear()==jahr&&!date.isAfter(heute)){
     var fee=z(b.getStornoEinbehalt());
     var paid=moves.getOrDefault(b.getId(),List.of()).stream().filter(m->!m.getDatum().isAfter(heute)).filter(m->m.getKategorie()!=Finanzkategorie.KAUTION).map(VermietungJahresberechnung::saldo).reduce(ZERO,BigDecimal::add);
     rows.add(row(b,date,fee,ZERO,fee.subtract(paid).max(ZERO),ZERO,ZERO,ZERO,fee,false,"Stornierung · vereinbarter Stornoeinbehalt; Zahlungen / Rückzahlungen separat"));
    }continue;
   }
   boolean annualRent=jahresmiete(b),ongoing=annualRent&&b.getMietjahr()==null;
   if(ongoing&&b.getMietverhaeltnisId()!=null&&buchungen.stream().anyMatch(p->Objects.equals(p.getMietverhaeltnisId(),b.getMietverhaeltnisId())&&Objects.equals(p.getMietjahr(),jahr)))continue;
   if(ongoing && (jahr<b.getAnreise().getYear() || !b.isUnbefristet()&&b.getAbreise()!=null&&!b.getAbreise().toLocalDate().isAfter(LocalDate.of(jahr,1,1))))continue;
   if(!ongoing && b.getMietjahr()!=null && b.getMietjahr()!=jahr)continue;
   if(!ongoing && b.getMietjahr()==null && (b.getAnreise().getYear()>jahr || b.getAbreise()==null || b.getAbreise().toLocalDate().isBefore(LocalDate.of(jahr,1,1))))continue;
   if(b.isUnbefristet()&&!annualRent){hints.add("Buchung "+b.getBuchungsnummer()+": unbefristeter Zeitraum ohne auswertbare Jahresmiete; Prognose unvollständig, bitte prüfen.");continue;}
   if(z(b.getKautionEinbehaltBetrag()).signum()>0)hints.add("Buchung "+b.getBuchungsnummer()+": einbehaltene Kaution fachlich prüfen und gegebenenfalls als separate zusätzliche Einnahme erfassen; nicht automatisch als Umsatz gezählt.");
   var history=moves.getOrDefault(b.getId(),List.of()).stream().filter(m->!m.getDatum().isAfter(heute)).toList();
   var statement=annual.get(key(b,jahr));
   if(statement==null && !ongoing)statement=finals.get(b.getId());
   if(!aktiv(b)||Zahlungsplan.ohneAbrechnung(b))continue;
   LocalDate von=ongoing?LocalDate.of(jahr,1,1).isBefore(b.getAnreise().toLocalDate())?b.getAnreise().toLocalDate():LocalDate.of(jahr,1,1):b.getAnreise().toLocalDate();
   LocalDate bis=ongoing?(b.isUnbefristet()||b.getAbreise().toLocalDate().isAfter(LocalDate.of(jahr+1,1,1))?LocalDate.of(jahr+1,1,1):b.getAbreise().toLocalDate()):b.getAbreise().toLocalDate();
   boolean assigned=annualRent||b.getMietjahr()!=null;
   var v=verbrauch.getOrDefault(b.getId(),new UmsatzBerechnung.Verbrauch(ZERO,false,false));
   BigDecimal utility=b.isVerbrauchskostenErlassen()||ongoing?ZERO:z(v.betrag());
   boolean estimate=!ongoing&&!b.isVerbrauchskostenErlassen()&&(!v.vollstaendig()||v.geschaetzt());
   var plan=planungen.stream().filter(p->Objects.equals(p.getBuchungId(),b.getId())&&p.getJahr()==(ongoing?jahr:0)).findFirst().orElse(null);
   if(!ongoing&&!b.isVerbrauchskostenErlassen()&&!v.finalisiert()&&plan!=null&&plan.getVerbrauchSchaetzung()!=null){utility=plan.getVerbrauchSchaetzung();estimate=true;}
   BigDecimal fixed=BuchungPreiskalkulation.miete(b).add(ongoing?ZERO:z(b.getExtraReinigungBetrag()).add(EntschaedigungPositionService.sum(b)));
   BigDecimal total=fixed.add(utility);
   boolean invoiced=statement!=null || !ongoing&&b.getAbschlussRevision()>0;
   if(statement!=null){
    if(statement.betrag()!=null){total=statement.betrag();estimate=false;}
    else {hints.add("Buchung "+b.getBuchungsnummer()+" / "+jahr+": historische Abrechnung ohne Betragssnapshot; Buchungsbetrag ersatzweise verwendet, mit Originalbeleg prüfen.");}
   }
   BigDecimal paid=ZERO;
   for(var m:history){
    if(m.getKategorie()==Finanzkategorie.KAUTION)continue;
    if(ongoing&&m.getDatum().getYear()!=jahr)continue;
    paid=paid.add(saldo(m));
   }
   if(ongoing)hints.add("Buchung "+b.getBuchungsnummer()+": Jahreszahlungen mangels Leistungsjahr im Zahlungsbuch nach Zahlungsjahr zugeordnet; jahresfremde Vorauszahlungen prüfen.");
   BigDecimal share=assigned?total:anteil(total,von,bis,jahr);
   if(!assigned&&share.signum()==0)continue;
   BigDecimal due=invoiced?total.subtract(paid).max(ZERO):ZERO;
   if(!assigned)due=anteil(due,von,bis,jahr);
   // Recognize completed service days only. A receipt never establishes performance.
   BigDecimal known=estimate?fixed:total;
   LocalDate cutoff=bis.isBefore(heute)?bis:heute;
   BigDecimal actual=ZERO;
   boolean performanceEstablished=b.getStatus()==Buchungsstatus.ABRECHENBAR||b.getStatus()==Buchungsstatus.ABGESCHLOSSEN||annualRent&&b.getStatus()==Buchungsstatus.BESTAETIGT;
   if(performanceEstablished&&bis.equals(von)&&!heute.isBefore(von)){
    // Same-day rentals are a complete service, not a zero-day allocation.
    actual=share.signum()==0?ZERO:known;
   }else if(performanceEstablished&&cutoff.isAfter(von)){
    if(assigned){
     long days=Math.max(1,ChronoUnit.DAYS.between(von,bis));
     actual=known.multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(von,cutoff))).divide(BigDecimal.valueOf(days),2,RoundingMode.HALF_UP);
    }else{
     // Cumulative rounding preserves the exact amount across years, including leap years.
     LocalDate yearStart=LocalDate.of(jahr,1,1), yearEnd=LocalDate.of(jahr+1,1,1);
     LocalDate earnedEnd=cutoff.isBefore(yearEnd)?cutoff:yearEnd;
     LocalDate earnedStart=von.isAfter(yearStart)?von:yearStart;
     if(earnedEnd.isAfter(earnedStart)){
      long days=Math.max(1,ChronoUnit.DAYS.between(von,bis));
      actual=known.multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(von,earnedEnd))).divide(BigDecimal.valueOf(days),2,RoundingMode.HALF_UP)
       .subtract(known.multiply(BigDecimal.valueOf(ChronoUnit.DAYS.between(von,earnedStart))).divide(BigDecimal.valueOf(days),2,RoundingMode.HALF_UP));
     }
    }
   }
   BigDecimal future=share.subtract(actual);
   BigDecimal reserved=b.getStatus()==Buchungsstatus.RESERVIERT?future:ZERO;
   BigDecimal confirmed=Set.of(Buchungsstatus.BESTAETIGT,Buchungsstatus.ABRECHENBAR).contains(b.getStatus())?future:ZERO;
   String payment=total.signum()==0?"kein Mietentgelt":paid.compareTo(total)>=0?"vollständig bezahlt":paid.signum()>0?"teilweise bezahlt":"keine zugeordnete Zahlung erfasst";
   String accrual=annualRent&&b.getStatus()==Buchungsstatus.ABGESCHLOSSEN&&future.signum()>0&&paid.compareTo(total)>=0?" · zeitliche Leistungsabgrenzung bis "+bis+", kein zusätzlicher Zahlungsanspruch":"";
   var date=assigned?LocalDate.of(jahr,1,1).isBefore(von)?von:LocalDate.of(jahr,1,1):von.isBefore(LocalDate.of(jahr,1,1))?LocalDate.of(jahr,1,1):von;
   rows.add(row(b,date,actual,ZERO,due,confirmed,reserved,annualRent?share:ZERO,share,estimate,
    (annualRent?"Jahresmiete "+jahr:"Vermietungsleistung "+von+" bis "+bis)+" · "+payment+" · "+(invoiced?"Abrechnungsbeleg hinterlegt":"kein Abrechnungsbeleg hinterlegt")+accrual+(statement!=null?" · Beleg #"+statement.id()+" · Abrechnungsjahr "+(statement.jahr()!=null?statement.jahr():statement.erstellt()==null?"unbekannt":statement.erstellt().atZone(ZoneId.of("Europe/Berlin")).getYear()):"")+(estimate?" · Betrag geschätzt / nicht abschließend belegt":"")+(estimate&&v.hinweis()!=null&&!(plan!=null&&plan.getVerbrauchSchaetzung()!=null)?" · "+v.hinweis():"")+(plan!=null&&plan.getHinweis()!=null?" · "+plan.getHinweis():"")));
   if(estimate&&statement==null&&!v.vollstaendig())hints.add("Buchung "+b.getBuchungsnummer()+": Verbrauchskosten geschätzt oder unvollständig; tatsächlicher Umsatz wird für noch unklare Verbrauchskosten erst bei feststehendem Betrag ausgewiesen.");
  }
  // Missing future annual periods: use the latest known agreed rent, without writing draft bookings.
  for(var contract:vertraege){
   if(contract.getBeginn().getYear()>jahr || contract.getEnde()!=null&&contract.getEnde().getYear()<jahr || !contract.isWiederkehrend()&&contract.getBeginn().getYear()!=jahr)continue;
   if(!Set.of("AKTIV","BEENDET").contains(contract.getStatus()))continue;
   var periods=buchungen.stream().filter(b->Objects.equals(b.getMietverhaeltnisId(),contract.getId())&&b.getMietjahr()!=null).toList();
   if(periods.stream().anyMatch(b->b.getMietjahr()==jahr)||buchungen.stream().anyMatch(b->Objects.equals(b.getMietverhaeltnisId(),contract.getId())&&b.getMietjahr()==null&&jahresmiete(b)&&aktiv(b)))continue;
   var template=periods.stream().filter(b->b.getMietjahr()<jahr&&aktiv(b)).max(Comparator.comparing(Buchung::getMietjahr)).orElse(null);
   if(template==null){hints.add("Mietverhältnis #"+contract.getId()+": keine bekannte Jahresmiete, Prognose unvollständig.");continue;}
   var value=BuchungPreiskalkulation.miete(template);
   rows.add(new Position(null,null,contract.getId(),contract.getMietobjektId(),objekt(template),bereiche(template),quelle(template),"JAHRESPERIODE_FEHLT",LocalDate.of(jahr,1,1),ZERO,ZERO,ZERO,ZERO,ZERO,value,value,true,"Erwartete Jahresmiete aus letzter vereinbarter Periode "+template.getMietjahr()+" · Jahresbuchung noch nicht erstellt",gewichte(template)));
   hints.add("Mietverhältnis #"+contract.getId()+": fehlende Jahresperiode "+jahr+" mit letzter vereinbarter Miete geschätzt; keine Buchung oder Rechnung erzeugt.");
  }
  for(var a:zusatz)if(a.getDatum().getYear()==jahr){
   boolean actual=a.isVereinnahmt()&&!a.isGeschaetzt()&&!a.getDatum().isAfter(heute);
   var objectIds=buchungen.stream().map(Buchung::getMietobjekt).filter(Objects::nonNull).filter(o->Objects.equals(o.getBezeichnung(),a.getMietobjekt())).map(Mietobjekt::getId).filter(Objects::nonNull).distinct().toList();
   Long objectId=objectIds.size()==1?objectIds.getFirst():null;
   if(objectIds.size()>1)hints.add("Zusatz #"+a.getId()+": Mietobjektname ist nicht eindeutig; Zuordnung prüfen.");
   rows.add(new Position(null,null,null,objectId,Objects.toString(a.getMietobjekt(),"Ohne Mietobjekt"),List.of(Objects.toString(a.getMietbereich(),"Ohne Mietbereich")),a.getQuelle(),"SONSTIGE",a.getDatum(),actual?a.getBetrag():ZERO,actual?a.getBetrag():ZERO,ZERO,ZERO,ZERO,ZERO,a.getBetrag(),a.isGeschaetzt(),"Zusatz #"+a.getId()+": "+a.getBezeichnung(),Map.of(Objects.toString(a.getMietbereich(),"Ohne Mietbereich"),BigDecimal.ONE)));
  }
  rows.sort(Comparator.comparing(Position::datum).thenComparing(p->Objects.toString(p.buchungsnummer(),"")));
  return new JahresfinanzenDTO(jahr,heute,List.copyOf(rows),List.copyOf(hints));
 }
 /** End is exclusive. Allocate rounded cumulative amounts so year shares sum to the exact total. */
 static BigDecimal anteil(BigDecimal total,LocalDate von,LocalDate bis,int jahr){
  if(!bis.isAfter(von))return von.getYear()==jahr?total:ZERO;
  long days=ChronoUnit.DAYS.between(von,bis);
  long start=Math.max(0,Math.min(days,ChronoUnit.DAYS.between(von,LocalDate.of(jahr,1,1))));
  long end=Math.max(0,Math.min(days,ChronoUnit.DAYS.between(von,LocalDate.of(jahr+1,1,1))));
  return total.multiply(BigDecimal.valueOf(end)).divide(BigDecimal.valueOf(days),2,RoundingMode.HALF_UP)
   .subtract(total.multiply(BigDecimal.valueOf(start)).divide(BigDecimal.valueOf(days),2,RoundingMode.HALF_UP));
 }
 private static String objekt(Buchung b){return b.getMietobjekt()==null?"Unbekannt":b.getMietobjekt().getBezeichnung();}
 private static String quelle(Buchung b){return "HOMEPAGE".equalsIgnoreCase(b.getHerkunft())?"HOMEPAGE":Objects.toString(b.getBuchungsquelle(),"UNBEKANNT");}
 private static List<String> bereiche(Buchung b){var a=b.getMietbereiche().stream().map(p->p.getMietbereich()==null?"Unbekannt":p.getMietbereich().getBezeichnung()).distinct().sorted().toList();return a.isEmpty()?List.of("Ohne Mietbereich"):a;}
 private static Map<String,BigDecimal> gewichte(Buchung b){
  var result=new TreeMap<String,BigDecimal>();var netto=BuchungPreiskalkulation.nettoPositionen(b);
  for(int i=0;i<b.getMietbereiche().size();i++){
   var area=b.getMietbereiche().get(i).getMietbereich();result.merge(area==null?"Unbekannt":area.getBezeichnung(),netto.get(i),BigDecimal::add);
  }
  if(result.isEmpty())result.put("Ohne Mietbereich",BigDecimal.ONE);
  return Map.copyOf(result);
 }
 private static Position row(Buchung b,LocalDate datum,BigDecimal actual,BigDecimal cash,BigDecimal due,BigDecimal confirmed,BigDecimal reserved,BigDecimal annual,BigDecimal forecast,boolean estimate,String reason){
  return new Position(b.getId(),b.getBuchungsnummer(),b.getMietverhaeltnisId(),b.getMietobjekt()==null?null:b.getMietobjekt().getId(),objekt(b),bereiche(b),quelle(b),Objects.toString(b.getStatus(),"UNBEKANNT"),datum,actual,cash,due,confirmed,reserved,annual,forecast,estimate,reason,gewichte(b));
 }
}
