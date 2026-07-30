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
    @ConditionalOnProperty(
            prefix = "enrola.generation",
            name = "provider",
            havingValue = "local",
            matchIfMissing = true
    )
    ConversationEvaluator fixtureConversationEvaluator(
            @Value("${enrola.local-demo.evaluator-failure:false}") boolean failEvaluation
    ) {
        return new FixtureConversationEvaluator(failEvaluation);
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

}
