package com.kcserver.core.membertransfer;

import com.kcserver.api.response.ApiResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.kcserver.core.membertransfer.MemberTransferDTOs.*;

@RestController
@RequestMapping("/api/mitglieder-json")
@PreAuthorize("hasAnyRole('ADMIN','KJFP','FAHRTEN')")
@RequiredArgsConstructor
public class MemberTransferController {
    private final MemberTransferService service;
    private final MemberImportAuditService audit;
    private final com.fasterxml.jackson.databind.ObjectMapper json;

    @PostMapping("/export")
    public ResponseEntity<com.fasterxml.jackson.databind.node.ObjectNode> export(
            @RequestBody List<Long> ids, @RequestParam(defaultValue = "FULL") ExportScope scope) {
        com.fasterxml.jackson.databind.node.ObjectNode document = json.valueToTree(service.exportPeople(ids));
        if (scope == ExportScope.BASIC) {
            for (var row : document.withArray("personen")) {
                if (row.get("person") instanceof com.fasterxml.jackson.databind.node.ObjectNode person) {
                    person.remove(List.of("bankName", "iban", "bic", "telefon", "telefonFestnetz"));
                }
            }
        }
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=personen-export.json")
                .body(document);
    }
    @GetMapping("/veranstaltungen")
    public ApiResponse<List<Event>> events() { return ApiResponse.of(service.eventOptions()); }
    @PostMapping("/preview")
    public ApiResponse<Preview> preview(@RequestBody Request request) { return ApiResponse.of(service.preview(request)); }
    @PostMapping("/execute")
    public ApiResponse<Result> execute(@RequestBody Execute request) {
        Summary summary = service.auditSummary(request.previewId());
        try { return ApiResponse.of(service.execute(request.previewId())); }
        catch (RuntimeException failure) {
            if (summary != null) {
                try { audit.failure(summary); } catch (RuntimeException auditFailure) { failure.addSuppressed(auditFailure); }
            }
            throw failure;
        }
    }
}
