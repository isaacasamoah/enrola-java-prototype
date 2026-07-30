package com.enrola.conversation.adapter.out.codex;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

interface CodexMessageGenerator {

    GenerationResult generate(ObjectNode input, ObjectNode outputSchema);

    record GenerationResult(JsonNode output, String designVersion) {
        public GenerationResult {
            if (output == null) {
                throw new IllegalArgumentException("generated output is required");
            }
            if (designVersion == null || designVersion.isBlank()) {
                throw new IllegalArgumentException("conversation design version is required");
            }
        }
    }
}
