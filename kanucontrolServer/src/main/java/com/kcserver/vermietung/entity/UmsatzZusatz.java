package com.kcserver.vermietung.entity;
import jakarta.persistence.*;
import lombok.*;
import java.math.BigDecimal;
import java.time.LocalDate;
/** Explicitly classified supplementary revenue, refunds, and gross-up corrections. */
@Getter @Setter @Entity @Table(name="umsatz_zusatz")
public class UmsatzZusatz extends com.kcserver.core.audit.Auditable {
 @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
 @Column(nullable=false,length=500) private String bezeichnung;
 @Column(nullable=false) private LocalDate datum;
 @Column(nullable=false,precision=12,scale=2) private BigDecimal betrag;
 @Column(nullable=false) private boolean vereinnahmt;
 @Column(nullable=false) private boolean geschaetzt;
 @Column(nullable=false,length=100) private String quelle;
 @Column(length=200) private String mietobjekt;
 @Column(length=200) private String mietbereich;
}
