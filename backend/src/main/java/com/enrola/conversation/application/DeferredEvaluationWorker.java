package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "codex"
)
public class DeferredEvaluationWorker {

    private static final Logger LOG = LoggerFactory.getLogger(DeferredEvaluationWorker.class);
    private final ConversationRepository repository;
    private final PostSendEvaluationEngine evaluation;
    private final EvaluationResultPersistence persistence;
    private final EvaluationShutdownSignal shutdown;

    public DeferredEvaluationWorker(
            ConversationRepository repository,
            PostSendEvaluationEngine evaluation,
            EvaluationResultPersistence persistence,
            EvaluationShutdownSignal shutdown
    ) {
        this.repository = repository;
        this.evaluation = evaluation;
        this.persistence = persistence;
        this.shutdown = shutdown;
    }

    public void evaluate(ConversationRepository.PendingEvaluation target) {
        try {
            Conversation snapshot = repository.findById(target.conversationId())
                    .orElseThrow(() -> new IllegalStateException(
                            "pending evaluation conversation no longer exists"
                    ));
            if (snapshot.hasEvaluationFor(target.outboundMessageId())) {
                return;
            }
            Message sent = snapshot.messages().stream()
                    .filter(message -> message.id().equals(target.outboundMessageId())
                            && message.direction() == Message.Direction.OUTBOUND
                            && message.deliveryStatus() == Message.DeliveryStatus.SENT)
                    .findFirst()
                    .orElseThrow(() -> new IllegalStateException(
                            "pending evaluation does not belong to a sent outbound"
                    ));
            PostSendEvaluationEngine.EvaluationAttempt attempt =
                    evaluation.assess(snapshot, sent);
            if (!shutdown.persistUnlessStopping(() ->
                    persistence.persist(target, attempt))) {
                logPendingAfterShutdown(target);
            }
        } catch (RuntimeException error) {
            if (Thread.currentThread().isInterrupted() || shutdown.isStopping()) {
                logPendingAfterShutdown(target);
                return;
            }
            LOG.error(
                    "Post-send evaluation worker failed for conversation {} outbound {}",
                    target.conversationId(),
                    target.outboundMessageId()
            );
        }
    }

    private static void logPendingAfterShutdown(
            ConversationRepository.PendingEvaluation target
    ) {
        LOG.info(
                "Post-send evaluation stopped during shutdown; "
                        + "conversation {} outbound {} remains pending",
                target.conversationId(),
                target.outboundMessageId()
        );
    }
}
