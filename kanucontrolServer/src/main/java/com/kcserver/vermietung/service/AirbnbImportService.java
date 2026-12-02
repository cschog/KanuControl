package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.ical.*;
import com.kcserver.vermietung.ical.AirbnbImportRegistry.*;
import com.kcserver.vermietung.repository.MietobjektRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor
public class AirbnbImportService {
    private final AirbnbImportRegistry registry;
    private final AirbnbImportFeed feed;
    private final AirbnbImportWorker worker;
    private final MietobjektRepository objekte;
    public record Input(boolean aktiv, String feedUrl, long version) {}
    public record View(boolean aktiv, boolean linkVorhanden, long version, LocalDate importAb, Instant letzterAbruf,
                       String fehler, List<Entry> ereignisse) {}
    private String tenant() {
        String t = TenantContext.getCurrentTenant();
        if (t==null || !t.matches("[a-z][a-z0-9_]{0,62}")) throw new IllegalStateException("Mandant fehlt.");
        return t;
    }
    @Transactional(readOnly=true)
    public View get(long id) {
        objekte.findById(id).orElseThrow(()->new IllegalArgumentException("Mietobjekt nicht gefunden."));
        var c = registry.get(tenant(),id,false);
        return c.map(v->new View(v.aktiv(),true,v.version(),AirbnbImportWorker.AB,v.letzterAbruf(),v.fehler(),registry.entries(tenant(),id)))
                .orElseGet(()->new View(false,false,0,AirbnbImportWorker.AB,null,null,List.of()));
    }
    @Transactional
    public View save(long id, Input input) {
        var old = registry.get(tenant(),id,true);
        var o = objekte.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Mietobjekt nicht gefunden."));
        if (old.map(Config::version).orElse(0L) != input.version()) throw AirbnbImportRegistry.conflict();
        String url = input.feedUrl()==null || input.feedUrl().isBlank() ? old.map(Config::url).orElse(null) : input.feedUrl().strip();
        if (url==null || url.length()>2048) throw new IllegalArgumentException("Bitte den Airbnb-Kalenderlink hinterlegen.");
        var uri = AirbnbImportFeed.validateUrl(url);
        if (old.isPresent() && !AirbnbImportFeed.validateUrl(old.get().url()).getPath().equals(uri.getPath()))
            throw new IllegalArgumentException("Bitte den Kalender desselben Bootshaus-Inserats verwenden. Ein anderes Inserat benötigt eine geprüfte Umstellung.");
        String ids = input.aktiv() ? AirbnbImportWorker.ids(AirbnbImportWorker.bereiche(o)) : old.map(Config::bereiche).orElse("");
        registry.save(tenant(),id,input.aktiv(),url,ids,input.version());
        return get(id);
    }
    // Kein äußerer Transaktionsrahmen: Netzwerkfehler verändern keine Buchung;
    // ein einzelner Bestandskonflikt verhindert nicht die anderen Buchungen.
    public View sync(long id) {
        Config c = registry.get(tenant(),id,false).orElseThrow(()->new IllegalArgumentException("Bitte zuerst den Airbnb-Import einrichten."));
        if (!c.aktiv()) throw new IllegalArgumentException("Bitte den Import zuerst aktivieren und speichern.");
        Instant time = Instant.now();
        List<AirbnbImportFeed.Event> events;
        try { events = feed.fetch(c.url()); }
        catch (RuntimeException e) {
            registry.result(c,time,"Airbnb-Kalender konnte nicht gelesen werden. Link und Erreichbarkeit prüfen. Bestehende Buchungen bleiben erhalten.");
            return get(id);
        }
        for (var event : events) {
            if (event.anreise().isBefore(AirbnbImportWorker.AB)
                    && registry.entries(c.tenant(),id).stream().noneMatch(v->v.uid().equals(event.uid()))) continue;
            try { worker.apply(c,event,time); }
            catch (RuntimeException e) {
                // Keine technischen Fehlermeldungen mit URL, SQL oder Personendaten veröffentlichen.
                String message = e instanceof IllegalArgumentException ? e.getMessage()
                        : "Übernahme fehlgeschlagen. Bitte Belegung und Stammdaten prüfen.";
                worker.notice(c,event,time,message == null ? "Übernahme fehlgeschlagen." : message.substring(0,Math.min(500,message.length())));
            }
        }
        worker.finish(c,events,time);
        return get(id);
    }
    public View link(long id, String uid, Long buchungId) {
        Config c = registry.get(tenant(),id,false).orElseThrow(AirbnbImportRegistry::conflict);
        worker.link(c,uid,buchungId); return get(id);
    }
}
