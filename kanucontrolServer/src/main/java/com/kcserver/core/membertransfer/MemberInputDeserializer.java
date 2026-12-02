package com.kcserver.core.membertransfer;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.databind.*;
import com.kcserver.core.dto.person.PersonSaveDTO;
import java.io.IOException;
import java.util.*;
import static com.kcserver.core.membertransfer.MemberTransferDTOs.*;

/** Isolate malformed rows so the user can explicitly skip them in a valid document. */
public class MemberInputDeserializer extends JsonDeserializer<Input> {
    private static final String INVALID = "Ungültige Personen- oder Vereinswerte in dieser JSON-Zeile. Zeile korrigieren oder überspringen.";
    @Override public Input deserialize(JsonParser parser, DeserializationContext context) throws IOException {
        JsonNode node = parser.getCodec().readTree(parser);
        PersonSaveDTO person;
        List<Club> clubs = new ArrayList<>();
        String error = node.hasNonNull("error") ? INVALID : null;
        try {
            person = null;
            if (node.hasNonNull("person")) {
                JsonNode raw = node.get("person");
                if (!raw.isObject()) throw new IllegalArgumentException();
                var allowed = com.fasterxml.jackson.databind.node.JsonNodeFactory.instance.objectNode();
                for (String field : MemberTransferService.FIELDS) if (raw.has(field)) allowed.set(field, raw.get(field));
                person = parser.getCodec().treeToValue(allowed, PersonSaveDTO.class);
            }
            JsonNode list = node.get("vereine");
            if (list != null && !list.isNull()) {
                if (!list.isArray()) throw new IllegalArgumentException();
                for (JsonNode club : list) clubs.add(parser.getCodec().treeToValue(club, Club.class));
            }
        } catch (IOException | IllegalArgumentException invalid) {
            error = INVALID;
            person = new PersonSaveDTO();
            JsonNode raw = node.path("person");
            if (raw.path("name").isTextual()) person.setName(raw.path("name").asText());
            if (raw.path("vorname").isTextual()) person.setVorname(raw.path("vorname").asText());
        }
        return new Input(person, clubs, node.path("geburtsdatumGeschaetzt").asBoolean(false),
                node.hasNonNull("mitgliedsnummer") ? node.path("mitgliedsnummer").asText() : null, error);
    }
}
