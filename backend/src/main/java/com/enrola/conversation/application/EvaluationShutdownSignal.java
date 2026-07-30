package com.enrola.conversation.application;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "codex"
)
public final class EvaluationShutdownSignal
        implements ApplicationListener<ContextClosedEvent> {

    private boolean stopping;

    @Override
    public synchronized void onApplicationEvent(ContextClosedEvent event) {
        stopping = true;
    }

    public synchronized boolean isStopping() {
        return stopping;
    }

    public synchronized boolean persistUnlessStopping(Runnable persistence) {
        if (stopping) {
            return false;
        }
        persistence.run();
        return true;
    }
}
