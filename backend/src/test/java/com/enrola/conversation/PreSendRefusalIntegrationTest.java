package com.enrola.conversation;

import com.enrola.conversation.application.OutboundMessagePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@Import(PreSendRefusalIntegrationTest.SendProbeConfiguration.class)
class PreSendRefusalIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc http;

    @BeforeEach
    void resetSendProbe() {
        SendProbeConfiguration.SEND_ATTEMPTS.set(0);
    }

    @Test
    void unsupportedPriceIsDurableAndNeverCrossesTheSenderOrEvaluatorBoundary() throws Exception {
        String response = http.perform(post("/api/v1/local-demo/scenarios/maya/refused-price/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY_TO_SEND"))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("REFUSED"))
                .andExpect(jsonPath("$.messages[0].sendMode").doesNotExist())
                .andExpect(jsonPath("$.messages[0].outboundPurpose").value("CONTINUE_CONVERSATION"))
                .andExpect(jsonPath("$.messages[0].body").value(
                        "Hi Maya — the course costs $499. Reply STOP to opt out."
                ))
                .andExpect(jsonPath("$.messages[0].refusalReasons.length()").value(1))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].code")
                        .value("UNSUPPORTED_CONSTRAINED_FACT"))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].detail").value(
                        "Unsupported price claim: $499"
                ))
                .andExpect(jsonPath("$.evaluations.length()").value(0))
                .andExpect(jsonPath("$.latestEvaluation").doesNotExist())
                .andExpect(jsonPath("$.qualityStatus").value("PENDING"))
                .andExpect(jsonPath("$.nextAction").value("PROCESS_NEXT_ACTION"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(SendProbeConfiguration.SEND_ATTEMPTS.get()).isZero();

        String conversationId = new tools.jackson.databind.ObjectMapper()
                .readTree(response)
                .get("conversationId")
                .asText();
        http.perform(get("/api/v1/conversations/{conversationId}", conversationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("REFUSED"))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].detail")
                        .value("Unsupported price claim: $499"));
        assertThat(SendProbeConfiguration.SEND_ATTEMPTS.get()).isZero();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class SendProbeConfiguration {
        private static final AtomicInteger SEND_ATTEMPTS = new AtomicInteger();

        @Bean
        @Primary
        OutboundMessagePort sendProbe(Clock clock) {
            return (conversationId, outbound) -> {
                SEND_ATTEMPTS.incrementAndGet();
                return new OutboundMessagePort.SendReceipt("unexpected-send", clock.instant());
            };
        }
    }
}
