package com.kcserver.unit;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kcserver.vermietung.dto.MietobjektDTO;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.BankverbindungAuswahl;
import com.kcserver.vermietung.repository.MietobjektRepository;
import com.kcserver.vermietung.service.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BankverbindungTest {
    private Bankverbindung primaer() { return new Bankverbindung(" Verein A ", " Bank A ", "de89 3704 0044 0532 0130 00", "cobadeffxxx"); }
    private Bankverbindung alternativ() { return new Bankverbindung("Verein B", "Bank B", "DE12500105170648489890", "INGDDEFFXXX"); }

    @Test void beideZentralenKontenWerdenMitAllenVierFeldernGespeichertUndGeladen() throws Exception {
        var repository=mock(com.kcserver.vermietung.repository.VermietungBankverbindungenRepository.class);
        var zentral=new VermietungBankverbindungen();when(repository.findLocked()).thenReturn(Optional.of(zentral));
        when(repository.findById(1L)).thenReturn(Optional.of(zentral));when(repository.saveAndFlush(any())).thenAnswer(i->i.getArgument(0));
        var service=new VermietungBankverbindungenService(repository,mock(MietobjektRepository.class));
        var created=service.speichern(new VermietungBankverbindungenService.Aenderung(0L,primaer(),alternativ(),false));
        assertBank(created.bankverbindungPrimaer(),"Verein A","Bank A","DE89 3704 0044 0532 0130 00","COBADEFFXXX");
        assertBank(created.bankverbindungAlternativ(),"Verein B","Bank B","DE12 5001 0517 0648 4898 90","INGDDEFFXXX");
        var alt=alternativ();alt.setKontoinhaber("Neuer Inhaber");alt.setBankName("Neue Bank");
        service.speichern(new VermietungBankverbindungenService.Aenderung(0L,primaer(),alt,false));
        assertBank(service.lesen().bankverbindungAlternativ(),"Neuer Inhaber","Neue Bank","DE12 5001 0517 0648 4898 90","INGDDEFFXXX");
        var mapper=new ObjectMapper().findAndRegisterModules();String json=mapper.writeValueAsString(service.lesen());
        assertFalse(json.contains("vollstaendig"));assertEquals("Neuer Inhaber",mapper.readValue(json,VermietungBankverbindungenService.Ansicht.class).bankverbindungAlternativ().getKontoinhaber());
        assertFalse(mapper.writeValueAsString(new MietobjektDTO()).contains("bankverbindung"));
    }

    @Test void validierungPrueftBeideZentralenIbansUndFehlendeIban() {
        try(var factory=Validation.buildDefaultValidatorFactory()){
            var validator=factory.getValidator();var a=primaer();var b=alternativ();
            var dto=new VermietungBankverbindungenService.Aenderung(0L,a,b,false);
            assertTrue(validator.validate(dto).isEmpty());b.setIban("DE00000000000000000000");assertFalse(validator.validate(dto).isEmpty());
            b.setIban("DE12500105170648489890");a.setIban("");assertFalse(validator.validate(dto).isEmpty());
            assertTrue(validator.validate(new VermietungBankverbindungenService.Aenderung(0L,null,null,false)).isEmpty());
        }
        assertNull(Bankverbindung.normalisiert(new Bankverbindung(" ","",null,"")));
    }

    @Test void standardAuswahlAlternativUndAeltereClients() {
        var objekt = new Mietobjekt(); objekt.setBankverbindungAlternativ(alternativ());
        var buchung = new Buchung();
        BuchungBankverbindung.waehlen(buchung, objekt, null);
        assertEquals(BankverbindungAuswahl.PRIMAER, buchung.getBankverbindungAuswahl());
        BuchungBankverbindung.waehlen(buchung, objekt, BankverbindungAuswahl.ALTERNATIV);
        BuchungBankverbindung.waehlen(buchung, objekt, null);
        assertEquals(BankverbindungAuswahl.ALTERNATIV, buchung.getBankverbindungAuswahl());
        BuchungBankverbindung.waehlen(buchung, objekt, BankverbindungAuswahl.PRIMAER);
        assertEquals(BankverbindungAuswahl.PRIMAER, buchung.getBankverbindungAuswahl());
    }

    @Test void fehlendesAlternativkontoUndFremdesObjektWerdenAbgewiesen() {
        var objekt = new Mietobjekt(); var buchung = new Buchung();
        assertThrows(IllegalArgumentException.class, () -> BuchungBankverbindung.waehlen(buchung, objekt, BankverbindungAuswahl.ALTERNATIV));
        objekt.setBankverbindungAlternativ(new Bankverbindung("Name", "Bank", " ", ""));
        assertThrows(IllegalArgumentException.class, () -> BuchungBankverbindung.waehlen(buchung, objekt, BankverbindungAuswahl.ALTERNATIV));
        assertEquals(BankverbindungAuswahl.PRIMAER, buchung.getBankverbindungAuswahl());
    }

    private void assertBank(Bankverbindung b, String inhaber, String name, String iban, String bic) {
        assertEquals(inhaber,b.getKontoinhaber()); assertEquals(name,b.getBankName());
        assertEquals(iban,b.getIban()); assertEquals(bic,b.getBic());
    }
}
