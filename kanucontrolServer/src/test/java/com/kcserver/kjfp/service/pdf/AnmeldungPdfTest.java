package com.kcserver.kjfp.service.pdf;

import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.entity.Verein;
import com.kcserver.kjfp.dto.validation.VereinDataStatusDTO;
import com.kcserver.kjfp.entity.planung.Planung;
import com.kcserver.kjfp.entity.planung.PlanungPosition;
import com.kcserver.kjfp.enumtype.FinanzKategorie;
import com.kcserver.kjfp.repository.PlanungRepository;
import com.kcserver.kjfp.service.VereinDataStatusService;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.rendering.PDFRenderer;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.nio.file.Files;
import java.nio.file.Path;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;

class AnmeldungPdfTest {
    @ParameterizedTest
    @ValueSource(strings = {"15.00", "15.50"})
    void teilnehmerbeitragZeigtNurErforderlicheNachkommastellen(String beitrag) throws Exception {
        var service = new PDFAnmeldungFmJemService(null, null);
        try (var doc = Loader.loadPDF(new org.springframework.core.io.ClassPathResource(
                "pdf/antrag_FM-JEM_template.pdf").getInputStream().readAllBytes())) {
            var form = doc.getDocumentCatalog().getAcroForm();
            org.springframework.test.util.ReflectionTestUtils.invokeMethod(service, "setAmount",
                    form, "tn_beitrag", new BigDecimal(beitrag));
            assertThat(form.getField("tn_beitrag").getValueAsString())
                    .isEqualTo(beitrag.equals("15.00") ? "15 €" : "15,50 €");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "1234.56"})
    void downloadEnthaeltStabileBetraegeUndDeutscheDatumsangaben(String kosten) throws Exception {
        var repository = mock(PlanungRepository.class);
        var status = mock(VereinDataStatusService.class);
        var verein = new Verein();
        verein.setName("Testverein");
        var veranstaltung = new Veranstaltung();
        veranstaltung.setVerein(verein);
        var leitung = new com.kcserver.core.entity.Person();
        leitung.setPlz("01234");
        leitung.setOrt("Beispielort");
        veranstaltung.setLeiter(leitung);
        veranstaltung.setName("Testveranstaltung");
        veranstaltung.setBeginnDatum(LocalDate.of(2026, 12, 3));
        veranstaltung.setEndeDatum(LocalDate.of(2026, 12, 7));
        var planung = new Planung();
        planung.setVeranstaltung(veranstaltung);
        var position = new PlanungPosition();
        position.setKategorie(FinanzKategorie.UNTERKUNFT);
        position.setBetrag(new BigDecimal(kosten));
        planung.getPositionen().add(position);
        when(repository.findByVeranstaltungIdWithPositionen(1L)).thenReturn(Optional.of(planung));
        when(status.determineStatus(verein, true)).thenReturn(new VereinDataStatusDTO());
        byte[] bytes = new PDFAnmeldungFmJemService(repository, status).generate(1L);
        try (var doc = Loader.loadPDF(bytes)) {
            var form = doc.getDocumentCatalog().getAcroForm();
            assertThat(form.getField("beginnDatum").getValueAsString()).isEqualTo("03.12.2026");
            assertThat(form.getField("endeDatum").getValueAsString()).isEqualTo("07.12.2026");
            assertThat(form.getField("leitung_plz_ort").getValueAsString()).isEqualTo("01234 Beispielort");
            String expected = kosten.equals("0") ? "0,00 €" : "1.234,56 €";
            for (String name : new String[]{"summe_ausgaben", "summe_einnahmen", "unterkunft_und_verpflegung", "sonstige_einnahmen"}) {
                var field = form.getField(name);
                assertThat(field.getValueAsString()).isEqualTo(expected);
                assertThat(field.getCOSObject().containsKey(COSName.AA)).isFalse();
                assertThat(field.getWidgets()).allSatisfy(widget ->
                        assertThat(widget.getNormalAppearanceStream()).isNotNull());
            }
            for (String name : new String[]{"honorare", "fahrtkosten", "verbrauchsmaterial", "mietkosten",
                    "sonstige_kosten", "kjfp_zuschuss", "summe_TN_beitraege"}) {
                assertThat(form.getField(name).getValueAsString()).isEqualTo("0,00 €");
            }
            assertThat(form.getField("tn_beitrag").getValueAsString()).isEqualTo("0 €");
            assertThat(new org.apache.pdfbox.text.PDFTextStripper().getText(doc))
                    .doesNotContain("€   x");
            assertThat(form.getFields()).isNotEmpty();
            Path directory = Path.of("target/anmeldung-pdf");
            Files.createDirectories(directory);
            Files.write(directory.resolve("anmeldung-" + kosten + ".pdf"), bytes);
            var renderer = new PDFRenderer(doc);
            for (int page = 0; page < doc.getNumberOfPages(); page++) {
                javax.imageio.ImageIO.write(renderer.renderImageWithDPI(page, 100), "png",
                        directory.resolve("anmeldung-" + kosten + "-" + page + ".png").toFile());
            }
        }
    }
}
