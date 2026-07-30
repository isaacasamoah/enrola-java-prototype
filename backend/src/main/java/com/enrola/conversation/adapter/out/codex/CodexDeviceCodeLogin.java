package com.enrola.conversation.adapter.out.codex;

import tools.jackson.databind.ObjectMapper;

import java.nio.file.Path;
import java.time.Duration;

public final class CodexDeviceCodeLogin {

    private CodexDeviceCodeLogin() {
    }

    public static void main(String[] args) {
        String command = environment("ENROLA_CODEX_COMMAND", "codex");
        String home = environment("ENROLA_CODEX_HOME", "");
        String expectedVersion = environment("ENROLA_CODEX_EXPECTED_VERSION", "0.145.0");
        Path codexHome = home.isBlank() ? null : Path.of(home);

        try (CodexAppServerClient client = new CodexAppServerClient(
                new ObjectMapper(),
                command,
                Path.of(System.getProperty("user.dir")),
                codexHome,
                expectedVersion,
                "",
                "",
                Duration.ofSeconds(10),
                Duration.ofSeconds(90)
        )) {
            if (args.length == 1 && "--logout".equals(args[0])) {
                client.logout();
                System.out.println("Managed ChatGPT sign-out completed.");
                return;
            }
            CodexAppServerClient.DeviceCodeLogin login = client.startDeviceCodeLogin();
            System.out.println("Open: " + login.verificationUrl());
            System.out.println("Code: " + login.userCode());
            System.out.println("Waiting for ChatGPT approval. No credential is visible to Enrola.");
            client.awaitDeviceCodeLogin(login.loginId(), Duration.ofMinutes(10));
            System.out.println("Managed ChatGPT sign-in completed.");
        }
    }

    private static String environment(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null ? defaultValue : value;
    }
}
