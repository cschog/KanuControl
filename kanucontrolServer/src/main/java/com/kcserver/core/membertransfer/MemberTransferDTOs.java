package com.kcserver.core.membertransfer;

import com.kcserver.core.dto.person.PersonSaveDTO;
import com.kcserver.core.enumtype.TeilnehmerRolle;
import com.kcserver.kjfp.enumtype.MitgliedFunktion;
import java.util.*;

public final class MemberTransferDTOs {
    private MemberTransferDTOs() {}
    public enum ExportScope { BASIC, FULL }
    public enum Status { NEU, IDENTISCH, ABWEICHEND, MEHRDEUTIG, UNVOLLSTAENDIG, FEHLERHAFT }
    public enum Action { USE, UPDATE, COMPLETE, CREATE, SKIP }
    public record Club(String name, String abk, MitgliedFunktion funktion, boolean hauptVerein) {}
    @com.fasterxml.jackson.annotation.JsonInclude(com.fasterxml.jackson.annotation.JsonInclude.Include.NON_NULL)
    @com.fasterxml.jackson.databind.annotation.JsonDeserialize(using = MemberInputDeserializer.class)
    public record Input(PersonSaveDTO person, List<Club> vereine, boolean geburtsdatumGeschaetzt, String mitgliedsnummer, String error) {
        public Input(PersonSaveDTO person, List<Club> vereine, boolean estimated, String number) { this(person, vereine, estimated, number, null); }
    }
    public record Document(String format, int version, List<Input> personen) {}
    public record Decision(int index, Action action, Long personId, Set<String> fields,
                           boolean confirmDuplicate, boolean assignEvent, TeilnehmerRolle role) {}
    public record Request(Document document, List<Decision> decisions, Action strategy,
                          boolean memberships, Long vereinId, Long eventId, boolean kjfp,
                          TeilnehmerRolle defaultRole) {}
    public record Candidate(Long id, PersonSaveDTO person, String vereine) {}
    public record Difference(String field, Object existing, Object imported) {}
    public record Row(int index, Input input, Status status, List<Candidate> candidates,
                      Decision decision, List<Difference> differences, boolean existingMembership,
                      int newMemberships, int existingMemberships, boolean existingParticipant, TeilnehmerRolle existingRole, boolean duplicateInFile,
                      List<String> warnings, List<String> errors) {}
    public record Event(Long id, String name, boolean kjfpAktiv, boolean fahrtenAktiv) {}
    public record Summary(int total, int created, int used, int updated, int completed,
                          int newMemberships, int existingMemberships, int skipped, int errors,
                          int unresolved, int newParticipants, int existingParticipants,
                          int excludedParticipants, int warnings) {}
    public record Preview(String previewId, List<Row> rows, Event event, Summary summary, boolean executable) {}
    public record Execute(String previewId) {}
    public record Result(Summary summary, List<Row> rows) {}
}
