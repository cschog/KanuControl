package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.net.URI;
import java.util.*;
@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class HausregelnService {
    private final VermietungHausregelnRepository repository;
    private final HomepageAnbindungRepository altbestand;
    public record Altbestand(Long mietobjektId,String url) {}
    public record Ansicht(long version,String hausregelnUrl,boolean konflikt,List<Altbestand> altbestand) {}
    public record Aenderung(@NotNull Long version,@Size(max=2048) String hausregelnUrl) {}
    private VermietungHausregeln konfiguration(){return repository.findById(1L).orElseThrow(()->new IllegalStateException("Zentrale Hausregeln fehlen. Bitte Tenant-Migration prüfen."));}
    private Ansicht dto(VermietungHausregeln h){return new Ansicht(h.getVersion(),h.getHausregelnUrl(),h.isKonflikt(),h.isKonflikt()?altbestand.findAll().stream()
        .filter(a->a.getHausregelnUrl()!=null&&!a.getHausregelnUrl().isBlank()).map(a->new Altbestand(a.getMietobjektId(),a.getHausregelnUrl())).toList():List.of());}
    public Ansicht lesen(){return dto(konfiguration());}
    @Transactional public Ansicht speichern(Aenderung a){
        var h=repository.findLocked().orElseThrow();
        if(a.version()==null||h.getVersion()!=a.version())throw new ResponseStatusException(HttpStatus.CONFLICT,"Die Hausregeln wurden zwischenzeitlich geändert. Bitte neu laden.");
        String url=normalisieren(a.hausregelnUrl());
        if(h.isKonflikt()&&url==null)throw VorlagenModell.fehler("Bitte eine gemeinsame Hausregel-URL für die bisherigen abweichenden Adressen auswählen.");
        boolean geaendert=h.isKonflikt()||!Objects.equals(h.getHausregelnUrl(),url);
        h.setHausregelnUrl(url);h.setKonflikt(false);repository.saveAndFlush(h);
        // An open homepage form must obtain the changed rules before accepting them.
        if(geaendert)altbestand.hausregelnVersionErhoehen();
        return dto(h);
    }
    public String urlOptional(){var h=konfiguration();return h.isKonflikt()?"":Objects.toString(h.getHausregelnUrl(),"");}
    public String urlFuer(Mietobjekt objekt){
        if(!objekt.isHausregelnErforderlich())return "";
        var h=konfiguration();
        if(h.isKonflikt())throw VorlagenModell.fehler("Bitte die abweichenden Hausregel-URLs unter Verwaltung > Hausregeln vereinheitlichen.");
        String url=normalisieren(h.getHausregelnUrl());
        if(url==null)throw VorlagenModell.fehler("Die Hausregel-URL fehlt unter Verwaltung > Hausregeln.");
        return url;
    }
    /** Fresh previews/documents use today's object setting; stored booking/consent/PDF evidence is untouched. */
    public static boolean fuerDokumentErforderlich(Buchung b){return b.getMietobjekt()!=null?b.getMietobjekt().isHausregelnErforderlich():b.isHausregelnErforderlich();}
    static String normalisieren(String value){
        if(value==null||value.isBlank())return null;
        String url=value.trim();
        try {var uri=URI.create(url);if(url.length()<=2048&&("https".equalsIgnoreCase(uri.getScheme())||"http".equalsIgnoreCase(uri.getScheme()))&&uri.getHost()!=null&&uri.getRawUserInfo()==null)return url;}
        catch(IllegalArgumentException ignored){}
        throw VorlagenModell.fehler("Bitte eine vollständige HTTP- oder HTTPS-Adresse ohne Zugangsdaten eingeben.");
    }
}
