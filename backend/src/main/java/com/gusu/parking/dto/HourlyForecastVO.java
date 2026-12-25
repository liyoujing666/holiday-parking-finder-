package com.gusu.parking.dto;

public record HourlyForecastVO(
        int hour,
        String label,
        int predictedFreeSpaces,
        double occupancyRate,
        int freeRangeLow,
        int freeRangeHigh,
        double confidence,
        boolean open
) {
}
