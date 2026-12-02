package com.kcserver.core.membertransfer;

import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.tenancy.TenantContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@Component
public class MemberTransferSecurity {
    public boolean has(String role) {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.isAuthenticated() && auth.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role));
    }
    public void people() {
        if (!has("ADMIN") && !has("KJFP") && !has("FAHRTEN")) deny();
        if (TenantContext.getCurrentTenant() == null || TenantContext.getCurrentTenant().isBlank()) deny();
    }
    public void memberships() { if (!has("ADMIN") && !has("KJFP")) deny(); }
    public boolean eventAllowed(Veranstaltung event, boolean kjfp) {
        return event.isAktiv() && (kjfp ? event.isKjfpAktiv() && (has("ADMIN") || has("KJFP"))
                : (has("ADMIN") || has("KJFP") || (has("FAHRTEN") && event.isFahrtenAktiv())));
    }
    public String owner() {
        people();
        return TenantContext.getCurrentTenant() + ":" + SecurityContextHolder.getContext().getAuthentication().getName();
    }
    private void deny() { throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Keine Berechtigung für diesen Import."); }
}
