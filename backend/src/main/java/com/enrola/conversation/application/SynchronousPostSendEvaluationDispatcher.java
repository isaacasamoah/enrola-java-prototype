package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "local",
        matchIfMissing = true
)
public class SynchronousPostSendEvaluationDispatcher implements PostSendEvaluationDispatcher {

    private final ConversationRepository repository;
    private final PostSendEvaluationEngine evaluation;

    public SynchronousPostSendEvaluationDispatcher(
            ConversationRepository repository,
            PostSendEvaluationEngine evaluation
    ) {
        this.repository = repository;
        this.evaluation = evaluation;
    }

    @Override
    public Conversation afterSent(Conversation conversation, Message sent) {
        evaluation.apply(conversation, sent, evaluation.assess(conversation, sent));
        return repository.save(conversation);
    }
}
