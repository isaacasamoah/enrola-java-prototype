package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "codex"
)
public class DeferredPostSendEvaluationDispatcher implements PostSendEvaluationDispatcher {

    private final ConversationRepository repository;
    private final DeferredEvaluationQueue queue;

    public DeferredPostSendEvaluationDispatcher(
            ConversationRepository repository,
            DeferredEvaluationQueue queue
    ) {
        this.repository = repository;
        this.queue = queue;
    }

    @Override
    public Conversation afterSent(Conversation conversation, Message sent) {
        Conversation persisted = repository.save(conversation);
        queue.enqueueAfterCommit(new ConversationRepository.PendingEvaluation(
                persisted.id(),
                sent.id()
        ));
        return persisted;
    }
}
