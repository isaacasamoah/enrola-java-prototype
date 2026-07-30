package com.enrola.conversation.adapter.out.localdemo;

import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.JudgeAssessment;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class DeterministicJourneyContractTest {

    private static final Instant NOW = Instant.parse("2026-07-30T08:00:00Z");

    @Test
    void fixtureJourneyRemainsByteIdenticalToTheOriginMainContract() {
        LocalDemoScenario scenario = new LocalDemoScenario();
        LeadConversationService.LeadImportCommand command =
                scenario.mayaImport("byte-contract");
        Conversation conversation = Conversation.imported(
                "deterministic-byte-contract",
                new Lead(
                        "deterministic-byte-contract-lead",
                        command.externalLeadId(),
                        command.name(),
                        command.course(),
                        command.situation(),
                        command.studyPreference()
                ),
                NOW
        );
        ConversationModelGateway gateway =
                new LocalDemoConfiguration().deterministicConversationModelGateway();
        FixtureConversationEvaluator evaluator = new FixtureConversationEvaluator(false);
        StringBuilder transcript = new StringBuilder();

        while (conversation.status() != Conversation.ConversationStatus.BOOKING_COMPLETE) {
            ConversationModelGateway.ModelProposal proposal =
                    gateway.proposeNextTurn(conversation);
            assertThat(proposal.designVersion()).isNull();
            Instant sentAt = NOW.plusSeconds(conversation.messages().size() + 1L);
            Conversation.PreparedOutbound prepared = (Conversation.PreparedOutbound)
                    conversation.prepareAutomaticOutbound(
                            proposal.suggestedPurpose(),
                            proposal.draft(),
                            proposal.designVersion(),
                            sentAt
                    );
            Message sent = conversation.recordAutomaticSend(
                    prepared,
                    "deterministic-byte-contract-receipt-" + (conversation.outboundCount() + 1),
                    sentAt
            );
            JudgeAssessment judge = evaluator.evaluate(conversation, sent)
                    .judge()
                    .orElseThrow();
            transcript.append("ENROLA [")
                    .append(sent.outboundPurpose())
                    .append("]\n")
                    .append(sent.body())
                    .append("\nSCORE ")
                    .append(judge.score())
                    .append('\n');
            if (conversation.status() == Conversation.ConversationStatus.BOOKING_COMPLETE) {
                break;
            }
            String reply = scenario.nextReply(conversation);
            transcript.append("MAYA\n").append(reply).append('\n');
            conversation.receiveReply(
                    reply,
                    NOW.plusSeconds(conversation.messages().size() + 1L)
            );
        }

        assertThat(transcript.toString()).isEqualTo("""
                ENROLA [CONTINUE_CONVERSATION]
                Hi Maya — I saw you’re exploring Enrola’s Diploma of Community Services. You mentioned wanting a career change without stepping away from work. Would evening study be the easiest place to start?
                Reply STOP to opt out.
                SCORE 84
                MAYA
                Yes, evenings would be ideal. I’m working full time at the moment.
                ENROLA [CONTINUE_CONVERSATION]
                That makes sense. The evening option is designed for people balancing work, with classes two nights a week. Would it help if I shared what a typical week looks like?
                Reply STOP to opt out.
                SCORE 89
                MAYA
                That would help. I’m also wondering how long the course takes.
                ENROLA [OFFER_BOOKING]
                Absolutely. The standard pathway is 18 months part time. A typical week has two evening classes plus flexible self-paced work. If that feels manageable, I can help you book a short course chat to talk through the timetable.
                Reply STOP to opt out.
                SCORE 93
                MAYA
                That sounds manageable. A short chat would be great.
                ENROLA [COMPLETE_BOOKING]
                Great, Maya — your short course chat about evening study in the Diploma of Community Services is confirmed. Join your course chat here: https://meet.example.invalid/diploma-community-services-chat
                Reply STOP to opt out.
                SCORE 92
                """);
    }
}
