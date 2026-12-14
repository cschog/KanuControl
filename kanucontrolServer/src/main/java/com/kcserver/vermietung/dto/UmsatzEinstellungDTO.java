package com.kcserver.vermietung.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record UmsatzEinstellungDTO(
 @NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal gelb,
 @NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal rot,
 @NotNull @DecimalMin("0.01") @Digits(integer=10,fraction=2) BigDecimal maximum,
 boolean warnmails, @NotNull @Size(max=2000) String empfaenger, @NotNull @Size(max=2000) String cc,
 @NotNull Long version) {}
