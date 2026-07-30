package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;

class CodexConversationEvaluatorTest {

    private static final Instant NOW = Instant.parse("2026-07-30T03:30:00Z");
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void judgeReceivesCanonicalUntrustedDataAndProducesDerivedVersionedScore() {
        Message sent = sent(
                "The standard pathway is 18 months part time. Would a chat help? "
                        + REQUIRED_OPT_OUT_PHRASE
        );
        CapturingJudge judge = new CapturingJudge(successOutput());
        CodexConversationEvaluator evaluator = evaluator(judge);

        ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation(sent), sent);

        assertThat(result.source()).isEqualTo(CodexConversationEvaluator.SOURCE);
        assertThat(result.evaluatorVersion())
                .isEqualTo("guardrails-v1|design=nepq-starter-v1|rubric=nepq-starter-v1"
                        + "|prompt-v1|model=test-model|effort=low");
        assertThat(result.judge().orElseThrow().score()).isEqualTo(85);
        assertThat(result.guardrails()).hasSize(5);
        assertThat(judge.input.toString())
                .contains(sent.body())
                .contains("\"id\":\"course.duration\"")
                .doesNotContain("conversation-1", "lead-1", "crm-1", "receipt-1");
        assertThat(judge.rubric)
                .contains("Designer-owned assessment rubric (nepq-starter-v1)")
                .contains("integer from 0 to 100")
                .contains("warm, low-pressure");
        assertThat(judge.timeout).isEqualTo(Duration.ofSeconds(20));
    }

    @Test
    void judgeFailureRetainsFabricationFindingAsPartialWithoutInventingScore() {
        Message sent = sent("The course costs $499. " + REQUIRED_OPT_OUT_PHRASE);
        CodexConversationEvaluator evaluator = evaluator(new FailingJudge());

        ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation(sent), sent);

        assertThat(result.judge()).isEmpty();
        assertThat(result.guardrails()).filteredOn(
                finding -> finding.code().equals("UNSUPPORTED_CONCRETE_CLAIM")
        ).singleElement().satisfies(finding -> {
            assertThat(finding.status()).isEqualTo(GuardrailCheckResult.Status.FAIL);
            assertThat(finding.detail()).contains("$499");
        });
        assertThat(result.evaluatorVersion()).contains("model=test-model", "effort=low");
    }

    private CodexConversationEvaluator evaluator(CodexConversationEvaluator.JudgeTransport judge) {
        return new CodexConversationEvaluator(
                json,
                DeterministicGuardrails.standard(),
                judge,
                ConversationDesign.load(""),
                Duration.ofSeconds(20)
        );
    }

    private JsonNode successOutput() {
        return json.readTree("""
                {
                  "summary": "A useful, grounded invitation.",
                  "explanation": "The message uses the known duration and asks one proportionate question.",
                  "signals": {
                    "contextUse": 80,
                    "relevance": 82,
                    "empathyAndTone": 84,
                    "grounding": 90,
                    "clarity": 86,
                    "nextStep": 88
                  }
                }
                """);
    }

    private static Conversation conversation(Message sent) {
        return Conversation.restore(
                "conversation-1",
                new Lead(
                        "lead-1",
                        "crm-1",
                        "Maya Chen",
                        new CourseRecord(
                                "Diploma of Community Services",
                                List.of(new CourseRecord.ConstrainedFact(
                                        "course.duration",
                                        CourseRecord.Type.DURATION,
                                        "18 months"
                                ))
                        ),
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

    private static Message sent(String body) {
        return new Message(
                "message-1",
                Message.Direction.OUTBOUND,
                body,
                Message.DeliveryStatus.SENT,
                Message.SendMode.AUTOMATIC,
                "receipt-1",
                Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                "nepq-starter-v1",
                List.of(),
                NOW
        );
    }

    private final class CapturingJudge implements CodexConversationEvaluator.JudgeTransport {
        private final JsonNode output;
        private ObjectNode input;
        private String rubric;
        private Duration timeout;

        private CapturingJudge(JsonNode output) {
            this.output = output;
        }

        @Override
        public CodexConversationEvaluator.JudgeCompletion judge(
                ObjectNode input,
                ObjectNode outputSchema,
                String developerRubric,
                Duration timeout
        ) {
            this.input = input;
            this.rubric = developerRubric;
            this.timeout = timeout;
            assertThat(outputSchema.path("additionalProperties").asBoolean()).isFalse();
            return new CodexConversationEvaluator.JudgeCompletion(output, modelIdentity(), effortIdentity());
        }

        @Override
        public String modelIdentity() {
            return "test-model";
        }

        @Override
        public String effortIdentity() {
            return "low";
        }
    }

    private static final class FailingJudge implements CodexConversationEvaluator.JudgeTransport {
        @Override
        public CodexConversationEvaluator.JudgeCompletion judge(
                ObjectNode input,
                ObjectNode outputSchema,
                String developerRubric,
                Duration timeout
        ) {
            throw new IllegalStateException("judge unavailable");
        }

        @Override
        public String modelIdentity() {
            return "test-model";
        }

        @Override
        public String effortIdentity() {
            return "low";
        }
    }
}
