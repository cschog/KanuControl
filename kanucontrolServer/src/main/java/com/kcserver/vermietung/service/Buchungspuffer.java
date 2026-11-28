package com.kcserver.vermietung.service;

import com.kcserver.vermietung.entity.*;
import com.kcserver.vermietung.dto.BuchungDTO;
import com.kcserver.vermietung.enumtype.Buchungsstatus;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Buchungsgebundene Sperren: Zeiträume werden aus den aktuellen Buchungszeiten abgeleitet. */
public final class Buchungspuffer {
 private Buchungspuffer(){}
 public static final List<Buchungsstatus> AKTIV=List.of(Buchungsstatus.RESERVIERT,Buchungsstatus.BESTAETIGT,Buchungsstatus.ABRECHENBAR,Buchungsstatus.ABGESCHLOSSEN);
 public record Zeitraum(Long buchungId,String nummer,LocalDateTime von,LocalDateTime bis,String seite){}
 public record Pruefung(List<String> konflikte,String pruefsumme){}
 public static void validiere(int vor,int nach){if(vor<0||nach<0||vor>8760||nach>8760)throw new IllegalArgumentException("Sperrzeiten müssen zwischen 0 und 8760 Stunden (365 Tage) liegen.");}
 public static void vorbereiten(Buchung b,BuchungDTO d,boolean neu){
  var o=b.getMietobjekt();
  int vor=d.getPufferVorStunden()!=null?d.getPufferVorStunden():neu?(o.isPufferAutomatisch()?o.getPufferVorStunden():0):b.getPufferVorStunden();
  int nach=d.getPufferNachStunden()!=null?d.getPufferNachStunden():neu?(o.isPufferAutomatisch()?o.getPufferNachStunden():0):b.getPufferNachStunden();
  validiere(vor,nach);b.setPufferVorStunden(vor);b.setPufferNachStunden(nach);
  if(d.getPufferFreigabe()!=null)b.setPufferFreigabe(d.getPufferFreigabe());
 }
 public static List<Zeitraum> zeiten(Buchung b){
  if(!AKTIV.contains(b.getStatus())||b.getAnreise()==null||b.getAbreise()==null)return List.of();
  return berechneZeiten(b);
 }
 private static List<Zeitraum> berechneZeiten(Buchung b){
  var out=new ArrayList<Zeitraum>();
  if(b.getPufferVorStunden()>0)out.add(new Zeitraum(b.getId(),b.getBuchungsnummer(),b.getAnreise().minusHours(b.getPufferVorStunden()),b.getAnreise(),"vor"));
  if(b.getPufferNachStunden()>0 && b.getAbreise().getYear()<2999)out.add(new Zeitraum(b.getId(),b.getBuchungsnummer(),b.getAbreise(),b.getAbreise().plusHours(b.getPufferNachStunden()),"nach"));
  return out;
 }
 public static Pruefung pruefung(Buchung kandidat,List<Buchung> alle){
  var konflikte=new TreeSet<String>();
  for(var b:alle){
   if(!AKTIV.contains(b.getStatus())||Objects.equals(b.getId(),kandidat.getId())||!Objects.equals(b.getMietobjekt().getId(),kandidat.getMietobjekt().getId()))continue;
   for(var z:zeiten(b))if(SperrzeitService.ueberlappt(z.von(),z.bis(),kandidat.getAnreise(),kandidat.getAbreise()))konflikte.add(text(z)+" überschneidet die gewählte Buchung.");
   for(var z:berechneZeiten(kandidat))if(SperrzeitService.ueberlappt(z.von(),z.bis(),b.getAnreise(),b.getAbreise()))konflikte.add(text(new Zeitraum(z.buchungId(),"dieser Buchung",z.von(),z.bis(),z.seite()))+" überschneidet Buchung "+Objects.toString(b.getBuchungsnummer(),b.getId().toString())+" ("+b.getAnreise()+" bis "+b.getAbreise()+").");
  }
  String stand=kandidat.getMietobjekt().getId()+"|"+kandidat.getAnreise()+"|"+kandidat.getAbreise()+"|"+kandidat.getPufferVorStunden()+"|"+kandidat.getPufferNachStunden()+"|"+konflikte;
  return new Pruefung(List.copyOf(konflikte),VorlagenService.hash(stand));
 }
 private static String text(Zeitraum z){var f=DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");return "Sperre "+z.seite()+" "+("dieser Buchung".equals(z.nummer())?"dieser Buchung":"Buchung "+Objects.toString(z.nummer(),"neu"))+": "+f.format(z.von())+" bis "+f.format(z.bis());}
 public static void pruefe(Buchung b,List<Buchung> alle){
  var p=pruefung(b,alle);
  if(!p.konflikte().isEmpty()&&!Objects.equals(b.getPufferFreigabe(),p.pruefsumme()))throw new IllegalArgumentException("Der Zeitraum überschneidet eine Buchungssperre. Bitte Sperrkonflikte prüfen und ausdrücklich bestätigen.");
 }
}
