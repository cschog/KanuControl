package com.kcserver.vermietung.controller;

import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.service.AirbnbAufgabenService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/vermietung/airbnb-aufgaben")
@PreAuthorize("hasAnyRole('ADMIN', 'VERMIETUNG')")
public class AirbnbAufgabenController {
    private final AirbnbAufgabenService service;
    public record Review(@Positive long objektId, @NotBlank @Size(max=1000) String uid, @NotBlank @Size(min=64,max=64) String pruefsumme) {}
    @GetMapping public ApiResponse<List<AirbnbAufgabenService.Aufgabe>> list() { return ApiResponse.of(service.list()); }
    @PostMapping("/geprueft") public ApiResponse<List<AirbnbAufgabenService.Aufgabe>> review(@Valid @RequestBody Review r) {
        service.review(r.objektId(),r.uid(),r.pruefsumme()); return ApiResponse.of(service.list());
    }
}
