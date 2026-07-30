package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.Lead;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CodexAppServerConversationModelGatewayTest {

    private static final Instant NOW = Instant.parse("2026-07-30T00:00:00Z");
    private final ObjectMapper json = new ObjectMapper();

    @Test
    void sendsOnlyBoundedConversationFactsAndReturnsTheRequestedPurpose() {
        AtomicReference<ObjectNode> observedPrompt = new AtomicReference<>();
        AtomicReference<ObjectNode> observedSchema = new AtomicReference<>();
        CodexMessageGenerator generator = (prompt, schema) -> {
            observedPrompt.set(prompt);
            observedSchema.set(schema);
            ObjectNode result = json.createObjectNode();
            result.put("suggestedPurpose", "CONTINUE_CONVERSATION");
            result.put("interpretedReply", "The lead was imported with an evening-study preference.");
            result.put("draft", "Hi Maya, would evening study make a career change easier to fit around work?");
            return result;
        };
        ConversationModelGateway gateway =
                new CodexAppServerConversationModelGateway(json, generator);

        ConversationModelGateway.ModelProposal proposal = gateway.proposeNextTurn(imported());

        assertThat(proposal.suggestedPurpose())
                .isEqualTo(Conversation.OutboundPurpose.CONTINUE_CONVERSATION);
        assertThat(proposal.draft()).contains("Hi Maya");
        assertThat(observedPrompt.get().path("lead").propertyNames())
                .containsExactly("name", "course", "situation", "studyPreference");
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
    void rejectsAProposalOutsideTheSingleRequestedPurpose() {
        CodexMessageGenerator generator = (prompt, schema) -> {
            ObjectNode result = json.createObjectNode();
            result.put("suggestedPurpose", "OFFER_BOOKING");
            result.put("interpretedReply", "Lead imported.");
            result.put("draft", "Would you like to book?");
            return result;
        };
        ConversationModelGateway gateway =
                new CodexAppServerConversationModelGateway(json, generator);

        assertThatThrownBy(() -> gateway.proposeNextTurn(imported()))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("outside the requested schema");
    }

    private static Conversation imported() {
        return Conversation.imported(
                "conversation-proof",
                new Lead(
                        "lead-proof",
                        "crm-proof",
                        "Maya Chen",
                        "Diploma of Community Services",
                        "Career changer working full time",
                        "Prefers evenings"
                ),
                NOW
        );
    }
}
