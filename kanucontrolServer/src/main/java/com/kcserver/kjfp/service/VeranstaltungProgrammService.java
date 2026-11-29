package com.kcserver.kjfp.service;

import com.kcserver.core.repository.VeranstaltungRepository;
import com.kcserver.kjfp.entity.VeranstaltungProgramm;
import com.kcserver.kjfp.repository.VeranstaltungProgrammRepository;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.multipdf.PDFMergerUtility;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class VeranstaltungProgrammService {
    public static final long MAX_BYTES = 10 * 1024 * 1024;
    private final VeranstaltungRepository veranstaltungen;
    private final VeranstaltungProgrammRepository programme;

    public record Info(String dateiname, long dateigroesse, int seiten, String version) {}
    private Info info(VeranstaltungProgramm p) {
        return new Info(p.getDateiname(), p.getDateigroesse(), p.getSeiten(), p.getVersion());
    }
    public Info metadata(Long id) {
        requireEvent(id, false);
        return programme.findById(id).map(this::info).orElse(null);
    }
    public VeranstaltungProgramm download(Long id) {
        requireEvent(id, false);
        return programme.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Kein Programm-PDF vorhanden."));
    }
    @Transactional
    public Info upload(Long id, MultipartFile file, String version) {
        if (file == null || file.isEmpty()) throw bad("Bitte eine PDF-Datei auswählen.");
        if (file.getSize() > MAX_BYTES) throw bad("Die PDF darf höchstens 10 MB groß sein.");
        byte[] bytes;
        int seiten;
        try {
            bytes = file.getBytes();
            try (PDDocument pdf = Loader.loadPDF(bytes)) {
                if (pdf.isEncrypted()) throw bad("Bitte eine PDF ohne Passwortschutz hochladen.");
                seiten = pdf.getNumberOfPages();
                if (seiten == 0) throw bad("Die PDF muss mindestens eine Seite enthalten.");
                // Resolve all pages before accepting the file; do not trust its extension/MIME type.
                for (var page : pdf.getPages()) page.getMediaBox();
            }
        } catch (IOException | IllegalArgumentException e) {
            throw bad("Die Datei ist keine lesbare, unverschlüsselte PDF.");
        }
        requireEvent(id, true);
        var existing = programme.findById(id);
        checkVersion(existing.map(VeranstaltungProgramm::getVersion).orElse(null), version);
        var p = existing.orElseGet(VeranstaltungProgramm::new);
        p.setVeranstaltungId(id);
        String name = Objects.requireNonNullElse(file.getOriginalFilename(), "Programm.pdf").replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").strip();
        if (name.isBlank()) name = "Programm.pdf";
        if (!name.toLowerCase(java.util.Locale.ROOT).endsWith(".pdf")) name += ".pdf";
        if (name.length() > 255) name = name.substring(0, 251) + ".pdf";
        p.setDateiname(name);
        p.setDateigroesse(bytes.length);
        p.setSeiten(seiten);
        p.setInhalt(bytes);
        p.setVersion(UUID.randomUUID().toString());
        return info(programme.save(p));
    }
    @Transactional
    public void delete(Long id, String version) {
        requireEvent(id, true);
        var p = programme.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Das Programm wurde bereits entfernt. Bitte neu laden."));
        checkVersion(p.getVersion(), version);
        programme.delete(p);
    }
    /** Append the saved final report only to Abrechnung, preserving page order, size and rotation. */
    public void appendTo(Long id, PDDocument abrechnung) throws IOException {
        var programm = programme.findById(id);
        if (programm.isEmpty()) return;
        try (PDDocument source = Loader.loadPDF(programm.get().getInhalt())) {
            var form = source.getDocumentCatalog().getAcroForm();
            if (form != null) form.flatten();
            new PDFMergerUtility().appendDocument(abrechnung, source);
        }
    }
    private void requireEvent(Long id, boolean lock) {
        if (lock ? veranstaltungen.findByIdForUpdate(id).isEmpty() : !veranstaltungen.existsById(id))
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Veranstaltung nicht gefunden.");
    }
    private void checkVersion(String current, String expected) {
        if (!Objects.equals(current, expected)) throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Das Programm wurde zwischenzeitlich geändert. Bitte neu laden und erneut prüfen.");
    }
    private ResponseStatusException bad(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }
}
