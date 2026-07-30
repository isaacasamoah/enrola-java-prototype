package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.domain.Conversation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConversationDesignTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void defaultDocumentProvidesVersionedVoiceAndGuidanceForEveryPurpose() {
        ConversationDesign design = ConversationDesign.load("");

        assertThat(design.version()).isEqualTo("nepq-starter-v1");
        for (Conversation.OutboundPurpose purpose : Conversation.OutboundPurpose.values()) {
            assertThat(design.instructionsFor(purpose))
                    .contains("## Voice")
                    .contains("## " + purpose.name());
        }
        assertThat(design.instructionsFor(Conversation.OutboundPurpose.CONTINUE_CONVERSATION))
                .contains("Vary sentence openings")
                .contains("may carry no course fact")
                .doesNotContain("## OFFER_BOOKING");
        assertThat(design.assessmentRubric())
                .contains("Context use")
                .contains("Do not propose replacement copy");
    }

    @Test
    void contentHashIsTheFallbackWhenTheFirstLineHasNoVersion() {
        ConversationDesign design = ConversationDesign.parse("hash-fallback.md", """
                ## Voice
                Calm.
                ## Assessment rubric
                Judge the sent message.
                ## CONTINUE_CONVERSATION
                Continue.
                ## OFFER_BOOKING
                Offer.
                ## COMPLETE_BOOKING
                Confirm.
                """);

        assertThat(design.version())
                .startsWith("sha256:")
                .hasSize("sha256:".length() + 64);
    }

    @Test
    void malformedDocumentNamesTheMissingSection() {
        assertThatThrownBy(() -> ConversationDesign.parse("broken.md", """
                version: broken-v1
                ## Assessment rubric
                Judge the sent message.
                ## CONTINUE_CONVERSATION
                Continue.
                ## OFFER_BOOKING
                Offer.
                """))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Conversation design document is malformed (broken.md)")
                .hasMessageContaining("missing required section ## COMPLETE_BOOKING");
    }

    @Test
    void promptKeepsEngineeringSafetyAheadOfOnlyTheSelectedDesignSection() {
        ConversationDesign design = ConversationDesign.parse("variant.md", """
                version: proof-variant-v1
                ## Voice
                Write with clipped, vivid rhythm.
                ## Assessment rubric
                Judge the sent message without proposing a replacement.
                ## CONTINUE_CONVERSATION
                Continue from the lead's words.
                ## OFFER_BOOKING
                Offer without pressure.
                ## COMPLETE_BOOKING
                Hand over the meeting link.
                """);

        String prompt = CodexAppServerClient.developerInstructions(
                design,
                Conversation.OutboundPurpose.OFFER_BOOKING
        );

        assertThat(prompt)
                .contains("Engineering safety contract")
                .contains("Conversation design")
                .contains("## Voice")
                .contains("## OFFER_BOOKING")
                .doesNotContain("## CONTINUE_CONVERSATION")
                .doesNotContain("## COMPLETE_BOOKING");
        assertThat(prompt.indexOf("Engineering safety contract"))
                .isLessThan(prompt.indexOf("Conversation design"));
    }

    @Test
    void codexModeFailsAtBootWhenConfiguredDocumentIsMalformed() throws IOException {
        Path malformed = temporaryDirectory.resolve("missing-completion.md");
        Files.writeString(malformed, """
                version: malformed-v1
                ## Assessment rubric
                Judge the sent message.
                ## CONTINUE_CONVERSATION
                Continue.
                ## OFFER_BOOKING
                Offer.
                """);

        new ApplicationContextRunner()
                .withBean(ObjectMapper.class, ObjectMapper::new)
                .withUserConfiguration(CodexAppServerConfiguration.class)
                .withPropertyValues(
                        "enrola.generation.provider=codex",
                        "enrola.generation.codex.conversation-design=" + malformed
                )
                .run(context -> {
                    assertThat(context).hasFailed();
                    assertThat(context.getStartupFailure())
                            .hasRootCauseMessage(
                                    "Conversation design document is malformed ("
                                            + malformed
                                            + "): missing required section ## COMPLETE_BOOKING"
                            );
                });
    }
}
