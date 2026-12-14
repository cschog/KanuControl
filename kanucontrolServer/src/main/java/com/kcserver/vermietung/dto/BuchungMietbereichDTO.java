package com.kcserver.vermietung.dto;

import com.kcserver.vermietung.enumtype.Berechnungsart;
import com.kcserver.vermietung.enumtype.RabattwertTyp;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
public class BuchungMietbereichDTO {

    @NotNull
    private Long mietbereichId;

    @NotNull
    @Min(1)
    private Integer anzahl = 1;

    private String mietbereichBezeichnung;
    private String mengeneinheit;

    /** Bei der Anmeldung vereinbarter Einzelpreis */
    private BigDecimal vereinbarterPreis;

    /** Explicit per-booking override; null preserves a saved price or uses the catalogue. */
    @jakarta.validation.constraints.DecimalMin("0.00")
    @jakarta.validation.constraints.Digits(integer=8, fraction=2)
    private BigDecimal individuellerPreis;

    /** Bei der Anmeldung gültige Berechnungsart */
    private Berechnungsart berechnungsart;

    private RabattwertTyp rabattwertTyp;

    private BigDecimal rabattwert;

    private BigDecimal rabattbetrag = BigDecimal.ZERO;
}
