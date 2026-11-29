package com.kcserver.core.exception;

import java.util.List;

public class ReferenceConflictException extends RuntimeException {
    public record Reference(Long id, String name) {}
    private final List<Reference> references;
    public ReferenceConflictException(List<Reference> references) {
        super("Die Beitragsstruktur kann nicht gelöscht werden, da sie von folgenden Veranstaltungen verwendet wird: "
                + references.stream().map(Reference::name).collect(java.util.stream.Collectors.joining(", "))
                + ". Bitte ändern Sie zunächst die Zuordnung der Beitragsstruktur in diesen Veranstaltungen.");
        this.references = List.copyOf(references);
    }
    public List<Reference> getReferences() { return references; }
}
