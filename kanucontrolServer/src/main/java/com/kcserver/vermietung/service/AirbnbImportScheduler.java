package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.ical.AirbnbImportRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component @RequiredArgsConstructor @Slf4j
public class AirbnbImportScheduler {
    private final AirbnbImportRegistry registry;
    private final AirbnbImportService service;
    @Scheduled(fixedDelayString="${vermietung.airbnb.import-intervall-ms:900000}",initialDelayString="${vermietung.airbnb.import-start-ms:60000}")
    public void sync() {
        String previous = TenantContext.getCurrentTenant();
        try {
            for (var c : registry.active()) {
                try {
                    TenantContext.setCurrentTenant(c.tenant()); service.sync(c.objektId());
                } catch (RuntimeException e) {
                    // Feed-Links dürfen nicht über Exception-Texte in Protokolle geraten.
                    log.warn("Airbnb-Import fehlgeschlagen für Mandant {} und Objekt {}",c.tenant(),c.objektId());
                } finally { TenantContext.clear(); }
            }
        } finally { if (previous==null) TenantContext.clear(); else TenantContext.setCurrentTenant(previous); }
    }
}
