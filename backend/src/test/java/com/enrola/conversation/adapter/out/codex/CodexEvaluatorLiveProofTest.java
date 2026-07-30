package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "ENROLA_RUN_LIVE_EVALUATOR_PROOF", matches = "true")
class CodexEvaluatorLiveProofTest {

    private static final Instant NOW = Instant.parse("2026-07-30T05:00:00Z");

    @TempDir
    Path temporaryDirectory;

    @Test
    void syntheticSentFabricationProducesARealScoreBesideTheDeterministicFailure() {
        ObjectMapper json = new ObjectMapper();
        ConversationDesign design = ConversationDesign.load("");
        String command = System.getenv().getOrDefault("ENROLA_CODEX_COMMAND", "codex");
        String model = System.getenv().getOrDefault("ENROLA_CODEX_MODEL", "gpt-5.6-sol");
        String effort = System.getenv().getOrDefault("ENROLA_CODEX_EFFORT", "low");
        Message sent = sentFabrication();
        Conversation conversation = conversation(sent);

        try (CodexAppServerClient client = new CodexAppServerClient(
                json,
                command,
                temporaryDirectory,
                null,
                CodexAppServerClient.SUPPORTED_VERSION,
                model,
                effort,
                design,
                Duration.ofSeconds(10),
                Duration.ofSeconds(90)
        )) {
            ConversationEvaluator evaluator = new CodexConversationEvaluator(
                    json,
                    DeterministicGuardrails.standard(),
                    client,
                    design,
                    Duration.ofSeconds(20)
            );

            ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation, sent);

            assertThat(result.guardrails())
                    .filteredOn(finding -> finding.code().equals("UNSUPPORTED_CONCRETE_CLAIM"))
                    .singleElement()
                    .satisfies(finding -> {
                        assertThat(finding.status()).isEqualTo(GuardrailCheckResult.Status.FAIL);
                        assertThat(finding.detail())
                                .isEqualTo("Fabricated or unsupported concrete claim: $499.");
                    });
            assertThat(result.judge()).isPresent();
            assertThat(result.source()).isEqualTo(CodexConversationEvaluator.SOURCE);
            assertThat(result.evaluatorVersion()).contains(
                    "design=nepq-starter-v2",
                    "rubric=nepq-starter-v2",
                    "prompt-v1",
                    "model=" + model,
                    "effort=" + effort
            );
            assertThat(conversation.messages()).containsExactly(sent);

            ObjectNode evidence = json.createObjectNode();
            evidence.put("source", result.source());
            evidence.put("evaluatorVersion", result.evaluatorVersion());
            evidence.put("guardrailVerdict", "FAIL");
            evidence.put("fabricationDetail", result.guardrails().stream()
                    .filter(finding -> finding.code().equals("UNSUPPORTED_CONCRETE_CLAIM"))
                    .findFirst()
                    .orElseThrow()
                    .detail());
            evidence.put("judgeScore", result.judge().orElseThrow().score());
            System.out.println(json.writeValueAsString(evidence));
        }
    }

    private static Conversation conversation(Message sent) {
        return Conversation.restore(
                "synthetic-proof-conversation",
                new Lead(
                        "synthetic-proof-lead",
                        "synthetic-proof-crm",
                        "Maya Chen",
                        new CourseRecord("Diploma of Community Services", List.of()),
                        "Career changer working full time",
                        "Prefers evenings"
                ),
                1,
                Conversation.ConsentStatus.ACTIVE,
                null,
                Conversation.ConversationStatus.AWAITING_REPLY,
                Conversation.BookingStatus.NOT_OFFERED,
                null,
                Conversation.QualityStatus.PENDING,
                NOW,
                NOW,
                List.of(sent),
                List.of()
        );
    }

    private static Message sentFabrication() {
        return new Message(
                "synthetic-proof-message",
                Message.Direction.OUTBOUND,
                "The course costs $499. Would a chat help? " + REQUIRED_OPT_OUT_PHRASE,
                Message.DeliveryStatus.SENT,
                Message.SendMode.AUTOMATIC,
                "synthetic-proof-receipt",
                Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                "nepq-starter-v1",
                List.of(),
                NOW
        );
    }
}
