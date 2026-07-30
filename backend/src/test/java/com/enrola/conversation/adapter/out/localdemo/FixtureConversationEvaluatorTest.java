package com.enrola.conversation.adapter.out.localdemo;

import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.application.ConversationRepository;
import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.application.OutboundMessagePort;
import com.enrola.conversation.application.PostSendEvaluationEngine;
import com.enrola.conversation.application.SynchronousPostSendEvaluationDispatcher;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CONTINUE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;

class FixtureConversationEvaluatorTest {

    private static final Instant NOW = Instant.parse("2026-07-30T01:00:00Z");

    @Test
    void anUnscriptedLegalOutboundStillReceivesAnAvailablePopulatedQualityScore() {
        AtomicReference<Conversation> stored = new AtomicReference<>();
        ConversationRepository repository = new ConversationRepository() {
            @Override
            public Conversation save(Conversation conversation) {
                stored.set(conversation);
                return conversation;
            }

            @Override
            public Optional<Conversation> findById(String conversationId) {
                return Optional.ofNullable(stored.get())
                        .filter(conversation -> conversation.id().equals(conversationId));
            }

            @Override
            public Optional<Conversation> findByIdForUpdate(String conversationId) {
                return findById(conversationId);
            }

            @Override
            public List<PendingEvaluation> findPendingEvaluations() {
                return List.of();
            }
        };
        AtomicInteger proposalNumber = new AtomicInteger();
        ConversationModelGateway modelGateway = conversation ->
                new ConversationModelGateway.ModelProposal(
                        CONTINUE_CONVERSATION,
                        "legal unscripted continuation",
                        "Unscripted outbound " + proposalNumber.incrementAndGet()
                                + " " + REQUIRED_OPT_OUT_PHRASE,
                        null
        );
        AtomicInteger identifier = new AtomicInteger();
        com.enrola.conversation.application.IdentifierSource identifierSource =
                kind -> kind + "-" + identifier.incrementAndGet();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        PostSendEvaluationEngine evaluation = new PostSendEvaluationEngine(
                new FixtureConversationEvaluator(false),
                identifierSource,
                clock
        );
        LeadConversationService service = new LeadConversationService(
                repository,
                modelGateway,
                (conversationId, outbound) -> new OutboundMessagePort.SendReceipt(
                        "receipt-" + outbound.messageId(),
                        NOW
                ),
                new SynchronousPostSendEvaluationDispatcher(repository, evaluation),
                evaluation,
                identifierSource,
                clock
        );

        Conversation conversation = service.importLeadAndStart(
                new LeadConversationService.LeadImportCommand(
                        "crm-unscripted",
                        "Maya Chen",
                        new CourseRecord("Diploma of Community Services", List.of()),
                        "Career changer working full time",
                        "Prefers evenings"
                )
        );
        for (int reply = 1; reply <= 4; reply++) {
            conversation = service.receiveReply(conversation.id(), "Reply " + reply);
        }

        assertThat(conversation.outboundCount()).isEqualTo(5);
        assertThat(conversation.evaluations()).hasSize(5);
        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.AVAILABLE);
        assertThat(conversation.evaluations().getLast().source()).isEqualTo("fixture-evaluator");
        assertThat(conversation.evaluations().getLast().guardrails()).isEmpty();
        assertThat(conversation.evaluations().getLast().judge().orElseThrow().score()).isEqualTo(80);
        assertThat(conversation.evaluations().getLast().judge().orElseThrow().signals()).hasSize(6);
        assertThat(conversation.evaluations().getLast().judge().orElseThrow().summary())
                .contains("generic deterministic local-demo quality assessment");
    }
}
