package com.kcserver.vermietung.controller;
import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.service.BuchungFinanzenService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/vermietung/finanzen") @PreAuthorize("hasAnyRole('ADMIN','VERMIETUNG')") @Tag(name="Vermietungsfinanzen") @SecurityRequirement(name="bearerAuth")
public class BuchungFinanzenController {
 private final BuchungFinanzenService service;
 public BuchungFinanzenController(BuchungFinanzenService service){this.service=service;}
 public record Auswahl(@jakarta.validation.constraints.NotEmpty @jakarta.validation.constraints.Size(max=500) List<@jakarta.validation.constraints.NotNull Long> ids) {}
 @PostMapping("/{buchungId}/bewegungen/entfernen") public ApiResponse<BuchungFinanzenDTO> entfernen(@PathVariable Long buchungId,@RequestBody @Valid Auswahl auswahl){return ApiResponse.of(service.entfernen(buchungId,auswahl.ids()));}
 @GetMapping public ApiResponse<List<BuchungFinanzenDTO>> getAll(@RequestParam(defaultValue="false") boolean offeneZahlungen){return new ApiResponse<>(service.getAll(offeneZahlungen),List.of());}
 @PostMapping("/{buchungId}/bewegungen") public ApiResponse<BuchungFinanzenDTO> add(@PathVariable Long buchungId,@RequestBody @Valid FinanzbewegungSaveDTO dto){return new ApiResponse<>(service.add(buchungId,dto),List.of());}
 @GetMapping("/{buchungId}") public ApiResponse<BuchungFinanzenDTO> getById(@PathVariable Long buchungId){return new ApiResponse<>(service.getById(buchungId),List.of());}
 @PutMapping("/{buchungId}/kautionsbehandlung") public ApiResponse<BuchungFinanzenDTO> behandeln(@PathVariable Long buchungId,@RequestBody @Valid KautionBehandlungSaveDTO dto){return ApiResponse.of(service.behandleKaution(buchungId,dto));}
 @PostMapping("/{buchungId}/kautionsverrechnung") public ApiResponse<BuchungFinanzenDTO> verrechnen(@PathVariable Long buchungId,@RequestBody @Valid KautionsverrechnungDTO dto){return new ApiResponse<>(service.verrechneKaution(buchungId,dto),List.of());}
}
