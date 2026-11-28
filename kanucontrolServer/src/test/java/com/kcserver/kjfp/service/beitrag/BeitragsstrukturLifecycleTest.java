package com.kcserver.kjfp.service.beitrag;

import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.exception.ReferenceConflictException;
import com.kcserver.core.exception.GlobalExceptionHandler;
import com.kcserver.core.repository.VeranstaltungRepository;
import com.kcserver.kjfp.entity.beitraege.*;
import com.kcserver.kjfp.mapper.BeitragsstrukturMapper;
import com.kcserver.kjfp.repository.beitrag.*;
import org.junit.jupiter.api.Test;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class BeitragsstrukturLifecycleTest {
    final BeitragsstrukturRepository repository = mock(BeitragsstrukturRepository.class);
    final VeranstaltungRepository events = mock(VeranstaltungRepository.class);
    final BeitragsstrukturService service = new BeitragsstrukturService(repository, mock(BeitragsregelRepository.class),
            new BeitragsregelValidator(), org.mapstruct.factory.Mappers.getMapper(BeitragsstrukturMapper.class), events);
    Beitragsstruktur struktur() {
        var s = new Beitragsstruktur(); s.setId(9L); s.setName("Test"); s.setAktiv(true); s.setRegeln(new ArrayList<>());
        when(repository.findById(9L)).thenReturn(Optional.of(s)); when(repository.findLockedById(9L)).thenReturn(Optional.of(s)); when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
        return s;
    }
    @Test void unusedStructureIsDeletedAndFlushed() {
        var s = struktur(); when(events.findByBeitragsstruktur_Id(9L)).thenReturn(List.of());
        service.delete(9L); verify(repository).delete(s); verify(repository).flush();
    }
    @Test void referencesProduceStructuredConflictWithoutDeletingAnything() throws Exception {
        struktur(); var v = new Veranstaltung(); v.setId(42L); v.setName("Osterfreizeit 2026");
        when(events.findByBeitragsstruktur_Id(9L)).thenReturn(List.of(v));
        var ex = assertThrows(ReferenceConflictException.class, () -> service.delete(9L));
        verify(repository, never()).delete(any());
        var response = new GlobalExceptionHandler().handleReferenceConflict(ex);
        assertEquals(409, response.getStatusCode().value());
        assertEquals("BEITRAGSSTRUKTUR_IN_USE", response.getBody().get("code"));
        assertEquals(List.of(new ReferenceConflictException.Reference(42L, "Osterfreizeit 2026")), response.getBody().get("references"));
        var json = new com.fasterxml.jackson.databind.ObjectMapper().writeValueAsString(response.getBody());
        assertTrue(json.contains("Osterfreizeit 2026"));
    }
    @Test void deleteEndpointReturns409AndReferenceIds() throws Exception {
        var controllerService = mock(BeitragsstrukturService.class);
        doThrow(new ReferenceConflictException(List.of(new ReferenceConflictException.Reference(42L, "Freizeit"))))
                .when(controllerService).delete(9L);
        var mvc = org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup(
                new com.kcserver.kjfp.controller.BeitragsstrukturController(controllerService))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/beitragsstrukturen/9"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isConflict())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.code").value("BEITRAGSSTRUKTUR_IN_USE"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.references[0].id").value(42));
    }

    @Test void archiveAndReactivatePreserveRulesAndAmounts() {
        var s = struktur(); var rule = new Beitragsregel(); rule.setSortierung(0); rule.setBeitrag(java.math.BigDecimal.TEN); s.getRegeln().add(rule);
        assertFalse(service.setAktiv(9L, false).isAktiv()); assertSame(rule, s.getRegeln().getFirst());
        assertEquals(java.math.BigDecimal.TEN, rule.getBeitrag());
        assertTrue(service.setAktiv(9L, true).isAktiv());
    }
    @Test void archivedTemplateCannotBeAssigned() {
        var s = struktur(); s.setTemplate(true); s.setAktiv(false);
        var ex = assertThrows(org.springframework.web.server.ResponseStatusException.class, () -> service.copyFromTemplateEntity(9L,"Neu"));
        assertEquals(409, ex.getStatusCode().value()); verify(repository, never()).save(any());
    }
}
