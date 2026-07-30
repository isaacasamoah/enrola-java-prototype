package com.enrola.conversation.domain;

import java.util.Objects;

public record PreSendRuleFailure(
        Code code,
        String detail
) {
    public PreSendRuleFailure {
        Objects.requireNonNull(code, "pre-send rule code is required");
        Objects.requireNonNull(detail, "pre-send rule detail is required");
        if (detail.isBlank()) {
            throw new IllegalArgumentException("pre-send rule detail is required");
        }
    }

    public enum Code {
        UNSUPPORTED_CONSTRAINED_FACT,
        REQUIRED_OPT_OUT_WORDING,
        UNRESOLVED_PLACEHOLDER
    }
}
