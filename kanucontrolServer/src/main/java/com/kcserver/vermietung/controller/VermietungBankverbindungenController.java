package com.kcserver.vermietung.controller;
import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.service.VermietungBankverbindungenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequiredArgsConstructor
@RequestMapping("/api/vermietung/bankverbindungen")
@PreAuthorize("hasAnyRole('ADMIN','VERMIETUNG')")
public class VermietungBankverbindungenController {
    private final VermietungBankverbindungenService service;
    @GetMapping public ApiResponse<VermietungBankverbindungenService.Ansicht> lesen(){return ApiResponse.of(service.lesen());}
    @PutMapping public ApiResponse<VermietungBankverbindungenService.Ansicht> speichern(@Valid @RequestBody VermietungBankverbindungenService.Aenderung a){return ApiResponse.of(service.speichern(a));}
}
