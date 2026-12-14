package com.kcserver.vermietung.service;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import java.math.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
class UmsatzBerechnungTest {
 final LocalDate today=LocalDate.of(2026,6,1);
 final UmsatzEinstellung config=new UmsatzEinstellung();
 Buchung booking(long id,int year,Buchungsstatus status,String rent){
  var b=new Buchung();b.setId(id);b.setBuchungsnummer(year+"-"+id);b.setStatus(status);b.setBuchungsquelle(Buchungsquelle.DIREKT);
  b.setAnreise(LocalDate.of(year,8,1).atTime(16,0));b.setAbreise(LocalDate.of(year,8,3).atTime(14,0));
  var object=new Mietobjekt();object.setId(id);object.setBezeichnung("Objekt "+id);b.setMietobjekt(object);
  var area=new Mietbereich();area.setBezeichnung("Bereich "+id);
  var pos=new BuchungMietbereich();pos.setBuchung(b);pos.setMietbereich(area);pos.setVereinbarterPreis(new BigDecimal(rent));pos.setAnzahl(1);pos.setBerechnungsart(Berechnungsart.BUCHUNG);b.setMietbereiche(List.of(pos));
  return b;
 }
 BuchungFinanzbewegung move(Buchung b,String date,Finanzkategorie cat,Finanzbewegungsart art,String amount){
  var m=new BuchungFinanzbewegung();m.setBuchung(b);m.setDatum(LocalDate.parse(date));m.setKategorie(cat);m.setArt(art);m.setBetrag(new BigDecimal(amount));return m;
 }
 UmsatzDTO calc(int year,List<Buchung> bs,List<BuchungFinanzbewegung> ms,Map<Long,UmsatzBerechnung.Verbrauch> vs,List<UmsatzPlanung> ps){return UmsatzBerechnung.calculate(year,today,config,bs,ms,vs,ps,List.of());}
 UmsatzDTO calc(List<Buchung> bs,List<BuchungFinanzbewegung> ms){return calc(2026,bs,ms,Map.of(),List.of());}
 void amount(String expected,BigDecimal actual){assertEquals(0,new BigDecimal(expected).compareTo(actual),"expected "+expected+", was "+actual);}
 @ParameterizedTest @CsvSource({"0.00,GRUEN,false","18999.99,GRUEN,false","19000.00,GELB,false","21999.99,GELB,false","22000.00,ROT,false","24999.99,ROT,false","25000.00,ROT,true","25000.01,ROT,true"})
 void grenzwerte(String value,String status,boolean warn){
  var b=booking(1,2026,Buchungsstatus.RESERVIERT,value);var d=calc(List.of(b),List.of());assertEquals(status,d.status());assertEquals(warn,d.grenzwarnung());amount(value,d.prognose());amount(new BigDecimal("25000").subtract(new BigDecimal(value)).toPlainString(),d.spielraum());
 }
 @Test void alleObjekteQuellenUndStatusInklusiveAbgerechneterOffenerBetraege(){
  var a=booking(1,2026,Buchungsstatus.RESERVIERT,"100");var b=booking(2,2026,Buchungsstatus.BESTAETIGT,"200");b.setHerkunft("HOMEPAGE");
  var c=booking(3,2026,Buchungsstatus.ABGESCHLOSSEN,"300");c.setBuchungsquelle(Buchungsquelle.AIRBNB);
  var d=calc(List.of(a,b,c,booking(4,2026,Buchungsstatus.ANFRAGE,"9000"),booking(5,2026,Buchungsstatus.ABGELEHNT,"9000")),List.of(move(c,"2026-04-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"50")));
  amount("50",d.vereinnahmt());amount("550",d.erwartet());amount("600",d.prognose());
  assertEquals(Set.of("DIREKT","HOMEPAGE","AIRBNB"),d.positionen().stream().map(UmsatzDTO.Position::quelle).collect(java.util.stream.Collectors.toSet()));
  for(String dim:List.of("Mietobjekt","Mietbereich","Buchungsquelle","Buchungsstatus","Monat"))amount("600",d.gruppen().stream().filter(g->g.dimension().equals(dim)).map(g->g.vereinnahmt().add(g.erwartet())).reduce(BigDecimal.ZERO,BigDecimal::add));
 }
 @Test void teilzahlungenUndAnzahlungenFuerFolgejahreWerdenNichtDoppeltGezaehlt(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"1000");b.setAnzahlungBetrag(new BigDecimal("300"));b.setReservierungMailGesendetAm(Instant.parse("2026-02-01T10:00:00Z"));
  var ms=List.of(move(b,"2026-02-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"100"));
  var d=calc(List.of(b),ms);amount("100",d.vereinnahmt());amount("0",d.erwartet());amount("100",d.prognose());
  var next=calc(2027,List.of(b),ms,Map.of(),List.of());amount("0",next.vereinnahmt());amount("900",next.erwartet());
 }
 @Test void jahreswechselNachZahlungsfristUndNichtMietbeginn(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"1000");b.setAnreise(LocalDateTime.of(2027,1,3,16,0));b.setAbreise(LocalDateTime.of(2027,1,5,14,0));b.setAnzahlungBetrag(new BigDecimal("300"));
  var ms=List.of(move(b,"2025-12-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"300"));
  var d=calc(List.of(b),ms);amount("0",d.vereinnahmt());amount("700",d.erwartet());assertEquals(LocalDate.of(2026,12,27),d.positionen().getFirst().datum());
  amount("0",calc(2027,List.of(b),ms,Map.of(),List.of()).prognose());
 }
 @Test void stornierungEinbehaltRueckzahlungenUndAbrechnungskorrektur(){
  var b=booking(1,2026,Buchungsstatus.STORNIERT,"1000");b.setStornoEinbehalt(new BigDecimal("100"));
  var ms=List.of(move(b,"2026-02-01",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"300"),move(b,"2026-03-01",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"200"));
  var d=calc(List.of(b),ms);amount("100",d.vereinnahmt());amount("0",d.erwartet());
  b.setStornoEinbehalt(BigDecimal.ZERO);var refunded=new ArrayList<>(ms);refunded.add(move(b,"2026-04-01",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"100"));amount("0",calc(List.of(b),refunded).prognose());
  b.setStatus(Buchungsstatus.ABGESCHLOSSEN);amount("1100",calc(2026,List.of(b),ms,Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("100"),true,true)),List.of()).prognose());
  amount("1150",calc(2026,List.of(b),ms,Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("150"),true,true)),List.of()).prognose());
 }
 @Test void kautionAusgeschlossenVerrechnungGenauEinmal(){
  var b=booking(1,2026,Buchungsstatus.ABGESCHLOSSEN,"0");var ms=List.of(move(b,"2026-02-01",Finanzkategorie.KAUTION,Finanzbewegungsart.EINGANG,"500"),move(b,"2026-03-01",Finanzkategorie.KAUTION,Finanzbewegungsart.VERRECHNUNG,"100"),move(b,"2026-03-01",Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.VERRECHNUNG,"100"),move(b,"2026-03-01",Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,"400"));
  var d=calc(2026,List.of(b),ms,Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("100"),true,true)),List.of());amount("100",d.vereinnahmt());amount("0",d.erwartet());
 }
 @Test void airbnbBetraegeZaehlenUnveraendertOhneZusaetzlichenPruefhinweis(){var b=booking(1,2026,Buchungsstatus.RESERVIERT,"1000");b.setBuchungsquelle(Buchungsquelle.AIRBNB);var d=calc(List.of(b),List.of());amount("1000",d.prognose());assertFalse(d.hinweise().stream().anyMatch(h->h.contains("Airbnb-Brutto")||h.contains("Provision")));}
 @Test void schaetzungErkennbarUndEndabrechnungErsetztSie(){
  var b=booking(1,2026,Buchungsstatus.BESTAETIGT,"1000");b.setExtraReinigungBetrag(new BigDecimal("50"));
  var p=new UmsatzPlanung();p.setBuchungId(1L);p.setVerbrauchSchaetzung(new BigDecimal("100"));
  var d=calc(2026,List.of(b),List.of(),Map.of(),List.of(p));amount("1150",d.erwartet());assertTrue(d.positionen().stream().anyMatch(UmsatzDTO.Position::geschaetzt));
  var finalData=calc(2026,List.of(b),List.of(),Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("80"),true,true)),List.of(p));amount("1130",finalData.prognose());assertFalse(finalData.positionen().stream().anyMatch(UmsatzDTO.Position::geschaetzt));
 }
 @Test void fehlendeDatenBleibenAuchBeiKostenloserMieteSichtbar(){var b=booking(1,2026,Buchungsstatus.BESTAETIGT,"0");assertTrue(calc(List.of(b),List.of()).hinweise().stream().anyMatch(h->h.contains("unvollständig")));}
 @Test void vordatierteZahlungAlsErwartungOhneDoppelteRestforderung(){var b=booking(1,2026,Buchungsstatus.BESTAETIGT,"1000");var d=calc(List.of(b),List.of(move(b,"2026-07-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"400")));amount("0",d.vereinnahmt());amount("1000",d.erwartet());}
 @Test void fruehereUndSpaetereZahlungenBleibenInIhrenKalenderjahren(){
  var b=booking(1,2025,Buchungsstatus.STORNIERT,"1000");var ms=List.of(move(b,"2025-03-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"1000"),move(b,"2026-02-01",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"100"));
  amount("1000",calc(2025,List.of(b),ms,Map.of(),List.of()).vereinnahmt());amount("-100",calc(List.of(b),ms).vereinnahmt());
 }
 @Test void ueberfaelligeForderungBleibtOhneUebertragImUrspruenglichenJahr(){
  var b=booking(1,2025,Buchungsstatus.ABGESCHLOSSEN,"1000");b.setAnzahlungBetrag(new BigDecimal("300"));
  amount("1000",calc(2025,List.of(b),List.of(),Map.of(),List.of()).erwartet());
  amount("0",calc(2026,List.of(b),List.of(),Map.of(),List.of()).prognose());
  amount("0",calc(2027,List.of(b),List.of(),Map.of(),List.of()).prognose());
 }
 @Test void expliziteTermineUebersteuernAnnahmen(){var b=booking(1,2027,Buchungsstatus.RESERVIERT,"1000");var p=new UmsatzPlanung();p.setBuchungId(1L);p.setMiete(LocalDate.of(2026,12,15));var d=calc(2026,List.of(b),List.of(),Map.of(),List.of(p));amount("1000",d.erwartet());assertFalse(d.positionen().getFirst().terminGeschaetzt());}
 @Test void sonstigeEinnahmenUndNegativeKorrekturen(){var z=new UmsatzZusatz();z.setId(1L);z.setBezeichnung("Vermietung Korrektur");z.setDatum(LocalDate.of(2026,2,1));z.setBetrag(new BigDecimal("-25"));z.setVereinnahmt(true);z.setQuelle("SONSTIGE");var d=UmsatzBerechnung.calculate(2026,today,config,List.of(),List.of(),Map.of(),List.of(),List.of(z));amount("-25",d.prognose());amount("25025",d.spielraum());}
 @Test void unbefristeteJahresmieteFuerAktuellesUndFolgejahr(){var b=booking(1,2025,Buchungsstatus.BESTAETIGT,"1000");b.setAbreise(LocalDateTime.of(3000,12,31,14,0));b.getMietbereiche().getFirst().setBerechnungsart(Berechnungsart.GANZJAEHRIG);var ms=List.of(move(b,"2025-03-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"1000"),move(b,"2026-02-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"400"));amount("400",calc(List.of(b),ms).vereinnahmt());amount("600",calc(List.of(b),ms).erwartet());amount("1000",calc(2027,List.of(b),ms,Map.of(),List.of()).erwartet());}
 @Test void mehrereBereicheWerdenProportionalMitCentsOhneMehrfachzaehlungVerteilt(){
  var b=booking(1,2026,Buchungsstatus.STORNIERT,"200");var p=new BuchungMietbereich();p.setBuchung(b);p.setAnzahl(1);p.setVereinbarterPreis(new BigDecimal("100"));p.setBerechnungsart(Berechnungsart.BUCHUNG);var area=new Mietbereich();area.setBezeichnung("Bereich 2");p.setMietbereich(area);b.setMietbereiche(List.of(b.getMietbereiche().getFirst(),p));
  var d=calc(List.of(b),List.of(move(b,"2026-03-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"100"),move(b,"2026-04-01",Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,"0.01")));
  var groups=d.gruppen().stream().filter(g->g.dimension().equals("Mietbereich")).toList();assertEquals(2,groups.size());amount("66.66",groups.getFirst().vereinnahmt());amount("33.33",groups.getLast().vereinnahmt());amount("99.99",groups.stream().map(UmsatzDTO.Gruppe::vereinnahmt).reduce(BigDecimal.ZERO,BigDecimal::add));
 }

 @Test void jahreswechselVerschiebtWederMieteNochNebenkostenOderAnzahlung(){
  var b=booking(1,2026,Buchungsstatus.BESTAETIGT,"1000");b.setAnzahlungBetrag(new BigDecimal("300"));
  b.setReservierungMailGesendetAm(Instant.parse("2026-01-03T10:00:00Z"));
  var costs=Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("100"),true,true));
  for(var stand:List.of(LocalDate.of(2026,12,10),LocalDate.of(2026,12,31),LocalDate.of(2027,1,1))){
   var old=UmsatzBerechnung.calculate(2026,stand,config,List.of(b),List.of(),costs,List.of(),List.of());amount("1100",old.erwartet());
   assertTrue(old.positionen().stream().allMatch(p->p.datum().getYear()==2026));
   amount("0",UmsatzBerechnung.calculate(2027,stand,config,List.of(b),List.of(),costs,List.of(),List.of()).prognose());
  }
 }
 @Test void tatsaechlicheSpaetzahlungZaehltImZahlungsjahrOhneOffenenRestZuUebertragen(){
  var b=booking(1,2025,Buchungsstatus.ABGESCHLOSSEN,"1000");
  var history=List.of(move(b,"2026-02-01",Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"400"));
  var old=calc(2025,List.of(b),history,Map.of(),List.of());amount("600",old.erwartet());amount("0",old.vereinnahmt());
  var current=calc(List.of(b),history);amount("400",current.vereinnahmt());amount("0",current.erwartet());amount("400",current.prognose());
 }

 @Test void nachtraeglicheErfassungAlterBuchungenVerschiebtKeineAnzahlung(){
  var b=booking(1,2025,Buchungsstatus.ABRECHENBAR,"1000");b.setAnzahlungBetrag(new BigDecimal("375"));
  org.springframework.test.util.ReflectionTestUtils.setField(b,"createdAt",Instant.parse("2026-02-01T10:00:00Z"));
  amount("0",calc(2026,List.of(b),List.of(),Map.of(),List.of()).erwartet());
  b.setReservierungMailGesendetAm(Instant.parse("2026-03-01T10:00:00Z"));
  amount("0",calc(2026,List.of(b),List.of(),Map.of(),List.of()).erwartet());
  var old=calc(2025,List.of(b),List.of(),Map.of(),List.of());amount("1000",old.erwartet());
  assertTrue(old.positionen().stream().filter(p->p.grund().startsWith("Offene Anzahlung")).allMatch(UmsatzDTO.Position::terminGeschaetzt));
 }

 @Test void erlassIgnoriertVerbrauchUndManuelleSchaetzungAberNichtReinigung(){
  var b=booking(1,2026,Buchungsstatus.BESTAETIGT,"1000");b.setVerbrauchskostenErlassen(true);b.setExtraReinigungBetrag(new BigDecimal("30"));
  var p=new UmsatzPlanung();p.setBuchungId(1L);p.setJahr(2026);p.setVerbrauchSchaetzung(new BigDecimal("500"));
  var d=calc(2026,List.of(b),List.of(),Map.of(1L,new UmsatzBerechnung.Verbrauch(new BigDecimal("200"),false,false)),List.of(p));
  amount("1030",d.prognose());assertFalse(d.hinweise().stream().anyMatch(h->h.contains("Verbrauchskosten fehlen")));
 }
 @Test void frueheReservierungOderErfassungIstKeinUmsatzImVorjahr(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"1000");b.setAnzahlungBetrag(new BigDecimal("300"));
  org.springframework.test.util.ReflectionTestUtils.setField(b,"createdAt",Instant.parse("2026-03-01T10:00:00Z"));
  b.setReservierungMailGesendetAm(Instant.parse("2026-04-01T10:00:00Z"));
  amount("0",calc(List.of(b),List.of()).prognose());amount("1000",calc(2027,List.of(b),List.of(),Map.of(),List.of()).erwartet());
 }
 @Test void geplanterFrueherAnzahlungsterminOhneZahlungZaehltImMietjahr(){
  var b=booking(1,2027,Buchungsstatus.RESERVIERT,"1000");b.setAnzahlungBetrag(new BigDecimal("300"));
  var p=new UmsatzPlanung();p.setBuchungId(1L);p.setAnzahlung(LocalDate.of(2026,12,15));
  amount("0",calc(2026,List.of(b),List.of(),Map.of(),List.of(p)).prognose());
  var next=calc(2027,List.of(b),List.of(),Map.of(),List.of(p));amount("1000",next.erwartet());
  assertTrue(next.positionen().stream().filter(row->row.grund().startsWith("Offene Anzahlung")).allMatch(row->row.terminGeschaetzt()&&row.datum().getYear()==2027));
 }
 @Test void vordatierterEingangVorMietjahrZaehltErstNachTatsaechlichemZahlungsdatum(){
  var b=booking(1,2027,Buchungsstatus.BESTAETIGT,"1000");b.setAnzahlungBetrag(new BigDecimal("300"));
  var ms=List.of(move(b,"2026-12-20",Finanzkategorie.ANZAHLUNG,Finanzbewegungsart.EINGANG,"300"));
  var before=LocalDate.of(2026,12,11);var after=LocalDate.of(2026,12,20);
  amount("0",UmsatzBerechnung.calculate(2026,before,config,List.of(b),ms,Map.of(),List.of(),List.of()).prognose());
  amount("1000",UmsatzBerechnung.calculate(2027,before,config,List.of(b),ms,Map.of(),List.of(),List.of()).erwartet());
  amount("300",UmsatzBerechnung.calculate(2026,after,config,List.of(b),ms,Map.of(),List.of(),List.of()).vereinnahmt());
  amount("700",UmsatzBerechnung.calculate(2027,after,config,List.of(b),ms,Map.of(),List.of(),List.of()).erwartet());
 }
}
