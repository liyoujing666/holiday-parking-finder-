package com.gusu.parking.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class RecommendationRequest {
    @NotNull(message = "请选择目的地")
    private Long destinationId;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;

    @Min(value = 0, message = "到达小时需在 0 至 23 之间")
    @Max(value = 23, message = "到达小时需在 0 至 23 之间")
    private Integer hour;

    @Min(value = 1, message = "停留时长需在 1 至 24 小时之间")
    @Max(value = 24, message = "停留时长需在 1 至 24 小时之间")
    private Integer durationHours;

    /** BALANCED / DISTANCE / AVAILABILITY / PRICE，默认 BALANCED。 */
    private String preference;

    @Min(value = 300, message = "步行距离上限不能少于 300 米")
    @Max(value = 10000, message = "步行距离上限不能超过 10000 米")
    private Integer maxWalkMeters;

    private Boolean requireCharging;
    private Boolean requireAccessible;

    @Min(value = 0, message = "最少空位数不能为负数")
    @Max(value = 5000, message = "最少空位数设置过大")
    private Integer minFreeSpaces;

    @Min(value = 1, message = "最多返回 1 至 10 个结果")
    @Max(value = 10, message = "最多返回 1 至 10 个结果")
    private Integer limit;
}
