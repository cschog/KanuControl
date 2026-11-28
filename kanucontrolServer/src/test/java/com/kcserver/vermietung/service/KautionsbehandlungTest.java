package com.kcserver.vermietung.service;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.*;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class KautionsbehandlungTest {
 final BuchungRepository br=mock(BuchungRepository.class);
 final BuchungFinanzbewegungRepository mr=mock(BuchungFinanzbewegungRepository.class);
 final BuchungVerbrauchskostenRepository vr=mock(BuchungVerbrauchskostenRepository.class);
 final BuchungFinanzenService service=new BuchungFinanzenService(br,mr,vr,mock(VerbrauchsabrechnungService.class));
 final Buchung b=AbrechnungVorlagenTest.buchung();
 final List<BuchungFinanzbewegung> history=new ArrayList<>();
 static BigDecimal n(String s){return new BigDecimal(s);}
 @BeforeEach void setup(){
  b.setKautionBetrag(n("200"));when(br.findLockedById(1L)).thenReturn(Optional.of(b));
  when(mr.findByBuchungIdOrderByDatumAscIdAsc(1L)).thenReturn(history);
  when(mr.save(any())).thenAnswer(i->{BuchungFinanzbewegung m=i.getArgument(0);history.add(m);return m;});
  move(Finanzkategorie.KAUTION,Finanzbewegungsart.EINGANG,"200");
 }
 void move(Finanzkategorie k,Finanzbewegungsart a,String amount){var m=new BuchungFinanzbewegung();m.setId((long)history.size()+1);m.setBuchung(b);m.setKategorie(k);m.setArt(a);m.setBetrag(n(amount));m.setDatum(LocalDate.of(2026,11,20));history.add(m);}
 BuchungFinanzenDTO treat(KautionBehandlung k,String amount,String reason){return service.behandleKaution(1L,new KautionBehandlungSaveDTO(k,n(amount),reason,b.getAbrechnungRevision()));}
 @ParameterizedTest @CsvSource({"VOLLSTAENDIG_ZURUECKZAHLEN,0,-200.00","TEILWEISE_EINBEHALTEN,75,-125.00","VOLLSTAENDIG_EINBEHALTEN,200,0.00","VERRECHNEN,0,-200.00"})
 void varianten(KautionBehandlung k,String amount,String expected){
  var f=treat(k,amount,"Beschädigung");assertEquals(n(expected),f.saldo());assertEquals(1,history.size());verify(mr,never()).save(any());assertEquals(1,b.getAbrechnungRevision());
 }
 @Test void teilrueckzahlungenUndSpaetereKorrekturBleibenErhalten(){
  treat(KautionBehandlung.TEILWEISE_EINBEHALTEN,"75","Beschädigung");
  var f=service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,n("50"),LocalDate.now(),"Überweisung"));assertEquals(n("-75.00"),f.saldo());assertEquals("Teilweise bezahlt",f.zahlungsstatus());
  f=treat(KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN,"200","Schaden nachträglich geprüft");assertEquals(n("50.00"),f.saldo());assertEquals(2,history.size());
  f=treat(KautionBehandlung.VOLLSTAENDIG_ZURUECKZAHLEN,"0","");assertEquals(n("-150.00"),f.saldo());assertEquals(2,history.size());
 }
 @Test void vollstaendigAusgezahlteKautionIstAusgeglichen(){
  treat(KautionBehandlung.VOLLSTAENDIG_ZURUECKZAHLEN,"0","");move(Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,"200");var f=service.toDto(b);assertEquals(n("0.00"),f.saldo());assertFalse(f.hatOffeneZahlungen(LocalDate.now()));
 }
 @Test void mietUndNebenkostenUndKautionWerdenGenauEinmalAngerechnet(){
  var cost=new BuchungVerbrauchskosten();cost.setKosten(n("100"));when(vr.findByBuchungIdOrderByIdAsc(1L)).thenReturn(List.of(cost));
  var bereich=new BuchungMietbereich();bereich.setAnzahl(1);bereich.setVereinbarterPreis(n("300"));bereich.setBerechnungsart(Berechnungsart.BUCHUNG);var mb=new Mietbereich();mb.setBezeichnung("Haus");bereich.setMietbereich(mb);b.getMietbereiche().add(bereich);
  move(Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,"250");move(Finanzkategorie.KAUTION,Finanzbewegungsart.VERRECHNUNG,"100");move(Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.VERRECHNUNG,"100");
  var f=treat(KautionBehandlung.VERRECHNEN,"0","");assertEquals(n("-50.00"),f.saldo());
  move(Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,"50");assertEquals(n("0.00"),service.toDto(b).saldo());
 }
 @ParameterizedTest @CsvSource({"TEILWEISE_EINBEHALTEN,-1,Grund","TEILWEISE_EINBEHALTEN,201,Grund","TEILWEISE_EINBEHALTEN,0,Grund","TEILWEISE_EINBEHALTEN,200,Grund","VOLLSTAENDIG_EINBEHALTEN,199,Grund","VERRECHNEN,1,Grund","VOLLSTAENDIG_ZURUECKZAHLEN,1,Grund","TEILWEISE_EINBEHALTEN,75,''","VOLLSTAENDIG_EINBEHALTEN,200,''","TEILWEISE_EINBEHALTEN,1.001,Grund"})
 void ungueltigerEinbehalt(KautionBehandlung k,String amount,String reason){assertThrows(IllegalArgumentException.class,()->treat(k,amount,reason));assertNull(b.getKautionBehandlung());verify(mr,never()).save(any());}
 @Test void staleRevisionWirdAbgewiesen(){b.setAbrechnungRevision(2);assertThrows(IllegalArgumentException.class,()->service.behandleKaution(1L,new KautionBehandlungSaveDTO(KautionBehandlung.VERRECHNEN,n("0"),"",1L)));}
 @Test void einbehaltIstAufGeleisteteStattVereinbarteKautionBegrenzt(){history.getFirst().setBetrag(n("100"));assertThrows(IllegalArgumentException.class,()->treat(KautionBehandlung.TEILWEISE_EINBEHALTEN,"125","Grund"));assertEquals(n("0.00"),treat(KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN,"100","Grund").saldo());}
 @Test void einbehalteneKautionKannNichtAusgezahltOderVerrechnetWerden(){
  treat(KautionBehandlung.TEILWEISE_EINBEHALTEN,"75","Schaden");assertThrows(IllegalArgumentException.class,()->service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,n("126"),LocalDate.now(),"")));
  treat(KautionBehandlung.VOLLSTAENDIG_ZURUECKZAHLEN,"0","");assertThrows(IllegalArgumentException.class,()->service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.KAUTION,Finanzbewegungsart.VERRECHNUNG,n("10"),LocalDate.now(),"")));
 }
 @Test void vollstaendigerEinbehaltFolgtKorrigierterKautionszahlung(){
  treat(KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN,"200","Grund");
  var f=service.add(1L,new FinanzbewegungSaveDTO(Finanzkategorie.KAUTION,Finanzbewegungsart.EINGANG,n("10"),LocalDate.now(),"Nachtrag"));
  assertEquals(n("210.00"),b.getKautionEinbehaltBetrag());assertEquals(n("0.00"),f.saldo());
 }
 @Test void loeschenGeleisteterKautionErfordertAnpassungDesTeilweisenEinbehalts(){
  treat(KautionBehandlung.TEILWEISE_EINBEHALTEN,"75","Grund");
  doAnswer(i->{history.removeAll(i.getArgument(0));return null;}).when(mr).deleteAll(any());
  assertThrows(IllegalArgumentException.class,()->service.entfernen(1L,List.of(1L)));
 }
 @Test void filterUndHistorischeKautionsanforderung(){
  history.clear();assertEquals(n("200.00"),service.toDto(b).saldo());assertEquals(n("0.00"),service.toDto(b).zahlungssaldo()); // historical API stays unchanged, no fictitious post-rental demand
  move(Finanzkategorie.KAUTION,Finanzbewegungsart.EINGANG,"200");
  var f=service.toDto(b);assertTrue(f.hatOffeneZahlungen(LocalDate.now()));
  b.setAbreise(LocalDateTime.now().plusDays(1));assertFalse(service.toDto(b).hatOffeneZahlungen(LocalDate.now()));
  when(br.findByAbreiseLessThanEqual(any())).thenReturn(List.of());assertTrue(service.getAll(true).isEmpty());
  b.setAbreise(LocalDateTime.now().minusDays(1));when(br.findByAbreiseLessThanEqual(any())).thenReturn(List.of(b));assertEquals(1,service.getAll(true).size());
  move(Finanzkategorie.KAUTION,Finanzbewegungsart.RUECKZAHLUNG,"200");assertTrue(service.getAll(true).isEmpty());
  move(Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.RUECKZAHLUNG,"20");assertEquals(n("20.00"),service.getAll(true).getFirst().zahlungssaldo());
 }
 @Test void pdfZeigtEinbehaltLangenGrundUndFetteRueckzahlung()throws Exception{
  var f=treat(KautionBehandlung.TEILWEISE_EINBEHALTEN,"75","Beschädigter Stuhl. ".repeat(180)+"ENDEGRUND");
  byte[] papier=getClass().getResourceAsStream("/pdf/Briefpapier_Bootshaus.pdf").readAllBytes();
  var bereich=Abrechnungsbereich.aus(f,List.of(),1);
  byte[] pdf=AbrechnungBriefLayout.render(papier,Map.of(),List.of("Abrechnung"),"Mit freundlichen Grüßen",null,b.getBuchungsnummer(),bereich);
  try(var doc=Loader.loadPDF(pdf)){
   var text=new PDFTextStripper().getText(doc);assertTrue(text.contains("ENDEGRUND"));assertTrue(text.contains("75,00"));assertTrue(text.contains("125,00"));assertTrue(doc.getNumberOfPages()>1);
   final boolean[] bold={false};new PDFTextStripper(){protected void writeString(String s,List<TextPosition> p)throws java.io.IOException{if(s.contains("Rückerstattung")){assertTrue(p.stream().allMatch(x->x.getFont().getName().contains("Bold")));bold[0]=true;}super.writeString(s,p);}}.getText(doc);assertTrue(bold[0]);
  }
  java.nio.file.Files.write(java.nio.file.Path.of("/tmp/kc-kaution-lang.pdf"),pdf);
  java.nio.file.Files.write(java.nio.file.Path.of("/tmp/kc-kaution-kurz.pdf"),VermietungAbrechnungPdf.render(treat(KautionBehandlung.TEILWEISE_EINBEHALTEN,"75","Beschädigter Stuhl"),1));
 }
}
