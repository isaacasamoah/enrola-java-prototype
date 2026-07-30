package com.enrola.conversation;

import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.domain.Conversation;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class RestartPersistenceTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Test
    void aFreshApplicationContextLoadsTheSameDurableConversation() {
        String conversationId;
        try (ConfigurableApplicationContext first = startApplication()) {
            LeadConversationService service = first.getBean(LeadConversationService.class);
            Conversation imported = service.importLeadAndStart(
                    new LeadConversationService.LeadImportCommand(
                            "crm-restart-proof",
                            "Maya Chen",
                            "Diploma of Community Services",
                            "Career changer working full time",
                            "Prefers evenings"
                    )
            );
            conversationId = imported.id();
            service.receiveReply(conversationId, "Yes, evenings would be ideal. I’m working full time at the moment.");
            service.receiveReply(conversationId, "That would help. I’m also wondering how long the course takes.");
            Conversation completed = service.receiveReply(
                    conversationId,
                    "That sounds manageable. A short chat would be great."
            );
            assertThat(completed.status()).isEqualTo(Conversation.ConversationStatus.BOOKING_COMPLETE);
            assertThat(completed.messages()).hasSize(7);
            assertThat(completed.evaluations()).hasSize(4);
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
                    .contains("https://enrol.example.invalid/diploma-community-services");
            assertThat(restored.evaluations()).hasSize(4);
            assertThat(restored.evaluations().getLast().score()).isEqualTo(92);
            assertThat(restored.version()).isEqualTo(5);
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
