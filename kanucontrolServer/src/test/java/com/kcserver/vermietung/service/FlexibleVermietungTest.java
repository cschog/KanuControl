package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import com.kcserver.vermietung.enumtype.*;
import org.junit.jupiter.api.Test;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class FlexibleVermietungTest {
 @Test void ohneVerbrauchGibtEsKeineZaehlerOderDatumswarnungen(){
  var preise=mock(VerbrauchskostenRepository.class);var zaehler=mock(ZaehlerRepository.class);var staende=mock(ZaehlerstandRepository.class);var snapshots=mock(BuchungVerbrauchskostenRepository.class);
  var service=new VerbrauchsabrechnungService(preise,zaehler,staende,snapshots);
  var b=new Buchung();b.setVerbrauchsarten("");b.setBuchungsquelle(Buchungsquelle.DIREKT);
  assertTrue(service.berechneVorschau(b).isEmpty());assertTrue(service.berechneSnapshots(b,List.of()).isEmpty());
  verifyNoInteractions(preise,zaehler,staende,snapshots);
 }
 @Test void deaktivierteArtenVerlangenKeineAblesungen(){
  var preise=mock(VerbrauchskostenRepository.class);var staende=mock(ZaehlerstandRepository.class);
  var service=new VerbrauchsabrechnungService(preise,mock(ZaehlerRepository.class),staende,mock(BuchungVerbrauchskostenRepository.class));
  var b=new Buchung();b.setVerbrauchsarten("WASSER");b.setBuchungsquelle(Buchungsquelle.DIREKT);var o=new Mietobjekt();o.setId(1L);b.setMietobjekt(o);
  b.setAnreise(LocalDateTime.of(2020,1,1,0,0));b.setAbreise(LocalDateTime.of(2020,1,2,0,0));
  var gas=new Verbrauchskosten();gas.setVerbrauchsart(Verbrauchsart.GAS);gas.setAbrechnungsart(Verbrauchsabrechnungsart.ZAEHLERSTAND);
  var wasser=new Verbrauchskosten();wasser.setVerbrauchsart(Verbrauchsart.WASSER);wasser.setAbrechnungsart(Verbrauchsabrechnungsart.PAUSCHALE);
  wasser.getPreise().add(new Verbrauchspreis(LocalDate.of(2019,1,1),null,new java.math.BigDecimal("10.00")));
  when(preise.findByMietobjektIdOrderByIdAsc(1L)).thenReturn(List.of(gas,wasser));
  var result=service.berechneSnapshots(b,List.of());assertEquals(1,result.size());assertEquals(Verbrauchsart.WASSER,result.getFirst().getVerbrauchsart());
  assertEquals(new java.math.BigDecimal("10.00"),result.getFirst().getKosten());assertEquals(1,service.berechneVorschau(b).size());verifyNoInteractions(staende);
 }
 @Test void fertigeVerbrauchssnapshotsUeberlebenKonfigurationsaenderungen(){
  var repo=mock(BuchungVerbrauchskostenRepository.class);var service=new VerbrauchsabrechnungService(null,null,null,repo);
  var b=new Buchung();b.setId(9L);b.setVerbrauchsarten("");b.setStatus(Buchungsstatus.ABGESCHLOSSEN);var alt=new BuchungVerbrauchskosten();
  when(repo.findByBuchungIdOrderByIdAsc(9L)).thenReturn(List.of(alt));assertEquals(List.of(alt),service.berechneSnapshots(b,List.of()));
 }
 @Test void periodeIstIdempotentAuchNachVertragsende(){
  var mr=mock(MietverhaeltnisRepository.class);var br=mock(BuchungRepository.class);var bs=mock(BuchungService.class);
  var s=new MietverhaeltnisService(mr,null,null,br,bs,null,null);var m=new Mietverhaeltnis();m.setId(1L);m.setStatus("BEENDET");
  var b=new Buchung();b.setId(8L);when(mr.findLockedById(1L)).thenReturn(Optional.of(m));when(br.findByMietverhaeltnisIdAndMietjahr(1L,2027)).thenReturn(Optional.of(b));
  assertEquals(8L,s.erzeuge(1L,2027));assertEquals(8L,s.erzeuge(1L,2027));verifyNoInteractions(bs);
 }
 @Test void beendeteUndNichtWiederkehrendeVertraegeErzeugenKeineFolgeperiode(){
  var m=new Mietverhaeltnis();m.setBeginn(LocalDate.of(2027,1,1));m.setEnde(LocalDate.of(2028,12,31));
  assertDoesNotThrow(()->MietverhaeltnisService.pruefePeriode(m,2028));assertThrows(IllegalArgumentException.class,()->MietverhaeltnisService.pruefePeriode(m,2029));
  m.setWiederkehrend(false);assertThrows(IllegalArgumentException.class,()->MietverhaeltnisService.pruefePeriode(m,2028));
  m.setStatus("BEENDET");assertThrows(IllegalArgumentException.class,()->MietverhaeltnisService.pruefePeriode(m,2027));
 }
 @Test void jahresperiodeIstVomAktuellenKalenderjahrUnabhaengig(){
  var b=new Buchung();b.setMietjahr(2029);assertDoesNotThrow(()->JahresabrechnungService.pruefe(b,2029,LocalDate.of(2026,1,1)));
  assertThrows(IllegalArgumentException.class,()->JahresabrechnungService.pruefe(b,2028,LocalDate.of(2026,1,1)));
 }
 @Test void folgeperiodeVerwendetNormaleBuchungMitEigenemMietjahrUndAllenBereichen(){
  var mr=mock(MietverhaeltnisRepository.class);var br=mock(BuchungRepository.class);var bs=mock(BuchungService.class);var objects=mock(MietobjektRepository.class);
  var m=new Mietverhaeltnis();m.setId(1L);m.setMietobjektId(4L);m.setMieterId(9L);m.setBeginn(LocalDate.of(2027,1,1));m.setBereiche(Map.of(6L,1,7L,2));
  when(mr.findLockedById(1L)).thenReturn(Optional.of(m));var o=new Mietobjekt();o.setWiederkehrendErlaubt(true);when(objects.findById(4L)).thenReturn(Optional.of(o));
  var b=new Buchung();b.setId(20L);when(br.findById(20L)).thenReturn(Optional.of(b));
  when(bs.create(any())).thenAnswer(call->{com.kcserver.vermietung.dto.BuchungDTO d=call.getArgument(0);
   assertEquals(2029,d.getMietjahr());assertEquals(LocalDateTime.of(2029,1,1,0,0),d.getAnreise());assertEquals(LocalDateTime.of(2030,1,1,0,0),d.getAbreise());
   assertEquals(2,d.getPositionen().size());assertEquals(3,d.getPositionen().stream().mapToInt(p->p.getAnzahl()).sum());assertEquals(9L,d.getMieterId());
   var result=new com.kcserver.vermietung.dto.BuchungDTO();result.setId(20L);return result;});
  var service=new MietverhaeltnisService(mr,objects,null,br,bs,null,null);
  assertEquals(20L,service.erzeuge(1L,2029));assertEquals(1L,b.getMietverhaeltnisId());assertEquals(Buchungsstatus.BESTAETIGT,b.getStatus());
  when(br.findByMietverhaeltnisIdAndMietjahr(1L,2029)).thenReturn(Optional.of(b));assertEquals(20L,service.erzeuge(1L,2029));verify(bs,times(1)).create(any());
 }
 @Test void schedulerVerarbeitetNurFreigegebeneMandantenUndStelltKontextWiederHer(){
  var jdbc=mock(org.springframework.jdbc.core.JdbcTemplate.class);var service=mock(MietverhaeltnisService.class);
  when(jdbc.queryForList(anyString(),eq(String.class))).thenReturn(List.of("ekc_test","abc_test","fremd_test"));
  when(service.aktiveIds()).thenAnswer(c->{assertEquals("ekc_test",com.kcserver.core.tenancy.TenantContext.getCurrentTenant());return List.of(1L,2L);});
  when(service.erzeuge(eq(1L),anyInt())).thenThrow(new IllegalArgumentException("Einzelvertrag blockiert"));
  com.kcserver.core.tenancy.TenantContext.setCurrentTenant("abc_test");
  try {new JahresperiodenScheduler(service,jdbc,"ekc_test").vorbereiten();assertEquals("abc_test",com.kcserver.core.tenancy.TenantContext.getCurrentTenant());
   verify(service,times(1)).aktiveIds();verify(service).erzeuge(eq(2L),anyInt());
  }finally{com.kcserver.core.tenancy.TenantContext.clear();}
 }
}
