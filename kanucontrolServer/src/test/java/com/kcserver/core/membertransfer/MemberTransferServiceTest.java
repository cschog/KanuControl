package com.kcserver.core.membertransfer;

import com.fasterxml.jackson.databind.*;
import com.kcserver.core.dto.person.PersonSaveDTO;
import com.kcserver.core.entity.*;
import com.kcserver.core.mapper.PersonMapper;
import com.kcserver.core.repository.*;
import com.kcserver.core.service.*;
import com.kcserver.core.service.person.*;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.kjfp.repository.PersonRepository;
import com.kcserver.kjfp.service.AltersService;
import com.kcserver.kjfp.service.teilnehmer.KjfpTeilnehmerService;
import com.kcserver.kjfp.enumtype.Sex;
import jakarta.persistence.*;
import jakarta.validation.Validation;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;
import org.mapstruct.factory.Mappers;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static com.kcserver.core.membertransfer.MemberTransferDTOs.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class MemberTransferServiceTest {
    PersonRepository people; VereinRepository clubs; VeranstaltungRepository events; TeilnehmerRepository participants;
    PersonService personService; MitgliedService memberships; TeilnehmerService participantService; KjfpTeilnehmerService kjfp;
    EntityManager em; MemberImportAuditService audit; MemberTransferService service;
    ObjectMapper json = new ObjectMapper().findAndRegisterModules().disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    final jakarta.validation.ValidatorFactory vf = Validation.buildDefaultValidatorFactory();
    @BeforeEach void setup() {
        people=mock(PersonRepository.class);clubs=mock(VereinRepository.class);events=mock(VeranstaltungRepository.class);participants=mock(TeilnehmerRepository.class);
        personService=mock(PersonService.class);memberships=mock(MitgliedService.class);participantService=mock(TeilnehmerService.class);kjfp=mock(KjfpTeilnehmerService.class);
        em=mock(EntityManager.class); audit=mock(MemberImportAuditService.class);
        service=new MemberTransferService(people,clubs,events,participants,personService,memberships,participantService,kjfp,
                new PersonDataStatusService(new AltersService()),Mappers.getMapper(PersonMapper.class),json,vf.getValidator(),new MemberTransferSecurity(),em,audit,mock(com.kcserver.kjfp.repository.abrechnung.AbrechnungRepository.class));
        TenantContext.setCurrentTenant("club_a"); role("KJFP");
        when(people.findAll()).thenReturn(List.of());when(clubs.findAll()).thenReturn(List.of());
        Query query=mock(Query.class);when(em.createNativeQuery(anyString())).thenReturn(query);when(query.setParameter(anyString(),any())).thenReturn(query);
    }
    @AfterEach void cleanup(){SecurityContextHolder.clearContext();TenantContext.clear();vf.close();if(TransactionSynchronizationManager.isSynchronizationActive())TransactionSynchronizationManager.clearSynchronization();}
    void role(String role) {SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("tester","",List.of(new SimpleGrantedAuthority("ROLE_"+role))));}
    PersonSaveDTO data(){var p=new PersonSaveDTO();p.setVorname("Anna");p.setName("Muster");p.setSex(Sex.WEIBLICH);p.setGeburtsdatum(LocalDate.of(2000,1,2));p.setCountryCode("DE");p.setAktiv(true);return p;}
    Input input(PersonSaveDTO p){return new Input(p,List.of(),false,null);}
    Request request(List<Input> rows,List<Decision> decisions){return new Request(new Document(MemberTransferService.FORMAT,1,rows),decisions,Action.USE,false,null,null,false,null);}
    Decision decision(Action action,Long id,Set<String> fields){return new Decision(0,action,id,fields,false,true,null);}
    Person existing(){var p=Mappers.getMapper(PersonMapper.class).toNewEntity(data());p.setId(10L);p.setMitgliedschaften(new ArrayList<>());when(people.findAll()).thenReturn(List.of(p));when(people.findById(10L)).thenReturn(Optional.of(p));when(em.find(Person.class,10L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(p);return p;}
    Row row(Request request){return service.preview(request).rows().getFirst();}
    Veranstaltung event(){var v=new Veranstaltung();v.setId(5L);v.setName("Freizeit");v.setAktiv(true);v.setKjfpAktiv(true);v.setFahrtenAktiv(true);v.setBeginnDatum(LocalDate.of(2027,7,1));when(events.findById(5L)).thenReturn(Optional.of(v));when(em.find(Veranstaltung.class,5L,LockModeType.PESSIMISTIC_WRITE)).thenReturn(v);return v;}
    Request withEvent(Request r,boolean kjfp){event();return new Request(r.document(),r.decisions(),r.strategy(),r.memberships(),r.vereinId(),5L,kjfp,null);}
    void execute(Preview p){TransactionSynchronizationManager.initSynchronization();service.execute(p.previewId());}

    @Test void newPeopleAndNoWritesBeforeConfirmation(){var p=service.preview(request(List.of(input(data())),List.of()));assertTrue(p.executable());assertEquals(1,p.summary().created());verifyNoInteractions(personService,memberships,participantService,kjfp,audit);verify(em,never()).flush();}
    @Test void existingPersonDefaultsToUse(){existing();var p=service.preview(request(List.of(input(data())),List.of()));assertEquals(Status.IDENTISCH,p.rows().getFirst().status());assertEquals(1,p.summary().used());}
    @Test void mixedPeople(){existing();var other=data();other.setVorname("Berta");var p=service.preview(request(List.of(input(data()),input(other)),List.of()));assertEquals(1,p.summary().created());assertEquals(1,p.summary().used());}
    @Test void normalizationFindsPerson(){existing();var p=data();p.setVorname(" ANNA ");p.setName("  muster ");assertEquals(10L,row(request(List.of(input(p)),List.of())).decision().personId());}
    @ParameterizedTest @EnumSource(value=Action.class,names={"USE","UPDATE","COMPLETE","SKIP"})
    void globalStrategiesForUniqueMatches(Action action){existing();var r=request(List.of(input(data())),List.of());var p=service.preview(new Request(r.document(),List.of(),action,false,null,null,false,null));assertEquals(action,p.rows().getFirst().decision().action());}
    @Test void updateAllNonemptyFields(){var p=data();p.setEmail("neu@example.org");var old=data();old.setTelefon("123");var merged=service.merged(old,p,decision(Action.UPDATE,10L,null));assertEquals("neu@example.org",merged.getEmail());assertEquals("123",merged.getTelefon());}
    @Test void updateSelectedFieldsOnly(){var old=data();old.setTelefon("123");old.setEmail("alt@example.org");var p=data();p.setTelefon("456");p.setEmail("neu@example.org");var merged=service.merged(old,p,decision(Action.UPDATE,10L,Set.of("telefon")));assertEquals("456",merged.getTelefon());assertEquals("alt@example.org",merged.getEmail());}
    @Test void completeKeepsExistingValues(){var old=data();old.setEmail("alt@example.org");var p=data();p.setEmail("neu@example.org");p.setTelefon("123");var merged=service.merged(old,p,decision(Action.COMPLETE,10L,null));assertEquals("alt@example.org",merged.getEmail());assertEquals("123",merged.getTelefon());}
    @ParameterizedTest @NullAndEmptySource @ValueSource(strings={" ","  "}) void emptyValuesNeverErase(String value){var old=data();old.setTelefon("123");var p=data();p.setTelefon(value);assertEquals("123",service.merged(old,p,decision(Action.UPDATE,10L,null)).getTelefon());}
    @Test void ambiguousCandidatesNeedExplicitChoice(){var a=existing();var b=Mappers.getMapper(PersonMapper.class).toNewEntity(data());b.setId(11L);when(people.findById(11L)).thenReturn(Optional.of(b));when(people.findAll()).thenReturn(List.of(a,b));assertNull(row(request(List.of(input(data())),List.of())).decision().action());assertTrue(service.preview(request(List.of(input(data())),List.of(decision(Action.USE,10L,null)))).executable());}
    @Test void globalStrategyDoesNotResolveAmbiguity(){var a=existing();var b=Mappers.getMapper(PersonMapper.class).toNewEntity(data());b.setId(11L);when(people.findById(11L)).thenReturn(Optional.of(b));when(people.findAll()).thenReturn(List.of(a,b));var r=request(List.of(input(data())),List.of());assertFalse(service.preview(new Request(r.document(),List.of(),Action.UPDATE,false,null,null,false,null)).executable());}
    @Test void fileDuplicatesRequireDecision(){var p=service.preview(request(List.of(input(data()),input(data())),List.of()));assertFalse(p.executable());assertEquals(Status.MEHRDEUTIG,p.rows().getFirst().status());}
    @Test void skipHasNoEffects(){existing();var p=service.preview(request(List.of(input(data())),List.of(decision(Action.SKIP,10L,null))));execute(p);verifyNoInteractions(personService,memberships,participantService,kjfp);assertEquals(1,p.summary().skipped());}
    @Test void forcedDuplicateRequiresConfirmation(){existing();assertFalse(service.preview(request(List.of(input(data())),List.of(decision(Action.CREATE,null,null)))).executable());var d=new Decision(0,Action.CREATE,null,null,true,false,null);assertTrue(service.preview(request(List.of(input(data())),List.of(d))).executable());}
    @Test void differentBirthdayNeverPreselectsEvenSingleCandidate(){
        existing();var p=data();p.setGeburtsdatum(LocalDate.of(2001,1,2));var row=row(request(List.of(input(p)),List.of()));
        assertEquals(Status.MEHRDEUTIG,row.status());assertNull(row.decision().personId());assertNull(row.decision().action());
    }
    @Test void missingBirthIsIncomplete(){var p=data();p.setGeburtsdatum(null);assertEquals(Status.UNVOLLSTAENDIG,row(request(List.of(input(p)),List.of())).status());}
    @Test void estimatedBirthdayMatchesYear(){existing();var p=data();p.setGeburtsdatum(LocalDate.of(2000,12,31));assertEquals(10L,row(request(List.of(new Input(p,List.of(),true,null)),List.of())).decision().personId());}
    @Test void membershipPreviewDetectsExistingAndMissing(){Person p=existing();Verein club=new Verein();club.setId(7L);club.setName("Verein");club.setAbk("V");when(clubs.findById(7L)).thenReturn(Optional.of(club));when(clubs.findAll()).thenReturn(List.of(club));var base=request(List.of(input(data())),List.of());var r=new Request(base.document(),List.of(),Action.USE,true,7L,null,false,null);assertEquals(1,service.preview(r).summary().newMemberships());Mitglied m=new Mitglied();m.setId(1L);m.setVerein(club);m.setHauptVerein(true);p.getMitgliedschaften().add(m);assertEquals(1,service.preview(r).summary().existingMemberships());assertEquals(0,service.preview(r).summary().newMemberships());}
    @Test void clubIdentityResolvesWithoutTechnicalIds(){existing();Verein club=new Verein();club.setId(7L);club.setName("Testverein");club.setAbk("TV");when(clubs.findAll()).thenReturn(List.of(club));var r=request(List.of(new Input(data(),List.of(new Club(" Testverein ","tv",null,true)),false,null)),List.of());assertEquals(1,service.preview(new Request(r.document(),List.of(),Action.USE,true,null,null,false,null)).summary().newMemberships());}
    @ParameterizedTest @ValueSource(booleans={true,false}) void kjfpAndGeneralEventImportWithoutMembership(boolean kjfp){existing();var p=service.preview(withEvent(request(List.of(input(data())),List.of()),kjfp));assertTrue(p.executable());assertEquals(1,p.summary().newParticipants());assertEquals(0,p.summary().newMemberships());execute(p);if(kjfp)verify(this.kjfp).addTeilnehmer(5L,10L);else verify(participantService).addAllgemein(5L,10L);verifyNoInteractions(memberships);}
    @Test void existingParticipantAndPaymentsAreUntouched(){existing();var r=withEvent(request(List.of(input(data())),List.of()),true);var t=new Teilnehmer();t.setRolle(com.kcserver.core.enumtype.TeilnehmerRolle.MITARBEITER);t.setIndividuellerBeitrag(new java.math.BigDecimal("123.45"));when(participants.findByVeranstaltungIdAndPersonId(5L,10L)).thenReturn(Optional.of(t));var p=service.preview(r);assertEquals(1,p.summary().existingParticipants());execute(p);verifyNoInteractions(participantService,kjfp);assertEquals(new java.math.BigDecimal("123.45"),t.getIndividuellerBeitrag());assertEquals(com.kcserver.core.enumtype.TeilnehmerRolle.MITARBEITER,t.getRolle());}
    @Test void individualEventExclusion(){existing();var d=new Decision(0,Action.USE,10L,null,false,false,null);var p=service.preview(withEvent(request(List.of(input(data())),List.of(d)),false));assertEquals(1,p.summary().excludedParticipants());execute(p);verifyNoInteractions(participantService,kjfp);}
    @Test void differentRolesArePreserved(){existing();var b=data();b.setVorname("Berta");var r=withEvent(request(List.of(input(data()),input(b)),List.of(new Decision(0,Action.USE,10L,null,false,true,com.kcserver.core.enumtype.TeilnehmerRolle.MITARBEITER),new Decision(1,Action.CREATE,null,null,false,true,null))),true);var p=service.preview(r);assertTrue(p.executable());assertNotEquals(p.rows().get(0).decision().role(),p.rows().get(1).decision().role());}
    @Test void tooYoungEmployeeCannotBypassKjfpRules(){var p=data();p.setGeburtsdatum(LocalDate.of(2020,1,1));var r=withEvent(request(List.of(input(p)),List.of(new Decision(0,Action.CREATE,null,null,false,true,com.kcserver.core.enumtype.TeilnehmerRolle.MITARBEITER))),true);assertFalse(service.preview(r).executable());}
    @Test void missingEfzIsVisibleWarningNotAutomaticFunding(){existing();var p=service.preview(withEvent(request(List.of(input(data())),List.of()),true));assertTrue(p.rows().getFirst().warnings().stream().anyMatch(v->v.contains("Führungszeugnis")));assertTrue(p.executable());}
    @Test void malformedFormatAndVersionRejected(){assertThrows(ResponseStatusException.class,()->service.preview(new Request(new Document("other",1,List.of()),List.of(),null,false,null,null,false,null)));assertThrows(ResponseStatusException.class,()->service.preview(new Request(new Document(MemberTransferService.FORMAT,2,List.of(input(data()))),List.of(),null,false,null,null,false,null)));}
    @Test void invalidPersonalDataIsVisible(){var p=data();p.setEmail("invalid");assertFalse(service.preview(request(List.of(input(p)),List.of())).executable());}
    @Test void invalidRecordCanBeExplicitlySkipped(){var r=request(Collections.singletonList(null),List.of(decision(Action.SKIP,null,null)));assertTrue(service.preview(r).executable());}
    @Test void missingPermissionsAndTenantRejected(){role("USER");assertThrows(ResponseStatusException.class,()->service.preview(request(List.of(input(data())),List.of())));role("KJFP");TenantContext.clear();assertThrows(ResponseStatusException.class,()->service.eventOptions());}
    @Test void fahrtenRoleCannotChangeMemberships(){role("FAHRTEN");var r=request(List.of(input(data())),List.of());assertThrows(ResponseStatusException.class,()->service.preview(new Request(r.document(),List.of(),Action.USE,true,null,null,false,null)));}
    @Test void foreignPersonIdRejected(){existing();assertFalse(service.preview(request(List.of(input(data())),List.of(decision(Action.USE,999L,null)))).executable());}
    @Test void foreignEventIdRejected(){assertThrows(ResponseStatusException.class,()->service.preview(new Request(request(List.of(input(data())),List.of()).document(),List.of(),null,false,null,999L,false,null)));}
    @Test void previewTicketIsBoundToTenantAndUser(){var p=service.preview(request(List.of(input(data())),List.of()));TenantContext.setCurrentTenant("club_b");assertThrows(ResponseStatusException.class,()->service.execute(p.previewId()));verifyNoInteractions(personService);}
    @Test void repeatedFileUsesExistingPerson(){existing();var r=request(List.of(input(data())),List.of());assertEquals(Action.USE,row(r).decision().action());assertEquals(Action.USE,row(r).decision().action());}
    @Test void cancellationDoesNotWrite(){service.preview(request(List.of(input(data())),List.of()));verifyNoInteractions(personService,memberships,participantService,kjfp,audit);}
    @Test void changedPersonAfterPreviewIsRejected(){var person=existing();var p=service.preview(request(List.of(input(data())),List.of(decision(Action.UPDATE,10L,null))));person.setEmail("changed@example.org");assertThrows(ResponseStatusException.class,()->service.execute(p.previewId()));verifyNoInteractions(personService);}
    @Test void closedEventAfterPreviewIsRejected(){existing();var r=withEvent(request(List.of(input(data())),List.of()),true);var p=service.preview(r);events.findById(5L).orElseThrow().setAktiv(false);assertThrows(ResponseStatusException.class,()->service.execute(p.previewId()));verifyNoInteractions(personService,participantService,kjfp);}
    @Test void duplicateExecuteIsRejected(){existing();var p=service.preview(request(List.of(input(data())),List.of()));execute(p);assertThrows(ResponseStatusException.class,()->service.execute(p.previewId()));}
    @Test void malformedRowCanBeReviewedAndExplicitlySkipped() throws Exception {
        var document=json.readValue("{\"format\":\"KanuControl-Personen\",\"version\":1,\"personen\":[{\"person\":{\"name\":\"Muster\",\"vorname\":\"Anna\",\"geburtsdatum\":\"not-a-date\"}}]}",Document.class);
        assertNotNull(document.personen().getFirst().error());
        assertFalse(service.preview(new Request(document,List.of(),Action.USE,false,null,null,false,null)).executable());
        assertTrue(service.preview(new Request(document,List.of(decision(Action.SKIP,null,null)),Action.USE,false,null,null,false,null)).executable());
    }
    @Test void fileTechnicalIdsAndMembershipIdsAreIgnored() throws Exception {
        Input input=json.readValue("{\"person\":{\"id\":999,\"name\":\"Muster\",\"vorname\":\"Anna\",\"mitgliedschaften\":[{\"vereinId\":999}]}}",Input.class);
        assertNull(input.error());assertNull(input.person().getMitgliedschaften());assertEquals("Anna",input.person().getVorname());
    }
    @Test void exportHasNoTechnicalIdsAndCanBeReadAgain() throws Exception {var person=existing();when(people.findAllById(any())).thenReturn(List.of(person));var document=service.exportPeople(List.of(10L));String file=json.writeValueAsString(document);assertFalse(file.contains("\"id\""));assertFalse(file.contains("vereinId"));assertEquals(1,service.preview(request(json.readValue(file,Document.class).personen(),List.of())).summary().used());}
}
