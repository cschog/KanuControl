package com.kcserver.vermietung.entity;

import com.kcserver.core.audit.Auditable;
import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDate;
import java.util.*;

/** Durable agreement; each accounting period reuses a normal Buchung. */
@Entity @Table(name="mietverhaeltnis") @Getter @Setter @NoArgsConstructor
public class Mietverhaeltnis extends Auditable {
    @Id @GeneratedValue(strategy=GenerationType.IDENTITY) private Long id;
    @Column(name="mietobjekt_id",nullable=false) private Long mietobjektId;
    @Column(name="mieter_id",nullable=false) private Long mieterId;
    @Column(name="veranstalter_verein_id") private Long veranstalterVereinId;
    @Column(nullable=false) private LocalDate beginn;
    private LocalDate ende;
    @Column(nullable=false) private boolean wiederkehrend=true;
    @Column(nullable=false) private String intervall="JAEHRLICH";
    @Column(nullable=false) private String status="AKTIV";
    @Column(length=4000) private String bemerkung;
    @ElementCollection @CollectionTable(name="mietverhaeltnis_bereich",joinColumns=@JoinColumn(name="mietverhaeltnis_id"))
    @MapKeyColumn(name="mietbereich_id") @Column(name="anzahl",nullable=false)
    private Map<Long,Integer> bereiche=new LinkedHashMap<>();
}
