package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.EvaluationSnapshot;
import com.enrola.conversation.domain.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.TimeUnit;

@Service
public class PostSendEvaluationEngine {

    private static final Logger LOG = LoggerFactory.getLogger(PostSendEvaluationEngine.class);

    private final ConversationEvaluator evaluator;
    private final IdentifierSource identifiers;
    private final Clock clock;

    public PostSendEvaluationEngine(
            ConversationEvaluator evaluator,
            IdentifierSource identifiers,
            Clock clock
    ) {
        this.evaluator = evaluator;
        this.identifiers = identifiers;
        this.clock = clock;
    }

    public EvaluationAttempt assess(Conversation conversation, Message sent) {
        long startedAt = System.nanoTime();
        try {
            ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation, sent);
            if (Thread.currentThread().isInterrupted()) {
                throw new EvaluationInterruptedException();
            }
            EvaluationSnapshot snapshot = new EvaluationSnapshot(
                    identifiers.next("evaluation"),
                    sent.id(),
                    result.source(),
                    result.evaluatorVersion(),
                    result.guardrails(),
                    result.judge(),
                    clock.instant()
            );
            logTiming(
                    conversation.id(),
                    sent.id(),
                    startedAt,
                    result.judge().isPresent() ? "available" : "partial"
            );
            return EvaluationAttempt.completed(snapshot);
        } catch (RuntimeException error) {
            if (Thread.currentThread().isInterrupted()) {
                throw error;
            }
            Instant observedAt = clock.instant();
            logTiming(conversation.id(), sent.id(), startedAt, "unavailable");
            LOG.warn(
                    "Post-send evaluation unavailable for conversation {} outbound {}",
                    conversation.id(),
                    sent.id()
            );
            return EvaluationAttempt.unavailable(observedAt);
        }
    }

    public void apply(
            Conversation conversation,
            Message sent,
            EvaluationAttempt attempt
    ) {
        if (attempt.snapshot() != null) {
            conversation.addEvaluation(attempt.snapshot());
            return;
        }
        conversation.markQualityUnavailable(sent.id(), attempt.observedAt());
    }

    private static void logTiming(
            String conversationId,
            String outboundMessageId,
            long startedAt,
            String outcome
    ) {
        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
        LOG.info(
                "Turn timing conversationId={} outboundMessageId={} phase=evaluation durationMs={} outcome={}",
                conversationId,
                outboundMessageId,
                durationMs,
                outcome
        );
    }

    public record EvaluationAttempt(
            EvaluationSnapshot snapshot,
            Instant observedAt
    ) {
        public EvaluationAttempt {
            if ((snapshot == null) == (observedAt == null)) {
                throw new IllegalArgumentException(
                        "evaluation attempt requires exactly one result state"
                );
            }
        }

        static EvaluationAttempt completed(EvaluationSnapshot snapshot) {
            return new EvaluationAttempt(snapshot, null);
        }

        static EvaluationAttempt unavailable(Instant observedAt) {
            return new EvaluationAttempt(null, observedAt);
        }
    }

    private static final class EvaluationInterruptedException extends RuntimeException {
    }
}
