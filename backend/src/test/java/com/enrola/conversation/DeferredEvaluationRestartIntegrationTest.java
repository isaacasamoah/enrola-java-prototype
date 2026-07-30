package com.enrola.conversation;

import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationModelGateway;
import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.JudgeAssessment;
import org.junit.jupiter.api.Test;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class DeferredEvaluationRestartIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Test
    void sentResponseReturnsPendingAndRestartReevaluatesTheInterruptedAssessment() throws Exception {
        DeferredProbe.reset(DeferredProbe.Mode.BLOCK);
        String conversationId;

        try (ConfigurableApplicationContext first = startApplication()) {
            LeadConversationService service = first.getBean(LeadConversationService.class);
            long requestStartedAt = System.nanoTime();
            Conversation response = service.importLeadAndStart(
                    first.getBean(com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario.class)
                            .mayaImport("deferred-restart")
            );
            long responseMs = Duration.ofNanos(System.nanoTime() - requestStartedAt).toMillis();
            conversationId = response.id();

            assertThat(response.messages()).singleElement().satisfies(message ->
                    assertThat(message.deliveryStatus())
                            .isEqualTo(com.enrola.conversation.domain.Message.DeliveryStatus.SENT)
            );
            assertThat(response.qualityStatus()).isEqualTo(Conversation.QualityStatus.PENDING);
            assertThat(response.evaluations()).isEmpty();
            assertThat(responseMs).isLessThan(2_000);
            assertThat(DeferredProbe.started.await(3, TimeUnit.SECONDS)).isTrue();

            service.recordReply(conversationId, "Evenings work best.");
            Conversation secondResponse = service.processNextAction(conversationId);
            assertThat(secondResponse.qualityStatus())
                    .isEqualTo(Conversation.QualityStatus.PENDING);
            assertThat(secondResponse.messages()).hasSize(3);
            assertThat(secondResponse.evaluations()).isEmpty();
        }

        DeferredProbe.reset(DeferredProbe.Mode.COMPLETE);
        try (ConfigurableApplicationContext second = startApplication()) {
            LeadConversationService service = second.getBean(LeadConversationService.class);
            Conversation converged = awaitQuality(service, conversationId);

            assertThat(converged.qualityStatus()).isEqualTo(Conversation.QualityStatus.AVAILABLE);
            assertThat(converged.evaluations()).hasSize(2);
            assertThat(converged.evaluations())
                    .allSatisfy(snapshot ->
                            assertThat(snapshot.judge().orElseThrow().score()).isEqualTo(88));
            assertThat(converged.evaluations().get(1).outboundMessageId())
                    .isEqualTo(converged.latestOutbound().orElseThrow().id());
            assertThat(converged.messages()).filteredOn(message ->
                            message.direction()
                                    == com.enrola.conversation.domain.Message.Direction.OUTBOUND)
                    .hasSize(2)
                    .allSatisfy(message -> {
                        assertThat(message.deliveryStatus())
                                .isEqualTo(
                                        com.enrola.conversation.domain.Message.DeliveryStatus.SENT
                                );
                        assertThat(message.providerReceipt()).isNotBlank();
                    });
            assertThat(converged.status())
                    .isEqualTo(Conversation.ConversationStatus.AWAITING_REPLY);
        }
    }

    @Test
    void pendingEvaluationCommitCannotConflictWithAConcurrentLeadReply() throws Exception {
        DeferredProbe.prepareConcurrentTransition();

        try (ConfigurableApplicationContext application = startApplication();
             var requests = Executors.newVirtualThreadPerTaskExecutor()) {
            LeadConversationService service = application.getBean(LeadConversationService.class);
            Conversation imported = service.importLeadAndStart(
                    application.getBean(
                                    com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario.class
                            )
                            .mayaImport("deferred-concurrency")
            );
            assertThat(DeferredProbe.started.await(3, TimeUnit.SECONDS)).isTrue();

            var reply = requests.submit(() ->
                    service.receiveReply(imported.id(), "Evenings work best."));
            assertThat(DeferredProbe.secondGenerationStarted.await(3, TimeUnit.SECONDS))
                    .isTrue();

            DeferredProbe.release.countDown();
            assertThat(DeferredProbe.evaluationCompleted.await(3, TimeUnit.SECONDS))
                    .isTrue();
            DeferredProbe.secondGenerationRelease.countDown();

            Conversation replyResponse = reply.get(3, TimeUnit.SECONDS);
            assertThat(replyResponse.messages()).hasSize(3);
            assertThat(replyResponse.messages().get(1).direction())
                    .isEqualTo(com.enrola.conversation.domain.Message.Direction.INBOUND);

            Conversation converged = awaitQuality(service, imported.id());
            assertThat(converged.qualityStatus())
                    .isEqualTo(Conversation.QualityStatus.AVAILABLE);
            assertThat(converged.evaluations()).hasSize(2);
            assertThat(converged.messages()).hasSize(3);
        }
    }

    @Test
    void nextReplyReturnsWhileThePreviousEvaluationRemainsBlocked() throws Exception {
        DeferredProbe.reset(DeferredProbe.Mode.BLOCK);

        try (ConfigurableApplicationContext application = startApplication()) {
            LeadConversationService service = application.getBean(LeadConversationService.class);
            Conversation imported = service.importLeadAndStart(
                    application.getBean(
                                    com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario.class
                            )
                            .mayaImport("deferred-rapid-reply")
            );
            assertThat(DeferredProbe.started.await(3, TimeUnit.SECONDS)).isTrue();

            long requestStartedAt = System.nanoTime();
            Conversation reply = service.receiveReply(
                    imported.id(),
                    "Evenings work best."
            );
            long responseMs = Duration.ofNanos(
                    System.nanoTime() - requestStartedAt
            ).toMillis();

            assertThat(DeferredProbe.secondGenerationStarted.await(3, TimeUnit.SECONDS))
                    .isTrue();
            assertThat(responseMs).isLessThan(2_000);
            assertThat(DeferredProbe.evaluationCompleted.getCount()).isEqualTo(1);
            assertThat(reply.qualityStatus()).isEqualTo(Conversation.QualityStatus.PENDING);
            assertThat(reply.evaluations()).isEmpty();
            assertThat(reply.messages()).hasSize(3);

            DeferredProbe.release.countDown();
            Conversation converged = awaitQuality(service, imported.id());
            assertThat(converged.qualityStatus())
                    .isEqualTo(Conversation.QualityStatus.AVAILABLE);
            assertThat(converged.evaluations()).hasSize(2);
        }
    }

    private ConfigurableApplicationContext startApplication() {
        return new SpringApplicationBuilder(
                EnrolaBackendApplication.class,
                DeferredProbe.class
        )
                .web(WebApplicationType.NONE)
                .profiles("local-demo")
                .run(
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--enrola.generation.provider=codex",
                        "--enrola.generation.codex.command=/definitely-missing-enrola-codex"
                );
    }

    private static Conversation awaitQuality(
            LeadConversationService service,
            String conversationId
    ) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(5).toNanos();
        while (System.nanoTime() < deadline) {
            Conversation conversation = service.get(conversationId);
            if (conversation.qualityStatus() != Conversation.QualityStatus.PENDING) {
                return conversation;
            }
            Thread.sleep(25);
        }
        return service.get(conversationId);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class DeferredProbe {

        enum Mode {
            BLOCK,
            COMPLETE
        }

        private static final AtomicReference<Mode> mode =
                new AtomicReference<>(Mode.COMPLETE);
        private static CountDownLatch started = new CountDownLatch(1);
        private static CountDownLatch release = new CountDownLatch(1);
        private static CountDownLatch evaluationCompleted = new CountDownLatch(1);
        private static CountDownLatch secondGenerationStarted = new CountDownLatch(1);
        private static CountDownLatch secondGenerationRelease = new CountDownLatch(0);
        private static boolean blockSecondGeneration;
        private static int generationCount;

        static void reset(Mode nextMode) {
            mode.set(nextMode);
            started = new CountDownLatch(1);
            release = new CountDownLatch(nextMode == Mode.COMPLETE ? 0 : 1);
            evaluationCompleted = new CountDownLatch(1);
            secondGenerationStarted = new CountDownLatch(1);
            secondGenerationRelease = new CountDownLatch(0);
            blockSecondGeneration = false;
            generationCount = 0;
        }

        static void prepareConcurrentTransition() {
            reset(Mode.BLOCK);
            blockSecondGeneration = true;
            secondGenerationRelease = new CountDownLatch(1);
        }

        @Bean
        @Primary
        ConversationModelGateway immediateGenerator() {
            return conversation -> {
                generationCount++;
                if (generationCount == 2) {
                    secondGenerationStarted.countDown();
                }
                if (blockSecondGeneration && generationCount == 2) {
                    try {
                        secondGenerationRelease.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                        throw new IllegalStateException("generation interrupted", interrupted);
                    }
                }
                return new ConversationModelGateway.ModelProposal(
                        Conversation.OutboundPurpose.CONTINUE_CONVERSATION,
                        "lead imported",
                        "Hi Maya. What would make evening study work for you? "
                                + REQUIRED_OPT_OUT_PHRASE,
                        "test-design-v1"
                );
            };
        }

        @Bean
        @Primary
        ConversationEvaluator controlledEvaluator() {
            return (conversation, sent) -> {
                started.countDown();
                if (mode.get() == Mode.BLOCK) {
                    try {
                        release.await();
                    } catch (InterruptedException interrupted) {
                        Thread.currentThread().interrupt();
                    }
                }
                evaluationCompleted.countDown();
                LinkedHashMap<String, Integer> signals = new LinkedHashMap<>();
                JudgeAssessment.SIGNAL_NAMES.forEach(name -> signals.put(name, 88));
                return new ConversationEvaluator.EvaluationResult(
                        "codex-app-server-task-independent-judge",
                        "test-evaluator-v1",
                        List.of(new GuardrailCheckResult(
                                "CHANNEL_SHAPE",
                                GuardrailCheckResult.Status.PASS,
                                "The sent message has a supported SMS shape."
                        )),
                        Optional.of(new JudgeAssessment(
                                88,
                                "A grounded opening.",
                                "The sent message is concise and asks one relevant question.",
                                signals
                        ))
                );
            };
        }
    }
}
