package com.gusu.parking.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class Destination {
    private Long id;
    private String name;
    private String district;
    private String address;
    private BigDecimal longitude;
    private BigDecimal latitude;
    private String category;
    private String aliases;
    private String description;
    private Integer sortOrder;
    private LocalDateTime createdAt;
}
