package com.kcserver.kjfp.service.pdf;

import com.kcserver.core.entity.*;
import com.kcserver.core.repository.*;
import com.kcserver.kjfp.dto.validation.*;
import com.kcserver.kjfp.enumtype.PdfDokumentTyp;
import com.kcserver.kjfp.repository.PlanungRepository;
import com.kcserver.kjfp.repository.abrechnung.*;
import com.kcserver.kjfp.repository.zahlungsnachweis.ZahlungsnachweisRepository;
import com.kcserver.kjfp.repository.fahrkosten.ReisekostenabrechnungRepository;
import com.kcserver.kjfp.service.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class DokumentNavigationTest {
    final VeranstaltungRepository events=mock(VeranstaltungRepository.class);
    final TeilnehmerRepository participants=mock(TeilnehmerRepository.class);
    final VereinDataStatusService clubs=mock(VereinDataStatusService.class);
    final VeranstaltungDataStatusService eventStatus=mock(VeranstaltungDataStatusService.class);
    final DokumentValidationService service=new DokumentValidationService(events,participants,mock(PlanungRepository.class),
            mock(AbrechnungBuchungRepository.class),mock(AbrechnungBelegRepository.class),mock(ZahlungsnachweisRepository.class),
            mock(ReisekostenabrechnungRepository.class),clubs,mock(FoerderService.class),eventStatus);
    Veranstaltung event() {
        var v=new Veranstaltung();v.setId(7L);v.setBeginnDatum(java.time.LocalDate.of(2027,7,1));
        var verein=new Verein();verein.setId(3L);verein.setPlz("12345");v.setVerein(verein);
        when(events.findByIdWithRelations(7L)).thenReturn(Optional.of(v));when(participants.findAllKjfpWithPerson(7L)).thenReturn(List.of());
        when(clubs.determineStatus(verein,true)).thenReturn(new VereinDataStatusDTO());when(eventStatus.getPersonenMitFehlendemEfz(v)).thenReturn(List.of());
        return v;
    }
    @Test void leaderTelephoneNavigatesByIdAndStableCode() {
        var v=event();var p=new Person();p.setId(22L);p.setStrasse("Weg");v.setLeiter(p);
        var result=service.validate(7L,PdfDokumentTyp.ANMELDUNG);
        var message=result.getErrors().stream().filter(m->"LEITER_TELEFON".equals(m.code())).findFirst().orElseThrow();
        assertEquals("PERSON",message.target().type());assertEquals(22L,message.target().entityId());
        assertEquals(7L,message.target().contextId());assertEquals("telefon",message.target().field());
        p.setTelefon("01234");assertTrue(service.validate(7L,PdfDokumentTyp.ANMELDUNG).getErrors().stream().noneMatch(m->"LEITER_TELEFON".equals(m.code())));
    }
    @Test void missingBirthDatesKeepExactPeopleAndWarningsNeverBlockDataControl() {
        var v=event();var p=new Person();p.setId(42L);p.setName("Test");var t=new Teilnehmer();t.setPerson(p);
        when(participants.findAllKjfpWithPerson(7L)).thenReturn(List.of(t));
        when(eventStatus.getPersonenMitFehlendemEfz(v)).thenReturn(List.of(p));
        var result=service.validate(7L,PdfDokumentTyp.TEILNEHMERLISTE);
        assertTrue(result.getErrors().stream().anyMatch(m->"PERSON_GEBURTSDATUM".equals(m.code()) && m.target().entityId().equals(42L)));
        var control=service.validate(7L,PdfDokumentTyp.TEILNEHMER_DATENKONTROLLE);
        assertTrue(control.isValid());assertEquals(1,control.getWarnings().size());
        assertEquals("PERSON_EFZ",control.getWarnings().getFirst().code());
    }
    @Test void everyDocumentErrorHasStructuredDestinationAndLegacyMessagesStillWork() throws Exception {
        event();
        for(var typ:PdfDokumentTyp.values()) {
            var result=service.validate(7L,typ);
            for(var message:result.getErrors()){assertNotNull(message.code(),typ.name());assertNotNull(message.target(),typ.name());}
        }
        var legacy=com.kcserver.core.validation.ValidationMessage.warning("Hinweis","legacy");
        assertNull(legacy.target());assertNull(legacy.code());
        var json=new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(service.validate(7L,PdfDokumentTyp.ANMELDUNG));
        assertTrue(json.contains("\"code\":\"LEITER_MISSING\""));
    }
}
