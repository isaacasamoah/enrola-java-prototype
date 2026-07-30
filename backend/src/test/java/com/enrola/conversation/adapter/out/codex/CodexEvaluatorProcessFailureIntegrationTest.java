package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationRepository;
import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.application.OutboundMessagePort;
import com.enrola.conversation.application.PostSendEvaluationEngine;
import com.enrola.conversation.application.SynchronousPostSendEvaluationDispatcher;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;

class CodexEvaluatorProcessFailureIntegrationTest {

    private static final Instant NOW = Instant.parse("2026-07-30T04:30:00Z");

    @TempDir
    Path temporaryDirectory;

    @Test
    void appServerExitDuringJudgeLeavesTheSendAuthoritativeAndPersistsPartialGuardrails()
            throws Exception {
        Path fakeCodex = fakeCodexThatExitsDuringJudge();
        ObjectMapper json = new ObjectMapper();
        ConversationDesign design = ConversationDesign.load("");
        try (CodexAppServerClient client = new CodexAppServerClient(
                json,
                fakeCodex.toString(),
                temporaryDirectory,
                null,
                CodexAppServerClient.SUPPORTED_VERSION,
                "test-model",
                "low",
                design,
                Duration.ofSeconds(2),
                Duration.ofSeconds(2)
        )) {
            ConversationEvaluator evaluator = new CodexConversationEvaluator(
                    json,
                    DeterministicGuardrails.standard(),
                    client,
                    design,
                    Duration.ofSeconds(2)
            );
            AtomicReference<Conversation> stored = new AtomicReference<>();
            ConversationRepository repository = new ConversationRepository() {
                @Override
                public Conversation save(Conversation conversation) {
                    stored.set(conversation);
                    return conversation;
                }

                @Override
                public Optional<Conversation> findById(String conversationId) {
                    return Optional.ofNullable(stored.get());
                }

                @Override
                public Optional<Conversation> findByIdForUpdate(String conversationId) {
                    return findById(conversationId);
                }

                @Override
                public List<PendingEvaluation> findPendingEvaluations() {
                    return List.of();
                }
            };
            AtomicInteger identifiers = new AtomicInteger();
            com.enrola.conversation.application.IdentifierSource identifierSource =
                    kind -> kind + "-" + identifiers.incrementAndGet();
            Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
            PostSendEvaluationEngine evaluation = new PostSendEvaluationEngine(
                    evaluator,
                    identifierSource,
                    clock
            );
            LeadConversationService service = new LeadConversationService(
                    repository,
                    conversation -> new com.enrola.conversation.application.ConversationModelGateway.ModelProposal(
                            Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                            "lead imported",
                            "Hi Maya. Would evening study help? " + REQUIRED_OPT_OUT_PHRASE,
                            "nepq-starter-v1"
                    ),
                    (conversationId, outbound) ->
                            new OutboundMessagePort.SendReceipt("receipt-1", NOW),
                    new SynchronousPostSendEvaluationDispatcher(repository, evaluation),
                    evaluation,
                    identifierSource,
                    clock
            );

            Conversation conversation = service.importLeadAndStart(
                    new LeadConversationService.LeadImportCommand(
                            "crm-1",
                            "Maya Chen",
                            new CourseRecord("Diploma of Community Services", List.of()),
                            "Career changer working full time",
                            "Prefers evenings"
                    )
            );

            assertThat(conversation.messages()).singleElement().satisfies(message -> {
                assertThat(message.deliveryStatus())
                        .isEqualTo(com.enrola.conversation.domain.Message.DeliveryStatus.SENT);
                assertThat(message.providerReceipt()).isEqualTo("receipt-1");
            });
            assertThat(conversation.status())
                    .isEqualTo(Conversation.ConversationStatus.AWAITING_REPLY);
            assertThat(conversation.qualityStatus()).isEqualTo(Conversation.QualityStatus.PARTIAL);
            assertThat(conversation.evaluations()).singleElement().satisfies(snapshot -> {
                assertThat(snapshot.source())
                        .isEqualTo(CodexConversationEvaluator.SOURCE);
                assertThat(snapshot.guardrails()).hasSize(5);
                assertThat(snapshot.judge()).isEmpty();
            });
        }
    }

    @Test
    void judgeDeadlineIncludesAccountAndQuotaPreflight() throws Exception {
        Path fakeCodex = fakeCodexThatStallsOnAccountRead();
        ObjectMapper json = new ObjectMapper();
        ConversationDesign design = ConversationDesign.load("");
        try (CodexAppServerClient client = new CodexAppServerClient(
                json,
                fakeCodex.toString(),
                temporaryDirectory,
                null,
                CodexAppServerClient.SUPPORTED_VERSION,
                "test-model",
                "low",
                design,
                Duration.ofSeconds(3),
                Duration.ofSeconds(3)
        )) {
            ConversationEvaluator evaluator = new CodexConversationEvaluator(
                    json,
                    DeterministicGuardrails.standard(),
                    client,
                    design,
                    Duration.ofMillis(250)
            );
            Message sent = sentMessage();
            Conversation conversation = conversationWith(sent);

            long startedAt = System.nanoTime();
            ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation, sent);
            Duration elapsed = Duration.ofNanos(System.nanoTime() - startedAt);

            assertThat(result.guardrails()).hasSize(5);
            assertThat(result.judge()).isEmpty();
            assertThat(elapsed).isLessThan(Duration.ofSeconds(2));
        }
    }

    private Path fakeCodexThatExitsDuringJudge() throws Exception {
        Path executable = temporaryDirectory.resolve("fake-codex");
        Files.writeString(executable, """
                #!/bin/sh
                if [ "$1" = "--version" ]; then
                  printf 'codex-cli 0.145.0\\n'
                  exit 0
                fi
                if [ "$1" != "app-server" ]; then
                  exit 64
                fi
                while IFS= read -r line; do
                  case "$line" in
                    *'"method":"initialize"'*)
                      printf '{"id":1,"result":{}}\\n'
                      ;;
                    *'"method":"model/list"'*)
                      printf '{"id":2,"result":{"data":[{"model":"test-model","isDefault":true,"supportedReasoningEfforts":[{"reasoningEffort":"low"}],"defaultReasoningEffort":"low"}]}}\\n'
                      ;;
                    *'"method":"account/read"'*)
                      printf '{"id":3,"result":{"account":{"type":"chatgpt","planType":"managed"},"requiresOpenaiAuth":true}}\\n'
                      ;;
                    *'"method":"account/rateLimits/read"'*)
                      printf '{"id":4,"result":{"rateLimits":{"rateLimitReachedType":null}}}\\n'
                      ;;
                    *'"method":"thread/start"'*)
                      printf '{"id":5,"result":{"thread":{"id":"judge-thread"}}}\\n'
                      ;;
                    *'"method":"turn/start"'*)
                      printf '{"id":6,"result":{"turn":{"id":"judge-turn"}}}\\n'
                      exit 23
                      ;;
                  esac
                done
                """);
        Files.setPosixFilePermissions(executable, EnumSet.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE,
                PosixFilePermission.OWNER_EXECUTE
        ));
        return executable;
    }

    private Path fakeCodexThatStallsOnAccountRead() throws Exception {
        Path executable = temporaryDirectory.resolve("fake-codex-stalled-account");
        Files.writeString(executable, """
                #!/bin/sh
                if [ "$1" = "--version" ]; then
                  printf 'codex-cli 0.145.0\\n'
                  exit 0
                fi
                if [ "$1" != "app-server" ]; then
                  exit 64
                fi
                while IFS= read -r line; do
                  case "$line" in
                    *'"method":"initialize"'*)
                      printf '{"id":1,"result":{}}\\n'
                      ;;
                    *'"method":"model/list"'*)
                      printf '{"id":2,"result":{"data":[{"model":"test-model","isDefault":true,"supportedReasoningEfforts":[{"reasoningEffort":"low"}],"defaultReasoningEffort":"low"}]}}\\n'
                      ;;
                    *'"method":"account/read"'*)
                      ;;
                  esac
                done
                """);
        Files.setPosixFilePermissions(executable, EnumSet.of(
                PosixFilePermission.OWNER_READ,
                PosixFilePermission.OWNER_WRITE,
                PosixFilePermission.OWNER_EXECUTE
        ));
        return executable;
    }

    private static Conversation conversationWith(Message sent) {
        return Conversation.restore(
                "conversation-1",
                new Lead(
                        "lead-1",
                        "crm-1",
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

    private static Message sentMessage() {
        return new Message(
                "message-1",
                Message.Direction.OUTBOUND,
                "Hi Maya. Would evening study help? " + REQUIRED_OPT_OUT_PHRASE,
                Message.DeliveryStatus.SENT,
                Message.SendMode.AUTOMATIC,
                "receipt-1",
                Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                "nepq-starter-v1",
                List.of(),
                NOW
        );
    }
}
