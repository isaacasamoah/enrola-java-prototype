package com.enrola.conversation;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "enrola.local-demo.evaluator-failure=true")
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
class EvaluatorFailureIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc http;

    @Test
    void evaluationFailureCannotBlockOrReverseAnAutomaticSend() throws Exception {
        http.perform(post("/api/v1/local-demo/scenarios/maya/import"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("AWAITING_REPLY"))
                .andExpect(jsonPath("$.messages.length()").value(1))
                .andExpect(jsonPath("$.messages[0].deliveryStatus").value("SENT"))
                .andExpect(jsonPath("$.messages[0].sendMode").value("AUTOMATIC"))
                .andExpect(jsonPath("$.evaluations.length()").value(0))
                .andExpect(jsonPath("$.latestEvaluation").doesNotExist())
                .andExpect(jsonPath("$.qualityStatus").value("UNAVAILABLE"))
                .andExpect(jsonPath("$.nextAction").value("WAIT_FOR_LEAD_REPLY"));
    }
}
