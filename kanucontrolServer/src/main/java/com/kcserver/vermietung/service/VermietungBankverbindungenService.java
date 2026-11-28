package com.kcserver.vermietung.service;

import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.repository.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.util.*;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class VermietungBankverbindungenService {
    private final VermietungBankverbindungenRepository repository;
    private final MietobjektRepository objekte;
    public record Altbestand(Long mietobjektId,String bezeichnung,Bankverbindung bankverbindungPrimaer,Bankverbindung bankverbindungAlternativ) {}
    public record Ansicht(long version,Bankverbindung bankverbindungPrimaer,Bankverbindung bankverbindungAlternativ,
        boolean primaerKonflikt,boolean alternativKonflikt,List<Altbestand> altbestand) {}
    public record Aenderung(@NotNull Long version,@Valid Bankverbindung bankverbindungPrimaer,
        @Valid Bankverbindung bankverbindungAlternativ,boolean konflikteBestaetigt) {}
    private Ansicht dto(VermietungBankverbindungen bank){
        var alt=bank.isPrimaerKonflikt() || bank.isAlternativKonflikt() ? objekte.findAllByOrderBySortierungAscIdAsc().stream()
            .filter(o->Bankverbindung.normalisiert(o.getBankAltbestandPrimaer())!=null || Bankverbindung.normalisiert(o.getBankAltbestandAlternativ())!=null)
            .map(o->new Altbestand(o.getId(),o.getBezeichnung(),Bankverbindung.normalisiert(o.getBankAltbestandPrimaer()),Bankverbindung.normalisiert(o.getBankAltbestandAlternativ()))).toList() : List.<Altbestand>of();
        return new Ansicht(bank.getVersion(),bank.getBankverbindungPrimaer(),bank.getBankverbindungAlternativ(),bank.isPrimaerKonflikt(),bank.isAlternativKonflikt(),alt);
    }
    public Ansicht lesen(){return dto(repository.findById(1L).orElseThrow(()->new IllegalStateException("Zentrale Bankkonfiguration fehlt. Bitte Tenant-Migration prüfen.")));}
    @Transactional public Ansicht speichern(Aenderung a){
        var bank=repository.findLocked().orElseThrow();
        if(a.version()==null || bank.getVersion()!=a.version())throw new ResponseStatusException(HttpStatus.CONFLICT,"Die Bankverbindungen wurden zwischenzeitlich geändert. Bitte neu laden.");
        if((bank.isPrimaerKonflikt() || bank.isAlternativKonflikt()) && !a.konflikteBestaetigt())
            throw new ResponseStatusException(HttpStatus.CONFLICT,"Bitte die abweichenden bisherigen Konten prüfen und die zentrale Auswahl ausdrücklich bestätigen.");
        var primaer=Bankverbindung.normalisiert(a.bankverbindungPrimaer());var alternativ=Bankverbindung.normalisiert(a.bankverbindungAlternativ());
        if(bank.isPrimaerKonflikt() && (primaer==null || primaer.getIban()==null)
            || bank.isAlternativKonflikt() && (alternativ==null || alternativ.getIban()==null))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Für jede widersprüchliche Bankverbindung bitte ein zentrales Konto auswählen.");
        bank.setBankverbindungPrimaer(primaer);bank.setBankverbindungAlternativ(alternativ);
        bank.setPrimaerKonflikt(false);bank.setAlternativKonflikt(false);
        return dto(repository.saveAndFlush(bank));
    }
}
