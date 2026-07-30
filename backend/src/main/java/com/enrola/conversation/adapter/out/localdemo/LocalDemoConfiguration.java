package com.enrola.conversation.adapter.out.localdemo;

import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.application.IdentifierSource;
import com.enrola.conversation.application.OutboundMessagePort;
import com.enrola.conversation.domain.Conversation;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.COMPLETE_BOOKING;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CONTINUE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.OFFER_BOOKING;
import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;

@Configuration
@Profile("local-demo")
public class LocalDemoConfiguration {

    @Bean
    Clock localDemoClock() {
        return Clock.systemUTC();
    }

    @Bean
    IdentifierSource localDemoIdentifiers() {
        return kind -> kind + "-" + UUID.randomUUID();
    }

    @Bean
    LocalDemoScenario localDemoScenario() {
        return new LocalDemoScenario();
    }

    @Bean
    @ConditionalOnProperty(
            prefix = "enrola.generation",
            name = "provider",
            havingValue = "local",
            matchIfMissing = true
    )
    ConversationModelGateway deterministicConversationModelGateway() {
        return conversation -> {
            if (conversation.outboundCount() == 0
                    && conversation.lead().externalLeadId().startsWith("mock-crm-maya-refused-price-")) {
                return proposal(
                        CONTINUE_CONVERSATION,
                        "unsafe price fixture requested",
                        "Hi Maya — the course costs $499. " + REQUIRED_OPT_OUT_PHRASE
                );
            }
            return switch (conversation.outboundCount()) {
            case 0 -> proposal(
                    CONTINUE_CONVERSATION,
                    "lead imported",
                    withOptOutFooter("Hi Maya — I saw you’re exploring Enrola’s Diploma of Community Services. "
                            + "You mentioned wanting a career change without stepping away from work. "
                            + "Would evening study be the easiest place to start?")
            );
            case 1 -> proposal(
                    CONTINUE_CONVERSATION,
                    "evening study preferred while working full time",
                    withOptOutFooter("That makes sense. The evening option is designed for people balancing work, "
                            + "with classes two nights a week. Would it help if I shared what a typical week looks like?"
                    )
            );
            case 2 -> proposal(
                    OFFER_BOOKING,
                    "course duration and weekly shape requested",
                    withOptOutFooter("Absolutely. The standard pathway is 18 months part time. "
                            + "A typical week has two evening classes "
                            + "plus flexible self-paced work. If that feels manageable, I can help you book a short "
                            + "course chat to talk through the timetable.")
            );
            case 3 -> proposal(
                    COMPLETE_BOOKING,
                    "short course chat accepted",
                    withOptOutFooter(
                            "Great, Maya — your short course chat about evening study in the Diploma of Community "
                                    + "Services is confirmed. Join your course chat here: "
                                    + "https://meet.example.invalid/diploma-community-services-chat"
                    )
            );
            default -> throw new IllegalStateException("local demo has no further model proposal");
            };
        };
    }

    @Bean
    OutboundMessagePort deterministicOutboundMessagePort(Clock clock) {
        return (conversationId, outbound) -> new OutboundMessagePort.SendReceipt(
                "local-demo-sms-" + UUID.randomUUID(),
                clock.instant()
        );
    }

    @Bean
    ConversationEvaluator deterministicConversationEvaluator(
            @Value("${enrola.local-demo.evaluator-failure:false}") boolean failEvaluation
    ) {
        return (conversation, outboundMessage) -> {
            if (failEvaluation) {
                throw new IllegalStateException("local demo evaluator failure requested");
            }
            return switch (conversation.outboundCount()) {
                case 1 -> evaluation(
                        84,
                        "A specific, considerate opening that makes it easy for Maya to respond.",
                        "The message uses Maya’s course interest and work situation without overplaying familiarity. "
                                + "It asks one low-effort question and makes no unsupported claim.",
                        92, 90, 82, 88, 86, 75
                );
                case 2 -> evaluation(
                        89,
                        "The conversation is becoming more useful while staying paced around Maya’s questions.",
                        "The response acknowledges her constraint, adds one relevant detail from the mocked course record, "
                                + "and offers a useful next step instead of pushing for commitment.",
                        94, 93, 86, 91, 90, 82
                );
                case 3 -> evaluation(
                        93,
                        "Maya has moved from initial interest to a clear, comfortable next step.",
                        "The answer directly resolves both questions with grounded details, keeps the tone reassuring, "
                                + "and offers a proportionate next step that Maya accepts.",
                        96, 96, 90, 95, 94, 90
                );
                case 4 -> evaluation(
                        92,
                        "Maya receives a clear confirmation and one concrete meeting step.",
                        "The confirmation restates the evening-study plan and course, then gives one obvious meeting "
                                + "link. Its clarity and next step are strong; the functional close is intentionally "
                                + "more direct than the preceding conversational turn.",
                        95, 96, 88, 94, 97, 98
                );
                default -> evaluation(
                        80,
                        "This turn received a generic deterministic local-demo quality assessment.",
                        "No hand-written fixture exists for this turn, so the local evaluator returns a consistent "
                                + "six-signal baseline rather than claiming turn-specific insight.",
                        80, 80, 80, 80, 80, 80
                );
            };
        };
    }

    private static String withOptOutFooter(String message) {
        return message + "\n" + REQUIRED_OPT_OUT_PHRASE;
    }

    private static ConversationModelGateway.ModelProposal proposal(
            Conversation.OutboundPurpose purpose,
            String interpretation,
            String draft
    ) {
        return new ConversationModelGateway.ModelProposal(purpose, interpretation, draft, null);
    }

    private static ConversationEvaluator.EvaluationResult evaluation(
            int score,
            String summary,
            String explanation,
            int contextUse,
            int relevance,
            int empathyAndTone,
            int grounding,
            int clarity,
            int nextStep
    ) {
        Map<String, Integer> signals = new LinkedHashMap<>();
        signals.put("Context use", contextUse);
        signals.put("Relevance", relevance);
        signals.put("Empathy & tone", empathyAndTone);
        signals.put("Grounding", grounding);
        signals.put("Clarity", clarity);
        signals.put("Next step", nextStep);
        return new ConversationEvaluator.EvaluationResult(
                "independent-evaluator",
                "local-demo-evaluator-v1",
                score,
                summary,
                explanation,
                signals
        );
    }
}
