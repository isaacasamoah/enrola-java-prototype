package com.enrola.conversation.adapter.in.http;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.CourseRecord;
import com.enrola.conversation.domain.Lead;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CLOSE_CONVERSATION;
import static com.enrola.conversation.domain.Conversation.OutboundPurpose.CONTINUE_CONVERSATION;
import static org.assertj.core.api.Assertions.assertThat;

class ConversationControllerProjectionTest {

    private static final Instant START = Instant.parse("2026-07-30T07:30:00Z");

    @Test
    void closedConversationProjectsItsTerminalPurposeAndNextAction() {
        Conversation conversation = Conversation.imported(
                "closed-projection",
                new Lead(
                        "lead-closed-projection",
                        "crm-closed-projection",
                        "Isaac",
                        new CourseRecord("AI for Beginners", List.of()),
                        "Interested in working smarter with AI",
                        "No study preference supplied"
                ),
                START
        );
        int second = 0;
        while (conversation.outboundCount() < Conversation.MAX_AUTOMATIC_OUTBOUNDS - 1) {
            send(
                    conversation,
                    CONTINUE_CONVERSATION,
                    "Thanks for continuing. Reply STOP to opt out.",
                    ++second
            );
            conversation.receiveReply("Please continue.", START.plusSeconds(++second));
        }
        send(
                conversation,
                CLOSE_CONVERSATION,
                "Thanks for the conversation. This exchange is now closing. Reply STOP to opt out.",
                ++second
        );

        ConversationController.ConversationView view =
                ConversationController.ConversationView.from(conversation);

        assertThat(view.status()).isEqualTo("CLOSED");
        assertThat(view.nextAction()).isEqualTo("CONVERSATION_CLOSED");
        assertThat(view.messages().getLast().outboundPurpose()).isEqualTo("CLOSE_CONVERSATION");
        assertThat(view.messages().getLast().designVersion()).isEqualTo("nepq-starter-v2");
    }

    private static void send(
            Conversation conversation,
            Conversation.OutboundPurpose purpose,
            String body,
            int second
    ) {
        Instant now = START.plusSeconds(second);
        Conversation.PreparedOutbound prepared = (Conversation.PreparedOutbound)
                conversation.prepareAutomaticOutbound(purpose, body, "nepq-starter-v2", now);
        conversation.recordAutomaticSend(prepared, "closed-projection-receipt-" + second, now);
    }
}
