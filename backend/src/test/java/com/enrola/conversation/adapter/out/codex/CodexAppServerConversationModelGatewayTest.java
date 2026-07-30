package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.Lead;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodexAppServerConversationModelGatewayTest {

    private static final Instant NOW = Instant.parse("2026-07-30T00:00:00Z");
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void sendsOnlyBoundedConversationFactsAndReturnsAPurposeFromTheLegalSet() {
        AtomicReference<ObjectNode> observedPrompt = new AtomicReference<>();
        AtomicReference<ObjectNode> observedSchema = new AtomicReference<>();
        CodexMessageGenerator generator = (prompt, schema) -> {
            observedPrompt.set(prompt);
            observedSchema.set(schema);
            ObjectNode result = json.createObjectNode();
            result.put("suggestedPurpose", "CONTINUE_CONVERSATION");
            result.put("interpretedReply", "The lead was imported with an evening-study preference.");
            result.put("draft", "Hi Maya, would evening study make a career change easier to fit around work?");
            return generated(result);
        };
        ConversationModelGateway gateway =
                new CodexAppServerConversationModelGateway(json, generator);

        ConversationModelGateway.ModelProposal proposal = gateway.proposeNextTurn(imported());

        assertThat(proposal.suggestedPurpose())
                .isEqualTo(Conversation.OutboundPurpose.CONTINUE_CONVERSATION);
        assertThat(proposal.draft()).contains("Hi Maya");
        assertThat(proposal.designVersion()).isEqualTo("test-design-v1");
        assertThat(observedPrompt.get().path("lead").propertyNames())
                .containsExactly("name", "course", "situation", "studyPreference");
        assertThat(observedPrompt.get().path("lead").path("course").path("name").asText())
                .isEqualTo("Diploma of Community Services");
        assertThat(observedPrompt.get()
                .path("lead")
                .path("course")
                .path("constrainedFacts")
                .size()).isEqualTo(1);
        assertThat(observedPrompt.get().path("messagePolicy").path("requiredEnding").asText())
                .isEqualTo(Conversation.REQUIRED_OPT_OUT_PHRASE);
        assertThat(observedPrompt.get().path("legalPurposes"))
                .extracting(JsonNode::asText)
                .containsExactly("CONTINUE_CONVERSATION");
        assertThat(observedPrompt.get().toString())
                .doesNotContain("crm-proof", "lead-proof", "conversation-proof", "evaluation");
        assertThat(observedSchema.get()
                .path("properties")
                .path("suggestedPurpose")
                .path("enum")
                .get(0)
                .asText()).isEqualTo("CONTINUE_CONVERSATION");
    }

    @Test
    void rejectsAProposalOutsideTheAggregateLegalSet() {
        CodexMessageGenerator generator = (prompt, schema) -> {
            ObjectNode result = json.createObjectNode();
            result.put("suggestedPurpose", "OFFER_BOOKING");
            result.put("interpretedReply", "Lead imported.");
            result.put("draft", "Would you like to book?");
            return generated(result);
        };
        ConversationModelGateway gateway =
                new CodexAppServerConversationModelGateway(json, generator);

        assertThatThrownBy(() -> gateway.proposeNextTurn(imported()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside the legal set");
    }

    @Test
    void offersTheModelContinueOrOfferAfterALeadReply() {
        AtomicReference<ObjectNode> observedSchema = new AtomicReference<>();
        CodexMessageGenerator generator = (prompt, schema) -> {
            observedSchema.set(schema);
            ObjectNode result = json.createObjectNode();
            result.put("suggestedPurpose", "CONTINUE_CONVERSATION");
            result.put("interpretedReply", "The lead asked a course question.");
            result.put(
                    "draft",
                    "The course takes 18 months. What would you like to understand next?"
                            + Conversation.REQUIRED_OPT_OUT_PHRASE
            );
            return generated(result);
        };
        Conversation conversation = imported();
        recordSent(conversation, Conversation.OutboundPurpose.CONTINUE_CONVERSATION, 1);
        conversation.receiveReply("How long is the course?", NOW.plusSeconds(2));

        ConversationModelGateway.ModelProposal proposal =
                new CodexAppServerConversationModelGateway(json, generator)
                        .proposeNextTurn(conversation);

        assertThat(proposal.suggestedPurpose())
                .isEqualTo(Conversation.OutboundPurpose.CONTINUE_CONVERSATION);
        assertThat(observedSchema.get()
                .path("properties")
                .path("suggestedPurpose")
                .path("enum"))
                .extracting(JsonNode::asText)
                .containsExactly("CONTINUE_CONVERSATION", "OFFER_BOOKING");
    }

    @Test
    void offersTheModelContinueOrCompleteAfterTheAggregateHasARecordedBookingOffer() {
        AtomicReference<ObjectNode> observedSchema = new AtomicReference<>();
        CodexMessageGenerator generator = (prompt, schema) -> {
            observedSchema.set(schema);
            ObjectNode result = json.createObjectNode();
            result.put("suggestedPurpose", "COMPLETE_BOOKING");
            result.put("interpretedReply", "The lead accepted the course chat.");
            result.put(
                    "draft",
                    "Great, Maya — your course chat is confirmed. "
                            + Conversation.REQUIRED_OPT_OUT_PHRASE
            );
            return generated(result);
        };
        Conversation conversation = imported();
        recordSent(conversation, Conversation.OutboundPurpose.CONTINUE_CONVERSATION, 1);
        conversation.receiveReply("Evenings work.", NOW.plusSeconds(2));
        recordSent(conversation, Conversation.OutboundPurpose.CONTINUE_CONVERSATION, 3);
        conversation.receiveReply("Please share the weekly shape.", NOW.plusSeconds(4));
        recordSent(conversation, Conversation.OutboundPurpose.OFFER_BOOKING, 5);
        conversation.receiveReply("Yes, please book the chat.", NOW.plusSeconds(6));

        ConversationModelGateway.ModelProposal proposal =
                new CodexAppServerConversationModelGateway(json, generator)
                        .proposeNextTurn(conversation);

        assertThat(proposal.suggestedPurpose())
                .isEqualTo(Conversation.OutboundPurpose.COMPLETE_BOOKING);
        assertThat(observedSchema.get()
                .path("properties")
                .path("suggestedPurpose")
                .path("enum"))
                .extracting(JsonNode::asText)
                .containsExactly("CONTINUE_CONVERSATION", "COMPLETE_BOOKING");
    }

    private static Conversation imported() {
        return Conversation.imported(
                "conversation-proof",
                new Lead(
                        "lead-proof",
                        "crm-proof",
                        "Maya Chen",
                        new CourseRecord(
                                "Diploma of Community Services",
                                List.of(new CourseRecord.ConstrainedFact(
                                        "course-duration",
                                        CourseRecord.Type.DURATION,
                                        "18 months"
                                ))
                        ),
                        "Career changer working full time",
                        "Prefers evenings"
                ),
                NOW
        );
    }

    private static CodexMessageGenerator.GenerationResult generated(ObjectNode result) {
        return new CodexMessageGenerator.GenerationResult(result, "test-design-v1");
    }

    private static void recordSent(
            Conversation conversation,
            Conversation.OutboundPurpose purpose,
            long second
    ) {
        Conversation.PreparedOutbound prepared = (Conversation.PreparedOutbound)
                conversation.prepareAutomaticOutbound(
                        purpose,
                        "A grounded message. " + Conversation.REQUIRED_OPT_OUT_PHRASE,
                        null,
                        NOW.plusSeconds(second)
                );
        conversation.recordAutomaticSend(
                prepared,
                "provider-" + second,
                NOW.plusSeconds(second)
        );
    }
}
