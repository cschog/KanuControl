package com.kcserver.unit;
import com.kcserver.core.entity.Person;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import com.kcserver.vermietung.service.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class BuchungKatalogpreisTest {
 final BuchungRepository bookings=mock(BuchungRepository.class);
 final MietpreisRepository prices=mock(MietpreisRepository.class);
 final MietbereichRepository areas=mock(MietbereichRepository.class);
 final Buchung b=new Buchung();final Mietobjekt obj=new Mietobjekt();final Mietbereich area=new Mietbereich();final BuchungMietbereich position=new BuchungMietbereich();
 BuchungService service;BuchungDTO dto;
 @BeforeEach void setup(){
  var persons=mock(com.kcserver.kjfp.repository.PersonRepository.class);var person=new Person();person.setId(1L);person.setKjfpSichtbar(true);when(persons.findLockedById(1L)).thenReturn(Optional.of(person));
  obj.setId(7L);obj.setAnreisezeit(LocalTime.of(16,0));obj.setAbreisezeit(LocalTime.of(14,0));obj.setDirektbuchungAktiv(true);
  var objects=mock(MietobjektRepository.class);when(objects.findById(7L)).thenReturn(Optional.of(obj));
  area.setId(3L);area.setMietobjekt(obj);area.setBezeichnung("EG mit Wiese");area.setBerechnungsart(Berechnungsart.TAG);when(areas.findAllById(List.of(3L))).thenReturn(List.of(area));
  b.setId(24L);b.setBuchungsnummer("2026-024");b.setMieter(person);b.setMietobjekt(obj);b.setStatus(Buchungsstatus.ABRECHENBAR);b.setBuchungsquelle(Buchungsquelle.DIREKT);b.setAnreise(LocalDateTime.of(2026,7,10,16,0));b.setAbreise(LocalDateTime.of(2026,7,12,14,0));b.setRabattart(Rabattart.VEREIN);
  position.setId(8L);position.setBuchung(b);position.setMietbereich(area);position.setAnzahl(1);position.setVereinbarterPreis(new BigDecimal("900.00"));position.setBerechnungsart(Berechnungsart.BUCHUNG);position.setRabattwertTyp(RabattwertTyp.PROZENTUAL);position.setRabattwert(new BigDecimal("50"));b.getMietbereiche().add(position);
  when(bookings.findLockedById(24L)).thenReturn(Optional.of(b));
  service=new BuchungService(bookings,mock(MieterRepository.class),null,persons,mock(com.kcserver.core.repository.VereinRepository.class),objects,areas,prices,mock(MietbereichRabattRepository.class),null,null,mock(VerbrauchsabrechnungService.class),mock(BuchungVerbrauchskostenRepository.class),mock(BuchungFinanzbewegungRepository.class),null, org.mockito.Mockito.mock(com.kcserver.vermietung.service.VermietungAenderungsprotokoll.class));
  dto=new BuchungDTO();dto.setMieterId(1L);dto.setMietobjektId(7L);dto.setAnreise(b.getAnreise());dto.setAbreise(b.getAbreise());dto.setRabattart(Rabattart.VEREIN);var row=new BuchungMietbereichDTO();row.setMietbereichId(3L);row.setAnzahl(1);dto.setPositionen(List.of(row));
 }
 void katalog(String value){var p=new Mietpreis();p.setPreis(new BigDecimal(value));when(prices.findFirstByMietbereichIdAndBuchungsquelleAndGueltigAbLessThanEqualOrderByGueltigAbDesc(3L,Buchungsquelle.DIREKT,LocalDate.of(2026,7,10))).thenReturn(Optional.of(p));}
 void aktivieren(){dto.setMietpreiseNeuBerechnen(true);dto.setMietpreisStichtag(LocalDate.of(2026,7,10));}
 @Test void speichernBewahrtHausregelStandDerBuchung(){
  obj.setHausregelnErforderlich(false);service.update(24L,dto);assertTrue(b.isHausregelnErforderlich());
  b.setHausregelnErforderlich(false);obj.setHausregelnErforderlich(true);service.update(24L,dto);assertFalse(b.isHausregelnErforderlich());
 }
 @Test void abgeschlosseneJahresmieteGibtKeinenBestandFrei(){
  b.setStatus(Buchungsstatus.BESTAETIGT);b.setAbreise(LocalDateTime.of(3000,12,31,14,0));dto.setUnbefristet(true);dto.setAbreise(null);area.setBestand(1);position.setBerechnungsart(Berechnungsart.GANZJAEHRIG);
  var alt=new Buchung();alt.setId(99L);alt.setMietobjekt(obj);alt.setStatus(Buchungsstatus.ABGESCHLOSSEN);alt.setBuchungsquelle(Buchungsquelle.DIREKT);alt.setAbreise(b.getAbreise());
  var p=new BuchungMietbereich();p.setBuchung(alt);p.setMietbereich(area);p.setAnzahl(1);p.setBerechnungsart(Berechnungsart.GANZJAEHRIG);alt.getMietbereiche().add(p);
  when(bookings.findByStatusInAndAnreiseLessThanAndAbreiseGreaterThanAndIdNot(anyCollection(),any(),any(),eq(24L))).thenReturn(List.of(alt));
  assertTrue(assertThrows(IllegalArgumentException.class,()->service.update(24L,dto)).getMessage().contains("Nicht genügend Bestand"));
 }
 @Test void extraReinigungWirdGespeichertGeaendertUndEntfernt(){
  dto.setAbrechnungRevision(b.getAbrechnungRevision());dto.setExtraReinigungBetrag(new BigDecimal("30.00"));
  assertEquals(new BigDecimal("30.00"),service.update(24L,dto).getExtraReinigungBetrag());
  dto.setAbrechnungRevision(b.getAbrechnungRevision());dto.setExtraReinigungBetrag(new BigDecimal("47.85"));
  assertEquals(new BigDecimal("47.85"),service.update(24L,dto).getExtraReinigungBetrag());
  dto.setAbrechnungRevision(b.getAbrechnungRevision());dto.setExtraReinigungBetrag(null);
  assertNull(service.update(24L,dto).getExtraReinigungBetrag());
 }
 @Test void extraReinigungPrueftBetragUndRevision(){
  dto.setExtraReinigungBetrag(new BigDecimal("30.00"));
  assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));
  dto.setAbrechnungRevision(b.getAbrechnungRevision());
  for(var wert:List.of("0","-1","1.234","10000000000")){
   dto.setExtraReinigungBetrag(new BigDecimal(wert));
   assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));
  }
 }
 @Test void manuelleSperrueberschreibungWirdImSpeicherpfadGeprueft(){
  var andere=new Buchung();andere.setId(99L);andere.setBuchungsnummer("2026-099");andere.setMietobjekt(obj);andere.setStatus(Buchungsstatus.BESTAETIGT);andere.setAnreise(b.getAnreise().minusDays(2));andere.setAbreise(b.getAnreise().minusHours(1));andere.setPufferNachStunden(24);
  when(bookings.findByMietobjektIdAndStatusIn(eq(7L),any())).thenReturn(List.of(andere));
  assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));
  dto.setPufferFreigabe(Buchungspuffer.pruefung(b,List.of(andere)).pruefsumme());
  assertDoesNotThrow(()->service.update(24L,dto));assertNotNull(b.getPufferFreigabe());
 }
 @Test void pufferFreigabeHebtBestandspruefungNichtAuf(){
  b.setStatus(Buchungsstatus.BESTAETIGT);area.setBestand(1);
  var andere=new Buchung();andere.setId(99L);andere.setMietobjekt(obj);andere.setStatus(Buchungsstatus.BESTAETIGT);andere.setAnreise(b.getAnreise());andere.setAbreise(b.getAbreise());
  var p=new BuchungMietbereich();p.setBuchung(andere);p.setMietbereich(area);p.setAnzahl(1);andere.getMietbereiche().add(p);
  when(bookings.findByStatusInAndAnreiseLessThanAndAbreiseGreaterThanAndIdNot(any(),any(),any(),eq(24L))).thenReturn(List.of(andere));
  dto.setPufferFreigabe("beliebig");
  assertTrue(assertThrows(IllegalArgumentException.class,()->service.update(24L,dto)).getMessage().contains("Nicht genügend Bestand"));
 }
 @Test void normalSpeichernBewahrtExcelPauschale(){
  service.update(24L,dto);assertEquals(new BigDecimal("900.00"),position.getVereinbarterPreis());assertEquals(Berechnungsart.BUCHUNG,position.getBerechnungsart());assertEquals(new BigDecimal("450.00"),BuchungPreiskalkulation.miete(b));verifyNoInteractions(prices);
 }
 @Test void optInUebernimmtTagespreisUndErhaeltRabattregel(){
  aktivieren();katalog("300.00");var result=service.update(24L,dto);
  assertEquals(new BigDecimal("300.00"),position.getVereinbarterPreis());assertEquals(Berechnungsart.TAG,position.getBerechnungsart());assertEquals(new BigDecimal("600.00"),BuchungPreiskalkulation.preis(position));assertEquals(new BigDecimal("300.00"),BuchungPreiskalkulation.miete(b));assertEquals(new BigDecimal("50"),position.getRabattwert());assertEquals(Buchungsstatus.ABRECHENBAR,b.getStatus());assertFalse(result.isMietpreiseNeuBerechnen());verify(bookings).flush();
 }
 @Test void berechnungsartStammtAusKatalogNichtFestAusTag(){
  aktivieren();katalog("150.00");area.setBerechnungsart(Berechnungsart.BUCHUNG);service.update(24L,dto);assertEquals(Berechnungsart.BUCHUNG,position.getBerechnungsart());assertEquals(new BigDecimal("150.00"),BuchungPreiskalkulation.preis(position));
 }
 @Test void fehlenderKatalogpreisKannNichtGespeichertWerden(){
  aktivieren();assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));assertEquals(new BigDecimal("900.00"),position.getVereinbarterPreis());verify(bookings,never()).flush();
 }
 @Test void neuberechnungErfordertAusdruecklichenStichtag(){
  dto.setMietpreiseNeuBerechnen(true);assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));verifyNoInteractions(prices);verify(bookings,never()).flush();
 }
 @Test void stornoErlaubtKeinePreisneuberechnung(){
  aktivieren();b.setStatus(Buchungsstatus.STORNIERT);assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));verifyNoInteractions(prices);verify(bookings,never()).flush();
 }
 @Test void jahresmieteVerwendetJahresbeginnUndBewahrtSpaeterDenSnapshot(){
  b.setMietjahr(2026);b.setAnreise(LocalDateTime.of(2026,1,1,0,0));b.setAbreise(LocalDateTime.of(2027,1,1,0,0));
  dto.setAnreise(b.getAnreise());dto.setAbreise(b.getAbreise());area.setBerechnungsart(Berechnungsart.GANZJAEHRIG);aktivieren();
  var preis=new Mietpreis();preis.setPreis(new BigDecimal("300.00"));
  when(prices.findFirstByMietbereichIdAndBuchungsquelleAndGueltigAbLessThanEqualOrderByGueltigAbDesc(3L,Buchungsquelle.DIREKT,LocalDate.of(2026,1,1))).thenReturn(Optional.of(preis));
  service.update(24L,dto);assertEquals(new BigDecimal("300.00"),position.getVereinbarterPreis());
  clearInvocations(prices);preis.setPreis(new BigDecimal("320.00"));dto.setMietpreiseNeuBerechnen(false);service.update(24L,dto);
  assertEquals(new BigDecimal("300.00"),position.getVereinbarterPreis());verifyNoInteractions(prices);
 }
 @Test void individuellerPreisWirdGespeichertUndOhneErneuteEingabeBeibehalten(){
  dto.getPositionen().getFirst().setIndividuellerPreis(new BigDecimal("10.00"));dto.setAbrechnungRevision(b.getAbrechnungRevision());
  service.update(24L,dto);assertEquals(new BigDecimal("10.00"),position.getVereinbarterPreis());assertEquals(Berechnungsart.BUCHUNG,position.getBerechnungsart());verifyNoInteractions(prices);
  dto.getPositionen().getFirst().setIndividuellerPreis(null);dto.getPositionen().getFirst().setAnzahl(2);service.update(24L,dto);assertEquals(new BigDecimal("10.00"),position.getVereinbarterPreis());
 }
 @Test void neuePositionMitIndividuellemPreisBrauchtKeinenKatalogeintrag(){
  b.getMietbereiche().clear();dto.getPositionen().getFirst().setIndividuellerPreis(new BigDecimal("10.00"));dto.setAbrechnungRevision(b.getAbrechnungRevision());
  service.update(24L,dto);assertEquals(new BigDecimal("10.00"),b.getMietbereiche().getFirst().getVereinbarterPreis());assertEquals(Berechnungsart.TAG,b.getMietbereiche().getFirst().getBerechnungsart());verifyNoInteractions(prices);
 }
 @Test void individuellePreisePruefenWerteUndRevision(){
  var p=dto.getPositionen().getFirst();p.setIndividuellerPreis(BigDecimal.TEN);assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));
  for(var wert:List.of("-1","0.001","100000000")){dto.setAbrechnungRevision(b.getAbrechnungRevision());p.setIndividuellerPreis(new BigDecimal(wert));assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));}
 }
 @Test void nullEuroIstZulaessigUndStorniertePreiseSindGesperrt(){
  dto.getPositionen().getFirst().setIndividuellerPreis(BigDecimal.ZERO);dto.setAbrechnungRevision(b.getAbrechnungRevision());service.update(24L,dto);assertEquals(new BigDecimal("0.00"),position.getVereinbarterPreis());
  b.setStatus(Buchungsstatus.STORNIERT);dto.setAbrechnungRevision(b.getAbrechnungRevision());dto.getPositionen().getFirst().setIndividuellerPreis(BigDecimal.TEN);assertThrows(IllegalArgumentException.class,()->service.update(24L,dto));
 }
}
