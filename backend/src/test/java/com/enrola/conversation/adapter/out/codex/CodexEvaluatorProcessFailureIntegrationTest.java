package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationRepository;
import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.application.OutboundMessagePort;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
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
            };
            AtomicInteger identifiers = new AtomicInteger();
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
                    evaluator,
                    kind -> kind + "-" + identifiers.incrementAndGet(),
                    Clock.fixed(NOW, ZoneOffset.UTC)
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
}
