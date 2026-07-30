package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationModelGateway;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.time.Duration;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Configuration
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "codex"
)
public class CodexAppServerConfiguration {

    @Bean
    CodexAppServerSettings codexAppServerSettings(
            ConversationDesign conversationDesign,
            @Value("${enrola.generation.codex.command:codex}") String command,
            @Value("${enrola.generation.codex.working-directory:}") String workingDirectory,
            @Value("${enrola.generation.codex.home:}") String home,
            @Value("${enrola.generation.codex.model:}") String model,
            @Value("${enrola.generation.codex.effort:}") String effort,
            @Value("${enrola.generation.codex.request-timeout:10s}") Duration requestTimeout,
            @Value("${enrola.generation.codex.turn-timeout:90s}") Duration turnTimeout
    ) {
        Path cwd = workingDirectory.isBlank()
                ? Path.of(System.getProperty("user.dir"))
                : Path.of(workingDirectory);
        Path codexHome = home.isBlank() ? null : Path.of(home);
        return new CodexAppServerSettings(
                conversationDesign,
                command,
                cwd,
                codexHome,
                model,
                effort,
                requestTimeout,
                turnTimeout
        );
    }

    @Bean(name = "generationCodexAppServerClient", destroyMethod = "close")
    CodexAppServerClient generationCodexAppServerClient(
            ObjectMapper json,
            CodexAppServerSettings settings
    ) {
        return settings.newClient(json);
    }

    @Bean(name = "evaluationCodexAppServerClient", destroyMethod = "close")
    CodexAppServerClient evaluationCodexAppServerClient(
            ObjectMapper json,
            CodexAppServerSettings settings
    ) {
        return settings.newClient(json);
    }

    @Bean
    ConversationDesign conversationDesign(
            @Value("${enrola.generation.codex.conversation-design:}") String configuredPath
    ) {
        return ConversationDesign.load(configuredPath);
    }

    @Bean
    ConversationModelGateway codexConversationModelGateway(
            ObjectMapper json,
            @Qualifier("generationCodexAppServerClient") CodexMessageGenerator generator
    ) {
        return new CodexAppServerConversationModelGateway(json, generator);
    }

    @Bean
    ConversationEvaluator codexConversationEvaluator(
            ObjectMapper json,
            @Qualifier("evaluationCodexAppServerClient") CodexAppServerClient client,
            ConversationDesign conversationDesign,
            @Value("${enrola.evaluation.codex.turn-timeout:20s}") Duration turnTimeout
    ) {
        return new CodexConversationEvaluator(
                json,
                DeterministicGuardrails.standard(),
                client,
                conversationDesign,
                turnTimeout
        );
    }

    @Bean
    CodexAppServerPrewarmer codexAppServerPrewarmer(
            @Qualifier("generationCodexAppServerClient") CodexAppServerClient client
    ) {
        return new CodexAppServerPrewarmer(client);
    }

    @Bean(name = "postSendEvaluationExecutor", destroyMethod = "shutdownNow")
    ExecutorService postSendEvaluationExecutor() {
        return Executors.newSingleThreadExecutor(
                Thread.ofPlatform()
                        .name("enrola-post-send-evaluation-", 0)
                        .factory()
        );
    }

    record CodexAppServerSettings(
            ConversationDesign conversationDesign,
            String command,
            Path workingDirectory,
            Path codexHome,
            String model,
            String effort,
            Duration requestTimeout,
            Duration turnTimeout
    ) {
        CodexAppServerClient newClient(ObjectMapper json) {
            return new CodexAppServerClient(
                    json,
                    command,
                    workingDirectory,
                    codexHome,
                    CodexAppServerClient.SUPPORTED_VERSION,
                    model,
                    effort,
                    conversationDesign,
                    requestTimeout,
                    turnTimeout
            );
        }
    }
}
