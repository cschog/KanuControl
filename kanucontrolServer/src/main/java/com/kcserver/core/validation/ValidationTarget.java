package com.kcserver.core.validation;

/** A semantic destination; URLs and permissions remain the frontend's responsibility. */
public record ValidationTarget(String type, Long entityId, Long contextId, String field, String section) {}
