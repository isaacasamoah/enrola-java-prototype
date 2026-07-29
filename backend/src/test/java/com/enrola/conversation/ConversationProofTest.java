package com.enrola.conversation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("proof")
class ConversationProofTest {

    @Autowired
    private MockMvc http;

    @Test
    void importAutomaticallySendsAndStoresIndependentEvaluation() throws Exception {
        http.perform(post("/api/v1/proof/scenarios/maya/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lead.name").value("Maya Chen"))
                .andExpect(jsonPath("$.consent.active").value(true))
                .andExpect(jsonPath("$.status").value("AWAITING_REPLY"))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].direction").value("OUTBOUND"))
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("SENT"))
                .andExpect(jsonPath("$.messages[0].sendMode").value("AUTOMATIC"))
                .andExpect(jsonPath("$.latestEvaluation.source").value("independent-evaluator"))
                .andExpect(jsonPath("$.latestEvaluation.evaluatorVersion").value("fixture-evaluator-v1"))
                .andExpect(jsonPath("$.latestEvaluation.score").value(84))
                .andExpect(jsonPath("$.latestEvaluation.signals.length()").value(6))
                .andExpect(jsonPath("$.nextAction").value("WAIT_FOR_LEAD_REPLY"));
    }

    @Test
    void repliesProgressToBookingCompletionWithoutAnApprovalStep() throws Exception {
        importMaya();
        reply("Yes, evenings would be ideal. I’m working full time at the moment.")
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.latestEvaluation.score").value(89));
        reply("That would help. I’m also wondering how long the course takes.")
                .andExpect(jsonPath("$.messages.length()").value(5))
                .andExpect(jsonPath("$.bookingIntent.status").value("OFFERED"))
                .andExpect(jsonPath("$.latestEvaluation.score").value(93));
        reply("That sounds manageable. A short chat would be great.")
                .andExpect(jsonPath("$.status").value("BOOKING_COMPLETE"))
                .andExpect(jsonPath("$.bookingIntent.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.messages.length()").value(6))
                .andExpect(jsonPath("$.evaluations.length()").value(3))
                .andExpect(jsonPath("$.nextAction").value("COURSE_CHAT_ACCEPTED"));
    }

    @Test
    void stopOptsOutImmediatelyAndSuppressesAnotherOutbound() throws Exception {
        importMaya();
        reply(" STOP ")
                .andExpect(jsonPath("$.status").value("OPTED_OUT"))
                .andExpect(jsonPath("$.consent.active").value(false))
                .andExpect(jsonPath("$.consent.status").value("OPTED_OUT"))
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.evaluations.length()").value(1))
                .andExpect(jsonPath("$.nextAction").value("DO_NOT_SEND"));
    }

    @Test
    void aReplyCannotAdvanceACompletedConversation() throws Exception {
        importMaya();
        reply("Yes, evenings would be ideal. I’m working full time at the moment.");
        reply("That would help. I’m also wondering how long the course takes.");
        reply("That sounds manageable. A short chat would be great.");

        http.perform(post("/api/v1/proof/conversations/conversation-maya/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"One more thing\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("a reply is only legal while awaiting one"));
    }

    private void importMaya() throws Exception {
        http.perform(post("/api/v1/proof/scenarios/maya/import"))
                .andExpect(status().isCreated());
    }

    private org.springframework.test.web.servlet.ResultActions reply(String text) throws Exception {
        String body = "{\"text\":\"" + text.replace("\"", "\\\"") + "\"}";
        return http.perform(post("/api/v1/proof/conversations/conversation-maya/replies")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk());
    }
}
