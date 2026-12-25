package com.gusu.parking.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReportVO {
    private Long id;
    private Long lotId;
    private String lotName;
    private String lotDistrict;
    private Integer reportedFree;
    private String remark;
    private String status;
    private String reviewNote;
    private LocalDateTime createdAt;
    private LocalDateTime reviewedAt;
}
