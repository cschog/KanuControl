package com.kcserver.vermietung.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
public record UmsatzZusatzDTO(@NotBlank @Size(max=500) String bezeichnung,
 @NotNull LocalDate datum, @NotNull @Digits(integer=10,fraction=2) BigDecimal betrag,
 boolean vereinnahmt, boolean geschaetzt, @NotBlank @Size(max=100) String quelle,
 @Size(max=200) String mietobjekt, @Size(max=200) String mietbereich) {}
