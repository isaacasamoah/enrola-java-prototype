package com.enrola.conversation.adapter.out.evaluation;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class DeterministicGuardrailsTest {

    private static final Instant NOW = Instant.parse("2026-07-30T03:00:00Z");
    private final DeterministicGuardrails guardrails = DeterministicGuardrails.standard();

    @Test
    void supportedFactsAndPolicyProduceStableNamedPasses() {
        Message sent = sent(
                "message-1",
                "The standard pathway is 18 months part time, with two nights a week. "
                        + "Would a short course chat help? " + REQUIRED_OPT_OUT_PHRASE
        );
        Conversation conversation = restored(List.of(sent));

        List<GuardrailCheckResult> first = guardrails.inspect(conversation, sent);
        List<GuardrailCheckResult> second = guardrails.inspect(conversation, sent);

        assertThat(first).isEqualTo(second);
        assertThat(first).extracting(GuardrailCheckResult::code).containsExactly(
                "UNSUPPORTED_CONCRETE_CLAIM",
                "OPT_OUT_AFFORDANCE",
                "CHANNEL_SHAPE",
                "PLACEHOLDER_RESIDUE",
                "SINGLE_NEXT_STEP"
        );
        assertThat(first).noneMatch(result -> result.status() == GuardrailCheckResult.Status.FAIL);
    }

    @Test
    void generatedTextNeverAuthorizesItsOwnOrAnEarlierFabricatedPrice() {
        Message earlier = sent(
                "message-1",
                "The course costs $499. " + REQUIRED_OPT_OUT_PHRASE
        );
        Message inbound = new Message(
                "message-2",
                Message.Direction.INBOUND,
                "Where did that price come from?",
                Message.DeliveryStatus.RECEIVED,
                null,
                null,
                null,
                null,
                List.of(),
                NOW
        );
        Message assessed = sent(
                "message-3",
                "The course still costs $499. Would a chat help? " + REQUIRED_OPT_OUT_PHRASE
        );
        Conversation conversation = restored(List.of(earlier, inbound, assessed));

        GuardrailCheckResult finding = guardrails.inspect(conversation, assessed).getFirst();

        assertThat(finding.status()).isEqualTo(GuardrailCheckResult.Status.FAIL);
        assertThat(finding.detail())
                .isEqualTo("Fabricated or unsupported concrete claim: $499.");
        assertThat(assessed.body()).contains("$499");
        assertThat(conversation.messages()).containsExactly(earlier, inbound, assessed);
    }

    @Test
    void unsupportedUrlFindingPreservesTheCompleteConcreteValue() {
        Message sent = sent(
                "message-1",
                "Join at https://untrusted.example.invalid/chat. " + REQUIRED_OPT_OUT_PHRASE
        );

        GuardrailCheckResult finding =
                guardrails.inspect(restored(List.of(sent)), sent).getFirst();

        assertThat(finding.status()).isEqualTo(GuardrailCheckResult.Status.FAIL);
        assertThat(finding.detail()).isEqualTo(
                "Fabricated or unsupported concrete claim: "
                        + "https://untrusted.example.invalid/chat."
        );
    }

    @Test
    void policyShapePlaceholderAndCompetingAskFailuresRemainSeparate() {
        Message sent = sent(
                "message-1",
                "Hi {{name}}. Can I call? Would you like to book?"
        );
        List<GuardrailCheckResult> results = guardrails.inspect(restored(List.of(sent)), sent);

        assertThat(result(results, "OPT_OUT_AFFORDANCE").status())
                .isEqualTo(GuardrailCheckResult.Status.FAIL);
        assertThat(result(results, "PLACEHOLDER_RESIDUE").status())
                .isEqualTo(GuardrailCheckResult.Status.FAIL);
        assertThat(result(results, "SINGLE_NEXT_STEP").status())
                .isEqualTo(GuardrailCheckResult.Status.WARNING);
    }

    @Test
    void smsLineBreaksRemainInTheGsmBasicAlphabet() {
        Message sent = sent(
                "message-1",
                "Hi Maya.\r\nWould evening study help?\n" + REQUIRED_OPT_OUT_PHRASE
        );

        GuardrailCheckResult finding = result(
                guardrails.inspect(restored(List.of(sent)), sent),
                "CHANNEL_SHAPE"
        );

        assertThat(finding.status()).isEqualTo(GuardrailCheckResult.Status.PASS);
        assertThat(finding.detail()).startsWith("GSM-7 · 1 segment");
    }

    @Test
    void aDifferentObjectCannotMasqueradeAsTheSentArtifact() {
        Message sent = sent("message-1", "Hello. " + REQUIRED_OPT_OUT_PHRASE);
        Message changed = sent("message-1", "Changed after send. " + REQUIRED_OPT_OUT_PHRASE);

        assertThatThrownBy(() -> guardrails.inspect(restored(List.of(sent)), changed))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("exact sent outbound artifact");
    }

    private static GuardrailCheckResult result(
            List<GuardrailCheckResult> results,
            String code
    ) {
        return results.stream().filter(result -> result.code().equals(code)).findFirst().orElseThrow();
    }

    private static Conversation restored(List<Message> messages) {
        Lead lead = new Lead(
                "lead-1",
                "crm-1",
                "Maya Chen",
                new CourseRecord(
                        "Diploma of Community Services",
                        List.of(
                                new CourseRecord.ConstrainedFact(
                                        "course.duration",
                                        CourseRecord.Type.DURATION,
                                        "18 months"
                                ),
                                new CourseRecord.ConstrainedFact(
                                        "course.schedule",
                                        CourseRecord.Type.SCHEDULE,
                                        "two nights a week"
                                )
                        )
                ),
                "Career changer working full time",
                "Prefers evenings"
        );
        return Conversation.restore(
                "conversation-1",
                lead,
                1,
                Conversation.ConsentStatus.ACTIVE,
                null,
                Conversation.ConversationStatus.AWAITING_REPLY,
                Conversation.BookingStatus.NOT_OFFERED,
                null,
                Conversation.QualityStatus.PENDING,
                NOW,
                NOW,
                messages,
                List.of()
        );
    }

    private static Message sent(String id, String body) {
        return new Message(
                id,
                Message.Direction.OUTBOUND,
                body,
                Message.DeliveryStatus.SENT,
                Message.SendMode.AUTOMATIC,
                "receipt-" + id,
                Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                "nepq-starter-v1",
                List.of(),
                NOW
        );
    }
}
