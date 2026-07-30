package com.enrola.conversation.adapter.in.http;

import com.enrola.conversation.adapter.out.localdemo.LocalDemoScenario;
import com.enrola.conversation.application.LeadConversationService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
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

    static final int MAX_REPLY_LENGTH = 480;

    private final LeadConversationService service;
    private final LocalDemoScenario scenario;
    private final String generationProvider;

    public LocalDemoController(
            LeadConversationService service,
            LocalDemoScenario scenario,
            @Value("${enrola.generation.provider:local}") String generationProvider
    ) {
        this.service = service;
        this.scenario = scenario;
        this.generationProvider = generationProvider;
    }

    @GetMapping("/configuration")
    DemoConfiguration configuration() {
        return new DemoConfiguration(generationProvider);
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
                service.recordReply(conversationId, request.text())
        );
    }

    @PostMapping("/conversations/{conversationId}/next-action")
    ConversationController.ConversationView processNextAction(
            @PathVariable String conversationId
    ) {
        return ConversationController.ConversationView.from(
                service.processNextAction(conversationId)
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

    public record DemoConfiguration(String generationProvider) {
    }

    public record ReplyRequest(
            @NotBlank
            @Size(max = MAX_REPLY_LENGTH)
            String text
    ) {
    }
}
