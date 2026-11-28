package com.kcserver.vermietung.service;
import com.kcserver.core.tenancy.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.time.*;
import java.util.*;

/** Explicit opt-in plus tenant allowlist; deliberately has no mail dependencies. */
@Component @Slf4j
@ConditionalOnProperty(name="vermietung.jahresperioden.enabled",havingValue="true")
public class JahresperiodenScheduler {
    private final MietverhaeltnisService service;
    private final JdbcTemplate jdbc;
    private final Set<String> freigegeben;
    public JahresperiodenScheduler(MietverhaeltnisService service,JdbcTemplate jdbc,
        @Value("${vermietung.jahresperioden.tenants:}") String tenants) {
        this.service=service;this.jdbc=jdbc;
        freigegeben=new HashSet<>(Arrays.asList(tenants.split(",")));
    }
    @Scheduled(cron="${vermietung.jahresperioden.cron:0 0 6 * * *}",zone="Europe/Berlin")
    public void vorbereiten() {
        String vorher=TenantContext.getCurrentTenant();
        try {
            for(String tenant:jdbc.queryForList("select table_schema from information_schema.tables where table_name='mietverhaeltnis'",String.class)) {
                if(!freigegeben.contains(tenant) || !tenant.matches("^[a-z]{3,5}_[a-z0-9_]+$"))continue;
                TenantContext.setCurrentTenant(tenant);
                try {
                    int jahr=LocalDate.now(ZoneId.of("Europe/Berlin")).plusYears(1).getYear();
                    for(Long id:service.aktiveIds())try {service.erzeuge(id,jahr);}
                    catch(RuntimeException ex){log.warn("Jahresperiode {} für Mietverhältnis {} in {} nicht erzeugt: {}",jahr,id,tenant,ex.getMessage());}
                } finally {TenantContext.clear();}
            }
        } finally {if(vorher==null)TenantContext.clear();else TenantContext.setCurrentTenant(vorher);}
    }
}
