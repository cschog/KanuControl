package com.kcserver.core.membertransfer;

import com.kcserver.core.dto.person.PersonSaveDTO;
import com.kcserver.core.entity.*;
import com.kcserver.core.repository.*;
import com.kcserver.core.service.person.PersonService;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.kjfp.enumtype.Sex;
import com.kcserver.support.tenant.AbstractTenantIntegrationTest;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.util.*;
import static com.kcserver.core.membertransfer.MemberTransferDTOs.*;
import static org.junit.jupiter.api.Assertions.*;

/** Real commits and PostgreSQL rollback, using only the configured disposable test database. */
@WithMockUser(username="json-tester",roles="KJFP")
class MemberTransferIntegrationTest extends AbstractTenantIntegrationTest {
    @Override protected String tenant(){return "member_import_test";}
    @Autowired MemberTransferService transfer;
    @Autowired PersonService people;
    @Autowired VereinRepository clubs;
    @Autowired VeranstaltungRepository events;
    @Autowired MitgliedRepository memberships;
    @Autowired TeilnehmerRepository participants;
    @Autowired MemberImportAuditRepository audits;
    Verein club; Veranstaltung event;
    @BeforeEach void fixture(){
        jdbcTemplate.execute("TRUNCATE member_import_test.member_import_audit RESTART IDENTITY");
        club=new Verein();club.setName("Testverein");club.setAbk("TV");club=clubs.saveAndFlush(club);
        event=new Veranstaltung();event.setName("Testfahrt");event.setVerein(club);event.setAktiv(true);
        event.setBeginnDatum(LocalDate.of(2027,7,1));event.setEndeDatum(LocalDate.of(2027,7,7));
        event.setKjfpAktiv(true);event.setFahrtenAktiv(true);event=events.saveAndFlush(event);
    }
    PersonSaveDTO person(String name){var p=new PersonSaveDTO();p.setVorname(name);p.setName("Testperson");p.setSex(Sex.WEIBLICH);p.setGeburtsdatum(LocalDate.of(2000,1,2));p.setStrasse("Straße 1");p.setPlz("52062");p.setOrt("Aachen");p.setEmail("old@example.org");p.setCountryCode("DE");p.setAktiv(true);return p;}
    Request request(List<PersonSaveDTO> people,List<Decision> decisions,boolean members,Long eventId,boolean kjfp){return new Request(new Document(MemberTransferService.FORMAT,1,people.stream().map(p->new Input(p,List.of(new Club("Testverein","TV",null,true)),false,null)).toList()),decisions,Action.USE,members,null,eventId,kjfp,null);}
    long count(String table){return jdbcTemplate.queryForObject("SELECT count(*) FROM member_import_test."+table,Long.class);}
    @Test void exportImportRoundTripAndRepeatAreIdempotent(){
        var source=request(List.of(person("Anna")),List.of(),true,event.getId(),true);
        Preview p=transfer.preview(source);assertEquals(0,count("person"));assertEquals(0,count("mitglied"));assertEquals(0,count("teilnehmer"));assertEquals(0,count("member_import_audit"));
        transfer.execute(p.previewId());assertEquals(1,count("person"));assertEquals(1,count("mitglied"));assertEquals(1,count("teilnehmer"));assertEquals(1,count("member_import_audit"));
        Long id=jdbcTemplate.queryForObject("select id from member_import_test.person",Long.class);
        var document=transfer.exportPeople(List.of(id));
        var again=new Request(document,List.of(),Action.USE,true,null,event.getId(),true,null);
        Preview repeat=transfer.preview(again);assertEquals(1,repeat.summary().used());assertEquals(1,repeat.summary().existingMemberships());assertEquals(1,repeat.summary().existingParticipants());
        transfer.execute(repeat.previewId());assertEquals(1,count("person"));assertEquals(1,count("mitglied"));assertEquals(1,count("teilnehmer"));
    }
    @Test void updatingPersonPreservesMembershipAndPrincipalClub(){
        transfer.execute(transfer.preview(request(List.of(person("Anna")),List.of(),true,null,false)).previewId());
        Long id=jdbcTemplate.queryForObject("select id from member_import_test.person",Long.class);
        long membershipId=jdbcTemplate.queryForObject("select id from member_import_test.mitglied",Long.class);
        var input=person("Anna");input.setEmail("new@example.org");input.setStrasse("");
        var d=new Decision(0,Action.UPDATE,id,Set.of("email","strasse"),false,false,null);
        transfer.execute(transfer.preview(request(List.of(input),List.of(d),false,null,false)).previewId());
        assertEquals("new@example.org",jdbcTemplate.queryForObject("select email from member_import_test.person",String.class));
        assertEquals("Straße 1",jdbcTemplate.queryForObject("select strasse from member_import_test.person",String.class));
        assertEquals(membershipId,jdbcTemplate.queryForObject("select id from member_import_test.mitglied",Long.class));
        assertTrue(jdbcTemplate.queryForObject("select haupt_verein from member_import_test.mitglied",Boolean.class));
    }
    @Test void participantOnlyImportCreatesNoMembershipAndKeepsPayments(){
        transfer.execute(transfer.preview(request(List.of(person("Anna")),List.of(),false,event.getId(),false)).previewId());
        assertEquals(0,count("mitglied"));assertEquals(1,count("teilnehmer"));
        jdbcTemplate.update("update member_import_test.teilnehmer set individueller_beitrag=123.45,rolle='M'");
        transfer.execute(transfer.preview(request(List.of(person("Anna")),List.of(),false,event.getId(),true)).previewId());
        assertEquals(new java.math.BigDecimal("123.45"),jdbcTemplate.queryForObject("select individueller_beitrag from member_import_test.teilnehmer",java.math.BigDecimal.class));
        assertEquals("M",jdbcTemplate.queryForObject("select rolle from member_import_test.teilnehmer",String.class));
        assertFalse(jdbcTemplate.queryForObject("select kjfp_zugeordnet from member_import_test.teilnehmer",Boolean.class));
    }
    @Test void lateTechnicalFailureRollsBackAllPeopleMembershipsAndParticipants(){
        var p=transfer.preview(request(List.of(person("Anna"),person("Crash")),List.of(),true,event.getId(),false));
        jdbcTemplate.execute("CREATE FUNCTION member_import_test.fail_json_participant() RETURNS trigger LANGUAGE plpgsql AS 'BEGIN IF EXISTS (SELECT 1 FROM member_import_test.person WHERE id=NEW.person_id AND vorname=''Crash'') THEN RAISE EXCEPTION ''injected JSON import failure''; END IF; RETURN NEW; END'");
        jdbcTemplate.execute("CREATE TRIGGER fail_json BEFORE INSERT ON member_import_test.teilnehmer FOR EACH ROW EXECUTE FUNCTION member_import_test.fail_json_participant()");
        try {
            assertThrows(RuntimeException.class,()->transfer.execute(p.previewId()));
            assertEquals(0,count("person"));assertEquals(0,count("mitglied"));assertEquals(0,count("teilnehmer"));assertEquals(0,count("member_import_audit"));
        } finally {jdbcTemplate.execute("DROP TRIGGER fail_json ON member_import_test.teilnehmer");jdbcTemplate.execute("DROP FUNCTION member_import_test.fail_json_participant()");}
    }
    @Test void changeBetweenPreviewAndExecutionIsNotOverwritten(){
        Long id=people.createPerson(person("Anna")).getId();
        var input=person("Anna");input.setEmail("import@example.org");
        var p=transfer.preview(request(List.of(input),List.of(new Decision(0,Action.UPDATE,id,null,false,false,null)),false,null,false));
        jdbcTemplate.update("update member_import_test.person set email='concurrent@example.org' where id=?",id);
        assertThrows(ResponseStatusException.class,()->transfer.execute(p.previewId()));
        assertEquals("concurrent@example.org",jdbcTemplate.queryForObject("select email from member_import_test.person",String.class));
    }
    @Test void eventClosedAfterPreviewPreventsImport(){
        var p=transfer.preview(request(List.of(person("Anna")),List.of(),false,event.getId(),true));
        jdbcTemplate.update("update member_import_test.veranstaltung set aktiv=false where id=?",event.getId());
        assertThrows(ResponseStatusException.class,()->transfer.execute(p.previewId()));assertEquals(0,count("person"));
    }
    @Test void completedSettlementAfterPreviewPreventsImport(){
        var p=transfer.preview(request(List.of(person("Anna")),List.of(),false,event.getId(),true));
        jdbcTemplate.update("insert into member_import_test.abrechnung (veranstaltung_id,status) values (?,'ABGESCHLOSSEN')",event.getId());
        assertTrue(transfer.eventOptions().isEmpty());
        assertThrows(ResponseStatusException.class,()->transfer.execute(p.previewId()));assertEquals(0,count("person"));
    }
    @Test void additionalMembershipPreservesExistingPrincipalClub(){
        transfer.execute(transfer.preview(request(List.of(person("Anna")),List.of(),true,null,false)).previewId());
        var other=new Verein();other.setName("Anderer Verein");other.setAbk("AV");other=clubs.saveAndFlush(other);
        var r=request(List.of(person("Anna")),List.of(),true,null,false);
        var p=transfer.preview(new Request(r.document(),List.of(),Action.USE,true,other.getId(),null,false,null));
        transfer.execute(p.previewId());
        assertEquals(2,count("mitglied"));
        assertEquals(club.getId(),jdbcTemplate.queryForObject("select verein_id from member_import_test.mitglied where haupt_verein=true",Long.class));
    }
    @Test void individualEventExclusionStillCreatesPersonAndMembership(){
        var decisions=List.of(new Decision(1,Action.CREATE,null,null,false,false,null));
        var p=transfer.preview(request(List.of(person("Anna"),person("Berta")),decisions,true,event.getId(),false));
        assertEquals(1,p.summary().newParticipants());assertEquals(1,p.summary().excludedParticipants());transfer.execute(p.previewId());
        assertEquals(2,count("person"));assertEquals(2,count("mitglied"));assertEquals(1,count("teilnehmer"));
    }
    @Test void realTenantBoundaryPreventsTicketReuseAndForeignSearch(){
        Long id=people.createPerson(person("Anna")).getId();
        var p=transfer.preview(request(List.of(person("Anna")),List.of(),false,null,false));
        String other="json_other_"+UUID.randomUUID().toString().replace("-","");
        tenantSchemaProvisioner.createFromBaseline(other);
        try {
            TenantContext.setCurrentTenant(other);
            assertThrows(ResponseStatusException.class,()->transfer.execute(p.previewId()));
            var foreign=transfer.preview(request(List.of(person("Anna")),List.of(new Decision(0,Action.USE,id,null,false,false,null)),false,null,false));
            assertFalse(foreign.executable());assertTrue(foreign.rows().getFirst().candidates().isEmpty());
            assertThrows(ResponseStatusException.class,()->transfer.preview(request(List.of(person("Anna")),List.of(),false,event.getId(),false)));
        } finally {TenantContext.setCurrentTenant(tenant());jdbcTemplate.execute("DROP SCHEMA "+other+" CASCADE");}
        assertEquals(1,count("person"));
    }
}
