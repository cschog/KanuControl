package com.kcserver.core.entity;

import com.kcserver.core.audit.Auditable;
import com.kcserver.kjfp.enumtype.CountryCode;
import com.kcserver.core.converter.CountryCodeConverter;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(onlyExplicitlyIncluded = true, callSuper = false)
@ToString(onlyExplicitlyIncluded = true)
@Entity
@Table(name = "verein")
public class Verein extends Auditable {

    @Column(name="vermietung_zusammengefuehrt_in") private Long vermietungZusammengefuehrtIn;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @EqualsAndHashCode.Include
    @ToString.Include
    private Long id;

    @NotNull
    @Size(min = 2, max = 100)
    private String name;

    @NotNull
    @Size(min = 1, max = 10)
    private String abk;

    @Column(nullable = false)
    private boolean hausverein = false;

    @Column(name = "kjfp_verein", nullable = false)
    private boolean kjfpVerein = true;

    private String strasse;
    private String plz;
    private String ort;
    @NotNull
    @Convert(converter = CountryCodeConverter.class)
    @Column(name = "country_code", nullable = false, length = 2)
    private CountryCode countryCode = CountryCode.DE;

    private String telefon;

    @Column(length = 254)
    private String email;

    @Column(name = "bank_name")
    private String bankName;

    private String iban;

    public String getIban() { return com.kcserver.core.util.IbanFormat.format(iban); }
    public void setIban(String value) { iban = com.kcserver.core.util.IbanFormat.format(value); }

    @PrePersist
    @PreUpdate
    private void formatIban() { iban = com.kcserver.core.util.IbanFormat.format(iban); }


    @Column(length = 20)
    private String bic;

    private LocalDate schutzkonzept;

    // KiK-Zertifikat
    @Column(name = "kik_zertifiziert_seit")
    private LocalDate kikZertifiziertSeit;

    @Column(name = "kik_zertifiziert_bis")
    private LocalDate kikZertifiziertBis;

    public boolean isKikZertifiziertAm(LocalDate datum) {
        if (kikZertifiziertSeit == null) return false;

        boolean startOk = !datum.isBefore(kikZertifiziertSeit);
        boolean endOk = kikZertifiziertBis == null || !datum.isAfter(kikZertifiziertBis);

        return startOk && endOk;
    }

    /**
     * 🔗 NEU: Kontoinhaber als Person
     */
    @OneToOne
    @JoinColumn(name = "kontoinhaber_id")
    private Person kontoinhaber;

    @OneToMany(
            mappedBy = "verein",
            cascade = CascadeType.ALL,
            orphanRemoval = true
    )
    private List<Mitglied> mitglieder = new ArrayList<>();

    // Convenience
    public void addMitglied(Mitglied mitglied) {
        mitglieder.add(mitglied);
        mitglied.setVerein(this);
    }

    public void removeMitglied(Mitglied mitglied) {
        mitglieder.remove(mitglied);
        mitglied.setVerein(null);
    }
}