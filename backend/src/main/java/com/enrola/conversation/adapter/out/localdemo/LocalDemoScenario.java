package com.enrola.conversation.adapter.out.localdemo;

import com.enrola.conversation.application.LeadConversationService;
import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;

import java.util.List;

import static com.enrola.conversation.domain.CourseRecord.Type.DURATION;
import static com.enrola.conversation.domain.CourseRecord.Type.SCHEDULE;
import static com.enrola.conversation.domain.CourseRecord.Type.URL;

public final class LocalDemoScenario {

    private static final List<String> REPLIES = List.of(
            "Yes, evenings would be ideal. I’m working full time at the moment.",
            "That would help. I’m also wondering how long the course takes.",
            "That sounds manageable. A short chat would be great."
    );

    public LeadConversationService.LeadImportCommand mayaImport(String runId) {
        return new LeadConversationService.LeadImportCommand(
                "mock-crm-maya-" + runId,
                "Maya Chen",
                communityServicesCourse(),
                "Career changer working full time",
                "Prefers evenings"
        );
    }

    public LeadConversationService.LeadImportCommand mayaRefusedPriceImport(String runId) {
        return new LeadConversationService.LeadImportCommand(
                "mock-crm-maya-refused-price-" + runId,
                "Maya Chen",
                communityServicesCourse(),
                "Career changer working full time",
                "Prefers evenings"
        );
    }

    public String nextReply(Conversation conversation) {
        int replyIndex = (int) conversation.messages().stream()
                .filter(message -> message.direction() == com.enrola.conversation.domain.Message.Direction.INBOUND)
                .count();
        if (replyIndex >= REPLIES.size()) {
            throw new IllegalStateException("local demo has no further inbound reply");
        }
        return REPLIES.get(replyIndex);
    }

    private static CourseRecord communityServicesCourse() {
        return new CourseRecord(
                "Diploma of Community Services",
                List.of(
                        new CourseRecord.ConstrainedFact(
                                "standard-duration",
                                DURATION,
                                "18 months"
                        ),
                        new CourseRecord.ConstrainedFact(
                                "weekly-evening-schedule",
                                SCHEDULE,
                                "two nights a week"
                        ),
                        new CourseRecord.ConstrainedFact(
                                "course-chat-meeting-url",
                                URL,
                                "https://meet.example.invalid/diploma-community-services-chat"
                        )
                )
        );
    }
}
