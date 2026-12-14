package com.kcserver.vermietung.entity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
@Getter @Setter @Entity @Table(name="umsatz_planung",uniqueConstraints=@UniqueConstraint(columnNames={"buchung_id","jahr"}))
public class UmsatzPlanung extends com.kcserver.core.audit.Auditable {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(name="buchung_id",nullable=false) private Long buchungId;
 /** 0 for finite bookings; calendar year for continuing annual rentals. */
 @Column(nullable=false) private int jahr;
 private LocalDate anzahlung;
 private LocalDate miete;
 private LocalDate nebenkosten;
 @Column(name="verbrauch_schaetzung",precision=12,scale=2) private BigDecimal verbrauchSchaetzung;
 @Column(length=2000) private String hinweis;
}
