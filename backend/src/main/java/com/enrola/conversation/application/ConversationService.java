package com.enrola.conversation.application;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.EvaluationSnapshot;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.COMPLETE_BOOKING;

@Service
public class ConversationService {

    private static final Lead MAYA = new Lead(
            "lead-maya",
            "Maya Chen",
            "Diploma of Community Services",
            "Career changer working full time",
            "Prefers evenings"
    );

    private final ConversationRepository repository;
    private final ConversationModelGateway modelGateway;
    private final OutboundMessagePort messagePort;
    private final ConversationEvaluator evaluator;
    private final Clock clock;

    public ConversationService(
            ConversationRepository repository,
            ConversationModelGateway modelGateway,
            OutboundMessagePort messagePort,
            ConversationEvaluator evaluator,
            Clock clock
    ) {
        this.repository = repository;
        this.modelGateway = modelGateway;
        this.messagePort = messagePort;
        this.evaluator = evaluator;
        this.clock = clock;
    }

    public synchronized Conversation importMayaAndStart() {
        Conversation conversation = Conversation.imported("conversation-maya", MAYA);
        applyModelSuggestion(conversation, modelGateway.proposeNextTurn(conversation));
        return repository.save(conversation);
    }

    public synchronized Conversation receiveReply(String conversationId, String text) {
        Conversation conversation = get(conversationId);
        Instant receivedAt = clock.instant();
        conversation.receiveReply(text, receivedAt);

        if (isImmediateOptOut(text)) {
            conversation.optOut(receivedAt);
            return repository.save(conversation);
        }

        applyModelSuggestion(conversation, modelGateway.proposeNextTurn(conversation));
        return repository.save(conversation);
    }

    public Conversation get(String conversationId) {
        return repository.findById(conversationId)
                .orElseThrow(() -> new ConversationNotFoundException(conversationId));
    }

    private void applyModelSuggestion(
            Conversation conversation,
            ConversationModelGateway.ModelProposal proposal
    ) {
        if (proposal.suggestedPurpose() == COMPLETE_BOOKING) {
            conversation.completeBooking(clock.instant());
            return;
        }

        Conversation.PreparedOutbound prepared = conversation.prepareAutomaticOutbound(
                proposal.suggestedPurpose(),
                proposal.draft(),
                clock.instant()
        );
        OutboundMessagePort.SendReceipt receipt = messagePort.sendAutomatically(
                conversation.id(),
                prepared
        );
        Message sent = conversation.recordAutomaticSend(
                prepared,
                receipt.providerReceipt(),
                receipt.sentAt()
        );

        ConversationEvaluator.EvaluationResult result = evaluator.evaluate(conversation, sent);
        conversation.addEvaluation(new EvaluationSnapshot(
                "evaluation-" + (conversation.evaluations().size() + 1),
                sent.id(),
                result.source(),
                result.evaluatorVersion(),
                result.score(),
                result.summary(),
                result.explanation(),
                result.signals(),
                clock.instant()
        ));
    }

    private static boolean isImmediateOptOut(String text) {
        return text != null && text.trim().toUpperCase(Locale.ROOT).equals("STOP");
    }

    public static final class ConversationNotFoundException extends RuntimeException {
        public ConversationNotFoundException(String conversationId) {
            super("conversation not found: " + conversationId);
        }
    }
}
