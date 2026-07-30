package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.application.ConversationModelGateway;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.time.Duration;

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
            @Value("${enrola.generation.codex.command:codex}") String command,
            @Value("${enrola.generation.codex.working-directory:}") String workingDirectory,
            @Value("${enrola.generation.codex.home:}") String home,
            @Value("${enrola.generation.codex.expected-version:0.145.0}") String expectedVersion,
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
                expectedVersion,
                model,
                effort,
                requestTimeout,
                turnTimeout
        );
    }

    @Bean
    ConversationModelGateway codexConversationModelGateway(
            ObjectMapper json,
            CodexAppServerClient client
    ) {
        return new CodexAppServerConversationModelGateway(json, client);
    }
}
