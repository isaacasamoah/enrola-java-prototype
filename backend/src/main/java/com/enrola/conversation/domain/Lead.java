package com.enrola.conversation.domain;

import java.util.Objects;

public record Lead(
        String id,
        String externalLeadId,
        String name,
        CourseRecord course,
        String situation,
        String studyPreference
) {
    public Lead {
        id = requireText(id, "lead id");
        externalLeadId = requireText(externalLeadId, "external lead id");
        name = requireText(name, "lead name");
        Objects.requireNonNull(course, "course is required");
        situation = requireText(situation, "situation");
        studyPreference = requireText(studyPreference, "study preference");
    }

    private static String requireText(String value, String label) {
        Objects.requireNonNull(value, label + " is required");
        if (value.isBlank()) {
            throw new IllegalArgumentException(label + " is required");
        }
        return value;
    }
}
