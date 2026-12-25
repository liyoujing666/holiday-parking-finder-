package com.gusu.parking.entity;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ParkingReport {
    private Long id;
    private Long userId;
    private Long lotId;
    private Integer reportedFree;
    private String remark;
    /** PENDING / APPROVED / REJECTED */
    private String status;
    private Long reviewedBy;
    private LocalDateTime reviewedAt;
    private String reviewNote;
    private LocalDateTime createdAt;
}
