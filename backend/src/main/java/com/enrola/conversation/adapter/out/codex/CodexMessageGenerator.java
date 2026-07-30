package com.enrola.conversation.adapter.out.codex;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

interface CodexMessageGenerator {

    JsonNode generate(ObjectNode input, ObjectNode outputSchema);
}
