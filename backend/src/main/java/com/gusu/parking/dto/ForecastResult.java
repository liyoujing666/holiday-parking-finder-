package com.gusu.parking.dto;

/**
 * 单个样本时段的空位预测结果。
 * predictedFreeSpaces / freeRangeLow / freeRangeHigh 的单位为“个泊位”，occupancyRate 为 0~1 的占用率。
 */
public record ForecastResult(
        int predictedFreeSpaces,
        double occupancyRate,
        int freeRangeLow,
        int freeRangeHigh,
        double confidence,
        boolean open,
        int sampleDays
) {
}
