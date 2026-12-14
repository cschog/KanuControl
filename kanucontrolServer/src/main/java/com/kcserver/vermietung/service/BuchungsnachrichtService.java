package com.kcserver.vermietung.service;

import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;
import static com.kcserver.vermietung.service.VorlagenModell.*;

/** Persistent, user-bound drafts. Business commit and immutable archive precede SMTP. */
@Service
public class BuchungsnachrichtService {
    private final BuchungsnachrichtEntwurfRepository entwuerfe;
    private final BuchungRepository buchungen;
    private final BuchungService buchungsservice;
    private final BuchungFinanzenService finanzen;
    private final VerbrauchsabrechnungService verbrauch;
    private final VorlagenService vorlagen;
    private final MandantenBriefpapierRepository papier;
    private final AbrechnungVorlagenService rechnung;
    private final VermietungAbrechnungRepository rechnungen;
    private final HomepageStatusMailService mails;
    private final VorlagenVersandRepository archiv;
    private final VorlagenArchivService archivstatus;
    private final BuchungsnachrichtDaten daten;
    private final ObjectMapper mapper;
    private final TransactionTemplate tx;
    public BuchungsnachrichtService(BuchungsnachrichtEntwurfRepository e,BuchungRepository b,BuchungService bs,
        BuchungFinanzenService f,VerbrauchsabrechnungService v,VorlagenService vs,MandantenBriefpapierRepository p,
        AbrechnungVorlagenService r,VermietungAbrechnungRepository rr,HomepageStatusMailService m,
        VorlagenVersandRepository a,VorlagenArchivService as,BuchungsnachrichtDaten d,ObjectMapper om,PlatformTransactionManager tm,
        BuchungVerbrauchskostenRepository gespeicherterVerbrauch){
        this.gespeicherterVerbrauch=gespeicherterVerbrauch;
        entwuerfe=e;buchungen=b;buchungsservice=bs;finanzen=f;verbrauch=v;vorlagen=vs;papier=p;rechnung=r;rechnungen=rr;
        mails=m;archiv=a;archivstatus=as;daten=d;mapper=om;tx=new TransactionTemplate(tm);
    }
    public record Vorschau(Buchungsstatus ziel,String empfaenger,String betreff,String mailtext,byte[] pdf,String dateiname,List<String> hinweise) {}
    /** Independent content preview: no routing, status change, finance writes, invoice or send archive. */
    public Vorschau vorschau(Long id,Start request){return vorschau(id,request,true);}
    Vorschau dokumentVorschau(Long id,Start request){return vorschau(id,request,false);}
    private Vorschau vorschau(Long id,Start request,boolean simulation){user();return tx.execute(status->{
        if(request==null||request.ziel()==null)throw fehler("Dokumentvorgang fehlt.");
        var b=buchung(id);var ziel=request.ziel();
        if(dokumentlos(b))throw fehler("Für diese Buchung werden keine PDFs erstellt und keine E-Mails versendet.");

        var vorgang=BuchungsnachrichtDaten.vorgang(ziel);

        var hints=new ArrayList<String>();
        hints.add("Vorschau aus dem gespeicherten Buchungsstand. Kein Statuswechsel und kein automatischer Versand.");
        var f=finanzen.toDto(b);VorlagenService.Ergebnis result;
        if(ziel==Buchungsstatus.ABGESCHLOSSEN){
            var readings=verbrauch.berechneVorschau(b);
            var bestaetigungen=new ArrayList<AblesungBestaetigungDTO>();
            for(var v:readings){
                if(!v.erfolgreich()&&!v.bestaetigungErforderlich())throw fehler("Für die PDF-Vorschau fehlen Verbrauchswerte: "+v.bezeichnung()+". "+Objects.toString(v.hinweis(),""));
                if(v.bestaetigungErforderlich()){
                    hints.add(v.bezeichnung()+": Ablesungen liegen mehr als 24 Stunden vom Termin entfernt. Für den Abschluss ist eine ausdrückliche Bestätigung erforderlich.");
                    bestaetigungen.add(new AblesungBestaetigungDTO(v.zaehlerId(),b.getAnreise(),b.getAbreise(),v.anfangsablesung(),v.endablesung(),v.anfangsstand(),v.endstand()));
                }
            }
            var sn=verbrauch.berechneSimulationsSnapshots(b,bestaetigungen);f=finanzen.toDto(b,sn);
            var old=rechnungen.findByBuchungIdOrderByRevisionDesc(id);int revision=old.isEmpty()?1:old.getFirst().getRevision()+1;
            result=rechnung.entwurf(b,revision,null,f,sn,heute(),false);
            hints.add("Die Rechnung berücksichtigt bisher gebuchte Zahlungen und Verrechnungen. Eine noch offene Kaution wird hier nicht automatisch verrechnet.");
        }else{
            var extra=new HashMap<String,String>();var wahr=EnumSet.noneOf(Bedingung.class);Abrechnungsbereich tabelle=null;
            if(ziel==Buchungsstatus.STORNIERT){var st=Stornoberechnung.berechnen(b.getStatus()==Buchungsstatus.STORNIERT && b.getStornoDatum()!=null?b.getStornoDatum():heute(),b.getAnreise().toLocalDate(),f.bewegungen());extra.putAll(daten.stornoDaten(b,st));
                wahr.addAll(st.bedingungen());tabelle=daten.stornoTabelle(st,f.bewegungen());}
            result=vorlagen.erstellenVorgang(b,daten.basis(b,heute()),null,vorgang,extra,wahr,tabelle);
        }
        String email=Buchungsadressat.email(b);
        return new Vorschau(ziel,email,result.betreff(),result.mailtext(),simulation&&ziel==Buchungsstatus.ABGESCHLOSSEN?SimulationsPdf.markieren(result.pdf()):result.pdf(),"Vorschau_"+b.getBuchungsnummer()+"_"+vorgang+".pdf",List.copyOf(hints));
    });}
    private static boolean airbnb(Buchung b){return b.getBuchungsquelle()==com.kcserver.vermietung.enumtype.Buchungsquelle.AIRBNB;}
    private static boolean dokumentlos(Buchung b){return airbnb(b)||Zahlungsplan.ohneAbrechnung(b);}
    public record Start(@jakarta.validation.constraints.NotNull Buchungsstatus ziel,List<@jakarta.validation.Valid @jakarta.validation.constraints.NotNull AblesungBestaetigungDTO> ablesungen,String korrekturgrund,Boolean sendEmail) {
        public Start(Buchungsstatus ziel,List<AblesungBestaetigungDTO> ablesungen,String korrekturgrund){this(ziel,ablesungen,korrekturgrund,null);}
    }
    public record Aenderung(Long version,String betreff,String mailtext,boolean originalWiederherstellen) {}
    public record Freigabe(String fingerprint,boolean wiederholung) {}
    public record Ansicht(String id,Long version,Buchungsstatus quelle,Buchungsstatus ziel,String vorgang,boolean ohneMail,
        String betreff,String mailtext,HomepageStatusMailService.StatusVorschau routing,byte[] pdf,String dateiname,
        Instant externAm,String pdfHash,String fingerprint,boolean ausgefuehrt,String versuchId,String ergebnis,String fehler,Stornoberechnung storno) {}
    public record Kurz(String id,Buchungsstatus ziel,boolean ausgefuehrt,String ergebnis,Instant ablauf) {}
    private record Ausgang(Ansicht ansicht,String archivId,HomepageStatusMailService.ReservierungMail mail) {}
    private static LocalDate heute(){return LocalDate.now(ZoneId.of("Europe/Berlin"));}
    private static String user(){VorlagenService.tenant();var a=SecurityContextHolder.getContext().getAuthentication();
        if(a==null || !a.isAuthenticated() || "anonymousUser".equals(a.getPrincipal()))throw new ResponseStatusException(HttpStatus.FORBIDDEN);
        return a.getName();}
    private String json(Object v){try{return mapper.writeValueAsString(v);}catch(Exception e){throw new IllegalStateException(e);}}
    private <T>T lesen(String s,Class<T> c){try{return mapper.readValue(s,c);}catch(Exception e){throw new IllegalStateException(e);}}
    private String mailMetadaten(Ansicht view){
        var meta=(com.fasterxml.jackson.databind.node.ObjectNode)mapper.valueToTree(view);
        meta.remove("pdf");return json(meta);
    }
    private String hash(byte[] bytes){try{return HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(bytes));}catch(Exception e){throw new IllegalStateException(e);}}
    private Buchung buchung(Long id){return buchungen.findLockedById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Buchung fehlt."));}
    private BuchungsnachrichtEntwurf entwurf(Long buchung,String id){return entwuerfe.gesperrt(id,user(),TenantContext.getCurrentTenant(),buchung).filter(e->!e.isUnabhaengig()).orElseThrow(()->new ResponseStatusException(HttpStatus.GONE,"Entwurf nicht verfügbar oder einem anderen Benutzer/Mandanten zugeordnet."));}
    private List<AblesungBestaetigungDTO> ablesungen(BuchungsnachrichtEntwurf e){return Arrays.asList(lesen(e.getAblesungen(),AblesungBestaetigungDTO[].class));}
    private List<BuchungVerbrauchskosten> snapshots(Buchung b,BuchungsnachrichtEntwurf e){return e.getZiel()==Buchungsstatus.ABGESCHLOSSEN?(b.getStatus()==Buchungsstatus.ABGESCHLOSSEN?verbrauchGespeichert(b):verbrauch.berechneSnapshots(b,ablesungen(e))):null;}
    private final BuchungVerbrauchskostenRepository gespeicherterVerbrauch;
    private List<BuchungVerbrauchskosten> verbrauchGespeichert(Buchung b){return gespeicherterVerbrauch.findByBuchungIdOrderByIdAsc(b.getId());}
    private void offen(BuchungsnachrichtEntwurf e){if(e.isAusgefuehrt())throw konflikt("Diese Aktion wurde bereits ausgeführt. Für erneuten Versand den gespeicherten Versuch prüfen.");if(e.getAblauf().isBefore(Instant.now()))throw konflikt("Entwurf abgelaufen. Bitte neu erstellen.");}
    private static ResponseStatusException konflikt(String s){return new ResponseStatusException(HttpStatus.CONFLICT,s);}
    /** Includes addresses, routing, raw snapshots/confirmations, exact finance and template revisions. No JPA recursion. */
    private String zustand(Buchung b,BuchungsnachrichtEntwurf e,List<BuchungVerbrauchskosten> snapshots){
        var f=snapshots==null?finanzen.toDto(b):finanzen.toDto(b,snapshots);var p=b.getMieter();
        var values=new ArrayList<Object>();Collections.addAll(values,TenantContext.getCurrentTenant(),b.getId(),b.getStatus(),b.getAbrechnungRevision(),b.getAbschlussRevision(),
            b.getBuchungsquelle(),b.getZahlungsvariante(),b.getBankverbindungAuswahl(),b.getAnreise(),b.getAbreise(),b.getStornoDatum(),b.getStornoErstattung(),b.getStornoEinbehalt(),f,
            Arrays.asList(p.getId(),p.getVorname(),p.getName(),p.getOrganisation(),p.getStrasse(),p.getPlz(),p.getOrt(),p.getCountryCode(),p.getEmail(),p.getIban(),p.getBankName(),p.getBic(),p.getKontoinhaber()),
            b.getMietobjekt().getBezeichnung(),BuchungBankverbindung.konto(b));
        if(!dokumentlos(b) && (e.isUnabhaengig() || !e.isOhneMail() || e.getZiel()==Buchungsstatus.ABGESCHLOSSEN)){
            values.add(vorlagen.vorlage(b.getMietobjekt().getId(),BuchungsnachrichtDaten.vorgang(e.getZiel())));
            var papierstand=papier.findById(1L).orElse(null);
            if(papierstand==null && !e.isUnabhaengig())throw fehler("Bitte Briefpapier einrichten.");
            values.add(papierstand==null?null:Arrays.asList(papierstand.getVersion(),papierstand.getPdf()==null?null:hash(papierstand.getPdf()),papierstand.getBild()==null?null:hash(papierstand.getBild()),papierstand.getGruss()));
            if(!e.isUnabhaengig() && !e.isOhneMail())values.add(mails.nachrichtVorschau(b,"", ""));values.add(e.isUnabhaengig()?daten.dokumentBasis(b,e.getDatum()):daten.basis(b,e.getDatum()));
        }
        if(b.getVeranstalter()!=null){var v=b.getVeranstalter();values.add(Arrays.asList(v.getId(),v.getName(),v.getStrasse(),v.getPlz(),v.getOrt(),v.getCountryCode(),v.getEmail(),v.getBankName(),v.getIban(),v.getBic()));}
        if(snapshots!=null)for(var v:snapshots)values.add(Arrays.asList(v.getVerbrauchskostenId(),v.getZaehlerId(),v.getBezeichnung(),v.getPreis(),v.getKosten(),v.getAnfangsstand(),v.getEndstand(),v.getAnfangsablesung(),v.getEndablesung(),v.getMengeneinheit(),v.getAbrechnungstage()));
        values.add(b.getFruehereBuchungsnummer());
        if(e.isUnabhaengig())values.add(verbrauch.berechneVorschau(b));
        return VorlagenService.hash(json(values));
    }
    VorlagenService.Ergebnis dokumentMailvorgaben(Buchung b,Buchungsstatus art){
        var extra=new HashMap<String,String>();var wahr=EnumSet.noneOf(Bedingung.class);
        var f=finanzen.toDto(b);
        extra.put("abrechnungssumme",VorlagenService.geld(f.abrechnungGesamt()));
        extra.put("saldo",VorlagenService.geld(f.saldo()));
        extra.put("restzahlung",VorlagenService.geld(f.saldo().max(java.math.BigDecimal.ZERO)));
        extra.put("erstattung",VorlagenService.geld(f.saldo().negate().max(java.math.BigDecimal.ZERO)));
        var person=b.getMieter();
        extra.put("mieter_bank_name",Objects.toString(person.getBankName(),""));extra.put("mieter_bank_iban",Objects.toString(person.getIban(),""));extra.put("mieter_bank_bic",Objects.toString(person.getBic(),""));extra.put("mieter_kontoinhaber",Objects.toString(person.getKontoinhaber(),""));
        extra.putAll(Buchungsadressat.erstattungskonto(b));
        if(art==Buchungsstatus.ABGESCHLOSSEN)extra.put("zahlungsfrist",heute().plusDays(14).format(java.time.format.DateTimeFormatter.ofPattern("dd.MM.yyyy")));
        if(art==Buchungsstatus.STORNIERT)extra.putAll(daten.stornoDaten(b,Stornoberechnung.berechnen(b.getStatus()==Buchungsstatus.STORNIERT && b.getStornoDatum()!=null?b.getStornoDatum():heute(),b.getAnreise().toLocalDate(),f.bewegungen()),false));
        return vorlagen.erstellenVorgang(b,daten.dokumentBasis(b,heute()),null,BuchungsnachrichtDaten.vorgang(art),extra,wahr,null,false);
    }
    String dokumentDatenstand(Buchung b,BuchungsnachrichtEntwurf e){return zustand(b,e,null);}
    private void aktuell(Buchung b,BuchungsnachrichtEntwurf e,List<BuchungVerbrauchskosten> snapshots){
        if(!e.isAusgefuehrt() && e.getZiel()==Buchungsstatus.STORNIERT && !e.getDatum().equals(heute()))throw konflikt("Das Stornodatum hat sich geändert. Bitte neuen Entwurf prüfen.");
        if(!Objects.equals(e.getDatenHash(),zustand(b,e,snapshots)))throw konflikt("Buchung, Zahlungen, Verbrauch, Vorlage oder Empfänger wurden geändert. Bitte neuen Entwurf erstellen und prüfen.");
    }
    public Ansicht erstellen(Long id,Start request){user();return tx.execute(status->{
        if(request==null || request.ziel()==null)throw fehler("Zielstatus fehlt.");
        var b=buchung(id);if(b.getStatus()==Buchungsstatus.STORNIERT)throw fehler("Bitte Stornierung zurücknehmen verwenden.");buchungsservice.pruefeStatuswechsel(b,request.ziel());
        var f=finanzen.toDto(b);BuchungsnachrichtDaten.zahlungsplanPruefen(b,request.ziel(),f.bewegungen());
        var e=new BuchungsnachrichtEntwurf();e.setBenutzer(user());e.setTenant(TenantContext.getCurrentTenant());e.setBuchungId(id);
        e.setQuelle(b.getStatus());e.setZiel(request.ziel());e.setDatum(heute());e.setAblauf(Instant.now().plusSeconds(1800));
        e.setOhneMail(dokumentlos(b) || BuchungsnachrichtDaten.ohneMail(b.getStatus(),request.ziel()) || (request.ziel()==Buchungsstatus.BESTAETIGT && Boolean.FALSE.equals(request.sendEmail())) || (request.ziel()==Buchungsstatus.ABGESCHLOSSEN && !Boolean.TRUE.equals(request.sendEmail())));e.setAblesungen(json(request.ablesungen()==null?List.of():request.ablesungen()));
        e.setDateiname("Buchung_"+id+"_"+BuchungsnachrichtDaten.vorgang(request.ziel())+".pdf");
        var sn=snapshots(b,e);
        if(!dokumentlos(b) && request.ziel()==Buchungsstatus.ABGESCHLOSSEN){
            if(b.getStatus()!=Buchungsstatus.ABGESCHLOSSEN)buchungsservice.pruefeKautionsabschluss(b);
            var old=rechnungen.findByBuchungIdOrderByRevisionDesc(id);e.setRechnungRevision(old.isEmpty()?1:old.getFirst().getRevision()+1);
            e.setErsetztDokumentId(old.isEmpty()?null:old.getFirst().getId());String grund=Objects.toString(request.korrekturgrund(),"").strip();
            if(grund.length()>1000)throw fehler("Der Korrekturgrund darf höchstens 1000 Zeichen enthalten.");e.setKorrekturgrund(grund);
        }
        e.setRouting(json(e.isOhneMail()?null:mails.nachrichtVorschau(b,"","")));
        if(!dokumentlos(b) && (!e.isOhneMail() || e.getZiel()==Buchungsstatus.ABGESCHLOSSEN)){
            VorlagenService.Ergebnis result;
            if(e.getZiel()==Buchungsstatus.ABGESCHLOSSEN)result=rechnung.entwurf(b,e.getRechnungRevision(),null,finanzen.toDto(b,sn),sn,e.getDatum());
            else {
                var extra=new HashMap<String,String>();var wahr=EnumSet.noneOf(Bedingung.class);Abrechnungsbereich tabelle=null;
                if(e.getZiel()==Buchungsstatus.STORNIERT){var st=Stornoberechnung.berechnen(e.getDatum(),b.getAnreise().toLocalDate(),f.bewegungen());e.setStorno(json(st));extra.putAll(daten.stornoDaten(b,st));
                    wahr.addAll(st.bedingungen());tabelle=daten.stornoTabelle(st,f.bewegungen());}
                result=vorlagen.erstellenVorgang(b,daten.basis(b,e.getDatum()),null,BuchungsnachrichtDaten.vorgang(e.getZiel()),extra,wahr,tabelle);
            }
            e.setBetreff(result.betreff());e.setMailtext(result.mailtext());e.setOriginalPdf(result.pdf().clone());e.setPdf(result.pdf().clone());
        }
        e.setDatenHash(zustand(b,e,sn));entwuerfe.saveAndFlush(e);return ansicht(e);
    });}
    private String fingerprint(BuchungsnachrichtEntwurf e){return VorlagenService.hash(json(Arrays.asList(e.getId(),e.getVersion(),e.getDatenHash(),e.getBetreff(),e.getMailtext(),e.getRouting(),e.getDateiname(),e.getPdf()==null?null:hash(e.getPdf()),e.getExternAm(),e.isAusgefuehrt(),e.getVersuchId())));}
    private Ansicht ansicht(BuchungsnachrichtEntwurf e){var a=e.getVersuchId()==null?null:archiv.findById(e.getVersuchId()).orElseThrow();
        var route=e.isOhneMail()?null:lesen(e.getRouting(),HomepageStatusMailService.StatusVorschau.class);
        if(route!=null)route=new HomepageStatusMailService.StatusVorschau(route.absender(),route.empfaenger(),route.cc(),route.replyTo(),(route.testmodus()&&!e.getBetreff().startsWith("[TEST] ")?"[TEST] ":"")+e.getBetreff(),e.getMailtext(),route.testmodus(),null);
        return new Ansicht(e.getId(),e.getVersion(),e.getQuelle(),e.getZiel(),BuchungsnachrichtDaten.vorgang(e.getZiel()).name(),e.isOhneMail(),e.getBetreff(),e.getMailtext(),route,e.getPdf(),e.getDateiname(),e.getExternAm(),e.getPdf()==null?null:hash(e.getPdf()),fingerprint(e),e.isAusgefuehrt(),e.getVersuchId(),a==null?null:a.getErgebnis(),a==null?null:a.getFehler(),e.getStorno()==null?null:lesen(e.getStorno(),Stornoberechnung.class));}
    public Ansicht lesen(Long buchung,String id){user();return tx.execute(status->{var e=entwurf(buchung,id);aktuell(buchung(buchung),e,snapshots(buchung(buchung),e));return ansicht(e);});}
    public List<Kurz> liste(Long id){user();return tx.execute(status->{
        var gesehen=EnumSet.noneOf(Buchungsstatus.class);
        return entwuerfe.findByBuchungIdAndBenutzerAndTenantOrderByAblaufDesc(id,user(),TenantContext.getCurrentTenant()).stream()
            .filter(e->!e.isUnabhaengig())
            .filter(e->e.isAusgefuehrt() || e.getAblauf().isAfter(Instant.now()))
            .filter(e->gesehen.add(e.getZiel()))
            .map(e->new Kurz(e.getId(),e.getZiel(),e.isAusgefuehrt(),e.getVersuchId()==null?null:archiv.findById(e.getVersuchId()).map(VorlagenVersand::getErgebnis).orElse(null),e.getAblauf())).toList();
    });}
    public Ansicht aendern(Long b,String id,Aenderung a){user();return tx.execute(status->{var e=entwurf(b,id);
        if(e.isAusgefuehrt()){
            if(e.isOhneMail() || e.getPdf()==null)throw konflikt("Diese Nachricht kann nicht erneut bearbeitet werden.");
            var previous=archiv.findById(e.getVersuchId()).orElseThrow();
            if("SMTP_BESTAETIGT".equals(previous.getErgebnis()))throw konflikt("Diese Nachricht wurde bereits an SMTP übergeben. Der archivierte Versand bleibt unverändert.");
            if("VORBEREITET".equals(previous.getErgebnis()) && previous.getErstelltAm().isAfter(Instant.now().minusSeconds(300)))throw konflikt("Der Versand läuft möglicherweise noch. Bitte zuerst warten und den Postausgang prüfen.");
            if(a!=null && a.originalWiederherstellen())throw konflikt("Bei einer Versandwiederholung kann nur der Mailtext geändert werden; die gespeicherte PDF bleibt erhalten.");
        }else offen(e);
        aktuell(buchung(b),e,snapshots(buchung(b),e));
        if(a==null || !Objects.equals(a.version(),e.getVersion()))throw konflikt("Entwurf wurde geändert. Bitte neu laden.");
        if(!e.isOhneMail())pruefeMail(a.betreff(),a.mailtext());if(!e.isOhneMail()){e.setBetreff(a.betreff().strip());e.setMailtext(normalisieren(a.mailtext()));}
        if(a.originalWiederherstellen() && e.getOriginalPdf()!=null){e.setPdf(e.getOriginalPdf().clone());e.setExternAm(null);e.setDateiname("Buchung_"+b+"_"+BuchungsnachrichtDaten.vorgang(e.getZiel())+".pdf");}
        entwuerfe.saveAndFlush(e);return ansicht(e);
    });}
    public Ansicht hochladen(Long b,String id,Long version,byte[] pdf,String name){user();BriefpapierPdf.pruefeAnhang(pdf);return tx.execute(status->{if(dokumentlos(buchung(b)))throw fehler("Für diese Buchung werden keine PDFs erstellt oder hochgeladen.");var e=entwurf(b,id);offen(e);aktuell(buchung(b),e,snapshots(buchung(b),e));
        if(e.getOriginalPdf()==null)throw fehler("Für diese Aktion ist kein PDF vorgesehen.");if(!Objects.equals(version,e.getVersion()))throw konflikt("Entwurf wurde geändert. Bitte neu laden.");
        String filename=Objects.toString(name,"Bearbeitet.pdf").replaceAll("[^\\p{L}\\p{N}_. -]","_");if(filename.length()>160)filename=filename.substring(0,160);if(!filename.toLowerCase(Locale.ROOT).endsWith(".pdf"))filename+=".pdf";
        e.setDateiname(filename);e.setPdf(pdf.clone());e.setExternAm(Instant.now());entwuerfe.saveAndFlush(e);return ansicht(e);
    });}
    static void pruefeMail(String betreff,String text){
        if(betreff==null || betreff.isBlank() || betreff.length()>240 || betreff.contains("\n") || betreff.contains("\r") || betreff.codePoints().anyMatch(Character::isISOControl))throw fehler("Betreff benötigt 1 bis 240 Zeichen ohne Zeilenumbruch.");
        if(text==null || text.isBlank() || text.length()>30000 || text.codePoints().anyMatch(c->Character.isISOControl(c)&&c!='\n'&&c!='\r'&&c!='\t'))throw fehler("Mailtext fehlt oder enthält unzulässige Zeichen (maximal 30000 Zeichen).");
    }
    public Ansicht ausfuehren(Long id,String entwurfId,Freigabe freigabe){
        user();Ausgang result=tx.execute(status->{var e=entwurf(id,entwurfId);var b=buchung(id);if(airbnb(b) && (!e.isOhneMail() || e.getPdf()!=null))throw konflikt("Für Airbnb-Buchungen bitte die Statusänderung ohne Mail und PDF neu vorbereiten.");var sn=snapshots(b,e);aktuell(b,e,sn);
            if(freigabe==null || !Objects.equals(freigabe.fingerprint(),fingerprint(e)))throw konflikt("Die Nachricht wurde geändert. Bitte aktuelle Vorschau prüfen.");
            if(e.isAusgefuehrt()){
                if(!e.isOhneMail() && e.getPdf()==null)throw konflikt("Diese PDF wurde ersetzt. Bitte die letzte Fassung verwenden.");
                if(e.isOhneMail())return new Ausgang(ansicht(e),null,null);
                var old=archiv.findById(e.getVersuchId()).orElseThrow();
                if(!freigabe.wiederholung())return new Ausgang(ansicht(e),null,null);
                if("SMTP_BESTAETIGT".equals(old.getErgebnis()))throw konflikt("SMTP hat diesen Versand bereits bestätigt. Keine Wiederholung erforderlich.");
                if("VORBEREITET".equals(old.getErgebnis()) && old.getErstelltAm().isAfter(Instant.now().minusSeconds(300)))throw konflikt("Versand läuft oder ist noch unbestätigt. Bitte vor einer Wiederholung warten und Postausgang prüfen.");
            }else{
                offen(e);buchungsservice.pruefeStatuswechsel(b,e.getZiel());BuchungsnachrichtDaten.zahlungsplanPruefen(b,e.getZiel(),finanzen.toDto(b).bewegungen());
            }
            var view=ansicht(e);HomepageStatusMailService.ReservierungMail mail=e.isOhneMail()?null:mails.nachrichtVorbereiten(view.routing(),e.getPdf(),e.getDateiname(),mailMetadaten(view));
            if(!e.isAusgefuehrt()){
                if(e.getStorno()!=null){var st=lesen(e.getStorno(),Stornoberechnung.class);b.setStornoDatum(st.datum());b.setStornoErstattung(st.erstattung());b.setStornoEinbehalt(st.einbehalt());}
                buchungsservice.anwendenGeprueft(id,e.getZiel(),ablesungen(e));
                if(!dokumentlos(b) && e.getZiel()==Buchungsstatus.ABGESCHLOSSEN){var old=rechnungen.findByBuchungIdOrderByRevisionDesc(id);
                    if(!Objects.equals(e.getErsetztDokumentId(),old.isEmpty()?null:old.getFirst().getId()))throw konflikt("Rechnungsstand wurde geändert. Bitte neuen Entwurf erstellen.");
                    var doc=new VermietungAbrechnung();doc.setBuchung(b);doc.setRevision(e.getRechnungRevision());doc.setErstellt(Instant.now());doc.setKorrekturgrund(e.getKorrekturgrund());doc.setPdf(e.getPdf().clone());rechnungen.saveAndFlush(doc);}
                e.setAusgefuehrt(true);e.setDatenHash(zustand(b,e,sn));
            }
            String archivId=null;
            if(mail!=null){var a=new VorlagenVersand();a.setBuchungId(id);a.setMietobjektId(b.getMietobjekt().getId());a.setVorgang(BuchungsnachrichtDaten.vorgang(e.getZiel()).name());a.setPdf(e.getPdf().clone());a.setMetadaten(mailMetadaten(view));archivId=archiv.saveAndFlush(a).getId();e.setVersuchId(archivId);}
            entwuerfe.saveAndFlush(e);
            entwuerfe.entferneFruehereVersandPdfs(id,TenantContext.getCurrentTenant(),e.getZiel(),e.getId());
            return new Ausgang(ansicht(e),archivId,mail);
        });
        if(result.mail()!=null){
            try{mails.reservierungSenden(result.mail());}
            catch(RuntimeException ex){try{archivstatus.ergebnis(result.archivId(),false,"SMTP nicht bestätigt. Vor Wiederholung Postausgang prüfen.");}catch(RuntimeException ignored){/* VORBEREITET remains an explicit unknown outcome. */}return lesen(id,entwurfId);}
            // Never mark a confirmed SMTP attempt as failed when only metadata persistence fails.
            archivstatus.ergebnis(result.archivId(),true,null);
        }
        return lesen(id,entwurfId);
    }
}
