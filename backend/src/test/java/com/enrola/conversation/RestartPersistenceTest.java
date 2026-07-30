package com.enrola.conversation;

import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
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
            Conversation imported = service.importLeadAndStart(
                    new LeadConversationService.LeadImportCommand(
                            "crm-restart-proof",
                            "Maya Chen",
                            new CourseRecord(
                                    "Diploma of Community Services",
                                    java.util.List.of()
                            ),
                            "Career changer working full time",
                            "Prefers evenings"
                    )
            );
            LocalDemoScenario scenario = first.getBean(LocalDemoScenario.class);
            Conversation refused = service.importLeadAndStart(
                    scenario.mayaRefusedPriceImport("restart-proof")
            );
            conversationId = imported.id();
            refusedConversationId = refused.id();
            assertThat(imported.messages()).hasSize(1);
            assertThat(imported.evaluations()).hasSize(1);
            assertThat(refused.status()).isEqualTo(Conversation.ConversationStatus.READY_TO_SEND);
            assertThat(refused.messages()).singleElement()
                    .extracting(Message::deliveryStatus)
                    .isEqualTo(Message.DeliveryStatus.REFUSED);
        }

        try (ConfigurableApplicationContext second = startApplication()) {
            Conversation restored = second.getBean(LeadConversationService.class).get(conversationId);
            assertThat(restored.id()).isEqualTo(conversationId);
            assertThat(restored.status()).isEqualTo(Conversation.ConversationStatus.AWAITING_REPLY);
            assertThat(restored.messages()).hasSize(1);
            assertThat(restored.evaluations()).hasSize(1);
            assertThat(restored.version()).isEqualTo(2);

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
            assertThat(restoredRefusal.lead().course().constrainedFacts()).hasSize(2);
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
