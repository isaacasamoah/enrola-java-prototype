package com.enrola.conversation.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record JudgeAssessment(
        int score,
        String summary,
        String explanation,
        Map<String, Integer> signals
) {
    public static final List<String> SIGNAL_NAMES = List.of(
            "Context use",
            "Relevance",
            "Empathy & tone",
            "Grounding",
            "Clarity",
            "Next step"
    );

    public JudgeAssessment {
        if (score < 0 || score > 100) {
            throw new IllegalArgumentException("judge score must be between 0 and 100");
        }
        summary = requireText(summary, "judge summary");
        explanation = requireText(explanation, "judge explanation");
        Objects.requireNonNull(signals, "judge signals are required");
        if (!List.copyOf(signals.keySet()).equals(SIGNAL_NAMES)) {
            throw new IllegalArgumentException("a judge assessment must contain the six ordered signals");
        }
        signals = Collections.unmodifiableMap(new LinkedHashMap<>(signals));
        signals.forEach((name, signalScore) -> {
            if (signalScore == null || signalScore < 0 || signalScore > 100) {
                throw new IllegalArgumentException("signal score must be between 0 and 100");
            }
        });
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }
}
