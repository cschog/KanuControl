package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.ical.*;
import com.kcserver.vermietung.ical.AirbnbImportRegistry.*;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;
import java.time.*;
import java.util.*;

/** Eine Transaktion pro Ereignis: Konflikte rollen auch Mieter und Buchungsnummer zurück. */
@Service @RequiredArgsConstructor
public class AirbnbImportWorker {
    public static final LocalDate AB = LocalDate.of(2027,1,1);
    public static final String OK = "Airbnb-Daten übernommen. Gastdaten, Personenzahl und Beträge bitte prüfen.";
    private final AirbnbImportRegistry registry;
    private final MietobjektRepository objekte;
    private final BuchungRepository buchungen;
    private final BuchungService service;
    private final MieterService mieter;

    public static Set<Long> bereiche(Mietobjekt o) {
        if (!"bootshaus".equalsIgnoreCase(o.getBezeichnung().trim())) throw new IllegalArgumentException("Der Airbnb-Import ist ausschließlich für das Bootshaus eingerichtet.");
        var inserate = o.getMietbereiche().stream().filter(Mietbereich::isAirbnbInserat).toList();
        if (inserate.size()!=1 || !"Bootshaus komplett".equalsIgnoreCase(inserate.getFirst().getBezeichnung().strip()))
            throw new IllegalArgumentException("Bitte ausschließlich den Mietbereich Bootshaus komplett als Airbnb-Inserat kennzeichnen.");
        Mietbereich komplett = inserate.getFirst();
        if (!o.isAirbnbAktiv() || !komplett.isAirbnbAktiv() || !komplett.isMietbar()
                || o.getAnreisezeit()==null || o.getAbreisezeit()==null)
            throw new IllegalArgumentException("Bitte Bootshaus komplett für Airbnb aktivieren und die Anreise-/Abreisezeiten hinterlegen.");
        Set<String> belegt = new HashSet<>();
        belegung(komplett,o.getId(),belegt,new HashSet<>());
        if (!belegt.containsAll(Set.of("erdgeschoss mit wiese","obergeschoss")))
            throw new IllegalArgumentException("Bootshaus komplett muss über seine Belegung Erdgeschoss mit Wiese und Obergeschoss sperren. Bitte Mietbereichsregeln prüfen.");
        return Set.of(komplett.getId());
    }
    private static void belegung(Mietbereich b, Long objektId, Set<String> namen, Set<Long> pfad) {
        if (!Objects.equals(b.getMietobjekt().getId(),objektId) || !pfad.add(b.getId()))
            throw new IllegalArgumentException("Ungültige oder zyklische Belegung für Bootshaus komplett.");
        namen.add(b.getBezeichnung().strip().toLowerCase(Locale.ROOT));
        for (Mietbereich teil : b.getBelegteMietbereiche()) belegung(teil,objektId,namen,pfad);
        pfad.remove(b.getId());
    }
    public static String ids(Set<Long> ids) { return String.join(",",ids.stream().sorted().map(String::valueOf).toList()); }
    private Config current(Config c) {
        if (!Objects.equals(c.tenant(),TenantContext.getCurrentTenant())) throw new IllegalStateException("Mandant fehlt.");
        Config now = registry.get(c.tenant(),c.objektId(),true).orElseThrow(AirbnbImportRegistry::conflict);
        if (!now.aktiv() || now.version()!=c.version()) throw AirbnbImportRegistry.conflict();
        return now;
    }
    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void apply(Config c, AirbnbImportFeed.Event event, Instant time) {
        current(c);
        Mietobjekt o = objekte.findById(c.objektId()).orElseThrow();
        Set<Long> ids = bereiche(o);
        if (!ids(ids).equals(c.bereiche())) throw new IllegalArgumentException("Die Mietbereiche wurden geändert. Bitte Import neu einrichten.");
        Entry old = registry.entries(c.tenant(),c.objektId()).stream().filter(e->e.uid().equals(event.uid())).findFirst().orElse(null);
        if (old!=null && old.gesehen().isAfter(time)) return;
        if (event.anreise().isBefore(AB) && old == null) return;
        if (event.storniert() || event.anreise().isBefore(AB)) {
            registry.entry(c,new Entry(event.uid(),event.referenz(),old==null?event.anreise():old.anreise(),old==null?event.abreise():old.abreise(),
                    old==null?null:old.buchungId(),"Airbnb meldet eine Stornierung oder einen Zeitraum vor 2027. Bitte in KC prüfen; keine automatische Stornierung.",time));
            return;
        }
        if (old != null && old.buchungId() != null) {
            Buchung b = buchungen.findLockedById(old.buchungId()).orElseThrow(()->new IllegalArgumentException("Die verknüpfte KC-Buchung wurde gelöscht. Bitte Zuordnung prüfen."));
            if (!Objects.equals(b.getMietobjekt().getId(),c.objektId()) || b.getBuchungsquelle()!=Buchungsquelle.AIRBNB)
                throw new IllegalArgumentException("Die verknüpfte KC-Buchung wurde geändert. Bitte prüfen.");
            if (old.anreise().equals(event.anreise()) && old.abreise().equals(event.abreise())) {
                String notice = b.getAnreise().toLocalDate().equals(event.anreise()) && b.getAbreise().toLocalDate().equals(event.abreise())
                        ? OK : "Der KC-Zeitraum weicht von Airbnb ab. Bitte manuell prüfen; lokale Angaben bleiben erhalten.";
                registry.entry(c,new Entry(old.uid(),event.referenz(),old.anreise(),old.abreise(),old.buchungId(),notice,time)); return;
            }
            // Keine Änderung abgeschlossener/stornierter oder lokal verschobener Buchungen.
            if (!Set.of(Buchungsstatus.RESERVIERT,Buchungsstatus.BESTAETIGT).contains(b.getStatus())
                    || !b.getAnreise().equals(old.anreise().atTime(o.getAnreisezeit()))
                    || !b.getAbreise().equals(old.abreise().atTime(o.getAbreisezeit())))
                throw new IllegalArgumentException("Airbnb-Zeitraum geändert; KC-Buchung wurde bereits bearbeitet. Bitte manuell abgleichen.");
            BuchungDTO dto = service.getById(b.getId());
            dto.setAnreise(event.anreise().atTime(o.getAnreisezeit())); dto.setAbreise(event.abreise().atTime(o.getAbreisezeit()));
            service.update(b.getId(),dto);
            registry.entry(c,new Entry(event.uid(),event.referenz(),event.anreise(),event.abreise(),b.getId(),OK,time)); return;
        }
        // Keine stillen Doppelanlagen zu bereits manuell erfassten Airbnb-Buchungen.
        if (buchungen.findAll().stream().anyMatch(b->b.getBuchungsquelle()==Buchungsquelle.AIRBNB
                && Objects.equals(b.getMietobjekt().getId(),c.objektId())
                && (event.referenz().equals(b.getFruehereBuchungsnummer())
                    || b.getStatus()!=Buchungsstatus.STORNIERT && b.getAnreise().toLocalDate().equals(event.anreise()) && b.getAbreise().toLocalDate().equals(event.abreise()))))
            throw new IllegalArgumentException("Passende Airbnb-Buchung bereits in KC vorhanden. Bitte bestehende Buchung zuordnen.");
        MieterSaveDTO gast = new MieterSaveDTO(); gast.setAirbnb(true); gast.setVorname("Airbnb"); gast.setName("Gast " + event.referenz());
        Long person = mieter.create(gast).getPersonId();
        BuchungDTO dto = new BuchungDTO(); dto.setMietobjektId(c.objektId()); dto.setMietbereichIds(ids.stream().sorted().toList());
        dto.setMieterId(person); dto.setBuchungsquelle(Buchungsquelle.AIRBNB);
        dto.setAnreise(event.anreise().atTime(o.getAnreisezeit())); dto.setAbreise(event.abreise().atTime(o.getAbreisezeit()));
        dto.setFruehereBuchungsnummer(event.referenz());
        dto.setBemerkung("Aus Airbnb-Kalender übernommen. Gastdaten, Personenzahl und Airbnb-Beträge bitte ergänzen. Preise aus dem KC-Katalog sind keine Airbnb-Auszahlung.");
        Long id = service.create(dto).getId();
        Buchung b = buchungen.findById(id).orElseThrow(); b.setStatus(Buchungsstatus.BESTAETIGT);
        registry.entry(c,new Entry(event.uid(),event.referenz(),event.anreise(),event.abreise(),id,OK,time));
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void notice(Config c, AirbnbImportFeed.Event event, Instant time, String notice) {
        current(c);
        Entry old = registry.entries(c.tenant(),c.objektId()).stream().filter(e->e.uid().equals(event.uid())).findFirst().orElse(null);
        if (old!=null && old.gesehen().isAfter(time)) return;
        registry.entry(c,new Entry(event.uid(),event.referenz(),old==null?event.anreise():old.anreise(),old==null?event.abreise():old.abreise(),
                old==null?null:old.buchungId(),notice,time));
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public void finish(Config c, List<AirbnbImportFeed.Event> events, Instant time) {
        Config now = current(c);
        if (now.letzterAbruf()!=null && now.letzterAbruf().isAfter(time)) return;
        Set<String> seen = new HashSet<>(); events.forEach(e->seen.add(e.uid()));
        for (Entry e : registry.entries(c.tenant(),c.objektId())) {
            if (!seen.contains(e.uid()) && !e.gesehen().isAfter(time) && !e.abreise().isBefore(LocalDate.now(AirbnbIcalRenderer.ZONE)))
                registry.entry(c,new Entry(e.uid(),e.referenz(),e.anreise(),e.abreise(),e.buchungId(),
                        "Nicht mehr im Airbnb-Kalender. Bitte Stornierung oder Kalenderänderung prüfen; KC-Buchung bleibt erhalten.",e.gesehen()));
        }
        registry.result(c,time,null);
    }

    @Transactional
    public void link(Config c, String uid, Long id) {
        current(c);
        Entry e = registry.entries(c.tenant(),c.objektId()).stream().filter(v->v.uid().equals(uid)).findFirst().orElseThrow();
        if (e.buchungId()!=null) throw new IllegalArgumentException("Ereignis ist bereits zugeordnet.");
        if (registry.entries(c.tenant(),c.objektId()).stream().anyMatch(v->id.equals(v.buchungId()))) throw new IllegalArgumentException("Buchung ist bereits zugeordnet.");
        Buchung b = buchungen.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden."));
        if (!Objects.equals(b.getMietobjekt().getId(),c.objektId()) || b.getBuchungsquelle()!=Buchungsquelle.AIRBNB
                || !b.getAnreise().toLocalDate().equals(e.anreise()) || !b.getAbreise().toLocalDate().equals(e.abreise()))
            throw new IllegalArgumentException("Bitte eine Airbnb-Buchung des Bootshauses mit passendem Zeitraum wählen.");
        registry.entry(c,new Entry(e.uid(),e.referenz(),e.anreise(),e.abreise(),id,OK,e.gesehen()));
    }
}
