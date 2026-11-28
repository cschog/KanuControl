package com.kcserver.vermietung.controller;
import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.service.HausregelnService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequiredArgsConstructor @RequestMapping("/api/vermietung/hausregeln")
@PreAuthorize("hasAnyRole('ADMIN','VERMIETUNG')")
public class VermietungHausregelnController {
    private final HausregelnService service;
    @GetMapping public ApiResponse<HausregelnService.Ansicht> lesen(){return ApiResponse.of(service.lesen());}
    @PutMapping public ApiResponse<HausregelnService.Ansicht> speichern(@Valid @RequestBody HausregelnService.Aenderung a){return ApiResponse.of(service.speichern(a));}
}
