package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record EvaluationSnapshot(
        String id,
        String outboundMessageId,
        String source,
        String evaluatorVersion,
        int score,
        String summary,
        String explanation,
        Map<String, Integer> signals,
        Instant assessedAt
) {
    public EvaluationSnapshot {
        id = requireText(id, "evaluation id");
        outboundMessageId = requireText(outboundMessageId, "outbound message id");
        source = requireText(source, "evaluation source");
        evaluatorVersion = requireText(evaluatorVersion, "evaluator version");
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("evaluation score must be between 0 and 100");
        }
        summary = requireText(summary, "evaluation summary");
        explanation = requireText(explanation, "evaluation explanation");
        Objects.requireNonNull(signals, "evaluation signals are required");
        if (signals.size() != 6) {
            throw new IllegalArgumentException("an evaluation must contain exactly six signals");
        }
        signals = Collections.unmodifiableMap(new LinkedHashMap<>(signals));
        signals.forEach((name, signalScore) -> {
            requireText(name, "signal name");
            if (signalScore == null || signalScore < 0 || signalScore > 100) {
                throw new IllegalArgumentException("signal score must be between 0 and 100");
            }
        });
        Objects.requireNonNull(assessedAt, "assessment time is required");
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }
}
