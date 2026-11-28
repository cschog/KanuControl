package com.kcserver.vermietung.dto;
import com.kcserver.vermietung.enumtype.KautionBehandlung;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
public record KautionBehandlungSaveDTO(
 @NotNull KautionBehandlung behandlung,
 @NotNull @DecimalMin("0.00") @Digits(integer=10,fraction=2) BigDecimal einbehaltBetrag,
 @Size(max=10000) String grund,
 @NotNull @PositiveOrZero Long revision) {}
