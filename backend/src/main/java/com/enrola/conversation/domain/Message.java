package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.Objects;

public record Message(
        String id,
        Direction direction,
        String body,
        DeliveryStatus deliveryStatus,
        SendMode sendMode,
        String providerReceipt,
        Conversation.OutboundPurpose outboundPurpose,
        Instant occurredAt
) {
    public Message {
        id = requireText(id, "message id");
        Objects.requireNonNull(direction, "message direction is required");
        body = requireText(body, "message body");
        Objects.requireNonNull(deliveryStatus, "delivery status is required");
        Objects.requireNonNull(occurredAt, "message time is required");
        if (direction == Direction.OUTBOUND) {
            if (deliveryStatus != DeliveryStatus.SENT || sendMode != SendMode.AUTOMATIC) {
                throw new IllegalArgumentException("outbound messages must be sent automatically");
            }
            providerReceipt = requireText(providerReceipt, "provider receipt");
            Objects.requireNonNull(outboundPurpose, "outbound purpose is required");
        } else if (deliveryStatus != DeliveryStatus.RECEIVED
                || sendMode != null
                || providerReceipt != null
                || outboundPurpose != null) {
            throw new IllegalArgumentException("inbound messages must be received without send metadata");
        }
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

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
