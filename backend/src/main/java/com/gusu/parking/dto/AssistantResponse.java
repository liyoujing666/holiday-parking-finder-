package com.gusu.parking.dto;

public record AssistantResponse(
        boolean understood,
        String reply,
        AssistantCriteria criteria,
        RecommendationResponse recommendation
) {
}
