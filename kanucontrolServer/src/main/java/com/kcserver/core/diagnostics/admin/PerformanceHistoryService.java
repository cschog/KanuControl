package com.kcserver.core.diagnostics.admin;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.kcserver.core.entity.PerformanceComparisonRun;
import com.kcserver.core.repository.PerformanceComparisonRunRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@Service
public class PerformanceHistoryService {
    private final PerformanceComparisonRunRepository repository;
    private final AdminPerformanceService performance;
    private final ObjectMapper mapper;
    public PerformanceHistoryService(PerformanceComparisonRunRepository repository,AdminPerformanceService performance,ObjectMapper mapper) {
        this.repository=repository;this.performance=performance;this.mapper=mapper;
    }
    public record HttpMeasurement(String kind,String requestId,double totalMs,int attempts,Double tokenMs,int status,String protocol,
            boolean viaCloudflare,Map<String,double[]> serverTimings,Double ttfbMs,Double dnsMs,Double connectMs,Double tlsMs) {}
    public record ClientSample(String scenario,int iteration,double httpMs,double reloadMs,double actionMs,
            int responseJsonBytes,AdminPerformanceService.Sample backend,List<HttpMeasurement> httpMeasurements) {}
    public record SaveRequest(@NotBlank String expectedTenant, @NotNull @Pattern(regexp="COMPLETE|STOPPED|ERROR") String outcome,
            @NotNull @Size(max=64) List<@NotNull @Valid ClientSample> samples) {}
    public record Report(UUID id,String format,String createdAt,String origin,String conditions,
            AdminPerformanceService.Status status,List<ClientSample> samples,String outcome) {}
    public record Entry(UUID id,String createdAt,String outcome,int sampleCount) {}
    @Transactional
    public Report save(SaveRequest request) {
        if(request.samples()==null||request.samples().size()>64||!Set.of("COMPLETE","STOPPED","ERROR").contains(request.outcome())) throw invalid();
        request.samples().forEach(this::validate);
        var state=performance.status();
        if(!state.tenant().equals(request.expectedTenant()))throw new ResponseStatusException(HttpStatus.CONFLICT,"Mandant wurde während der Messung gewechselt.");
        for(var sample:request.samples())if(Set.of("UNCHANGED","NAME","DRAFT").contains(sample.scenario())&&(state.fixture()==null||sample.backend()==null||!Objects.equals(state.fixture().id(),sample.backend().fixtureId())))throw invalid();
        // Store server metadata, never client-supplied tenant/version/environment labels.
        var metadata=new AdminPerformanceService.Status(state.environment(),state.version(),state.javaVersion(),state.tenant(),state.writesEnabled(),state.fixture(),List.of());
        UUID id=UUID.randomUUID();Instant now=Instant.now();
        var report=new Report(id,"KC_ADMIN_PERF_V2",now.toString(),state.environment(),
                "ADMIN V1: 1 warm-up + 7 measured samples per case; transport/auth/filter/reload timings, sequential; service update including commit and safety checks; explicit GET reloads; no full-form/paint measurement.",metadata,List.copyOf(request.samples()),request.outcome());
        String json;
        try {json=mapper.writeValueAsString(report);}catch(Exception e){throw invalid();}
        if(json.getBytes(java.nio.charset.StandardCharsets.UTF_8).length>500000)throw invalid();
        var entity=new PerformanceComparisonRun();entity.setId(id);entity.setCreatedAt(now);entity.setOutcome(request.outcome());entity.setSampleCount(request.samples().size());entity.setReportJson(json);repository.save(entity);
        return report;
    }
    @Transactional(readOnly=true)
    public List<Entry> list(int page) {
        if(page<0||page>10000)throw invalid();
        return repository.findAllByOrderByCreatedAtDesc(PageRequest.of(page,20)).stream().map(r->new Entry(r.getId(),r.getCreatedAt().toString(),r.getOutcome(),r.getSampleCount())).toList();
    }
    @Transactional(readOnly=true)
    public Report get(UUID id) {
        var entity=repository.findById(id).orElseThrow(()->new ResponseStatusException(HttpStatus.NOT_FOUND,"Messlauf nicht gefunden."));
        try{return mapper.readValue(entity.getReportJson(),Report.class);}catch(Exception e){throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR,"Messlauf ist nicht lesbar.");}
    }
    private void validate(ClientSample s) {
        if(s==null||!Set.of("TRANSPORT","AUTH","READ","UNCHANGED","NAME","DRAFT").contains(s.scenario())||s.iteration()<1||s.iteration()>7||s.responseJsonBytes()<0)throw invalid();
        finite(s.httpMs());finite(s.reloadMs());finite(s.actionMs());
        if(s.scenario().equals("TRANSPORT")){if(s.backend()!=null)throw invalid();}
        else{
            if(s.backend()==null||!s.scenario().equals(s.backend().scenario()))throw invalid();
            finite(s.backend().backendMs());finite(s.backend().transactionMs());finite(s.backend().databaseMs());
            try{UUID.fromString(s.backend().id());Instant.parse(s.backend().timestamp());}catch(Exception e){throw invalid();}
            validateTimings(s.backend().timings(),128);
        }
        if(s.httpMeasurements()!=null){
            if(s.httpMeasurements().size()>4)throw invalid();
            for(var h:s.httpMeasurements()){
                if(h==null||!Set.of("TRANSPORT","AUTH","READ","SAVE","LIST","SCHEMA","ACTIVE").contains(h.kind())||h.status()<100||h.status()>599||h.attempts()<1||h.attempts()>100)throw invalid();
                try{UUID.fromString(h.requestId());}catch(Exception e){throw invalid();}
                finite(h.totalMs());finite(h.tokenMs());finite(h.ttfbMs());finite(h.dnsMs());finite(h.connectMs());finite(h.tlsMs());
                if(h.protocol()!=null&&!h.protocol().matches("[a-zA-Z0-9./_-]{0,40}"))throw invalid();
                validateTimings(h.serverTimings(),16);
            }
        }
    }
    private void finite(Double value){if(value!=null&&(!Double.isFinite(value)||value<0))throw invalid();}
    private void validateTimings(Map<String,double[]> timings,int maximum){
        if(timings==null||timings.size()>maximum)throw invalid();
        for(var entry:timings.entrySet()){
            if(!entry.getKey().matches("[a-z0-9-]{1,80}")||entry.getValue()==null||entry.getValue().length!=3)throw invalid();
            for(double value:entry.getValue())finite(value);
        }
    }
    private static ResponseStatusException invalid(){return new ResponseStatusException(HttpStatus.BAD_REQUEST,"Ungültiger Messlauf.");}
}
