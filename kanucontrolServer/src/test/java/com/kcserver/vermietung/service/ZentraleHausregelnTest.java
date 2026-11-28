package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import java.time.LocalDate;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class ZentraleHausregelnTest {
 final VermietungHausregelnRepository repository=mock(VermietungHausregelnRepository.class);
 final HomepageAnbindungRepository alt=mock(HomepageAnbindungRepository.class);
 final VermietungHausregeln h=new VermietungHausregeln();
 final HausregelnService service=new HausregelnService(repository,alt);
 @BeforeEach void setup(){when(repository.findById(1L)).thenReturn(Optional.of(h));when(repository.findLocked()).thenReturn(Optional.of(h));when(repository.saveAndFlush(any())).thenAnswer(x->x.getArgument(0));}
 @Test void gemeinsameUrlGiltFuerAlleAktiviertenObjekte(){
  service.speichern(new HausregelnService.Aenderung(0L," https://verein.de/regeln "));
  assertEquals("https://verein.de/regeln",service.urlFuer(new Mietobjekt()));assertEquals("https://verein.de/regeln",service.urlFuer(new Mietobjekt()));verify(alt).hausregelnVersionErhoehen();
 }
 @Test void deaktiviertesObjektBrauchtWederUrlNochKonfigurationOderKonfliktaufloesung(){
  var o=new Mietobjekt();o.setHausregelnErforderlich(false);h.setKonflikt(true);clearInvocations(repository);
  assertEquals("",service.urlFuer(o));verifyNoInteractions(repository,alt);
 }
 @Test void aktiviertesObjektErhaeltHandlungsfaehigeFehlermeldung(){
  assertTrue(assertThrows(ResponseStatusException.class,()->service.urlFuer(new Mietobjekt())).getReason().contains("Verwaltung > Hausregeln"));
 }
 @Test void ungueltigeUrlsUndVeralteteVersionWerdenAbgewiesen(){
  for(var url:List.of("javascript:alert(1)","https://", "https://user:pass@verein.de", "abc"))assertThrows(ResponseStatusException.class,()->service.speichern(new HausregelnService.Aenderung(0L,url)));
  h.setVersion(2L);assertEquals(409,assertThrows(ResponseStatusException.class,()->service.speichern(new HausregelnService.Aenderung(0L,"https://verein.de/regeln"))).getStatusCode().value());
 }
 @Test void widerspruechlicherAltbestandErfordertExpliziteAuswahl(){
  h.setKonflikt(true);assertThrows(ResponseStatusException.class,()->service.urlFuer(new Mietobjekt()));assertThrows(ResponseStatusException.class,()->service.speichern(new HausregelnService.Aenderung(0L,null)));
  service.speichern(new HausregelnService.Aenderung(0L,"https://verein.de/regeln"));assertFalse(h.isKonflikt());
 }
 @Test void containerVorschauMitHistorischemJaBrauchtKeineHomepageUndKeineHausregelUrl(){
  var b=ReservierungsbestaetigungTest.beispiel();b.getMietobjekt().setHausregelnErforderlich(false);assertTrue(b.isHausregelnErforderlich());
  var basis=new BuchungsnachrichtDaten(service).basis(b,LocalDate.now());assertEquals("",basis.hausregelnUrl());assertFalse(HausregelnService.fuerDokumentErforderlich(b));assertTrue(b.isHausregelnErforderlich());verifyNoInteractions(repository,alt);
 }
 @Test void vollstaendigeContainerVorschauEnthaeltAuchMitAltvorlageKeineRegelnOderLinks() throws Exception {
  var b=ReservierungsbestaetigungTest.beispiel();b.getMietobjekt().setHausregelnErforderlich(false);
  var basis=new BuchungsnachrichtDaten(service).basis(b,LocalDate.now());
  var papierRepo=mock(MandantenBriefpapierRepository.class);var papier=new MandantenBriefpapier();papier.setGruss("Mit freundlichen Grüßen");
  papier.setPdf(getClass().getResourceAsStream("/pdf/Briefpapier_Bootshaus.pdf").readAllBytes());when(papierRepo.findById(1L)).thenReturn(Optional.of(papier));
  var v=new VorlagenModell.Vorlage(1L,"Buchungsbestätigung","Vielen Dank. Bitte beachtet die Hausregeln: {{hausregeln_url}}",List.of(
   new VorlagenModell.Block("Buchung","Die Buchung ist bestätigt.",VorlagenModell.Bedingung.IMMER,List.of()),
   new VorlagenModell.Block("Regeln","Bitte beachtet die Hausregeln: {{hausregeln_url}}",VorlagenModell.Bedingung.IMMER,List.of())));
  var renderer=new VorlagenService(papierRepo,mock(MietobjektVorlageRepository.class),mock(MietobjektRepository.class),new com.fasterxml.jackson.databind.ObjectMapper());
  com.kcserver.core.tenancy.TenantContext.setCurrentTenant("hausregel_test");
  try {
   var result=renderer.erstellenVorgang(b,basis,v,VorlagenModell.Vorgang.BESTAETIGUNG,Map.of(),Set.of(),null);
   assertTrue(result.mailtext().contains("Vielen Dank."));assertFalse(result.mailtext().toLowerCase().contains("hausregeln"));
   try(var doc=org.apache.pdfbox.Loader.loadPDF(result.pdf())){
    var text=new org.apache.pdfbox.text.PDFTextStripper().getText(doc);assertTrue(text.contains("Die Buchung ist bestätigt."));assertFalse(text.toLowerCase().contains("hausregeln"));
   }
   assertTrue(b.isHausregelnErforderlich());verifyNoInteractions(repository,alt);
  } finally {com.kcserver.core.tenancy.TenantContext.clear();}
 }

}
