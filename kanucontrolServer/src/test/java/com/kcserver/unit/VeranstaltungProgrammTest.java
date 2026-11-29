package com.kcserver.unit;

import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.repository.VeranstaltungRepository;
import com.kcserver.kjfp.entity.VeranstaltungProgramm;
import com.kcserver.kjfp.repository.VeranstaltungProgrammRepository;
import com.kcserver.kjfp.service.VeranstaltungProgrammService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.*;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.encryption.*;
import org.apache.pdfbox.pdmodel.font.*;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.util.Optional;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class VeranstaltungProgrammTest {
    VeranstaltungRepository events = mock(VeranstaltungRepository.class);
    VeranstaltungProgrammRepository repository = mock(VeranstaltungProgrammRepository.class);
    VeranstaltungProgrammService service = new VeranstaltungProgrammService(events, repository);
    @BeforeEach void setup() {
        when(events.existsById(42L)).thenReturn(true);
        when(events.findByIdForUpdate(42L)).thenReturn(Optional.of(new Veranstaltung()));
        when(repository.save(any())).thenAnswer(i -> i.getArgument(0));
    }
    static byte[] pdf(boolean encrypted) throws Exception {
        try (var doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            for (String text : new String[]{"Abschlussbericht Seite 1", "Programm Seite 2"}) {
                var page = new PDPage(new PDRectangle(700, 400)); page.setRotation(90); doc.addPage(page);
                try (var stream = new PDPageContentStream(doc, page)) {
                    stream.beginText(); stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 14);
                    stream.newLineAtOffset(30, 300); stream.showText(text); stream.endText();
                }
            }
            if (encrypted) doc.protect(new StandardProtectionPolicy("owner", "secret", new AccessPermission()));
            doc.save(out); return out.toByteArray();
        }
    }
    MockMultipartFile file(String name, byte[] data) { return new MockMultipartFile("file", name, "application/pdf", data); }
    @Test void uploadSpeichertOriginalPdfUndMetadaten() throws Exception {
        byte[] bytes = pdf(false);
        var info = service.upload(42L, file("../../Bericht.pdf", bytes), null);
        assertThat(info.dateiname()).isEqualTo("Bericht.pdf"); assertThat(info.seiten()).isEqualTo(2);
        assertThat(info.dateigroesse()).isEqualTo(bytes.length); assertThat(info.version()).isNotBlank();
        var captor = org.mockito.ArgumentCaptor.forClass(VeranstaltungProgramm.class);
        verify(repository).save(captor.capture()); assertThat(captor.getValue().getInhalt()).isEqualTo(bytes);
        assertThat(captor.getValue().getVeranstaltungId()).isEqualTo(42L);
    }
    @Test void ungueltigeLeereZuGrosseUndVerschluesselteDateienWerdenAbgelehnt() throws Exception {
        for (byte[] bytes : new byte[][]{new byte[0], "kein PDF".getBytes(), new byte[(int)VeranstaltungProgrammService.MAX_BYTES + 1], pdf(true)}) {
            assertThatThrownBy(() -> service.upload(42L, file("falsch.pdf", bytes), null))
                    .isInstanceOf(ResponseStatusException.class).satisfies(e -> assertThat(((ResponseStatusException)e).getStatusCode().value()).isEqualTo(400));
        }
        try (var doc = new PDDocument(); var out = new ByteArrayOutputStream()) {
            doc.save(out);
            assertThatThrownBy(() -> service.upload(42L, file("leer.pdf", out.toByteArray()), null)).isInstanceOf(ResponseStatusException.class);
        }
        verify(repository, never()).save(any());
    }
    @Test void ersetzenUndLoeschenVerlangenDenGesehenenStand() throws Exception {
        var p = new VeranstaltungProgramm(); p.setVersion("alt"); p.setInhalt(pdf(false));
        when(repository.findById(42L)).thenReturn(Optional.of(p));
        assertThatThrownBy(() -> service.upload(42L, file("neu.pdf", pdf(false)), null)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.delete(42L, "fremd")).isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).save(any()); verify(repository, never()).delete(any());
        var info = service.upload(42L, file("neu.pdf", pdf(false)), "alt");
        assertThat(info.version()).isNotEqualTo("alt");
        service.delete(42L, info.version()); verify(repository).delete(p);
    }
    @Test void fremdeOderFehlendeVeranstaltungGibt404() {
        assertThatThrownBy(() -> service.metadata(999L)).isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.download(999L)).isInstanceOf(ResponseStatusException.class);
        verify(repository, never()).findById(999L);
    }
    @Test void nurAbrechnungErhaeltAlleSeitenHintenMitOriginalformat() throws Exception {
        var p = new VeranstaltungProgramm(); p.setInhalt(pdf(false));
        when(repository.findById(42L)).thenReturn(Optional.of(p));
        try (var abrechnung = new PDDocument(); var out = new ByteArrayOutputStream()) {
            var page = new PDPage(PDRectangle.A4); abrechnung.addPage(page);
            try (var stream = new PDPageContentStream(abrechnung, page)) {
                stream.beginText(); stream.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 14);
                stream.newLineAtOffset(30, 700); stream.showText("Abrechnung zuerst"); stream.endText();
            }
            service.appendTo(42L, abrechnung); abrechnung.save(out);
            Path path = Path.of(System.getProperty("java.io.tmpdir"), "kanucontrol-programm-abrechnung-test.pdf"); Files.write(path, out.toByteArray());
            try (var result = Loader.loadPDF(out.toByteArray())) {
                assertThat(result.getNumberOfPages()).isEqualTo(3);
                assertThat(result.getPage(1).getRotation()).isEqualTo(90);
                assertThat(result.getPage(2).getMediaBox().getWidth()).isEqualTo(700);
                // Text extraction normalizes rotated text differently; inspect order without rotation.
                result.getPages().forEach(p2 -> p2.setRotation(0));
                String text = new PDFTextStripper().getText(result);
                assertThat(text.indexOf("Abrechnung zuerst")).isLessThan(text.indexOf("Abschlussbericht Seite 1"));
                assertThat(text.indexOf("Abschlussbericht Seite 1")).isLessThan(text.indexOf("Programm Seite 2"));
            }
        }
    }
    @Test void ohneAnhangBleibtAbrechnungUnveraendert() throws Exception {
        try (var doc = new PDDocument()) {
            doc.addPage(new PDPage()); service.appendTo(42L, doc); assertThat(doc.getNumberOfPages()).isEqualTo(1);
        }
        assertThat(service.metadata(42L)).isNull();
    }
    @Test void echteAbrechnungsErzeugungHaengtProgrammAnUndErhaeltFormular() throws Exception {
        var teilnehmer = mock(com.kcserver.core.repository.TeilnehmerRepository.class);
        var abrechnungen = mock(com.kcserver.kjfp.repository.abrechnung.AbrechnungRepository.class);
        var buchungen = mock(com.kcserver.kjfp.repository.abrechnung.AbrechnungBuchungRepository.class);
        var foerderung = mock(com.kcserver.kjfp.service.FoerderService.class);
        var sync = mock(com.kcserver.kjfp.service.abrechnung.AbrechnungSynchronisationsService.class);
        var reisen = mock(com.kcserver.kjfp.repository.fahrkosten.ReisekostenabrechnungRepository.class);
        var nachweise = mock(com.kcserver.kjfp.repository.zahlungsnachweis.ZahlungsnachweisRepository.class);
        var validator = mock(com.kcserver.kjfp.validation.VeranstaltungValidator.class);
        var event = new Veranstaltung(); event.setId(42L); event.setName("Testabschluss");
        event.setTyp(com.kcserver.kjfp.enumtype.VeranstaltungTyp.FM);
        var verein = new com.kcserver.core.entity.Verein(); verein.setName("Testverein"); event.setVerein(verein);
        when(events.findByIdWithRelations(42L)).thenReturn(Optional.of(event));
        when(foerderung.berechneAngewandtenFoerdersatz(event)).thenReturn(java.math.BigDecimal.ZERO);
        when(reisen.sumGesamtBetragByVeranstaltung(42L)).thenReturn(java.math.BigDecimal.ZERO);
        var generator = new com.kcserver.kjfp.service.pdf.PDFAbrechnungService(events, teilnehmer, abrechnungen, buchungen,
                foerderung, sync, reisen, nachweise, validator, new com.kcserver.kjfp.service.finanz.FinanzService(), service);
        int formularSeiten;
        try (var original = Loader.loadPDF(generator.generate(42L))) { formularSeiten = original.getNumberOfPages(); }
        var programm = new VeranstaltungProgramm(); programm.setInhalt(pdf(false));
        when(repository.findById(42L)).thenReturn(Optional.of(programm));
        byte[] combined = generator.generate(42L);
        Files.write(Path.of(System.getProperty("java.io.tmpdir"), "kanucontrol-echte-abrechnung-programm-test.pdf"), combined);
        try (var result = Loader.loadPDF(combined)) {
            assertThat(result.getNumberOfPages()).isEqualTo(formularSeiten + 2);
            assertThat(result.getDocumentCatalog().getAcroForm().getField("veranstalter_name").getValueAsString()).isEqualTo("Testverein");
            assertThat(result.getPage(formularSeiten).getRotation()).isEqualTo(90);
            result.getPage(formularSeiten).setRotation(0);
            var stripper = new PDFTextStripper(); stripper.setStartPage(formularSeiten + 1); stripper.setEndPage(formularSeiten + 1);
            assertThat(stripper.getText(result)).contains("Abschlussbericht Seite 1");
        }
    }

}
