package com.kcserver.vermietung.zaehlerimport;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import lombok.Getter;
import lombok.Setter;

/** Disabled until an operator supplies a scoped binding and SHA-256 key hash. */
@Component
@ConfigurationProperties(prefix = "kc.meter-import")
@Getter @Setter
public class MeterImportConfig {
    private boolean enabled;
    private String keyHash = "";
    private String tenant = "";
    private Long meterId;
    private String meterNumber = "";
    private String zone = "Europe/Berlin";

    /** Additional meters for the same key and tenant; legacy binding remains valid. */
    private java.util.Map<Long, String> meters = new java.util.LinkedHashMap<>();

    public String authorizedMeterNumber(Long id) {
        if (id == null) return null;
        if (id.equals(meterId) && meterNumber != null && !meterNumber.isBlank()) return meterNumber;
        return meters == null ? null : meters.get(id);
    }

    public boolean configured() {
        return enabled && keyHash.matches("[a-f0-9]{64}")
            && tenant.matches("[a-z][a-z0-9_]{0,62}")
            && (meterId == null ? meterNumber != null && meterNumber.isBlank()
                : meterId > 0 && meterNumber != null && !meterNumber.isBlank())
            && meters != null && meters.entrySet().stream().allMatch(e ->
                e.getKey() != null && e.getKey() > 0 && e.getValue() != null && !e.getValue().isBlank()
                && (!e.getKey().equals(meterId) || e.getValue().equals(meterNumber)))
            && (meterId != null || !meters.isEmpty());
    }
}
