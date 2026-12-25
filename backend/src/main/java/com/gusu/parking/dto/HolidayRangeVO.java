package com.gusu.parking.dto;

import lombok.Data;

import java.time.LocalDate;

@Data
public class HolidayRangeVO {
    private String holidayName;
    private LocalDate startDate;
    private LocalDate endDate;
    private Integer dayCount;
}
