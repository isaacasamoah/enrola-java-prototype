package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;

public interface ConversationModelGateway {

    ModelProposal proposeNextTurn(Conversation conversation);

    record ModelProposal(
            Conversation.OutboundPurpose suggestedPurpose,
            String interpretedReply,
            String draft,
            String designVersion
    ) {
    }
}
