package com.enrola.conversation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
class ConversationHttpIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc http;

    @Test
    void localDemoReportsTheConfiguredGenerationMode() throws Exception {
        http.perform(get("/api/v1/local-demo/configuration"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.generationProvider").value("local"));
    }

    @Test
    void genericImportValidatesAndAutomaticallySends() throws Exception {
        http.perform(post("/api/v1/leads/imports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "externalLeadId": "crm-generic-1",
                                  "name": "Maya Chen",
                                  "course": "Diploma of Community Services",
                                  "situation": "Career changer working full time",
                                  "studyPreference": "Prefers evenings",
                                  "consentActive": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lead.externalLeadId").value("crm-generic-1"))
                .andExpect(jsonPath("$.status").value("AWAITING_REPLY"))
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("SENT"))
                .andExpect(jsonPath("$.messages[0].sendMode").value("AUTOMATIC"))
                .andExpect(jsonPath("$.latestEvaluation.source").value("fixture-evaluator"))
                .andExpect(jsonPath("$.latestEvaluation.guardrailVerdict").value("NOT_APPLICABLE"))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(84))
                .andExpect(jsonPath("$.qualityStatus").value("AVAILABLE"));
    }

    @Test
    void localDemoProgressesThroughTheApprovedConversation() throws Exception {
        String conversationId = importMaya();

        nextReply(conversationId)
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(89));
        nextReply(conversationId)
                .andExpect(jsonPath("$.messages.length()").value(5))
                .andExpect(jsonPath("$.bookingIntent.status").value("OFFERED"))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(93));
        nextReply(conversationId)
                .andExpect(jsonPath("$.status").value("BOOKING_COMPLETE"))
                .andExpect(jsonPath("$.bookingIntent.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.messages.length()").value(7))
                .andExpect(jsonPath("$.messages[6].direction").value("OUTBOUND"))
                .andExpect(jsonPath("$.messages[6].deliveryStatus").value("SENT"))
                .andExpect(jsonPath("$.messages[6].sendMode").value("AUTOMATIC"))
                .andExpect(jsonPath("$.messages[6].outboundPurpose").value("COMPLETE_BOOKING"))
                .andExpect(jsonPath("$.messages[6].body").value(
                        "Great, Maya — your short course chat about evening study in the Diploma of Community "
                                + "Services is confirmed. Join your course chat here: "
                                + "https://meet.example.invalid/diploma-community-services-chat\n"
                                + "Reply STOP to opt out."
                ))
                .andExpect(jsonPath("$.evaluations.length()").value(4))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(92))
                .andExpect(jsonPath("$.qualityStatus").value("AVAILABLE"))
                .andExpect(jsonPath("$.nextAction").value("COURSE_CHAT_ACCEPTED"));

        http.perform(get("/api/v1/conversations/{conversationId}", conversationId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages.length()").value(7))
                .andExpect(jsonPath("$.evaluations.length()").value(4))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(92))
                .andExpect(jsonPath("$.latestEvaluation.evaluatorVersion")
                        .value("fixture-evaluator-v1"));
    }

    @Test
    void stopIsTerminalAtEverySupportedConversationPosition() throws Exception {
        for (int position = 0; position < 3; position++) {
            String conversationId = importMaya();
            for (int turn = 0; turn < position; turn++) {
                nextReply(conversationId).andExpect(status().isOk());
            }
            int expectedMessages = 2 + position * 2;
            http.perform(post("/api/v1/local-demo/conversations/{conversationId}/replies", conversationId)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"text\":\" STOP \"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("OPTED_OUT"))
                    .andExpect(jsonPath("$.consent.active").value(false))
                    .andExpect(jsonPath("$.messages.length()").value(expectedMessages))
                    .andExpect(jsonPath("$.nextAction").value("DO_NOT_SEND"));
            http.perform(post("/api/v1/local-demo/conversations/{conversationId}/next-reply", conversationId))
                    .andExpect(status().isConflict());
        }
    }

    @Test
    void explicitReplyIsRecordedBeforeTheNextActionAndBoundedLikeSms() throws Exception {
        String conversationId = importMaya();
        String mayaReply = "Evenings work best — what does a typical week look like?";

        http.perform(post("/api/v1/local-demo/conversations/{conversationId}/replies", conversationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"" + mayaReply + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY_TO_SEND"))
                .andExpect(jsonPath("$.messages.length()").value(2))
                .andExpect(jsonPath("$.messages[1].direction").value("INBOUND"))
                .andExpect(jsonPath("$.messages[1].deliveryStatus").value("RECEIVED"))
                .andExpect(jsonPath("$.messages[1].body").value(mayaReply))
                .andExpect(jsonPath("$.evaluations.length()").value(1));

        http.perform(post(
                        "/api/v1/local-demo/conversations/{conversationId}/next-action",
                        conversationId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("AWAITING_REPLY"))
                .andExpect(jsonPath("$.messages.length()").value(3))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(89));

        String blankConversation = importMaya();
        http.perform(post("/api/v1/local-demo/conversations/{conversationId}/replies", blankConversation)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("request validation failed"));

        String oversizedConversation = importMaya();
        http.perform(post("/api/v1/local-demo/conversations/{conversationId}/replies", oversizedConversation)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"" + "x".repeat(481) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("request validation failed"));

        String maximumConversation = importMaya();
        http.perform(post("/api/v1/local-demo/conversations/{conversationId}/replies", maximumConversation)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"" + "x".repeat(480) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[1].body").value("x".repeat(480)));
    }

    @Test
    void invalidImportsAndTerminalRepliesHaveStableFailureShapes() throws Exception {
        http.perform(post("/api/v1/leads/imports")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid request body"));

        String conversationId = importMaya();
        nextReply(conversationId);
        nextReply(conversationId);
        nextReply(conversationId);
        http.perform(post("/api/v1/local-demo/conversations/{conversationId}/replies", conversationId)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"text\":\"One more thing\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("a reply is only legal while awaiting one"));
    }

    private String importMaya() throws Exception {
        String location = http.perform(post("/api/v1/local-demo/scenarios/maya/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lead.name").value("Maya Chen"))
                .andExpect(jsonPath("$.status").value("AWAITING_REPLY"))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].sendMode").value("AUTOMATIC"))
                .andExpect(jsonPath("$.latestEvaluation.judge.score").value(84))
                .andExpect(jsonPath("$.latestEvaluation.judge.signals.length()").value(6))
                .andExpect(jsonPath("$.nextAction").value("WAIT_FOR_LEAD_REPLY"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return new tools.jackson.databind.ObjectMapper()
                .readTree(location)
                .get("conversationId")
                .asText();
    }

    private org.springframework.test.web.servlet.ResultActions nextReply(String conversationId)
            throws Exception {
        return http.perform(post(
                        "/api/v1/local-demo/conversations/{conversationId}/next-reply",
                        conversationId
                ))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conversationId").value(conversationId));
    }
}
