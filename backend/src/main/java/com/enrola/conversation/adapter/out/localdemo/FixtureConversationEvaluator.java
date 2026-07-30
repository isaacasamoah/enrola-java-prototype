package com.enrola.conversation.adapter.out.localdemo;

import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.JudgeAssessment;
import com.enrola.conversation.domain.Message;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class FixtureConversationEvaluator implements ConversationEvaluator {

    private final boolean failEvaluation;

    public FixtureConversationEvaluator(boolean failEvaluation) {
        this.failEvaluation = failEvaluation;
    }

    @Override
    public EvaluationResult evaluate(Conversation conversation, Message outboundMessage) {
        if (failEvaluation) {
            throw new IllegalStateException("local demo evaluator failure requested");
        }
        return switch (conversation.outboundCount()) {
            case 1 -> fixture(
                    84,
                    "A specific, considerate opening that makes it easy for Maya to respond.",
                    "The message uses Maya’s course interest and work situation without overplaying familiarity. "
                            + "It asks one low-effort question and makes no unsupported claim.",
                    92, 90, 82, 88, 86, 75
            );
            case 2 -> fixture(
                    89,
                    "The conversation is becoming more useful while staying paced around Maya’s questions.",
                    "The response acknowledges her constraint, adds one relevant detail from the mocked course record, "
                            + "and offers a useful next step instead of pushing for commitment.",
                    94, 93, 86, 91, 90, 82
            );
            case 3 -> fixture(
                    93,
                    "Maya has moved from initial interest to a clear, comfortable next step.",
                    "The answer directly resolves both questions with grounded details, keeps the tone reassuring, "
                            + "and offers a proportionate next step that Maya accepts.",
                    96, 96, 90, 95, 94, 90
            );
            case 4 -> fixture(
                    92,
                    "Maya receives a clear confirmation and one concrete meeting step.",
                    "The confirmation restates the evening-study plan and course, then gives one obvious meeting "
                            + "link. Its clarity and next step are strong; the functional close is intentionally "
                            + "more direct than the preceding conversational turn.",
                    95, 96, 88, 94, 97, 98
            );
            default -> fixture(
                    80,
                    "This turn received a generic deterministic local-demo quality assessment.",
                    "No hand-written fixture exists for this turn, so the fixture returns a consistent "
                            + "six-signal baseline rather than claiming turn-specific insight.",
                    80, 80, 80, 80, 80, 80
            );
        };
    }

    private static EvaluationResult fixture(
            int score,
            String summary,
            String explanation,
            int contextUse,
            int relevance,
            int empathyAndTone,
            int grounding,
            int clarity,
            int nextStep
    ) {
        Map<String, Integer> signals = new LinkedHashMap<>();
        signals.put("Context use", contextUse);
        signals.put("Relevance", relevance);
        signals.put("Empathy & tone", empathyAndTone);
        signals.put("Grounding", grounding);
        signals.put("Clarity", clarity);
        signals.put("Next step", nextStep);
        return new EvaluationResult(
                "fixture-evaluator",
                "fixture-evaluator-v1",
                java.util.List.of(),
                Optional.of(new JudgeAssessment(score, summary, explanation, signals))
        );
    }
}
