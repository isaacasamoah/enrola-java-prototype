package com.enrola.conversation;

import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Message;
import com.enrola.conversation.domain.PreSendRuleFailure;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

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
        try (ConfigurableApplicationContext first = startApplication()) {
            LeadConversationService service = first.getBean(LeadConversationService.class);
            LocalDemoScenario scenario = first.getBean(LocalDemoScenario.class);
            Conversation imported = service.importLeadAndStart(
                    scenario.mayaImport("restart-proof")
            );
            Conversation refused = service.importLeadAndStart(
                    scenario.mayaRefusedPriceImport("restart-proof")
            );
            conversationId = imported.id();
            refusedConversationId = refused.id();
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
            assertThat(restored.evaluations().getLast().score()).isEqualTo(92);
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
