package com.gusu.parking.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OccupancyPattern {
    private Long id;
    private Long lotId;
    /** 1 节假日 / 2 周末 / 3 工作日 */
    private Integer dayType;
    /** 0-23，表示该小时的占用率样本 */
    private Integer hourSlot;
    private BigDecimal occupancyRate;
    private Integer sampleDays;
    private LocalDateTime updatedAt;
}
