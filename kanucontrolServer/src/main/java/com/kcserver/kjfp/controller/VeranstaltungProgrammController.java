package com.kcserver.kjfp.controller;

import com.kcserver.kjfp.service.VeranstaltungProgrammService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.nio.charset.StandardCharsets;

@RestController
@RequestMapping("/api/veranstaltungen/{id}/programm")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN', 'KJFP')")
public class VeranstaltungProgrammController {
    private final VeranstaltungProgrammService service;

    @GetMapping
    public ResponseEntity<VeranstaltungProgrammService.Info> metadata(@PathVariable Long id) {
        var info = service.metadata(id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(info);
    }
    @PutMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public VeranstaltungProgrammService.Info upload(@PathVariable Long id, @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) String version) {
        return service.upload(id, file, version);
    }
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id, @RequestParam String version) {
        service.delete(id, version);
    }
    @GetMapping("/pdf")
    public ResponseEntity<ByteArrayResource> pdf(@PathVariable Long id, @RequestParam String version) {
        var p = service.download(id);
        if (!p.getVersion().equals(version)) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.CONFLICT,
                "Das Programm wurde zwischenzeitlich geändert. Bitte neu laden.");
        return ResponseEntity.ok().contentType(MediaType.APPLICATION_PDF).cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options", "nosniff")
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(p.getDateiname(), StandardCharsets.UTF_8).build().toString())
                .contentLength(p.getDateigroesse()).body(new ByteArrayResource(p.getInhalt()));
    }
}
