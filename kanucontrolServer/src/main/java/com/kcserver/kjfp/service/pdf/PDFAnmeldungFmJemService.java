package com.kcserver.kjfp.service.pdf;

import com.kcserver.core.util.PersonName;
import com.kcserver.kjfp.dto.validation.DataStatus;
import com.kcserver.kjfp.dto.validation.VereinDataStatusDTO;
import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.core.exception.ErrorMessages;
import com.kcserver.kjfp.service.VereinDataStatusService;
import lombok.RequiredArgsConstructor;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDField;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;

import static com.kcserver.core.util.StringUtils.heute;
import static com.kcserver.core.util.StringUtils.join;
import com.kcserver.kjfp.entity.planung.Planung;
import com.kcserver.kjfp.entity.planung.PlanungPosition;
import com.kcserver.kjfp.enumtype.FinanzKategorie;
import com.kcserver.kjfp.repository.PlanungRepository;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.temporal.ChronoUnit;
import java.time.format.DateTimeFormatter;
import org.apache.pdfbox.cos.COSName;
import org.springframework.transaction.annotation.Transactional;

import com.kcserver.core.util.CurrencyUtil;
import com.kcserver.kjfp.enumtype.PdfDokumentTyp;
import com.kcserver.core.util.PdfFilenameUtil;
import org.springframework.util.StreamUtils;
import org.springframework.web.server.ResponseStatusException;

@Service
@RequiredArgsConstructor
public class PDFAnmeldungFmJemService {

    private final PlanungRepository planungRepository;
    private final VereinDataStatusService vereinDataStatusService;

    @Transactional(readOnly = true)
    public byte[] generate(Long veranstaltungId) {

        Planung planung =
                planungRepository
                        .findByVeranstaltungIdWithPositionen(veranstaltungId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                ErrorMessages.NO_PLANUNG_FOR_VERANSTALTUNG
                        ));

        Veranstaltung v = planung.getVeranstaltung();

        VereinDataStatusDTO dataStatus =
                vereinDataStatusService.determineStatus(
                        v.getVerein(),
                        true
                );

        if (dataStatus.getStatus() == DataStatus.ERROR) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    ErrorMessages.VEREIN_DATA_INCOMPLETE
            );
        }

        try (
                PDDocument doc = Loader.loadPDF(
                        StreamUtils.copyToByteArray(
                                new ClassPathResource(
                                        "pdf/antrag_FM-JEM_template.pdf"
                                ).getInputStream()
                        )
                );
                ByteArrayOutputStream out =
                        new ByteArrayOutputStream()
        ) {

            PDAcroForm form = doc.getDocumentCatalog().getAcroForm();


            /* ================= Verein ================= */

            var verein = v.getVerein();

            set(form, "ausrichter", verein.getName());
            set(form, "ausrichter_telefon", verein.getTelefon());
            set(form, "ausrichter_bank_name", verein.getBankName());
            set(form, "ausrichter_iban", verein.getIban());
            set(form, "ausrichter_bic", verein.getBic());

            String plzOrt = (v.getVerein().getPlz() != null ? v.getVerein().getPlz() : "")
                    + " "
                    + (v.getVerein().getOrt() != null ? v.getVerein().getOrt() : "");

            set(form, "ausrichter_plz_ort", plzOrt.trim());
            set(form, "ausrichter_anschrift", v.getVerein().getStrasse());

            /* =========================
   KONTOINHABER
   ========================= */

            if (v.getVerein().getKontoinhaber() != null) {

                var k = v.getVerein().getKontoinhaber();

                set(form, "kontoinhaber_name",
                        PersonName.givenFirst(k.getName(), k.getVorname()));

                set(form, "kontoinhaber_anschrift", k.getStrasse());

                set(form, "kontoinhaber_plz_ort",
                        join(" ", k.getPlz(), k.getOrt()));
            }

            /* =========================
   LEITUNG
   ========================= */

            if (v.getLeiter() != null) {

                var l = v.getLeiter();

                set(form, "leitung_name",
                        PersonName.givenFirst(l.getName(), l.getVorname()));

                set(form, "leitung_anschrift", l.getStrasse());

                set(form, "leitung_plz_ort",
                        join(" ", l.getPlz(), l.getOrt()));

                set(form, "leitung_telefon", l.getTelefon());

                set(form, "leitung_telefon_festnetz", l.getTelefonFestnetz());

                set(form, "leitung_email", l.getEmail());
            }

            /* ================= Veranstaltung ================= */

            set(form, "veranstaltung_name", v.getName());
            set(form, "art_der_unterkunft", unterkunft(v));
            set(form, "art_der_verpflegung", verpflegung(v));

            String ortLand = (v.getOrt() != null ? v.getOrt() : "")
                    + (v.getCountryCode() != null ? " (" + v.getCountryCode().name() + ")" : "");

            set(form, "ort_und_land_der_veranstaltung", ortLand);

            set(form, "beginnDatum", v.getBeginnDatum().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));
            set(form, "endeDatum", v.getEndeDatum().format(DateTimeFormatter.ofPattern("dd.MM.yyyy")));

            long tage = ChronoUnit.DAYS.between(
                    v.getBeginnDatum(),
                    v.getEndeDatum()
            ) + 1;

            set(form, "dauer_tage", String.valueOf(tage));


            /* ================= Teilnehmer ================= */

            Integer m = planung.getGeplanteTeilnehmerMaennlich();
            Integer w = planung.getGeplanteTeilnehmerWeiblich();

            set(form, "anz_tn_foerder_maennlich", m);
            set(form, "anz_tn_foerder_weiblich", w);
            set(form, "summe_tn_foerder", (m != null ? m : 0) + (w != null ? w : 0));


            /* ================= Mitarbeiter ================= */

            Integer mm = planung.getGeplanteMitarbeiterMaennlich();
            Integer mw = planung.getGeplanteMitarbeiterWeiblich();

            set(form, "anz_mitarbeiter_maennlich", mm);
            set(form, "anz_mitarbeiter_weiblich", mw);
            set(form, "summe_mitarbeiter", (mm != null ? mm : 0) + (mw != null ? mw : 0));

            set(form, "ort_datum",
                    join(", ", v.getVerein().getOrt(), heute()));

            /* =========================
               PLAN-KOSTEN / EINNAHMEN
               ========================= */

                BigDecimal unterkunftVerpflegung = sum(
                        planung,
                        FinanzKategorie.UNTERKUNFT,
                        FinanzKategorie.VERPFLEGUNG
                );

                BigDecimal honorare = sum(
                        planung,
                        FinanzKategorie.HONORARE
                );

                BigDecimal fahrkosten = sum(
                        planung,
                        FinanzKategorie.FAHRKOSTEN
                );

                BigDecimal verbrauchsmaterial = sum(
                        planung,
                        FinanzKategorie.VERBRAUCHSMATERIAL
                );

                BigDecimal mietkosten = sum(
                        planung,
                        FinanzKategorie.MIETE
                );

                // Die Anmeldevorlage hat keine eigene Zeile für Kultur / Programm.
                BigDecimal sonstigeKosten = sum(
                        planung,
                        FinanzKategorie.KULTUR,
                        FinanzKategorie.SONSTIGE_KOSTEN
                );

                BigDecimal tnBeitragUnter21 =
                        planung.getTeilnehmerBeitragUnter21Jahre() != null
                                ? planung.getTeilnehmerBeitragUnter21Jahre()
                                : BigDecimal.ZERO;
                BigDecimal mitarbeiterBeitrag =
                    planung.getMitarbeiterBeitrag() != null
                            ? planung.getMitarbeiterBeitrag()
                            : BigDecimal.ZERO;

                BigDecimal sonstigeEinnahmen = sum(
                        planung,
                        FinanzKategorie.SONSTIGE_EINNAHMEN
                );

                BigDecimal kjfp = sum(
                        planung,
                        FinanzKategorie.KJFP_ZUSCHUSS
                );

                /* ================= PDF FELDER ================= */

                setAmount(form, "unterkunft_und_verpflegung", unterkunftVerpflegung);

                setAmount(form, "honorare", honorare);

                setAmount(form, "fahrtkosten", fahrkosten);

                setAmount(form, "verbrauchsmaterial", verbrauchsmaterial);

                setAmount(form, "mietkosten", mietkosten);

                setAmount(form, "sonstige_kosten", sonstigeKosten);

                setAmount(form, "kjfp_zuschuss", kjfp);

                /* Teilnehmerbeiträge Gesamt */

            int anzahlTeilnehmer =
                    (m != null ? m : 0)
                            + (w != null ? w : 0)
                            + (planung.getGeplanteTeilnehmerDivers() != null
                            ? planung.getGeplanteTeilnehmerDivers() : 0);

            int anzahlMitarbeiter =
                    (mm != null ? mm : 0)
                            + (mw != null ? mw : 0)
                            + (planung.getGeplanteMitarbeiterDivers() != null
                            ? planung.getGeplanteMitarbeiterDivers() : 0);

            BigDecimal summeTnBeitraege =
                    tnBeitragUnter21.multiply(BigDecimal.valueOf(anzahlTeilnehmer))
                            .add(
                                    mitarbeiterBeitrag.multiply(BigDecimal.valueOf(anzahlMitarbeiter))
                            );

            int gesamtPersonen = anzahlTeilnehmer + anzahlMitarbeiter;

            set(form, "anz_tn", gesamtPersonen);


            setAmount(form, "summe_TN_beitraege", summeTnBeitraege);

            BigDecimal formularBeitrag = BigDecimal.ZERO;

            if (gesamtPersonen > 0) {
                formularBeitrag = summeTnBeitraege.divide(
                        BigDecimal.valueOf(gesamtPersonen),
                        2,
                        RoundingMode.HALF_UP
                );
            }

            setAmount(form, "tn_beitrag", formularBeitrag);

                /* Summen */

                BigDecimal summeAusgaben =
                        unterkunftVerpflegung
                                .add(honorare)
                                .add(fahrkosten)
                                .add(verbrauchsmaterial)
                                .add(mietkosten)
                                .add(sonstigeKosten);

                BigDecimal summeEinnahmen =
                        summeTnBeitraege
                                .add(sonstigeEinnahmen)
                                .add(kjfp);

            // Eigenanteil berechnen

            BigDecimal eigenanteil = summeAusgaben
                    .subtract(summeEinnahmen);

            // Im Formular werden die sonstigen Einnahmen inkl. Eigenanteil ausgewiesen
            BigDecimal sonstigeEinnahmenGesamt = sonstigeEinnahmen.add(eigenanteil);

            setAmount(form, "sonstige_einnahmen", sonstigeEinnahmenGesamt);

            setAmount(form, "summe_ausgaben", summeAusgaben);

            BigDecimal gesamtSummeinnahmen =
                    summeEinnahmen
                            .add(eigenanteil);

            setAmount(form, "summe_einnahmen", gesamtSummeinnahmen);

            /* ❗ NICHT flatten → Formular bleibt editierbar */

            String filename = PdfFilenameUtil.build(
                    java.time.LocalDate.now(),
                    PdfDokumentTyp.ANMELDUNG,
                    v
            );

            doc.getDocumentInformation().setTitle(filename);
            doc.getDocumentInformation().setAuthor("KanuControl");
            doc.getDocumentInformation().setCreator("KanuControl");

            ProgrammentwurfPdf.append(doc, v);
            doc.save(out);
            return out.toByteArray();

        } catch (Exception e) {
            throw new RuntimeException("Anmeldung FM/JEM PDF konnte nicht erzeugt werden", e);
        }
    }

    /* =========================================================
       Helper
       ========================================================= */

    private void setAmount(PDAcroForm form, String fieldName, BigDecimal value) {
        PDField field = form.getField(fieldName);
        if (field != null && field.getActions() != null) {
            // Beträge sind bereits deutsch formatiert. AFNumber_Format interpretiert
            // diese je nach PDF-Viewer erneut und kann daraus NaN erzeugen.
            var actions = field.getActions();
            actions.setF(null);
            actions.setK(null);
            if (actions.getCOSObject().size() == 0) {
                field.getCOSObject().removeItem(COSName.AA);
            }
        }
        String amount = CurrencyUtil.decimal(value);
        if ("tn_beitrag".equals(fieldName) && amount.endsWith(",00")) {
            amount = amount.substring(0, amount.length() - 3);
        }
        set(form, fieldName, amount + " €");
    }

    private void set(PDAcroForm form, String fieldName, Object value) {
        try {
            PDField field = form.getField(fieldName);

            if (field == null) {
                System.out.println("PDF-Feld fehlt: " + fieldName);
                return;
            }

            if (value != null) {
                field.setValue(String.valueOf(value));
            }

        } catch (Exception e) {
            throw new RuntimeException(
                    "Fehler beim Setzen des PDF-Feldes '" + fieldName + "' mit Wert '" + value + "'",
                    e
            );
        }
    }

    private BigDecimal sum(
            Planung planung,
            FinanzKategorie... kategorien
    ) {

        BigDecimal result = BigDecimal.ZERO;

        for (PlanungPosition p : planung.getPositionen()) {

            for (FinanzKategorie k : kategorien) {

                if (p.getKategorie() == k
                        && p.getBetrag() != null) {

                    result = result.add(
                            p.getBetrag()
                    );
                }
            }
        }

        return result;
    }

    private String unterkunft(Veranstaltung v) {
        return v.getUnterkunftsart() == null
                ? ""
                : v.getUnterkunftsart().getBezeichnung();
    }

    private String verpflegung(Veranstaltung v) {
        return v.getVerpflegungsmodell() == null
                ? ""
                : v.getVerpflegungsmodell().getBezeichnung();
    }

}