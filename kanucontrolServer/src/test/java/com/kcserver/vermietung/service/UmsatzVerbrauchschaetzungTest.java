package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import java.math.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class UmsatzVerbrauchschaetzungTest {
 final LocalDate today=LocalDate.of(2026,12,10);
 Buchung booking(long id,int year,int days){
  var b=new UmsatzBerechnungTest().booking(id,year,Buchungsstatus.ABGESCHLOSSEN,"1000");
  b.setAnreise(LocalDate.of(year,6,1).atTime(16,0));b.setAbreise(LocalDate.of(year,6,1).plusDays(days).atTime(14,0));
  b.getMietobjekt().setId(1L);b.getMietbereiche().getFirst().getMietbereich().setId(10L);b.setVerbrauchsarten("STROM");
  var meter=new Zaehler();meter.setId(9L);meter.setBezeichnung("Strom EG");meter.setVerbrauchsart(Verbrauchsart.STROM);meter.setMengeneinheit("kWh");
  b.getMietbereiche().getFirst().getMietbereich().setZaehler(Set.of(meter));return b;
 }
 Buchung target(){var b=booking(100,2027,4);b.setStatus(Buchungsstatus.RESERVIERT);return b;}
 Verbrauchskosten tariff(Buchung b){var t=new Verbrauchskosten();t.setId(1L);t.setBezeichnung("Strom");t.setMietobjekt(b.getMietobjekt());t.setVerbrauchsart(Verbrauchsart.STROM);t.setAbrechnungsart(Verbrauchsabrechnungsart.ZAEHLERSTAND);t.setMengeneinheit("kWh");t.setPreise(List.of(new Verbrauchspreis(LocalDate.of(2020,1,1),null,new BigDecimal("0.50"))));return t;}
 BuchungVerbrauchskosten sample(Buchung b,String amount){var s=new BuchungVerbrauchskosten();s.setBuchung(b);s.setVerbrauchsart(Verbrauchsart.STROM);s.setAbrechnungsart(Verbrauchsabrechnungsart.ZAEHLERSTAND);s.setZaehlerId(9L);s.setMengeneinheit("kWh");s.setVerbrauch(new BigDecimal(amount));s.setKosten(new BigDecimal("999"));s.setPreis(new BigDecimal("99"));return s;}
 UmsatzBerechnung.Verbrauch calc(Buchung b,List<BuchungVerbrauchskosten> history){return UmsatzVerbrauchschaetzung.berechne(b,List.of(tariff(b)),history,List.of(),today);}
 void amount(String v,BigDecimal actual){assertEquals(0,new BigDecimal(v).compareTo(actual));}
 @Test void gewichteterTagesverbrauchMitAktuellemTarifStattAltenEurobetraegen(){
  var b=target();var d=calc(b,List.of(sample(booking(1,2024,2),"20"),sample(booking(2,2025,4),"60")));
  amount("26.67",d.betrag());assertTrue(d.vollstaendig());assertTrue(d.geschaetzt());assertFalse(d.finalisiert());assertTrue(d.hinweis().contains("2024, 2025"));assertTrue(d.hinweis().contains("2 abgeschlossene Vorjahresbuchungen"));
 }
 @Test void keineFremdenObjekteBereicheZaehlerEinheitenOderUnabgeschlosseneJahre(){
  var b=target();var wrongObject=booking(2,2025,2);wrongObject.getMietobjekt().setId(2L);
  var wrongArea=booking(3,2025,2);wrongArea.getMietbereiche().getFirst().getMietbereich().setId(11L);
  var unfinished=booking(4,2025,2);unfinished.setStatus(Buchungsstatus.ABRECHENBAR);
  var unit=sample(booking(5,2025,2),"999");unit.setMengeneinheit("m³");var meter=sample(booking(6,2025,2),"999");meter.setZaehlerId(42L);
  var negative=sample(booking(7,2025,2),"-5");
  var d=calc(b,List.of(sample(booking(1,2024,2),"20"),sample(wrongObject,"999"),sample(wrongArea,"999"),sample(unfinished,"999"),unit,meter,negative,sample(booking(8,2027,2),"999")));
  amount("20",d.betrag());assertTrue(d.hinweis().contains("1 abgeschlossene Vorjahresbuchungen"));
 }
 @Test void ohneVergleichsdatenBleibtDieLueckeSichtbar(){var d=calc(target(),List.of());amount("0",d.betrag());assertFalse(d.vollstaendig());assertFalse(d.geschaetzt());assertTrue(d.hinweis().contains("Keine vergleichbaren Vorjahresverbräuche"));}
 @Test void nullverbrauchIstEineGueltigeSchaetzung(){var d=calc(target(),List.of(sample(booking(1,2025,2),"0")));amount("0",d.betrag());assertTrue(d.vollstaendig());assertTrue(d.geschaetzt());}
 @Test void doppelteSnapshotsWerdenNichtDoppeltGezaehlt(){var b=booking(1,2025,2);var d=calc(target(),List.of(sample(b,"20"),sample(b,"20")));assertFalse(d.vollstaendig());amount("0",d.betrag());}
 @Test void fehlendeMietbereichsIdsWerdenNichtAlsGleicheBereicheGewertet(){var b=target();b.getMietbereiche().getFirst().getMietbereich().setId(null);var old=booking(1,2025,2);old.getMietbereiche().getFirst().getMietbereich().setId(null);assertFalse(calc(b,List.of(sample(old,"20"))).vollstaendig());}
 @Test void pauschaleUndTagespreisBleibenNebenGeschaetztemVerbrauchErhalten(){
  var b=target();b.setVerbrauchsarten("STROM,GAS,WASSER");var gas=tariff(b);gas.setVerbrauchsart(Verbrauchsart.GAS);gas.setAbrechnungsart(Verbrauchsabrechnungsart.TAGESPREIS);gas.setPreise(List.of(new Verbrauchspreis(LocalDate.of(2020,1,1),null,new BigDecimal("4"))));
  var water=tariff(b);water.setVerbrauchsart(Verbrauchsart.WASSER);water.setAbrechnungsart(Verbrauchsabrechnungsart.PAUSCHALE);water.setPreise(List.of(new Verbrauchspreis(LocalDate.of(2020,1,1),null,new BigDecimal("5"))));
  var d=UmsatzVerbrauchschaetzung.berechne(b,List.of(tariff(b),gas,water),List.of(sample(booking(1,2025,2),"20")),List.of(),today);amount("41",d.betrag());assertTrue(d.vollstaendig());
 }
 @Test void aktuelleVorschauHatVorrangVorDurchschnitt(){
  var b=target();var dto=new com.kcserver.vermietung.dto.VerbrauchskostenVorschauDTO(9L,"Strom EG","Strom",Verbrauchsart.STROM,Verbrauchsabrechnungsart.ZAEHLERSTAND,"kWh",new BigDecimal("0.5"),null,null,null,null,null,null,new BigDecimal("7"),true,null);
  var d=UmsatzVerbrauchschaetzung.berechne(b,List.of(tariff(b)),List.of(sample(booking(1,2025,2),"20")),List.of(dto),today);amount("7",d.betrag());assertTrue(d.vollstaendig());assertFalse(d.geschaetzt());
 }
}
