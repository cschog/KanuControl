package com.kcserver.vermietung.service;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class UmsatzServiceTest {
 UmsatzEinstellungRepository configs=mock(UmsatzEinstellungRepository.class);
 UmsatzPlanungRepository plans=mock(UmsatzPlanungRepository.class);UmsatzZusatzRepository extras=mock(UmsatzZusatzRepository.class);
 BuchungRepository bookings=mock(BuchungRepository.class);BuchungFinanzbewegungRepository moves=mock(BuchungFinanzbewegungRepository.class);
 BuchungVerbrauchskostenRepository snapshots=mock(BuchungVerbrauchskostenRepository.class);VerbrauchsabrechnungService billing=mock(VerbrauchsabrechnungService.class);
 VerbrauchskostenRepository tariffs=mock(VerbrauchskostenRepository.class);
 UmsatzService service=new UmsatzService(configs,plans,extras,bookings,moves,snapshots,billing,tariffs,mock(VermietungAbrechnungRepository.class),mock(MietverhaeltnisRepository.class));
 Buchung future(){var b=new UmsatzBerechnungTest().booking(1,UmsatzService.heute().getYear()+1,Buchungsstatus.RESERVIERT,"1000");b.setVerbrauchsarten("GAS,WASSER,STROM");return b;}
 Verbrauchskosten tariff(Buchung b,Verbrauchsart art,Verbrauchsabrechnungsart typ,String amount){var t=new Verbrauchskosten();t.setId((long)art.ordinal()+1);t.setBezeichnung(art.name());t.setMietobjekt(b.getMietobjekt());t.setVerbrauchsart(art);t.setAbrechnungsart(typ);t.setPreise(List.of(new Verbrauchspreis(LocalDate.of(2020,1,1),null,new BigDecimal(amount))));return t;}
 @BeforeEach void setup(){when(configs.findById(1)).thenReturn(Optional.of(new UmsatzEinstellung()));}
 @Test void bekannteKuenftigePauschalenUndTagespreiseAuchBeiUnbekanntemZaehlerverbrauch(){
  var b=future();when(bookings.findAll()).thenReturn(List.of(b));when(tariffs.findAll()).thenReturn(List.of(tariff(b,Verbrauchsart.GAS,Verbrauchsabrechnungsart.TAGESPREIS,"4"),tariff(b,Verbrauchsart.WASSER,Verbrauchsabrechnungsart.PAUSCHALE,"5"),tariff(b,Verbrauchsart.STROM,Verbrauchsabrechnungsart.ZAEHLERSTAND,"0.5")));
  var d=service.get(b.getAnreise().getYear());assertEquals(0,new BigDecimal("1013").compareTo(d.erwartet()));assertTrue(d.hinweise().stream().anyMatch(h->h.contains("unvollständig")));verifyNoInteractions(billing);verify(bookings,never()).save(any());verify(moves,never()).save(any());
 }
 @Test void mehrdeutigeTarifeWerdenNichtDoppeltAlsBekannteKostenGezaehlt(){
  var b=future();b.setVerbrauchsarten("GAS");when(bookings.findAll()).thenReturn(List.of(b));when(tariffs.findAll()).thenReturn(List.of(tariff(b,Verbrauchsart.GAS,Verbrauchsabrechnungsart.PAUSCHALE,"100"),tariff(b,Verbrauchsart.GAS,Verbrauchsabrechnungsart.PAUSCHALE,"200")));
  var d=service.get(b.getAnreise().getYear());assertEquals(0,new BigDecimal("1000").compareTo(d.prognose()));assertTrue(d.hinweise().stream().anyMatch(h->h.contains("unvollständig")));
 }
 @Test void validiertReihenfolgeUndEmpfaengerVorSchreibzugriff(){
  assertThrows(ResponseStatusException.class,()->service.save(new UmsatzEinstellungDTO(new BigDecimal("22000"),new BigDecimal("22000"),new BigDecimal("25000"),true,"admin@example.org","",0L)));
  assertThrows(ResponseStatusException.class,()->service.save(new UmsatzEinstellungDTO(new BigDecimal("19000"),new BigDecimal("22000"),new BigDecimal("25000"),true,"","",0L)));
  for(String invalid:List.of("a@example.org\nBcc: b@example.org","a@example.org,","a@example.org;b@example.org;","Ungültig"))assertThrows(ResponseStatusException.class,()->UmsatzService.adressen(invalid));
  verify(configs,never()).lock();assertArrayEquals(new String[]{"a@example.org","b@example.org"},UmsatzService.adressen("a@example.org; b@example.org"));
 }
 @Test void keineZukuenftigenOderGeschaetztenIstZahlungen(){
  assertThrows(ResponseStatusException.class,()->service.saveZusatz(null,new UmsatzZusatzDTO("Einnahme",UmsatzService.heute().plusDays(1),BigDecimal.TEN,true,false,"SONSTIGE",null,null)));
  assertThrows(ResponseStatusException.class,()->service.saveZusatz(null,new UmsatzZusatzDTO("Einnahme",UmsatzService.heute(),BigDecimal.TEN,true,true,"SONSTIGE",null,null)));verifyNoInteractions(extras);
 }
 @Test void vorjahresschaetzungIstInPrognoseEnthaltenUndManuelleSchaetzungHatVorrang(){
  var fixtures=new UmsatzVerbrauchschaetzungTest();var b=fixtures.target();var old=fixtures.booking(1,2025,2);
  when(bookings.findAll()).thenReturn(List.of(b));when(snapshots.findAll()).thenReturn(List.of(fixtures.sample(old,"20")));when(tariffs.findAll()).thenReturn(List.of(fixtures.tariff(b)));
  var d=service.get(2027);assertEquals(0,new BigDecimal("1020").compareTo(d.prognose()));assertTrue(d.positionen().stream().anyMatch(p->p.geschaetzt()&&p.grund().contains("Vorjahresbuchungen")));assertFalse(d.hinweise().stream().anyMatch(h->h.contains("unvollständig")));
  var plan=new UmsatzPlanung();plan.setBuchungId(b.getId());plan.setVerbrauchSchaetzung(new BigDecimal("77"));when(plans.findAll()).thenReturn(List.of(plan));
  var manual=service.get(2027);assertEquals(0,new BigDecimal("1077").compareTo(manual.prognose()));assertFalse(manual.positionen().stream().anyMatch(p->p.grund().contains("Vorjahresbuchungen")));
  b.setStatus(Buchungsstatus.ABGESCHLOSSEN);var actual=fixtures.sample(b,"40");actual.setKosten(new BigDecimal("88"));when(snapshots.findAll()).thenReturn(List.of(actual));
  assertEquals(0,new BigDecimal("1088").compareTo(service.get(2027).prognose()));
 }

}
