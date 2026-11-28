package com.kcserver.vermietung.controller;
import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.dto.BuchungDTO;
import com.kcserver.vermietung.service.*;
import com.kcserver.vermietung.service.BuchungspufferService.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
@RestController @RequiredArgsConstructor
@RequestMapping("/api/vermietung/objekte/{objektId}/buchungspuffer")
@PreAuthorize("hasAnyRole('ADMIN', 'VERMIETUNG')")
public class BuchungspufferController {
 private final BuchungspufferService service;
 @GetMapping public ApiResponse<Ansicht> get(@PathVariable Long objektId){return ApiResponse.of(service.get(objektId));}
 @GetMapping("/kalender") public ApiResponse<?> kalender(@PathVariable Long objektId){return ApiResponse.of(service.kalender(objektId));}
 @PostMapping("/vorschau") public ApiResponse<Vorschau> vorschau(@PathVariable Long objektId,@RequestBody Auftrag a){return ApiResponse.of(service.vorschau(objektId,a));}
 @PutMapping public ApiResponse<Ansicht> speichern(@PathVariable Long objektId,@RequestBody Auftrag a){return ApiResponse.of(service.speichern(objektId,a));}
 @PostMapping("/buchung-pruefen") public ApiResponse<?> manuell(@PathVariable Long objektId,@RequestParam(required=false) Long buchungId,@RequestBody BuchungDTO d){return ApiResponse.of(service.manuell(objektId,buchungId,d));}
}
