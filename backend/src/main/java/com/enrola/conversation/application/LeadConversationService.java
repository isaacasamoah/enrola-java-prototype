package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.EvaluationSnapshot;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

@Service
public class LeadConversationService {

    private static final Logger LOG = LoggerFactory.getLogger(LeadConversationService.class);

    private final ConversationRepository repository;
    private final ConversationModelGateway modelGateway;
    private final OutboundMessagePort messagePort;
    private final ConversationEvaluator evaluator;
    private final IdentifierSource identifiers;
    private final Clock clock;

    public LeadConversationService(
            ConversationRepository repository,
            ConversationModelGateway modelGateway,
            OutboundMessagePort messagePort,
            ConversationEvaluator evaluator,
            IdentifierSource identifiers,
            Clock clock
    ) {
        this.repository = repository;
        this.modelGateway = modelGateway;
        this.messagePort = messagePort;
        this.evaluator = evaluator;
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
        applyModelProposal(conversation, requireProposal(conversation));
        return repository.save(conversation);
    }

    @Transactional
    public Conversation receiveReply(String conversationId, String text) {
        Conversation conversation = get(conversationId);
        recordReplyTransition(conversation, text);
        if (conversation.status() == Conversation.ConversationStatus.OPTED_OUT) {
            return repository.save(conversation);
        }

        applyModelProposal(conversation, requireProposal(conversation));
        return repository.save(conversation);
    }

    @Transactional
    public Conversation recordReply(String conversationId, String text) {
        Conversation conversation = get(conversationId);
        recordReplyTransition(conversation, text);
        return repository.save(conversation);
    }

    @Transactional
    public Conversation processNextAction(String conversationId) {
        Conversation conversation = get(conversationId);
        if (conversation.status() != Conversation.ConversationStatus.READY_TO_SEND) {
            throw new IllegalStateException("the conversation has no pending next action");
        }
        applyModelProposal(conversation, requireProposal(conversation));
        return repository.save(conversation);
    }

    @Transactional
    public Conversation reevaluateLatestOutbound(String conversationId) {
        Conversation conversation = get(conversationId);
        Message outbound = conversation.latestOutbound()
                .orElseThrow(() -> new IllegalStateException("conversation has no sent outbound to evaluate"));
        evaluateWithoutWorkflowAuthority(conversation, outbound);
        return repository.save(conversation);
    }

    @Transactional(readOnly = true)
    public Conversation get(String conversationId) {
        return repository.findById(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }

    private ConversationModelGateway.ModelProposal requireProposal(Conversation conversation) {
        try {
            ConversationModelGateway.ModelProposal proposal = modelGateway.proposeNextTurn(conversation);
            if (proposal == null || proposal.suggestedPurpose() == null) {
                throw new IllegalStateException("model proposal is missing a legal purpose");
            }
            return proposal;
        } catch (IllegalStateException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new RequiredDependencyUnavailableException("conversation generation is unavailable", error);
        }
    }

    private void applyModelProposal(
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
            return;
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
        evaluateWithoutWorkflowAuthority(conversation, sent);
    }

    private void evaluateWithoutWorkflowAuthority(Conversation conversation, Message sent) {
        try {
            ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation, sent);
            conversation.addEvaluation(new EvaluationSnapshot(
                    identifiers.next("evaluation"),
                    sent.id(),
                    result.source(),
                    result.evaluatorVersion(),
                    result.guardrails(),
                    result.judge(),
                    clock.instant()
            ));
        } catch (RuntimeException error) {
            conversation.markQualityUnavailable(clock.instant());
            LOG.warn("Post-send evaluation unavailable for conversation {}", conversation.id());
        }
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
