package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.adapter.out.evaluation.DeterministicGuardrails;
import com.enrola.conversation.application.ConversationEvaluator;
import com.enrola.conversation.application.ConversationModelGateway;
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

    @Bean(destroyMethod = "close")
    CodexAppServerClient codexAppServerClient(
            ObjectMapper json,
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
        return new CodexAppServerClient(
                json,
                command,
                cwd,
                codexHome,
                CodexAppServerClient.SUPPORTED_VERSION,
                model,
                effort,
                conversationDesign,
                requestTimeout,
                turnTimeout
        );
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
            CodexMessageGenerator generator
    ) {
        return new CodexAppServerConversationModelGateway(json, generator);
    }

    @Bean
    ConversationEvaluator codexConversationEvaluator(
            ObjectMapper json,
            CodexAppServerClient client,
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
    CodexAppServerPrewarmer codexAppServerPrewarmer(CodexAppServerClient client) {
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
}
