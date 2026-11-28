package com.kcserver.vermietung.service;
import java.math.BigDecimal;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
class ExtraReinigungTest {
 @Test void eigenerBetragErhoehtGesamtsummeUndSaldoUndBleibtBeiStatuswechselErhalten(){
  var basis=AbrechnungVorlagenTest.finanzen(new BigDecimal("1000"));
  for(var betrag:List.of(new BigDecimal("30.00"),new BigDecimal("47.85"))){
   var f=basis.mitExtraReinigung(betrag);
   assertEquals(basis.abrechnungGesamt().add(betrag),f.abrechnungGesamt());
   assertEquals(basis.nebenkostenSoll().add(betrag),f.nebenkostenSoll());
   assertEquals(basis.saldo().add(betrag),f.saldo());
   assertEquals(betrag,f.mitStatus("ABGESCHLOSSEN").extraReinigungBetrag());
   assertEquals(betrag,f.mitJahresstand(2026,false).extraReinigungBetrag());
   assertNull(f.mitJahresstand(2026,true).extraReinigungBetrag());
   assertEquals(basis.abrechnungGesamt(),f.mitExtraReinigung(null).abrechnungGesamt());
  }
 }
 @Test void pdfEnthaeltEigenePositionUndRichtigeGesamtsumme()throws Exception{
  var f=AbrechnungVorlagenTest.finanzen(new BigDecimal("1000")).mitExtraReinigung(new BigDecimal("47.85"));
  var bereich=Abrechnungsbereich.aus(f,List.of(),1);
  var row=bereich.zeilen().stream().filter(z->z.beschreibung().endsWith(". Extra-Reinigung")).findFirst().orElseThrow();
  assertEquals("",row.menge());
  assertEquals(Abrechnungsbereich.geld(new BigDecimal("47.85")),row.betrag());
  assertFalse(Abrechnungsbereich.aus(f.mitExtraReinigung(null),List.of(),1).zeilen().stream().anyMatch(z->z.beschreibung().contains("Extra-Reinigung")));
  byte[] papier;try(var in=getClass().getResourceAsStream("/pdf/Briefpapier_Bootshaus.pdf")){papier=in.readAllBytes();}
  var pdf=AbrechnungBriefLayout.render(papier,Map.of(),List.of("Abrechnung mit Extra-Reinigung"),"Mit freundlichen Grüßen",null,"2026-30",bereich);
  try(var doc=org.apache.pdfbox.Loader.loadPDF(pdf)){
   var text=new org.apache.pdfbox.text.PDFTextStripper().getText(doc);
   assertTrue(text.contains(row.beschreibung()));assertTrue(text.contains("47,85"));
   assertTrue(text.contains(Abrechnungsbereich.geld(f.abrechnungGesamt())));
  }
  java.nio.file.Files.write(java.nio.file.Path.of("/tmp/kc-extra-reinigung.pdf"),pdf);
 }
}
