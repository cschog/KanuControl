package com.kcserver.vermietung.controller;
import com.kcserver.api.response.ApiResponse;
import com.kcserver.vermietung.dto.*;
import com.kcserver.vermietung.entity.UmsatzZusatz;
import com.kcserver.vermietung.service.UmsatzService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
@RestController @RequestMapping("/api/vermietung/umsatz")
@PreAuthorize("hasAnyRole('ADMIN','VERMIETUNG')") @RequiredArgsConstructor
public class UmsatzController {
 private final UmsatzService service;
 private static <T> ApiResponse<T> ok(T data){return new ApiResponse<>(data,List.of());}
 @GetMapping("/{jahr}") public ApiResponse<UmsatzDTO> get(@PathVariable int jahr){return ok(service.get(jahr));}
 @GetMapping("/einstellungen") @PreAuthorize("hasRole('ADMIN')") public ApiResponse<UmsatzEinstellungDTO> config(){return ok(service.einstellung());}
 @PutMapping("/einstellungen") @PreAuthorize("hasRole('ADMIN')") public ApiResponse<UmsatzEinstellungDTO> config(@RequestBody @Valid UmsatzEinstellungDTO dto){return ok(service.save(dto));}
 @GetMapping("/planung/{id}/{jahr}") public ApiResponse<UmsatzPlanungDTO> plan(@PathVariable Long id,@PathVariable int jahr){return ok(service.plan(id,jahr));}
 @PutMapping("/planung/{id}/{jahr}") public ApiResponse<UmsatzPlanungDTO> plan(@PathVariable Long id,@PathVariable int jahr,@RequestBody @Valid UmsatzPlanungDTO dto){return ok(service.savePlan(id,jahr,dto));}
 @GetMapping("/sonstige") public ApiResponse<List<UmsatzZusatz>> zusatz(){return ok(service.zusatz());}
 @PostMapping("/sonstige") public ApiResponse<UmsatzZusatz> add(@RequestBody @Valid UmsatzZusatzDTO dto){return ok(service.saveZusatz(null,dto));}
 @PutMapping("/sonstige/{id}") public ApiResponse<UmsatzZusatz> edit(@PathVariable Long id,@RequestBody @Valid UmsatzZusatzDTO dto){return ok(service.saveZusatz(id,dto));}
 @DeleteMapping("/sonstige/{id}") public ApiResponse<Void> delete(@PathVariable Long id){service.deleteZusatz(id);return ok(null);}
}
