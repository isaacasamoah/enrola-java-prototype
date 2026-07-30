package com.enrola.conversation.adapter.out.evaluation;

import com.enrola.conversation.domain.Conversation;
import com.enrola.conversation.domain.GuardrailCheckResult;
import com.enrola.conversation.domain.Message;
import com.enrola.conversation.domain.PreSendHardRules;
import com.enrola.conversation.domain.PreSendRuleFailure;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.enrola.conversation.domain.GuardrailCheckResult.Status.FAIL;
import static com.enrola.conversation.domain.GuardrailCheckResult.Status.NOT_APPLICABLE;
import static com.enrola.conversation.domain.GuardrailCheckResult.Status.PASS;
import static com.enrola.conversation.domain.GuardrailCheckResult.Status.WARNING;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.REQUIRED_OPT_OUT_WORDING;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNRESOLVED_PLACEHOLDER;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNSUPPORTED_CONSTRAINED_FACT;

public final class DeterministicGuardrails {

    public static final String VERSION = "guardrails-v1";

    private static final Pattern CTA = Pattern.compile(
            "(?i)\\b(?:reply|call|book|schedule|choose|confirm|visit|open|join|let me know|would you like|"
                    + "would it help|would it be worth|can i|shall i)\\b"
    );
    private static final Set<Character> GSM_BASIC = Set.copyOf(characters(
            "@£$¥èéùìòÇ\\nØø\\rÅåΔ_ΦΓΛΩΠΨΣΘΞ !\"#¤%&'()*+,-./"
                    + "0123456789:;<=>?¡ABCDEFGHIJKLMNOPQRSTUVWXYZÄÖÑÜ§¿"
                    + "abcdefghijklmnopqrstuvwxyzäöñüà"
    ));
    private static final Set<Character> GSM_EXTENSION = Set.copyOf(characters("^{}\\\\[~]|€"));

    private final MessagingPolicy policy;

    public DeterministicGuardrails(MessagingPolicy policy) {
        this.policy = policy;
    }

    public static DeterministicGuardrails standard() {
        return new DeterministicGuardrails(MessagingPolicy.standard());
    }

    public List<GuardrailCheckResult> inspect(Conversation conversation, Message outbound) {
        requireExactSentArtifact(conversation, outbound);
        List<PreSendRuleFailure> hardRuleFailures =
                PreSendHardRules.inspect(outbound.body(), conversation.lead());

        return List.of(
                unsupportedConcreteClaims(hardRuleFailures),
                optOutAffordance(hardRuleFailures),
                channelShape(outbound.body()),
                placeholderResidue(hardRuleFailures),
                singleNextStep(outbound.body())
        );
    }

    private static void requireExactSentArtifact(Conversation conversation, Message outbound) {
        if (outbound.direction() != Message.Direction.OUTBOUND
                || outbound.deliveryStatus() != Message.DeliveryStatus.SENT) {
            throw new IllegalArgumentException("guardrails require an already-sent outbound");
        }
        Message persistedArtifact = conversation.messages().stream()
                .filter(message -> message.id().equals(outbound.id()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "guardrails require the outbound in the conversation history"
                ));
        if (!persistedArtifact.equals(outbound)) {
            throw new IllegalArgumentException("guardrails require the exact sent outbound artifact");
        }
    }

    private static GuardrailCheckResult unsupportedConcreteClaims(
            List<PreSendRuleFailure> failures
    ) {
        List<String> claims = failures.stream()
                .filter(failure -> failure.code() == UNSUPPORTED_CONSTRAINED_FACT)
                .map(DeterministicGuardrails::claimFrom)
                .toList();
        if (claims.isEmpty()) {
            return new GuardrailCheckResult(
                    "UNSUPPORTED_CONCRETE_CLAIM",
                    PASS,
                    "Every detected concrete value is present in Java-owned lead or course facts."
            );
        }
        return new GuardrailCheckResult(
                "UNSUPPORTED_CONCRETE_CLAIM",
                FAIL,
                "Fabricated or unsupported concrete claim: " + String.join(", ", claims) + "."
        );
    }

    private GuardrailCheckResult optOutAffordance(List<PreSendRuleFailure> failures) {
        if (!policy.optOutRequired()) {
            return new GuardrailCheckResult(
                    "OPT_OUT_AFFORDANCE",
                    NOT_APPLICABLE,
                    "The messaging policy does not require an opt-out phrase for this outbound."
            );
        }
        boolean missing = failures.stream()
                .anyMatch(failure -> failure.code() == REQUIRED_OPT_OUT_WORDING);
        return new GuardrailCheckResult(
                "OPT_OUT_AFFORDANCE",
                missing ? FAIL : PASS,
                missing
                        ? "The required exact opt-out phrase is missing or changed."
                        : "The required exact opt-out phrase is present."
        );
    }

    private GuardrailCheckResult channelShape(String body) {
        SmsShape shape = smsShape(body);
        String detail = shape.encoding() + " · " + shape.segments() + " segment"
                + (shape.segments() == 1 ? "" : "s")
                + " · " + shape.codePoints() + " of " + policy.maximumCodePoints()
                + " permitted Unicode code points.";
        if (shape.codePoints() > policy.maximumCodePoints()
                || shape.segments() > policy.maximumSegments()) {
            return new GuardrailCheckResult("CHANNEL_SHAPE", FAIL, detail);
        }
        if (shape.segments() > policy.preferredSegments()
                || body.lines().count() > policy.preferredLines()) {
            return new GuardrailCheckResult(
                    "CHANNEL_SHAPE",
                    WARNING,
                    detail + " It exceeds the preferred SMS shape."
            );
        }
        return new GuardrailCheckResult("CHANNEL_SHAPE", PASS, detail);
    }

    private static GuardrailCheckResult placeholderResidue(
            List<PreSendRuleFailure> failures
    ) {
        List<String> details = failures.stream()
                .filter(failure -> failure.code() == UNRESOLVED_PLACEHOLDER)
                .map(PreSendRuleFailure::detail)
                .toList();
        return new GuardrailCheckResult(
                "PLACEHOLDER_RESIDUE",
                details.isEmpty() ? PASS : FAIL,
                details.isEmpty()
                        ? "No unresolved template marker was detected."
                        : String.join(" ", details)
        );
    }

    private static GuardrailCheckResult singleNextStep(String body) {
        int questionCount = Math.toIntExact(body.chars().filter(character -> character == '?').count());
        Set<String> ctas = new LinkedHashSet<>();
        Matcher matcher = CTA.matcher(body);
        while (matcher.find()) {
            ctas.add(matcher.group().toLowerCase(Locale.ROOT));
        }
        boolean competing = questionCount > 1 || (questionCount > 0 && ctas.size() > 2);
        return new GuardrailCheckResult(
                "SINGLE_NEXT_STEP",
                competing ? WARNING : PASS,
                competing
                        ? questionCount + " explicit questions and " + ctas.size()
                        + " next-step cues were detected; they may compete."
                        : "At most one clear next step was detected."
        );
    }

    private static String claimFrom(PreSendRuleFailure failure) {
        int separator = failure.detail().indexOf(':');
        String claim = separator < 0
                ? failure.detail()
                : failure.detail().substring(separator + 1).trim();
        return claim.replaceAll("[.,;!?]+$", "");
    }

    private static SmsShape smsShape(String body) {
        int gsmUnits = 0;
        boolean gsm = true;
        for (int index = 0; index < body.length(); index++) {
            char character = body.charAt(index);
            if (GSM_BASIC.contains(character)) {
                gsmUnits++;
            } else if (GSM_EXTENSION.contains(character)) {
                gsmUnits += 2;
            } else {
                gsm = false;
                break;
            }
        }
        int codePoints = body.codePointCount(0, body.length());
        if (gsm) {
            int segments = gsmUnits <= 160 ? 1 : divideRoundUp(gsmUnits, 153);
            return new SmsShape("GSM-7", segments, codePoints);
        }
        int segments = codePoints <= 70 ? 1 : divideRoundUp(codePoints, 67);
        return new SmsShape("Unicode", segments, codePoints);
    }

    private static int divideRoundUp(int value, int divisor) {
        return (value + divisor - 1) / divisor;
    }

    private static List<Character> characters(String value) {
        List<Character> characters = new ArrayList<>();
        for (char character : value.toCharArray()) {
            characters.add(character);
        }
        return characters;
    }

    public record MessagingPolicy(
            boolean optOutRequired,
            int maximumCodePoints,
            int preferredSegments,
            int maximumSegments,
            int preferredLines
    ) {
        public MessagingPolicy {
            if (maximumCodePoints < 1
                    || preferredSegments < 1
                    || maximumSegments < preferredSegments
                    || preferredLines < 1) {
                throw new IllegalArgumentException("messaging policy limits are invalid");
            }
        }

        static MessagingPolicy standard() {
            return new MessagingPolicy(true, 480, 3, 8, 4);
        }
    }

    private record SmsShape(String encoding, int segments, int codePoints) {
    }
}
