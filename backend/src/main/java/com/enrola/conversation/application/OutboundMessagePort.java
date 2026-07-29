package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;

import java.time.Instant;

public interface OutboundMessagePort {

    SendReceipt sendAutomatically(String conversationId, Conversation.PreparedOutbound outbound);

    record SendReceipt(String providerReceipt, Instant sentAt) {
    }
}
