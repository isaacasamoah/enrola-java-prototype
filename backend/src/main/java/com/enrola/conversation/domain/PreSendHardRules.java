package com.enrola.conversation.domain;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static com.enrola.conversation.domain.CourseRecord.Type.DATE_OR_TIME;
import static com.enrola.conversation.domain.CourseRecord.Type.DURATION;
import static com.enrola.conversation.domain.CourseRecord.Type.ENTRY_REQUIREMENT;
import static com.enrola.conversation.domain.CourseRecord.Type.PERCENTAGE;
import static com.enrola.conversation.domain.CourseRecord.Type.PHONE;
import static com.enrola.conversation.domain.CourseRecord.Type.PRICE;
import static com.enrola.conversation.domain.CourseRecord.Type.SCHEDULE;
import static com.enrola.conversation.domain.CourseRecord.Type.URL;
import static com.enrola.conversation.domain.Conversation.REQUIRED_OPT_OUT_PHRASE;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.REQUIRED_OPT_OUT_WORDING;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNRESOLVED_PLACEHOLDER;
import static com.enrola.conversation.domain.PreSendRuleFailure.Code.UNSUPPORTED_CONSTRAINED_FACT;

public final class PreSendHardRules {

    private static final String NUMBER = "(?:\\d+(?:[.,]\\d+)?|one|two|three|four|five|six|seven|eight|nine|ten|"
            + "eleven|twelve)";
    private static final List<Detector> DETECTORS = List.of(
            new Detector(PRICE, Pattern.compile(
                    "(?i)(?:[$£€]\\s?\\d+(?:[.,]\\d{1,2})?|\\b(?:AUD|USD|GBP|EUR)\\s?\\d+(?:[.,]\\d{1,2})?"
                            + "|\\b\\d+(?:[.,]\\d{1,2})?\\s?(?:AUD|USD|GBP|EUR|dollars?|pounds?|euros?)\\b)"
            )),
            new Detector(PERCENTAGE, Pattern.compile(
                    "(?i)\\b\\d+(?:[.,]\\d+)?\\s?(?:%(?!\\w)|percent\\b)"
            )),
            new Detector(URL, Pattern.compile("(?i)\\b(?:https?://|www\\.)\\S+")),
            new Detector(PHONE, Pattern.compile(
                    "(?<!\\w)(?:\\+\\d{8,15}|\\(?\\d{2,4}\\)?[ .-]\\d{3,4}[ .-]\\d{3,4})(?!\\w)"
            )),
            new Detector(DATE_OR_TIME, Pattern.compile(
                    "(?i)\\b(?:\\d{4}-\\d{1,2}-\\d{1,2}"
                            + "|\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?"
                            + "|(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|jul(?:y)?|"
                            + "aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
                            + "\\s+\\d{1,2}(?:,?\\s+\\d{4})?"
                            + "|\\d{1,2}\\s+(?:jan(?:uary)?|feb(?:ruary)?|mar(?:ch)?|apr(?:il)?|may|jun(?:e)?|"
                            + "jul(?:y)?|aug(?:ust)?|sep(?:tember)?|oct(?:ober)?|nov(?:ember)?|dec(?:ember)?)"
                            + "(?:\\s+\\d{4})?"
                            + "|\\d{1,2}(?::\\d{2})?\\s?(?:am|pm))\\b"
            )),
            new Detector(SCHEDULE, Pattern.compile(
                    "(?i)\\b" + NUMBER + "\\s+(?:nights?|days?|classes?|sessions?)\\s+"
                            + "(?:a|an|per|each)\\s+(?:week|month)\\b"
            )),
            new Detector(DURATION, Pattern.compile(
                    "(?i)\\b" + NUMBER + "\\s+(?:minutes?|hours?|days?|weeks?|months?|years?)\\b"
            )),
            new Detector(ENTRY_REQUIREMENT, Pattern.compile(
                    "(?i)\\b(?:certificate\\s+(?:I|II|III|IV|V|\\d+)|year\\s+\\d{1,2}"
                            + "|(?:minimum|at least)\\s+(?:age\\s+)?\\d{1,2})\\b"
            ))
    );
    private static final Pattern PLACEHOLDER = Pattern.compile(
            "(?i)(\\{\\{[^{}\\n]+}}|\\$\\{[^{}\\n]+}|<<[^<>\\n]+>>|"
                    + "<\\s*[a-z][^<>\\n]{0,40}>|\\[(?:name|course|value|date|time|price)]|"
                    + "\\b(?:TODO|TBD|FIXME)\\b)"
    );

    private PreSendHardRules() {
    }

    public static List<PreSendRuleFailure> inspect(String body, Lead lead) {
        List<PreSendRuleFailure> failures = new ArrayList<>();
        Set<FactKey> allowlist = authoritativeAllowlist(lead);

        for (DetectedFact fact : detectedFacts(body)) {
            if (!allowlist.contains(fact.key())) {
                failures.add(new PreSendRuleFailure(
                        UNSUPPORTED_CONSTRAINED_FACT,
                        "Unsupported " + humanType(fact.type()) + " claim: " + fact.display()
                ));
            }
        }

        if (!body.endsWith(REQUIRED_OPT_OUT_PHRASE)) {
            failures.add(new PreSendRuleFailure(
                    REQUIRED_OPT_OUT_WORDING,
                    "Every automatic outbound must end with the exact wording: "
                            + REQUIRED_OPT_OUT_PHRASE
            ));
        }

        Matcher placeholder = PLACEHOLDER.matcher(body);
        Set<String> seenPlaceholders = new LinkedHashSet<>();
        while (placeholder.find()) {
            String residue = placeholder.group(1);
            if (seenPlaceholders.add(residue.toLowerCase(Locale.ROOT))) {
                failures.add(new PreSendRuleFailure(
                        UNRESOLVED_PLACEHOLDER,
                        "Unresolved placeholder remains in the proposed text: " + residue
                ));
            }
        }

        return List.copyOf(failures);
    }

    private static Set<FactKey> authoritativeAllowlist(Lead lead) {
        Set<FactKey> allowlist = new LinkedHashSet<>();
        List<String> authoritativeLeadValues = List.of(
                lead.name(),
                lead.course().name(),
                lead.situation(),
                lead.studyPreference()
        );
        authoritativeLeadValues.stream()
                .flatMap(value -> detectedFacts(value).stream())
                .map(DetectedFact::key)
                .forEach(allowlist::add);
        lead.course().constrainedFacts().stream()
                .map(fact -> new FactKey(fact.type(), normalize(fact.value())))
                .forEach(allowlist::add);
        return allowlist;
    }

    private static List<DetectedFact> detectedFacts(String text) {
        Set<DetectedFact> facts = new LinkedHashSet<>();
        for (Detector detector : DETECTORS) {
            Matcher matcher = detector.pattern().matcher(text);
            while (matcher.find()) {
                String display = matcher.group().trim();
                facts.add(new DetectedFact(detector.type(), display, normalize(display)));
            }
        }
        return List.copyOf(facts);
    }

    private static String normalize(String value) {
        return value.toLowerCase(Locale.ROOT)
                .replace('’', '\'')
                .replaceAll("[\\s\\u00a0]+", " ")
                .replaceAll("[.,;:!?]+$", "")
                .trim();
    }

    private static String humanType(CourseRecord.Type type) {
        return switch (type) {
            case PRICE -> "price";
            case DATE_OR_TIME -> "date or time";
            case DURATION -> "duration";
            case SCHEDULE -> "schedule";
            case ENTRY_REQUIREMENT -> "entry requirement";
            case PERCENTAGE -> "percentage";
            case URL -> "URL";
            case PHONE -> "phone number";
        };
    }

    private record Detector(CourseRecord.Type type, Pattern pattern) {
    }

    private record FactKey(CourseRecord.Type type, String normalizedValue) {
    }

    private record DetectedFact(
            CourseRecord.Type type,
            String display,
            String normalizedValue
    ) {
        FactKey key() {
            return new FactKey(type, normalizedValue);
        }
    }
}
