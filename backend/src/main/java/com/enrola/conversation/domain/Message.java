package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.List;
import java.util.Objects;

public record Message(
        String id,
        Direction direction,
        String body,
        DeliveryStatus deliveryStatus,
        SendMode sendMode,
        String providerReceipt,
        Conversation.OutboundPurpose outboundPurpose,
        String designVersion,
        List<PreSendRuleFailure> refusalReasons,
        Instant occurredAt
) {
    public Message {
        id = requireText(id, "message id");
        Objects.requireNonNull(direction, "message direction is required");
        body = requireText(body, "message body");
        Objects.requireNonNull(deliveryStatus, "delivery status is required");
        designVersion = optionalText(designVersion, "conversation design version");
        refusalReasons = List.copyOf(Objects.requireNonNull(refusalReasons, "refusal reasons are required"));
        Objects.requireNonNull(occurredAt, "message time is required");
        if (direction == Direction.OUTBOUND) {
            Objects.requireNonNull(outboundPurpose, "outbound purpose is required");
            if (deliveryStatus == DeliveryStatus.SENT) {
                if (sendMode != SendMode.AUTOMATIC || !refusalReasons.isEmpty()) {
                    throw new IllegalArgumentException("sent outbounds require automatic delivery without refusal reasons");
                }
                providerReceipt = requireText(providerReceipt, "provider receipt");
            } else if (deliveryStatus == DeliveryStatus.REFUSED) {
                if (sendMode != null || providerReceipt != null || refusalReasons.isEmpty()) {
                    throw new IllegalArgumentException("refused outbounds require rule failures without send metadata");
                }
            } else {
                throw new IllegalArgumentException("outbound history must be sent or refused");
            }
        } else if (deliveryStatus != DeliveryStatus.RECEIVED
                || sendMode != null
                || providerReceipt != null
                || outboundPurpose != null
                || designVersion != null
                || !refusalReasons.isEmpty()) {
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

    private static String optionalText(String value, String label) {
        if (value == null) {
            return null;
        }
        return requireText(value, label);
    }

    public enum Direction {
        INBOUND,
        OUTBOUND
    }

    public enum DeliveryStatus {
        RECEIVED,
        SENT,
        REFUSED
    }

    public enum SendMode {
        AUTOMATIC
    }
}
