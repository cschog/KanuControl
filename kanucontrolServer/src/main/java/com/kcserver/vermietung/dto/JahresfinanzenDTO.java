package com.kcserver.vermietung.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Every total is the sum of its column in positionen. Payment rows never add forecast revenue. */
public record JahresfinanzenDTO(int jahr, LocalDate stand, List<Position> positionen, List<String> hinweise) {
 public record Position(Long buchungId, String buchungsnummer, Long mietverhaeltnisId, Long mietobjektId,
  String mietobjekt, List<String> mietbereiche, String quelle, String status, LocalDate datum,
  BigDecimal umsatz, BigDecimal zahlungen, BigDecimal forderungen, BigDecimal bestaetigt,
  BigDecimal reservierungen, BigDecimal jahresmieten, BigDecimal prognose, boolean geschaetzt, String grund, java.util.Map<String,BigDecimal> mietbereichGewichte) {}
 public BigDecimal sum(java.util.function.Function<Position,BigDecimal> field) {
  return positionen.stream().map(field).reduce(BigDecimal.ZERO.setScale(2),BigDecimal::add);
 }
 public BigDecimal umsatz(){return sum(Position::umsatz);}
 public BigDecimal zahlungen(){return sum(Position::zahlungen);}
 public BigDecimal forderungen(){return sum(Position::forderungen);}
 public BigDecimal bestaetigt(){return sum(Position::bestaetigt);}
 public BigDecimal reservierungen(){return sum(Position::reservierungen);}
 public BigDecimal jahresmieten(){return sum(Position::jahresmieten);}
 public BigDecimal prognose(){return sum(Position::prognose);}
}
