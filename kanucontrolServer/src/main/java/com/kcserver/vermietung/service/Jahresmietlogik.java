package com.kcserver.vermietung.service;
import com.kcserver.vermietung.entity.Buchung;
import com.kcserver.vermietung.dto.BuchungFinanzenDTO;
import com.kcserver.vermietung.enumtype.*;
import java.time.LocalDate;
import java.util.Set;
/** Annual payment completion does not end the tenancy or release its capacity. */
public final class Jahresmietlogik {
 private Jahresmietlogik() {}
 public static boolean jahresmiete(Buchung b){
  return b.getBuchungsquelle()==Buchungsquelle.DIREKT&&!Zahlungsplan.ohneAbrechnung(b)
   &&(b.isUnbefristet()||b.getMietjahr()!=null)&&!b.getMietbereiche().isEmpty()
   &&b.getMietbereiche().stream().allMatch(p->p.getBerechnungsart()==Berechnungsart.GANZJAEHRIG);
 }
 public static boolean automatisch(Buchung b){
  String arten=b.getVerbrauchsarten()!=null?b.getVerbrauchsarten():b.getMietobjekt()==null?"":b.getMietobjekt().getVerbrauchsarten();
  return jahresmiete(b)&&(b.isUnbefristet()||arten==null||arten.isBlank());
 }
 public static Buchungsstatus status(Buchung b,BuchungFinanzenDTO f,LocalDate heute){
  if(!automatisch(b)||!Set.of(Buchungsstatus.RESERVIERT,Buchungsstatus.BESTAETIGT,Buchungsstatus.ABRECHENBAR,Buchungsstatus.ABGESCHLOSSEN).contains(b.getStatus())
      ||b.getAnreise()==null||b.getAnreise().toLocalDate().isAfter(heute)&&b.getMietjahr()==null)return b.getStatus();
  return f.saldo().signum()==0?Buchungsstatus.ABGESCHLOSSEN:b.getStatus()==Buchungsstatus.RESERVIERT?Buchungsstatus.RESERVIERT:Buchungsstatus.BESTAETIGT;
 }
}
