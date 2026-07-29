package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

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
        signals = Collections.unmodifiableMap(new LinkedHashMap<>(signals));
    }
}
