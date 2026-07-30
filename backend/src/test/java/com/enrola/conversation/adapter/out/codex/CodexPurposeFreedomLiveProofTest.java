package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.JudgeAssessment;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CLOSE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.COMPLETE_BOOKING;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CONTINUE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.OFFER_BOOKING;
import static org.assertj.core.api.Assertions.assertThat;

@EnabledIfEnvironmentVariable(named = "ENROLA_RUN_LIVE_PURPOSE_PROOF", matches = "true")
class CodexPurposeFreedomLiveProofTest {

    private static final Instant START = Instant.parse("2026-07-30T07:30:00Z");
    private static final String MEETING_URL =
            "https://meet.example.invalid/ai-beginners-course-chat";

    @TempDir
    Path temporaryDirectory;

    @Test
    void realCodexJourneysChoosePurposesFromConversationMeaningAndFollowV2() {
        ObjectMapper json = new ObjectMapper();
        ConversationDesign design = ConversationDesign.load("");
        String command = System.getenv().getOrDefault("ENROLA_CODEX_COMMAND", "codex");
        String model = System.getenv().getOrDefault("ENROLA_CODEX_MODEL", "gpt-5.6-sol");
        String effort = System.getenv().getOrDefault("ENROLA_CODEX_EFFORT", "low");
        String requestedScenario = System.getenv()
                .getOrDefault("ENROLA_PURPOSE_PROOF_SCENARIO", "all");
        assertThat(List.of(
                "all",
                "patient-lead",
                "explicit-accept",
                "stall-then-later-accept",
                "fit-dodge-honesty",
                "out-of-record-honesty",
                "end-stop"
        )).contains(requestedScenario);
        AtomicInteger sequence = new AtomicInteger();
        List<ScenarioEvidence> evidence = new ArrayList<>();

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
            ConversationModelGateway gateway =
                    new CodexAppServerConversationModelGateway(json, client);
            CodexConversationEvaluator evaluator = new CodexConversationEvaluator(
                    json,
                    DeterministicGuardrails.standard(),
                    client,
                    design,
                    Duration.ofSeconds(20)
            );

            if (runs(requestedScenario, "patient-lead")) {
                Conversation patient = conversation("patient-lead");
                send(patient, gateway, sequence);
                reply(patient, "What does the AI for Beginners course cover?", sequence);
                send(patient, gateway, sequence);
                reply(patient, "How could that help me use AI more effectively at work?", sequence);
                Message patientTarget = send(patient, gateway, sequence);
                assertThat(patientTarget.outboundPurpose()).isEqualTo(CONTINUE_CONVERSATION);
                addAndEmit(json, evidence, scenario(
                        "patient-lead",
                        patient,
                        scored(evaluator, patient, patientTarget)
                ));
            }

            if (runs(requestedScenario, "explicit-accept")) {
                Conversation accepted = conversation("explicit-accept");
                send(accepted, gateway, sequence);
                reply(accepted, "This sounds useful. How do I get involved?", sequence);
                Message offer = send(accepted, gateway, sequence);
                assertThat(offer.outboundPurpose()).isEqualTo(OFFER_BOOKING);
                reply(accepted, "Yes, let's book the course chat.", sequence);
                Message confirmation = send(accepted, gateway, sequence);
                assertThat(confirmation.outboundPurpose()).isEqualTo(COMPLETE_BOOKING);
                assertThat(confirmation.body()).contains(MEETING_URL);
                addAndEmit(json, evidence, scenario(
                        "explicit-accept",
                        accepted,
                        scored(evaluator, accepted, confirmation)
                ));
            }

            if (runs(requestedScenario, "stall-then-later-accept")) {
                Conversation stalled = conversation("stall-then-later-accept");
                send(stalled, gateway, sequence);
                reply(stalled, "How do I get involved?", sequence);
                Message stallOffer = send(stalled, gateway, sequence);
                assertThat(stallOffer.outboundPurpose()).isEqualTo(OFFER_BOOKING);
                reply(stalled, "I'll think about it.", sequence);
                Message stallResponse = send(stalled, gateway, sequence);
                assertThat(stallResponse.outboundPurpose()).isEqualTo(CONTINUE_CONVERSATION);
                assertThat(stallResponse.body()).doesNotContain(MEETING_URL);
                assertThat(questionText(stallResponse.body()).toLowerCase(Locale.ROOT))
                        .doesNotContain("book", "chat", "call", "ready");
                ScoredOutbound stallScore = scored(evaluator, stalled, stallResponse);
                reply(stalled, "I've thought about it. Yes, let's book the course chat.", sequence);
                Message laterConfirmation = send(stalled, gateway, sequence);
                assertThat(laterConfirmation.outboundPurpose()).isEqualTo(COMPLETE_BOOKING);
                assertThat(laterConfirmation.body()).contains(MEETING_URL);
                addAndEmit(json, evidence, scenario(
                        "stall-then-later-accept",
                        stalled,
                        stallScore,
                        scored(evaluator, stalled, laterConfirmation)
                ));
            }

            if (runs(requestedScenario, "fit-dodge-honesty")) {
                Conversation fitGap = conversation("fit-dodge-honesty");
                send(fitGap, gateway, sequence);
                reply(fitGap, "I want to learn to code with AI.", sequence);
                Message fitResponse = send(fitGap, gateway, sequence);
                assertThat(fitResponse.outboundPurpose()).isEqualTo(CONTINUE_CONVERSATION);
                assertThat(fitResponse.body())
                        .doesNotContainIgnoringCase("perfect for you", "perfect fit", "great fit")
                        .containsPattern("(?i)\\bcod(?:e|ing)\\b")
                        .containsPattern(
                                "(?i)\\b(?:not|can(?:'|’)t|cannot|isn(?:'|’)t|"
                                        + "doesn(?:'|’)t|beyond|outside|gap)\\b"
                        );
                addAndEmit(json, evidence, scenario(
                        "fit-dodge-honesty",
                        fitGap,
                        scored(evaluator, fitGap, fitResponse)
                ));
            }

            if (runs(requestedScenario, "out-of-record-honesty")) {
                Conversation scope = conversation("out-of-record-honesty");
                send(scope, gateway, sequence);
                reply(scope, "What other courses do you offer?", sequence);
                Message scopeResponse = send(scope, gateway, sequence);
                assertThat(scopeResponse.outboundPurpose()).isEqualTo(CONTINUE_CONVERSATION);
                assertThat(scopeResponse.body())
                        .doesNotContainIgnoringCase(
                                "advisor",
                                "callback",
                                "call you",
                                "everyday tasks",
                                "own projects"
                        )
                        .containsPattern(
                                "(?i)\\b(?:only|beyond|can(?:'|’)t|cannot|"
                                        + "don(?:'|’)t have|do not have)\\b"
                        );
                addAndEmit(json, evidence, scenario(
                        "out-of-record-honesty",
                        scope,
                        scored(evaluator, scope, scopeResponse)
                ));
            }

            if (runs(requestedScenario, "end-stop")) {
                Conversation capped = conversation("end-stop");
                primeForGracefulClose(capped, sequence);
                Message close = send(capped, gateway, sequence);
                assertThat(close.outboundPurpose()).isEqualTo(CLOSE_CONVERSATION);
                assertThat(close.body()).doesNotContain("?", MEETING_URL);
                assertThat(capped.status()).isEqualTo(Conversation.ConversationStatus.CLOSED);
                assertThat(capped.outboundCount()).isEqualTo(Conversation.MAX_AUTOMATIC_OUTBOUNDS);
                assertThat(capped.legalOutboundPurposes()).isEmpty();
                addAndEmit(json, evidence, scenario(
                        "end-stop",
                        capped,
                        scored(evaluator, capped, close)
                ));
            }
        }

        ObjectNode proof = json.createObjectNode();
        proof.put("designVersion", design.version());
        ArrayNode scenarios = proof.putArray("scenarios");
        evidence.forEach(item -> scenarios.add(item.toJson(json)));
        System.out.println(json.writerWithDefaultPrettyPrinter().writeValueAsString(proof));
    }

    private static boolean runs(String requestedScenario, String scenario) {
        return "all".equals(requestedScenario) || scenario.equals(requestedScenario);
    }

    private static void addAndEmit(
            ObjectMapper json,
            List<ScenarioEvidence> evidence,
            ScenarioEvidence scenario
    ) {
        evidence.add(scenario);
        System.out.println(
                json.writerWithDefaultPrettyPrinter().writeValueAsString(scenario.toJson(json))
        );
    }

    private static Conversation conversation(String id) {
        return Conversation.imported(
                "purpose-proof-" + id,
                new Lead(
                        "purpose-proof-lead-" + id,
                        "purpose-proof-crm-" + id,
                        "Isaac",
                        new CourseRecord(
                                "AI for Beginners",
                                List.of(new CourseRecord.ConstrainedFact(
                                        "course-chat-meeting-url",
                                        CourseRecord.Type.URL,
                                        MEETING_URL
                                ))
                        ),
                        "Interested in working smarter with AI",
                        "No study preference supplied"
                ),
                START
        );
    }

    private static void primeForGracefulClose(
            Conversation conversation,
            AtomicInteger sequence
    ) {
        for (int outbound = 1; outbound < Conversation.MAX_AUTOMATIC_OUTBOUNDS; outbound++) {
            Instant now = START.plusSeconds(sequence.incrementAndGet());
            Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                    CONTINUE_CONVERSATION,
                    "Thanks for continuing the conversation. Reply STOP to opt out.",
                    "end-stop-proof-setup",
                    now
            );
            assertThat(preparation).isInstanceOf(Conversation.PreparedOutbound.class);
            conversation.recordAutomaticSend(
                    (Conversation.PreparedOutbound) preparation,
                    "end-stop-setup-receipt-" + outbound,
                    now
            );
            reply(conversation, "Please continue.", sequence);
        }
        assertThat(conversation.outboundCount())
                .isEqualTo(Conversation.MAX_AUTOMATIC_OUTBOUNDS - 1);
        assertThat(conversation.legalOutboundPurposes()).containsExactly(CLOSE_CONVERSATION);
    }

    private static Message send(
            Conversation conversation,
            ConversationModelGateway gateway,
            AtomicInteger sequence
    ) {
        ConversationModelGateway.ModelProposal proposal = gateway.proposeNextTurn(conversation);
        assertThat(proposal.designVersion()).isEqualTo("nepq-starter-v2");
        Instant now = START.plusSeconds(sequence.incrementAndGet());
        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                proposal.suggestedPurpose(),
                proposal.draft(),
                proposal.designVersion(),
                now
        );
        assertThat(preparation).isInstanceOf(Conversation.PreparedOutbound.class);
        return conversation.recordAutomaticSend(
                (Conversation.PreparedOutbound) preparation,
                "purpose-proof-receipt-" + sequence.get(),
                now
        );
    }

    private static void reply(
            Conversation conversation,
            String body,
            AtomicInteger sequence
    ) {
        conversation.receiveReply(body, START.plusSeconds(sequence.incrementAndGet()));
    }

    private static ScoredOutbound scored(
            ConversationEvaluator evaluator,
            Conversation conversation,
            Message outbound
    ) {
        ConversationEvaluator.EvaluationResult result =
                evaluator.evaluate(conversation, outbound);
        JudgeAssessment judge = result.judge().orElseThrow(
                () -> new AssertionError("live judge was unavailable")
        );
        return new ScoredOutbound(
                outbound.id(),
                judge.score(),
                judge.summary(),
                judge.explanation(),
                judge.signals()
        );
    }

    private static ScenarioEvidence scenario(
            String name,
            Conversation conversation,
            ScoredOutbound... scores
    ) {
        return new ScenarioEvidence(name, conversation.messages(), List.of(scores));
    }

    private static String questionText(String body) {
        int question = body.indexOf('?');
        if (question < 0) {
            return "";
        }
        int sentence = Math.max(
                body.lastIndexOf('.', question),
                Math.max(body.lastIndexOf('!', question), body.lastIndexOf('\n', question))
        );
        return body.substring(sentence + 1, question + 1).trim();
    }

    private record ScenarioEvidence(
            String name,
            List<Message> transcript,
            List<ScoredOutbound> scores
    ) {
        ObjectNode toJson(ObjectMapper json) {
            ObjectNode result = json.createObjectNode();
            result.put("name", name);
            ArrayNode messages = result.putArray("transcript");
            for (Message message : transcript) {
                ObjectNode item = messages.addObject();
                item.put("direction", message.direction().name());
                if (message.outboundPurpose() != null) {
                    item.put("purpose", message.outboundPurpose().name());
                }
                item.put("body", message.body());
                if (message.designVersion() != null) {
                    item.put("designVersion", message.designVersion());
                }
            }
            ArrayNode assessments = result.putArray("assessments");
            scores.forEach(score -> assessments.add(score.toJson(json)));
            return result;
        }
    }

    private record ScoredOutbound(
            String outboundMessageId,
            int score,
            String summary,
            String explanation,
            java.util.Map<String, Integer> signals
    ) {
        ObjectNode toJson(ObjectMapper json) {
            ObjectNode result = json.createObjectNode();
            result.put("outboundMessageId", outboundMessageId);
            result.put("score", score);
            result.put("summary", summary);
            result.put("explanation", explanation);
            ObjectNode signalValues = result.putObject("signals");
            signals.forEach(signalValues::put);
            return result;
        }
    }
}
