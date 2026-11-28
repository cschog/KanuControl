package com.kcserver.vermietung.dto;
import com.kcserver.vermietung.enumtype.KautionBehandlung;
import java.math.BigDecimal;
public record KautionsabrechnungDTO(KautionBehandlung behandlung, BigDecimal einbehaltBetrag, String grund, long revision) {}
