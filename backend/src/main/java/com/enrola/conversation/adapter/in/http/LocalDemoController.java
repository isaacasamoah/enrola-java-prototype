package com.enrola.conversation.adapter.in.http;

import com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario;
import com.enrola.conversation.application.LeadConversationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@Profile("local-demo")
@RequestMapping("/api/v1/local-demo")
public class LocalDemoController {

    private final LeadConversationService service;
    private final LocalDemoScenario scenario;

    public LocalDemoController(
            LeadConversationService service,
            LocalDemoScenario scenario
    ) {
        this.service = service;
        this.scenario = scenario;
    }

    @PostMapping("/scenarios/maya/import")
    @ResponseStatus(HttpStatus.CREATED)
    ConversationController.ConversationView importMaya() {
        return ConversationController.ConversationView.from(
                service.importLeadAndStart(scenario.mayaImport(UUID.randomUUID().toString()))
        );
    }

    @PostMapping("/scenarios/maya/refused-price/import")
    @ResponseStatus(HttpStatus.CREATED)
    ConversationController.ConversationView importMayaWithRefusedPrice() {
        return ConversationController.ConversationView.from(
                service.importLeadAndStart(
                        scenario.mayaRefusedPriceImport(UUID.randomUUID().toString())
                )
        );
    }

    @PostMapping("/conversations/{conversationId}/next-reply")
    ConversationController.ConversationView receiveNextReply(
            @PathVariable String conversationId
    ) {
        String reply = scenario.nextReply(service.get(conversationId));
        return ConversationController.ConversationView.from(
                service.receiveReply(conversationId, reply)
        );
    }

    @PostMapping("/conversations/{conversationId}/replies")
    ConversationController.ConversationView receiveReply(
            @PathVariable String conversationId,
            @Valid @RequestBody ReplyRequest request
    ) {
        return ConversationController.ConversationView.from(
                service.receiveReply(conversationId, request.text())
        );
    }

    @PostMapping("/conversations/{conversationId}/evaluations")
    ConversationController.ConversationView reevaluateLatestOutbound(
            @PathVariable String conversationId
    ) {
        return ConversationController.ConversationView.from(
                service.reevaluateLatestOutbound(conversationId)
        );
    }

    public record ReplyRequest(@NotBlank String text) {
    }
}
