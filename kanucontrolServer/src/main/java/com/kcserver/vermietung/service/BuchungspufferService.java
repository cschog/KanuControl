package com.kcserver.vermietung.service;

import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.enumtype.Buchungsstatus;
import com.kcserver.vermietung.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.*;
import java.util.*;

@Service @Transactional @RequiredArgsConstructor
public class BuchungspufferService {
 private final MietobjektRepository objekte;
 private final BuchungRepository buchungen;
 public record Buchungszeile(Long id,String nummer,LocalDateTime anreise,LocalDateTime abreise,int vorStunden,int nachStunden){}
 public record Ansicht(long version,int vorStunden,int nachStunden,boolean automatisch,List<Buchungszeile> buchungen){}
 public record Auftrag(long version,int vorStunden,int nachStunden,boolean automatisch,String auswahl,List<Long> buchungIds,String pruefsumme){}
 public record Vorschau(List<Buchungszeile> buchungen,List<String> konflikte,String pruefsumme){}
 private Mietobjekt objekt(Long id){return objekte.findById(id).orElseThrow(()->new IllegalArgumentException("Mietobjekt nicht gefunden."));}
 private List<Buchung> alle(Long id){return buchungen.findByMietobjektIdAndStatusIn(id,Buchungspuffer.AKTIV);}
 private static boolean zukuenftig(Buchung b){return b.getAnreise()!=null&&!b.getAnreise().isBefore(LocalDateTime.now(ZoneId.of("Europe/Berlin")));}
 private static Buchungszeile zeile(Buchung b){return new Buchungszeile(b.getId(),b.getBuchungsnummer(),b.getAnreise(),b.getAbreise(),b.getPufferVorStunden(),b.getPufferNachStunden());}
 @Transactional(readOnly=true) public Ansicht get(Long id){var o=objekt(id);return new Ansicht(o.getPufferVersion(),o.getPufferVorStunden(),o.getPufferNachStunden(),o.isPufferAutomatisch(),alle(id).stream().filter(BuchungspufferService::zukuenftig).sorted(Comparator.comparing(Buchung::getAnreise)).map(BuchungspufferService::zeile).toList());}
 @Transactional(readOnly=true) public List<SperrzeitDTO> kalender(Long id){objekt(id);return alle(id).stream().flatMap(b->Buchungspuffer.zeiten(b).stream()).map(z->new SperrzeitDTO(-2*z.buchungId()-(z.seite().equals("vor")?0:1),0L,z.von(),z.bis(),false,"Buchungssperre "+z.seite()+" "+z.nummer())).toList();}
 private List<Buchung> auswahl(Auftrag a,List<Buchung> alle){
  Buchungspuffer.validiere(a.vorStunden(),a.nachStunden());
  if(!Set.of("KEINE","ALLE","AUSWAHL").contains(Objects.toString(a.auswahl(),"")))throw new IllegalArgumentException("Bitte die Buchungsauswahl prüfen.");
  var ids=a.buchungIds()==null?List.<Long>of():a.buchungIds();
  if(ids.size()>5000||new HashSet<>(ids).size()!=ids.size())throw new IllegalArgumentException("Ungültige Buchungsauswahl.");
  var ziele=alle.stream().filter(BuchungspufferService::zukuenftig).filter(b->a.auswahl().equals("ALLE")||a.auswahl().equals("AUSWAHL")&&ids.contains(b.getId())).toList();
  if(a.auswahl().equals("AUSWAHL")&&(ziele.size()!=ids.size()||ids.isEmpty()))throw new IllegalArgumentException("Bitte vorhandene zukünftige Buchungen dieses Mietobjekts auswählen. Gegebenenfalls neu laden.");
  return ziele;
 }
 private static Buchung kopie(Buchung b){var n=new Buchung();n.setId(b.getId());n.setBuchungsnummer(b.getBuchungsnummer());n.setMietobjekt(b.getMietobjekt());n.setStatus(b.getStatus());n.setAnreise(b.getAnreise());n.setAbreise(b.getAbreise());n.setPufferVorStunden(b.getPufferVorStunden());n.setPufferNachStunden(b.getPufferNachStunden());return n;}
 private Vorschau plan(Mietobjekt o,Auftrag a,List<Buchung> alle){
  if(o.getPufferVersion()!=a.version())throw new ResponseStatusException(HttpStatus.CONFLICT,"Sperrzeit-Einstellungen wurden geändert. Bitte neu laden.");
  var ziele=auswahl(a,alle);var ids=ziele.stream().map(Buchung::getId).toList();
  var simulation=alle.stream().map(BuchungspufferService::kopie).toList();
  simulation.stream().filter(b->ids.contains(b.getId())).forEach(b->{b.setPufferVorStunden(a.vorStunden());b.setPufferNachStunden(a.nachStunden());});
  var konflikte=new TreeSet<String>();
  var stand=new ArrayList<String>();
  for(var b:simulation)if(ids.contains(b.getId())){var p=Buchungspuffer.pruefung(b,simulation);p.konflikte().stream().map(k->k.replace("dieser Buchung","Buchung "+b.getBuchungsnummer()).replace("die gewählte Buchung","Buchung "+b.getBuchungsnummer())).forEach(konflikte::add);stand.add(b.getId()+":"+b.getAbrechnungRevision()+":"+p.pruefsumme());}
  // Änderungen auch an nicht ausgewählten Buchungen machen eine Bestätigung ungültig.
  for(var b:alle)stand.add(b.getId()+":"+b.getAbrechnungRevision()+":"+b.getStatus()+":"+b.getAnreise()+":"+b.getAbreise()+":"+b.getPufferVorStunden()+":"+b.getPufferNachStunden());
  Collections.sort(stand);
  return new Vorschau(simulation.stream().filter(b->ids.contains(b.getId())).map(BuchungspufferService::zeile).toList(),List.copyOf(konflikte),VorlagenService.hash(o.getId()+"|"+a.version()+"|"+a.vorStunden()+"|"+a.nachStunden()+"|"+a.automatisch()+"|"+stand));
 }
 @Transactional(readOnly=true) public Vorschau vorschau(Long id,Auftrag a){return plan(objekt(id),a,alle(id));}
 public Ansicht speichern(Long id,Auftrag a){
  var o=objekte.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Mietobjekt nicht gefunden."));var alle=alle(id);var p=plan(o,a,alle);
  if(!Objects.equals(a.pruefsumme(),p.pruefsumme()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Bitte die aktuelle Vorschau und ihre Konflikte prüfen und bestätigen.");
  var ids=p.buchungen().stream().map(Buchungszeile::id).toList();
  for(var b:alle)if(ids.contains(b.getId())){b.setPufferVorStunden(a.vorStunden());b.setPufferNachStunden(a.nachStunden());b.setAbrechnungRevision(b.getAbrechnungRevision()+1);b.setPufferFreigabe(null);}
  // Die bestätigten Konflikte bleiben für unveränderte Bestandsbuchungen freigegeben.
  for(var b:alle)if(ids.contains(b.getId()))b.setPufferFreigabe(Buchungspuffer.pruefung(b,alle).pruefsumme());
  o.setPufferVorStunden(a.vorStunden());o.setPufferNachStunden(a.nachStunden());o.setPufferAutomatisch(a.automatisch());o.setPufferVersion(o.getPufferVersion()+1);buchungen.flush();objekte.flush();return get(id);
 }
 @Transactional(readOnly=true) public Buchungspuffer.Pruefung manuell(Long id,Long buchungId,BuchungDTO d){
  var o=objekt(id);var n=new Buchung();n.setMietobjekt(o);n.setStatus(Buchungsstatus.RESERVIERT);n.setId(buchungId);n.setBuchungsnummer("neu");
  if(buchungId!=null){var b=buchungen.findById(buchungId).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden."));if(!Objects.equals(b.getMietobjekt().getId(),id))throw new IllegalArgumentException("Mietobjekt stimmt nicht überein.");n=kopie(b);}
  n.setAnreise(d.getAnreise());n.setAbreise(d.isUnbefristet()?LocalDateTime.of(3000,12,31,14,0):d.getAbreise());
  if(n.getAnreise()==null||n.getAbreise()==null||!n.getAbreise().isAfter(n.getAnreise()))throw new IllegalArgumentException("Bitte einen gültigen Zeitraum eingeben.");
  Buchungspuffer.vorbereiten(n,d,buchungId==null);
  return Buchungspuffer.pruefung(n,alle(id));
 }
}
