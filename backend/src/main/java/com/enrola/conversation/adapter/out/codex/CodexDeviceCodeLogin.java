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
        String workingDirectory = environment("ENROLA_CODEX_WORKING_DIRECTORY", "");
        String conversationDesign = environment("ENROLA_CONVERSATION_DESIGN", "");
        Path codexHome = home.isBlank() ? null : Path.of(home);
        Path cwd = workingDirectory.isBlank()
                ? Path.of(System.getProperty("user.dir"))
                : Path.of(workingDirectory);

        try (CodexAppServerClient client = new CodexAppServerClient(
                new ObjectMapper(),
                command,
                cwd,
                codexHome,
                CodexAppServerClient.SUPPORTED_VERSION,
                "",
                "",
                ConversationDesign.load(conversationDesign),
                Duration.ofSeconds(10),
                Duration.ofSeconds(90)
        )) {
            if (args.length == 1 && "--status".equals(args[0])) {
                CodexAppServerClient.AccountStatus status = client.accountStatus();
                System.out.println(
                        "Managed ChatGPT sign-in is "
                                + ("chatgpt".equals(status.type()) ? "available." : "not available.")
                );
                return;
            }
            if (args.length == 1 && "--logout".equals(args[0])) {
                client.logout();
                System.out.println("Managed ChatGPT sign-out completed.");
                return;
            }
            if ("chatgpt".equals(client.accountStatus().type())) {
                System.out.println("Managed ChatGPT sign-in is already available.");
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
