package com.kcserver.vermietung.dto;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
public record UmsatzDTO(int jahr, LocalDate stand, String status, boolean grenzwarnung,
 BigDecimal vereinnahmt, BigDecimal erwartet, BigDecimal prognose, BigDecimal maximum,
 BigDecimal gelb, BigDecimal rot, BigDecimal spielraum, BigDecimal ausschoepfung,
 List<Position> positionen, List<Gruppe> gruppen, List<String> hinweise) {
 public record Position(Long buchungId, String buchungsnummer, Long zusatzId, String mietobjekt,
  List<String> mietbereiche, String quelle, String buchungsstatus, LocalDate datum,
  BigDecimal betrag, boolean vereinnahmt, boolean geschaetzt, boolean terminGeschaetzt, String grund) {}
 public record Gruppe(String dimension,String bezeichnung,BigDecimal vereinnahmt,BigDecimal erwartet) {}
}
