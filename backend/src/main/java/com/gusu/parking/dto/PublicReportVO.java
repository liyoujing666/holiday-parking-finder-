package com.gusu.parking.dto;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class PublicReportVO {
    private Long id;
    private Integer reportedFree;
    private String remark;
    /** SQL 中已仅返回脱敏后的“首字 + **” */
    private String nickname;
    private LocalDateTime createdAt;
}
