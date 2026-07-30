package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository {

    Conversation save(Conversation conversation);

    Optional<Conversation> findById(String conversationId);

    Optional<Conversation> findByIdForUpdate(String conversationId);

    List<PendingEvaluation> findPendingEvaluations();

    record PendingEvaluation(String conversationId, String outboundMessageId) {
    }
}
