package com.kcserver.kjfp.service.pdf;

import com.kcserver.core.util.PersonName;
import com.kcserver.kjfp.entity.planung.Planung;
import com.kcserver.core.entity.Teilnehmer;
import com.kcserver.core.entity.Veranstaltung;
import com.kcserver.kjfp.enumtype.PdfDokumentTyp;
import com.kcserver.kjfp.repository.PlanungRepository;
import com.kcserver.core.repository.TeilnehmerRepository;
import com.kcserver.core.repository.VeranstaltungRepository;
import com.kcserver.kjfp.service.FoerderService;
import com.kcserver.kjfp.service.VeranstaltungDataStatusService;
import com.kcserver.core.validation.ValidationResult;
import com.kcserver.core.validation.ValidationMessage;
import com.kcserver.core.validation.ValidationSeverity;
import com.kcserver.core.validation.ValidationTarget;
import com.kcserver.kjfp.repository.abrechnung.AbrechnungBelegRepository;
import com.kcserver.kjfp.repository.abrechnung.AbrechnungBuchungRepository;
import com.kcserver.kjfp.repository.zahlungsnachweis.ZahlungsnachweisRepository;
import com.kcserver.kjfp.repository.fahrkosten.ReisekostenabrechnungRepository;
import com.kcserver.kjfp.service.VereinDataStatusService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Period;
import java.util.List;
import java.util.Objects;
import com.kcserver.kjfp.dto.validation.DataStatus;
import com.kcserver.kjfp.dto.validation.VereinDataStatusDTO;


@Service
@RequiredArgsConstructor
public class DokumentValidationService {

    private final VeranstaltungRepository veranstaltungRepository;
    private final TeilnehmerRepository teilnehmerRepository;
    private final PlanungRepository planungRepository;
    private final AbrechnungBuchungRepository abrechnungBuchungRepository;
    private final AbrechnungBelegRepository abrechnungBelegRepository;
    private final ZahlungsnachweisRepository zahlungsnachweisRepository;
    private final ReisekostenabrechnungRepository reisekostenabrechnungRepository;
    private final VereinDataStatusService vereinDataStatusService;
    private final FoerderService foerderService;
    private final VeranstaltungDataStatusService veranstaltungDataStatusService;


    public ValidationResult validate(Long veranstaltungId, PdfDokumentTyp dokumentTyp) {
        Veranstaltung v = veranstaltungRepository.findByIdWithRelations(veranstaltungId).orElseThrow();
        List<Teilnehmer> teilnehmer = teilnehmerRepository.findAllKjfpWithPerson(veranstaltungId);
        ValidationResult result = new ValidationResult();
        switch (dokumentTyp) {
            case ANMELDUNG -> {
                validateLeiter(v, result);
                validatePlanung(v, result);
                if (v.getVerein() == null) {
                    error(result, "VEREIN_MISSING", "Kein Verein hinterlegt.", v, "EVENT", v.getId(), "verein", null);
                } else {
                    var status = vereinDataStatusService.determineStatus(v.getVerein(), true);
                    status.getFields().forEach((field, detail) -> {
                        if (detail.getStatus() == DataStatus.ERROR || detail.getStatus() == DataStatus.WARNING) {
                            result.add(new ValidationMessage(
                                    detail.getStatus() == DataStatus.ERROR
                                            ? ValidationSeverity.ERROR
                                            : ValidationSeverity.WARNING,
                                    detail.getMessage(), field, false, "VEREIN_" + field.toUpperCase(java.util.Locale.ROOT),
                                    vereinTarget(v, field)));

                        }
                    });
                }
            }
            case ERHEBUNGSBOGEN, ABRECHNUNG, TEILNEHMERLISTE -> {
                validateLeiter(v, result);
                if (v.getVerein() == null) {
                    error(result, "VEREIN_MISSING", "Kein Verein hinterlegt.", v, "EVENT", v.getId(), "verein", null);
                } else if (isBlank(v.getVerein().getPlz())) {
                    error(result, "VEREIN_PLZ", "Beim Verein fehlt die PLZ.", v, "CLUB", v.getVerein().getId(), "plz", null);
                }
                for (var t : teilnehmer) {
                    var p = t.getPerson();
                    if (p == null) continue;
                    String name = PersonName.givenFirst(p.getName(), p.getVorname());
                    if (p.getGeburtsdatum() == null) {
                        error(result, "PERSON_GEBURTSDATUM", "Geburtsdatum fehlt bei " + name, v, "PERSON", p.getId(), "geburtsdatum", null);
                    }
                    if (dokumentTyp == PdfDokumentTyp.TEILNEHMERLISTE) {
                        if (isBlank(p.getPlz())) error(result, "PERSON_PLZ", "PLZ fehlt bei " + name, v, "PERSON", p.getId(), "plz", null);
                        if (isBlank(p.getOrt())) error(result, "PERSON_ORT", "Ort fehlt bei " + name, v, "PERSON", p.getId(), "ort", null);
                    }
                }
                long count = teilnehmer.stream().map(Teilnehmer::getPerson).filter(Objects::nonNull)
                        .filter(p -> p.getGeburtsdatum() != null).filter(p -> {
                            int alter = Period.between(p.getGeburtsdatum(), v.getBeginnDatum()).getYears();
                            return alter >= 6 && alter <= 20;
                        }).count();
                if (count < 7) error(result, "TEILNEHMER_FOERDERFAEHIG", "Es sind nur " + count
                        + " förderfähige Teilnehmer vorhanden. Erforderlich sind mindestens 7 Teilnehmer im Alter von 6 bis einschließlich 20 Jahren.",
                        v, "PARTICIPANTS", v.getId(), null, null);
                if (dokumentTyp == PdfDokumentTyp.ABRECHNUNG) {
                    if (!abrechnungBuchungRepository.existsByBeleg_Abrechnung_Veranstaltung_Id(v.getId())) {
                        error(result, "BUCHUNGEN_MISSING", "Es wurden noch keine Buchungen erfasst.", v, "ACCOUNTING", v.getId(), null, null);
                    } else {
                        if (!abrechnungBuchungRepository.existsKosten(v.getId())) error(result, "IST_KOSTEN", "Es wurden keine Ist-Kosten erfasst.", v, "ACCOUNTING", v.getId(), null, null);
                        if (!abrechnungBuchungRepository.existsEinnahmen(v.getId())) error(result, "IST_EINNAHMEN", "Es wurden keine Ist-Einnahmen erfasst.", v, "ACCOUNTING", v.getId(), null, null);
                    }
                    if (!foerderService.hatGueltigenFoerdersatz(v)) error(result, "FOERDERSATZ_MISSING",
                            "Für die Veranstaltung ist noch kein gültiger Fördersatz hinterlegt. Der KJFP-Zuschuss wurde deshalb vorübergehend mit dem Planungssatz von 10,00 € berechnet. Die PDF-Ausgabe der Abrechnung ist erst möglich, wenn der gültige Fördersatz hinterlegt wurde.",
                            v, "CONFIGURATION", null, null, "foerdersaetze");
                }
            }
            case BELEGE -> {
                if (!abrechnungBelegRepository.existsByVeranstaltungId(v.getId())) error(result, "BELEGE_MISSING", "Es wurden noch keine Belege erfasst.", v, "ACCOUNTING", v.getId(), null, null);
            }
            case REISEKOSTENABRECHNUNG -> {
                if (!reisekostenabrechnungRepository.existsByVeranstaltungId(v.getId())) error(result, "FAHRKOSTEN_MISSING", "Es wurde noch keine Fahrkostenabrechnung erfasst.", v, "TRAVEL_COSTS", v.getId(), null, null);
            }
            case ZAHLUNGSNACHWEISE -> {
                if (!zahlungsnachweisRepository.existsByVeranstaltungId(v.getId())) error(result, "ZAHLUNGSNACHWEISE_MISSING", "Es wurden noch keine Zahlungsnachweise erfasst.", v, "CONTRIBUTIONS", v.getId(), null, null);
            }
            default -> { /* Datenkontrolle und bisher ungeprüfte Dokumente bleiben unverändert. */ }
        }
        validateVeranstalterWarnings(v, result);
        validateTeilnehmerWarnings(v, result);
        return result;
    }

    private ValidationTarget vereinTarget(Veranstaltung v, String field) {
        String personField = switch (field) {
            case "kontoinhaberGeburtsdatum" -> "geburtsdatum";
            case "kontoinhaberStrasse" -> "strasse";
            case "kontoinhaberPlz" -> "plz";
            case "kontoinhaberOrt" -> "ort";
            case "kontoinhaberBankName" -> "bankName";
            case "kontoinhaberIban" -> "iban";
            case "kontoinhaberBic" -> "bic";
            default -> null;
        };
        if (personField != null && v.getVerein().getKontoinhaber() != null) {
            return target(v, "PERSON", v.getVerein().getKontoinhaber().getId(), personField, null);
        }
        return target(v, "CLUB", v.getVerein().getId(), field, null);
    }

    private ValidationTarget target(Veranstaltung v, String type, Long id, String field, String section) {
        return new ValidationTarget(type, id, v.getId(), field, section);
    }
    private void error(ValidationResult result, String code, String message, Veranstaltung v, String type, Long id, String field, String section) {
        result.add(new ValidationMessage(
                ValidationSeverity.ERROR, message, field, false, code, target(v, type, id, field, section)));
    }
    private boolean isBlank(String value) { return value == null || value.isBlank(); }

    private void validateLeiter(Veranstaltung v, ValidationResult result) {
        if (v.getLeiter() == null) {
            error(result, "LEITER_MISSING", "Kein Leiter hinterlegt.", v, "EVENT", v.getId(), "leiter", null);
            return;
        }
        if (isBlank(v.getLeiter().getStrasse())) error(result, "LEITER_STRASSE", "Beim Leiter fehlt die Anschrift.", v, "PERSON", v.getLeiter().getId(), "strasse", null);
        if (isBlank(v.getLeiter().getTelefon())) error(result, "LEITER_TELEFON", "Beim Leiter fehlt die Telefonnummer.", v, "PERSON", v.getLeiter().getId(), "telefon", null);
    }

    private void validatePlanung(Veranstaltung v, ValidationResult result) {
        Planung p = planungRepository.findByVeranstaltungIdWithPositionen(v.getId()).orElse(null);
        if (p == null) {
            error(result, "PLANUNG_MISSING", "Es wurde noch keine Planung erfasst.", v, "PLANNING", v.getId(), null, null);
            return;
        }
        boolean kosten = p.getPositionen().stream().filter(x -> x.getKategorie().isKosten()).anyMatch(x -> x.getBetrag() != null && x.getBetrag().signum() > 0);
        boolean einnahmen = p.getPositionen().stream().filter(x -> x.getKategorie().isEinnahme()).anyMatch(x -> x.getBetrag() != null && x.getBetrag().signum() > 0);
        if (!kosten) error(result, "PLANUNG_KOSTEN", "Es wurden keine geplanten Kosten erfasst.", v, "PLANNING", v.getId(), null, null);
        if (!einnahmen) error(result, "PLANUNG_EINNAHMEN", "Es wurden keine geplanten Einnahmen erfasst.", v, "PLANNING", v.getId(), null, null);
    }

    private void validateVeranstalterWarnings(Veranstaltung v, ValidationResult result) {
        if (v.getVerein() == null) return;
        vereinDataStatusService.determineStatus(v.getVerein(), true).getFields().forEach((field, status) -> {
            if ("schutzkonzept".equals(field) && status.getStatus() == DataStatus.WARNING) {
                result.add(new ValidationMessage(
                        ValidationSeverity.WARNING, status.getMessage(), field, false,
                        "VEREIN_SCHUTZKONZEPT", target(v, "CLUB", v.getVerein().getId(), field, null)));
            }
        });
    }

    private void validateTeilnehmerWarnings(Veranstaltung v, ValidationResult result) {
        var personen = veranstaltungDataStatusService.getPersonenMitFehlendemEfz(v);
        for (var person : personen) {
            result.add(new ValidationMessage(
                    ValidationSeverity.WARNING,
                    "Kein gültiges eFZ bei " + PersonName.givenFirst(person.getName(), person.getVorname()),
                    "efz", false, "PERSON_EFZ", target(v, "PERSON", person.getId(), "efz", null)));
        }
    }
}
