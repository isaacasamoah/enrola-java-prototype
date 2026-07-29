package com.enrola.conversation.domain;

public record Lead(
        String id,
        String name,
        String course,
        String situation,
        String studyPreference
) {
}
