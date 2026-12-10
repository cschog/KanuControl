package com.kcserver.vermietung.service;

import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import com.kcserver.vermietung.enumtype.*;
import org.junit.jupiter.api.*;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ZentraleBankverbindungenTest {
 final VermietungBankverbindungenRepository repo=mock(VermietungBankverbindungenRepository.class);
 final MietobjektRepository objekte=mock(MietobjektRepository.class);
 final VermietungBankverbindungen zentral=new VermietungBankverbindungen();
 final VermietungBankverbindungenService service=new VermietungBankverbindungenService(repo,objekte);
 Bankverbindung bank(String iban){return new Bankverbindung("Verein","Bank",iban,"COBADEFFXXX");}
 @BeforeEach void setup(){when(repo.findById(1L)).thenReturn(Optional.of(zentral));when(repo.findLocked()).thenReturn(Optional.of(zentral));when(repo.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));}
 @Test void alleObjekteUndBeideBuchungsrollenNutzenDieselbeZentrale(){
  zentral.setBankverbindungPrimaer(bank("DE89370400440532013000"));zentral.setBankverbindungAlternativ(bank("DE12500105170648489890"));
  var a=new Mietobjekt();var b=new Mietobjekt();a.setBankEinstellungen(zentral);b.setBankEinstellungen(zentral);
  a.setBankverbindungPrimaer(bank("ALT"));
  assertSame(a.getBankverbindungPrimaer(),b.getBankverbindungPrimaer());assertSame(a.getBankverbindungAlternativ(),b.getBankverbindungAlternativ());
  var buchung=new Buchung();buchung.setMietobjekt(b);BuchungBankverbindung.waehlen(buchung,b,BankverbindungAuswahl.ALTERNATIV);
  assertEquals("DE12 5001 0517 0648 4898 90",BuchungBankverbindung.konto(buchung).getIban());
  zentral.setBankverbindungAlternativ(bank("DE89 3704 0044 0532 0130 00"));assertEquals("DE89 3704 0044 0532 0130 00",BuchungBankverbindung.konto(buchung).getIban());
  assertEquals(BankverbindungAuswahl.ALTERNATIV,buchung.getBankverbindungAuswahl());assertEquals("ALT",a.getBankAltbestandPrimaer().getIban());
 }
 @Test void nurBetroffeneRolleIstBeiMigrationskonfliktGesperrt(){
  zentral.setPrimaerKonflikt(true);zentral.setBankverbindungAlternativ(bank("DE12500105170648489890"));
  var o=new Mietobjekt();o.setBankEinstellungen(zentral);var b=new Buchung();
  assertThrows(IllegalArgumentException.class,()->BuchungBankverbindung.waehlen(b,o,BankverbindungAuswahl.PRIMAER));
  assertDoesNotThrow(()->BuchungBankverbindung.waehlen(b,o,BankverbindungAuswahl.ALTERNATIV));
 }
 @Test void konfliktdatenSindSichtbarUndErfordernAusdruecklicheAufloesung(){
  zentral.setPrimaerKonflikt(true);var o=new Mietobjekt();o.setId(7L);o.setBezeichnung("Objekt");o.setBankverbindungPrimaer(bank("DE89370400440532013000"));
  when(objekte.findAllByOrderBySortierungAscIdAsc()).thenReturn(List.of(o));assertEquals(1,service.lesen().altbestand().size());
  assertThrows(ResponseStatusException.class,()->service.speichern(new VermietungBankverbindungenService.Aenderung(0L,bank("DE89370400440532013000"),null,false)));
  assertThrows(ResponseStatusException.class,()->service.speichern(new VermietungBankverbindungenService.Aenderung(0L,null,null,true)));
  verify(repo,never()).saveAndFlush(any());assertTrue(zentral.isPrimaerKonflikt());
  var ergebnis=service.speichern(new VermietungBankverbindungenService.Aenderung(0L,bank("DE89370400440532013000"),null,true));
  assertFalse(ergebnis.primaerKonflikt());assertTrue(ergebnis.altbestand().isEmpty());assertEquals("DE89 3704 0044 0532 0130 00",o.getBankAltbestandPrimaer().getIban());
 }
 @Test void gleichzeitigeAenderungWirdNichtUeberschrieben(){
  zentral.setVersion(2);zentral.setBankverbindungPrimaer(bank("ALT"));
  var ex=assertThrows(ResponseStatusException.class,()->service.speichern(new VermietungBankverbindungenService.Aenderung(1L,bank("NEU"),null,false)));
  assertEquals(409,ex.getStatusCode().value());assertEquals("ALT",zentral.getBankverbindungPrimaer().getIban());verify(repo,never()).saveAndFlush(any());
 }
 @Test void speichernNormalisiertKontenUndErhaeltLeereOptionaleSekundaerbank(){
  var r=service.speichern(new VermietungBankverbindungenService.Aenderung(0L,new Bankverbindung(" Verein "," Bank ","de89 3704 0044 0532 0130 00"," cobadeffxxx "),new Bankverbindung(),false));
  assertEquals("DE89 3704 0044 0532 0130 00",r.bankverbindungPrimaer().getIban());assertEquals("COBADEFFXXX",r.bankverbindungPrimaer().getBic());assertNull(r.bankverbindungAlternativ());
 }
 @Test void bankkonfliktVerhindertKeineKostenloseOderAirbnbBuchung(){
  zentral.setPrimaerKonflikt(true);var o=new Mietobjekt();o.setBankEinstellungen(zentral);var b=new Buchung();b.setMietobjekt(o);
  b.setZahlungsvariante(Zahlungsvariante.OHNE_ABRECHNUNG);
  assertDoesNotThrow(()->BuchungBankverbindung.waehlen(b,o,BankverbindungAuswahl.PRIMAER));assertNull(BuchungBankverbindung.konto(b));
  b.setZahlungsvariante(Zahlungsvariante.ANZAHLUNG);b.setBuchungsquelle(Buchungsquelle.AIRBNB);
  assertDoesNotThrow(()->BuchungBankverbindung.waehlen(b,o,BankverbindungAuswahl.PRIMAER));assertNull(BuchungBankverbindung.konto(b));
 }
}
