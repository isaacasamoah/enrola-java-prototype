package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;

import java.util.Map;

public interface ConversationEvaluator {

    EvaluationResult evaluate(Conversation conversation, Message outboundMessage);

    record EvaluationResult(
            String source,
            String evaluatorVersion,
            int score,
            String summary,
            String explanation,
            Map<String, Integer> signals
    ) {
    }
}
