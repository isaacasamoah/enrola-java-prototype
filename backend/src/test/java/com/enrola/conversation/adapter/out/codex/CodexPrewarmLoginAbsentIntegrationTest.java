package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.EnrolaBackendApplication;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.web.server.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.util.EnumSet;

import static org.assertj.core.api.Assertions.assertThat;

@Testcontainers
class CodexPrewarmLoginAbsentIntegrationTest {

    @Container
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @TempDir
    Path temporaryDirectory;

    @Test
    void absentManagedLoginDoesNotCrashPrewarmAndImportReturnsVisibleUnavailable()
            throws Exception {
        Path fakeCodex = fakeCodexWithoutLogin();
        Path workingDirectory = Files.createDirectory(temporaryDirectory.resolve("working"));

        try (ConfigurableApplicationContext application = new SpringApplicationBuilder(
                EnrolaBackendApplication.class
        )
                .web(WebApplicationType.SERVLET)
                .profiles("local-demo")
                .run(
                        "--server.port=0",
                        "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                        "--spring.datasource.username=" + POSTGRES.getUsername(),
                        "--spring.datasource.password=" + POSTGRES.getPassword(),
                        "--enrola.generation.provider=codex",
                        "--enrola.generation.codex.command=" + fakeCodex,
                        "--enrola.generation.codex.working-directory=" + workingDirectory
                )) {
            int port = ((ServletWebServerApplicationContext) application)
                    .getWebServer()
                    .getPort();
            assertThat(application.getBean(
                            "generationCodexAppServerClient",
                            CodexAppServerClient.class
                    ))
                    .isNotSameAs(application.getBean(
                            "evaluationCodexAppServerClient",
                            CodexAppServerClient.class
                    ));
            assertThat(application.getBeanFactory().getDependenciesForBean(
                    "codexConversationModelGateway"
            ))
                    .contains("generationCodexAppServerClient")
                    .doesNotContain("evaluationCodexAppServerClient");
            assertThat(application.getBeanFactory().getDependenciesForBean(
                    "codexConversationEvaluator"
            ))
                    .contains("evaluationCodexAppServerClient")
                    .doesNotContain("generationCodexAppServerClient");
            assertThat(application.getBeanFactory().getDependenciesForBean(
                    "codexAppServerPrewarmer"
            ))
                    .contains("generationCodexAppServerClient")
                    .doesNotContain("evaluationCodexAppServerClient");
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(
                            "http://127.0.0.1:" + port
                                    + "/api/v1/local-demo/scenarios/maya/import"
                    ))
                    .timeout(Duration.ofSeconds(3))
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();

            HttpResponse<String> response = HttpClient.newHttpClient().send(
                    request,
                    HttpResponse.BodyHandlers.ofString()
            );

            assertThat(response.statusCode()).isEqualTo(503);
            assertThat(response.body())
                    .contains("\"error\":\"conversation generation is unavailable\"");
        }
    }

    private Path fakeCodexWithoutLogin() throws Exception {
        Path executable = temporaryDirectory.resolve("fake-codex-no-login");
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
                  id=$(printf '%s\\n' "$line" | sed -n 's/.*"id":\\([0-9][0-9]*\\).*/\\1/p')
                  case "$line" in
                    *'"method":"initialize"'*)
                      printf '{"id":%s,"result":{}}\\n' "$id"
                      ;;
                    *'"method":"model/list"'*)
                      printf '{"id":%s,"result":{"data":[{"model":"test-model","isDefault":true,"supportedReasoningEfforts":[{"reasoningEffort":"low"}],"defaultReasoningEffort":"low"}]}}\\n' "$id"
                      ;;
                    *'"method":"account/read"'*)
                      printf '{"id":%s,"result":{"account":null,"requiresOpenaiAuth":true}}\\n' "$id"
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
