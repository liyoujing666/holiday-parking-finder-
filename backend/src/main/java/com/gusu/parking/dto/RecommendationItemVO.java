package com.gusu.parking.dto;

import com.gusu.parking.entity.ParkingLot;

import java.math.BigDecimal;
import java.util.List;

public record RecommendationItemVO(
        ParkingLot lot,
        int distanceMeters,
        int walkingMinutes,
        BigDecimal estimatedPrice,
        boolean dailyCapApplied,
        ForecastResult forecast,
        double distanceScore,
        double availabilityScore,
        double priceScore,
        double matchScore,
        List<String> reasons
) {
}
