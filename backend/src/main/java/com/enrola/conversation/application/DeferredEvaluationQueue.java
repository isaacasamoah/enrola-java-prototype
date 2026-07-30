package com.enrola.conversation.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.concurrent.Executor;

@Component
@ConditionalOnProperty(
        prefix = "enrola.generation",
        name = "provider",
        havingValue = "codex"
)
public class DeferredEvaluationQueue {

    private static final Logger LOG = LoggerFactory.getLogger(DeferredEvaluationQueue.class);

    private final ConversationRepository repository;
    private final DeferredEvaluationWorker worker;
    private final Executor executor;
    private final EvaluationShutdownSignal shutdown;

    public DeferredEvaluationQueue(
            ConversationRepository repository,
            DeferredEvaluationWorker worker,
            @Qualifier("postSendEvaluationExecutor") Executor executor,
            EvaluationShutdownSignal shutdown
    ) {
        this.repository = repository;
        this.worker = worker;
        this.executor = executor;
        this.shutdown = shutdown;
    }

    public void enqueueAfterCommit(ConversationRepository.PendingEvaluation target) {
        Runnable enqueue = () -> {
            if (!shutdown.isStopping()) {
                executor.execute(() -> worker.evaluate(target));
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            enqueue.run();
                        }
                    }
            );
            return;
        }
        enqueue.run();
    }

    @EventListener(ApplicationReadyEvent.class)
    void recoverPendingEvaluations() {
        var pending = repository.findPendingEvaluations();
        if (!pending.isEmpty()) {
            LOG.info("Recovering {} pending post-send evaluation(s)", pending.size());
        }
        pending.forEach(this::enqueueAfterCommit);
    }
}
