package com.kcserver.core.diagnostics.admin;

import com.kcserver.core.diagnostics.SaveTrace;
import com.kcserver.core.dto.veranstaltung.VeranstaltungUpdateDTO;
import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.entity.Teilnehmer;
import com.kcserver.core.enumtype.TeilnehmerRolle;
import com.kcserver.core.repository.VeranstaltungRepository;
import com.kcserver.core.repository.TeilnehmerRepository;
import com.kcserver.core.service.veranstaltung.VeranstaltungService;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.core.tenancy.TenantSchemaName;
import com.kcserver.kjfp.service.finanz.FinanzGruppeService;
import com.kcserver.kjfp.service.planung.PlanungKopierService;
import com.kcserver.kjfp.service.veranstaltung.KjfpVeranstaltungRegeln;
import org.springframework.beans.BeanUtils;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.text.Normalizer;
import java.time.Instant;
import java.util.*;

@Service
public class AdminPerformanceService {
    private final jakarta.persistence.EntityManager entityManager;
    static final String MARKER = "KC_PERFORMANCE_FIXTURE_V1:ARDECHE_2026\n";
    static final String NAME = "[PERF-TEST] Ardeche 2026";
    private final VeranstaltungRepository events;
    private final TeilnehmerRepository participants;
    private final VeranstaltungService eventService;
    private final FinanzGruppeService finance;
    private final PlanungKopierService planning;
    private final KjfpVeranstaltungRegeln rules;
    private final JdbcTemplate jdbc;
    private final Environment environment;
    private final PlatformTransactionManager transactions;

    public AdminPerformanceService(VeranstaltungRepository events, TeilnehmerRepository participants,
            VeranstaltungService eventService, FinanzGruppeService finance, PlanungKopierService planning,
            KjfpVeranstaltungRegeln rules, JdbcTemplate jdbc, Environment environment, PlatformTransactionManager transactions, jakarta.persistence.EntityManager entityManager) {
        this.events=events; this.participants=participants; this.eventService=eventService; this.finance=finance;
        this.entityManager=entityManager;this.planning=planning; this.rules=rules; this.jdbc=jdbc; this.environment=environment; this.transactions=transactions;
    }
    public record Fixture(Long id, String name, long staff) {}
    public record Source(Long id, String name) {}
    public record Status(String environment, String version, String javaVersion, String tenant,
            boolean writesEnabled, Fixture fixture, List<Source> sources) {}
    public record Sample(String id, String timestamp, String scenario, double backendMs, double transactionMs,
            Double databaseMs, boolean sqlAvailable, Map<String,double[]> timings, Long fixtureId, long staff) {}
    public enum Scenario { UNCHANGED, NAME, DRAFT }

    public Status status() {
        return readTransaction().execute(status -> {
            String tenant=tenant();
            boolean permitted=allowedTenant();
            var fixture=permitted ? fixture().map(this::fixtureInfo).orElse(null) : null;
            List<Source> sources=permitted ? events.findAll().stream().filter(this::isSource)
                    .map(v -> new Source(v.getId(),v.getName())).toList() : List.of();
            String label=Arrays.stream(environment.getActiveProfiles()).filter(p -> Set.of("dev","test","prod").contains(p)).findFirst().orElse("local");
            return new Status(label,environment.getProperty("app.version","unknown"),System.getProperty("java.version"),
                    tenant,writeEnabled() && permitted,fixture,sources);
        });
    }
    public Sample ping() {
        long start=System.nanoTime();String id=UUID.randomUUID().toString();
        return new Sample(id,Instant.now().toString(),"AUTH",ms(start),0,null,false,Map.of(),null,0);
    }
    public Sample probe() {
        String id=UUID.randomUUID().toString(); long start=System.nanoTime(); double[] db={0};
        long txStart=System.nanoTime();
        readTransaction().executeWithoutResult(status -> {
            long queryStart=System.nanoTime();
            Integer result=jdbc.queryForObject("SELECT 1",Integer.class);
            db[0]=ms(queryStart);
            if(!Objects.equals(result,1)) throw new IllegalStateException("Probe failed");
        });
        return new Sample(id,Instant.now().toString(),"READ",ms(start),ms(txStart),db[0],false,Map.of(),null,0);
    }
    /** Creates only new records; never unsets/changes the active event. Atomic with planning/staff. */
    public Fixture setup(long sourceId) {
        requireWrites();
        return new TransactionTemplate(transactions).execute(status -> {
            lock();
            var existing=fixture();
            if(existing.isPresent()) return fixtureInfo(existing.get());
            Veranstaltung source=events.findByIdWithRelations(sourceId).orElseThrow(() -> failure("Quelle nicht gefunden"));
            if(!isSource(source)) throw failure("Als Quelle ist ausschließlich Ardeche 2026 im EKC-Mandanten freigegeben.");
            if(!source.isKjfpAktiv() || source.getLeiter()==null || source.getVerein()==null || !source.getVerein().isKjfpVerein() || !source.getLeiter().isAktiv() || source.getBeginnZeit()==null || source.getEndeZeit()==null)
                throw failure("Die Quelle benötigt eine gültige KJFP-Konfiguration.");
            rules.validateLeiterAge(source.getLeiter());
            Veranstaltung copy=new Veranstaltung();
            // DTO is a scalar allowlist: no ID, audit fields or payment collections can be copied.
            BeanUtils.copyProperties(payload(source),copy);
            copy.setName(NAME); copy.setBeschreibung(MARKER+"Quelle-ID: "+sourceId);
            copy.setAktiv(false); copy.setKjfpAktiv(true);
            copy.setVerein(source.getVerein()); copy.setLeiter(source.getLeiter());
            copy.setUnterkunftsart(source.getUnterkunftsart()); copy.setVerpflegungsmodell(source.getVerpflegungsmodell());
            copy.setBeitragsstruktur(source.getBeitragsstruktur());
            rules.savedKjfpWarnings(copy);
            events.save(copy);
            addStaff(copy,source.getLeiter(),TeilnehmerRolle.LEITER);
            participants.findAllKjfpWithPerson(sourceId).stream()
                    .filter(t -> t.getRolle()==TeilnehmerRolle.MITARBEITER && !t.getPerson().getId().equals(source.getLeiter().getId()))
                    .forEach(t -> addStaff(copy,t.getPerson(),TeilnehmerRolle.MITARBEITER));
            finance.getOrCreateVereinsFinanzGruppe(copy);
            planning.kopieren(sourceId,copy);
            events.flush();
            return fixtureInfo(copy);
        });
    }
    /** One actual update + commit per call; no automatic loops or changes outside the marked fixture. */
    public Sample prepare() {return save(null,true);}
    public Sample save(Scenario scenario) {return save(scenario,false);}
    private Sample save(Scenario scenario, boolean prepare) {
        requireWrites();
        if(SaveTrace.current()!=null) throw failure("Eine Diagnose ist bereits aktiv.");
        String id=UUID.randomUUID().toString(); SaveTrace trace=SaveTrace.begin(id);
        long start=System.nanoTime(); long[] fixtureId={0}; long[] staff={0};
        try {
            new TransactionTemplate(transactions).executeWithoutResult(status -> {
                lock();
                Veranstaltung fixture=fixture().orElseThrow(() -> failure("Zuerst die Testkopie einrichten."));
                entityManager.refresh(fixture,jakarta.persistence.LockModeType.PESSIMISTIC_WRITE);
                validateFixture(fixture);
                fixtureId[0]=fixture.getId(); staff[0]=participants.countByVeranstaltungIdAndRolle(fixture.getId(),TeilnehmerRolle.MITARBEITER);
                var dto=payload(fixture);
                if(prepare) {
                    dto.setName(NAME+" A");dto.setProgrammentwurfTitel("Performance-Test");dto.setProgrammentwurfInhalt("<p>PERF A</p>");
                }
                if(scenario==Scenario.NAME) dto.setName(fixture.getName().endsWith(" A") ? NAME+" B" : NAME+" A");
                if(scenario==Scenario.DRAFT) {
                    dto.setProgrammentwurfTitel("Performance-Test");
                    dto.setProgrammentwurfInhalt("<p>"+(Objects.equals(fixture.getProgrammentwurfInhalt(),"<p>PERF A</p>") ? "PERF B" : "PERF A")+"</p>");
                }
                SaveTrace.measure("event-update-service",() -> eventService.update(fixture.getId(),dto));
                // Force the same transaction to commit before the response is constructed.
            });
            trace.record("admin-save-with-commit",System.nanoTime()-start);
            double elapsed=ms(start);
            boolean sql=trace.timings().containsKey("jdbc-execute");
            return new Sample(id,Instant.now().toString(),prepare ? "PREPARE" : scenario.name(),elapsed,elapsed,
                    sql ? trace.timings().get("jdbc-execute")[1] : null,sql,new LinkedHashMap<>(trace.timings()),fixtureId[0],staff[0]);
        } finally {SaveTrace.clear();}
    }
    private void addStaff(Veranstaltung target, com.kcserver.core.entity.Person person, TeilnehmerRolle role) {
        Teilnehmer t=new Teilnehmer();t.setVeranstaltung(target);t.setPerson(person);t.setRolle(role);t.setKjfpZugeordnet(true);participants.save(t);
    }
    private VeranstaltungUpdateDTO payload(Veranstaltung v) {
        var dto=new VeranstaltungUpdateDTO();BeanUtils.copyProperties(v,dto);
        dto.setVereinId(v.getVerein().getId());dto.setLeiterId(v.getLeiter()==null ? null : v.getLeiter().getId());
        dto.setUnterkunftsartId(v.getUnterkunftsart()==null ? null : v.getUnterkunftsart().getId());
        dto.setVerpflegungsmodellId(v.getVerpflegungsmodell()==null ? null : v.getVerpflegungsmodell().getId());
        dto.setBeitragsstrukturId(v.getBeitragsstruktur()==null ? null : v.getBeitragsstruktur().getId());
        return dto;
    }
    private Optional<Veranstaltung> fixture() {
        List<Veranstaltung> found=events.findByBeschreibungStartingWith(MARKER);
        if(found.size()>1) throw failure("Mehrere Testkopien gefunden. Bitte die Zuordnung prüfen.");
        return found.stream().findFirst();
    }
    private Fixture fixtureInfo(Veranstaltung v) {validateFixture(v);return new Fixture(v.getId(),v.getName(),participants.countByVeranstaltungIdAndRolle(v.getId(),TeilnehmerRolle.MITARBEITER));}
    private void validateFixture(Veranstaltung v) {
        if(v.isAktiv() || !v.isKjfpAktiv() || !v.getName().startsWith(NAME) || v.getBeschreibung()==null || !v.getBeschreibung().startsWith(MARKER))
            throw failure("Die Testkopie muss markiert, KJFP-aktiv und als Veranstaltung inaktiv sein.");
    }
    private boolean isSource(Veranstaltung v) {
        String name=Normalizer.normalize(v.getName(),Normalizer.Form.NFD).replaceAll("\\p{M}","").trim();
        return name.equalsIgnoreCase("Ardeche 2026") || name.equalsIgnoreCase("2026 Ardeche");
    }
    private String tenant() {return TenantSchemaName.requireValid(TenantContext.getCurrentTenant());}
    private boolean allowedTenant() {return tenant().equals(environment.getProperty("kc.performance.fixture-tenant","ekc_eschweilerkanuclub"));}
    private boolean writeEnabled() {return environment.getProperty("kc.performance.admin-writes-enabled",Boolean.class,false);}
    private void requireWrites() {if(!allowedTenant() || !writeEnabled()) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"Speichertests sind hier nicht freigegeben.");}
    private void lock() {
        Boolean locked=jdbc.queryForObject("SELECT pg_try_advisory_xact_lock(?, ?)",Boolean.class,1262702672,tenant().hashCode());
        if(!Boolean.TRUE.equals(locked)) throw new ResponseStatusException(HttpStatus.CONFLICT,"Ein Test oder die Einrichtung läuft bereits.");
    }
    private TransactionTemplate readTransaction() {var tx=new TransactionTemplate(transactions);tx.setReadOnly(true);return tx;}
    private static double ms(long start) {return (System.nanoTime()-start)/1_000_000.0;}
    private static ResponseStatusException failure(String message) {return new ResponseStatusException(HttpStatus.CONFLICT,message);}
}
