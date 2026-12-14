package com.kcserver.vermietung.service;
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
class ZahlungseingangAufteilungTest {
 final BuchungRepository br=mock(BuchungRepository.class);final BuchungFinanzbewegungRepository mr=mock(BuchungFinanzbewegungRepository.class);
 final BuchungVerbrauchskostenRepository vr=mock(BuchungVerbrauchskostenRepository.class);final VerbrauchsabrechnungService v=mock(VerbrauchsabrechnungService.class);
 final BuchungFinanzenService service=new BuchungFinanzenService(br,mr,vr,v);final List<BuchungFinanzbewegung> ledger=new ArrayList<>();Buchung b;
 final LocalDate tag=LocalDate.of(2026,12,10);
 static BigDecimal n(String value){return new BigDecimal(value);}
 @BeforeEach void setup(){
  b=AbrechnungVorlagenTest.buchung();var p=new BuchungMietbereich();p.setBuchung(b);var area=new Mietbereich();area.setBezeichnung("Bootshaus");p.setMietbereich(area);p.setAnzahl(1);p.setVereinbarterPreis(n("300"));p.setBerechnungsart(Berechnungsart.BUCHUNG);b.getMietbereiche().add(p);b.setExtraReinigungBetrag(n("20"));
  var cost=new BuchungVerbrauchskosten();cost.setKosten(n("80"));when(vr.findByBuchungIdOrderByIdAsc(1L)).thenReturn(List.of(cost));
  when(br.findLockedById(1L)).thenReturn(Optional.of(b));when(mr.findByBuchungIdOrderByDatumAscIdAsc(1L)).thenAnswer(i->List.copyOf(ledger));
  when(mr.save(any())).thenAnswer(i->{BuchungFinanzbewegung m=i.getArgument(0);m.setId((long)ledger.size()+1);ledger.add(m);return m;});
 }
 BuchungFinanzenDTO pay(String amount,Finanzkategorie k){return service.add(1L,new FinanzbewegungSaveDTO(k,Finanzbewegungsart.EINGANG,n(amount),tag,"Überweisung"));}
 BigDecimal sum(Finanzkategorie k){return ledger.stream().filter(m->m.getKategorie()==k).map(BuchungFinanzbewegung::getBetrag).reduce(BigDecimal.ZERO,BigDecimal::add);}
 void amount(String expected,BigDecimal actual){assertEquals(0,n(expected).compareTo(actual));}
 @Test void volleZahlungWirdInMieteUndNebenkostenAufgeteilt(){var f=pay("400",Finanzkategorie.MIETE);amount("300",sum(Finanzkategorie.MIETE));amount("100",sum(Finanzkategorie.VERBRAUCHSKOSTEN));amount("0",f.saldo());assertEquals(2,ledger.size());for(var m:ledger){assertEquals(tag,m.getDatum());assertEquals("Überweisung",m.getBemerkung());}}
 @Test void teilzahlungTilgtZuerstMieteAuchBeimEingangUeberNebenkosten(){pay("250",Finanzkategorie.VERBRAUCHSKOSTEN);assertEquals(1,ledger.size());amount("250",sum(Finanzkategorie.MIETE));amount("0",sum(Finanzkategorie.VERBRAUCHSKOSTEN));var f=pay("100",Finanzkategorie.MIETE);amount("300",sum(Finanzkategorie.MIETE));amount("50",sum(Finanzkategorie.VERBRAUCHSKOSTEN));amount("50",f.saldo());}
 @Test void anzahlungWirdBeruecksichtigtUndKautionNichtVerwendet(){pay("100",Finanzkategorie.ANZAHLUNG);pay("200",Finanzkategorie.KAUTION);int before=ledger.size();pay("250",Finanzkategorie.MIETE);amount("200",sum(Finanzkategorie.MIETE));amount("50",sum(Finanzkategorie.VERBRAUCHSKOSTEN));amount("200",sum(Finanzkategorie.KAUTION));assertEquals(before+2,ledger.size());}
 @Test void vollGezahlteMieteLeitetWeitereZahlungAnNebenkosten(){pay("300",Finanzkategorie.MIETE);pay("70.51",Finanzkategorie.MIETE);amount("300",sum(Finanzkategorie.MIETE));amount("70.51",sum(Finanzkategorie.VERBRAUCHSKOSTEN));}
 @Test void ueberzahlungBleibtAlsMietguthabenErhalten(){var f=pay("450",Finanzkategorie.MIETE);amount("350",sum(Finanzkategorie.MIETE));amount("100",sum(Finanzkategorie.VERBRAUCHSKOSTEN));amount("-50",f.saldo());}
 @Test void erlasseneVerbrauchskostenWerdenNichtBezahlt(){b.setVerbrauchskostenErlassen(true);pay("320",Finanzkategorie.MIETE);amount("300",sum(Finanzkategorie.MIETE));amount("20",sum(Finanzkategorie.VERBRAUCHSKOSTEN));}
 @Test void unvollstaendigeVorschauVerhindertTeilweiseVerbuchung(){b.setStatus(Buchungsstatus.ABRECHENBAR);when(vr.findByBuchungIdOrderByIdAsc(1L)).thenReturn(List.of());when(v.berechneVorschau(b)).thenReturn(List.of(new VerbrauchskostenVorschauDTO(null,null,"Strom",null,null,null,null,null,null,null,null,null,null,null,false,"Zähler fehlt")));assertThrows(IllegalArgumentException.class,()->pay("400",Finanzkategorie.MIETE));verify(mr,never()).save(any());assertTrue(ledger.isEmpty());pay("200",Finanzkategorie.MIETE);amount("200",sum(Finanzkategorie.MIETE));}
}
