package com.gusu.parking.dto;

import lombok.Data;
import lombok.EqualsAndHashCode;

@Data
@EqualsAndHashCode(callSuper = true)
public class AdminReportVO extends ReportVO {
    private String username;
    private String nickname;
    private String lotCode;
    private Integer totalSpaces;
    private Integer currentFreeSpaces;
    private String lotStatus;
}
