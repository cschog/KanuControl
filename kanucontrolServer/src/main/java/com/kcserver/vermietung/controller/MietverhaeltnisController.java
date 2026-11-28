package com.kcserver.vermietung.controller;
import com.kcserver.vermietung.service.MietverhaeltnisService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.security.access.prepost.PreAuthorize;
import java.time.LocalDate;
import java.util.List;
@RestController @RequiredArgsConstructor
@RequestMapping("/api/vermietung/mietverhaeltnisse")
@PreAuthorize("hasAnyRole('ADMIN','VERMIETUNG')")
public class MietverhaeltnisController {
    private final MietverhaeltnisService service;
    @GetMapping public List<MietverhaeltnisService.Vertrag> list(){return service.list();}
    @PostMapping public MietverhaeltnisService.Vertrag create(@Valid @RequestBody MietverhaeltnisService.Auftrag a){return service.create(a);}
    @GetMapping("/{id}/perioden") public List<MietverhaeltnisService.Periode> perioden(@PathVariable Long id){return service.perioden(id);}
    @PostMapping("/{id}/perioden/{jahr}") public Long erzeuge(@PathVariable Long id,@PathVariable int jahr){return service.erzeuge(id,jahr);}
    public record Ende(LocalDate ende) {}
    @PostMapping("/{id}/beenden") public MietverhaeltnisService.Vertrag beenden(@PathVariable Long id,@RequestBody Ende a){return service.beenden(id,a.ende());}
}
