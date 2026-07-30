package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Service
public class LeadConversationService {

    private static final Logger LOG = LoggerFactory.getLogger(LeadConversationService.class);

    private final ConversationRepository repository;
    private final ConversationModelGateway modelGateway;
    private final OutboundMessagePort messagePort;
    private final PostSendEvaluationDispatcher evaluationDispatcher;
    private final PostSendEvaluationEngine evaluation;
    private final IdentifierSource identifiers;
    private final Clock clock;

    public LeadConversationService(
            ConversationRepository repository,
            ConversationModelGateway modelGateway,
            OutboundMessagePort messagePort,
            PostSendEvaluationDispatcher evaluationDispatcher,
            PostSendEvaluationEngine evaluation,
            IdentifierSource identifiers,
            Clock clock
    ) {
        this.repository = repository;
        this.modelGateway = modelGateway;
        this.messagePort = messagePort;
        this.evaluationDispatcher = evaluationDispatcher;
        this.evaluation = evaluation;
        this.identifiers = identifiers;
        this.clock = clock;
    }

    @Transactional
    public Conversation importLeadAndStart(LeadImportCommand command) {
        Instant importedAt = clock.instant();
        Lead lead = new Lead(
                identifiers.next("lead"),
                command.externalLeadId(),
                command.name(),
                command.course(),
                command.situation(),
                command.studyPreference()
        );
        Conversation conversation = Conversation.imported(
                identifiers.next("conversation"),
                lead,
                importedAt
        );
        repository.save(conversation);
        Optional<Message> sent = applyModelProposal(conversation, requireProposal(conversation));
        return persistProposal(conversation, sent);
    }

    @Transactional
    public Conversation receiveReply(String conversationId, String text) {
        Conversation conversation = getForUpdate(conversationId);
        recordReplyTransition(conversation, text);
        if (conversation.status() == Conversation.ConversationStatus.OPTED_OUT) {
            return repository.save(conversation);
        }

        Optional<Message> sent = applyModelProposal(conversation, requireProposal(conversation));
        return persistProposal(conversation, sent);
    }

    @Transactional
    public Conversation recordReply(String conversationId, String text) {
        Conversation conversation = getForUpdate(conversationId);
        recordReplyTransition(conversation, text);
        return repository.save(conversation);
    }

    @Transactional
    public Conversation processNextAction(String conversationId) {
        Conversation conversation = getForUpdate(conversationId);
        if (conversation.status() != Conversation.ConversationStatus.READY_TO_SEND) {
            throw new IllegalStateException("the conversation has no pending next action");
        }
        Optional<Message> sent = applyModelProposal(conversation, requireProposal(conversation));
        return persistProposal(conversation, sent);
    }

    @Transactional
    public Conversation reevaluateLatestOutbound(String conversationId) {
        Conversation conversation = getForUpdate(conversationId);
        Message outbound = conversation.latestOutbound()
                .orElseThrow(() -> new IllegalStateException("conversation has no sent outbound to evaluate"));
        evaluation.apply(conversation, outbound, evaluation.assess(conversation, outbound));
        return repository.save(conversation);
    }

    @Transactional(readOnly = true)
    public Conversation get(String conversationId) {
        return repository.findById(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }

    private Conversation getForUpdate(String conversationId) {
        return repository.findByIdForUpdate(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }

    private ConversationModelGateway.ModelProposal requireProposal(Conversation conversation) {
        long startedAt = System.nanoTime();
        try {
            ConversationModelGateway.ModelProposal proposal = modelGateway.proposeNextTurn(conversation);
            if (proposal == null || proposal.suggestedPurpose() == null) {
                throw new IllegalStateException("model proposal is missing a legal purpose");
            }
            logGenerationTiming(conversation.id(), startedAt, "available");
            return proposal;
        } catch (IllegalStateException error) {
            logGenerationTiming(conversation.id(), startedAt, "unavailable");
            throw error;
        } catch (RuntimeException error) {
            logGenerationTiming(conversation.id(), startedAt, "unavailable");
            throw new RequiredDependencyUnavailableException("conversation generation is unavailable", error);
        }
    }

    private Optional<Message> applyModelProposal(
            Conversation conversation,
            ConversationModelGateway.ModelProposal proposal
    ) {
        Conversation.OutboundPreparation preparation = conversation.prepareAutomaticOutbound(
                proposal.suggestedPurpose(),
                proposal.draft(),
                proposal.designVersion(),
                clock.instant()
        );
        if (preparation instanceof Conversation.RefusedOutbound) {
            return Optional.empty();
        }
        Conversation.PreparedOutbound prepared = (Conversation.PreparedOutbound) preparation;
        OutboundMessagePort.SendReceipt receipt;
        try {
            receipt = messagePort.sendAutomatically(conversation.id(), prepared);
        } catch (RuntimeException error) {
            throw new RequiredDependencyUnavailableException("automatic message delivery is unavailable", error);
        }
        Message sent = conversation.recordAutomaticSend(
                prepared,
                receipt.providerReceipt(),
                receipt.sentAt()
        );
        return Optional.of(sent);
    }

    private Conversation persistProposal(
            Conversation conversation,
            Optional<Message> sent
    ) {
        if (sent.isEmpty()) {
            return repository.save(conversation);
        }
        return evaluationDispatcher.afterSent(conversation, sent.orElseThrow());
    }

    private static void logGenerationTiming(
            String conversationId,
            long startedAt,
            String outcome
    ) {
        long durationMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
        LOG.info(
                "Turn timing conversationId={} phase=generation durationMs={} outcome={}",
                conversationId,
                durationMs,
                outcome
        );
    }

    private void recordReplyTransition(Conversation conversation, String text) {
        Instant receivedAt = clock.instant();
        conversation.receiveReply(text, receivedAt);
        if (isImmediateOptOut(text)) {
            conversation.optOut(receivedAt);
        }
    }

    private static boolean isImmediateOptOut(String text) {
        return text != null && text.trim().toUpperCase(Locale.ROOT).equals("STOP");
    }

    public record LeadImportCommand(
            String externalLeadId,
            String name,
            CourseRecord course,
            String situation,
            String studyPreference
    ) {
    }

    public static final class ConversationNotFoundException extends RuntimeException {
        public ConversationNotFoundException(String conversationId) {
            super("conversation not found: " + conversationId);
        }
    }

    public static final class RequiredDependencyUnavailableException extends RuntimeException {
        public RequiredDependencyUnavailableException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
