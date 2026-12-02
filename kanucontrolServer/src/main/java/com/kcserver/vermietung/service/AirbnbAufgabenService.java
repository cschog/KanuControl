package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.ical.*;
import com.kcserver.vermietung.ical.AirbnbImportRegistry.*;
import com.kcserver.vermietung.entity.Buchung;
import com.kcserver.vermietung.repository.BuchungRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class AirbnbAufgabenService {
    private final AirbnbImportRegistry registry;
    private final BuchungRepository buchungen;
    public record Aufgabe(long objektId, String uid, Long buchungId, String buchungsnummer, String gast,
                          LocalDate anreise, LocalDate abreise, List<String> gruende, String pruefsumme) {}
    private String tenant() {
        String t = TenantContext.getCurrentTenant();
        if (t==null || !t.matches("[a-z][a-z0-9_]{0,62}")) throw new IllegalStateException("Mandant fehlt.");
        return t;
    }
    public static List<String> fehlendeAngaben(Buchung b) {
        List<String> reasons = new ArrayList<>();
        if (b.getMieter()==null || b.getMieter().getVorname()==null || b.getMieter().getVorname().isBlank()
                || b.getMieter().getName()==null || b.getMieter().getName().isBlank()
                || "Airbnb".equals(b.getMieter().getVorname()) && b.getMieter().getName().startsWith("Gast "))
            reasons.add("Gastname ergänzen oder vorhandenen Mieter zuordnen.");
        if (Optional.ofNullable(b.getAnzahlErwachsene()).orElse(0) + Optional.ofNullable(b.getAnzahlJugendliche()).orElse(0) <= 0)
            reasons.add("Personenzahl ergänzen.");
        return reasons;
    }
    private Aufgabe task(Config c, Entry e, Buchung b) {
        List<String> reasons = new ArrayList<>();
        if (b==null) reasons.add("Buchung konnte nicht übernommen werden: " + e.hinweis());
        else {
            if (!Objects.equals(b.getMietobjekt().getId(),c.objektId())) throw new IllegalStateException("Ungültige Objektzuordnung.");
            reasons.addAll(fehlendeAngaben(b));
            if (!e.geprueft()) {
                if (!AirbnbImportWorker.OK.equals(e.hinweis())) reasons.add(e.hinweis());
                reasons.add("Airbnb-Beträge und übernommene Daten prüfen und als geprüft markieren.");
            }
        }
        if (reasons.isEmpty()) return null;
        String guest = b==null || b.getMieter()==null ? "Airbnb " + e.referenz() : b.getMieter().getVorname()+" "+b.getMieter().getName();
        String fingerprint = AirbnbExportRegistry.digest(c.tenant()+":"+c.objektId()+":"+e.uid()+":"+e.anreise()+":"+e.abreise()+":"+e.hinweis()
                +":"+e.geprueft()+":"+(b==null?"":b.getId()+":"+b.getLastModifiedAt()+":"+guest+":"+b.getAnzahlErwachsene()+":"+b.getAnzahlJugendliche()));
        return new Aufgabe(c.objektId(),e.uid(),b==null?null:b.getId(),b==null?null:b.getBuchungsnummer(),guest,e.anreise(),e.abreise(),List.copyOf(reasons),fingerprint);
    }
    @Transactional(readOnly=true)
    public List<Aufgabe> list() {
        List<Aufgabe> tasks = new ArrayList<>();
        for (Config c : registry.forTenant(tenant())) for (Entry e : registry.entries(c.tenant(),c.objektId())) {
            Buchung b = e.buchungId()==null ? null : buchungen.findById(e.buchungId()).orElse(null);
            Aufgabe task = task(c,e,b); if (task!=null) tasks.add(task);
        }
        tasks.sort(Comparator.comparing(Aufgabe::anreise).thenComparing(Aufgabe::uid));
        return tasks;
    }
    @Transactional
    public void review(long objektId,String uid,String fingerprint) {
        Config c = registry.get(tenant(),objektId,true).orElseThrow(AirbnbImportRegistry::conflict);
        Entry e = registry.entries(c.tenant(),objektId).stream().filter(v->v.uid().equals(uid)).findFirst().orElseThrow();
        if (e.buchungId()==null) throw new IllegalArgumentException("Bitte die Buchung zuerst übernehmen oder zuordnen.");
        Buchung b = buchungen.findLockedById(e.buchungId()).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden."));
        Aufgabe task = task(c,e,b);
        if (task==null || !task.pruefsumme().equals(fingerprint)) throw AirbnbImportRegistry.conflict();
        if (!fehlendeAngaben(b).isEmpty()) throw new IllegalArgumentException(String.join(" ",fehlendeAngaben(b)));
        registry.reviewed(tenant(),objektId,uid);
    }
}
