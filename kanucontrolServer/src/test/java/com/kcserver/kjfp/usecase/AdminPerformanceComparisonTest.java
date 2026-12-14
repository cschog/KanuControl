package com.kcserver.kjfp.usecase;

import com.kcserver.core.diagnostics.admin.AdminPerformanceService;
import com.kcserver.core.diagnostics.admin.PerformanceHistoryService;
import com.kcserver.core.enumtype.TeilnehmerRolle;
import com.kcserver.core.tenancy.TenantContext;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import java.util.List;

@Transactional
@ActiveProfiles(profiles={"test","junit"},inheritProfiles=false)
@TestPropertySource(properties={"kc.performance.enabled=true","kc.performance.admin-writes-enabled=true","kc.performance.fixture-tenant=kjfp_admin_perf_test"})
class AdminPerformanceComparisonTest extends KjfpUseCaseBasis {
    @Override protected String tenant(){return "kjfp_admin_perf_test";}
    @Autowired AdminPerformanceService performance;
    @Autowired PerformanceHistoryService history;
    @Autowired org.springframework.core.env.Environment environment;
    @Autowired com.kcserver.kjfp.repository.PlanungRepository planungRepository;
    long source() {
        var source=event();source.setName("Ardèche 2026");source.getVerein().setKjfpVerein(true);source.getLeiter().setGeburtsdatum(START.minusYears(30));
        source.setProgrammentwurfTitel("Originaltitel");source.setProgrammentwurfInhalt("<p>Originalprogramm</p>");
        person(source,null).setRolle(TeilnehmerRolle.MITARBEITER);
        em.flush();return source.getId();
    }
    void commitSeed(){TestTransaction.flagForCommit();TestTransaction.end();}
    @Test void dedicatedCopyPreservesSourceAndActiveEventAndSurvivesRestartLookup() {
        long id=source();commitSeed();
        var fixture=performance.setup(id);
        assertThat(performance.setup(id).id()).isEqualTo(fixture.id());
        assertThat(fixture.staff()).isEqualTo(1);
        assertThat(fixture.name()).startsWith("[PERF-TEST]");
        assertThat(performance.status().fixture().id()).isEqualTo(fixture.id());
        new TransactionTemplate(cleanupTxManager).executeWithoutResult(s->{
            assertThat(veranstaltungRepository.count()).isEqualTo(2);
            var original=veranstaltungRepository.findByIdWithRelations(id).orElseThrow();
            assertThat(original.isAktiv()).isTrue();assertThat(original.getName()).isEqualTo("Ardèche 2026");
            assertThat(original.getProgrammentwurfInhalt()).isEqualTo("<p>Originalprogramm</p>");
            var copy=veranstaltungRepository.findByIdWithRelations(fixture.id()).orElseThrow();
            assertThat(copy.isAktiv()).isFalse();assertThat(copy.isKjfpAktiv()).isTrue();
            assertThat(copy.getBeginnDatum()).isEqualTo(original.getBeginnDatum());
            assertThat(copy.getProgrammentwurfInhalt()).isEqualTo(original.getProgrammentwurfInhalt());
            assertThat(copy.getZahlungsnachweise()).isEmpty();
            assertThat(planungRepository.findByVeranstaltungId(fixture.id())).isPresent();
        });
        performance.prepare();
        for(var scenario:AdminPerformanceService.Scenario.values()) {
            var sample=performance.save(scenario);
            assertThat(sample.sqlAvailable()).isTrue();assertThat(sample.timings()).containsKeys("jdbc-execute","jdbc-commit","event-update-service");
            assertThat(sample.fixtureId()).isEqualTo(fixture.id());
            assertThat(sample.timings().get("jdbc-commit")[0]).isEqualTo(1);
        }
        performance.prepare();
        performance.prepare();
        new TransactionTemplate(cleanupTxManager).executeWithoutResult(s->{
            var reset=veranstaltungRepository.findById(fixture.id()).orElseThrow();
            assertThat(reset.getName()).isEqualTo("[PERF-TEST] Ardeche 2026 A");
            assertThat(reset.getProgrammentwurfInhalt()).isEqualTo("<p>PERF A</p>");
            assertThat(veranstaltungRepository.findByAktivTrue().orElseThrow().getId()).isEqualTo(id);
            assertThat(veranstaltungRepository.findById(id).orElseThrow().getName()).isEqualTo("Ardèche 2026");
            assertThat(veranstaltungRepository.findById(id).orElseThrow().getProgrammentwurfInhalt()).isEqualTo("<p>Originalprogramm</p>");
        });
    }
    @Test void failedCopyRollsBackAllNewRowsAndLeavesActiveSource() {
        long id=source();commitSeed();
        var tx=new TransactionTemplate(cleanupTxManager);
        tx.executeWithoutResult(s->jdbcTemplate.execute("ALTER TABLE "+tenant()+".planung ADD CONSTRAINT perf_test_rollback CHECK (veranstaltung_id="+id+")"));
        try {
            assertThatThrownBy(()->performance.setup(id)).hasRootCauseInstanceOf(org.postgresql.util.PSQLException.class);
            new TransactionTemplate(cleanupTxManager).executeWithoutResult(s->{
                assertThat(veranstaltungRepository.count()).isEqualTo(1);
                assertThat(veranstaltungRepository.findByAktivTrue().orElseThrow().getId()).isEqualTo(id);
            });
        }finally{tx.executeWithoutResult(s->jdbcTemplate.execute("ALTER TABLE "+tenant()+".planung DROP CONSTRAINT perf_test_rollback"));}
    }
    @Test void markedActiveFixtureCannotBeChangedAndOtherSourcesAreRejected() {
        long id=source();
        var wrong=event();wrong.setName("Geschäftsveranstaltung");long wrongId=wrong.getId();commitSeed();
        assertThatThrownBy(()->performance.setup(wrongId)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        long fixture=performance.setup(id).id();
        new TransactionTemplate(cleanupTxManager).executeWithoutResult(s->{veranstaltungRepository.unsetAktiveVeranstaltung();veranstaltungRepository.flush();veranstaltungRepository.findById(fixture).orElseThrow().setAktiv(true);});
        assertThatThrownBy(()->performance.save(AdminPerformanceService.Scenario.NAME)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
    }
    @org.junit.jupiter.params.ParameterizedTest
    @org.junit.jupiter.params.provider.ValueSource(strings={"Ardeche 2026","2026 Ardeche","2026 Ardèche"})
    void acceptsActualSourceNameOrderAndAccents(String name) {
        long id=source();veranstaltungRepository.findById(id).orElseThrow().setName(name);commitSeed();
        assertThat(performance.status().sources()).anyMatch(s->s.id().equals(id));
        assertThat(performance.setup(id).name()).startsWith("[PERF-TEST]");
    }
    @Test void writesRemainBlockedWithoutExplicitFeatureFlag() {
        var env=(org.springframework.core.env.ConfigurableEnvironment)environment;
        env.getPropertySources().addFirst(new org.springframework.core.env.MapPropertySource("perf-disabled",java.util.Map.of("kc.performance.admin-writes-enabled","false")));
        try{assertThat(performance.status().writesEnabled()).isFalse();assertThatThrownBy(()->performance.setup(1)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);assertThatThrownBy(()->performance.prepare()).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);}
        finally{env.getPropertySources().remove("perf-disabled");}
    }
    @Test void historyPersistsPartialResultsAndIsIsolatedByTenant() {
        commitSeed();
        var probe=performance.probe();
        var client=new PerformanceHistoryService.ClientSample("READ",1,20,0,20,500,probe,List.of());
        var saved=history.save(new PerformanceHistoryService.SaveRequest(tenant(),"STOPPED",List.of(client)));
        assertThat(history.get(saved.id()).samples()).hasSize(1);
        assertThat(history.list(0)).anyMatch(e->e.id().equals(saved.id())&&e.outcome().equals("STOPPED"));
        assertThatThrownBy(()->history.save(new PerformanceHistoryService.SaveRequest("different_tenant","COMPLETE",List.of(client)))).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        String other="kjfp_admin_perf_other_test";
        tenantSchemaProvisioner.createFromBaseline(other);
        try{TenantContext.setCurrentTenant(other);assertThat(history.list(0)).isEmpty();assertThatThrownBy(()->history.get(saved.id())).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);assertThatThrownBy(()->performance.setup(1)).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);}
        finally{TenantContext.setCurrentTenant(tenant());}
    }
    @Test void expandedFormatStoresTransportAndFullRequestPhasesAndReadsLegacy() throws Exception {
        var id=java.util.UUID.randomUUID().toString();
        var http=new PerformanceHistoryService.HttpMeasurement("TRANSPORT",id,12,1,0.0,401,"h2",false,java.util.Map.of(),null,null,null,null);
        var transport=new PerformanceHistoryService.ClientSample("TRANSPORT",7,12,0,12,100,null,List.of(http));
        var saved=history.save(new PerformanceHistoryService.SaveRequest(tenant(),"COMPLETE",List.of(transport)));
        assertThat(history.get(saved.id()).format()).isEqualTo("KC_ADMIN_PERF_V2");
        assertThat(history.get(saved.id()).samples().getFirst().backend()).isNull();
        var invalid=new PerformanceHistoryService.ClientSample("TRANSPORT",8,12,0,12,100,null,List.of(http));
        assertThatThrownBy(()->history.save(new PerformanceHistoryService.SaveRequest(tenant(),"COMPLETE",List.of(invalid)))).isInstanceOf(org.springframework.web.server.ResponseStatusException.class);
        var probe=performance.probe();
        var legacySample=new PerformanceHistoryService.ClientSample("READ",1,20,0,20,500,probe,null);
        var current=history.save(new PerformanceHistoryService.SaveRequest(tenant(),"COMPLETE",List.of(legacySample)));
        var tree=new com.fasterxml.jackson.databind.ObjectMapper().findAndRegisterModules().valueToTree(current);
        ((com.fasterxml.jackson.databind.node.ObjectNode)tree).put("format","KC_ADMIN_PERF_V1");
        ((com.fasterxml.jackson.databind.node.ObjectNode)tree.path("samples").get(0)).remove("httpMeasurements");
        var repo=em.find(com.kcserver.core.entity.PerformanceComparisonRun.class,current.id());repo.setReportJson(tree.toString());em.flush();em.clear();
        assertThat(history.get(current.id()).samples().getFirst().httpMeasurements()).isNull();
    }
    @Test void actualMvcChainReturnsFilterAndSerializationTimings() throws Exception {
        var result=mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/api/admin/performance/ping")
                .with(org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt()
                    .jwt(j->j.subject("local-perf-test").claim("preferred_username","performance-comparison-test-user").claim("sid","kc-perf-headers-test"))
                    .authorities(new org.springframework.security.core.authority.SimpleGrantedAuthority("ROLE_ADMIN")))
                .header("X-KC-Measure",java.util.UUID.randomUUID().toString()))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.scenario").value("AUTH"))
                .andReturn();
        var header=result.getResponse().getHeader("X-KC-Request-Metrics");assertThat(header).isNotBlank();
        var metrics=new com.fasterxml.jackson.databind.ObjectMapper().readTree(header);
        assertThat(metrics.has("server-total")).isTrue();assertThat(metrics.has("mvc")).isTrue();assertThat(metrics.has("controller")).isTrue();
        assertThat(metrics.has("audit-register")).isTrue();assertThat(metrics.has("jdbc-execute")).isTrue();
        assertThat(header).doesNotContain("performance-comparison-test-user","kc-perf-headers-test","Bearer");
        assertThat(com.kcserver.core.diagnostics.RequestTiming.active()).isFalse();
    }
    @AfterEach void cleanupHistory(){if(!TestTransaction.isActive())new TransactionTemplate(cleanupTxManager).executeWithoutResult(s->jdbcTemplate.execute("TRUNCATE TABLE "+tenant()+".performance_comparison_run"));}
}
