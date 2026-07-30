package com.enrola.conversation.adapter.in.http;

import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.EvaluationSnapshot;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.JudgeAssessment;
import com.enrola.conversation.domain.Lead;
import com.enrola.conversation.domain.Message;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1")
public class ConversationController {

    private final LeadConversationService service;

    public ConversationController(LeadConversationService service) {
        this.service = service;
    }

    @PostMapping("/leads/imports")
    @ResponseStatus(HttpStatus.CREATED)
    ConversationView importLead(
            @Valid @RequestBody LeadImportRequest request
    ) {
        return ConversationView.from(service.importLeadAndStart(request.toCommand()));
    }

    @GetMapping("/conversations/{conversationId}")
    ConversationView getConversation(@PathVariable String conversationId) {
        return ConversationView.from(service.get(conversationId));
    }

    public record LeadImportRequest(
            @NotBlank String externalLeadId,
            @NotBlank String name,
            @NotBlank String course,
            @NotBlank String situation,
            @NotBlank String studyPreference,
            @AssertTrue boolean consentActive
    ) {
        LeadConversationService.LeadImportCommand toCommand() {
            return new LeadConversationService.LeadImportCommand(
                    externalLeadId,
                    name,
                    new CourseRecord(course, List.of()),
                    situation,
                    studyPreference
            );
        }
    }

    public record ConversationView(
            String conversationId,
            LeadView lead,
            ConsentView consent,
            String status,
            BookingIntentView bookingIntent,
            List<MessageView> messages,
            List<EvaluationView> evaluations,
            EvaluationView latestEvaluation,
            String qualityStatus,
            String nextAction
    ) {
        static ConversationView from(Conversation conversation) {
            List<EvaluationView> evaluations = conversation.evaluations().stream()
                    .map(EvaluationView::from)
                    .toList();
            EvaluationView latest = conversation.latestEvaluationForLatestOutbound()
                    .map(EvaluationView::from)
                    .orElse(null);
            return new ConversationView(
                    conversation.id(),
                    LeadView.from(conversation.lead()),
                    new ConsentView(
                            conversation.consentStatus().name(),
                            conversation.consentStatus() == Conversation.ConsentStatus.ACTIVE,
                            conversation.optedOutAt().orElse(null)
                    ),
                    conversation.status().name(),
                    new BookingIntentView(
                            conversation.bookingStatus().name(),
                            conversation.bookingCompletedAt().orElse(null)
                    ),
                    conversation.messages().stream().map(MessageView::from).toList(),
                    evaluations,
                    latest,
                    conversation.qualityStatus().name(),
                    nextAction(conversation)
            );
        }

        private static String nextAction(Conversation conversation) {
            return switch (conversation.status()) {
                case READY_TO_SEND -> "PROCESS_NEXT_ACTION";
                case AWAITING_REPLY -> "WAIT_FOR_LEAD_REPLY";
                case BOOKING_COMPLETE -> "COURSE_CHAT_ACCEPTED";
                case CLOSED -> "CONVERSATION_CLOSED";
                case OPTED_OUT -> "DO_NOT_SEND";
            };
        }
    }

    public record LeadView(
            String id,
            String externalLeadId,
            String name,
            String course,
            String situation,
            String studyPreference
    ) {
        static LeadView from(Lead lead) {
            return new LeadView(
                    lead.id(),
                    lead.externalLeadId(),
                    lead.name(),
                    lead.course().name(),
                    lead.situation(),
                    lead.studyPreference()
            );
        }
    }

    public record ConsentView(String status, boolean active, Instant optedOutAt) {
    }

    public record BookingIntentView(String status, Instant completedAt) {
    }

    public record MessageView(
            String id,
            String direction,
            String body,
            String deliveryStatus,
            String sendMode,
            String outboundPurpose,
            String designVersion,
            List<PreSendRuleFailureView> refusalReasons,
            Instant occurredAt
    ) {
        static MessageView from(Message message) {
            return new MessageView(
                    message.id(),
                    message.direction().name(),
                    message.body(),
                    message.deliveryStatus().name(),
                    message.sendMode() == null ? null : message.sendMode().name(),
                    message.outboundPurpose() == null ? null : message.outboundPurpose().name(),
                    message.designVersion(),
                    message.refusalReasons().stream()
                            .map(failure -> new PreSendRuleFailureView(
                                    failure.code().name(),
                                    failure.detail()
                            ))
                            .toList(),
                    message.occurredAt()
            );
        }
    }

    public record PreSendRuleFailureView(String code, String detail) {
    }

    public record EvaluationView(
            String id,
            String outboundMessageId,
            String source,
            String evaluatorVersion,
            String guardrailVerdict,
            List<GuardrailView> guardrails,
            JudgeView judge,
            Instant assessedAt
    ) {
        static EvaluationView from(EvaluationSnapshot snapshot) {
            return new EvaluationView(
                    snapshot.id(),
                    snapshot.outboundMessageId(),
                    snapshot.source(),
                    snapshot.evaluatorVersion(),
                    snapshot.guardrailVerdict().name(),
                    snapshot.guardrails().stream().map(GuardrailView::from).toList(),
                    snapshot.judge().map(JudgeView::from).orElse(null),
                    snapshot.assessedAt()
            );
        }
    }

    public record GuardrailView(String code, String status, String detail) {
        static GuardrailView from(GuardrailCheckResult result) {
            return new GuardrailView(result.code(), result.status().name(), result.detail());
        }
    }

    public record JudgeView(
            int score,
            String summary,
            String explanation,
            List<SignalView> signals
    ) {
        static JudgeView from(JudgeAssessment judge) {
            return new JudgeView(
                    judge.score(),
                    judge.summary(),
                    judge.explanation(),
                    judge.signals().entrySet().stream()
                            .map(entry -> new SignalView(entry.getKey(), entry.getValue()))
                            .toList()
            );
        }
    }

    public record SignalView(String name, int score) {
    }
}
