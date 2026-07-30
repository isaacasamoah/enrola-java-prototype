package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "codex"
)
public class EvaluationResultPersistence {

    private final ConversationRepository repository;
    private final PostSendEvaluationEngine evaluation;

    public EvaluationResultPersistence(
            ConversationRepository repository,
            PostSendEvaluationEngine evaluation
    ) {
        this.repository = repository;
        this.evaluation = evaluation;
    }

    @Transactional
    public void persist(
            ConversationRepository.PendingEvaluation target,
            PostSendEvaluationEngine.EvaluationAttempt attempt
    ) {
        Conversation conversation = repository.findByIdForUpdate(target.conversationId())
                .orElseThrow(() -> new IllegalStateException(
                        "pending evaluation conversation no longer exists"
                ));
        if (conversation.hasEvaluationFor(target.outboundMessageId())) {
            return;
        }
        Message sent = conversation.messages().stream()
                .filter(message -> message.id().equals(target.outboundMessageId())
                        && message.direction() == Message.Direction.OUTBOUND
                        && message.deliveryStatus() == Message.DeliveryStatus.SENT)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "pending evaluation does not belong to a sent outbound"
                ));
        evaluation.apply(conversation, sent, attempt);
        repository.save(conversation);
    }
}
