package com.kcserver.kjfp.usecase;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kcserver.core.diagnostics.SaveTrace;
import com.kcserver.core.dto.veranstaltung.VeranstaltungUpdateDTO;
import com.kcserver.core.enumtype.TeilnehmerRolle;
import com.kcserver.core.service.veranstaltung.VeranstaltungService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import java.util.*;
import static org.assertj.core.api.Assertions.*;

/** Opt-in local fixture benchmark. Never configure a remote database for this class. */
@Transactional
@ActiveProfiles(profiles={"test", "junit"}, inheritProfiles=false)
@TestPropertySource(properties={"kc.performance.enabled=true", "logging.level.kc.performance=INFO"})
@EnabledIfSystemProperty(named="kc.perf.local", matches="true")
class VeranstaltungSaveMeasurementTest extends KjfpUseCaseBasis {
    @Autowired VeranstaltungService events;
    @Autowired org.springframework.core.env.Environment environment;
    @Autowired ObjectMapper mapper;
    @Override protected String tenant() { return "kjfp_save_perf_test"; }
    @Test void compareCommittedSaveTransactions() throws Exception {
        assertThat(environment.getProperty("spring.datasource.url")).startsWith("jdbc:postgresql://localhost:5432/");
        var event = event();
        event.getLeiter().setGeburtsdatum(START.minusYears(30)); event.getVerein().setKjfpVerein(true);
        event.setProgrammentwurfTitel("Programm"); event.setProgrammentwurfInhalt("<p>Baseline</p>");
        long id=event.getId();
        var leader=person(event, null); leader.setPerson(event.getLeiter()); leader.setRolle(TeilnehmerRolle.LEITER);
        var dto=new VeranstaltungUpdateDTO();
        dto.setName(event.getName()); dto.setTyp(event.getTyp()); dto.setVereinId(event.getVerein().getId());
        dto.setLeiterId(event.getLeiter().getId()); dto.setKjfpAktiv(true); dto.setFahrtenAktiv(event.isFahrtenAktiv());
        dto.setBeginnDatum(event.getBeginnDatum()); dto.setEndeDatum(event.getEndeDatum());
        dto.setBeginnZeit(event.getBeginnZeit()); dto.setEndeZeit(event.getEndeZeit());
        dto.setUnterkunftsartId(event.getUnterkunftsart().getId()); dto.setVerpflegungsmodellId(event.getVerpflegungsmodell().getId());
        dto.setBeitragsstrukturId(event.getBeitragsstruktur().getId()); dto.setScope(event.getScope());
        dto.setIndividuelleGebuehren(event.isIndividuelleGebuehren()); dto.setStandardGebuehr(event.getStandardGebuehr());
        dto.setProgrammentwurfTitel("Programm"); dto.setProgrammentwurfInhalt("<p>Baseline</p>");
        em.flush(); TestTransaction.flagForCommit(); TestTransaction.end();
        var tx=new TransactionTemplate(cleanupTxManager);
        String baselineName=dto.getName();
        for (String scenario : List.of("unchanged", "name", "draft", "leader-plus-four-staff")) {
            if (scenario.equals("leader-plus-four-staff")) tx.executeWithoutResult(status -> {
                var v=veranstaltungRepository.findById(id).orElseThrow();
                for(int n=0;n<4;n++) person(v,null).setRolle(TeilnehmerRolle.MITARBEITER);
            });
            // Every sample starts from the same committed baseline; reset is outside the measurement.
            for(int run=-2;run<5;run++) {
                dto.setName(baselineName); dto.setProgrammentwurfInhalt("<p>Baseline</p>"); events.update(id,dto);
                if(scenario.equals("name")) dto.setName("Geänderter Name");
                if(scenario.equals("draft")) dto.setProgrammentwurfInhalt("<p>Geänderter Entwurf</p>");
                SaveTrace trace=SaveTrace.begin(UUID.randomUUID().toString()); long start=System.nanoTime();
                try {
                    var result=events.update(id,dto); // Spring proxy owns the transaction and commit.
                    trace.record("service-with-commit",System.nanoTime()-start);
                    assertThat(result.data().getId()).isEqualTo(id);
                    assertThat(result.data().getProgrammentwurfInhalt()).isEqualTo(dto.getProgrammentwurfInhalt());
                    if(run>=0) System.out.println("KC_PERF_LOCAL "+mapper.writeValueAsString(Map.of("scenario",scenario,"run",run,"timings",trace.timings())));
                } finally { SaveTrace.clear(); }
            }
        }
        Boolean leaderPresent=tx.execute(status -> teilnehmerRepository.findByVeranstaltungAndRolle(veranstaltungRepository.findById(id).orElseThrow(),TeilnehmerRolle.LEITER).isPresent());
        assertThat(leaderPresent).isTrue();
    }
}
