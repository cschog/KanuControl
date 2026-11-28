package com.kcserver.vermietung.entity;

import com.kcserver.core.audit.Auditable;
import com.kcserver.kjfp.enumtype.CountryCode;
import com.kcserver.core.converter.CountryCodeConverter;
import jakarta.persistence.*;
import lombok.*;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "mietobjekt")
public class Mietobjekt extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @Column(name="hausregeln_erforderlich", nullable=false)
    private boolean hausregelnErforderlich = true;

    @Column(name="kaution_aktiv", nullable=false)
    private boolean kautionAktiv = true;
    @Column(name="anzahlung_aktiv", nullable=false)
    private boolean anzahlungAktiv = true;
    @Column(name="wiederkehrend_erlaubt", nullable=false)
    private boolean wiederkehrendErlaubt = false;
    /** Comma-separated enum keys; independent of meter and price associations. */
    @Column(name="verbrauchsarten", nullable=false, length=1000)
    private String verbrauchsarten = "";


    @Column(nullable = false)
    private String bezeichnung;
    @Column(name="kurzfristgrenze_tage", nullable=false)
    private Integer kurzfristgrenzeTage = 42;

    @Column(name = "sortierung", nullable = false)
    private Integer sortierung = 0;

    @Column(length = 2000)
    private String beschreibung;

    private String strasse;

    private String plz;

    private String ort;

    /** Read-only pre-centralization data; retained for conflict resolution. */
    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "kontoinhaber", column = @Column(name = "bank_primaer_kontoinhaber", insertable=false, updatable=false, length = 255)),
        @AttributeOverride(name = "bankName", column = @Column(name = "bank_primaer_name", insertable=false, updatable=false, length = 255)),
        @AttributeOverride(name = "iban", column = @Column(name = "bank_primaer_iban", insertable=false, updatable=false, length = 34)),
        @AttributeOverride(name = "bic", column = @Column(name = "bank_primaer_bic", insertable=false, updatable=false, length = 11))
    })
    private Bankverbindung bankverbindungPrimaer;

    /** Read-only pre-centralization data; retained for conflict resolution. */
    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "kontoinhaber", column = @Column(name = "bank_alternativ_kontoinhaber", insertable=false, updatable=false, length = 255)),
        @AttributeOverride(name = "bankName", column = @Column(name = "bank_alternativ_name", insertable=false, updatable=false, length = 255)),
        @AttributeOverride(name = "iban", column = @Column(name = "bank_alternativ_iban", insertable=false, updatable=false, length = 34)),
        @AttributeOverride(name = "bic", column = @Column(name = "bank_alternativ_bic", insertable=false, updatable=false, length = 11))
    })
    private Bankverbindung bankverbindungAlternativ;

    @ManyToOne(fetch=FetchType.LAZY,optional=false)
    @JoinColumn(name="bank_einstellungen_id",insertable=false,updatable=false,nullable=false)
    private VermietungBankverbindungen bankEinstellungen;

    public Bankverbindung getBankverbindungPrimaer() {
        if(bankEinstellungen==null)return bankverbindungPrimaer; // transient/import fixtures only
        if(bankEinstellungen.isPrimaerKonflikt())throw new IllegalArgumentException("Die primäre Bankverbindung muss zuerst unter Verwaltung > Bankverbindungen geklärt werden.");
        return bankEinstellungen.getBankverbindungPrimaer();
    }
    public Bankverbindung getBankverbindungAlternativ() {
        if(bankEinstellungen==null)return bankverbindungAlternativ;
        if(bankEinstellungen.isAlternativKonflikt())throw new IllegalArgumentException("Die sekundäre Bankverbindung muss zuerst unter Verwaltung > Bankverbindungen geklärt werden.");
        return bankEinstellungen.getBankverbindungAlternativ();
    }
    public Bankverbindung getBankAltbestandPrimaer(){return bankverbindungPrimaer;}
    public Bankverbindung getBankAltbestandAlternativ(){return bankverbindungAlternativ;}



    @Convert(converter = CountryCodeConverter.class)
    @Column(name = "country_code", nullable = false, length = 2)
    private CountryCode countryCode = CountryCode.DE;

    @Column(nullable = false)
    private boolean aktiv = true;

    @Column(nullable = false)
    private boolean mietbar = true;

    @Column(name = "direktbuchung_aktiv", nullable = false)
    private boolean direktbuchungAktiv = true;

    @Column(name = "airbnb_aktiv", nullable = false)
    private boolean airbnbAktiv = false;

    @Column(name = "anreisezeit")
    private java.time.LocalTime anreisezeit;

    @Column(name = "abreisezeit")
    private java.time.LocalTime abreisezeit;

    @OneToMany(
            mappedBy = "mietobjekt",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Mietbereich> mietbereiche = new ArrayList<>();

    @OneToMany(mappedBy = "mietobjekt", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("von ASC, id ASC")
    private List<MietobjektSperrzeit> sperrzeiten = new ArrayList<>();
    @Column(name="puffer_vor_stunden", nullable=false) private int pufferVorStunden;
    @Column(name="puffer_nach_stunden", nullable=false) private int pufferNachStunden;
    @Column(name="puffer_automatisch", nullable=false) private boolean pufferAutomatisch;
    @Column(name="puffer_version", nullable=false) private long pufferVersion;

}