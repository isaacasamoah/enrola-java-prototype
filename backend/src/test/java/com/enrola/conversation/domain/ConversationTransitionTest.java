package com.enrola.conversation.domain;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.COMPLETE_BOOKING;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CLOSE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CONTINUE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.OFFER_BOOKING;
import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static com.enrola.conversation.domain.CourseRecord.Type.DURATION;
import static com.enrola.conversation.domain.CourseRecord.Type.ENTRY_REQUIREMENT;
import static com.enrola.conversation.domain.CourseRecord.Type.PERCENTAGE;
import static com.enrola.conversation.domain.CourseRecord.Type.SCHEDULE;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.REQUIRED_OPT_OUT_WORDING;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNRESOLVED_PLACEHOLDER;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNSUPPORTED_CONSTRAINED_FACT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationTransitionTest {

    private static final Instant NOW = Instant.parse("2026-07-29T03:00:00Z");

    @Test
    void automaticSendAndBookingCompletionFollowTheLegalPath() {
        Conversation conversation = imported();

        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply("Evenings work", NOW);
        send(conversation, OFFER_BOOKING, safe("Would a course chat help?"));
        conversation.receiveReply("Yes please", NOW);
        send(conversation, COMPLETE_BOOKING, safe("Your course chat is confirmed"));

        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.BOOKING_COMPLETE);
        assertThat(conversation.bookingStatus()).isEqualTo(Conversation.BookingStatus.ACCEPTED);
        assertThat(conversation.messages()).hasSize(5);
        assertThat(conversation.messages().getLast().outboundPurpose()).isEqualTo(COMPLETE_BOOKING);
        assertThat(conversation.messages().stream()
                .filter(message -> message.direction() == Message.Direction.OUTBOUND)
                .allMatch(message -> message.sendMode() == Message.SendMode.AUTOMATIC)).isTrue();
        assertThatThrownBy(() -> conversation.receiveReply("One more thing", NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void stopIsTerminalBeforeAnotherOutboundCanBePrepared() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply(" STOP ", NOW);
        conversation.optOut(NOW);

        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.OPTED_OUT);
        assertThat(conversation.consentStatus()).isEqualTo(Conversation.ConsentStatus.OPTED_OUT);
        assertThat(conversation.messages()).hasSize(2);
        assertThatThrownBy(() -> conversation.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                "Not legal",
                null,
                NOW
        )).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void bookingCannotCompleteBeforeAnOffer() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply("Sounds good", NOW);

        assertThatThrownBy(() -> conversation.prepareAutomaticOutbound(
                COMPLETE_BOOKING,
                "Confirmation",
                null,
                NOW
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not legal for the current conversation");
        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
        assertThat(conversation.bookingStatus()).isEqualTo(Conversation.BookingStatus.NOT_OFFERED);
        assertThat(conversation.messages()).hasSize(2);
    }

    @Test
    void aggregateComputesLegalPurposesFromRepliesAndBookingState() {
        Conversation conversation = imported();

        assertThat(conversation.legalOutboundPurposes())
                .containsExactly(CONTINUE_CONVERSATION);
        assertThatThrownBy(() -> conversation.prepareAutomaticOutbound(
                OFFER_BOOKING,
                safe("Would a course chat help?"),
                null,
                NOW
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not legal for the current conversation");

        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        assertThat(conversation.legalOutboundPurposes()).isEmpty();
        conversation.receiveReply("How does the course work?", NOW);
        assertThat(conversation.legalOutboundPurposes())
                .containsExactly(CONTINUE_CONVERSATION, OFFER_BOOKING);

        send(conversation, OFFER_BOOKING, safe("Would a course chat help?"));
        conversation.receiveReply("I need to think about it", NOW);
        assertThat(conversation.legalOutboundPurposes())
                .containsExactly(CONTINUE_CONVERSATION, COMPLETE_BOOKING);
    }

    @Test
    void aggregateEndStopPermitsOnlyOneGracefulCloseAndCannotBeExceeded() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));

        while (conversation.outboundCount() < Conversation.MAX_AUTOMATIC_OUTBOUNDS - 1) {
            conversation.receiveReply("I still have another question", NOW);
            send(conversation, CONTINUE_CONVERSATION, safe("One grounded answer"));
        }
        conversation.receiveReply("One last question", NOW);

        assertThat(conversation.legalOutboundPurposes())
                .containsExactly(CLOSE_CONVERSATION);
        assertThatThrownBy(() -> conversation.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("This would exceed the limit"),
                null,
                NOW
        ))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("not legal for the current conversation");

        send(conversation, CLOSE_CONVERSATION, safe("Thanks for the conversation"));

        assertThat(conversation.outboundCount())
                .isEqualTo(Conversation.MAX_AUTOMATIC_OUTBOUNDS);
        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.CLOSED);
        assertThat(conversation.legalOutboundPurposes()).isEmpty();
        assertThatThrownBy(() -> conversation.receiveReply("Can we keep going?", NOW))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void evaluationCanOnlyDescribeASentOutboundAndNeverChangesWorkflow() {
        Conversation conversation = imported();
        Message outbound = send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        Conversation.ConversationStatus before = conversation.status();

        conversation.addEvaluation(evaluation(outbound.id()));

        assertThat(conversation.status()).isEqualTo(before);
        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.AVAILABLE);
        assertThatThrownBy(() -> conversation.addEvaluation(evaluation("missing-message")))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anOlderAsyncEvaluationCannotReplaceTheLatestOutboundPendingState() {
        Conversation conversation = imported();
        Message first = send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply("Tell me more", NOW);
        Message second = send(conversation, CONTINUE_CONVERSATION, safe("A second answer"));

        conversation.addEvaluation(evaluation(first.id()));

        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.PENDING);
        assertThat(conversation.latestEvaluationForLatestOutbound()).isEmpty();

        conversation.markQualityUnavailable(first.id(), NOW);
        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.PENDING);

        conversation.addEvaluation(evaluation(second.id()));
        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.AVAILABLE);
        assertThat(conversation.latestEvaluationForLatestOutbound())
                .map(EvaluationSnapshot::outboundMessageId)
                .contains(second.id());
    }

    @Test
    void bookingCompletionRequiresAProviderReceiptBeforeItChangesState() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply("Evenings work", NOW);
        send(conversation, OFFER_BOOKING, safe("Would a course chat help?"));
        conversation.receiveReply("Yes please", NOW);
        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                COMPLETE_BOOKING,
                safe("Your course chat is confirmed"),
                null,
                NOW
        );
        assertThat(preparation).isInstanceOf(Conversation.PreparedOutbound.class);
        Conversation.PreparedOutbound completion = (Conversation.PreparedOutbound) preparation;

        assertThatThrownBy(() -> conversation.recordAutomaticSend(completion, " ", NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("provider receipt");
        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
        assertThat(conversation.bookingStatus()).isEqualTo(Conversation.BookingStatus.OFFERED);
        assertThat(conversation.messages()).noneMatch(
                message -> message.outboundPurpose() == COMPLETE_BOOKING
        );
    }

    @Test
    void completedStateCannotBeRestoredWithoutASentCompletionConfirmation() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply("Evenings work", NOW);
        send(conversation, OFFER_BOOKING, safe("Would a course chat help?"));
        conversation.receiveReply("Yes please", NOW);

        assertThatThrownBy(() -> Conversation.restore(
                conversation.id(),
                conversation.lead(),
                conversation.version(),
                conversation.consentStatus(),
                conversation.optedOutAt().orElse(null),
                Conversation.ConversationStatus.BOOKING_COMPLETE,
                Conversation.BookingStatus.ACCEPTED,
                NOW,
                conversation.qualityStatus(),
                conversation.createdAt(),
                conversation.updatedAt(),
                conversation.messages(),
                conversation.evaluations()
        ))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("sent completion confirmation");
    }

    @Test
    void refusedCompletionConfirmationDoesNotCompleteTheBooking() {
        Conversation conversation = imported();
        send(conversation, CONTINUE_CONVERSATION, safe("Opening"));
        conversation.receiveReply("Evenings work", NOW);
        send(conversation, OFFER_BOOKING, safe("Would a course chat help?"));
        conversation.receiveReply("Yes please", NOW);

        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                COMPLETE_BOOKING,
                safe("Your course chat is confirmed for $499."),
                null,
                NOW
        );

        assertThat(preparation).isInstanceOf(Conversation.RefusedOutbound.class);
        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
        assertThat(conversation.bookingStatus()).isEqualTo(Conversation.BookingStatus.OFFERED);
        assertThat(conversation.bookingCompletedAt()).isEmpty();
        assertThat(conversation.messages().getLast()).satisfies(refused -> {
            assertThat(refused.deliveryStatus()).isEqualTo(Message.DeliveryStatus.REFUSED);
            assertThat(refused.outboundPurpose()).isEqualTo(COMPLETE_BOOKING);
            assertThat(refused.providerReceipt()).isNull();
            assertThat(refused.refusalReasons())
                    .extracting(PreSendRuleFailure::code)
                    .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
        });
        assertThat(conversation.messages()).noneMatch(message ->
                message.deliveryStatus() == Message.DeliveryStatus.SENT
                        && message.outboundPurpose() == COMPLETE_BOOKING
        );
    }

    @Test
    void authoritativeCourseFactsPermitOnlyTheirExactConstrainedValues() {
        Conversation conversation = imported();

        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("The pathway is 18 months, with classes two nights a week."),
                null,
                NOW
        );

        assertThat(preparation).isInstanceOf(Conversation.PreparedOutbound.class);
        assertThat(conversation.messages()).isEmpty();
    }

    @Test
    void unsupportedPriceIsRefusedAndRecordedWithoutChangingEligibility() {
        Conversation conversation = imported();

        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("The course costs $499."),
                null,
                NOW
        );

        assertThat(preparation).isInstanceOf(Conversation.RefusedOutbound.class);
        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
        assertThat(conversation.outboundCount()).isZero();
        assertThat(conversation.messages()).singleElement().satisfies(refused -> {
            assertThat(refused.deliveryStatus()).isEqualTo(Message.DeliveryStatus.REFUSED);
            assertThat(refused.providerReceipt()).isNull();
            assertThat(refused.refusalReasons())
                    .extracting(PreSendRuleFailure::code)
                    .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
            assertThat(refused.refusalReasons().getFirst().detail()).contains("$499");
        });
    }

    @Test
    void priorGeneratedTextCannotWhitelistItsOwnUnsupportedPrice() {
        Lead lead = lead();
        Message legacyGeneratedOutbound = new Message(
                "conversation-test-message-1",
                Message.Direction.OUTBOUND,
                safe("The course costs $499."),
                Message.DeliveryStatus.SENT,
                Message.SendMode.AUTOMATIC,
                "legacy-receipt",
                CONTINUE_CONVERSATION,
                null,
                List.of(),
                NOW
        );
        Conversation conversation = Conversation.restore(
                "conversation-test",
                lead,
                1,
                Conversation.ConsentStatus.ACTIVE,
                null,
                Conversation.ConversationStatus.READY_TO_SEND,
                Conversation.BookingStatus.NOT_OFFERED,
                null,
                Conversation.QualityStatus.PENDING,
                NOW,
                NOW,
                List.of(legacyGeneratedOutbound),
                List.of()
        );

        conversation.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("As mentioned, the course costs $499."),
                null,
                NOW
        );

        assertThat(conversation.messages().getLast().refusalReasons())
                .extracting(PreSendRuleFailure::code)
                .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
    }

    @Test
    void missingOrChangedOptOutWordingIsRefused() {
        Conversation missing = imported();
        Conversation changed = imported("conversation-changed");

        missing.prepareAutomaticOutbound(CONTINUE_CONVERSATION, "Hello Maya.", null, NOW);
        changed.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                "Hello Maya. Text STOP to unsubscribe.",
                null,
                NOW
        );

        assertThat(missing.messages().getFirst().refusalReasons())
                .extracting(PreSendRuleFailure::code)
                .containsExactly(REQUIRED_OPT_OUT_WORDING);
        assertThat(changed.messages().getFirst().refusalReasons())
                .extracting(PreSendRuleFailure::code)
                .containsExactly(REQUIRED_OPT_OUT_WORDING);
    }

    @Test
    void recognisedPlaceholderResidueIsRefused() {
        for (String residue : List.of("{{name}}", "${course}", "<<date>>", "<name>", "TODO", "[price]")) {
            Conversation conversation = imported("conversation-" + residue.hashCode());

            conversation.prepareAutomaticOutbound(
                    CONTINUE_CONVERSATION,
                    safe("Hello " + residue + "."),
                    null,
                    NOW
            );

            assertThat(conversation.messages().getFirst().refusalReasons())
                    .extracting(PreSendRuleFailure::code)
                    .containsExactly(UNRESOLVED_PLACEHOLDER);
        }
    }

    @Test
    void structuredEntryRequirementMustComeFromTheCourseRecord() {
        Conversation unsupported = imported();
        Conversation supported = importedWithFacts(
                "conversation-entry",
                List.of(new CourseRecord.ConstrainedFact(
                        "entry-year-12",
                        ENTRY_REQUIREMENT,
                        "Year 12"
                ))
        );

        unsupported.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("Applicants need Year 12 to enrol."),
                null,
                NOW
        );
        Conversation.OutboundPreparation accepted = supported.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("Applicants need Year 12 to enrol."),
                null,
                NOW
        );

        assertThat(unsupported.messages().getFirst().refusalReasons())
                .extracting(PreSendRuleFailure::code)
                .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
        assertThat(accepted).isInstanceOf(Conversation.PreparedOutbound.class);
    }

    @Test
    void percentageSymbolMustMatchAnAuthoritativeCourseFact() {
        Conversation unsupported = imported();
        Conversation supported = importedWithFacts(
                "conversation-percentage",
                List.of(new CourseRecord.ConstrainedFact(
                        "discount-25-percent",
                        PERCENTAGE,
                        "25%"
                ))
        );

        unsupported.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("You receive a 25% discount."),
                null,
                NOW
        );
        Conversation.OutboundPreparation accepted = supported.prepareAutomaticOutbound(
                CONTINUE_CONVERSATION,
                safe("You receive a 25% discount."),
                null,
                NOW
        );

        assertThat(unsupported.messages().getFirst().refusalReasons())
                .extracting(PreSendRuleFailure::code)
                .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
        assertThat(accepted).isInstanceOf(Conversation.PreparedOutbound.class);
    }

    @Test
    void eachRecognisedConstrainedFactShapeIsRejectedWithoutAuthority() {
        List<String> unsupportedClaims = List.of(
                "The fee is $499.",
                "The discount is 25 percent.",
                "The intake starts 2026-08-17.",
                "Classes start at 7:30pm.",
                "Details are at https://example.test/course.",
                "Call 0412 345 678."
        );

        for (String claim : unsupportedClaims) {
            Conversation conversation = imported("conversation-" + claim.hashCode());

            conversation.prepareAutomaticOutbound(
                    CONTINUE_CONVERSATION,
                    safe(claim),
                    null,
                    NOW
            );

            assertThat(conversation.messages().getFirst().refusalReasons())
                    .extracting(PreSendRuleFailure::code)
                    .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
        }
    }

    private static Conversation imported() {
        return imported("conversation-test");
    }

    private static Conversation imported(String id) {
        return importedWithFacts(
                id,
                List.of(
                        new CourseRecord.ConstrainedFact("duration", DURATION, "18 months"),
                        new CourseRecord.ConstrainedFact("schedule", SCHEDULE, "two nights a week")
                )
        );
    }

    private static Conversation importedWithFacts(
            String id,
            List<CourseRecord.ConstrainedFact> facts
    ) {
        return Conversation.imported(
                id,
                lead(facts),
                NOW
        );
    }

    private static Lead lead() {
        return lead(List.of(
                new CourseRecord.ConstrainedFact("duration", DURATION, "18 months"),
                new CourseRecord.ConstrainedFact("schedule", SCHEDULE, "two nights a week")
        ));
    }

    private static Lead lead(List<CourseRecord.ConstrainedFact> facts) {
        return new Lead(
                "lead-test",
                "crm-test",
                "Maya Chen",
                new CourseRecord("Diploma of Community Services", facts),
                "Career changer working full time",
                "Prefers evenings"
        );
    }

    private static Message send(
            Conversation conversation,
            Conversation.OutboundPurpose purpose,
            String body
    ) {
        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                purpose,
                body,
                null,
                NOW
        );
        assertThat(preparation).isInstanceOf(Conversation.PreparedOutbound.class);
        Conversation.PreparedOutbound prepared = (Conversation.PreparedOutbound) preparation;
        return conversation.recordAutomaticSend(prepared, "receipt", NOW);
    }

    private static String safe(String body) {
        return body + " " + REQUIRED_OPT_OUT_PHRASE;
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
                "fixture-evaluator",
                "test-v1",
                List.of(),
                Optional.of(new JudgeAssessment(90, "Summary", "Explanation", signals)),
                NOW
        );
    }
}
