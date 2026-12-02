package com.kcserver.vermietung.controller;

import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.service.AirbnbImportService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequiredArgsConstructor
@RequestMapping("/api/vermietung/objekte/{id}/airbnb-import")
@PreAuthorize("hasAnyRole('ADMIN', 'VERMIETUNG')")
public class AirbnbImportController {
    private final AirbnbImportService service;
    public record Input(boolean aktiv, @Size(max=2048) String feedUrl, @Min(0) long version) {}
    public record Link(@NotBlank @Size(max=1000) String uid, @NotNull @Positive Long buchungId) {}
    @GetMapping public ApiResponse<AirbnbImportService.View> get(@PathVariable long id) { return ApiResponse.of(service.get(id)); }
    @PutMapping public ApiResponse<AirbnbImportService.View> save(@PathVariable long id, @Valid @RequestBody Input v) {
        return ApiResponse.of(service.save(id,new AirbnbImportService.Input(v.aktiv(),v.feedUrl(),v.version())));
    }
    @PostMapping("/sync") public ApiResponse<AirbnbImportService.View> sync(@PathVariable long id) { return ApiResponse.of(service.sync(id)); }
    @PostMapping("/zuordnung") public ApiResponse<AirbnbImportService.View> link(@PathVariable long id, @Valid @RequestBody Link v) {
        return ApiResponse.of(service.link(id,v.uid(),v.buchungId()));
    }
}
