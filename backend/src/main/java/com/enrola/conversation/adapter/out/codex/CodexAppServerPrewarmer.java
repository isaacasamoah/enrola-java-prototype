package com.enrola.conversation.adapter.out.codex;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;

final class CodexAppServerPrewarmer implements ApplicationRunner {

    private static final Logger LOG = LoggerFactory.getLogger(CodexAppServerPrewarmer.class);

    private final CodexAppServerClient client;

    CodexAppServerPrewarmer(CodexAppServerClient client) {
        this.client = client;
    }

    @Override
    public void run(ApplicationArguments args) {
        long startedAt = System.nanoTime();
        try {
            client.prewarm();
            LOG.info(
                    "Codex App Server prewarm completed durationMs={}",
                    elapsedMillis(startedAt)
            );
        } catch (RuntimeException unavailable) {
            LOG.warn(
                    "Codex App Server prewarm unavailable durationMs={}; "
                            + "backend remains ready and requests will expose the bounded unavailable state",
                    elapsedMillis(startedAt)
            );
        }
    }

    private static long elapsedMillis(long startedAt) {
        return java.util.concurrent.TimeUnit.NANOSECONDS.toMillis(
                System.nanoTime() - startedAt
        );
    }
}
