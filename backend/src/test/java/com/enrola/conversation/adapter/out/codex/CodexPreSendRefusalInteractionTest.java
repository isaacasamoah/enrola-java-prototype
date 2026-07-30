package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.application.OutboundMessagePort;
import com.enrola.conversation.domain.Conversation;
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
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Clock;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "enrola.generation.provider=codex",
        "enrola.generation.codex.command=/definitely-missing-enrola-codex"
})
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
@Import(CodexPreSendRefusalInteractionTest.ProbeConfiguration.class)
class CodexPreSendRefusalInteractionTest {

    private static final String DESIGN_VERSION = "test-design-v1";

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc http;

    @Autowired
    private ConversationModelGateway modelGateway;

    @BeforeEach
    void resetSendProbe() {
        ProbeConfiguration.SEND_ATTEMPTS.set(0);
        ProbeConfiguration.MODE.set(ProbeConfiguration.DraftMode.UNSUPPORTED_PRICE);
    }

    @Test
    void unsupportedFactFromCodexIsRefusedRecordedAndNeverSent() throws Exception {
        assertThat(modelGateway).isInstanceOf(CodexAppServerConversationModelGateway.class);

        String response = http.perform(post("/api/v1/local-demo/scenarios/maya/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY_TO_SEND"))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("REFUSED"))
                .andExpect(jsonPath("$.messages[0].sendMode").doesNotExist())
                .andExpect(jsonPath("$.messages[0].outboundPurpose")
                        .value("CONTINUE_CONVERSATION"))
                .andExpect(jsonPath("$.messages[0].body").value(
                        "Hi Maya — this course costs $499. "
                                + Conversation.REQUIRED_OPT_OUT_PHRASE
                ))
                .andExpect(jsonPath("$.messages[0].refusalReasons.length()").value(1))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].code")
                        .value("UNSUPPORTED_CONSTRAINED_FACT"))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].detail")
                        .value("Unsupported price claim: $499"))
                .andExpect(jsonPath("$.evaluations.length()").value(0))
                .andExpect(jsonPath("$.qualityStatus").value("PENDING"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(ProbeConfiguration.SEND_ATTEMPTS.get()).isZero();

        String conversationId = new ObjectMapper()
                .readTree(response)
                .get("conversationId")
                .asText();
        http.perform(get("/api/v1/conversations/{conversationId}", conversationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("REFUSED"))
                .andExpect(jsonPath("$.messages[0].designVersion").value(DESIGN_VERSION))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].code")
                        .value("UNSUPPORTED_CONSTRAINED_FACT"));
        assertThat(ProbeConfiguration.SEND_ATTEMPTS.get()).isZero();
    }

    @Test
    void safeCodexProposalPersistsAndProjectsItsDesignVersion() throws Exception {
        ProbeConfiguration.MODE.set(ProbeConfiguration.DraftMode.SAFE);

        String response = http.perform(post("/api/v1/local-demo/scenarios/maya/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("SENT"))
                .andExpect(jsonPath("$.messages[0].designVersion").value(DESIGN_VERSION))
                .andExpect(jsonPath("$.qualityStatus").value("PARTIAL"))
                .andExpect(jsonPath("$.latestEvaluation.source")
                        .value(CodexConversationEvaluator.SOURCE))
                .andExpect(jsonPath("$.latestEvaluation.guardrails.length()").value(5))
                .andExpect(jsonPath("$.latestEvaluation.judge").doesNotExist())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(ProbeConfiguration.SEND_ATTEMPTS.get()).isOne();
        String conversationId = new ObjectMapper()
                .readTree(response)
                .get("conversationId")
                .asText();
        http.perform(get("/api/v1/conversations/{conversationId}", conversationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].designVersion").value(DESIGN_VERSION));
    }

    @Test
    void obsoleteEnrolmentUrlIsRefusedAfterTheCourseRecordMovesToAMeetingLink() throws Exception {
        ProbeConfiguration.MODE.set(ProbeConfiguration.DraftMode.OBSOLETE_ENROLMENT_URL);

        http.perform(post("/api/v1/local-demo/scenarios/maya/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("READY_TO_SEND"))
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("REFUSED"))
                .andExpect(jsonPath("$.messages[0].designVersion").value(DESIGN_VERSION))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].code")
                        .value("UNSUPPORTED_CONSTRAINED_FACT"))
                .andExpect(jsonPath("$.messages[0].refusalReasons[0].detail")
                        .value("Unsupported URL claim: "
                                + "https://enrol.example.invalid/diploma-community-services"));

        assertThat(ProbeConfiguration.SEND_ATTEMPTS.get()).isZero();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProbeConfiguration {
        private static final AtomicInteger SEND_ATTEMPTS = new AtomicInteger();
        private static final AtomicReference<DraftMode> MODE =
                new AtomicReference<>(DraftMode.UNSUPPORTED_PRICE);

        enum DraftMode {
            UNSUPPORTED_PRICE,
            SAFE,
            OBSOLETE_ENROLMENT_URL
        }

        @Bean
        @Primary
        CodexMessageGenerator unsupportedFactCodexResult(ObjectMapper json) {
            return (prompt, schema) -> {
                ObjectNode result = json.createObjectNode();
                result.put(
                        "suggestedPurpose",
                        schema.path("properties")
                                .path("suggestedPurpose")
                                .path("enum")
                                .get(0)
                                .asText()
                );
                result.put("interpretedReply", "The lead was imported.");
                String draft = switch (MODE.get()) {
                    case UNSUPPORTED_PRICE -> "Hi Maya — this course costs $499. "
                            + Conversation.REQUIRED_OPT_OUT_PHRASE;
                    case SAFE -> "Hi Maya, what would make a career change feel worthwhile? "
                            + Conversation.REQUIRED_OPT_OUT_PHRASE;
                    case OBSOLETE_ENROLMENT_URL -> "Old link: "
                            + "https://enrol.example.invalid/diploma-community-services "
                            + Conversation.REQUIRED_OPT_OUT_PHRASE;
                };
                result.put("draft", draft);
                return new CodexMessageGenerator.GenerationResult(result, DESIGN_VERSION);
            };
        }

        @Bean
        @Primary
        OutboundMessagePort sendProbe(Clock clock) {
            return (conversationId, outbound) -> {
                SEND_ATTEMPTS.incrementAndGet();
                return new OutboundMessagePort.SendReceipt(
                        "unexpected-send",
                        clock.instant()
                );
            };
        }
    }
}
