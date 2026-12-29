package com.kcserver.vermietung.service;

import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

class VermietungJahresberechnungTest {
 final UmsatzBerechnungTest fixtures=new UmsatzBerechnungTest();
 final LocalDate today=LocalDate.of(2026,12,29);
 Buchung booking(long id,int year,Buchungsstatus status,String amount){
  var b=fixtures.booking(id,year,status,amount);b.setVerbrauchskostenErlassen(true);return b;
 }
 Buchung annual(long id,int year,String amount){
  var b=booking(id,year,Buchungsstatus.BESTAETIGT,amount);
  b.setAbreise(LocalDate.of(3000,12,31).atTime(14,0));
  b.getMietbereiche().getFirst().setBerechnungsart(Berechnungsart.GANZJAEHRIG);return b;
 }
 UmsatzAbrechnungDTO invoice(Buchung b,int year,String amount){
  return new UmsatzAbrechnungDTO(b.getId(),year,1,Instant.parse("2026-01-01T10:00:00Z"),amount==null?null:new BigDecimal(amount),42L);
 }
 JahresfinanzenDTO calc(int year,LocalDate date,List<Buchung> bs,List<BuchungFinanzbewegung> ms,List<UmsatzAbrechnungDTO> ds,List<Mietverhaeltnis> cs){
  return VermietungJahresberechnung.calculate(year,date,bs,ms,Map.of(),List.of(),List.of(),ds,cs);
 }
 JahresfinanzenDTO calc(int year,List<Buchung> bs,List<BuchungFinanzbewegung> ms){return calc(year,today,bs,ms,List.of(),List.of());}
 void amount(String expected,BigDecimal actual){assertEquals(0,new BigDecimal(expected).compareTo(actual),"expected "+expected+", was "+actual);}
 @ParameterizedTest @EnumSource(value=Buchungsstatus.class,names={"RESERVIERT","BESTAETIGT","ABRECHENBAR","ABGESCHLOSSEN"})
 void zulaessigeBuchungenSindVollstaendigInDerPrognose(Buchungsstatus status){
  var d=calc(2027,List.of(booking(1,2027,status,"1000")),List.of());
  amount("1000",d.prognose());amount("0",d.umsatz());amount("0",d.zahlungen());amount("0",d.forderungen());
  amount(status==Buchungsstatus.RESERVIERT?"1000":"0",d.reservierungen());
  amount(status==Buchungsstatus.RESERVIERT||status==Buchungsstatus.ABGESCHLOSSEN?"0":"1000",d.bestaetigt());
 }
 @Test void frueheZahlungErzeugtKeinenLeistungsumsatzUndKeineDoppelzaehlung(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"1000");
  var m=fixtures.move(b,"2026-12-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"300");
  var old=calc(2026,List.of(b),List.of(m));amount("300",old.zahlungen());amount("0",old.umsatz());amount("0",old.prognose());
  var next=calc(2027,List.of(b),List.of(m));amount("0",next.zahlungen());amount("1000",next.prognose());
 }
 @Test void nachLeistungUndAbrechnungStehenUmsatzUndForderungGetrennt(){
  var b=booking(1,2026,Buchungsstatus.ABGESCHLOSSEN,"1000");
  var m=fixtures.move(b,"2025-12-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"300");
  var d=calc(2026,today,List.of(b),List.of(m),List.of(invoice(b,2026,"1000")),List.of());
  amount("1000",d.umsatz());amount("1000",d.prognose());amount("700",d.forderungen());amount("0",d.zahlungen());
 }
 @Test void unbefristetAb2025Ist2027AuchOhneAbrechnungEnthalten(){
  var b=annual(1,2025,"320");b.setStatus(Buchungsstatus.ABGESCHLOSSEN);
  var old=fixtures.move(b,"2025-09-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"320");
  var d=calc(2027,List.of(b),List.of(old));amount("320",d.prognose());amount("320",d.jahresmieten());amount("0",d.umsatz());amount("0",d.forderungen());
 }
 @Test void jahresabrechnungErsetztBuchungsbetragUndIstKeinWeitererUmsatz(){
  var b=annual(1,2025,"320");var doc=invoice(b,2027,"280");
  var m=fixtures.move(b,"2027-01-04",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"100");
  var d=calc(2027,LocalDate.of(2028,1,1),List.of(b),List.of(m),List.of(doc),List.of());
  amount("280",d.prognose());amount("280",d.umsatz());amount("180",d.forderungen());amount("100",d.zahlungen());
  b.getMietbereiche().getFirst().setVereinbarterPreis(new BigDecimal("900"));
  amount("280",calc(2027,LocalDate.of(2028,1,1),List.of(b),List.of(m),List.of(doc),List.of()).prognose());
 }
 @Test void historischerBelegOhneSnapshotBleibtUnveraendertUndWirdGekennzeichnet(){
  var b=annual(1,2025,"320");var doc=invoice(b,2027,null);
  var d=calc(2027,today,List.of(b),List.of(),List.of(doc),List.of());
  amount("320",d.prognose());amount("320",d.forderungen());assertNull(doc.betrag());
  assertTrue(d.hinweise().stream().anyMatch(h->h.contains("Originalbeleg prüfen")));
 }
 @Test void kautionUndVerrechnungErzeugenKeinenZusaetzlichenZahlungseingang(){
  var b=booking(1,2026,Buchungsstatus.ABGESCHLOSSEN,"1000");
  var ms=List.of(fixtures.move(b,"2026-01-01",Finanzkategorie.KAUTION,Finanzbewegungsart.EINGANG,"500"),
   fixtures.move(b,"2026-09-01",Finanzkategorie.KAUTION,Finanzbewegungsart.VERRECHNUNG,"100"),
   fixtures.move(b,"2026-09-01",Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.VERRECHNUNG,"100"),
   fixtures.move(b,"2026-09-01",Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,"400"));
  var d=calc(2026,today,List.of(b),ms,List.of(invoice(b,2026,"1000")),List.of());
  amount("0",d.zahlungen());amount("1000",d.prognose());amount("900",d.forderungen());
 }
 @Test void stornierungVerwendetFestgelegtenEinbehaltUndZiehtRueckzahlungenNurImCashAb(){
  var b=booking(1,2027,Buchungsstatus.STORNIERT,"1000");b.setStornoDatum(LocalDate.of(2026,12,20));b.setStornoEinbehalt(new BigDecimal("100"));
  var ms=List.of(fixtures.move(b,"2026-12-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"300"),fixtures.move(b,"2026-12-21",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"200"));
  var d=calc(2026,List.of(b),ms);amount("100",d.umsatz());amount("100",d.zahlungen());amount("100",d.prognose());amount("0",d.forderungen());
  amount("0",calc(2027,List.of(b),ms).prognose());
 }
 @Test void rechnungskorrekturVerwendetNurLetzteFassung(){
  var b=booking(1,2026,Buchungsstatus.ABGESCHLOSSEN,"1000");var old=invoice(b,2026,"1000");var corrected=invoice(b,2026,"800");corrected=new UmsatzAbrechnungDTO(b.getId(),2026,2,corrected.erstellt(),corrected.betrag(),43L);
  var ms=List.of(fixtures.move(b,"2026-09-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"1000"),fixtures.move(b,"2026-10-01",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"200"));
  var d=calc(2026,today,List.of(b),ms,List.of(old,corrected),List.of());amount("800",d.umsatz());amount("800",d.zahlungen());amount("800",d.prognose());amount("0",d.forderungen());
 }
 Mietverhaeltnis contract(){var c=new Mietverhaeltnis();c.setId(7L);c.setBeginn(LocalDate.of(2025,1,1));c.setMietobjektId(1L);return c;}
 Buchung period(long id,int year,String value){var b=annual(id,year,value);b.setMietjahr(year);b.setMietverhaeltnisId(7L);b.setAnreise(LocalDate.of(year,1,1).atStartOfDay());b.setAbreise(LocalDate.of(year+1,1,1).atStartOfDay());return b;}
 @Test void fehlendeJahresperiodeWirdAusBekanntemVertragPrognostiziertUndDurchEchtePeriodeErsetzt(){
  var c=contract();var old=period(1,2025,"300");
  var d=calc(2027,today,List.of(old),List.of(),List.of(),List.of(c));amount("300",d.prognose());amount("300",d.jahresmieten());assertTrue(d.positionen().getFirst().geschaetzt());assertNull(d.positionen().getFirst().buchungId());
  var next=period(2,2027,"350");var actual=calc(2027,today,List.of(old,next),List.of(),List.of(),List.of(c));amount("350",actual.prognose());assertEquals(1,actual.positionen().size());
  next.setStatus(Buchungsstatus.STORNIERT);amount("0",calc(2027,today,List.of(old,next),List.of(),List.of(),List.of(c)).prognose());
  c.setEnde(LocalDate.of(2026,12,31));amount("0",calc(2027,today,List.of(old),List.of(),List.of(),List.of(c)).prognose());
 }
 @Test void jahresfremdeZahlungZuEigenerPeriodeBleibtEindeutigZugeordnet(){
  var b=period(1,2027,"300");var m=fixtures.move(b,"2026-12-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"300");
  var d=calc(2027,today,List.of(b),List.of(m),List.of(invoice(b,2027,"300")),List.of());amount("300",d.prognose());amount("0",d.forderungen());amount("0",d.zahlungen());
 }
 @Test void mehrjaehrigeLeistungWirdCentgenauAufgeteilt(){
  var b=booking(1,2026,Buchungsstatus.BESTAETIGT,"100.01");b.setAnreise(LocalDate.of(2026,12,31).atStartOfDay());b.setAbreise(LocalDate.of(2027,1,2).atStartOfDay());
  var a=calc(2026,List.of(b),List.of());var next=calc(2027,List.of(b),List.of());amount("50.01",a.prognose());amount("50.00",next.prognose());amount("100.01",a.prognose().add(next.prognose()));
  b.setStatus(Buchungsstatus.ABRECHENBAR);
  var earned=calc(2026,LocalDate.of(2027,1,1),List.of(b),List.of(),List.of(),List.of());amount("50.01",earned.umsatz());
 }
 @Test void langfristigeEndlicheJahresmieteZaehltJedesVertragsjahr(){
  var b=annual(1,2025,"300");b.setAbreise(LocalDate.of(2028,1,1).atStartOfDay());
  amount("300",calc(2027,List.of(b),List.of()).prognose());amount("0",calc(2028,List.of(b),List.of()).prognose());
 }
 @Test void beideAnsichtenVerwendenExaktDieselbePrognoseAuchMitSchaetzungen(){
  var bs=List.of(booking(1,2027,Buchungsstatus.RESERVIERT,"1000.19"),annual(2,2025,"320.50"));
  var f=calc(2027,bs,List.of());var light=UmsatzBerechnung.ausJahresfinanzen(f,new UmsatzEinstellung());
  var dashboard=FinanzDashboardService.ausJahresfinanzen(f,calc(2026,List.of(),List.of()),new BigDecimal("25000"));
  amount("1320.69",f.prognose());assertEquals(light.prognose(),dashboard.prognose());
  assertEquals(light.prognose(),light.positionen().stream().map(UmsatzDTO.Position::betrag).reduce(BigDecimal.ZERO,BigDecimal::add));
 }
 @Test void anfragenUndAbgelehnteZaehlenNichtAberRealeZahlungenBleibenSichtbar(){
  var b=booking(1,2027,Buchungsstatus.ANFRAGE,"1000");var rejected=booking(2,2027,Buchungsstatus.ABGELEHNT,"2000");
  var m=fixtures.move(b,"2027-01-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"50");
  var d=calc(2027,LocalDate.of(2027,2,1),List.of(b,rejected),List.of(m),List.of(),List.of());amount("0",d.prognose());amount("50",d.zahlungen());
 }
 // Synthetic amounts only: production diagnostics must not be published in this repository.
 @Test void synthetischerVergleichErklaertFehlendenVerbrauch(){
  var confirmed=booking(1,2027,Buchungsstatus.BESTAETIGT,"10000");confirmed.setVerbrauchskostenErlassen(false);
  var reserved=booking(2,2027,Buchungsstatus.RESERVIERT,"2000");reserved.setVerbrauchskostenErlassen(false);
  var boats=annual(3,2025,"400");boats.setStatus(Buchungsstatus.ABGESCHLOSSEN);
  var containers=annual(4,2025,"250");containers.setStatus(Buchungsstatus.ABGESCHLOSSEN);
  var bs=List.of(confirmed,reserved,boats,containers);
  for(var b:bs){var person=new com.kcserver.core.entity.Person();person.setVorname("Test");person.setName("Aggregat");b.setMieter(person);}
  var costs=Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("1234.56"),true,false,true,"Synthetische Verbrauchserwartung bestätigt"),2L,new UmsatzBerechnung.Verbrauch(new BigDecimal("321.09"),true,false,true,"Synthetische Verbrauchserwartung reserviert"));
  var f=VermietungJahresberechnung.calculate(2027,today,bs,List.of(),costs,List.of(),List.of(),List.of(),List.of());
  var historical=FinanzDashboardService.calculate(2027,today,new BigDecimal("25000"),List.of(),bs,List.of());
  amount("12650",historical.prognose());amount("1555.65",f.prognose().subtract(historical.prognose()));
  amount("14205.65",f.prognose());amount("0",f.umsatz());amount("0",f.zahlungen());amount("650",f.jahresmieten());
  amount("11234.56",f.bestaetigt());amount("2321.09",f.reservierungen());
  assertEquals(UmsatzBerechnung.ausJahresfinanzen(f,new UmsatzEinstellung()).prognose(),FinanzDashboardService.ausJahresfinanzen(f,calc(2026,List.of(),List.of()),new BigDecimal("25000")).prognose());
 }
 @Test void zusaetzeWerdenEindeutigDemBekanntenMietobjektZugeordnet(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"100");var a=new UmsatzZusatz();a.setId(8L);a.setDatum(LocalDate.of(2027,1,1));a.setBetrag(new BigDecimal("25"));a.setMietobjekt(b.getMietobjekt().getBezeichnung());a.setQuelle("SONSTIGE");a.setBezeichnung("Zusatzleistung");
  var f=VermietungJahresberechnung.calculate(2027,today,List.of(b),List.of(),Map.of(),List.of(),List.of(a),List.of(),List.of());
  amount("125",f.prognose());assertTrue(f.positionen().stream().allMatch(p->Objects.equals(1L,p.mietobjektId())));
 }

 @Test void mietbereichsaufteilungBleibtProportionalZurVereinbartenNettomiete(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"100");b.setVerbrauchskostenErlassen(false);
  var area=new Mietbereich();area.setBezeichnung("Zweiter Bereich");var pos=new BuchungMietbereich();pos.setBuchung(b);pos.setMietbereich(area);pos.setAnzahl(1);pos.setBerechnungsart(Berechnungsart.BUCHUNG);pos.setVereinbarterPreis(new BigDecimal("300"));
  b.setMietbereiche(List.of(b.getMietbereiche().getFirst(),pos));
  var f=VermietungJahresberechnung.calculate(2027,today,List.of(b),List.of(),Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("100"),true,false)),List.of(),List.of(),List.of(),List.of());
  var light=UmsatzBerechnung.ausJahresfinanzen(f,new UmsatzEinstellung());
  var groups=light.gruppen().stream().filter(g->g.dimension().equals("Mietbereich")).toList();
  amount("125",groups.stream().filter(g->g.bezeichnung().equals("Bereich 1")).findFirst().orElseThrow().erwartet());
  amount("375",groups.stream().filter(g->g.bezeichnung().equals("Zweiter Bereich")).findFirst().orElseThrow().erwartet());
 }

 @ParameterizedTest @EnumSource(value=Buchungsstatus.class,names={"RESERVIERT","BESTAETIGT"})
 void vergangenesDatumAlleinMachtUnabgewickelteKurzzeitbuchungNichtZuTatsaechlichemUmsatz(Buchungsstatus status){
  var d=calc(2026,List.of(booking(1,2026,status,"1000")),List.of());
  amount("0",d.umsatz());amount("1000",d.prognose());
  amount(status==Buchungsstatus.RESERVIERT?"1000":"0",d.reservierungen());
 }

 @ParameterizedTest @CsvSource({"120,119.01", "240,238.03"})
 void bezahlteAbgeschlosseneJahresmietenErzeugenKeineBestaetigteRestplanung(String rent,String earned){
  var b=annual(1,2025,rent);b.setStatus(Buchungsstatus.ABGESCHLOSSEN);
  var payment=fixtures.move(b,"2026-01-15",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,rent);
  var f=calc(2026,List.of(b),List.of(payment));
  amount(rent,f.prognose());amount(rent,f.jahresmieten());amount(rent,f.zahlungen());amount("0",f.forderungen());amount("0",f.bestaetigt());
  amount(earned,f.umsatz());
  var row=f.positionen().stream().filter(p->p.prognose().signum()!=0).findFirst().orElseThrow();
  assertTrue(row.grund().contains("vollständig bezahlt"));assertTrue(row.grund().contains("kein Abrechnungsbeleg hinterlegt"));
  assertTrue(row.grund().contains("kein zusätzlicher Zahlungsanspruch"));
  assertFalse(row.grund().contains("noch nicht abgerechnet"));
  var light=UmsatzBerechnung.ausJahresfinanzen(f,new UmsatzEinstellung());
  assertEquals(f.prognose(),light.prognose());
 }
 @ParameterizedTest @CsvSource({"2026-03-01,80", "2026-12-29,80", "2026-12-30,0"})
 void abgeschlosseneTagesbuchungIstErbrachteLeistungSobaldIhrLeistungstagErreichtIst(String date,String actual){
  var b=booking(1,2026,Buchungsstatus.ABGESCHLOSSEN,"80");var day=LocalDate.parse(date);
  b.setAnreise(day.atTime(10,0));b.setAbreise(day.atTime(16,0));b.setAbschlussRevision(1);
  var payment=fixtures.move(b,"2026-01-15",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"80");
  var f=calc(2026,List.of(b),List.of(payment));
  amount("80",f.prognose());amount("80",f.zahlungen());amount(actual,f.umsatz());amount("0",f.bestaetigt());amount("0",f.forderungen());
 }
 @Test void echteOffeneJahresforderungBleibtVonAbschlussstatusUndLeistungsabgrenzungGetrennt(){
  var b=annual(1,2025,"120");b.setStatus(Buchungsstatus.ABGESCHLOSSEN);
  var moves=List.of(fixtures.move(b,"2026-01-15",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"120"),fixtures.move(b,"2026-02-01",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"20"));
  var f=calc(2026,today,List.of(b),moves,List.of(invoice(b,2026,"120")),List.of());
  amount("120",f.prognose());amount("100",f.zahlungen());amount("20",f.forderungen());amount("0",f.bestaetigt());
  assertTrue(f.positionen().stream().anyMatch(p->p.grund().contains("teilweise bezahlt")));
  assertFalse(f.positionen().stream().anyMatch(p->p.grund().contains("kein zusätzlicher Zahlungsanspruch")));
 }

}
