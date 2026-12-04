package com.kcserver.vermietung.service;

import com.kcserver.core.entity.Verein;
import com.kcserver.core.repository.VereinRepository;
import com.kcserver.core.dto.person.PersonRefDTO;
import com.kcserver.kjfp.repository.PersonRepository;
import com.kcserver.kjfp.enumtype.CountryCode;
import com.kcserver.vermietung.dto.VeranstalterDTO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.List;
import java.util.Locale;

@Service @RequiredArgsConstructor @Transactional
public class VeranstalterService {
    private final VereinRepository vereine;
    private final PersonRepository personen;
    private final com.kcserver.core.repository.MitgliedRepository mitglieder;
    private final com.kcserver.core.repository.VeranstaltungRepository veranstaltungen;
    private final com.kcserver.vermietung.repository.BuchungRepository buchungen;

    @Transactional(readOnly=true)
    public List<VeranstalterDTO> suchen(String search) {
        VorlagenService.tenant();
        String term=search==null?"":search.strip().toLowerCase(Locale.ROOT);
        var anzahl = buchungen.countNachVeranstalter().stream().collect(java.util.stream.Collectors.toMap(
            com.kcserver.vermietung.repository.BuchungRepository.VeranstalterBuchungszahl::getVeranstalterId,
            com.kcserver.vermietung.repository.BuchungRepository.VeranstalterBuchungszahl::getAnzahl));
        return vereine.findAll((root,query,cb)->cb.or(
            cb.like(cb.lower(root.get("name")),"%"+term+"%"),
            cb.like(cb.lower(root.get("abk")),"%"+term+"%")))
            .stream().filter(v->v.getVermietungZusammengefuehrtIn()==null).map(v -> {var d=dto(v);d.setBuchungen(anzahl.getOrDefault(v.getId(),0L));return d;}).sorted(java.util.Comparator.comparing(VeranstalterDTO::getName)).toList();
    }
    @Transactional(readOnly=true)
    public VeranstalterDTO lesen(Long id) { VorlagenService.tenant(); return dtoMitBuchungen(organisation(id)); }
    public VeranstalterDTO speichern(Long id, VeranstalterDTO d) {
        VorlagenService.tenant();
        Verein v=id==null?new Verein():organisation(id);
        if(v.getVermietungZusammengefuehrtIn()!=null)throw new ResponseStatusException(HttpStatus.CONFLICT,"Dieser Veranstalter wurde bereits zusammengeführt.");
        if(id==null)v.setKjfpVerein(false);
        String name=d.getName().strip(), abk=d.getAbk().strip();
        vereine.findByAbkAndName(abk,name).ifPresent(other->{
            if(!other.getId().equals(id))throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Diese Organisation existiert bereits. Bitte den vorhandenen Datensatz auswählen.");
        });
        CountryCode country;
        try { country=CountryCode.valueOf(d.getCountryCode()); }
        catch(IllegalArgumentException ex) { throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY,"Ungültiges Land."); }
        v.setName(name);v.setAbk(abk);v.setStrasse(d.getStrasse());v.setPlz(d.getPlz());v.setOrt(d.getOrt());v.setCountryCode(country);
        v.setEmail(kontakt(d.getEmail()));v.setTelefon(kontakt(d.getTelefon()));
        v.setBankName(d.getBankName());v.setIban(d.getIban());v.setBic(d.getBic());
        v.setKontoinhaber(d.getKontoinhaberId()==null?null:personen.findById(d.getKontoinhaberId()).orElseThrow(()->
            new ResponseStatusException(HttpStatus.NOT_FOUND,"Kontoinhaber nicht gefunden.")));
        // Protection concept, KiK, house club and KJFP usage survive unchanged.
        return dtoMitBuchungen(vereine.save(v));
    }
    public void loeschen(Long id) {
        VorlagenService.tenant();
        Verein verein = vereine.findLockedById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Veranstalter nicht gefunden."));
        if(verein.getVermietungZusammengefuehrtIn()!=null || vereine.findAll().stream().anyMatch(v->id.equals(v.getVermietungZusammengefuehrtIn())))
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Ein zusammengeführter Datensatz bleibt als technische Zuordnung erhalten.");
        // Alle Buchungen berücksichtigen, einschließlich stornierter und abgeschlossener.
        if (buchungen.countByVeranstalterId(id) > 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Der Veranstalter kann nicht gelöscht werden, solange ihm Buchungen zugeordnet sind.");
        }
        // Veranstalter und KJFP-Verein verwenden dieselbe Identität. Keine abhängigen Daten kaskadierend löschen.
        if (mitglieder.existsByVereinId(id) || veranstaltungen.existsByVereinId(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Der Veranstalter wird noch als Verein mit Mitgliedern oder KJFP-Veranstaltungen verwendet und kann nicht gelöscht werden.");
        }
        try {
            vereine.delete(verein);
            vereine.flush();
        } catch (org.springframework.dao.DataIntegrityViolationException ex) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Der Veranstalter wird noch von anderen Daten verwendet und kann nicht gelöscht werden.", ex);
        }
    }

    private Verein organisation(Long id) {
        return vereine.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Veranstalter nicht gefunden."));
    }
    private VeranstalterDTO dtoMitBuchungen(Verein v) {
        var d=dto(v);d.setBuchungen(v.getId()==null?0:buchungen.countByVeranstalterId(v.getId()));return d;
    }
    private static String kontakt(String value) { return value == null || value.isBlank() ? null : value.strip(); }
    private VeranstalterDTO dto(Verein v) {
        var d=new VeranstalterDTO();d.setId(v.getId());d.setName(v.getName());d.setAbk(v.getAbk());
        d.setStrasse(v.getStrasse());d.setPlz(v.getPlz());d.setOrt(v.getOrt());d.setCountryCode(v.getCountryCode().name());
        d.setEmail(v.getEmail());d.setTelefon(v.getTelefon());
        d.setBankName(v.getBankName());d.setIban(v.getIban());d.setBic(v.getBic());
        if(v.getKontoinhaber()!=null){var p=v.getKontoinhaber();var ref=new PersonRefDTO();ref.setId(p.getId());ref.setName(p.getName());ref.setVorname(p.getVorname());d.setKontoinhaber(ref);d.setKontoinhaberId(p.getId());}
        return d;
    }
}
