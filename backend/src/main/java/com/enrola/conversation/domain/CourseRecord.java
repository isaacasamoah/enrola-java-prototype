package com.enrola.conversation.domain;

import java.util.List;
import java.util.Objects;

public record CourseRecord(
        String name,
        List<ConstrainedFact> constrainedFacts
) {
    public CourseRecord {
        name = requireText(name, "course name");
        constrainedFacts = List.copyOf(Objects.requireNonNull(constrainedFacts, "course facts are required"));
    }

    public record ConstrainedFact(
            String id,
            Type type,
            String value
    ) {
        public ConstrainedFact {
            id = requireText(id, "course fact id");
            Objects.requireNonNull(type, "course fact type is required");
            value = requireText(value, "course fact value");
        }
    }

    public enum Type {
        PRICE,
        DATE_OR_TIME,
        DURATION,
        SCHEDULE,
        ENTRY_REQUIREMENT,
        PERCENTAGE,
        URL,
        PHONE
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }
}
