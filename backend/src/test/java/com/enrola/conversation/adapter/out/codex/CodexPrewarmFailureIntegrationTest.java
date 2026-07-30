package com.enrola.conversation.adapter.out.codex;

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

@SpringBootTest(properties = {
        "enrola.generation.provider=codex",
        "enrola.generation.codex.command=/definitely-missing-enrola-codex"
})
@AutoConfigureMockMvc
@ActiveProfiles("local-demo")
@Testcontainers
class CodexPrewarmFailureIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:15-alpine");

    @Autowired
    private MockMvc http;

    @Test
    void failedPrewarmDoesNotCrashBootAndImportShowsTheBoundedUnavailableState()
            throws Exception {
        http.perform(post("/api/v1/local-demo/scenarios/maya/import"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.error").value("conversation generation is unavailable"));
    }
}
