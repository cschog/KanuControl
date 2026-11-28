package com.kcserver.core.validation;

public record ValidationMessage(
        ValidationSeverity severity,
        String message,
        String field,
        boolean editableInPdf,
        String code,
        ValidationTarget target
) {
    public ValidationMessage(ValidationSeverity severity, String message, String field, boolean editableInPdf) {
        this(severity, message, field, editableInPdf, null, null);
    }

    public static ValidationMessage error(String message, String field) {
        return new ValidationMessage(
                ValidationSeverity.ERROR,
                message,
                field,
                false
        );
    }

    public static ValidationMessage warning(String message, String field) {
        return new ValidationMessage(
                ValidationSeverity.WARNING,
                message,
                field,
                false
        );
    }

    public static ValidationMessage pdfWarning(
            String message,
            String field
    ) {
        return new ValidationMessage(
                ValidationSeverity.WARNING,
                message,
                field,
                true
        );
    }
}