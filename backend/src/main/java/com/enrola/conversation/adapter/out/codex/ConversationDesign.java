package com.enrola.conversation.adapter.out.codex;

import com.enrola.conversation.domain.Conversation;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ConversationDesign {

    private static final String DEFAULT_RESOURCE = "conversation-design/default.md";
    private static final Pattern EXPLICIT_VERSION = Pattern.compile("version:\\s*(.*)");
    private static final Pattern VERSION_SLUG = Pattern.compile("[a-z0-9][a-z0-9._-]{0,63}");
    private static final Pattern SECTION_HEADING = Pattern.compile("^##\\s+(.+?)\\s*$");
    private static final String VOICE = "Voice";
    private static final String ASSESSMENT_RUBRIC = "Assessment rubric";

    private final String version;
    private final String voice;
    private final String assessmentRubric;
    private final Map<Conversation.OutboundPurpose, String> purposeInstructions;

    private ConversationDesign(
            String version,
            String voice,
            String assessmentRubric,
            Map<Conversation.OutboundPurpose, String> purposeInstructions
    ) {
        this.version = version;
        this.voice = voice;
        this.assessmentRubric = assessmentRubric;
        this.purposeInstructions = Map.copyOf(purposeInstructions);
    }

    static ConversationDesign load(String configuredPath) {
        String source;
        String content;
        try {
            if (configuredPath == null || configuredPath.isBlank()) {
                source = "classpath:" + DEFAULT_RESOURCE;
                try (InputStream stream = ConversationDesign.class
                        .getClassLoader()
                        .getResourceAsStream(DEFAULT_RESOURCE)) {
                    if (stream == null) {
                        throw new IllegalStateException(
                                "Conversation design document could not be loaded from " + source
                        );
                    }
                    content = new String(stream.readAllBytes(), StandardCharsets.UTF_8);
                }
            } else {
                Path path = Path.of(configuredPath).toAbsolutePath().normalize();
                source = path.toString();
                if (!Files.isRegularFile(path)) {
                    throw new IllegalStateException(
                            "Conversation design document could not be loaded from " + source
                    );
                }
                content = Files.readString(path, StandardCharsets.UTF_8);
            }
        } catch (IOException error) {
            throw new IllegalStateException(
                    "Conversation design document could not be loaded",
                    error
            );
        }
        return parse(source, content);
    }

    static ConversationDesign parse(String source, String content) {
        if (content == null || content.isBlank()) {
            throw malformed(source, "document is empty");
        }

        String normalized = content.replace("\r\n", "\n").replace('\r', '\n');
        String[] lines = normalized.split("\n", -1);
        boolean hasExplicitVersion = EXPLICIT_VERSION.matcher(lines[0]).matches();
        String version = version(lines[0], normalized, source);
        String currentSection = null;
        StringBuilder currentBody = new StringBuilder();
        Set<String> seenSections = new HashSet<>();
        String voice = "";
        String assessmentRubric = "";
        Map<Conversation.OutboundPurpose, String> purposes =
                new EnumMap<>(Conversation.OutboundPurpose.class);

        for (int index = hasExplicitVersion ? 1 : 0; index < lines.length; index++) {
            Matcher heading = SECTION_HEADING.matcher(lines[index]);
            if (heading.matches()) {
                if (currentSection != null) {
                    String body = requiredBody(source, currentSection, currentBody);
                    if (VOICE.equals(currentSection)) {
                        voice = body;
                    } else if (ASSESSMENT_RUBRIC.equals(currentSection)) {
                        assessmentRubric = body;
                    } else {
                        purposes.put(Conversation.OutboundPurpose.valueOf(currentSection), body);
                    }
                }
                currentSection = canonicalSection(source, heading.group(1));
                if (!seenSections.add(currentSection)) {
                    throw malformed(source, "duplicate section ## " + currentSection);
                }
                currentBody.setLength(0);
            } else if (currentSection != null) {
                currentBody.append(lines[index]).append('\n');
            }
        }

        if (currentSection != null) {
            String body = requiredBody(source, currentSection, currentBody);
            if (VOICE.equals(currentSection)) {
                voice = body;
            } else if (ASSESSMENT_RUBRIC.equals(currentSection)) {
                assessmentRubric = body;
            } else {
                purposes.put(Conversation.OutboundPurpose.valueOf(currentSection), body);
            }
        }

        if (assessmentRubric.isBlank()) {
            throw malformed(source, "missing required section ## " + ASSESSMENT_RUBRIC);
        }
        for (Conversation.OutboundPurpose purpose : Conversation.OutboundPurpose.values()) {
            if (!purposes.containsKey(purpose)) {
                throw malformed(source, "missing required section ## " + purpose.name());
            }
        }
        return new ConversationDesign(version, voice, assessmentRubric, purposes);
    }

    String version() {
        return version;
    }

    String instructionsFor(Set<Conversation.OutboundPurpose> purposes) {
        if (purposes == null || purposes.isEmpty()) {
            throw new IllegalArgumentException("at least one legal outbound purpose is required");
        }
        StringBuilder selected = new StringBuilder();
        if (!voice.isBlank()) {
            selected.append("## Voice\n").append(voice).append("\n\n");
        }
        for (Conversation.OutboundPurpose purpose : Conversation.OutboundPurpose.values()) {
            if (!purposes.contains(purpose)) {
                continue;
            }
            selected.append("## ").append(purpose.name()).append('\n')
                    .append(purposeInstructions.get(purpose))
                    .append("\n\n");
        }
        return selected.toString();
    }

    String assessmentRubric() {
        return assessmentRubric;
    }

    private static String version(String firstLine, String content, String source) {
        Matcher explicit = EXPLICIT_VERSION.matcher(firstLine);
        if (!explicit.matches()) {
            return "sha256:" + sha256(content);
        }
        String slug = explicit.group(1).trim().toLowerCase(Locale.ROOT);
        if (!VERSION_SLUG.matcher(slug).matches()) {
            throw malformed(source, "version must be a non-empty lowercase slug");
        }
        return slug;
    }

    private static String canonicalSection(String source, String rawName) {
        if (VOICE.equals(rawName)) {
            return VOICE;
        }
        if (ASSESSMENT_RUBRIC.equals(rawName)) {
            return ASSESSMENT_RUBRIC;
        }
        try {
            return Conversation.OutboundPurpose.valueOf(rawName).name();
        } catch (IllegalArgumentException error) {
            throw malformed(source, "unknown section ## " + rawName);
        }
    }

    private static String requiredBody(String source, String section, StringBuilder body) {
        String value = body.toString().trim();
        if (value.isEmpty()) {
            throw malformed(source, "section ## " + section + " has an empty body");
        }
        return value;
    }

    private static String sha256(String content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(content.getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException error) {
            throw new IllegalStateException("SHA-256 is unavailable", error);
        }
    }

    private static IllegalArgumentException malformed(String source, String detail) {
        return new IllegalArgumentException(
                "Conversation design document is malformed (" + source + "): " + detail
        );
    }
}
