package com.kcserver.core.membertransfer;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.kcserver.core.dto.person.PersonSaveDTO;
import com.kcserver.core.entity.*;
import com.kcserver.core.enumtype.TeilnehmerRolle;
import com.kcserver.core.mapper.PersonMapper;
import com.kcserver.core.repository.*;
import com.kcserver.core.service.MitgliedService;
import com.kcserver.core.service.TeilnehmerService;
import com.kcserver.core.service.person.*;
import com.kcserver.core.tenancy.TenantContext;
import com.kcserver.core.validation.OnCreate;
import com.kcserver.core.validation.OnUpdate;
import com.kcserver.kjfp.repository.PersonRepository;
import com.kcserver.kjfp.service.teilnehmer.KjfpTeilnehmerService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.validation.Validator;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import static com.kcserver.core.membertransfer.MemberTransferDTOs.*;

/** One preview/execute pipeline shared by membership and participant entry points. */
@Service
@RequiredArgsConstructor
@Slf4j
public class MemberTransferService {
    public static final String FORMAT = "KanuControl-Personen";
    static final List<String> FIELDS = List.of("name", "vorname", "geburtsdatum", "sex", "email",
            "telefon", "telefonFestnetz", "strasse", "plz", "ort", "countryCode", "bankName", "iban", "bic", "efz", "aktiv");
    private final PersonRepository people;
    private final VereinRepository clubs;
    private final VeranstaltungRepository events;
    private final TeilnehmerRepository participants;
    private final PersonService personService;
    private final MitgliedService membershipService;
    private final TeilnehmerService participantService;
    private final KjfpTeilnehmerService kjfpService;
    private final PersonDataStatusService dataStatus;
    private final PersonMapper personMapper;
    private final ObjectMapper json;
    private final Validator validator;
    private final MemberTransferSecurity security;
    private final EntityManager em;
    private final MemberImportAuditService audit;
    private final com.kcserver.kjfp.repository.abrechnung.AbrechnungRepository settlements;
    // Bounded, short lived previews contain personal data; never logged or persisted before confirmation.
    private final Map<String, Ticket> tickets = new ConcurrentHashMap<>();
    private record Ticket(String owner, Instant expires, Request request, Preview preview, String fingerprint) {}
    private record ResolvedClub(Verein verein, Club input) {}

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 60_000)
    public void purgeExpiredPreviews() {
        tickets.entrySet().removeIf(e -> e.getValue().expires().isBefore(Instant.now()));
    }

    @Transactional(readOnly = true)
    public Document exportPeople(List<Long> ids) {
        security.people();
        if (ids == null || ids.isEmpty() || ids.size() > 5000) throw bad("Bitte 1 bis 5000 Personen auswählen.");
        var selected = people.findAllById(new LinkedHashSet<>(ids));
        if (selected.size() != ids.stream().distinct().count() || selected.stream().anyMatch(p -> !p.isKjfpSichtbar()))
            throw bad("Die Auswahl enthält nicht verfügbare Personen.");
        return new Document(FORMAT, 1, selected.stream().sorted(Comparator.comparing(Person::getId))
                .map(p -> new Input(values(p), p.getMitgliedschaften().stream()
                        .sorted(Comparator.comparing(m -> !Boolean.TRUE.equals(m.getHauptVerein())))
                        .map(m -> new Club(m.getVerein().getName(), m.getVerein().getAbk(), m.getFunktion(), Boolean.TRUE.equals(m.getHauptVerein())))
                        .toList(), false, null)).toList());
    }

    @Transactional(readOnly = true)
    public List<Event> eventOptions() {
        security.people();
        return events.findAll().stream().filter(v -> (security.eventAllowed(v, false) || security.eventAllowed(v, true)) && eventEditable(v))
                .map(this::event).toList();
    }

    @Transactional(readOnly = true)
    public Preview preview(Request request) {
        security.people();
        // Defensive copy: a caller cannot mutate a confirmed plan through DTO references.
        Request copy = json.convertValue(request, Request.class);
        Preview preview = analyze(copy);
        synchronized (tickets) {
            tickets.entrySet().removeIf(e -> e.getValue().expires().isBefore(Instant.now()));
            // Keep one current preview per user/tenant, not a full history of every field selection.
            tickets.entrySet().removeIf(e -> e.getValue().owner().equals(security.owner()));
            if (tickets.size() >= 64) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Zu viele offene Importvorschauen.");
            tickets.put(preview.previewId(), new Ticket(security.owner(), Instant.now().plusSeconds(1800),
                    copy, preview, fingerprint(copy, preview)));
        }
        return preview;
    }

    public Summary auditSummary(String previewId) {
        security.people();
        Ticket ticket = tickets.get(previewId == null ? "" : previewId);
        return ticket != null && ticket.owner().equals(security.owner()) ? ticket.preview().summary() : null;
    }

    @Transactional
    public Result execute(String previewId) {
        security.people();
        Ticket ticket = tickets.get(previewId == null ? "" : previewId);
        if (ticket == null || !ticket.owner().equals(security.owner()) || ticket.expires().isBefore(Instant.now()))
            throw conflict("Die Importvorschau ist abgelaufen. Bitte erneut prüfen.");
        if (!ticket.preview().executable()) throw bad("Ungeklärte Konflikte müssen bearbeitet oder übersprungen werden.");
        // Serialize imports within this tenant, including imports on other application instances.
        em.createNativeQuery("select pg_advisory_xact_lock(hashtext(:key))")
                .setParameter("key", "member-import:" + TenantContext.getCurrentTenant()).getSingleResult();
        if (!tickets.remove(previewId, ticket)) throw conflict("Dieser Import wurde bereits gestartet.");
        Request request = ticket.request();
        // Existing CRUD writers acquire the same row locks through UPDATE. Refresh after locking.
        if (request.eventId() != null) {
            Veranstaltung v = em.find(Veranstaltung.class, request.eventId(), LockModeType.PESSIMISTIC_WRITE);
            if (v != null) em.refresh(v);
            settlements.findByVeranstaltungId(request.eventId()).ifPresent(a -> { em.lock(a, LockModeType.PESSIMISTIC_WRITE); em.refresh(a); });
        }
        ticket.preview().rows().stream().flatMap(r -> r.candidates().stream()).map(Candidate::id).distinct().sorted()
                .forEach(id -> { Person p = em.find(Person.class, id, LockModeType.PESSIMISTIC_WRITE); if (p != null) em.refresh(p); });
        Preview current = analyze(request);
        if (!current.executable() || !ticket.fingerprint().equals(fingerprint(request, current)))
            throw conflict("Daten oder Veranstaltung wurden seit der Vorschau geändert. Bitte erneut prüfen.");
        var summary = current.summary();
        String tenant = TenantContext.getCurrentTenant();
        String owner = security.owner();
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCompletion(int status) {
                log.info("Mitgliederimport zeit={} benutzerMandant={} mandant={} datensaetze={} neu={} aktualisiert={} ergaenzt={} zugeordnet={} uebersprungen={} status={}",
                        Instant.now(), owner, tenant, summary.total(), summary.created(), summary.updated(), summary.completed(),
                        summary.newParticipants(), summary.skipped(), status == STATUS_COMMITTED ? "OK" : "ROLLBACK");
            }
        });
        List<Verein> availableClubs = request.memberships() ? clubs.findAll().stream().filter(Verein::isKjfpVerein).toList() : List.of();
        for (Row row : current.rows()) {
            Decision d = row.decision();
            if (d.action() == Action.SKIP) continue;
            PersonSaveDTO imported = clean(row.input().person());
            Long id = d.personId();
            if (d.action() == Action.CREATE) id = personService.createImportedPerson(imported, d.confirmDuplicate()).getId();
            else if (d.action() == Action.UPDATE || d.action() == Action.COMPLETE) {
                Person person = people.findById(id).orElseThrow();
                personService.updateImportedPerson(id, merged(values(person), imported, d));
            }
            if (request.memberships()) {
                for (ResolvedClub club : resolveClubs(request, row.input(), new ArrayList<>(), availableClubs))
                    membershipService.ensureImportedMitglied(id, club.verein().getId(), club.input().funktion());
            }
            if (request.eventId() != null && d.assignEvent() && !row.existingParticipant()) {
                var added = request.kjfp() ? kjfpService.addTeilnehmer(request.eventId(), id)
                        : participantService.addAllgemein(request.eventId(), id);
                // null is the existing role model's normal participant. Never modify an existing participant.
                participantService.updateRolle(request.eventId(), id, d.role());
            }
        }
        audit.success(summary);
        em.flush();
        return new Result(summary, current.rows());
    }

    Preview analyze(Request request) {
        security.people();
        if (request == null || request.document() == null || !FORMAT.equals(request.document().format()) || request.document().version() != 1)
            throw bad("Unbekanntes JSON-Format oder nicht unterstützte Version. Erwartet: KanuControl-Personen, Version 1.");
        List<Input> inputs = request.document().personen();
        if (inputs == null || inputs.isEmpty() || inputs.size() > 5000) throw bad("Die JSON-Datei muss 1 bis 5000 Personen enthalten.");
        if (request.memberships()) security.memberships();
        Veranstaltung selectedEvent = null;
        if (request.eventId() != null) {
            selectedEvent = events.findById(request.eventId()).orElseThrow(() -> bad("Veranstaltung nicht verfügbar."));
            if (!security.eventAllowed(selectedEvent, request.kjfp()) || !eventEditable(selectedEvent)) throw conflict("Die Veranstaltung ist nicht aktiv oder darf nicht bearbeitet werden.");
        }
        var directory = people.findAll().stream().filter(Person::isKjfpSichtbar).sorted(Comparator.comparing(Person::getId)).toList();
        Map<PersonKey, List<Person>> byName = directory.stream().collect(Collectors.groupingBy(p -> key(values(p))));
        Map<Integer, Decision> decisions = new HashMap<>();
        if (request.decisions() != null) for (Decision d : request.decisions()) {
            if (d == null || d.index() < 0 || d.index() >= inputs.size() || decisions.put(d.index(), d) != null)
                throw bad("Ungültige oder doppelte Importentscheidung.");
        }
        Map<PersonKey, Long> duplicates = inputs.stream().filter(Objects::nonNull).map(Input::person).filter(Objects::nonNull)
                .collect(Collectors.groupingBy(this::key, Collectors.counting()));
        List<Verein> availableClubs = request.memberships() ? clubs.findAll().stream().filter(Verein::isKjfpVerein).toList() : List.of();
        Set<Long> selectedPeople = new HashSet<>();
        List<Row> rows = new ArrayList<>();
        for (int index = 0; index < inputs.size(); index++) {
            Input input = inputs.get(index);
            List<String> errors = new ArrayList<>(), warnings = new ArrayList<>();
            if (input != null && input.error() != null) errors.add(input.error());
            PersonSaveDTO p = input == null || input.person() == null ? null : clean(input.person());
            List<Person> nameMatches = p == null ? List.of() : byName.getOrDefault(key(p), List.of());
            List<Person> matches = p == null ? List.of() : nameMatches.stream().filter(existing -> birthMatches(p, input, existing)).toList();
            if (matches.size() > 1 && input != null && input.vereine() != null) {
                var supported = matches.stream().filter(existing -> existing.getMitgliedschaften().stream().anyMatch(m ->
                        input.vereine().stream().filter(Objects::nonNull).anyMatch(c -> norm(c.name()).equals(norm(m.getVerein().getName()))
                                && norm(c.abk()).equals(norm(m.getVerein().getAbk()))))).toList();
                if (supported.size() == 1) matches = supported;
            }
            boolean fileDuplicate = p != null && duplicates.getOrDefault(key(p), 0L) > 1;
            if (fileDuplicate) warnings.add("Mehrfacher Name in der JSON-Datei: Identität prüfen und weitere Zeilen gegebenenfalls überspringen.");
            if (input != null && input.geburtsdatumGeschaetzt()) warnings.add("Geschätztes Geburtsdatum: nur Geburtsjahr zur Identifikation; Schätzkennzeichen wird im Personenmodell nicht gespeichert.");
            if (input != null && input.mitgliedsnummer() != null) warnings.add("Das bestehende Mitgliedschaftsmodell speichert keine Mitgliedsnummer; sie wird nicht zur automatischen Zuordnung verwendet.");
            Status status = p == null ? Status.FEHLERHAFT : blank(p.getName()) || blank(p.getVorname()) || p.getGeburtsdatum() == null
                    ? Status.UNVOLLSTAENDIG : matches.size() > 1 || fileDuplicate ? Status.MEHRDEUTIG
                    : matches.isEmpty() ? Status.NEU : differences(values(matches.getFirst()), p).isEmpty() ? Status.IDENTISCH : Status.ABWEICHEND;
            if (p != null && p.getGeburtsdatum() != null && matches.isEmpty() && !nameMatches.isEmpty()) {
                warnings.add("Gleicher Name mit anderem Geburtsdatum vorhanden. Zuordnung ausdrücklich prüfen.");
                matches = nameMatches;
                status = Status.MEHRDEUTIG;
            }
            List<Candidate> candidates = matches.stream().map(existing -> new Candidate(existing.getId(), values(existing),
                    existing.getMitgliedschaften().stream().map(m -> m.getVerein().getAbk()).sorted().collect(Collectors.joining(", ")))).toList();
            Decision decision = decisions.get(index);
            if (decision == null) {
                Action action = status == Status.NEU ? Action.CREATE : status == Status.IDENTISCH || status == Status.ABWEICHEND
                        ? (request.strategy() == null ? Action.USE : request.strategy()) : null;
                if (action == Action.CREATE && !matches.isEmpty()) action = null;
                decision = new Decision(index, action, (status == Status.IDENTISCH || status == Status.ABWEICHEND) && matches.size() == 1 ? matches.getFirst().getId() : null, null, false, true, request.defaultRole());
            }
            if (decision.fields() != null && !FIELDS.containsAll(decision.fields())) errors.add("Unbekanntes Aktualisierungsfeld.");
            Person target = null;
            if (decision.personId() != null) {
                Long targetId = decision.personId();
                target = matches.stream().filter(existing -> existing.getId().equals(targetId)).findFirst().orElse(null);
                if (target == null && decision.action() != Action.CREATE && decision.action() != Action.SKIP) errors.add("Gewählte Person gehört nicht zu den Treffern dieses Mandanten.");
            }
            boolean needsTarget = decision.action() == Action.USE || decision.action() == Action.UPDATE || decision.action() == Action.COMPLETE;
            if (decision.action() == null) errors.add("Importaktion ausdrücklich festlegen oder Zeile überspringen.");
            if (needsTarget && target == null) errors.add("Vorhandene Person auswählen.");
            if (decision.action() == Action.CREATE && (!matches.isEmpty() || fileDuplicate) && !decision.confirmDuplicate())
                errors.add("Neuanlage trotz möglicher Dublette ausdrücklich bestätigen.");
            if (needsTarget && target != null && !selectedPeople.add(target.getId())) errors.add("Diese vorhandene Person wird bereits in einer anderen Zeile verwendet. Weitere Zeile überspringen.");
            if (p == null && decision.action() != Action.SKIP) errors.add("Personendatensatz fehlt.");
            List<Difference> diff = target != null && p != null ? differences(values(target), p) : List.of();
            PersonSaveDTO effective = p;
            if (needsTarget && target != null) effective = decision.action() == Action.USE ? values(target) : merged(values(target), p, decision);
            if (effective != null && decision.action() != Action.SKIP && decision.action() != Action.USE) validate(effective, errors, decision.action() == Action.CREATE);
            List<ResolvedClub> desired = request.memberships() && decision.action() != Action.SKIP ? resolveClubs(request, input, errors, availableClubs) : List.of();
            Set<Long> existingClubs = target == null || decision.action() == Action.CREATE ? Set.of() : target.getMitgliedschaften().stream().map(m -> m.getVerein().getId()).collect(Collectors.toSet());
            int existingMemberships = (int) desired.stream().filter(c -> existingClubs.contains(c.verein().getId())).count();
            Teilnehmer existingParticipation = selectedEvent != null && target != null && decision.action() != Action.CREATE
                    ? participants.findByVeranstaltungIdAndPersonId(selectedEvent.getId(), target.getId()).orElse(null) : null;
            boolean existingParticipant = existingParticipation != null;
            if (existingParticipant) warnings.add("Bereits Veranstaltungsteilnehmer: Rolle, Beiträge, Zahlungen und Zuordnungen bleiben unverändert.");
            if (selectedEvent != null && decision.assignEvent() && decision.action() != Action.SKIP && !existingParticipant && effective != null) {
                if (decision.role() == TeilnehmerRolle.LEITER) errors.add("Die Veranstaltungsleitung muss über die bestehende Leiterauswahl gesetzt werden.");
                if (request.kjfp() && errors.isEmpty()) {
                    var validation = dataStatus.determineStatus(personMapper.toNewEntity(effective), false, false, true, decision.role(), selectedEvent.getBeginnDatum());
                    // Existing participant creation allows missing personal data for later completion.
                    // A minimum age error is a mandatory business constraint, missing data/eFZ remain visible warnings.
                    final PersonSaveDTO effectivePerson = effective;
                    final TeilnehmerRolle effectiveRole = decision.role();
                    validation.getFields().forEach((field, value) -> {
                        if ("geburtsdatum".equals(field) && effectiveBirth(effectivePerson) && effectiveRole != null
                                && value.getStatus() == com.kcserver.kjfp.dto.validation.DataStatus.ERROR) errors.add(value.getMessage());
                        else warnings.add(value.getMessage());
                    });
                }
            }
            if (decision.action() == Action.SKIP) errors.clear();
            if (input == null || input.error() != null || !errors.isEmpty() && status == Status.NEU && effective != null) status = Status.FEHLERHAFT;
            rows.add(new Row(index, input, status, candidates, decision, diff, existingMemberships > 0,
                    desired.size() - existingMemberships, existingMemberships, existingParticipant, existingParticipation == null ? null : existingParticipation.getRolle(), fileDuplicate, warnings, errors));
        }
        Summary summary = summary(rows, request.eventId() != null);
        return new Preview(UUID.randomUUID().toString(), rows, selectedEvent == null ? null : event(selectedEvent), summary,
                rows.stream().allMatch(r -> r.errors().isEmpty() && r.decision().action() != null));
    }

    private boolean effectiveBirth(PersonSaveDTO dto) { return dto != null && dto.getGeburtsdatum() != null; }
    private List<ResolvedClub> resolveClubs(Request request, Input input, List<String> errors, List<Verein> available) {
        if (request.vereinId() != null) {
            Verein v = available.stream().filter(c -> c.getId().equals(request.vereinId())).findFirst().orElse(null);
            if (v == null) { errors.add("Zielverein ist nicht verfügbar."); return List.of(); }
            return List.of(new ResolvedClub(v, new Club(v.getName(), v.getAbk(), null, true)));
        }
        List<ResolvedClub> result = new ArrayList<>();
        if (input == null || input.vereine() == null || input.vereine().isEmpty()) { errors.add("Für die Mitgliedschaft einen Zielverein auswählen."); return result; }
        Set<Long> ids = new HashSet<>();
        for (Club c : input.vereine().stream().filter(Objects::nonNull).sorted(Comparator.comparing(c -> !c.hauptVerein())).toList()) {
            var matching = available.stream().filter(v -> norm(v.getName()).equals(norm(c.name())) && norm(v.getAbk()).equals(norm(c.abk()))).toList();
            if (matching.size() != 1) errors.add("Verein aus der Datei fehlt oder ist mehrdeutig. Zielverein auswählen.");
            else if (ids.add(matching.getFirst().getId())) result.add(new ResolvedClub(matching.getFirst(), c));
        }
        return result;
    }

    private void validate(PersonSaveDTO dto, List<String> errors, boolean create) {
        validator.validate(dto, jakarta.validation.groups.Default.class, create ? OnCreate.class : OnUpdate.class)
                .forEach(v -> errors.add(v.getPropertyPath() + ": " + v.getMessage()));
        try {
            validator.validate(personMapper.toNewEntity(dto)).forEach(v -> errors.add(v.getPropertyPath() + ": " + v.getMessage()));
        } catch (IllegalArgumentException e) { errors.add("Ungültiger Länder- oder Personenwert."); }
    }
    PersonSaveDTO values(Person p) {
        ObjectNode node = json.createObjectNode();
        node.put("name", p.getName()); node.put("vorname", p.getVorname());
        for (String f : FIELDS) {
            var wrapper = org.springframework.beans.PropertyAccessorFactory.forBeanPropertyAccess(p);
            node.set(f, json.valueToTree(wrapper.getPropertyValue(f)));
        }
        return json.convertValue(node, PersonSaveDTO.class);
    }
    PersonSaveDTO clean(PersonSaveDTO dto) {
        var copy = json.convertValue(dto, PersonSaveDTO.class);
        copy.setMitgliedschaften(null); // Technical membership IDs from files are never interpreted.
        for (String field : FIELDS) {
            var bean = org.springframework.beans.PropertyAccessorFactory.forBeanPropertyAccess(copy);
            Object value = bean.getPropertyValue(field);
            if (value instanceof String valueString) bean.setPropertyValue(field, valueString.strip());
        }
        return copy;
    }
    PersonSaveDTO merged(PersonSaveDTO existing, PersonSaveDTO imported, Decision decision) {
        ObjectNode result = json.valueToTree(existing), source = json.valueToTree(imported);
        for (String field : FIELDS) {
            var value = source.get(field);
            if (value == null || value.isNull() || value.isTextual() && value.asText().isBlank()) continue;
            if (decision.fields() != null && !decision.fields().contains(field)) continue;
            var old = result.get(field);
            if (decision.action() == Action.COMPLETE && old != null && !old.isNull() && !(old.isTextual() && old.asText().isBlank())) continue;
            result.set(field, value);
        }
        return json.convertValue(result, PersonSaveDTO.class);
    }
    List<Difference> differences(PersonSaveDTO existing, PersonSaveDTO imported) {
        ObjectNode a = json.valueToTree(existing), b = json.valueToTree(imported);
        return FIELDS.stream().filter(f -> !Objects.equals(a.get(f), b.get(f)))
                .map(f -> new Difference(f, a.get(f), b.get(f))).toList();
    }
    static String norm(String value) { return value == null ? "" : value.replaceAll("(?U)\\s+", " ").strip().toLowerCase(Locale.ROOT); }
    private boolean blank(String value) { return value == null || value.isBlank(); }
    private record PersonKey(String vorname, String name) {}
    private PersonKey key(PersonSaveDTO p) { return new PersonKey(norm(p.getVorname()), norm(p.getName())); }
    private boolean birthMatches(PersonSaveDTO p, Input input, Person existing) {
        if (p.getGeburtsdatum() == null || existing.getGeburtsdatum() == null) return true;
        return input.geburtsdatumGeschaetzt() ? p.getGeburtsdatum().getYear() == existing.getGeburtsdatum().getYear()
                : p.getGeburtsdatum().equals(existing.getGeburtsdatum());
    }
    private boolean eventEditable(Veranstaltung v) {
        return settlements.findByVeranstaltungId(v.getId())
                .map(a -> a.getStatus() != com.kcserver.kjfp.enumtype.AbrechnungsStatus.ABGESCHLOSSEN).orElse(true);
    }
    private Event event(Veranstaltung v) { return new Event(v.getId(), v.getName(), v.isKjfpAktiv(), v.isFahrtenAktiv()); }
    private Summary summary(List<Row> rows, boolean hasEvent) {
        int created=0, used=0, updated=0, completed=0, newMembers=0, existingMembers=0, skipped=0, errors=0, unresolved=0, added=0, existing=0, excluded=0, warnings=0;
        for (Row row : rows) {
            warnings += row.warnings().size();
            if (row.status() == Status.FEHLERHAFT) errors++;
            if (row.decision().action() == Action.SKIP) { skipped++; continue; }
            if (!row.errors().isEmpty()) { unresolved++; continue; }
            switch (row.decision().action()) { case CREATE -> created++; case USE -> used++; case UPDATE -> updated++; case COMPLETE -> completed++; default -> {} }
            newMembers += row.newMemberships(); existingMembers += row.existingMemberships();
            if (hasEvent) { if (!row.decision().assignEvent()) excluded++; else if (row.existingParticipant()) existing++; else added++; }
        }
        return new Summary(rows.size(), created, used, updated, completed, newMembers, existingMembers, skipped, errors, unresolved, added, existing, excluded, warnings);
    }
    private String fingerprint(Request request, Preview preview) {
        // Includes all candidates' personal fields, memberships and modification timestamp, plus event and participation state.
        List<Object> state = new ArrayList<>();
        state.add(preview.rows()); state.add(preview.summary());
        if (request.eventId() != null) {
            Veranstaltung v = events.findById(request.eventId()).orElseThrow();
            state.add(settlements.findByVeranstaltungId(v.getId()).map(a -> a.getStatus().name()).orElse("KEINE_ABRECHNUNG"));
            state.add(Arrays.asList(v.getId(), v.getLastModifiedAt(), v.isAktiv(), v.isKjfpAktiv(), v.isFahrtenAktiv(), v.getBeginnDatum(),
                    v.getLeiter() == null ? null : v.getLeiter().getId()));
        }
        for (Long id : preview.rows().stream().flatMap(r -> r.candidates().stream()).map(Candidate::id).distinct().sorted().toList()) {
            Person person = people.findById(id).orElseThrow();
            state.add(Arrays.asList(id, person.getLastModifiedAt(), values(person), person.getMitgliedschaften().stream()
                    .sorted(Comparator.comparing(Mitglied::getId)).map(m -> Arrays.asList(m.getId(), m.getVerein().getId(), m.getFunktion(), m.getHauptVerein())).toList()));
        }
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(json.writeValueAsString(state).getBytes(StandardCharsets.UTF_8))); }
        catch (Exception e) { throw new IllegalStateException("Importvorschau konnte nicht geprüft werden.", e); }
    }
    private ResponseStatusException bad(String text) { return new ResponseStatusException(HttpStatus.BAD_REQUEST, text); }
    private ResponseStatusException conflict(String text) { return new ResponseStatusException(HttpStatus.CONFLICT, text); }
}
