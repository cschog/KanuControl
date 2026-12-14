package com.kcserver.vermietung.dto;
import com.kcserver.vermietung.enumtype.Buchungsquelle;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
public record BuchungFinanzenDTO(Long buchungId, String buchungsnummer, String mieter, String mietobjekt, Buchungsquelle buchungsquelle, String buchungsstatus, LocalDate anreise, LocalDate abreise, boolean unbefristet, BigDecimal anzahlungSoll, BigDecimal kautionSoll, List<MietkostenPositionDTO> mietkosten, BigDecimal mietrabatt, BigDecimal mieteSoll, BigDecimal verbrauchSoll, boolean verbrauchVorschauVollstaendig, List<FinanzbewegungDTO> bewegungen,List<EntschaedigungPositionDTO> entschaedigungen,BigDecimal entschaedigungSoll,BigDecimal stornoEinbehalt,Long mietobjektId,Integer abrechnungsjahr,List<FinanzbewegungDTO> zahlungshistorie,BigDecimal extraReinigungBetrag,KautionsabrechnungDTO kautionsabrechnung) {
 public BuchungFinanzenDTO(Long buchungId, String buchungsnummer, String mieter, String mietobjekt, Buchungsquelle buchungsquelle, String buchungsstatus, LocalDate anreise, LocalDate abreise, boolean unbefristet, BigDecimal anzahlungSoll, BigDecimal kautionSoll, List<MietkostenPositionDTO> mietkosten, BigDecimal mietrabatt, BigDecimal mieteSoll, BigDecimal verbrauchSoll, boolean verbrauchVorschauVollstaendig, List<FinanzbewegungDTO> bewegungen,List<EntschaedigungPositionDTO> entschaedigungen,BigDecimal entschaedigungSoll,BigDecimal stornoEinbehalt,Long mietobjektId,Integer abrechnungsjahr,List<FinanzbewegungDTO> zahlungshistorie,BigDecimal extraReinigungBetrag) {this(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,mietobjektId,abrechnungsjahr,zahlungshistorie,extraReinigungBetrag,null);}
 public BuchungFinanzenDTO(Long buchungId, String buchungsnummer, String mieter, String mietobjekt, Buchungsquelle buchungsquelle, String buchungsstatus, LocalDate anreise, LocalDate abreise, boolean unbefristet, BigDecimal anzahlungSoll, BigDecimal kautionSoll, List<MietkostenPositionDTO> mietkosten, BigDecimal mietrabatt, BigDecimal mieteSoll, BigDecimal verbrauchSoll, boolean verbrauchVorschauVollstaendig, List<FinanzbewegungDTO> bewegungen,List<EntschaedigungPositionDTO> entschaedigungen,BigDecimal entschaedigungSoll,BigDecimal stornoEinbehalt,Long mietobjektId,Integer abrechnungsjahr,List<FinanzbewegungDTO> zahlungshistorie) {this(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,mietobjektId,abrechnungsjahr,zahlungshistorie,null);}
 public BuchungFinanzenDTO(Long buchungId, String buchungsnummer, String mieter, String mietobjekt, Buchungsquelle buchungsquelle, String buchungsstatus, LocalDate anreise, LocalDate abreise, boolean unbefristet, BigDecimal anzahlungSoll, BigDecimal kautionSoll, List<MietkostenPositionDTO> mietkosten, BigDecimal mietrabatt, BigDecimal mieteSoll, BigDecimal verbrauchSoll, boolean verbrauchVorschauVollstaendig, List<FinanzbewegungDTO> bewegungen,List<EntschaedigungPositionDTO> entschaedigungen,BigDecimal entschaedigungSoll,BigDecimal stornoEinbehalt,Long mietobjektId) {this(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,mietobjektId,null,null);}
 public BuchungFinanzenDTO(Long buchungId, String buchungsnummer, String mieter, String mietobjekt, Buchungsquelle buchungsquelle, String buchungsstatus, LocalDate anreise, LocalDate abreise, boolean unbefristet, BigDecimal anzahlungSoll, BigDecimal kautionSoll, List<MietkostenPositionDTO> mietkosten, BigDecimal mietrabatt, BigDecimal mieteSoll, BigDecimal verbrauchSoll, boolean verbrauchVorschauVollstaendig, List<FinanzbewegungDTO> bewegungen,List<EntschaedigungPositionDTO> entschaedigungen,BigDecimal entschaedigungSoll,BigDecimal stornoEinbehalt) {this(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,null);}
 public BuchungFinanzenDTO(Long buchungId, String buchungsnummer, String mieter, String mietobjekt, Buchungsquelle buchungsquelle, String buchungsstatus, LocalDate anreise, LocalDate abreise, boolean unbefristet, BigDecimal anzahlungSoll, BigDecimal kautionSoll, List<MietkostenPositionDTO> mietkosten, BigDecimal mietrabatt, BigDecimal mieteSoll, BigDecimal verbrauchSoll, boolean verbrauchVorschauVollstaendig, List<FinanzbewegungDTO> bewegungen,List<EntschaedigungPositionDTO> entschaedigungen,BigDecimal entschaedigungSoll){this(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,BigDecimal.ZERO);}
 public record Jahressaldo(int jahr, BigDecimal saldo) {}
 @com.fasterxml.jackson.annotation.JsonProperty public List<Jahressaldo> offeneJahressalden(){
  return offeneJahressalden(LocalDate.now(java.time.ZoneId.of("Europe/Berlin")));
 }
 /** Independent annual balances; no transfer, netting across years, or future rent demands. */
 public List<Jahressaldo> offeneJahressalden(LocalDate stand){
  if(abrechnungsjahr==null||anreise==null||buchungsstatus==null
    ||java.util.Set.of("ANFRAGE","ABGELEHNT","STORNIERT").contains(buchungsstatus))return List.of();
  if(!unbefristet)return saldo().signum()==0?List.of():List.of(new Jahressaldo(abrechnungsjahr,saldo()));
  var result=new java.util.ArrayList<Jahressaldo>();
  for(int jahr=Math.max(1900,anreise.getYear());jahr<=stand.getYear();jahr++){
   var offen=mitJahresstand(jahr,true).saldo();
   if(offen.signum()!=0)result.add(new Jahressaldo(jahr,offen));
  }
  return List.copyOf(result);
 }
 public BuchungFinanzenDTO mitExtraReinigung(BigDecimal betrag){return new BuchungFinanzenDTO(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,mietobjektId,abrechnungsjahr,zahlungshistorie,betrag,kautionsabrechnung);}
 public BuchungFinanzenDTO mitStatus(String status){return new BuchungFinanzenDTO(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,status,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,mietobjektId,abrechnungsjahr,zahlungshistorie,extraReinigungBetrag,kautionsabrechnung);}
 public BuchungFinanzenDTO mitJahresstand(int jahr,boolean laufend){
  var history=zahlungshistorie==null?bewegungen:zahlungshistorie;
  var relevant=laufend?history.stream().filter(m->m.datum()!=null&&m.datum().getYear()==jahr)
   .filter(m->m.kategorie()==com.kcserver.vermietung.enumtype.Finanzkategorie.MIETE||m.kategorie()==com.kcserver.vermietung.enumtype.Finanzkategorie.ANZAHLUNG).toList():bewegungen;
  return new BuchungFinanzenDTO(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,
   laufend?BigDecimal.ZERO:anzahlungSoll,laufend?BigDecimal.ZERO:kautionSoll,mietkosten,mietrabatt,mieteSoll,laufend?BigDecimal.ZERO:verbrauchSoll,
   verbrauchVorschauVollstaendig,relevant,laufend?List.of():entschaedigungen,laufend?BigDecimal.ZERO:entschaedigungSoll,stornoEinbehalt,mietobjektId,jahr,history,laufend?null:extraReinigungBetrag,laufend?null:kautionsabrechnung);
 }
 public BuchungFinanzenDTO mitKautionsabrechnung(KautionsabrechnungDTO k){return new BuchungFinanzenDTO(buchungId,buchungsnummer,mieter,mietobjekt,buchungsquelle,buchungsstatus,anreise,abreise,unbefristet,anzahlungSoll,kautionSoll,mietkosten,mietrabatt,mieteSoll,verbrauchSoll,verbrauchVorschauVollstaendig,bewegungen,entschaedigungen,entschaedigungSoll,stornoEinbehalt,mietobjektId,abrechnungsjahr,zahlungshistorie,extraReinigungBetrag,k);}
 @com.fasterxml.jackson.annotation.JsonProperty public BigDecimal kautionGeleistet(){return sum(java.util.Set.of(com.kcserver.vermietung.enumtype.Finanzkategorie.KAUTION),com.kcserver.vermietung.enumtype.Finanzbewegungsart.EINGANG).setScale(2,java.math.RoundingMode.HALF_UP);}
 @com.fasterxml.jackson.annotation.JsonProperty public BigDecimal kautionEinbehalt(){
  if(kautionsabrechnung==null || kautionsabrechnung.behandlung()==null)return BigDecimal.ZERO.setScale(2);
  return (kautionsabrechnung.behandlung()==com.kcserver.vermietung.enumtype.KautionBehandlung.VOLLSTAENDIG_EINBEHALTEN?kautionGeleistet():kautionsabrechnung.einbehaltBetrag()).setScale(2,java.math.RoundingMode.HALF_UP);
 }
 /** Actual cash balance: internal paired transfers never create another payment. */
 @com.fasterxml.jackson.annotation.JsonProperty public BigDecimal zahlungssaldo(){
  BigDecimal kosten="STORNIERT".equals(buchungsstatus)?(stornoEinbehalt==null?BigDecimal.ZERO:stornoEinbehalt):java.util.Set.of("ANFRAGE","ABGELEHNT").contains(buchungsstatus)?BigDecimal.ZERO:abrechnungGesamt();
  return kosten.add(kautionEinbehalt()).subtract(bewegungen.stream().map(m->switch(m.art()){case EINGANG -> m.betrag();case RUECKZAHLUNG -> m.betrag().negate();case VERRECHNUNG -> BigDecimal.ZERO;}).reduce(BigDecimal.ZERO,BigDecimal::add)).setScale(2,java.math.RoundingMode.HALF_UP);
 }
 public boolean hatOffeneZahlungen(LocalDate heute){return !unbefristet && abreise!=null && !abreise.isAfter(heute) && zahlungssaldo().signum()!=0;}
 @com.fasterxml.jackson.annotation.JsonProperty public String zahlungsstatus(){
  var richtung=zahlungssaldo().signum();
  if(richtung==0)return "Ausgeglichen";
  boolean teilweise=bewegungen.stream().anyMatch(m->richtung<0?m.art()==com.kcserver.vermietung.enumtype.Finanzbewegungsart.RUECKZAHLUNG:m.art()==com.kcserver.vermietung.enumtype.Finanzbewegungsart.EINGANG);
  return teilweise?"Teilweise bezahlt":"Offen";
 }
 private BigDecimal sum(java.util.Set<com.kcserver.vermietung.enumtype.Finanzkategorie> cats,com.kcserver.vermietung.enumtype.Finanzbewegungsart art){return bewegungen.stream().filter(m->cats.contains(m.kategorie())&&m.art()==art).map(FinanzbewegungDTO::betrag).reduce(BigDecimal.ZERO,BigDecimal::add);}
 @com.fasterxml.jackson.annotation.JsonProperty public BigDecimal saldo(){
  if(kautionsabrechnung!=null && kautionsabrechnung.behandlung()!=null)return zahlungssaldo();
  if("STORNIERT".equals(buchungsstatus))return (stornoEinbehalt==null?BigDecimal.ZERO:stornoEinbehalt).subtract(bewegungen.stream().map(m->switch(m.art()){case EINGANG -> m.betrag();case RUECKZAHLUNG -> m.betrag().negate();case VERRECHNUNG -> BigDecimal.ZERO;}).reduce(BigDecimal.ZERO,BigDecimal::add)).setScale(2);
  var rent=java.util.Set.of(com.kcserver.vermietung.enumtype.Finanzkategorie.MIETE,com.kcserver.vermietung.enumtype.Finanzkategorie.ANZAHLUNG);
  var caution=java.util.Set.of(com.kcserver.vermietung.enumtype.Finanzkategorie.KAUTION);var utility=java.util.Set.of(com.kcserver.vermietung.enumtype.Finanzkategorie.VERBRAUCHSKOSTEN);
  var incoming=com.kcserver.vermietung.enumtype.Finanzbewegungsart.EINGANG;var refund=com.kcserver.vermietung.enumtype.Finanzbewegungsart.RUECKZAHLUNG;var offset=com.kcserver.vermietung.enumtype.Finanzbewegungsart.VERRECHNUNG;
  boolean due=!java.util.Set.of("ANFRAGE","STORNIERT","ABGELEHNT").contains(buchungsstatus);
  var r=due?mieteSoll:BigDecimal.ZERO;var u=due?nebenkostenSoll():BigDecimal.ZERO;var c=due?kautionSoll:BigDecimal.ZERO;
  var rentIn=sum(rent,incoming);var rentRefund=sum(rent,refund);var over=rentIn.subtract(r).max(BigDecimal.ZERO);
  var rentPaid=rentIn.subtract(rentRefund.min(over)).max(BigDecimal.ZERO);
  var cautionIn=sum(caution,incoming);var cautionBack=cautionIn.subtract(sum(caution,refund)).subtract(sum(caution,offset)).subtract(rentRefund.subtract(over).max(BigDecimal.ZERO)).max(BigDecimal.ZERO);
  var utilityPaid=sum(utility,incoming).subtract(sum(utility,refund)).add(sum(utility,offset));
  if(abrechnungsjahr!=null){
   var jahresKaution=cautionIn.subtract(sum(caution,refund)).subtract(sum(caution,offset)).max(BigDecimal.ZERO);
   return r.subtract(rentIn.subtract(rentRefund)).add(u.subtract(utilityPaid)).add(c.subtract(cautionIn).max(BigDecimal.ZERO)).subtract(jahresKaution).setScale(2);
  }
  return r.subtract(rentPaid).max(BigDecimal.ZERO).add(u.subtract(utilityPaid).max(BigDecimal.ZERO)).add(c.subtract(cautionIn).max(BigDecimal.ZERO)).subtract(cautionBack).subtract(rentPaid.subtract(r).max(BigDecimal.ZERO)).subtract(utilityPaid.subtract(u).max(BigDecimal.ZERO)).setScale(2);
 }
 @com.fasterxml.jackson.annotation.JsonProperty public BigDecimal nebenkostenSoll(){return verbrauchSoll.add(entschaedigungSoll).add(extraReinigungBetrag==null?BigDecimal.ZERO:extraReinigungBetrag);}
 @com.fasterxml.jackson.annotation.JsonProperty public BigDecimal abrechnungGesamt(){return mieteSoll.add(nebenkostenSoll());}
}
