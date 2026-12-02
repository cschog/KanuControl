package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.dto.MieterSaveDTO;
import com.kcserver.vermietung.repository.MieterRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.text.Normalizer;
import java.util.Locale;

@Service @RequiredArgsConstructor
public class MieterSchnellanlageService {
    private final MieterRepository repository;
    private final MieterService mieter;
    private final JdbcTemplate jdbc;
    public record Ergebnis(Long personId, String vorname, String name, boolean angelegt) {}
    static String normalize(String s) {
        return Normalizer.normalize(s == null ? "" : s,Normalizer.Form.NFKC).strip().replaceAll("(?U)\\s+"," ").toLowerCase(Locale.ROOT);
    }
    @Transactional
    public Ergebnis zuordnen(String vorname, String name, boolean airbnb) {
        String tenant = TenantContext.getCurrentTenant();
        if (tenant==null || !tenant.matches("[a-z][a-z0-9_]{0,62}")) throw new IllegalStateException("Mandant fehlt.");
        if (vorname==null || name==null || vorname.isBlank() || name.isBlank() || vorname.length()>100 || name.length()>100)
            throw new IllegalArgumentException("Bitte Vorname und Nachname eingeben.");
        // Mandantenspezifische Transaktionssperre verhindert doppelte parallele Schnellanlagen.
        jdbc.query("SELECT pg_advisory_xact_lock(hashtextextended(?,0))", rs -> {}, "mieter-schnellanlage:"+tenant);
        var matches = repository.findAllByOrderByPersonNameAscPersonVornameAsc().stream()
                .filter(m -> m.getZusammengefuehrtIn()==null)
                .filter(m -> normalize(m.getPerson().getVorname()).equals(normalize(vorname))
                        && normalize(m.getPerson().getName()).equals(normalize(name))).toList();
        if (matches.size()>1) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Mehrere Mieter mit diesem Namen vorhanden. Bitte den passenden vorhandenen Mieter in der Suche auswählen.");
        if (matches.size()==1) {
            var p=matches.getFirst().getPerson();
            return new Ergebnis(p.getId(),p.getVorname(),p.getName(),false);
        }
        var dto=new MieterSaveDTO();dto.setVorname(vorname.strip().replaceAll("(?U)\\s+"," "));
        dto.setName(name.strip().replaceAll("(?U)\\s+"," "));dto.setAirbnb(airbnb);
        var created=mieter.create(dto);
        return new Ergebnis(created.getPersonId(),created.getVorname(),created.getName(),true);
    }
}
