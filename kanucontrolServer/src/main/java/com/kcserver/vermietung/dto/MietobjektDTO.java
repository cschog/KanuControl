package com.kcserver.vermietung.dto;

import com.kcserver.kjfp.enumtype.CountryCode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MietobjektDTO {

    private Long id;

    // Omitted by older clients: preserve the stored setting.
    private Boolean hausregelnErforderlich;

    private boolean kautionAktiv = true;
    private boolean anzahlungAktiv = true;
    private boolean wiederkehrendErlaubt = false;
    @jakarta.validation.constraints.Pattern(regexp="(?:GAS|STROM|WASSER)(?:,(?:GAS|STROM|WASSER))*|", message="Ungültige Verbrauchsarten")
    private String verbrauchsarten = "";

    @jakarta.validation.constraints.Min(0) @jakarta.validation.constraints.Max(365)
    private Integer kurzfristgrenzeTage;

    @NotBlank
    @Size(max = 255)
    private String bezeichnung;

    private Integer sortierung = 0;

    @Size(max = 2000)
    private String beschreibung;

    @Size(max = 255)
    private String strasse;

    @Size(max = 255)
    private String plz;

    @Size(max = 255)
    private String ort;

    private CountryCode countryCode = CountryCode.DE;

    private LocalTime anreisezeit;
    private LocalTime abreisezeit;

    private boolean aktiv = true;

    private boolean mietbar = true;

    private boolean direktbuchungAktiv = true;

    private boolean airbnbAktiv = false;
}