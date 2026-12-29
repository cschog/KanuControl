package com.kcserver.vermietung.service;

import com.kcserver.vermietung.dto.UmsatzDTO;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import java.math.*;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

/** Legacy cash planning calculator. Live revenue uses VermietungJahresberechnung. */
public final class UmsatzBerechnung {
 private UmsatzBerechnung() {}
 private static final BigDecimal ZERO=BigDecimal.ZERO.setScale(2);
 public record Verbrauch(BigDecimal betrag, boolean vollstaendig, boolean finalisiert, boolean geschaetzt, String hinweis) {
  public Verbrauch(BigDecimal betrag, boolean vollstaendig, boolean finalisiert) {this(betrag,vollstaendig,finalisiert,false,null);}
 }
 public static int stufe(BigDecimal prognose,UmsatzEinstellung e) {
  return prognose.compareTo(e.getMaximum())>=0?3:prognose.compareTo(e.getRot())>=0?2:prognose.compareTo(e.getGelb())>=0?1:0;
 }
 public static String status(int stufe) {return stufe==0?"GRUEN":stufe==1?"GELB":"ROT";}
 private static BigDecimal zero(BigDecimal b){return b==null?ZERO:b;}
 private static LocalDate local(Instant i){return i==null?null:i.atZone(ZoneId.of("Europe/Berlin")).toLocalDate();}
 private static boolean aktiv(Buchung b){return Set.of(Buchungsstatus.RESERVIERT,Buchungsstatus.BESTAETIGT,Buchungsstatus.ABRECHENBAR,Buchungsstatus.ABGESCHLOSSEN).contains(b.getStatus());}
 private static boolean beruecksichtigt(Buchung b){return aktiv(b)||b.getStatus()==Buchungsstatus.STORNIERT;}
 private static String quelle(Buchung b){return "HOMEPAGE".equalsIgnoreCase(b.getHerkunft())?"HOMEPAGE":b.getBuchungsquelle()==null?"UNBEKANNT":b.getBuchungsquelle().name();}
 public static UmsatzDTO ausJahresfinanzen(com.kcserver.vermietung.dto.JahresfinanzenDTO f,UmsatzEinstellung e){
  var rows=new ArrayList<UmsatzDTO.Position>();
  for(var p:f.positionen()){
   if(p.umsatz().signum()!=0)rows.add(new UmsatzDTO.Position(p.buchungId(),p.buchungsnummer(),null,p.mietobjekt(),p.mietbereiche(),p.quelle(),p.status(),p.datum(),p.umsatz(),true,p.geschaetzt(),false,p.grund(),p.mietobjektId(),p.mietbereichGewichte()));
   var future=p.prognose().subtract(p.umsatz());
   if(future.signum()!=0)rows.add(new UmsatzDTO.Position(p.buchungId(),p.buchungsnummer(),null,p.mietobjekt(),p.mietbereiche(),p.quelle(),p.status(),p.datum(),future,false,p.geschaetzt(),false,p.grund(),p.mietobjektId(),p.mietbereichGewichte()));
  }
  var groups=new ArrayList<UmsatzDTO.Gruppe>();
  for(String dim:List.of("Mietobjekt","Mietbereich","Buchungsquelle","Buchungsstatus","Monat")){
   Map<String,BigDecimal[]> sums=new TreeMap<>();
   for(var r:rows){
    var labels=dim.equals("Mietbereich")?r.mietbereiche():List.of(switch(dim){case "Mietobjekt"->r.mietobjekt();case "Buchungsquelle"->r.quelle();case "Buchungsstatus"->r.buchungsstatus();default->String.format("%02d",r.datum().getMonthValue());});
    BigDecimal totalWeight=labels.stream().map(label->r.mietbereichGewichte().getOrDefault(label,BigDecimal.ONE)).reduce(ZERO,BigDecimal::add);
    boolean equal=totalWeight.signum()==0||!dim.equals("Mietbereich");
    if(equal)totalWeight=BigDecimal.valueOf(labels.size());
    BigDecimal rest=r.betrag();
    for(int i=0;i<labels.size();i++){var weight=equal?BigDecimal.ONE:r.mietbereichGewichte().getOrDefault(labels.get(i),BigDecimal.ONE);var share=i==labels.size()-1?rest:r.betrag().multiply(weight).divide(totalWeight,2,RoundingMode.HALF_UP);rest=rest.subtract(share);var sum=sums.computeIfAbsent(labels.get(i),k->new BigDecimal[]{ZERO,ZERO});int n=r.vereinnahmt()?0:1;sum[n]=sum[n].add(share);}
   }
   sums.forEach((label,v)->groups.add(new UmsatzDTO.Gruppe(dim,label,v[0],v[1])));
  }
  int level=stufe(f.prognose(),e);
  return new UmsatzDTO(f.jahr(),f.stand(),status(level),level==3,f.umsatz(),f.prognose().subtract(f.umsatz()),f.prognose(),e.getMaximum(),e.getGelb(),e.getRot(),e.getMaximum().subtract(f.prognose()),f.prognose().multiply(new BigDecimal("100")).divide(e.getMaximum(),2,RoundingMode.HALF_UP),rows,groups,f.hinweise());
 }
 /** Legacy cash-year calculation retained for historical cash-planning regression tests. */
 @Deprecated
 public static UmsatzDTO calculate(int jahr,LocalDate heute,UmsatzEinstellung e,List<Buchung> buchungen,
   List<BuchungFinanzbewegung> bewegungen,Map<Long,Verbrauch> verbrauch,List<UmsatzPlanung> planungen,List<UmsatzZusatz> zusatz) {
  List<UmsatzDTO.Position> rows=new ArrayList<>();Set<String> hinweise=new LinkedHashSet<>();
  hinweise.add("Die Prognose umfasst erfasste Vermietungsdaten. Weitere Vereinsumsätze und nicht erfasste Einnahmen sind nicht enthalten.");
  Map<Long,List<BuchungFinanzbewegung>> moves=bewegungen.stream().collect(Collectors.groupingBy(m->m.getBuchung().getId()));
  Map<String,UmsatzPlanung> plans=planungen.stream().collect(Collectors.toMap(p->p.getBuchungId()+":"+p.getJahr(),p->p));
  for(Buchung b:buchungen){
   var history=moves.getOrDefault(b.getId(),List.of());
   if(!beruecksichtigt(b)){
    if(history.stream().anyMatch(m->m.getDatum().getYear()==jahr&&m.getKategorie()!=Finanzkategorie.KAUTION))
     hinweise.add("Buchung "+b.getBuchungsnummer()+": Zahlungen im ausgeschlossenen Status "+b.getStatus()+" prüfen; nicht in der Ampel enthalten.");
    continue;
   }
   for(var m:history){
    if(m.getKategorie()==Finanzkategorie.KAUTION)continue;
    var amount=FinanzDashboardService.revenue(m);
    if(amount.signum()==0)continue;
    boolean actual=!m.getDatum().isAfter(heute);
    if(!actual&&b.getStatus()==Buchungsstatus.STORNIERT){hinweise.add("Buchung "+b.getBuchungsnummer()+": zukünftige Zahlungsbewegung im stornierten Status prüfen.");continue;}
    boolean futureAdvance=!actual && m.getKategorie()==Finanzkategorie.ANZAHLUNG && m.getArt()==Finanzbewegungsart.EINGANG
     && b.getAnreise()!=null && m.getDatum().getYear()<b.getAnreise().getYear();
    add(rows,jahr,b,futureAdvance?b.getAnreise().toLocalDate():m.getDatum(),amount,actual,false,futureAdvance,
     (futureAdvance?"Vordatierte Anzahlung · erwartet im Mietjahr · ":actual?"Zahlungsbewegung ":"Vordatierte Zahlungsbewegung ")+m.getId()+" · "+m.getKategorie()+" · "+m.getArt());
   }
   boolean relevant=history.stream().anyMatch(m->m.getDatum().getYear()==jahr)
    || b.getAnreise()!=null&&b.getAnreise().getYear()<=jahr&&(b.isUnbefristet()||b.getAbreise()!=null&&b.getAbreise().getYear()>=jahr-1);
   if(relevant&&zero(b.getKautionEinbehaltBetrag()).signum()>0)
    hinweise.add("Buchung "+b.getBuchungsnummer()+": einbehaltene Kaution ("+b.getKautionEinbehaltBetrag()+" €) fachlich einordnen und gegebenenfalls als sonstige Einnahme erfassen. Nicht automatisch als Umsatz gezählt.");
   if(!aktiv(b)||Zahlungsplan.ohneAbrechnung(b)||b.getAnreise()==null)continue;
   boolean annual=Jahresmietlogik.jahresmiete(b)&&b.isUnbefristet();
   if(annual&&jahr<b.getAnreise().getYear())continue;
   if(annual)hinweise.add("Buchung "+b.getBuchungsnummer()+": unbefristete Jahresmiete. Die Zahlungsbewegungen speichern kein Leistungsjahr; Vorauszahlungen für andere Mietjahre sind nicht vollständig zuordenbar und müssen in der Planung geprüft werden.");
   var p=plans.get(b.getId()+":"+(annual?jahr:0));
   LocalDate start=annual?LocalDate.of(jahr,1,1).isBefore(b.getAnreise().toLocalDate())?b.getAnreise().toLocalDate():LocalDate.of(jahr,1,1):b.getAnreise().toLocalDate();
   LocalDate end=annual?LocalDate.of(jahr,12,31):b.getAbreise()==null?start:b.getAbreise().toLocalDate();
   if(!annual&&b.isUnbefristet()){
    hinweise.add("Buchung "+b.getBuchungsnummer()+": unbefristeter Zeitraum ohne Jahresmiete; erwartete Einnahmen nicht vollständig bestimmbar.");continue;
   }
   var v=b.isVerbrauchskostenErlassen()?new Verbrauch(ZERO,true,true):verbrauch.getOrDefault(b.getId(),new Verbrauch(ZERO,false,false));
   BigDecimal utility=zero(v.betrag());boolean estimate=v.geschaetzt();
   boolean manual=p!=null&&p.getVerbrauchSchaetzung()!=null&&!v.finalisiert();
   if(!v.finalisiert()&&p!=null&&p.getVerbrauchSchaetzung()!=null){utility=p.getVerbrauchSchaetzung();estimate=true;}
   boolean missing=!v.vollstaendig()&&!(p!=null&&p.getVerbrauchSchaetzung()!=null);
   if(b.isVerbrauchskostenErlassen()){utility=ZERO;estimate=false;manual=false;missing=false;}
   BigDecimal rent=BuchungPreiskalkulation.miete(b);
   BigDecimal extras=utility.add(zero(b.getExtraReinigungBetrag())).add(EntschaedigungPositionService.sum(b));
   BigDecimal paidRent=ZERO,paidExtra=ZERO;
   for(var m:history){
    if(annual&&m.getDatum().getYear()!=jahr)continue;
    if(m.getKategorie()==Finanzkategorie.KAUTION)continue;
    var value=FinanzDashboardService.revenue(m);
    if(m.getKategorie()==Finanzkategorie.VERBRAUCHSKOSTEN)paidExtra=paidExtra.add(value);else paidRent=paidRent.add(value);
   }
   BigDecimal openRent=rent.subtract(paidRent).subtract(paidExtra.subtract(extras).max(ZERO)).max(ZERO);
   BigDecimal openExtra=extras.subtract(paidExtra).subtract(paidRent.subtract(rent).max(ZERO)).max(ZERO);
   LocalDate depositDefault=local(b.getReservierungMailGesendetAm());
   if(depositDefault==null)depositDefault=local(b.getCreatedAt());
   if(depositDefault==null||depositDefault.isAfter(start))depositDefault=start;
   LocalDate deposit=p!=null&&p.getAnzahlung()!=null?p.getAnzahlung():depositDefault;
   boolean depositEstimated=!(p!=null&&p.getAnzahlung()!=null)&&(b.getReservierungMailGesendetAm()==null||local(b.getReservierungMailGesendetAm()).isAfter(start));
   // An early reservation or planning date is no evidence of receipt in a prior calendar year.
   // Only the actual ledger above may contribute an advance before the rental year.
   if(deposit.getYear()<start.getYear()){deposit=start;depositEstimated=true;}
   boolean advance=b.getZahlungsvariante()==Zahlungsvariante.ANZAHLUNG&&b.getBuchungsquelle()!=Buchungsquelle.AIRBNB&&!annual;
   LocalDate rentDate=p!=null&&p.getMiete()!=null?p.getMiete():annual?start:b.getBuchungsquelle()==Buchungsquelle.AIRBNB?start:b.getZahlungsvariante()==Zahlungsvariante.BEI_ABRECHNUNG?end.plusDays(14):start.minusDays(7);
   boolean rentEstimated=!(p!=null&&p.getMiete()!=null)&&(annual||b.getBuchungsquelle()==Buchungsquelle.AIRBNB||b.getZahlungsvariante()==Zahlungsvariante.BEI_ABRECHNUNG);
   LocalDate extraDate=p!=null&&p.getNebenkosten()!=null?p.getNebenkosten():end.plusDays(14);
   boolean extraEstimated=!(p!=null&&p.getNebenkosten()!=null);
   BigDecimal depositOpen=advance?zero(b.getAnzahlungBetrag()).min(rent).subtract(paidRent.max(ZERO)).max(ZERO).min(openRent):ZERO;
   erwartung(rows,jahr,b,heute,deposit,depositOpen,false,depositEstimated,"Offene Anzahlung");
   erwartung(rows,jahr,b,heute,rentDate,openRent.subtract(depositOpen),false,rentEstimated,annual?"Offene Jahresmiete":"Offene Miete / Restmiete");
   erwartung(rows,jahr,b,heute,extraDate,openExtra,estimate,extraEstimated,"Offene Verbrauchskosten, Reinigung und Zusatzleistungen"+(!manual&&v.hinweis()!=null?" · "+v.hinweis():""));
   if(rows.stream().anyMatch(r->Objects.equals(r.buchungId(),b.getId())) || extraDate.getYear()==jahr || rentDate.getYear()==jahr){
    if(missing)hinweise.add("Buchung "+b.getBuchungsnummer()+": Verbrauchskosten fehlen teilweise. Schätzung ergänzen; Prognose ist unvollständig.");
    if(p!=null&&p.getHinweis()!=null&&!p.getHinweis().isBlank())hinweise.add("Buchung "+b.getBuchungsnummer()+": "+p.getHinweis());
    if(missing&&v.hinweis()!=null)hinweise.add("Buchung "+b.getBuchungsnummer()+": "+v.hinweis());
   }
  }
  for(var z:zusatz)if(z.getDatum().getYear()==jahr){
   rows.add(new UmsatzDTO.Position(null,null,z.getId(),Objects.toString(z.getMietobjekt(),"Ohne Mietobjekt"),
    List.of(Objects.toString(z.getMietbereich(),"Ohne Mietbereich")),z.getQuelle(),"SONSTIGE",z.getDatum(),z.getBetrag(),z.isVereinnahmt(),z.isGeschaetzt(),false,z.getBezeichnung()));
  }
  rows.sort(Comparator.comparing(UmsatzDTO.Position::datum).thenComparing(r->Objects.toString(r.buchungsnummer(),"")));
  BigDecimal actual=rows.stream().filter(UmsatzDTO.Position::vereinnahmt).map(UmsatzDTO.Position::betrag).reduce(ZERO,BigDecimal::add);
  BigDecimal expected=rows.stream().filter(r->!r.vereinnahmt()).map(UmsatzDTO.Position::betrag).reduce(ZERO,BigDecimal::add);
  BigDecimal forecast=actual.add(expected);int level=stufe(forecast,e);
  if(rows.stream().anyMatch(r->r.geschaetzt()&&r.grund().contains("Vorjahresbuchungen")))hinweise.add("Fehlende Verbrauchswerte werden aus abgeschlossenen Buchungen der Vorjahre für dasselbe Mietobjekt, dieselben Mietbereiche und Zähler geschätzt. Grundlage: Gesamtverbrauch geteilt durch Miettage, angewendet auf die Aufenthaltsdauer und den Tarif bei Mietbeginn. Die Einzelpositionen zeigen die Berechnung.");
  if(rows.stream().anyMatch(UmsatzDTO.Position::terminGeschaetzt))hinweise.add("Geschätzte Zahlungstermine: Anzahlung bei Reservierung, Direktmiete sieben Tage vor Anreise, Airbnb bei Anreise, Abrechnung / Nebenkosten 14 Tage nach Mietende. Überfällige offene Beträge bleiben ihrem ursprünglichen Zahlungsjahr zugeordnet; es gibt keinen automatischen Jahresübertrag. Termine können je Buchung berichtigt werden.");
  Map<Long,Buchung> byId=buchungen.stream().collect(Collectors.toMap(Buchung::getId,b->b));
  List<UmsatzDTO.Gruppe> groups=new ArrayList<>();
  for(String dim:List.of("Mietobjekt","Mietbereich","Buchungsquelle","Buchungsstatus","Monat")){
   Map<String,BigDecimal[]> sums=new TreeMap<>();
   for(var row:rows){
    if(dim.equals("Mietbereich")){
     var shares=bereichsanteile(row,byId.get(row.buchungId()));
     shares.forEach((name,amount)->{var sum=sums.computeIfAbsent(name,k->new BigDecimal[]{ZERO,ZERO});int idx=row.vereinnahmt()?0:1;sum[idx]=sum[idx].add(amount);});
     continue;
    }
    String label=switch(dim){case "Mietobjekt"->row.mietobjekt();case "Mietbereich"->String.join(" + ",row.mietbereiche());case "Buchungsquelle"->row.quelle();case "Buchungsstatus"->row.buchungsstatus();default->String.format("%02d",row.datum().getMonthValue());};
    var sum=sums.computeIfAbsent(label,k->new BigDecimal[]{ZERO,ZERO});int idx=row.vereinnahmt()?0:1;sum[idx]=sum[idx].add(row.betrag());
   }
   sums.forEach((label,s)->groups.add(new UmsatzDTO.Gruppe(dim,label,s[0],s[1])));
  }
  hinweise.add("Gemeinsame Zahlungen werden für die Mietbereichsübersicht proportional zu den vereinbarten Nettomieten verteilt (ohne Mietgewicht gleichmäßig). Dies ist eine rechnerische Zuordnung; das Zahlungsbuch speichert keine Einzelzuordnung. Centreste werden genau einmal zugewiesen.");
  return new UmsatzDTO(jahr,heute,status(level),level==3,actual,expected,forecast,e.getMaximum(),e.getGelb(),e.getRot(),e.getMaximum().subtract(forecast),forecast.multiply(new BigDecimal("100")).divide(e.getMaximum(),2,RoundingMode.HALF_UP),List.copyOf(rows),groups,List.copyOf(hinweise));
 }
 private static Map<String,BigDecimal> bereichsanteile(UmsatzDTO.Position row,Buchung b){
  Map<String,BigDecimal> weights=new TreeMap<>();
  if(b!=null){
   var netto=BuchungPreiskalkulation.nettoPositionen(b);
   for(int i=0;i<b.getMietbereiche().size();i++){
    var area=b.getMietbereiche().get(i).getMietbereich();
    weights.merge(area==null?"Unbekannt":area.getBezeichnung(),netto.get(i),BigDecimal::add);
   }
  }
  if(weights.isEmpty())for(String name:row.mietbereiche())weights.put(name,BigDecimal.ONE);
  BigDecimal total=weights.values().stream().reduce(ZERO,BigDecimal::add);
  if(total.signum()==0){weights.replaceAll((key,value)->BigDecimal.ONE);total=BigDecimal.valueOf(weights.size());}
  Map<String,BigDecimal> result=new LinkedHashMap<>();BigDecimal rest=row.betrag();int count=0;
  for(var entry:weights.entrySet()){
   BigDecimal share=++count==weights.size()?rest:row.betrag().multiply(entry.getValue()).divide(total,2,RoundingMode.HALF_UP);
   result.put(entry.getKey(),share);rest=rest.subtract(share);
  }
  return result;
 }
 private static void erwartung(List<UmsatzDTO.Position> rows,int jahr,Buchung b,LocalDate heute,LocalDate due,BigDecimal amount,boolean estimate,boolean dateEstimate,String text){
  if(amount.signum()==0)return;
  boolean overdue=due.isBefore(heute);
  add(rows,jahr,b,due,amount,false,estimate,dateEstimate,text+(overdue?" · überfällig seit "+due:"")+(estimate?" · geschätzter Verbrauch":""));
 }
 private static void add(List<UmsatzDTO.Position> rows,int jahr,Buchung b,LocalDate date,BigDecimal amount,boolean actual,boolean estimate,boolean dateEstimate,String text){
  if(date.getYear()!=jahr||amount.signum()==0)return;
  List<String> areas=b.getMietbereiche().stream().map(p->p.getMietbereich()==null?"Unbekannt":p.getMietbereich().getBezeichnung()).distinct().sorted().toList();
  rows.add(new UmsatzDTO.Position(b.getId(),b.getBuchungsnummer(),null,b.getMietobjekt()==null?"Unbekannt":b.getMietobjekt().getBezeichnung(),areas.isEmpty()?List.of("Ohne Mietbereich"):areas,quelle(b),b.getStatus().name(),date,amount.setScale(2,RoundingMode.HALF_UP),actual,estimate,dateEstimate,text));
 }
}
