package com.kcserver.vermietung.service;
import com.kcserver.core.entity.Person;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class JahresmietstatusTest {
 final BuchungRepository br=mock(BuchungRepository.class);
 final BuchungFinanzbewegungRepository mr=mock(BuchungFinanzbewegungRepository.class);
 final BuchungVerbrauchskostenRepository vr=mock(BuchungVerbrauchskostenRepository.class);
 final VerbrauchsabrechnungService verbrauch=mock(VerbrauchsabrechnungService.class);
 final BuchungFinanzenService service=new BuchungFinanzenService(br,mr,vr,verbrauch);
 final List<BuchungFinanzbewegung> ledger=new ArrayList<>();
 Buchung b;
 final LocalDate tag=LocalDate.of(2026,6,1);
 @BeforeEach void setup(){
  b=new Buchung();b.setId(1L);b.setBuchungsnummer("2025-001");b.setBuchungsquelle(Buchungsquelle.DIREKT);b.setStatus(Buchungsstatus.BESTAETIGT);b.setVerbrauchsarten("");
  b.setAnreise(LocalDateTime.of(2025,1,1,0,0));b.setAbreise(LocalDateTime.of(3000,12,31,14,0));
  var o=new Mietobjekt();o.setId(7L);o.setBezeichnung("Container");b.setMietobjekt(o);var person=new Person();person.setId(2L);person.setName("Mieter");b.setMieter(person);
  var area=new Mietbereich();area.setId(3L);area.setBezeichnung("Stellplatz");area.setMietobjekt(o);
  var p=new BuchungMietbereich();p.setBuchung(b);p.setMietbereich(area);p.setAnzahl(1);p.setBerechnungsart(Berechnungsart.GANZJAEHRIG);p.setVereinbarterPreis(new BigDecimal("300.00"));b.getMietbereiche().add(p);
  when(br.findById(1L)).thenReturn(Optional.of(b));when(br.findLockedById(1L)).thenReturn(Optional.of(b));
  when(mr.findByBuchungIdOrderByDatumAscIdAsc(1L)).thenAnswer(x->List.copyOf(ledger));
  when(mr.save(any())).thenAnswer(x->{BuchungFinanzbewegung m=x.getArgument(0);m.setId((long)ledger.size()+1);ledger.add(m);return m;});
  doAnswer(x->{ledger.removeAll(x.getArgument(0));return null;}).when(mr).deleteAll(any());
 }
 void eingang(String amount,LocalDate date){var m=new BuchungFinanzbewegung();m.setId((long)ledger.size()+1);m.setBuchung(b);m.setKategorie(Finanzkategorie.MIETE);m.setArt(Finanzbewegungsart.EINGANG);m.setDatum(date);m.setBetrag(new BigDecimal(amount));ledger.add(m);}
 BuchungFinanzenDTO stand(LocalDate date){return service.aktualisiereJahresstatus(b,date);}
 @Test void vollstaendigBezahlteReservierteJahresmieteWirdAbgeschlossen(){
  b.setStatus(Buchungsstatus.RESERVIERT);stand(tag);assertEquals(Buchungsstatus.RESERVIERT,b.getStatus());eingang("300.00",tag);stand(tag);assertEquals(Buchungsstatus.ABGESCHLOSSEN,b.getStatus());
 }
 @Test void teilzahlungBleibtBestaetigtUndVolleJahresmieteSchliesstAb(){
  eingang("100.00",tag);assertEquals(new BigDecimal("200.00"),stand(tag).saldo());assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());
  eingang("200.00",tag);assertEquals(new BigDecimal("0.00"),stand(tag).saldo());assertEquals(Buchungsstatus.ABGESCHLOSSEN,b.getStatus());assertEquals(0,b.getAbschlussRevision());verifyNoInteractions(verbrauch);
 }
 @Test void jahreswechselOeffnetSaldoUndStatusOhneHistorieOderBelegungZuAendern(){
  eingang("300.00",tag);stand(tag);assertEquals(Buchungsstatus.ABGESCHLOSSEN,b.getStatus());
  var f=stand(LocalDate.of(2027,1,1));assertEquals(new BigDecimal("300.00"),f.saldo());assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());assertEquals(2027,f.abrechnungsjahr());assertTrue(f.bewegungen().isEmpty());assertEquals(1,f.zahlungshistorie().size());assertEquals(1,ledger.size());assertTrue(b.isUnbefristet());
 }
 @Test void vorjahreszahlungenUndKautionErsetzenKeineAktuelleJahresmiete(){
  eingang("300.00",tag.minusYears(1));var m=new BuchungFinanzbewegung();m.setBuchung(b);m.setKategorie(Finanzkategorie.KAUTION);m.setArt(Finanzbewegungsart.EINGANG);m.setBetrag(new BigDecimal("300"));m.setDatum(tag);ledger.add(m);
  var f=stand(tag);assertEquals(new BigDecimal("300.00"),f.saldo());assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());assertEquals(2,f.zahlungshistorie().size());
 }
 @Test void eigeneJahresperiodeBehaeltVorauszahlungUndVorjahrBleibtAbgeschlossen(){
  b.setMietjahr(2026);b.setAnreise(LocalDateTime.of(2026,1,1,0,0));b.setAbreise(LocalDateTime.of(2027,1,1,0,0));eingang("300.00",tag.minusYears(1));
  assertEquals(new BigDecimal("0.00"),stand(tag).saldo());stand(LocalDate.of(2027,1,1));assertEquals(Buchungsstatus.ABGESCHLOSSEN,b.getStatus());assertEquals(2026,stand(LocalDate.of(2027,1,1)).abrechnungsjahr());
 }
 @Test void zahlungErfassenUndLoeschenAktualisierenStatusSofort(){
  var date=LocalDate.now(ZoneId.of("Europe/Berlin"));
  var f=service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,new BigDecimal("300"),date,"Jahresmiete"));
  assertEquals("ABGESCHLOSSEN",f.buchungsstatus());assertEquals(Buchungsstatus.ABGESCHLOSSEN,b.getStatus());
  var offen=service.entfernen(1L,List.of(ledger.getFirst().getId()));assertEquals("BESTAETIGT",offen.buchungsstatus());assertEquals(new BigDecimal("300.00"),offen.saldo());
 }
 @Test void rueckzahlungOeffnetJahressaldoWieder(){
  var date=LocalDate.now(ZoneId.of("Europe/Berlin"));eingang("300.00",date);stand(date);
  var f=service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.MIETE,Finanzbewegungsart.RUECKZAHLUNG,new BigDecimal("100"),date,"Korrektur"));assertEquals(new BigDecimal("100.00"),f.saldo());assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());
 }
 @Test void ueberzahlungIstNochKeinAusgeglichenerSaldo(){eingang("350.00",tag);assertEquals(new BigDecimal("-50.00"),stand(tag).saldo());assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());}
 @Test void stornierteUndAbgelehnteBuchungenWerdenNichtReaktiviert(){for(var status:List.of(Buchungsstatus.STORNIERT,Buchungsstatus.ABGELEHNT,Buchungsstatus.ANFRAGE)){b.setStatus(status);stand(tag);assertEquals(status,b.getStatus());}}
 @Test void normaleBuchungenUndOffeneVerbrauchsabrechnungenBleibenUnveraendert(){
  b.setMietjahr(2026);b.setAbreise(LocalDateTime.of(2027,1,1,0,0));b.setVerbrauchsarten("STROM");eingang("300.00",tag);stand(tag);assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());
  b.setVerbrauchsarten("");b.setMietjahr(null);b.getMietbereiche().getFirst().setBerechnungsart(Berechnungsart.BUCHUNG);stand(tag);assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());
 }
 @Test void schedulerTrenntMandantenUndErzeugtNurAktuellesJahrOhneVersand(){
  var jdbc=mock(org.springframework.jdbc.core.JdbcTemplate.class);var status=mock(JahresmietstatusService.class);var vertraege=mock(MietverhaeltnisService.class);
  when(jdbc.queryForList(anyString(),eq(String.class))).thenReturn(List.of("ekc_test","abc_test"));
  when(vertraege.aktiveIds()).thenReturn(List.of(5L));when(status.kandidaten()).thenReturn(List.of(1L));
  doAnswer(x->{assertTrue(Set.of("ekc_test","abc_test").contains(TenantContext.getCurrentTenant()));return null;}).when(status).aktualisiere(1L);
  TenantContext.setCurrentTenant("vorher_test");try{new JahresmietstatusScheduler(jdbc,status,vertraege).aktualisieren();assertEquals("vorher_test",TenantContext.getCurrentTenant());verify(vertraege,times(2)).erzeuge(5L,LocalDate.now(ZoneId.of("Europe/Berlin")).getYear());verify(status,times(2)).aktualisiere(1L);}finally{TenantContext.clear();}
 }
 @Test void eingangImNeuenJahrWirdNichtMitBezahltemVorjahrVerrechnet(){
  eingang("300.00",tag.minusYears(1));
  service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,new BigDecimal("100.00"),tag,"Teilzahlung neues Jahr"));
  assertEquals(Finanzkategorie.MIETE,ledger.getLast().getKategorie());
  assertEquals(new BigDecimal("200.00"),stand(tag).saldo());
  assertEquals(2,ledger.size());assertEquals(new BigDecimal("0.00"),stand(tag.minusYears(1)).saldo());
 }
}
