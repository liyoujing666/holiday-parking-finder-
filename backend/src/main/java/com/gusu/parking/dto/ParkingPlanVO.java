package com.gusu.parking.dto;

import com.gusu.parking.entity.Destination;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 节假日停车保障方案：首选 + 备选 + 同车场临近时段错峰建议。
 * 所有推荐项均由 RecommendationService 在同一组日期规则、实时余位和预测模型下计算。
 */
public record ParkingPlanVO(
        Destination destination,
        LocalDate date,
        String weekdayLabel,
        String dayType,
        String dayTypeLabel,
        String holidayName,
        int hour,
        String hourLabel,
        int durationHours,
        String preference,
        String preferenceLabel,
        int evaluatedCount,
        int candidateCount,
        RecommendationItemVO primary,
        RecommendationItemVO backup,
        List<AlternativeArrival> alternatives,
        int bufferSpaces,
        String protectionLabel,
        String headline,
        String summary,
        List<String> actions,
        LocalDateTime generatedAt
) {
}
