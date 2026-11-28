package com.kcserver.vermietung.service;

import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class MietverhaeltnisService {
    private final MietverhaeltnisRepository vertraege;
    private final MietobjektRepository objekte;
    private final MietbereichRepository bereiche;
    private final BuchungRepository buchungen;
    private final BuchungService buchungsservice;
    private final BuchungFinanzenService finanzen;
    private final VermietungAbrechnungRepository dokumente;
    public record Auftrag(@NotNull Long mietobjektId,@NotNull Long mieterId,Long veranstalterVereinId,
        @NotNull LocalDate beginn,LocalDate ende,boolean wiederkehrend,
        @NotEmpty Map<@NotNull Long,@NotNull @Min(1) Integer> bereiche,@Size(max=4000) String bemerkung) {}
    public record Vertrag(Long id,Long mietobjektId,Long mieterId,Long veranstalterVereinId,LocalDate beginn,
        LocalDate ende,boolean wiederkehrend,String intervall,String status,Map<Long,Integer> bereiche,String bemerkung) {}
    public record Periode(Long buchungId,int jahr,BigDecimal betrag,BigDecimal saldo,String status) {}
    private Vertrag dto(Mietverhaeltnis m) {return new Vertrag(m.getId(),m.getMietobjektId(),m.getMieterId(),m.getVeranstalterVereinId(),m.getBeginn(),m.getEnde(),m.isWiederkehrend(),m.getIntervall(),m.getStatus(),Map.copyOf(m.getBereiche()),m.getBemerkung());}
    public List<Vertrag> list() {return vertraege.findAll().stream().map(this::dto).toList();}
    @Transactional public Vertrag create(Auftrag a) {
        if(a.ende()!=null && a.ende().isBefore(a.beginn())) throw new IllegalArgumentException("Vertragsende liegt vor Vertragsbeginn.");
        var objekt=objekte.findLockedById(a.mietobjektId()).orElseThrow(()->new IllegalArgumentException("Mietobjekt nicht gefunden."));
        if(a.wiederkehrend() && !objekt.isWiederkehrendErlaubt()) throw new IllegalArgumentException("Wiederkehrende Vermietung ist für dieses Mietobjekt nicht freigegeben.");
        for(var id:a.bereiche().keySet()) {
            var b=bereiche.findById(id).orElseThrow(()->new IllegalArgumentException("Mietbereich nicht gefunden."));
            if(!Objects.equals(b.getMietobjekt().getId(),a.mietobjektId()) || b.getBerechnungsart()!=Berechnungsart.GANZJAEHRIG)
                throw new IllegalArgumentException("Bitte ausschließlich Jahresmietbereiche dieses Mietobjekts wählen.");
        }
        var m=new Mietverhaeltnis();m.setMietobjektId(a.mietobjektId());m.setMieterId(a.mieterId());m.setVeranstalterVereinId(a.veranstalterVereinId());
        m.setBeginn(a.beginn());m.setEnde(a.ende());m.setWiederkehrend(a.wiederkehrend());m.setBereiche(new LinkedHashMap<>(a.bereiche()));m.setBemerkung(a.bemerkung());
        // First period validates parties, catalogue prices, eligibility and capacity through BuchungService.
        vertraege.saveAndFlush(m);erzeuge(m.getId(),a.beginn().getYear());return dto(m);
    }
    static void pruefePeriode(Mietverhaeltnis m,int jahr) {
        if(jahr<1900 || jahr>2998) throw new IllegalArgumentException("Ungültiges Mietjahr.");
        if(!"AKTIV".equals(m.getStatus())) throw new IllegalArgumentException("Das Mietverhältnis ist nicht aktiv.");
        if(jahr<m.getBeginn().getYear() || m.getEnde()!=null && jahr>m.getEnde().getYear()
            || !m.isWiederkehrend() && jahr!=m.getBeginn().getYear()) throw new IllegalArgumentException("Das Mietjahr liegt außerhalb des Vertrags.");
    }
    @Transactional public Long erzeuge(Long id,int jahr) {
        var m=vertraege.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Mietverhältnis nicht gefunden."));
        // Existing historical periods remain accessible after termination.
        var existing=buchungen.findByMietverhaeltnisIdAndMietjahr(id,jahr);
        if(existing.isPresent())return existing.get().getId();
        pruefePeriode(m,jahr);
        if(m.isWiederkehrend() && !objekte.findById(m.getMietobjektId()).orElseThrow().isWiederkehrendErlaubt())
            throw new IllegalArgumentException("Wiederkehrende Vermietung ist für dieses Mietobjekt nicht freigegeben.");
        var von=LocalDate.of(jahr,1,1);if(m.getBeginn().isAfter(von))von=m.getBeginn();
        var bis=LocalDate.of(jahr+1,1,1);if(m.getEnde()!=null && m.getEnde().plusDays(1).isBefore(bis))bis=m.getEnde().plusDays(1);
        var d=new BuchungDTO();d.setMietobjektId(m.getMietobjektId());d.setMieterId(m.getMieterId());d.setVeranstalterVereinId(m.getVeranstalterVereinId());
        d.setAnreise(von.atStartOfDay());d.setAbreise(bis.atStartOfDay());d.setMietjahr(jahr);d.setBemerkung(m.getBemerkung());
        d.setBuchungsquelle(Buchungsquelle.DIREKT);d.setZahlungsvariante(Zahlungsvariante.BEI_ABRECHNUNG);
        d.setPositionen(m.getBereiche().entrySet().stream().map(e->{var p=new BuchungMietbereichDTO();p.setMietbereichId(e.getKey());p.setAnzahl(e.getValue());return p;}).toList());
        var created=buchungsservice.create(d);
        var b=buchungen.findById(created.getId()).orElseThrow();b.setMietverhaeltnisId(id);b.setStatus(Buchungsstatus.BESTAETIGT);
        buchungen.saveAndFlush(b);
        // No document is finalized and no mail API is called: accounting starts as a draft.
        return b.getId();
    }
    public List<Periode> perioden(Long id) {
        if(!vertraege.existsById(id))throw new IllegalArgumentException("Mietverhältnis nicht gefunden.");
        return buchungen.findByMietverhaeltnisIdOrderByMietjahrDesc(id).stream().map(b->{var f=finanzen.toDto(b,List.of());
            var saldo=f.saldo();return new Periode(b.getId(),b.getMietjahr(),f.mieteSoll(),saldo,
                b.getStatus()==Buchungsstatus.STORNIERT?"STORNIERT":saldo.signum()<0?"UEBERZAHLT":saldo.signum()==0?"BEZAHLT":dokumente.findByBuchungIdAndAbrechnungsJahr(b.getId(),b.getMietjahr()).isPresent() || b.getAbschlussRevision()>0?"OFFEN":"ENTWURF");}).toList();
    }
    @Transactional public Vertrag beenden(Long id,LocalDate ende) {
        var m=vertraege.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Mietverhältnis nicht gefunden."));
        if(ende==null || ende.isBefore(m.getBeginn()))throw new IllegalArgumentException("Ungültiges Vertragsende.");
        m.setEnde(ende);m.setStatus("BEENDET");return dto(m);
    }
    public List<Long> aktiveIds(){return vertraege.findByStatus("AKTIV").stream().filter(Mietverhaeltnis::isWiederkehrend).map(Mietverhaeltnis::getId).toList();}
}
