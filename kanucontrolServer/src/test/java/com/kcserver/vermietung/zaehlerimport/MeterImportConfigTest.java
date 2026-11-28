package com.kcserver.vermietung.zaehlerimport;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.context.properties.source.MapConfigurationPropertySource;
import static org.junit.jupiter.api.Assertions.*;

class MeterImportConfigTest {
    @Test void additionalMeterMapBindsAndPreservesLegacyScope() {
        var c = new Binder(new MapConfigurationPropertySource(Map.of(
            "kc.meter-import.enabled", "true", "kc.meter-import.key-hash", "a".repeat(64),
            "kc.meter-import.tenant", "ekc_eschweilerkanuclub",
            "kc.meter-import.meter-id", "1", "kc.meter-import.meter-number", "electricity",
            "kc.meter-import.meters.2", "gas", "kc.meter-import.meters.3", "water"
        ))).bind("kc.meter-import", MeterImportConfig.class).get();
        assertTrue(c.configured());
        assertEquals("electricity",c.authorizedMeterNumber(1L));
        assertEquals("gas",c.authorizedMeterNumber(2L));
        assertEquals("water",c.authorizedMeterNumber(3L));
        assertNull(c.authorizedMeterNumber(4L));
        c.setMeters(Map.of(1L,"wrong")); assertFalse(c.configured());
        c.setMeters(Map.of(2L,"")); assertFalse(c.configured());
        c.setMeters(Map.of(2L,"gas")); c.setMeterId(null); c.setMeterNumber("");
        assertTrue(c.configured());
        c.setMeters(Map.of()); assertFalse(c.configured());
    }
}
