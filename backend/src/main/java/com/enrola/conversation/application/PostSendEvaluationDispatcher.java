package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;

public interface PostSendEvaluationDispatcher {

    Conversation afterSent(Conversation conversation, Message sent);
}
