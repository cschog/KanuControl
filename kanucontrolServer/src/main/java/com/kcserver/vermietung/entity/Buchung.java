package com.kcserver.vermietung.entity;

import com.kcserver.core.audit.Auditable;
import com.kcserver.core.entity.Person;
import com.kcserver.core.entity.Verein;
import com.kcserver.vermietung.enumtype.Buchungsquelle;
import com.kcserver.vermietung.enumtype.Buchungsstatus;
import com.kcserver.vermietung.enumtype.Rabattart;
import com.kcserver.vermietung.enumtype.RabattwertTyp;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(
        name = "buchung",
        uniqueConstraints = {
                @UniqueConstraint(
                        name = "uk_buchung_buchungsnummer",
                        columnNames = "buchungsnummer"
                )
        }
)
public class Buchung extends Auditable {

    @Column(name="storno_datum") private java.time.LocalDate stornoDatum;
    @Column(name="storno_erstattung",precision=12,scale=2) private BigDecimal stornoErstattung;
    @Column(name="storno_einbehalt",nullable=false,precision=12,scale=2) private BigDecimal stornoEinbehalt=BigDecimal.ZERO;

    private static final LocalDateTime UNBEFRISTET_BIS =
            LocalDateTime.of(3000, 12, 31, 14, 0);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    /** Frozen at creation; independent of subsequent object configuration. */
    @Column(name="hausregeln_erforderlich", nullable=false)
    private boolean hausregelnErforderlich = true;

    @Column(name="mietjahr") private Integer mietjahr;
    @Column(name="mietverhaeltnis_id") private Long mietverhaeltnisId;
    @Column(name="verbrauchsarten", length=1000) private String verbrauchsarten;
    @Column(name="verbrauchskosten_erlassen", nullable=false) private boolean verbrauchskostenErlassen;
    @Column(name="kaution_aktiv") private Boolean kautionAktiv;
    @Column(name="anzahlung_aktiv") private Boolean anzahlungAktiv;


    @Column(name = "buchungsnummer", nullable = false, length = 15)
    private String buchungsnummer;

    @Column(name="fruehere_buchungsnummer", length=100)
    private String fruehereBuchungsnummer;

    @Column(name = "buchungsjahr", nullable = false)
    private Integer buchungsjahr;

    @Column(name = "laufende_nummer", nullable = false)
    private Integer laufendeNummer;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Buchungsstatus status = Buchungsstatus.RESERVIERT;

    @Enumerated(EnumType.STRING)
    @Column(name = "buchungsquelle", nullable = false, length = 20)
    private Buchungsquelle buchungsquelle;

    @Enumerated(EnumType.STRING)
    @Column(name = "bankverbindung_auswahl", nullable = false, length = 20)
    private com.kcserver.vermietung.enumtype.BankverbindungAuswahl bankverbindungAuswahl =
            com.kcserver.vermietung.enumtype.BankverbindungAuswahl.PRIMAER;

    @Enumerated(EnumType.STRING)
    @Column(name = "rabattart", nullable = false, length = 20)
    private Rabattart rabattart = Rabattart.KEIN_RABATT;

    @Enumerated(EnumType.STRING)
    @Column(name = "rabattwert_typ", length = 20)
    private RabattwertTyp rabattwertTyp;

    @Column(name = "rabattwert", precision = 10, scale = 2)
    private BigDecimal rabattwert;

    @Column(name = "rabattbetrag", nullable = false, precision = 10, scale = 2)
    private BigDecimal rabattbetrag = BigDecimal.ZERO;

    @Column(name = "kaution_betrag", nullable = false, precision = 10, scale = 2)
    private BigDecimal kautionBetrag = BigDecimal.ZERO;

    // NULL preserves the historical category-based calculation until explicitly changed.
    @Enumerated(EnumType.STRING)
    @Column(name="kaution_behandlung", length=40)
    private com.kcserver.vermietung.enumtype.KautionBehandlung kautionBehandlung;
    @Column(name="kaution_einbehalt_betrag", precision=12, scale=2)
    private BigDecimal kautionEinbehaltBetrag;
    @Column(name="kaution_einbehalt_grund", columnDefinition="TEXT")
    private String kautionEinbehaltGrund;

    @Column(name = "anzahlung_betrag", nullable = false, precision = 10, scale = 2)
    private BigDecimal anzahlungBetrag = BigDecimal.ZERO;

    @Enumerated(EnumType.STRING)
    @Column(name="zahlungsvariante", nullable=false, length=30)
    private com.kcserver.vermietung.enumtype.Zahlungsvariante zahlungsvariante = com.kcserver.vermietung.enumtype.Zahlungsvariante.ANZAHLUNG;

    @Column(name = "reservierung_mail_gesendet_am")
    private java.time.Instant reservierungMailGesendetAm;

    @Column(name = "reservierung_mail_fehler", length = 2000)
    private String reservierungMailFehler;

    @Column(name = "anreise", nullable = false)
    private LocalDateTime anreise;

    @Column(name = "abreise", nullable = false)
    private LocalDateTime abreise;

    @Column(name = "anzahl_jugendliche")
    private Integer anzahlJugendliche;

    @Column(name = "jugend_alter_von")
    private Integer jugendAlterVon;

    @Column(name = "jugend_alter_bis")
    private Integer jugendAlterBis;

    @Column(name = "anzahl_erwachsene")
    private Integer anzahlErwachsene;

    @Column(name = "herkunft", length = 40)
    private String herkunft;

    @Column(columnDefinition = "TEXT")
    private String bemerkung;

    @Column(name = "veranstaltung", length = 80)
    private String veranstaltung;

    /**
     * Optionale Bewertung der Buchung, beispielsweise 1 bis 5 Sterne.
     */
    @Column
    private Integer bewertung;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mietobjekt_id", nullable = false)
    private Mietobjekt mietobjekt;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mieter_id", nullable = false)
    private Person mieter;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "veranstalter_verein_id")
    private Verein veranstalter;

    @OneToMany(
            mappedBy = "buchung",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    @OrderBy("id ASC")
    private List<BuchungMietbereich> mietbereiche = new ArrayList<>();

    @OneToMany(mappedBy="buchung",cascade=CascadeType.ALL,orphanRemoval=true)
    @OrderBy("sortierung ASC, id ASC")
    private List<BuchungEntschaedigung> entschaedigungen = new ArrayList<>();

    @Column(name = "extra_reinigung_betrag", precision = 12, scale = 2)
    private java.math.BigDecimal extraReinigungBetrag;
    @Column(name="puffer_vor_stunden", nullable=false) private int pufferVorStunden;
    @Column(name="puffer_nach_stunden", nullable=false) private int pufferNachStunden;
    @Column(name="puffer_freigabe", length=64) private String pufferFreigabe;

    @Column(name="abrechnung_revision",nullable=false) private long abrechnungRevision;
    @Column(name="abschluss_revision",nullable=false) private long abschlussRevision;
    @PrePersist
    private void initialisiereBuchungsnummer() {
        if (buchungsnummer == null) buchungsnummer = getBuchungsnummer();
    }

    public String getBuchungsnummer() {
        if (buchungsnummer != null) return buchungsnummer;
        if (buchungsjahr == null || laufendeNummer == null) {
            return null;
        }

        return String.format(
                "%d-%03d",
                buchungsjahr,
                laufendeNummer
        );
    }

    @Transient
    public boolean isUnbefristet() {
        return UNBEFRISTET_BIS.equals(abreise);
    }
}
