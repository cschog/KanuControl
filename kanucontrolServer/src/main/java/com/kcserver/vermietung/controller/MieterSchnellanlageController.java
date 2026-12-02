package com.kcserver.vermietung.controller;

import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.service.MieterSchnellanlageService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/vermietung/mieter/schnellanlage")
@PreAuthorize("hasAnyRole('ADMIN', 'VERMIETUNG')")
public class MieterSchnellanlageController {
    private final MieterSchnellanlageService service;
    public record Input(@NotBlank @Size(max=100) String vorname, @NotBlank @Size(max=100) String name, boolean airbnb) {}
    @PostMapping public ApiResponse<MieterSchnellanlageService.Ergebnis> zuordnen(@Valid @RequestBody Input input) {
        return ApiResponse.of(service.zuordnen(input.vorname(),input.name(),input.airbnb()));
    }
}
