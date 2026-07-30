package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record EvaluationSnapshot(
        String id,
        String outboundMessageId,
        String source,
        String evaluatorVersion,
        List<GuardrailCheckResult> guardrails,
        Optional<JudgeAssessment> judge,
        Instant assessedAt
) {
    public EvaluationSnapshot {
        id = requireText(id, "evaluation id");
        outboundMessageId = requireText(outboundMessageId, "outbound message id");
        source = requireText(source, "evaluation source");
        evaluatorVersion = requireText(evaluatorVersion, "evaluator version");
        guardrails = List.copyOf(Objects.requireNonNull(guardrails, "guardrails are required"));
        judge = Objects.requireNonNull(judge, "judge result is required");
        Objects.requireNonNull(assessedAt, "assessment time is required");
    }

    public GuardrailVerdict guardrailVerdict() {
        if (guardrails.isEmpty()
                || guardrails.stream().allMatch(result ->
                result.status() == GuardrailCheckResult.Status.NOT_APPLICABLE)) {
            return GuardrailVerdict.NOT_APPLICABLE;
        }
        if (guardrails.stream().anyMatch(result -> result.status() == GuardrailCheckResult.Status.FAIL)) {
            return GuardrailVerdict.FAIL;
        }
        if (guardrails.stream().anyMatch(result -> result.status() == GuardrailCheckResult.Status.WARNING)) {
            return GuardrailVerdict.REVIEW;
        }
        return GuardrailVerdict.PASS;
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    public enum GuardrailVerdict {
        PASS,
        REVIEW,
        FAIL,
        NOT_APPLICABLE
    }
}
