package com.enrola.conversation.domain;

import java.time.Instant;

public record Message(
        String id,
        Direction direction,
        String body,
        DeliveryStatus deliveryStatus,
        SendMode sendMode,
        String providerReceipt,
        Instant occurredAt
) {
    public enum Direction {
        INBOUND,
        OUTBOUND
    }

    public enum DeliveryStatus {
        RECEIVED,
        SENT
    }

    public enum SendMode {
        AUTOMATIC
    }
}
