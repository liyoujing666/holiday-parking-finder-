package com.gusu.parking.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ParkingLot {
    private Long id;
    private String code;
    private String name;
    private String district;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private Integer totalSpaces;
    private Integer freeSpaces;
    private BigDecimal pricePerHour;
    /** 0 表示不设日封顶价 */
    private BigDecimal dailyCap;
    private String openHours;
    private Boolean hasCharging;
    private Boolean hasAccessible;
    private Boolean hasGuard;
    private String operator;
    private String dataSource;
    private String notice;
    private String status;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
