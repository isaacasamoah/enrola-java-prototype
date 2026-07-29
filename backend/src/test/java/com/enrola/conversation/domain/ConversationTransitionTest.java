package com.enrola.conversation.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.COMPLETE_BOOKING;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CONTINUE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.OFFER_BOOKING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationTransitionTest {

    private static final Instant NOW = Instant.parse("2026-07-29T03:00:00Z");

    @Test
    void automaticSendAndBookingCompletionFollowTheLegalPath() {
        Conversation conversation = imported();

        send(conversation, CONTINUE_CONVERSATION, "Opening");
        conversation.receiveReply("Evenings work", NOW);
        send(conversation, OFFER_BOOKING, "Would a course chat help?");
        conversation.receiveReply("Yes please", NOW);
        conversation.completeBooking(NOW);

        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.BOOKING_COMPLETE);
        assertThat(conversation.bookingStatus()).isEqualTo(Conversation.BookingStatus.ACCEPTED);
        assertThat(conversation.messages()).hasSize(4);
        assertThat(conversation.messages().stream()
                .filter(message -> message.direction() == Message.Direction.OUTBOUND)
                .allMatch(message -> message.sendMode() == Message.SendMode.AUTOMATIC)).isTrue();
        assertThatThrownBy(() -> conversation.receiveReply("One more thing", NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stopIsTerminalBeforeAnotherOutboundCanBePrepared() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, "Opening");
        conversation.receiveReply(" STOP ", NOW);
        conversation.optOut(NOW);

        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.OPTED_OUT);
        assertThat(conversation.consentStatus()).isEqualTo(Conversation.ConsentStatus.OPTED_OUT);
        assertThat(conversation.messages()).hasSize(2);
        assertThatThrownBy(() -> conversation.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                "Not legal",
                NOW
        )).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void bookingCannotCompleteBeforeAnOffer() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, "Opening");
        conversation.receiveReply("Sounds good", NOW);

        assertThatThrownBy(() -> conversation.completeBooking(NOW))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("only after it was offered");
        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
    }

    @Test
    void evaluationCanOnlyDescribeASentOutboundAndNeverChangesWorkflow() {
        Conversation conversation = imported();
        Message outbound = send(conversation, CONTINUE_CONVERSATION, "Opening");
        Conversation.ConversationStatus before = conversation.status();

        conversation.addEvaluation(evaluation(outbound.id()));

        assertThat(conversation.status()).isEqualTo(before);
        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.AVAILABLE);
        assertThatThrownBy(() -> conversation.addEvaluation(evaluation("missing-message")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void completeBookingProposalCannotCreateAnOutbound() {
        Conversation conversation = imported();

        assertThatThrownBy(() -> conversation.prepareAutomaticOutbound(
                COMPLETE_BOOKING,
                "No outbound",
                NOW
        )).isInstanceOf(IllegalStateException.class);
    }

    private static Conversation imported() {
        return Conversation.imported(
                "conversation-test",
                new Lead(
                        "lead-test",
                        "crm-test",
                        "Maya Chen",
                        "Diploma of Community Services",
                        "Career changer working full time",
                        "Prefers evenings"
                ),
                NOW
        );
    }

    private static Message send(
            Conversation conversation,
            Conversation.OutboundPurpose purpose,
            String body
    ) {
        Conversation.PreparedOutbound prepared = conversation.prepareAutomaticOutbound(
                purpose,
                body,
                NOW
        );
        return conversation.recordAutomaticSend(prepared, "receipt", NOW);
    }

    private static EvaluationSnapshot evaluation(String outboundMessageId) {
        Map<String, Integer> signals = new LinkedHashMap<>();
        signals.put("Context use", 90);
        signals.put("Relevance", 90);
        signals.put("Empathy & tone", 90);
        signals.put("Grounding", 90);
        signals.put("Clarity", 90);
        signals.put("Next step", 90);
        return new EvaluationSnapshot(
                "evaluation-test-" + outboundMessageId,
                outboundMessageId,
                "independent-evaluator",
                "test-v1",
                90,
                "Summary",
                "Explanation",
                signals,
                NOW
        );
    }
}
