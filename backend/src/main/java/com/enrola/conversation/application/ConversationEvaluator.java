package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.JudgeAssessment;
import com.enrola.conversation.domain.Message;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public interface ConversationEvaluator {

    EvaluationResult evaluate(Conversation conversation, Message outboundMessage);

    record EvaluationResult(
            String source,
            String evaluatorVersion,
            List<GuardrailCheckResult> guardrails,
            Optional<JudgeAssessment> judge
    ) {
        public EvaluationResult {
            source = requireText(source, "evaluation source");
            evaluatorVersion = requireText(evaluatorVersion, "evaluator version");
            guardrails = List.copyOf(Objects.requireNonNull(guardrails, "guardrails are required"));
            judge = Objects.requireNonNull(judge, "judge result is required");
        }

        private static String requireText(String value, String label) {
            Objects.requireNonNull(value, label + " is required");
            if (value.isBlank()) {
                throw new IllegalArgumentException(label + " is required");
            }
            return value;
        }
    }
}
