package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import static com.enrola.conversation.domain.Message.DeliveryStatus.RECEIVED;
import static com.enrola.conversation.domain.Message.DeliveryStatus.SENT;
import static com.enrola.conversation.domain.Message.Direction.INBOUND;
import static com.enrola.conversation.domain.Message.Direction.OUTBOUND;
import static com.enrola.conversation.domain.Message.SendMode.AUTOMATIC;

public final class Conversation {

    private final String id;
    private final Lead lead;
    private ConsentStatus consentStatus;
    private Instant optedOutAt;
    private ConversationStatus status;
    private BookingStatus bookingStatus;
    private Instant bookingCompletedAt;
    private final List<Message> messages = new ArrayList<>();
    private final List<EvaluationSnapshot> evaluations = new ArrayList<>();

    private Conversation(String id, Lead lead) {
        this.id = requireText(id, "conversation id");
        this.lead = Objects.requireNonNull(lead);
        this.consentStatus = ConsentStatus.ACTIVE;
        this.status = ConversationStatus.READY_TO_SEND;
        this.bookingStatus = BookingStatus.NOT_OFFERED;
    }

    public static Conversation imported(String id, Lead lead) {
        return new Conversation(id, lead);
    }

    public PreparedOutbound prepareAutomaticOutbound(OutboundPurpose purpose, String body, Instant now) {
        requireActiveAndReady();
        if (purpose == OutboundPurpose.COMPLETE_BOOKING) {
            throw new IllegalStateException("booking completion cannot create an outbound message");
        }
        return new PreparedOutbound(
                "message-" + (messages.size() + 1),
                requireText(body, "outbound body"),
                purpose,
                Objects.requireNonNull(now)
        );
    }

    public Message recordAutomaticSend(PreparedOutbound prepared, String providerReceipt, Instant sentAt) {
        requireActiveAndReady();
        Message message = new Message(
                prepared.messageId(),
                OUTBOUND,
                prepared.body(),
                SENT,
                AUTOMATIC,
                requireText(providerReceipt, "provider receipt"),
                Objects.requireNonNull(sentAt)
        );
        messages.add(message);
        if (prepared.purpose() == OutboundPurpose.OFFER_BOOKING) {
            bookingStatus = BookingStatus.OFFERED;
        }
        status = ConversationStatus.AWAITING_REPLY;
        return message;
    }

    public Message receiveReply(String body, Instant receivedAt) {
        if (status != ConversationStatus.AWAITING_REPLY) {
            throw new IllegalStateException("a reply is only legal while awaiting one");
        }
        Message message = new Message(
                "message-" + (messages.size() + 1),
                INBOUND,
                requireText(body, "inbound body"),
                RECEIVED,
                null,
                null,
                Objects.requireNonNull(receivedAt)
        );
        messages.add(message);
        status = ConversationStatus.READY_TO_SEND;
        return message;
    }

    public void optOut(Instant optedOutAt) {
        if (status != ConversationStatus.READY_TO_SEND) {
            throw new IllegalStateException("opt-out follows a recorded inbound reply");
        }
        consentStatus = ConsentStatus.OPTED_OUT;
        this.optedOutAt = Objects.requireNonNull(optedOutAt);
        status = ConversationStatus.OPTED_OUT;
    }

    public void completeBooking(Instant completedAt) {
        requireActiveAndReady();
        if (bookingStatus != BookingStatus.OFFERED) {
            throw new IllegalStateException("booking can complete only after it was offered");
        }
        bookingStatus = BookingStatus.ACCEPTED;
        bookingCompletedAt = Objects.requireNonNull(completedAt);
        status = ConversationStatus.BOOKING_COMPLETE;
    }

    public void addEvaluation(EvaluationSnapshot snapshot) {
        Objects.requireNonNull(snapshot);
        boolean belongsToSentOutbound = messages.stream()
                .anyMatch(message -> message.id().equals(snapshot.outboundMessageId())
                        && message.direction() == OUTBOUND
                        && message.deliveryStatus() == SENT);
        if (!belongsToSentOutbound) {
            throw new IllegalStateException("evaluation must belong to a sent outbound message");
        }
        boolean duplicate = evaluations.stream().anyMatch(existing -> existing.id().equals(snapshot.id()));
        if (duplicate) {
            throw new IllegalStateException("evaluation snapshot already exists");
        }
        evaluations.add(snapshot);
    }

    private void requireActiveAndReady() {
        if (consentStatus != ConsentStatus.ACTIVE) {
            throw new IllegalStateException("an opted-out lead is never eligible for outbound messaging");
        }
        if (status != ConversationStatus.READY_TO_SEND) {
            throw new IllegalStateException("conversation is not ready for an outbound transition");
        }
    }

    private static String requireText(String value, String label) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }

    public String id() {
        return id;
    }

    public Lead lead() {
        return lead;
    }

    public ConsentStatus consentStatus() {
        return consentStatus;
    }

    public Optional<Instant> optedOutAt() {
        return Optional.ofNullable(optedOutAt);
    }

    public ConversationStatus status() {
        return status;
    }

    public BookingStatus bookingStatus() {
        return bookingStatus;
    }

    public Optional<Instant> bookingCompletedAt() {
        return Optional.ofNullable(bookingCompletedAt);
    }

    public List<Message> messages() {
        return List.copyOf(messages);
    }

    public List<EvaluationSnapshot> evaluations() {
        return List.copyOf(evaluations);
    }

    public int outboundCount() {
        return (int) messages.stream().filter(message -> message.direction() == OUTBOUND).count();
    }

    public Optional<Message> latestInbound() {
        return messages.reversed().stream().filter(message -> message.direction() == INBOUND).findFirst();
    }

    public enum ConsentStatus {
        ACTIVE,
        OPTED_OUT
    }

    public enum ConversationStatus {
        READY_TO_SEND,
        AWAITING_REPLY,
        BOOKING_COMPLETE,
        OPTED_OUT
    }

    public enum BookingStatus {
        NOT_OFFERED,
        OFFERED,
        ACCEPTED
    }

    public enum OutboundPurpose {
        CONTINUE_CONVERSATION,
        OFFER_BOOKING,
        COMPLETE_BOOKING
    }

    public record PreparedOutbound(
            String messageId,
            String body,
            OutboundPurpose purpose,
            Instant preparedAt
    ) {
    }
}
