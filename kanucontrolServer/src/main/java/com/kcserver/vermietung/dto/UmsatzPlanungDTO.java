package com.kcserver.vermietung.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.LocalDate;
public record UmsatzPlanungDTO(LocalDate anzahlung, LocalDate miete, LocalDate nebenkosten,
 @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal verbrauchSchaetzung,
 @Size(max=2000) String hinweis) {}
