package com.kcserver.vermietung.service;
import com.kcserver.core.util.PersonName;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.enumtype.*;
import com.kcserver.vermietung.repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.*;
@Service @Transactional
public class BuchungFinanzenService {
 private final BuchungRepository buchungen;
 private final BuchungFinanzbewegungRepository bewegungen;
 private final BuchungVerbrauchskostenRepository verbrauch;
 private final VerbrauchsabrechnungService verbrauchsabrechnungService;
 public BuchungFinanzenService(BuchungRepository b,BuchungFinanzbewegungRepository m,BuchungVerbrauchskostenRepository v,VerbrauchsabrechnungService va){buchungen=b;bewegungen=m;verbrauch=v;verbrauchsabrechnungService=va;}
 public List<BuchungFinanzenDTO> getAll(){
  return buchungen.findAll().stream()
   .map(b->Jahresmietlogik.automatisch(b)?aktualisiereJahresstatus(buchungen.findLockedById(b.getId()).orElseThrow()):toDto(b))
   .sorted(Comparator.comparing(BuchungFinanzenDTO::anreise,Comparator.nullsLast(Comparator.naturalOrder())).reversed())
   .toList();
 }
 public List<BuchungFinanzenDTO> getAll(boolean offeneZahlungen){
  if(!offeneZahlungen)return getAll();
  var jetzt=java.time.LocalDateTime.now(ZoneId.of("Europe/Berlin"));
  return buchungen.findByAbreiseLessThanEqual(jetzt).stream().filter(b->!b.isUnbefristet())
   .map(this::toDto).filter(f->f.zahlungssaldo().signum()!=0)
   .sorted(Comparator.comparing(BuchungFinanzenDTO::abreise,Comparator.nullsLast(Comparator.naturalOrder())))
   .toList();
 }
 public BuchungFinanzenDTO behandleKaution(Long id,KautionBehandlungSaveDTO dto){
  var b=buchungen.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden."));
  if(Zahlungsplan.ohneAbrechnung(b) || b.getBuchungsquelle()!=Buchungsquelle.DIREKT || !Set.of(Buchungsstatus.ABRECHENBAR,Buchungsstatus.ABGESCHLOSSEN).contains(b.getStatus()))
   throw new IllegalArgumentException("Kautionsbehandlung ist nur für abrechenbare oder abgeschlossene Direktbuchungen möglich.");
  if(dto.revision()==null || dto.revision()!=b.getAbrechnungRevision())throw new IllegalArgumentException("Die Abrechnung wurde geändert. Bitte neu laden.");
  var f=toDto(b);var paid=f.kautionGeleistet();
  var amount=dto.einbehaltBetrag();var reason=Objects.toString(dto.grund(),"").strip();
  if(dto.behandlung()==null || amount==null || amount.signum()<0 || amount.scale()>2 || amount.precision()-amount.scale()>10 || amount.compareTo(paid)>0)
   throw new IllegalArgumentException("Einbehalt muss zwischen 0 und der tatsächlich geleisteten Kaution liegen (höchstens zwei Nachkommastellen).");
  boolean hold=Set.of(KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN,KautionBehandlung.TEILWEISE_EINBEHALTEN).contains(dto.behandlung());
  if(reason.length()>10000 || hold && reason.isBlank())throw new IllegalArgumentException("Für einen Einbehalt ist eine Begründung erforderlich (höchstens 10000 Zeichen).");
  if(dto.behandlung()==KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN && amount.compareTo(paid)!=0)
   throw new IllegalArgumentException("Vollständiger Einbehalt muss der tatsächlich geleisteten Kaution entsprechen.");
  if(dto.behandlung()==KautionBehandlung.TEILWEISE_EINBEHALTEN && (amount.signum()<=0 || amount.compareTo(paid)>=0))
   throw new IllegalArgumentException("Teilweiser Einbehalt muss größer als 0 und kleiner als die geleistete Kaution sein.");
  if(!hold && amount.signum()!=0)throw new IllegalArgumentException("Ohne Einbehalt muss der Einbehaltbetrag 0 sein.");
  b.setKautionBehandlung(dto.behandlung());b.setKautionEinbehaltBetrag(amount.setScale(2,RoundingMode.HALF_UP));b.setKautionEinbehaltGrund(hold?reason:null);
  b.setAbrechnungRevision(b.getAbrechnungRevision()+1);
  return toDto(b);
 }
 private void pruefeVerrechnung(Buchung b){
  if(b.getKautionBehandlung()==KautionBehandlung.VOLLSTAENDIG_ZURUECKZAHLEN || b.getKautionBehandlung()==KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN)
   throw new IllegalArgumentException("Die gewählte Kautionsbehandlung erlaubt keine Verrechnung. Bitte zuerst die Behandlung ändern.");
 }
 public BuchungFinanzenDTO getById(Long id){
  return aktualisiereJahresstatus(buchungen.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden: "+id)));
 }
 public BuchungFinanzenDTO verrechneKaution(Long id,KautionsverrechnungDTO dto){
  var b=buchungen.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden: "+id));
  if(Zahlungsplan.ohneAbrechnung(b)) throw new IllegalArgumentException("Bei Ohne Abrechnung ist keine Kautionsverrechnung vorgesehen.");
  if(b.getBuchungsquelle()!=Buchungsquelle.DIREKT || (b.getStatus()!=Buchungsstatus.ABRECHENBAR && b.getStatus()!=Buchungsstatus.ABGESCHLOSSEN))
   throw new IllegalArgumentException("Kautionsverrechnung ist nur für abrechenbare oder abgeschlossene Direktbuchungen möglich.");
  pruefeVerrechnung(b);
  // Bestätigte Ablesungen werden nochmals gegen den aktuellen Datenstand geprüft.
  var snapshots=verbrauchsabrechnungService.berechneSnapshots(b,dto.ablesungen()==null?List.of():dto.ablesungen());
  var f=toDto(b,snapshots);
  BigDecimal kaution=saldo(f,Finanzkategorie.KAUTION);
  BigDecimal mietEingang=f.bewegungen().stream().filter(m->(m.kategorie()==Finanzkategorie.ANZAHLUNG||m.kategorie()==Finanzkategorie.MIETE)&&m.art()==Finanzbewegungsart.EINGANG).map(FinanzbewegungDTO::betrag).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal mietRueckzahlung=f.bewegungen().stream().filter(m->(m.kategorie()==Finanzkategorie.ANZAHLUNG||m.kategorie()==Finanzkategorie.MIETE)&&m.art()==Finanzbewegungsart.RUECKZAHLUNG).map(FinanzbewegungDTO::betrag).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal mietUeberzahlung=mietEingang.subtract(f.mieteSoll()).max(BigDecimal.ZERO);
  kaution=kaution.subtract(f.kautionEinbehalt()).subtract(mietRueckzahlung.subtract(mietUeberzahlung).max(BigDecimal.ZERO)).max(BigDecimal.ZERO);
  BigDecimal offen=f.nebenkostenSoll().subtract(saldo(f,Finanzkategorie.VERBRAUCHSKOSTEN)).max(BigDecimal.ZERO);
  BigDecimal maximal=kaution.min(offen).setScale(2,RoundingMode.HALF_UP);
  if(dto.betrag().compareTo(maximal)>0)throw new IllegalArgumentException("Höchstens "+maximal+" € können mit den aktuellen Nebenkosten (Verbrauchskosten, Extra-Reinigung und Entschädigungen) verrechnet werden. Bitte Werte neu laden.");
  saveMove(b,Finanzkategorie.KAUTION,Finanzbewegungsart.VERRECHNUNG,dto.betrag(),dto.datum(),"Verrechnung beim Buchungsabschluss");
  saveMove(b,Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.VERRECHNUNG,dto.betrag(),dto.datum(),"Verrechnung aus Kaution beim Buchungsabschluss");
  bewegungen.flush();
  return toDto(b,snapshots);
 }
 private BigDecimal saldo(BuchungFinanzenDTO f,Finanzkategorie k){
  return f.bewegungen().stream().filter(m->m.kategorie()==k).map(m->m.art()==Finanzbewegungsart.EINGANG?m.betrag():m.art()==Finanzbewegungsart.RUECKZAHLUNG||k==Finanzkategorie.KAUTION?m.betrag().negate():m.betrag()).reduce(BigDecimal.ZERO,BigDecimal::add);
 }
 public BuchungFinanzenDTO add(Long buchungId,FinanzbewegungSaveDTO dto){
  Buchung b=buchungen.findLockedById(buchungId).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden: "+buchungId));
  if(Zahlungsplan.ohneAbrechnung(b)) throw new IllegalArgumentException("Bei Ohne Abrechnung sind keine Zahlungsbewegungen vorgesehen.");
  if(b.getStatus()==Buchungsstatus.STORNIERT && b.getStornoEinbehalt()!=null && b.getStornoEinbehalt().signum()>0 && dto.art()==Finanzbewegungsart.RUECKZAHLUNG && dto.kategorie()!=Finanzkategorie.KAUTION)
   throw new IllegalArgumentException("Bei kurzfristiger Stornierung bleiben Mietzahlungen einbehalten. Eine gezahlte Kaution kann zurückgezahlt werden.");
  if(b.getBuchungsquelle()==Buchungsquelle.AIRBNB && (dto.kategorie()==Finanzkategorie.ANZAHLUNG || dto.kategorie()==Finanzkategorie.KAUTION)) throw new IllegalArgumentException("Airbnb-Buchungen haben keine Anzahlung und Kaution.");
  if(dto.art()==Finanzbewegungsart.VERRECHNUNG && dto.kategorie()!=Finanzkategorie.KAUTION) throw new IllegalArgumentException("Verrechnungen können nur von der Kaution ausgehen.");
  if(dto.art()==Finanzbewegungsart.VERRECHNUNG)pruefeVerrechnung(b);
  if(dto.art()==Finanzbewegungsart.RUECKZAHLUNG || dto.art()==Finanzbewegungsart.VERRECHNUNG) {
   BigDecimal verfuegbar=bewegungen.findByBuchungIdOrderByDatumAscIdAsc(buchungId).stream()
    .filter(m->m.getKategorie()==dto.kategorie())
    .map(m->m.getArt()==Finanzbewegungsart.EINGANG?m.getBetrag():m.getArt()==Finanzbewegungsart.RUECKZAHLUNG?m.getBetrag().negate():(dto.kategorie()==Finanzkategorie.VERBRAUCHSKOSTEN?m.getBetrag():m.getBetrag().negate()))
    .reduce(BigDecimal.ZERO,BigDecimal::add);
   if(b.getStatus()==Buchungsstatus.STORNIERT && dto.art()==Finanzbewegungsart.RUECKZAHLUNG && dto.kategorie()==Finanzkategorie.KAUTION)
    verfuegbar=Stornoberechnung.verbleibendeKaution(bewegungen.findByBuchungIdOrderByDatumAscIdAsc(buchungId).stream().map(Stornoberechnung::dto).toList());
   if(dto.kategorie()==Finanzkategorie.KAUTION && b.getKautionBehandlung()!=null)verfuegbar=verfuegbar.subtract(toDto(b).kautionEinbehalt()).max(BigDecimal.ZERO);
   if(dto.betrag().compareTo(verfuegbar)>0) throw new IllegalArgumentException("Der Betrag übersteigt den verfügbaren Betrag von "+verfuegbar+" €.");
  }
  if(b.getStatus()==Buchungsstatus.STORNIERT && dto.art()==Finanzbewegungsart.RUECKZAHLUNG && dto.kategorie()==Finanzkategorie.KAUTION){
   var history=bewegungen.findByBuchungIdOrderByDatumAscIdAsc(buchungId).stream().map(Stornoberechnung::dto).toList();
   b.setStornoEinbehalt(Stornoberechnung.aktuellerEinbehalt(b,history));
  }
  if(dto.art()==Finanzbewegungsart.EINGANG && Set.of(Finanzkategorie.MIETE,Finanzkategorie.VERBRAUCHSKOSTEN).contains(dto.kategorie())
    && !Set.of(Buchungsstatus.STORNIERT,Buchungsstatus.ABGELEHNT).contains(b.getStatus())) {
   var f=toDto(b);
   if(b.isUnbefristet() && Jahresmietlogik.automatisch(b))f=f.mitJahresstand(dto.datum().getYear(),true);
   var rentCategories=Set.of(Finanzkategorie.MIETE,Finanzkategorie.ANZAHLUNG);
   var rentIn=f.bewegungen().stream().filter(m->rentCategories.contains(m.kategorie()) && m.art()==Finanzbewegungsart.EINGANG).map(FinanzbewegungDTO::betrag).reduce(BigDecimal.ZERO,BigDecimal::add);
   var rentBack=f.bewegungen().stream().filter(m->rentCategories.contains(m.kategorie()) && m.art()==Finanzbewegungsart.RUECKZAHLUNG).map(FinanzbewegungDTO::betrag).reduce(BigDecimal.ZERO,BigDecimal::add);
   // Regular bookings can return deposits through the rent category. Match the existing balance rules.
   var countedRefund=f.abrechnungsjahr()!=null?rentBack:rentBack.min(rentIn.subtract(f.mieteSoll()).max(BigDecimal.ZERO));
   var rentPaid=rentIn.subtract(countedRefund).max(BigDecimal.ZERO);
   var openRent=f.mieteSoll().subtract(rentPaid).max(BigDecimal.ZERO);
   var amount=dto.betrag().setScale(2,RoundingMode.UNNECESSARY);
   var rentPart=amount.min(openRent);
   var remaining=amount.subtract(rentPart);
   if(remaining.signum()>0 && !f.verbrauchVorschauVollstaendig())
    throw new IllegalArgumentException("Die Nebenkosten sind noch unvollständig. Bitte zuerst die Verbrauchswerte prüfen, damit der Eingang korrekt aufgeteilt werden kann.");
   var openUtilities=f.nebenkostenSoll().subtract(saldo(f,Finanzkategorie.VERBRAUCHSKOSTEN)).max(BigDecimal.ZERO);
   var utilitiesPart=remaining.min(openUtilities);
   rentPart=rentPart.add(remaining.subtract(utilitiesPart));
   if(rentPart.signum()>0)saveMove(b,Finanzkategorie.MIETE,Finanzbewegungsart.EINGANG,rentPart,dto.datum(),dto.bemerkung());
   if(utilitiesPart.signum()>0)saveMove(b,Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.EINGANG,utilitiesPart,dto.datum(),dto.bemerkung());
  } else saveMove(b,dto.kategorie(),dto.art(),dto.betrag(),dto.datum(),dto.bemerkung());
  if(dto.art()==Finanzbewegungsart.VERRECHNUNG && dto.kategorie()==Finanzkategorie.KAUTION)
   saveMove(b,Finanzkategorie.VERBRAUCHSKOSTEN,Finanzbewegungsart.VERRECHNUNG,dto.betrag(),dto.datum(),"Verrechnung aus Kaution"+(dto.bemerkung()==null||dto.bemerkung().isBlank()?"":": "+dto.bemerkung()));
  bewegungen.flush();
  aktualisiereEinbehaltNachZahlung(b);
  return aktualisiereJahresstatus(b);
 }
 public BuchungFinanzenDTO entfernen(Long id,List<Long> ids){
  var b=buchungen.findLockedById(id).orElseThrow(()->new IllegalArgumentException("Buchung nicht gefunden."));
  if(ids==null || ids.isEmpty() || ids.size()>500 || new HashSet<>(ids).size()!=ids.size())throw new IllegalArgumentException("Bitte gültige Zahlungen auswählen.");
  var alle=bewegungen.findByBuchungIdOrderByDatumAscIdAsc(id);
  var auswahl=alle.stream().filter(m->ids.contains(m.getId())).toList();
  if(auswahl.size()!=ids.size())throw new IllegalArgumentException("Eine Zahlung gehört nicht zur Buchung oder wurde bereits gelöscht. Bitte neu laden.");
  var transfer=new HashMap<LocalDate,BigDecimal>();
  for(var m:auswahl)if(m.getArt()==Finanzbewegungsart.VERRECHNUNG)
   transfer.merge(m.getDatum(),m.getKategorie()==Finanzkategorie.KAUTION?m.getBetrag().negate():m.getBetrag(),BigDecimal::add);
  if(transfer.values().stream().anyMatch(v->v.signum()!=0))throw new IllegalArgumentException("Bitte beide Positionen einer Kautionsverrechnung gemeinsam auswählen.");
  bewegungen.deleteAll(auswahl);bewegungen.flush();b.setAbrechnungRevision(b.getAbrechnungRevision()+1);
  aktualisiereEinbehaltNachZahlung(b);
  return aktualisiereJahresstatus(b);
 }
 private void aktualisiereEinbehaltNachZahlung(Buchung b){
  if(b.getKautionBehandlung()!=KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN && b.getKautionBehandlung()!=KautionBehandlung.TEILWEISE_EINBEHALTEN)return;
  var paid=bewegungen.findByBuchungIdOrderByDatumAscIdAsc(b.getId()).stream()
   .filter(m->m.getKategorie()==Finanzkategorie.KAUTION && m.getArt()==Finanzbewegungsart.EINGANG)
   .map(BuchungFinanzbewegung::getBetrag).reduce(BigDecimal.ZERO,BigDecimal::add).setScale(2,RoundingMode.HALF_UP);
  if(b.getKautionBehandlung()==KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN)b.setKautionEinbehaltBetrag(paid);
  else if(zero(b.getKautionEinbehaltBetrag()).compareTo(paid)>=0)throw new IllegalArgumentException("Bitte zuerst den teilweisen Einbehalt an die geänderte Kautionszahlung anpassen.");
 }
 private void saveMove(Buchung b,Finanzkategorie k,Finanzbewegungsart a,BigDecimal amount,LocalDate date,String note){
  BuchungFinanzbewegung m=new BuchungFinanzbewegung(); m.setBuchung(b);m.setKategorie(k);m.setArt(a);m.setBetrag(amount.setScale(2,RoundingMode.HALF_UP));m.setDatum(date);m.setBemerkung(note);bewegungen.save(m);b.setAbrechnungRevision(b.getAbrechnungRevision()+1);
 }
 public BuchungFinanzenDTO aktualisiereJahresstatus(Buchung b){return aktualisiereJahresstatus(b,LocalDate.now(ZoneId.of("Europe/Berlin")));}
 BuchungFinanzenDTO aktualisiereJahresstatus(Buchung b,LocalDate heute){
  var f=toDto(b,null,heute);var ziel=Jahresmietlogik.status(b,f,heute);
  if(ziel!=b.getStatus())b.setStatus(ziel);
  return f.mitStatus(b.getStatus().name());
 }
 public BuchungFinanzenDTO toDto(Buchung b){return toDto(b,null);}
 public BuchungFinanzenDTO toDto(Buchung b,List<BuchungVerbrauchskosten> berechneteSnapshots){return toDto(b,berechneteSnapshots,LocalDate.now(ZoneId.of("Europe/Berlin")));}
 private BuchungFinanzenDTO toDto(Buchung b,List<BuchungVerbrauchskosten> berechneteSnapshots,LocalDate heute){
  List<MietkostenPositionDTO> mietkosten=b.getMietbereiche().stream().map(p->{
   BigDecimal einzelpreis=(Zahlungsplan.ohneAbrechnung(b)?BigDecimal.ZERO:zero(p.getVereinbarterPreis())).setScale(2,RoundingMode.HALF_UP);
   BigDecimal gesamt=BuchungPreiskalkulation.preis(p);
   return new MietkostenPositionDTO(p.getMietbereich().getBezeichnung(),p.getAnzahl(),einzelpreis,gesamt,BuchungPreiskalkulation.einheiten(p),p.getBerechnungsart()==null?null:p.getBerechnungsart().name());
  }).toList();
  BigDecimal brutto=mietkosten.stream().map(MietkostenPositionDTO::gesamtbetrag).reduce(BigDecimal.ZERO,BigDecimal::add);
  BigDecimal mietrabatt=BuchungPreiskalkulation.rabatt(b).min(brutto).setScale(2,RoundingMode.HALF_UP);
  BigDecimal rent=brutto.subtract(mietrabatt).max(BigDecimal.ZERO).setScale(2,RoundingMode.HALF_UP);
  List<BuchungVerbrauchskosten> snapshots=berechneteSnapshots!=null?berechneteSnapshots:verbrauch.findByBuchungIdOrderByIdAsc(b.getId());
  BigDecimal utilities;
  boolean verbrauchVorschauVollstaendig=true;
  if(Zahlungsplan.ohneAbrechnung(b) || b.isVerbrauchskostenErlassen()){
   utilities=BigDecimal.ZERO;
  } else if(berechneteSnapshots!=null || !snapshots.isEmpty()){
   utilities=snapshots.stream().map(BuchungVerbrauchskosten::getKosten).reduce(BigDecimal.ZERO,BigDecimal::add);
  } else if(b.getBuchungsquelle()==Buchungsquelle.DIREKT && b.getStatus()==Buchungsstatus.ABRECHENBAR){
   List<VerbrauchskostenVorschauDTO> vorschau=verbrauchsabrechnungService.berechneVorschau(b);
   verbrauchVorschauVollstaendig=vorschau.stream().allMatch(VerbrauchskostenVorschauDTO::erfolgreich);
   utilities=verbrauchVorschauVollstaendig
    ? vorschau.stream().map(VerbrauchskostenVorschauDTO::kosten).filter(Objects::nonNull).reduce(BigDecimal.ZERO,BigDecimal::add)
    : BigDecimal.ZERO;
  } else {
   utilities=BigDecimal.ZERO;
  }
  List<FinanzbewegungDTO> history=bewegungen.findByBuchungIdOrderByDatumAscIdAsc(b.getId()).stream().map(m->new FinanzbewegungDTO(m.getId(),m.getKategorie(),m.getArt(),m.getBetrag(),m.getDatum(),m.getBemerkung())).toList();
  var result=new BuchungFinanzenDTO(b.getId(),b.getBuchungsnummer(),PersonName.givenFirst(b.getMieter().getName(), b.getMieter().getVorname()),b.getMietobjekt().getBezeichnung(),b.getBuchungsquelle(),b.getStatus().name(),b.getAnreise()==null?null:b.getAnreise().toLocalDate(),b.getAbreise()==null?null:b.getAbreise().toLocalDate(),b.isUnbefristet(),!Zahlungsplan.ohneAbrechnung(b)&&b.getBuchungsquelle()==Buchungsquelle.DIREKT?zero(b.getAnzahlungBetrag()):BigDecimal.ZERO,!Zahlungsplan.ohneAbrechnung(b)&&b.getBuchungsquelle()==Buchungsquelle.DIREKT?zero(b.getKautionBetrag()):BigDecimal.ZERO,mietkosten,mietrabatt,rent,utilities,verbrauchVorschauVollstaendig,history,EntschaedigungPositionService.rows(b),EntschaedigungPositionService.sum(b),Stornoberechnung.aktuellerEinbehalt(b,history),b.getMietobjekt().getId());
  result=result.mitKautionsabrechnung(new KautionsabrechnungDTO(b.getKautionBehandlung(),zero(b.getKautionEinbehaltBetrag()),b.getKautionEinbehaltGrund(),b.getAbrechnungRevision()));
  result=result.mitExtraReinigung(Zahlungsplan.ohneAbrechnung(b)?null:b.getExtraReinigungBetrag());
  if(Jahresmietlogik.jahresmiete(b)&&!Set.of(Buchungsstatus.ANFRAGE,Buchungsstatus.ABGELEHNT,Buchungsstatus.STORNIERT).contains(b.getStatus()))
   return result.mitJahresstand(b.getMietjahr()==null?heute.getYear():b.getMietjahr(),b.isUnbefristet());
  return result;
 }
 private BigDecimal zero(BigDecimal x){return x==null?BigDecimal.ZERO:x;}
}
