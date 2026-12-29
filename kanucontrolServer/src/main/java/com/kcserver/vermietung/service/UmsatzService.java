package com.kcserver.vermietung.service;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import jakarta.mail.internet.InternetAddress;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;
import java.util.stream.Collectors;

@Service @RequiredArgsConstructor @Transactional(readOnly=true)
public class UmsatzService {
 private final UmsatzEinstellungRepository einstellungen;
 private final UmsatzPlanungRepository planungen;
 private final UmsatzZusatzRepository zusatz;
 private final BuchungRepository buchungen;
 private final BuchungFinanzbewegungRepository bewegungen;
 private final BuchungVerbrauchskostenRepository snapshots;
 private final VerbrauchsabrechnungService verbrauchsabrechnung;
 private final VerbrauchskostenRepository verbrauchskosten;
 private final VermietungAbrechnungRepository dokumente;
 private final MietverhaeltnisRepository vertraege;
 public static LocalDate heute(){return LocalDate.now(ZoneId.of("Europe/Berlin"));}
 public static void jahr(int j){if(j<2000||j>2100)throw invalid("Jahr muss zwischen 2000 und 2100 liegen.");}
 private static ResponseStatusException invalid(String text){return new ResponseStatusException(HttpStatus.BAD_REQUEST,text);}
 public UmsatzDTO get(int j){jahr(j);return get(j,einstellungen.findById(1).orElseThrow());}
 public UmsatzDTO get(int j,UmsatzEinstellung config){
  return UmsatzBerechnung.ausJahresfinanzen(finanzen(j),config);
 }
 public JahresfinanzenDTO finanzen(int j){
  jahr(j);var bs=buchungen.findAll();
  var history=snapshots.findAll();
  var snaps=history.stream().collect(Collectors.groupingBy(s->s.getBuchung().getId()));
  Map<Long,UmsatzBerechnung.Verbrauch> costs=new HashMap<>();
  var tariffs=verbrauchskosten.findAll();
  for(var b:bs){
   boolean finalisiert=b.getStatus()==Buchungsstatus.ABGESCHLOSSEN;
   var saved=snaps.getOrDefault(b.getId(),List.of());
   if(!saved.isEmpty()||finalisiert){costs.put(b.getId(),new UmsatzBerechnung.Verbrauch(saved.stream().map(BuchungVerbrauchskosten::getKosten).reduce(BigDecimal.ZERO,BigDecimal::add),true,finalisiert));continue;}
   String arten=b.getVerbrauchsarten();
   if(Zahlungsplan.ohneAbrechnung(b)||b.getBuchungsquelle()==Buchungsquelle.AIRBNB||arten!=null&&arten.isBlank()){
    costs.put(b.getId(),new UmsatzBerechnung.Verbrauch(BigDecimal.ZERO,true,false));continue;
   }
   if(!Set.of(Buchungsstatus.RESERVIERT,Buchungsstatus.BESTAETIGT,Buchungsstatus.ABRECHENBAR).contains(b.getStatus()))continue;
   if(b.getAbreise()!=null&&b.getAbreise().toLocalDate().isAfter(heute())){
    costs.put(b.getId(),UmsatzVerbrauchschaetzung.berechne(b,tariffs,history,List.of(),heute()));continue;
   }
   try{
    var preview=verbrauchsabrechnung.berechneVorschau(b);
    if(preview.stream().allMatch(VerbrauchskostenVorschauDTO::erfolgreich))
     costs.put(b.getId(),new UmsatzBerechnung.Verbrauch(preview.stream().map(VerbrauchskostenVorschauDTO::kosten).filter(Objects::nonNull).reduce(BigDecimal.ZERO,BigDecimal::add),true,false));
    else costs.put(b.getId(),UmsatzVerbrauchschaetzung.berechne(b,tariffs,history,preview,heute()));
   }catch(IllegalArgumentException ex){costs.put(b.getId(),UmsatzVerbrauchschaetzung.berechne(b,tariffs,history,List.of(),heute()));}
  }
  return VermietungJahresberechnung.calculate(j,heute(),bs,bewegungen.findAll(),costs,planungen.findAll(),zusatz.findAll(),dokumente.findForUmsatz(),vertraege.findAll());
 }
 public UmsatzEinstellungDTO einstellung(){return dto(einstellungen.findById(1).orElseThrow());}
 private UmsatzEinstellungDTO dto(UmsatzEinstellung e){return new UmsatzEinstellungDTO(e.getGelb(),e.getRot(),e.getMaximum(),e.isWarnmails(),e.getEmpfaenger(),e.getCc(),e.getVersion());}
 @Transactional public UmsatzEinstellungDTO save(UmsatzEinstellungDTO d){
  if(d.gelb().compareTo(d.rot())>=0||d.rot().compareTo(d.maximum())>=0)throw invalid("Es muss 0 < GELB < ROT < maximale Jahresumsatzgrenze gelten.");
  adressen(d.empfaenger());adressen(d.cc());if(d.warnmails()&&d.empfaenger().isBlank())throw invalid("Für Warnmails ist mindestens ein Empfänger erforderlich.");
  var e=einstellungen.lock();if(e.getVersion()!=d.version())throw new ResponseStatusException(HttpStatus.CONFLICT,"Einstellungen wurden geändert. Bitte neu laden.");
  e.setGelb(d.gelb());e.setRot(d.rot());e.setMaximum(d.maximum());e.setWarnmails(d.warnmails());e.setEmpfaenger(d.empfaenger().strip());e.setCc(d.cc().strip());
  einstellungen.flush();return dto(e);
 }
 public static String[] adressen(String value){
  if(value==null||value.isBlank())return new String[0];
  if(value.contains("\r")||value.contains("\n"))throw invalid("E-Mail-Adressen dürfen keine Zeilenumbrüche enthalten.");
  var parts=value.split("[,;]",-1);if(parts.length>50)throw invalid("Höchstens 50 Empfänger je Feld.");
  try{for(int i=0;i<parts.length;i++){parts[i]=parts[i].strip();var address=new InternetAddress(parts[i],true);address.validate();if(address.isGroup()||!parts[i].equals(address.getAddress()))throw new IllegalArgumentException();}}
  catch(Exception ex){throw invalid("Bitte gültige einzelne E-Mail-Adressen, durch Komma oder Semikolon getrennt, eingeben.");}return parts;
 }
 private int planjahr(Buchung b,int j){return Jahresmietlogik.jahresmiete(b)&&b.isUnbefristet()?j:0;}
 public UmsatzPlanungDTO plan(Long id,int j){jahr(j);var b=buchungen.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));var p=planungen.findByBuchungIdAndJahr(id,planjahr(b,j)).orElseGet(UmsatzPlanung::new);return new UmsatzPlanungDTO(p.getAnzahlung(),p.getMiete(),p.getNebenkosten(),p.getVerbrauchSchaetzung(),p.getHinweis());}
 @Transactional public UmsatzPlanungDTO savePlan(Long id,int j,UmsatzPlanungDTO d){
  jahr(j);var b=buchungen.findLockedById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  for(var date:Arrays.asList(d.anzahlung(),d.miete(),d.nebenkosten()))if(date!=null)jahr(date.getYear());
  var p=planungen.findByBuchungIdAndJahr(id,planjahr(b,j)).orElseGet(UmsatzPlanung::new);
  p.setBuchungId(id);p.setJahr(planjahr(b,j));p.setAnzahlung(d.anzahlung());p.setMiete(d.miete());p.setNebenkosten(d.nebenkosten());p.setVerbrauchSchaetzung(d.verbrauchSchaetzung());p.setHinweis(d.hinweis());planungen.save(p);return d;
 }
 public List<UmsatzZusatz> zusatz(){return zusatz.findAll();}
 @Transactional public UmsatzZusatz saveZusatz(Long id,UmsatzZusatzDTO d){
  jahr(d.datum().getYear());if(d.vereinnahmt()&&(d.datum().isAfter(heute())||d.geschaetzt()))throw invalid("Vereinnahmte Beträge dürfen weder zukünftig noch geschätzt sein.");
  var z=id==null?new UmsatzZusatz():zusatz.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));
  z.setBezeichnung(d.bezeichnung().strip());z.setDatum(d.datum());z.setBetrag(d.betrag());z.setVereinnahmt(d.vereinnahmt());z.setGeschaetzt(d.geschaetzt());z.setQuelle(d.quelle().strip());z.setMietobjekt(d.mietobjekt());z.setMietbereich(d.mietbereich());return zusatz.save(z);
 }
 @Transactional public void deleteZusatz(Long id){var z=zusatz.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND));zusatz.delete(z);}
 /** Include actual payment years, anticipated cash years, previous warning states and explicit plans. */
 public Set<Integer> jahre(){
  var years=new TreeSet<Integer>();years.add(heute().getYear());years.add(heute().getYear()+1);
  for(var b:buchungen.findAll()){
   if(b.getAnreise()!=null){years.add(b.getAnreise().getYear());years.add(b.getAnreise().minusDays(7).getYear());}
   if(b.getAbreise()!=null&&!b.isUnbefristet())years.add(b.getAbreise().plusDays(14).getYear());
   if(b.getCreatedAt()!=null)years.add(b.getCreatedAt().atZone(ZoneId.of("Europe/Berlin")).getYear());
   if(b.getReservierungMailGesendetAm()!=null)years.add(b.getReservierungMailGesendetAm().atZone(ZoneId.of("Europe/Berlin")).getYear());
  }
  dokumente.findForUmsatz().stream().map(UmsatzAbrechnungDTO::jahr).filter(Objects::nonNull).forEach(years::add);
  bewegungen.findAll().forEach(m->years.add(m.getDatum().getYear()));zusatz.findAll().forEach(z->years.add(z.getDatum().getYear()));
  for(var p:planungen.findAll()){if(p.getJahr()!=0)years.add(p.getJahr());for(var date:Arrays.asList(p.getAnzahlung(),p.getMiete(),p.getNebenkosten()))if(date!=null)years.add(date.getYear());}
  years.removeIf(y->y<2000||y>2100);return years;
 }
}
