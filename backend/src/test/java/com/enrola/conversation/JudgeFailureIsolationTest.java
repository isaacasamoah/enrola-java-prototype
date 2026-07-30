package com.enrola.conversation;

import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationRepository;
import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.application.OutboundMessagePort;
import com.enrola.conversation.application.PostSendEvaluationEngine;
import com.enrola.conversation.application.SynchronousPostSendEvaluationDispatcher;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.GuardrailCheckResult;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;

class JudgeFailureIsolationTest {

    private static final Instant NOW = Instant.parse("2026-07-30T04:00:00Z");

    @Test
    void aMissingJudgePersistsPartialGuardrailsWithoutChangingTheSentWorkflow() {
        AtomicReference<Conversation> stored = new AtomicReference<>();
        ConversationRepository repository = new ConversationRepository() {
            @Override
            public Conversation save(Conversation conversation) {
                stored.set(conversation);
                return conversation;
            }

            @Override
            public Optional<Conversation> findById(String conversationId) {
                return Optional.ofNullable(stored.get());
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
        ConversationEvaluator partialEvaluator = (conversation, sent) ->
                new ConversationEvaluator.EvaluationResult(
                        "codex-app-server-task-independent-judge",
                        "guardrails-v1|design=nepq-starter-v1|rubric=nepq-starter-v1"
                                + "|prompt-v1|model=test-model|effort=low",
                        List.of(new GuardrailCheckResult(
                                "UNSUPPORTED_CONCRETE_CLAIM",
                                GuardrailCheckResult.Status.PASS,
                                "Every detected concrete value is authoritative."
                        )),
                        Optional.empty()
        );
        AtomicInteger identifiers = new AtomicInteger();
        com.enrola.conversation.application.IdentifierSource identifierSource =
                kind -> kind + "-" + identifiers.incrementAndGet();
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        PostSendEvaluationEngine evaluation = new PostSendEvaluationEngine(
                partialEvaluator,
                identifierSource,
                clock
        );
        LeadConversationService service = new LeadConversationService(
                repository,
                conversation -> new com.enrola.conversation.application.ConversationModelGateway.ModelProposal(
                        Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                        "lead imported",
                        "Hi Maya. Would evening study help? " + REQUIRED_OPT_OUT_PHRASE,
                        null
                ),
                (conversationId, outbound) -> new OutboundMessagePort.SendReceipt("receipt-1", NOW),
                new SynchronousPostSendEvaluationDispatcher(repository, evaluation),
                evaluation,
                identifierSource,
                clock
        );

        Conversation conversation = service.importLeadAndStart(
                new LeadConversationService.LeadImportCommand(
                        "crm-1",
                        "Maya Chen",
                        new CourseRecord("Diploma of Community Services", List.of()),
                        "Career changer working full time",
                        "Prefers evenings"
                )
        );

        assertThat(conversation.status()).isEqualTo(Conversation.ConversationStatus.AWAITING_REPLY);
        assertThat(conversation.messages()).singleElement().satisfies(message -> {
            assertThat(message.deliveryStatus()).isEqualTo(
                    com.enrola.conversation.domain.Message.DeliveryStatus.SENT
            );
            assertThat(message.providerReceipt()).isEqualTo("receipt-1");
        });
        assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.PARTIAL);
        assertThat(conversation.evaluations()).singleElement().satisfies(snapshot -> {
            assertThat(snapshot.judge()).isEmpty();
            assertThat(snapshot.guardrails()).hasSize(1);
        });
    }
}
