package com.enrola.conversation.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import static com.enrola.conversation.domain.Message.DeliveryStatus.RECEIVED;
import static com.enrola.conversation.domain.Message.DeliveryStatus.SENT;
import static com.enrola.conversation.domain.Message.Direction.INBOUND;
import static com.enrola.conversation.domain.Message.Direction.OUTBOUND;
import static com.enrola.conversation.domain.Message.SendMode.AUTOMATIC;

public final class Conversation {

    public static final String REQUIRED_OPT_OUT_PHRASE = "Reply STOP to opt out.";
    public static final int MAX_AUTOMATIC_OUTBOUNDS = 12;

    private final String id;
    private final Lead lead;
    private long version;
    private ConsentStatus consentStatus;
    private Instant optedOutAt;
    private ConversationStatus status;
    private BookingStatus bookingStatus;
    private Instant bookingCompletedAt;
    private QualityStatus qualityStatus;
    private final Instant createdAt;
    private Instant updatedAt;
    private final List<Message> messages = new ArrayList<>();
    private final List<EvaluationSnapshot> evaluations = new ArrayList<>();

    private Conversation(
            String id,
            Lead lead,
            long version,
            ConsentStatus consentStatus,
            Instant optedOutAt,
            ConversationStatus status,
            BookingStatus bookingStatus,
            Instant bookingCompletedAt,
            QualityStatus qualityStatus,
            Instant createdAt,
            Instant updatedAt,
            List<Message> messages,
            List<EvaluationSnapshot> evaluations
    ) {
        this.id = requireText(id, "conversation id");
        this.lead = Objects.requireNonNull(lead);
        if (version < 0) {
            throw new IllegalArgumentException("conversation version cannot be negative");
        }
        this.version = version;
        this.consentStatus = Objects.requireNonNull(consentStatus);
        this.optedOutAt = optedOutAt;
        this.status = Objects.requireNonNull(status);
        this.bookingStatus = Objects.requireNonNull(bookingStatus);
        this.bookingCompletedAt = bookingCompletedAt;
        this.qualityStatus = Objects.requireNonNull(qualityStatus);
        this.createdAt = Objects.requireNonNull(createdAt);
        this.updatedAt = Objects.requireNonNull(updatedAt);
        this.messages.addAll(messages);
        this.evaluations.addAll(evaluations);
        requireConsistentState();
    }

    public static Conversation imported(String id, Lead lead, Instant now) {
        return new Conversation(
                id,
                lead,
                0,
                ConsentStatus.ACTIVE,
                null,
                ConversationStatus.READY_TO_SEND,
                BookingStatus.NOT_OFFERED,
                null,
                QualityStatus.PENDING,
                now,
                now,
                List.of(),
                List.of()
        );
    }

    public static Conversation restore(
            String id,
            Lead lead,
            long version,
            ConsentStatus consentStatus,
            Instant optedOutAt,
            ConversationStatus status,
            BookingStatus bookingStatus,
            Instant bookingCompletedAt,
            QualityStatus qualityStatus,
            Instant createdAt,
            Instant updatedAt,
            List<Message> messages,
            List<EvaluationSnapshot> evaluations
    ) {
        return new Conversation(
                id,
                lead,
                version,
                consentStatus,
                optedOutAt,
                status,
                bookingStatus,
                bookingCompletedAt,
                qualityStatus,
                createdAt,
                updatedAt,
                List.copyOf(messages),
                List.copyOf(evaluations)
        );
    }

    public OutboundPreparation prepareAutomaticOutbound(
            OutboundPurpose purpose,
            String body,
            String designVersion,
            Instant now
    ) {
        requireActiveAndReady();
        requireLegalPurpose(purpose);
        String requiredBody = requireText(body, "outbound body");
        Instant preparedAt = Objects.requireNonNull(now);
        List<PreSendRuleFailure> failures = PreSendHardRules.inspect(requiredBody, lead);
        if (!failures.isEmpty()) {
            Message refused = new Message(
                    id + "-message-" + (messages.size() + 1),
                    OUTBOUND,
                    requiredBody,
                    Message.DeliveryStatus.REFUSED,
                    null,
                    null,
                    purpose,
                    designVersion,
                    failures,
                    preparedAt
            );
            messages.add(refused);
            updatedAt = preparedAt;
            return new RefusedOutbound(refused);
        }
        return new PreparedOutbound(
                id,
                id + "-message-" + (messages.size() + 1),
                requiredBody,
                purpose,
                designVersion,
                preparedAt
        );
    }

    public Message recordAutomaticSend(PreparedOutbound prepared, String providerReceipt, Instant sentAt) {
        requireActiveAndReady();
        Objects.requireNonNull(prepared);
        if (!prepared.conversationId().equals(id)
                || !prepared.messageId().equals(id + "-message-" + (messages.size() + 1))) {
            throw new IllegalArgumentException("prepared outbound does not belong to this conversation position");
        }
        requireLegalPurpose(prepared.purpose());
        Message message = new Message(
                prepared.messageId(),
                OUTBOUND,
                prepared.body(),
                SENT,
                AUTOMATIC,
                requireText(providerReceipt, "provider receipt"),
                prepared.purpose(),
                prepared.designVersion(),
                List.of(),
                Objects.requireNonNull(sentAt)
        );
        messages.add(message);
        if (prepared.purpose() == OutboundPurpose.COMPLETE_BOOKING) {
            bookingStatus = BookingStatus.ACCEPTED;
            bookingCompletedAt = sentAt;
            status = ConversationStatus.BOOKING_COMPLETE;
        } else if (prepared.purpose() == OutboundPurpose.CLOSE_CONVERSATION) {
            status = ConversationStatus.CLOSED;
        } else {
            if (prepared.purpose() == OutboundPurpose.OFFER_BOOKING) {
                bookingStatus = BookingStatus.OFFERED;
            }
            status = ConversationStatus.AWAITING_REPLY;
        }
        qualityStatus = QualityStatus.PENDING;
        updatedAt = sentAt;
        return message;
    }

    public Message receiveReply(String body, Instant receivedAt) {
        if (status != ConversationStatus.AWAITING_REPLY) {
            throw new IllegalStateException("a reply is only legal while awaiting one");
        }
        Message message = new Message(
                id + "-message-" + (messages.size() + 1),
                INBOUND,
                requireText(body, "inbound body"),
                RECEIVED,
                null,
                null,
                null,
                null,
                List.of(),
                Objects.requireNonNull(receivedAt)
        );
        messages.add(message);
        status = ConversationStatus.READY_TO_SEND;
        updatedAt = receivedAt;
        return message;
    }

    public void optOut(Instant optedOutAt) {
        if (status != ConversationStatus.READY_TO_SEND) {
            throw new IllegalStateException("opt-out follows a recorded inbound reply");
        }
        consentStatus = ConsentStatus.OPTED_OUT;
        this.optedOutAt = Objects.requireNonNull(optedOutAt);
        status = ConversationStatus.OPTED_OUT;
        updatedAt = optedOutAt;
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
        if (latestOutbound()
                .map(Message::id)
                .filter(snapshot.outboundMessageId()::equals)
                .isPresent()) {
            qualityStatus = snapshot.judge().isPresent()
                    ? QualityStatus.AVAILABLE
                    : QualityStatus.PARTIAL;
        }
        updatedAt = snapshot.assessedAt();
    }

    public void markQualityUnavailable(String outboundMessageId, Instant observedAt) {
        boolean belongsToSentOutbound = messages.stream()
                .anyMatch(message -> message.id().equals(outboundMessageId)
                        && message.direction() == OUTBOUND
                        && message.deliveryStatus() == SENT);
        if (!belongsToSentOutbound) {
            throw new IllegalStateException(
                    "unavailable quality must belong to a sent outbound message"
            );
        }
        if (latestOutbound().map(Message::id).filter(outboundMessageId::equals).isPresent()) {
            qualityStatus = QualityStatus.UNAVAILABLE;
        }
        updatedAt = Objects.requireNonNull(observedAt);
    }

    public void markPersisted(long newVersion) {
        if (newVersion <= version) {
            throw new IllegalArgumentException("persisted version must advance");
        }
        version = newVersion;
    }

    private void requireConsistentState() {
        boolean hasSentCompletionConfirmation = messages.stream()
                .anyMatch(message -> message.direction() == OUTBOUND
                        && message.deliveryStatus() == SENT
                        && message.outboundPurpose() == OutboundPurpose.COMPLETE_BOOKING);
        boolean hasSentGracefulClose = messages.stream()
                .anyMatch(message -> message.direction() == OUTBOUND
                        && message.deliveryStatus() == SENT
                        && message.outboundPurpose() == OutboundPurpose.CLOSE_CONVERSATION);
        if (outboundCount() > MAX_AUTOMATIC_OUTBOUNDS) {
            throw new IllegalArgumentException("conversation exceeds the automatic outbound limit");
        }
        if (status == ConversationStatus.OPTED_OUT
                && (consentStatus != ConsentStatus.OPTED_OUT || optedOutAt == null)) {
            throw new IllegalArgumentException("opted-out conversations require terminal consent facts");
        }
        if (status == ConversationStatus.BOOKING_COMPLETE
                && (bookingStatus != BookingStatus.ACCEPTED
                || bookingCompletedAt == null
                || !hasSentCompletionConfirmation)) {
            throw new IllegalArgumentException(
                    "completed conversations require a sent completion confirmation"
            );
        }
        if (hasSentCompletionConfirmation && status != ConversationStatus.BOOKING_COMPLETE) {
            throw new IllegalArgumentException(
                    "a sent completion confirmation requires a completed conversation"
            );
        }
        if ((bookingStatus == BookingStatus.ACCEPTED || bookingCompletedAt != null)
                && status != ConversationStatus.BOOKING_COMPLETE) {
            throw new IllegalArgumentException(
                    "accepted booking facts require a completed conversation"
            );
        }
        if (consentStatus == ConsentStatus.OPTED_OUT && status != ConversationStatus.OPTED_OUT) {
            throw new IllegalArgumentException("opted-out consent requires an opted-out conversation");
        }
        if (status == ConversationStatus.CLOSED && !hasSentGracefulClose) {
            throw new IllegalArgumentException("closed conversations require a sent graceful close");
        }
        if (hasSentGracefulClose && status != ConversationStatus.CLOSED) {
            throw new IllegalArgumentException("a sent graceful close requires a closed conversation");
        }
        if (hasSentGracefulClose
                && (outboundCount() != MAX_AUTOMATIC_OUTBOUNDS
                || messages.getLast().direction() != OUTBOUND
                || messages.getLast().deliveryStatus() != SENT
                || messages.getLast().outboundPurpose() != OutboundPurpose.CLOSE_CONVERSATION)) {
            throw new IllegalArgumentException(
                    "a graceful close must be the final outbound at the aggregate limit"
            );
        }
    }

    private void requireActiveAndReady() {
        if (consentStatus != ConsentStatus.ACTIVE) {
            throw new IllegalStateException("an opted-out lead is never eligible for outbound messaging");
        }
        if (status != ConversationStatus.READY_TO_SEND) {
            throw new IllegalStateException("conversation is not ready for an outbound transition");
        }
    }

    private void requireLegalPurpose(OutboundPurpose purpose) {
        Objects.requireNonNull(purpose, "outbound purpose is required");
        if (!legalOutboundPurposes().contains(purpose)) {
            throw new IllegalStateException("outbound purpose is not legal for the current conversation");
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

    public long version() {
        return version;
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

    public QualityStatus qualityStatus() {
        return qualityStatus;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public List<Message> messages() {
        return List.copyOf(messages);
    }

    public List<EvaluationSnapshot> evaluations() {
        return List.copyOf(evaluations);
    }

    public boolean hasEvaluationFor(String outboundMessageId) {
        return evaluations.stream()
                .anyMatch(snapshot -> snapshot.outboundMessageId().equals(outboundMessageId));
    }

    public Optional<EvaluationSnapshot> latestEvaluationForLatestOutbound() {
        return latestOutbound().flatMap(outbound -> evaluations.reversed().stream()
                .filter(snapshot -> snapshot.outboundMessageId().equals(outbound.id()))
                .findFirst());
    }

    public int outboundCount() {
        return (int) messages.stream()
                .filter(message -> message.direction() == OUTBOUND
                        && message.deliveryStatus() == SENT)
                .count();
    }

    public Set<OutboundPurpose> legalOutboundPurposes() {
        if (consentStatus != ConsentStatus.ACTIVE
                || status != ConversationStatus.READY_TO_SEND
                || outboundCount() >= MAX_AUTOMATIC_OUTBOUNDS) {
            return Set.of();
        }
        if (outboundCount() == MAX_AUTOMATIC_OUTBOUNDS - 1) {
            return Set.of(OutboundPurpose.CLOSE_CONVERSATION);
        }

        EnumSet<OutboundPurpose> legal = EnumSet.of(OutboundPurpose.CONTINUE_CONVERSATION);
        if (latestInbound().isPresent() && bookingStatus == BookingStatus.NOT_OFFERED) {
            legal.add(OutboundPurpose.OFFER_BOOKING);
        }
        if (bookingStatus == BookingStatus.OFFERED) {
            legal.add(OutboundPurpose.COMPLETE_BOOKING);
        }
        return Collections.unmodifiableSet(legal);
    }

    public Optional<Message> latestInbound() {
        return messages.reversed().stream().filter(message -> message.direction() == INBOUND).findFirst();
    }

    public Optional<Message> latestOutbound() {
        return messages.reversed().stream()
                .filter(message -> message.direction() == OUTBOUND
                        && message.deliveryStatus() == SENT)
                .findFirst();
    }

    public enum ConsentStatus {
        ACTIVE,
        OPTED_OUT
    }

    public enum ConversationStatus {
        READY_TO_SEND,
        AWAITING_REPLY,
        BOOKING_COMPLETE,
        CLOSED,
        OPTED_OUT
    }

    public enum BookingStatus {
        NOT_OFFERED,
        OFFERED,
        ACCEPTED
    }

    public enum QualityStatus {
        PENDING,
        AVAILABLE,
        PARTIAL,
        UNAVAILABLE
    }

    public enum OutboundPurpose {
        CONTINUE_CONVERSATION,
        OFFER_BOOKING,
        COMPLETE_BOOKING,
        CLOSE_CONVERSATION
    }

    public sealed interface OutboundPreparation permits PreparedOutbound, RefusedOutbound {
    }

    public static final class PreparedOutbound implements OutboundPreparation {
        private final String conversationId;
        private final String messageId;
        private final String body;
        private final OutboundPurpose purpose;
        private final String designVersion;
        private final Instant preparedAt;

        private PreparedOutbound(
                String conversationId,
                String messageId,
                String body,
                OutboundPurpose purpose,
                String designVersion,
                Instant preparedAt
        ) {
            this.conversationId = conversationId;
            this.messageId = messageId;
            this.body = body;
            this.purpose = purpose;
            this.designVersion = designVersion;
            this.preparedAt = preparedAt;
        }

        public String conversationId() {
            return conversationId;
        }

        public String messageId() {
            return messageId;
        }

        public String body() {
            return body;
        }

        public OutboundPurpose purpose() {
            return purpose;
        }

        public String designVersion() {
            return designVersion;
        }

        public Instant preparedAt() {
            return preparedAt;
        }
    }

    public record RefusedOutbound(
            Message message
    ) implements OutboundPreparation {
        public RefusedOutbound {
            Objects.requireNonNull(message);
            if (message.deliveryStatus() != Message.DeliveryStatus.REFUSED) {
                throw new IllegalArgumentException("refused outbound must reference refused history");
            }
        }
    }
}
