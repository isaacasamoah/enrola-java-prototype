package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.util.Set;

final class CodexAppServerConversationModelGateway implements ConversationModelGateway {

    private static final int MAX_INTERPRETATION_LENGTH = 240;
    private static final int MAX_DRAFT_LENGTH = 480;

    private final ObjectMapper json;
    private final CodexMessageGenerator generator;

    CodexAppServerConversationModelGateway(
            ObjectMapper json,
            CodexMessageGenerator generator
    ) {
        this.json = json;
        this.generator = generator;
    }

    @Override
    public ModelProposal proposeNextTurn(Conversation conversation) {
        Set<Conversation.OutboundPurpose> legalPurposes = conversation.legalOutboundPurposes();
        if (legalPurposes.isEmpty()) {
            throw new IllegalStateException("conversation has no legal outbound purpose");
        }
        CodexMessageGenerator.GenerationResult generated =
                generator.generate(
                        prompt(conversation, legalPurposes),
                        outputSchema(legalPurposes)
                );
        JsonNode result = generated.output();

        Conversation.OutboundPurpose suggestedPurpose;
        try {
            suggestedPurpose = Conversation.OutboundPurpose.valueOf(
                    requiredText(result, "suggestedPurpose", "suggested purpose")
            );
        } catch (IllegalArgumentException error) {
            throw new IllegalArgumentException(
                    "model returned a purpose outside the legal set",
                    error
            );
        }
        if (!legalPurposes.contains(suggestedPurpose)) {
            throw new IllegalArgumentException("model returned a purpose outside the legal set");
        }
        String interpretation = boundedText(
                result,
                "interpretedReply",
                "reply interpretation",
                MAX_INTERPRETATION_LENGTH
        );
        String draft = boundedText(result, "draft", "outbound draft", MAX_DRAFT_LENGTH);
        return new ModelProposal(
                suggestedPurpose,
                interpretation,
                draft,
                generated.designVersion()
        );
    }

    private ObjectNode prompt(
            Conversation conversation,
            Set<Conversation.OutboundPurpose> legalPurposes
    ) {
        ObjectNode prompt = json.createObjectNode();
        ArrayNode purposes = prompt.putArray("legalPurposes");
        legalPurposes.forEach(purpose -> purposes.add(purpose.name()));
        Lead lead = conversation.lead();
        ObjectNode leadFacts = prompt.putObject("lead");
        leadFacts.put("name", lead.name());
        ObjectNode course = leadFacts.putObject("course");
        course.put("name", lead.course().name());
        ArrayNode constrainedFacts = course.putArray("constrainedFacts");
        for (CourseRecord.ConstrainedFact fact : lead.course().constrainedFacts()) {
            ObjectNode item = constrainedFacts.addObject();
            item.put("type", fact.type().name());
            item.put("value", fact.value());
        }
        leadFacts.put("situation", lead.situation());
        leadFacts.put("studyPreference", lead.studyPreference());

        prompt.putObject("messagePolicy")
                .put("requiredEnding", Conversation.REQUIRED_OPT_OUT_PHRASE);

        ObjectNode state = prompt.putObject("state");
        state.put("consent", conversation.consentStatus().name());
        state.put("conversation", conversation.status().name());
        state.put("booking", conversation.bookingStatus().name());

        ArrayNode messages = prompt.putArray("messages");
        for (Message message : conversation.messages()) {
            ObjectNode item = messages.addObject();
            item.put("direction", message.direction().name());
            item.put("body", message.body());
        }
        return prompt;
    }

    private ObjectNode outputSchema(Set<Conversation.OutboundPurpose> legalPurposes) {
        ObjectNode schema = json.createObjectNode();
        schema.put("type", "object");
        schema.put("additionalProperties", false);
        ArrayNode required = schema.putArray("required");
        required.add("suggestedPurpose");
        required.add("interpretedReply");
        required.add("draft");

        ObjectNode properties = schema.putObject("properties");
        ObjectNode purposeSchema = properties.putObject("suggestedPurpose");
        purposeSchema.put("type", "string");
        ArrayNode purposeEnum = purposeSchema.putArray("enum");
        legalPurposes.forEach(purpose -> purposeEnum.add(purpose.name()));
        ObjectNode interpretation = properties.putObject("interpretedReply");
        interpretation.put("type", "string");
        interpretation.put("minLength", 1);
        interpretation.put("maxLength", MAX_INTERPRETATION_LENGTH);
        ObjectNode draft = properties.putObject("draft");
        draft.put("type", "string");
        draft.put("minLength", 1);
        draft.put("maxLength", MAX_DRAFT_LENGTH);
        return schema;
    }

    private static String boundedText(
            JsonNode result,
            String field,
            String label,
            int maximumLength
    ) {
        String value = requiredText(result, field, label);
        if (value.codePointCount(0, value.length()) > maximumLength) {
            throw new IllegalArgumentException(label + " exceeds its maximum length");
        }
        return value;
    }

    private static String requiredText(JsonNode result, String field, String label) {
        String value = result.path(field).asText();
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }
}
