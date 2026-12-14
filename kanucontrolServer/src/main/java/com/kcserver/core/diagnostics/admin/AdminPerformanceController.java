package com.kcserver.core.diagnostics.admin;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api/admin/performance")
@PreAuthorize("hasRole('ADMIN')")
public class AdminPerformanceController {
    private final AdminPerformanceService service;
    private final PerformanceHistoryService history;
    public AdminPerformanceController(AdminPerformanceService service, PerformanceHistoryService history) {this.service=service;this.history=history;}
    public record Setup(@Positive long sourceId) {}
    public record Save(@NotNull AdminPerformanceService.Scenario scenario) {}
    @GetMapping("/status") public ResponseEntity<AdminPerformanceService.Status> status() {return fresh(service.status());}
    @GetMapping("/ping") public ResponseEntity<AdminPerformanceService.Sample> ping() {return com.kcserver.core.diagnostics.RequestTiming.measure("controller",()->fresh(service.ping()));}
    @GetMapping("/probe") public ResponseEntity<AdminPerformanceService.Sample> probe() {return com.kcserver.core.diagnostics.RequestTiming.measure("controller",()->fresh(service.probe()));}
    @PostMapping("/fixture") public ResponseEntity<AdminPerformanceService.Fixture> setup(@Valid @RequestBody Setup request) {return fresh(service.setup(request.sourceId()));}
    @PostMapping("/prepare") public ResponseEntity<AdminPerformanceService.Sample> prepare() {return fresh(service.prepare());}
    @PostMapping("/save") public ResponseEntity<AdminPerformanceService.Sample> save(@Valid @RequestBody Save request) {return com.kcserver.core.diagnostics.RequestTiming.measure("controller",()->fresh(service.save(request.scenario())));}
    @PostMapping("/runs") public ResponseEntity<PerformanceHistoryService.Report> store(@Valid @RequestBody PerformanceHistoryService.SaveRequest request) {return fresh(history.save(request));}
    @GetMapping("/runs") public ResponseEntity<java.util.List<PerformanceHistoryService.Entry>> runs(@RequestParam(defaultValue="0") int page) {return fresh(history.list(page));}
    @GetMapping("/runs/{id}") public ResponseEntity<PerformanceHistoryService.Report> run(@PathVariable java.util.UUID id) {return fresh(history.get(id));}
    private static <T> ResponseEntity<T> fresh(T value) {return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(value);}
}
