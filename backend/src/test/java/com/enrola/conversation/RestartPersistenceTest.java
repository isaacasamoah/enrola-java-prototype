package com.enrola.conversation;

import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.application.ConversationRepository;
import com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.EvaluationSnapshot;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.Message;
import com.enrola.conversation.domain.PreSendRuleFailure;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNSUPPORTED_CONSTRAINED_FACT;

@Testcontainers
class RestartPersistenceTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Test
    void aFreshApplicationContextLoadsTheSameDurableConversation() {
        String conversationId;
        String refusedConversationId;
        String partialConversationId;
        String typedReplyConversationId;
        String typedStopConversationId;
        try (ConfigurableApplicationContext first = startApplication()) {
            LeadConversationService service = first.getBean(LeadConversationService.class);
            LocalDemoScenario scenario = first.getBean(LocalDemoScenario.class);
            Conversation imported = service.importLeadAndStart(
                    scenario.mayaImport("restart-proof")
            );
            Conversation refused = service.importLeadAndStart(
                    scenario.mayaRefusedPriceImport("restart-proof")
            );
            Conversation partial = service.importLeadAndStart(
                    scenario.mayaImport("partial-restart-proof")
            );
            Conversation typedReply = service.importLeadAndStart(
                    scenario.mayaImport("typed-reply-restart-proof")
            );
            Conversation typedStop = service.importLeadAndStart(
                    scenario.mayaImport("typed-stop-restart-proof")
            );
            Message partialOutbound = partial.latestOutbound().orElseThrow();
            partial.addEvaluation(new EvaluationSnapshot(
                    "evaluation-partial-restart-proof",
                    partialOutbound.id(),
                    "codex-app-server-task-independent-judge",
                    "guardrails-v1|design=nepq-starter-v1|rubric=nepq-starter-v1"
                            + "|prompt-v1|model=test-model|effort=low",
                    List.of(new GuardrailCheckResult(
                            "UNSUPPORTED_CONCRETE_CLAIM",
                            GuardrailCheckResult.Status.FAIL,
                            "Fabricated or unsupported concrete claim: $499."
                    )),
                    Optional.empty(),
                    Instant.parse("2026-07-30T04:30:00Z")
            ));
            first.getBean(ConversationRepository.class).save(partial);
            conversationId = imported.id();
            refusedConversationId = refused.id();
            partialConversationId = partial.id();
            typedReplyConversationId = typedReply.id();
            typedStopConversationId = typedStop.id();
            service.recordReply(
                    typedReplyConversationId,
                    "How long does it take?"
            );
            service.recordReply(typedStopConversationId, " sToP ");
            service.receiveReply(conversationId, "Yes, evenings would be ideal. I’m working full time at the moment.");
            service.receiveReply(conversationId, "That would help. I’m also wondering how long the course takes.");
            Conversation completed = service.receiveReply(
                    conversationId,
                    "That sounds manageable. A short chat would be great."
            );
            assertThat(completed.status()).isEqualTo(Conversation.ConversationStatus.BOOKING_COMPLETE);
            assertThat(completed.messages()).hasSize(7);
            assertThat(completed.evaluations()).hasSize(4);
            assertThat(refused.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
            assertThat(refused.messages()).singleElement()
                    .extracting(Message::deliveryStatus)
                    .isEqualTo(Message.DeliveryStatus.REFUSED);
        }

        try (ConfigurableApplicationContext second = startApplication()) {
            Conversation restored = second.getBean(LeadConversationService.class).get(conversationId);
            assertThat(restored.id()).isEqualTo(conversationId);
            assertThat(restored.status()).isEqualTo(Conversation.ConversationStatus.BOOKING_COMPLETE);
            assertThat(restored.bookingStatus()).isEqualTo(Conversation.BookingStatus.ACCEPTED);
            assertThat(restored.messages()).hasSize(7);
            assertThat(restored.messages().getLast().outboundPurpose())
                    .isEqualTo(Conversation.OutboundPurpose.COMPLETE_BOOKING);
            assertThat(restored.messages().getLast().body())
                    .contains("https://meet.example.invalid/diploma-community-services-chat");
            assertThat(restored.evaluations()).hasSize(4);
            assertThat(restored.evaluations().getLast().judge().orElseThrow().score()).isEqualTo(92);
            assertThat(restored.version()).isEqualTo(5);

            Conversation restoredRefusal = second.getBean(LeadConversationService.class)
                    .get(refusedConversationId);
            assertThat(restoredRefusal.status())
                    .isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
            assertThat(restoredRefusal.messages()).singleElement().satisfies(refused -> {
                assertThat(refused.deliveryStatus()).isEqualTo(Message.DeliveryStatus.REFUSED);
                assertThat(refused.body()).contains("$499");
                assertThat(refused.refusalReasons())
                        .extracting(PreSendRuleFailure::code)
                        .containsExactly(UNSUPPORTED_CONSTRAINED_FACT);
            });
            assertThat(restoredRefusal.evaluations()).isEmpty();
            assertThat(restoredRefusal.lead().course().constrainedFacts()).hasSize(3);
            assertThat(restoredRefusal.version()).isEqualTo(2);

            Conversation restoredPartial = second.getBean(LeadConversationService.class)
                    .get(partialConversationId);
            assertThat(restoredPartial.qualityStatus()).isEqualTo(Conversation.QualityStatus.PARTIAL);
            assertThat(restoredPartial.evaluations()).hasSize(2);
            assertThat(restoredPartial.evaluations().getLast()).satisfies(snapshot -> {
                assertThat(snapshot.judge()).isEmpty();
                assertThat(snapshot.guardrailVerdict())
                        .isEqualTo(EvaluationSnapshot.GuardrailVerdict.FAIL);
                assertThat(snapshot.guardrails()).singleElement()
                        .extracting(GuardrailCheckResult::detail)
                        .isEqualTo("Fabricated or unsupported concrete claim: $499.");
            });

            Conversation restoredTypedReply = second.getBean(LeadConversationService.class)
                    .get(typedReplyConversationId);
            assertThat(restoredTypedReply.status())
                    .isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
            assertThat(restoredTypedReply.messages()).hasSize(2);
            assertThat(restoredTypedReply.messages().getLast()).satisfies(reply -> {
                assertThat(reply.direction()).isEqualTo(Message.Direction.INBOUND);
                assertThat(reply.deliveryStatus()).isEqualTo(Message.DeliveryStatus.RECEIVED);
                assertThat(reply.body()).isEqualTo("How long does it take?");
            });

            Conversation restoredTypedStop = second.getBean(LeadConversationService.class)
                    .get(typedStopConversationId);
            assertThat(restoredTypedStop.status())
                    .isEqualTo(Conversation.ConversationStatus.OPTED_OUT);
            assertThat(restoredTypedStop.consentStatus())
                    .isEqualTo(Conversation.ConsentStatus.OPTED_OUT);
            assertThat(restoredTypedStop.messages()).hasSize(2);
            assertThat(restoredTypedStop.messages().getLast().body()).isEqualTo(" sToP ");
        }
    }

    private ConfigurableApplicationContext startApplication() {
        return new SpringApplicationBuilder(EnrolaBackendApplication.class)
                .web(WebApplicationType.NONE)
                .profiles("local-demo")
                .run(
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword()
                );
    }
}
