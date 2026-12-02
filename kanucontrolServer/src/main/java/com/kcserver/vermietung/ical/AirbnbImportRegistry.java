package com.kcserver.vermietung.ical;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import java.time.*;
import java.util.*;

/** Global gespeicherte Zuordnung, alle Zugriffe explizit nach Mandant und Objekt begrenzt. */
@Repository
public class AirbnbImportRegistry {
    private final JdbcTemplate jdbc;
    public AirbnbImportRegistry(JdbcTemplate jdbc) { this.jdbc = jdbc; }
    public record Config(String tenant, long objektId, boolean aktiv, String url, String bereiche, long version, Instant letzterAbruf, String fehler) {}
    public record Entry(String uid, String referenz, LocalDate anreise, LocalDate abreise, Long buchungId, String hinweis, Instant gesehen, boolean geprueft) {
        public Entry(String uid, String referenz, LocalDate anreise, LocalDate abreise, Long buchungId, String hinweis, Instant gesehen) {
            this(uid,referenz,anreise,abreise,buchungId,hinweis,gesehen,false);
        }
    }
    private Config config(java.sql.ResultSet r) throws java.sql.SQLException {
        return new Config(r.getString("tenant"),r.getLong("mietobjekt_id"),r.getBoolean("aktiv"),r.getString("feed_url"),
                r.getString("mietbereich_ids"),r.getLong("version"),instant(r.getTimestamp("letzter_abruf")),r.getString("fehler"));
    }
    private static Instant instant(java.sql.Timestamp t) { return t == null ? null : t.toInstant(); }
    public Optional<Config> get(String tenant, long id, boolean lock) {
        return jdbc.query("SELECT * FROM public.airbnb_kalender_import WHERE tenant=? AND mietobjekt_id=?" + (lock ? " FOR UPDATE" : ""),
                (r,n)->config(r),tenant,id).stream().findFirst();
    }
    public List<Config> active() {
        return jdbc.query("SELECT * FROM public.airbnb_kalender_import WHERE aktiv=true ORDER BY tenant,mietobjekt_id", (r,n)->config(r));
    }
    public List<Config> forTenant(String tenant) {
        return jdbc.query("SELECT * FROM public.airbnb_kalender_import WHERE tenant=? ORDER BY mietobjekt_id", (r,n)->config(r),tenant);
    }
    public void save(String tenant, long id, boolean aktiv, String url, String bereiche, long version) {
        if (version == 0) {
            int inserted = jdbc.update("INSERT INTO public.airbnb_kalender_import (tenant,mietobjekt_id,aktiv,feed_url,mietbereich_ids,version) VALUES (?,?,?,?,?,1) ON CONFLICT DO NOTHING",
                    tenant,id,aktiv,url,bereiche);
            if (inserted != 1) throw conflict();
        } else if (jdbc.update("UPDATE public.airbnb_kalender_import SET aktiv=?,feed_url=?,mietbereich_ids=?,version=version+1 WHERE tenant=? AND mietobjekt_id=? AND version=?",
                aktiv,url,bereiche,tenant,id,version) != 1) throw conflict();
    }
    public List<Entry> entries(String tenant, long id) {
        return jdbc.query("SELECT * FROM public.airbnb_import_ereignis WHERE tenant=? AND mietobjekt_id=? ORDER BY anreise,uid", (r,n)-> {
            long b = r.getLong("buchung_id"); Long bid = r.wasNull() ? null : b;
            return new Entry(r.getString("uid"),r.getString("referenz"),r.getDate("anreise").toLocalDate(),
                    r.getDate("abreise").toLocalDate(),bid,r.getString("hinweis"),instant(r.getTimestamp("gesehen")),r.getBoolean("geprueft"));
        },tenant,id);
    }
    public void entry(Config c, Entry e) {
        // Aufrufer hält die Konfigurationssperre. Gleiche Abrufe öffnen erledigte Aufgaben nicht erneut.
        int updated = jdbc.update("""
            UPDATE public.airbnb_import_ereignis SET
            geprueft=CASE WHEN referenz=? AND anreise=? AND abreise=? AND hinweis=? THEN geprueft ELSE false END,
            referenz=?,anreise=?,abreise=?,buchung_id=?,hinweis=?,gesehen=? WHERE tenant=? AND mietobjekt_id=? AND uid=?
            """,e.referenz(),e.anreise(),e.abreise(),e.hinweis(),e.referenz(),e.anreise(),e.abreise(),e.buchungId(),e.hinweis(),
                java.sql.Timestamp.from(e.gesehen()),c.tenant(),c.objektId(),e.uid());
        if (updated==0) jdbc.update("""
            INSERT INTO public.airbnb_import_ereignis (tenant,mietobjekt_id,uid,referenz,anreise,abreise,buchung_id,hinweis,gesehen,geprueft)
            VALUES (?,?,?,?,?,?,?,?,?,false)
            """,c.tenant(),c.objektId(),e.uid(),e.referenz(),e.anreise(),e.abreise(),e.buchungId(),e.hinweis(),java.sql.Timestamp.from(e.gesehen()));
    }
    public void reviewed(String tenant,long id,String uid) {
        jdbc.update("UPDATE public.airbnb_import_ereignis SET geprueft=true WHERE tenant=? AND mietobjekt_id=? AND uid=?",tenant,id,uid);
    }
    public void result(Config c, Instant time, String error) {
        jdbc.update("UPDATE public.airbnb_kalender_import SET letzter_abruf=?,fehler=? WHERE tenant=? AND mietobjekt_id=? AND version=? AND (letzter_abruf IS NULL OR letzter_abruf<=?)",
                java.sql.Timestamp.from(time),error,c.tenant(),c.objektId(),c.version(),java.sql.Timestamp.from(time));
    }
    public static org.springframework.web.server.ResponseStatusException conflict() {
        return new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.CONFLICT,"Importeinstellungen wurden geändert. Bitte neu laden.");
    }
}
