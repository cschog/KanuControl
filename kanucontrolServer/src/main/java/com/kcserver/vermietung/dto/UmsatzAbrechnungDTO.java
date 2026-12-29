package com.kcserver.vermietung.dto;
import java.math.BigDecimal;
import java.time.Instant;
/** Lightweight read model: dashboard queries must not load archived PDF blobs. */
public record UmsatzAbrechnungDTO(Long buchungId,Integer jahr,int revision,Instant erstellt,BigDecimal betrag,Long id) {}
