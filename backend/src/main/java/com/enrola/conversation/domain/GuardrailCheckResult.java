package com.enrola.conversation.domain;

import java.util.Objects;

public record GuardrailCheckResult(
        String code,
        Status status,
        String detail
) {
    public GuardrailCheckResult {
        code = requireText(code, "guardrail code");
        Objects.requireNonNull(status, "guardrail status is required");
        detail = requireText(detail, "guardrail detail");
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    public enum Status {
        PASS,
        WARNING,
        FAIL,
        NOT_APPLICABLE
    }
}
