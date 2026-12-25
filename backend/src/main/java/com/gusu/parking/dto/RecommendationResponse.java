package com.gusu.parking.dto;

import com.gusu.parking.entity.Destination;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record RecommendationResponse(
        Destination destination,
        LocalDate date,
        String weekdayLabel,
        String dayType,
        String dayTypeLabel,
        String holidayName,
        String description,
        int hour,
        String hourLabel,
        int durationHours,
        LocalDateTime generatedAt,
        String preference,
        String preferenceLabel,
        String preferenceDescription,
        int maxWalkMeters,
        boolean requireCharging,
        boolean requireAccessible,
        int minFreeSpaces,
        BigDecimal priceWeight,
        BigDecimal availabilityWeight,
        BigDecimal distanceWeight,
        int evaluatedCount,
        int candidateCount,
        List<RecommendationItemVO> recommendations,
        String summary
) {
}
